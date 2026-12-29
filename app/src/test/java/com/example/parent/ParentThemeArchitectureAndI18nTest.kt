package com.example.parent

import androidx.compose.ui.graphics.Color
import com.example.parent.data.ParentUiPattern
import com.example.parent.model.ParentRegionalLanguageRegistry
import com.example.parent.model.i18n.parentUiStr
import com.example.parent.ui.theme.parentArchSpecFor
import com.example.parent.ui.theme.resolvedParentPatternPalette
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class ParentThemeArchitectureAndI18nTest {

    private val all13Langs = listOf("en", "hi", "mr", "gu", "bn", "ta", "te", "kn", "ml", "pa", "or", "as", "ur")

    @After
    fun resetLang() {
        ParentRegionalLanguageRegistry.setActiveLanguageCode("en")
    }

    private fun resolveAppDir(): File {
        return listOf(File("."), File("app")).firstOrNull {
            File(it, "src/main/res/values/strings.xml").exists()
        } ?: error("Could not locate app dir from ${File(".").absolutePath}")
    }

    private fun luminance(c: Color): Double {
        fun lin(v: Float): Double {
            val d = v.toDouble().coerceIn(0.0, 1.0)
            return if (d <= 0.04045) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * lin(c.red) + 0.7152 * lin(c.green) + 0.0722 * lin(c.blue)
    }

    private fun contrast(fg: Color, bg: Color): Double {
        val l1 = luminance(fg)
        val l2 = luminance(bg)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    private fun parseKeys(xml: File): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml)
        val nodes = doc.getElementsByTagName("string")
        val out = linkedMapOf<String, String>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            val name = el.getAttribute("name")
            if (name.isNotBlank()) out[name] = el.textContent ?: ""
        }
        return out
    }

    @Test
    fun allTenParentArchitectures_areDistinct_independentLightDark_andMeetWcagAA() {
        val specs = ParentUiPattern.entries.map { parentArchSpecFor(it) }
        assertEquals(10, specs.size)
        assertEquals("All 10 nav chromes must be distinct", 10, specs.map { it.navChrome }.toSet().size)
        assertEquals("All 10 card chromes must be distinct", 10, specs.map { it.cardChrome }.toSet().size)

        val failures = mutableListOf<String>()
        specs.forEach { spec ->
            assertNotEquals(
                "Light and Dark surface must differ for ${spec.pattern}",
                spec.light.surface,
                spec.dark.surface
            )
            listOf(false, true).forEach { dark ->
                val p = resolvedParentPatternPalette(spec, dark)
                val mode = if (dark) "DARK" else "LIGHT"
                val pairs = listOf(
                    "onPrimary/primary" to (p.onPrimary to p.primary),
                    "onPrimaryContainer/primaryContainer" to (p.onPrimaryContainer to p.primaryContainer),
                    "onSecondary/secondary" to (p.onSecondary to p.secondary),
                    "textPrimary/background" to (p.textPrimary to p.background),
                    "textPrimary/surface" to (p.textPrimary to p.surface),
                    "textSecondary/surface" to (p.textSecondary to p.surface)
                )
                pairs.forEach { (label, pair) ->
                    val ratio = contrast(pair.first, pair.second)
                    if (ratio < 4.5) {
                        failures += "${spec.pattern} [$mode] $label = ${"%.2f".format(ratio)}:1"
                    }
                }
            }
        }
        assertTrue("Parent WCAG AA failures:\n${failures.joinToString("\n")}", failures.isEmpty())
    }

    @Test
    fun allThirteenLocaleXmls_haveExactKeyAndPlaceholderParity() {
        val appDir = resolveAppDir()
        val baseKeys = parseKeys(File(appDir, "src/main/res/values/strings.xml"))
        val phRegex = Regex("%[0-9]+\\$[sd]|%\\.[0-9]+f")
        assertTrue(baseKeys.size >= 770)

        all13Langs.forEach { lc ->
            val file = File(appDir, "src/main/res/values-$lc/strings.xml")
            assertTrue("Missing $file", file.exists())
            val localized = parseKeys(file)
            assertEquals("Key parity mismatch for values-$lc", baseKeys.keys, localized.keys)
            baseKeys.forEach { (k, baseVal) ->
                val locVal = localized[k].orEmpty()
                assertEquals(
                    "Placeholder mismatch in values-$lc/$k",
                    phRegex.findAll(baseVal).map { it.value }.sorted().toList(),
                    phRegex.findAll(locVal).map { it.value }.sorted().toList()
                )
            }
        }
    }

    @Test
    fun runtimeParentCatalog_resolvesAllRegionalLanguages() {
        ParentRegionalLanguageRegistry.setActiveLanguageCode("en")
        assertEquals("Absent", parentUiStr(false, "अनुपस्थित", "Absent"))
        assertEquals("अनुपस्थित", parentUiStr(true, "अनुपस्थित", "Absent"))

        ParentRegionalLanguageRegistry.setActiveLanguageCode("hi")
        assertEquals("अनुपस्थित", parentUiStr(false, "अनुपस्थित", "Absent"))

        listOf("mr", "ta", "ur", "as", "gu", "bn", "te", "kn", "ml", "pa", "or").forEach { lc ->
            ParentRegionalLanguageRegistry.setActiveLanguageCode(lc)
            val translated = parentUiStr(false, "अनुपस्थित", "Absent")
            assertTrue("Expected non-blank translation for $lc", translated.isNotBlank())
            assertNotEquals("Expected localized text for $lc", "Absent", translated)
        }
        assertEquals(5, ParentUiPattern.flagshipPatterns.size)
        all13Langs.forEach { lc ->
            val reply = com.example.parent.ui.components.ParentSupportChatbotEngine.reply("fees", lc, isHindi = lc == "hi")
            assertTrue("Expected Parent chatbot reply for $lc", reply.isNotBlank())
            if (lc != "en") {
                val enReply = com.example.parent.ui.components.ParentSupportChatbotEngine.reply("fees", "en", isHindi = false)
                assertNotEquals("Expected localized Parent chatbot reply for $lc", enReply, reply)
            }
        }
    }
}
