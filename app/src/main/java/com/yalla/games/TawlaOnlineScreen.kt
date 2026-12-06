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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yalla.games.network.LocalRoomNetwork
import com.yalla.games.tawla.*
import org.json.JSONArray
import org.json.JSONObject

private val TawlaLanBg = Color(0xFF10131C)
private val TawlaLanGold = Color(0xFFFFD36E)

private fun tawlaStateJson(state: TawlaState): String {
    val points = JSONArray().apply { state.points.forEach { put(it) } }
    val dice = JSONArray().apply { state.dice.forEach { put(it) } }
    return JSONObject().put("points", points).put("whiteBar", state.whiteBar)
        .put("blackBar", state.blackBar).put("whiteOff", state.whiteOff)
        .put("blackOff", state.blackOff).put("turn", state.turn.name)
        .put("dice", dice).put("winner", state.winner?.name ?: JSONObject.NULL)
        .put("message", state.message).toString()
}

private fun tawlaStateFromJson(json: JSONObject): TawlaState {
    val p = json.getJSONArray("points")
    val d = json.getJSONArray("dice")
    val winner = if (json.isNull("winner")) null else TawlaSide.valueOf(json.getString("winner"))
    return TawlaState(
        points = List(p.length()) { p.getInt(it) },
        whiteBar = json.optInt("whiteBar"), blackBar = json.optInt("blackBar"),
        whiteOff = json.optInt("whiteOff"), blackOff = json.optInt("blackOff"),
        turn = TawlaSide.valueOf(json.getString("turn")),
        dice = List(d.length()) { d.getInt(it) }, winner = winner,
        message = json.optString("message")
    )
}

