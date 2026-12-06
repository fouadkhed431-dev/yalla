package com.yalla.games

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yalla.games.dominoes.DominoesEngine
import com.yalla.games.dominoes.DominoState
import com.yalla.games.dominoes.DominoTile
import com.yalla.games.dominoes.EndSide
import com.yalla.games.network.LocalRoomNetwork
import org.json.JSONArray
import org.json.JSONObject

private val OnlineBg = Color(0xFF071713)
private val OnlineFelt = Color(0xFF0D4938)
private val OnlineGold = Color(0xFFE6BD76)
private val OnlineIvory = Color(0xFFF5EEDC)

private fun encodeDominoTile(tile: DominoTile) = JSONObject()
    .put("id", tile.id).put("first", tile.first).put("second", tile.second)

private fun decodeDominoTile(json: JSONObject) = DominoTile(
    json.getInt("id"), json.getInt("first"), json.getInt("second")
)

private fun dominoPublicState(state: DominoState): String {
    val chain = JSONArray().apply { state.chain.forEach { put(encodeDominoTile(it)) } }
    val counts = JSONArray().apply { state.hands.forEach { put(it.size) } }
    return JSONObject()
        .put("chain", chain)
        .put("handCounts", counts)
        .put("boneyardCount", state.boneyard.size)
        .put("currentPlayer", state.currentPlayer)
        .put("consecutivePasses", state.consecutivePasses)
        .put("winner", state.winner ?: -1)
        .put("roundPoints", state.roundPoints)
        .put("finished", state.finished)
        .put("message", state.message)
        .toString()
}

private fun dominoPrivateHand(hand: List<DominoTile>) =
    JSONArray().apply { hand.forEach { put(encodeDominoTile(it)) } }.toString()

private fun dominoFullStateJson(state: DominoState): String {
    fun tiles(items: List<DominoTile>) = JSONArray().apply { items.forEach { put(encodeDominoTile(it)) } }
    return JSONObject()
        .put("hands", JSONArray().apply { state.hands.forEach { put(tiles(it)) } })
        .put("boneyard", tiles(state.boneyard)).put("chain", tiles(state.chain))
        .put("currentPlayer", state.currentPlayer).put("consecutivePasses", state.consecutivePasses)
        .put("winner", state.winner ?: JSONObject.NULL).put("roundPoints", state.roundPoints)
        .put("message", state.message).put("finished", state.finished).toString()
}
private fun dominoFullStateFromJson(json: JSONObject): DominoState {
    fun readTiles(array: JSONArray) = List(array.length()) { decodeDominoTile(array.getJSONObject(it)) }
    val handsJson = json.getJSONArray("hands")
    return DominoState(
        hands = List(handsJson.length()) { readTiles(handsJson.getJSONArray(it)) },
        boneyard = readTiles(json.getJSONArray("boneyard")),
        chain = readTiles(json.getJSONArray("chain")),
        currentPlayer = json.getInt("currentPlayer"),
        consecutivePasses = json.optInt("consecutivePasses"),
        winner = if (json.isNull("winner")) null else json.getInt("winner"),
        roundPoints = json.optInt("roundPoints"), message = json.optString("message"),
        finished = json.optBoolean("finished")
    )
}

private fun clientDominoState(publicJson: JSONObject, privateHand: List<DominoTile>, seat: Int): DominoState {
    val chainJson = publicJson.getJSONArray("chain")
    val chain = List(chainJson.length()) { decodeDominoTile(chainJson.getJSONObject(it)) }
    val count = publicJson.optInt("boneyardCount", 0).coerceAtLeast(0)
    val boneyard = List(count) { DominoTile(-1000 - it, 0, 0) }
    val counts = publicJson.getJSONArray("handCounts")
    val hands = MutableList(counts.length()) { i ->
        if (i == seat) privateHand else List(counts.optInt(i, 0).coerceAtLeast(0)) { n ->
            DominoTile(-2000 - i * 100 - n, 0, 0)
        }
    }
    return DominoState(
        hands = hands,
        boneyard = boneyard,
        chain = chain,
        currentPlayer = publicJson.optInt("currentPlayer", 0),
        consecutivePasses = publicJson.optInt("consecutivePasses", 0),
        winner = publicJson.optInt("winner", -1).takeIf { it >= 0 },
        roundPoints = publicJson.optInt("roundPoints", 0),
        message = publicJson.optString("message", ""),
        finished = publicJson.optBoolean("finished", false)
    )
}

