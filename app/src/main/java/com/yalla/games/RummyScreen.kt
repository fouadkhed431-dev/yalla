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
import com.yalla.games.rummy.*

private fun rummyCardName(c:RummyCard):String=if(c.joker)"🃏" else (when(c.rank){1->"A";11->"J";12->"Q";13->"K";else->c.rank.toString()})+(when(c.suit){RummySuit.CLUBS->"♣";RummySuit.DIAMONDS->"♦";RummySuit.HEARTS->"♥";RummySuit.SPADES->"♠";null->""})

@Composable
fun RummyScreen(onBack:()->Unit){
    var state by remember{mutableStateOf(RummyEngine.newGame(2))}
    var playerCount by remember{mutableIntStateOf(2)}
    var selected by remember{mutableIntStateOf(-1)}
    Surface(Modifier.fillMaxSize(),color=Color(0xFF10131C)){
        Column(Modifier.fillMaxSize().padding(15.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            Text("‹ رجوع",color=Color(0xFF45D6D0),modifier=Modifier.clickable(onClick=onBack))
            Row(verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){Text("رامي",color=Color.White,fontSize=28.sp);Text("Rummy · Local pass & play",color=Color.LightGray,fontSize=12.sp)}
                TextButton(onClick={state=RummyEngine.newGame(playerCount);selected=-1}){Text("جديدة")}
            }
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
                Text("اللاعبون",color=Color.White)
                (2..4).forEach{n->FilterChip(selected=playerCount==n,onClick={playerCount=n;state=RummyEngine.newGame(n);selected=-1},label={Text("$n")})}
            }
            Text("الدور: اللاعب ${state.currentPlayer+1} · ${state.message}",color=Color(0xFF45D6D0))
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                Column(Modifier.weight(1f).background(Color(0xFF1B2130),RoundedCornerShape(14.dp)).padding(12.dp)){
                    Text("المخزون: ${state.stock.size}",color=Color.White)
                    TextButton(onClick={if(!state.hasDrawn && state.phase==RummyPhase.PLAYING){state=RummyEngine.drawStock(state);selected=-1}},enabled=!state.hasDrawn && state.phase==RummyPhase.PLAYING){Text("اسحب")}
                }
                Column(Modifier.weight(1f).background(Color(0xFF1B2130),RoundedCornerShape(14.dp)).padding(12.dp)){
                    Text("المكشوف: ${state.discard.lastOrNull()?.let{rummyCardName(it)} ?: "—"}",color=Color.White)
                    TextButton(onClick={if(!state.hasDrawn && state.phase==RummyPhase.PLAYING){state=RummyEngine.drawDiscard(state);selected=-1}},enabled=!state.hasDrawn && state.phase==RummyPhase.PLAYING){Text("خذ المكشوف")}
                }
            }
            Box(Modifier.fillMaxWidth().weight(1f).background(Color(0xFF173F35),RoundedCornerShape(18.dp)).padding(12.dp),contentAlignment=Alignment.Center){
                Column(horizontalAlignment=Alignment.CenterHorizontally){
                    Text("أوراق اللاعبين",color=Color.White)
                    state.hands.forEachIndexed{idx,h->Text("لاعب ${idx+1}: ${h.size} ورقة",color=if(idx==state.currentPlayer)Color(0xFFFFD36E)else Color.LightGray)}
                    state.winner?.let { winnerIndex -> Text("الفائز: لاعب ${winnerIndex+1}",color=Color.White,fontSize=23.sp) }
                }
            }
            Text("يد اللاعب الحالي",color=Color.White)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                state.hands[state.currentPlayer].forEach{card->
                    val red=card.suit==RummySuit.HEARTS||card.suit==RummySuit.DIAMONDS
                    Button(onClick={selected=card.id},colors=ButtonDefaults.buttonColors(containerColor=if(selected==card.id)Color(0xFFFFD36E) else Color(0xFFF2EBDD),contentColor=if(red)Color(0xFFB52D3A)else Color(0xFF20232B)),contentPadding=PaddingValues(horizontal=8.dp,vertical=10.dp)){
                        Text(rummyCardName(card),fontSize=14.sp)
                    }
                }
            }
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Button(onClick={if(selected!=-1 && state.hasDrawn){state=RummyEngine.discard(state,selected);selected=-1}},enabled=selected!=-1 && state.hasDrawn,modifier=Modifier.weight(1f)){Text("ارمِ الورقة")}
                OutlinedButton(onClick={if(state.hasDrawn)state=RummyEngine.declare(state,selected);selected=-1},enabled=state.hasDrawn && selected!=-1 && state.phase==RummyPhase.PLAYING){Text("إعلان")}
            }
            if(state.phase==RummyPhase.WON)Button(onClick={state=RummyEngine.newGame(playerCount);selected=-1},modifier=Modifier.fillMaxWidth()){Text("مباراة جديدة")}
        }
    }
}
