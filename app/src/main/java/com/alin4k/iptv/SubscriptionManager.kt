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
    val type: String, // "Xtream" or "M3U"
    val serverUrl: String,
    val username: String = "",
    val password: String = ""
)

data class MediaItem(
    val id: String,
    val title: String,
    val streamUrl: String,
    val iconUrl: String,
    val category: String,
    val groupName: String = "",
    val httpHeaders: Map<String, String> = emptyMap()
)

data class ContentLoadResult(
    val live: List<MediaItem>,
    val films: List<MediaItem>,
    val series: List<MediaItem>,
    val warnings: List<String> = emptyList()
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
            remove("sub_mac")
            apply()
        }
    }

    fun getSubscription(): SubscriptionProfile? {
        val url = prefs.getString("sub_url", null) ?: return null
        if (url.isBlank()) return null
        val storedType = prefs.getString("sub_type", "Xtream") ?: "Xtream"
        if (storedType !in setOf("M3U", "Xtream")) {
            prefs.edit().remove("sub_name").remove("sub_type").remove("sub_url")
                .remove("sub_user").remove("sub_pass").remove("sub_mac").apply()
            return null
        }
        return SubscriptionProfile(
            name = prefs.getString("sub_name", "ALIN4K") ?: "ALIN4K",
            type = storedType,
            serverUrl = url,
            username = prefs.getString("sub_user", "") ?: "",
            password = prefs.getString("sub_pass", "") ?: ""
        )
    }

    fun saveThemeIndex(index: Int) {
        prefs.edit().putInt("theme_index", index).apply()
    }

    fun getThemeIndex(): Int = prefs.getInt("theme_index", 0)

    fun parsePastedText(raw: String, customName: String): SubscriptionProfile {
        val text = raw.trim()
        val label = customName.ifBlank { "ALIN4K" }
        val uri = runCatching { Uri.parse(text) }.getOrNull()

        if (uri != null && text.contains("get.php", true) &&
            !uri.getQueryParameter("username").isNullOrBlank() &&
            !uri.getQueryParameter("password").isNullOrBlank()
        ) {
            val host = buildString {
                append(uri.scheme ?: "http")
                append("://")
                append(uri.host ?: "")
                if (uri.port != -1) append(":").append(uri.port)
                val basePath = uri.path.orEmpty().substringBeforeLast('/', "").trimEnd('/')
                if (basePath.isNotEmpty()) append(basePath)
            }
            return SubscriptionProfile(
                name = "$label Xtream",
                type = "Xtream",
                serverUrl = host,
                username = uri.getQueryParameter("username").orEmpty(),
                password = uri.getQueryParameter("password").orEmpty()
            )
        }

        return SubscriptionProfile(name = "$label M3U", type = "M3U", serverUrl = text)
    }

    suspend fun fetchContent(profile: SubscriptionProfile): ContentLoadResult =
        withContext(Dispatchers.IO) {
            require(profile.serverUrl.isNotBlank()) { "عنوان الخادم فارغ" }
            when (profile.type) {
                "Xtream" -> {
                    require(profile.username.isNotBlank() && profile.password.isNotBlank()) {
                        "أدخل اسم المستخدم وكلمة المرور"
                    }
                    val warnings = mutableListOf<String>()
                    val liveResult = runCatching {
                        fetchXtreamList(profile, "get_live_streams", "LIVE")
                    }
                    val filmsResult = runCatching {
                        fetchXtreamList(profile, "get_vod_streams", "FILMS")
                    }
                    val seriesResult = runCatching {
                        fetchXtreamSeriesEpisodes(profile)
                    }
                    liveResult.exceptionOrNull()?.let { warnings.add("القنوات: " + (it.message ?: "فشل التحميل")) }
                    filmsResult.exceptionOrNull()?.let { warnings.add("الأفلام: " + (it.message ?: "فشل التحميل")) }
                    seriesResult.exceptionOrNull()?.let { warnings.add("المسلسلات: " + (it.message ?: "فشل التحميل")) }

                    if (liveResult.isFailure && filmsResult.isFailure && seriesResult.isFailure) {
                        throw IllegalStateException(warnings.joinToString("\n"))
                    }
                    ContentLoadResult(
                        live = liveResult.getOrDefault(emptyList()),
                        films = filmsResult.getOrDefault(emptyList()),
                        series = seriesResult.getOrDefault(emptyList()),
                        warnings = warnings
                    )
                }
                "M3U" -> {
                    val all = fetchM3UList(profile.serverUrl)
                    ContentLoadResult(
                        live = all.filter { it.category == "LIVE" || it.category == "SPORT" || it.category == "KIDS" },
                        films = all.filter { it.category == "FILMS" },
                        series = all.filter { it.category == "SERIES" }
                    )
                }
                else -> throw IllegalArgumentException("نوع Playlist غير معروف")
            }
        }

    suspend fun testConnection(profile: SubscriptionProfile): String = withContext(Dispatchers.IO) {
        require(profile.serverUrl.isNotBlank()) { "Adresse du serveur vide" }
        when (profile.type) {
            "M3U" -> {
                val content = readResponse(profile.serverUrl.trim())
                require(content.contains("#EXTM3U", ignoreCase = true)) {
                    "Le lien répond, mais ne semble pas être une playlist M3U valide."
                }
                "Playlist M3U accessible."
            }
            "Xtream" -> {
                require(profile.username.isNotBlank() && profile.password.isNotBlank()) {
                    "Nom d’utilisateur ou mot de passe manquant."
                }
                val base = profile.serverUrl.trim().trimEnd('/')
                val url = "$base/player_api.php?username=${Uri.encode(profile.username)}&password=${Uri.encode(profile.password)}"
                val response = JSONObject(readResponse(url))
                val userInfo = response.optJSONObject("user_info")
                    ?: throw IllegalStateException("Réponse Xtream invalide : user_info absent.")
                require(userInfo.optInt("auth", 0) == 1) { "Identifiants Xtream refusés." }
                val status = userInfo.optString("status").orEmpty()
                require(status.isBlank() || status.equals("Active", true)) { "Abonnement non actif : $status" }
                "Serveur Xtream accessible."
            }
            else -> throw IllegalArgumentException("Type de playlist inconnu.")
        }
    }

    private fun openConnection(url: String): HttpURLConnection {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 15000
        connection.readTimeout = 20000
        connection.setRequestProperty("Accept", "*/*")
        connection.setRequestProperty("User-Agent", "ALIN4K/1.0")
        return connection
    }

    private fun readResponse(url: String): String {
        val connection = openConnection(url)
        try {
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                throw IllegalStateException("خطأ من الخادم HTTP $status")
            }
            if (body.isBlank()) throw IllegalStateException("الخادم أرجع بيانات فارغة")
            return body
        } finally {
            connection.disconnect()
        }
    }

    private fun apiUrl(profile: SubscriptionProfile, action: String, extra: Pair<String, String>? = null): String {
        val base = profile.serverUrl.trim().trimEnd('/')
        val query = buildString {
            append("username=").append(Uri.encode(profile.username))
            append("&password=").append(Uri.encode(profile.password))
            append("&action=").append(Uri.encode(action))
            if (extra != null) append("&").append(Uri.encode(extra.first))
                .append("=").append(Uri.encode(extra.second))
        }
        return "$base/player_api.php?$query"
    }

    private fun fetchXtreamList(profile: SubscriptionProfile, action: String, category: String): List<MediaItem> {
        val categoryAction = if (category == "LIVE") "get_live_categories" else "get_vod_categories"
        val categoryNames = runCatching {
            val categories = JSONArray(readResponse(apiUrl(profile, categoryAction)))
            buildMap<String, String> {
                for (i in 0 until categories.length()) {
                    val entry = categories.optJSONObject(i) ?: continue
                    val id = entry.optString("category_id")
                    val name = entry.optString("category_name")
                    if (id.isNotBlank() && name.isNotBlank()) put(id, name)
                }
            }
        }.getOrDefault(emptyMap())
        val body = readResponse(apiUrl(profile, action))
        val array = JSONArray(body)
        val result = ArrayList<MediaItem>(minOf(array.length(), 1000))
        val base = profile.serverUrl.trimEnd('/')
        val user = Uri.encode(profile.username)
        val pass = Uri.encode(profile.password)

        for (index in 0 until minOf(array.length(), 1000)) {
            val item = array.optJSONObject(index) ?: continue
            val name = item.optString("name").ifBlank { "Item ${index + 1}" }
            val id = item.optString("stream_id").ifBlank { item.optString("series_id") }
            if (id.isBlank()) continue
            val extension = item.optString("container_extension").ifBlank {
                if (category == "LIVE") "ts" else "mp4"
            }
            val streamUrl = when (category) {
                "LIVE" -> "$base/live/$user/$pass/$id.$extension"
                "FILMS" -> "$base/movie/$user/$pass/$id.$extension"
                else -> continue
            }
            val detectedCategory = detectCategory(name, category)
            result.add(
                MediaItem(
                    id = id,
                    title = name,
                    streamUrl = streamUrl,
                    iconUrl = item.optString("stream_icon").ifBlank { item.optString("cover") },
                    category = detectedCategory,
                    groupName = categoryNames[item.optString("category_id")].orEmpty()
                )
            )
        }
        return result
    }

    private fun fetchXtreamSeriesEpisodes(profile: SubscriptionProfile): List<MediaItem> {
        val seriesBody = readResponse(apiUrl(profile, "get_series"))
        val seriesArray = JSONArray(seriesBody)
        val result = mutableListOf<MediaItem>()
        val base = profile.serverUrl.trimEnd('/')
        val user = Uri.encode(profile.username)
        val pass = Uri.encode(profile.password)

        // Limit portal detail requests to avoid overwhelming providers with large libraries.
        for (index in 0 until minOf(seriesArray.length(), 40)) {
            val series = seriesArray.optJSONObject(index) ?: continue
            val seriesId = series.optString("series_id")
            if (seriesId.isBlank()) continue
            val detailsBody = runCatching {
                readResponse(apiUrl(profile, "get_series_info", "series_id" to seriesId))
            }.getOrNull() ?: continue
            val details = runCatching { JSONObject(detailsBody) }.getOrNull() ?: continue
            val episodes = details.optJSONObject("episodes") ?: continue
            val seasons = episodes.keys()
            while (seasons.hasNext() && result.size < 500) {
                val seasonKey = seasons.next()
                val seasonEpisodes = episodes.optJSONArray(seasonKey) ?: continue
                for (episodeIndex in 0 until seasonEpisodes.length()) {
                    if (result.size >= 500) break
                    val episode = seasonEpisodes.optJSONObject(episodeIndex) ?: continue
                    val episodeId = episode.optString("id").ifBlank {
                        episode.optString("stream_id")
                    }
                    if (episodeId.isBlank()) continue
                    val extension = episode.optString("container_extension").ifBlank { "mp4" }
                    val seriesName = series.optString("name").ifBlank { "Série" }
                    val episodeName = episode.optString("title").ifBlank {
                        "Saison $seasonKey - Épisode ${episodeIndex + 1}"
                    }
                    result.add(
                        MediaItem(
                            id = episodeId,
                            title = "$seriesName • $episodeName",
                            streamUrl = "$base/series/$user/$pass/$episodeId.$extension",
                            iconUrl = episode.optJSONObject("info")?.optString("movie_image")
                                ?.takeIf { it.isNotBlank() }
                                ?: series.optString("cover"),
                            category = "SERIES",
                            groupName = seriesName
                        )
                    )
                }
            }
            if (result.size >= 500) break
        }
        return result
    }

    private fun detectCategory(title: String, fallback: String): String = when {
        title.contains("sport", true) || title.contains("bein", true) -> "SPORT"
        title.contains("kid", true) || title.contains("cartoon", true) ||
            title.contains("طفل") || title.contains("أطفال") -> "KIDS"
        else -> fallback
    }

    private fun fetchM3UList(m3uUrl: String): List<MediaItem> {
        val parsedUrl = Uri.parse(m3uUrl)
        require(parsedUrl.scheme in setOf("http", "https") && !parsedUrl.host.isNullOrBlank()) {
            "رابط M3U غير صالح. استعمل رابط HTTP أو HTTPS كامل."
        }
        val text = readResponse(m3uUrl).removePrefix("\uFEFF")
        val lines = text.lineSequence()
        val result = mutableListOf<MediaItem>()
        var title = ""
        var logo = ""
        var group = ""
        var pendingEntry = false
        var streamHeaders = linkedMapOf<String, String>()

        for (rawLine in lines) {
            val line = rawLine.trim()
            when {
                line.startsWith("#EXTINF:", true) -> {
                    pendingEntry = true
                    val comma = line.indexOf(',')
                    val attributes = if (comma >= 0) line.substring(0, comma) else line
                    title = if (comma >= 0) line.substring(comma + 1).trim() else ""
                    val tvgName = Regex("tvg-name=\\"([^\\"]*)\\"", RegexOption.IGNORE_CASE)
                        .find(attributes)?.groupValues?.get(1).orEmpty()
                    if (title.isBlank()) title = tvgName.ifBlank { "قناة ${result.size + 1}" }
                    logo = Regex("tvg-logo=\\"([^\\"]*)\\"", RegexOption.IGNORE_CASE)
                        .find(attributes)?.groupValues?.get(1).orEmpty()
                    group = Regex("group-title=\\"([^\\"]*)\\"", RegexOption.IGNORE_CASE)
                        .find(attributes)?.groupValues?.get(1).orEmpty()
                    streamHeaders = linkedMapOf()
                }
                line.startsWith("#EXTGRP:", true) -> group = line.substringAfter(':').trim()
                line.startsWith("#EXTVLCOPT:", true) -> {
                    val option = line.substringAfter(':')
                    val key = option.substringBefore('=').trim().lowercase()
                    val value = option.substringAfter('=', "").trim()
                    when (key) {
                        "http-user-agent" -> if (value.isNotBlank()) streamHeaders["User-Agent"] = value
                        "http-referrer", "http-referer" -> if (value.isNotBlank()) streamHeaders["Referer"] = value
                    }
                }
                line.startsWith("#EXTHTTP:", true) -> runCatching {
                    val json = JSONObject(line.substringAfter(':').trim())
                    val keys = json.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val value = json.optString(key)
                        if (key.isNotBlank() && value.isNotBlank()) streamHeaders[key] = value
                    }
                }
                line.startsWith("#") || line.isBlank() -> Unit
                pendingEntry -> {
                    val resolvedUrl = runCatching { URL(URL(m3uUrl), line).toString() }.getOrDefault(line)
                    if (isPlayableUrl(resolvedUrl)) {
                        val category = detectM3uCategory(group, title)
                        result.add(MediaItem(
                            id = "m3u_${result.size}",
                            title = title.ifBlank { "قناة ${result.size + 1}" },
                            streamUrl = resolvedUrl,
                            iconUrl = logo,
                            category = category,
                            groupName = group.ifBlank { category },
                            httpHeaders = streamHeaders.toMap()
                        ))
                        pendingEntry = false
                        if (result.size >= 5000) break
                    }
                }
            }
        }
        if (result.isEmpty()) throw IllegalStateException("لم يتم العثور على روابط تشغيل صالحة في ملف M3U")
        return result
    }

    private fun isPlayableUrl(value: String): Boolean {
        val parsed = runCatching { Uri.parse(value) }.getOrNull() ?: return false
        val scheme = parsed.scheme?.lowercase()
        return when (scheme) {
            "http", "https", "rtsp" -> !parsed.host.isNullOrBlank()
            else -> false
        }
    }

    private fun detectM3uCategory(group: String, title: String): String {
        val value = "$group $title".lowercase()
        return when {
            listOf("film", "movie", "vod", "cinema", "فيلم").any { value.contains(it) } -> "FILMS"
            listOf("serie", "series", "show", "مسلسل").any { value.contains(it) } -> "SERIES"
            listOf("sport", "bein", "رياضة").any { value.contains(it) } -> "SPORT"
            listOf("kid", "cartoon", "children", "طفل", "أطفال").any { value.contains(it) } -> "KIDS"
            else -> "LIVE"
        }
    }
}
