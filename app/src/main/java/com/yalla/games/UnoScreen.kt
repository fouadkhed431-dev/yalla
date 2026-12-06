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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yalla.games.uno.*
import kotlin.random.Random

private fun unoColor(color: UnoColor?): Color = when (color) {
    UnoColor.RED -> Color(0xFFD94A4A)
    UnoColor.BLUE -> Color(0xFF3478D4)
    UnoColor.GREEN -> Color(0xFF249B69)
    UnoColor.YELLOW -> Color(0xFFE5B932)
    null -> Color(0xFF353B49)
}
private fun unoName(card: UnoCard): String = when (card.kind) {
    UnoKind.NUMBER -> card.number.toString()
    UnoKind.SKIP -> "منع"
    UnoKind.REVERSE -> "عكس"
    UnoKind.DRAW_TWO -> "+2"
    UnoKind.WILD -> "تغيير"
    UnoKind.WILD_DRAW_FOUR -> "+4"
}

@Composable
fun UnoScreen(onBack: () -> Unit, onOnline: () -> Unit = {}) {
    var playerCount by remember { mutableIntStateOf(4) }
    fun names(count: Int) = (0 until count).map { if (it == 0) "أنت" else "لاعب ${it + 1}" }
    var state by remember { mutableStateOf(UnoEngine.newGame(names(4))) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var chooseWild by remember { mutableStateOf<UnoCard?>(null) }
    Surface(Modifier.fillMaxSize(), color = Color(0xFF10131C)) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("‹ رجوع", color = Color(0xFF45D6D0), modifier = Modifier.clickable(onClick = onBack))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("UNO", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                TextButton(onClick = onOnline) { Text("أونلاين") }
                TextButton(onClick = { state = UnoEngine.newGame(names(playerCount)); selected = null }) { Text("جديدة") }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("اللاعبون", color = Color.White, modifier = Modifier.align(Alignment.CenterVertically))
                (2..10).forEach { count ->
                    FilterChip(selected = playerCount == count, onClick = {
                        playerCount = count
                        state = UnoEngine.newGame(names(count))
                        selected = null
                        chooseWild = null
                    }, label = { Text("$count") })
                }
            }
            Text("الدور: " + state.players[state.currentPlayer].name, color = Color(0xFF45D6D0))
            Text("عدد أوراقك: " + state.players[0].hand.size + "   •   السحب: " + state.drawPile.size, color = Color.LightGray)
            Box(Modifier.weight(1f).fillMaxWidth().background(Color(0xFF173F35), RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    Text("اللون الحالي", color = Color.White)
                    Box(Modifier.size(58.dp).background(unoColor(state.activeColor), RoundedCornerShape(18.dp)))
                    Text("الكارت الأخير", color = Color.White)
                    state.discardPile.lastOrNull()?.let { UnoCardFace(it, Modifier.width(95.dp).height(135.dp)) }
                    if (state.pendingDraw > 0) Text("اسحب " + state.pendingDraw + " كارت", color = Color(0xFFFFD36E))
                    state.winner?.let { winnerIndex -> Text("الفائز: " + state.players[winnerIndex].name, color = Color.White, fontSize = 22.sp) }
                }
            }
            Text("أوراق اللاعبين", color = Color.White, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.players.forEachIndexed { index, player ->
                    Text(player.name + ": " + player.hand.size, color = if (index == state.currentPlayer) Color(0xFF45D6D0) else Color.LightGray)
                }
            }
            Text(if (state.drawnCardId != null && state.currentPlayer == 0) "اختر الورقة المسحوبة أو مرّر" else "أوراقك — اختر ورقة ثم العبها",
                color = Color.White, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                state.players[0].hand.forEach { card ->
                    UnoCardFace(card, Modifier.width(55.dp).height(88.dp).clickable { selected = card.id },
                        highlighted = selected == card.id)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val card = state.players[state.currentPlayer].hand.firstOrNull { it.id == selected }
                    if (state.currentPlayer == 0 && card != null && UnoEngine.canPlay(state, card)) {
                        if (card.kind == UnoKind.WILD || card.kind == UnoKind.WILD_DRAW_FOUR) chooseWild = card
                        else state = runUnoBots(UnoEngine.play(state, card))
                        selected = null
                    }
                }, enabled = state.currentPlayer == 0 && selected != null && state.winner == null &&
                    state.players[0].hand.firstOrNull { it.id == selected }?.let { UnoEngine.canPlay(state, it) } == true,
                    modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF45D6D0), contentColor = Color(0xFF10131C))) {
                    Text("العب")
                }
                OutlinedButton(onClick = {
                    if (state.currentPlayer == 0 && state.winner == null) state = runUnoBots(UnoEngine.draw(state))
                    selected = null
                }, enabled = state.currentPlayer == 0 && state.winner == null, modifier = Modifier.weight(1f)) { Text("اسحب") }
                OutlinedButton(onClick = {
                    state = UnoEngine.newGame(names(playerCount))
                    selected = null
                }) { Text("جديد") }
            }
        }
    }
    chooseWild?.let { card ->
        AlertDialog(onDismissRequest = { chooseWild = null }, title = { Text("اختر اللون") },
            text = { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UnoColor.values().forEach { color ->
                    Box(Modifier.size(48.dp).background(unoColor(color), RoundedCornerShape(12.dp)).clickable {
                        state = runUnoBots(UnoEngine.play(state, card, color)); chooseWild = null
                    })
                }
            } }, confirmButton = {})
    }
}

@Composable
private fun UnoCardFace(card: UnoCard, modifier: Modifier = Modifier, highlighted: Boolean = false) {
    Column(modifier.background(if (highlighted) Color(0xFFFFE08A) else Color.White, RoundedCornerShape(9.dp))
        .padding(5.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(unoName(card), color = if (card.color == UnoColor.YELLOW) Color(0xFF332A0D) else Color.White,
            modifier = Modifier.fillMaxWidth().background(unoColor(card.color), RoundedCornerShape(6.dp)).padding(vertical = 8.dp),
            fontSize = 15.sp, fontWeight = FontWeight.Black)
        Text(card.color?.name?.take(1) ?: "★", color = Color.DarkGray, fontSize = 10.sp)
    }
}

private fun runUnoBots(start: UnoState): UnoState {
    var game = start
    var turns = 0
    while (game.winner == null && game.currentPlayer != 0 && turns < 30) {
        val player = game.currentPlayer
        val hand = game.players[player].hand
        val playable = hand.firstOrNull { UnoEngine.canPlay(game, it) }
        game = if (playable != null) {
            val color = if (playable.color == null) UnoColor.values()[Random.nextInt(4)] else null
            UnoEngine.play(game, playable, color)
        } else {
            val drawn = UnoEngine.draw(game)
            if (drawn.drawnCardId != null) {
                val card = drawn.players[player].hand.firstOrNull { it.id == drawn.drawnCardId }
                if (card != null && UnoEngine.canPlay(drawn, card)) {
                    val color = if (card.color == null) UnoColor.values()[Random.nextInt(4)] else null
                    UnoEngine.play(drawn, card, color)
                } else UnoEngine.passAfterDraw(drawn)
            } else drawn
        }
        turns++
    }
    return game
}
