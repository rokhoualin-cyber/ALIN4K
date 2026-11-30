package com.alin4k.iptv

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class SubscriptionProfile(
    val name: String,
    val type: String, // "Xtream", "M3U", "Stalker"
    val serverUrl: String,
    val username: String = "",
    val password: String = "",
    val macAddress: String = ""
)

data class MediaItem(
    val id: String,
    val title: String,
    val streamUrl: String,
    val iconUrl: String,
    val category: String // "LIVE", "FILMS", "SERIES", "KIDS", "SPORT"
)

class SubscriptionManager(context: Context) {
    private val prefs = context.getSharedPreferences("alin4k_prefs", Context.MODE_PRIVATE)

    fun saveSubscription(profile: SubscriptionProfile) {
        prefs.edit().apply {
            putString("sub_name", profile.name)
            putString("sub_type", profile.type)
            putString("sub_url", profile.serverUrl)
            putString("sub_user", profile.username)
            putString("sub_pass", profile.password)
            putString("sub_mac", profile.macAddress)
            apply()
        }
    }

    fun getSubscription(): SubscriptionProfile? {
        val url = prefs.getString("sub_url", null) ?: return null
        return SubscriptionProfile(
            name = prefs.getString("sub_name", "ALIN4K") ?: "ALIN4K",
            type = prefs.getString("sub_type", "Xtream") ?: "Xtream",
            serverUrl = url,
            username = prefs.getString("sub_user", "") ?: "",
            password = prefs.getString("sub_pass", "") ?: "",
            macAddress = prefs.getString("sub_mac", "") ?: ""
        )
    }

    fun saveThemeIndex(index: Int) {
        prefs.edit().putInt("theme_index", index).apply()
    }

    fun getThemeIndex(): Int = prefs.getInt("theme_index", 0)

    // التعرف التلقائي الذكي عند الضغط على زر "Coller"
    fun parsePastedText(raw: String, customName: String): SubscriptionProfile {
        val text = raw.trim()
        val label = customName.ifBlank { "ALIN4K" }

        // 1. إذا كان رابط M3U يحتوي على بيانات Xtream
        if (text.contains("get.php") && text.contains("username=") && text.contains("password=")) {
            val uri = Uri.parse(text)
            val host = "${uri.scheme}://${uri.host}${if (uri.port != -1) ":${uri.port}" else ""}"
            val user = uri.getQueryParameter("username") ?: ""
            val pass = uri.getQueryParameter("password") ?: ""
            return SubscriptionProfile(
                name = "$label Xtream",
                type = "Xtream",
                serverUrl = host,
                username = user,
                password = pass
            )
        }

        // 2. إذا كان Stalker Portal (يحتوي على MAC أو /c/)
        if (text.contains("/c/") || Regex("([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}").containsMatchIn(text)) {
            val macMatch = Regex("([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}").find(text)?.value ?: ""
            val cleanUrl = text.replace(macMatch, "").trim()
            return SubscriptionProfile(
                name = "$label Stalker",
                type = "Stalker",
                serverUrl = cleanUrl,
                macAddress = macMatch
            )
        }

        // 3. رابط M3U مباشر
        return SubscriptionProfile(
            name = "$label M3U",
            type = "M3U",
            serverUrl = text
        )
    }

    suspend fun fetchContent(profile: SubscriptionProfile): Triple<List<MediaItem>, List<MediaItem>, List<MediaItem>> {
        return withContext(Dispatchers.IO) {
            try {
                if (profile.type == "Xtream" && profile.username.isNotEmpty()) {
                    val live = fetchXtreamList(profile, "get_live_streams", "LIVE")
                    val vod = fetchXtreamList(profile, "get_vod_streams", "FILMS")
                    val series = fetchXtreamList(profile, "get_series", "SERIES")
                    Triple(live, vod, series)
                } else {
                    val all = fetchM3UList(profile.serverUrl)
                    val live = all.filter { it.category == "LIVE" || it.category == "SPORT" || it.category == "KIDS" }
                    val films = all.filter { it.category == "FILMS" }
                    val series = all.filter { it.category == "SERIES" }
                    Triple(live, films, series)
                }
            } catch (e: Exception) {
                Triple(emptyList(), emptyList(), emptyList())
            }
        }
    }

    private fun fetchXtreamList(p: SubscriptionProfile, action: String, cat: String): List<MediaItem> {
        val base = p.serverUrl.trimEnd('/')
        val apiUrl = "$base/player_api.php?username=${p.username}&password=${p.password}&action=$action"
        val conn = URL(apiUrl).openConnection() as HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 8000
        val body = conn.inputStream.bufferedReader().readText()
        val arr = JSONArray(body)
        val list = mutableListOf<MediaItem>()

        for (i in 0 until minOf(arr.length(), 150)) {
            val obj: JSONObject = arr.getJSONObject(i)
            val name = obj.optString("name", "Channel $i")
            val icon = obj.optString("stream_icon", obj.optString("cover", ""))
            val streamId = obj.optString("stream_id", obj.optString("series_id", "$i"))
            val ext = obj.optString("container_extension", "mp4")

            val streamUrl = when (cat) {
                "LIVE" -> "$base/live/${p.username}/${p.password}/$streamId.ts"
                "FILMS" -> "$base/movie/${p.username}/${p.password}/$streamId.$ext"
                else -> "$base/series/${p.username}/${p.password}/$streamId.$ext"
            }

            val detectedCat = when {
                name.contains("sport", true) || name.contains("bein", true) -> "SPORT"
                name.contains("kid", true) || name.contains("cartoon", true) -> "KIDS"
                else -> cat
            }

            list.add(MediaItem(streamId, name, streamUrl, icon, detectedCat))
        }
        return list
    }

    private fun fetchM3UList(m3uUrl: String): List<MediaItem> {
        val conn = URL(m3uUrl).openConnection() as HttpURLConnection
        conn.connectTimeout = 10000
        val lines = conn.inputStream.bufferedReader().readLines()
        val list = mutableListOf<MediaItem>()
        var currentTitle = ""
        var currentLogo = ""
        var currentCat = "LIVE"

        for (line in lines) {
            if (line.startsWith("#EXTINF:")) {
                currentTitle = line.substringAfterLast(",").trim()
                currentLogo = Regex("tvg-logo=\"([^\"]*)\"").find(line)?.groupValues?.get(1) ?: ""
                val group = Regex("group-title=\"([^\"]*)\"").find(line)?.groupValues?.get(1) ?: ""
                currentCat = when {
                    group.contains("film", true) || group.contains("movie", true) -> "FILMS"
                    group.contains("serie", true) -> "SERIES"
                    group.contains("sport", true) -> "SPORT"
                    group.contains("kid", true) -> "KIDS"
                    else -> "LIVE"
                }
            } else if (line.startsWith("http")) {
                list.add(MediaItem("${list.size}", currentTitle, line.trim(), currentLogo, currentCat))
                if (list.size >= 300) break
            }
        }
        return list
    }
}
