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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yalla.games.chess.*
import com.yalla.games.network.LocalRoomNetwork
import org.json.JSONArray
import org.json.JSONObject

private val chessOnlineSymbols = mapOf(
    ChessSide.WHITE to mapOf(ChessType.KING to "♔", ChessType.QUEEN to "♕", ChessType.ROOK to "♖", ChessType.BISHOP to "♗", ChessType.KNIGHT to "♘", ChessType.PAWN to "♙"),
    ChessSide.BLACK to mapOf(ChessType.KING to "♚", ChessType.QUEEN to "♛", ChessType.ROOK to "♜", ChessType.BISHOP to "♝", ChessType.KNIGHT to "♞", ChessType.PAWN to "♟")
)

private fun chessSquareJson(square: ChessSquare) = JSONObject().put("row", square.row).put("col", square.col)
private fun chessSquareFromJson(json: JSONObject) = ChessSquare(json.getInt("row"), json.getInt("col"))

private fun chessPublicJson(state: ChessState): String {
    val board = JSONArray().apply {
        state.board.forEach { row ->
            put(JSONArray().apply {
                row.forEach { piece ->
                    put(if (piece == null) JSONObject.NULL else JSONObject().put("side", piece.side.name).put("type", piece.type.name))
                }
            })
        }
    }
    val ep = state.enPassantTarget?.let { chessSquareJson(it) } ?: JSONObject.NULL
    val whiteRooks = JSONArray().apply { state.whiteRookMoved.forEach { put(it) } }
    val blackRooks = JSONArray().apply { state.blackRookMoved.forEach { put(it) } }
    return JSONObject().put("board", board).put("turn", state.turn.name)
        .put("winner", state.winner?.name ?: JSONObject.NULL).put("draw", state.draw)
        .put("enPassant", ep).put("whiteKingMoved", state.whiteKingMoved).put("blackKingMoved", state.blackKingMoved)
        .put("whiteRookMoved", whiteRooks).put("blackRookMoved", blackRooks)
        .put("message", state.message).toString()
}

private fun chessStateFromJson(json: JSONObject): ChessState {
    val rows = json.getJSONArray("board")
    val board = List(8) { r ->
        val row = rows.getJSONArray(r)
        List(8) { c ->
            if (row.isNull(c)) null else row.getJSONObject(c).let {
                ChessPiece(ChessSide.valueOf(it.getString("side")), ChessType.valueOf(it.getString("type")))
            }
        }
    }
    val whiteRooksJson = json.getJSONArray("whiteRookMoved")
    val blackRooksJson = json.getJSONArray("blackRookMoved")
    val ep = if (json.isNull("enPassant")) null else chessSquareFromJson(json.getJSONObject("enPassant"))
    val winner = json.optString("winner").takeIf { it.isNotBlank() && it != "null" }?.let { ChessSide.valueOf(it) }
    return ChessState(
        board = board, turn = ChessSide.valueOf(json.getString("turn")), winner = winner,
        draw = json.optBoolean("draw"), enPassantTarget = ep,
        whiteKingMoved = json.optBoolean("whiteKingMoved"), blackKingMoved = json.optBoolean("blackKingMoved"),
        whiteRookMoved = (0 until whiteRooksJson.length()).map { whiteRooksJson.getInt(it) }.toSet(),
        blackRookMoved = (0 until blackRooksJson.length()).map { blackRooksJson.getInt(it) }.toSet(),
        message = json.optString("message")
    )
}

