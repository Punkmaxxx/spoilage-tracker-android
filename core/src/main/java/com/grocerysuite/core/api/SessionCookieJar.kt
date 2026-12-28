package com.grocerysuite.core.api

import android.content.SharedPreferences
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

/**
 * Persists the signed HttpOnly `spoilage_session` cookie in app-private
 * SharedPreferences. Only the session cookie is kept; it is never logged.
 */
class SessionCookieJar(private val prefs: SharedPreferences) : CookieJar {
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val session = cookies.lastOrNull { it.name == COOKIE_NAME } ?: return
        prefs.edit().putString(KEY, session.toString()).apply()
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val stored = prefs.getString(KEY, null) ?: return emptyList()
        val cookie = try {
            Cookie.parse(url, stored)
        } catch (_: Exception) {
            null
        } ?: run {
            prefs.edit().remove(KEY).apply()
            return emptyList()
        }
        if (cookie.expiresAt <= System.currentTimeMillis()) {
            prefs.edit().remove(KEY).apply()
            return emptyList()
        }
        return listOf(cookie)
    }

    fun clear() {
        prefs.edit().remove(KEY).apply()
    }

    companion object {
        private const val COOKIE_NAME = "spoilage_session"
        private const val KEY = "cookie_spoilage_session"
    }
}
