package com.yalla.games.dama

enum class DamaSide { LIGHT, DARK }

data class DamaPiece(val side: DamaSide, val king: Boolean = false)
data class DamaPosition(val row: Int, val col: Int)
data class DamaMove(
    val from: DamaPosition,
    val to: DamaPosition,
    val captured: DamaPosition? = null
)
data class DamaState(
    val board: List<List<DamaPiece?>>,
    val turn: DamaSide = DamaSide.LIGHT,
    val winner: DamaSide? = null,
    val lastMove: DamaMove? = null
)

object DamaEngine {
    private const val SIZE = 8

    fun newGame(): DamaState {
        val board = MutableList(SIZE) { MutableList<DamaPiece?>(SIZE) { null } }
        for (r in 0..2) for (c in 0 until SIZE) {
            if ((r + c) % 2 == 1) board[r][c] = DamaPiece(DamaSide.DARK)
        }
        for (r in 5..7) for (c in 0 until SIZE) {
            if ((r + c) % 2 == 1) board[r][c] = DamaPiece(DamaSide.LIGHT)
        }
        return DamaState(board.map { it.toList() })
    }

    fun legalMoves(state: DamaState, side: DamaSide = state.turn): List<DamaMove> {
        if (state.winner != null || side != state.turn) return emptyList()
        val captures = mutableListOf<DamaMove>()
        val steps = mutableListOf<DamaMove>()
        for (r in 0 until SIZE) for (c in 0 until SIZE) {
            val piece = state.board[r][c] ?: continue
            if (piece.side != side) continue
            val directions = if (piece.king) listOf(-1, 1) else listOf(if (side == DamaSide.LIGHT) -1 else 1)
            for (dr in directions) for (dc in listOf(-1, 1)) {
                val nr = r + dr
                val nc = c + dc
                if (!inside(nr, nc)) continue
                val adjacent = state.board[nr][nc]
                if (adjacent == null) {
                    steps += DamaMove(DamaPosition(r, c), DamaPosition(nr, nc))
                } else if (adjacent.side != side) {
                    val jr = r + 2 * dr
                    val jc = c + 2 * dc
                    if (inside(jr, jc) && state.board[jr][jc] == null) {
                        captures += DamaMove(DamaPosition(r, c), DamaPosition(jr, jc), DamaPosition(nr, nc))
                    }
                }
            }
        }
        return if (captures.isNotEmpty()) captures else steps
    }

    fun play(state: DamaState, move: DamaMove): DamaState {
        require(state.winner == null) { "Game is finished" }
        require(move in legalMoves(state)) { "Illegal move" }
        val board = state.board.map { it.toMutableList() }
        val piece = board[move.from.row][move.from.col] ?: error("No piece at source")
        board[move.from.row][move.from.col] = null
        move.captured?.let { board[it.row][it.col] = null }
        val promoted = !piece.king && (
            (piece.side == DamaSide.LIGHT && move.to.row == 0) ||
            (piece.side == DamaSide.DARK && move.to.row == SIZE - 1)
        )
        board[move.to.row][move.to.col] = piece.copy(king = piece.king || promoted)
        val nextSide = if (state.turn == DamaSide.LIGHT) DamaSide.DARK else DamaSide.LIGHT
        val next = DamaState(board.map { it.toList() }, nextSide, lastMove = move)
        val opponentPieces = board.flatten().filterNotNull().any { it.side == nextSide }
        val opponentMoves = legalMoves(next, nextSide)
        val winner = if (!opponentPieces || opponentMoves.isEmpty()) state.turn else null
        return next.copy(winner = winner)
    }

    private fun inside(row: Int, col: Int) = row in 0 until SIZE && col in 0 until SIZE
}
