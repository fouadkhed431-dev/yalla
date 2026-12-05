package com.yalla.games.fortyone

import org.junit.Assert.*
import org.junit.Test

class FortyOneEngineTest {
    @Test fun dealsFourCardsToEachPlayer(){val s=FortyOneEngine.newGame(4,1);assertTrue(s.hands.all{it.size==4});assertEquals(52,s.hands.flatten().size+s.stock.size+s.discard.size)}
    @Test fun aceAndFaceCardsHaveCorrectValues(){assertEquals(11,FortyOneEngine.cardValue(1));assertEquals(10,FortyOneEngine.cardValue(12));assertEquals(9,FortyOneEngine.cardValue(9))}
    @Test fun fourSameSuitCanScoreFortyOne(){val h=listOf(FortyOneCard(FortyOneSuit.HEARTS,1,1),FortyOneCard(FortyOneSuit.HEARTS,13,2),FortyOneCard(FortyOneSuit.HEARTS,12,3),FortyOneCard(FortyOneSuit.HEARTS,11,4));assertEquals(41,FortyOneEngine.score(h))}
    @Test fun drawAndDiscardKeepsFourCards(){var s=FortyOneEngine.newGame(2,2);s=FortyOneEngine.drawStock(s);s=FortyOneEngine.discard(s,s.hands[0].first().id);assertEquals(4,s.hands[0].size);assertEquals(1,s.currentPlayer)}
}
