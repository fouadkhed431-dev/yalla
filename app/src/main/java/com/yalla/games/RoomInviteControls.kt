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
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.integration.android.IntentIntegrator

internal data class YallaRoomInvite(val game:String,val host:String="",val port:Int=-1,val mode:String="local",val code:String="") {
 fun encodeLink():String {
  val u=Uri.Builder().scheme("yalla").authority("join").appendQueryParameter("game",game).appendQueryParameter("mode",mode)
  if(mode=="internet")u.appendQueryParameter("code",code) else u.appendQueryParameter("host",host).appendQueryParameter("port",port.toString())
  return u.build().toString()
 }
 companion object {
  fun decode(raw:String):YallaRoomInvite? {
   val v=raw.trim()
   if(v.startsWith("yalla://",true)){
    val u=runCatching{Uri.parse(v)}.getOrNull()?:return null
    if(u.scheme!="yalla"||u.host!="join")return null
    val g=u.getQueryParameter("game")?.takeIf{it.isNotBlank()&&it.length<=24}?:return null
    if(u.getQueryParameter("mode")=="internet"){
     val c=u.getQueryParameter("code")?.uppercase()?.takeIf{it.matches(Regex("[A-Z0-9]{6}"))}?:return null
     return YallaRoomInvite(game=g,mode="internet",code=c)
    }
    val h=u.getQueryParameter("host")?.takeIf{it.isNotBlank()&&it.length<=255}?:return null
    val p=u.getQueryParameter("port")?.toIntOrNull()?.takeIf{it in 1..65535}?:return null
    return YallaRoomInvite(game=g,host=h,port=p)
   }
   val p=v.split("|")
   if(p.size==5&&p[0]=="YALLA_ROOM"&&p[1]=="1"){
    val g=p[2].takeIf{it.isNotBlank()&&it.length<=24}?:return null
    val h=p[3].takeIf{it.isNotBlank()&&it.length<=255}?:return null
    val port=p[4].toIntOrNull()?.takeIf{it in 1..65535}?:return null
    return YallaRoomInvite(game=g,host=h,port=port)
   }
   return null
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
    allowCreate: Boolean = true,
    canReconnect: Boolean = false,
    onReconnect: (() -> Unit)? = null,
    maxPlayers: Int = 4,
    internetRoomCode: String? = null,
    onCreateInternet: (String, Int, String) -> Unit = { _, _, _ -> },
    onJoinInternet: (String, String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val pendingInvite = YallaPendingRoomInvite.invite
    var showQr by remember { mutableStateOf(false) }
    var showInternetQr by remember { mutableStateOf(false) }
    var internetCodeInput by remember { mutableStateOf("") }
    var relayUrl by remember { mutableStateOf(context.getSharedPreferences("yalla_relay_config",0).getString("base_url","https://yalla-room-relay.fouadkhed431.workers.dev").orEmpty()) }
    var pastedInvite by remember { mutableStateOf("") }
    var manualHost by remember { mutableStateOf("") }
    var manualPort by remember { mutableStateOf("") }
    var scanMessage by remember { mutableStateOf("") }
    var showManual by remember { mutableStateOf(false) }
    var networkHelp by remember { mutableStateOf(false) }
    fun canonicalGameKey(value: String) = value.trim().removeSuffix(" Online").trim().lowercase()
    LaunchedEffect(gameKey, pendingInvite, relayUrl) {
        if (pendingInvite != null && canonicalGameKey(pendingInvite.game) == canonicalGameKey(gameKey)) {
            // Allow the game screen to initialize its network manager before starting the invite.
            delay(450)
            if (pendingInvite.mode == "internet") {
                internetCodeInput = pendingInvite.code
                if (relayUrl.startsWith("https://") || relayUrl.startsWith("http://")) {
                    onJoinInternet(pendingInvite.code, relayUrl.trim())
                    YallaPendingRoomInvite.consume()
                } else scanMessage = "أدخل عنوان خادم Yalla في الحقل أعلاه ثم اضغط انضمام."
            } else {
                onJoin(pendingInvite.host, pendingInvite.port)
                YallaPendingRoomInvite.consume()
            }
        }
    }
    val invite = remember(gameKey, hostAddress, port) {
        if (hostAddress.isNotBlank() && port in 1..65535) YallaRoomInvite(gameKey, hostAddress, port) else null
    }
    val scanner = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val parsed = IntentIntegrator.parseActivityResult(IntentIntegrator.REQUEST_CODE, result.resultCode, result.data)
        val decoded = parsed?.contents?.let(YallaRoomInvite::decode)
        when {
            decoded == null -> scanMessage = "لم يتم العثور على رمز غرفة صالح."
            canonicalGameKey(decoded.game) != canonicalGameKey(gameKey) -> scanMessage = "هذا الرمز خاص بلعبة ${decoded.game}، افتح اللعبة المطابقة أولاً."
            decoded.mode == "internet" -> {
                internetCodeInput = decoded.code
                if (relayUrl.startsWith("https://") || relayUrl.startsWith("http://")) {
                    scanMessage = "جاري الاتصال بغرفة الإنترنت..."
                    onJoinInternet(decoded.code, relayUrl.trim())
                } else scanMessage = "هذه دعوة إنترنت؛ أدخل عنوان خادم Yalla أولاً."
            }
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

    // Guest join mode is intentionally limited to the two agreed actions:
    // scan a QR invitation or paste the invitation link. Server details,
    // manual IP/port, game catalogs and host controls stay hidden.
    if (!isHost && !allowCreate && allowJoin) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
            }, modifier = Modifier.fillMaxWidth()) { Text("مسح QR للانضمام إلى الغرفة") }
            OutlinedTextField(
                value = pastedInvite,
                onValueChange = { pastedInvite = it.take(256) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("الصق رابط الدعوة هنا") },
                placeholder = { Text("yalla://join?...") }
            )
            Button(
                onClick = {
                    val decoded = YallaRoomInvite.decode(pastedInvite)
                    when {
                        decoded == null -> scanMessage = "رابط الدعوة غير صالح. اطلب من المضيف إرساله مرة أخرى."
                        canonicalGameKey(decoded.game) != canonicalGameKey(gameKey) ->
                            scanMessage = "هذه الدعوة تخص لعبة ${decoded.game}."
                        decoded.mode == "internet" -> {
                            scanMessage = "جاري الاتصال بالغرفة..."
                            onJoinInternet(decoded.code, relayUrl.trim())
                        }
                        else -> {
                            scanMessage = "جاري الاتصال بالغرفة..."
                            onJoin(decoded.host, decoded.port)
                        }
                    }
                },
                enabled = pastedInvite.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) { Text("انضمام") }
            if (scanMessage.isNotBlank()) Text(scanMessage, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text("غرف الإنترنت — العب مع أصدقائك من أي مكان", color = MaterialTheme.colorScheme.primary, fontSize = 14.sp)
        OutlinedTextField(value = relayUrl, onValueChange = {
            relayUrl = it.take(240)
            context.getSharedPreferences("yalla_relay_config",0).edit().putString("base_url",relayUrl.trim()).apply()
        }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("عنوان خادم Yalla") },
            placeholder = { Text("https://your-worker.workers.dev") })
        if (internetRoomCode != null && isHost) {
            Text("رمز الغرفة: $internetRoomCode", color = MaterialTheme.colorScheme.primary, fontSize = 20.sp)
            OutlinedButton(onClick = { showInternetQr = true }, modifier = Modifier.fillMaxWidth()) { Text("مشاركة رابط / QR") }
            if (showInternetQr) {
                val link = YallaRoomInvite(gameKey, mode = "internet", code = internetRoomCode).encodeLink()
                val bitmap = yallaQrBitmap(link)
                AlertDialog(onDismissRequest = { showInternetQr = false }, title = { Text("دعوة أصدقاء من أي مكان") },
                    text = { Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if(bitmap!=null) Image(bitmap.asImageBitmap(),null,Modifier.size(220.dp))
                        Text("رمز الغرفة: $internetRoomCode")
                    } },
                    confirmButton = { TextButton(onClick = {
                        val send=Intent(Intent.ACTION_SEND).apply { type="text/plain"; putExtra(Intent.EXTRA_TEXT,"انضم إلى Yalla $gameKey\n$link") }
                        context.startActivity(Intent.createChooser(send,"مشاركة دعوة Yalla"))
                    }) { Text("مشاركة") } },
                    dismissButton = { TextButton(onClick={showInternetQr=false}) { Text("إغلاق") } })
            }
        } else if (!isHost) {
            if (allowCreate) Button(onClick = {
                if(relayUrl.startsWith("https://")||relayUrl.startsWith("http://")) onCreateInternet(gameKey,maxPlayers,relayUrl.trim())
                else scanMessage="أدخل عنوان خادم Yalla الصحيح أولاً."
            }, enabled=relayUrl.startsWith("https://")||relayUrl.startsWith("http://"), modifier=Modifier.fillMaxWidth()) { Text("إنشاء غرفة عبر الإنترنت") }
            if (allowJoin) {
                OutlinedTextField(value=internetCodeInput,onValueChange={internetCodeInput=it.uppercase().filter(Char::isLetterOrDigit).take(6)},
                    modifier=Modifier.fillMaxWidth(),singleLine=true,label={Text("رمز غرفة الإنترنت")})
                Button(onClick={ onJoinInternet(internetCodeInput,relayUrl.trim()) },enabled=internetCodeInput.length==6&&(relayUrl.startsWith("https://")||relayUrl.startsWith("http://")),modifier=Modifier.fillMaxWidth()) { Text("انضمام إلى غرفة الإنترنت") }
            }
        }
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
                    canonicalGameKey(decoded.game) != canonicalGameKey(gameKey) -> scanMessage = "الدعوة تخص لعبة ${decoded.game}. افتح اللعبة المطابقة أولاً."
                    decoded.mode == "internet" -> {
                        internetCodeInput = decoded.code
                        if (relayUrl.startsWith("https://") || relayUrl.startsWith("http://")) {
                            scanMessage = "جاري الاتصال بغرفة الإنترنت..."
                            onJoinInternet(decoded.code, relayUrl.trim())
                        } else scanMessage = "هذه دعوة إنترنت؛ أدخل عنوان خادم Yalla أولاً."
                    }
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
