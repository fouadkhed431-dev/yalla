package com.yalla.games

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yalla.games.dama.*

@Composable
fun DamaScreen(onBack: () -> Unit, onOnline: () -> Unit = {}) {
    var state by remember { mutableStateOf(DamaEngine.newGame()) }
    var selected by remember { mutableStateOf<DamaPosition?>(null) }
    val legal = remember(state) { DamaEngine.legalMoves(state) }
    val options = legal.filter { it.from == selected }
    val dark = Color(0xFF315B4B)
    val light = Color(0xFFE7D8B8)
    Surface(Modifier.fillMaxSize(), color = Color(0xFF10131C)) {
        Column(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("‹ رجوع", color = Color(0xFF45D6D0), modifier = Modifier.clickable(onClick = onBack))
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onOnline) { Text("أونلاين") }
                    Text("YALLA • DAMA", color = Color(0xFF9BA7BA), fontSize = 11.sp)
                }
            }
            Text("لعبة الدامة", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Black)
            Text(
                when {
                    state.winner != null -> if (state.winner == DamaSide.LIGHT) "الفريق الفاتح فاز!" else "الفريق الغامق فاز!"
                    state.turn == DamaSide.LIGHT -> "دور القطع الفاتحة"
                    else -> "دور القطع الغامقة"
                },
                color = Color(0xFF45D6D0), fontWeight = FontWeight.Bold
            )
            Column(Modifier.fillMaxWidth().aspectRatio(1f)) {
                repeat(8) { row ->
                    Row(Modifier.weight(1f)) {
                        repeat(8) { col ->
                            val pos = DamaPosition(row, col)
                            val piece = state.board[row][col]
                            val isTarget = options.any { it.to == pos }
                            val isSelected = selected == pos
                            Box(
                                Modifier.weight(1f).fillMaxHeight()
                                    .background(
                                        when {
                                            isSelected -> Color(0xFFE6BD76)
                                            isTarget -> Color(0xFF45D6D0)
                                            (row + col) % 2 == 0 -> light
                                            else -> dark
                                        }
                                    )
                                    .clickable {
                                        if (state.winner != null) return@clickable
                                        val move = options.firstOrNull { it.to == pos }
                                        if (move != null) {
                                            state = DamaEngine.play(state, move)
                                            selected = null
                                        } else if (piece?.side == state.turn) {
                                            selected = pos
                                        } else {
                                            selected = null
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (piece != null) {
                                    Box(
                                        Modifier.fillMaxSize(0.78f)
                                            .background(
                                                if (piece.side == DamaSide.LIGHT) Color(0xFFF4F0E8) else Color(0xFF171B24),
                                                CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (piece.king) Text("♛", color = if (piece.side == DamaSide.LIGHT) Color(0xFF171B24) else Color(0xFFE6BD76), fontSize = 22.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Text(
                if (selected == null) "اضغط على قطعة لتحديدها، ثم اختر المربع المضيء." else "اختر المربع المضيء لتنفيذ الحركة.",
                color = Color(0xFF9BA7BA), fontSize = 12.sp
            )
            if (state.winner != null) {
                Button(onClick = { state = DamaEngine.newGame(); selected = null },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF45D6D0), contentColor = Color(0xFF10131C))) {
                    Text("لعبة جديدة")
                }
            } else {
                OutlinedButton(onClick = { state = DamaEngine.newGame(); selected = null }) {
                    Text("إعادة اللعب", color = Color.White)
                }
            }
        }
    }
}
