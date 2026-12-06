package com.yalla.games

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class OnlineGameEntry(
    val key: String,
    val title: String,
    val subtitle: String,
    val players: String,
    val icon: String,
    val detail: String,
    val category: String
)

private val onlineGames = listOf(
    OnlineGameEntry("Trix Online", "Trix", "تريكس", "4 لاعبين", "🃏", "عقود وممالك وأوراق خاصة لكل لاعب", "Cards"),
    OnlineGameEntry("41 Online", "41", "واحد وأربعين", "4 لاعبين", "♠️", "مزايدة وحكم متغير ولعب شراكة", "Cards"),
    OnlineGameEntry("400 Online", "400", "أربعمية", "4 لاعبين", "♥️", "مزايدة ولعب وحساب نقاط", "Cards"),
    OnlineGameEntry("Rummy Online", "Rummy", "رامي", "2–4 لاعبين", "♦️", "سحب ورمي ومجموعات وتسلسلات", "Cards"),
    OnlineGameEntry("Basra Online", "Basra", "بصرة", "2 أو 4 لاعبين", "🂡", "أوراق خاصة وحساب نقاط", "Cards"),
    OnlineGameEntry("UNO Online", "UNO", "أونو", "2–4 لاعبين", "🟨", "أوراق خاصة ومزامنة اللعب والسحب", "Cards"),
    OnlineGameEntry("Tarneeb Online", "Tarneeb", "طرنيب", "4 لاعبين", "♠️", "مزايدة وحكم وفرق", "Cards"),
    OnlineGameEntry("Estimation Online", "Estimation", "استيميشن", "4 لاعبين", "🎴", "مزايدات وجولات وحساب نقاط", "Cards"),
    OnlineGameEntry("Tawla Online", "Backgammon", "طاولة", "لاعبان", "🎲", "لوحة ونرد وحركات قانونية", "Board"),
    OnlineGameEntry("Dominoes Online", "Dominoes", "دومينو", "2–4 لاعبين", "🁣", "قطع خاصة لكل لاعب والتحقق من الحركات", "Board"),
    OnlineGameEntry("Dama Online", "Checkers (Dama)", "دامة", "لاعبان", "⚫", "لوحة مشتركة وحركات وأسر", "Board"),
    OnlineGameEntry("Chess Online", "Chess", "شطرنج", "لاعبان", "♟️", "مباراة شطرنج ونقلات قانونية", "Board"),
    OnlineGameEntry("Ludo Online", "Ludo", "لودو", "2–4 لاعبين", "🔴", "نرد وتحريك القطع", "Board")
)

@Composable
fun LocalRoomsScreen(mode: String = "CREATE", onBack: () -> Unit, onGame: (String) -> Unit, onTutorial: (String) -> Unit = {}) {
    val isCreate = mode == "CREATE"
    if (!isCreate) {
        JoinRoomOnlyScreen(onBack = onBack, onGame = onGame)
        return
    }
    var cardsExpanded by remember { mutableStateOf(true) }
    var boardExpanded by remember { mutableStateOf(true) }
    Surface(Modifier.fillMaxSize(), color = Color(0xFF090D18)) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text("‹ رجوع", color = Color(0xFFE0BD75), modifier = Modifier.clickable(onClick = onBack))
                Spacer(Modifier.height(12.dp))
                Text("Create a room", color = Color(0xFFE0BD75), fontSize = 27.sp, fontWeight = FontWeight.Black)
                Text("اختر اللعبة التي تريد إنشاء غرفتها، ثم شارك الدعوة مع أصدقائك.",
                    color = Color(0xFF9AA4B5), fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth().background(Color(0xFF151D2C), RoundedCornerShape(12.dp)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("MULTIPLAYER", color = Color(0xFFE0BD75), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Spacer(Modifier.weight(1f))
                    Text("Internet / Wi-Fi", color = Color(0xFF9AA4B5), fontSize = 11.sp)
                }
            }
            item { CategoryHeader("CARD GAMES", "ألعاب الورق", cardsExpanded) { cardsExpanded = !cardsExpanded } }
            if (cardsExpanded) items(onlineGames.filter { it.category == "Cards" }.size) { i ->
                val game = onlineGames.filter { it.category == "Cards" }[i]
                GameCard(game, onTutorial = { onTutorial(game.key) }) { onGame(game.key) }
            }
            item { CategoryHeader("BOARD GAMES", "ألعاب الطاولة", boardExpanded) { boardExpanded = !boardExpanded } }
            if (boardExpanded) items(onlineGames.filter { it.category == "Board" }.size) { i ->
                val game = onlineGames.filter { it.category == "Board" }[i]
                GameCard(game, onTutorial = { onTutorial(game.key) }) { onGame(game.key) }
            }
        }
    }
}

