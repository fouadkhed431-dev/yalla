package com.yalla.games.trix

import org.junit.Assert.*
import org.junit.Test

class TrixEngineTest {
    private fun start(s0: TrixState): TrixState {
        var s = s0
        repeat(4) { s = TrixEngine.finishDeclarations(s, s.currentPlayer) }
        return s
    }
    @Test fun dealsThirteenCardsToFourPlayers() {
        val s = TrixEngine.newGame(seed = 1)
        assertTrue(s.hands.all { it.size == 13 })
        assertEquals(52, s.hands.flatten().map { it.id }.toSet().size)
    }

    @Test fun trickContractsRequireFollowingSuit() {
        var s = start(TrixEngine.newGame(TrixContract.QUEENS, 2))
        val player = s.currentPlayer
        val lead = s.hands[player].first()
        s = TrixEngine.play(s, lead.id)
        val nextPlayer = s.currentPlayer
        val follow = TrixEngine.legalCards(s)
        if (s.hands[nextPlayer].any { it.suit == lead.suit }) assertTrue(follow.all { it.suit == lead.suit })
    }

    @Test fun trixContractStartsWithJacks() {
        val s = start(TrixEngine.newGame(TrixContract.TRIX, 3))
        val jackPlayer = s.hands.indexOfFirst { hand -> hand.any { it.rank == 11 } }
        val playable = TrixEngine.legalCards(s.copy(currentPlayer = jackPlayer))
        assertTrue(playable.isNotEmpty())
        assertTrue(playable.all { it.rank == 11 })
    }

    @Test fun doublesCanOnlyBeDeclaredOnEligibleCardsBeforeFirstTrick() {
        val s0 = TrixEngine.newGame(TrixContract.QUEENS, 10)
        val owner = s0.hands.indexOfFirst { hand -> hand.any { it.rank == 12 } }
        val queen = s0.hands[owner].first { it.rank == 12 }
        var s = s0
        while (s.currentPlayer != owner) s = TrixEngine.finishDeclarations(s, s.currentPlayer)
        s = TrixEngine.declareDouble(s, owner, queen.id)
        assertEquals(owner, s.doubledCards[queen.id])
        s = TrixEngine.finishDeclarations(s, owner)
        while (s.phase == TrixPhase.DECLARATIONS) s = TrixEngine.finishDeclarations(s, s.currentPlayer)
        assertEquals(TrixPhase.PLAYING, s.phase)
        try {
            TrixEngine.declareDouble(s, owner, queen.id)
            fail("Cannot double after declarations")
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
        assertEquals(1, s.kingdomNumber)
        assertTrue(TrixEngine.availableContracts(s).isEmpty())
        s = TrixEngine.nextRound(s, TrixContract.KING_OF_HEARTS)
        assertEquals(2, s.kingdomNumber)
        assertEquals((owner + 1) % 4, s.kingdomOwner)
        assertEquals(1, s.playedContracts.size)
    }

    @Test fun gameEndsAfterFourKingdoms() {
        var s = TrixEngine.newGame(seed = 7)
        var transitions = 0
        while (s.phase != TrixPhase.GAME_OVER && transitions < 25) {
            s = s.copy(phase = TrixPhase.ROUND_OVER)
            val next = TrixEngine.availableContracts(s).firstOrNull() ?: TrixContract.KING_OF_HEARTS
            s = TrixEngine.nextRound(s, next)
            transitions++
        }
        assertEquals(TrixPhase.GAME_OVER, s.phase)
        assertTrue(transitions <= 25)
    }

    @Test fun doubledQueenTransfersBasePointsToDeclarer() {
        val queen = TrixCard(TrixSuit.SPADES, 12, 0)
        val state = TrixState(
            hands = listOf(
                emptyList(),
                listOf(TrixCard(TrixSuit.SPADES, 14, 1)),
                listOf(TrixCard(TrixSuit.SPADES, 2, 2)),
                listOf(queen)
            ),
            contract = TrixContract.QUEENS,
            currentPlayer = 0,
            phase = TrixPhase.PLAYING,
            kingdomOwner = 0,
            doubledCards = mapOf(queen.id to 3)
        ).copy(hands = listOf(listOf(TrixCard(TrixSuit.SPADES, 3, 3)), listOf(TrixCard(TrixSuit.SPADES, 14, 1)), listOf(TrixCard(TrixSuit.SPADES, 2, 2)), listOf(queen)))
        var s = state
        s = TrixEngine.play(s, 3)
        s = TrixEngine.play(s, 1)
        s = TrixEngine.play(s, 2)
        s = TrixEngine.play(s, 0)
        assertEquals(-50, s.scores[1])
        assertEquals(25, s.scores[3])
    }

}
