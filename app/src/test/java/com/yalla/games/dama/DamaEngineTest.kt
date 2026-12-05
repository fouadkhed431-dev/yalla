package com.yalla.games.dama

import org.junit.Assert.*
import org.junit.Test

class DamaEngineTest {
    @Test fun startsWithTwelvePiecesPerSide() {
        val state = DamaEngine.newGame()
        assertEquals(12, state.board.flatten().filterNotNull().count { it.side == DamaSide.LIGHT })
        assertEquals(12, state.board.flatten().filterNotNull().count { it.side == DamaSide.DARK })
    }

    @Test fun lightMovesTowardTopAndDarkTowardBottom() {
        val state = DamaEngine.newGame()
        val lightMoves = DamaEngine.legalMoves(state, DamaSide.LIGHT)
        assertTrue(lightMoves.isNotEmpty())
        assertTrue(lightMoves.all { it.to.row < it.from.row })
    }

    @Test fun rejectsMoveOutOfTurn() {
        val state = DamaEngine.newGame()
        val darkMove = DamaMove(DamaPosition(2, 1), DamaPosition(3, 0))
        try {
            DamaEngine.play(state, darkMove)
            fail("Expected illegal move")
        } catch (_: IllegalArgumentException) { }
    }

    @Test fun mandatoryCaptureSuppressesOrdinaryMoves() {
        val board = MutableList(8) { MutableList<DamaPiece?>(8) { null } }
        board[5][0] = DamaPiece(DamaSide.LIGHT)
        board[4][1] = DamaPiece(DamaSide.DARK)
        board[5][4] = DamaPiece(DamaSide.LIGHT)
        val state = DamaState(board.map { it.toList() })
        val moves = DamaEngine.legalMoves(state)
        assertEquals(1, moves.size)
        assertNotNull(moves.single().captured)
    }

    @Test fun reachingBackRowPromotesToKing() {
        val board = MutableList(8) { MutableList<DamaPiece?>(8) { null } }
        board[1][2] = DamaPiece(DamaSide.LIGHT)
        val state = DamaState(board.map { it.toList() })
        val move = DamaMove(DamaPosition(1, 2), DamaPosition(0, 1))
        val next = DamaEngine.play(state, move)
        assertTrue(next.board[0][1]!!.king)
    }
}
