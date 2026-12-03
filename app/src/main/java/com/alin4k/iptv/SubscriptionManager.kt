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
    val type: String, // "Xtream", "M3U", or "Stalker"
    val serverUrl: String,
    val username: String = "",
    val password: String = "",
    val expiresAt: String = "",
    val isOfficial: Boolean = false
)

data class MediaItem(
    val id: String,
    val title: String,
    val streamUrl: String,
    val iconUrl: String,
    val category: String,
    val groupName: String = "",
    val httpHeaders: Map<String, String> = emptyMap(),
    val stalkerPortalUrl: String = "",
    val stalkerMacAddress: String = "",
    val stalkerToken: String = "",
    val stalkerChannelId: String = ""
)

data class ContentLoadResult(
    val live: List<MediaItem>,
    val films: List<MediaItem>,
    val series: List<MediaItem>,
    val warnings: List<String> = emptyList()
)

class SubscriptionManager(context: Context) {
    private val prefs = context.getSharedPreferences("alin4k_prefs", Context.MODE_PRIVATE)

    private fun officialSubscription(): SubscriptionProfile? {
        val workerBase = BuildConfig.PAIRING_API_BASE_URL.trim().trimEnd('/')
        val token = BuildConfig.OFFICIAL_CLIENT_TOKEN.trim()
        if (workerBase.isBlank() || token.isBlank()) return null
        return SubscriptionProfile(
            name = "ALIN4K • Officiel",
            type = "Xtream",
            serverUrl = "$workerBase/v1/official",
            username = "alin4k",
            password = token,
            isOfficial = true
        )
    }

    private fun profileToJson(profile: SubscriptionProfile) = JSONObject().apply {
        put("name", profile.name); put("type", profile.type); put("serverUrl", profile.serverUrl)
        put("username", profile.username); put("password", profile.password); put("expiresAt", profile.expiresAt)
        put("isOfficial", profile.isOfficial)
    }

    private fun jsonToProfile(json: JSONObject) = SubscriptionProfile(
        name = json.optString("name", "ALIN4K"),
        type = json.optString("type", "M3U"),
        serverUrl = json.optString("serverUrl"),
        username = json.optString("username"),
        password = json.optString("password"),
        expiresAt = json.optString("expiresAt"),
        isOfficial = json.optBoolean("isOfficial", false)
    )

    fun getSubscriptions(): List<SubscriptionProfile> {
        val official = officialSubscription()
        val raw = prefs.getString("subscriptions_json", null)
        if (!raw.isNullOrBlank()) {
            val users = runCatching {
                val array = JSONArray(raw)
                (0 until array.length()).mapNotNull { array.optJSONObject(it)?.let(::jsonToProfile) }
                    .filter { !it.isOfficial && it.serverUrl.isNotBlank() && it.type in setOf("M3U", "Xtream", "Stalker") }
            }.getOrDefault(emptyList())
            return listOfNotNull(official) + users
        }
        val legacyUrl = prefs.getString("sub_url", null).orEmpty()
        if (legacyUrl.isBlank()) return listOfNotNull(official)
        val legacyType = prefs.getString("sub_type", "Xtream") ?: "Xtream"
        if (legacyType !in setOf("M3U", "Xtream")) return listOfNotNull(official)
        val legacy = SubscriptionProfile(
            name = prefs.getString("sub_name", "ALIN4K") ?: "ALIN4K",
            type = legacyType, serverUrl = legacyUrl,
            username = prefs.getString("sub_user", "") ?: "",
            password = prefs.getString("sub_pass", "") ?: ""
        )
        return listOfNotNull(official) + legacy
    }

