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
import com.yalla.games.rummy.*
import org.json.JSONArray
import org.json.JSONObject

private val RummyLanBg = Color(0xFF10131C)
private val RummyLanGold = Color(0xFFFFD36E)
private val RummyLanIvory = Color(0xFFF2EBDD)

private fun rummyLanCardJson(card: RummyCard) = JSONObject()
    .put("id", card.id).put("rank", card.rank ?: JSONObject.NULL)
    .put("suit", card.suit?.name ?: JSONObject.NULL).put("joker", card.joker)

private fun rummyLanCardFromJson(json: JSONObject): RummyCard {
    val suit = if (json.isNull("suit")) null else RummySuit.valueOf(json.getString("suit"))
    val rank = if (json.isNull("rank")) null else json.getInt("rank")
    return RummyCard(suit, rank, json.getInt("id"), json.optBoolean("joker", false))
}


private fun rummyFullStateJson(state: RummyState): String {
    fun cards(items: List<RummyCard>) = JSONArray().apply { items.forEach { put(rummyLanCardJson(it)) } }
    return JSONObject()
        .put("hands", JSONArray().apply { state.hands.forEach { put(cards(it)) } })
        .put("stock", cards(state.stock)).put("discard", cards(state.discard))
        .put("currentPlayer", state.currentPlayer).put("hasDrawn", state.hasDrawn)
        .put("phase", state.phase.name).put("winner", state.winner ?: JSONObject.NULL)
        .put("message", state.message).toString()
}
private fun rummyFullStateFromJson(json: JSONObject): RummyState {
    fun cards(array: JSONArray) = List(array.length()) { rummyLanCardFromJson(array.getJSONObject(it)) }
    val handsJson = json.getJSONArray("hands")
    return RummyState(
        hands = List(handsJson.length()) { cards(handsJson.getJSONArray(it)) },
        stock = cards(json.getJSONArray("stock")), discard = cards(json.getJSONArray("discard")),
        currentPlayer = json.getInt("currentPlayer"), hasDrawn = json.optBoolean("hasDrawn"),
        phase = RummyPhase.valueOf(json.getString("phase")),
        winner = if (json.isNull("winner")) null else json.getInt("winner"),
        message = json.optString("message")
    )
}

private fun rummyLanCardName(card: RummyCard): String = if (card.joker) "🃏" else
    (when (card.rank) { 1 -> "A"; 11 -> "J"; 12 -> "Q"; 13 -> "K"; else -> card.rank?.toString() ?: "" }) +
        (when (card.suit) {
            RummySuit.CLUBS -> "♣"; RummySuit.DIAMONDS -> "♦"
            RummySuit.HEARTS -> "♥"; RummySuit.SPADES -> "♠"; null -> ""
        })

private fun rummyLanHandJson(hand: List<RummyCard>) =
    JSONArray().apply { hand.forEach { put(rummyLanCardJson(it)) } }.toString()

private fun rummyLanPublicJson(state: RummyState): String {
    val counts = JSONArray().apply { state.hands.forEach { put(it.size) } }
    val discard = JSONArray().apply { state.discard.forEach { put(rummyLanCardJson(it)) } }
    return JSONObject().put("handCounts", counts).put("discard", discard)
        .put("stockCount", state.stock.size).put("currentPlayer", state.currentPlayer)
        .put("hasDrawn", state.hasDrawn).put("phase", state.phase.name)
        .put("winner", state.winner ?: JSONObject.NULL).put("message", state.message).toString()
}

private fun rummyLanClientState(pub: JSONObject, privateHand: List<RummyCard>, seat: Int): RummyState {
    val counts = pub.getJSONArray("handCounts")
    val hands = List(counts.length()) { player ->
        if (player == seat) privateHand else List(counts.getInt(player)) { n ->
            RummyCard(RummySuit.values()[(player + n) % 4], 2 + n % 13, -10000 - player * 100 - n)
        }
    }
    val discardJson = pub.getJSONArray("discard")
    val discard = List(discardJson.length()) { rummyLanCardFromJson(discardJson.getJSONObject(it)) }
    val stockCount = pub.optInt("stockCount", 0).coerceAtLeast(0)
    val stock = List(stockCount) { n -> RummyCard(RummySuit.values()[n % 4], 2 + n % 13, -20000 - n) }
    val winner = if (pub.isNull("winner")) null else pub.getInt("winner")
    return RummyState(
        hands = hands, stock = stock, discard = discard,
        currentPlayer = pub.getInt("currentPlayer"),
        hasDrawn = pub.optBoolean("hasDrawn", false),
        phase = RummyPhase.valueOf(pub.getString("phase")),
        winner = winner, message = pub.optString("message")
    )
}

