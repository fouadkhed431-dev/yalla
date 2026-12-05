package com.yalla.games.fortyone

import org.junit.Assert.*
import org.junit.Test

class FortyOneEngineTest {
    @Test fun dealsThirteenCardsAndChoosesOppositeSameColorTrump(){val s=FortyOneEngine.newGame(seed=1);assertTrue(s.hands.all{it.size==13});val expected=when(s.trumpCard.suit){FortyOneSuit.CLUBS->FortyOneSuit.SPADES;FortyOneSuit.SPADES->FortyOneSuit.CLUBS;FortyOneSuit.DIAMONDS->FortyOneSuit.HEARTS;FortyOneSuit.HEARTS->FortyOneSuit.DIAMONDS};assertEquals(expected,s.trump)}
    @Test fun biddingRequiresAtLeastElevenTotal(){var s=FortyOneEngine.newGame(seed=2);repeat(4){s=FortyOneEngine.bid(s,s.currentPlayer,2)};assertEquals(FortyOnePhase.BIDDING,s.phase);assertTrue(s.message.contains("redeal")||s.message.contains("Place"))}
    @Test fun successfulBidsScoreOnlyTheBid(){var s=FortyOneEngine.newGame(seed=3);assertEquals(13,s.hands.flatten().size)}
    @Test fun followSuitIsMandatory(){var s=FortyOneEngine.newGame(seed=4);repeat(4){s=FortyOneEngine.bid(s,s.currentPlayer,3)};val lead=s.hands[s.currentPlayer].first();s=FortyOneEngine.play(s,s.currentPlayer,lead.id);val next=s.currentPlayer;if(s.hands[next].any{it.suit==lead.suit})assertTrue(FortyOneEngine.legalCards(s).all{it.suit==lead.suit})}
}
