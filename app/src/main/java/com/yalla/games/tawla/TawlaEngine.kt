package com.yalla.games.tawla

import kotlin.random.Random

enum class TawlaSide { WHITE, BLACK }
data class TawlaMove(val from: Int?, val to: Int?, val die: Int)
data class TawlaState(
    val points: List<Int>,
    val whiteBar: Int = 0,
    val blackBar: Int = 0,
    val whiteOff: Int = 0,
    val blackOff: Int = 0,
    val turn: TawlaSide = TawlaSide.WHITE,
    val dice: List<Int> = emptyList(),
    val winner: TawlaSide? = null,
    val message: String = "Roll the dice"
)

object TawlaEngine {
    fun newGame(): TawlaState {
        val board = MutableList(24) { 0 }
        board[0] = 2; board[11] = 5; board[16] = 3; board[18] = 5
        board[23] = -2; board[12] = -5; board[7] = -3; board[5] = -5
        return TawlaState(board)
    }

    fun roll(s: TawlaState, d1: Int, d2: Int): TawlaState {
        require(s.winner == null && s.dice.isEmpty() && d1 in 1..6 && d2 in 1..6)
        val dice = if (d1 == d2) List(4) { d1 } else listOf(d1, d2)
        val next = s.copy(dice = dice, message = "Use the maximum number of dice")
        return if (legalMoves(next).isEmpty()) next.copy(turn = other(s.turn), dice = emptyList(),
            message = "No legal move · turn passed") else next
    }

    fun rollRandom(s: TawlaState, random: Random = Random.Default) =
        roll(s, random.nextInt(1, 7), random.nextInt(1, 7))

    private fun rawLegalMoves(s: TawlaState, dice: List<Int>): List<TawlaMove> {
        if (s.winner != null || dice.isEmpty()) return emptyList()
        val white = s.turn == TawlaSide.WHITE
        val bar = if (white) s.whiteBar else s.blackBar
        val moves = mutableListOf<TawlaMove>()
        for (die in dice.distinct()) {
            if (bar > 0) {
                val to = if (white) 24 - die else die - 1
                if (to in 0..23 && !blocked(s, to)) moves += TawlaMove(null, to, die)
            } else {
                for (from in 0..23) {
                    val count = s.points[from]
                    if (if (white) count <= 0 else count >= 0) continue
                    val to = from + (if (white) die else -die)
                    if (to in 0..23) {
                        if (!blocked(s, to)) moves += TawlaMove(from, to, die)
                    } else if (canBearOff(s, from, die)) moves += TawlaMove(from, null, die)
                }
            }
        }
        return moves.distinctBy { Triple(it.from, it.to, it.die) }
    }

    fun legalMoves(s: TawlaState): List<TawlaMove> {
        if (s.winner != null || s.dice.isEmpty()) return emptyList()
        val sequences = legalSequences(s, s.dice)
        val maxUsed = sequences.maxOfOrNull { it.size } ?: 0
        if (maxUsed == 0) return emptyList()
        var optimal = sequences.filter { it.size == maxUsed }
        if (maxUsed == 1 && s.dice.size == 2 && s.dice[0] != s.dice[1]) {
            val high = s.dice.maxOrNull()!!
            if (optimal.any { it.first().die == high }) optimal = optimal.filter { it.first().die == high }
        }
        return optimal.map { it.first() }.distinctBy { Triple(it.from, it.to, it.die) }
    }

    private fun legalSequences(s: TawlaState, dice: List<Int>): List<List<TawlaMove>> {
        if (dice.isEmpty()) return listOf(emptyList())
        val moves = rawLegalMoves(s, dice)
        if (moves.isEmpty()) return listOf(emptyList())
        val all = mutableListOf<List<TawlaMove>>()
        for (move in moves) {
            val remaining = dice.toMutableList().also { it.remove(move.die) }
            val after = applyRaw(s, move, remaining)
            val tails = legalSequences(after, remaining)
            tails.forEach { tail -> all += listOf(move) + tail }
        }
        val max = all.maxOfOrNull { it.size } ?: 0
        return all.filter { it.size == max }
    }

    private fun blocked(s: TawlaState, to: Int) =
        if (s.turn == TawlaSide.WHITE) s.points[to] <= -2 else s.points[to] >= 2

    private fun canBearOff(s: TawlaState, from: Int, die: Int): Boolean {
        val white = s.turn == TawlaSide.WHITE
        if (white) {
            if (s.whiteBar > 0 || s.points.take(18).any { it > 0 }) return false
            val distance = 24 - from
            return die == distance || (die > distance && (18 until from).none { s.points[it] > 0 })
        } else {
            if (s.blackBar > 0 || s.points.drop(6).any { it < 0 }) return false
            val distance = from + 1
            return die == distance || (die > distance && (from + 1..5).none { s.points[it] < 0 })
        }
    }

    private fun applyRaw(s: TawlaState, move: TawlaMove, remaining: List<Int>): TawlaState {
        val board = s.points.toMutableList()
        var whiteBar = s.whiteBar
        var blackBar = s.blackBar
        var whiteOff = s.whiteOff
        var blackOff = s.blackOff
        val white = s.turn == TawlaSide.WHITE
        if (move.from == null) {
            if (white) whiteBar-- else blackBar--
        } else board[move.from] -= if (white) 1 else -1
        if (move.to == null) {
            if (white) whiteOff++ else blackOff++
        } else {
            if (white && board[move.to] == -1) { board[move.to] = 0; blackBar++ }
            if (!white && board[move.to] == 1) { board[move.to] = 0; whiteBar++ }
            board[move.to] += if (white) 1 else -1
        }
        return s.copy(points = board, whiteBar = whiteBar, blackBar = blackBar,
            whiteOff = whiteOff, blackOff = blackOff, dice = remaining)
    }

    fun play(s: TawlaState, move: TawlaMove): TawlaState {
        require(move in legalMoves(s)) { "Illegal backgammon move · use the maximum dice and higher-die rule" }
        val next = applyRaw(s, move, s.dice.toMutableList().also { it.remove(move.die) })
        val winner = if (next.whiteOff == 15) TawlaSide.WHITE else if (next.blackOff == 15) TawlaSide.BLACK else null
        if (winner != null) return next.copy(winner = winner, message = "${winner.name} wins!")
        if (next.dice.isEmpty() || legalMoves(next).isEmpty()) {
            return next.copy(turn = other(s.turn), dice = emptyList(),
                message = "Turn complete · ${other(s.turn).name} to roll")
        }
        return next.copy(message = "Continue · remaining dice: ${next.dice.joinToString(", ")}")
    }

    private fun other(side: TawlaSide) =
        if (side == TawlaSide.WHITE) TawlaSide.BLACK else TawlaSide.WHITE
}
