package com.yalla.games.fortyone

import kotlin.random.Random

enum class FortyOneSuit { CLUBS, DIAMONDS, HEARTS, SPADES }
data class FortyOneCard(val suit:FortyOneSuit,val rank:Int,val id:Int)
data class FortyOnePlayed(val player:Int,val card:FortyOneCard)
enum class FortyOnePhase { BIDDING, PLAYING, ROUND_OVER, GAME_OVER }
data class FortyOneState(
    val hands:List<List<FortyOneCard>>,
    val dealer:Int=0,
    val currentPlayer:Int=1,
    val trumpCard:FortyOneCard,
    val trump:FortyOneSuit,
    val bids:List<Int?> = listOf(null,null,null,null),
    val trick:List<FortyOnePlayed> = emptyList(),
    val tricksWon:List<Int> = listOf(0,0,0,0),
    val scores:List<Int> = listOf(0,0,0,0),
    val phase:FortyOnePhase=FortyOnePhase.BIDDING,
    val winnerTeam:Int?=null,
    val message:String="Place your bid"
)
object FortyOneEngine {
    fun newGame(seed:Int?=null,dealer:Int=0,scores:List<Int> = listOf(0,0,0,0)):FortyOneState {
        require(dealer in 0..3)
        val deck=buildList{var id=0;FortyOneSuit.values().forEach{s->for(r in 2..14)add(FortyOneCard(s,r,id++))}}
            .let{if(seed==null)it.shuffled()else it.shuffled(Random(seed))}
        val hands=List(4){p->deck.drop(p*13).take(13)}
        val indicator=hands[dealer].last()
        val trump=when(indicator.suit){
            FortyOneSuit.CLUBS->FortyOneSuit.SPADES
            FortyOneSuit.SPADES->FortyOneSuit.CLUBS
            FortyOneSuit.DIAMONDS->FortyOneSuit.HEARTS
            FortyOneSuit.HEARTS->FortyOneSuit.DIAMONDS
        }
        return FortyOneState(hands,dealer,(dealer+1)%4,indicator,trump,scores=scores)
    }
    fun bid(s:FortyOneState,player:Int,value:Int):FortyOneState {
        require(s.phase==FortyOnePhase.BIDDING && player==s.currentPlayer)
        require(value in 2..13)
        val bids=s.bids.toMutableList();bids[player]=value
        if(bids.all{it!=null}){
            if(bids.filterNotNull().sum()<11)return newGame(dealer=(s.dealer+1)%4,scores=s.scores).copy(message="Bid total below 11 · redeal")
            return s.copy(bids=bids,currentPlayer=(s.dealer+1)%4,phase=FortyOnePhase.PLAYING,message="Bidding complete · Player ${(s.dealer+1)%4+1} leads")
        }
        val next=(player+1)%4
        return s.copy(bids=bids,currentPlayer=next,message="Player ${next+1}, place your bid")
    }
    fun legalCards(s:FortyOneState):List<FortyOneCard> {
        if(s.phase!=FortyOnePhase.PLAYING)return emptyList()
        val hand=s.hands[s.currentPlayer]
        val lead=s.trick.firstOrNull()?.card?.suit ?: return hand
        val follow=hand.filter{it.suit==lead}
        return if(follow.isNotEmpty())follow else hand
    }
    fun play(s:FortyOneState,player:Int,cardId:Int):FortyOneState {
        require(s.phase==FortyOnePhase.PLAYING && player==s.currentPlayer)
        val card=s.hands[player].firstOrNull{it.id==cardId}?:error("Card not in hand")
        require(legalCards(s).any{it.id==cardId}){"Must follow suit"}
        val hands=s.hands.toMutableList();hands[player]=hands[player].filterNot{it.id==cardId}
        val trick=s.trick+FortyOnePlayed(player,card)
        if(trick.size<4)return s.copy(hands=hands,trick=trick,currentPlayer=(player+1)%4)
        val winner=trick.filter{it.card.suit==s.trump}.maxByOrNull{it.card.rank}?.player
            ?:trick.filter{it.card.suit==trick.first().card.suit}.maxBy{it.card.rank}.player
        val won=s.tricksWon.toMutableList();won[winner]++
        if(won.sum()<13)return s.copy(hands=hands,trick=emptyList(),tricksWon=won,currentPlayer=winner,message="Player ${winner+1} won the trick")
        val scores=s.scores.toMutableList()
        for(i in 0..3){val bid=s.bids[i]!!;scores[i]+=if(won[i]>=bid)bid else -bid}
        val teamWinner=winningTeam(scores)
        return s.copy(hands=hands,trick=trick,tricksWon=won,scores=scores,
            phase=if(teamWinner!=null)FortyOnePhase.GAME_OVER else FortyOnePhase.ROUND_OVER,
            winnerTeam=teamWinner,message=if(teamWinner!=null)"Team ${teamWinner+1} wins!" else "Round complete")
    }
    private fun winningTeam(scores:List<Int>):Int? {
        val a=(scores[0]>=41 && scores[2]>0)||(scores[2]>=41 && scores[0]>0)
        val b=(scores[1]>=41 && scores[3]>0)||(scores[3]>=41 && scores[1]>0)
        return when{a&&b->if(scores[0]+scores[2]>scores[1]+scores[3])0 else if(scores[1]+scores[3]>scores[0]+scores[2])1 else null;a->0;b->1;else->null}
    }
    fun nextRound(s:FortyOneState):FortyOneState {
        require(s.phase==FortyOnePhase.ROUND_OVER)
        return newGame(dealer=(s.dealer+1)%4,scores=s.scores)
    }
}
