package com.yalla.games

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yalla.games.ludo.*
import kotlin.random.Random

private fun ludoColor(c:LudoColor)=when(c){
    LudoColor.RED->Color(0xFFE65A5A);LudoColor.GREEN->Color(0xFF39A978)
    LudoColor.YELLOW->Color(0xFFE6C64C);LudoColor.BLUE->Color(0xFF4A91E2)
}

@Composable
fun LudoScreen(onBack:()->Unit){
    var state by remember{mutableStateOf(LudoEngine.newGame(4))}
    var playerCount by remember{mutableIntStateOf(4)}
    Surface(Modifier.fillMaxSize(),color=Color(0xFF10131C)){
        Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(13.dp)){
            Text("‹ رجوع",color=Color(0xFF45D6D0),modifier=Modifier.clickable(onClick=onBack))
            Row(verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){Text("لودو",color=Color.White,fontSize=28.sp);Text("Ludo · Local pass & play",color=Color.LightGray,fontSize=12.sp)}
                TextButton(onClick={state=LudoEngine.newGame(playerCount)}){Text("لعبة جديدة")}
            }
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Text("عدد اللاعبين",color=Color.White)
                (2..4).forEach{n->FilterChip(selected=playerCount==n,onClick={playerCount=n;state=LudoEngine.newGame(n)},label={Text("$n")})}
            }
            Text(state.message,color=Color(0xFF45D6D0))
            Column(Modifier.fillMaxWidth().weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)){
                state.players.forEachIndexed{pi,p->
                    Row(Modifier.fillMaxWidth().background(Color(0xFF1B2130),RoundedCornerShape(14.dp)).padding(12.dp),verticalAlignment=Alignment.CenterVertically){
                        Box(Modifier.size(13.dp).background(ludoColor(p.color),CircleShape))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)){
                            Text(p.name,color=if(pi==state.currentPlayer)Color.White else Color.LightGray)
                            Text(p.tokens.joinToString("   "){t->when(t.progress){-1->"🏠";58->"✓";else->"● ${t.progress}"}},color=Color.LightGray,fontSize=12.sp)
                        }
                        if(pi==state.currentPlayer)Text("دورك",color=Color(0xFF45D6D0))
                    }
                }
            }
            Box(Modifier.fillMaxWidth().background(Color(0xFF1B2130),RoundedCornerShape(20.dp)).padding(16.dp),contentAlignment=Alignment.Center){
                Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)){
                    Text(state.dice?.toString() ?: "🎲",fontSize=38.sp,color=Color.White)
                    Text("اللاعب الحالي: ${state.players[state.currentPlayer].name}",color=Color.White)
                    if(state.dice==null)Button(onClick={state=LudoEngine.rollRandom(state)},enabled=state.winner==null){Text("ارمِ النرد")}
                    else if(LudoEngine.legalMoves(state).isEmpty())Button(onClick={state=LudoEngine.skipTurn(state)}){Text("لا توجد حركة — تخطَّ الدور")}
                    else Text("اختر رقم القطعة لتحريكها",color=Color.LightGray)
                }
            }
            if(state.dice!=null && LudoEngine.legalMoves(state).isNotEmpty()){
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    LudoEngine.legalMoves(state).forEach{move->
                        Button(onClick={state=LudoEngine.move(state,move.tokenIndex)},modifier=Modifier.weight(1f)){
                            Text("قطعة ${move.tokenIndex+1}")
                        }
                    }
                }
            }
            if(state.winner!=null)Button(onClick={state=LudoEngine.newGame(playerCount)},modifier=Modifier.fillMaxWidth()){Text("العب مرة أخرى")}
        }
    }
}
