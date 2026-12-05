package com.yalla.games.estimation

import kotlin.random.Random

enum class EstSuit { CLUBS, DIAMONDS, HEARTS, SPADES }
data class EstCard(val suit:EstSuit,val rank:Int,val id:Int)
data class EstPlayed(val player:Int,val card:EstCard)
enum class EstPhase { BIDDING, PLAYING, ROUND_OVER }
data class EstState(
    val hands:List<List<EstCard>>,
    val currentPlayer:Int=0,
    val bids:List<Int?> = listOf(null,null,null,null),
    val trick:List<EstPlayed> = emptyList(),
    val tricks:List<Int> = listOf(0,0,0,0),
    val scores:List<Int> = listOf(0,0,0,0),
    val phase:EstPhase=EstPhase.BIDDING,
    val message:String="Place your estimate"
)
object EstimationEngine {
    fun newGame(seed:Int?=null):EstState {
        val deck=buildList{var id=0;EstSuit.values().forEach{s->for(r in 2..14)add(EstCard(s,r,id++))}}
            .let{if(seed==null)it.shuffled()else it.shuffled(Random(seed))}
        return EstState(List(4){p->deck.drop(p*13).take(13)})
    }
    fun bid(s:EstState,player:Int,value:Int):EstState {
        require(s.phase==EstPhase.BIDDING && player==s.currentPlayer && value in 0..13)
        val bids=s.bids.toMutableList();bids[player]=value
        val next=player+1
        return if(next==4)s.copy(bids=bids,currentPlayer=0,phase=EstPhase.PLAYING,message="All bids placed · Player 1 leads")
        else s.copy(bids=bids,currentPlayer=next,message="Player ${next+1}, place your estimate")
    }
    fun legalCards(s:EstState):List<EstCard> {
        if(s.phase!=EstPhase.PLAYING)return emptyList()
        val hand=s.hands[s.currentPlayer]
        val lead=s.trick.firstOrNull()?.card?.suit ?: return hand
        val follow=hand.filter{it.suit==lead}
        return if(follow.isNotEmpty())follow else hand
    }
    fun play(s:EstState,player:Int,cardId:Int):EstState {
        require(s.phase==EstPhase.PLAYING && player==s.currentPlayer)
        val card=s.hands[player].firstOrNull{it.id==cardId}?:error("Card not in hand")
        require(legalCards(s).any{it.id==cardId}){"Must follow suit"}
        val hands=s.hands.toMutableList();hands[player]=hands[player].filterNot{it.id==cardId}
        val trick=s.trick+EstPlayed(player,card)
        if(trick.size<4)return s.copy(hands=hands,trick=trick,currentPlayer=(player+1)%4)
        val lead=trick.first().card.suit
        val winner=trick.filter{it.card.suit==lead}.maxBy{it.card.rank}.player
        val tricks=s.tricks.toMutableList();tricks[winner]++
        if(tricks.sum()==13){
            val scores=s.scores.mapIndexed{i,score->score+if(tricks[i]==s.bids[i])10+tricks[i] else -kotlin.math.abs(tricks[i]-s.bids[i]!!)}
            return s.copy(hands=hands,trick=trick,tricks=tricks,scores=scores,phase=EstPhase.ROUND_OVER,message="Round complete · exact bids score bonus")
        }
        return s.copy(hands=hands,trick=emptyList(),tricks=tricks,currentPlayer=winner,message="Player ${winner+1} won the trick")
    }
    fun nextRound(s:EstState):EstState { require(s.phase==EstPhase.ROUND_OVER); return newGame().copy(scores=s.scores) }
}
