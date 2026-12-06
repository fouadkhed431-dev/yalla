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
import com.yalla.games.basra.*
import com.yalla.games.network.LocalRoomNetwork
import org.json.JSONArray
import org.json.JSONObject

private val BasraLanBg = Color(0xFF10131C)
private val BasraLanFelt = Color(0xFF174B3C)
private val BasraLanGold = Color(0xFFE6BD76)
private val BasraLanIvory = Color(0xFFF5EEDC)

private fun basraCardJson(card: PlayingCard) = JSONObject()
    .put("rank", card.rank).put("suit", card.suit.name)

private fun basraCardFromJson(json: JSONObject) =
    PlayingCard(json.getInt("rank"), Suit.valueOf(json.getString("suit")))

private fun basraHandJson(hand: List<PlayingCard>) =
    JSONArray().apply { hand.forEach { put(basraCardJson(it)) } }.toString()

private fun basraPublicJson(state: BasraState): String {
    val players = JSONArray().apply {
        state.players.forEach { put(JSONObject().put("name", it.name).put("handCount", it.hand.size).put("score", it.score)) }
    }
    val table = JSONArray().apply { state.table.forEach { put(basraCardJson(it)) } }
    val captured = JSONArray().apply { state.captured.forEach { put(it.size) } }
    val basras = JSONArray().apply { state.basras.forEach { put(it) } }
    val teams = JSONArray().apply { state.teamScores.forEach { put(it) } }
    return JSONObject()
        .put("players", players).put("table", table).put("capturedCounts", captured)
        .put("basras", basras).put("teamScores", teams).put("deckCount", state.deck.size)
        .put("currentPlayer", state.currentPlayer).put("finished", state.finished)
        .put("lastCapturer", state.lastCapturer ?: JSONObject.NULL).toString()
}

private fun basraClientState(pub: JSONObject, privateHand: List<PlayingCard>, seat: Int): BasraState {
    val playersJson = pub.getJSONArray("players")
    val players = List(playersJson.length()) { i ->
        val item = playersJson.getJSONObject(i)
        val count = item.getInt("handCount")
        val hand = if (i == seat) privateHand else List(count) { n ->
            PlayingCard(2 + n % 13, Suit.values()[(i + n) % 4])
        }
        BasraPlayer(item.getString("name"), hand, item.getInt("score"))
    }
    val tableJson = pub.getJSONArray("table")
    val table = List(tableJson.length()) { basraCardFromJson(tableJson.getJSONObject(it)) }
    val capturedJson = pub.getJSONArray("capturedCounts")
    val captured = List(capturedJson.length()) { emptyList<PlayingCard>() }
    val basrasJson = pub.getJSONArray("basras")
    val basras = List(basrasJson.length()) { basrasJson.getInt(it) }
    val teamsJson = pub.getJSONArray("teamScores")
    val teams = List(teamsJson.length()) { teamsJson.getInt(it) }
    val deckCount = pub.optInt("deckCount", 0).coerceAtLeast(0)
    val deck = List(deckCount) { PlayingCard(2 + it % 13, Suit.values()[it % 4]) }
    val last = if (pub.isNull("lastCapturer")) null else pub.getInt("lastCapturer")
    return BasraState(
        players = players, table = table, deck = deck,
        currentPlayer = pub.getInt("currentPlayer"), captured = captured,
        basras = basras, finished = pub.optBoolean("finished", false),
        lastCapturer = last, teamScores = teams
    )
}


