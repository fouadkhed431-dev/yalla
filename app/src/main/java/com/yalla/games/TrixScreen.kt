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
import com.yalla.games.trix.*

private fun trixSuit(s: TrixSuit) = when (s) {
    TrixSuit.CLUBS -> "♣"; TrixSuit.DIAMONDS -> "♦"; TrixSuit.HEARTS -> "♥"; TrixSuit.SPADES -> "♠"
}
private fun trixRank(r: Int) = when (r) { 11 -> "J"; 12 -> "Q"; 13 -> "K"; 14 -> "A"; else -> r.toString() }
private fun trixContractName(c: TrixContract) = when (c) {
    TrixContract.KING_OF_HEARTS -> "ملك القلوب"
    TrixContract.QUEENS -> "البنات"
    TrixContract.DIAMONDS -> "الديناري"
    TrixContract.COLLECTIONS -> "اللطوش"
    TrixContract.TRIX -> "تريكس"
}

@Composable
fun TrixScreen(onBack: () -> Unit) {
    var state by remember { mutableStateOf(TrixEngine.newGame()) }
    var warning by remember { mutableStateOf("") }
    Surface(Modifier.fillMaxSize(), color = Color(0xFF10131C)) {
        Column(Modifier.fillMaxSize().padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("‹ رجوع", color = Color(0xFF45D6D0), modifier = Modifier.clickable(onClick = onBack))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("تريكس", color = Color.White, fontSize = 27.sp)
                    Text("4 ممالك · 5 عقود لكل مملكة · 20 جولة", color = Color.LightGray, fontSize = 11.sp)
                }
                TextButton(onClick = { state = TrixEngine.newGame(); warning = "" }) { Text("لعبة جديدة") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("المملكة ${state.kingdomNumber}/4", color = Color(0xFFFFD36E))
                Text("مالك المملكة: لاعب ${state.kingdomOwner + 1}", color = Color(0xFF45D6D0))
            }
            Text("العقد: ${trixContractName(state.contract)}", color = Color.White, fontSize = 17.sp)
            Text(state.message, color = Color(0xFF45D6D0), fontSize = 12.sp)
            if (warning.isNotBlank()) Text(warning, color = Color(0xFFFF9B86), fontSize = 11.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                state.scores.forEachIndexed { i, score ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("P${i + 1}", color = Color.LightGray, fontSize = 10.sp)
                        Text(score.toString(), color = Color.White, fontSize = 17.sp)
                    }
                }
            }

            when (state.phase) {
                TrixPhase.DECLARATIONS -> {
                    Text("إعلانات المضاعفة · اللاعب ${state.currentPlayer + 1}", color = Color.White)
                    Text(if (state.contract == TrixContract.KING_OF_HEARTS) "يمكن مضاعفة ملك القلوب فقط" else if (state.contract == TrixContract.QUEENS) "يمكن مضاعفة أي بنت في يدك" else "لا توجد مضاعفات في هذا العقد",
                        color = Color.LightGray, fontSize = 11.sp)
                    val eligible = state.hands[state.currentPlayer].filter { card ->
                        card.id !in state.doubledCards && when (state.contract) {
                            TrixContract.KING_OF_HEARTS -> card.suit == TrixSuit.HEARTS && card.rank == 13
                            TrixContract.QUEENS -> card.rank == 12
                            else -> false
                        }
                    }
                    eligible.forEach { card ->
                        OutlinedButton(onClick = {
                            try { state = TrixEngine.declareDouble(state, state.currentPlayer, card.id); warning = "" }
                            catch (e: Exception) { warning = e.message ?: "تعذر المضاعفة" }
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text("ضاعف ${trixRank(card.rank)}${trixSuit(card.suit)}")
                        }
                    }
                    Button(onClick = { state = TrixEngine.finishDeclarations(state, state.currentPlayer); warning = "" },
                        modifier = Modifier.fillMaxWidth()) { Text("انتهيت — التالي") }
                    Text("المضاعفات المسجلة: ${state.doubledCards.size}", color = Color(0xFFFFD36E), fontSize = 12.sp)
                }
                TrixPhase.PLAYING -> {
                    Text("الدور: لاعب ${state.currentPlayer + 1}", color = Color.White)
                    Box(Modifier.fillMaxWidth().weight(1f).background(Color(0xFF173F35), RoundedCornerShape(18.dp)).padding(12.dp),
                        contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Text("الطاولة: ${if (state.contract == TrixContract.TRIX) state.tableCards.size else state.tricksWon.sum()}", color = Color.White)
                            if (state.contract == TrixContract.TRIX) TrixSuit.values().forEach { suit ->
                                Text("${trixSuit(suit)}: ${state.tableCards.filter { it.suit == suit }.map { it.rank }.sorted().joinToString("،") { trixRank(it) }}", color = Color.White)
                            } else state.trick.forEach { Text("لاعب ${it.player + 1}: ${trixRank(it.card.rank)}${trixSuit(it.card.suit)}", color = Color.White) }
                            Text("اللمّات: ${state.tricksWon.joinToString(" · ")}", color = Color(0xFFFFD36E))
                            Text("النقاط: ${state.scores.joinToString(" · ")}", color = Color(0xFFFFD36E))
                        }
                    }
                    Text("أوراق اللاعب الحالي", color = Color.White)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        TrixEngine.legalCards(state).forEach { card ->
                            val red = card.suit == TrixSuit.HEARTS || card.suit == TrixSuit.DIAMONDS
                            Button(onClick = { state = TrixEngine.play(state, card.id); warning = "" },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF2EBDD),
                                    contentColor = if (red) Color(0xFFB52D3A) else Color(0xFF20232B)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)) {
                                Text(trixRank(card.rank) + trixSuit(card.suit))
                            }
                        }
                    }
                    if (state.contract == TrixContract.TRIX && TrixEngine.legalCards(state).isEmpty()) {
                        OutlinedButton(onClick = { state = TrixEngine.pass(state) }, modifier = Modifier.fillMaxWidth()) { Text("تمرير") }
                    }
                }
                TrixPhase.ROUND_OVER -> {
                    Text("انتهى العقد · النتائج", color = Color(0xFFFFD36E), fontSize = 17.sp)
                    Text("اختر العقد التالي من العقود التي لم تلعبها في هذه المملكة:", color = Color.LightGray, fontSize = 11.sp)
                    val choices = TrixEngine.availableContracts(state).ifEmpty { TrixContract.values().toList() }
                    if (TrixEngine.availableContracts(state).isEmpty() && state.kingdomNumber == 4) {
                        Button(onClick = { state = TrixEngine.nextRound(state, TrixContract.QUEENS) },
                            modifier = Modifier.fillMaxWidth()) { Text("إنهاء اللعبة وعرض النتيجة النهائية") }
                    } else choices.forEach { contract ->
                        Button(onClick = {
                            state = TrixEngine.nextRound(state, contract)
                            warning = ""
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (TrixEngine.availableContracts(state).isEmpty()) "المملكة التالية: ${trixContractName(contract)}" else trixContractName(contract))
                        }
                    }
                }
                TrixPhase.GAME_OVER -> {
                    Text("اكتملت الممالك الأربع!", color = Color(0xFFFFD36E), fontSize = 21.sp)
                    Text("النتيجة النهائية", color = Color.White)
                    state.scores.forEachIndexed { i, score -> Text("اللاعب ${i + 1}: $score", color = Color.White) }
                    Button(onClick = { state = TrixEngine.newGame(); warning = "" }, modifier = Modifier.fillMaxWidth()) { Text("لعبة جديدة") }
                }
            }
        }
    }
}
