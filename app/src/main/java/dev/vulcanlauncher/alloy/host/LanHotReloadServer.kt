package dev.vulcanlauncher.alloy.host

import android.content.Context
import dev.vulcanlauncher.alloy.AlloyApp
import dev.vulcanlauncher.alloy.model.CodecResult
import dev.vulcanlauncher.alloy.model.DocumentKind
import dev.vulcanlauncher.alloy.model.VWGT_MAX_JSON_WITH_FONTS_BYTES
import dev.vulcanlauncher.alloy.model.WidgetCodec
import dev.vulcanlauncher.alloy.model.WidgetDocument
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import org.json.JSONObject

data class LanSyncState(
    val running: Boolean = false,
    val url: String = "",
    val token: String = "",
    val lastPushName: String = "",
    val pushCount: Int = 0,
)

/**
 * Opt-in, zero-dependency LAN Live Hot-Reload server for Desktop Web Studio → Android.
 *
 * Security & privacy guarantees:
 * - **OFF by default**; runs only while explicitly enabled by the user in Bridge Hub.
 * - Requires a fresh per-session 6-digit pairing token (`X-Alloy-Token`) on `POST /push`.
 * - Enforces `VWGT_MAX_JSON_BYTES` cap and validates every payload through [WidgetCodec.decodeAny].
 * - Auto-shuts down after 30 minutes of inactivity.
 */
object LanHotReloadServer {
    private const val DEFAULT_PORT = 41789
    private const val IDLE_TIMEOUT_MS = 30 * 60_000L

    private val running = AtomicBoolean(false)
    @Volatile private var serverSocket: ServerSocket? = null
    @Volatile private var currentState = LanSyncState()
    @Volatile private var lastActivityMs = 0L
    @Volatile private var onDocPushedListener: ((WidgetDocument) -> Unit)? = null

    fun state(): LanSyncState = currentState

    fun setOnDocPushedListener(listener: ((WidgetDocument) -> Unit)?) {
        onDocPushedListener = listener
    }

    fun start(context: Context): LanSyncState {
        if (running.get()) return currentState
        val app = context.applicationContext
        val sock =
            runCatching { ServerSocket(DEFAULT_PORT) }.getOrNull()
                ?: runCatching { ServerSocket(0) }.getOrNull()
                ?: return LanSyncState(running = false)
        val port = sock.localPort
        val token = String.format(Locale.US, "%06d", SecureRandom().nextInt(1_000_000))
        val ip = detectLanIpv4() ?: "127.0.0.1"
        val url = "http://$ip:$port"

        serverSocket = sock
        lastActivityMs = System.currentTimeMillis()
        running.set(true)
        currentState = LanSyncState(running = true, url = url, token = token)

        Thread(
            {
                try {
                    sock.soTimeout = 10_000
                    while (running.get()) {
                        if (System.currentTimeMillis() - lastActivityMs > IDLE_TIMEOUT_MS) {
                            stop()
                            break
                        }
                        val client =
                            try {
                                sock.accept()
                            } catch (_: java.net.SocketTimeoutException) {
                                continue
                            } catch (_: Exception) {
                                break
                            }
                        Thread({ handleClient(app, client, token) }, "vw-lan-req").start()
                    }
                } finally {
                    stop()
                }
            },
            "vw-lan-server",
        ).apply { isDaemon = true }.start()
        return currentState
    }

    fun stop() {
        running.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
        currentState = LanSyncState(running = false)
    }