private fun basraFullStateJson(state: BasraState): String {
    fun cards(items: List<PlayingCard>) = JSONArray().apply { items.forEach { put(basraCardJson(it)) } }
    return JSONObject()
        .put("players", JSONArray().apply { state.players.forEach { player ->
            put(JSONObject().put("name", player.name).put("hand", cards(player.hand)).put("score", player.score))
        } })
        .put("table", cards(state.table)).put("deck", cards(state.deck))
        .put("captured", JSONArray().apply { state.captured.forEach { put(cards(it)) } })
        .put("currentPlayer", state.currentPlayer)
        .put("basras", JSONArray().apply { state.basras.forEach { put(it) } })
        .put("finished", state.finished)
        .put("lastCapturer", state.lastCapturer ?: JSONObject.NULL)
        .put("teamScores", JSONArray().apply { state.teamScores.forEach { put(it) } }).toString()
}
private fun basraFullStateFromJson(json: JSONObject): BasraState {
    fun cards(array: JSONArray) = List(array.length()) { basraCardFromJson(array.getJSONObject(it)) }
    val playersJson = json.getJSONArray("players")
    val players = List(playersJson.length()) { i ->
        val player = playersJson.getJSONObject(i)
        BasraPlayer(player.getString("name"), cards(player.getJSONArray("hand")), player.getInt("score"))
    }
    val capturedJson = json.getJSONArray("captured")
    val basrasJson = json.getJSONArray("basras")
    val teamsJson = json.getJSONArray("teamScores")
    return BasraState(
        players = players, table = cards(json.getJSONArray("table")), deck = cards(json.getJSONArray("deck")),
        currentPlayer = json.getInt("currentPlayer"),
        captured = List(capturedJson.length()) { cards(capturedJson.getJSONArray(it)) },
        basras = List(basrasJson.length()) { basrasJson.getInt(it) },
        finished = json.optBoolean("finished"),
        lastCapturer = if (json.isNull("lastCapturer")) null else json.getInt("lastCapturer"),
        teamScores = List(teamsJson.length()) { teamsJson.getInt(it) }
    )
}

private fun basraSuitSymbol(suit: Suit) = when (suit) {
    Suit.CLUBS -> "♣"; Suit.DIAMONDS -> "♦"; Suit.HEARTS -> "♥"; Suit.SPADES -> "♠"
}

