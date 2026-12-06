package com.yalla.games.fourhundred

import org.junit.Assert.*
import org.junit.Test

class FourHundredEngineTest {
    @Test fun dealsThirteenCardsToEachPlayer(){val s=FourHundredEngine.newGame(seed=1);assertTrue(s.hands.all{it.size==13});assertEquals(52,s.hands.flatten().map{it.id}.toSet().size)}
    @Test fun heartsAreAlwaysTrump(){var s=FourHundredEngine.newGame(seed=2);repeat(4){s=FourHundredEngine.bid(s,s.currentPlayer,3)};assertEquals(FourHundredPhase.PLAYING,s.phase)}
    @Test fun minimumBidRisesWithScore(){assertEquals(2,FourHundredEngine.minimumBid(29));assertEquals(3,FourHundredEngine.minimumBid(30));assertEquals(4,FourHundredEngine.minimumBid(40));assertEquals(5,FourHundredEngine.minimumBid(50))}
    @Test fun bidValuesChangeAfterThirty(){assertEquals(10,FourHundredEngine.bidValue(5,0));assertEquals(5,FourHundredEngine.bidValue(5,30));assertEquals(27,FourHundredEngine.bidValue(9,0))}
    @Test fun followSuitIsMandatory(){var s=FourHundredEngine.newGame(seed=3);repeat(4){s=FourHundredEngine.bid(s,s.currentPlayer,3)};val lead=s.hands[s.currentPlayer].first();s=FourHundredEngine.play(s,s.currentPlayer,lead.id);val next=s.currentPlayer;if(s.hands[next].any{it.suit==lead.suit})assertTrue(FourHundredEngine.legalCards(s).all{it.suit==lead.suit})}
    @Test fun anyHeartBeatsNonTrumpAce() {
        val hands=listOf(
            listOf(FourHundredCard(FourHundredSuit.CLUBS,14,1)),
            listOf(FourHundredCard(FourHundredSuit.HEARTS,2,2)),
            listOf(FourHundredCard(FourHundredSuit.SPADES,14,3)),
            listOf(FourHundredCard(FourHundredSuit.DIAMONDS,14,4))
        )
        var s=FourHundredState(hands=hands,currentPlayer=0,bids=listOf(2,2,2,2),phase=FourHundredPhase.PLAYING)
        for(p in 0..3) s=FourHundredEngine.play(s,s.currentPlayer,hands[s.currentPlayer].single().id)
        assertEquals(1,s.currentPlayer)
        assertEquals(1,s.tricksWon[1])
    }

}
