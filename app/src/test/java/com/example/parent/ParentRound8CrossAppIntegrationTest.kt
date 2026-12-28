package com.example.parent

import com.example.parent.model.ParentCommunityPostItem
import com.example.parent.model.ParentFeedbackAndLeaveEngine
import com.example.parent.model.ParentRequestStatus
import com.example.parent.ui.screens.answerParentAiQuery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParentRound8CrossAppIntegrationTest {

    @Test
    fun correlateFeedbackThreadsMatchesLongRefCaseInsensitivelyAndMainIdPrefixFallback() {
        val longRefPost = ParentCommunityPostItem(
            id = "p_1700000001234",
            channel = "Feedback & Leave",
            authorAlias = "Aarav Parent (Parent)",
            body = "[Leave Request] [Ref:AbCd1234EfGh56] Requesting 2 days leave.",
            likes = 0,
            groupTag = "Leave Request",
            authorRole = "Parent",
            createdAtMs = 1_700_000_001_000L,
        )
        val longRefReply = ParentCommunityPostItem(
            id = "r_1",
            channel = "Feedback & Leave",
            authorAlias = "Principal (Admin)",
            body = "[Approved] [ref:abcd1234efgh56] Leave approved by office.",
            likes = 0,
            groupTag = "Leave Request",
            authorRole = "Admin",
            createdAtMs = 1_700_000_002_000L,
        )
        val noRefPost = ParentCommunityPostItem(
            id = "msg987654321",
            channel = "Feedback & Leave",
            authorAlias = "Parent",
            body = "[Bus Query] Morning bus is delayed by 10 mins.",
            likes = 0,
            groupTag = "Bus Query",
            authorRole = "Parent",
            createdAtMs = 1_700_000_003_000L,
        )
        val mainPrefixReply = ParentCommunityPostItem(
            id = "r_2",
            channel = "Feedback & Leave",
            authorAlias = "Transport Desk (Office)",
            body = "[Noted by Desk] [Ref:msg98765] Bus route adjusted.",
            likes = 0,
            groupTag = "Bus Query",
            authorRole = "Office",
            createdAtMs = 1_700_000_004_000L,
        )
        val (threads, standalone) = ParentFeedbackAndLeaveEngine.correlateFeedbackThreads(
            listOf(longRefPost, longRefReply, noRefPost, mainPrefixReply),
        )
        assertTrue(standalone.isEmpty())
        assertEquals(2, threads.size)
        val leaveThread = threads.first { it.post.id == longRefPost.id }
        assertEquals(ParentRequestStatus.APPROVED, leaveThread.status)
        assertEquals(1, leaveThread.replies.size)
        val busThread = threads.first { it.post.id == noRefPost.id }
        assertEquals(ParentRequestStatus.REVIEWING, busThread.status)
        assertEquals(1, busThread.replies.size)
    }

    @Test
    fun answerParentAiQueryLocalizesHindiResponsesCleanly() {
        val feeHi = answerParentAiQuery("फ़ीस कितनी है", null, isHindi = true)
        assertTrue(feeHi.contains("शेष फ़ीस"))
        assertTrue(!feeHi.contains("pending fee due"))
        val ptmHi = answerParentAiQuery("ptm meeting", null, isHindi = true)
        assertTrue(ptmHi.contains("वीडियो रूम"))
        val hwHi = answerParentAiQuery("होमवर्क", null, isHindi = true)
        assertTrue(hwHi.contains("रिवीज़न"))
    }
}
