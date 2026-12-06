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
import com.yalla.games.trix.*
import org.json.JSONArray
import org.json.JSONObject

private val TrixLanBg = Color(0xFF10131C)
private val TrixLanGold = Color(0xFFFFD36E)
private val TrixLanIvory = Color(0xFFF2EBDD)

private fun trixLanCardJson(card: TrixCard) =
    JSONObject().put("id", card.id).put("rank", card.rank).put("suit", card.suit.name)

private fun trixLanCardFromJson(json: JSONObject) =
    TrixCard(TrixSuit.valueOf(json.getString("suit")), json.getInt("rank"), json.getInt("id"))

private fun trixLanCardName(card: TrixCard) =
    (when (card.rank) { 11 -> "J"; 12 -> "Q"; 13 -> "K"; 14 -> "A"; else -> card.rank.toString() }) +
        (when (card.suit) {
            TrixSuit.CLUBS -> "♣"; TrixSuit.DIAMONDS -> "♦"
            TrixSuit.HEARTS -> "♥"; TrixSuit.SPADES -> "♠"
        })

private fun trixLanContractName(contract: TrixContract) = when (contract) {
    TrixContract.KING_OF_HEARTS -> "ملك القلوب"
    TrixContract.QUEENS -> "البنات"
    TrixContract.DIAMONDS -> "الديناري"
    TrixContract.COLLECTIONS -> "اللطوش"
    TrixContract.TRIX -> "تريكس"
}

private fun trixLanHandJson(hand: List<TrixCard>) =
    JSONArray().apply { hand.forEach { put(trixLanCardJson(it)) } }.toString()

private fun trixLanPublicJson(state: TrixState): String {
    val counts = JSONArray().apply { state.hands.forEach { put(it.size) } }
    val trick = JSONArray().apply {
        state.trick.forEach { put(JSONObject().put("player", it.player).put("card", trixLanCardJson(it.card))) }
    }
    val table = JSONArray().apply { state.tableCards.forEach { put(trixLanCardJson(it)) } }
    val won = JSONArray().apply { state.tricksWon.forEach { put(it) } }
    val scores = JSONArray().apply { state.scores.forEach { put(it) } }
    val finish = JSONArray().apply { state.finishOrder.forEach { put(it) } }
    val played = JSONArray().apply { state.playedContracts.forEach { put(it.name) } }
    val doubled = JSONArray().apply {
        state.doubledCards.forEach { (cardId, player) -> put(JSONObject().put("cardId", cardId).put("player", player)) }
    }
    val declarations = JSONArray().apply { state.declarationsDone.forEach { put(it) } }
    return JSONObject().put("handCounts", counts).put("contract", state.contract.name)
        .put("currentPlayer", state.currentPlayer).put("trick", trick).put("tableCards", table)
        .put("tricksWon", won).put("scores", scores).put("finishOrder", finish)
        .put("phase", state.phase.name).put("message", state.message)
        .put("kingdomOwner", state.kingdomOwner).put("kingdomNumber", state.kingdomNumber)
        .put("playedContracts", played).put("doubledCards", doubled)
        .put("declarationsDone", declarations).put("openingPlayer", state.openingPlayer).toString()
}

