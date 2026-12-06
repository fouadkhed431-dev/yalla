package com.yalla.games

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yalla.games.basra.*

@Composable
fun BasraScreen(onBack: () -> Unit) {
    var playerCount by remember { mutableIntStateOf(2) }
    var state by remember { mutableStateOf(BasraEngine.newGame()) }
    var selected by remember { mutableStateOf<PlayingCard?>(null) }
    var message by remember { mutableStateOf("اختار كارت من إيدك.") }
    val current = state.players[state.currentPlayer]
    fun symbol(s: Suit) = when (s) {
        Suit.CLUBS -> "♣"; Suit.DIAMONDS -> "♦"; Suit.HEARTS -> "♥"; Suit.SPADES -> "♠"
    }
    Surface(Modifier.fillMaxSize(), color = Color(0xFF10131C)) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("‹ رجوع", color = Color(0xFF45D6D0), modifier = Modifier.clickable(onClick = onBack))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("بصرة", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                (listOf(2, 4)).forEach { n ->
                    FilterChip(selected = playerCount == n, onClick = {
                        playerCount = n
                        state = BasraEngine.newGame(if (n == 2) listOf("أنت", "صاحبك") else listOf("أنت", "شريكك", "خصم 1", "خصم 2"))
                        selected = null
                    }, label = { Text("$n") })
                }
            }
            if (playerCount == 2) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("أنت: ${state.teamScores[0]}", color = Color.White)
                    Text("الخصم: ${state.teamScores[1]}", color = Color.White)
                }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("فريقك (1 + 3): ${state.teamScores[0]}", color = Color.White)
                    Text("الفريق المنافس (2 + 4): ${state.teamScores[1]}", color = Color.White)
                }
            }
            Text("الدور: " + current.name, color = Color(0xFF45D6D0))
            Box(Modifier.weight(1f).fillMaxWidth().background(Color(0xFF174B3C), RoundedCornerShape(18.dp)).padding(12.dp),
                contentAlignment = Alignment.Center) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("الكروت على الترابيزة", color = Color.White)
                    state.table.chunked(6).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            row.forEach { card ->
                                Text(card.label + symbol(card.suit), color = if (card.suit == Suit.HEARTS || card.suit == Suit.DIAMONDS) Color(0xFFFF7777) else Color.White,
                                    modifier = Modifier.background(Color(0xFF263246), RoundedCornerShape(7.dp)).padding(7.dp))
                            }
                        }
                    }
                }
            }
            Text(message, color = Color(0xFF9BA7BA), fontSize = 12.sp)
            Text("إيدك", color = Color.White, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                current.hand.forEach { card ->
                    Column(Modifier.weight(1f).background(if (selected == card) Color(0xFF45D6D0) else Color(0xFFEDE7D9), RoundedCornerShape(8.dp))
                        .clickable { selected = card }.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(card.label, color = Color(0xFF10131C), fontWeight = FontWeight.Bold)
                        Text(symbol(card.suit), color = if (card.suit == Suit.HEARTS || card.suit == Suit.DIAMONDS) Color.Red else Color.Black)
                    }
                }
            }
            Button(onClick = {
                val card = selected
                if (card != null && !state.finished) {
                    val result = BasraEngine.play(state, card)
                    state = BasraEngine.dealNext(result.state)
                    message = if (result.basra) "بصرة! +10 نقاط" else if (result.captured.isNotEmpty()) "جمعت " + result.captured.size + " كارت" else "الكارت على الترابيزة"
                    selected = null
                }
            }, enabled = selected != null && !state.finished, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF45D6D0), contentColor = Color(0xFF10131C))) {
                Text("العب الكارت المختار")
            }
            if (state.finished) {
                Text("انتهت الجولة", color = Color.White)
                Button(onClick = {
                    state = BasraEngine.nextGame(state)
                    selected = null
                    message = "بدأت جولة جديدة مع الاحتفاظ بإجمالي النقاط."
                }, modifier = Modifier.fillMaxWidth()) { Text("الجولة التالية مع الاحتفاظ بالنقاط") }
                OutlinedButton(onClick = {
                    state = BasraEngine.newGame(if (playerCount == 2) listOf("أنت", "صاحبك") else listOf("أنت", "شريكك", "خصم 1", "خصم 2"))
                    selected = null
                }) { Text("تصفير النقاط وبدء لعبة جديدة") }
            }
        }
    }
}