@Composable
fun TawlaOnlineScreen(onBack: () -> Unit, roomMode: String = "BOTH") {
    val context = LocalContext.current
    val savedMatches = remember(context) { context.getSharedPreferences("yalla_saved_matches", 0) }
    val handler = remember { Handler(Looper.getMainLooper()) }
    var network by remember { mutableStateOf<LocalRoomNetwork?>(null) }
    var internetRoomCode by remember { mutableStateOf<String?>(null) }
    var roomName by remember { mutableStateOf("Yalla Tawla") }
    var rooms by remember { mutableStateOf<List<Triple<String, String, Int>>>(emptyList()) }
    var status by remember {
        mutableStateOf(if (savedMatches.getString("tawla_state", null) != null)
            "تم العثور على مباراة محفوظة. أنشئ غرفة جديدة لاستكمالها."
        else "استضف غرفة أو انضم لغرفة صديقك على نفس Wi-Fi أو Hotspot.")
    }
    var connected by remember { mutableStateOf(false) }
    var isHost by remember { mutableStateOf(false) }
    var seat by remember { mutableIntStateOf(-1) }
    var hostClientId by remember { mutableStateOf<String?>(null) }
    var remotePlayerStableId by remember { mutableStateOf(savedMatches.getString("tawla_remote_player", null)) }
    var hostState by remember {
        mutableStateOf(runCatching {
            savedMatches.getString("tawla_state", null)?.let { tawlaStateFromJson(JSONObject(it)) }
        }.getOrNull())
    }
    var remoteState by remember { mutableStateOf<TawlaState?>(null) }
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
        hostState?.let {
            val snapshot = tawlaStateJson(it)
            savedMatches.edit().putString("tawla_state", snapshot)
                .putString("tawla_remote_player", remotePlayerStableId).apply()
            network?.broadcast("tawla_state", snapshot)
        }
    }
    fun applyAction(player: Int, action: JSONObject) {
        val state = hostState ?: return
        val expected = if (state.turn == TawlaSide.WHITE) 0 else 1
        if (player != expected || state.winner != null) return
        try {
            val next = when (action.getString("action")) {
                "roll" -> TawlaEngine.rollRandom(state)
                "play" -> {
                    val from = if (action.isNull("from")) null else action.getInt("from")
                    val to = if (action.isNull("to")) null else action.getInt("to")
                    val die = action.getInt("die")
                    val move = TawlaMove(from, to, die)
                    TawlaEngine.play(state, move)
                }
                else -> return
            }
            hostState = next
            publish()
            status = next.message
        } catch (e: Exception) {
            val message = e.message ?: "الحركة غير مسموحة"
            status = message
            if (player == 1) network?.sendToClient(network?.connectedClientIds()?.firstOrNull() ?: return, "tawla_error", message)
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
                    status = if (host) "الغرفة جاهزة. انتظر اللاعب الثاني." else "اتصلت بالمضيف، جاري استلام اللوحة..."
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
                                seat = 1
                                if (hostState == null) hostState = TawlaEngine.newGame()
                                network?.sendToClient(senderId, "tawla_seat", "1")
                                publish()
                                status = "انضم اللاعب الثاني أو عاد إلى المباراة المحفوظة."
                            } else network?.sendToClient(senderId, "room_full", "الغرفة مرتبطة باللاعب السابق؛ استخدم نفس الجهاز للعودة.")
                        }
                        "tawla_action" -> if (isHost) applyAction(1, JSONObject(payload))
                        "tawla_seat" -> { seat = payload.toIntOrNull() ?: -1; status = "أنت اللاعب الأسود." }
                        "tawla_state" -> {
                            remoteState = tawlaStateFromJson(JSONObject(payload))
                            status = remoteState?.message ?: "المباراة جارية"
                        }
                        "tawla_error" -> status = payload
                        "tawla_wait" -> { remoteState = null; status = payload }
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
                    if (isHost && hostClientId == clientId) {
                        hostClientId = null
                        status = "انقطع اتصال اللاعب الآخر. حالة المباراة محفوظة ويمكنه العودة بنفس الجهاز."
                    }
                }
            }
            override fun onDisconnected(reason: String) {
                handler.post {
                    if (!isHost) {
                        connected = false
                        seat = -1
                        remoteState = null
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

    val state = if (isHost) hostState else remoteState
    val ownSide = if (isHost) TawlaSide.WHITE else TawlaSide.BLACK
    val isMyTurn = state != null && state.turn == ownSide && state.winner == null
    val moves = remember(state) { state?.let { TawlaEngine.legalMoves(it) }.orEmpty() }
    fun sendAction(action: JSONObject) {
        if (isHost) applyAction(0, action) else network?.send("tawla_action", action.toString())
    }

    Surface(Modifier.fillMaxSize(), color = TawlaLanBg) {
        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹ رجوع", color = TawlaLanGold, modifier = Modifier.clickable(onClick = onBack))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("طاولة أونلاين", color = Color.White, fontSize = 23.sp)
                    Text("هاتفان · Wi-Fi / Hotspot", color = Color.LightGray, fontSize = 11.sp)
                }
            }
            if (!connected || isHost) {
                RoomInviteControls(
                    gameKey = "Tawla",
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
                    onJoinInternet = { code, url -> status = "جاري الانضمام إلى غرفة الإنترنت..."; network?.joinInternetRoom(code, "Tawla", url) }
                    )
            }
            if (!connected) {
                Column(Modifier.fillMaxWidth().background(Color(0xFF1B2130), RoundedCornerShape(15.dp)).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    OutlinedTextField(value = roomName, onValueChange = { roomName = it.take(32) },
                        modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("اسم الغرفة") })
                    if (roomMode != "JOIN") {
Button(onClick = { withWifiPermission {
                        status = "جاري تشغيل الغرفة..."
                        network?.startHosting(roomName.ifBlank { "Yalla Tawla" })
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
                                Text(room.first, color = Color.White)
                                Text(room.second, color = Color.LightGray, fontSize = 10.sp)
                            }
                            TextButton(onClick = {
                                network?.stopDiscovery()
                                network?.joinRoom(room.second, room.third)
                                status = "جاري الاتصال..."
                            }) { Text("انضمام") }
                        }
                    }
}

                }
            } else if (state == null) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = TawlaLanGold)
                        Text(status, color = Color.White)
                    }
                }
            } else {
                Text(status, color = TawlaLanGold, fontSize = 12.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("أنت: ${if (ownSide == TawlaSide.WHITE) "الأبيض" else "الأسود"}", color = Color.White)
                    Text("الدور: ${if (state.turn == TawlaSide.WHITE) "الأبيض" else "الأسود"}", color = if (isMyTurn) TawlaLanGold else Color.LightGray)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("النرد: ${state.dice.ifEmpty { listOf(0) }.joinToString(" · ").replace("0", "—")}", color = TawlaLanGold)
                    Text("خارج: أبيض ${state.whiteOff} · أسود ${state.blackOff}", color = Color.White, fontSize = 11.sp)
                }
                Column(Modifier.fillMaxWidth().weight(1f).background(Color(0xFF173F35), RoundedCornerShape(16.dp)).padding(7.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (row in 0..3) {
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (col in 0..5) {
                                val index = when (row) { 0 -> 23-col; 1 -> 17-col; 2 -> col; else -> 6+col }
                                val count = state.points[index]
                                Box(Modifier.weight(1f).fillMaxHeight().background(if ((row+col)%2==0) Color(0xFFB88C61) else Color(0xFF6D4937), RoundedCornerShape(6.dp)),
                                    contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text((index+1).toString(), color = Color.White, fontSize = 9.sp)
                                        Text(if (count == 0) "·" else "${if (count > 0) "⚪" else "⚫"} ${kotlin.math.abs(count)}",
                                            color = if (count > 0) Color.White else Color(0xFF10131C), fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Text("الحاجز: أبيض ${state.whiteBar}", color = Color.White, fontSize = 11.sp)
                    Text("أسود ${state.blackBar}", color = Color.White, fontSize = 11.sp)
                }
                if (state.dice.isEmpty() && state.winner == null) {
                    Button(onClick = { sendAction(JSONObject().put("action", "roll")) },
                        enabled = isMyTurn, modifier = Modifier.fillMaxWidth()) { Text("ارمِ النرد") }
                }
                if (moves.isNotEmpty() && isMyTurn) {
                    Text("الحركات المتاحة", color = Color.White)
                    Column(Modifier.fillMaxWidth().heightIn(max = 145.dp)) {
                        moves.forEach { move ->
                            TextButton(onClick = {
                                val action = JSONObject().put("action", "play")
                                    .put("from", move.from ?: JSONObject.NULL)
                                    .put("to", move.to ?: JSONObject.NULL)
                                    .put("die", move.die)
                                sendAction(action)
                            }, modifier = Modifier.fillMaxWidth()) {
                                Text("${move.from?.plus(1)?.toString() ?: "من الحاجز"} → ${move.to?.plus(1)?.toString() ?: "إخراج"} (النرد ${move.die})", color = Color.White)
                            }
                        }
                    }
                }
                if (state.winner != null && isHost) {
                    Button(onClick = {
                        hostState = TawlaEngine.newGame()
                        publish()
                    }, modifier = Modifier.fillMaxWidth()) { Text("مباراة جديدة") }
                }
            }
            Text(status, color = Color.LightGray, fontSize = 10.sp)
        }
    }
}
