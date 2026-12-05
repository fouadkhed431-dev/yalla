package com.yalla.games.tawla

import kotlin.random.Random

enum class TawlaSide { WHITE, BLACK }
data class TawlaMove(val from:Int?,val to:Int?,val die:Int)
data class TawlaState(
    val points:List<Int>,
    val whiteBar:Int=0,
    val blackBar:Int=0,
    val whiteOff:Int=0,
    val blackOff:Int=0,
    val turn:TawlaSide=TawlaSide.WHITE,
    val dice:List<Int> = emptyList(),
    val winner:TawlaSide?=null,
    val message:String="Roll the dice"
)
object TawlaEngine {
    fun newGame():TawlaState {
        val b=MutableList(24){0}
        b[0]=2;b[11]=5;b[16]=3;b[18]=5
        b[23]=-2;b[12]=-5;b[7]=-3;b[5]=-5
        return TawlaState(b)
    }
    fun roll(s:TawlaState,d1:Int,d2:Int):TawlaState {
        require(s.winner==null && s.dice.isEmpty() && d1 in 1..6 && d2 in 1..6)
        val dice=if(d1==d2)List(4){d1}else listOf(d1,d2)
        val next=s.copy(dice=dice,message="Use your dice")
        return if(legalMoves(next).isEmpty())next.copy(turn=other(s.turn),dice=emptyList(),message="No legal move · turn passed")else next
    }
    fun rollRandom(s:TawlaState,random:Random=Random.Default)=roll(s,random.nextInt(1,7),random.nextInt(1,7))
    fun legalMoves(s:TawlaState):List<TawlaMove> {
        if(s.winner!=null || s.dice.isEmpty())return emptyList()
        val white=s.turn==TawlaSide.WHITE
        val bar=if(white)s.whiteBar else s.blackBar
        val moves=mutableListOf<TawlaMove>()
        for(die in s.dice.distinct()){
            if(bar>0){
                val to=if(white)24-die else die-1
                if(to in 0..23 && !blocked(s,to))moves+=TawlaMove(null,to,die)
            }else{
                for(from in 0..23){
                    val count=s.points[from]
                    if(if(white)count<=0 else count>=0)continue
                    val to=from+(if(white)die else -die)
                    if(to in 0..23){if(!blocked(s,to))moves+=TawlaMove(from,to,die)}
                    else if(canBearOff(s,from,die))moves+=TawlaMove(from,null,die)
                }
            }
        }
        return moves.distinctBy{Triple(it.from,it.to,it.die)}
    }
    private fun blocked(s:TawlaState,to:Int)=if(s.turn==TawlaSide.WHITE)s.points[to]<=-2 else s.points[to]>=2
    private fun canBearOff(s:TawlaState,from:Int,die:Int):Boolean {
        val white=s.turn==TawlaSide.WHITE
        if(white){
            if(s.whiteBar>0 || s.points.take(18).any{it>0})return false
            val distance=24-from
            return die==distance || (die>distance && (18 until from).none{s.points[it]>0})
        }else{
            if(s.blackBar>0 || s.points.drop(6).any{it<0})return false
            val distance=from+1
            return die==distance || (die>distance && (from+1..5).none{s.points[it]<0})
        }
    }
    fun play(s:TawlaState,move:TawlaMove):TawlaState {
        require(move in legalMoves(s)){"Illegal backgammon move"}
        val b=s.points.toMutableList();var wb=s.whiteBar;var bb=s.blackBar;var wo=s.whiteOff;var bo=s.blackOff
        val white=s.turn==TawlaSide.WHITE
        if(move.from==null){if(white)wb-- else bb--}else b[move.from]=b[move.from]-(if(white)1 else -1)
        if(move.to==null){if(white)wo++ else bo++}else{
            if(white && b[move.to]==-1){b[move.to]=0;bb++}
            if(!white && b[move.to]==1){b[move.to]=0;wb++}
            b[move.to]=b[move.to]+(if(white)1 else -1)
        }
        val remaining=s.dice.toMutableList().also{it.remove(move.die)}
        val winner=if(wo==15)TawlaSide.WHITE else if(bo==15)TawlaSide.BLACK else null
        val next=s.copy(points=b,whiteBar=wb,blackBar=bb,whiteOff=wo,blackOff=bo,dice=remaining,winner=winner)
        if(winner!=null)return next.copy(message="${winner.name} wins!")
        if(remaining.isEmpty() || legalMoves(next).isEmpty())return next.copy(turn=other(s.turn),dice=emptyList(),message="Turn complete · ${other(s.turn).name} to roll")
        return next.copy(message="Continue using your dice")
    }
    private fun other(side:TawlaSide)=if(side==TawlaSide.WHITE)TawlaSide.BLACK else TawlaSide.WHITE
}