@Composable
fun BasraOnlineScreen(onBack: () -> Unit, roomMode: String = "BOTH") {
    val context = LocalContext.current
    val savedMatches = remember(context) { context.getSharedPreferences("yalla_saved_matches", 0) }
    val restoredState = remember(savedMatches) { runCatching { savedMatches.getString("basra_state", null)?.let { basraFullStateFromJson(JSONObject(it)) } }.getOrNull() }
    val restoredIds = remember(savedMatches) { runCatching {
        val obj = JSONObject(savedMatches.getString("basra_player_ids", "{}") ?: "{}")
        buildMap { obj.keys().forEach { key -> put(key.toInt(), obj.getString(key)) } }
    }.getOrDefault(emptyMap()) }
    val handler = remember { Handler(Looper.getMainLooper()) }
    var network by remember { mutableStateOf<LocalRoomNetwork?>(null) }
    var internetRoomCode by remember { mutableStateOf<String?>(null) }
    var roomName by remember { mutableStateOf("Yalla Basra") }
    var playerCount by remember { mutableIntStateOf(restoredState?.players?.size ?: 2) }
    var rooms by remember { mutableStateOf<List<Triple<String, String, Int>>>(emptyList()) }
    var status by remember { mutableStateOf(if (restoredState != null) "تم العثور على مباراة بصرة محفوظة. استضف غرفة جديدة لاستكمالها." else "استضف غرفة أو انضم لغرفة صديقك على نفس Wi-Fi أو Hotspot.") }
    var connected by remember { mutableStateOf(false) }
    var isHost by remember { mutableStateOf(false) }
    var seat by remember { mutableIntStateOf(-1) }
    var clientSeats by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var clientPlayerIds by remember { mutableStateOf<Map<Int, String>>(restoredIds) }
    var hostState by remember { mutableStateOf<BasraState?>(restoredState) }
    var publicState by remember { mutableStateOf<JSONObject?>(null) }
    var privateHand by remember { mutableStateOf<List<PlayingCard>?>(null) }
    var selected by remember { mutableStateOf<PlayingCard?>(null) }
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
        savedMatches.edit().putString("basra_state", basraFullStateJson(state))
            .putString("basra_player_ids", ids.toString()).apply()
        network?.broadcast("basra_public", basraPublicJson(state))
        clientSeats.forEach { (playerSeat, clientId) ->
            network?.sendToClient(clientId, "basra_hand", basraHandJson(state.players[playerSeat].hand))
        }
    }

    fun beginGame() {
        val names = (0 until playerCount).map { if (it == 0) "المضيف" else "اللاعب ${it + 1}" }
        hostState = BasraEngine.newGame(names)
        publish()
        status = "اكتمل عدد اللاعبين. بدأت مباراة البصرة."
    }

    fun applyAction(player: Int, action: JSONObject) {
        val state = hostState ?: return
        if (state.finished || state.currentPlayer != player) return
        try {
            val card = PlayingCard(action.getInt("rank"), Suit.valueOf(action.getString("suit")))
            val result = BasraEngine.play(state, card)
            hostState = BasraEngine.dealNext(result.state)
            publish()
            status = when {
                result.basra -> "بصرة! اللاعب ${player + 1} يحصل على 10 نقاط"
                result.captured.isNotEmpty() -> "اللاعب ${player + 1} جمع ${result.captured.size} كارت"
                else -> "اللاعب ${player + 1} وضع كارتًا على الطاولة"
            }
            selected = null
        } catch (e: Exception) {
            val message = e.message ?: "الحركة غير مسموحة"
            status = message
            clientSeats[player]?.let { network?.sendToClient(it, "basra_error", message) }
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
                                    savedMatches.edit().putString("basra_player_ids", ids.toString()).apply()
                                }
                                network?.sendToClient(senderId, "basra_seat", freeSeat.toString())
                                if (hostState != null) {
                                    publish()
                                    status = "عاد اللاعب إلى مقعده واستُعيدت حالة المباراة."
                                } else if (clientSeats.size == playerCount - 1) beginGame()
                                else {
                                    network?.sendToClient(senderId, "basra_wait", "في انتظار اكتمال اللاعبين: ${clientSeats.size + 1}/$playerCount")
                                    status = "انضم لاعب. ${clientSeats.size + 1}/$playerCount"
                                }
                            }
                        }
                        "basra_action" -> if (isHost) {
                            val player = clientSeats.entries.firstOrNull { it.value == senderId }?.key
                            if (player != null) applyAction(player, JSONObject(payload))
                        }
                        "basra_seat" -> {
                            seat = payload.toIntOrNull() ?: -1
                            status = "تم تخصيص مقعد اللاعب ${seat + 1}."
                        }
                        "basra_wait" -> { publicState = null; privateHand = null; selected = null; status = payload }
                        "basra_error" -> status = payload
                        "basra_public" -> {
                            publicState = JSONObject(payload)
                            status = "المباراة جارية"
                            selected = null
                        }
                        "basra_hand" -> {
                            val array = JSONArray(payload)
                            privateHand = List(array.length()) { basraCardFromJson(array.getJSONObject(it)) }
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
        if (pub != null && hand != null && seat >= 0) basraClientState(pub, hand, seat) else null
    }
    val ownSeat = if (isHost) 0 else seat
    val ownHand = displayState?.players?.getOrNull(ownSeat)?.hand.orEmpty()
    val isMyTurn = displayState != null && ownSeat >= 0 &&
        displayState.currentPlayer == ownSeat && !displayState.finished

    Surface(Modifier.fillMaxSize(), color = BasraLanBg) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹ رجوع", color = BasraLanGold, modifier = Modifier.clickable(onClick = onBack))
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("بصرة أونلاين", color = BasraLanIvory, fontSize = 23.sp)
                    Text("2 أو 4 هواتف · Wi-Fi / Hotspot", color = Color.LightGray, fontSize = 11.sp)
                }
            }
            if (!connected || isHost) {
                RoomInviteControls(
                    gameKey = "Basra",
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
                    onJoinInternet = { code, url -> status = "جاري الانضمام إلى غرفة الإنترنت..."; network?.joinInternetRoom(code, "Basra", url) }
                    )
            }
            if (!connected) {
                Column(Modifier.fillMaxWidth().background(Color(0xFF102B24), RoundedCornerShape(15.dp)).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("إنشاء غرفة", color = BasraLanIvory)
                    OutlinedTextField(value = roomName, onValueChange = { roomName = it.take(32) },
                        modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("اسم الغرفة") })
                    Text("عدد اللاعبين", color = BasraLanIvory)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = playerCount == 2, onClick = { playerCount = 2 }, label = { Text("لاعبان") })
                        FilterChip(selected = playerCount == 4, onClick = { playerCount = 4 }, label = { Text("4 لاعبين") })
                    }
                    if (roomMode != "JOIN") {
Button(onClick = { withWifiPermission {
                        status = "جاري تشغيل الغرفة..."
                        network?.startHosting(roomName.ifBlank { "Yalla Basra" })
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
                                Text(room.first, color = BasraLanIvory)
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
                Text(status, color = BasraLanGold, fontSize = 12.sp)
                if (displayState == null) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(color = BasraLanGold)
                            Text("في انتظار اكتمال الغرفة واستلام أوراقك", color = BasraLanIvory)
                        }
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("فريق 1: ${displayState.teamScores[0]}", color = BasraLanIvory)
                        if (displayState.teamScores.size > 1) Text("فريق 2: ${displayState.teamScores[1]}", color = BasraLanIvory)
                    }
                    Text("الدور: ${displayState.players[displayState.currentPlayer].name}", color = if (isMyTurn) BasraLanGold else Color.LightGray)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        displayState.players.forEachIndexed { index, player ->
                            Column(Modifier.weight(1f).background(if (index == ownSeat) Color(0xFF24493C) else Color(0xFF1B2130), RoundedCornerShape(9.dp)).padding(7.dp)) {
                                Text(if (index == ownSeat) "أنت" else player.name, color = BasraLanIvory, fontSize = 10.sp)
                                Text("${player.hand.size} كروت", color = BasraLanGold, fontSize = 10.sp)
                                Text("بصرة ${displayState.basras[index]}", color = Color.LightGray, fontSize = 9.sp)
                            }
                        }
                    }
                    Column(Modifier.weight(1f).fillMaxWidth().background(BasraLanFelt, RoundedCornerShape(16.dp)).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("الطاولة · ${displayState.table.size} كروت", color = BasraLanIvory)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            displayState.table.chunked(6).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    row.forEach { card ->
                                        Surface(color = BasraLanIvory, shape = RoundedCornerShape(6.dp)) {
                                            Text(card.label + basraSuitSymbol(card.suit), color = if (card.suit == Suit.HEARTS || card.suit == Suit.DIAMONDS) Color(0xFFB3261E) else Color(0xFF202824),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp), fontSize = 13.sp)
                                        }
                                    }
                                }
                            }
                            if (displayState.table.isEmpty()) Text("الطاولة فارغة", color = Color.LightGray)
                        }
                        Text("المخزن: ${displayState.deck.size} · الأوراق المجمعة تظهر في نتيجة الجولة", color = Color.White, fontSize = 11.sp)
                    }
                    Text("أوراقك (${ownHand.size})", color = BasraLanIvory)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        ownHand.forEach { card ->
                            val active = card == selected
                            Surface(color = if (active) BasraLanGold else BasraLanIvory, shape = RoundedCornerShape(7.dp),
                                modifier = Modifier.clickable(enabled = isMyTurn, onClick = { selected = card })) {
                                Column(Modifier.padding(horizontal = 10.dp, vertical = 11.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(card.label, color = Color(0xFF202824), fontSize = 14.sp)
                                    Text(basraSuitSymbol(card.suit), color = if (card.suit == Suit.HEARTS || card.suit == Suit.DIAMONDS) Color.Red else Color.Black)
                                }
                            }
                        }
                    }
                    Button(onClick = {
                        val card = selected
                        if (card != null && isMyTurn) {
                            val action = JSONObject().put("rank", card.rank).put("suit", card.suit.name)
                            if (isHost) applyAction(0, action) else network?.send("basra_action", action.toString())
                        }
                    }, enabled = selected != null && isMyTurn, modifier = Modifier.fillMaxWidth()) {
                        Text("العب الكارت المختار")
                    }
                    if (displayState.finished && isHost) {
                        Button(onClick = {
                            hostState?.let { hostState = BasraEngine.nextGame(it) }
                            publish()
                            status = "بدأت جولة جديدة مع الاحتفاظ بالنقاط."
                        }, modifier = Modifier.fillMaxWidth()) { Text("الجولة التالية") }
                    }
                }
            }
            Text(status, color = Color.LightGray, fontSize = 10.sp)
        }
    }
}
