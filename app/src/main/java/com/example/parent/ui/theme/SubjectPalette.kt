package com.example.parent.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.parent.model.CalendarKind
import java.util.Locale

@Immutable
data class SubjectChipColors(
    val containerColor: Color,
    val contentColor: Color,
    val borderColor: Color,
)

enum class CalendarMarkerShape {
    CIRCLE,
    DIAMOND,
    SQUARE,
    TRIANGLE,
    RING,
}

@Immutable
data class CalendarKindVisual(
    val tone: StatusTone,
    val icon: ImageVector,
    val shape: CalendarMarkerShape,
)

/**
 * High-contrast, deterministic subject color pills (>= 4.5:1 AA contrast in both Light and Dark themes)
 * and distinct CalendarKind shapes/icons so status never relies on color alone.
 * Stored in ui/theme to satisfy architecture checks keeping hex literals out of ui/screens.
 */
object SubjectPalette {

    private val LIGHT_PAIRS = listOf(
        // Sky blue
        SubjectChipColors(Color(0xFFD6E9FF), Color(0xFF002B54), Color(0xFF8ABAF0)),
        // Emerald teal
        SubjectChipColors(Color(0xFFD1FAE5), Color(0xFF023E2D), Color(0xFF6EE7B7)),
        // Warm amber
        SubjectChipColors(Color(0xFFFEF3C7), Color(0xFF451A03), Color(0xFFF59E0B)),
        // Indigo violet
        SubjectChipColors(Color(0xFFE0E7FF), Color(0xFF1E1B4B), Color(0xFFA5B4FC)),
        // Rose berry
        SubjectChipColors(Color(0xFFFFE4E6), Color(0xFF6B0F24), Color(0xFFFDA4AF)),
        // Cyan slate
        SubjectChipColors(Color(0xFFCFFAFE), Color(0xFF083344), Color(0xFF67E8F9)),
    )

    private val DARK_PAIRS = listOf(
        SubjectChipColors(Color(0xFF0C3B6E), Color(0xFFE0F0FF), Color(0xFF3882CC)),
        SubjectChipColors(Color(0xFF064E3B), Color(0xFFD1FAE5), Color(0xFF10B981)),
        SubjectChipColors(Color(0xFF5A2B08), Color(0xFFFEF3C7), Color(0xFFD97706)),
        SubjectChipColors(Color(0xFF2E276D), Color(0xFFE0E7FF), Color(0xFF818CF8)),
        SubjectChipColors(Color(0xFF6B142C), Color(0xFFFFE4E6), Color(0xFFF43F5E)),
        SubjectChipColors(Color(0xFF114B5F), Color(0xFFCFFAFE), Color(0xFF22D3EE)),
    )

    fun colorsForSubject(subject: String, isDark: Boolean): SubjectChipColors {
        val idx = resolveBucketIndex(subject)
        return if (isDark) DARK_PAIRS[idx] else LIGHT_PAIRS[idx]
    }

    internal fun resolveBucketIndex(subject: String): Int {
        val clean = subject.trim().lowercase(Locale.ROOT)
        if (clean.isEmpty()) return 0
        return when {
            clean.contains("math") || clean.contains("गणित") -> 0
            clean.contains("sci") || clean.contains("विज्ञान") || clean.contains("evs") ||
                clean.contains("bio") || clean.contains("phys") || clean.contains("chem") -> 1
            clean.contains("hindi") || clean.contains("हिंदी") || clean.contains("हिन्दी") ||
                clean.contains("sanskrit") || clean.contains("संस्कृत") -> 2
            clean.contains("eng") || clean.contains("अंग्रे") || clean.contains("इंगलिश") -> 3
            clean.contains("soc") || clean.contains("hist") || clean.contains("geo") ||
                clean.contains("सामाजिक") || clean.contains("भूगोल") || clean.contains("इतिहास") -> 4
            clean.contains("comp") || clean.contains("it") || clean.contains("कंप्यूटर") ||
                clean.contains("art") || clean.contains("gk") || clean.contains("sport") -> 5
            else -> {
                var hash = 0
                for (ch in clean) {
                    hash = (hash * 31 + ch.code) and 0x7FFFFFFF
                }
                hash % LIGHT_PAIRS.size
            }
        }
    }

    fun visualForCalendarKind(kind: CalendarKind): CalendarKindVisual {
        return when (kind) {
            CalendarKind.HOLIDAY -> CalendarKindVisual(
                tone = StatusTone.DANGER,
                icon = Icons.Rounded.BeachAccess,
                shape = CalendarMarkerShape.CIRCLE,
            )
            CalendarKind.EXAM -> CalendarKindVisual(
                tone = StatusTone.WARNING,
                icon = Icons.Rounded.EditNote,
                shape = CalendarMarkerShape.DIAMOND,
            )
            CalendarKind.PTM -> CalendarKindVisual(
                tone = StatusTone.INFO,
                icon = Icons.Rounded.Groups,
                shape = CalendarMarkerShape.SQUARE,
            )
            CalendarKind.EVENT -> CalendarKindVisual(
                tone = StatusTone.SUCCESS,
                icon = Icons.Rounded.Celebration,
                shape = CalendarMarkerShape.TRIANGLE,
            )
            CalendarKind.OTHER -> CalendarKindVisual(
                tone = StatusTone.NEUTRAL,
                icon = Icons.AutoMirrored.Rounded.EventNote,
                shape = CalendarMarkerShape.RING,
            )
        }
    }
}