@Composable
private fun JoinRoomOnlyScreen(onBack: () -> Unit, onGame: (String) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var pastedLink by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    val scanner = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val parsed = com.google.zxing.integration.android.IntentIntegrator.parseActivityResult(
            com.google.zxing.integration.android.IntentIntegrator.REQUEST_CODE, result.resultCode, result.data)
        val invite = parsed?.contents?.let(YallaRoomInvite::decode)
        if (invite == null) message = "لم يتم العثور على QR صالح لدعوة Yalla."
        else {
            YallaPendingRoomInvite.accept(invite)
            message = "تمت قراءة الدعوة. جارٍ فتح الغرفة..."
            onGame(invite.game.removeSuffix(" Online") + " Online")
        }
    }
    fun submitInvite() {
        val invite = YallaRoomInvite.decode(pastedLink)
        if (invite == null) {
            message = "الرابط غير صالح. الصق رابط دعوة Yalla كاملًا أو امسح QR."
        } else {
            YallaPendingRoomInvite.accept(invite)
            message = "تم التحقق من الدعوة. جارٍ فتح الغرفة..."
            onGame(invite.game.removeSuffix(" Online") + " Online")
        }
    }
    Surface(Modifier.fillMaxSize(), color = Color(0xFF090D18)) {
        Column(Modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Text("‹ رجوع", color = Color(0xFFE0BD75), modifier = Modifier.clickable(onClick = onBack))
            Spacer(Modifier.height(8.dp))
            Text("Join a room", color = Color(0xFFE0BD75), fontSize = 29.sp, fontWeight = FontWeight.Black)
            Text("امسح QR الدعوة أو الصق الرابط الذي أرسله لك المضيف.",
                color = Color(0xFFB9C3D2), fontSize = 15.sp, lineHeight = 24.sp)
            Spacer(Modifier.height(12.dp))
            Button(onClick = {
                val activity = context as? android.app.Activity
                if (activity == null) message = "تعذر فتح الكاميرا."
                else {
                    val integrator = com.google.zxing.integration.android.IntentIntegrator(activity)
                    integrator.setDesiredBarcodeFormats(com.google.zxing.integration.android.IntentIntegrator.QR_CODE)
                    integrator.setPrompt("امسح QR دعوة Yalla")
                    integrator.setBeepEnabled(false)
                    scanner.launch(integrator.createScanIntent())
                }
            }, modifier = Modifier.fillMaxWidth().height(58.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC69A48), contentColor = Color(0xFF090D18))) {
                Text("مسح QR Code", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Divider(Modifier.weight(1f), color = Color(0xFF344158))
                Text("  أو  ", color = Color(0xFF9AA4B5))
                Divider(Modifier.weight(1f), color = Color(0xFF344158))
            }
            OutlinedTextField(value = pastedLink, onValueChange = { pastedLink = it },
                modifier = Modifier.fillMaxWidth(), minLines = 3,
                label = { Text("رابط الدعوة") },
                placeholder = { Text("الصق رابط Yalla هنا") })
            Button(onClick = { submitInvite() }, enabled = pastedLink.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(54.dp)) {
                Text("انضمام إلى الغرفة", fontWeight = FontWeight.Bold)
            }
            if (message.isNotBlank()) Text(message, color = Color(0xFFE0BD75), fontSize = 13.sp)
            Spacer(Modifier.weight(1f))
            Text("ستدخل مباشرة إلى اللعبة التي اختارها المضيف.",
                color = Color(0xFF9AA4B5), fontSize = 12.sp)
        }
    }
}

@Composable
private fun CategoryHeader(title: String, arabic: String, expanded: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(Color(0xFF202B3D), RoundedCornerShape(13.dp))
        .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color(0xFFE0BD75), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(arabic, color = Color(0xFF9AA4B5), fontSize = 11.sp)
        }
        Text(if (expanded) "−" else "+", color = Color(0xFFE0BD75), fontSize = 23.sp)
    }
}

@Composable
private fun GameCard(game: OnlineGameEntry, onTutorial: () -> Unit, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Color(0xFF151D2C), RoundedCornerShape(15.dp))
            .clickable(onClick = onClick).padding(13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(48.dp).background(Color(0xFF202B3D), RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) {
            Text(game.icon, fontSize = 25.sp)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(game.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(game.subtitle, color = Color(0xFFE0BD75), fontSize = 11.sp)
            Text(game.players, color = Color(0xFF9AA4B5), fontSize = 10.sp)
            Text(game.detail, color = Color(0xFF9AA4B5), fontSize = 10.sp)
            TextButton(onClick = onTutorial, contentPadding = PaddingValues(0.dp)) { Text("شرح وتجربة القواعد", color = Color(0xFFE0BD75), fontSize = 11.sp) }
        }
        Text("›", color = Color(0xFFE0BD75), fontSize = 26.sp)
    }
}
