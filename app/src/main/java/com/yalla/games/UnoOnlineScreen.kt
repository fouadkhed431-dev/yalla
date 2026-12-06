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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yalla.games.network.LocalRoomNetwork
import com.yalla.games.uno.*
import org.json.JSONArray
import org.json.JSONObject

private val UnoOnlineBg = Color(0xFF10131C)
private fun unoOnlineColor(color: UnoColor?) = when (color) {
    UnoColor.RED -> Color(0xFFD94A4A)
    UnoColor.BLUE -> Color(0xFF3478D4)
    UnoColor.GREEN -> Color(0xFF249B69)
    UnoColor.YELLOW -> Color(0xFFE5B932)
    null -> Color(0xFF353B49)
}
private fun unoOnlineLabel(card: UnoCard) = when (card.kind) {
    UnoKind.NUMBER -> card.number.toString()
    UnoKind.SKIP -> "منع"
    UnoKind.REVERSE -> "عكس"
    UnoKind.DRAW_TWO -> "+2"
    UnoKind.WILD -> "تغيير"
    UnoKind.WILD_DRAW_FOUR -> "+4"
}
private fun encodeUnoCard(card: UnoCard) = JSONObject()
    .put("id", card.id).put("color", card.color?.name ?: JSONObject.NULL)
    .put("kind", card.kind.name).put("number", card.number ?: JSONObject.NULL)
private fun decodeUnoCard(json: JSONObject) = UnoCard(
    color = json.optString("color").takeIf { it.isNotBlank() && it != "null" }?.let { UnoColor.valueOf(it) },
    kind = UnoKind.valueOf(json.getString("kind")),
    number = if (json.isNull("number")) null else json.getInt("number"),
    id = json.getInt("id")
)
private fun unoHandJson(hand: List<UnoCard>, drawnCardId: Int?) = JSONObject()
    .put("cards", JSONArray().apply { hand.forEach { put(encodeUnoCard(it)) } })
    .put("drawnCardId", drawnCardId ?: JSONObject.NULL)
    .toString()
private fun unoNames(count: Int) = (0 until count).map { if (it == 0) "المضيف" else "لاعب ${it + 1}" }

private fun unoPublicJson(state: UnoState): String {
    val names = JSONArray().apply { state.players.forEach { put(it.name) } }
    val counts = JSONArray().apply { state.players.forEach { put(it.hand.size) } }
    return JSONObject()
        .put("names", names)
        .put("counts", counts)
        .put("drawCount", state.drawPile.size)
        .put("top", encodeUnoCard(state.discardPile.last()))
        .put("currentPlayer", state.currentPlayer)
        .put("direction", state.direction)
        .put("activeColor", state.activeColor?.name ?: JSONObject.NULL)
        .put("pendingDraw", state.pendingDraw)
        .put("winner", state.winner ?: JSONObject.NULL)
        .toString()
}


private fun unoFullStateJson(state: UnoState): String {
    fun cards(items: List<UnoCard>) = JSONArray().apply { items.forEach { put(encodeUnoCard(it)) } }
    return JSONObject()
        .put("players", JSONArray().apply { state.players.forEach { player ->
            put(JSONObject().put("name", player.name).put("hand", cards(player.hand)))
        } })
        .put("drawPile", cards(state.drawPile)).put("discardPile", cards(state.discardPile))
        .put("currentPlayer", state.currentPlayer).put("direction", state.direction)
        .put("activeColor", state.activeColor?.name ?: JSONObject.NULL)
        .put("pendingDraw", state.pendingDraw).put("winner", state.winner ?: JSONObject.NULL)
        .put("drawnCardId", state.drawnCardId ?: JSONObject.NULL).toString()
}
private fun unoFullStateFromJson(json: JSONObject): UnoState {
    fun cards(array: JSONArray) = List(array.length()) { decodeUnoCard(array.getJSONObject(it)) }
    val playersJson = json.getJSONArray("players")
    val players = List(playersJson.length()) { i ->
        val player = playersJson.getJSONObject(i)
        UnoPlayer(player.getString("name"), cards(player.getJSONArray("hand")))
    }
    val activeColor = if (json.isNull("activeColor")) null else UnoColor.valueOf(json.getString("activeColor"))
    return UnoState(
        players = players, drawPile = cards(json.getJSONArray("drawPile")),
        discardPile = cards(json.getJSONArray("discardPile")),
        currentPlayer = json.getInt("currentPlayer"), direction = json.optInt("direction", 1),
        activeColor = activeColor, pendingDraw = json.optInt("pendingDraw"),
        winner = if (json.isNull("winner")) null else json.getInt("winner"),
        drawnCardId = if (json.isNull("drawnCardId")) null else json.getInt("drawnCardId")
    )
}

