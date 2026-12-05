package com.yalla.games.rummy

import kotlin.random.Random

enum class RummySuit { CLUBS, DIAMONDS, HEARTS, SPADES }
data class RummyCard(val suit:RummySuit?,val rank:Int?,val id:Int,val joker:Boolean=false)
enum class RummyPhase { PLAYING, WON }
data class RummyState(
    val hands:List<List<RummyCard>>,
    val stock:List<RummyCard>,
    val discard:List<RummyCard>,
    val currentPlayer:Int=0,
    val hasDrawn:Boolean=false,
    val phase:RummyPhase=RummyPhase.PLAYING,
    val winner:Int?=null,
    val message:String="Draw a card"
)
object RummyEngine {
    fun newGame(playerCount:Int=2,seed:Int?=null):RummyState {
        require(playerCount in 2..4)
        val deck=buildList {
            var id=0
            repeat(2){RummySuit.values().forEach{s->for(r in 1..13)add(RummyCard(s,r,id++))};repeat(2){add(RummyCard(null,null,id++,true))}}
        }.let{if(seed==null)it.shuffled()else it.shuffled(Random(seed))}
        val hands=List(playerCount){p->deck.drop(p*13).take(13)}
        val rest=deck.drop(playerCount*13)
        return RummyState(hands,rest.drop(1),listOf(rest.first()))
    }
    fun drawStock(s:RummyState):RummyState {
        require(s.phase==RummyPhase.PLAYING && !s.hasDrawn)
        val prepared=if(s.stock.isNotEmpty())s else {
            require(s.discard.size>1) { "No cards left to draw" }
            val recycled=s.discard.dropLast(1).shuffled()
            s.copy(stock=recycled,discard=listOf(s.discard.last()))
        }
        return prepared.copy(hands=prepared.hands.toMutableList().also{it[prepared.currentPlayer]=it[prepared.currentPlayer]+prepared.stock.first()},
            stock=prepared.stock.drop(1),hasDrawn=true,message="Discard one card")
    }
    fun drawDiscard(s:RummyState):RummyState {
        require(s.phase==RummyPhase.PLAYING && !s.hasDrawn && s.discard.isNotEmpty())
        val card=s.discard.last()
        return s.copy(hands=s.hands.toMutableList().also{it[s.currentPlayer]=it[s.currentPlayer]+card},
            discard=s.discard.dropLast(1),hasDrawn=true,message="Discard one card")
    }
    fun discard(s:RummyState,cardId:Int):RummyState {
        require(s.phase==RummyPhase.PLAYING && s.hasDrawn)
        val hand=s.hands[s.currentPlayer]
        val card=hand.firstOrNull{it.id==cardId}?:error("Card not in hand")
        val hands=s.hands.toMutableList();hands[s.currentPlayer]=hand.filterNot{it.id==cardId}
        return s.copy(hands=hands,discard=s.discard+card,currentPlayer=(s.currentPlayer+1)%s.hands.size,
            hasDrawn=false,message="Player ${(s.currentPlayer+1)%s.hands.size+1}'s turn")
    }
    fun declare(s:RummyState,discardId:Int):RummyState {
        require(s.phase==RummyPhase.PLAYING && s.hasDrawn)
        val hand=s.hands[s.currentPlayer]
        val discarded=hand.firstOrNull{it.id==discardId}?:error("Card not in hand")
        val finalHand=hand.filterNot{it.id==discardId}
        require(isValidDeclaration(finalHand)){"Cards do not form a valid declaration"}
        val hands=s.hands.toMutableList();hands[s.currentPlayer]=finalHand
        return s.copy(hands=hands,discard=s.discard+discarded,phase=RummyPhase.WON,winner=s.currentPlayer,message="Player ${s.currentPlayer+1} wins!")
    }
    fun isValidDeclaration(hand:List<RummyCard>):Boolean {
        if(hand.size!=13)return false
        val groups=mutableListOf<Pair<Int,Int>>() // bit mask, type: 1 pure sequence, 2 impure sequence, 3 set
        fun validGroup(cards:List<RummyCard>):Int {
            if(cards.size !in 3..13)return 0
            val naturals=cards.filterNot{it.joker}
            val jokers=cards.size-naturals.size
            if(naturals.isEmpty())return 0
            if(naturals.map{it.suit}.distinct().size==1) {
                val raw=naturals.map{it.rank!!}
                val variants=listOf(raw,raw.map{if(it==1)14 else it})
                for(values in variants) {
                    val ranks=values.sorted()
                    if(ranks.distinct().size==ranks.size) {
                        val span=(ranks.last()-ranks.first()+1)
                        if(span<=cards.size && span>=cards.size-jokers) return if(jokers==0 && span==cards.size)1 else 2
                    }
                }
            }
            if(cards.size<=4 && naturals.map{it.rank}.distinct().size==1 && naturals.map{it.suit}.distinct().size==naturals.size && naturals.size>=2)return 3
            return 0
        }
        val n=hand.size
        for(mask in 1 until (1 shl n)) {
            val size=Integer.bitCount(mask)
            if(size !in 3..13)continue
            val cards=hand.filterIndexed{i,_->mask and (1 shl i)!=0}
            val type=validGroup(cards)
            if(type!=0)groups+=mask to type
        }
        val byFirst=groups.groupBy{Integer.numberOfTrailingZeros(it.first)}
        fun search(remaining:Int,pure:Int,sequences:Int):Boolean {
            if(remaining==0)return pure>=1 && sequences>=2
            val first=Integer.numberOfTrailingZeros(remaining)
            for((mask,type) in byFirst[first].orEmpty()) {
                if(mask and remaining==mask && search(remaining xor mask,pure+(if(type==1)1 else 0),sequences+(if(type==1||type==2)1 else 0)))return true
            }
            return false
        }
        return search((1 shl n)-1,0,0)
    }
}
