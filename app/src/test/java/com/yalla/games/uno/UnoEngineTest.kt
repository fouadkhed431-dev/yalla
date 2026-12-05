package com.yalla.games.uno

import org.junit.Assert.*
import org.junit.Test

class UnoEngineTest {
    @Test fun standardDeckHas108CardsAndSevenPerPlayer() {
        val s = UnoEngine.newGame(listOf("A","B","C","D"), 9)
        assertEquals(7, s.players.first().hand.size)
        assertEquals(108 - 28 - 1, s.drawPile.size)
        assertEquals(1, s.discardPile.size)
    }
    @Test fun matchingColorCanBePlayed() {
        val s = UnoEngine.newGame(listOf("A","B"), 2)
        val top = s.discardPile.last()
        val card = UnoCard(top.color, UnoKind.NUMBER, 7, 999)
        val state = s.copy(players = s.players.toMutableList().also { it[0] = it[0].copy(hand = listOf(card)) })
        assertTrue(UnoEngine.canPlay(state, card))
    }
    @Test fun wildRequiresColorChoice() {
        val s = UnoEngine.newGame(listOf("A","B"), 3)
        val wild = UnoCard(null, UnoKind.WILD, id = 999)
        val state = s.copy(players = s.players.toMutableList().also { it[0] = it[0].copy(hand = listOf(wild)) })
        try { UnoEngine.play(state, wild); fail("Color choice required") }
        catch (_: IllegalArgumentException) { }
        assertEquals(UnoColor.RED, UnoEngine.play(state, wild, UnoColor.RED).activeColor)
    }
    @Test fun reverseChangesDirectionAndSkipsInTwoPlayerGame() {
        val reverse = UnoCard(UnoColor.RED, UnoKind.REVERSE, id = 999)
        val state = UnoEngine.newGame(listOf("A","B"), 11).copy(
            players = UnoEngine.newGame(listOf("A","B"), 11).players.toMutableList().also {
                it[0] = it[0].copy(hand = listOf(reverse))
            },
            activeColor = UnoColor.RED
        )
        val next = UnoEngine.play(state, reverse)
        assertEquals(0, next.currentPlayer)
        assertEquals(-1, next.direction)
    }

    @Test fun wildDrawFourCannotBePlayedWhenMatchingColorIsHeld() {
        val wildFour = UnoCard(null, UnoKind.WILD_DRAW_FOUR, id = 997)
        val matching = UnoCard(UnoColor.BLUE, UnoKind.NUMBER, 3, 996)
        val state = UnoEngine.newGame(listOf("A","B"), 12).copy(
            players = UnoEngine.newGame(listOf("A","B"), 12).players.toMutableList().also {
                it[0] = it[0].copy(hand = listOf(wildFour, matching))
            },
            activeColor = UnoColor.BLUE
        )
        assertFalse(UnoEngine.canPlay(state, wildFour))
    }

    @Test fun normalDrawKeepsTurnAndOnlyDrawnCardCanBePlayed() {
        val base = UnoEngine.newGame(listOf("A", "B"), 14)
        val drawn = UnoEngine.draw(base)
        assertEquals(base.currentPlayer, drawn.currentPlayer)
        assertNotNull(drawn.drawnCardId)
        val other = drawn.players[0].hand.first { it.id != drawn.drawnCardId }
        assertFalse(UnoEngine.canPlay(drawn, other))
        val drawnCard = drawn.players[0].hand.first { it.id == drawn.drawnCardId }
        if (UnoEngine.canPlay(drawn, drawnCard)) {
            val chosen = if (drawnCard.color == null) UnoColor.RED else null
            val played = UnoEngine.play(drawn, drawnCard, chosen)
            assertNull(played.drawnCardId)
        } else {
            val passed = UnoEngine.passAfterDraw(drawn)
            assertNotEquals(drawn.currentPlayer, passed.currentPlayer)
            assertNull(passed.drawnCardId)
        }
    }

    @Test fun penaltyDrawAdvancesTurnImmediately() {
        val base = UnoEngine.newGame(listOf("A", "B"), 15)
        val drawTwo = UnoCard(base.activeColor, UnoKind.DRAW_TWO, id = 1001)
        val state = base.copy(
            players = base.players.toMutableList().also { it[0] = it[0].copy(hand = listOf(drawTwo)) },
            pendingDraw = 2
        )
        val next = UnoEngine.draw(state)
        assertEquals(1, next.currentPlayer)
        assertEquals(0, next.pendingDraw)
        assertNull(next.drawnCardId)
        assertEquals(3, next.players[0].hand.size)
    }

    @Test fun supportsMaximumTenPlayers() {
        val s = UnoEngine.newGame((1..10).map { "P$it" }, 101)
        assertEquals(10, s.players.size)
        assertTrue(s.players.all { it.hand.size == 7 })
        assertEquals(37, s.drawPile.size)
    }

    @Test fun onlyWildCardsCanChangeTheActiveColor() {
        val card = UnoCard(UnoColor.RED, UnoKind.NUMBER, 3, 900)
        val top = UnoCard(UnoColor.RED, UnoKind.NUMBER, 1, 901)
        val state = UnoState(
            players = listOf(UnoPlayer("A", listOf(card)), UnoPlayer("B", emptyList())),
            drawPile = emptyList(),
            discardPile = listOf(top),
            activeColor = UnoColor.RED
        )
        try {
            UnoEngine.play(state, card, UnoColor.BLUE)
            fail("A normal card cannot choose a new color")
        } catch (_: IllegalArgumentException) { }
    }

}
