package com.alin4k.iptv

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class PairingSession(val pin: String, val receiverToken: String, val expiresAt: Long)
data class PairingStatus(val pending: Boolean, val accepted: Boolean)

class PairingClient {
    private val baseUrl = BuildConfig.PAIRING_API_BASE_URL.trim().trimEnd('/')

    private fun requireConfigured() {
        require(baseUrl.startsWith("https://")) {
            "خدمة الربط السحابي غير مضبوطة بعد. يلزم نشر خادم ALIN4K وإضافة رابطه الآمن."
        }
    }

    suspend fun createSession(): PairingSession = withContext(Dispatchers.IO) {
        requireConfigured()
        val json = request("POST", "/v1/pairings", JSONObject())
        PairingSession(
            pin = json.getString("pin"),
            receiverToken = json.getString("receiverToken"),
            expiresAt = json.getLong("expiresAt")
        )
    }

    suspend fun send(pin: String, profile: SubscriptionProfile) = withContext(Dispatchers.IO) {
        requireConfigured()
        require(pin.matches(Regex("\\d{6}"))) { "أدخل رمزاً صحيحاً من 6 أرقام." }
        val payload = JSONObject().apply {
            put("name", profile.name)
            put("type", profile.type)
            put("serverUrl", profile.serverUrl)
            put("username", profile.username)
            put("password", profile.password)
            put("expiresAt", profile.expiresAt)
        }
        request("POST", "/v1/pairings/$pin/send", payload)
    }

    suspend fun status(pin: String, receiverToken: String): PairingStatus = withContext(Dispatchers.IO) {
        requireConfigured()
        val json = request("GET", "/v1/pairings/$pin/status", token = receiverToken)
        PairingStatus(json.optBoolean("pending"), json.optBoolean("accepted"))
    }

    suspend fun acceptAndReceive(pin: String, receiverToken: String): SubscriptionProfile = withContext(Dispatchers.IO) {
        requireConfigured()
        request("POST", "/v1/pairings/$pin/accept", JSONObject(), receiverToken)
        val json = request("GET", "/v1/pairings/$pin/receive", token = receiverToken)
        val type = json.optString("type")
        require(type == "Xtream" || type == "M3U") { "نوع الاشتراك المستلم غير مدعوم." }
        SubscriptionProfile(
            name = json.optString("name", "اشتراك منقول").ifBlank { "اشتراك منقول" },
            type = type,
            serverUrl = json.optString("serverUrl"),
            username = json.optString("username"),
            password = json.optString("password"),
            expiresAt = json.optString("expiresAt")
        ).also {
            require(it.serverUrl.startsWith("https://") || it.serverUrl.startsWith("http://")) {
                "رابط الاشتراك المستلم غير صالح."
            }
            if (it.type == "Xtream") require(it.username.isNotBlank() && it.password.isNotBlank()) {
                "بيانات Xtream المستلمة ناقصة."
            }
        }
    }

    private fun request(
        method: String,
        path: String,
        body: JSONObject? = null,
        token: String? = null
    ): JSONObject {
        val connection = (URL(baseUrl + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 12000
            readTimeout = 12000
            setRequestProperty("Accept", "application/json")
            if (token != null) setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) connection.outputStream.use {
                it.write(body.toString().toByteArray(Charsets.UTF_8))
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(response) }.getOrElse {
                throw IllegalStateException("استجابة خادم الربط غير مفهومة (HTTP $status).")
            }
            if (status !in 200..299) {
                throw IllegalStateException(json.optString("error").ifBlank { "فشل الاتصال بخادم الربط (HTTP $status)." })
            }
            return json
        } finally {
            connection.disconnect()
        }
    }
}
