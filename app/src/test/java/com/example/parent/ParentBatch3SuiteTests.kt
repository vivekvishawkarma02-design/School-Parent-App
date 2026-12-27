package com.example.parent

import com.example.parent.data.FakeParentDataSource
import com.example.parent.model.ChessColor
import com.example.parent.model.ChessCoord
import com.example.parent.model.OfflineChessEngine
import com.example.parent.model.ParentRegionalLanguageRegistry
import com.example.parent.ui.screens.ParentFeeCardStyle
import com.example.parent.ui.screens.answerParentAiQuery
import com.example.parent.ui.screens.buildChildWikiArticles
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ParentBatch3SuiteTests {

    @Test
    fun `OfflineChessEngine computes legal opening moves applies move and generates bot reply`() {
        val state0 = OfflineChessEngine.initialState()
        assertEquals(ChessColor.WHITE, state0.turn)

        val e2 = ChessCoord(6, 4)
        val targets = OfflineChessEngine.legalTargetsFor(state0, e2)
        assertTrue(ChessCoord(5, 4) in targets)
        assertTrue(ChessCoord(4, 4) in targets)

        val state1 = OfflineChessEngine.applyMove(state0, e2, ChessCoord(4, 4))
        assertNotNull(state1)
        assertEquals(ChessColor.BLACK, state1!!.turn)

        val botMove = OfflineChessEngine.chooseBotMove(state1)
        assertNotNull(botMove)
        val state2 = OfflineChessEngine.applyMove(state1, botMove!!.from, botMove.to)
        assertNotNull(state2)
        assertEquals(ChessColor.WHITE, state2!!.turn)
    }

    @Test
    fun `ParentRegionalLanguageRegistry exposes 13 Indian languages defaulting to en`() {
        assertEquals(13, ParentRegionalLanguageRegistry.supportedLanguages.size)
        assertEquals("en", ParentRegionalLanguageRegistry.normalizeCode("unknown"))
        assertEquals("ta", ParentRegionalLanguageRegistry.normalizeCode("TA"))
        assertTrue(ParentRegionalLanguageRegistry.greetingFor("hi").isNotBlank())
    }

    @Test
    fun `ChildWiki FeeTemplates and ParentAI Helper produce contextual responses`() {
        val summary = runBlocking { FakeParentDataSource().children() }.first()
        val articles = buildChildWikiArticles(summary, isHindi = false)
        assertEquals(4, articles.size)
        assertEquals(4, ParentFeeCardStyle.entries.size)

        val feeReply = answerParentAiQuery("pending fees and UPI?", summary, isHindi = false)
        assertTrue(feeReply.contains("UPI"))
    }
}
