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
import com.yalla.games.fortyone.*
import com.yalla.games.network.LocalRoomNetwork
import org.json.JSONArray
import org.json.JSONObject

private val FortyLanBg = Color(0xFF10131C)
private val FortyLanGold = Color(0xFFFFD36E)
private val FortyLanIvory = Color(0xFFF2EBDD)

private fun fortyLanCardJson(card: FortyOneCard) =
    JSONObject().put("id", card.id).put("rank", card.rank).put("suit", card.suit.name)

private fun fortyLanCardFromJson(json: JSONObject) =
    FortyOneCard(FortyOneSuit.valueOf(json.getString("suit")), json.getInt("rank"), json.getInt("id"))

private fun fortyLanCardName(card: FortyOneCard) =
    (when (card.rank) { 11 -> "J"; 12 -> "Q"; 13 -> "K"; 14 -> "A"; else -> card.rank.toString() }) +
        (when (card.suit) {
            FortyOneSuit.CLUBS -> "♣"; FortyOneSuit.DIAMONDS -> "♦"
            FortyOneSuit.HEARTS -> "♥"; FortyOneSuit.SPADES -> "♠"
        })

private fun fortyLanHandJson(hand: List<FortyOneCard>) =
    JSONArray().apply { hand.forEach { put(fortyLanCardJson(it)) } }.toString()

private fun fortyLanPublicJson(state: FortyOneState): String {
    val counts = JSONArray().apply { state.hands.forEach { put(it.size) } }
    val bids = JSONArray().apply { state.bids.forEach { put(it ?: JSONObject.NULL) } }
    val trick = JSONArray().apply {
        state.trick.forEach { put(JSONObject().put("player", it.player).put("card", fortyLanCardJson(it.card))) }
    }
    val won = JSONArray().apply { state.tricksWon.forEach { put(it) } }
    val scores = JSONArray().apply { state.scores.forEach { put(it) } }
    return JSONObject().put("handCounts", counts).put("bids", bids).put("trick", trick)
        .put("tricksWon", won).put("scores", scores).put("dealer", state.dealer)
        .put("currentPlayer", state.currentPlayer).put("trumpCard", fortyLanCardJson(state.trumpCard))
        .put("trump", state.trump.name).put("phase", state.phase.name)
        .put("winnerTeam", state.winnerTeam ?: JSONObject.NULL).put("message", state.message).toString()
}

private fun fortyLanClientState(pub: JSONObject, privateHand: List<FortyOneCard>, seat: Int): FortyOneState {
    val counts = pub.getJSONArray("handCounts")
    val hands = List(4) { player ->
        if (player == seat) privateHand else List(counts.getInt(player)) { n ->
            FortyOneCard(FortyOneSuit.values()[player], 2 + n % 13, -10000 - player * 100 - n)
        }
    }
    val bidsJson = pub.getJSONArray("bids")
    val bids = List(4) { i -> if (bidsJson.isNull(i)) null else bidsJson.getInt(i) }
    val trickJson = pub.getJSONArray("trick")
    val trick = List(trickJson.length()) { i ->
        val item = trickJson.getJSONObject(i)
        FortyOnePlayed(item.getInt("player"), fortyLanCardFromJson(item.getJSONObject("card")))
    }
    val wonJson = pub.getJSONArray("tricksWon")
    val scoresJson = pub.getJSONArray("scores")
    val winner = if (pub.isNull("winnerTeam")) null else pub.getInt("winnerTeam")
    return FortyOneState(
        hands = hands, dealer = pub.getInt("dealer"), currentPlayer = pub.getInt("currentPlayer"),
        trumpCard = fortyLanCardFromJson(pub.getJSONObject("trumpCard")),
        trump = FortyOneSuit.valueOf(pub.getString("trump")), bids = bids, trick = trick,
        tricksWon = List(4) { wonJson.getInt(it) }, scores = List(4) { scoresJson.getInt(it) },
        phase = FortyOnePhase.valueOf(pub.getString("phase")), winnerTeam = winner,
        message = pub.optString("message")
    )
}

