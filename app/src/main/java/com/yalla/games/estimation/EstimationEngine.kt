package com.yalla.games.estimation

import kotlin.math.abs
import kotlin.random.Random

enum class EstSuit { CLUBS, DIAMONDS, HEARTS, SPADES }
data class EstCard(val suit: EstSuit, val rank: Int, val id: Int)
data class EstPlayed(val player: Int, val card: EstCard)
enum class EstPhase { BIDDING, SELECT_TRUMP, PLAYING, ROUND_OVER }

data class EstState(
    val hands: List<List<EstCard>>,
    val currentPlayer: Int = 0,
    val bids: List<Int?> = listOf(null, null, null, null),
    val trick: List<EstPlayed> = emptyList(),
    val tricks: List<Int> = listOf(0, 0, 0, 0),
    val scores: List<Int> = listOf(0, 0, 0, 0),
    val phase: EstPhase = EstPhase.BIDDING,
    val message: String = "Place your estimate",
    val roundNumber: Int = 1,
    val dealer: Int = 3,
    val trump: EstSuit? = null,
    val caller: Int? = null,
    val multiplier: Int = 1,
    val noSuccessStreak: Int = 0,
    val roundResults: List<String> = emptyList()
)

object EstimationEngine {
    private val fixedTrump = listOf(
        EstSuit.SPADES, EstSuit.HEARTS, EstSuit.DIAMONDS, EstSuit.CLUBS, null
    )

    fun newGame(seed: Int? = null): EstState {
        val deck = buildDeck(seed)
        return EstState(hands = deal(deck), roundNumber = 1, dealer = 3)
    }

    private fun buildDeck(seed: Int?): List<EstCard> =
        buildList {
            var id = 0
            EstSuit.values().forEach { suit ->
                for (rank in 2..14) add(EstCard(suit, rank, id++))
            }
        }.let { if (seed == null) it.shuffled() else it.shuffled(Random(seed)) }

    private fun deal(deck: List<EstCard>) = List(4) { p -> deck.drop(p * 13).take(13) }

    fun bid(s: EstState, player: Int, value: Int): EstState {
        require(s.phase == EstPhase.BIDDING && player == s.currentPlayer)
        require(value == -1 || value == 0 || value in 4..13) { "Choose dash or a bid from 4 to 13" }
        val bids = s.bids.toMutableList()
        bids[player] = value
        val next = (player + 1) % 4
        if (bids.any { it == null }) {
            return s.copy(bids = bids, currentPlayer = next, message = "Player ${next + 1}, choose your bid")
        }
        val total = bids.filterNotNull().filter { it > 0 }.sum()
        require(total != 13) { "The total bids cannot equal 13. The last player must change their bid." }
        val valid = bids.mapIndexedNotNull { index, bid -> if (bid != null && bid > 0) index to bid else null }
        val caller = valid.maxWithOrNull(compareBy<Pair<Int, Int>> { it.second }.thenBy { -((it.first - s.dealer + 4) % 4) })?.first
        return if (s.roundNumber <= 13 && caller != null) {
            s.copy(bids = bids, currentPlayer = caller, caller = caller, phase = EstPhase.SELECT_TRUMP,
                message = "Player ${caller + 1} won the auction. Choose trump.")
        } else {
            val trump = if (s.roundNumber > 13) fixedTrump[s.roundNumber - 14] else null
            s.copy(bids = bids, currentPlayer = (s.dealer + 1) % 4, caller = caller, trump = trump,
                phase = EstPhase.PLAYING, message = "Bids are closed · Player ${(s.dealer + 1) % 4 + 1} leads")
        }
    }

    fun chooseTrump(s: EstState, player: Int, suit: EstSuit?): EstState {
        require(s.phase == EstPhase.SELECT_TRUMP && player == s.caller) { "Only the auction winner chooses trump" }
        return s.copy(trump = suit, phase = EstPhase.PLAYING, currentPlayer = (s.dealer + 1) % 4,
            message = "Trump: ${suit?.name ?: "No trump"} · Player ${(s.dealer + 1) % 4 + 1} leads")
    }

