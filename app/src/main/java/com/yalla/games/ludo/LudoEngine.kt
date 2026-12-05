package com.yalla.games.ludo

import kotlin.random.Random

enum class LudoColor { RED, GREEN, YELLOW, BLUE }
data class LudoToken(val progress: Int = -1) // -1 base, 0..51 track, 52..57 home lane, 58 finished
data class LudoPlayer(val name: String, val color: LudoColor, val tokens: List<LudoToken> = List(4) { LudoToken() })
data class LudoState(
    val players: List<LudoPlayer>,
    val currentPlayer: Int = 0,
    val dice: Int? = null,
    val winner: Int? = null,
    val message: String = "Roll the dice"
)
data class LudoMove(val tokenIndex: Int, val from: Int, val to: Int, val captured: List<Pair<Int,Int>> = emptyList())

object LudoEngine {
    private val starts = listOf(0,13,26,39)
    private val safe = setOf(0,8,13,21,26,34,39,47)
    fun newGame(playerCount:Int=4):LudoState {
        require(playerCount in 2..4)
        val colors=LudoColor.values().take(playerCount)
        return LudoState(colors.mapIndexed { i,c -> LudoPlayer("Player ${i+1}",c) })
    }
    fun roll(state:LudoState, value:Int):LudoState {
        require(value in 1..6)
        require(state.winner==null && state.dice==null)
        val moves=legalMoves(state.copy(dice=value))
        return state.copy(dice=value,message=if(moves.isEmpty()) "No legal move" else "Choose a token to move")
    }
    fun legalMoves(state:LudoState):List<LudoMove> {
        val dice=state.dice ?: return emptyList()
        if(state.winner!=null)return emptyList()
        val player=state.players[state.currentPlayer]
        return player.tokens.mapIndexedNotNull { idx,t ->
            val to=when {
                t.progress==-1 && dice==6 -> 0
                t.progress==-1 -> return@mapIndexedNotNull null
                t.progress+dice<=58 -> t.progress+dice
                else -> return@mapIndexedNotNull null
            }
            val captures=mutableListOf<Pair<Int,Int>>()
            if(to<52) {
                val global=(starts[state.currentPlayer]+to)%52
                if(global !in safe) state.players.forEachIndexed { pi,op ->
                    if(pi!=state.currentPlayer) op.tokens.forEachIndexed { ti,ot ->
                        if(ot.progress in 0..51 && (starts[pi]+ot.progress)%52==global) captures += pi to ti
                    }
                }
            }
            LudoMove(idx,t.progress,to,captures)
        }
    }
    fun move(state:LudoState,tokenIndex:Int):LudoState {
        val move=legalMoves(state).firstOrNull{it.tokenIndex==tokenIndex} ?: error("Illegal Ludo move")
        val players=state.players.toMutableList()
        val p=players[state.currentPlayer]
        players[state.currentPlayer]=p.copy(tokens=p.tokens.toMutableList().also{it[tokenIndex]=LudoToken(move.to)})
        move.captured.forEach { (pi,ti) ->
            val op=players[pi]
            players[pi]=op.copy(tokens=op.tokens.toMutableList().also{it[ti]=LudoToken()})
        }
        val win=players[state.currentPlayer].tokens.all{it.progress==58}
        val extra=state.dice==6 || move.captured.isNotEmpty()
        val next=if(extra)state.currentPlayer else (state.currentPlayer+1)%players.size
        return state.copy(players=players,currentPlayer=next,dice=null,winner=if(win)state.currentPlayer else null,
            message=when {win -> "${p.name} wins!";move.captured.isNotEmpty()->"Captured! Roll again";extra->"Six! Roll again";else->"Player ${next+1}'s turn"})
    }
    fun skipTurn(state:LudoState):LudoState {
        require(state.dice!=null && legalMoves(state).isEmpty()) { "A legal move is available" }
        val next=(state.currentPlayer+1)%state.players.size
        return state.copy(currentPlayer=next,dice=null,message="Player ${next+1}'s turn")
    }
    fun rollRandom(state:LudoState,random:Random=Random.Default)=roll(state,random.nextInt(1,7))
}
