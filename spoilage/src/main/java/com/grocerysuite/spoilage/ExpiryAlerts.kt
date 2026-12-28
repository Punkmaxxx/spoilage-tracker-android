package com.grocerysuite.spoilage

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.grocerysuite.core.GroceryCore
import com.grocerysuite.core.model.dayBuckets
import com.grocerysuite.core.model.groupEntries
import com.grocerysuite.core.model.parseEntries
import com.grocerysuite.core.model.parseMeta
import com.grocerysuite.core.model.redFlagItems
import java.time.LocalDate
import java.util.concurrent.TimeUnit

object ExpiryAlerts {
    private const val WORK_NAME = "spoilage_expiry_alerts"
    private const val CHANNEL_ID = "spoilage_expiry_alerts"
    private const val NOTIFICATION_ID = 4101
    private const val PREF_LAST_DATE = "expiry_alerts_last_date"

    fun ensureScheduled(context: Context) {
        val core = GroceryCore.get(context)
        if (core.expiryAlertsEnabled()) schedule(context)
    }

    fun schedule(context: Context) {
        try {
            val request = PeriodicWorkRequestBuilder<ExpiryAlertWorker>(6, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request
            )
        } catch (_: Exception) {
        }
    }

    fun cancel(context: Context) {
        try {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        } catch (_: Exception) {
        }
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        GroceryCore.get(context).setExpiryAlertsEnabled(enabled)
        if (enabled) schedule(context) else cancel(context)
    }

    suspend fun notifyIfNeeded(context: Context): Boolean {
        val core = GroceryCore.get(context)
        if (!core.expiryAlertsEnabled()) return false
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false

        val cachedEntries = core.cacheGetJson(SpoilageViewModel.CACHE_ENTRIES) ?: return false
        val cachedMeta = core.cacheGetJson(SpoilageViewModel.CACHE_META)
        val meta = cachedMeta?.let { parseMeta(it) }
            ?: com.grocerysuite.core.model.MetaInfo(today = LocalDate.now().toString(), tz = "America/New_York")
        val entries = parseEntries(cachedEntries)
        if (entries.isEmpty()) return false
        val groups = groupEntries(entries, meta.today)
        val redFlags = redFlagItems(groups, meta)
        val buckets = dayBuckets(groups, meta)
        val soon = groups.filter { it.remaining > 0 && it.daysUntil in 0..2 }
        if (redFlags.isEmpty() && soon.isEmpty()) return false

        val today = meta.today
        if (core.prefs.getString(PREF_LAST_DATE, null) == today) return true

        val lines = mutableListOf<String>()
        if (soon.isNotEmpty()) {
            val units = soon.sumOf { it.remaining }
            val todayUnits = soon.filter { it.daysUntil == 0 }.sumOf { it.remaining }
            lines.add("$units unit(s) expiring within 2 days" + if (todayUnits > 0) " ($todayUnits today)" else "")
        }
        if (redFlags.isNotEmpty()) {
            lines.add("${redFlags.size} red-flag item(s) / ${redFlags.sumOf { it.units }} units expiring in ${meta.redFlagDays.joinToString("/")} days")
        }
        val bucketText = buckets.filter { it.units > 0 }.take(3).joinToString(" · ") { "${it.label}: ${it.units}" }
        if (bucketText.isNotBlank()) lines.add(bucketText)
        val title = when {
            soon.any { it.daysUntil == 0 } -> "Spoilage expiring today"
            else -> "Spoilage expiry alert"
        }
        val text = lines.joinToString(" · ")

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Spoilage expiry alerts", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_alert)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            core.prefs.edit().putString(PREF_LAST_DATE, today).apply()
            return true
        } catch (_: SecurityException) {
            return false
        }
    }
}

class ExpiryAlertWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        return try {
            ExpiryAlerts.notifyIfNeeded(applicationContext)
            Result.success()
        } catch (_: Exception) {
            Result.success()
        }
    }
}