@Composable
fun DominoesOnlineScreen(onBack: () -> Unit, roomMode: String = "BOTH") {
    val context = LocalContext.current
    val savedMatches = remember(context) { context.getSharedPreferences("yalla_saved_matches", 0) }
    val restoredDominoState = remember(savedMatches) {
        runCatching { savedMatches.getString("domino_state", null)?.let { dominoFullStateFromJson(JSONObject(it)) } }.getOrNull()
    }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var network by remember { mutableStateOf<LocalRoomNetwork?>(null) }
    var internetRoomCode by remember { mutableStateOf<String?>(null) }
    var rooms by remember { mutableStateOf<List<Triple<String, String, Int>>>(emptyList()) }
    var roomName by remember { mutableStateOf("Yalla Dominoes") }
    var status by remember { mutableStateOf(if (restoredDominoState != null) "تم العثور على مباراة دومينو محفوظة. استضف غرفة جديدة لاستكمالها." else "أنشئ غرفة أو ابحث عن غرفة صديقك على نفس شبكة Wi‑Fi أو Hotspot.") }
    var connected by remember { mutableStateOf(false) }
    var isHost by remember { mutableStateOf(false) }
    var seat by remember { mutableIntStateOf(-1) }
    var playerCount by remember { mutableIntStateOf(restoredDominoState?.playerCount ?: 2) }
    var hostClientIds by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var clientPlayerIds by remember { mutableStateOf<Map<Int, String>>(runCatching {
        val stored = savedMatches.getString("domino_player_ids", null)
        if (stored != null) {
            val obj = JSONObject(stored)
            buildMap { obj.keys().forEach { key -> put(key.toInt(), obj.getString(key)) } }
        } else {
            savedMatches.getString("domino_remote_player", null)?.let { mapOf(1 to it) } ?: emptyMap()
        }
    }.getOrDefault(emptyMap())) }
    var hostState by remember { mutableStateOf<DominoState?>(restoredDominoState) }
    var publicState by remember { mutableStateOf<JSONObject?>(null) }
    var privateHand by remember { mutableStateOf<List<DominoTile>?>(null) }
    var selectedTileId by remember { mutableStateOf<Int?>(null) }
    var pendingPermissionAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val wifiPermission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.NEARBY_WIFI_DEVICES
        else Manifest.permission.ACCESS_FINE_LOCATION
    val wifiPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val action = pendingPermissionAction
        pendingPermissionAction = null
        if (granted) action?.invoke() else status = "يلزم السماح بالوصول إلى الأجهزة القريبة لاكتشاف غرف اللعب."
    }
    fun withWifiPermission(action: () -> Unit) {
        if (context.checkSelfPermission(wifiPermission) == PackageManager.PERMISSION_GRANTED) action()
        else {
            pendingPermissionAction = action
            wifiPermissionLauncher.launch(wifiPermission)
        }
    }

    fun publishHostState() {
        val state = hostState ?: return
        val ids = JSONObject().apply {
            clientPlayerIds.forEach { (playerSeat, stableId) -> put(playerSeat.toString(), stableId) }
        }
        savedMatches.edit().putString("domino_state", dominoFullStateJson(state))
            .putString("domino_player_ids", ids.toString()).remove("domino_remote_player").apply()
        network?.broadcast("domino_public", dominoPublicState(state))
        hostClientIds.forEach { (playerSeat, clientId) ->
            network?.sendToClient(clientId, "domino_hand", dominoPrivateHand(state.hands[playerSeat]))
        }
    }

    fun applyHostAction(player: Int, action: JSONObject) {
        val state = hostState ?: return
        if (state.finished || player != state.currentPlayer) return
        try {
            val next = when (action.getString("action")) {
                "play" -> {
                    val tileId = action.getInt("tileId")
                    val side = if (action.optString("side") == "LEFT") EndSide.LEFT else EndSide.RIGHT
                    DominoesEngine.play(state, player, tileId, side)
                }
                "draw" -> DominoesEngine.draw(state, player)
                "pass" -> DominoesEngine.pass(state, player)
                else -> return
            }
            hostState = next
            publishHostState()
            status = next.message
            selectedTileId = null
        } catch (e: Exception) {
            status = e.message ?: "الحركة غير مسموحة"
        }
    }

    DisposableEffect(context) {
        val manager = LocalRoomNetwork(context, object : LocalRoomNetwork.Listener {
            override fun onInternetRoomReady(roomCode: String, joinUrl: String, isHost: Boolean) {
                mainHandler.post { internetRoomCode = roomCode; status = if (isHost) "غرفة الإنترنت جاهزة: $roomCode" else "انضممت إلى غرفة الإنترنت: $roomCode" }
            }
            override fun onRoomFound(name: String, host: String, port: Int) {
                mainHandler.post { rooms = rooms.filterNot { it.first == name } + Triple(name, host, port) }
            }
            override fun onRoomLost(name: String) {
                mainHandler.post { rooms = rooms.filterNot { it.first == name } }
            }
            override fun onConnected(host: Boolean) {
                mainHandler.post {
                    connected = true
                    isHost = host
                    status = if (host) "الغرفة جاهزة. انتظر ${playerCount - 1} لاعبين." else "اتصلت بالمضيف، جاري استلام توزيع الأوراق..."
                }
            }
            override fun onPacket(senderId: String, type: String, payload: String) {
                mainHandler.post {
                    when (type) {
                        "join" -> if (isHost) {
                            val returningPlayerId = runCatching { JSONObject(payload).optString("playerId") }.getOrDefault("")
                            val returningSeat = clientPlayerIds.entries.firstOrNull {
                                returningPlayerId.isNotBlank() && it.value == returningPlayerId
                            }?.key
                            // Server and client handshakes may both announce the same join.
                            // Re-send the assigned seat/state instead of allocating twice.
                            val alreadyAssignedSeat = hostClientIds.entries.firstOrNull { it.value == senderId }?.key
                            if (alreadyAssignedSeat != null) {
                                network?.sendToClient(senderId, "domino_seat", alreadyAssignedSeat.toString())
                                if (hostState != null) publishHostState()
                                status = "اللاعب ${'
                                (1 until playerCount).firstOrNull { it !in hostClientIds.keys && it !in clientPlayerIds.keys }
                            } else null
                            if (freeSeat != null && freeSeat in 1 until playerCount && freeSeat !in hostClientIds.keys) {
                                val isResume = hostState != null && returningSeat == freeSeat
                                hostClientIds = hostClientIds + (freeSeat to senderId)
                                if (returningPlayerId.isNotBlank()) {
                                    clientPlayerIds = clientPlayerIds + (freeSeat to returningPlayerId)
                                    val ids = JSONObject().apply {
                                        clientPlayerIds.forEach { (playerSeat, stableId) -> put(playerSeat.toString(), stableId) }
                                    }
                                    savedMatches.edit().putString("domino_player_ids", ids.toString()).apply()
                                }
                                network?.sendToClient(senderId, "domino_seat", freeSeat.toString())
                                if (hostState == null && hostClientIds.size == playerCount - 1) {
                                    hostState = DominoesEngine.newGame(playerCount)
                                    publishHostState()
                                    status = "اكتمل عدد اللاعبين. بدأت المباراة."
                                } else if (hostState != null) {
                                    publishHostState()
                                    status = if (isResume) "عاد اللاعب إلى مقعده واستُعيدت المباراة." else "تمت استعادة المباراة المحفوظة."
                                } else {
                                    network?.sendToClient(senderId, "domino_wait", "في انتظار اكتمال اللاعبين: ${hostClientIds.size + 1}/$playerCount")
                                    status = "انضم لاعب ${hostClientIds.size + 1}/$playerCount"
                                }
                            } else {
                                network?.sendToClient(senderId, "room_full", "الغرفة مكتملة أو أن الدعوة تخص لاعبًا غير مسجل في المباراة المحفوظة")
                            }
                        }
                        "domino_action" -> if (isHost) {
                            val player = hostClientIds.entries.firstOrNull { it.value == senderId }?.key
                            if (player != null) applyHostAction(player, JSONObject(payload))
                        }
                        "domino_seat" -> {
                            seat = payload.toIntOrNull() ?: -1
                            status = "تم تخصيص المقعد ${seat + 1}. في انتظار توزيع الأوراق."
                        }
                        "domino_wait" -> {
                            publicState = null
                            privateHand = null
                            status = payload
                        }
                        "domino_public" -> {
                            publicState = JSONObject(payload)
                            status = publicState?.optString("message", "المباراة جارية") ?: "المباراة جارية"
                            selectedTileId = null
                        }
                        "domino_hand" -> {
                            val array = JSONArray(payload)
                            privateHand = List(array.length()) { decodeDominoTile(array.getJSONObject(it)) }
                        }
                        "room_full" -> {
                            status = payload
                            connected = false
                            seat = -1
                            network?.disconnectFromRoom()
                        }
                    }
                }
            }
            override fun onClientDisconnected(clientId: String) {
                mainHandler.post {
                    if (isHost) {
                        val disconnectedSeat = hostClientIds.entries.firstOrNull { it.value == clientId }?.key
                        if (disconnectedSeat != null) {
                            hostClientIds = hostClientIds - disconnectedSeat
                            // Keep the saved stable ID so the same device can reclaim its seat.
                            status = "انقطع اتصال اللاعب ${disconnectedSeat + 1}. احتفظنا بالمباراة؛ يمكنه العودة بنفس الدعوة."
                        }
                    }
                }
            }
            override fun onDisconnected(reason: String) {
                mainHandler.post {
                    if (!isHost) {
                        connected = false
                        seat = -1
                        status = "انقطع الاتصال: $reason"
                    }
                }
            }
            override fun onError(message: String) {
                mainHandler.post { status = message }
            }
        })
        network = manager
        onDispose {
            manager.close()
            network = null
            mainHandler.removeCallbacksAndMessages(null)
        }
    }

    val displayState = if (isHost) hostState else {
        val pub = publicState
        val hand = privateHand
        if (pub != null && hand != null && seat in 1 until (pub.optJSONArray("handCounts")?.length() ?: 0))
            clientDominoState(pub, hand, seat) else null
    }
    val ownSeat = if (isHost) 0 else seat
    val ownHand = displayState?.hands?.getOrNull(ownSeat).orEmpty()
    val selectedTile = ownHand.firstOrNull { it.id == selectedTileId }
    val legalSides = if (displayState != null && selectedTile != null) DominoesEngine.legalSides(displayState, selectedTile) else emptySet()
    val isMyTurn = displayState != null && ownSeat >= 0 && displayState.currentPlayer == ownSeat && !displayState.finished
    val canDraw = isMyTurn && ownHand.none { DominoesEngine.legalSides(displayState!!, it).isNotEmpty() } && displayState!!.boneyard.isNotEmpty()
    val canPass = isMyTurn && ownHand.none { DominoesEngine.legalSides(displayState!!, it).isNotEmpty() } && displayState!!.boneyard.isEmpty()

    Surface(Modifier.fillMaxSize(), color = OnlineBg) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹ رجوع", color = OnlineGold, modifier = Modifier.clickable(onClick = onBack))
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("دومينو أونلاين", color = OnlineIvory, fontSize = 23.sp)
                    Text("2 أو 4 لاعبين · Wi‑Fi / Hotspot", color = Color.LightGray, fontSize = 11.sp)
                }
            }
            if (!connected || isHost) {
                RoomInviteControls(
                    gameKey = "Dominoes",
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
                    onJoinInternet = { code, url -> status = "جاري الانضمام إلى غرفة الإنترنت..."; network?.joinInternetRoom(code, "Dominoes", url) }
                    )
            }
            if (!connected) {
                Column(Modifier.fillMaxWidth().background(Color(0xFF102B24), RoundedCornerShape(15.dp)).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("إنشاء غرفة", color = OnlineIvory)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = playerCount == 2, onClick = { playerCount = 2 }, label = { Text("لاعبان") })
                        FilterChip(selected = playerCount == 4, onClick = { playerCount = 4 }, label = { Text("4 لاعبين") })
                    }
                    OutlinedTextField(value = roomName, onValueChange = { roomName = it.take(32) },
                        modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("اسم الغرفة") })
                    if (roomMode != "JOIN") {
Button(onClick = { withWifiPermission {
                        status = "جاري تشغيل الغرفة..."
                        network?.startHosting(roomName.ifBlank { "Yalla Dominoes" })
                    } }, modifier = Modifier.fillMaxWidth()) { Text("استضافة مباراة") }
}
                    Divider(color = Color.White.copy(alpha = .15f))
                    if (roomMode != "CREATE") {
Button(onClick = { withWifiPermission {
                        rooms = emptyList()
                        status = "جاري البحث عن الغرف..."
                        network?.startDiscovery()
                    } }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF253A4A))) {
                        Text("البحث عن مباراة")
                    }
}
                    if (roomMode != "CREATE") {
rooms.forEach { room ->
                        Row(Modifier.fillMaxWidth().background(Color(0xFF1B3A30), RoundedCornerShape(10.dp)).padding(9.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(room.first, color = OnlineIvory)
                                Text(room.second, color = Color.LightGray, fontSize = 10.sp)
                            }
                            TextButton(onClick = {
                                network?.stopDiscovery()
                                status = "جاري الاتصال..."
                                network?.joinRoom(room.second, room.third)
                            }) { Text("انضمام") }
                        }
                    }
}

                }
            } else {
                Text(status, color = OnlineGold, fontSize = 12.sp)
                if (displayState == null) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(color = OnlineGold)
                            Text(if (isHost) "الغرفة جاهزة — ${hostClientIds.size + 1}/$playerCount" else "جارٍ استلام مقعدك وقطعك من المضيف", color = OnlineIvory)
                        }
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("أنت: اللاعب ${ownSeat + 1} من ${displayState.playerCount}", color = OnlineIvory)
                        Text("قطع اللاعبين: " + displayState.hands.mapIndexed { index, hand -> "ل${index + 1}: ${hand.size}" }.joinToString(" · "),
                            color = Color.LightGray, fontSize = 10.sp)
                    }
                    Text("الدور: اللاعب ${displayState.currentPlayer + 1}", color = if (isMyTurn) OnlineGold else Color.LightGray)
                    if (displayState.playerCount == 4) {
                        val topSeat = (ownSeat + 2) % 4
                        val leftSeat = (ownSeat + 3) % 4
                        val rightSeat = (ownSeat + 1) % 4
                        OnlineDominoOpponentRack(topSeat, displayState.hands[topSeat].size,
                            displayState.currentPlayer == topSeat, vertical = false)
                        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            OnlineDominoOpponentRack(leftSeat, displayState.hands[leftSeat].size,
                                displayState.currentPlayer == leftSeat, vertical = true)
                            OnlineDominoBoard(displayState, Modifier.weight(1f).fillMaxHeight())
                            OnlineDominoOpponentRack(rightSeat, displayState.hands[rightSeat].size,
                                displayState.currentPlayer == rightSeat, vertical = true)
                        }
                    } else {
                        val opponent = if (ownSeat == 0) 1 else 0
                        OnlineDominoOpponentRack(opponent, displayState.hands[opponent].size,
                            displayState.currentPlayer == opponent, vertical = false)
                        OnlineDominoBoard(displayState, Modifier.weight(1f).fillMaxWidth())
                    }

                    Text("قطعك (${ownHand.size})", color = OnlineIvory)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        ownHand.forEach { tile ->
                            val active = tile.id == selectedTileId
                            OnlineDominoTile(
                                tile = tile,
                                vertical = tile.first == tile.second,
                                compact = false,
                                selected = active,
                                enabled = isMyTurn,
                                onClick = { selectedTileId = tile.id }
                            )
                        }
                    }
                    if (isMyTurn && !displayState.finished) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Button(onClick = {
                                val tile = selectedTile
                                if (tile != null && EndSide.LEFT in legalSides) {
                                    val action = JSONObject().put("action", "play").put("tileId", tile.id).put("side", "LEFT")
                                    if (isHost) applyHostAction(0, action) else network?.send("domino_action", action.toString())
                                }
                            }, enabled = selectedTile != null && EndSide.LEFT in legalSides, modifier = Modifier.weight(1f)) { Text("يسار") }
                            Button(onClick = {
                                val tile = selectedTile
                                if (tile != null && EndSide.RIGHT in legalSides) {
                                    val action = JSONObject().put("action", "play").put("tileId", tile.id).put("side", "RIGHT")
                                    if (isHost) applyHostAction(0, action) else network?.send("domino_action", action.toString())
                                }
                            }, enabled = selectedTile != null && EndSide.RIGHT in legalSides, modifier = Modifier.weight(1f)) { Text("يمين") }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            OutlinedButton(onClick = {
                                val action = JSONObject().put("action", "draw")
                                if (isHost) applyHostAction(0, action) else network?.send("domino_action", action.toString())
                            }, enabled = canDraw, modifier = Modifier.weight(1f)) { Text("سحب") }
                            OutlinedButton(onClick = {
                                val action = JSONObject().put("action", "pass")
                                if (isHost) applyHostAction(0, action) else network?.send("domino_action", action.toString())
                            }, enabled = canPass, modifier = Modifier.weight(1f)) { Text("تمرير") }
                        }
                    }
                    if (displayState.finished && isHost) {
                        Button(onClick = {
                            hostState = DominoesEngine.newGame(playerCount)
                            publishHostState()
                            status = "بدأت جولة جديدة"
                        }, modifier = Modifier.fillMaxWidth()) { Text("جولة جديدة") }
                    }
                }
            }
            Text(status, color = Color.LightGray, fontSize = 10.sp)
        }
    }
}


