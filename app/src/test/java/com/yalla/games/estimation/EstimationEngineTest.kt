package com.yalla.games.estimation

import org.junit.Assert.*
import org.junit.Test

class EstimationEngineTest {
    @Test fun dealsThirteenCardsToEachPlayer() {
        val s = EstimationEngine.newGame(1)
        assertTrue(s.hands.all { it.size == 13 })
        assertEquals(52, s.hands.flatten().map { it.id }.toSet().size)
    }

    @Test fun auctionStartsAfterDealerAndWinnerChoosesTrump() {
        var s = EstimationEngine.newGame(2)
        assertEquals(0, s.currentPlayer)
        s = EstimationEngine.bid(s, 0, 4)
        s = EstimationEngine.bid(s, 1, 5)
        s = EstimationEngine.bid(s, 2, 4)
        s = EstimationEngine.bid(s, 3, 4)
        assertEquals(EstPhase.SELECT_TRUMP, s.phase)
        assertEquals(1, s.caller)
        s = EstimationEngine.chooseTrump(s, 1, EstSuit.HEARTS)
        assertEquals(EstSuit.HEARTS, s.trump)
        assertEquals(0, s.currentPlayer)
    }

    @Test fun auctionCannotTotalExactlyThirteen() {
        var s = EstimationEngine.newGame(3)
        s = EstimationEngine.bid(s, 0, 4)
        s = EstimationEngine.bid(s, 1, 4)
        s = EstimationEngine.bid(s, 2, 5)
        try {
            EstimationEngine.bid(s, 3, 0)
            fail("13 total should be rejected")
        } catch (_: IllegalArgumentException) { }
    }

    @Test fun fixedTrumpRoundsFollowTheFiveRoundSchedule() {
        var s = EstimationEngine.newGame(4).copy(roundNumber = 13)
        s = EstimationEngine.nextRound(s.copy(phase = EstPhase.ROUND_OVER), 5)
        assertEquals(14, s.roundNumber)
        assertEquals(EstSuit.SPADES, s.trump)
        s = EstimationEngine.nextRound(s.copy(phase = EstPhase.ROUND_OVER), 6)
        assertEquals(EstSuit.HEARTS, s.trump)
        s = EstimationEngine.nextRound(s.copy(phase = EstPhase.ROUND_OVER), 7)
        assertEquals(EstSuit.DIAMONDS, s.trump)
        s = EstimationEngine.nextRound(s.copy(phase = EstPhase.ROUND_OVER), 8)
        assertEquals(EstSuit.CLUBS, s.trump)
        s = EstimationEngine.nextRound(s.copy(phase = EstPhase.ROUND_OVER), 9)
        assertNull(s.trump)
    }

    @Test fun playerMustFollowSuit() {
        var s = EstimationEngine.newGame(9)
        s = s.copy(phase = EstPhase.PLAYING, currentPlayer = 0)
        val lead = s.hands[0].first()
        s = EstimationEngine.play(s, 0, lead.id)
        val legal = EstimationEngine.legalCards(s)
        if (s.hands[1].any { it.suit == lead.suit }) assertTrue(legal.all { it.suit == lead.suit })
    }

    @Test fun trumpBeatsHigherLedSuitCard() {
        val hands = listOf(
            listOf(EstCard(EstSuit.CLUBS, 2, 0)),
            listOf(EstCard(EstSuit.CLUBS, 14, 1)),
            listOf(EstCard(EstSuit.HEARTS, 2, 2)),
            listOf(EstCard(EstSuit.CLUBS, 3, 3))
        )
        var s = EstState(hands = hands, currentPlayer = 0, phase = EstPhase.PLAYING, trump = EstSuit.HEARTS)
        s = EstimationEngine.play(s, 0, 0)
        s = EstimationEngine.play(s, 1, 1)
        s = EstimationEngine.play(s, 2, 2)
        s = EstimationEngine.play(s, 3, 3)
        assertEquals(2, s.currentPlayer)
        assertEquals(1, s.tricks[2])
    }
    @Test fun dashScoresOnlyWhenThePlayerTakesNoTricks() {
        val hands = List(4) { player ->
            List(13) { index -> EstCard(EstSuit.CLUBS, 14 - player, player * 13 + index) }
        }
        var s = EstState(
            hands = hands,
            currentPlayer = 0,
            bids = listOf(13, -1, -1, -1),
            scores = listOf(0, 0, 0, 0),
            phase = EstPhase.PLAYING,
            caller = 0
        )
        repeat(13) { index ->
            for (player in 0..3) s = EstimationEngine.play(s, player, player * 13 + index)
        }
        assertEquals(EstPhase.ROUND_OVER, s.phase)
        assertEquals(33, s.scores[1])
        assertEquals(33, s.scores[2])
        assertEquals(33, s.scores[3])
    }

}