    fun saveSubscription(profile: SubscriptionProfile) {
        val profiles = getSubscriptions().toMutableList()
        val index = profiles.indexOfFirst {
            !it.isOfficial && !profile.isOfficial &&
                it.serverUrl == profile.serverUrl && it.username == profile.username
        }
        if (index >= 0) profiles[index] = profile else profiles.add(profile)
        val array = JSONArray()
        profiles.forEach { array.put(profileToJson(it)) }
        prefs.edit().putString("subscriptions_json", array.toString())
            .putString("active_subscription_key", subscriptionKey(profile))
            .putString("sub_name", profile.name).putString("sub_type", profile.type)
            .putString("sub_url", profile.serverUrl).putString("sub_user", profile.username)
            .putString("sub_pass", profile.password).remove("sub_mac").apply()
    }

    fun updateSubscription(original: SubscriptionProfile, updated: SubscriptionProfile) {
        if (original.isOfficial || updated.isOfficial) return
        val profiles = getSubscriptions().toMutableList()
        val originalKey = subscriptionKey(original)
        val index = profiles.indexOfFirst { subscriptionKey(it) == originalKey }
        if (index >= 0) profiles[index] = updated
        else profiles.add(updated)
        val array = JSONArray()
        profiles.forEach { array.put(profileToJson(it)) }
        val editor = prefs.edit()
            .putString("subscriptions_json", array.toString())
            .putString("active_subscription_key", subscriptionKey(updated))
            .putString("sub_name", updated.name)
            .putString("sub_type", updated.type)
            .putString("sub_url", updated.serverUrl)
            .putString("sub_user", updated.username)
            .putString("sub_pass", updated.password)
            .apply()
    }

    fun removeSubscription(profile: SubscriptionProfile) {
        if (profile.isOfficial) return
        val profiles = getSubscriptions().filterNot { subscriptionKey(it) == subscriptionKey(profile) }
        val array = JSONArray()
        profiles.forEach { array.put(profileToJson(it)) }
        val editor = prefs.edit().putString("subscriptions_json", array.toString())
        if (profiles.isEmpty()) editor.remove("active_subscription_key").remove("sub_url")
        else if (getSubscription()?.let { subscriptionKey(it) } == subscriptionKey(profile)) {
            val next = profiles.first()
            editor.putString("active_subscription_key", subscriptionKey(next))
                .putString("sub_name", next.name).putString("sub_type", next.type)
                .putString("sub_url", next.serverUrl).putString("sub_user", next.username)
                .putString("sub_pass", next.password)
        }
        editor.apply()
    }

    fun getSubscription(): SubscriptionProfile? {
        val profiles = getSubscriptions()
        if (profiles.isEmpty()) return null
        val activeKey = prefs.getString("active_subscription_key", null)
        return profiles.firstOrNull { subscriptionKey(it) == activeKey } ?: profiles.first()
    }

    fun setActiveSubscription(profile: SubscriptionProfile) {
        prefs.edit().putString("active_subscription_key", subscriptionKey(profile))
            .putString("sub_name", profile.name).putString("sub_type", profile.type)
            .putString("sub_url", profile.serverUrl).putString("sub_user", profile.username)
            .putString("sub_pass", profile.password).apply()
    }

    private fun subscriptionKey(profile: SubscriptionProfile) =
        "${profile.type}|${profile.serverUrl}|${profile.username}"

