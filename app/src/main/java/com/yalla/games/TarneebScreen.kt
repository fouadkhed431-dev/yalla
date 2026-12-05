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
import com.yalla.games.tarneeb.*

private fun suitLabel(s:TarneebSuit)=when(s){TarneebSuit.CLUBS->"♣";TarneebSuit.DIAMONDS->"♦";TarneebSuit.HEARTS->"♥";TarneebSuit.SPADES->"♠"}
private fun rankLabel(r:Int)=when(r){11->"J";12->"Q";13->"K";14->"A";else->r.toString()}

@Composable
fun TarneebScreen(onBack:()->Unit, onOnline:()->Unit = {}){
    var state by remember{mutableStateOf(TarneebEngine.newGame())}
    Surface(Modifier.fillMaxSize(),color=Color(0xFF10131C)){
        Column(Modifier.fillMaxSize().padding(15.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            Text("‹ رجوع",color=Color(0xFF45D6D0),modifier=Modifier.clickable(onClick=onBack))
            Row(verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){Text("طرنيب",color=Color.White,fontSize=28.sp);Text("Tarneeb · 4 players · local",color=Color.LightGray,fontSize=12.sp)}
                TextButton(onClick=onOnline){Text("أونلاين")}\n                TextButton(onClick={state=TarneebEngine.newGame()}){Text("جديدة")}
            }
            Text(state.message,color=Color(0xFF45D6D0))
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){
                Text("فريق 1: ${state.scores[0]}",color=Color.White)
                Text("فريق 2: ${state.scores[1]}",color=Color.White)
            }
            Text("الدور: اللاعب ${state.currentPlayer+1}",color=Color.White)
            if(state.phase==TarneebPhase.BIDDING){
                Text("المزايدة",color=Color.White)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                    val highestBid=state.bids.filterNotNull().maxOrNull()?:6
                    (7..13).forEach{v->Button(onClick={state=TarneebEngine.bid(state,state.currentPlayer,v)},enabled=v>highestBid,modifier=Modifier.weight(1f),contentPadding=PaddingValues(0.dp)){Text("$v")}}
                }
                OutlinedButton(onClick={state=TarneebEngine.bid(state,state.currentPlayer,null)},modifier=Modifier.fillMaxWidth()){Text("تمرير")}
            }
            if(state.phase==TarneebPhase.PLAYING && state.trump==null){
                Text("الفريق صاحب المزايدة: ${state.contractTeam?.plus(1)} · العقد ${state.contract}",color=Color.White)
                Text("اختيار الحكم",color=Color.White)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    TarneebSuit.values().forEach{s->Button(onClick={state=TarneebEngine.chooseTrump(state,state.currentPlayer,s)},modifier=Modifier.weight(1f)){Text(suitLabel(s))}}
                }
            }
            Box(Modifier.fillMaxWidth().weight(1f).background(Color(0xFF173F35),RoundedCornerShape(18.dp)).padding(12.dp),contentAlignment=Alignment.Center){
                Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)){
                    Text("الحكم: ${state.trump?.let{ suitLabel(it) } ?: "لم يحدد"}",color=Color.White)
                    Text("العقد: ${state.contract}",color=Color.White)
                    state.trick.forEach{p->Text("لاعب ${p.player+1}: ${rankLabel(p.card.rank)}${suitLabel(p.card.suit)}",color=Color.White)}
                    if(state.tricksWon.sum()>0)Text("اللمّات: ${state.tricksWon.joinToString(" · ")}",color=Color(0xFFFFD36E))
                }
            }
            if(state.phase==TarneebPhase.PLAYING && state.trump!=null){
                Text("أوراق اللاعب الحالي",color=Color.White)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    TarneebEngine.legalCards(state).forEach{card->
                        val red=card.suit==TarneebSuit.HEARTS || card.suit==TarneebSuit.DIAMONDS
                        Button(onClick={state=TarneebEngine.play(state,state.currentPlayer,card.id)},
                            colors=ButtonDefaults.buttonColors(containerColor=Color(0xFFF2EBDD),contentColor=if(red)Color(0xFFB52D3A) else Color(0xFF20232B)),
                            contentPadding=PaddingValues(horizontal=10.dp,vertical=12.dp)){
                            Text(rankLabel(card.rank)+suitLabel(card.suit),fontSize=15.sp)
                        }
                    }
                }
            }
            if(state.phase==TarneebPhase.ROUND_OVER)Button(onClick={state=TarneebEngine.nextRound(state)},modifier=Modifier.fillMaxWidth()){Text("الجولة التالية")}
            if(state.phase==TarneebPhase.GAME_OVER)Button(onClick={state=TarneebEngine.newGame()},modifier=Modifier.fillMaxWidth()){Text("مباراة جديدة")}
            Text("اللعب على نفس الجهاز بالتناوب بين اللاعبين الأربعة.",color=Color.LightGray,fontSize=11.sp)
        }
    }
}
