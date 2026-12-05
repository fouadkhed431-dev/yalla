package com.yalla.games.fortyone

import org.junit.Assert.*
import org.junit.Test

class FortyOneEngineTest {
    @Test fun dealsThirteenCardsAndChoosesOppositeSameColorTrump(){val s=FortyOneEngine.newGame(seed=1);assertTrue(s.hands.all{it.size==13});val expected=when(s.trumpCard.suit){FortyOneSuit.CLUBS->FortyOneSuit.SPADES;FortyOneSuit.SPADES->FortyOneSuit.CLUBS;FortyOneSuit.DIAMONDS->FortyOneSuit.HEARTS;FortyOneSuit.HEARTS->FortyOneSuit.DIAMONDS};assertEquals(expected,s.trump)}
    @Test fun biddingRequiresAtLeastElevenTotal(){var s=FortyOneEngine.newGame(seed=2);repeat(4){s=FortyOneEngine.bid(s,s.currentPlayer,2)};assertEquals(FortyOnePhase.BIDDING,s.phase);assertTrue(s.message.contains("redeal")||s.message.contains("Place"))}
    @Test fun completedRoundScoresExactBidsAndChecksPartnershipTarget() {
        val hands = listOf(
            listOf(FortyOneCard(FortyOneSuit.HEARTS, 14, 1)),
            listOf(FortyOneCard(FortyOneSuit.CLUBS, 2, 2)),
            listOf(FortyOneCard(FortyOneSuit.SPADES, 3, 3)),
            listOf(FortyOneCard(FortyOneSuit.DIAMONDS, 4, 4))
        )
        val state = FortyOneState(
            hands = hands,
            currentPlayer = 0,
            trumpCard = FortyOneCard(FortyOneSuit.CLUBS, 8, 99),
            trump = FortyOneSuit.HEARTS,
            bids = listOf(2, 2, 2, 2),
            tricksWon = listOf(12, 0, 1, 0),
            scores = listOf(40, 0, 5, 0),
            phase = FortyOnePhase.PLAYING
        )
        var result = state
        for (player in 0..3) {
            result = FortyOneEngine.play(result, result.currentPlayer, hands[result.currentPlayer].single().id)
        }
        assertEquals(listOf(42, -2, 3, -2), result.scores)
        assertEquals(FortyOnePhase.GAME_OVER, result.phase)
        assertEquals(0, result.winnerTeam)
        assertEquals(13, result.tricksWon[0])
    }
    @Test fun followSuitIsMandatory(){var s=FortyOneEngine.newGame(seed=4);repeat(4){s=FortyOneEngine.bid(s,s.currentPlayer,3)};val lead=s.hands[s.currentPlayer].first();s=FortyOneEngine.play(s,s.currentPlayer,lead.id);val next=s.currentPlayer;if(s.hands[next].any{it.suit==lead.suit})assertTrue(FortyOneEngine.legalCards(s).all{it.suit==lead.suit})}
}
