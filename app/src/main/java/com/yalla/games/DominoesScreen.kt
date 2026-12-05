package com.yalla.games

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yalla.games.dominoes.DominoesEngine
import com.yalla.games.dominoes.DominoState
import com.yalla.games.dominoes.DominoTile
import com.yalla.games.dominoes.EndSide

private val TableBg = Color(0xFF071713)
private val Felt = Color(0xFF0D4938)
private val FeltEdge = Color(0xFF1B654E)
private val Gold = Color(0xFFE6BD76)
private val Ivory = Color(0xFFF5EEDC)
private val Ink = Color(0xFF202824)
private val Muted = Color(0xFFB7C9C0)
private val Panel = Color(0xFF102B24)
private val Pip = Color(0xFF1C2823)

@Composable
fun DominoesScreen(onBack: () -> Unit, onOnline: () -> Unit = {}) {
    var playerCount by remember { mutableIntStateOf(2) }
    var state by remember { mutableStateOf(DominoesEngine.newGame(playerCount)) }
    var selectedTileId by remember { mutableStateOf<Int?>(null) }

    fun startNewGame(count: Int) {
        playerCount = count
        state = DominoesEngine.newGame(count)
        selectedTileId = null
    }
    fun playSelected(side: EndSide) {
        val tile = state.hands[state.currentPlayer].firstOrNull { it.id == selectedTileId } ?: return
        if (side !in DominoesEngine.legalSides(state, tile)) return
        state = DominoesEngine.play(state, state.currentPlayer, tile.id, side)
        selectedTileId = null
    }

    val selected = state.hands[state.currentPlayer].firstOrNull { it.id == selectedTileId }
    val selectedLegal = selected?.let { DominoesEngine.legalSides(state, it) } ?: emptySet()
    val hasMove = state.hands[state.currentPlayer].any { DominoesEngine.legalSides(state, it).isNotEmpty() }

    Surface(Modifier.fillMaxSize(), color = TableBg) {
        Column(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹", color = Gold, fontSize = 30.sp, modifier = Modifier.clickable(onClick = onBack).padding(horizontal = 7.dp))
                Column(Modifier.weight(1f)) {
                    Text("YALLA  •  CLASSIC TABLE", color = Muted, fontSize = 9.sp, letterSpacing = 1.7.sp, fontWeight = FontWeight.Bold)
                    Text("دومينو", color = Ivory, fontSize = 23.sp, fontWeight = FontWeight.Black)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("عدد اللاعبين", color = Muted, fontSize = 9.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(2, 4).forEach { count ->
                            val active = playerCount == count
                            Surface(color = if (active) Gold else Panel, shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.clickable { if (count != playerCount) startNewGame(count) }) {
                                Text("$count", color = if (active) Ink else Ivory, fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                            }
                        }
                    }
                    TextButton(onClick = onOnline, contentPadding = PaddingValues(horizontal = 3.dp, vertical = 0.dp)) {
                        Text("أونلاين", color = Gold, fontSize = 11.sp)
                    }
                }
            }

            PlayerHand(1, state, selectedTileId, { if (state.currentPlayer == 1 && !state.finished) selectedTileId = it })

            if (playerCount == 4) {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    SidePlayerHand(3, state, selectedTileId, { if (state.currentPlayer == 3 && !state.finished) selectedTileId = it },
                        Modifier.width(55.dp).fillMaxHeight())
                    DominoTable(state, selected, selectedLegal, hasMove,
                        { playSelected(it) },
                        { state = DominoesEngine.draw(state, state.currentPlayer); selectedTileId = null },
                        { state = DominoesEngine.pass(state, state.currentPlayer); selectedTileId = null },
                        { startNewGame(playerCount) },
                        Modifier.weight(1f).fillMaxHeight())
                    SidePlayerHand(2, state, selectedTileId, { if (state.currentPlayer == 2 && !state.finished) selectedTileId = it },
                        Modifier.width(55.dp).fillMaxHeight())
                }
            } else {
                DominoTable(state, selected, selectedLegal, hasMove,
                    { playSelected(it) },
                    { state = DominoesEngine.draw(state, state.currentPlayer); selectedTileId = null },
                    { state = DominoesEngine.pass(state, state.currentPlayer); selectedTileId = null },
                    { startNewGame(playerCount) },
                    Modifier.weight(1f).fillMaxWidth())
            }

            PlayerHand(0, state, selectedTileId, { if (state.currentPlayer == 0 && !state.finished) selectedTileId = it })

            if (state.finished) {
                Surface(color = Panel, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("انتهت الجولة", color = Gold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(state.message, color = Ivory, fontSize = 11.sp)
                        }
                        Button(onClick = { startNewGame(playerCount) },
                            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)) {
                            Text("جولة جديدة", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerHand(player: Int, state: DominoState, selectedTileId: Int?, onSelect: (Int) -> Unit) {
    val active = state.currentPlayer == player && !state.finished
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
        .background(if (active) Color(0xFF173B2E) else Panel)
        .border(1.dp, if (active) Gold.copy(alpha = .8f) else Color.White.copy(alpha = .07f), RoundedCornerShape(12.dp))
        .padding(horizontal = 5.dp, vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (player == 0) "أنت  •  اللاعب ١" else "اللاعب ٢",
                color = if (active) Gold else Ivory, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(if (active) "دورك الآن" else "${state.hands[player].size} قطع",
                color = if (active) Gold else Muted, fontSize = 9.sp)
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            state.hands[player].forEach { tile ->
                DominoTileView(tile, tile.first == tile.second, true, selectedTileId == tile.id && active, active,
                    { onSelect(tile.id) })
            }
        }
    }
}

@Composable
private fun SidePlayerHand(player: Int, state: DominoState, selectedTileId: Int?, onSelect: (Int) -> Unit, modifier: Modifier) {
    val active = state.currentPlayer == player && !state.finished
    Column(modifier.clip(RoundedCornerShape(11.dp))
        .background(if (active) Color(0xFF173B2E) else Panel)
        .border(1.dp, if (active) Gold.copy(alpha = .8f) else Color.White.copy(alpha = .07f), RoundedCornerShape(11.dp))
        .padding(vertical = 5.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("لاعب ${player + 1}", color = if (active) Gold else Ivory, fontSize = 8.sp, fontWeight = FontWeight.Bold)
        Text("${state.hands[player].size}", color = Muted, fontSize = 9.sp)
        state.hands[player].forEach { tile ->
            DominoTileView(tile, tile.first == tile.second, true, selectedTileId == tile.id && active, active, { onSelect(tile.id) })
        }
    }
}

@Composable
private fun DominoTable(
    state: DominoState, selected: DominoTile?, legal: Set<EndSide>, hasMove: Boolean,
    onPlace: (EndSide) -> Unit, onDraw: () -> Unit, onPass: () -> Unit,
    onNewGame: () -> Unit, modifier: Modifier
) {
    Surface(modifier, color = Felt, shape = RoundedCornerShape(19.dp),
        border = androidx.compose.foundation.BorderStroke(2.dp, Gold.copy(alpha = .38f)), shadowElevation = 7.dp) {
        Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(7.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("طاولة اللعب", color = Ivory, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("السحب ${state.boneyard.size}", color = Muted, fontSize = 9.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                EndValue("يسار", state.leftEnd)
                EndValue("يمين", state.rightEnd)
            }
            Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(13.dp))
                .background(Color(0xFF0A3B2E)).border(1.dp, FeltEdge, RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center) {
                if (state.chain.isEmpty()) {
                    // The opening domino is physically placed in the middle of the felt.
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        PlaceTarget(selected != null && EndSide.RIGHT in legal, Modifier) {
                            onPlace(EndSide.RIGHT)
                        }
                    }
                } else {
                    // Drop targets sit directly beside the two ends of the domino chain.
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        PlaceTarget(selected != null && EndSide.LEFT in legal, Modifier.padding(end = 4.dp)) {
                            onPlace(EndSide.LEFT)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                            state.chain.forEach { tile ->
                                // Doubles (البِفّة) stand vertically; all other dominoes lie horizontally.
                                val isDouble = tile.first == tile.second
                                DominoTileView(tile, isDouble, true, false, false, {})
                            }
                        }
                        PlaceTarget(selected != null && EndSide.RIGHT in legal, Modifier.padding(start = 4.dp)) {
                            onPlace(EndSide.RIGHT)
                        }
                    }
                }
            }
            if (!state.finished) {
                Text(when {
                    selected != null && legal.isEmpty() -> "هذه القطعة لا تناسب أي طرف"
                    selected != null -> "تم اختيار ${selected.first} | ${selected.second} — اختر مكان وضعها"
                    !hasMove && state.boneyard.isNotEmpty() -> "لا توجد حركة متاحة — اسحب قطعة"
                    !hasMove -> "لا توجد حركة — يمكنك تمرير الدور"
                    else -> "دور اللاعب ${state.currentPlayer + 1} • اختر قطعة من جانبه"
                }, color = if (selected != null && legal.isEmpty()) Color(0xFFFFC2A8) else Gold,
                    fontSize = 9.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
                if (!hasMove) {
                    if (state.boneyard.isNotEmpty()) {
                        Button(onClick = onDraw, modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink),
                            contentPadding = PaddingValues(5.dp)) { Text("اسحب قطعة", fontSize = 10.sp) }
                    } else {
                        Button(onClick = onPass, modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF40574D)),
                            contentPadding = PaddingValues(5.dp)) { Text("تمرير الدور", fontSize = 10.sp) }
                    }
                }
            } else {
                Text(state.message, color = Gold, fontSize = 11.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun PlaceTarget(enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    // A tile-sized physical insertion slot, not a text button.
    Surface(modifier.width(48.dp).height(29.dp).clickable(enabled = enabled, onClick = onClick),
        color = if (enabled) Gold.copy(alpha = .22f) else Color(0xFF153D31).copy(alpha = .45f),
        shape = RoundedCornerShape(5.dp),
        border = androidx.compose.foundation.BorderStroke(
            if (enabled) 2.dp else 1.dp,
            if (enabled) Gold else FeltEdge.copy(alpha = .65f)
        )) {
        Box(contentAlignment = Alignment.Center) {
            Text("+", color = if (enabled) Gold else Muted.copy(alpha = .28f),
                fontSize = 17.sp, fontWeight = FontWeight.Light)
        }
    }
}

@Composable
private fun EndValue(label: String, value: Int?) {
    Surface(color = Color.Black.copy(alpha = .18f), shape = RoundedCornerShape(30.dp)) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Muted, fontSize = 8.sp)
            Text(value?.toString() ?: "—", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun DominoTileView(
    tile: DominoTile, vertical: Boolean, small: Boolean,
    selected: Boolean = false, enabled: Boolean = true, onClick: () -> Unit
) {
    val width = if (vertical) { if (small) 39.dp else 43.dp } else { if (small) 48.dp else 58.dp }
    val height = if (vertical) { if (small) 57.dp else 64.dp } else { if (small) 29.dp else 35.dp }
    val shape = RoundedCornerShape(6.dp)
    Column(Modifier.width(width).height(height).then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
        .shadow(if (selected) 7.dp else 2.dp, shape).background(Ivory, shape)
        .border(if (selected) 2.dp else 1.dp, if (selected) Gold else Color(0xFFBDB39F), shape)
        .padding(if (vertical) 3.dp else 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (vertical) {
            PipHalf(tile.first, Modifier.weight(1f).fillMaxWidth())
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF9A907F)))
            PipHalf(tile.second, Modifier.weight(1f).fillMaxWidth())
        } else {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                PipHalf(tile.first, Modifier.weight(1f).fillMaxHeight())
                Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 2.dp).background(Color(0xFF9A907F)))
                PipHalf(tile.second, Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun PipHalf(value: Int, modifier: Modifier = Modifier) {
    Canvas(modifier.padding(2.dp)) {
        val w = size.width
        val h = size.height
        val r = size.minDimension * .105f
        val left = w * .23f
        val centerX = w * .5f
        val right = w * .77f
        val top = h * .22f
        val centerY = h * .5f
        val bottom = h * .78f
        val points = when (value) {
            0 -> emptyList()
            1 -> listOf(Offset(centerX, centerY))
            2 -> listOf(Offset(left, top), Offset(right, bottom))
            3 -> listOf(Offset(left, top), Offset(centerX, centerY), Offset(right, bottom))
            4 -> listOf(Offset(left, top), Offset(right, top), Offset(left, bottom), Offset(right, bottom))
            5 -> listOf(Offset(left, top), Offset(right, top), Offset(centerX, centerY), Offset(left, bottom), Offset(right, bottom))
            else -> listOf(Offset(left, top), Offset(right, top), Offset(left, centerY), Offset(right, centerY), Offset(left, bottom), Offset(right, bottom))
        }
        points.forEach { drawCircle(Pip, r, it) }
    }
}
