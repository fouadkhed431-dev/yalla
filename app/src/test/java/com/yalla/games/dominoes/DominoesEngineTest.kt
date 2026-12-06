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


    @Test fun fourPlayerTurnOrderCyclesAroundTheTable() {
        val state = DominoState(
            hands = listOf(
                listOf(DominoTile(1, 6, 6), DominoTile(11, 0, 0)),
                listOf(DominoTile(2, 6, 5), DominoTile(12, 0, 0)),
                listOf(DominoTile(3, 5, 4), DominoTile(13, 0, 0)),
                listOf(DominoTile(4, 4, 3), DominoTile(14, 0, 0))
            ),
            boneyard = emptyList(),
            currentPlayer = 0
        )
        val first = DominoesEngine.play(state, 0, 1, EndSide.RIGHT)
        assertEquals(1, first.currentPlayer)
        val second = DominoesEngine.play(first, 1, 2, EndSide.RIGHT)
        assertEquals(2, second.currentPlayer)
        val third = DominoesEngine.play(second, 2, 3, EndSide.RIGHT)
        assertEquals(3, third.currentPlayer)
        val fourth = DominoesEngine.play(third, 3, 4, EndSide.RIGHT)
        assertFalse(fourth.finished)
        assertEquals(0, fourth.currentPlayer)
    }

    @Test fun matchingTileCanBePlacedOnBothEndsWhenBothMatch() {
        val tile = DominoTile(7, 2, 5)
        val state = DominoState(
            hands = listOf(listOf(tile), emptyList()),
            boneyard = emptyList(),
            chain = listOf(DominoTile(1, 2, 5)),
            currentPlayer = 0
        )
        assertEquals(setOf(EndSide.LEFT, EndSide.RIGHT), DominoesEngine.legalSides(state, tile))
    }

    @Test fun fourConsecutivePassesEndBlockedFourPlayerRound() {
        val state = DominoState(
            hands = listOf(
                listOf(DominoTile(1, 1, 1)),
                listOf(DominoTile(2, 2, 2)),
                listOf(DominoTile(3, 3, 3)),
                listOf(DominoTile(4, 4, 4))
            ),
            boneyard = emptyList(),
            chain = listOf(DominoTile(0, 0, 0)),
            currentPlayer = 0
        )
        val p1 = DominoesEngine.pass(state, 0)
        val p2 = DominoesEngine.pass(p1, 1)
        val p3 = DominoesEngine.pass(p2, 2)
        val finished = DominoesEngine.pass(p3, 3)
        assertTrue(finished.finished)
        assertEquals(0, finished.winner)
        assertEquals(18, finished.roundPoints)
    }
}
