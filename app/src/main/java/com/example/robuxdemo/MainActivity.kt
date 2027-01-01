package com.example.robuxdemo

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Bundle
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private lateinit var web: WebView
    private val io = Executors.newFixedThreadPool(2)

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.webViewClient = object : WebViewClient() {
            // Keep the bridge limited to the bundled page
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
        }
        web.addJavascriptInterface(Bridge(), "RobloxBridge")
        setContentView(web)
        web.loadUrl("file:///android_asset/index.html")
    }

    // Hide the status bar and gesture bar; a swipe shows them briefly
    @Suppress("DEPRECATION")
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            window.decorView.systemUiVisibility =
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        }
    }

    override fun onDestroy() {
        io.shutdownNow()
        web.destroy()
        super.onDestroy()
    }

    inner class Bridge {
        @JavascriptInterface
        fun searchUsers(query: String, requestId: String) {
            io.execute {
                val result = try {
                    JSONObject().put("ok", true).put("data", search(query.trim()))
                } catch (e: Exception) {
                    JSONObject().put("ok", false)
                        .put("error", "Roblox search failed (${e.message}). Try again.")
                }
                val js = "window.onRobloxSearch(${JSONObject.quote(requestId)}," +
                    "${JSONObject.quote(result.toString())})"
                runOnUiThread { if (!isDestroyed) web.evaluateJavascript(js, null) }
            }
        }
    }

    private fun search(query: String): JSONArray {
        val users = try {
            val q = URLEncoder.encode(query, "UTF-8")
            request("https://users.roblox.com/v1/users/search?keyword=$q&limit=10")
                .getJSONArray("data")
        } catch (e: Exception) {
            // Keyword search is often rate limited: fall back to exact username
            val body = JSONObject()
                .put("usernames", JSONArray().put(query))
                .put("excludeBannedUsers", true)
            val found = request("https://users.roblox.com/v1/usernames/users", body)
                .getJSONArray("data")
            if (found.length() == 0) throw e
            found
        }

        val list = (0 until users.length()).map { users.getJSONObject(it) }
        val images = HashMap<Long, String>()
        if (list.isNotEmpty()) {
            try {
                val ids = list.joinToString(",") { it.getLong("id").toString() }
                val thumbs = request(
                    "https://thumbnails.roblox.com/v1/users/avatar-headshot" +
                        "?userIds=$ids&size=150x150&format=Png&isCircular=false"
                ).getJSONArray("data")
                for (i in 0 until thumbs.length()) {
                    val t = thumbs.getJSONObject(i)
                    images[t.getLong("targetId")] = t.optString("imageUrl")
                }
            } catch (_: Exception) {
                // Show names even if pictures fail
            }
        }

        val out = JSONArray()
        for (u in list) {
            val id = u.getLong("id")
            out.put(
                JSONObject()
                    .put("id", id)
                    .put("name", u.optString("displayName", u.getString("name")))
                    .put("handle", u.getString("name"))
                    .put("verified", u.optBoolean("hasVerifiedBadge"))
                    .put("img", images[id] ?: "")
            )
        }
        return out
    }

    private fun request(url: String, body: JSONObject? = null): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10000
            c.readTimeout = 10000
            c.setRequestProperty("Accept", "application/json")
            if (body != null) {
                c.requestMethod = "POST"
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            if (c.responseCode != 200) throw Exception("HTTP ${c.responseCode}")
            return JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        } finally {
            c.disconnect()
        }
    }
}
