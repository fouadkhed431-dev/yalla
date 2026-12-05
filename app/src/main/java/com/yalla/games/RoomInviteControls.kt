package com.yalla.games

import android.app.Activity
import android.content.Intent
import android.provider.Settings
import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.integration.android.IntentIntegrator

internal data class YallaRoomInvite(val game: String, val host: String, val port: Int) {
    fun encode() = "YALLA_ROOM|1|$game|$host|$port"
    fun encodeLink(): String = Uri.Builder().scheme("yalla").authority("join")
        .appendQueryParameter("game", game).appendQueryParameter("host", host)
        .appendQueryParameter("port", port.toString()).build().toString()

    companion object {
        fun decode(raw: String): YallaRoomInvite? {
            val value = raw.trim()
            if (value.startsWith("yalla://", ignoreCase = true)) {
                val uri = runCatching { Uri.parse(value) }.getOrNull() ?: return null
                if (uri.scheme != "yalla" || uri.host != "join") return null
                val port = uri.getQueryParameter("port")?.toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
                val host = uri.getQueryParameter("host")?.takeIf { it.isNotBlank() && it.length <= 64 } ?: return null
                val game = uri.getQueryParameter("game")?.takeIf { it.isNotBlank() && it.length <= 24 } ?: return null
                return YallaRoomInvite(game, host, port)
            }
            val p = value.split("|")
            if (p.size != 5 || p[0] != "YALLA_ROOM" || p[1] != "1") return null
            val port = p[4].toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
            val host = p[3].takeIf { it.isNotBlank() && it.length <= 64 } ?: return null
            val game = p[2].takeIf { it.isNotBlank() && it.length <= 24 } ?: return null
            return YallaRoomInvite(game, host, port)
        }
    }
}

internal object YallaPendingRoomInvite {
    var invite by mutableStateOf<YallaRoomInvite?>(null)
        private set
    fun accept(value: YallaRoomInvite?) { invite = value }
    fun consume() { invite = null }
}

private fun yallaQrBitmap(value: String): Bitmap? = try {
    val matrix = QRCodeWriter().encode(value, BarcodeFormat.QR_CODE, 640, 640)
    Bitmap.createBitmap(640, 640, Bitmap.Config.ARGB_8888).also { bitmap ->
        for (x in 0 until 640) for (y in 0 until 640) {
            bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
        }
    }
} catch (_: Exception) { null }

