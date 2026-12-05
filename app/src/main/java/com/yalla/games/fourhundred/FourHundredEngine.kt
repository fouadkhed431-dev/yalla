package com.yalla.games.fourhundred

import kotlin.random.Random

enum class FourHundredSuit { CLUBS, DIAMONDS, HEARTS, SPADES }
data class FourHundredCard(val suit:FourHundredSuit,val rank:Int,val id:Int)
data class FourHundredPlayed(val player:Int,val card:FourHundredCard)
enum class FourHundredPhase { BIDDING, PLAYING, ROUND_OVER, GAME_OVER }
data class FourHundredState(
    val hands:List<List<FourHundredCard>>,
    val dealer:Int=0,
    val currentPlayer:Int=1,
    val bids:List<Int?> = listOf(null,null,null,null),
    val trick:List<FourHundredPlayed> = emptyList(),
    val tricksWon:List<Int> = listOf(0,0,0,0),
    val scores:List<Int> = listOf(0,0,0,0),
    val phase:FourHundredPhase=FourHundredPhase.BIDDING,
    val winnerTeam:Int?=null,
    val message:String="Place your bid"
)
object FourHundredEngine {
    fun newGame(seed:Int?=null,dealer:Int=0,scores:List<Int> = listOf(0,0,0,0)):FourHundredState {
        require(dealer in 0..3)
        val deck=buildList{var id=0;FourHundredSuit.values().forEach{s->for(r in 2..14)add(FourHundredCard(s,r,id++))}}
            .let{if(seed==null)it.shuffled()else it.shuffled(Random(seed))}
        return FourHundredState(List(4){p->deck.drop(p*13).take(13)},dealer,(dealer+1)%4,scores=scores)
    }
    fun minimumBid(score:Int)=when{score>=50->5;score>=40->4;score>=30->3;else->2}
    fun minimumTotal(scores:List<Int>)=when{scores.any{it>=50}->14;scores.any{it>=40}->13;scores.any{it>=30}->12;else->11}
    fun bid(s:FourHundredState,player:Int,value:Int):FourHundredState {
        require(s.phase==FourHundredPhase.BIDDING && player==s.currentPlayer)
        require(value in minimumBid(s.scores[player])..13){"Bid below minimum"}
        val bids=s.bids.toMutableList();bids[player]=value
        if(bids.all{it!=null}){
            if(bids.filterNotNull().sum()<minimumTotal(s.scores)){
                return newGame(dealer=(s.dealer+1)%4,scores=s.scores).copy(message="Bid total too low · redeal")
            }
            return s.copy(bids=bids,currentPlayer=(s.dealer+1)%4,phase=FourHundredPhase.PLAYING,message="Bidding complete · hearts are trump")
        }
        val next=(player+1)%4
        return s.copy(bids=bids,currentPlayer=next,message="Player ${next+1}, place your bid")
    }
    fun legalCards(s:FourHundredState):List<FourHundredCard> {
        if(s.phase!=FourHundredPhase.PLAYING)return emptyList()
        val hand=s.hands[s.currentPlayer]
        val lead=s.trick.firstOrNull()?.card?.suit ?: return hand
        val follow=hand.filter{it.suit==lead}
        return if(follow.isNotEmpty())follow else hand
    }
    fun play(s:FourHundredState,player:Int,cardId:Int):FourHundredState {
        require(s.phase==FourHundredPhase.PLAYING && player==s.currentPlayer)
        val card=s.hands[player].firstOrNull{it.id==cardId}?:error("Card not in hand")
        require(legalCards(s).any{it.id==cardId}){"Must follow suit"}
        val hands=s.hands.toMutableList();hands[player]=hands[player].filterNot{it.id==cardId}
        val trick=s.trick+FourHundredPlayed(player,card)
        if(trick.size<4)return s.copy(hands=hands,trick=trick,currentPlayer=(player+1)%4)
        val winner=trick.filter{it.card.suit==FourHundredSuit.HEARTS}.maxByOrNull{it.card.rank}?.player
            ?:trick.filter{it.card.suit==trick.first().card.suit}.maxBy{it.card.rank}.player
        val won=s.tricksWon.toMutableList();won[winner]++
        if(won.sum()<13)return s.copy(hands=hands,trick=emptyList(),tricksWon=won,currentPlayer=winner,message="Player ${winner+1} won the trick")
        val scores=s.scores.toMutableList()
        for(i in 0..3){
            val bid=s.bids[i]!!
            val value=bidValue(bid,s.scores[i])
            scores[i]+=if(won[i]>=bid)value else -value
        }
        val thirteen=s.bids.indexOf(13)
        val teamWinner=when{
            thirteen>=0 -> if(won[thirteen]==13)thirteen%2 else 1-(thirteen%2)
            else -> winningTeam(scores)
        }
        return s.copy(hands=hands,trick=trick,tricksWon=won,scores=scores,
            phase=if(teamWinner!=null)FourHundredPhase.GAME_OVER else FourHundredPhase.ROUND_OVER,
            winnerTeam=teamWinner,message=if(teamWinner!=null)"Team ${teamWinner+1} wins!" else "Round complete")
    }
    fun bidValue(bid:Int,currentScore:Int):Int=when(bid){
        in 2..4->bid
        5->if(currentScore>=30)5 else 10
        6->if(currentScore>=30)6 else 12
        7->14
        8->16
        9->27
        else->40
    }
    private fun winningTeam(scores:List<Int>):Int? {
        val a=(scores[0]>=41 && scores[2]>0)||(scores[2]>=41 && scores[0]>0)
        val b=(scores[1]>=41 && scores[3]>0)||(scores[3]>=41 && scores[1]>0)
        return when{a&&b->if(scores[0]+scores[2]>scores[1]+scores[3])0 else if(scores[1]+scores[3]>scores[0]+scores[2])1 else null;a->0;b->1;else->null}
    }
    fun nextRound(s:FourHundredState):FourHundredState {
        require(s.phase==FourHundredPhase.ROUND_OVER)
        return newGame(dealer=(s.dealer+1)%4,scores=s.scores)
    }
}
