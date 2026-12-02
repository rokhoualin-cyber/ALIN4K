package com.alin4k.iptv

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Same-Wi-Fi device pairing. The TV advertises a one-time six-digit code
 * over Android NSD; the phone discovers the TV and posts one subscription.
 */
class LocalPairing(
    context: Context,
    private val subscriptions: SubscriptionManager
) {
    companion object {
        private const val SERVICE_TYPE = "_alin4k._tcp."
        private const val PREFIX = "ALIN4K-"
    }

    private val appContext = context.applicationContext
    private val nsd = appContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    @Volatile private var server: ServerSocket? = null
    @Volatile private var registration: NsdManager.RegistrationListener? = null
    @Volatile private var currentPin: String? = null
    @Volatile private var pinCreatedAt: Long = 0L
    @Volatile private var multicastLock: WifiManager.MulticastLock? = null
    private val stopped = AtomicBoolean(false)

    @Synchronized
    fun startReceiver(onCode: (String) -> Unit, onReceived: (SubscriptionProfile) -> Unit, onError: (String) -> Unit) {
        stop()
        stopped.set(false)
        val socket = try { ServerSocket(0) } catch (e: Exception) {
            onError("تعذر فتح اتصال محلي: ${e.message ?: "خطأ"}")
            return
        }
        server = socket
        val pin = (100000 + SecureRandom().nextInt(900000)).toString()
        currentPin = pin
        pinCreatedAt = System.currentTimeMillis()
        acquireMulticastLock()
        val service = NsdServiceInfo().apply {
            serviceName = PREFIX + pin
            serviceType = SERVICE_TYPE
            port = socket.localPort
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) { onCode(pin) }
            override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) {
                onError("تعذر إعلان التلفاز على الشبكة. تأكد أن الجهازين على Wi-Fi نفسها.")
                stop()
            }
            override fun onServiceUnregistered(info: NsdServiceInfo) {}
            override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) {}
        }
        registration = listener
        try {
            nsd.registerService(service, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (e: Exception) {
            onError("تعذر تشغيل الربط: ${e.message ?: "خطأ"}")
            stop()
            return
        }
        Thread {
            while (!stopped.get()) {
                val client = try { socket.accept() } catch (_: Exception) { break }
                try {
                    val request = readRequest(client)
                    val expected = currentPin
                    val supplied = request.path.substringAfter("pin=", "").substringBefore("&")
                    if (expected.isNullOrBlank() || System.currentTimeMillis() - pinCreatedAt > 120_000L || supplied != expected || !request.method.equals("POST", true) || !request.path.startsWith("/send")) {
                        respond(client, 403, "رفض الربط")
                    } else {
                        val json = JSONObject(request.body)
                        val profile = SubscriptionProfile(
                            name = json.optString("name", "ALIN4K"),
                            type = json.optString("type", "M3U"),
                            serverUrl = json.optString("serverUrl"),
                            username = json.optString("username"),
                            password = json.optString("password")
                        )
                        require(profile.type in setOf("M3U", "Xtream") && profile.serverUrl.startsWith("http")) {
                            "بيانات الاشتراك غير صالحة"
                        }
                        if (profile.type == "Xtream") require(profile.username.isNotBlank() && profile.password.isNotBlank())
                        subscriptions.saveSubscription(profile)
                        respond(client, 200, "OK")
                        currentPin = null
                        stop()
                        onReceived(profile)
                    }
                } catch (e: Exception) {
                    runCatching { respond(client, 400, e.message ?: "بيانات غير صالحة") }
                } finally {
                    runCatching { client.close() }
                }
            }
        }.apply { name = "ALIN4K-Pair-Receiver"; isDaemon = true }.start()
    }

    fun sendToTv(pinInput: String, profile: SubscriptionProfile): String {
        val pin = pinInput.trim()
        require(pin.matches(Regex("\\d{6}"))) { "أدخل رقم الربط المكوّن من 6 أرقام." }
        val latch = CountDownLatch(1)
        var outcome = "لم يتم العثور على تلفاز بهذا الرقم. تأكد أن الجهازين على Wi-Fi نفسها."
        var resolved = false
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(type: String) {}
            override fun onServiceFound(info: NsdServiceInfo) {
                if (!info.serviceName.endsWith(pin) || resolved) return
                resolved = true
                try {
                    nsd.resolveService(info, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(service: NsdServiceInfo, errorCode: Int) {
                            outcome = "تعذر الوصول إلى التلفاز."
                            latch.countDown()
                        }
                        override fun onServiceResolved(service: NsdServiceInfo) {
                            try {
                                Socket().use { socket ->
                                    socket.connect(java.net.InetSocketAddress(service.host, service.port), 5000)
                                    socket.soTimeout = 5000
                                    val payload = JSONObject().apply {
                                        put("name", profile.name)
                                        put("type", profile.type)
                                        put("serverUrl", profile.serverUrl)
                                        put("username", profile.username)
                                        put("password", profile.password)
                                    }.toString()
                                    val bytes = payload.toByteArray(StandardCharsets.UTF_8)
                                    val out = BufferedOutputStream(socket.getOutputStream())
                                    val path = "/send?pin=$pin"
                                    val header = "POST $path HTTP/1.1\r\nHost: ${service.host.hostAddress}\r\nContent-Type: application/json; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                                    out.write(header.toByteArray(StandardCharsets.UTF_8))
                                    out.write(bytes)
                                    out.flush()
                                    val response = BufferedInputStream(socket.getInputStream()).bufferedReader().readLine().orEmpty()
                                    if (response.contains("200")) outcome = "تم إرسال الاشتراك إلى التلفاز بنجاح."
                                    else outcome = "رفض التلفاز عملية الإرسال. اطلب رقماً جديداً."
                                }
                            } catch (e: Exception) {
                                outcome = "فشل الإرسال: ${e.message ?: "تحقق من الشبكة"}"
                            } finally {
                                latch.countDown()
                            }
                        }
                    })
                } catch (e: Exception) {
                    outcome = "تعذر العثور على التلفاز."
                    latch.countDown()
                }
            }
            override fun onServiceLost(info: NsdServiceInfo) {}
            override fun onStartDiscoveryFailed(type: String, errorCode: Int) {
                outcome = "فشل البحث عن التلفاز على الشبكة."
                latch.countDown()
            }
            override fun onStopDiscoveryFailed(type: String, errorCode: Int) {}
            override fun onDiscoveryStopped(type: String) {}
        }
        acquireMulticastLock()
        nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        try {
            latch.await(18, TimeUnit.SECONDS)
        } finally {
            runCatching { nsd.stopServiceDiscovery(listener) }
            releaseMulticastLock()
        }
        return outcome
    }

    @Synchronized
    fun stop() {
        stopped.set(true)
        currentPin = null
        pinCreatedAt = 0L
        runCatching { registration?.let { nsd.unregisterService(it) } }
        releaseMulticastLock()
        registration = null
        runCatching { server?.close() }
        server = null
    }

    private fun acquireMulticastLock() {
        runCatching {
            val wifi = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val lock = multicastLock ?: wifi.createMulticastLock("ALIN4K-local-pairing").also {
                it.setReferenceCounted(false)
                multicastLock = it
            }
            if (!lock.isHeld) lock.acquire()
        }
    }

    private fun releaseMulticastLock() {
        runCatching {
            multicastLock?.let { if (it.isHeld) it.release() }
        }
    }

    private data class HttpRequest(val method: String, val path: String, val body: String)

    private fun readRequest(socket: Socket): HttpRequest {
        val input = BufferedInputStream(socket.getInputStream())
        val headerBytes = ArrayList<Byte>()
        var matched = 0
        while (headerBytes.size < 16384 && matched < 4) {
            val value = input.read()
            if (value < 0) break
            headerBytes.add(value.toByte())
            matched = when {
                matched == 0 && value == 13 -> 1
                matched == 1 && value == 10 -> 2
                matched == 2 && value == 13 -> 3
                matched == 3 && value == 10 -> 4
                value == 13 -> 1
                else -> 0
            }
        }
        val header = String(headerBytes.toByteArray(), StandardCharsets.ISO_8859_1)
        val lines = header.split("\r\n")
        val first = lines.firstOrNull().orEmpty().split(" ")
        val length = lines.firstOrNull { it.startsWith("Content-Length:", true) }
            ?.substringAfter(":")?.trim()?.toIntOrNull()?.coerceIn(0, 65536) ?: 0
        val body = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val count = input.read(body, offset, length - offset)
            if (count < 0) break
            offset += count
        }
        return HttpRequest(first.getOrElse(0) { "" }, first.getOrElse(1) { "" }, String(body, 0, offset, StandardCharsets.UTF_8))
    }

    private fun respond(socket: Socket, status: Int, message: String) {
        val body = message.toByteArray(StandardCharsets.UTF_8)
        val statusText = if (status == 200) "OK" else if (status == 403) "Forbidden" else "Bad Request"
        val out = BufferedOutputStream(socket.getOutputStream())
        out.write("HTTP/1.1 $status $statusText\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n".toByteArray(StandardCharsets.UTF_8))
        out.write(body)
        out.flush()
    }
}
