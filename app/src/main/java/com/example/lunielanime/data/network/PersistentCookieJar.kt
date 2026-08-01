package com.example.lunielanime.data.network

import android.content.Context
import android.content.SharedPreferences
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import org.json.JSONArray
import org.json.JSONObject

class PersistentCookieJar(context: Context) : CookieJar {
    private val sharedPreferences: SharedPreferences =
        context.getSharedPreferences("app_cookies", Context.MODE_PRIVATE)

    private val cookiesMap = mutableMapOf<String, MutableList<Cookie>>()

    init {
        loadCookies()
    }

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val host = url.host
        val hostCookies = cookiesMap[host] ?: mutableListOf()
        
        for (cookie in cookies) {
            hostCookies.removeAll { it.name == cookie.name }
            if (cookie.expiresAt > System.currentTimeMillis()) {
                hostCookies.add(cookie)
            }
        }
        
        cookiesMap[host] = hostCookies
        saveCookies()
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val host = url.host
        val validCookies = mutableListOf<Cookie>()
        val expiredCookies = mutableListOf<Cookie>()

        cookiesMap[host]?.let { list ->
            for (cookie in list) {
                if (cookie.expiresAt > System.currentTimeMillis()) {
                    validCookies.add(cookie)
                } else {
                    expiredCookies.add(cookie)
                }
            }
            list.removeAll(expiredCookies)
        }

        cookiesMap.forEach { (domain, list) ->
            if (domain != host && host.endsWith(domain)) {
                val matches = list.filter { it.matches(url) }
                validCookies.addAll(matches)
            }
        }

        if (expiredCookies.isNotEmpty()) {
            saveCookies()
        }

        return validCookies
    }

    @Synchronized
    fun clear() {
        cookiesMap.clear()
        sharedPreferences.edit().clear().apply()
    }

    private fun saveCookies() {
        val editor = sharedPreferences.edit()
        cookiesMap.forEach { (host, cookies) ->
            val jsonArray = JSONArray()
            for (cookie in cookies) {
                val jsonObject = JSONObject().apply {
                    put("name", cookie.name)
                    put("value", cookie.value)
                    put("expiresAt", cookie.expiresAt)
                    put("domain", cookie.domain)
                    put("path", cookie.path)
                    put("secure", cookie.secure)
                    put("httpOnly", cookie.httpOnly)
                    put("hostOnly", cookie.hostOnly)
                }
                jsonArray.put(jsonObject)
            }
            editor.putString(host, jsonArray.toString())
        }
        editor.apply()
    }

    private fun loadCookies() {
        sharedPreferences.all.forEach { (host, value) ->
            if (value is String) {
                try {
                    val jsonArray = JSONArray(value)
                    val cookiesList = mutableListOf<Cookie>()
                    for (i in 0 until jsonArray.length()) {
                        val obj = jsonArray.getJSONObject(i)
                        val builder = Cookie.Builder()
                            .name(obj.getString("name"))
                            .value(obj.getString("value"))
                            .expiresAt(obj.getLong("expiresAt"))
                            .domain(obj.getString("domain"))
                            .path(obj.getString("path"))
                        
                        if (obj.optBoolean("secure", false)) builder.secure()
                        if (obj.optBoolean("httpOnly", false)) builder.httpOnly()
                        
                        val cookie = builder.build()
                        if (cookie.expiresAt > System.currentTimeMillis()) {
                            cookiesList.add(cookie)
                        }
                    }
                    if (cookiesList.isNotEmpty()) {
                        cookiesMap[host] = cookiesList
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }
}
