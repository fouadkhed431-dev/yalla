package com.yalla.games.fortyone

import kotlin.random.Random

enum class FortyOneSuit { CLUBS, DIAMONDS, HEARTS, SPADES }
data class FortyOneCard(val suit:FortyOneSuit,val rank:Int,val id:Int)
enum class FortyOnePhase { PLAYING, ROUND_OVER }
data class FortyOneState(
    val hands:List<List<FortyOneCard>>,
    val stock:List<FortyOneCard>,
    val discard:List<FortyOneCard>,
    val currentPlayer:Int=0,
    val hasDrawn:Boolean=false,
    val phase:FortyOnePhase=FortyOnePhase.PLAYING,
    val scores:List<Int> = emptyList(),
    val winner:Int?=null,
    val message:String="Draw a card"
)
object FortyOneEngine {
    fun newGame(playerCount:Int=4,seed:Int?=null):FortyOneState {
        require(playerCount in 2..4)
        val deck=buildList{var id=0;FortyOneSuit.values().forEach{s->for(r in 1..13)add(FortyOneCard(s,r,id++))}}
            .let{if(seed==null)it.shuffled()else it.shuffled(Random(seed))}
        val hands=List(playerCount){p->deck.drop(p*4).take(4)}
        val rest=deck.drop(playerCount*4)
        return FortyOneState(hands,rest.drop(1),listOf(rest.first()))
    }
    fun cardValue(rank:Int)=when(rank){1->11;11,12,13->10;else->rank}
    fun score(hand:List<FortyOneCard>):Int=FortyOneSuit.values().maxOf{s->hand.filter{it.suit==s}.sumOf{cardValue(it.rank)}}
    fun drawStock(s:FortyOneState):FortyOneState {
        require(s.phase==FortyOnePhase.PLAYING && !s.hasDrawn && s.stock.isNotEmpty())
        return s.copy(hands=s.hands.toMutableList().also{it[s.currentPlayer]=it[s.currentPlayer]+s.stock.first()},stock=s.stock.drop(1),hasDrawn=true,message="Discard one card")
    }
    fun drawDiscard(s:FortyOneState):FortyOneState {
        require(s.phase==FortyOnePhase.PLAYING && !s.hasDrawn && s.discard.isNotEmpty())
        val card=s.discard.last()
        return s.copy(hands=s.hands.toMutableList().also{it[s.currentPlayer]=it[s.currentPlayer]+card},discard=s.discard.dropLast(1),hasDrawn=true,message="Discard one card")
    }
    fun discard(s:FortyOneState,id:Int):FortyOneState {
        require(s.phase==FortyOnePhase.PLAYING && s.hasDrawn)
        val hand=s.hands[s.currentPlayer];val card=hand.firstOrNull{it.id==id}?:error("Card not in hand")
        val hands=s.hands.toMutableList();hands[s.currentPlayer]=hand.filterNot{it.id==id}
        val next=s.copy(hands=hands,discard=s.discard+card,currentPlayer=(s.currentPlayer+1)%s.hands.size,hasDrawn=false,message="Player ${(s.currentPlayer+1)%s.hands.size+1}'s turn")
        return if(score(hands[s.currentPlayer])==41) finish(next) else next
    }
    fun knock(s:FortyOneState):FortyOneState {
        require(s.phase==FortyOnePhase.PLAYING && !s.hasDrawn)
        return finish(s.copy(message="Player ${s.currentPlayer+1} knocked"))
    }
    private fun finish(s:FortyOneState):FortyOneState {
        val scores=s.hands.map(::score)
        val high=scores.maxOrNull()?:0
        val winners=scores.indices.filter{scores[it]==high}
        return s.copy(phase=FortyOnePhase.ROUND_OVER,scores=scores,winner=if(winners.size==1)winners.single()else null,
            message=if(winners.size==1)"Player ${winners.single()+1} wins with $high" else "Tie at $high points")
    }
}
