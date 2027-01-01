package com.grocerysuite.core.api

import com.grocerysuite.core.model.ConflictInfo
import com.grocerysuite.core.model.EntryLot
import com.grocerysuite.core.model.HistoryEntry
import com.grocerysuite.core.model.InventoryState
import com.grocerysuite.core.model.MetaInfo
import com.grocerysuite.core.model.ReferenceProduct
import com.grocerysuite.core.model.StockInfo
import com.grocerysuite.core.model.parseConflict
import com.grocerysuite.core.model.parseEntries
import com.grocerysuite.core.model.parseHistory
import com.grocerysuite.core.model.parseInventoryState
import com.grocerysuite.core.model.parseMeta
import com.grocerysuite.core.model.parseReferenceProduct
import com.grocerysuite.core.model.parseStockInfo
import com.grocerysuite.core.model.str
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class NetworkException(message: String, cause: Throwable? = null) : Exception(message, cause)

class ApiException(
    val status: Int,
    val errorCode: String,
    override val message: String,
    val payload: JSONObject? = null
) : Exception(message) {
    val isConflict: Boolean get() = status == 409 || errorCode == "conflict"
    val isUnauthorized: Boolean get() = status == 401
    val isForbidden: Boolean get() = status == 403
    val conflict: ConflictInfo? get() = payload?.let { parseConflict(it) }
}

data class RawResponse(
    val code: Int,
    val json: JSONObject?,
    val errorCode: String,
    val message: String
)

data class Fetched<T>(val data: T, val raw: JSONObject)

/**
 * Thin OkHttp client for the Grocery Suite Worker API. Uses a session cookie
 * jar (login as a named user; never the machine SYNC_TOKEN, because token auth
 * skips server-side stock parity and grants admin).
 */
class ApiClient(
    private val baseUrlProvider: () -> String,
    cookieJar: CookieJar,
    private val http: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()
) {
    var onUnauthorized: (() -> Unit)? = null

    fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun buildUrl(path: String): HttpUrl {
        val base = baseUrlProvider().trim().trimEnd('/') + "/"
        return (base + path.trimStart('/')).toHttpUrl()
    }

    suspend fun raw(
        method: String,
        path: String,
        body: JSONObject? = null,
        notifyAuth: Boolean = true
    ): RawResponse = withContext(Dispatchers.IO) {
        val m = method.uppercase()
        val cleanPath = path.trimStart('/')
        val requestBody = if (m == "GET") null else (body ?: JSONObject()).toString().toRequestBody(JSON)
        val request = Request.Builder()
            .url(buildUrl(path))
            .method(m, requestBody)
            .header("Accept", "application/json")
            .build()
        val response = try {
            http.newCall(request).execute()
        } catch (io: IOException) {
            throw NetworkException("Could not reach the server: ${io.message ?: "network error"}", io)
        }
        response.use { res ->
            val text = res.body?.string().orEmpty()
            val json = try {
                if (text.isBlank()) null else JSONObject(text)
            } catch (_: Exception) {
                null
            }
            val errCode = json?.str("error") ?: ""
            val msg = json?.str("message").orEmpty().ifBlank {
                errCode.ifBlank { "Request failed (${res.code})" }
            }
            if (res.code == 401 && notifyAuth && cleanPath != "api/login" && cleanPath != "api/session") {
                onUnauthorized?.invoke()
            }
            RawResponse(res.code, json, errCode, msg)
        }
    }

    suspend fun execute(method: String, path: String, body: JSONObject? = null): JSONObject {
        val result = raw(method, path, body)
        if (result.code !in 200..299) {
            throw ApiException(result.code, result.errorCode, result.message, result.json)
        }
        return result.json ?: JSONObject()
    }

    /** Fetch a plain-text/file response (CoPOS exports return tab-delimited text, not JSON). */
    suspend fun executeText(method: String, path: String, body: JSONObject? = null): String = withContext(Dispatchers.IO) {
        val m = method.uppercase()
        val cleanPath = path.trimStart('/')
        val requestBody = if (m == "GET") null else (body ?: JSONObject()).toString().toRequestBody(JSON)
        val request = Request.Builder()
            .url(buildUrl(path))
            .method(m, requestBody)
            .header("Accept", "text/plain, text/tab-separated-values, */*")
            .build()
        val response = try {
            http.newCall(request).execute()
        } catch (io: IOException) {
            throw NetworkException("Could not reach the server: ${io.message ?: "network error"}", io)
        }
        response.use { res ->
            val text = res.body?.string().orEmpty()
            if (res.code == 401 && cleanPath != "api/login" && cleanPath != "api/session") {
                onUnauthorized?.invoke()
            }
            if (res.code !in 200..299) {
                val json = try { if (text.isBlank()) null else JSONObject(text) } catch (_: Exception) { null }
                val errCode = json?.str("error") ?: ""
                val msg = json?.str("message").orEmpty().ifBlank { errCode.ifBlank { "Request failed (${res.code})" } }
                throw ApiException(res.code, errCode, msg, json)
            }
            text
        }
    }

    suspend fun loginRaw(username: String, password: String): JSONObject =
        execute("POST", "api/login", JSONObject().put("username", username).put("password", password))

    suspend fun getSessionRaw(): JSONObject = execute("GET", "api/session")

    suspend fun logoutRaw() {
        try {
            execute("POST", "api/logout", JSONObject())
        } catch (_: Exception) {
            // local logout continues even if the network/server is unavailable
        }
    }

    suspend fun getInventoryState(db: String?): Fetched<InventoryState> {
        val path = if (db.isNullOrBlank()) "api/inventory/state" else "api/inventory/state?db=${enc(db)}"
        val raw = execute("GET", path)
        return Fetched(parseInventoryState(raw), raw)
    }

    suspend fun getMeta(): Fetched<MetaInfo> {
        val raw = execute("GET", "api/meta")
        return Fetched(parseMeta(raw), raw)
    }

    suspend fun getEntries(source: String? = null): Fetched<List<EntryLot>> {
        val path = if (source.isNullOrBlank()) "api/expirations" else "api/expirations?source=${enc(source)}"
        val raw = execute("GET", path)
        return Fetched(parseEntries(raw), raw)
    }

    suspend fun getTrash(): Fetched<List<EntryLot>> {
        val raw = execute("GET", "api/expirations/trash")
        return Fetched(parseEntries(raw), raw)
    }

    suspend fun getReferenceProduct(upc: String): Fetched<ReferenceProduct> {
        val raw = execute("GET", "api/products/${enc(upc)}")
        return Fetched(parseReferenceProduct(raw), raw)
    }

    suspend fun getStock(upc: String): Fetched<StockInfo> {
        val raw = execute("GET", "api/spoilage/stock?upc=${enc(upc)}")
        return Fetched(parseStockInfo(raw), raw)
    }

    suspend fun getHistory(app: String, scope: String? = null): Fetched<List<HistoryEntry>> {
        val path = if (app == "inventory") {
            "api/history?app=inventory&scope=${enc(scope.orEmpty())}"
        } else {
            "api/history?app=spoilage"
        }
        val raw = execute("GET", path)
        return Fetched(parseHistory(raw), raw)
    }

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()
    }
}
