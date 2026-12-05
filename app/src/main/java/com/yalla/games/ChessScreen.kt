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
import com.yalla.games.chess.*

private val chessSymbols = mapOf(
    ChessSide.WHITE to mapOf(ChessType.KING to "♔", ChessType.QUEEN to "♕", ChessType.ROOK to "♖", ChessType.BISHOP to "♗", ChessType.KNIGHT to "♘", ChessType.PAWN to "♙"),
    ChessSide.BLACK to mapOf(ChessType.KING to "♚", ChessType.QUEEN to "♛", ChessType.ROOK to "♜", ChessType.BISHOP to "♝", ChessType.KNIGHT to "♞", ChessType.PAWN to "♟")
)

@Composable
fun ChessScreen(onBack: () -> Unit, onOnline: () -> Unit = {}) {
    var state by remember { mutableStateOf(ChessEngine.newGame()) }
    var selected by remember { mutableStateOf<ChessSquare?>(null) }
    val legal = remember(state, selected) { selected?.let { ChessEngine.legalMoves(state, it) }.orEmpty() }
    Surface(Modifier.fillMaxSize(), color = Color(0xFF10131C)) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("‹ رجوع", color = Color(0xFF45D6D0), modifier = Modifier.clickable(onClick = onBack))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("الشطرنج", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Black)
                    Text("Chess · لاعبان على نفس الجهاز", color = Color.LightGray, fontSize = 12.sp)
                }
                TextButton(onClick = onOnline) { Text("أونلاين") }
                TextButton(onClick = { state = ChessEngine.newGame(); selected = null }) { Text("لعبة جديدة") }
            }
            Text(state.message, color = Color(0xFF45D6D0), fontWeight = FontWeight.Bold)
            Text(if (state.turn == ChessSide.WHITE) "دور الأبيض" else "دور الأسود", color = Color.White)
            Column(Modifier.fillMaxWidth().aspectRatio(1f), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                for (r in 0..7) {
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                        for (c in 0..7) {
                            val square = ChessSquare(r,c)
                            val piece = state.board[r][c]
                            val isSelected = selected == square
                            val target = legal.firstOrNull { it.to == square }
                            val base = if ((r+c)%2==0) Color(0xFFE7D8B8) else Color(0xFF7C927D)
                            val bg = when { isSelected -> Color(0xFFE7C65B); target != null -> Color(0xFF9FC7A5); else -> base }
                            Box(Modifier.weight(1f).fillMaxHeight().background(bg).clickable {
                                if (state.winner != null || state.draw) return@clickable
                                val move = legal.firstOrNull { it.to == square }
                                if (move != null) { state = ChessEngine.play(state, move); selected = null }
                                else if (piece?.side == state.turn) selected = square
                                else selected = null
                            }, contentAlignment = Alignment.Center) {
                                if (piece != null) Text(
                                    chessSymbols[piece.side]?.get(piece.type) ?: "",
                                    fontSize = 31.sp,
                                    color = if (piece.side == ChessSide.WHITE) Color(0xFFFCFCF7) else Color(0xFF20232B)
                                )
                                if (target != null && piece == null) Box(Modifier.size(10.dp).background(Color(0xAA263B2D), RoundedCornerShape(50)))
                            }
                        }
                    }
                }
            }
            Text("اضغط على القطعة ثم على المربع المطلوب. الترقية تتم تلقائيًا إلى وزير.", color = Color.LightGray, fontSize = 12.sp)
            if (state.winner != null || state.draw) {
                Button(onClick = { state = ChessEngine.newGame(); selected = null }, modifier = Modifier.fillMaxWidth()) { Text("ابدأ مباراة جديدة") }
            }
        }
    }
}
