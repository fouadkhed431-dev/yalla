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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yalla.games.network.LocalRoomNetwork
import org.json.JSONObject

private data class FoundRoom(val name: String, val host: String, val port: Int)

@Composable
fun LocalRoomsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var rooms by remember { mutableStateOf<List<FoundRoom>>(emptyList()) }
    var status by remember { mutableStateOf("اختار إنشاء غرفة أو البحث عن أصحابك على نفس شبكة Wi‑Fi أو نقطة الاتصال.") }
    var connected by remember { mutableStateOf(false) }
    var isHost by remember { mutableStateOf(false) }
    var players by remember { mutableIntStateOf(1) }
    var roomName by remember { mutableStateOf("Yalla Room") }
    var network by remember { mutableStateOf<LocalRoomNetwork?>(null) }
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

    DisposableEffect(context) {
        val manager = LocalRoomNetwork(context, object : LocalRoomNetwork.Listener {
            override fun onRoomFound(name: String, host: String, port: Int) {
                mainHandler.post {
                    rooms = (rooms.filterNot { it.name == name } + FoundRoom(name, host, port))
                }
            }
            override fun onRoomLost(name: String) {
                mainHandler.post { rooms = rooms.filterNot { it.name == name } }
            }
            override fun onConnected(host: Boolean) {
                mainHandler.post {
                    connected = true
                    isHost = host
                    status = if (host) "الغرفة جاهزة. ابعت اسمها لأصحابك." else "اتصلت بالغرفة بنجاح."
                }
            }
            override fun onPacket(senderId: String, type: String, payload: String) {
                mainHandler.post {
                    if (type == "join" && isHost) {
                        players = (players + 1).coerceAtMost(8)
                        network?.broadcast("room_state", JSONObject().put("players", players).put("room", roomName).toString())
                        status = "انضم لاعب جديد إلى الغرفة."
                    } else if (type == "room_state") {
                        val data = JSONObject(payload)
                        players = data.optInt("players", players)
                        status = "أنت متصل بغرفة ${data.optString("room", "Yalla")}."
                    } else if (type == "chat") {
                        status = payload
                    }
                }
            }
            override fun onDisconnected(reason: String) {
                mainHandler.post { connected = false; status = "انقطع الاتصال: $reason" }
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

    Surface(Modifier.fillMaxSize(), color = Color(0xFF10131C)) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text("‹ رجوع", color = Color(0xFF45D6D0), modifier = Modifier.clickable(onClick = onBack))
                Spacer(Modifier.height(12.dp))
                Text("غرف اللعب المحلية", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Black)
                Text("العبوا من موبايلات مختلفة على نفس شبكة Wi‑Fi أو Hotspot.", color = Color(0xFF9BA7BA), fontSize = 13.sp)
            }
            item {
                Column(Modifier.fillMaxWidth().background(Color(0xFF1B2130), RoundedCornerShape(18.dp)).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("إنشاء غرفة", color = Color.White, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = roomName, onValueChange = { roomName = it.take(32) },
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text("اسم الغرفة") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White)
                    )
                    Button(onClick = { withWifiPermission {
                        if (roomName.isNotBlank()) {
                            status = "جاري إنشاء الغرفة..."
                            network?.startHosting(roomName.trim())
                        }
                    } }, enabled = !connected, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF45D6D0), contentColor = Color(0xFF10131C))) {
                        Text("إنشاء واستضافة الغرفة")
                    }
                }
            }
            item {
                Column(Modifier.fillMaxWidth().background(Color(0xFF1B2130), RoundedCornerShape(18.dp)).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("الانضمام لغرفة", color = Color.White, fontWeight = FontWeight.Bold)
                    Button(onClick = { withWifiPermission {
                        rooms = emptyList()
                        status = "جاري البحث عن الغرف القريبة..."
                        network?.startDiscovery()
                    } }, enabled = !connected, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF252D40))) {
                        Text("ابحث عن الغرف")
                    }
                    if (rooms.isEmpty()) Text("لا توجد غرف ظاهرة حتى الآن.", color = Color(0xFF9BA7BA), fontSize = 12.sp)
                    rooms.forEach { room ->
                        Row(Modifier.fillMaxWidth().background(Color(0xFF252D40), RoundedCornerShape(12.dp)).padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(room.name, color = Color.White, fontWeight = FontWeight.Bold)
                                Text(room.host, color = Color(0xFF9BA7BA), fontSize = 11.sp)
                            }
                            TextButton(onClick = {
                                status = "جاري الاتصال بـ ${room.name}..."
                                network?.stopDiscovery()
                                network?.joinRoom(room.host, room.port)
                            }, enabled = !connected) { Text("انضمام") }
                        }
                    }
                }
            }
            item {
                Column(Modifier.fillMaxWidth().background(Color(0xFF173B2E), RoundedCornerShape(18.dp)).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(if (connected) "متصل" else "حالة الاتصال", color = Color(0xFF45D6D0), fontWeight = FontWeight.Bold)
                    Text(status, color = Color.White, fontSize = 13.sp)
                    if (connected) Text("عدد الأجهزة في الغرفة: $players", color = Color.White, fontSize = 12.sp)
                    Text("ملاحظة: هذه خطوة تأسيسية للغرف المحلية؛ لم يتم ربط الغرف بعد بحركات ألعاب الدومينو أو باقي الألعاب.", color = Color(0xFFFFD18A), fontSize = 11.sp)
                }
            }
        }
    }
}
