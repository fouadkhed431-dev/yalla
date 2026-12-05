package com.yalla.games.trix

import org.junit.Assert.*
import org.junit.Test

class TrixEngineTest {
    @Test fun dealsThirteenCardsToFourPlayers() {
        val s = TrixEngine.newGame(seed = 1)
        assertTrue(s.hands.all { it.size == 13 })
        assertEquals(52, s.hands.flatten().map { it.id }.toSet().size)
    }

    @Test fun trickContractsRequireFollowingSuit() {
        var s = TrixEngine.newGame(TrixContract.QUEENS, 2)
        val lead = s.hands[0].first()
        s = TrixEngine.play(s, lead.id)
        val follow = TrixEngine.legalCards(s)
        if (s.hands[1].any { it.suit == lead.suit }) assertTrue(follow.all { it.suit == lead.suit })
    }

    @Test fun trixContractStartsWithJacks() {
        val s = TrixEngine.newGame(TrixContract.TRIX, 3)
        assertTrue(TrixEngine.legalCards(s).all { it.rank == 11 })
    }

    @Test fun doublesCanOnlyBeDeclaredOnEligibleCardsBeforeFirstTrick() {
        val s0 = TrixEngine.newGame(TrixContract.QUEENS, 10)
        val owner = s0.hands.indexOfFirst { hand -> hand.any { it.rank == 12 } }
        val queen = s0.hands[owner].first { it.rank == 12 }
        val s = TrixEngine.declareDouble(s0, owner, queen.id)
        assertEquals(owner, s.doubledCards[queen.id])
        val played = TrixEngine.play(s.copy(currentPlayer = owner), queen.id)
        try {
            TrixEngine.declareDouble(played, owner, s0.hands[owner].first { it.rank != 12 }.id)
            fail("Cannot double after the first card")
        } catch (_: IllegalArgumentException) { }
    }

    @Test fun eachKingdomUsesFiveDifferentContractsAndRotatesOwner() {
        var s = TrixEngine.newGame(seed = 5)
        val owner = s.kingdomOwner
        val remaining = TrixEngine.availableContracts(s)
        assertEquals(4, remaining.size)
        s = s.copy(phase = TrixPhase.ROUND_OVER)
        for (contract in remaining) {
            s = TrixEngine.nextRound(s, contract).copy(phase = TrixPhase.ROUND_OVER)
        }
        assertEquals(2, s.kingdomNumber)
        assertEquals((owner + 1) % 4, s.kingdomOwner)
        assertEquals(1, s.playedContracts.size)
    }

    @Test fun gameEndsAfterFourKingdoms() {
        var s = TrixEngine.newGame(seed = 7)
        repeat(19) {
            s = s.copy(phase = TrixPhase.ROUND_OVER)
            val next = (TrixContract.values().firstOrNull { it !in s.playedContracts }
                ?: TrixContract.KING_OF_HEARTS)
            s = TrixEngine.nextRound(s, next)
        }
        s = s.copy(phase = TrixPhase.ROUND_OVER)
        val last = TrixContract.values().first { it !in s.playedContracts }
        s = TrixEngine.nextRound(s, last)
        assertEquals(TrixPhase.GAME_OVER, s.phase)
    }
}