@Composable
private fun OnlineDominoOpponentRack(player: Int, count: Int, active: Boolean, vertical: Boolean) {
    val rack: @Composable () -> Unit = {
        if (vertical) {
            Column(
                Modifier.width(27.dp).background(OnlineFelt, RoundedCornerShape(9.dp)).padding(3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text("ل${player + 1}", color = if (active) OnlineGold else OnlineIvory, fontSize = 8.sp)
                repeat(count.coerceAtMost(7)) { OnlineDominoBack(vertical = true) }
            }
        } else {
            Column(
                Modifier.fillMaxWidth().background(OnlineFelt, RoundedCornerShape(9.dp)).padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text("اللاعب ${player + 1} ${if (active) "• دوره" else ""}", color = if (active) OnlineGold else OnlineIvory, fontSize = 9.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                    repeat(count.coerceAtMost(14)) { OnlineDominoBack() }
                }
            }
        }
    }
    rack()
}

@Composable
private fun OnlineDominoBoard(state: DominoState, modifier: Modifier = Modifier) {
    Column(
        modifier.background(OnlineFelt, RoundedCornerShape(16.dp)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("الطاولة", color = OnlineIvory)
        Row(
            Modifier.fillMaxWidth().weight(1f, fill = false).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            state.chain.forEach { tile ->
                OnlineDominoTile(tile = tile, vertical = tile.first == tile.second, compact = true)
            }
            if (state.chain.isEmpty()) Text("ابدأ السلسلة بوضع أي قطعة", color = Color.LightGray)
        }
        Text("المخزن: ${state.boneyard.size} · ${state.message}", color = Color.White, fontSize = 10.sp)
        Text("نقاط الجولة: ${state.roundPoints}", color = OnlineGold, fontSize = 11.sp)
    }
}

@Composable
private fun OnlineDominoBack(vertical: Boolean = false) {
    Box(
        Modifier.width(if (vertical) 18.dp else 22.dp).height(if (vertical) 28.dp else 35.dp)
            .shadow(2.dp, RoundedCornerShape(4.dp))
            .background(Color(0xFF182B39), RoundedCornerShape(4.dp))
            .border(1.dp, OnlineGold.copy(alpha = 0.75f), RoundedCornerShape(4.dp)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(7.dp).background(OnlineGold, RoundedCornerShape(50))
        )
    }
}

@Composable
private fun OnlineDominoTile(
    tile: DominoTile,
    vertical: Boolean,
    compact: Boolean,
    selected: Boolean = false,
    enabled: Boolean = false,
    onClick: () -> Unit = {}
) {
    val width = if (vertical) { if (compact) 34.dp else 43.dp } else { if (compact) 48.dp else 58.dp }
    val height = if (vertical) { if (compact) 50.dp else 64.dp } else { if (compact) 25.dp else 35.dp }
    val shape = RoundedCornerShape(6.dp)
    Column(
        Modifier.width(width).height(height)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .shadow(if (selected) 7.dp else 2.dp, shape)
            .background(if (selected) Color(0xFFFFE4A8) else OnlineIvory, shape)
            .border(if (selected) 2.dp else 1.dp, if (selected) OnlineGold else Color(0xFFBDB39F), shape)
            .padding(if (vertical) 3.dp else 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (vertical) {
            OnlinePipHalf(tile.first, Modifier.weight(1f).fillMaxWidth())
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF9A907F)))
            OnlinePipHalf(tile.second, Modifier.weight(1f).fillMaxWidth())
        } else {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                OnlinePipHalf(tile.first, Modifier.weight(1f).fillMaxHeight())
                Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 2.dp).background(Color(0xFF9A907F)))
                OnlinePipHalf(tile.second, Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun OnlinePipHalf(value: Int, modifier: Modifier = Modifier) {
    Canvas(modifier.padding(2.dp)) {
        val w = size.width
        val h = size.height
        val r = size.minDimension * .105f
        val left = w * .23f
        val centerX = w * .5f
        val right = w * .77f
        val top = h * .22f
        val centerY = h * .5f
        val bottom = h * .78f
        val points = when (value) {
            0 -> emptyList()
            1 -> listOf(Offset(centerX, centerY))
            2 -> listOf(Offset(left, top), Offset(right, bottom))
            3 -> listOf(Offset(left, top), Offset(centerX, centerY), Offset(right, bottom))
            4 -> listOf(Offset(left, top), Offset(right, top), Offset(left, bottom), Offset(right, bottom))
            5 -> listOf(Offset(left, top), Offset(right, top), Offset(centerX, centerY), Offset(left, bottom), Offset(right, bottom))
            else -> listOf(Offset(left, top), Offset(right, top), Offset(left, centerY), Offset(right, centerY), Offset(left, bottom), Offset(right, bottom))
        }
        points.forEach { drawCircle(Color(0xFF1C2823), r, it) }
    }
}
}{alreadyAssignedSeat + 1} متصل بالغرفة."
                                return@post
                            }
                            val freeSeat = returningSeat ?: if (hostState == null) {
                                (1 until playerCount).firstOrNull { it !in hostClientIds.keys && it !in clientPlayerIds.keys }
                            } else null
                            if (freeSeat != null && freeSeat in 1 until playerCount && freeSeat !in hostClientIds.keys) {
                                val isResume = hostState != null && returningSeat == freeSeat
                                hostClientIds = hostClientIds + (freeSeat to senderId)
                                if (returningPlayerId.isNotBlank()) {
                                    clientPlayerIds = clientPlayerIds + (freeSeat to returningPlayerId)
                                    val ids = JSONObject().apply {
                                        clientPlayerIds.forEach { (playerSeat, stableId) -> put(playerSeat.toString(), stableId) }
                                    }
                                    savedMatches.edit().putString("domino_player_ids", ids.toString()).apply()
                                }
                                network?.sendToClient(senderId, "domino_seat", freeSeat.toString())
                                if (hostState == null && hostClientIds.size == playerCount - 1) {
                                    hostState = DominoesEngine.newGame(playerCount)
                                    publishHostState()
                                    status = "اكتمل عدد اللاعبين. بدأت المباراة."
                                } else if (hostState != null) {
                                    publishHostState()
                                    status = if (isResume) "عاد اللاعب إلى مقعده واستُعيدت المباراة." else "تمت استعادة المباراة المحفوظة."
                                } else {
                                    network?.sendToClient(senderId, "domino_wait", "في انتظار اكتمال اللاعبين: ${hostClientIds.size + 1}/$playerCount")
                                    status = "انضم لاعب ${hostClientIds.size + 1}/$playerCount"
                                }
                            } else {
                                network?.sendToClient(senderId, "room_full", "الغرفة مكتملة أو أن الدعوة تخص لاعبًا غير مسجل في المباراة المحفوظة")
                            }
                        }
                        "domino_action" -> if (isHost) {
                            val player = hostClientIds.entries.firstOrNull { it.value == senderId }?.key
                            if (player != null) applyHostAction(player, JSONObject(payload))
                        }
                        "domino_seat" -> {
                            seat = payload.toIntOrNull() ?: -1
                            status = "تم تخصيص المقعد ${seat + 1}. في انتظار توزيع الأوراق."
                        }
                        "domino_wait" -> {
                            publicState = null
                            privateHand = null
                            status = payload
                        }
                        "domino_public" -> {
                            publicState = JSONObject(payload)
                            status = publicState?.optString("message", "المباراة جارية") ?: "المباراة جارية"
                            selectedTileId = null
                        }
                        "domino_hand" -> {
                            val array = JSONArray(payload)
                            privateHand = List(array.length()) { decodeDominoTile(array.getJSONObject(it)) }
                        }
                        "room_full" -> {
                            status = payload
                            connected = false
                            seat = -1
                            network?.disconnectFromRoom()
                        }
                    }
                }
            }
            override fun onClientDisconnected(clientId: String) {
                mainHandler.post {
                    if (isHost) {
                        val disconnectedSeat = hostClientIds.entries.firstOrNull { it.value == clientId }?.key
                        if (disconnectedSeat != null) {
                            hostClientIds = hostClientIds - disconnectedSeat
                            // Keep the saved stable ID so the same device can reclaim its seat.
                            status = "انقطع اتصال اللاعب ${disconnectedSeat + 1}. احتفظنا بالمباراة؛ يمكنه العودة بنفس الدعوة."
                        }
                    }
                }
            }
            override fun onDisconnected(reason: String) {
                mainHandler.post {
                    if (!isHost) {
                        connected = false
                        seat = -1
                        status = "انقطع الاتصال: $reason"
                    }
                }
            }
            override fun onError(message: String) {
                mainHandler.post { status = message }
            }
        })
        network = manager
        onDispose {
            manager.close()
            network = null
            mainHandler.removeCallbacksAndMessages(null)
        }
    }

    val displayState = if (isHost) hostState else {
        val pub = publicState
        val hand = privateHand
        if (pub != null && hand != null && seat in 1 until (pub.optJSONArray("handCounts")?.length() ?: 0))
            clientDominoState(pub, hand, seat) else null
    }
    val ownSeat = if (isHost) 0 else seat
    val ownHand = displayState?.hands?.getOrNull(ownSeat).orEmpty()
    val selectedTile = ownHand.firstOrNull { it.id == selectedTileId }
    val legalSides = if (displayState != null && selectedTile != null) DominoesEngine.legalSides(displayState, selectedTile) else emptySet()
    val isMyTurn = displayState != null && ownSeat >= 0 && displayState.currentPlayer == ownSeat && !displayState.finished
    val canDraw = isMyTurn && ownHand.none { DominoesEngine.legalSides(displayState!!, it).isNotEmpty() } && displayState!!.boneyard.isNotEmpty()
    val canPass = isMyTurn && ownHand.none { DominoesEngine.legalSides(displayState!!, it).isNotEmpty() } && displayState!!.boneyard.isEmpty()

    Surface(Modifier.fillMaxSize(), color = OnlineBg) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹ رجوع", color = OnlineGold, modifier = Modifier.clickable(onClick = onBack))
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("دومينو أونلاين", color = OnlineIvory, fontSize = 23.sp)
                    Text("2 أو 4 لاعبين · Wi‑Fi / Hotspot", color = Color.LightGray, fontSize = 11.sp)
                }
            }
            if (!connected || isHost) {
                RoomInviteControls(
                    gameKey = "Dominoes",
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
                    onJoinInternet = { code, url -> status = "جاري الانضمام إلى غرفة الإنترنت..."; network?.joinInternetRoom(code, "Dominoes", url) }
                    )
            }
            if (!connected) {
                Column(Modifier.fillMaxWidth().background(Color(0xFF102B24), RoundedCornerShape(15.dp)).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("إنشاء غرفة", color = OnlineIvory)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = playerCount == 2, onClick = { playerCount = 2 }, label = { Text("لاعبان") })
                        FilterChip(selected = playerCount == 4, onClick = { playerCount = 4 }, label = { Text("4 لاعبين") })
                    }
                    OutlinedTextField(value = roomName, onValueChange = { roomName = it.take(32) },
                        modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("اسم الغرفة") })
                    if (roomMode != "JOIN") {
Button(onClick = { withWifiPermission {
                        status = "جاري تشغيل الغرفة..."
                        network?.startHosting(roomName.ifBlank { "Yalla Dominoes" })
                    } }, modifier = Modifier.fillMaxWidth()) { Text("استضافة مباراة") }
}
                    Divider(color = Color.White.copy(alpha = .15f))
                    if (roomMode != "CREATE") {
Button(onClick = { withWifiPermission {
                        rooms = emptyList()
                        status = "جاري البحث عن الغرف..."
                        network?.startDiscovery()
                    } }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF253A4A))) {
                        Text("البحث عن مباراة")
                    }
}
                    if (roomMode != "CREATE") {
rooms.forEach { room ->
                        Row(Modifier.fillMaxWidth().background(Color(0xFF1B3A30), RoundedCornerShape(10.dp)).padding(9.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(room.first, color = OnlineIvory)
                                Text(room.second, color = Color.LightGray, fontSize = 10.sp)
                            }
                            TextButton(onClick = {
                                network?.stopDiscovery()
                                status = "جاري الاتصال..."
                                network?.joinRoom(room.second, room.third)
                            }) { Text("انضمام") }
                        }
                    }
}

                }
            } else {
                Text(status, color = OnlineGold, fontSize = 12.sp)
                if (displayState == null) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(color = OnlineGold)
                            Text(if (isHost) "الغرفة جاهزة — ${hostClientIds.size + 1}/$playerCount" else "جارٍ استلام مقعدك وقطعك من المضيف", color = OnlineIvory)
                        }
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("أنت: اللاعب ${ownSeat + 1} من ${displayState.playerCount}", color = OnlineIvory)
                        Text("قطع اللاعبين: " + displayState.hands.mapIndexed { index, hand -> "ل${index + 1}: ${hand.size}" }.joinToString(" · "),
                            color = Color.LightGray, fontSize = 10.sp)
                    }
                    Text("الدور: اللاعب ${displayState.currentPlayer + 1}", color = if (isMyTurn) OnlineGold else Color.LightGray)
                    if (displayState.playerCount == 4) {
                        val topSeat = (ownSeat + 2) % 4
                        val leftSeat = (ownSeat + 3) % 4
                        val rightSeat = (ownSeat + 1) % 4
                        OnlineDominoOpponentRack(topSeat, displayState.hands[topSeat].size,
                            displayState.currentPlayer == topSeat, vertical = false)
                        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            OnlineDominoOpponentRack(leftSeat, displayState.hands[leftSeat].size,
                                displayState.currentPlayer == leftSeat, vertical = true)
                            OnlineDominoBoard(displayState, Modifier.weight(1f).fillMaxHeight())
                            OnlineDominoOpponentRack(rightSeat, displayState.hands[rightSeat].size,
                                displayState.currentPlayer == rightSeat, vertical = true)
                        }
                    } else {
                        val opponent = if (ownSeat == 0) 1 else 0
                        OnlineDominoOpponentRack(opponent, displayState.hands[opponent].size,
                            displayState.currentPlayer == opponent, vertical = false)
                        OnlineDominoBoard(displayState, Modifier.weight(1f).fillMaxWidth())
                    }

                    Text("قطعك (${ownHand.size})", color = OnlineIvory)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        ownHand.forEach { tile ->
                            val active = tile.id == selectedTileId
                            OnlineDominoTile(
                                tile = tile,
                                vertical = tile.first == tile.second,
                                compact = false,
                                selected = active,
                                enabled = isMyTurn,
                                onClick = { selectedTileId = tile.id }
                            )
                        }
                    }
                    if (isMyTurn && !displayState.finished) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Button(onClick = {
                                val tile = selectedTile
                                if (tile != null && EndSide.LEFT in legalSides) {
                                    val action = JSONObject().put("action", "play").put("tileId", tile.id).put("side", "LEFT")
                                    if (isHost) applyHostAction(0, action) else network?.send("domino_action", action.toString())
                                }
                            }, enabled = selectedTile != null && EndSide.LEFT in legalSides, modifier = Modifier.weight(1f)) { Text("يسار") }
                            Button(onClick = {
                                val tile = selectedTile
                                if (tile != null && EndSide.RIGHT in legalSides) {
                                    val action = JSONObject().put("action", "play").put("tileId", tile.id).put("side", "RIGHT")
                                    if (isHost) applyHostAction(0, action) else network?.send("domino_action", action.toString())
                                }
                            }, enabled = selectedTile != null && EndSide.RIGHT in legalSides, modifier = Modifier.weight(1f)) { Text("يمين") }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            OutlinedButton(onClick = {
                                val action = JSONObject().put("action", "draw")
                                if (isHost) applyHostAction(0, action) else network?.send("domino_action", action.toString())
                            }, enabled = canDraw, modifier = Modifier.weight(1f)) { Text("سحب") }
                            OutlinedButton(onClick = {
                                val action = JSONObject().put("action", "pass")
                                if (isHost) applyHostAction(0, action) else network?.send("domino_action", action.toString())
                            }, enabled = canPass, modifier = Modifier.weight(1f)) { Text("تمرير") }
                        }
                    }
                    if (displayState.finished && isHost) {
                        Button(onClick = {
                            hostState = DominoesEngine.newGame(playerCount)
                            publishHostState()
                            status = "بدأت جولة جديدة"
                        }, modifier = Modifier.fillMaxWidth()) { Text("جولة جديدة") }
                    }
                }
            }
            Text(status, color = Color.LightGray, fontSize = 10.sp)
        }
    }
}