    private fun handleClient(context: Context, socket: Socket, expectedToken: String) {
        socket.use { s ->
            runCatching {
                s.soTimeout = 5_000
                val input = BufferedInputStream(s.getInputStream())
                val out = s.getOutputStream()

                val requestLine = readLine(input) ?: return
                val parts = requestLine.split(' ')
                if (parts.size < 2) return
                val method = parts[0].uppercase(Locale.US)
                val path = parts[1].substringBefore('?')

                val headers = LinkedHashMap<String, String>()
                while (true) {
                    val line = readLine(input) ?: break
                    if (line.isEmpty()) break
                    val colon = line.indexOf(':')
                    if (colon > 0) {
                        headers[line.substring(0, colon).trim().lowercase(Locale.US)] = line.substring(colon + 1).trim()
                    }
                }

                if (method == "OPTIONS") {
                    writeHttp(out, 204, "No Content", "")
                    return
                }

                if (method == "GET" && path == "/health") {
                    lastActivityMs = System.currentTimeMillis()
                    val placed = AlloyApp.of(context).repository.listPlacedWidgets().size
                    val body = JSONObject().put("ok", true).put("app", "alloy").put("placed", placed).toString()
                    writeHttp(out, 200, "OK", body)
                    return
                }

                if (method == "POST" && path == "/push") {
                    val supplied = headers["x-alloy-token"] ?: headers["x-vidgets-token"].orEmpty()
                    if (supplied != expectedToken) {
                        writeHttp(out, 401, "Unauthorized", """{"ok":false,"error":"invalid_token"}""")
                        return
                    }
                    val contentLen = headers["content-length"]?.toIntOrNull() ?: 0
                    if (contentLen <= 0 || contentLen > VWGT_MAX_JSON_WITH_FONTS_BYTES) {
                        writeHttp(out, 413, "Payload Too Large", """{"ok":false,"error":"invalid_size"}""")
                        return
                    }
                    val bodyBytes = readExact(input, contentLen) ?: run {
                        writeHttp(out, 400, "Bad Request", """{"ok":false,"error":"truncated_body"}""")
                        return
                    }
                    val raw = String(bodyBytes, Charsets.UTF_8)
                    val decoded = WidgetCodec.decodeAny(raw)
                    if (decoded !is CodecResult.Ok) {
                        val reason = (decoded as? CodecResult.Error)?.reason ?: "invalid_widget"
                        writeHttp(out, 400, "Bad Request", JSONObject().put("ok", false).put("error", reason).toString())
                        return
                    }
                    val doc = decoded.value
                    lastActivityMs = System.currentTimeMillis()
                    val targetSlot = (headers["x-alloy-slot"] ?: headers["x-vidgets-slot"])?.toIntOrNull()
                    val appliedTo = applyLivePush(context, doc, targetSlot)
                    currentState =
                        currentState.copy(
                            lastPushName = doc.name,
                            pushCount = currentState.pushCount + 1,
                        )
                    onDocPushedListener?.invoke(doc)
                    val resp =
                        JSONObject()
                            .put("ok", true)
                            .put("name", doc.name)
                            .put("appliedTo", appliedTo)
                            .toString()
                    writeHttp(out, 200, "OK", resp)
                    return
                }

                writeHttp(out, 404, "Not Found", """{"ok":false,"error":"not_found"}""")
            }
        }
    }

    private fun applyLivePush(context: Context, doc: WidgetDocument, targetWidgetId: Int?): String {
        val repo = AlloyApp.of(context).repository
        repo.savePreset(doc)
        if (doc.kind == DocumentKind.WALLPAPER) {
            repo.saveActiveWallpaper(doc)
            VulcanWallpaperService.notifyWallpaperUpdated(context)
            return "wallpaper"
        }
        val placed = repo.listPlacedWidgets()
        val chosen =
            (targetWidgetId?.let { tid -> placed.firstOrNull { it.appWidgetId == tid } })
                ?: placed.firstOrNull { it.document.id == doc.id }
                ?: placed.lastOrNull()
        if (chosen != null) {
            repo.savePlacedWidget(chosen.appWidgetId, doc, chosen.widthDp, chosen.heightDp)
            BaseVulcanWidgetProvider.pushWidget(context, chosen.appWidgetId)
            return "widget#${chosen.appWidgetId}"
        }
        return "saved"
    }

    private fun readLine(input: BufferedInputStream): String? {
        val out = ByteArrayOutputStream(128)
        while (true) {
            val b = input.read()
            if (b == -1) return if (out.size() == 0) null else out.toString(Charsets.UTF_8.name())
            if (b == '\n'.code) break
            if (b != '\r'.code) out.write(b)
            if (out.size() > 4096) break
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun readExact(input: BufferedInputStream, count: Int): ByteArray? {
        val buf = ByteArray(count)
        var off = 0
        while (off < count) {
            val n = input.read(buf, off, count - off)
            if (n <= 0) return null
            off += n
        }
        return buf
    }

    private fun writeHttp(out: OutputStream, code: Int, status: String, jsonBody: String) {
        val bodyBytes = jsonBody.toByteArray(Charsets.UTF_8)
        val sb =
            StringBuilder()
                .append("HTTP/1.1 ").append(code).append(' ').append(status).append("\r\n")
                .append("Content-Type: application/json; charset=utf-8\r\n")
                .append("Content-Length: ").append(bodyBytes.size).append("\r\n")
                .append("Access-Control-Allow-Origin: *\r\n")
                .append("Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n")
                .append("Access-Control-Allow-Headers: Content-Type, X-Alloy-Token, X-Alloy-Slot, X-Vidgets-Token, X-Vidgets-Slot\r\n")
                .append("Connection: close\r\n\r\n")
        out.write(sb.toString().toByteArray(Charsets.US_ASCII))
        if (bodyBytes.isNotEmpty()) out.write(bodyBytes)
        out.flush()
    }

    private fun detectLanIpv4(): String? =
        runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return null
            while (ifaces.hasMoreElements()) {
                val iface = ifaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        return addr.hostAddress
                    }
                }
            }
            null
        }.getOrNull()
}
