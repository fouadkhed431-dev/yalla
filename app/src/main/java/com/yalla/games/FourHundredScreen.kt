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
import com.yalla.games.fourhundred.*

private fun fourSuit(s:FourHundredSuit)=when(s){FourHundredSuit.CLUBS->"♣";FourHundredSuit.DIAMONDS->"♦";FourHundredSuit.HEARTS->"♥";FourHundredSuit.SPADES->"♠"}
private fun fourRank(r:Int)=when(r){11->"J";12->"Q";13->"K";14->"A";else->r.toString()}

@Composable
fun FourHundredScreen(onBack:()->Unit){
    var state by remember{mutableStateOf(FourHundredEngine.newGame())}
    Surface(Modifier.fillMaxSize(),color=Color(0xFF10131C)){
        Column(Modifier.fillMaxSize().padding(15.dp),verticalArrangement=Arrangement.spacedBy(11.dp)){
            Text("‹ رجوع",color=Color(0xFF45D6D0),modifier=Modifier.clickable(onClick=onBack))
            Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("أربعمية",color=Color.White,fontSize=28.sp);Text("400 · Hearts are trump · 4 players",color=Color.LightGray,fontSize=11.sp)};TextButton(onClick={state=FourHundredEngine.newGame()}){Text("جديدة")}}
            Text(state.message,color=Color(0xFF45D6D0))
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){state.scores.forEachIndexed{i,v->Text("P${i+1}: $v",color=Color.White,fontSize=12.sp)}}
            Text("الدور: لاعب ${state.currentPlayer+1} · الفريق ${state.currentPlayer%2+1}",color=Color.White)
            if(state.phase==FourHundredPhase.BIDDING){
                Text("أقل مزايدة لك: ${FourHundredEngine.minimumBid(state.scores[state.currentPlayer])}",color=Color(0xFFFFD36E))
                Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
                    (2..13 step 6).forEach{start->Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        (start..minOf(start+5,13)).forEach{v->Button(onClick={state=FourHundredEngine.bid(state,state.currentPlayer,v)},enabled=v>=FourHundredEngine.minimumBid(state.scores[state.currentPlayer]),modifier=Modifier.weight(1f),contentPadding=PaddingValues(0.dp)){Text("$v")}}
                    }}
                }
            }
            Box(Modifier.fillMaxWidth().weight(1f).background(Color(0xFF173F35),RoundedCornerShape(18.dp)).padding(12.dp),contentAlignment=Alignment.Center){
                Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(9.dp)){
                    Text("القلوب ♡ هي الحكم دائمًا",color=Color.White)
                    Text("المزايدات: ${state.bids.joinToString(" · "){it?.toString()?: "—"}}",color=Color.White)
                    state.trick.forEach{Text("لاعب ${it.player+1}: ${fourRank(it.card.rank)}${fourSuit(it.card.suit)}",color=Color.White)}
                    Text("الأكلات: ${state.tricksWon.joinToString(" · ")}",color=Color(0xFFFFD36E))
                    state.winnerTeam?.let{Text("الفائز: الفريق ${it+1}",color=Color.White,fontSize=22.sp)}
                }
            }
            if(state.phase==FourHundredPhase.PLAYING){
                Text("أوراق اللاعب الحالي",color=Color.White)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                    FourHundredEngine.legalCards(state).forEach{card->
                        val red=card.suit==FourHundredSuit.HEARTS||card.suit==FourHundredSuit.DIAMONDS
                        Button(onClick={state=FourHundredEngine.play(state,state.currentPlayer,card.id)},colors=ButtonDefaults.buttonColors(containerColor=Color(0xFFF2EBDD),contentColor=if(red)Color(0xFFB52D3A)else Color(0xFF20232B)),contentPadding=PaddingValues(horizontal=8.dp,vertical=10.dp)){Text(fourRank(card.rank)+fourSuit(card.suit))}
                    }
                }
            }
            if(state.phase==FourHundredPhase.ROUND_OVER)Button(onClick={state=FourHundredEngine.nextRound(state)},modifier=Modifier.fillMaxWidth()){Text("الجولة التالية")}
            if(state.phase==FourHundredPhase.GAME_OVER)Button(onClick={state=FourHundredEngine.newGame()},modifier=Modifier.fillMaxWidth()){Text("مباراة جديدة")}
        }
    }
}
