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
import com.yalla.games.estimation.*
import com.yalla.games.network.LocalRoomNetwork
import org.json.JSONArray
import org.json.JSONObject

private val EstOnlineBg = Color(0xFF10131C)
private val EstOnlineGold = Color(0xFFE6BD76)

private fun estOnlineCardJson(card: EstCard) = JSONObject()
    .put("id", card.id).put("rank", card.rank).put("suit", card.suit.name)
private fun estOnlineCardFromJson(json: JSONObject) = EstCard(
    EstSuit.valueOf(json.getString("suit")), json.getInt("rank"), json.getInt("id")
)
private fun estOnlineHandJson(hand: List<EstCard>) =
    JSONArray().apply { hand.forEach { put(estOnlineCardJson(it)) } }.toString()

private fun estOnlinePublicJson(state: EstState): String {
    val handCounts = JSONArray().apply { state.hands.forEach { put(it.size) } }
    val bids = JSONArray().apply { state.bids.forEach { put(it ?: JSONObject.NULL) } }
    val trick = JSONArray().apply {
        state.trick.forEach { put(JSONObject().put("player", it.player).put("card", estOnlineCardJson(it.card))) }
    }
    val tricks = JSONArray().apply { state.tricks.forEach { put(it) } }
    val scores = JSONArray().apply { state.scores.forEach { put(it) } }
    val results = JSONArray().apply { state.roundResults.forEach { put(it) } }
    return JSONObject().put("handCounts", handCounts).put("bids", bids).put("trick", trick)
        .put("tricks", tricks).put("scores", scores).put("roundResults", results)
        .put("currentPlayer", state.currentPlayer).put("dealer", state.dealer)
        .put("phase", state.phase.name).put("message", state.message)
        .put("roundNumber", state.roundNumber).put("trump", state.trump?.name ?: JSONObject.NULL)
        .put("caller", state.caller ?: JSONObject.NULL).put("multiplier", state.multiplier)
        .put("noSuccessStreak", state.noSuccessStreak).toString()
}

private fun buildEstOnlineClientState(pub: JSONObject, hand: List<EstCard>, seat: Int): EstState {
    val counts = pub.getJSONArray("handCounts")
    val hands = List(4) { player ->
        if (player == seat) hand else List(counts.getInt(player)) { n ->
            EstCard(EstSuit.values()[player], 2 + (n % 13), -10000 - player * 100 - n)
        }
    }
    val bidsJson = pub.getJSONArray("bids")
    val bids = List(4) { i -> if (bidsJson.isNull(i)) null else bidsJson.getInt(i) }
    val trickJson = pub.getJSONArray("trick")
    val trick = List(trickJson.length()) { i ->
        val item = trickJson.getJSONObject(i)
        EstPlayed(item.getInt("player"), estOnlineCardFromJson(item.getJSONObject("card")))
    }
    val tricksJson = pub.getJSONArray("tricks")
    val scoresJson = pub.getJSONArray("scores")
    val resultsJson = pub.getJSONArray("roundResults")
    val trump = pub.optString("trump").takeIf { it.isNotBlank() && it != "null" }?.let { EstSuit.valueOf(it) }
    val caller = if (pub.isNull("caller")) null else pub.getInt("caller")
    return EstState(
        hands = hands, currentPlayer = pub.getInt("currentPlayer"), bids = bids, trick = trick,
        tricks = List(4) { tricksJson.getInt(it) }, scores = List(4) { scoresJson.getInt(it) },
        phase = EstPhase.valueOf(pub.getString("phase")), message = pub.optString("message"),
        roundNumber = pub.getInt("roundNumber"), dealer = pub.getInt("dealer"), trump = trump,
        caller = caller, multiplier = pub.getInt("multiplier"), noSuccessStreak = pub.getInt("noSuccessStreak"),
        roundResults = List(resultsJson.length()) { resultsJson.getString(it) }
    )
}

private fun estOnlineSuit(suit: EstSuit) = when (suit) {
    EstSuit.CLUBS -> "♣"; EstSuit.DIAMONDS -> "♦"; EstSuit.HEARTS -> "♥"; EstSuit.SPADES -> "♠"
}
private fun estOnlineRank(rank: Int) = when (rank) {
    11 -> "J"; 12 -> "Q"; 13 -> "K"; 14 -> "A"; else -> rank.toString()
}
private fun estOnlineTrump(suit: EstSuit?) = suit?.let { estOnlineSuit(it) } ?: "بلا حكم"

