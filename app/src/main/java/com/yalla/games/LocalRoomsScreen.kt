package com.yalla.games

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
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
    val detail: String
)

private val onlineGames = listOf(
    OnlineGameEntry("Trix Online", "تريكس", "Trix LAN", "4 هواتف · 4 ممالك", "🃏", "مضاعفات وعقود ومزامنة النقاط وأوراق خاصة لكل لاعب"),
    OnlineGameEntry("41 Online", "41", "41 LAN", "4 هواتف · فريقان", "♠️", "مزايدة وحكم متغير ولعب شراكة مع مزامنة النقاط"),
    OnlineGameEntry("400 Online", "أربعمية", "400 LAN", "4 هواتف · فريقان", "♥️", "مزايدة ولعب وحساب نقاط موحد عبر المضيف"),
    OnlineGameEntry("Tawla Online", "طاولة", "Tawla LAN", "هاتفان · لاعبان", "🎲", "لوحة مشتركة ونرد وحركات قانونية يتحقق منها المضيف"),
    OnlineGameEntry("Rummy Online", "رامي", "Rummy LAN", "2–4 هواتف", "♦️", "سحب ورمي وإعلان مع أوراق خاصة لكل لاعب"),
    OnlineGameEntry("Basra Online", "بصرة", "Basra LAN", "2 أو 4 هواتف", "🂡", "أوراق خاصة لكل لاعب وحساب نقاط موحد عبر المضيف"),
    OnlineGameEntry("Dominoes Online", "دومينو", "Dominoes LAN", "هاتفان · لاعبان", "🁣", "كل لاعب يرى قطعه فقط، والمضيف يتحقق من كل حركة"),
    OnlineGameEntry("UNO Online", "أونو", "UNO LAN", "2–4 هواتف", "🟨", "أوراق خاصة لكل لاعب ومزامنة اللعب والسحب"),
    OnlineGameEntry("Tarneeb Online", "طرنيب", "Tarneeb LAN", "4 هواتف · فريقان", "♠️", "مزايدة وحكم و13 ورقة خاصة بكل لاعب"),
    OnlineGameEntry("Estimation Online", "استيميشن", "Estimation LAN", "4 هواتف", "🎴", "مزايدات وجولات وحساب نقاط موحد"),
    OnlineGameEntry("Dama Online", "دامة", "Dama LAN", "هاتفان · لاعبان", "⚫", "لوحة مشتركة وحركات يتحقق منها المضيف"),
    OnlineGameEntry("Chess Online", "شطرنج", "Chess LAN", "هاتفان · لاعبان", "♟️", "مباراة شطرنج متزامنة مع تحقق من قانونية النقلات"),
    OnlineGameEntry("Ludo Online", "لودو", "Ludo LAN", "2–4 هواتف", "🔴", "رمي نرد وتحريك قطع ومزامنة اللوحة عبر المضيف")
)

@Composable
fun LocalRoomsScreen(onBack: () -> Unit, onGame: (String) -> Unit) {
    Surface(Modifier.fillMaxSize(), color = Color(0xFF10131C)) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text("‹ رجوع", color = Color(0xFF45D6D0), modifier = Modifier.clickable(onClick = onBack))
                Spacer(Modifier.height(12.dp))
                Text("ألعاب عبر Wi‑Fi", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black)
                Text("اختار اللعبة أولاً. يجب أن تكون الهواتف على شبكة Wi‑Fi واحدة أو على نقطة اتصال مشتركة.", color = Color(0xFF9BA7BA), fontSize = 13.sp)
            }
            items(onlineGames.size) { index ->
                val game = onlineGames[index]
                Row(
                    Modifier.fillMaxWidth()
                        .background(Color(0xFF1B2130), RoundedCornerShape(17.dp))
                        .clickable { onGame(game.key) }
                        .padding(15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(13.dp)
                ) {
                    Box(Modifier.size(52.dp).background(Color(0xFF252D40), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center) {
                        Text(game.icon, fontSize = 27.sp)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(game.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text(game.subtitle, color = Color(0xFF45D6D0), fontSize = 11.sp)
                        Text(game.players, color = Color(0xFFE6BD76), fontSize = 11.sp)
                        Text(game.detail, color = Color(0xFF9BA7BA), fontSize = 10.sp)
                    }
                    Text("›", color = Color(0xFF45D6D0), fontSize = 28.sp)
                }
            }
            item {
                Column(Modifier.fillMaxWidth().background(Color(0xFF173B2E), RoundedCornerShape(15.dp)).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("مهم", color = Color(0xFF45D6D0), fontWeight = FontWeight.Bold)
                    Text("تمت إضافة أوضاع اللعب عبر الشبكة المحلية للألعاب الثلاث عشرة. اختر اللعبة نفسها على كل هاتف، ثم استضف غرفة من هاتف وانضم إليها من بقية الهواتف.", color = Color.White, fontSize = 12.sp)
                    Text("لم يتم بعد اختبار الاتصال الفعلي بين أجهزة مختلفة؛ سنحتاج تجربته على هاتفين أو أربعة هواتف بعد تثبيت النسخة.", color = Color(0xFFFFD18A), fontSize = 11.sp)
                }
            }
        }
    }
}