private fun buildUnoClientState(pub: JSONObject, hand: List<UnoCard>, seat: Int, drawnCardId: Int?): UnoState {
    val counts = pub.getJSONArray("counts")
    val names = pub.getJSONArray("names")
    val players = List(counts.length()) { index ->
        val playerHand = if (index == seat) hand else List(counts.getInt(index)) { n ->
            UnoCard(null, UnoKind.NUMBER, 0, -10000 - index * 100 - n)
        }
        UnoPlayer(names.getString(index), playerHand)
    }
    val drawCount = pub.optInt("drawCount", 0).coerceAtLeast(0)
    val drawPile = List(drawCount) { UnoCard(null, UnoKind.NUMBER, 0, -20000 - it) }
    val activeColor = pub.optString("activeColor").takeIf { it.isNotBlank() && it != "null" }?.let { UnoColor.valueOf(it) }
    return UnoState(
        players = players,
        drawPile = drawPile,
        discardPile = listOf(decodeUnoCard(pub.getJSONObject("top"))),
        currentPlayer = pub.optInt("currentPlayer", 0),
        direction = pub.optInt("direction", 1),
        activeColor = activeColor,
        pendingDraw = pub.optInt("pendingDraw", 0),
        winner = if (pub.isNull("winner")) null else pub.getInt("winner"),
        drawnCardId = drawnCardId
    )
}

