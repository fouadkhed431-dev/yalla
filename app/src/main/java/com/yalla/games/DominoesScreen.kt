package com.yalla.games

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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

private val TableBg = Color(0xFF071C19)
private val Felt = Color(0xFF0D4638)
private val FeltLight = Color(0xFF145744)
private val Gold = Color(0xFFE7BD72)
private val Ivory = Color(0xFFF4EBD8)
private val Ink = Color(0xFF202A29)
private val MutedText = Color(0xFFB7C9C1)
private val PanelDark = Color(0xFF102A25)

@Composable
fun DominoesScreen(onBack: () -> Unit) {
    var state by remember { mutableStateOf(DominoesEngine.newGame(2)) }
    var handVisible by remember { mutableStateOf(true) }
    var selectedTileId by remember { mutableStateOf<Int?>(null) }

    fun playTile(tile: DominoTile, side: EndSide) {
        val player = state.currentPlayer
        state = DominoesEngine.play(state, player, tile.id, side)
        selectedTileId = null
        if (!state.finished) handVisible = false
    }

    Surface(Modifier.fillMaxSize(), color = TableBg) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹", color = Gold, fontSize = 30.sp, modifier = Modifier.clickable(onClick = onBack).padding(end = 10.dp))
                Column(Modifier.weight(1f)) {
                    Text("YALLA  /  TABLE", color = MutedText, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                    Text("دومينو", color = Ivory, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                }
                Surface(color = PanelDark, shape = RoundedCornerShape(50.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .45f))) {
                    Text("الجولة ١", color = Gold, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                }
            }

            PlayerSeat(
                name = "اللاعب الثاني",
                subtitle = if (state.currentPlayer == 1 && !state.finished) "دورك" else "الخصم",
                count = state.hands.getOrNull(1)?.size ?: 0,
                active = state.currentPlayer == 1 && !state.finished,
                reverse = true
            )

            // The felt table is the visual focus; the chain scrolls horizontally as it grows.
            Surface(
                Modifier.fillMaxWidth().weight(1f),
                color = Felt,
                shape = RoundedCornerShape(28.dp),
                border = androidx.compose.foundation.BorderStroke(2.dp, Gold.copy(alpha = .32f))
            ) {
                Box(Modifier.fillMaxSize().padding(12.dp)) {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("طاولة اللعب", color = Ivory.copy(alpha = .85f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            Text("المتبقي في السحب: ${state.boneyard.size}", color = MutedText, fontSize = 11.sp)
                        }
                        if (state.chain.isEmpty()) {
                            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("◆", color = Gold, fontSize = 30.sp)
                                Text("ابدأ أول قطعة", color = Ivory, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                Text("اختر الدومينو من يدك", color = MutedText, fontSize = 12.sp)
                            }
                        } else {
                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    EndPill("الطرف الأيسر", state.leftEnd)
                                    EndPill("الطرف الأيمن", state.rightEnd)
                                }
                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    items(state.chain, key = { it.id }) { tile ->
                                        DominoTileView(tile, compact = true)
                                    }
                                }
                            }
                        }
                        if (state.finished) {
                            Surface(color = Color(0xFF092C24), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("انتهت الجولة", color = Gold, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                                    Text(state.message, color = Ivory, textAlign = TextAlign.Center, fontSize = 13.sp)
                                    Button(
                                        onClick = {
                                            state = DominoesEngine.newGame(state.playerCount)
                                            handVisible = true
                                            selectedTileId = null
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink)
                                    ) { Text("جولة جديدة", fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }
                }
            }

            PlayerSeat(
                name = "أنت",
                subtitle = if (state.currentPlayer == 0 && !state.finished) "دورك الآن" else "انتظر دورك",
                count = state.hands.getOrNull(0)?.size ?: 0,
                active = state.currentPlayer == 0 && !state.finished
            )

            if (!state.finished && !handVisible) {
                Surface(color = PanelDark, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("مرّر الهاتف", color = Ivory, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text("سلّمه للاعب ${state.currentPlayer + 1}", color = MutedText, fontSize = 12.sp)
                        }
                        Button(onClick = { handVisible = true }, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink)) {
                            Text("استلم دوري")
                        }
                    }
                }
            } else if (!state.finished) {
                Surface(color = PanelDark, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(if (state.currentPlayer == 0) "قطعك" else "قطع اللاعب الثاني", color = Ivory, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text(state.message, color = MutedText, fontSize = 11.sp)
                            }
                            Text("${state.hands[state.currentPlayer].size} قطع", color = Gold, fontSize = 12.sp)
                        }
                        if (state.currentPlayer == 0) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
                                items(state.hands[state.currentPlayer], key = { it.id }) { tile ->
                                    val legal = DominoesEngine.legalSides(state, tile)
                                    val selected = selectedTileId == tile.id
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Box {
                                            DominoTileView(
                                                tile,
                                                compact = false,
                                                modifier = Modifier
                                                    .clickable {
                                                        if (legal.size == 1) playTile(tile, legal.first())
                                                        else if (legal.size > 1) selectedTileId = tile.id
                                                        else selectedTileId = tile.id
                                                    }
                                                    .then(if (selected) Modifier.border(2.dp, Gold, RoundedCornerShape(9.dp)) else Modifier)
                                            )
                                        }
                                        Text(
                                            when {
                                                legal.isEmpty() -> "غير متاحة"
                                                legal.size == 2 -> "اختر الطرف"
                                                else -> "العب"
                                            },
                                            color = if (legal.isEmpty()) MutedText.copy(alpha = .6f) else Gold,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            val selected = state.hands[state.currentPlayer].firstOrNull { it.id == selectedTileId }
                            if (selected != null && DominoesEngine.legalSides(state, selected).size > 1) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { playTile(selected, EndSide.LEFT) }, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink), modifier = Modifier.weight(1f)) { Text("الطرف الأيسر") }
                                    Button(onClick = { playTile(selected, EndSide.RIGHT) }, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink), modifier = Modifier.weight(1f)) { Text("الطرف الأيمن") }
                                }
                            }
                            val hasMove = state.hands[state.currentPlayer].any { DominoesEngine.legalSides(state, it).isNotEmpty() }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!hasMove && state.boneyard.isNotEmpty()) {
                                    Button(onClick = { state = DominoesEngine.draw(state, state.currentPlayer) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink)) { Text("اسحب قطعة") }
                                } else if (!hasMove && state.boneyard.isEmpty()) {
                                    Button(
                                        onClick = {
                                            val player = state.currentPlayer
                                            state = DominoesEngine.pass(state, player)
                                            if (!state.finished) handVisible = false
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF42534D))
                                    ) { Text("عدّي الدور") }
                                }
                            }
                        } else {
                            Text("بانتظار اللاعب الثاني", color = MutedText, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerSeat(name: String, subtitle: String, count: Int, active: Boolean, reverse: Boolean = false) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (active) Color(0xFF173B31) else PanelDark)
            .border(1.dp, if (active) Gold.copy(alpha = .8f) else Color.White.copy(alpha = .06f), RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (reverse) Spacer(Modifier.weight(1f))
        Box(Modifier.size(38.dp).background(if (active) Gold else Color(0xFF29423A), CircleShape), contentAlignment = Alignment.Center) {
            Text(if (reverse) "٢" else "١", color = if (active) Ink else Ivory, fontWeight = FontWeight.Black, fontSize = 17.sp)
        }
        Column(Modifier.padding(horizontal = 10.dp).weight(1f)) {
            Text(name, color = Ivory, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(subtitle, color = if (active) Gold else MutedText, fontSize = 11.sp)
        }
        Surface(color = Color.Black.copy(alpha = .18f), shape = RoundedCornerShape(10.dp)) {
            Text("$count قطع", color = Ivory, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), fontSize = 11.sp)
        }
        if (!reverse) Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun EndPill(label: String, value: Int?) {
    Surface(color = Color.Black.copy(alpha = .18f), shape = RoundedCornerShape(50.dp)) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(label, color = MutedText, fontSize = 10.sp)
            Text(value?.toString() ?: "—", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun DominoTileView(tile: DominoTile, compact: Boolean, modifier: Modifier = Modifier) {
    val width = if (compact) 68.dp else 76.dp
    val height = if (compact) 38.dp else 52.dp
    Row(
        modifier
            .width(width).height(height)
            .shadow(if (compact) 2.dp else 5.dp, RoundedCornerShape(8.dp))
            .background(Ivory, RoundedCornerShape(8.dp))
            .border(1.dp, Color(0xFFC9BFAE), RoundedCornerShape(8.dp))
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PipHalf(tile.first, Modifier.weight(1f).fillMaxHeight())
        Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 2.dp).background(Color(0xFF9A907F)))
        PipHalf(tile.second, Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun PipHalf(value: Int, modifier: Modifier = Modifier) {
    val pip = Color(0xFF202927)
    Canvas(modifier.padding(3.dp)) {
        val w = size.width
        val h = size.height
        val r = size.minDimension * .095f
        val left = w * .23f
        val center = w * .5f
        val right = w * .77f
        val top = h * .22f
        val middle = h * .5f
        val bottom = h * .78f
        val points = when (value) {
            0 -> emptyList()
            1 -> listOf(Offset(center, middle))
            2 -> listOf(Offset(left, top), Offset(right, bottom))
            3 -> listOf(Offset(left, top), Offset(center, middle), Offset(right, bottom))
            4 -> listOf(Offset(left, top), Offset(right, top), Offset(left, bottom), Offset(right, bottom))
            5 -> listOf(Offset(left, top), Offset(right, top), Offset(center, middle), Offset(left, bottom), Offset(right, bottom))
            else -> listOf(Offset(left, top), Offset(right, top), Offset(left, middle), Offset(right, middle), Offset(left, bottom), Offset(right, bottom))
        }
        points.forEach { drawCircle(pip, r, it) }
    }
}
