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

}
