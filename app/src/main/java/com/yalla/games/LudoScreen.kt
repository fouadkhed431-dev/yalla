package com.yalla.games

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yalla.games.ludo.*

private fun ludoColor(c: LudoColor) = when (c) {
    LudoColor.RED -> Color(0xFFE65A5A)
    LudoColor.GREEN -> Color(0xFF39A978)
    LudoColor.YELLOW -> Color(0xFFE6C64C)
    LudoColor.BLUE -> Color(0xFF4A91E2)
}
private val ludoTrack = listOf(
    6 to 1, 6 to 2, 6 to 3, 6 to 4, 6 to 5, 5 to 6, 4 to 6, 3 to 6, 2 to 6, 1 to 6, 0 to 6,
    0 to 7, 0 to 8, 1 to 8, 2 to 8, 3 to 8, 4 to 8, 5 to 8, 6 to 9, 6 to 10, 6 to 11, 6 to 12, 6 to 13, 6 to 14,
    7 to 14, 8 to 14, 8 to 13, 8 to 12, 8 to 11, 8 to 10, 8 to 9, 9 to 8, 10 to 8, 11 to 8, 12 to 8, 13 to 8, 14 to 8,
    14 to 7, 14 to 6, 13 to 6, 12 to 6, 11 to 6, 10 to 6, 9 to 6, 8 to 5, 8 to 4, 8 to 3, 8 to 2, 8 to 1, 8 to 0, 7 to 0, 6 to 0
)
private val ludoLanes = listOf(
    listOf(1 to 7, 2 to 7, 3 to 7, 4 to 7, 5 to 7, 6 to 7),
    listOf(7 to 13, 7 to 12, 7 to 11, 7 to 10, 7 to 9, 7 to 8),
    listOf(13 to 7, 12 to 7, 11 to 7, 10 to 7, 9 to 7, 8 to 7),
    listOf(7 to 1, 7 to 2, 7 to 3, 7 to 4, 7 to 5, 7 to 6)
)
private val ludoBaseSlots = listOf(
    listOf(2 to 2, 2 to 4, 4 to 2, 4 to 4),
    listOf(2 to 10, 2 to 12, 4 to 10, 4 to 12),
    listOf(10 to 10, 10 to 12, 12 to 10, 12 to 12),
    listOf(10 to 2, 10 to 4, 12 to 2, 12 to 4)
)
private val ludoSafe = setOf(0, 8, 13, 21, 26, 34, 39, 47)
private fun ludoQuadrant(color: LudoColor) = when (color) {
    LudoColor.RED -> 0; LudoColor.GREEN -> 1; LudoColor.YELLOW -> 2; LudoColor.BLUE -> 3
}
private fun ludoStart(player: Int, count: Int) = when (count) {
    2 -> listOf(0, 26)[player]
    3 -> listOf(0, 17, 34)[player]
    else -> listOf(0, 13, 26, 39)[player]
}
private fun ludoPlayerPosition(player: Int, progress: Int, count: Int, color: LudoColor): Pair<Int, Int>? = when {
    progress in 0..51 -> ludoTrack[(ludoStart(player, count) + progress) % 52]
    progress in 52..57 -> ludoLanes[ludoQuadrant(color)][progress - 52]
    else -> null
}

