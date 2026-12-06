package com.yalla.games.basra

import org.junit.Assert.*
import org.junit.Test

class BasraEngineTest {
    @Test fun dealsFourCardsAndFourOnTableForTwoPlayers() {
        val s = BasraEngine.newGame(seed = 7)
        assertEquals(2, s.players.size)
        assertEquals(4, s.players[0].hand.size)
        assertEquals(4, s.players[1].hand.size)
        assertEquals(4, s.table.size)
        assertEquals(40, s.deck.size)
    }

    @Test fun fourPlayerGameDealsFourCardsEachAndUsesTwoTeams() {
        val s = BasraEngine.newGame(listOf("A", "B", "C", "D"), 8)
        assertEquals(4, s.players.size)
        assertTrue(s.players.all { it.hand.size == 4 })
        assertEquals(4, s.table.size)
        assertEquals(32, s.deck.size)
        assertEquals(4, s.captured.size)
        assertEquals(2, s.teamScores.size)
    }

    @Test fun jackSweepsTheTable() {
        val s = BasraEngine.newGame(seed = 1)
        val jack = PlayingCard(11, Suit.SPADES)
        val hand = s.players[0].hand.toMutableList().apply { add(jack) }
        val state = s.copy(players = s.players.toMutableList().also { it[0] = it[0].copy(hand = hand) },
            table = listOf(PlayingCard(3, Suit.CLUBS), PlayingCard(8, Suit.HEARTS)))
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
            players = listOf(BasraPlayer("A", listOf(handCard)), BasraPlayer("B", emptyList())),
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
            table = listOf(tableCard), deck = emptyList(), currentPlayer = 1, lastCapturer = 0
        )
        val finished = BasraEngine.dealNext(state)
        assertTrue(finished.finished)
        assertEquals(listOf(tableCard), finished.captured[0])
        assertTrue(finished.captured[1].isEmpty())
    }

    @Test fun fourPlayerFinalTableGoesToLastCapturerAndScoresTeams() {
        val state = BasraEngine.newGame(listOf("A", "B", "C", "D"), 12).copy(
            players = listOf(BasraPlayer("A", emptyList()), BasraPlayer("B", emptyList()),
                BasraPlayer("C", emptyList()), BasraPlayer("D", emptyList())),
            table = listOf(PlayingCard(1, Suit.HEARTS)), deck = emptyList(),
            currentPlayer = 2, lastCapturer = 1
        )
        val finished = BasraEngine.dealNext(state)
        assertTrue(finished.finished)
        assertEquals(1, finished.captured[1].size)
        assertEquals(2, finished.teamScores.size)
        assertEquals(4, finished.teamScores[1])
    }
    @Test fun nextDealPreservesPlayerAndTeamScores() {
        val previous = BasraEngine.newGame(listOf("A", "B", "C", "D"), 13).copy(
            players = listOf(
                BasraPlayer("A", emptyList(), 12), BasraPlayer("B", emptyList(), 7),
                BasraPlayer("C", emptyList(), 5), BasraPlayer("D", emptyList(), 9)
            ),
            teamScores = listOf(17, 16)
        )
        val next = BasraEngine.nextGame(previous, 14)
        assertEquals(listOf(12, 7, 5, 9), next.players.map { it.score })
        assertEquals(listOf(17, 16), next.teamScores)
        assertFalse(next.finished)
    }


    @Test fun sumCaptureTakesAValidCombination() {
        val played = PlayingCard(7, Suit.SPADES)
        val two = PlayingCard(2, Suit.CLUBS)
        val five = PlayingCard(5, Suit.HEARTS)
        val unrelated = PlayingCard(9, Suit.DIAMONDS)
        val state = BasraEngine.newGame(seed = 21).copy(
            players = listOf(BasraPlayer("A", listOf(played)), BasraPlayer("B", emptyList())),
            table = listOf(two, five, unrelated)
        )

        val result = BasraEngine.play(state, played)

        assertEquals(listOf(two, five), result.captured)
        assertEquals(listOf(unrelated), result.state.table)
        assertFalse(result.basra)
    }

    @Test fun aNonCapturingCardStaysOnTheTable() {
        val played = PlayingCard(4, Suit.SPADES)
        val tableCard = PlayingCard(9, Suit.HEARTS)
        val state = BasraEngine.newGame(seed = 22).copy(
            players = listOf(BasraPlayer("A", listOf(played)), BasraPlayer("B", emptyList())),
            table = listOf(tableCard)
        )

        val result = BasraEngine.play(state, played)

        assertTrue(result.captured.isEmpty())
        assertEquals(listOf(tableCard, played), result.state.table)
        assertNull(result.state.lastCapturer)
    }

    @Test fun jackSweepDoesNotCountAsBasra() {
        val jack = PlayingCard(11, Suit.CLUBS)
        val state = BasraEngine.newGame(seed = 23).copy(
            players = listOf(BasraPlayer("A", listOf(jack)), BasraPlayer("B", emptyList())),
            table = listOf(PlayingCard(3, Suit.HEARTS), PlayingCard(8, Suit.DIAMONDS))
        )

        val result = BasraEngine.play(state, jack)

        assertTrue(result.state.table.isEmpty())
        assertFalse(result.basra)
        assertEquals(0, result.state.basras[0])
    }


    @Test fun legalPlayRemovesCardAndAdvancesTurn() {
        val state = BasraEngine.newGame(seed = 31)
        val played = state.players[0].hand.first()

        val result = BasraEngine.play(state, played)

        assertFalse(result.state.players[0].hand.contains(played))
        assertEquals(3, result.state.players[0].hand.size)
        assertEquals(1, result.state.currentPlayer)
    }

    @Test fun rejectsPlayingAnotherPlayersCard() {
        val state = BasraEngine.newGame(seed = 32)
        val otherPlayersCard = state.players[1].hand.first()

        try {
            BasraEngine.play(state, otherPlayersCard)
            fail("A player must not play a card from another player's hand")
        } catch (_: IllegalArgumentException) {
            // Expected: the selected card is not in the current player's hand.
        }
    }

    @Test fun nextDealDistributesFourCardsToEachTwoPlayerHand() {
        val state = BasraEngine.newGame(seed = 33).copy(
            players = listOf(BasraPlayer("A", emptyList()), BasraPlayer("B", emptyList()))
        )

        val next = BasraEngine.dealNext(state)

        assertEquals(listOf(4, 4), next.players.map { it.hand.size })
        assertEquals(32, next.deck.size)
        assertFalse(next.finished)
    }

    @Test fun nextDealDistributesFourCardsToEachFourPlayerHand() {
        val state = BasraEngine.newGame(listOf("A", "B", "C", "D"), 34).copy(
            players = listOf(
                BasraPlayer("A", emptyList()), BasraPlayer("B", emptyList()),
                BasraPlayer("C", emptyList()), BasraPlayer("D", emptyList())
            )
        )

        val next = BasraEngine.dealNext(state)

        assertEquals(listOf(4, 4, 4, 4), next.players.map { it.hand.size })
        assertEquals(16, next.deck.size)
        assertFalse(next.finished)
    }

}