@Composable
fun ChessOnlineScreen(onBack: () -> Unit, roomMode: String = "BOTH") {
    val context = LocalContext.current
    val savedMatches = remember(context) { context.getSharedPreferences("yalla_saved_matches", 0) }
    val handler = remember { Handler(Looper.getMainLooper()) }
    var network by remember { mutableStateOf<LocalRoomNetwork?>(null) }
    var internetRoomCode by remember { mutableStateOf<String?>(null) }
    var roomName by remember { mutableStateOf("Yalla Chess") }
    var rooms by remember { mutableStateOf<List<Triple<String, String, Int>>>(emptyList()) }
    var status by remember {
        mutableStateOf(if (savedMatches.getString("chess_state", null) != null)
            "تم العثور على مباراة محفوظة. أنشئ غرفة جديدة لاستكمالها."
        else "استضف مباراة أو ابحث عن غرفة على نفس Wi‑Fi أو Hotspot.")
    }
    var connected by remember { mutableStateOf(false) }
    var isHost by remember { mutableStateOf(false) }
    var seat by remember { mutableIntStateOf(-1) }
    var hostClientId by remember { mutableStateOf<String?>(null) }
    var remotePlayerStableId by remember { mutableStateOf(savedMatches.getString("chess_remote_player", null)) }
    var hostState by remember {
        mutableStateOf(runCatching {
            savedMatches.getString("chess_state", null)?.let { chessStateFromJson(JSONObject(it)) }
        }.getOrNull())
    }
    var publicState by remember { mutableStateOf<ChessState?>(null) }
    var selected by remember { mutableStateOf<ChessSquare?>(null) }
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
            val snapshot = chessPublicJson(it)
            savedMatches.edit().putString("chess_state", snapshot)
                .putString("chess_remote_player", remotePlayerStableId).apply()
            network?.broadcast("chess_public", snapshot)
        }
    }
    fun applyMove(player: Int, from: ChessSquare, to: ChessSquare) {
        val state = hostState ?: return
        val expected = if (player == 0) ChessSide.WHITE else ChessSide.BLACK
        if (state.turn != expected || state.winner != null || state.draw) return
        try {
            val move = ChessEngine.legalMoves(state, from).firstOrNull { it.to == to }
                ?: error("الحركة غير قانونية")
            hostState = ChessEngine.play(state, move)
            publish()
            status = hostState?.message ?: ""
            selected = null
        } catch (e: Exception) {
            val message = e.message ?: "الحركة غير مسموحة"
            status = message
            if (player == 1) hostClientId?.let { network?.sendToClient(it, "chess_error", message) }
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
                    status = if (host) "الغرفة جاهزة. انتظر لاعبًا واحدًا." else "اتصلت بالمضيف، جاري استلام الرقعة..."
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
                                if (hostState == null) hostState = ChessEngine.newGame()
                                network?.sendToClient(senderId, "chess_seat", "1")
                                publish()
                                status = if (remotePlayerStableId == playerId) "عاد اللاعب واستُعيدت حالة المباراة." else "انضم اللاعب الثاني."
                            } else network?.sendToClient(senderId, "room_full", "الغرفة مرتبطة باللاعب السابق؛ استخدم نفس الجهاز للعودة.")
                        }
                        "chess_action" -> if (isHost && senderId == hostClientId) {
                            val action = JSONObject(payload)
                            applyMove(1, chessSquareFromJson(action.getJSONObject("from")), chessSquareFromJson(action.getJSONObject("to")))
                        }
                        "chess_seat" -> { seat = payload.toIntOrNull() ?: -1; status = "أنت تلعب بالقطع السوداء." }
                        "chess_public" -> { publicState = chessStateFromJson(JSONObject(payload)); selected = null }
                        "chess_error" -> status = payload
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
    val ownSide = if (isHost) ChessSide.WHITE else ChessSide.BLACK
    val isMyTurn = connected && state != null && state.turn == ownSide && state.winner == null && !state.draw
    val legal = if (isMyTurn && selected != null) ChessEngine.legalMoves(state!!, selected) else emptyList()

    Surface(Modifier.fillMaxSize(), color = Color(0xFF10131C)) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("‹ رجوع", color = Color(0xFF45D6D0), modifier = Modifier.clickable(onClick = onBack))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("شطرنج أونلاين", color = Color.White, fontSize = 23.sp)
                    Text("هاتفان · Wi‑Fi / Hotspot", color = Color.LightGray, fontSize = 10.sp)
                }
            }
            if (!connected || isHost) {
                RoomInviteControls(
                    gameKey = "Chess",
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
                    onJoinInternet = { code, url -> status = "جاري الانضمام إلى غرفة الإنترنت..."; network?.joinInternetRoom(code, "Chess", url) }
                    )
            }
            if (!connected) {
                Column(Modifier.fillMaxWidth().background(Color(0xFF1B2130), RoundedCornerShape(15.dp)).padding(13.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = roomName, onValueChange = { roomName = it.take(28) },
                        modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("اسم الغرفة") })
                    if (roomMode != "JOIN") {
Button(onClick = { withWifiPermission { status = "جاري تشغيل الغرفة..."; network?.startHosting(roomName.ifBlank { "Yalla Chess" }) } },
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
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color(0xFFE6BD76)) }
                } else {
                    Text(if (isMyTurn) "دورك — ${if (ownSide == ChessSide.WHITE) "الأبيض" else "الأسود"}" else "الدور: ${if (state.turn == ChessSide.WHITE) "الأبيض" else "الأسود"}",
                        color = Color(0xFF45D6D0), fontWeight = FontWeight.Bold)
                    Column(Modifier.fillMaxWidth().aspectRatio(1f)) {
                        for (row in 0..7) {
                            Row(Modifier.weight(1f)) {
                                for (col in 0..7) {
                                    val square = ChessSquare(row, col)
                                    val piece = state.board[row][col]
                                    val target = legal.firstOrNull { it.to == square }
                                    val base = if ((row + col) % 2 == 0) Color(0xFFE7D8B8) else Color(0xFF7C927D)
                                    val bg = when { selected == square -> Color(0xFFE6BD76); target != null -> Color(0xFF9FC7A5); else -> base }
                                    Box(Modifier.weight(1f).fillMaxHeight().background(bg).clickable {
                                        if (!isMyTurn) return@clickable
                                        val move = legal.firstOrNull { it.to == square }
                                        if (move != null && selected != null) {
                                            if (isHost) applyMove(0, selected!!, square)
                                            else network?.send("chess_action", JSONObject().put("from", chessSquareJson(selected!!)).put("to", chessSquareJson(square)).toString())
                                            selected = null
                                        } else if (piece?.side == ownSide) selected = square else selected = null
                                    }, contentAlignment = Alignment.Center) {
                                        if (piece != null) Text(chessOnlineSymbols[piece.side]?.get(piece.type) ?: "",
                                            fontSize = 29.sp, color = if (piece.side == ChessSide.WHITE) Color(0xFFFCFCF7) else Color(0xFF20232B))
                                        if (target != null && piece == null) Box(Modifier.size(9.dp).background(Color(0xAA263B2D), RoundedCornerShape(50)))
                                    }
                                }
                            }
                        }
                    }
                    if (state.winner != null || state.draw) {
                        Text(state.message, color = Color(0xFFFFD36E))
                        if (isHost) Button(onClick = { hostState = ChessEngine.newGame(); publish(); selected = null },
                            modifier = Modifier.fillMaxWidth()) { Text("مباراة جديدة") }
                    }
                }
            }
        }
    }
}