    suspend fun getSubscriptionExpiry(profile: SubscriptionProfile): String = withContext(Dispatchers.IO) {
        if (profile.type != "Xtream") return@withContext "غير متاح لهذا النوع من الاشتراك"
        val base = profile.serverUrl.trim().trimEnd('/')
        val url = "$base/player_api.php?username=${Uri.encode(profile.username)}&password=${Uri.encode(profile.password)}"
        val userInfo = JSONObject(readResponse(url)).optJSONObject("user_info")
            ?: return@withContext "غير متاح"
        val rawExpiry = userInfo.optString("exp_date").toLongOrNull() ?: 0L
        if (rawExpiry <= 0L) return@withContext "غير محدد"
        java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault())
            .format(java.util.Date(rawExpiry * 1000L))
    }

    fun saveThemeIndex(index: Int) {
        prefs.edit().putInt("theme_index", index).apply()
    }

    fun getThemeIndex(): Int {
        if (!prefs.getBoolean("blue_gold_theme_migration_v1", false)) {
            prefs.edit().putInt("theme_index", 1)
                .putBoolean("blue_gold_theme_migration_v1", true).apply()
            return 1
        }
        return prefs.getInt("theme_index", 1)
    }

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
                "Stalker" -> fetchStalkerContent(profile)
                else -> throw IllegalArgumentException("نوع Playlist غير معروف")
            }
        }

    private suspend fun fetchStalkerContent(profile: SubscriptionProfile): ContentLoadResult {
        require(profile.username.isNotBlank()) { "أدخل عنوان MAC الخاص باشتراك Stalker" }
        val token = StalkerPortalClient.handshake(profile.serverUrl, profile.username)
        val channels = StalkerPortalClient.fetchChannels(profile.serverUrl, profile.username, token)
        val mac = profile.username.trim().uppercase()
        val headers = mapOf(
            "User-Agent" to "Mozilla/5.0 (QtEmbedded; U; Linux; C) AppleWebKit/533.3 MAG200 Safari/533.3",
            "Cookie" to "mac=$mac; stb_lang=en; timezone=Europe/Paris",
            "Authorization" to "Bearer $token"
        )
        return ContentLoadResult(
            live = channels.map { channel ->
                MediaItem(
                    id = "stalker_${channel.id}",
                    title = channel.name,
                    streamUrl = "",
                    iconUrl = channel.logo,
                    category = detectCategory("${channel.name} ${channel.group}", "LIVE"),
                    groupName = channel.group,
                    httpHeaders = headers,
                    stalkerPortalUrl = profile.serverUrl,
                    stalkerMacAddress = mac,
                    stalkerToken = token,
                    stalkerChannelId = channel.id
                )
            },
            films = emptyList(),
            series = emptyList()
        )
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
            "Stalker" -> {
                val token = StalkerPortalClient.handshake(profile.serverUrl, profile.username)
                val channels = StalkerPortalClient.fetchChannels(profile.serverUrl, profile.username, token)
                "بوابة Stalker متصلة. تم العثور على ${channels.size} قناة."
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
        val result = ArrayList<MediaItem>(array.length())
        val base = profile.serverUrl.trimEnd('/')
        val user = Uri.encode(profile.username)
        val pass = Uri.encode(profile.password)

        for (index in 0 until array.length()) {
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
            val detectedCategory = detectCategory(
                "$name ${categoryNames[item.optString("category_id")].orEmpty()}",
                category
            )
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
        for (index in 0 until seriesArray.length()) {
            val series = seriesArray.optJSONObject(index) ?: continue
            val seriesId = series.optString("series_id")
            if (seriesId.isBlank()) continue
            val detailsBody = runCatching {
                readResponse(apiUrl(profile, "get_series_info", "series_id" to seriesId))
            }.getOrNull() ?: continue
            val details = runCatching { JSONObject(detailsBody) }.getOrNull() ?: continue
            val episodes = details.optJSONObject("episodes") ?: continue
            val seasons = episodes.keys()
            while (seasons.hasNext()) {
                val seasonKey = seasons.next()
                val seasonEpisodes = episodes.optJSONArray(seasonKey) ?: continue
                for (episodeIndex in 0 until seasonEpisodes.length()) {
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
                    val tvgName = Regex("""tvg-name="([^"]*)"""", RegexOption.IGNORE_CASE)
                        .find(attributes)?.groupValues?.get(1).orEmpty()
                    if (title.isBlank()) title = tvgName.ifBlank { "قناة ${result.size + 1}" }
                    logo = Regex("""tvg-logo="([^"]*)"""", RegexOption.IGNORE_CASE)
                        .find(attributes)?.groupValues?.get(1).orEmpty()
                    group = Regex("""group-title="([^"]*)"""", RegexOption.IGNORE_CASE)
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
