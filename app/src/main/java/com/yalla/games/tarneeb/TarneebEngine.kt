package com.yalla.games.tarneeb

import kotlin.random.Random

enum class TarneebSuit { CLUBS, DIAMONDS, HEARTS, SPADES }
data class TarneebCard(val suit:TarneebSuit,val rank:Int,val id:Int) {
    init { require(rank in 2..14) }
}
data class PlayedTarneebCard(val player:Int,val card:TarneebCard)
enum class TarneebPhase { BIDDING, PLAYING, ROUND_OVER, GAME_OVER }
data class TarneebState(
    val hands:List<List<TarneebCard>>,
    val dealer:Int=0,
    val currentPlayer:Int=1,
    val bids:List<Int?> = listOf(null,null,null,null),
    val bidPassed:Set<Int> = emptySet(),
    val contractTeam:Int?=null,
    val contract:Int=0,
    val trump:TarneebSuit?=null,
    val trick:List<PlayedTarneebCard> = emptyList(),
    val tricksWon:List<Int> = listOf(0,0,0,0),
    val scores:List<Int> = listOf(0,0),
    val phase:TarneebPhase=TarneebPhase.BIDDING,
    val winner:Int?=null,
    val message:String="Place your bid"
)
object TarneebEngine {
    fun newGame(seed:Int?=null,dealer:Int=0):TarneebState {
        require(dealer in 0..3)
        val deck=buildList { var id=0;TarneebSuit.values().forEach{s->for(r in 2..14)add(TarneebCard(s,r,id++))} }
            .let { if(seed==null)it.shuffled() else it.shuffled(Random(seed)) }
        val hands=List(4){p->deck.drop(p*13).take(13)}
        return TarneebState(hands=hands,dealer=dealer,currentPlayer=(dealer+1)%4)
    }
    fun bid(s:TarneebState,player:Int,value:Int?):TarneebState {
        require(s.phase==TarneebPhase.BIDDING && player==s.currentPlayer)
        require(value==null || value in 7..13)
        require(value==null || value>(s.bids.filterNotNull().maxOrNull()?:6))
        val bids=s.bids.toMutableList();bids[player]=value
        val passed=s.bidPassed+(if(value==null)setOf(player)else emptySet())
        val next=(player+1)%4
        val active=(0..3).filter{it !in passed}
        val high=bids.withIndex().filter{it.value!=null}.maxByOrNull{it.value!!}
        if(active.isEmpty()) return newGame(dealer=(s.dealer+1)%4).copy(scores=s.scores,message="All players passed · dealer rotates · new deal")
        if(active.size==1 && high!=null) return s.copy(bids=bids,bidPassed=passed,currentPlayer=active.single(),
            contractTeam=high.index%2,contract=high.value!!,phase=TarneebPhase.PLAYING,
            message="Team ${high.index%2+1} won the bid · choose trump")
        return s.copy(bids=bids,bidPassed=passed,currentPlayer=next,message=if(value==null)"Player ${player+1} passed" else "Player ${player+1} bid $value")
    }
    fun chooseTrump(s:TarneebState,player:Int,suit:TarneebSuit):TarneebState {
        require(s.phase==TarneebPhase.PLAYING && s.contractTeam==player%2 && s.trump==null)
        return s.copy(trump=suit,currentPlayer=(s.dealer+1)%4,message="Trump: $suit · Player ${(s.dealer+1)%4+1} leads")
    }
    fun legalCards(s:TarneebState,player:Int=s.currentPlayer):List<TarneebCard> {
        if(s.phase!=TarneebPhase.PLAYING || s.trump==null || player!=s.currentPlayer)return emptyList()
        val hand=s.hands[player]
        val lead=s.trick.firstOrNull()?.card?.suit ?: return hand
        val follow=hand.filter{it.suit==lead}
        return if(follow.isNotEmpty())follow else hand
    }
    fun play(s:TarneebState,player:Int,cardId:Int):TarneebState {
        require(s.phase==TarneebPhase.PLAYING && s.trump!=null && player==s.currentPlayer)
        val card=s.hands[player].firstOrNull{it.id==cardId}?:error("Card not in hand")
        require(legalCards(s,player).any{it.id==cardId}){"Must follow suit"}
        val hands=s.hands.toMutableList();hands[player]=hands[player].filterNot{it.id==cardId}
        val trick=s.trick+PlayedTarneebCard(player,card)
        if(trick.size<4)return s.copy(hands=hands,trick=trick,currentPlayer=(player+1)%4,message="Player ${(player+1)%4+1}'s turn")
        val lead=trick.first().card.suit
        val winning=trick.maxWithOrNull(compareBy<PlayedTarneebCard>{
            when {it.card.suit==s.trump->2;it.card.suit==lead->1;else->0}
        }.thenBy{it.card.rank})!!
        val won=s.tricksWon.toMutableList();won[winning.player]++
        val completed=won.sum()==13
        if(!completed)return s.copy(hands=hands,trick=emptyList(),tricksWon=won,currentPlayer=winning.player,message="Player ${winning.player+1} won the trick")
        val teamTricks=listOf(won[0]+won[2],won[1]+won[3])
        val bidTeam=s.contractTeam!!
        val scores=s.scores.toMutableList()
        if(teamTricks[bidTeam]>=s.contract){scores[bidTeam]+=teamTricks[bidTeam];scores[1-bidTeam]+=teamTricks[1-bidTeam]}
        else {scores[bidTeam]-=s.contract;scores[1-bidTeam]+=teamTricks[1-bidTeam]}
        val gameWinner=when {scores[0]>=31->0;scores[1]>=31->1;else->null}
        return s.copy(hands=hands,trick=trick,tricksWon=won,scores=scores,
            phase=if(gameWinner!=null)TarneebPhase.GAME_OVER else TarneebPhase.ROUND_OVER,
            winner=gameWinner,message=if(gameWinner!=null)"Team ${gameWinner+1} wins!" else "Round complete · Team scores updated")
    }
    fun nextRound(s:TarneebState):TarneebState {
        require(s.phase==TarneebPhase.ROUND_OVER)
        return newGame(dealer=(s.dealer+1)%4).copy(scores=s.scores)
    }
}
