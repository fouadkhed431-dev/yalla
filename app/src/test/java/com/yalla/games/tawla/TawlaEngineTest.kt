package com.yalla.games.tawla

import org.junit.Assert.*
import org.junit.Test

class TawlaEngineTest {
    @Test fun initialPositionHasFifteenCheckersEach() {
        val s = TawlaEngine.newGame()
        assertEquals(15, s.points.sumOf { it.coerceAtLeast(0) })
        assertEquals(15, s.points.sumOf { (-it).coerceAtLeast(0) })
    }

    @Test fun doublesProvideFourMoves() {
        val s = TawlaEngine.roll(TawlaEngine.newGame(), 3, 3)
        assertEquals(4, s.dice.size)
        assertTrue(TawlaEngine.legalMoves(s).all { it.die == 3 })
    }

    @Test fun opponentBlockerPreventsLanding() {
        val s = TawlaEngine.newGame().copy(points = TawlaEngine.newGame().points.toMutableList().also { it[2] = -2 })
        val rolled = TawlaEngine.roll(s, 2, 4)
        assertFalse(TawlaEngine.legalMoves(rolled).any { it.to == 2 })
    }

    @Test fun whiteCanEnterFromBarAtCorrectPoint() {
        val s = TawlaEngine.newGame().copy(whiteBar = 1)
        val rolled = TawlaEngine.roll(s, 3, 5)
        assertTrue(TawlaEngine.legalMoves(rolled).any { it.from == null && it.to == 21 && it.die == 3 })
    }

    @Test fun mustUseBothDiceWhenASequenceAllowsIt() {
        val board = MutableList(24) { 0 }.also { it[0] = 1; it[2] = -2; it[5] = -2 }
        val state = TawlaState(points = board, whiteBar = 1)
        val rolled = TawlaEngine.roll(state, 5, 2)
        val legal = TawlaEngine.legalMoves(rolled)
        assertTrue(legal.isNotEmpty())
        assertTrue(legal.all { it.die == 5 })
        val afterFirst = TawlaEngine.play(rolled, legal.first())
        assertEquals(listOf(2), afterFirst.dice)
        assertTrue(TawlaEngine.legalMoves(afterFirst).isNotEmpty())
    }

    @Test fun mustUseHigherDieWhenOnlyOneCanBePlayed() {
        val board = MutableList(24) { 0 }.also { it[0] = 1; it[2] = -2; it[5] = -2; it[21] = -2 }
        val state = TawlaState(points = board, whiteBar = 1)
        val rolled = TawlaEngine.roll(state, 2, 5)
        val legal = TawlaEngine.legalMoves(rolled)
        assertTrue(legal.isNotEmpty())
        assertTrue(legal.all { it.die == 5 })
    }
    @Test fun whiteOversizedBearOffRequiresNoCheckerOnHigherHomePoint() {
        val allowedBoard = MutableList(24) { 0 }.also { it[20] = 1 }
        val allowed = TawlaEngine.roll(
            TawlaState(points = allowedBoard, turn = TawlaSide.WHITE), 6, 1
        )
        assertTrue(TawlaEngine.legalMoves(allowed).any { it.from == 20 && it.to == null && it.die == 6 })

        val blockedBoard = MutableList(24) { 0 }.also { it[18] = 1; it[20] = 1 }
        val blocked = TawlaEngine.roll(
            TawlaState(points = blockedBoard, turn = TawlaSide.WHITE), 6, 1
        )
        assertFalse(TawlaEngine.legalMoves(blocked).any { it.from == 20 && it.to == null && it.die == 6 })
    }

    @Test fun blackOversizedBearOffRequiresNoCheckerOnHigherHomePoint() {
        val allowedBoard = MutableList(24) { 0 }.also { it[3] = -1 }
        val allowed = TawlaEngine.roll(
            TawlaState(points = allowedBoard, turn = TawlaSide.BLACK), 6, 1
        )
        assertTrue(TawlaEngine.legalMoves(allowed).any { it.from == 3 && it.to == null && it.die == 6 })

        val blockedBoard = MutableList(24) { 0 }.also { it[3] = -1; it[5] = -1 }
        val blocked = TawlaEngine.roll(
            TawlaState(points = blockedBoard, turn = TawlaSide.BLACK), 6, 1
        )
        assertFalse(TawlaEngine.legalMoves(blocked).any { it.from == 3 && it.to == null && it.die == 6 })
    }

}
