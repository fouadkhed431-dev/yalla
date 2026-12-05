package com.yalla.games.dominoes

import kotlin.random.Random

enum class EndSide { LEFT, RIGHT }

data class DominoTile(val id: Int, val first: Int, val second: Int) {
    val pips: Int get() = first + second
    fun flipped() = copy(first = second, second = first)
    fun matches(value: Int) = first == value || second == value
}

data class DominoState(
    val hands: List<List<DominoTile>>,
    val boneyard: List<DominoTile>,
    val chain: List<DominoTile> = emptyList(),
    val currentPlayer: Int = 0,
    val consecutivePasses: Int = 0,
    val winner: Int? = null,
    val roundPoints: Int = 0,
    val message: String = "Player 1 starts",
    val finished: Boolean = false
) {
    val playerCount: Int get() = hands.size
    val leftEnd: Int? get() = chain.firstOrNull()?.first
    val rightEnd: Int? get() = chain.lastOrNull()?.second
}

object DominoesEngine {
    fun newGame(playerCount: Int = 2, random: Random = Random.Default): DominoState {
        require(playerCount in 2..4) { "Dominoes supports 2 to 4 players" }
        val tiles = buildList {
            var id = 0
            for (a in 0..6) for (b in a..6) add(DominoTile(id++, a, b))
        }.shuffled(random)
        val hands = List(playerCount) { player ->
            tiles.drop(player * 7).take(7)
        }
        val boneyard = tiles.drop(playerCount * 7)
        val highestDouble = hands.mapIndexedNotNull { player, hand ->
            hand.filter { it.first == it.second }.maxByOrNull { it.first }?.let { player to it.first }
        }.maxByOrNull { it.second }
        val starter = highestDouble?.first ?: hands.mapIndexed { player, hand ->
            player to hand.maxOf { it.pips }
        }.maxByOrNull { it.second }!!.first
        return DominoState(
            hands = hands,
            boneyard = boneyard,
            currentPlayer = starter,
            message = "Player ${starter + 1} starts"
        )
    }

    fun legalSides(state: DominoState, tile: DominoTile): Set<EndSide> {
        if (state.finished) return emptySet()
        if (state.chain.isEmpty()) return setOf(EndSide.RIGHT)
        val sides = mutableSetOf<EndSide>()
        state.leftEnd?.let { if (tile.matches(it)) sides += EndSide.LEFT }
        state.rightEnd?.let { if (tile.matches(it)) sides += EndSide.RIGHT }
        return sides
    }

    fun play(state: DominoState, player: Int, tileId: Int, side: EndSide): DominoState {
        check(!state.finished) { "Round is finished" }
        check(player == state.currentPlayer) { "It is not this player's turn" }
        val hand = state.hands[player]
        val tile = hand.firstOrNull { it.id == tileId } ?: error("Tile is not in this player's hand")
        check(side in legalSides(state, tile)) { "Tile cannot be placed on that end" }

        val oriented = when {
            state.chain.isEmpty() -> tile
            side == EndSide.RIGHT && tile.first == state.rightEnd -> tile
            side == EndSide.RIGHT -> tile.flipped()
            side == EndSide.LEFT && tile.second == state.leftEnd -> tile
            else -> tile.flipped()
        }
        val newChain = when (side) {
            EndSide.LEFT -> listOf(oriented) + state.chain
            EndSide.RIGHT -> state.chain + oriented
        }
        val newHands = state.hands.toMutableList().also {
            it[player] = hand.filterNot { held -> held.id == tileId }
        }
        if (newHands[player].isEmpty()) {
            val points = newHands.indices.filter { it != player }.sumOf { p -> newHands[p].sumOf(DominoTile::pips) }
            return state.copy(
                hands = newHands, chain = newChain, winner = player,
                roundPoints = points, message = "Player ${player + 1} wins · +$points points",
                finished = true, consecutivePasses = 0
            )
        }
        return state.copy(
            hands = newHands, chain = newChain,
            currentPlayer = (player + 1) % state.playerCount,
            consecutivePasses = 0,
            message = "Player ${((player + 1) % state.playerCount) + 1}'s turn"
        )
    }

    fun draw(state: DominoState, player: Int): DominoState {
        check(!state.finished) { "Round is finished" }
        check(player == state.currentPlayer) { "It is not this player's turn" }
        check(state.hands[player].none { legalSides(state, it).isNotEmpty() }) {
            "You already have a playable tile"
        }
        check(state.boneyard.isNotEmpty()) { "No tiles left to draw; pass instead" }
        val drawn = state.boneyard.first()
        val newHand = state.hands[player] + drawn
        return state.copy(
            hands = state.hands.toMutableList().also { it[player] = newHand },
            boneyard = state.boneyard.drop(1),
            message = if (legalSides(state.copy(hands = state.hands.toMutableList().also { it[player] = newHand }), drawn).isNotEmpty())
                "Player ${player + 1} drew a playable tile" else "Player ${player + 1} drew a tile"
        )
    }

    fun pass(state: DominoState, player: Int): DominoState {
        check(!state.finished) { "Round is finished" }
        check(player == state.currentPlayer) { "It is not this player's turn" }
        check(state.boneyard.isEmpty()) { "Draw while tiles remain" }
        check(state.hands[player].none { legalSides(state, it).isNotEmpty() }) {
            "A playable tile is available"
        }
        val passes = state.consecutivePasses + 1
        if (passes >= state.playerCount) {
            val totals = state.hands.map { hand -> hand.sumOf(DominoTile::pips) }
            val winner = totals.indices.minByOrNull { totals[it] }!!
            val points = totals.indices.filter { it != winner }.sumOf { totals[it] }
            return state.copy(
                winner = winner, roundPoints = points, consecutivePasses = passes,
                message = "Blocked game · Player ${winner + 1} wins · +$points points",
                finished = true
            )
        }
        val next = (player + 1) % state.playerCount
        return state.copy(
            currentPlayer = next, consecutivePasses = passes,
            message = "Player ${player + 1} passed · Player ${next + 1}'s turn"
        )
    }
}
