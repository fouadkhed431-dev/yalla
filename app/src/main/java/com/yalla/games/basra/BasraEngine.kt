package com.yalla.games.basra

enum class Suit { CLUBS, DIAMONDS, HEARTS, SPADES }
data class PlayingCard(val rank: Int, val suit: Suit) {
    val label: String get() = when (rank) {
        1 -> "A"; 11 -> "J"; 12 -> "Q"; 13 -> "K"; else -> rank.toString()
    }
    val points: Int get() = when {
        rank == 1 || rank == 11 -> 1
        suit == Suit.DIAMONDS && rank == 10 -> 2
        suit == Suit.CLUBS && rank == 2 -> 1
        else -> 0
    }
}
data class BasraPlayer(val name: String, val hand: List<PlayingCard>, val score: Int = 0)
data class BasraState(
    val players: List<BasraPlayer>,
    val table: List<PlayingCard>,
    val deck: List<PlayingCard>,
    val currentPlayer: Int = 0,
    val captured: List<List<PlayingCard>> = listOf(emptyList(), emptyList()),
    val basras: List<Int> = listOf(0, 0),
    val finished: Boolean = false,
    val lastCapturer: Int? = null
)
data class BasraResult(val state: BasraState, val captured: List<PlayingCard>, val basra: Boolean)

object BasraEngine {
    fun newGame(names: List<String> = listOf("أنت", "صاحبك"), seed: Long? = null): BasraState {
        require(names.size == 2)
        val cards = Suit.values().flatMap { suit -> (1..13).map { PlayingCard(it, suit) } }.toMutableList()
        if (seed == null) cards.shuffle() else cards.shuffle(kotlin.random.Random(seed))
        val hands = names.indices.map { i -> BasraPlayer(names[i], cards.subList(i * 4, i * 4 + 4).toList()) }
        return BasraState(hands, cards.subList(8, 12).toList(), cards.drop(12))
    }

    fun play(state: BasraState, card: PlayingCard): BasraResult {
        require(!state.finished)
        val player = state.currentPlayer
        require(card in state.players[player].hand)
        val remainingHand = state.players[player].hand - card
        val matching = state.table.filter { it.rank == card.rank }
        val sumCapture = if (matching.isEmpty()) findSumCapture(state.table, card.rank) else emptyList()
        val taken = when {
            card.rank == 11 -> state.table
            matching.isNotEmpty() -> matching
            sumCapture.isNotEmpty() -> sumCapture
            else -> emptyList()
        }
        val newTable = if (taken.isEmpty()) state.table + card else state.table - taken
        val cleared = taken.isNotEmpty() && newTable.isEmpty() && card.rank != 11
        val captured = state.captured.mapIndexed { i, list ->
            if (i == player) list + taken + card else list
        }
        val hands = state.players.toMutableList()
        hands[player] = hands[player].copy(hand = remainingHand)
        val result = state.copy(
            players = hands,
            table = newTable,
            captured = captured,
            basras = state.basras.mapIndexed { i, n -> if (i == player && cleared) n + 1 else n },
            currentPlayer = 1 - player,
            lastCapturer = if (taken.isNotEmpty()) player else state.lastCapturer
        )
        return BasraResult(result, taken, cleared)
    }

    fun dealNext(state: BasraState): BasraState {
        if (state.deck.isEmpty() && state.players.all { it.hand.isEmpty() }) {
            val recipient = state.lastCapturer ?: (1 - state.currentPlayer)
            val last = state.captured.mapIndexed { i, cards -> cards + if (i == recipient) state.table else emptyList() }
            val scores = state.players.mapIndexed { i, p ->
                val cards = last[i]
                p.copy(score = p.score + cards.sumOf { it.points } + state.basras[i] * 10 +
                    if (cards.size > last[1 - i].size) 3 else 0)
            }
            return state.copy(players = scores, table = emptyList(), captured = last, finished = true)
        }
        if (state.players.any { it.hand.isNotEmpty() }) return state
        val count = minOf(4, state.deck.size / 2)
        if (count == 0) return state.copy(players = state.players.map { it.copy(hand = emptyList()) })
        val hands = state.players.mapIndexed { i, p ->
            p.copy(hand = state.deck.drop(i * count).take(count))
        }
        return state.copy(players = hands, deck = state.deck.drop(count * 2))
    }

    private fun findSumCapture(table: List<PlayingCard>, target: Int): List<PlayingCard> {
        if (target !in 1..10 || table.isEmpty()) return emptyList()
        val eligible = table.filter { it.rank in 1..10 }
        fun search(index: Int, remaining: Int, chosen: List<PlayingCard>): List<PlayingCard>? {
            if (remaining == 0) return chosen
            if (remaining < 0 || index >= eligible.size) return null
            for (i in index until eligible.size) {
                val card = eligible[i]
                val result = search(i + 1, remaining - card.rank, chosen + card)
                if (result != null) return result
            }
            return null
        }
        return search(0, target, emptyList()).orEmpty()
    }
}
