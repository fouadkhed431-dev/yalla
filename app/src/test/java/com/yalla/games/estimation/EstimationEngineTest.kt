package com.yalla.games.estimation

import org.junit.Assert.*
import org.junit.Test

class EstimationEngineTest {
    @Test fun dealsThirteenCardsToEachPlayer(){val s=EstimationEngine.newGame(1);assertTrue(s.hands.all{it.size==13});assertEquals(52,s.hands.flatten().map{it.id}.toSet().size)}
    @Test fun biddingMovesToNextPlayerAndThenPlay(){var s=EstimationEngine.newGame(2);for(p in 0..3)s=EstimationEngine.bid(s,p,p);assertEquals(EstPhase.PLAYING,s.phase);assertEquals(0,s.currentPlayer)}
    @Test fun playerMustFollowSuit(){var s=EstimationEngine.newGame(3);for(p in 0..3)s=EstimationEngine.bid(s,p,1);val lead=s.hands[0].first();s=EstimationEngine.play(s,0,lead.id);val next=EstimationEngine.legalCards(s);val hasSuit=s.hands[1].any{it.suit==lead.suit};if(hasSuit)assertTrue(next.all{it.suit==lead.suit})}
}