@Composable
fun LudoBoard(state: LudoState) {
    val playerColors = state.players.map { ludoColor(it.color) }
    val tokenPositions = mutableMapOf<Pair<Int, Int>, MutableList<Color>>()
    state.players.forEachIndexed { player, p ->
        p.tokens.forEachIndexed { tokenIndex, token ->
            val position = when {
                token.progress == -1 -> ludoBaseSlots[ludoQuadrant(p.color)][tokenIndex]
                token.progress == 58 -> listOf(6 to 6, 6 to 8, 8 to 8, 8 to 6)[ludoQuadrant(p.color)]
                else -> ludoPlayerPosition(player, token.progress, state.players.size, p.color)
            }
            if (position != null) tokenPositions.getOrPut(position) { mutableListOf() }.add(playerColors[player])
        }
    }
    val safeCoordinates = ludoSafe.mapNotNull { ludoTrack.getOrNull(it) }.toSet()
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.border(2.dp, Color(0xFF596477), RoundedCornerShape(8.dp))
            .background(Color(0xFF252D40), RoundedCornerShape(8.dp)).padding(3.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)) {
            for (row in 0..14) {
                Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                    for (col in 0..14) {
                        val pos = row to col
                        val baseOwner = when {
                            row in 0..5 && col in 0..5 -> 0
                            row in 0..5 && col in 9..14 -> 1
                            row in 9..14 && col in 9..14 -> 2
                            row in 9..14 && col in 0..5 -> 3
                            else -> -1
                        }
                        val laneOwner = ludoLanes.indexOfFirst { pos in it }
                        val trackIndex = ludoTrack.indexOf(pos)
                        val isCenter = row in 6..8 && col in 6..8
                        val basePlayer = state.players.indexOfFirst { ludoQuadrant(it.color) == baseOwner }
                        val lanePlayer = state.players.indexOfFirst { ludoQuadrant(it.color) == laneOwner }
                        val bg = when {
                            baseOwner >= 0 && basePlayer >= 0 -> playerColors[basePlayer].copy(alpha = .30f)
                            laneOwner >= 0 && lanePlayer >= 0 -> playerColors[lanePlayer].copy(alpha = .72f)
                            isCenter -> Color(0xFF3B4659)
                            trackIndex >= 0 -> if (pos in safeCoordinates) Color(0xFFFFE7A8) else Color(0xFFF1F0E9)
                            else -> Color(0xFF252D40)
                        }
                        val tokens = tokenPositions[pos].orEmpty()
                        Box(Modifier.size(18.dp).background(bg, RoundedCornerShape(2.dp))
                            .border(if (trackIndex >= 0 || laneOwner >= 0) .5.dp else 0.dp, Color(0xFF667184)),
                            contentAlignment = Alignment.Center) {
                            when {
                                tokens.isNotEmpty() -> Box(Modifier.size(if (tokens.size > 1) 13.dp else 10.dp)
                                    .background(tokens.first(), CircleShape).border(1.dp, Color.White, CircleShape),
                                    contentAlignment = Alignment.Center) {
                                    if (tokens.size > 1) Text(tokens.size.toString(), color = Color.Black, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                                }
                                trackIndex >= 0 && pos in safeCoordinates -> Text("★", color = Color(0xFF6E5B2C), fontSize = 9.sp)
                                isCenter -> Text("Y", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            }
        }
        Text("مناطق البداية · المسار · الممرات الملونة · نقطة النهاية", color = Color.LightGray, fontSize = 9.sp)
    }
}

@Composable
fun LudoScreen(onBack: () -> Unit, onOnline: () -> Unit = {}) {
    var state by remember { mutableStateOf(LudoEngine.newGame(4)) }
    var playerCount by remember { mutableIntStateOf(4) }
    Surface(Modifier.fillMaxSize(), color = Color(0xFF10131C)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹ رجوع", color = Color(0xFF45D6D0), modifier = Modifier.clickable(onClick = onBack))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("لودو", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    Text("لوحة كاملة · 2 إلى 4 لاعبين", color = Color.LightGray, fontSize = 10.sp)
                }
                TextButton(onClick = onOnline) { Text("أونلاين") }
                TextButton(onClick = { state = LudoEngine.newGame(playerCount) }) { Text("جديدة") }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("اللاعبون", color = Color.White, fontSize = 11.sp)
                (2..4).forEach { n -> FilterChip(selected = playerCount == n,
                    onClick = { playerCount = n; state = LudoEngine.newGame(n) }, label = { Text("$n") }) }
                Spacer(Modifier.weight(1f))
                Text("الدور: \${state.players[state.currentPlayer].name}", color = ludoColor(state.players[state.currentPlayer].color), fontSize = 11.sp)
            }
            LudoBoard(state)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                state.players.forEachIndexed { i, player ->
                    Surface(color = if (i == state.currentPlayer) Color(0xFF34445D) else Color(0xFF1B2130), shape = RoundedCornerShape(9.dp)) {
                        Column(Modifier.padding(horizontal = 8.dp, vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(8.dp).background(ludoColor(player.color), CircleShape))
                                Spacer(Modifier.width(4.dp))
                                Text("P\${i + 1}", color = Color.White, fontSize = 10.sp)
                            }
                            Text("\${player.tokens.count { it.progress == 58 }}/4", color = Color.LightGray, fontSize = 10.sp)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().background(Color(0xFF1B2130), RoundedCornerShape(14.dp)).padding(9.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(42.dp).background(Color(0xFF303A4D), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                    Text(state.dice?.toString() ?: "🎲", color = Color.White, fontSize = 25.sp)
                }
                Column(Modifier.weight(1f)) {
                    Text(state.message, color = Color(0xFF45D6D0), fontSize = 11.sp)
                    Text("اللاعب الحالي: \${state.players[state.currentPlayer].name}", color = Color.White, fontSize = 10.sp)
                }
                if (state.dice == null) {
                    Button(onClick = { state = LudoEngine.rollRandom(state) }, enabled = state.winner == null,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)) { Text("ارمِ") }
                } else if (LudoEngine.legalMoves(state).isEmpty()) {
                    Button(onClick = { state = LudoEngine.skipTurn(state) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)) { Text("تخطَّ") }
                }
            }
            if (state.dice != null && LudoEngine.legalMoves(state).isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LudoEngine.legalMoves(state).distinctBy { it.tokenIndex }.forEach { move ->
                        Button(onClick = { state = LudoEngine.move(state, move.tokenIndex) },
                            modifier = Modifier.weight(1f), contentPadding = PaddingValues(5.dp)) {
                            Text("قطعة \${move.tokenIndex + 1}", fontSize = 11.sp)
                        }
                    }
                }
            }
            if (state.winner != null) {
                Text("الفائز: \${state.players[state.winner].name}", color = Color(0xFFFFD36E), fontSize = 16.sp)
                Button(onClick = { state = LudoEngine.newGame(playerCount) }, modifier = Modifier.fillMaxWidth()) { Text("العب مرة أخرى") }
            }
        }
    }
}
