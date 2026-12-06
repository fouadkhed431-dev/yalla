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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yalla.games.tawla.*

@Composable
fun TawlaScreen(onBack:()->Unit){
    var state by remember{mutableStateOf(TawlaEngine.newGame())}
    val moves=remember(state){TawlaEngine.legalMoves(state)}
    Surface(Modifier.fillMaxSize(),color=Color(0xFF10131C)){
        Column(Modifier.fillMaxSize().padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Text("‹ رجوع",color=Color(0xFF45D6D0),modifier=Modifier.clickable(onClick=onBack))
            Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("طاولة",color=Color.White,fontSize=28.sp);Text("Backgammon · Local",color=Color.LightGray,fontSize=12.sp)};TextButton(onClick={state=TawlaEngine.newGame()}){Text("جديدة")}}
            Text(state.message,color=Color(0xFF45D6D0))
            Text("الدور: ${if(state.turn==TawlaSide.WHITE)"الأبيض" else "الأسود"}",color=Color.White)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                Text("النرد: ${if(state.dice.isEmpty())"—" else state.dice.joinToString(" · ")}",color=Color(0xFFFFD36E))
                Text("خارج: أبيض ${state.whiteOff} · أسود ${state.blackOff}",color=Color.White,fontSize=12.sp)
            }
            Column(Modifier.fillMaxWidth().weight(1f).background(Color(0xFF173F35),RoundedCornerShape(18.dp)).padding(8.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                for(row in 0..3){
                    Row(Modifier.weight(1f),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                        for(col in 0..5){
                            val index=when(row){0->23-col;1->17-col;2->col;else->6+col}
                            val count=state.points[index]
                            val side=if(count>0)TawlaSide.WHITE else TawlaSide.BLACK
                            Box(Modifier.weight(1f).fillMaxHeight().background(if((row+col)%2==0)Color(0xFFB88C61)else Color(0xFF6D4937),RoundedCornerShape(7.dp)),contentAlignment=Alignment.Center){
                                Column(horizontalAlignment=Alignment.CenterHorizontally){
                                    Text((index+1).toString(),color=Color.White,fontSize=10.sp)
                                    Text(if(count==0)"·" else "${if(count>0)"⚪" else "⚫"} ${kotlin.math.abs(count)}",color=if(count>0)Color.White else Color(0xFF10131C),fontSize=14.sp)
                                }
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){
                Text("على الحاجز: أبيض ${state.whiteBar}",color=Color.White,fontSize=12.sp)
                Text("أسود ${state.blackBar}",color=Color.White,fontSize=12.sp)
            }
            if(state.dice.isEmpty() && state.winner==null)Button(onClick={state=TawlaEngine.rollRandom(state)},modifier=Modifier.fillMaxWidth()){Text("ارمِ النرد")}
            if(moves.isNotEmpty()){
                Text("الحركات المتاحة",color=Color.White)
                Column(Modifier.fillMaxWidth().heightIn(max=150.dp)){
                    moves.forEach{m->TextButton(onClick={state=TawlaEngine.play(state,m)},modifier=Modifier.fillMaxWidth()){
                        Text("${m.from?.plus(1)?.toString()?: "من الحاجز"}  →  ${m.to?.plus(1)?.toString()?: "إخراج"}  (النرد ${m.die})",color=Color.White)
                    }}
                }
            }
            state.winner?.let{winner->Button(onClick={state=TawlaEngine.newGame()},modifier=Modifier.fillMaxWidth()){Text("الفائز: $winner · مباراة جديدة")}}
        }
    }
}