@Composable
fun EstimationOnlineScreen(onBack: () -> Unit, roomMode: String = "BOTH") {
    val context = LocalContext.current
    val handler = remember { Handler(Looper.getMainLooper()) }
    var network by remember { mutableStateOf<LocalRoomNetwork?>(null) }
    var internetRoomCode by remember { mutableStateOf<String?>(null) }
    var roomName by remember { mutableStateOf("Yalla Estimation") }
    var rooms by remember { mutableStateOf<List<Triple<String, String, Int>>>(emptyList()) }
    var status by remember { mutableStateOf("استضف غرفة أو انضم لغرفة صديقك على نفس Wi‑Fi أو Hotspot.") }
    var connected by remember { mutableStateOf(false) }
    var isHost by remember { mutableStateOf(false) }
    var seat by remember { mutableIntStateOf(-1) }
    var clientSeats by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    val savedMatches = remember(context) { context.getSharedPreferences("yalla_saved_matches", 0) }
    val restoredMatch = remember(savedMatches) {
        runCatching {
            savedMatches.getString("estimation_snapshot", null)?.let { raw ->
                val root = JSONObject(raw)
                val pub = root.getJSONObject("public")
                val handsJson = root.getJSONArray("hands")
                val hands = List(handsJson.length()) { i ->
                    val arr = handsJson.getJSONArray(i)
                    List(arr.length()) { n -> estOnlineCardFromJson(arr.getJSONObject(n)) }
                }
                val base = buildEstOnlineClientState(pub, hands.firstOrNull().orEmpty(), 0)
                base.copy(hands = hands)
            }
        }.getOrNull()
    }
    var clientPlayerIds by remember { mutableStateOf<Map<Int, String>>(runCatching {
        val ids = JSONObject(savedMatches.getString("estimation_player_ids", "{}") ?: "{}")
        (0 until 4).mapNotNull { seat -> ids.optString(seat.toString()).takeIf { it.isNotBlank() }?.let { seat to it } }.toMap()
    }.getOrDefault(emptyMap())) }
    var hostState by remember { mutableStateOf<EstState?>(restoredMatch) }
    var publicState by remember { mutableStateOf<JSONObject?>(null) }
    var privateHand by remember { mutableStateOf<List<EstCard>?>(null) }
    var selectedCardId by remember { mutableStateOf<Int?>(null) }
    var warning by remember { mutableStateOf("") }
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
        val state = hostState ?: return
        runCatching {
            val hands = JSONArray().apply { state.hands.forEach { hand -> put(JSONArray().apply { hand.forEach { put(estOnlineCardJson(it)) } }) } }
            val ids = JSONObject().apply { clientPlayerIds.forEach { (seat, playerId) -> put(seat.toString(), playerId) } }
            savedMatches.edit().putString("estimation_snapshot", JSONObject().put("public", JSONObject(estOnlinePublicJson(state))).put("hands", hands).toString())
                .putString("estimation_player_ids", ids.toString()).apply()
        }
        network?.broadcast("est_public", estOnlinePublicJson(state))
        clientSeats.forEach { (playerSeat, clientId) ->
            network?.sendToClient(clientId, "est_hand", estOnlineHandJson(state.hands[playerSeat]))
        }
    }
    fun applyAction(player: Int, action: JSONObject) {
        val state = hostState ?: return
        if (state.phase == EstPhase.ROUND_OVER || state.currentPlayer != player) return
        try {
            val next = when (action.getString("action")) {
                "bid" -> EstimationEngine.bid(state, player, action.getInt("value"))
                "trump" -> {
                    val suit = action.optString("suit").takeIf { it.isNotBlank() && it != "null" }?.let { EstSuit.valueOf(it) }
                    EstimationEngine.chooseTrump(state, player, suit)
                }
                "play" -> EstimationEngine.play(state, player, action.getInt("cardId"))
                else -> return
            }
            hostState = next
            publish()
            status = next.message
            warning = ""
            selectedCardId = null
        } catch (e: Exception) {
            val message = e.message ?: "الحركة غير مسموحة"
            warning = message
            status = message
            clientSeats[player]?.let { network?.sendToClient(it, "est_error", message) }
        }
    }
    fun nextDeal() {
        hostState = hostState?.let { EstimationEngine.nextRound(it) }
        publish()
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
                                network?.sendToClient(senderId, "est_seat", freeSeat.toString())
                                if (hostState != null) {
                                    publish()
                                    status = "عاد اللاعب إلى مقعده واستُعيدت حالة المباراة."
                                } else if (clientSeats.size == 3) {
                                    hostState = EstimationEngine.newGame()
                                    publish()
                                    status = "اكتمل عدد اللاعبين. بدأت مباراة الاستيميشن."
                                } else {
                                    network?.broadcast("est_wait", "في انتظار اكتمال اللاعبين: ${clientSeats.size + 1}/4")
                                    status = "انضم لاعب ${clientSeats.size + 1}/4"
                                }
                            }
                        }
                        "est_action" -> if (isHost) {
                            val player = clientSeats.entries.firstOrNull { it.value == senderId }?.key
                            if (player != null) applyAction(player, JSONObject(payload))
                        }
                        "est_seat" -> { seat = payload.toIntOrNull() ?: -1; status = "مقعدك اللاعب ${seat + 1}. في انتظار اكتمال الغرفة." }
                        "est_wait" -> { publicState = null; privateHand = null; status = payload }
                        "est_public" -> { publicState = JSONObject(payload); status = publicState?.optString("message", "المباراة جارية") ?: "المباراة جارية"; selectedCardId = null; warning = "" }
                        "est_hand" -> {
                            val array = JSONArray(payload)
                            privateHand = List(array.length()) { estOnlineCardFromJson(array.getJSONObject(it)) }
                        }
                        "est_error" -> warning = payload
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
                handler.post {
                    if (!isHost) { connected = false; seat = -1; publicState = null; privateHand = null; status = "انقطع الاتصال: $reason" }
                }
            }
            override fun onError(message: String) { handler.post { status = message } }
        })
        network = manager
        onDispose { manager.close(); network = null; handler.removeCallbacksAndMessages(null) }
    }

    val displayState = if (isHost) hostState else {
        val pub = publicState
        val hand = privateHand
        if (pub != null && hand != null && seat in 0..3) buildEstOnlineClientState(pub, hand, seat) else null
    }
    val ownSeat = if (isHost) 0 else seat
    val ownHand = displayState?.hands?.getOrNull(ownSeat).orEmpty()
    val isMyTurn = displayState != null && ownSeat >= 0 && displayState.currentPlayer == ownSeat &&
        displayState.phase != EstPhase.ROUND_OVER
    val selectedCard = ownHand.firstOrNull { it.id == selectedCardId }
    val legalCards = if (displayState != null && isMyTurn && displayState.phase == EstPhase.PLAYING)
        EstimationEngine.legalCards(displayState) else emptyList()

    Surface(Modifier.fillMaxSize(), color = EstOnlineBg) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹ رجوع", color = EstOnlineGold, modifier = Modifier.clickable(onClick = onBack))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("استيميشن أونلاين", color = Color.White, fontSize = 23.sp)
                    Text("4 لاعبين · 18 جولة · Wi‑Fi / Hotspot", color = Color.LightGray, fontSize = 10.sp)
                }
            }
            if (!connected || isHost) {
                RoomInviteControls(
                    gameKey = "Estimation",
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
                    onJoinInternet = { code, url -> status = "جاري الانضمام إلى غرفة الإنترنت..."; network?.joinInternetRoom(code, "Estimation", url) }
                    )
            }
            if (!connected) {
                Column(Modifier.fillMaxWidth().background(Color(0xFF1B2130), RoundedCornerShape(15.dp)).padding(13.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = roomName, onValueChange = { roomName = it.take(28) },
                        modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("اسم الغرفة") })
                    if (roomMode != "JOIN") {
Button(onClick = { withWifiPermission { status = "جاري تشغيل الغرفة..."; network?.startHosting(roomName.ifBlank { "Yalla Estimation" }) } },
                        modifier = Modifier.fillMaxWidth()) { Text("استضافة مباراة") }
}
                    if (roomMode != "CREATE") {
Button(onClick = { withWifiPermission { rooms = emptyList(); status = "جاري البحث عن الغرف..."; network?.startDiscovery() } },
                        modifier = Modifier.fillMaxWidth()) { Text("البحث عن مباراة") }
}
                    if (roomMode != "CREATE") {
rooms.forEach { room ->
                        Row(Modifier.fillMaxWidth().background(Color(0xFF253246), RoundedCornerShape(9.dp)).padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text(room.first, color = Color.White); Text(room.second, color = Color.LightGray, fontSize = 10.sp) }
                            TextButton(onClick = { network?.stopDiscovery(); status = "جاري الاتصال..."; network?.joinRoom(room.second, room.third) }) { Text("انضمام") }
                        }
                    }
}

                }
            } else {
                Text(status, color = EstOnlineGold, fontSize = 12.sp)
                if (warning.isNotBlank()) Text(warning, color = Color(0xFFFF9B86), fontSize = 11.sp)
                if (displayState == null) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = EstOnlineGold) }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("الجولة ${displayState.roundNumber}/18", color = EstOnlineGold)
                        Text("الموزع: ${displayState.dealer + 1}", color = Color.LightGray)
                        Text("المضاعف ×${displayState.multiplier}", color = EstOnlineGold)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        displayState.scores.forEachIndexed { index, score ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(if (index == ownSeat) "أنت" else "P${index + 1}", color = if (index == displayState.currentPlayer) EstOnlineGold else Color.LightGray, fontSize = 10.sp)
                                Text(score.toString(), color = Color.White, fontSize = 17.sp)
                                Text("مزايدة ${displayState.bids[index]?.let { if (it == -1) "دَش" else it.toString() } ?: "—"}", color = Color.LightGray, fontSize = 9.sp)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().weight(1f).background(Color(0xFF173F35), RoundedCornerShape(16.dp)).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("الحكم", color = Color.White)
                            Text(estOnlineTrump(displayState.trump), color = EstOnlineGold, fontSize = 27.sp)
                            Text("الدور P${displayState.currentPlayer + 1}", color = Color.White)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("اللمة الحالية", color = Color.White)
                            displayState.trick.forEach { played ->
                                Text("P${played.player + 1}: ${estOnlineRank(played.card.rank)}${estOnlineSuit(played.card.suit)}", color = Color.White, fontSize = 13.sp)
                            }
                            Text("اللمات: ${displayState.tricks.joinToString(" · ")}", color = EstOnlineGold, fontSize = 10.sp)
                        }
                    }
                    if (displayState.phase == EstPhase.BIDDING || displayState.phase == EstPhase.PLAYING) {
                        Text("أوراقك (${ownHand.size})", color = Color.White)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            ownHand.forEach { card ->
                                val red = card.suit == EstSuit.HEARTS || card.suit == EstSuit.DIAMONDS
                                Button(onClick = { if (isMyTurn && displayState.phase == EstPhase.PLAYING) selectedCardId = card.id },
                                    enabled = isMyTurn && displayState.phase == EstPhase.PLAYING,
                                    colors = ButtonDefaults.buttonColors(containerColor = if (selectedCardId == card.id) EstOnlineGold else Color(0xFFF2EBDD),
                                        contentColor = if (red) Color(0xFFB52D3A) else Color(0xFF20232B)),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 9.dp)) {
                                    Text(estOnlineRank(card.rank) + estOnlineSuit(card.suit), fontSize = 12.sp)
                                }
                            }
                        }
                    }
                    if (isMyTurn && displayState.phase == EstPhase.BIDDING) {
                        Text("مزايدتك — اللاعب ${ownSeat + 1}", color = Color.White)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(-1, 0, 4, 5, 6, 7).forEach { bid ->
                                Button(onClick = { val a = JSONObject().put("action", "bid").put("value", bid); if (isHost) applyAction(0, a) else network?.send("est_action", a.toString()) },
                                    modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) {
                                    Text(when (bid) { -1 -> "دَش"; 0 -> "تمرير"; else -> bid.toString() }, fontSize = 11.sp)
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            (8..13).forEach { bid ->
                                Button(onClick = { val a = JSONObject().put("action", "bid").put("value", bid); if (isHost) applyAction(0, a) else network?.send("est_action", a.toString()) },
                                    modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) { Text(bid.toString()) }
                            }
                        }
                    }
                    if (isMyTurn && displayState.phase == EstPhase.SELECT_TRUMP) {
                        Text("اختر الحكم", color = Color.White)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            EstSuit.values().forEach { suit ->
                                Button(onClick = { val a = JSONObject().put("action", "trump").put("suit", suit.name); if (isHost) applyAction(0, a) else network?.send("est_action", a.toString()) },
                                    modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) { Text(estOnlineSuit(suit)) }
                            }
                        }
                        OutlinedButton(onClick = { val a = JSONObject().put("action", "trump").put("suit", JSONObject.NULL); if (isHost) applyAction(0, a) else network?.send("est_action", a.toString()) },
                            modifier = Modifier.fillMaxWidth()) { Text("بلا حكم") }
                    }
                    if (isMyTurn && displayState.phase == EstPhase.PLAYING) {
                        Button(onClick = {
                            selectedCard?.let { card ->
                                val a = JSONObject().put("action", "play").put("cardId", card.id)
                                if (isHost) applyAction(0, a) else network?.send("est_action", a.toString())
                            }
                        }, enabled = selectedCard != null && legalCards.any { it.id == selectedCard.id }, modifier = Modifier.fillMaxWidth()) { Text("العب الورقة") }
                    }
                    if (isHost && displayState.phase == EstPhase.ROUND_OVER) {
                        Text("نتائج الجولة", color = EstOnlineGold)
                        displayState.roundResults.forEach { Text(it, color = Color.White, fontSize = 11.sp) }
                        Button(onClick = { nextDeal() }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (displayState.roundNumber == 18) "بدء دورة جديدة" else "الجولة التالية")
                        }
                    }
                }
            }
        }
    }
}
