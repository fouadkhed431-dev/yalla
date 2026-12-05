package com.yalla.games.trix

import kotlin.random.Random

enum class TrixSuit { CLUBS, DIAMONDS, HEARTS, SPADES }
data class TrixCard(val suit: TrixSuit, val rank: Int, val id: Int)
enum class TrixContract { KING_OF_HEARTS, QUEENS, DIAMONDS, COLLECTIONS, TRIX }
enum class TrixPhase { DECLARATIONS, PLAYING, ROUND_OVER, GAME_OVER }
data class TrixPlayed(val player: Int, val card: TrixCard)

data class TrixState(
    val hands: List<List<TrixCard>>,
    val contract: TrixContract,
    val currentPlayer: Int = 0,
    val trick: List<TrixPlayed> = emptyList(),
    val tableCards: Set<TrixCard> = emptySet(),
    val tricksWon: List<Int> = listOf(0, 0, 0, 0),
    val scores: List<Int> = listOf(0, 0, 0, 0),
    val finishOrder: List<Int> = emptyList(),
    val phase: TrixPhase = TrixPhase.PLAYING,
    val message: String = "Your turn",
    val kingdomOwner: Int = 0,
    val kingdomNumber: Int = 1,
    val playedContracts: Set<TrixContract> = setOf(contract),
    val doubledCards: Map<Int, Int> = emptyMap(),
    val declarationsDone: Set<Int> = emptySet(),
    val openingPlayer: Int = 0
)

object TrixEngine {
    fun newGame(
        contract: TrixContract = TrixContract.QUEENS,
        seed: Int? = null,
        scores: List<Int> = listOf(0, 0, 0, 0)
    ): TrixState {
        val deck = buildList {
            var id = 0
            TrixSuit.values().forEach { suit -> for (rank in 2..14) add(TrixCard(suit, rank, id++)) }
        }.let { if (seed == null) it.shuffled() else it.shuffled(Random(seed)) }
        val hands = List(4) { p -> deck.drop(p * 13).take(13) }
        val openingRank = if (contract == TrixContract.TRIX) 11 else 7
        val openingPlayer = hands.indexOfFirst { hand -> hand.any { it.suit == TrixSuit.CLUBS && it.rank == openingRank } }.coerceAtLeast(0)
        return TrixState(hands = hands, contract = contract, scores = scores, kingdomOwner = openingPlayer,
            currentPlayer = openingPlayer, openingPlayer = openingPlayer, phase = TrixPhase.DECLARATIONS,
            message = "Player ${openingPlayer + 1} starts declarations")
    }

    fun availableContracts(s: TrixState): List<TrixContract> =
        TrixContract.values().filterNot { it in s.playedContracts }

    fun declareDouble(s: TrixState, player: Int, cardId: Int): TrixState {
        require(s.phase == TrixPhase.DECLARATIONS && player == s.currentPlayer) {
            "Only the player whose declaration turn it is can double a card"
        }
        require(s.contract == TrixContract.KING_OF_HEARTS || s.contract == TrixContract.QUEENS) {
            "Doubles are available only in King and Queens contracts"
        }
        val card = s.hands[player].firstOrNull { it.id == cardId } ?: error("Card not in this player's hand")
        val target = if (s.contract == TrixContract.KING_OF_HEARTS)
            card.suit == TrixSuit.HEARTS && card.rank == 13 else card.rank == 12
        require(target) { "Only the King of Hearts or a Queen can be doubled" }
        require(cardId !in s.doubledCards) { "This card is already doubled" }
        return s.copy(doubledCards = s.doubledCards + (cardId to player),
            message = "Player ${player + 1} doubled ${card.rank} ${card.suit}")
    }

    fun finishDeclarations(s: TrixState, player: Int): TrixState {
        require(s.phase == TrixPhase.DECLARATIONS && player == s.currentPlayer)
        val done = s.declarationsDone + player
        if (done.size == 4) return s.copy(declarationsDone = done, phase = TrixPhase.PLAYING,
            currentPlayer = s.openingPlayer, message = "Declarations complete · Player ${s.openingPlayer + 1} leads")
        val next = (player + 1) % 4
        return s.copy(declarationsDone = done, currentPlayer = next,
            message = "Player ${next + 1}, declare doubles or continue")
    }

    fun legalCards(s: TrixState): List<TrixCard> {
        if (s.phase != TrixPhase.PLAYING) return emptyList()
        val hand = s.hands[s.currentPlayer]
        if (s.contract == TrixContract.TRIX) {
            return hand.filter { card ->
                if (card in s.tableCards) false
                else {
                    val ranks = s.tableCards.filter { it.suit == card.suit }.map { it.rank }
                    if (ranks.isEmpty()) card.rank == 11
                    else card.rank == ranks.maxOrNull()!! + 1 || card.rank == ranks.minOrNull()!! - 1
                }
            }
        }
        val lead = s.trick.firstOrNull()?.card?.suit ?: return hand
        val follow = hand.filter { it.suit == lead }
        return if (follow.isNotEmpty()) follow else hand
    }

