package com.grocerysuite.core

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.grocerysuite.core.api.ApiClient
import com.grocerysuite.core.api.SessionCookieJar
import com.grocerysuite.core.data.AppDatabase
import com.grocerysuite.core.data.CacheStore
import com.grocerysuite.core.outbox.Outbox
import com.grocerysuite.core.outbox.OutboxFlushResult
import com.grocerysuite.core.outbox.SyncWorker
import com.grocerysuite.core.ui.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object GroceryCore {
    @Volatile
    private var instance: Core? = null

    fun init(context: Context): Core {
        instance?.let { return it }
        return synchronized(this) {
            instance ?: Core(context.applicationContext).also {
                instance = it
                it.start()
            }
        }
    }

    fun get(context: Context): Core = init(context)

    fun peek(): Core? = instance
}

class NetworkMonitor(context: Context) {
    private val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val _online = MutableStateFlow(checkNow())
    val online: StateFlow<Boolean> = _online.asStateFlow()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _online.value = checkNow()
        }

        override fun onLost(network: Network) {
            _online.value = checkNow()
        }

        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            _online.value = checkNow()
        }
    }

    init {
        try {
            cm.registerDefaultNetworkCallback(callback)
        } catch (_: Exception) {
            // Unit tests / restricted environments: keep the initial snapshot.
        }
    }

    fun isOnline(): Boolean = _online.value

    private fun checkNow(): Boolean {
        return try {
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }
}

class Core internal constructor(val context: Context) {
    val prefs: SharedPreferences = context.getSharedPreferences("grocery_suite_core", Context.MODE_PRIVATE)
    private val cookieJar = SessionCookieJar(prefs)
    val db: AppDatabase = AppDatabase.build(context)
    val cache = CacheStore(db)
    val api = ApiClient({ baseUrl() }, cookieJar)
    val outbox = Outbox(db, api) { scheduleFlushNow() }
    val network = NetworkMonitor(context)

    var onUnauthorized: (() -> Unit)? = null

    internal fun start() {
        api.onUnauthorized = { onUnauthorized?.invoke() }
        schedulePeriodicSync()
    }

    // --- server URL / session cache -----------------------------------------

    fun baseUrl(): String {
        val raw = prefs.getString(KEY_BASE_URL, DEFAULT_BASE_URL) ?: DEFAULT_BASE_URL
        return raw.trim().trimEnd('/').ifBlank { DEFAULT_BASE_URL }
    }

    fun setBaseUrl(raw: String) {
        val clean = normalizeBaseUrl(raw)
        if (clean != baseUrl()) {
            cookieJar.clear()
            prefs.edit()
                .putString(KEY_BASE_URL, clean)
                .remove(KEY_CACHED_SESSION)
                .remove(KEY_SELECTED_AISLE)
                .apply()
        }
    }

    private fun normalizeBaseUrl(raw: String): String {
        val t = raw.trim().trimEnd('/')
        if (t.isEmpty()) return DEFAULT_BASE_URL
        return if (t.startsWith("http://") || t.startsWith("https://")) t else "https://$t"
    }

    fun cacheSessionRaw(raw: JSONObject) {
        prefs.edit().putString(KEY_CACHED_SESSION, raw.toString()).apply()
    }

    fun cachedSessionRaw(): JSONObject? {
        val raw = prefs.getString(KEY_CACHED_SESSION, null) ?: return null
        return try {
            JSONObject(raw)
        } catch (_: Exception) {
            null
        }
    }

    fun clearCachedSession() {
        prefs.edit().remove(KEY_CACHED_SESSION).apply()
    }

    suspend fun clearSessionData() {
        withContext(Dispatchers.IO) {
            try {
                db.cacheDao().clear()
                db.outboxDao().clear()
            } catch (_: Exception) {
            }
        }
        cookieJar.clear()
        prefs.edit()
            .remove(KEY_CACHED_SESSION)
            .remove(KEY_SELECTED_AISLE)
            .apply()
    }

    // --- UI prefs -----------------------------------------------------------

    fun themeMode(): ThemeMode = try {
        ThemeMode.valueOf(prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name)
    } catch (_: Exception) {
        ThemeMode.SYSTEM
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
    }

    fun selectedAisle(): String = prefs.getString(KEY_SELECTED_AISLE, "") ?: ""

    fun setSelectedAisle(slug: String) {
        prefs.edit().putString(KEY_SELECTED_AISLE, slug).apply()
    }

    fun expiryAlertsEnabled(): Boolean = prefs.getBoolean(KEY_EXPIRY_ALERTS, false)

    fun setExpiryAlertsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_EXPIRY_ALERTS, enabled).apply()
    }

    // --- cache helpers ------------------------------------------------------

    suspend fun cacheGetJson(key: String): JSONObject? = cache.getJson(key)

    suspend fun cachePutJson(key: String, raw: JSONObject) = cache.putJson(key, raw)

    // --- outbox / sync ------------------------------------------------------

    fun schedulePeriodicSync() {
        try {
            val req = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_PERIODIC, ExistingPeriodicWorkPolicy.KEEP, req
            )
        } catch (_: Exception) {
        }
    }

    fun scheduleFlushNow() {
        try {
            val req = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(WORK_FLUSH, ExistingWorkPolicy.KEEP, req)
        } catch (_: Exception) {
        }
    }

    suspend fun flushOutbox(): OutboxFlushResult = outbox.flush()

    companion object {
        val DEFAULT_BASE_URL: String = BuildConfig.DEFAULT_BASE_URL.ifBlank { "https://example.invalid" }
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_CACHED_SESSION = "cached_session_json"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_SELECTED_AISLE = "selected_aisle"
        private const val KEY_EXPIRY_ALERTS = "expiry_alerts_enabled"
        private const val WORK_PERIODIC = "grocery_outbox_sync"
        private const val WORK_FLUSH = "grocery_outbox_flush"
    }
}
