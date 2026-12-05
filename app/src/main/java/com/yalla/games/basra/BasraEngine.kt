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
    val captured: List<List<PlayingCard>> = List(players.size) { emptyList() },
    val basras: List<Int> = List(players.size) { 0 },
    val finished: Boolean = false,
    val lastCapturer: Int? = null,
    val teamScores: List<Int> = listOf(0, 0)
)
data class BasraResult(val state: BasraState, val captured: List<PlayingCard>, val basra: Boolean)

object BasraEngine {
    fun newGame(names: List<String> = listOf("أنت", "صاحبك"), seed: Long? = null): BasraState {
        require(names.size == 2 || names.size == 4) { "Basra supports two or four players" }
        val cards = Suit.values().flatMap { suit -> (1..13).map { PlayingCard(it, suit) } }.toMutableList()
        if (seed == null) cards.shuffle() else cards.shuffle(kotlin.random.Random(seed))
        val hands = names.indices.map { i ->
            BasraPlayer(names[i], cards.subList(i * 4, i * 4 + 4).toList())
        }
        val teamCount = if (names.size == 4) 2 else names.size
        return BasraState(
            players = hands,
            table = cards.subList(names.size * 4, names.size * 4 + 4).toList(),
            deck = cards.drop(names.size * 4 + 4),
            captured = List(names.size) { emptyList() },
            basras = List(names.size) { 0 },
            teamScores = List(teamCount) { 0 }
        )
    }

    fun nextGame(previous: BasraState, seed: Long? = null): BasraState {
        val next = newGame(previous.players.map { it.name }, seed)
        return next.copy(
            players = next.players.mapIndexed { i, player -> player.copy(score = previous.players[i].score) },
            teamScores = previous.teamScores
        )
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
        val next = (player + 1) % state.players.size
        val result = state.copy(
            players = hands,
            table = newTable,
            captured = captured,
            basras = state.basras.mapIndexed { i, n -> if (i == player && cleared) n + 1 else n },
            currentPlayer = next,
            lastCapturer = if (taken.isNotEmpty()) player else state.lastCapturer
        )
        return BasraResult(result, taken, cleared)
    }

    fun dealNext(state: BasraState): BasraState {
        if (state.deck.isEmpty() && state.players.all { it.hand.isEmpty() }) {
            val playerCount = state.players.size
            val recipient = state.lastCapturer ?: (state.currentPlayer - 1 + playerCount) % playerCount
            val finalCaptured = state.captured.mapIndexed { i, cards ->
                cards + if (i == recipient) state.table else emptyList()
            }
            val roundPoints = finalCaptured.mapIndexed { i, cards ->
                cards.sumOf { it.points } + state.basras[i] * 10
            }.toMutableList()
            val teamScores = state.teamScores.toMutableList()
            if (playerCount == 2) {
                val counts = finalCaptured.map { it.size }
                if (counts[0] > counts[1]) roundPoints[0] += 3
                else if (counts[1] > counts[0]) roundPoints[1] += 3
                teamScores[0] += roundPoints[0]
                teamScores[1] += roundPoints[1]
            } else {
                val team0Cards = finalCaptured[0].size + finalCaptured[2].size
                val team1Cards = finalCaptured[1].size + finalCaptured[3].size
                if (team0Cards > team1Cards) teamScores[0] += 3
                else if (team1Cards > team0Cards) teamScores[1] += 3
                teamScores[0] += roundPoints[0] + roundPoints[2]
                teamScores[1] += roundPoints[1] + roundPoints[3]
            }
            val scores = state.players.mapIndexed { i, player ->
                player.copy(score = player.score + roundPoints[i])
            }
            return state.copy(players = scores, table = emptyList(), captured = finalCaptured,
                teamScores = teamScores, finished = true)
        }
        if (state.players.any { it.hand.isNotEmpty() }) return state
        val count = minOf(4, state.deck.size / state.players.size)
        if (count == 0) return state
        val hands = state.players.mapIndexed { i, player ->
            player.copy(hand = state.deck.drop(i * count).take(count))
        }
        return state.copy(players = hands, deck = state.deck.drop(count * state.players.size))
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