@Composable
fun UnoOnlineScreen(onBack: () -> Unit, roomMode: String = "BOTH") {
    val context = LocalContext.current
    val savedMatches = remember(context) { context.getSharedPreferences("yalla_saved_matches", 0) }
    val restoredState = remember(savedMatches) { runCatching { savedMatches.getString("uno_state", null)?.let { unoFullStateFromJson(JSONObject(it)) } }.getOrNull() }
    val restoredIds = remember(savedMatches) { runCatching {
        val obj = JSONObject(savedMatches.getString("uno_player_ids", "{}") ?: "{}")
        buildMap { obj.keys().forEach { key -> put(key.toInt(), obj.getString(key)) } }
    }.getOrDefault(emptyMap()) }
    val handler = remember { Handler(Looper.getMainLooper()) }
    var network by remember { mutableStateOf<LocalRoomNetwork?>(null) }
    var internetRoomCode by remember { mutableStateOf<String?>(null) }
    var roomName by remember { mutableStateOf("Yalla UNO") }
    var playerCount by remember { mutableIntStateOf(restoredState?.players?.size ?: 2) }
    var rooms by remember { mutableStateOf<List<Triple<String, String, Int>>>(emptyList()) }
    var status by remember { mutableStateOf("أنشئ غرفة أو ابحث عن غرفة على نفس شبكة Wi‑Fi أو Hotspot.") }
    var connected by remember { mutableStateOf(false) }
    var isHost by remember { mutableStateOf(false) }
    var seat by remember { mutableIntStateOf(-1) }
    var clientSeats by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var clientPlayerIds by remember { mutableStateOf<Map<Int, String>>(restoredIds) }
    var hostState by remember { mutableStateOf<UnoState?>(restoredState) }
    var publicState by remember { mutableStateOf<JSONObject?>(null) }
    var privateHand by remember { mutableStateOf<List<UnoCard>?>(null) }
    var privateDrawnCardId by remember { mutableStateOf<Int?>(null) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var chooseWild by remember { mutableStateOf<UnoCard?>(null) }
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

    fun publish() {
        val state = hostState ?: return
        val ids = JSONObject().apply { clientPlayerIds.forEach { (seatNo, playerId) -> put(seatNo.toString(), playerId) } }
        savedMatches.edit().putString("uno_state", unoFullStateJson(state))
            .putString("uno_player_ids", ids.toString()).apply()
        network?.broadcast("uno_public", unoPublicJson(state))
        clientSeats.forEach { (playerSeat, clientId) ->
            network?.sendToClient(clientId, "uno_hand", unoHandJson(
                state.players[playerSeat].hand,
                if (state.currentPlayer == playerSeat) state.drawnCardId else null
            ))
        }
    }

    fun applyHostAction(player: Int, action: JSONObject) {
        val state = hostState ?: return
        if (state.winner != null || state.currentPlayer != player) return
        try {
            val next = when (action.getString("action")) {
                "play" -> {
                    val card = state.players[player].hand.firstOrNull { it.id == action.getInt("cardId") }
                        ?: error("Card not found in player's hand")
                    val color = if (card.color == null) {
                        action.optString("color").takeIf { it.isNotBlank() && it != "null" }
                            ?.let { UnoColor.valueOf(it) }
                    } else null
                    UnoEngine.play(state, card, color)
                }
                "draw" -> UnoEngine.draw(state)
                "pass" -> UnoEngine.passAfterDraw(state)
                else -> return
            }
            hostState = next
            publish()
            status = next.winner?.let { "الفائز: ${next.players[it].name}" } ?: "الدور: ${next.players[next.currentPlayer].name}"
            selected = null
        } catch (e: Exception) {
            status = e.message ?: "الحركة غير مسموحة"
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
            override fun onRoomLost(name: String) {
                handler.post { rooms = rooms.filterNot { it.first == name } }
            }
            override fun onConnected(host: Boolean) {
                handler.post {
                    connected = true
                    isHost = host
                    status = if (host) "الغرفة جاهزة. انتظر ${playerCount - 1} لاعب." else "اتصلت بالمضيف، جاري استلام المقعد..."
                }
            }
            override fun onPacket(senderId: String, type: String, payload: String) {
                handler.post {
                    when (type) {
                        "join" -> if (isHost) {
                            val playerId = runCatching { JSONObject(payload).optString("playerId") }.getOrDefault("")
                            val returningSeat = clientPlayerIds.entries.firstOrNull {
                                playerId.isNotBlank() && it.value == playerId
                            }?.key
                            val freeSeat = returningSeat ?: (1 until playerCount).firstOrNull { it !in clientSeats.keys }
                            if (freeSeat == null) {
                                network?.sendToClient(senderId, "room_full", "الغرفة مكتملة")
                            } else {
                                clientSeats = clientSeats + (freeSeat to senderId)
                                if (playerId.isNotBlank()) {
                                    clientPlayerIds = clientPlayerIds + (freeSeat to playerId)
                                    val ids = JSONObject().apply { clientPlayerIds.forEach { (seatNo, stableId) -> put(seatNo.toString(), stableId) } }
                                    savedMatches.edit().putString("uno_player_ids", ids.toString()).apply()
                                }
                                network?.sendToClient(senderId, "uno_seat",
                                    JSONObject().put("seat", freeSeat).put("players", playerCount).toString())
                                if (hostState == null && clientSeats.size == playerCount - 1) {
                                    hostState = UnoEngine.newGame(unoNames(playerCount))
                                    publish()
                                    status = "اكتمل عدد اللاعبين. بدأت مباراة UNO."
                                } else if (hostState != null) {
                                    publish()
                                    status = "عاد اللاعب إلى مقعده واستُعيدت حالة المباراة."
                                } else {
                                    status = "انضم لاعب ${clientSeats.size + 1}/$playerCount"
                                }
                            }
                        }
                        "uno_action" -> if (isHost) {
                            val player = clientSeats.entries.firstOrNull { it.value == senderId }?.key
                            if (player != null) applyHostAction(player, JSONObject(payload))
                        }
                        "uno_seat" -> {
                            val info = JSONObject(payload)
                            seat = info.optInt("seat", -1)
                            playerCount = info.optInt("players", 2)
                            status = "مقعدك اللاعب ${seat + 1}. في انتظار اكتمال الغرفة."
                        }
                        "uno_public" -> {
                            publicState = JSONObject(payload)
                            status = publicState?.let { snapshot ->
                                val turnNumber = snapshot.optInt("currentPlayer") + 1
                                if (!snapshot.isNull("winner")) "انتهت المباراة" else "الدور: لاعب $turnNumber"
                            } ?: "المباراة جارية"
                            selected = null
                        }
                        "uno_hand" -> {
                            val packet = JSONObject(payload)
                            val array = packet.getJSONArray("cards")
                            privateHand = List(array.length()) { decodeUnoCard(array.getJSONObject(it)) }
                            privateDrawnCardId = if (packet.isNull("drawnCardId")) null else packet.getInt("drawnCardId")
                        }
                        "uno_wait" -> {
                            publicState = null
                            privateHand = null
                            privateDrawnCardId = null
                            selected = null
                            status = payload
                        }
                        "room_full" -> {
                            status = payload
                            connected = false
                            seat = -1
                            privateHand = null
                            privateDrawnCardId = null
                            network?.disconnectFromRoom()
                        }
                    }
                }
            }
            override fun onClientDisconnected(clientId: String) {
                handler.post {
                    if (isHost) {
                        val removedSeat = clientSeats.entries.firstOrNull { it.value == clientId }?.key
                        if (removedSeat != null) {
                            clientSeats = clientSeats - removedSeat
                            status = "انقطع لاعب. المباراة محفوظة؛ ننتظر عودته أو لاعبًا آخر."
                        }
                    }
                }
            }
            override fun onDisconnected(reason: String) {
                handler.post {
                    if (!isHost) {
                        connected = false
                        seat = -1
                        publicState = null
                        privateHand = null
                        privateDrawnCardId = null
                        status = "انقطع الاتصال: $reason"
                    }
                }
            }
            override fun onError(message: String) { handler.post { status = message } }
        })
        network = manager
        onDispose {
            manager.close()
            network = null
            handler.removeCallbacksAndMessages(null)
        }
    }

    val displayState = if (isHost) hostState else {
        val pub = publicState
        val hand = privateHand
        if (pub != null && hand != null && seat >= 0) buildUnoClientState(pub, hand, seat, privateDrawnCardId) else null
    }
    val ownSeat = if (isHost) 0 else seat
    val ownHand = displayState?.players?.getOrNull(ownSeat)?.hand.orEmpty()
    val isMyTurn = displayState != null && ownSeat >= 0 && displayState.currentPlayer == ownSeat && displayState.winner == null
    val selectedCard = ownHand.firstOrNull { it.id == selected }
    val selectedPlayable = displayState != null && selectedCard != null && UnoEngine.canPlay(displayState, selectedCard)

    Surface(Modifier.fillMaxSize(), color = UnoOnlineBg) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹ رجوع", color = Color(0xFFFFD36E), modifier = Modifier.clickable(onClick = onBack))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("UNO أونلاين", color = Color.White, fontSize = 23.sp)
                    Text("2–4 لاعبين · Wi‑Fi / Hotspot", color = Color.LightGray, fontSize = 10.sp)
                }
            }
            if (!connected || isHost) {
                RoomInviteControls(
                    gameKey = "UNO",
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
                    onJoinInternet = { code, url -> status = "جاري الانضمام إلى غرفة الإنترنت..."; network?.joinInternetRoom(code, "UNO", url) }
                    )
            }
            if (!connected) {
                Column(Modifier.fillMaxWidth().background(Color(0xFF1B2130), RoundedCornerShape(15.dp)).padding(13.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("استضافة مباراة", color = Color.White)
                    OutlinedTextField(value = roomName, onValueChange = { roomName = it.take(28) },
                        modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("اسم الغرفة") })
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("عدد اللاعبين", color = Color.White)
                        (2..4).forEach { n ->
                            FilterChip(selected = playerCount == n, onClick = { playerCount = n }, label = { Text("$n") })
                        }
                    }
                    if (roomMode != "JOIN") {
Button(onClick = { withWifiPermission {
                        status = "جاري تشغيل الغرفة..."
                        val serviceName = roomName.ifBlank { "Yalla UNO" }
                        network?.startHosting("$serviceName · $playerCount")
                    } }, modifier = Modifier.fillMaxWidth()) { Text("استضافة") }
}
                    Divider(color = Color.White.copy(alpha = .15f))
                    if (roomMode != "CREATE") {
Button(onClick = { withWifiPermission {
                        rooms = emptyList()
                        status = "جاري البحث عن الغرف..."
                        network?.startDiscovery()
                    } }, modifier = Modifier.fillMaxWidth()) { Text("البحث عن غرف") }
}
                    if (roomMode != "CREATE") {
rooms.forEach { room ->
                        Row(Modifier.fillMaxWidth().background(Color(0xFF253246), RoundedCornerShape(9.dp)).padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(room.first, color = Color.White)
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
                Text(status, color = Color(0xFFFFD36E), fontSize = 12.sp)
                if (displayState == null) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color(0xFFFFD36E))
                    }
                } else {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        displayState.players.forEachIndexed { index, player ->
                            Column(Modifier.background(if (index == ownSeat) Color(0xFF34445D) else Color(0xFF1B2130), RoundedCornerShape(9.dp)).padding(8.dp)) {
                                Text(player.name, color = if (index == displayState.currentPlayer) Color(0xFFFFD36E) else Color.White, fontSize = 11.sp)
                                Text("${player.hand.size} كارت", color = Color.LightGray, fontSize = 10.sp)
                            }
                        }
                    }
                    Row(Modifier.weight(1f).fillMaxWidth().background(Color(0xFF173F35), RoundedCornerShape(18.dp)).padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("اللون الحالي", color = Color.White)
                            Box(Modifier.size(42.dp).background(unoOnlineColor(displayState.activeColor), RoundedCornerShape(12.dp)))
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("آخر كارت", color = Color.White)
                            displayState.discardPile.lastOrNull()?.let { UnoOnlineCardFace(it, Modifier.width(72.dp).height(104.dp)) }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("السحب", color = Color.White)
                            Text(displayState.drawPile.size.toString(), color = Color(0xFFFFD36E), fontSize = 25.sp)
                            if (displayState.pendingDraw > 0) Text("+${displayState.pendingDraw}", color = Color(0xFFFFD36E))
                        }
                    }
                    Text(if (isMyTurn) "دورك — أوراقك (${ownHand.size})" else "انتظر دورك · أوراقك (${ownHand.size})",
                        color = Color.White, fontSize = 13.sp)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ownHand.forEach { card ->
                            UnoOnlineCardFace(card, Modifier.width(53.dp).height(86.dp)
                                .clickable(enabled = isMyTurn, onClick = { selected = card.id }),
                                highlighted = selected == card.id)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Button(onClick = {
                            val card = selectedCard
                            if (card != null) {
                                if (card.color == null) chooseWild = card
                                else {
                                    val action = JSONObject().put("action", "play").put("cardId", card.id)
                                    if (isHost) applyHostAction(0, action) else network?.send("uno_action", action.toString())
                                }
                            }
                        }, enabled = isMyTurn && selectedPlayable, modifier = Modifier.weight(1f)) { Text("العب") }
                        Button(onClick = {
                            val action = JSONObject().put("action", "draw")
                            if (isHost) applyHostAction(0, action) else network?.send("uno_action", action.toString())
                            selected = null
                        }, enabled = isMyTurn && displayState.drawnCardId == null, modifier = Modifier.weight(1f)) { Text("اسحب") }
                        if (displayState.drawnCardId != null) {
                            OutlinedButton(onClick = {
                                val action = JSONObject().put("action", "pass")
                                if (isHost) applyHostAction(0, action) else network?.send("uno_action", action.toString())
                                selected = null
                            }, enabled = isMyTurn, modifier = Modifier.weight(1f)) { Text("مرّر") }
                        }
                    }
                    if (displayState.winner != null && isHost) {
                        Button(onClick = {
                            hostState = UnoEngine.newGame(unoNames(playerCount))
                            publish()
                        }, modifier = Modifier.fillMaxWidth()) { Text("جولة جديدة") }
                    }
                }
            }
        }
    }
    chooseWild?.let { card ->
        AlertDialog(onDismissRequest = { chooseWild = null }, title = { Text("اختر اللون") },
            text = { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UnoColor.values().forEach { color ->
                    Box(Modifier.size(45.dp).background(unoOnlineColor(color), RoundedCornerShape(10.dp)).clickable {
                        val action = JSONObject().put("action", "play").put("cardId", card.id).put("color", color.name)
                        if (isHost) applyHostAction(0, action) else network?.send("uno_action", action.toString())
                        chooseWild = null
                    })
                }
            } }, confirmButton = {})
    }
}

@Composable
private fun UnoOnlineCardFace(card: UnoCard, modifier: Modifier = Modifier, highlighted: Boolean = false) {
    Column(modifier.background(if (highlighted) Color(0xFFFFE08A) else Color.White, RoundedCornerShape(8.dp)).padding(5.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(unoOnlineLabel(card), color = if (card.color == UnoColor.YELLOW) Color(0xFF332A0D) else Color.White,
            modifier = Modifier.fillMaxWidth().background(unoOnlineColor(card.color), RoundedCornerShape(6.dp)).padding(vertical = 7.dp),
            fontSize = 14.sp)
        Text(card.color?.name?.take(1) ?: "★", color = Color.DarkGray, fontSize = 9.sp)
    }
}
