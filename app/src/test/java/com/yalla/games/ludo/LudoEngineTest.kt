package com.yalla.games.ludo

import org.junit.Assert.*
import org.junit.Test

class LudoEngineTest {
    @Test fun startsWithFourTokensPerPlayer() {
        val s=LudoEngine.newGame()
        assertEquals(4,s.players.size)
        assertTrue(s.players.all{it.tokens.size==4 && it.tokens.all{t->t.progress==-1}})
    }
    @Test fun tokenLeavesBaseOnlyOnSix() {
        val s=LudoEngine.newGame(2)
        assertTrue(LudoEngine.legalMoves(LudoEngine.roll(s,5)).isEmpty())
        assertEquals(4,LudoEngine.legalMoves(LudoEngine.roll(s,6)).size)
    }
    @Test fun exactRollRequiredToFinish() {
        val s=LudoEngine.newGame(2).copy(players=LudoEngine.newGame(2).players.mapIndexed{i,p->
            if(i==0)p.copy(tokens=listOf(LudoToken(56),LudoToken(),LudoToken(),LudoToken())) else p
        })
        assertTrue(LudoEngine.legalMoves(LudoEngine.roll(s,3)).isEmpty())
        assertEquals(1,LudoEngine.legalMoves(LudoEngine.roll(s,2)).size)
    }
    @Test fun sixGrantsAnotherTurn() {
        val s=LudoEngine.newGame(2)
        val next=LudoEngine.move(LudoEngine.roll(s,6),0)
        assertEquals(0,next.currentPlayer)
        assertNull(next.dice)
    }
    @Test fun threeConsecutiveSixesForfeitTheTurn() {
        var s = LudoEngine.newGame(2)
        repeat(2) {
            s = LudoEngine.move(LudoEngine.roll(s, 6), 0)
            assertEquals(0, s.currentPlayer)
        }
        val third = LudoEngine.roll(s, 6)
        assertEquals(1, third.currentPlayer)
        assertNull(third.dice)
        assertEquals(0, third.consecutiveSixes)
    }

}
