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
import com.yalla.games.tarneeb.*
import org.json.JSONArray
import org.json.JSONObject

private val TarneebOnlineBg = Color(0xFF10131C)
private val TarneebOnlineGold = Color(0xFFE6BD76)

private fun tarneebCardJson(card: TarneebCard) = JSONObject()
    .put("id", card.id).put("rank", card.rank).put("suit", card.suit.name)

private fun tarneebCardFromJson(json: JSONObject) = TarneebCard(
    TarneebSuit.valueOf(json.getString("suit")), json.getInt("rank"), json.getInt("id")
)

private fun tarneebHandJson(hand: List<TarneebCard>) =
    JSONArray().apply { hand.forEach { put(tarneebCardJson(it)) } }.toString()

private fun tarneebPublicJson(state: TarneebState): String {
    val hands = JSONArray().apply { state.hands.forEach { put(it.size) } }
    val bids = JSONArray().apply { state.bids.forEach { put(it ?: JSONObject.NULL) } }
    val passed = JSONArray().apply { state.bidPassed.forEach { put(it) } }
    val trick = JSONArray().apply {
        state.trick.forEach { put(JSONObject().put("player", it.player).put("card", tarneebCardJson(it.card))) }
    }
    val tricks = JSONArray().apply { state.tricksWon.forEach { put(it) } }
    val scores = JSONArray().apply { state.scores.forEach { put(it) } }
    return JSONObject()
        .put("handCounts", hands).put("bids", bids).put("passed", passed)
        .put("trick", trick).put("tricksWon", tricks).put("scores", scores)
        .put("dealer", state.dealer).put("currentPlayer", state.currentPlayer)
        .put("contractTeam", state.contractTeam ?: JSONObject.NULL)
        .put("contract", state.contract).put("trump", state.trump?.name ?: JSONObject.NULL)
        .put("phase", state.phase.name).put("winner", state.winner ?: JSONObject.NULL)
        .put("message", state.message).toString()
}

private fun buildTarneebClientState(pub: JSONObject, hand: List<TarneebCard>, seat: Int): TarneebState {
    val counts = pub.getJSONArray("handCounts")
    val hands = List(4) { player ->
        if (player == seat) hand else List(counts.getInt(player)) { n ->
            TarneebCard(TarneebSuit.values()[player], 2 + (n % 13), -10000 - player * 100 - n)
        }
    }
    val bidsJson = pub.getJSONArray("bids")
    val bids = List(4) { i -> if (bidsJson.isNull(i)) null else bidsJson.getInt(i) }
    val passedJson = pub.getJSONArray("passed")
    val passed = (0 until passedJson.length()).map { passedJson.getInt(it) }.toSet()
    val trickJson = pub.getJSONArray("trick")
    val trick = List(trickJson.length()) { i ->
        val item = trickJson.getJSONObject(i)
        PlayedTarneebCard(item.getInt("player"), tarneebCardFromJson(item.getJSONObject("card")))
    }
    val tricksJson = pub.getJSONArray("tricksWon")
    val scoresJson = pub.getJSONArray("scores")
    val team = if (pub.isNull("contractTeam")) null else pub.getInt("contractTeam")
    val trump = pub.optString("trump").takeIf { it.isNotBlank() && it != "null" }?.let { TarneebSuit.valueOf(it) }
    val winner = if (pub.isNull("winner")) null else pub.getInt("winner")
    return TarneebState(
        hands = hands,
        dealer = pub.getInt("dealer"),
        currentPlayer = pub.getInt("currentPlayer"),
        bids = bids,
        bidPassed = passed,
        contractTeam = team,
        contract = pub.getInt("contract"),
        trump = trump,
        trick = trick,
        tricksWon = List(4) { tricksJson.getInt(it) },
        scores = List(2) { scoresJson.getInt(it) },
        phase = TarneebPhase.valueOf(pub.getString("phase")),
        winner = winner,
        message = pub.optString("message")
    )
}

private fun tarneebSuitLabel(suit: TarneebSuit) = when (suit) {
    TarneebSuit.CLUBS -> "♣"
    TarneebSuit.DIAMONDS -> "♦"
    TarneebSuit.HEARTS -> "♥"
    TarneebSuit.SPADES -> "♠"
}
private fun tarneebRankLabel(rank: Int) = when (rank) {
    11 -> "J"; 12 -> "Q"; 13 -> "K"; 14 -> "A"; else -> rank.toString()
}

