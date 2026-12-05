package com.yalla.games.trix

import org.junit.Assert.*
import org.junit.Test

class TrixEngineTest {
    @Test fun dealsThirteenCardsToFourPlayers(){val s=TrixEngine.newGame(seed=1);assertTrue(s.hands.all{it.size==13});assertEquals(52,s.hands.flatten().map{it.id}.toSet().size)}
    @Test fun trickContractsRequireFollowingSuit(){var s=TrixEngine.newGame(TrixContract.QUEENS,2);val lead=s.hands[0].first();s=TrixEngine.play(s,lead.id);val follow=TrixEngine.legalCards(s);if(s.hands[1].any{it.suit==lead.suit})assertTrue(follow.all{it.suit==lead.suit})}
    @Test fun trixContractStartsWithJacks(){val s=TrixEngine.newGame(TrixContract.TRIX,3);assertTrue(TrixEngine.legalCards(s).all{it.rank==11})}
}
