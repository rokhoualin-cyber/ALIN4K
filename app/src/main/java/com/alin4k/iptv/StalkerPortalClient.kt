package com.alin4k.iptv

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

internal data class StalkerChannel(
    val id: String,
    val name: String,
    val logo: String,
    val group: String
)

internal object StalkerPortalClient {
    private const val USER_AGENT =
        "Mozilla/5.0 (QtEmbedded; U; Linux; C) AppleWebKit/533.3 (KHTML, like Gecko) MAG200 stbapp ver: 2 rev: 250 Safari/533.3"

    private fun endpoint(portalUrl: String): String {
        val uri = Uri.parse(portalUrl.trim())
        require(uri.scheme == "http" || uri.scheme == "https") { "رابط Stalker يجب أن يبدأ بـ http أو https" }
        require(!uri.host.isNullOrBlank()) { "رابط بوابة Stalker غير صالح" }
        val path = uri.path.orEmpty().trimEnd('/')
        val root = when {
            path.endsWith("/server/load.php", true) -> path.removeSuffix("/server/load.php")
            path.equals("/server/load.php", true) -> ""
            path.endsWith("/c", true) -> path.removeSuffix("/c")
            path.equals("/c", true) -> ""
            else -> path
        }
        return uri.buildUpon()
            .encodedPath(root.trimEnd('/') + "/server/load.php")
            .clearQuery()
            .fragment(null)
            .build()
            .toString()
    }

    private fun request(
        portalUrl: String,
        macAddress: String,
        token: String?,
        params: List<Pair<String, String>>
    ): String {
        val mac = macAddress.trim().uppercase()
        require(mac.matches(Regex("""[0-9A-F]{2}(:[0-9A-F]{2}){5}"""))) {
            "عنوان MAC غير صالح. مثال: 00:1A:79:XX:XX:XX"
        }
        val uri = Uri.parse(endpoint(portalUrl)).buildUpon().apply {
            params.forEach { (key, value) -> appendQueryParameter(key, value) }
        }.build()
        val connection = URL(uri.toString()).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 25000
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.setRequestProperty("X-User-Agent", "Model: MAG250; Link: Ethernet")
            connection.setRequestProperty("Accept", "application/json, text/javascript, */*; q=0.01")
            connection.setRequestProperty("Cookie", "mac=$mac; stb_lang=en; timezone=Europe/Paris")
            if (!token.isNullOrBlank()) connection.setRequestProperty("Authorization", "Bearer $token")
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) throw IllegalStateException("بوابة Stalker أعادت HTTP $status")
            if (body.isBlank()) throw IllegalStateException("بوابة Stalker أعادت استجابة فارغة")
            return body
        } finally {
            connection.disconnect()
        }
    }

    private fun jsObject(body: String): JSONObject {
        val root = JSONObject(body)
        val js = root.opt("js")
        return when (js) {
            is JSONObject -> js
            is String -> runCatching { JSONObject(js) }.getOrDefault(root)
            else -> root
        }
    }

    suspend fun handshake(portalUrl: String, macAddress: String): String = withContext(Dispatchers.IO) {
        val body = request(
            portalUrl, macAddress, null,
            listOf("type" to "stb", "action" to "handshake", "token" to "", "JsHttpRequest" to "1-xml")
        )
        val token = jsObject(body).optString("token").trim()
        require(token.isNotBlank()) { "لم تقبل بوابة Stalker عنوان MAC أو لم تُرجع رمز المصادقة" }
        token
    }

    suspend fun fetchChannels(portalUrl: String, macAddress: String, token: String): List<StalkerChannel> =
        withContext(Dispatchers.IO) {
            val genresBody = runCatching {
                request(
                    portalUrl, macAddress, token,
                    listOf("type" to "itv", "action" to "get_genres", "JsHttpRequest" to "1-xml")
                )
            }.getOrNull()
            val genreNames = linkedMapOf<String, String>()
            if (genresBody != null) {
                val js = jsObject(genresBody)
                val genres = js.optJSONArray("data") ?: js.optJSONArray("genres")
                if (genres != null) for (i in 0 until genres.length()) {
                    val item = genres.optJSONObject(i) ?: continue
                    val id = item.optString("id").ifBlank { item.optString("genre_id") }
                    val title = item.optString("title").ifBlank { item.optString("name") }
                    if (id.isNotBlank() && title.isNotBlank()) genreNames[id] = title
                }
            }

            val body = request(
                portalUrl, macAddress, token,
                listOf("type" to "itv", "action" to "get_all_channels", "JsHttpRequest" to "1-xml")
            )
            val js = jsObject(body)
            val data: JSONArray = js.optJSONArray("data")
                ?: js.optJSONArray("channels")
                ?: JSONObject(body).optJSONArray("data")
                ?: throw IllegalStateException("لم تُرجع بوابة Stalker قائمة القنوات")
            val channels = ArrayList<StalkerChannel>(data.length())
            for (i in 0 until data.length()) {
                val item = data.optJSONObject(i) ?: continue
                val id = item.optString("id").ifBlank {
                    item.optString("ch_id").ifBlank { item.optString("stream_id") }
                }
                val name = item.optString("name").ifBlank { item.optString("title") }
                if (id.isBlank() || name.isBlank()) continue
                val genreId = item.optString("tv_genre_id").ifBlank {
                    item.optString("genre_id").ifBlank { item.optString("category_id") }
                }
                val group = genreNames[genreId].orEmpty().ifBlank { "LIVE" }
                channels.add(
                    StalkerChannel(
                        id = id,
                        name = name,
                        logo = item.optString("logo").ifBlank { item.optString("logo_30") },
                        group = group
                    )
                )
            }
            require(channels.isNotEmpty()) { "اتصلت ببوابة Stalker لكن لم أجد قنوات متاحة لهذا MAC" }
            channels
        }

    suspend fun resolveStream(
        portalUrl: String,
        macAddress: String,
        token: String,
        channelId: String
    ): String = withContext(Dispatchers.IO) {
        val command = "ffmpeg http://localhost/ch/${channelId}_"
        val body = request(
            portalUrl, macAddress, token,
            listOf(
                "type" to "itv",
                "action" to "create_link",
                "cmd" to command,
                "series" to "",
                "forced_storage" to "false",
                "disable_ad" to "false",
                "JsHttpRequest" to "1-xml"
            )
        )
        val js = jsObject(body)
        val raw = js.optString("cmd").ifBlank { js.optString("url") }.trim()
        val stream = raw.replace(Regex("""^ffmpeg\\s+""", RegexOption.IGNORE_CASE), "").trim()
        require(stream.startsWith("http://", true) || stream.startsWith("https://", true) ||
            stream.startsWith("rtsp://", true)) {
            "لم تُرجع بوابة Stalker رابط تشغيل صالحاً لهذه القناة"
        }
        stream
    }
}
