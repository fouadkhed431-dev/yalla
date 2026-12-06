package com.yalla.games

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yalla.games.ludo.*
import com.yalla.games.network.LocalRoomNetwork
import org.json.JSONArray
import org.json.JSONObject

private fun ludoPublicJson(state: LudoState): String {
    val players = JSONArray().apply {
        state.players.forEach { player ->
            put(JSONObject().put("name", player.name).put("color", player.color.name)
                .put("tokens", JSONArray().apply { player.tokens.forEach { put(it.progress) } }))
        }
    }
    return JSONObject().put("players", players).put("currentPlayer", state.currentPlayer)
        .put("dice", state.dice ?: JSONObject.NULL).put("winner", state.winner ?: JSONObject.NULL)
        .put("message", state.message).put("consecutiveSixes", state.consecutiveSixes).toString()
}

private fun ludoStateFromJson(json: JSONObject): LudoState {
    val array = json.getJSONArray("players")
    val players = List(array.length()) { index ->
        val item = array.getJSONObject(index)
        val tokens = item.getJSONArray("tokens")
        LudoPlayer(item.getString("name"), LudoColor.valueOf(item.getString("color")),
            List(tokens.length()) { LudoToken(tokens.getInt(it)) })
    }
    return LudoState(
        players = players,
        currentPlayer = json.getInt("currentPlayer"),
        dice = if (json.isNull("dice")) null else json.getInt("dice"),
        winner = if (json.isNull("winner")) null else json.getInt("winner"),
        message = json.optString("message"),
        consecutiveSixes = json.optInt("consecutiveSixes")
    )
}