@Composable
fun TarneebOnlineScreen(onBack: () -> Unit, roomMode: String = "BOTH") {
    val context = LocalContext.current
    val handler = remember { Handler(Looper.getMainLooper()) }
    var network by remember { mutableStateOf<LocalRoomNetwork?>(null) }
    var internetRoomCode by remember { mutableStateOf<String?>(null) }
    var roomName by remember { mutableStateOf("Yalla Tarneeb") }
    var rooms by remember { mutableStateOf<List<Triple<String, String, Int>>>(emptyList()) }
    var status by remember { mutableStateOf("استضف غرفة أو انضم لغرفة صديقك على نفس Wi‑Fi أو Hotspot.") }
    var connected by remember { mutableStateOf(false) }
    var isHost by remember { mutableStateOf(false) }
    var seat by remember { mutableIntStateOf(-1) }
    var clientSeats by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    val savedMatches = remember(context) { context.getSharedPreferences("yalla_saved_matches", 0) }
    val restoredMatch = remember(savedMatches) {
        runCatching {
            savedMatches.getString("tarneeb_snapshot", null)?.let { raw ->
                val root = JSONObject(raw)
                val pub = root.getJSONObject("public")
                val handsJson = root.getJSONArray("hands")
                val hands = List(handsJson.length()) { i ->
                    val arr = handsJson.getJSONArray(i)
                    List(arr.length()) { n -> tarneebCardFromJson(arr.getJSONObject(n)) }
                }
                val base = buildTarneebClientState(pub, hands.firstOrNull().orEmpty(), 0)
                base.copy(hands = hands)
            }
        }.getOrNull()
    }
    var clientPlayerIds by remember { mutableStateOf<Map<Int, String>>(runCatching {
        val ids = JSONObject(savedMatches.getString("tarneeb_player_ids", "{}") ?: "{}")
        (0 until 4).mapNotNull { seat -> ids.optString(seat.toString()).takeIf { it.isNotBlank() }?.let { seat to it } }.toMap()
    }.getOrDefault(emptyMap())) }
    var hostState by remember { mutableStateOf<TarneebState?>(restoredMatch) }
    var publicState by remember { mutableStateOf<JSONObject?>(null) }
    var privateHand by remember { mutableStateOf<List<TarneebCard>?>(null) }
    var selectedCardId by remember { mutableStateOf<Int?>(null) }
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
            val hands = JSONArray().apply { state.hands.forEach { hand -> put(JSONArray().apply { hand.forEach { put(tarneebCardJson(it)) } }) } }
            val ids = JSONObject().apply { clientPlayerIds.forEach { (seat, playerId) -> put(seat.toString(), playerId) } }
            savedMatches.edit().putString("tarneeb_snapshot", JSONObject().put("public", JSONObject(tarneebPublicJson(state))).put("hands", hands).toString())
                .putString("tarneeb_player_ids", ids.toString()).apply()
        }
        network?.broadcast("tarneeb_public", tarneebPublicJson(state))
        clientSeats.forEach { (playerSeat, clientId) ->
            network?.sendToClient(clientId, "tarneeb_hand", tarneebHandJson(state.hands[playerSeat]))
        }
    }

    fun startNewDeal() {
        hostState = TarneebEngine.newGame(dealer = hostState?.let { (it.dealer + 1) % 4 } ?: 0)
            .copy(scores = hostState?.scores ?: listOf(0, 0))
        publish()
    }

    fun applyAction(player: Int, action: JSONObject) {
        val state = hostState ?: return
        if (state.phase == TarneebPhase.ROUND_OVER || state.phase == TarneebPhase.GAME_OVER || state.currentPlayer != player) return
        try {
            val next = when (action.getString("action")) {
                "bid" -> {
                    val value = if (action.isNull("value")) null else action.getInt("value")
                    TarneebEngine.bid(state, player, value)
                }
                "trump" -> TarneebEngine.chooseTrump(state, player, TarneebSuit.valueOf(action.getString("suit")))
                "play" -> TarneebEngine.play(state, player, action.getInt("cardId"))
                else -> return
            }
            hostState = next
            publish()
            status = next.message
            selectedCardId = null
        } catch (e: Exception) {
            val message = e.message ?: "الحركة غير مسموحة"
            status = message
            clientSeats[player]?.let { network?.sendToClient(it, "tarneeb_error", message) }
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
                                network?.sendToClient(senderId, "tarneeb_seat", freeSeat.toString())
                                if (hostState != null) {
                                    publish()
                                    status = "عاد اللاعب إلى مقعده واستُعيدت حالة المباراة."
                                } else if (clientSeats.size == 3) {
                                    hostState = TarneebEngine.newGame()
                                    publish()
                                    status = "اكتمل عدد اللاعبين. بدأت مباراة الطرنيب."
                                } else {
                                    network?.broadcast("tarneeb_wait", "في انتظار اكتمال اللاعبين: ${clientSeats.size + 1}/4")
                                    status = "انضم لاعب ${clientSeats.size + 1}/4"
                                }
                            }
                        }
                        "tarneeb_action" -> if (isHost) {
                            val player = clientSeats.entries.firstOrNull { it.value == senderId }?.key
                            if (player != null) applyAction(player, JSONObject(payload))
                        }
                        "tarneeb_seat" -> {
                            seat = payload.toIntOrNull() ?: -1
                            status = "مقعدك اللاعب ${seat + 1}. في انتظار اكتمال الغرفة."
                        }
                        "tarneeb_wait" -> {
                            publicState = null
                            privateHand = null
                            status = payload
                        }
                        "tarneeb_error" -> status = payload
                        "tarneeb_public" -> {
                            publicState = JSONObject(payload)
                            status = publicState?.optString("message", "المباراة جارية") ?: "المباراة جارية"
                            selectedCardId = null
                        }
                        "tarneeb_hand" -> {
                            val array = JSONArray(payload)
                            privateHand = List(array.length()) { tarneebCardFromJson(array.getJSONObject(it)) }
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
                        status = "انقطع لاعب. ${clientSeats.size + 1}/4 متصلون."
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
                        status = "انقطع الاتصال: $reason"
                    }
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
        if (pub != null && hand != null && seat in 0..3) buildTarneebClientState(pub, hand, seat) else null
    }
    val ownSeat = if (isHost) 0 else seat
    val ownHand = displayState?.hands?.getOrNull(ownSeat).orEmpty()
    val isMyTurn = displayState != null && ownSeat >= 0 && displayState.currentPlayer == ownSeat &&
        displayState.phase != TarneebPhase.GAME_OVER && displayState.phase != TarneebPhase.ROUND_OVER
    val selectedCard = ownHand.firstOrNull { it.id == selectedCardId }
    val legalCards = if (displayState != null && isMyTurn && displayState.phase == TarneebPhase.PLAYING && displayState.trump != null)
        TarneebEngine.legalCards(displayState, ownSeat) else emptyList()

    Surface(Modifier.fillMaxSize(), color = TarneebOnlineBg) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹ رجوع", color = TarneebOnlineGold, modifier = Modifier.clickable(onClick = onBack))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("طرنيب أونلاين", color = Color.White, fontSize = 23.sp)
                    Text("4 لاعبين · فريقان · Wi‑Fi / Hotspot", color = Color.LightGray, fontSize = 10.sp)
                }
            }
            if (!connected || isHost) {
                RoomInviteControls(
                    gameKey = "Tarneeb",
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
                    onJoinInternet = { code, url -> status = "جاري الانضمام إلى غرفة الإنترنت..."; network?.joinInternetRoom(code, "Tarneeb", url) }
                    )
            }
            if (!connected) {
                Column(Modifier.fillMaxWidth().background(Color(0xFF1B2130), RoundedCornerShape(15.dp)).padding(13.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = roomName, onValueChange = { roomName = it.take(28) },
                        modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("اسم الغرفة") })
                    if (roomMode != "JOIN") {
Button(onClick = { withWifiPermission {
                        status = "جاري تشغيل الغرفة..."
                        network?.startHosting(roomName.ifBlank { "Yalla Tarneeb" })
                    } }, modifier = Modifier.fillMaxWidth()) { Text("استضافة مباراة") }
}
                    if (roomMode != "CREATE") {
Button(onClick = { withWifiPermission {
                        rooms = emptyList()
                        status = "جاري البحث عن الغرف..."
                        network?.startDiscovery()
                    } }, modifier = Modifier.fillMaxWidth()) { Text("البحث عن مباراة") }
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
                Text(status, color = TarneebOnlineGold, fontSize = 12.sp)
                if (displayState == null) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = TarneebOnlineGold)
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Text("فريق 1: ${displayState.scores[0]}", color = Color.White)
                        Text("فريق 2: ${displayState.scores[1]}", color = Color.White)
                    }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        displayState.hands.forEachIndexed { index, hand ->
                            Column(Modifier.background(if (index == ownSeat) Color(0xFF34445D) else Color(0xFF1B2130), RoundedCornerShape(9.dp)).padding(8.dp)) {
                                Text(if (index == ownSeat) "أنت" else "لاعب ${index + 1}", color = if (index == displayState.currentPlayer) TarneebOnlineGold else Color.White, fontSize = 11.sp)
                                Text("${hand.size} ورقة · مزايدة ${displayState.bids[index]?.toString() ?: if (index in displayState.bidPassed) "Pass" else "—"}", color = Color.LightGray, fontSize = 9.sp)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().weight(1f).background(Color(0xFF173F35), RoundedCornerShape(16.dp)).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("الحكم", color = Color.White)
                            Text(displayState.trump?.let { tarneebSuitLabel(it) } ?: "—", color = TarneebOnlineGold, fontSize = 27.sp)
                            Text("العقد ${displayState.contract}", color = Color.White)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("اللمة الحالية", color = Color.White)
                            displayState.trick.forEach { played ->
                                Text("P${played.player + 1}: ${tarneebRankLabel(played.card.rank)}${tarneebSuitLabel(played.card.suit)}", color = Color.White, fontSize = 13.sp)
                            }
                            Text("اللمات: ${displayState.tricksWon.joinToString(" · ")}", color = TarneebOnlineGold, fontSize = 10.sp)
                        }
                    }
                    Text(if (isMyTurn) "دورك" else "الدور: اللاعب ${displayState.currentPlayer + 1}", color = Color.White)
                    if (isMyTurn && displayState.phase == TarneebPhase.BIDDING) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            val highest = displayState.bids.filterNotNull().maxOrNull() ?: 6
                            (7..13).forEach { bid ->
                                Button(onClick = { val a = JSONObject().put("action", "bid").put("value", bid); if (isHost) applyAction(0, a) else network?.send("tarneeb_action", a.toString()) },
                                    enabled = bid > highest, modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) { Text("$bid") }
                            }
                        }
                        OutlinedButton(onClick = { val a = JSONObject().put("action", "bid").put("value", JSONObject.NULL); if (isHost) applyAction(0, a) else network?.send("tarneeb_action", a.toString()) },
                            modifier = Modifier.fillMaxWidth()) { Text("تمرير") }
                    }
                    if (isMyTurn && displayState.phase == TarneebPhase.PLAYING && displayState.trump == null) {
                        Text("اختيار الحكم — فريق العقد: ${displayState.contractTeam?.plus(1)}", color = Color.White)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TarneebSuit.values().forEach { suit ->
                                Button(onClick = { val a = JSONObject().put("action", "trump").put("suit", suit.name); if (isHost) applyAction(0, a) else network?.send("tarneeb_action", a.toString()) },
                                    modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) { Text(tarneebSuitLabel(suit)) }
                            }
                        }
                    }
                    if (displayState.phase == TarneebPhase.BIDDING || displayState.phase == TarneebPhase.PLAYING) {
                        Text("أوراقك (${ownHand.size})", color = Color.White)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            ownHand.forEach { card ->
                                val red = card.suit == TarneebSuit.HEARTS || card.suit == TarneebSuit.DIAMONDS
                                Button(onClick = { if (isMyTurn && displayState.phase == TarneebPhase.PLAYING) selectedCardId = card.id },
                                    enabled = isMyTurn && displayState.phase == TarneebPhase.PLAYING,
                                    colors = ButtonDefaults.buttonColors(containerColor = if (selectedCardId == card.id) TarneebOnlineGold else Color(0xFFF2EBDD),
                                        contentColor = if (red) Color(0xFFB52D3A) else Color(0xFF20232B)),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)) {
                                    Text(tarneebRankLabel(card.rank) + tarneebSuitLabel(card.suit), fontSize = 13.sp)
                                }
                            }
                        }
                    }
                    if (isMyTurn && displayState.phase == TarneebPhase.PLAYING && displayState.trump != null) {
                        Button(onClick = {
                            selectedCard?.let { card ->
                                val a = JSONObject().put("action", "play").put("cardId", card.id)
                                if (isHost) applyAction(0, a) else network?.send("tarneeb_action", a.toString())
                            }
                        }, enabled = selectedCard != null && legalCards.any { it.id == selectedCard.id }, modifier = Modifier.fillMaxWidth()) { Text("العب الورقة") }
                    }
                    if (isHost && displayState.phase == TarneebPhase.ROUND_OVER) {
                        Button(onClick = { startNewDeal() }, modifier = Modifier.fillMaxWidth()) { Text("الجولة التالية") }
                    }
                    if (isHost && displayState.phase == TarneebPhase.GAME_OVER) {
                        Button(onClick = { hostState = TarneebEngine.newGame(); publish() }, modifier = Modifier.fillMaxWidth()) { Text("مباراة جديدة") }
                    }
                }
            }
        }
    }
}
