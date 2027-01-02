package com.example.parent.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ParentPromptRouterTest {
    @Test fun routesSchoolQuestionsAndProtectsGateCodes() {
        assertEquals(ParentIntent.FEES, ParentPromptRouter.classify("फ़ीस कितनी है"))
        assertEquals(ParentIntent.ATTENDANCE, ParentPromptRouter.classify("attendance"))
        assertEquals(ParentIntent.RESULT, ParentPromptRouter.classify("report card"))
        assertEquals(ParentIntent.POLICY, ParentPromptRouter.classify("school policies"))
        assertEquals(ParentIntent.GATE, ParentPromptRouter.classify("gate pass OTP", true))
        val gate = ParentPromptRouter.answer("OTP 123456", false, "hi", true, "") { error("summary") }
        assertFalse(gate.contains("123456"))
        assertEquals("Term policy", ParentPromptRouter.answer("fee policy", false, "en", false, "Term policy") { "" })
    }

    @Test fun learningUsesHintsAndDifferentPracticeProblem() {
        assertEquals(ParentIntent.TUTOR, ParentPromptRouter.classify("Why is the sky blue?"))
        assertEquals(ParentIntent.TUTOR, ParentPromptRouter.classify("13 + 8"))
        val reply = ParentPromptRouter.hint("13 + 8", "hi")
        assertTrue(reply.contains("अभ्यास"))
        assertTrue(reply.contains("14 + 8 = ?"))
        assertFalse(reply.contains("21"))
        assertTrue(ParentPromptRouter.hint("9 / 3", "en").contains("3 × ? = 9"))
    }
}