@Composable
fun FortyOneOnlineScreen(onBack: () -> Unit, roomMode: String = "BOTH") {
    val context = LocalContext.current
    val handler = remember { Handler(Looper.getMainLooper()) }
    var network by remember { mutableStateOf<LocalRoomNetwork?>(null) }
    var internetRoomCode by remember { mutableStateOf<String?>(null) }
    var roomName by remember { mutableStateOf("Yalla 41") }
    var rooms by remember { mutableStateOf<List<Triple<String, String, Int>>>(emptyList()) }
    var status by remember { mutableStateOf("استضف غرفة أو انضم لغرفة صديقك على نفس Wi-Fi أو Hotspot.") }
    var connected by remember { mutableStateOf(false) }
    var isHost by remember { mutableStateOf(false) }
    var seat by remember { mutableIntStateOf(-1) }
    var clientSeats by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    val savedMatches = remember(context) { context.getSharedPreferences("yalla_saved_matches", 0) }
    val restoredMatch = remember(savedMatches) {
        runCatching {
            savedMatches.getString("fortyone_snapshot", null)?.let { raw ->
                val root = JSONObject(raw)
                val pub = root.getJSONObject("public")
                val handsJson = root.getJSONArray("hands")
                val hands = List(handsJson.length()) { i ->
                    val arr = handsJson.getJSONArray(i)
                    List(arr.length()) { n -> fortyLanCardFromJson(arr.getJSONObject(n)) }
                }
                val base = fortyLanClientState(pub, hands.firstOrNull().orEmpty(), 0)
                base.copy(hands = hands)
            }
        }.getOrNull()
    }
    var clientPlayerIds by remember { mutableStateOf<Map<Int, String>>(runCatching {
        val ids = JSONObject(savedMatches.getString("fortyone_player_ids", "{}") ?: "{}")
        (0 until 4).mapNotNull { seat -> ids.optString(seat.toString()).takeIf { it.isNotBlank() }?.let { seat to it } }.toMap()
    }.getOrDefault(emptyMap())) }
    var hostState by remember { mutableStateOf<FortyOneState?>(restoredMatch) }
    var publicState by remember { mutableStateOf<JSONObject?>(null) }
    var privateHand by remember { mutableStateOf<List<FortyOneCard>?>(null) }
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
        runCatching {
            val hands = JSONArray().apply { state.hands.forEach { hand -> put(JSONArray().apply { hand.forEach { put(fortyLanCardJson(it)) } }) } }
            val ids = JSONObject().apply { clientPlayerIds.forEach { (seat, playerId) -> put(seat.toString(), playerId) } }
            savedMatches.edit().putString("fortyone_snapshot", JSONObject().put("public", JSONObject(fortyLanPublicJson(state))).put("hands", hands).toString())
                .putString("fortyone_player_ids", ids.toString()).apply()
        }
        network?.broadcast("fortyone_public", fortyLanPublicJson(state))
        clientSeats.forEach { (playerSeat, clientId) ->
            network?.sendToClient(clientId, "fortyone_hand", fortyLanHandJson(state.hands[playerSeat]))
        }
    }
    fun beginGame() {
        hostState = FortyOneEngine.newGame()
        publish()
        status = "اكتمل عدد اللاعبين. بدأت مباراة 41."
    }
    fun applyAction(player: Int, action: JSONObject) {
        val state = hostState ?: return
        if (state.currentPlayer != player) return
        try {
            val next = when (action.getString("action")) {
                "bid" -> FortyOneEngine.bid(state, player, action.getInt("value"))
                "play" -> FortyOneEngine.play(state, player, action.getInt("cardId"))
                else -> return
            }
            hostState = next
            publish()
            status = next.message
        } catch (e: Exception) {
            val message = e.message ?: "الحركة غير مسموحة"
            status = message
            clientSeats[player]?.let { network?.sendToClient(it, "fortyone_error", message) }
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
                    status = if (host) "الغرفة جاهزة. انتظر 3 لاعبين." else "اتصلت بالمضيف، جاري تخصيص مقعدك..."
                }
            }
            override fun onPacket(senderId: String, type: String, payload: String) {
                handler.post {
                    when (type) {
                        "join" -> if (isHost) {
                            val playerId = runCatching { JSONObject(payload).optString("playerId") }.getOrDefault("")
                            val returningSeat = clientPlayerIds.entries.firstOrNull { playerId.isNotBlank() && it.value == playerId }?.key
                            val freeSeat = returningSeat ?: if (hostState == null) ((1..3).firstOrNull { it !in clientSeats.keys }) else null
                            if (freeSeat == null) network?.sendToClient(senderId, "room_full", "الغرفة مكتملة")
                            else {
                                clientSeats = clientSeats + (freeSeat to senderId)
                                if (playerId.isNotBlank()) clientPlayerIds = clientPlayerIds + (freeSeat to playerId)
                                network?.sendToClient(senderId, "fortyone_seat", freeSeat.toString())
                                if (hostState != null) {
                                    publish()
                                    status = "عاد اللاعب إلى مقعده واستُعيدت حالة المباراة."
                                } else if (clientSeats.size == 3) beginGame()
                                else network?.sendToClient(senderId, "fortyone_wait", "في انتظار اكتمال اللاعبين: ${clientSeats.size + 1}/4")
                            }
                        }
                        "fortyone_action" -> if (isHost) {
                            val player = clientSeats.entries.firstOrNull { it.value == senderId }?.key
                            if (player != null) applyAction(player, JSONObject(payload))
                        }
                        "fortyone_seat" -> { seat = payload.toIntOrNull() ?: -1; status = "تم تخصيص مقعد اللاعب ${seat + 1}." }
                        "fortyone_wait" -> { publicState = null; privateHand = null; status = payload }
                        "fortyone_error" -> status = payload
                        "fortyone_public" -> { publicState = JSONObject(payload); status = publicState?.optString("message", "المباراة جارية") ?: "المباراة جارية" }
                        "fortyone_hand" -> {
                            val array = JSONArray(payload)
                            privateHand = List(array.length()) { fortyLanCardFromJson(array.getJSONObject(it)) }
                        }
                        "room_full" -> { status = payload; connected = false; seat = -1; network?.disconnectFromRoom() }
                    }
                }
            }
            override fun onClientDisconnected(clientId: String) {
                handler.post {
                    val removed = clientSeats.entries.firstOrNull { it.value == clientId }?.key
                    if (isHost && removed != null) {
                        clientSeats = clientSeats - removed
                        status = "انقطع لاعب. ${clientSeats.size + 1}/4 متصلون."
                    }
                }
            }
            override fun onDisconnected(reason: String) {
                handler.post { if (!isHost) { connected = false; seat = -1; status = "انقطع الاتصال: $reason" } }
            }
            override fun onError(message: String) { handler.post { status = message } }
        })
        network = manager
        onDispose { manager.close(); network = null; handler.removeCallbacksAndMessages(null) }
    }
    val displayState = if (isHost) hostState else {
        val pub = publicState
        val hand = privateHand
        if (pub != null && hand != null && seat >= 0) fortyLanClientState(pub, hand, seat) else null
    }
    val ownSeat = if (isHost) 0 else seat
    val isMyTurn = displayState != null && ownSeat >= 0 && displayState.currentPlayer == ownSeat
    fun sendAction(action: JSONObject) {
        if (isHost) applyAction(0, action) else network?.send("fortyone_action", action.toString())
    }

    Surface(Modifier.fillMaxSize(), color = FortyLanBg) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹ رجوع", color = FortyLanGold, modifier = Modifier.clickable(onClick = onBack))
                Spacer(Modifier.width(12.dp))
                Column { Text("41 أونلاين", color = FortyLanIvory, fontSize = 23.sp); Text("4 هواتف · فريقان · حكم متغير", color = Color.LightGray, fontSize = 10.sp) }
            }
            if (!connected || isHost) {
                RoomInviteControls(
                    gameKey = "FortyOne",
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
                    onJoinInternet = { code, url -> status = "جاري الانضمام إلى غرفة الإنترنت..."; network?.joinInternetRoom(code, "FortyOne", url) }
                    )
            }
            if (!connected) {
                Column(Modifier.fillMaxWidth().background(Color(0xFF1B2130), RoundedCornerShape(15.dp)).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    OutlinedTextField(value = roomName, onValueChange = { roomName = it.take(32) }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("اسم الغرفة") })
                    if (roomMode != "JOIN") {
Button(onClick = { withWifiPermission { status = "جاري تشغيل الغرفة..."; network?.startHosting(roomName.ifBlank { "Yalla 41" }) } }, modifier = Modifier.fillMaxWidth()) { Text("استضافة مباراة") }
}
                    Divider(color = Color.White.copy(alpha = .15f))
                    if (roomMode != "CREATE") {
Button(onClick = { withWifiPermission { rooms = emptyList(); status = "جاري البحث عن الغرف..."; network?.startDiscovery() } },
                        modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF253A4A))) { Text("البحث عن مباراة") }
}
                    if (roomMode != "CREATE") {
rooms.forEach { room ->
                        Row(Modifier.fillMaxWidth().background(Color(0xFF173F35), RoundedCornerShape(10.dp)).padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text(room.first, color = FortyLanIvory); Text(room.second, color = Color.LightGray, fontSize = 10.sp) }
                            TextButton(onClick = { network?.stopDiscovery(); network?.joinRoom(room.second, room.third); status = "جاري الاتصال..." }) { Text("انضمام") }
                        }
                    }
}

                }
            } else if (displayState == null) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) { CircularProgressIndicator(color = FortyLanGold); Text(status, color = Color.White) }
                }
            } else {
                Text(status, color = FortyLanGold, fontSize = 12.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    displayState.scores.forEachIndexed { i, score -> Text("P${i + 1}: $score", color = Color.White, fontSize = 11.sp) }
                }
                Text("الدور: اللاعب ${displayState.currentPlayer + 1} · الفريق ${displayState.currentPlayer % 2 + 1}", color = if (isMyTurn) FortyLanGold else Color.LightGray)
                Box(Modifier.fillMaxWidth().weight(1f).background(Color(0xFF173F35), RoundedCornerShape(16.dp)).padding(12.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("ورقة تحديد الحكم: ${fortyLanCardName(displayState.trumpCard)}", color = Color.White)
                        Text("الطرنيب الحالي: ${displayState.trump}", color = FortyLanGold, fontSize = 24.sp)
                        Text("المزايدات: ${displayState.bids.joinToString(" · ") { it?.toString() ?: "—" }}", color = Color.White)
                        displayState.trick.forEach { Text("لاعب ${it.player + 1}: ${fortyLanCardName(it.card)}", color = Color.White) }
                        Text("الأكلات: ${displayState.tricksWon.joinToString(" · ")}", color = FortyLanGold)
                        displayState.winnerTeam?.let { Text("الفائز: الفريق ${it + 1}", color = Color.White, fontSize = 22.sp) }
                    }
                }
                if (displayState.phase == FortyOnePhase.BIDDING && isMyTurn) {
                    Text("اطلب عدد الأكلات (2–13)", color = Color.White)
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        (2..13 step 6).forEach { start ->
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                (start..minOf(start + 5, 13)).forEach { value ->
                                    Button(onClick = { sendAction(JSONObject().put("action", "bid").put("value", value)) },
                                        modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) { Text("$value") }
                                }
                            }
                        }
                    }
                }
                if (displayState.phase == FortyOnePhase.PLAYING && isMyTurn) {
                    Text("أوراقك", color = Color.White)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        FortyOneEngine.legalCards(displayState).forEach { card ->
                            val red = card.suit == FortyOneSuit.HEARTS || card.suit == FortyOneSuit.DIAMONDS
                            Button(onClick = { sendAction(JSONObject().put("action", "play").put("cardId", card.id)) },
                                colors = ButtonDefaults.buttonColors(containerColor = FortyLanIvory, contentColor = if (red) Color(0xFFB52D3A) else Color(0xFF20232B)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)) { Text(fortyLanCardName(card)) }
                        }
                    }
                }
                if (displayState.phase == FortyOnePhase.ROUND_OVER && isHost) {
                    Button(onClick = { hostState = FortyOneEngine.nextRound(displayState); publish() }, modifier = Modifier.fillMaxWidth()) { Text("الجولة التالية") }
                }
                if (displayState.phase == FortyOnePhase.GAME_OVER && isHost) {
                    Button(onClick = { hostState = FortyOneEngine.newGame(); publish() }, modifier = Modifier.fillMaxWidth()) { Text("مباراة جديدة") }
                }
            }
            Text(status, color = Color.LightGray, fontSize = 10.sp)
        }
    }
}