@Composable
private fun OnlineDominoOpponentRack(player: Int, count: Int, active: Boolean, vertical: Boolean) {
    val rack: @Composable () -> Unit = {
        if (vertical) {
            Column(
                Modifier.width(27.dp).background(OnlineFelt, RoundedCornerShape(9.dp)).padding(3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text("ل${player + 1}", color = if (active) OnlineGold else OnlineIvory, fontSize = 8.sp)
                repeat(count.coerceAtMost(7)) { OnlineDominoBack(vertical = true) }
            }
        } else {
            Column(
                Modifier.fillMaxWidth().background(OnlineFelt, RoundedCornerShape(9.dp)).padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text("اللاعب ${player + 1} ${if (active) "• دوره" else ""}", color = if (active) OnlineGold else OnlineIvory, fontSize = 9.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                    repeat(count.coerceAtMost(14)) { OnlineDominoBack() }
                }
            }
        }
    }
    rack()
}

@Composable
private fun OnlineDominoBoard(state: DominoState, modifier: Modifier = Modifier) {
    Column(
        modifier.background(OnlineFelt, RoundedCornerShape(16.dp)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("الطاولة", color = OnlineIvory)
        Row(
            Modifier.fillMaxWidth().weight(1f, fill = false).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            state.chain.forEach { tile ->
                OnlineDominoTile(tile = tile, vertical = tile.first == tile.second, compact = true)
            }
            if (state.chain.isEmpty()) Text("ابدأ السلسلة بوضع أي قطعة", color = Color.LightGray)
        }
        Text("المخزن: ${state.boneyard.size} · ${state.message}", color = Color.White, fontSize = 10.sp)
        Text("نقاط الجولة: ${state.roundPoints}", color = OnlineGold, fontSize = 11.sp)
    }
}

@Composable
private fun OnlineDominoBack(vertical: Boolean = false) {
    Box(
        Modifier.width(if (vertical) 18.dp else 22.dp).height(if (vertical) 28.dp else 35.dp)
            .shadow(2.dp, RoundedCornerShape(4.dp))
            .background(Color(0xFF182B39), RoundedCornerShape(4.dp))
            .border(1.dp, OnlineGold.copy(alpha = 0.75f), RoundedCornerShape(4.dp)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(7.dp).background(OnlineGold, RoundedCornerShape(50))
        )
    }
}

@Composable
private fun OnlineDominoTile(
    tile: DominoTile,
    vertical: Boolean,
    compact: Boolean,
    selected: Boolean = false,
    enabled: Boolean = false,
    onClick: () -> Unit = {}
) {
    val width = if (vertical) { if (compact) 34.dp else 43.dp } else { if (compact) 48.dp else 58.dp }
    val height = if (vertical) { if (compact) 50.dp else 64.dp } else { if (compact) 25.dp else 35.dp }
    val shape = RoundedCornerShape(6.dp)
    Column(
        Modifier.width(width).height(height)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .shadow(if (selected) 7.dp else 2.dp, shape)
            .background(if (selected) Color(0xFFFFE4A8) else OnlineIvory, shape)
            .border(if (selected) 2.dp else 1.dp, if (selected) OnlineGold else Color(0xFFBDB39F), shape)
            .padding(if (vertical) 3.dp else 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (vertical) {
            OnlinePipHalf(tile.first, Modifier.weight(1f).fillMaxWidth())
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF9A907F)))
            OnlinePipHalf(tile.second, Modifier.weight(1f).fillMaxWidth())
        } else {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                OnlinePipHalf(tile.first, Modifier.weight(1f).fillMaxHeight())
                Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 2.dp).background(Color(0xFF9A907F)))
                OnlinePipHalf(tile.second, Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun OnlinePipHalf(value: Int, modifier: Modifier = Modifier) {
    Canvas(modifier.padding(2.dp)) {
        val w = size.width
        val h = size.height
        val r = size.minDimension * .105f
        val left = w * .23f
        val centerX = w * .5f
        val right = w * .77f
        val top = h * .22f
        val centerY = h * .5f
        val bottom = h * .78f
        val points = when (value) {
            0 -> emptyList()
            1 -> listOf(Offset(centerX, centerY))
            2 -> listOf(Offset(left, top), Offset(right, bottom))
            3 -> listOf(Offset(left, top), Offset(centerX, centerY), Offset(right, bottom))
            4 -> listOf(Offset(left, top), Offset(right, top), Offset(left, bottom), Offset(right, bottom))
            5 -> listOf(Offset(left, top), Offset(right, top), Offset(centerX, centerY), Offset(left, bottom), Offset(right, bottom))
            else -> listOf(Offset(left, top), Offset(right, top), Offset(left, centerY), Offset(right, centerY), Offset(left, bottom), Offset(right, bottom))
        }
        points.forEach { drawCircle(Color(0xFF1C2823), r, it) }
    }
}
