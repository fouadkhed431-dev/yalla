package com.yalla.games.tarneeb

import org.junit.Assert.*
import org.junit.Test

class TarneebEngineTest {
    @Test fun dealsThirteenCardsToEachPlayer() {
        val s=TarneebEngine.newGame(seed=1)
        assertEquals(52,s.hands.flatten().map{it.id}.toSet().size)
        assertTrue(s.hands.all{it.size==13})
    }
    @Test fun biddingSelectsHighestContractAndTeam() {
        var s=TarneebEngine.newGame(seed=2)
        s=TarneebEngine.bid(s,1,8)
        s=TarneebEngine.bid(s,2,null)
        s=TarneebEngine.bid(s,3,10)
        s=TarneebEngine.bid(s,0,null)
        s=TarneebEngine.bid(s,1,null)
        assertEquals(1,s.contractTeam)
        assertEquals(10,s.contract)
        assertEquals(TarneebPhase.PLAYING,s.phase)
    }
    @Test fun mustFollowLeadSuitWhenPossible() {
        var s=TarneebEngine.newGame(seed=3)
        s=TarneebEngine.bid(s,1,7)
        s=TarneebEngine.bid(s,2,null);s=TarneebEngine.bid(s,3,null);s=TarneebEngine.bid(s,0,null)
        s=TarneebEngine.chooseTrump(s,1,TarneebSuit.SPADES)
        val lead=s.hands[s.currentPlayer].first()
        s=TarneebEngine.play(s,s.currentPlayer,lead.id)
        val next=s.currentPlayer
        val follow=s.hands[next].firstOrNull{it.suit==lead.suit}
        if(follow!=null) assertTrue(TarneebEngine.legalCards(s).all{it.suit==lead.suit})
    }
    @Test fun allPassRotatesDealerAndPreservesTeamScores() {
        var s = TarneebEngine.newGame(seed = 9, dealer = 2).copy(scores = listOf(12, 18))
        repeat(4) {
            s = TarneebEngine.bid(s, s.currentPlayer, null)
        }
        assertEquals(3, s.dealer)
        assertEquals(0, s.currentPlayer)
        assertEquals(listOf(12, 18), s.scores)
        assertEquals(TarneebPhase.BIDDING, s.phase)
    }

}
