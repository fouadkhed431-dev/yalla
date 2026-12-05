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
import com.yalla.games.trix.*

private fun trixSuit(s:TrixSuit)=when(s){TrixSuit.CLUBS->"♣";TrixSuit.DIAMONDS->"♦";TrixSuit.HEARTS->"♥";TrixSuit.SPADES->"♠"}
private fun trixRank(r:Int)=when(r){11->"J";12->"Q";13->"K";14->"A";else->r.toString()}
private fun trixContractName(c:TrixContract)=when(c){TrixContract.KING_OF_HEARTS->"ملك القلوب";TrixContract.QUEENS->"البنات";TrixContract.DIAMONDS->"الديناري";TrixContract.COLLECTIONS->"اللطوش";TrixContract.TRIX->"تريكس"}

@Composable
fun TrixScreen(onBack:()->Unit){
    var contract by remember{mutableStateOf(TrixContract.QUEENS)}
    var state by remember{mutableStateOf(TrixEngine.newGame(contract))}
    Surface(Modifier.fillMaxSize(),color=Color(0xFF10131C)){
        Column(Modifier.fillMaxSize().padding(15.dp),verticalArrangement=Arrangement.spacedBy(11.dp)){
            Text("‹ رجوع",color=Color(0xFF45D6D0),modifier=Modifier.clickable(onClick=onBack))
            Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("تريكس",color=Color.White,fontSize=28.sp);Text("Trix · 4 players · local",color=Color.LightGray,fontSize=12.sp)};TextButton(onClick={state=TrixEngine.newGame(contract)}){Text("جديدة")}}
            Text("نوع الجولة: ${trixContractName(state.contract)}",color=Color(0xFF45D6D0))
            Text(state.message,color=Color.White)
            if(state.phase==TrixPhase.ROUND_OVER){
                Text("النتائج: ${state.scores.joinToString(" · ")}",color=Color(0xFFFFD36E))
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                    TrixContract.values().forEach{c->Button(onClick={contract=c;state=TrixEngine.nextRound(state,c)},modifier=Modifier.weight(1f),contentPadding=PaddingValues(2.dp)){Text(trixContractName(c),fontSize=9.sp)}}
                }
            }else{
                Text("الدور: لاعب ${state.currentPlayer+1}",color=Color.White)
                Box(Modifier.fillMaxWidth().weight(1f).background(Color(0xFF173F35),RoundedCornerShape(18.dp)).padding(12.dp),contentAlignment=Alignment.Center){
                    Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)){
                        Text("الأوراق على الطاولة: ${if(state.contract==TrixContract.TRIX)state.tableCards.size else state.tricksWon.sum()}",color=Color.White)
                        if(state.contract==TrixContract.TRIX)TrixSuit.values().forEach{s->Text("${trixSuit(s)}: ${state.tableCards.filter{it.suit==s}.map{it.rank}.sorted().joinToString("،"){trixRank(it)}}",color=Color.White)}
                        else state.trick.forEach{Text("لاعب ${it.player+1}: ${trixRank(it.card.rank)}${trixSuit(it.card.suit)}",color=Color.White)}
                        Text("النقاط: ${state.scores.joinToString(" · ")}",color=Color(0xFFFFD36E))
                    }
                }
                Text("أوراق اللاعب الحالي",color=Color.White)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                    TrixEngine.legalCards(state).forEach{card->
                        val red=card.suit==TrixSuit.HEARTS||card.suit==TrixSuit.DIAMONDS
                        Button(onClick={state=TrixEngine.play(state,card.id)},colors=ButtonDefaults.buttonColors(containerColor=Color(0xFFF2EBDD),contentColor=if(red)Color(0xFFB52D3A)else Color(0xFF20232B)),contentPadding=PaddingValues(horizontal=8.dp,vertical=10.dp)){Text(trixRank(card.rank)+trixSuit(card.suit))}
                    }
                }
                if(state.contract==TrixContract.TRIX && TrixEngine.legalCards(state).isEmpty())OutlinedButton(onClick={state=TrixEngine.pass(state)},modifier=Modifier.fillMaxWidth()){Text("تمرير")}
            }
        }
    }
}
