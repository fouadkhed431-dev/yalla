package com.yalla.games.dominoes

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class DominoesEngineTest {
    @Test fun doubleSixSetContainsTwentyEightUniqueTiles() {
        val state = DominoesEngine.newGame(2, Random(7))
        val all = state.hands.flatten() + state.boneyard
        assertEquals(28, all.size)
        assertEquals(28, all.map { it.id }.toSet().size)
    }

    @Test fun dealsSevenTilesToEachPlayer() {
        val state = DominoesEngine.newGame(4, Random(9))
        assertEquals(listOf(7, 7, 7, 7), state.hands.map { it.size })
        assertTrue(state.boneyard.isEmpty())
    }

    @Test fun firstTileCanBePlayedOnRight() {
        val state = DominoesEngine.newGame(2, Random(3))
        val player = state.currentPlayer
        val tile = state.hands[player].first()
        val next = DominoesEngine.play(state, player, tile.id, EndSide.RIGHT)
        assertEquals(tile.id, next.chain.single().id)
        assertEquals((player + 1) % state.playerCount, next.currentPlayer)
    }

    @Test fun rejectsOutOfTurnMove() {
        val state = DominoesEngine.newGame(2, Random(3))
        val tile = state.hands[0].first()
        try {
            DominoesEngine.play(state, 1, tile.id, EndSide.RIGHT)
            fail("Expected out-of-turn move to be rejected")
        } catch (_: IllegalStateException) { }
    }

    @Test fun allTilesAreDistributedExactlyOnce() {
        val state = DominoesEngine.newGame(3, Random(11))
        val ids = state.hands.flatten().map { it.id } + state.boneyard.map { it.id }
        assertEquals(28, ids.size)
        assertEquals(28, ids.toSet().size)
    }
    @Test fun drawingKeepsTheTurnUntilPlayableTileIsFound() {
        val state = DominoState(
            hands = listOf(listOf(DominoTile(1, 1, 1)), listOf(DominoTile(2, 2, 2))),
            boneyard = listOf(DominoTile(3, 3, 3)),
            chain = listOf(DominoTile(0, 0, 0)),
            currentPlayer = 0
        )
        val drawn = DominoesEngine.draw(state, 0)
        assertEquals(0, drawn.currentPlayer)
        assertEquals(2, drawn.hands[0].size)
        assertTrue(drawn.boneyard.isEmpty())
    }

    @Test fun blockedRoundAwardsPointsToPlayerWithFewestPips() {
        val state = DominoState(
            hands = listOf(listOf(DominoTile(1, 1, 1)), listOf(DominoTile(2, 2, 2))),
            boneyard = emptyList(),
            chain = listOf(DominoTile(0, 0, 0)),
            currentPlayer = 0
        )
        val firstPass = DominoesEngine.pass(state, 0)
        val finished = DominoesEngine.pass(firstPass, 1)
        assertTrue(finished.finished)
        assertEquals(0, finished.winner)
        assertEquals(4, finished.roundPoints)
    }

    @Test fun leftPlacementPreservesMatchingEndOrientation() {
        val tile = DominoTile(9, 4, 2)
        val state = DominoState(
            hands = listOf(listOf(tile), emptyList()),
            boneyard = emptyList(),
            chain = listOf(DominoTile(0, 2, 5)),
            currentPlayer = 0
        )
        val next = DominoesEngine.play(state, 0, tile.id, EndSide.LEFT)
        assertEquals(tile, next.chain.first())
    }

}
