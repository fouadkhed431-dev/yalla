package com.yalla.games.uno

enum class UnoColor { RED, BLUE, GREEN, YELLOW }
enum class UnoKind { NUMBER, SKIP, REVERSE, DRAW_TWO, WILD, WILD_DRAW_FOUR }
data class UnoCard(val color: UnoColor?, val kind: UnoKind, val number: Int? = null, val id: Int)
data class UnoPlayer(val name: String, val hand: List<UnoCard>)
data class UnoState(
    val players: List<UnoPlayer>,
    val drawPile: List<UnoCard>,
    val discardPile: List<UnoCard>,
    val currentPlayer: Int = 0,
    val direction: Int = 1,
    val activeColor: UnoColor? = discardPile.lastOrNull()?.color,
    val pendingDraw: Int = 0,
    val winner: Int? = null,
    val drawnCardId: Int? = null
)
object UnoEngine {
    fun newGame(names: List<String>, seed: Long? = null): UnoState {
        require(names.size in 2..10)
        val deck = buildDeck().toMutableList()
        if (seed == null) deck.shuffle() else deck.shuffle(kotlin.random.Random(seed))
        val hands = names.mapIndexed { i, name -> UnoPlayer(name, deck.drop(i * 7).take(7)) }
        val remaining = deck.drop(names.size * 7)
        val firstIndex = remaining.indexOfFirst { it.kind == UnoKind.NUMBER }
        val first = remaining[firstIndex]
        val draw = remaining.filterIndexed { i, _ -> i != firstIndex }
        return UnoState(hands, draw, listOf(first), activeColor = first.color)
    }
    fun canPlay(state: UnoState, card: UnoCard): Boolean {
        if (state.winner != null || card !in state.players[state.currentPlayer].hand) return false
        if (state.drawnCardId != null && card.id != state.drawnCardId) return false
        if (state.pendingDraw > 0) return card.kind == UnoKind.DRAW_TWO || card.kind == UnoKind.WILD_DRAW_FOUR
        if (card.kind == UnoKind.WILD_DRAW_FOUR &&
            state.players[state.currentPlayer].hand.any { it.color == state.activeColor && it.kind != UnoKind.WILD_DRAW_FOUR }) return false
        val top = state.discardPile.last()
        return card.kind == UnoKind.WILD || card.kind == UnoKind.WILD_DRAW_FOUR ||
            card.color == state.activeColor || card.kind == top.kind ||
            (card.kind == UnoKind.NUMBER && top.kind == UnoKind.NUMBER && card.number == top.number)
    }
    fun play(state: UnoState, card: UnoCard, chosenColor: UnoColor? = null): UnoState {
        require(canPlay(state, card)) { "Illegal UNO move" }
        if (card.color == null) require(chosenColor != null) { "Wild cards require a chosen color" }
        else require(chosenColor == null) { "Only wild cards can choose a color" }
        val hand = state.players[state.currentPlayer].hand - card
        val players = state.players.toMutableList()
        players[state.currentPlayer] = players[state.currentPlayer].copy(hand = hand)
        val direction = if (card.kind == UnoKind.REVERSE) -state.direction else state.direction
        val spaces = if (card.kind == UnoKind.SKIP || (card.kind == UnoKind.REVERSE && players.size == 2)) 2 else 1
        val next = step(state.currentPlayer, direction, players.size, spaces)
        val pending = state.pendingDraw + when (card.kind) {
            UnoKind.DRAW_TWO -> 2
            UnoKind.WILD_DRAW_FOUR -> 4
            else -> 0
        }
        return state.copy(players = players, discardPile = state.discardPile + card,
            currentPlayer = next,
            direction = direction, activeColor = chosenColor ?: card.color, pendingDraw = pending,
            winner = if (hand.isEmpty()) state.currentPlayer else null, drawnCardId = null)
    }
    fun draw(state: UnoState, count: Int = 1): UnoState {
        require(state.winner == null)
        require(state.drawnCardId == null) { "Play the drawn card or pass before drawing again" }
        val penaltyDraw = state.pendingDraw > 0
        val actual = if (penaltyDraw) state.pendingDraw else count.coerceAtLeast(1)
        var pile = state.drawPile
        var discard = state.discardPile
        if (pile.size < actual) {
            val recyclable = discard.dropLast(1).shuffled()
            pile = pile + recyclable
            discard = listOf(discard.last())
        }
        val cards = pile.take(actual)
        val players = state.players.toMutableList()
        val p = players[state.currentPlayer]
        players[state.currentPlayer] = p.copy(hand = p.hand + cards)
        return state.copy(
            players = players,
            drawPile = pile.drop(actual),
            discardPile = discard,
            currentPlayer = if (penaltyDraw || cards.isEmpty()) step(state.currentPlayer, state.direction, players.size, 1) else state.currentPlayer,
            pendingDraw = 0,
            drawnCardId = if (penaltyDraw || cards.isEmpty()) null else cards.firstOrNull()?.id
        )
    }

    fun passAfterDraw(state: UnoState): UnoState {
        require(state.winner == null && state.drawnCardId != null) { "You must draw before passing" }
        return state.copy(currentPlayer = step(state.currentPlayer, state.direction, state.players.size, 1),
            drawnCardId = null)
    }

    private fun step(from: Int, direction: Int, count: Int, spaces: Int): Int =
        ((from + direction * spaces) % count + count) % count

    private fun buildDeck(): List<UnoCard> {
        val cards = mutableListOf<UnoCard>()
        var id = 0
        UnoColor.values().forEach { color ->
            cards += UnoCard(color, UnoKind.NUMBER, 0, id++)
            for (n in 1..9) repeat(2) { cards += UnoCard(color, UnoKind.NUMBER, n, id++) }
            listOf(UnoKind.SKIP, UnoKind.REVERSE, UnoKind.DRAW_TWO).forEach { kind ->
                repeat(2) { cards += UnoCard(color, kind, id = id++) }
            }
        }
        repeat(4) { cards += UnoCard(null, UnoKind.WILD, id = id++) }
        repeat(4) { cards += UnoCard(null, UnoKind.WILD_DRAW_FOUR, id = id++) }
        return cards
    }
}
