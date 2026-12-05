package com.yalla.games.trix

import kotlin.random.Random

enum class TrixSuit { CLUBS, DIAMONDS, HEARTS, SPADES }
data class TrixCard(val suit:TrixSuit,val rank:Int,val id:Int)
enum class TrixContract { KING_OF_HEARTS, QUEENS, DIAMONDS, COLLECTIONS, TRIX }
enum class TrixPhase { PLAYING, ROUND_OVER }
data class TrixPlayed(val player:Int,val card:TrixCard)
data class TrixState(
    val hands:List<List<TrixCard>>,
    val contract:TrixContract,
    val currentPlayer:Int=0,
    val trick:List<TrixPlayed> = emptyList(),
    val tableCards:Set<Int> = emptySet(),
    val tricksWon:List<Int> = listOf(0,0,0,0),
    val scores:List<Int> = listOf(0,0,0,0),
    val finishOrder:List<Int> = emptyList(),
    val phase:TrixPhase=TrixPhase.PLAYING,
    val message:String="Your turn"
)
object TrixEngine {
    fun newGame(contract:TrixContract= TrixContract.QUEENS,seed:Int?=null,scores:List<Int> = listOf(0,0,0,0)):TrixState {
        val deck=buildList{var id=0;TrixSuit.values().forEach{s->for(r in 2..14)add(TrixCard(s,r,id++))}}
            .let{if(seed==null)it.shuffled()else it.shuffled(Random(seed))}
        return TrixState(List(4){p->deck.drop(p*13).take(13)},contract,scores=scores)
    }
    fun legalCards(s:TrixState):List<TrixCard> {
        if(s.phase!=TrixPhase.PLAYING)return emptyList()
        val hand=s.hands[s.currentPlayer]
        if(s.contract==TrixContract.TRIX){
            return hand.filter{card->
                if(card.id in s.tableCards)false
                else {
                    val played=s.tableCards.mapNotNull{id->allCards(s).firstOrNull{it.id==id}}
                    val suitRanks=played.filter{it.suit==card.suit}.map{it.rank}
                    if(suitRanks.isEmpty())card.rank==11
                    else card.rank==suitRanks.maxOrNull()!!+1 || card.rank==suitRanks.minOrNull()!!-1
                }
            }
        }
        val lead=s.trick.firstOrNull()?.card?.suit ?: return hand
        val follow=hand.filter{it.suit==lead}
        return if(follow.isNotEmpty())follow else hand
    }
    private fun allCards(s:TrixState):List<TrixCard> = s.hands.flatten()+s.trick.map{it.card}
    fun play(s:TrixState,cardId:Int):TrixState {
        require(s.phase==TrixPhase.PLAYING)
        val card=s.hands[s.currentPlayer].firstOrNull{it.id==cardId}?:error("Card not in hand")
        require(legalCards(s).any{it.id==cardId}){"Illegal Trix play"}
        val hands=s.hands.toMutableList();hands[s.currentPlayer]=hands[s.currentPlayer].filterNot{it.id==cardId}
        if(s.contract==TrixContract.TRIX){
            val table=s.tableCards+card.id
            val order=if(hands[s.currentPlayer].isEmpty())s.finishOrder+s.currentPlayer else s.finishOrder
            val scores=s.scores.toMutableList()
            if(order.size> s.finishOrder.size)scores[s.currentPlayer]+=listOf(200,150,100,50)[(order.size-1).coerceIn(0,3)]
            if(order.size==4)return s.copy(hands=hands,tableCards=table,finishOrder=order,scores=scores,phase=TrixPhase.ROUND_OVER,message="Trix sequence complete")
            val next=nextActive((s.currentPlayer+1)%4,hands)
            return s.copy(hands=hands,tableCards=table,finishOrder=order,scores=scores,currentPlayer=next,message="Player ${next+1}'s turn")
        }
        val trick=s.trick+TrixPlayed(s.currentPlayer,card)
        if(trick.size<4)return s.copy(hands=hands,trick=trick,currentPlayer=(s.currentPlayer+1)%4)
        val lead=trick.first().card.suit
        val winner=trick.filter{it.card.suit==lead}.maxBy{it.card.rank}.player
        val scores=s.scores.toMutableList()
        val penalty=when(s.contract){
            TrixContract.KING_OF_HEARTS->if(trick.any{it.card.suit==TrixSuit.HEARTS && it.card.rank==13})75 else 0
            TrixContract.QUEENS->trick.count{it.card.rank==12}*25
            TrixContract.DIAMONDS->trick.count{it.card.suit==TrixSuit.DIAMONDS}*10
            TrixContract.COLLECTIONS->15
            else->0
        }
        scores[winner]-=penalty
        val won=s.tricksWon.toMutableList();won[winner]++
        val finished=won.sum()==13
        return s.copy(hands=hands,trick=emptyList(),tricksWon=won,scores=scores,currentPlayer=winner,
            phase=if(finished)TrixPhase.ROUND_OVER else TrixPhase.PLAYING,
            message=if(finished)"Contract complete" else "Player ${winner+1} won the trick")
    }
    fun pass(s:TrixState):TrixState {
        require(s.contract==TrixContract.TRIX && s.phase==TrixPhase.PLAYING && legalCards(s).isEmpty())
        val next=nextActive((s.currentPlayer+1)%4,s.hands)
        return s.copy(currentPlayer=next,message="Player ${next+1}'s turn")
    }
    fun nextRound(s:TrixState,contract:TrixContract):TrixState {
        require(s.phase==TrixPhase.ROUND_OVER)
        return newGame(contract,scores=s.scores)
    }
    private fun nextActive(start:Int,hands:List<List<TrixCard>>):Int {
        for(offset in 0..3){val p=(start+offset)%4;if(hands[p].isNotEmpty())return p}
        return start
    }
}
