package com.yalla.games

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yalla.games.dominoes.DominoesEngine
import com.yalla.games.dominoes.DominoState
import com.yalla.games.dominoes.DominoTile
import com.yalla.games.dominoes.EndSide

private val DominoBg = Color(0xFF10131C)
private val DominoPanel = Color(0xFF1B2130)
private val DominoAccent = Color(0xFF45D6D0)
private val DominoMuted = Color(0xFF9BA7BA)

@Composable
fun DominoesScreen(onBack: () -> Unit) {
    var state by remember { mutableStateOf(DominoesEngine.newGame(2)) }
    var handVisible by remember { mutableStateOf(true) }
    var selectedTileId by remember { mutableStateOf<Int?>(null) }

    fun playTile(tile: DominoTile, side: EndSide) {
        val oldPlayer = state.currentPlayer
        state = DominoesEngine.play(state, oldPlayer, tile.id, side)
        selectedTileId = null
        if (!state.finished && state.currentPlayer != oldPlayer) handVisible = false
    }

    Surface(Modifier.fillMaxSize(), color = DominoBg) {
        Column(
            Modifier.fillMaxSize().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹  Games", color = DominoAccent, modifier = Modifier.clickable(onClick = onBack))
                Spacer(Modifier.weight(1f))
                Text("YALLA", color = Color.White, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            }
            Text("Dominoes · دومينو", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.hands.indices.forEach { player ->
                    val active = player == state.currentPlayer && !state.finished
                    Surface(color = if (active) DominoAccent else DominoPanel, shape = RoundedCornerShape(12.dp)) {
                        Text(
                            "P${player + 1}: ${state.hands[player].size}",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            color = if (active) DominoBg else Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Text("Pile: ${state.boneyard.size}", color = DominoMuted)
            }
            Surface(Modifier.fillMaxWidth().weight(1f), color = DominoPanel, shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("BOARD", color = DominoMuted, fontSize = 11.sp, letterSpacing = 2.sp)
                    if (state.chain.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("First tile starts the chain", color = DominoMuted)
                        }
                    } else {
                        Text("Left: ${state.leftEnd}        Right: ${state.rightEnd}", color = DominoAccent)
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            items(state.chain, key = { it.id }) { tile ->
                                DominoTileView(tile = tile, compact = true)
                            }
                        }
                    }
                }
            }

            if (state.finished) {
                Surface(color = Color(0xFF203D3B), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Round complete", color = DominoAccent, fontWeight = FontWeight.Bold)
                        Text(state.message, color = Color.White)
                        Button(
                            onClick = {
                                state = DominoesEngine.newGame(state.playerCount)
                                handVisible = true
                                selectedTileId = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DominoAccent, contentColor = DominoBg)
                        ) { Text("New round") }
                    }
                }
            } else if (!handVisible) {
                Surface(color = DominoPanel, shape = RoundedCornerShape(18.dp)) {
                    Column(
                        Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Pass the phone", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text("Give the device to Player ${state.currentPlayer + 1}", color = DominoMuted)
                        Button(
                            onClick = { handVisible = true },
                            colors = ButtonDefaults.buttonColors(containerColor = DominoAccent, contentColor = DominoBg)
                        ) { Text("I'm Player ${state.currentPlayer + 1} · Show my tiles") }
                    }
                }
            } else {
                Text("Player ${state.currentPlayer + 1}'s turn", color = Color.White, fontWeight = FontWeight.Bold)
                Text(state.message, color = DominoMuted, fontSize = 12.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.hands[state.currentPlayer], key = { it.id }) { tile ->
                        val legal = DominoesEngine.legalSides(state, tile)
                        Surface(
                            color = if (selectedTileId == tile.id) Color(0xFF244A4B) else DominoPanel,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.clickable {
                                if (legal.size == 1) playTile(tile, legal.first())
                                else if (legal.size > 1) selectedTileId = tile.id
                            }
                        ) {
                            Column(Modifier.padding(9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                DominoTileView(tile, compact = false)
                                Text(
                                    if (legal.isEmpty()) "—" else "PLAY",
                                    color = if (legal.isEmpty()) DominoMuted else DominoAccent,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                val selected = state.hands[state.currentPlayer].firstOrNull { it.id == selectedTileId }
                if (selected != null) {
                    val sides = DominoesEngine.legalSides(state, selected)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (EndSide.LEFT in sides) {
                            Button(onClick = { playTile(selected, EndSide.LEFT) }) { Text("Place left") }
                        }
                        if (EndSide.RIGHT in sides) {
                            Button(onClick = { playTile(selected, EndSide.RIGHT) }) { Text("Place right") }
                        }
                    }
                }
                val hasMove = state.hands[state.currentPlayer].any { DominoesEngine.legalSides(state, it).isNotEmpty() }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!hasMove && state.boneyard.isNotEmpty()) {
                        Button(
                            onClick = { state = DominoesEngine.draw(state, state.currentPlayer) },
                            colors = ButtonDefaults.buttonColors(containerColor = DominoAccent, contentColor = DominoBg)
                        ) { Text("Draw tile") }
                    }
                    if (!hasMove && state.boneyard.isEmpty()) {
                        Button(
                            onClick = {
                                val old = state.currentPlayer
                                state = DominoesEngine.pass(state, old)
                                if (!state.finished) handVisible = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF39445A))
                        ) { Text("Pass turn") }
                    }
                }
            }
        }
    }
}

@Composable
private fun DominoTileView(tile: DominoTile, compact: Boolean) {
    val width = if (compact) 62.dp else 72.dp
    val height = if (compact) 34.dp else 42.dp
    Surface(color = Color(0xFFF2F4F7), shape = RoundedCornerShape(7.dp)) {
        Row(
            Modifier.width(width).height(height).padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Text(tile.first.toString(), color = Color(0xFF172033), fontWeight = FontWeight.Black, fontSize = if (compact) 13.sp else 16.sp)
            Box(Modifier.width(1.dp).fillMaxHeight().background(Color(0xFF9AA4B2)))
            Text(tile.second.toString(), color = Color(0xFF172033), fontWeight = FontWeight.Black, fontSize = if (compact) 13.sp else 16.sp)
        }
    }
}