@Composable
fun RoomInviteControls(
    gameKey: String,
    isHost: Boolean,
    hostAddress: String,
    port: Int,
    onJoin: (String, Int) -> Unit,
    allowJoin: Boolean = true,
    canReconnect: Boolean = false,
    onReconnect: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val pendingInvite = YallaPendingRoomInvite.invite
    LaunchedEffect(gameKey, pendingInvite) {
        if (pendingInvite != null && pendingInvite.game.equals(gameKey, ignoreCase = true)) {
            onJoin(pendingInvite.host, pendingInvite.port)
            YallaPendingRoomInvite.consume()
        }
    }
    var showQr by remember { mutableStateOf(false) }
    var pastedInvite by remember { mutableStateOf("") }
    var manualHost by remember { mutableStateOf("") }
    var manualPort by remember { mutableStateOf("") }
    var scanMessage by remember { mutableStateOf("") }
    var showManual by remember { mutableStateOf(false) }
    var networkHelp by remember { mutableStateOf(false) }
    val invite = remember(gameKey, hostAddress, port) {
        if (hostAddress.isNotBlank() && port in 1..65535) YallaRoomInvite(gameKey, hostAddress, port) else null
    }
    val scanner = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val parsed = IntentIntegrator.parseActivityResult(IntentIntegrator.REQUEST_CODE, result.resultCode, result.data)
        val decoded = parsed?.contents?.let(YallaRoomInvite::decode)
        when {
            decoded == null -> scanMessage = "لم يتم العثور على رمز غرفة صالح."
            decoded.game != gameKey -> scanMessage = "هذا الرمز خاص بلعبة ${decoded.game}، افتح اللعبة المطابقة أولاً."
            else -> { scanMessage = "جاري الاتصال بالغرفة..."; onJoin(decoded.host, decoded.port) }
        }
    }

    fun openHotspotSettings() {
        val candidates = listOf("android.settings.TETHER_SETTINGS", Settings.ACTION_WIRELESS_SETTINGS, Settings.ACTION_SETTINGS)
        for (action in candidates) {
            try { context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return }
            catch (_: Exception) { }
        }
        networkHelp = true
    }
    fun copyInvite() {
        val value = invite?.encodeLink() ?: return
        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Yalla room invite", value))
        scanMessage = "تم نسخ بيانات الدعوة."
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(onClick = { openHotspotSettings() }, modifier = Modifier.fillMaxWidth()) {
            Text("إعداد نقطة اتصال الهاتف (بدون إنترنت)")
        }
        Text("للاتصال دون باقة: فعّل نقطة الاتصال من إعدادات الهاتف، واجعل بقية اللاعبين يتصلون بها. لا يلزم وجود إنترنت.", fontSize = 11.sp)
        if (networkHelp) Text("افتح إعدادات الهاتف ثم الشبكة والإنترنت ثم نقطة الاتصال المحمولة.", fontSize = 11.sp)
    }

    if (isHost) {
        OutlinedButton(onClick = { if (invite != null) showQr = true }, enabled = invite != null,
            modifier = Modifier.fillMaxWidth()) { Text("مشاركة الغرفة برمز QR") }
        if (invite == null) Text(
            "لم نتمكن من تحديد عنوان الشبكة المحلية. تأكد من اتصال الهاتف بشبكة Wi-Fi أو نقطة اتصال.",
            fontSize = 11.sp
        )
        if (showQr && invite != null) {
            val payload = invite.encodeLink()
            val bitmap = yallaQrBitmap(payload)
            AlertDialog(
                onDismissRequest = { showQr = false },
                title = { Text("ادعُ أصدقاءك إلى الغرفة") },
                text = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (bitmap != null) Image(bitmap.asImageBitmap(), null, Modifier.size(230.dp))
                        Text("أولاً: اتصلوا بشبكة Wi-Fi أو نقطة اتصال هاتف المضيف. ثانياً: افتحوا اللعبة نفسها وامسحوا هذا الرمز.", fontSize = 12.sp)
                        Text("$hostAddress : $port", fontSize = 13.sp)
                        Text("لا يحتاج الاتصال المحلي إلى إنترنت أو رصيد بيانات.", fontSize = 11.sp)
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "انضم إلى غرفة Yalla للعبة $gameKey\n$payload\nالعنوان: $hostAddress\nالمنفذ: $port")
                        }
                        context.startActivity(Intent.createChooser(send, "مشاركة دعوة Yalla"))
                    }) { Text("مشاركة الدعوة") }
                },
                dismissButton = { Row { TextButton(onClick = { copyInvite() }) { Text("نسخ بيانات الغرفة") }; TextButton(onClick = { showQr = false }) { Text("إغلاق") } } }
            )
        }
    } else if (allowJoin) {
        OutlinedButton(onClick = {
            val activity = context as? Activity
            if (activity == null) scanMessage = "تعذر فتح الكاميرا من هذه الشاشة."
            else {
                val intent = IntentIntegrator(activity)
                    .setDesiredBarcodeFormats(IntentIntegrator.QR_CODE)
                    .setPrompt("امسح رمز غرفة Yalla")
                    .setBeepEnabled(false)
                    .setBarcodeImageEnabled(false)
                    .createScanIntent()
                scanner.launch(intent)
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("مسح QR للانضمام إلى غرفة") }
        OutlinedTextField(
            value = pastedInvite,
            onValueChange = { pastedInvite = it.take(256) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("الصق رمز الدعوة الذي أرسله المضيف") },
            placeholder = { Text("yalla://join?game=Dominoes&host=192.168.x.x&port=12345") },
            singleLine = true
        )
        Button(
            onClick = {
                val decoded = YallaRoomInvite.decode(pastedInvite)
                when {
                    decoded == null -> scanMessage = "صيغة الدعوة غير صحيحة. اطلب من المضيف نسخ بيانات الغرفة مرة أخرى."
                    decoded.game != gameKey -> scanMessage = "الدعوة تخص لعبة ${decoded.game}. افتح اللعبة المطابقة أولاً."
                    else -> { scanMessage = "جاري الاتصال بالغرفة..."; onJoin(decoded.host, decoded.port) }
                }
            },
            enabled = pastedInvite.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) { Text("الاتصال باستخدام رمز الدعوة") }
        TextButton(onClick = { showManual = !showManual }) { Text("أو أدخل عنوان الغرفة يدويًا") }
        if (showManual) {
            OutlinedTextField(value = manualHost, onValueChange = { manualHost = it.take(64) },
                modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("عنوان IP للمضيف") })
            OutlinedTextField(value = manualPort, onValueChange = { manualPort = it.filter(Char::isDigit).take(5) },
                modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Port") })
            Button(onClick = {
                val p = manualPort.toIntOrNull()
                if (p != null && p in 1..65535 && manualHost.isNotBlank()) onJoin(manualHost.trim(), p)
            }, enabled = manualHost.isNotBlank() && ((manualPort.toIntOrNull() ?: 0) in 1..65535),
                modifier = Modifier.fillMaxWidth()) { Text("اتصال") }
        }
        if (canReconnect && onReconnect != null) {
            OutlinedButton(onClick = onReconnect, modifier = Modifier.fillMaxWidth()) {
                Text("إعادة محاولة الاتصال بالغرفة")
            }
            Text("قد يعاملك المضيف كلاعب جديد إذا لم تكن الجلسة السابقة محفوظة.", fontSize = 10.sp)
        }
        if (scanMessage.isNotBlank()) Text(scanMessage, fontSize = 11.sp)
    }
}