@Composable
fun RummyOnlineScreen(onBack: () -> Unit, roomMode: String = "BOTH") {
    val context = LocalContext.current
    val savedMatches = remember(context) { context.getSharedPreferences("yalla_saved_matches", 0) }
    val restoredState = remember(savedMatches) { runCatching { savedMatches.getString("rummy_state", null)?.let { rummyFullStateFromJson(JSONObject(it)) } }.getOrNull() }
    val restoredIds = remember(savedMatches) { runCatching {
        val obj = JSONObject(savedMatches.getString("rummy_player_ids", "{}") ?: "{}")
        buildMap { obj.keys().forEach { key -> put(key.toInt(), obj.getString(key)) } }
    }.getOrDefault(emptyMap()) }
    val handler = remember { Handler(Looper.getMainLooper()) }
    var network by remember { mutableStateOf<LocalRoomNetwork?>(null) }
    var internetRoomCode by remember { mutableStateOf<String?>(null) }
    var roomName by remember { mutableStateOf("Yalla Rummy") }
    var playerCount by remember { mutableIntStateOf(restoredState?.hands?.size ?: 2) }
    var rooms by remember { mutableStateOf<List<Triple<String, String, Int>>>(emptyList()) }
    var status by remember { mutableStateOf(if (restoredState != null) "تم العثور على مباراة رامي محفوظة. استضف غرفة جديدة لاستكمالها." else "استضف غرفة أو انضم لغرفة صديقك على نفس Wi-Fi أو Hotspot.") }
    var connected by remember { mutableStateOf(false) }
    var isHost by remember { mutableStateOf(false) }
    var seat by remember { mutableIntStateOf(-1) }
    var clientSeats by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var clientPlayerIds by remember { mutableStateOf<Map<Int, String>>(restoredIds) }
    var hostState by remember { mutableStateOf<RummyState?>(restoredState) }
    var publicState by remember { mutableStateOf<JSONObject?>(null) }
    var privateHand by remember { mutableStateOf<List<RummyCard>?>(null) }
    var selectedId by remember { mutableIntStateOf(-1) }
    var pendingPermissionAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val wifiPermission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.NEARBY_WIFI_DEVICES
        else Manifest.permission.ACCESS_FINE_LOCATION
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
        val state = hostState ?: return
        val ids = JSONObject().apply { clientPlayerIds.forEach { (seatNo, playerId) -> put(seatNo.toString(), playerId) } }
        savedMatches.edit().putString("rummy_state", rummyFullStateJson(state))
            .putString("rummy_player_ids", ids.toString()).apply()
        network?.broadcast("rummy_public", rummyLanPublicJson(state))
        clientSeats.forEach { (playerSeat, clientId) ->
            network?.sendToClient(clientId, "rummy_hand", rummyLanHandJson(state.hands[playerSeat]))
        }
    }

    fun beginGame() {
        hostState = RummyEngine.newGame(playerCount)
        publish()
        status = "اكتمل عدد اللاعبين. بدأت مباراة الرامي."
    }

    fun applyAction(player: Int, action: JSONObject) {
        val state = hostState ?: return
        if (state.phase != RummyPhase.PLAYING || state.currentPlayer != player) return
        try {
            val next = when (action.getString("action")) {
                "draw_stock" -> RummyEngine.drawStock(state)
                "draw_discard" -> RummyEngine.drawDiscard(state)
                "discard" -> RummyEngine.discard(state, action.getInt("cardId"))
                "declare" -> RummyEngine.declare(state, action.getInt("cardId"))
                else -> return
            }
            hostState = next
            publish()
            status = next.message
            selectedId = -1
        } catch (e: Exception) {
            val message = e.message ?: "الحركة غير مسموحة"
            status = message
            clientSeats[player]?.let { network?.sendToClient(it, "rummy_error", message) }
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
                    status = if (host) "الغرفة جاهزة. في انتظار ${playerCount - 1} لاعبين." else "اتصلت بالمضيف، جاري تخصيص مقعدك..."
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
                                    savedMatches.edit().putString("rummy_player_ids", ids.toString()).apply()
                                }
                                network?.sendToClient(senderId, "rummy_seat", freeSeat.toString())
                                if (hostState != null) {
                                    publish()
                                    status = "عاد اللاعب إلى مقعده واستُعيدت حالة المباراة."
                                } else if (clientSeats.size == playerCount - 1) beginGame()
                                else network?.sendToClient(senderId, "rummy_wait", "في انتظار اكتمال اللاعبين: ${clientSeats.size + 1}/$playerCount")
                            }
                        }
                        "rummy_action" -> if (isHost) {
                            val player = clientSeats.entries.firstOrNull { it.value == senderId }?.key
                            if (player != null) applyAction(player, JSONObject(payload))
                        }
                        "rummy_seat" -> {
                            seat = payload.toIntOrNull() ?: -1
                            status = "تم تخصيص مقعد اللاعب ${seat + 1}."
                        }
                        "rummy_wait" -> { publicState = null; privateHand = null; selectedId = -1; status = payload }
                        "rummy_error" -> status = payload
                        "rummy_public" -> {
                            publicState = JSONObject(payload)
                            status = publicState?.optString("message", "المباراة جارية") ?: "المباراة جارية"
                            selectedId = -1
                        }
                        "rummy_hand" -> {
                            val array = JSONArray(payload)
                            privateHand = List(array.length()) { rummyLanCardFromJson(array.getJSONObject(it)) }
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
                    if (!isHost) {
                        connected = false
                        seat = -1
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
        if (pub != null && hand != null && seat >= 0) rummyLanClientState(pub, hand, seat) else null
    }
    val ownSeat = if (isHost) 0 else seat
    val ownHand = displayState?.hands?.getOrNull(ownSeat).orEmpty()
    val selectedCard = ownHand.firstOrNull { it.id == selectedId }
    val isMyTurn = displayState != null && ownSeat >= 0 &&
        displayState.currentPlayer == ownSeat && displayState.phase == RummyPhase.PLAYING

    fun sendAction(action: JSONObject) {
        if (isHost) applyAction(0, action) else network?.send("rummy_action", action.toString())
    }

    Surface(Modifier.fillMaxSize(), color = RummyLanBg) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹ رجوع", color = RummyLanGold, modifier = Modifier.clickable(onClick = onBack))
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("رامي أونلاين", color = RummyLanIvory, fontSize = 23.sp)
                    Text("2–4 هواتف · Wi-Fi / Hotspot", color = Color.LightGray, fontSize = 11.sp)
                }
            }
            if (!connected || isHost) {
                RoomInviteControls(
                    gameKey = "Rummy",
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
                    onJoinInternet = { code, url -> status = "جاري الانضمام إلى غرفة الإنترنت..."; network?.joinInternetRoom(code, "Rummy", url) }
                    )
            }
            if (!connected) {
                Column(Modifier.fillMaxWidth().background(Color(0xFF1B2130), RoundedCornerShape(15.dp)).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    OutlinedTextField(value = roomName, onValueChange = { roomName = it.take(32) },
                        modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("اسم الغرفة") })
                    Text("عدد اللاعبين", color = RummyLanIvory)
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        (2..4).forEach { n -> FilterChip(selected = playerCount == n, onClick = { playerCount = n }, label = { Text("$n") }) }
                    }
                    if (roomMode != "JOIN") {
Button(onClick = { withWifiPermission {
                        status = "جاري تشغيل الغرفة..."
                        network?.startHosting(roomName.ifBlank { "Yalla Rummy" })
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
                        Row(Modifier.fillMaxWidth().background(Color(0xFF173F35), RoundedCornerShape(10.dp)).padding(9.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(room.first, color = RummyLanIvory)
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
                Text(status, color = RummyLanGold, fontSize = 12.sp)
                if (displayState == null) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(color = RummyLanGold)
                            Text("في انتظار اكتمال الغرفة واستلام أوراقك", color = RummyLanIvory)
                        }
                    }
                } else {
                    Text("الدور: اللاعب ${displayState.currentPlayer + 1} · ${displayState.message}", color = if (isMyTurn) RummyLanGold else Color.LightGray)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        displayState.hands.forEachIndexed { index, hand ->
                            Column(Modifier.weight(1f).background(if (index == ownSeat) Color(0xFF24493C) else Color(0xFF1B2130), RoundedCornerShape(9.dp)).padding(8.dp)) {
                                Text(if (index == ownSeat) "أنت" else "لاعب ${index + 1}", color = RummyLanIvory, fontSize = 10.sp)
                                Text("${hand.size} ورقة", color = RummyLanGold, fontSize = 12.sp)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f).background(Color(0xFF1B2130), RoundedCornerShape(12.dp)).padding(10.dp)) {
                            Text("المخزون: ${displayState.stock.size}", color = RummyLanIvory)
                            TextButton(onClick = { sendAction(JSONObject().put("action", "draw_stock")) },
                                enabled = isMyTurn && !displayState.hasDrawn && (displayState.stock.isNotEmpty() || displayState.discard.size > 1)) { Text("اسحب") }
                        }
                        Column(Modifier.weight(1f).background(Color(0xFF1B2130), RoundedCornerShape(12.dp)).padding(10.dp)) {
                            Text("المكشوف: ${displayState.discard.lastOrNull()?.let { rummyLanCardName(it) } ?: "—"}", color = RummyLanIvory)
                            TextButton(onClick = { sendAction(JSONObject().put("action", "draw_discard")) },
                                enabled = isMyTurn && !displayState.hasDrawn && displayState.discard.isNotEmpty()) { Text("خذ المكشوف") }
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth().background(Color(0xFF173F35), RoundedCornerShape(16.dp)).padding(12.dp),
                        contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("كومة الرمي", color = RummyLanIvory)
                            Text(displayState.discard.lastOrNull()?.let { rummyLanCardName(it) } ?: "—", color = RummyLanGold, fontSize = 34.sp)
                            if (displayState.phase == RummyPhase.WON) Text("الفائز: اللاعب ${(displayState.winner ?: -1) + 1}", color = Color.White, fontSize = 22.sp)
                        }
                    }
                    Text("أوراقك (${ownHand.size})", color = RummyLanIvory)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        ownHand.forEach { card ->
                            val red = card.suit == RummySuit.HEARTS || card.suit == RummySuit.DIAMONDS
                            Button(onClick = { selectedId = card.id }, enabled = isMyTurn,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selectedId == card.id) RummyLanGold else RummyLanIvory,
                                    contentColor = if (red) Color(0xFFB52D3A) else Color(0xFF20232B)
                                ), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)) {
                                Text(rummyLanCardName(card), fontSize = 14.sp)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            if (selectedId != -1) sendAction(JSONObject().put("action", "discard").put("cardId", selectedId))
                        }, enabled = isMyTurn && displayState.hasDrawn && selectedId != -1, modifier = Modifier.weight(1f)) {
                            Text("ارمِ الورقة")
                        }
                        OutlinedButton(onClick = {
                            if (selectedId != -1) sendAction(JSONObject().put("action", "declare").put("cardId", selectedId))
                        }, enabled = isMyTurn && displayState.hasDrawn && selectedId != -1, modifier = Modifier.weight(1f)) {
                            Text("إعلان")
                        }
                    }
                    if (displayState.phase == RummyPhase.WON && isHost) {
                        Button(onClick = {
                            hostState = RummyEngine.newGame(playerCount)
                            publish()
                            status = "بدأت مباراة جديدة."
                        }, modifier = Modifier.fillMaxWidth()) { Text("مباراة جديدة") }
                    }
                }
            }
            Text(status, color = Color.LightGray, fontSize = 10.sp)
        }
    }
}
