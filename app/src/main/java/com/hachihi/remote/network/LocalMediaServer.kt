package com.hachihi.remote.network

import android.content.Context
import android.net.Uri
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * Minimal HTTP/1.1 LAN media server with byte-range support so Google Cast TVs can stream
 * local files selected via Android's Photo/Document Picker directly from the phone.
 */
class LocalMediaServer(private val context: Context) {

    data class ServedEntry(
        val uri: Uri,
        val mimeType: String,
        val isVttBytes: ByteArray? = null
    )

    private val entries = ConcurrentHashMap<String, ServedEntry>()
    private val pool = Executors.newCachedThreadPool()
    private var serverSocket: ServerSocket? = null
    private val rng = SecureRandom()

    val port: Int
        get() = serverSocket?.localPort ?: 0

    @Synchronized
    fun ensureStarted(): Int {
        val current = serverSocket
        if (current != null && !current.isClosed) return current.localPort
        val ss = ServerSocket(0)
        serverSocket = ss
        pool.execute { acceptLoop(ss) }
        return ss.localPort
    }

    fun registerUri(uri: Uri, mimeType: String): String {
        val token = randomToken()
        entries[token] = ServedEntry(uri, mimeType)
        return token
    }

    fun registerVttBytes(bytes: ByteArray): String {
        val token = randomToken() + ".vtt"
        entries[token] = ServedEntry(Uri.EMPTY, "text/vtt; charset=utf-8", isVttBytes = bytes)
        return token
    }

    fun registerPngBytes(bytes: ByteArray): String {
        val token = randomToken() + ".png"
        entries[token] = ServedEntry(Uri.EMPTY, "image/png", isVttBytes = bytes)
        return token
    }

    fun clear() {
        entries.clear()
    }

    fun stop() {
        try { serverSocket?.close() } catch (_: Exception) {}
        serverSocket = null
        entries.clear()
    }

    private fun randomToken(): String {
        val b = ByteArray(16)
        rng.nextBytes(b)
        return b.joinToString("") { "%02x".format(it) }
    }

    private fun acceptLoop(ss: ServerSocket) {
        while (!ss.isClosed) {
            try {
                val client = ss.accept()
                pool.execute { handleClient(client) }
            } catch (_: Exception) {
                break
            }
        }
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            try {
                s.soTimeout = 15_000
                val reader = BufferedReader(InputStreamReader(s.getInputStream(), Charsets.ISO_8859_1))
                val requestLine = reader.readLine() ?: return
                val parts = requestLine.split(" ")
                if (parts.size < 2) return
                val method = parts[0]
                val path = parts[1].substringBefore('?')
                if (method != "GET" && method != "HEAD") {
                    writeSimpleResponse(s.getOutputStream(), "405 Method Not Allowed", "text/plain", ByteArray(0))
                    return
                }
                var rangeHeader: String? = null
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isEmpty()) break
                    if (line.startsWith("Range:", ignoreCase = true)) {
                        rangeHeader = line.substringAfter(':').trim()
                    }
                }
                val token = path.removePrefix("/media/")
                val entry = entries[token]
                val out = s.getOutputStream()
                if (entry == null) {
                    writeSimpleResponse(out, "404 Not Found", "text/plain", "Not found".toByteArray())
                    return
                }

                if (entry.isVttBytes != null) {
                    val bytes = entry.isVttBytes
                    writeSimpleResponse(out, "200 OK", entry.mimeType, if (method == "HEAD") ByteArray(0) else bytes, bytes.size.toLong())
                    return
                }

                val resolver = context.contentResolver
                val totalSize = try {
                    resolver.openAssetFileDescriptor(entry.uri, "r")?.use { it.length } ?: -1L
                } catch (_: Exception) { -1L }

                if (totalSize > 0 && rangeHeader != null && rangeHeader.startsWith("bytes=")) {
                    val spec = rangeHeader.removePrefix("bytes=").substringBefore(',')
                    val startStr = spec.substringBefore('-')
                    val endStr = spec.substringAfter('-', "")
                    val start = startStr.toLongOrNull() ?: 0L
                    val end = (if (endStr.isNotEmpty()) endStr.toLongOrNull() else null)?.coerceAtMost(totalSize - 1) ?: (totalSize - 1)
                    if (start in 0..end && end < totalSize) {
                        val len = end - start + 1
                        val headers = buildString {
                            append("HTTP/1.1 206 Partial Content\r\n")
                            append("Content-Type: ${entry.mimeType}\r\n")
                            append("Accept-Ranges: bytes\r\n")
                            append("Access-Control-Allow-Origin: *\r\n")
                            append("Content-Range: bytes $start-$end/$totalSize\r\n")
                            append("Content-Length: $len\r\n")
                            append("Connection: close\r\n\r\n")
                        }
                        out.write(headers.toByteArray(Charsets.ISO_8859_1))
                        if (method == "GET") {
                            resolver.openInputStream(entry.uri)?.use { input ->
                                skipFully(input, start)
                                copyBytes(input, out, len)
                            }
                        }
                        out.flush()
                        return
                    }
                }

                val headers = buildString {
                    append("HTTP/1.1 200 OK\r\n")
                    append("Content-Type: ${entry.mimeType}\r\n")
                    append("Accept-Ranges: bytes\r\n")
                    append("Access-Control-Allow-Origin: *\r\n")
                    if (totalSize >= 0) append("Content-Length: $totalSize\r\n")
                    append("Connection: close\r\n\r\n")
                }
                out.write(headers.toByteArray(Charsets.ISO_8859_1))
                if (method == "GET") {
                    resolver.openInputStream(entry.uri)?.use { input ->
                        copyBytes(input, out, Long.MAX_VALUE)
                    }
                }
                out.flush()
            } catch (_: Exception) {
                // Client disconnected early
            }
        }
    }

    private fun writeSimpleResponse(
        out: OutputStream,
        status: String,
        contentType: String,
        body: ByteArray,
        declaredLength: Long = body.size.toLong()
    ) {
        val headers = "HTTP/1.1 $status\r\n" +
            "Content-Type: $contentType\r\n" +
            "Access-Control-Allow-Origin: *\r\n" +
            "Content-Length: $declaredLength\r\n" +
            "Connection: close\r\n\r\n"
        out.write(headers.toByteArray(Charsets.ISO_8859_1))
        if (body.isNotEmpty()) out.write(body)
        out.flush()
    }

    private fun skipFully(input: java.io.InputStream, count: Long) {
        var remaining = count
        while (remaining > 0) {
            val skipped = input.skip(remaining)
            if (skipped <= 0) {
                if (input.read() == -1) break
                remaining--
            } else {
                remaining -= skipped
            }
        }
    }

    private fun copyBytes(input: java.io.InputStream, out: OutputStream, maxBytes: Long) {
        val buf = ByteArray(16_384)
        var remaining = maxBytes
        while (remaining > 0) {
            val toRead = minOf(buf.size.toLong(), remaining).toInt()
            val n = input.read(buf, 0, toRead)
            if (n <= 0) break
            out.write(buf, 0, n)
            if (remaining != Long.MAX_VALUE) remaining -= n
        }
    }
}