private fun trixLanClientState(pub: JSONObject, privateHand: List<TrixCard>, seat: Int): TrixState {
    val counts = pub.getJSONArray("handCounts")
    val hands = List(4) { player ->
        if (player == seat) privateHand else List(counts.getInt(player)) { n ->
            TrixCard(TrixSuit.values()[player], 2 + n % 13, -10000 - player * 100 - n)
        }
    }
    val trickJson = pub.getJSONArray("trick")
    val trick = List(trickJson.length()) { i ->
        val item = trickJson.getJSONObject(i)
        TrixPlayed(item.getInt("player"), trixLanCardFromJson(item.getJSONObject("card")))
    }
    val tableJson = pub.getJSONArray("tableCards")
    val table = List(tableJson.length()) { trixLanCardFromJson(tableJson.getJSONObject(it)) }.toSet()
    val wonJson = pub.getJSONArray("tricksWon")
    val scoresJson = pub.getJSONArray("scores")
    val finishJson = pub.getJSONArray("finishOrder")
    val playedJson = pub.getJSONArray("playedContracts")
    val doubledJson = pub.getJSONArray("doubledCards")
    val doubled = buildMap {
        for (i in 0 until doubledJson.length()) {
            val item = doubledJson.getJSONObject(i)
            put(item.getInt("cardId"), item.getInt("player"))
        }
    }
    val declarationsJson = pub.getJSONArray("declarationsDone")
    val declarations = (0 until declarationsJson.length()).map { declarationsJson.getInt(it) }.toSet()
    return TrixState(
        hands = hands,
        contract = TrixContract.valueOf(pub.getString("contract")),
        currentPlayer = pub.getInt("currentPlayer"),
        trick = trick, tableCards = table,
        tricksWon = List(4) { wonJson.getInt(it) },
        scores = List(4) { scoresJson.getInt(it) },
        finishOrder = List(finishJson.length()) { finishJson.getInt(it) },
        phase = TrixPhase.valueOf(pub.getString("phase")),
        message = pub.optString("message"),
        kingdomOwner = pub.getInt("kingdomOwner"),
        kingdomNumber = pub.getInt("kingdomNumber"),
        playedContracts = (0 until playedJson.length()).map { TrixContract.valueOf(playedJson.getString(it)) }.toSet(),
        doubledCards = doubled,
        declarationsDone = declarations,
        openingPlayer = pub.getInt("openingPlayer")
    )
}

