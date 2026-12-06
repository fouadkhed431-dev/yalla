package com.yalla.games.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.Closeable
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Local Wi-Fi / hotspot transport for Yalla rooms.
 *
 * The host is authoritative: game modules validate actions on the host and
 * broadcast resulting state packets to every connected phone.
 * This class only transports packets; it never decides game rules.
 */
class LocalRoomNetwork(
    context: Context,
    private val listener: Listener
) : Closeable {
    interface Listener {
        fun onRoomFound(name: String, host: String, port: Int) {}
        fun onRoomLost(name: String) {}
        fun onConnected(isHost: Boolean) {}
        fun onPacket(senderId: String, type: String, payload: String) {}
        fun onDisconnected(reason: String) {}
        fun onClientDisconnected(clientId: String) { onDisconnected("انقطع اتصال لاعب من الغرفة") }
        fun onError(message: String) {}
        fun onInternetRoomReady(roomCode: String, joinUrl: String, isHost: Boolean) {}
    }

    private val appContext = context.applicationContext
    private val nsd = appContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val executor: ExecutorService = Executors.newCachedThreadPool()
    private val closed = AtomicBoolean(false)
    private val clientGeneration = AtomicInteger(0)
    private val reconnectAttempts = AtomicInteger(0)
    private val clients = ConcurrentHashMap<String, Socket>()
    private val writers = ConcurrentHashMap<String, BufferedWriter>()
    private val discovered = ConcurrentHashMap<String, NsdServiceInfo>()

    @Volatile private var serverSocket: ServerSocket? = null
    @Volatile private var clientSocket: Socket? = null
    @Volatile private var clientWriter: BufferedWriter? = null
    @Volatile private var lastHost: String? = null
    @Volatile private var lastPort: Int = -1
    @Volatile private var intentionalClientDisconnect = false
    @Volatile private var isHosting = false
    @Volatile private var relayNetwork: RelayRoomNetwork? = null
    @Volatile private var internetMode = false
    @Volatile private var serviceRegistered = false
    @Volatile private var discoveryStarted = false
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    // Stable across screen recreation and app restarts so a returning player can reclaim the same seat.
    private val localPlayerId: String = appContext.getSharedPreferences("yalla_network_identity", Context.MODE_PRIVATE)
        .let { prefs ->
            prefs.getString("player_id", null) ?: UUID.randomUUID().toString().also {
                prefs.edit().putString("player_id", it).apply()
            }
        }

    val listeningPort: Int
        get() = serverSocket?.localPort ?: -1

    /** Best-effort private IPv4 address for local Wi-Fi/hotspot invitations. */
    fun localIpv4Address(): String = try {
        val interfaces = java.util.Collections.list(java.net.NetworkInterface.getNetworkInterfaces())
            .filter { it.isUp && !it.isLoopback }
            .sortedBy { iface ->
                val n = iface.name.lowercase()
                when {
                    n.contains("ap") || n.contains("wlan") || n.contains("wifi") -> 0
                    n.contains("p2p") -> 1
                    else -> 2
                }
            }
        interfaces.asSequence()
            .flatMap { java.util.Collections.list(it.inetAddresses).asSequence() }
            .filterIsInstance<java.net.Inet4Address>()
            .firstOrNull { !it.isLoopbackAddress && !it.isLinkLocalAddress && it.isSiteLocalAddress }
            ?.hostAddress.orEmpty()
    } catch (_: Exception) { "" }

    fun createInternetRoom(game: String, maxPlayers: Int, relayBaseUrl: String) {
        check(!closed.get()) { "Room network is closed" }
        require(relayBaseUrl.startsWith("https://") || relayBaseUrl.startsWith("http://")) { "عنوان خادم الإنترنت غير صحيح" }
        stopRelay()
        internetMode = true
        relayNetwork = RelayRoomNetwork(appContext, object : RelayRoomNetwork.Listener {
            override fun onConnected(isHost: Boolean) = listener.onConnected(isHost)
            override fun onPacket(senderId: String, type: String, payload: String) = listener.onPacket(senderId, type, payload)
            override fun onDisconnected(reason: String) = listener.onDisconnected(reason)
            override fun onClientDisconnected(clientId: String) = listener.onClientDisconnected(clientId)
            override fun onError(message: String) = listener.onError(message)
            override fun onRoomReady(roomCode: String, joinUrl: String, isHost: Boolean) =
                listener.onInternetRoomReady(roomCode, joinUrl, isHost)
        }, relayBaseUrl).also { it.createRoom(game, maxPlayers) }
    }

    fun joinInternetRoom(roomCode: String, game: String, relayBaseUrl: String) {
        check(!closed.get()) { "Room network is closed" }
        require(relayBaseUrl.startsWith("https://") || relayBaseUrl.startsWith("http://")) { "عنوان خادم الإنترنت غير صحيح" }
        stopRelay()
        internetMode = true
        relayNetwork = RelayRoomNetwork(appContext, object : RelayRoomNetwork.Listener {
            override fun onConnected(isHost: Boolean) = listener.onConnected(isHost)
            override fun onPacket(senderId: String, type: String, payload: String) = listener.onPacket(senderId, type, payload)
            override fun onDisconnected(reason: String) = listener.onDisconnected(reason)
            override fun onClientDisconnected(clientId: String) = listener.onClientDisconnected(clientId)
            override fun onError(message: String) = listener.onError(message)
            override fun onRoomReady(roomCode: String, joinUrl: String, isHost: Boolean) =
                listener.onInternetRoomReady(roomCode, joinUrl, isHost)
        }, relayBaseUrl).also { it.joinRoom(roomCode, game) }
    }

    private fun stopRelay() {
        relayNetwork?.close()
        relayNetwork = null
        internetMode = false
    }

    fun currentInternetRoomCode(): String? = relayNetwork?.currentRoomCode()

    fun startHosting(roomName: String = "Yalla Room") {
        stopRelay()
        check(!closed.get()) { "Room network is closed" }
        if (isHosting) return
        executor.execute {
            try {
                val server = ServerSocket(0)
                serverSocket = server
                isHosting = true
                // TCP invitations work even if Android's optional NSD advertisement fails.
                listener.onConnected(true)
                val info = NsdServiceInfo().apply {
                    serviceName = roomName.take(40)
                    serviceType = SERVICE_TYPE
                    port = server.localPort
                }
                val reg = object : NsdManager.RegistrationListener {
                    override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                        listener.onError("تعذر إعلان الغرفة على الشبكة (رمز $errorCode)")
                    }
                    override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
                    override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {
                        serviceRegistered = true
                    }
                    override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {
                        serviceRegistered = false
                    }
                }
                registrationListener = reg
                nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, reg)
                while (!closed.get() && isHosting) {
                    val socket = server.accept()
                    val id = UUID.randomUUID().toString()
                    clients[id] = socket
                    writers[id] = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
                    executor.execute { readLoop(socket, id, true) }
                }
            } catch (e: Exception) {
                if (!closed.get()) listener.onError("تعذر تشغيل الغرفة: ${e.message ?: "network error"}")
            }
        }
    }

    fun startDiscovery() {
        check(!closed.get()) { "Room network is closed" }
        if (discoveryStarted) return
        try {
            val wifi = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            multicastLock = wifi.createMulticastLock("yalla-nsd").apply {
                setReferenceCounted(false)
                acquire()
            }
        } catch (_: Exception) {
            multicastLock = null
        }
        val discovery = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) { discoveryStarted = true }
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                discoveryStarted = false
                listener.onError("تعذر البحث عن الغرف (رمز $errorCode)")
            }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                discoveryStarted = false
            }
            override fun onDiscoveryStopped(serviceType: String) { discoveryStarted = false }
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (serviceInfo.serviceType.trimEnd('.') != SERVICE_TYPE.trimEnd('.')) return
                nsd.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                        listener.onError("تعذر الاتصال بالغرفة المكتشفة")
                    }
                    override fun onServiceResolved(info: NsdServiceInfo) {
                        val host = info.host?.hostAddress ?: return
                        discovered[info.serviceName] = info
                        listener.onRoomFound(info.serviceName, host, info.port)
                    }
                })
            }
            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                discovered.remove(serviceInfo.serviceName)
                listener.onRoomLost(serviceInfo.serviceName)
            }
        }
        discoveryListener = discovery
        try {
            nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discovery)
        } catch (e: Exception) {
            listener.onError("تعذر بدء البحث: ${e.message ?: "network error"}")
        }
    }

    fun joinRoom(host: String, port: Int) {
        stopRelay()
        check(!closed.get()) { "Room network is closed" }
        require(host.isNotBlank() && host.length <= 255) { "Invalid room address" }
        require(port in 1..65535) { "Invalid room port" }
        lastHost = host.trim()
        lastPort = port
        intentionalClientDisconnect = false
        reconnectAttempts.set(0)
        connectRoom(host.trim(), port)
    }

    private fun connectRoom(host: String, port: Int) {
        val attemptGeneration = clientGeneration.incrementAndGet()
        val previousSocket = clientSocket
        clientSocket = null
        clientWriter = null
        try { previousSocket?.close() } catch (_: Exception) {}
        executor.execute {
            try {
                val socket = Socket()
                socket.tcpNoDelay = true
                socket.keepAlive = true
                socket.connect(java.net.InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)
                if (closed.get() || intentionalClientDisconnect ||
                    clientGeneration.get() != attemptGeneration
                ) {
                    socket.close()
                    return@execute
                }
                clientSocket = socket
                clientWriter = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
                reconnectAttempts.set(0)
                listener.onConnected(false)
                writePacket(clientWriter!!, localPlayerId, "join", JSONObject().put("playerId", localPlayerId).toString())
                readLoop(socket, localPlayerId, false, attemptGeneration)
            } catch (e: Exception) {
                if (!closed.get() && !intentionalClientDisconnect &&
                    clientGeneration.get() == attemptGeneration
                ) {
                    listener.onError("تعذر الاتصال بالغرفة: ${e.message ?: "connection failed"}")
                    scheduleReconnect(host, port)
                }
            }
        }
    }

    private fun scheduleReconnect(host: String, port: Int) {
        if (closed.get() || intentionalClientDisconnect || isHosting) return
        val attempt = reconnectAttempts.incrementAndGet()
        if (attempt > MAX_RECONNECT_ATTEMPTS) {
            listener.onDisconnected("تعذر استعادة الاتصال تلقائيًا. يمكنك إعادة الانضمام من رابط الغرفة.")
            return
        }
        val delay = (RECONNECT_BASE_DELAY_MS * (1L shl (attempt - 1).coerceAtMost(3))).coerceAtMost(8_000L)
        listener.onError("انقطع الاتصال؛ إعادة المحاولة تلقائيًا ($attempt/$MAX_RECONNECT_ATTEMPTS)")
        executor.execute {
            try { Thread.sleep(delay) } catch (_: InterruptedException) { return@execute }
            if (!closed.get() && !intentionalClientDisconnect &&
                clientSocket == null && lastHost == host && lastPort == port
            ) connectRoom(host, port)
        }
    }

    /** Whether a previous client invitation is available for a manual retry. */
    fun canReconnect(): Boolean = !closed.get() && !isHosting && !lastHost.isNullOrBlank() && lastPort in 1..65535

    /** Retry the most recently used invitation. A host may assign a fresh seat/session. */
    fun reconnect() {
        val host = lastHost
        val port = lastPort
        if (host.isNullOrBlank() || port !in 1..65535) {
            listener.onError("لا توجد دعوة سابقة لإعادة الاتصال بها")
            return
        }
        joinRoom(host, port)
    }

    /** Send an action to the host. On the host, use broadcast() after validation. */
    /** Close only this device's client connection while keeping discovery reusable. */
    fun disconnectFromRoom() {
        intentionalClientDisconnect = true
        clientGeneration.incrementAndGet()
        val socket = clientSocket
        clientSocket = null
        clientWriter = null
        try { socket?.close() } catch (_: Exception) {}
    }

    fun send(type: String, payload: String) {
        if (internetMode) { relayNetwork?.send(type, payload); return }
        val writer = clientWriter
        if (writer != null && clientSocket?.isClosed == false) {
            try {
                writePacket(writer, localPlayerId, type, payload)
            } catch (e: Exception) {
                listener.onError("فشل إرسال الحركة")
            }
        } else {
            listener.onError("لا يوجد اتصال بغرفة")
        }
    }

    /** Host-only: send private data (for example a player's hand) to one connected client. */
    fun sendToClient(clientId: String, type: String, payload: String) {
        if (internetMode) { relayNetwork?.sendToClient(clientId, type, payload); return }
        if (!isHosting) {
            listener.onError("الإرسال الخاص متاح لمستضيف الغرفة فقط")
            return
        }
        val writer = writers[clientId]
        if (writer == null) {
            listener.onError("اللاعب غير متصل بالغرفة")
            return
        }
        try {
            writePacket(writer, localPlayerId, type, payload)
        } catch (_: Exception) {
            disconnectClient(clientId)
            listener.onDisconnected("تعذر إرسال البيانات الخاصة للاعب")
        }
    }

    /** Stable host-side connection IDs, suitable for assigning room seats. */
    fun connectedClientIds(): Set<String> = if (internetMode) relayNetwork?.connectedClientIds().orEmpty() else clients.keys.toSet()

    /** Host-only: broadcast the authoritative state to all connected players. */
    fun broadcast(type: String, payload: String) {
        if (internetMode) { relayNetwork?.broadcast(type, payload); return }
        if (!isHosting) {
            listener.onError("إرسال للجميع متاح لمستضيف الغرفة فقط")
            return
        }
        writers.forEach { (id, writer) ->
            try {
                synchronized(writer) {
                    writer.write(encode(localPlayerId, type, payload))
                    writer.newLine()
                    writer.flush()
                }
            } catch (_: Exception) {
                disconnectClient(id)
            }
        }
    }

    private fun readLoop(
        socket: Socket,
        senderId: String,
        hostSide: Boolean,
        generation: Int? = null
    ) {
        try {
            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
            while (!closed.get() && !socket.isClosed) {
                val line = reader.readLine() ?: break
                val packet = JSONObject(line)
                val type = packet.optString("type")
                val payload = packet.optString("payload")
                val actualSender = if (hostSide) senderId else packet.optString("senderId", senderId)
                listener.onPacket(actualSender, type, payload)
            }
        } catch (_: Exception) {
            // The finally block reports one disconnect event for client sockets.
        } finally {
            if (hostSide) {
                disconnectClient(senderId)
            } else if (clientSocket === socket && generation == clientGeneration.get()) {
                clientSocket = null
                clientWriter = null
                if (!closed.get() && !intentionalClientDisconnect) {
                    listener.onDisconnected("انقطع الاتصال بالغرفة؛ جارٍ استعادة الاتصال")
                    val host = lastHost
                    val port = lastPort
                    if (!host.isNullOrBlank() && port in 1..65535) scheduleReconnect(host, port)
                }
            }
        }
    }

    private fun sendOnSocket(socket: Socket, senderId: String, type: String, payload: String) {
        val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
        writePacket(writer, senderId, type, payload)
    }

    private fun writePacket(writer: BufferedWriter, senderId: String, type: String, payload: String) {
        synchronized(writer) {
            writer.write(encode(senderId, type, payload))
            writer.newLine()
            writer.flush()
        }
    }

    private fun encode(senderId: String, type: String, payload: String): String =
        JSONObject().put("senderId", senderId).put("type", type).put("payload", payload).toString()

    private fun disconnectClient(id: String) {
        writers.remove(id)
        val socket = clients.remove(id) ?: return
        try { socket.close() } catch (_: Exception) {}
        if (!closed.get()) listener.onClientDisconnected(id)
    }

    fun stopDiscovery() {
        discoveryListener?.let {
            try { nsd.stopServiceDiscovery(it) } catch (_: Exception) {}
        }
        discoveryListener = null
        discoveryStarted = false
        try { multicastLock?.let { if (it.isHeld) it.release() } } catch (_: Exception) {}
        multicastLock = null
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        stopRelay()
        stopDiscovery()
        registrationListener?.let {
            try { nsd.unregisterService(it) } catch (_: Exception) {}
        }
        serviceRegistered = false
        isHosting = false
        try { serverSocket?.close() } catch (_: Exception) {}
        try { clientSocket?.close() } catch (_: Exception) {}
        clientWriter = null
        clients.keys.toList().forEach(::disconnectClient)
        executor.shutdownNow()
    }

    companion object {
        private const val SERVICE_TYPE = "_yalla._tcp."
        private const val CONNECT_TIMEOUT_MS = 8_000
        private const val MAX_RECONNECT_ATTEMPTS = 5
        private const val RECONNECT_BASE_DELAY_MS = 1_000L
    }
}