    fun legalCards(s: EstState): List<EstCard> {
        if (s.phase != EstPhase.PLAYING) return emptyList()
        val hand = s.hands[s.currentPlayer]
        val lead = s.trick.firstOrNull()?.card?.suit ?: return hand
        val follow = hand.filter { it.suit == lead }
        return if (follow.isNotEmpty()) follow else hand
    }

    fun play(s: EstState, player: Int, cardId: Int): EstState {
        require(s.phase == EstPhase.PLAYING && player == s.currentPlayer)
        val card = s.hands[player].firstOrNull { it.id == cardId } ?: error("Card not in hand")
        require(legalCards(s).any { it.id == cardId }) { "Must follow suit" }
        val hands = s.hands.toMutableList()
        hands[player] = hands[player].filterNot { it.id == cardId }
        val trick = s.trick + EstPlayed(player, card)
        if (trick.size < 4) return s.copy(hands = hands, trick = trick, currentPlayer = (player + 1) % 4)

        val lead = trick.first().card.suit
        val winner = trick.maxWithOrNull(
            compareBy<EstPlayed> { if (s.trump != null && it.card.suit == s.trump) 2 else if (it.card.suit == lead) 1 else 0 }
                .thenBy { it.card.rank }
        )!!.player
        val tricks = s.tricks.toMutableList()
        tricks[winner]++
        if (tricks.sum() == 13) return finishRound(s, hands, trick, tricks)
        return s.copy(hands = hands, trick = emptyList(), tricks = tricks, currentPlayer = winner,
            message = "Player ${winner + 1} won the trick")
    }

    private fun finishRound(s: EstState, hands: List<List<EstCard>>, trick: List<EstPlayed>, tricks: List<Int>): EstState {
        val succeeded = (0..3).filter { player ->
            val bid = s.bids[player]
            if (bid == -1) tricks[player] == 0 else bid == tricks[player]
        }
        val risk = s.bids.filterNotNull().filter { it >= 0 }.sum().let { abs(13 - it) >= 2 }
        val nextStreak = if (succeeded.isEmpty()) s.noSuccessStreak + 1 else 0
        val multiplier = s.multiplier
        val scores = s.scores.toMutableList()
        val results = (0..3).map { p ->
            val bid = s.bids[p] ?: -1
            val actual = tricks[p]
            val success = p in succeeded
            val delta = if (bid == -1) {
                if (actual == 0) 33 * multiplier else -25 * multiplier
            } else if (success) {
                (10 + bid + (if (p == s.caller) 10 else 0) + (if (risk) 10 else 0) + (if (succeeded.size == 1) 10 else 0)) * multiplier
            } else {
                (-abs(actual - bid) - (if (p == s.caller) 10 else 0) - (if (risk) 10 else 0) - (if (succeeded.isEmpty()) 10 else 0)) * multiplier
            }
            scores[p] += delta
            "P${p + 1}: ${if (bid == -1) "Dash" else bid} / ${actual} tricks · ${if (delta >= 0) "+" else ""}$delta"
        }
        val nextMultiplier = when (nextStreak) { 0 -> 1; 1 -> 2; else -> 4 }
        return s.copy(hands = hands, trick = trick, tricks = tricks, scores = scores,
            phase = EstPhase.ROUND_OVER, noSuccessStreak = nextStreak,
            multiplier = nextMultiplier, roundResults = results,
            message = "Round ${s.roundNumber} complete · ${if (succeeded.isEmpty()) "No player succeeded" else "${succeeded.size} exact bid(s)"} · next multiplier ×$nextMultiplier")
    }

    fun nextRound(s: EstState, seed: Int? = null): EstState {
        require(s.phase == EstPhase.ROUND_OVER)
        val nextRound = if (s.roundNumber == 18) 1 else s.roundNumber + 1
        val nextDealer = (s.dealer + 1) % 4
        val deck = buildDeck(seed)
        val fixed = if (nextRound > 13) fixedTrump[nextRound - 14] else null
        return EstState(
            hands = deal(deck), currentPlayer = (nextDealer + 1) % 4,
            scores = s.scores, roundNumber = nextRound, dealer = nextDealer,
            trump = fixed, multiplier = s.multiplier, noSuccessStreak = s.noSuccessStreak,
            message = "Round $nextRound of 18 · Dealer: Player ${nextDealer + 1}"
        )
    }
}