@Composable
fun TrixOnlineScreen(onBack: () -> Unit, roomMode: String = "BOTH") {
    val context = LocalContext.current
    val handler = remember { Handler(Looper.getMainLooper()) }
    var network by remember { mutableStateOf<LocalRoomNetwork?>(null) }
    var internetRoomCode by remember { mutableStateOf<String?>(null) }
    var roomName by remember { mutableStateOf("Yalla Trix") }
    var rooms by remember { mutableStateOf<List<Triple<String, String, Int>>>(emptyList()) }
    var status by remember { mutableStateOf("استضف غرفة أو انضم لغرفة صديقك على نفس Wi-Fi أو Hotspot.") }
    var connected by remember { mutableStateOf(false) }
    var isHost by remember { mutableStateOf(false) }
    var seat by remember { mutableIntStateOf(-1) }
    var clientSeats by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    val savedMatches = remember(context) { context.getSharedPreferences("yalla_saved_matches", 0) }
    val restoredMatch = remember(savedMatches) {
        runCatching {
            savedMatches.getString("trix_snapshot", null)?.let { raw ->
                val root = JSONObject(raw)
                val pub = root.getJSONObject("public")
                val handsJson = root.getJSONArray("hands")
                val hands = List(handsJson.length()) { i ->
                    val arr = handsJson.getJSONArray(i)
                    List(arr.length()) { n -> trixLanCardFromJson(arr.getJSONObject(n)) }
                }
                val base = trixLanClientState(pub, hands.firstOrNull().orEmpty(), 0)
                base.copy(hands = hands)
            }
        }.getOrNull()
    }
    var clientPlayerIds by remember { mutableStateOf<Map<Int, String>>(runCatching {
        val ids = JSONObject(savedMatches.getString("trix_player_ids", "{}") ?: "{}")
        (0 until 4).mapNotNull { seat -> ids.optString(seat.toString()).takeIf { it.isNotBlank() }?.let { seat to it } }.toMap()
    }.getOrDefault(emptyMap())) }
    var hostState by remember { mutableStateOf<TrixState?>(restoredMatch) }
    var publicState by remember { mutableStateOf<JSONObject?>(null) }
    var privateHand by remember { mutableStateOf<List<TrixCard>?>(null) }
    var nextContractName by remember { mutableStateOf(TrixContract.QUEENS.name) }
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
            val hands = JSONArray().apply { state.hands.forEach { hand -> put(JSONArray().apply { hand.forEach { put(trixLanCardJson(it)) } }) } }
            val ids = JSONObject().apply { clientPlayerIds.forEach { (seat, playerId) -> put(seat.toString(), playerId) } }
            savedMatches.edit().putString("trix_snapshot", JSONObject().put("public", JSONObject(trixLanPublicJson(state))).put("hands", hands).toString())
                .putString("trix_player_ids", ids.toString()).apply()
        }
        network?.broadcast("trix_public", trixLanPublicJson(state))
        clientSeats.forEach { (playerSeat, clientId) ->
            network?.sendToClient(clientId, "trix_hand", trixLanHandJson(state.hands[playerSeat]))
        }
    }
    fun beginGame() {
        hostState = TrixEngine.newGame()
        publish()
        status = "اكتمل عدد اللاعبين. بدأت مملكة تريكس الأولى."
    }
    fun applyAction(player: Int, action: JSONObject) {
        val state = hostState ?: return
        if (state.currentPlayer != player) return
        try {
            val next = when (action.getString("action")) {
                "double" -> TrixEngine.declareDouble(state, player, action.getInt("cardId"))
                "finish_declarations" -> TrixEngine.finishDeclarations(state, player)
                "play" -> TrixEngine.play(state, action.getInt("cardId"))
                "pass" -> TrixEngine.pass(state)
                else -> return
            }
            hostState = next
            publish()
            status = next.message
        } catch (e: Exception) {
            val message = e.message ?: "الحركة غير مسموحة"
            status = message
            clientSeats[player]?.let { network?.sendToClient(it, "trix_error", message) }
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
                                network?.sendToClient(senderId, "trix_seat", freeSeat.toString())
                                if (hostState != null) {
                                    publish()
                                    status = "عاد اللاعب إلى مقعده واستُعيدت حالة المباراة."
                                } else if (clientSeats.size == 3) beginGame()
                                else network?.sendToClient(senderId, "trix_wait", "في انتظار اكتمال اللاعبين: ${clientSeats.size + 1}/4")
                            }
                        }
                        "trix_action" -> if (isHost) {
                            val player = clientSeats.entries.firstOrNull { it.value == senderId }?.key
                            if (player != null) applyAction(player, JSONObject(payload))
                        }
                        "trix_seat" -> { seat = payload.toIntOrNull() ?: -1; status = "تم تخصيص مقعد اللاعب ${seat + 1}." }
                        "trix_wait" -> { publicState = null; privateHand = null; status = payload }
                        "trix_error" -> status = payload
                        "trix_public" -> { publicState = JSONObject(payload); status = publicState?.optString("message", "المباراة جارية") ?: "المباراة جارية" }
                        "trix_hand" -> {
                            val array = JSONArray(payload)
                            privateHand = List(array.length()) { trixLanCardFromJson(array.getJSONObject(it)) }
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
        if (pub != null && hand != null && seat >= 0) trixLanClientState(pub, hand, seat) else null
    }
    val ownSeat = if (isHost) 0 else seat
    val ownHand = displayState?.hands?.getOrNull(ownSeat).orEmpty()
    val isMyTurn = displayState != null && ownSeat >= 0 && displayState.currentPlayer == ownSeat
    val legalCards = remember(displayState) { displayState?.let { TrixEngine.legalCards(it) }.orEmpty() }
    fun sendAction(action: JSONObject) {
        if (isHost) applyAction(0, action) else network?.send("trix_action", action.toString())
    }

    Surface(Modifier.fillMaxSize(), color = TrixLanBg) {
        Column(Modifier.fillMaxSize().padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹ رجوع", color = TrixLanGold, modifier = Modifier.clickable(onClick = onBack))
                Spacer(Modifier.width(12.dp))
                Column { Text("تريكس أونلاين", color = Color.White, fontSize = 23.sp); Text("4 هواتف · 4 ممالك · 20 عقدًا", color = Color.LightGray, fontSize = 10.sp) }
            }
            if (!connected || isHost) {
                RoomInviteControls(
                    gameKey = "Trix",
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
                    onJoinInternet = { code, url -> status = "جاري الانضمام إلى غرفة الإنترنت..."; network?.joinInternetRoom(code, "Trix", url) }
                    )
            }
            if (!connected) {
                Column(Modifier.fillMaxWidth().background(Color(0xFF1B2130), RoundedCornerShape(15.dp)).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    OutlinedTextField(value = roomName, onValueChange = { roomName = it.take(32) }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("اسم الغرفة") })
                    if (roomMode != "JOIN") {
Button(onClick = { withWifiPermission { status = "جاري تشغيل الغرفة..."; network?.startHosting(roomName.ifBlank { "Yalla Trix" }) } }, modifier = Modifier.fillMaxWidth()) { Text("استضافة مباراة") }
}
                    Divider(color = Color.White.copy(alpha = .15f))
                    if (roomMode != "CREATE") {
Button(onClick = { withWifiPermission { rooms = emptyList(); status = "جاري البحث عن الغرف..."; network?.startDiscovery() } },
                        modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF253A4A))) { Text("البحث عن مباراة") }
}
                    if (roomMode != "CREATE") {
rooms.forEach { room ->
                        Row(Modifier.fillMaxWidth().background(Color(0xFF173F35), RoundedCornerShape(10.dp)).padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text(room.first, color = TrixLanIvory); Text(room.second, color = Color.LightGray, fontSize = 10.sp) }
                            TextButton(onClick = { network?.stopDiscovery(); network?.joinRoom(room.second, room.third); status = "جاري الاتصال..." }) { Text("انضمام") }
                        }
                    }
}

                }
            } else if (displayState == null) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) { CircularProgressIndicator(color = TrixLanGold); Text(status, color = Color.White) }
                }
            } else {
                Text("المملكة ${displayState.kingdomNumber}/4 · المالك: اللاعب ${displayState.kingdomOwner + 1}", color = TrixLanGold, fontSize = 12.sp)
                Text("العقد: ${trixLanContractName(displayState.contract)} · ${displayState.message}", color = Color.White, fontSize = 12.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    displayState.scores.forEachIndexed { i, score -> Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("P${i + 1}", color = Color.LightGray, fontSize = 10.sp); Text(score.toString(), color = Color.White, fontSize = 16.sp) } }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    displayState.hands.forEachIndexed { i, hand ->
                        Column(Modifier.weight(1f).background(if (i == ownSeat) Color(0xFF24493C) else Color(0xFF1B2130), RoundedCornerShape(8.dp)).padding(7.dp)) {
                            Text(if (i == ownSeat) "أنت" else "P${i + 1}", color = TrixLanIvory, fontSize = 10.sp)
                            Text("${hand.size} ورقة", color = TrixLanGold, fontSize = 10.sp)
                        }
                    }
                }
                when (displayState.phase) {
                    TrixPhase.DECLARATIONS -> {
                        Text("إعلانات المضاعفة · الدور للاعب ${displayState.currentPlayer + 1}", color = if (isMyTurn) TrixLanGold else Color.LightGray)
                        if (isMyTurn) {
                            val eligible = ownHand.filter { card ->
                                card.id !in displayState.doubledCards && when (displayState.contract) {
                                    TrixContract.KING_OF_HEARTS -> card.suit == TrixSuit.HEARTS && card.rank == 13
                                    TrixContract.QUEENS -> card.rank == 12
                                    else -> false
                                }
                            }
                            eligible.forEach { card ->
                                OutlinedButton(onClick = { sendAction(JSONObject().put("action", "double").put("cardId", card.id)) }, modifier = Modifier.fillMaxWidth()) {
                                    Text("ضاعف ${trixLanCardName(card)}")
                                }
                            }
                            Button(onClick = { sendAction(JSONObject().put("action", "finish_declarations")) }, modifier = Modifier.fillMaxWidth()) { Text("انتهيت — التالي") }
                        }
                        Text("المضاعفات المسجلة: ${displayState.doubledCards.size}/${displayState.declarationsDone.size} إعلانات مكتملة", color = TrixLanGold, fontSize = 11.sp)
                    }
                    TrixPhase.PLAYING -> {
                        Box(Modifier.fillMaxWidth().weight(1f).background(Color(0xFF173F35), RoundedCornerShape(16.dp)).padding(10.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text(if (displayState.contract == TrixContract.TRIX) "تسلسل تريكس" else "الأكلة الحالية", color = Color.White)
                                if (displayState.contract == TrixContract.TRIX) {
                                    TrixSuit.values().forEach { suit ->
                                        Text("${suit.name}: ${displayState.tableCards.filter { it.suit == suit }.map { it.rank }.sorted().joinToString(" · ") { r -> when(r){11->"J";12->"Q";13->"K";14->"A";else->r.toString()} }}", color = Color.White, fontSize = 11.sp)
                                    }
                                    Text("ترتيب الخروج: ${displayState.finishOrder.joinToString(" · ") { (it + 1).toString() }}", color = TrixLanGold)
                                } else displayState.trick.forEach { Text("P${it.player + 1}: ${trixLanCardName(it.card)}", color = Color.White) }
                                Text("اللمّات: ${displayState.tricksWon.joinToString(" · ")}", color = TrixLanGold)
                            }
                        }
                        if (isMyTurn) {
                            Text("أوراقك", color = Color.White)
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                legalCards.forEach { card ->
                                    val red = card.suit == TrixSuit.HEARTS || card.suit == TrixSuit.DIAMONDS
                                    Button(onClick = { sendAction(JSONObject().put("action", "play").put("cardId", card.id)) },
                                        colors = ButtonDefaults.buttonColors(containerColor = TrixLanIvory, contentColor = if (red) Color(0xFFB52D3A) else Color(0xFF20232B)),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)) { Text(trixLanCardName(card)) }
                                }
                            }
                            if (displayState.contract == TrixContract.TRIX && legalCards.isEmpty()) {
                                OutlinedButton(onClick = { sendAction(JSONObject().put("action", "pass")) }, modifier = Modifier.fillMaxWidth()) { Text("تمرير") }
                            }
                        }
                    }
                    TrixPhase.ROUND_OVER -> {
                        Text("انتهى العقد · اختر العقد التالي", color = TrixLanGold)
                        if (isHost) {
                            val choices = TrixEngine.availableContracts(displayState).ifEmpty { TrixContract.values().toList() }
                            val chosenContract = choices.firstOrNull { it.name == nextContractName } ?: choices.first()
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                choices.forEach { contract ->
                                    FilterChip(selected = chosenContract == contract, onClick = { nextContractName = contract.name },
                                        label = { Text(trixLanContractName(contract)) })
                                }
                            }
                            Button(onClick = {
                                hostState = TrixEngine.nextRound(displayState, chosenContract)
                                publish()
                            }, modifier = Modifier.fillMaxWidth()) { Text(if (displayState.kingdomNumber == 4 && displayState.playedContracts.size == 5) "إنهاء اللعبة" else "ابدأ العقد التالي") }
                        }
                    }
                    TrixPhase.GAME_OVER -> {
                        Text("اكتملت الممالك الأربع!", color = TrixLanGold, fontSize = 20.sp)
                        if (isHost) Button(onClick = { hostState = TrixEngine.newGame(); publish() }, modifier = Modifier.fillMaxWidth()) { Text("لعبة جديدة") }
                    }
                }
            }
            Text(status, color = Color.LightGray, fontSize = 10.sp)
        }
    }
}
