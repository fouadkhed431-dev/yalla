package com.yalla.games.network

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.MediaType.Companion.toMediaType
import org.json.JSONObject
import java.io.Closeable
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit.MILLISECONDS
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicBoolean as AtomicFlag

/**
 * Internet relay transport. This is deliberately separate from LocalRoomNetwork:
 * local Wi-Fi remains available without internet, while this transport works
 * across NATs and unrelated networks through the Cloudflare room relay.
 *
 * The game host remains authoritative. Packets use the same senderId/type/payload
 * envelope as the local TCP transport. Host-only private packets may include targetId.
 */
class RelayRoomNetwork(
    context: Context,
    private val listener: Listener,
    private val baseUrl: String
) : Closeable {
    interface Listener {
        fun onConnected(isHost: Boolean) {}
        fun onPacket(senderId: String, type: String, payload: String) {}
        fun onDisconnected(reason: String) {}
        fun onClientDisconnected(clientId: String) {}
        fun onError(message: String) {}
        fun onRoomReady(roomCode: String, joinUrl: String, isHost: Boolean) {}
    }

    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("yalla_relay_identity", Context.MODE_PRIVATE)
    private val playerId = prefs.getString("player_id", null) ?: UUID.randomUUID().toString().also {
        prefs.edit().putString("player_id", it).apply()
    }
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
    private val executor: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor()
    private val reconnectAttempts = AtomicInteger(0)
    private val reconnectPending = AtomicFlag(false)
    private val closed = AtomicBoolean(false)
    private val connectedPlayers = ConcurrentHashMap.newKeySet<String>()
    @Volatile private var socket: WebSocket? = null
    @Volatile private var roomCode: String? = null
    @Volatile private var accessToken: String? = null
    @Volatile private var hosting = false
    @Volatile private var pendingJoinUrl = ""
    @Volatile private var roomReadyDelivered = false

    fun createRoom(game: String, maxPlayers: Int) {
        require(game.isNotBlank() && maxPlayers in 2..10)
        executor.execute {
            try {
                val response = post("/v1/rooms", JSONObject().put("game", game).put("maxPlayers", maxPlayers))
                roomCode = response.getString("roomCode")
                accessToken = response.getString("token")
                hosting = true
                pendingJoinUrl = response.optString("joinUrl")
                roomReadyDelivered = false
                connectSocket()
            } catch (e: Exception) {
                listener.onError("تعذر إنشاء الغرفة عبر الإنترنت: ${e.message ?: "network error"}")
            }
        }
    }

    fun joinRoom(code: String, game: String) {
        val normalized = code.trim().uppercase()
        require(normalized.matches(Regex("[A-Z0-9]{6}"))) { "رمز الغرفة غير صحيح" }
        executor.execute {
            try {
                roomCode = normalized
                val response = post("/v1/rooms/$normalized/join",
                    JSONObject().put("game", game).put("playerId", playerId))
                accessToken = response.getString("token")
                hosting = false
                pendingJoinUrl = ""
                roomReadyDelivered = false
                connectSocket()
            } catch (e: Exception) {
                listener.onError("تعذر الانضمام للغرفة: ${e.message ?: "network error"}")
            }
        }
    }

    private fun post(path: String, body: JSONObject): JSONObject {
        val request = Request.Builder().url(baseUrl.trimEnd('/') + path)
            .post(okhttp3.RequestBody.create(JSON, body.toString().toByteArray(Charsets.UTF_8))).build()
        http.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IllegalStateException(
                when (response.code) {
                    404 -> "الغرفة غير موجودة أو انتهت صلاحيتها"
                    409 -> if (text.contains("room_full")) "الغرفة مكتملة" else "اللعبة لا تطابق الغرفة أو تعذر الانضمام"
                    else -> "خادم الغرف أعاد الخطأ ${response.code}"
                }
            )
            return JSONObject(text)
        }
    }

    private fun connectSocket() {
        val code = roomCode ?: throw IllegalStateException("Missing room code")
        val token = accessToken ?: throw IllegalStateException("Missing access token")
        val wsBase = baseUrl.trimEnd('/').replaceFirst("https://", "wss://").replaceFirst("http://", "ws://")
        val request = Request.Builder().url("$wsBase/v1/rooms/$code/ws?token=$token").build()
        socket = http.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (closed.get()) { webSocket.close(1000, "closed"); return }
                reconnectAttempts.set(0)
                reconnectPending.set(false)
                listener.onConnected(hosting)
                // Explicit client handshake: the host also receives a join request from
                // the player socket, in addition to the relay's server-side presence event.
                // The game host handles duplicate join notifications idempotently.
                if (!hosting) {
                    webSocket.send(JSONObject()
                        .put("type", "join")
                        .put("payload", JSONObject().put("playerId", playerId).toString())
                        .toString())
                }
                if (!roomReadyDelivered) {
                    roomReadyDelivered = true
                    listener.onRoomReady(roomCode.orEmpty(), pendingJoinUrl, hosting)
                }
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val packet = JSONObject(text)
                    val type = packet.optString("type")
                    if (type == "presence") {
                        val presence = JSONObject(packet.optString("payload", "{}"))
                        val id = presence.optString("playerId")
                        if (id.isNotBlank() && id != playerId && id != "host") {
                            if (presence.optBoolean("connected")) connectedPlayers.add(id)
                            else if (connectedPlayers.remove(id)) listener.onClientDisconnected(id)
                        }
                        return
                    }
                    listener.onPacket(packet.optString("senderId"), type, packet.optString("payload"))
                } catch (e: Exception) {
                    listener.onError("وصلت رسالة غير صالحة من خادم الغرفة")
                }
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (!closed.get()) {
                    listener.onDisconnected("انقطع اتصال الإنترنت بالغرفة؛ نحاول استعادته تلقائيًا")
                    scheduleReconnect()
                }
            }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (!closed.get()) {
                    listener.onDisconnected("أُغلق اتصال الغرفة؛ نحاول استعادته تلقائيًا")
                    scheduleReconnect()
                }
            }
        })
    }


    private fun scheduleReconnect() {
        if (closed.get() || !reconnectPending.compareAndSet(false, true)) return
        val attempt = reconnectAttempts.incrementAndGet()
        if (attempt > 5) {
            reconnectPending.set(false)
            listener.onError("تعذرت استعادة الاتصال تلقائيًا. أعد الانضمام باستخدام رمز الغرفة.")
            return
        }
        val delay = (1_000L shl (attempt - 1).coerceAtMost(3)).coerceAtMost(8_000L)
        executor.schedule({
            reconnectPending.set(false)
            if (!closed.get() && roomCode != null && accessToken != null) {
                try { connectSocket() } catch (_: Exception) { scheduleReconnect() }
            }
        }, delay, MILLISECONDS)
    }

    fun send(type: String, payload: String) = sendPacket(type, payload, null)
    fun broadcast(type: String, payload: String) = sendPacket(type, payload, null)

    fun sendToClient(clientId: String, type: String, payload: String) {
        if (!hosting) { listener.onError("الإرسال الخاص متاح للمضيف فقط"); return }
        sendPacket(type, payload, clientId)
    }

    private fun sendPacket(type: String, payload: String, targetId: String?) {
        if (type.isBlank() || type.length > 40 || payload.length > 65_536) {
            listener.onError("حجم أو نوع الرسالة غير صالح")
            return
        }
        val packet = JSONObject().put("type", type).put("payload", payload)
        if (targetId != null) packet.put("targetId", targetId)
        if (socket?.send(packet.toString()) != true) listener.onError("لا يوجد اتصال نشط بخادم الغرفة")
    }

    fun connectedClientIds(): Set<String> = connectedPlayers.toSet()
    fun currentRoomCode(): String? = roomCode

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        socket?.close(1000, "screen closed")
        socket = null
        executor.shutdownNow()
        connectedPlayers.clear()
    }

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()
    }
}
