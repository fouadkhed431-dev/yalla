package com.yalla.games.chess

import org.junit.Assert.*
import org.junit.Test

class ChessEngineTest {
    @Test fun startsWithStandardPositionAndTwentyLegalMoves() {
        val s=ChessEngine.newGame()
        assertEquals(16,s.board.flatten().filterNotNull().count{it.side==ChessSide.WHITE})
        assertEquals(16,s.board.flatten().filterNotNull().count{it.side==ChessSide.BLACK})
        assertEquals(20,ChessEngine.legalMoves(s).size)
    }
    @Test fun pawnCanAdvanceOneOrTwoSquaresInitially() {
        val s=ChessEngine.newGame()
        val moves=ChessEngine.legalMoves(s,ChessSquare(6,4))
        assertEquals(setOf(ChessSquare(5,4),ChessSquare(4,4)),moves.map{it.to}.toSet())
    }
    @Test fun turnChangesAfterLegalMove() {
        val s=ChessEngine.newGame()
        val n=ChessEngine.play(s,ChessMove(ChessSquare(6,4),ChessSquare(4,4)))
        assertEquals(ChessSide.BLACK,n.turn)
    }
    @Test fun rejectsMoveThatLeavesKingInCheck() {
        val b=MutableList(8){MutableList<ChessPiece?>(8){null}}
        b[7][4]=ChessPiece(ChessSide.WHITE,ChessType.KING)
        b[0][4]=ChessPiece(ChessSide.BLACK,ChessType.ROOK)
        b[6][4]=ChessPiece(ChessSide.WHITE,ChessType.ROOK)
        b[0][0]=ChessPiece(ChessSide.BLACK,ChessType.KING)
        val s=ChessState(b.map{it.toList()})
        assertTrue(ChessEngine.legalMoves(s,ChessSquare(6,4)).all { it.to.col == 4 })
    }
    @Test fun detectsCheckmate() {
        var s=ChessEngine.newGame()
        s=ChessEngine.play(s,ChessMove(ChessSquare(6,5),ChessSquare(5,5)))
        s=ChessEngine.play(s,ChessMove(ChessSquare(1,4),ChessSquare(3,4)))
        s=ChessEngine.play(s,ChessMove(ChessSquare(6,6),ChessSquare(4,6)))
        s=ChessEngine.play(s,ChessMove(ChessSquare(0,3),ChessSquare(4,7)))
        assertEquals(ChessSide.BLACK,s.winner)
    }
}
