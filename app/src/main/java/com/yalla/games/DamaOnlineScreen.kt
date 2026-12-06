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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yalla.games.dama.*
import com.yalla.games.network.LocalRoomNetwork
import org.json.JSONArray
import org.json.JSONObject

private fun damaPositionJson(p: DamaPosition) = JSONObject().put("row", p.row).put("col", p.col)
private fun damaPositionFromJson(j: JSONObject) = DamaPosition(j.getInt("row"), j.getInt("col"))

private fun damaPublicJson(state: DamaState): String {
    val board = JSONArray().apply {
        state.board.forEach { row ->
            put(JSONArray().apply {
                row.forEach { piece ->
                    put(if (piece == null) JSONObject.NULL else JSONObject()
                        .put("side", piece.side.name).put("king", piece.king))
                }
            })
        }
    }
    val last = state.lastMove?.let { move ->
        JSONObject().put("from", damaPositionJson(move.from)).put("to", damaPositionJson(move.to))
            .put("captured", move.captured?.let { damaPositionJson(it) } ?: JSONObject.NULL)
    } ?: JSONObject.NULL
    return JSONObject().put("board", board).put("turn", state.turn.name)
        .put("winner", state.winner?.name ?: JSONObject.NULL).put("lastMove", last).toString()
}

private fun damaStateFromJson(json: JSONObject): DamaState {
    val rows = json.getJSONArray("board")
    val board = List(8) { r ->
        val row = rows.getJSONArray(r)
        List(8) { c ->
            if (row.isNull(c)) null else row.getJSONObject(c).let {
                DamaPiece(DamaSide.valueOf(it.getString("side")), it.optBoolean("king"))
            }
        }
    }
    val last = if (json.isNull("lastMove")) null else json.getJSONObject("lastMove").let { move ->
        DamaMove(
            damaPositionFromJson(move.getJSONObject("from")),
            damaPositionFromJson(move.getJSONObject("to")),
            if (move.isNull("captured")) null else damaPositionFromJson(move.getJSONObject("captured"))
        )
    }
    val winner = json.optString("winner").takeIf { it.isNotBlank() && it != "null" }?.let { DamaSide.valueOf(it) }
    return DamaState(board, DamaSide.valueOf(json.getString("turn")), winner, last)
}

