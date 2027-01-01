package com.example.localserver

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.core.LocalServerStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Servidor HTTP/1.1 embebido en Kotlin puro (sin dependencias externas).
 * Sirve archivos locales (content://) al Chromecast con soporte completo de:
 * - Peticiones GET, HEAD y OPTIONS (CORS)
 * - Byte Ranges (206 Partial Content) para adelantar/retroceder vídeo y audio
 * - Detección automática de la IP LAN Wi-Fi del teléfono
 */
class LocalMediaHttpServer(
    private val context: Context,
    val registry: LocalMediaRegistry
) {
    private val tag = "LocalMediaHttpServer"
    private val isRunning = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null
    private val clientPool = Executors.newCachedThreadPool()

    private val _status = MutableStateFlow(LocalServerStatus())
    val status: StateFlow<LocalServerStatus> = _status.asStateFlow()

    @Synchronized
    fun ensureStarted(): Result<LocalServerStatus> {
        if (isRunning.get() && serverSocket != null && !serverSocket!!.isClosed) {
            val refreshedIp = findLocalIpv4Address()
            val port = serverSocket!!.localPort
            val updated = _status.value.copy(
                isRunning = true,
                ipAddress = refreshedIp,
                port = port,
                baseUrl = refreshedIp?.let { "http://$it:$port" },
                servedFilesCount = registry.count(),
                error = if (refreshedIp == null) "Sin IP Wi-Fi local disponible" else null
            )
            _status.value = updated
            return Result.success(updated)
        }

        return runCatching {
            val socket = bindAvailablePort()
            serverSocket = socket
            isRunning.set(true)

            acceptThread = Thread({
                while (isRunning.get()) {
                    try {
                        val client = socket.accept()
                        clientPool.execute { handleClient(client) }
                    } catch (e: SocketException) {
                        if (isRunning.get()) {
                            Log.w(tag, "Accept socket interrupted: ${e.message}")
                        }
                        break
                    } catch (t: Throwable) {
                        Log.e(tag, "Error accepting client", t)
                    }
                }
            }, "CastDeck-HttpServer").apply {
                isDaemon = true
                start()
            }

            val ip = findLocalIpv4Address()
            val port = socket.localPort
            val newStatus = LocalServerStatus(
                isRunning = true,
                ipAddress = ip,
                port = port,
                baseUrl = ip?.let { "http://$it:$port" },
                servedFilesCount = registry.count(),
                error = if (ip == null) "Conéctate a una red Wi-Fi para compartir archivos locales." else null
            )
            _status.value = newStatus
            newStatus
        }.onFailure { err ->
            _status.value = LocalServerStatus(
                isRunning = false,
                error = err.message ?: "Error iniciando servidor HTTP"
            )
        }
    }

    /**
     * Registra una URI local, garantiza que el servidor está activo y devuelve la URL HTTP LAN.
     */
    fun serveFile(file: RegisteredLocalFile): Result<String> {
        val started = ensureStarted().getOrElse { return Result.failure(it) }
        val baseUrl = started.baseUrl
            ?: return Result.failure(
                IllegalStateException("Conéctate a una red Wi-Fi local para obtener la dirección IP.")
            )
        val encodedName = runCatching {
            URLEncoder.encode(file.fileName, "UTF-8").replace("+", "%20")
        }.getOrDefault("media")
        _status.value = started.copy(servedFilesCount = registry.count())
        return Result.success("$baseUrl/media/${file.token}/$encodedName")
    }

    fun refreshStats() {
        val current = _status.value
        val ip = findLocalIpv4Address()
        _status.value = current.copy(
            ipAddress = ip,
            baseUrl = if (current.isRunning && ip != null && current.port > 0) "http://$ip:${current.port}" else null,
            servedFilesCount = registry.count()
        )
    }

    @Synchronized
    fun stop() {
        isRunning.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptThread = null
        registry.clear()
        _status.value = LocalServerStatus(isRunning = false, servedFilesCount = 0)
    }

    private fun bindAvailablePort(): ServerSocket {
        val candidatePorts = listOf(8089, 8090, 8091, 0)
        var lastError: Throwable? = null
        for (port in candidatePorts) {
            try {
                return ServerSocket(port).apply { reuseAddress = true }
            } catch (t: Throwable) {
                lastError = t
            }
        }
        throw lastError ?: IllegalStateException("No se pudo abrir ningún puerto local.")
    }

    private fun handleClient(socket: Socket) {
        socket.use { client ->
            try {
                client.soTimeout = 30_000
                val reader = BufferedReader(InputStreamReader(client.getInputStream()))
                val output = BufferedOutputStream(client.getOutputStream())

                val requestLine = reader.readLine() ?: return
                val parts = requestLine.split(" ")
                if (parts.size < 2) {
                    sendSimpleResponse(output, 400, "Bad Request", "text/plain", "Petición inválida")
                    return
                }
                val method = parts[0].uppercase(Locale.ROOT)
                val rawPath = parts[1].substringBefore('?')

                val headers = mutableMapOf<String, String>()
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isEmpty()) break
                    val colon = line.indexOf(':')
                    if (colon > 0) {
                        val key = line.substring(0, colon).trim().lowercase(Locale.ROOT)
                        val value = line.substring(colon + 1).trim()
                        headers[key] = value
                    }
                }

                if (method == "OPTIONS") {
                    writeCorsOptions(output)
                    return
                }

                if (rawPath == "/health") {
                    sendSimpleResponse(output, 200, "OK", "text/plain", "CastDeck OK")
                    return
                }

                if (!rawPath.startsWith("/media/")) {
                    sendSimpleResponse(output, 404, "Not Found", "text/plain", "No encontrado")
                    return
                }

                val token = rawPath.removePrefix("/media/").substringBefore('/')
                val file = registry.get(token)
                if (file == null) {
                    sendSimpleResponse(output, 404, "Not Found", "text/plain", "Archivo no disponible")
                    return
                }

                streamRegisteredFile(
                    output = output,
                    file = file,
                    method = method,
                    rangeHeader = headers["range"]
                )
            } catch (_: SocketException) {
                // El Chromecast cerró la conexión al hacer seek o parar; comportamiento normal.
            } catch (t: Throwable) {
                Log.w(tag, "Client stream error: ${t.message}")
            }
        }
    }

    private fun streamRegisteredFile(
        output: BufferedOutputStream,
        file: RegisteredLocalFile,
        method: String,
        rangeHeader: String?
    ) {
        val resolver = context.contentResolver
        val afd = runCatching { resolver.openAssetFileDescriptor(file.uri, "r") }.getOrNull()
        val totalLength = when {
            afd != null && afd.length >= 0L -> afd.length
            file.sizeBytes >= 0L -> file.sizeBytes
            else -> -1L
        }

        val parsedRange = if (totalLength > 0L && !rangeHeader.isNullOrBlank()) {
            parseRangeHeader(rangeHeader, totalLength)
        } else {
            null
        }

        if (rangeHeader != null && totalLength > 0L && parsedRange == null) {
            afd?.close()
            val header = buildString {
                append("HTTP/1.1 416 Range Not Satisfiable\r\n")
                append("Content-Range: bytes */$totalLength\r\n")
                append("Access-Control-Allow-Origin: *\r\n")
                append("Connection: close\r\n\r\n")
            }
            output.write(header.toByteArray(Charsets.UTF_8))
            output.flush()
            return
        }

        val startByte = parsedRange?.first ?: 0L
        val endByte = parsedRange?.second ?: if (totalLength > 0L) totalLength - 1L else -1L
        val contentLength = if (totalLength > 0L && endByte >= startByte) endByte - startByte + 1L else -1L
        val isPartial = parsedRange != null && totalLength > 0L

        val responseHeaders = buildString {
            if (isPartial) {
                append("HTTP/1.1 206 Partial Content\r\n")
                append("Content-Range: bytes $startByte-$endByte/$totalLength\r\n")
            } else {
                append("HTTP/1.1 200 OK\r\n")
            }
            append("Content-Type: ${file.mimeType}\r\n")
            append("Accept-Ranges: bytes\r\n")
            if (contentLength >= 0L) {
                append("Content-Length: $contentLength\r\n")
            }
            append("Cache-Control: no-store\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Access-Control-Allow-Methods: GET, HEAD, OPTIONS\r\n")
            append("Access-Control-Allow-Headers: Range, Content-Type\r\n")
            append("Connection: close\r\n\r\n")
        }

        output.write(responseHeaders.toByteArray(Charsets.UTF_8))
        output.flush()

        if (method == "HEAD") {
            afd?.close()
            return
        }

        val inputStream = try {
            afd?.createInputStream() ?: resolver.openInputStream(file.uri)
        } catch (t: Throwable) {
            afd?.close()
            throw t
        } ?: return

        inputStream.use { rawIn ->
            BufferedInputStream(rawIn, 64 * 1024).use { input ->
                if (startByte > 0L) {
                    skipFully(input, startByte)
                }
                val buffer = ByteArray(64 * 1024)
                var remaining = contentLength
                while (true) {
                    val maxRead = if (remaining >= 0L) {
                        minOf(buffer.size.toLong(), remaining).toInt()
                    } else {
                        buffer.size
                    }
                    if (maxRead <= 0) break
                    val read = input.read(buffer, 0, maxRead)
                    if (read == -1) break
                    output.write(buffer, 0, read)
                    if (remaining >= 0L) remaining -= read
                }
                output.flush()
            }
        }
    }

    private fun skipFully(input: BufferedInputStream, bytesToSkip: Long) {
        var remaining = bytesToSkip
        val discard = ByteArray(16 * 1024)
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                val read = input.read(discard, 0, minOf(discard.size.toLong(), remaining).toInt())
                if (read == -1) break
                remaining -= read
            }
        }
    }

    private fun parseRangeHeader(header: String, totalLength: Long): Pair<Long, Long>? {
        val value = header.trim()
        if (!value.startsWith("bytes=", ignoreCase = true)) return null
        val rangePart = value.substring(6).substringBefore(',').trim()
        val dash = rangePart.indexOf('-')
        if (dash < 0) return null

        val startStr = rangePart.substring(0, dash).trim()
        val endStr = rangePart.substring(dash + 1).trim()

        return try {
            when {
                startStr.isEmpty() && endStr.isNotEmpty() -> {
                    val suffix = endStr.toLong()
                    if (suffix <= 0L) return null
                    val start = (totalLength - suffix).coerceAtLeast(0L)
                    start to (totalLength - 1L)
                }
                startStr.isNotEmpty() && endStr.isEmpty() -> {
                    val start = startStr.toLong()
                    if (start !in 0 until totalLength) return null
                    start to (totalLength - 1L)
                }
                startStr.isNotEmpty() && endStr.isNotEmpty() -> {
                    val start = startStr.toLong()
                    val end = endStr.toLong().coerceAtMost(totalLength - 1L)
                    if (start !in 0 until totalLength || end < start) return null
                    start to end
                }
                else -> null
            }
        } catch (_: NumberFormatException) {
            null
        }
    }

    private fun writeCorsOptions(output: BufferedOutputStream) {
        val header = buildString {
            append("HTTP/1.1 204 No Content\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Access-Control-Allow-Methods: GET, HEAD, OPTIONS\r\n")
            append("Access-Control-Allow-Headers: Range, Content-Type\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(header.toByteArray(Charsets.UTF_8))
        output.flush()
    }

    private fun sendSimpleResponse(
        output: BufferedOutputStream,
        code: Int,
        reason: String,
        contentType: String,
        body: String
    ) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val header = buildString {
            append("HTTP/1.1 $code $reason\r\n")
            append("Content-Type: $contentType; charset=utf-8\r\n")
            append("Content-Length: ${bytes.size}\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(header.toByteArray(Charsets.UTF_8))
        output.write(bytes)
        output.flush()
    }

    fun findLocalIpv4Address(): String? {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            val candidates = mutableListOf<Pair<Int, String>>()
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
                val priority = when {
                    iface.name.startsWith("wlan", true) -> 0
                    iface.name.startsWith("eth", true) -> 1
                    iface.name.startsWith("ap", true) -> 2
                    else -> 3
                }
                for (addr in iface.inetAddresses.toList()) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val host = addr.hostAddress ?: continue
                        val siteBonus = if (addr.isSiteLocalAddress) 0 else 10
                        candidates.add((priority + siteBonus) to host)
                    }
                }
            }
            candidates.minByOrNull { it.first }?.second
        }.getOrNull()
    }

    /** Utilidad para verificar rápido si una URI sigue accesible. */
    fun canOpenUri(uri: Uri): Boolean {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { true } ?: false
        }.getOrDefault(false)
    }
}