    fun play(s: TrixState, cardId: Int): TrixState {
        require(s.phase == TrixPhase.PLAYING)
        val card = s.hands[s.currentPlayer].firstOrNull { it.id == cardId } ?: error("Card not in hand")
        require(legalCards(s).any { it.id == cardId }) { "Illegal Trix play" }
        val hands = s.hands.toMutableList()
        hands[s.currentPlayer] = hands[s.currentPlayer].filterNot { it.id == cardId }
        if (s.contract == TrixContract.TRIX) {
            val table = s.tableCards + card
            val order = if (hands[s.currentPlayer].isEmpty()) s.finishOrder + s.currentPlayer else s.finishOrder
            val scores = s.scores.toMutableList()
            if (order.size > s.finishOrder.size) scores[s.currentPlayer] += listOf(200, 150, 100, 50)[(order.size - 1).coerceIn(0, 3)]
            if (order.size == 4) return s.copy(hands = hands, tableCards = table, finishOrder = order,
                scores = scores, phase = TrixPhase.ROUND_OVER, message = "Trix sequence complete")
            val next = nextActive((s.currentPlayer + 1) % 4, hands)
            return s.copy(hands = hands, tableCards = table, finishOrder = order, scores = scores,
                currentPlayer = next, message = "Player ${next + 1}'s turn")
        }

        val trick = s.trick + TrixPlayed(s.currentPlayer, card)
        if (trick.size < 4) return s.copy(hands = hands, trick = trick, currentPlayer = (s.currentPlayer + 1) % 4)
        val lead = trick.first().card.suit
        val winner = trick.filter { it.card.suit == lead }.maxBy { it.card.rank }.player
        val scores = s.scores.toMutableList()
        val targets = when (s.contract) {
            TrixContract.KING_OF_HEARTS -> trick.filter { it.card.suit == TrixSuit.HEARTS && it.card.rank == 13 }
            TrixContract.QUEENS -> trick.filter { it.card.rank == 12 }
            else -> emptyList()
        }
        if (s.contract == TrixContract.DIAMONDS) scores[winner] -= trick.count { it.card.suit == TrixSuit.DIAMONDS } * 10
        if (s.contract == TrixContract.COLLECTIONS) scores[winner] -= 15
        targets.forEach { played ->
            val target = played.card
            val base = if (s.contract == TrixContract.KING_OF_HEARTS) 75 else 25
            val declarer = s.doubledCards[target.id]
            if (declarer == null) {
                scores[winner] -= base
            } else {
                scores[winner] -= base * 2
                val beneficiary = if (winner == declarer) s.kingdomOwner else declarer
                if (beneficiary != winner) scores[beneficiary] += base
            }
        }
        val won = s.tricksWon.toMutableList()
        won[winner]++
        val finished = won.sum() == 13
        return s.copy(hands = hands, trick = emptyList(), tricksWon = won, scores = scores,
            currentPlayer = winner, phase = if (finished) TrixPhase.ROUND_OVER else TrixPhase.PLAYING,
            message = if (finished) "Contract complete" else "Player ${winner + 1} won the trick")
    }

    fun pass(s: TrixState): TrixState {
        require(s.contract == TrixContract.TRIX && s.phase == TrixPhase.PLAYING && legalCards(s).isEmpty())
        val next = nextActive((s.currentPlayer + 1) % 4, s.hands)
        return s.copy(currentPlayer = next, message = "Player ${next + 1}'s turn")
    }

    fun nextRound(s: TrixState, contract: TrixContract): TrixState {
        require(s.phase == TrixPhase.ROUND_OVER)
        require(contract !in s.playedContracts) { "This contract has already been played in this kingdom" }
        val completed = s.playedContracts + contract
        if (completed.size == 5) {
            if (s.kingdomNumber == 4) return s.copy(phase = TrixPhase.GAME_OVER,
                playedContracts = completed, message = "All four kingdoms are complete")
            return newGame(contract, scores = s.scores).copy(
                kingdomOwner = (s.kingdomOwner + 1) % 4,
                kingdomNumber = s.kingdomNumber + 1,
                playedContracts = setOf(contract),
                message = "Kingdom ${s.kingdomNumber + 1} · Player ${(s.kingdomOwner + 1) % 4 + 1} owns the kingdom"
            )
        }
        return newGame(contract, scores = s.scores).copy(
            kingdomOwner = s.kingdomOwner, kingdomNumber = s.kingdomNumber,
            playedContracts = completed,
            message = "Kingdom ${s.kingdomNumber} · ${completed.size}/5 contracts played"
        )
    }

    private fun nextActive(start: Int, hands: List<List<TrixCard>>): Int {
        for (offset in 0..3) {
            val player = (start + offset) % 4
            if (hands[player].isNotEmpty()) return player
        }
        return start
    }
}