@Composable
fun DamaOnlineScreen(onBack: () -> Unit, roomMode: String = "BOTH") {
    val context = LocalContext.current
    val savedMatches = remember(context) { context.getSharedPreferences("yalla_saved_matches", 0) }
    val handler = remember { Handler(Looper.getMainLooper()) }
    var network by remember { mutableStateOf<LocalRoomNetwork?>(null) }
    var internetRoomCode by remember { mutableStateOf<String?>(null) }
    var roomName by remember { mutableStateOf("Yalla Dama") }
    var rooms by remember { mutableStateOf<List<Triple<String, String, Int>>>(emptyList()) }
    var status by remember {
        mutableStateOf(if (savedMatches.getString("dama_state", null) != null)
            "تم العثور على مباراة محفوظة. أنشئ غرفة جديدة لاستكمالها."
        else "استضف مباراة أو ابحث عن غرفة على نفس Wi‑Fi أو Hotspot.")
    }
    var connected by remember { mutableStateOf(false) }
    var isHost by remember { mutableStateOf(false) }
    var seat by remember { mutableIntStateOf(-1) }
    var hostClientId by remember { mutableStateOf<String?>(null) }
    var remotePlayerStableId by remember { mutableStateOf(savedMatches.getString("dama_remote_player", null)) }
    var hostState by remember {
        mutableStateOf(runCatching {
            savedMatches.getString("dama_state", null)?.let { damaStateFromJson(JSONObject(it)) }
        }.getOrNull())
    }
    var publicState by remember { mutableStateOf<DamaState?>(null) }
    var selected by remember { mutableStateOf<DamaPosition?>(null) }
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
            val snapshot = damaPublicJson(it)
            savedMatches.edit().putString("dama_state", snapshot)
                .putString("dama_remote_player", remotePlayerStableId).apply()
            network?.broadcast("dama_public", snapshot)
        }
    }
    fun applyMove(player: Int, from: DamaPosition, to: DamaPosition) {
        val state = hostState ?: return
        val expected = if (player == 0) DamaSide.LIGHT else DamaSide.DARK
        if (state.turn != expected || state.winner != null) return
        try {
            val move = DamaEngine.legalMoves(state).firstOrNull { it.from == from && it.to == to }
                ?: error("الحركة غير قانونية أو يوجد أسر إجباري")
            hostState = DamaEngine.play(state, move)
            publish()
            status = hostState?.let { if (it.winner != null) "انتهت المباراة: ${it.winner}" else "الدور: ${it.turn}" } ?: ""
            selected = null
        } catch (e: Exception) {
            val message = e.message ?: "الحركة غير مسموحة"
            status = message
            if (player == 1) hostClientId?.let { network?.sendToClient(it, "dama_error", message) }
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
                    connected = true
                    isHost = host
                    status = if (host) "الغرفة جاهزة. انتظر لاعبًا واحدًا." else "اتصلت بالمضيف، جاري استلام اللوحة..."
                }
            }
            override fun onPacket(senderId: String, type: String, payload: String) {
                handler.post {
                    when (type) {
                        "join" -> if (isHost) {
                            val playerId = runCatching { JSONObject(payload).optString("playerId") }.getOrDefault("")
                            if (hostClientId == null && (remotePlayerStableId == null || remotePlayerStableId == playerId)) {
                                hostClientId = senderId
                                if (playerId.isNotBlank()) remotePlayerStableId = playerId
                                if (hostState == null) hostState = DamaEngine.newGame()
                                network?.sendToClient(senderId, "dama_seat", "1")
                                publish()
                                status = if (remotePlayerStableId == playerId) "عاد اللاعب واستُعيدت حالة المباراة." else "انضم اللاعب الثاني."
                            } else network?.sendToClient(senderId, "room_full", "الغرفة مرتبطة باللاعب السابق؛ استخدم نفس الجهاز للعودة.")
                        }
                        "dama_action" -> if (isHost && senderId == hostClientId) {
                            val action = JSONObject(payload)
                            applyMove(1, damaPositionFromJson(action.getJSONObject("from")),
                                damaPositionFromJson(action.getJSONObject("to")))
                        }
                        "dama_seat" -> { seat = payload.toIntOrNull() ?: -1; status = "أنت القطع الغامقة." }
                        "dama_public" -> { publicState = damaStateFromJson(JSONObject(payload)); selected = null }
                        "dama_error" -> status = payload
                        "room_full" -> { status = payload; connected = false; seat = -1; network?.disconnectFromRoom() }
                    }
                }
            }
            override fun onClientDisconnected(clientId: String) {
                handler.post {
                    if (isHost && hostClientId == clientId) {
                        hostClientId = null
                        status = "انقطع اتصال اللاعب الثاني. يمكنك انتظار عودته أو بدء مباراة جديدة."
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
    val ownSide = if (isHost) DamaSide.LIGHT else DamaSide.DARK
    val isMyTurn = connected && state != null && state.turn == ownSide && state.winner == null
    val legal = if (isMyTurn) DamaEngine.legalMoves(state!!) else emptyList()
    val targets = legal.filter { it.from == selected }
    val darkSquare = Color(0xFF315B4B)
    val lightSquare = Color(0xFFE7D8B8)

    Surface(Modifier.fillMaxSize(), color = Color(0xFF10131C)) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("‹ رجوع", color = Color(0xFF45D6D0), modifier = Modifier.clickable(onClick = onBack))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("دامة أونلاين", color = Color.White, fontSize = 23.sp)
                    Text("هاتفان · Wi‑Fi / Hotspot", color = Color.LightGray, fontSize = 10.sp)
                }
            }
            if (!connected || isHost) {
                RoomInviteControls(
                    gameKey = "Dama",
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
                    maxPlayers = 2,
                    internetRoomCode = internetRoomCode,
                    onCreateInternet = { game, capacity, url -> status = "جاري إنشاء غرفة عبر الإنترنت..."; network?.createInternetRoom(game, capacity, url) },
                    onJoinInternet = { code, url -> status = "جاري الانضمام إلى غرفة الإنترنت..."; network?.joinInternetRoom(code, "Dama", url) }
                    )
            }
            if (!connected) {
                Column(Modifier.fillMaxWidth().background(Color(0xFF1B2130), RoundedCornerShape(15.dp)).padding(13.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = roomName, onValueChange = { roomName = it.take(28) },
                        modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("اسم الغرفة") })
                    if (roomMode != "JOIN") {
Button(onClick = { withWifiPermission { status = "جاري تشغيل الغرفة..."; network?.startHosting(roomName.ifBlank { "Yalla Dama" }) } },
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
                Text(status, color = Color(0xFFE6BD76), fontSize = 12.sp)
                if (state == null) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color(0xFFE6BD76))
                    }
                } else {
                    Text(when {
                        state.winner != null -> if (state.winner == DamaSide.LIGHT) "القطع الفاتحة فازت" else "القطع الغامقة فازت"
                        isMyTurn -> "دورك"
                        else -> if (state.turn == DamaSide.LIGHT) "دور القطع الفاتحة" else "دور القطع الغامقة"
                    }, color = Color(0xFF45D6D0), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    Column(Modifier.fillMaxWidth().aspectRatio(1f)) {
                        repeat(8) { row ->
                            Row(Modifier.weight(1f)) {
                                repeat(8) { col ->
                                    val pos = DamaPosition(row, col)
                                    val piece = state.board[row][col]
                                    val target = targets.firstOrNull { it.to == pos }
                                    val isSelected = selected == pos
                                    Box(Modifier.weight(1f).fillMaxHeight().background(
                                        when {
                                            isSelected -> Color(0xFFE6BD76)
                                            target != null -> Color(0xFF45D6D0)
                                            (row + col) % 2 == 0 -> lightSquare
                                            else -> darkSquare
                                        }
                                    ).clickable {
                                        if (!isMyTurn) return@clickable
                                        val move = targets.firstOrNull { it.to == pos }
                                        if (move != null) {
                                            if (isHost) applyMove(0, move.from, move.to)
                                            else network?.send("dama_action", JSONObject().put("from", damaPositionJson(move.from)).put("to", damaPositionJson(move.to)).toString())
                                            selected = null
                                        } else if (piece?.side == ownSide && legal.any { it.from == pos }) selected = pos
                                        else selected = null
                                    }, contentAlignment = Alignment.Center) {
                                        if (piece != null) {
                                            Box(Modifier.fillMaxSize(.78f).background(
                                                if (piece.side == DamaSide.LIGHT) Color(0xFFF4F0E8) else Color(0xFF171B24), CircleShape
                                            ), contentAlignment = Alignment.Center) {
                                                if (piece.king) Text("♛", color = if (piece.side == DamaSide.LIGHT) Color(0xFF171B24) else Color(0xFFE6BD76), fontSize = 20.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (state.winner != null && isHost) {
                        Button(onClick = { hostState = DamaEngine.newGame(); publish(); selected = null }, modifier = Modifier.fillMaxWidth()) { Text("مباراة جديدة") }
                    }
                    if (state.winner != null && !isHost) Text("ينتظر بدء المضيف مباراة جديدة", color = Color.LightGray, fontSize = 11.sp)
                }
            }
        }
    }
}
