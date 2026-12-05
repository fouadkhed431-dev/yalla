package com.yalla.games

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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yalla.games.estimation.*

private fun estSuit(s: EstSuit) = when (s) {
    EstSuit.CLUBS -> "♣"
    EstSuit.DIAMONDS -> "♦"
    EstSuit.HEARTS -> "♥"
    EstSuit.SPADES -> "♠"
}
private fun estRank(r: Int) = when (r) { 11 -> "J"; 12 -> "Q"; 13 -> "K"; 14 -> "A"; else -> r.toString() }
private fun estSuitName(s: EstSuit?) = s?.let { estSuit(it) } ?: "بلا حكم"

@Composable
fun EstimationScreen(onBack: () -> Unit, onOnline: () -> Unit = {}) {
    var state by remember { mutableStateOf(EstimationEngine.newGame()) }
    var warning by remember { mutableStateOf("") }
    Surface(Modifier.fillMaxSize(), color = Color(0xFF10131C)) {
        Column(Modifier.fillMaxSize().padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("‹ رجوع", color = Color(0xFF45D6D0), modifier = Modifier.clickable(onClick = onBack))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("استيميشن", color = Color.White, fontSize = 27.sp)
                    Text("18 جولة · 4 لاعبين · مزايدة وحكم متغير", color = Color.LightGray, fontSize = 11.sp)
                }
                TextButton(onClick = onOnline) { Text("أونلاين") }\n                TextButton(onClick = { state = EstimationEngine.newGame(); warning = "" }) { Text("لعبة جديدة") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("الجولة ${state.roundNumber}/18", color = Color(0xFFFFD36E))
                Text("الموزع: لاعب ${state.dealer + 1}", color = Color.LightGray)
                Text("المضاعف ×${state.multiplier}", color = Color(0xFFFFD36E))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                state.scores.forEachIndexed { i, score ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("P${i + 1}", color = Color.LightGray, fontSize = 10.sp)
                        Text(score.toString(), color = Color.White, fontSize = 17.sp)
                    }
                }
            }
            Text(state.message, color = Color(0xFF45D6D0), fontSize = 12.sp)
            if (warning.isNotBlank()) Text(warning, color = Color(0xFFFF9B86), fontSize = 12.sp)

            when (state.phase) {
                EstPhase.BIDDING -> {
                    Text("مزايدة اللاعب ${state.currentPlayer + 1}", color = Color.White)
                    Text("اختر دَش أو مزايدة من 4 إلى 13. لا يجوز أن يكون مجموع المزايدات 13.", color = Color.LightGray, fontSize = 11.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = {
                            try { state = EstimationEngine.bid(state, state.currentPlayer, -1); warning = "" }
                            catch (e: Exception) { warning = e.message ?: "مزايدة غير صالحة" }
                        }, modifier = Modifier.weight(1f)) { Text("دَش") }
                        OutlinedButton(onClick = {
                            try { state = EstimationEngine.bid(state, state.currentPlayer, 0); warning = "" }
                            catch (e: Exception) { warning = e.message ?: "مزايدة غير صالحة" }
                        }, modifier = Modifier.weight(1f)) { Text("تمرير") }
                        (4..7).forEach { v ->
                            Button(onClick = {
                                try { state = EstimationEngine.bid(state, state.currentPlayer, v); warning = "" }
                                catch (e: Exception) { warning = e.message ?: "مزايدة غير صالحة" }
                            }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) { Text("$v") }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (8..13).forEach { v ->
                            Button(onClick = {
                                try { state = EstimationEngine.bid(state, state.currentPlayer, v); warning = "" }
                                catch (e: Exception) { warning = e.message ?: "مزايدة غير صالحة" }
                            }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) { Text("$v") }
                        }
                    }
                }
                EstPhase.SELECT_TRUMP -> {
                    Text("اللاعب ${state.currentPlayer + 1}: اختر الحكم", color = Color.White)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        EstSuit.values().forEach { suit ->
                            val red = suit == EstSuit.HEARTS || suit == EstSuit.DIAMONDS
                            Button(onClick = { state = EstimationEngine.chooseTrump(state, state.currentPlayer, suit) },
                                modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFF2EBDD),
                                    contentColor = if (red) Color(0xFFB52D3A) else Color(0xFF20232B)
                                ), contentPadding = PaddingValues(2.dp)) { Text(estSuit(suit), fontSize = 19.sp) }
                        }
                    }
                    OutlinedButton(onClick = { state = EstimationEngine.chooseTrump(state, state.currentPlayer, null) },
                        modifier = Modifier.fillMaxWidth()) { Text("بلا حكم") }
                }
                EstPhase.PLAYING -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("الحكم: ${estSuitName(state.trump)}", color = Color(0xFFFFD36E))
                        Text("الدور: لاعب ${state.currentPlayer + 1}", color = Color.White)
                    }
                    Box(Modifier.fillMaxWidth().weight(1f).background(Color(0xFF173F35), RoundedCornerShape(18.dp)).padding(12.dp),
                        contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Text("المزايدات: ${state.bids.joinToString(" · ") { if (it == -1) "دَش" else it?.toString() ?: "—" }}", color = Color.White)
                            state.trick.forEach { Text("لاعب ${it.player + 1}: ${estRank(it.card.rank)}${estSuit(it.card.suit)}", color = Color.White) }
                            Text("اللمّات: ${state.tricks.joinToString(" · ")}", color = Color(0xFFFFD36E))
                        }
                    }
                    Text("أوراق اللاعب الحالي", color = Color.White)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        EstimationEngine.legalCards(state).forEach { card ->
                            val red = card.suit == EstSuit.HEARTS || card.suit == EstSuit.DIAMONDS
                            Button(onClick = { state = EstimationEngine.play(state, state.currentPlayer, card.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF2EBDD),
                                    contentColor = if (red) Color(0xFFB52D3A) else Color(0xFF20232B)),
                                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 12.dp)) {
                                Text(estRank(card.rank) + estSuit(card.suit))
                            }
                        }
                    }
                }
                EstPhase.ROUND_OVER -> {
                    Text("نتائج الجولة", color = Color(0xFFFFD36E), fontSize = 18.sp)
                    state.roundResults.forEach { Text(it, color = Color.White, fontSize = 12.sp) }
                    Button(onClick = { state = EstimationEngine.nextRound(state); warning = "" }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (state.roundNumber == 18) "بدء دورة جديدة" else "الجولة التالية")
                    }
                }
            }
        }
    }
}
