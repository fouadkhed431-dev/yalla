package com.yalla.games.rummy

import org.junit.Assert.*
import org.junit.Test

class RummyEngineTest {
    @Test fun dealsThirteenCardsAndKeepsStock() {
        val s=RummyEngine.newGame(4,1)
        assertTrue(s.hands.all{it.size==13})
        assertEquals(1,s.discard.size)
        assertEquals(53,s.stock.size)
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
}
