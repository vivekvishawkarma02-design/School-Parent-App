package com.example.parent

import com.example.parent.data.ParentUiPattern
import com.example.parent.model.ParentFeedbackEffectsCatalog
import com.example.parent.model.ParentRegionalLanguageRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParentUniversalThemesAndEffectsTest {

    @Test
    fun `parent exposes 10 unified themes 13 unified languages and 520 feedback effects`() {
        assertEquals(10, ParentUiPattern.entries.size)
        assertEquals(10, ParentUiPattern.entries.map { it.wireValue }.toSet().size)
        assertEquals(13, ParentRegionalLanguageRegistry.supportedLanguages.size)
        assertTrue(ParentRegionalLanguageRegistry.supportedLanguages.any { it.code == "en" })
        assertTrue(ParentRegionalLanguageRegistry.supportedLanguages.any { it.code == "hi" })
        assertEquals(520, ParentFeedbackEffectsCatalog.allEffects.size)
        assertEquals(520, ParentFeedbackEffectsCatalog.allEffects.map { it.id }.toSet().size)
    }
}
