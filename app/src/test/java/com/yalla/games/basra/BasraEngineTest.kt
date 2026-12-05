package com.yalla.games.basra

import org.junit.Assert.*
import org.junit.Test

class BasraEngineTest {
    @Test fun dealsFourCardsAndFourOnTable() {
        val s = BasraEngine.newGame(seed = 7)
        assertEquals(4, s.players[0].hand.size)
        assertEquals(4, s.players[1].hand.size)
        assertEquals(4, s.table.size)
        assertEquals(40, s.deck.size)
    }
    @Test fun jackSweepsTheTable() {
        val s = BasraEngine.newGame(seed = 1)
        val jack = PlayingCard(11, Suit.SPADES)
        val hand = s.players[0].hand.toMutableList().apply { add(jack) }
        val state = s.copy(players = s.players.toMutableList().also { it[0] = it[0].copy(hand = hand) }, table = listOf(PlayingCard(3, Suit.CLUBS), PlayingCard(8, Suit.HEARTS)))
        val result = BasraEngine.play(state, jack)
        assertTrue(result.state.table.isEmpty())
        assertEquals(2, result.captured.size)
    }
    @Test fun matchingRankCapturesCard() {
        val s = BasraEngine.newGame(seed = 2)
        val card = s.players[0].hand.first()
        val target = PlayingCard(card.rank, Suit.values().first { it != card.suit })
        val result = BasraEngine.play(s.copy(table = listOf(target)), card)
        assertTrue(result.state.table.isEmpty())
        assertEquals(listOf(target), result.captured)
    }
    @Test fun faceCardsDoNotCountAsTenInSumCapture() {
        val handCard = PlayingCard(5, Suit.SPADES)
        val five = PlayingCard(5, Suit.CLUBS)
        val king = PlayingCard(13, Suit.HEARTS)
        val state = BasraEngine.newGame(seed = 5).copy(
            players = listOf(
                BasraPlayer("A", listOf(handCard)),
                BasraPlayer("B", emptyList())
            ),
            table = listOf(king, five)
        )
        val result = BasraEngine.play(state, handCard)
        assertEquals(listOf(five), result.captured)
        assertEquals(listOf(king), result.state.table)
    }

    @Test fun finalTableGoesToLastPlayerWhoCaptured() {
        val tableCard = PlayingCard(7, Suit.HEARTS)
        val state = BasraEngine.newGame(seed = 6).copy(
            players = listOf(BasraPlayer("A", emptyList()), BasraPlayer("B", emptyList())),
            table = listOf(tableCard),
            deck = emptyList(),
            currentPlayer = 1,
            lastCapturer = 0
        )
        val finished = BasraEngine.dealNext(state)
        assertTrue(finished.finished)
        assertEquals(listOf(tableCard), finished.captured[0])
        assertTrue(finished.captured[1].isEmpty())
    }

}
