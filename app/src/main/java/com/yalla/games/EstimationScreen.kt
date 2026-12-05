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

private fun estSuit(s:EstSuit)=when(s){EstSuit.CLUBS->"♣";EstSuit.DIAMONDS->"♦";EstSuit.HEARTS->"♥";EstSuit.SPADES->"♠"}
private fun estRank(r:Int)=when(r){11->"J";12->"Q";13->"K";14->"A";else->r.toString()}

@Composable
fun EstimationScreen(onBack:()->Unit){
    var state by remember{mutableStateOf(EstimationEngine.newGame())}
    Surface(Modifier.fillMaxSize(),color=Color(0xFF10131C)){
        Column(Modifier.fillMaxSize().padding(15.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            Text("‹ رجوع",color=Color(0xFF45D6D0),modifier=Modifier.clickable(onClick=onBack))
            Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("استيميشن",color=Color.White,fontSize=28.sp);Text("Estimation · 4 players",color=Color.LightGray,fontSize=12.sp)};TextButton(onClick={state=EstimationEngine.newGame()}){Text("جديدة")}}
            Text(state.message,color=Color(0xFF45D6D0))
            Text("الدور: اللاعب ${state.currentPlayer+1}",color=Color.White)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){state.scores.forEachIndexed{i,v->Text("P${i+1}: $v",color=Color.White,fontSize=12.sp)}}
            if(state.phase==EstPhase.BIDDING){
                Text("توقع عدد اللمّات",color=Color.White)
                Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
                    (0..13 step 7).forEach{start->
                        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            (start..minOf(start+6,13)).forEach{v->Button(onClick={state=EstimationEngine.bid(state,state.currentPlayer,v)},modifier=Modifier.weight(1f),contentPadding=PaddingValues(0.dp)){Text("$v")}}
                        }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().weight(1f).background(Color(0xFF173F35),RoundedCornerShape(18.dp)).padding(12.dp),contentAlignment=Alignment.Center){
                Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text("المزايدات: ${state.bids.joinToString(" · "){it?.toString()?: "—"}}",color=Color.White)
                    state.trick.forEach{Text("لاعب ${it.player+1}: ${estRank(it.card.rank)}${estSuit(it.card.suit)}",color=Color.White)}
                    Text("اللمّات: ${state.tricks.joinToString(" · ")}",color=Color(0xFFFFD36E))
                }
            }
            if(state.phase==EstPhase.PLAYING){
                Text("أوراق اللاعب الحالي",color=Color.White)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                    EstimationEngine.legalCards(state).forEach{card->
                        val red=card.suit==EstSuit.HEARTS||card.suit==EstSuit.DIAMONDS
                        Button(onClick={state=EstimationEngine.play(state,state.currentPlayer,card.id)},colors=ButtonDefaults.buttonColors(containerColor=Color(0xFFF2EBDD),contentColor=if(red)Color(0xFFB52D3A)else Color(0xFF20232B)),contentPadding=PaddingValues(horizontal=9.dp,vertical=12.dp)){Text(estRank(card.rank)+estSuit(card.suit))}
                    }
                }
            }
            if(state.phase==EstPhase.ROUND_OVER)Button(onClick={state=EstimationEngine.nextRound(state)},modifier=Modifier.fillMaxWidth()){Text("الجولة التالية")}
        }
    }
}