@Composable
fun LudoOnlineScreen(onBack: () -> Unit, roomMode: String = "BOTH") {
    val context = LocalContext.current
    val savedMatches = remember(context) { context.getSharedPreferences("yalla_saved_matches", 0) }
    val restoredLudoState = remember(savedMatches) {
        runCatching { savedMatches.getString("ludo_state", null)?.let { ludoStateFromJson(JSONObject(it)) } }.getOrNull()
    }
    val restoredLudoPlayerIds = remember(savedMatches) {
        runCatching {
            val json = JSONObject(savedMatches.getString("ludo_player_ids", "{}") ?: "{}")
            buildMap { json.keys().forEach { key -> put(key.toInt(), json.getString(key)) } }
        }.getOrDefault(emptyMap())
    }
    val handler = remember { Handler(Looper.getMainLooper()) }
    var network by remember { mutableStateOf<LocalRoomNetwork?>(null) }
    var internetRoomCode by remember { mutableStateOf<String?>(null) }
    var roomName by remember { mutableStateOf("Yalla Ludo") }
    var playerCount by remember { mutableIntStateOf(restoredLudoState?.players?.size ?: 2) }
    var rooms by remember { mutableStateOf<List<Triple<String, String, Int>>>(emptyList()) }
    var status by remember { mutableStateOf(if (restoredLudoState != null) "تم العثور على مباراة لودو محفوظة. استضف غرفة جديدة لاستكمالها." else "استضف مباراة أو ابحث عن غرفة على نفس Wi‑Fi أو Hotspot.") }
    var connected by remember { mutableStateOf(false) }
    var isHost by remember { mutableStateOf(false) }
    var seat by remember { mutableIntStateOf(-1) }
    var clientSeats by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var clientPlayerIds by remember { mutableStateOf<Map<Int, String>>(restoredLudoPlayerIds) }
    var hostState by remember { mutableStateOf<LudoState?>(restoredLudoState) }
    var publicState by remember { mutableStateOf<LudoState?>(null) }
    var pendingPermissionAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val wifiPermission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.NEARBY_WIFI_DEVICES else Manifest.permission.ACCESS_FINE_LOCATION
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val action = pendingPermissionAction
        pendingPermissionAction = null
        if (granted) action?.invoke() else status = "يلزم السماح بالوصول إلى الأجهزة القريبة لاكتشاف الغرف."
    }
    fun withWifiPermission(action: () -> Unit) {
        if (context.checkSelfPermission(wifiPermission) == PackageManager.PERMISSION_GRANTED) action()
        else { pendingPermissionAction = action; permissionLauncher.launch(wifiPermission) }
    }
    fun publish() {
        hostState?.let {
            val snapshot = ludoPublicJson(it)
            val ids = JSONObject().apply { clientPlayerIds.forEach { (seat, playerId) -> put(seat.toString(), playerId) } }
            savedMatches.edit().putString("ludo_state", snapshot)
                .putString("ludo_player_ids", ids.toString()).apply()
            network?.broadcast("ludo_public", snapshot)
        }
    }
    fun applyAction(player: Int, action: JSONObject) {
        val state = hostState ?: return
        if (state.winner != null || state.currentPlayer != player) return
        try {
            hostState = when (action.getString("action")) {
                "roll" -> LudoEngine.rollRandom(state)
                "move" -> LudoEngine.move(state, action.getInt("token"))
                "skip" -> LudoEngine.skipTurn(state)
                else -> return
            }
            publish()
            status = hostState?.message ?: ""
        } catch (e: Exception) {
            val message = e.message ?: "الحركة غير مسموحة"
            status = message
            clientSeats[player]?.let { network?.sendToClient(it, "ludo_error", message) }
        }
    }

    DisposableEffect(context) {
        val manager = LocalRoomNetwork(context, object : LocalRoomNetwork.Listener {
            override fun onInternetRoomReady(roomCode: String, joinUrl: String, isHost: Boolean) {
                handler.post { internetRoomCode = roomCode; status = if (isHost) "غرفة الإنترنت جاهزة: $roomCode" else "انضممت إلى غرفة الإنترنت: $roomCode" }
            }
            override fun onRoomFound(name: String, host: String, port: Int) {
                handler.post { rooms = rooms.filterNot { it.first == name } + Triple(name, host, port) }
            }
            override fun onRoomLost(name: String) { handler.post { rooms = rooms.filterNot { it.first == name } } }
            override fun onConnected(host: Boolean) {
                handler.post {
                    connected = true; isHost = host
                    status = if (host) "الغرفة جاهزة. انتظر ${playerCount - 1} لاعبين." else "اتصلت بالمضيف، جاري تخصيص مقعدك..."
                }
            }
            override fun onPacket(senderId: String, type: String, payload: String) {
                handler.post {
                    when (type) {
                        "join" -> if (isHost) {
                            val playerId = runCatching { JSONObject(payload).optString("playerId") }.getOrDefault("")
                            val returningSeat = clientPlayerIds.entries.firstOrNull { playerId.isNotBlank() && it.value == playerId }?.key
                            val freeSeat = returningSeat ?: if (hostState == null) ((1 until playerCount).firstOrNull { it !in clientSeats.keys }) else null
                            if (freeSeat == null) network?.sendToClient(senderId, "room_full", "الغرفة مكتملة")
                            else {
                                clientSeats = clientSeats + (freeSeat to senderId)
                                if (playerId.isNotBlank()) {
                                    clientPlayerIds = clientPlayerIds + (freeSeat to playerId)
                                    val ids = JSONObject().apply { clientPlayerIds.forEach { (seatNo, stableId) -> put(seatNo.toString(), stableId) } }
                                    savedMatches.edit().putString("ludo_player_ids", ids.toString()).apply()
                                }
                                network?.sendToClient(senderId, "ludo_seat", freeSeat.toString())
                                if (hostState != null) {
                                    publish()
                                    status = "عاد اللاعب إلى مقعده واستُعيدت حالة المباراة."
                                } else if (clientSeats.size == playerCount - 1) {
                                    if (hostState == null) hostState = LudoEngine.newGame(playerCount)
                                    publish()
                                    status = "اكتمل عدد اللاعبين. بدأت مباراة لودو."
                                } else {
                                    network?.broadcast("ludo_wait", "في انتظار اكتمال اللاعبين: ${clientSeats.size + 1}/$playerCount")
                                    status = "انضم لاعب ${clientSeats.size + 1}/$playerCount"
                                }
                            }
                        }
                        "ludo_action" -> if (isHost) {
                            val player = clientSeats.entries.firstOrNull { it.value == senderId }?.key
                            if (player != null) applyAction(player, JSONObject(payload))
                        }
                        "ludo_seat" -> { seat = payload.toIntOrNull() ?: -1; status = "مقعدك اللاعب ${seat + 1}." }
                        "ludo_wait" -> { publicState = null; status = payload }
                        "ludo_public" -> { publicState = ludoStateFromJson(JSONObject(payload)); status = publicState?.message ?: "المباراة جارية" }
                        "ludo_error" -> status = payload
                        "room_full" -> { status = payload; connected = false; seat = -1; network?.disconnectFromRoom() }
                    }
                }
            }
            override fun onClientDisconnected(clientId: String) {
                handler.post {
                    val removed = clientSeats.entries.firstOrNull { it.value == clientId }?.key
                    if (isHost && removed != null) {
                        clientSeats = clientSeats - removed
                        status = "انقطع لاعب. ${clientSeats.size + 1}/$playerCount متصلون."
                    }
                }
            }
            override fun onDisconnected(reason: String) {
                handler.post {
                    if (!isHost) { connected = false; seat = -1; publicState = null; status = "انقطع الاتصال: $reason" }
                }
            }
            override fun onError(message: String) { handler.post { status = message } }
        })
        network = manager
        onDispose { manager.close(); network = null; handler.removeCallbacksAndMessages(null) }
    }

    val state = if (isHost) hostState else publicState
    val ownSeat = if (isHost) 0 else seat
    val isMyTurn = state != null && ownSeat >= 0 && state.currentPlayer == ownSeat && state.winner == null
    val legalMoves = if (isMyTurn && state?.dice != null) LudoEngine.legalMoves(state) else emptyList()

    Surface(Modifier.fillMaxSize(), color = Color(0xFF10131C)) {
        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("‹ رجوع", color = Color(0xFF45D6D0), modifier = Modifier.clickable(onClick = onBack))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("لودو أونلاين", color = Color.White, fontSize = 23.sp)
                    Text("2–4 هواتف · Wi‑Fi / Hotspot", color = Color.LightGray, fontSize = 10.sp)
                }
            }
            if (!connected || isHost) {
                RoomInviteControls(
                    gameKey = "Ludo",
                    isHost = connected && isHost,
                    hostAddress = if (connected && isHost) network?.localIpv4Address().orEmpty() else "",
                    port = network?.listeningPort ?: -1,
                    onJoin = { host, roomPort ->
                        network?.stopDiscovery()
                        network?.joinRoom(host, roomPort)
                        status = "جاري الاتصال بالغرفة..."
                    },
                    allowJoin = roomMode != "CREATE",
                    allowCreate = roomMode != "JOIN",
                    canReconnect = network?.canReconnect() == true,
                    onReconnect = { status = "جاري إعادة محاولة الاتصال..."; network?.reconnect() },
                    maxPlayers = 4,
                    internetRoomCode = internetRoomCode,
                    onCreateInternet = { game, capacity, url -> status = "جاري إنشاء غرفة عبر الإنترنت..."; network?.createInternetRoom(game, capacity, url) },
                    onJoinInternet = { code, url -> status = "جاري الانضمام إلى غرفة الإنترنت..."; network?.joinInternetRoom(code, "Ludo", url) }
                    )
            }
            if (!connected) {
                Column(Modifier.fillMaxWidth().background(Color(0xFF1B2130), RoundedCornerShape(15.dp)).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    OutlinedTextField(value = roomName, onValueChange = { roomName = it.take(28) },
                        modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("اسم الغرفة") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("عدد اللاعبين", color = Color.White)
                        Spacer(Modifier.width(8.dp))
                        (2..4).forEach { n -> FilterChip(selected = playerCount == n, onClick = { playerCount = n }, label = { Text("$n") }) }
                    }
                    if (roomMode != "JOIN") {
Button(onClick = { withWifiPermission { status = "جاري تشغيل الغرفة..."; network?.startHosting(roomName.ifBlank { "Yalla Ludo" }) } },
                        modifier = Modifier.fillMaxWidth()) { Text("استضافة مباراة") }
}
                    if (roomMode != "CREATE") {
Button(onClick = { withWifiPermission { rooms = emptyList(); status = "جاري البحث..."; network?.startDiscovery() } },
                        modifier = Modifier.fillMaxWidth()) { Text("البحث عن مباراة") }
}
                    if (roomMode != "CREATE") {
rooms.forEach { room ->
                        Row(Modifier.fillMaxWidth().background(Color(0xFF253246), RoundedCornerShape(9.dp)).padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text(room.first, color = Color.White); Text(room.second, color = Color.LightGray, fontSize = 10.sp) }
                            TextButton(onClick = { network?.stopDiscovery(); network?.joinRoom(room.second, room.third); status = "جاري الاتصال..." }) { Text("انضمام") }
                        }
                    }
}

                }
            } else {
                Text(status, color = Color(0xFFE6BD76), fontSize = 11.sp)
                if (state == null) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color(0xFFE6BD76)) }
                } else {
                    Text("الدور: اللاعب ${state.currentPlayer + 1} ${if (isMyTurn) "— دورك" else ""}", color = Color.White)
                    LudoBoard(state)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        state.players.forEachIndexed { index, player ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(if (index == ownSeat) "أنت" else "P${index + 1}", color = if (index == state.currentPlayer) Color(0xFFE6BD76) else Color.White, fontSize = 10.sp)
                                Text("${player.tokens.count { it.progress == 58 }}/4", color = Color.LightGray, fontSize = 11.sp)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().background(Color(0xFF1B2130), RoundedCornerShape(12.dp)).padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text(state.dice?.toString() ?: "🎲", color = Color.White, fontSize = 25.sp)
                        Text(state.message, color = Color(0xFF45D6D0), modifier = Modifier.weight(1f), fontSize = 11.sp)
                        if (isMyTurn && state.dice == null) {
                            Button(onClick = { val a = JSONObject().put("action", "roll"); if (isHost) applyAction(0, a) else network?.send("ludo_action", a.toString()) }) { Text("ارمِ") }
                        }
                        if (isMyTurn && state.dice != null && legalMoves.isEmpty()) {
                            Button(onClick = { val a = JSONObject().put("action", "skip"); if (isHost) applyAction(0, a) else network?.send("ludo_action", a.toString()) }) { Text("تخطَّ") }
                        }
                    }
                    if (isMyTurn && legalMoves.isNotEmpty()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            legalMoves.distinctBy { it.tokenIndex }.forEach { move ->
                                Button(onClick = { val a = JSONObject().put("action", "move").put("token", move.tokenIndex); if (isHost) applyAction(0, a) else network?.send("ludo_action", a.toString()) },
                                    modifier = Modifier.weight(1f), contentPadding = PaddingValues(4.dp)) { Text("قطعة ${move.tokenIndex + 1}", fontSize = 10.sp) }
                            }
                        }
                    }
                    if (state.winner != null) {
                        Text("الفائز: اللاعب ${state.winner + 1}", color = Color(0xFFFFD36E))
                        if (isHost) Button(onClick = { hostState = LudoEngine.newGame(playerCount); publish() }, modifier = Modifier.fillMaxWidth()) { Text("مباراة جديدة") }
                    }
                }
            }
        }
    }
}
