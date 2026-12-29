package com.example.parent.model

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class ParentRegionalLanguageOption(
    val code: String,
    val nativeLabel: String,
    val englishName: String
)

/**
 * 13-language Indian Regional Language catalog for Parent App with strict English (`en`) default.
 */
object ParentRegionalLanguageRegistry {
    const val DEFAULT_CODE = "en"

    private val _activeLanguageCode = MutableStateFlow(DEFAULT_CODE)
    val activeLanguageCode: StateFlow<String> = _activeLanguageCode.asStateFlow()

    fun setActiveLanguageCode(code: String) {
        _activeLanguageCode.value = normalizeCode(code)
    }

    val supportedLanguages: List<ParentRegionalLanguageOption> = listOf(
        ParentRegionalLanguageOption("en", "English", "English"),
        ParentRegionalLanguageOption("hi", "हिंदी", "Hindi"),
        ParentRegionalLanguageOption("mr", "मराठी", "Marathi"),
        ParentRegionalLanguageOption("gu", "ગુજરાતી", "Gujarati"),
        ParentRegionalLanguageOption("bn", "বাংলা", "Bengali"),
        ParentRegionalLanguageOption("ta", "தமிழ்", "Tamil"),
        ParentRegionalLanguageOption("te", "తెలుగు", "Telugu"),
        ParentRegionalLanguageOption("kn", "ಕನ್ನಡ", "Kannada"),
        ParentRegionalLanguageOption("ml", "മലയാളം", "Malayalam"),
        ParentRegionalLanguageOption("pa", "ਪੰਜਾਬੀ", "Punjabi"),
        ParentRegionalLanguageOption("or", "ଓଡ଼ିଆ", "Odia"),
        ParentRegionalLanguageOption("as", "অসমীয়া", "Assamese"),
        ParentRegionalLanguageOption("ur", "اردو", "Urdu")
    )

    /** Top 7 languages shown in UI pickers: English + Hindi + top 5 regional Indian languages. */
    val featuredLanguages: List<ParentRegionalLanguageOption> = listOf("en", "hi", "bn", "mr", "te", "ta", "gu")
        .mapNotNull { code -> supportedLanguages.find { it.code == code } }

    fun normalizeCode(raw: String?): String {
        val cleaned = raw?.trim()?.lowercase(Locale.US).orEmpty()
        return if (supportedLanguages.any { it.code == cleaned }) cleaned else DEFAULT_CODE
    }

    fun greetingFor(code: String?): String = when (normalizeCode(code)) {
        "hi" -> "नमस्ते अभिभावक"
        "mr" -> "नमस्कार पालक"
        "gu" -> "નમસ્તે વાલી"
        "bn" -> "নমস্কার অভিভাবক"
        "ta" -> "வணக்கம் பெற்றோர்"
        "te" -> "నమస్కారం తల్లిదండ్రులు"
        "kn" -> "ನಮಸ್ಕಾರ ಪೋಷಕರೇ"
        "ml" -> "നമസ്കാരം രക്ഷിതാവ്"
        "pa" -> "ਸਤ ਸ੍ਰੀ ਅਕਾਲ"
        "or" -> "ନମସ୍କାର ଅଭିଭାବକ"
        "as" -> "নমস্কাৰ অভিভাৱক"
        "ur" -> "آداب والدین"
        else -> "Welcome Parent"
    }
}
