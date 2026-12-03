package com.anilili.data.party

import com.anilili.data.AppGraph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.EOFException
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.random.Random

enum class WatchPartyRole { NONE, HOST, GUEST }

@Serializable
data class WatchPartyFrame(
    val type: String,
    val roomCode: String = "",
    val positionMs: Long = 0L,
    val playing: Boolean = false,
    val emoji: String = "",
)

sealed interface WatchPartySyncEvent {
    data class Playback(val playing: Boolean, val positionMs: Long) : WatchPartySyncEvent
    data class Reaction(val emoji: String) : WatchPartySyncEvent
}

data class WatchPartyState(
    val role: WatchPartyRole = WatchPartyRole.NONE,
    val roomCode: String = "",
    val joinAddress: String = "",
    val peerCount: Int = 0,
    val connected: Boolean = false,
    val statusMessage: String = "",
)

/**
 * Coordinates Watch Party synced playback for Nix.
 *
 * Host mode runs a lightweight RFC-6455 WebSocket server over [ServerSocket] on the local network;
 * Guest mode connects via OkHttp [WebSocket] to any `ws://` or `wss://` host/relay address.
 */
object WatchPartyManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }

    private val _state = MutableStateFlow(WatchPartyState())
    val state = _state.asStateFlow()

    private val _events = MutableSharedFlow<WatchPartySyncEvent>(extraBufferCapacity = 32)
    val events = _events.asSharedFlow()

    private var serverSocket: ServerSocket? = null
    private val hostClients = CopyOnWriteArrayList<HostClient>()
    private var guestSocket: WebSocket? = null

    fun startHost(port: Int = 17945) {
        leave()
        val code = generateRoomCode()
        scope.launch {
            runCatching {
                val server = ServerSocket(port)
                serverSocket = server
                val ip = localIpv4Address() ?: "127.0.0.1"
                _state.value = WatchPartyState(
                    role = WatchPartyRole.HOST,
                    roomCode = code,
                    joinAddress = "ws://$ip:${server.localPort}",
                    peerCount = 0,
                    connected = true,
                    statusMessage = "Hosting room $code",
                )
                while (!server.isClosed) {
                    val socket = runCatching { server.accept() }.getOrNull() ?: break
                    scope.launch { handleIncomingClient(socket, code) }
                }
            }.onFailure { err ->
                _state.value = WatchPartyState(
                    statusMessage = "Could not start host: ${err.message ?: "port unavailable"}",
                )
            }
        }
    }

    fun join(addressInput: String, roomCodeInput: String = "") {
        leave()
        val normalizedUrl = normalizeWsUrl(addressInput)
        val trimmedCode = roomCodeInput.trim().uppercase()
        _state.value = WatchPartyState(
            role = WatchPartyRole.GUEST,
            roomCode = trimmedCode,
            joinAddress = normalizedUrl,
            connected = false,
            statusMessage = "Connecting to $normalizedUrl…",
        )
        val request = Request.Builder().url(normalizedUrl).build()
        guestSocket = AppGraph.httpClient.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    _state.update {
                        it.copy(
                            connected = true,
                            statusMessage = if (trimmedCode.isNotEmpty()) {
                                "Joined room $trimmedCode"
                            } else {
                                "Connected to Watch Party"
                            },
                        )
                    }
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    handleIncomingText(text, fromHost = true)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    _state.update {
                        it.copy(
                            connected = false,
                            statusMessage = "Disconnected: ${t.message ?: "connection failed"}",
                        )
                    }
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    _state.update {
                        it.copy(connected = false, statusMessage = "Watch Party ended")
                    }
                }
            },
        )
    }

    fun broadcastHostPlayback(playing: Boolean, positionMs: Long) {
        val current = _state.value
        if (current.role != WatchPartyRole.HOST || !current.connected) return
        val frame = WatchPartyFrame(
            type = if (playing) "play" else "pause",
            roomCode = current.roomCode,
            positionMs = positionMs.coerceAtLeast(0L),
            playing = playing,
        )
        sendFrame(frame)
    }

    fun sendReaction(emoji: String) {
        val current = _state.value
        if (current.role == WatchPartyRole.NONE || !current.connected) return
        val frame = WatchPartyFrame(
            type = "reaction",
            roomCode = current.roomCode,
            emoji = emoji,
        )
        sendFrame(frame)
        _events.tryEmit(WatchPartySyncEvent.Reaction(emoji))
    }

    fun leave() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        hostClients.forEach { runCatching { it.close() } }
        hostClients.clear()
        runCatching { guestSocket?.close(1000, "Left") }
        guestSocket = null
        _state.value = WatchPartyState()
    }

    private fun sendFrame(frame: WatchPartyFrame) {
        val payload = json.encodeToString(frame)
        when (_state.value.role) {
            WatchPartyRole.HOST -> {
                hostClients.forEach { client ->
                    if (!client.sendText(payload)) {
                        hostClients.remove(client)
                        _state.update { it.copy(peerCount = hostClients.size) }
                    }
                }
            }
            WatchPartyRole.GUEST -> {
                guestSocket?.send(payload)
            }
            WatchPartyRole.NONE -> Unit
        }
    }

    private fun handleIncomingText(text: String, fromHost: Boolean) {
        val frame = runCatching { json.decodeFromString<WatchPartyFrame>(text) }.getOrNull() ?: return
        val expectedRoom = _state.value.roomCode
        if (expectedRoom.isNotEmpty() && frame.roomCode.isNotEmpty() &&
            !frame.roomCode.equals(expectedRoom, ignoreCase = true)
        ) {
            return
        }
        when (frame.type) {
            "play", "pause", "seek", "heartbeat" -> {
                if (fromHost) {
                    _events.tryEmit(WatchPartySyncEvent.Playback(frame.playing, frame.positionMs))
                }
            }
            "reaction" -> {
                if (frame.emoji.isNotBlank()) {
                    _events.tryEmit(WatchPartySyncEvent.Reaction(frame.emoji))
                    if (_state.value.role == WatchPartyRole.HOST) {
                        sendFrame(frame)
                    }
                }
            }
        }
    }

    private fun handleIncomingClient(socket: Socket, roomCode: String) {
        val input = BufferedInputStream(socket.getInputStream())
        val output = BufferedOutputStream(socket.getOutputStream())
        val headers = readHttpHeaders(input)
        val wsKey = headers["sec-websocket-key"]
        if (wsKey == null) {
            runCatching { socket.close() }
            return
        }
        val acceptKey = computeWebSocketAccept(wsKey)
        val handshake = buildString {
            append("HTTP/1.1 101 Switching Protocols\r\n")
            append("Upgrade: websocket\r\n")
            append("Connection: Upgrade\r\n")
            append("Sec-WebSocket-Accept: $acceptKey\r\n\r\n")
        }
        output.write(handshake.toByteArray(Charsets.UTF_8))
        output.flush()

        val client = HostClient(socket, output)
        hostClients.add(client)
        _state.update { it.copy(peerCount = hostClients.size) }

        try {
            while (!socket.isClosed) {
                val msg = readWebSocketTextFrame(input) ?: break
                handleIncomingText(msg, fromHost = false)
            }
        } catch (_: Throwable) {
            // Client disconnected.
        } finally {
            hostClients.remove(client)
            runCatching { client.close() }
            _state.update { it.copy(peerCount = hostClients.size) }
        }
    }

    private class HostClient(
        private val socket: Socket,
        private val output: BufferedOutputStream,
    ) {
        @Synchronized
        fun sendText(text: String): Boolean = runCatching {
            val bytes = text.toByteArray(Charsets.UTF_8)
            output.write(0x81) // FIN + text frame
            when {
                bytes.size <= 125 -> output.write(bytes.size)
                bytes.size <= 65535 -> {
                    output.write(126)
                    output.write((bytes.size shr 8) and 0xFF)
                    output.write(bytes.size and 0xFF)
                }
                else -> return false
            }
            output.write(bytes)
            output.flush()
            true
        }.getOrDefault(false)

        fun close() {
            runCatching { socket.close() }
        }
    }

    private fun readHttpHeaders(input: BufferedInputStream): Map<String, String> {
        val headers = HashMap<String, String>()
        val sb = StringBuilder()
        while (true) {
            val b = input.read()
            if (b == -1) break
            sb.append(b.toChar())
            if (sb.endsWith("\r\n\r\n")) break
        }
        sb.toString().lines().forEach { line ->
            val idx = line.indexOf(':')
            if (idx > 0) {
                headers[line.substring(0, idx).trim().lowercase()] = line.substring(idx + 1).trim()
            }
        }
        return headers
    }

    private fun readWebSocketTextFrame(input: BufferedInputStream): String? {
        val b1 = input.read()
        if (b1 == -1) return null
        val opcode = b1 and 0x0F
        if (opcode == 0x8) return null // Close frame
        val b2 = input.read()
        if (b2 == -1) return null
        val masked = (b2 and 0x80) != 0
        var length = (b2 and 0x7F).toLong()
        if (length == 126L) {
            val hi = input.read()
            val lo = input.read()
            if (hi == -1 || lo == -1) return null
            length = ((hi shl 8) or lo).toLong()
        } else if (length == 127L) {
            length = 0L
            repeat(8) {
                val next = input.read()
                if (next == -1) return null
                length = (length shl 8) or next.toLong()
            }
        }
        val mask = if (masked) ByteArray(4) { input.read().also { if (it == -1) throw EOFException() }.toByte() } else null
        val payload = ByteArray(length.toInt())
        var read = 0
        while (read < payload.size) {
            val n = input.read(payload, read, payload.size - read)
            if (n <= 0) return null
            read += n
        }
        if (mask != null) {
            for (i in payload.indices) {
                payload[i] = (payload[i].toInt() xor mask[i % 4].toInt()).toByte()
            }
        }
        return String(payload, Charsets.UTF_8)
    }

    private fun computeWebSocketAccept(key: String): String {
        val concat = key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
        val hash = MessageDigest.getInstance("SHA-1").digest(concat.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(hash)
    }

    private fun normalizeWsUrl(raw: String): String {
        val trimmed = raw.trim()
        return when {
            trimmed.startsWith("ws://", ignoreCase = true) ||
                trimmed.startsWith("wss://", ignoreCase = true) -> trimmed
            ':' in trimmed -> "ws://$trimmed"
            else -> "ws://$trimmed:17945"
        }
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(chars[Random.nextInt(chars.length)]) }
        }
    }

    private fun localIpv4Address(): String? = runCatching {
        NetworkInterface.getNetworkInterfaces()?.toList()
            ?.asSequence()
            ?.filter { it.isUp && !it.isLoopback }
            ?.flatMap { it.inetAddresses.toList().asSequence() }
            ?.filterIsInstance<Inet4Address>()
            ?.firstOrNull { !it.isLoopbackAddress }
            ?.hostAddress
    }.getOrNull()
}
