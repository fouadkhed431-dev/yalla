package com.yalla.games.rummy

import org.junit.Assert.*
import org.junit.Test

class RummyEngineTest {
    @Test fun dealsThirteenCardsAndKeepsStock() {
        val s=RummyEngine.newGame(4,1)
        assertTrue(s.hands.all{it.size==13})
        assertEquals(1,s.discard.size)
        assertEquals(55,s.stock.size)
    }
    @Test fun turnRequiresDrawThenDiscard() {
        var s=RummyEngine.newGame(2,2)
        s=RummyEngine.drawStock(s)
        assertTrue(s.hasDrawn)
        s=RummyEngine.discard(s,s.hands[0].first().id)
        assertFalse(s.hasDrawn)
        assertEquals(1,s.currentPlayer)
    }
    @Test fun declarationNeedsPureAndTwoSequences() {
        val hand=listOf(
            RummyCard(RummySuit.CLUBS,2,1),RummyCard(RummySuit.CLUBS,3,2),RummyCard(RummySuit.CLUBS,4,3),
            RummyCard(RummySuit.HEARTS,5,4),RummyCard(RummySuit.HEARTS,6,5),RummyCard(RummySuit.HEARTS,7,6),
            RummyCard(RummySuit.SPADES,9,7),RummyCard(RummySuit.HEARTS,9,8),RummyCard(RummySuit.CLUBS,9,9),
            RummyCard(RummySuit.DIAMONDS,11,10),RummyCard(RummySuit.DIAMONDS,12,11),RummyCard(RummySuit.DIAMONDS,13,12),
            RummyCard(RummySuit.DIAMONDS,1,13)
        )
        assertTrue(RummyEngine.isValidDeclaration(hand))
    }

    @Test fun declarationAcceptsJokerInImpureSequenceWhenPureSequenceExists() {
        val hand = listOf(
            RummyCard(RummySuit.CLUBS, 2, 1),
            RummyCard(RummySuit.CLUBS, 3, 2),
            RummyCard(RummySuit.CLUBS, 4, 3),
            RummyCard(RummySuit.HEARTS, 5, 4),
            RummyCard(RummySuit.HEARTS, 6, 5),
            RummyCard(null, null, 6, true),
            RummyCard(RummySuit.SPADES, 9, 7),
            RummyCard(RummySuit.HEARTS, 9, 8),
            RummyCard(RummySuit.CLUBS, 9, 9),
            RummyCard(RummySuit.DIAMONDS, 10, 10),
            RummyCard(RummySuit.DIAMONDS, 11, 11),
            RummyCard(RummySuit.DIAMONDS, 12, 12),
            RummyCard(RummySuit.DIAMONDS, 13, 13)
        )
        assertTrue(RummyEngine.isValidDeclaration(hand))
    }

    @Test fun declarationRejectsOnlySetsWithoutPureSequence() {
        val hand = buildList {
            var id = 100
            for (rank in listOf(2, 6, 10)) {
                for (suit in RummySuit.values()) add(RummyCard(suit, rank, id++))
            }
            add(RummyCard(null, null, id, true))
        }
        assertEquals(13, hand.size)
        assertFalse(RummyEngine.isValidDeclaration(hand))
    }

    @Test fun drawingDiscardPileTakesOnlyTopCardAndRequiresDiscard() {
        var state = RummyEngine.newGame(2, 9)
        val top = state.discard.last()
        state = RummyEngine.drawDiscard(state)
        assertTrue(state.hasDrawn)
        assertEquals(top, state.hands[0].last())
        assertTrue(state.discard.isEmpty())
        val discardId = state.hands[0].first().id
        state = RummyEngine.discard(state, discardId)
        assertFalse(state.hasDrawn)
        assertEquals(1, state.currentPlayer)
        assertEquals(discardId, state.discard.last().id)
    }
}
