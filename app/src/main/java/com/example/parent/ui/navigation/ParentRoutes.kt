package com.example.parent.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.School
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.parent.R
import com.example.parent.ui.screens.DetailPayload
import com.example.parent.ui.screens.InfoPlaceholderType
import com.example.parent.ui.state.MainTab
import java.util.Locale

internal sealed interface SubScreen {
    data object None : SubScreen
    data object Homework : SubScreen
    data object Curriculum : SubScreen
    data object Library : SubScreen
    data object Timetable : SubScreen
    data object Calendar : SubScreen
    data object Results : SubScreen
    data object BusTracking : SubScreen
    data object Messenger : SubScreen
    data object AiHelper : SubScreen
    data object UserProfile : SubScreen
    data class Detail(val payload: DetailPayload) : SubScreen
    data object Profile : SubScreen
    data object LinkCheck : SubScreen
    data object OpenSourceLicenses : SubScreen
    data class InfoPlaceholder(val type: InfoPlaceholderType) : SubScreen
}

internal data class NavItemSpec(
    val tab: MainTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

/**
 * The five top-level tabs shown in the floating bottom bar and navigation rail.
 * [MainTab.RESULTS] remains in the enum for saved-state and legacy route compatibility and maps
 * visually under [MainTab.LEARNING].
 */
val PRIMARY_BOTTOM_TABS: List<MainTab> = listOf(
    MainTab.HOME,
    MainTab.LEARNING,
    MainTab.ATTENDANCE,
    MainTab.FEES,
    MainTab.NOTICES,
)

internal fun buildPrimaryNavItems(): List<NavItemSpec> = listOf(
    NavItemSpec(MainTab.HOME, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    NavItemSpec(MainTab.LEARNING, R.string.nav_learning, Icons.Rounded.School, Icons.Outlined.School, "nav_learning"),
    NavItemSpec(MainTab.ATTENDANCE, R.string.nav_attendance, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_attendance"),
    NavItemSpec(MainTab.FEES, R.string.nav_fees, Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_fees"),
    NavItemSpec(MainTab.NOTICES, R.string.nav_notices, Icons.Rounded.Campaign, Icons.Outlined.Campaign, "nav_notices"),
)

internal fun resolveHighlightedNavTab(currentTab: MainTab): MainTab =
    if (currentTab == MainTab.RESULTS) MainTab.LEARNING else currentTab

sealed interface ParentRouteTarget {
    data class Tab(val tab: MainTab) : ParentRouteTarget
    data class SubRoute(val name: String, val hostTab: MainTab) : ParentRouteTarget
}

/**
 * Resolves both current and legacy route keys so existing links and deep routes keep working.
 */
object ParentRouteResolver {
    fun resolve(raw: String?): ParentRouteTarget {
        val key = raw?.trim()?.uppercase(Locale.ROOT).orEmpty()
        return when (key) {
            "HOME" -> ParentRouteTarget.Tab(MainTab.HOME)
            "LEARNING", "PADHAI", "STUDY" -> ParentRouteTarget.Tab(MainTab.LEARNING)
            "ATTENDANCE" -> ParentRouteTarget.Tab(MainTab.ATTENDANCE)
            "FEES" -> ParentRouteTarget.Tab(MainTab.FEES)
            "NOTICES" -> ParentRouteTarget.Tab(MainTab.NOTICES)
            "RESULTS" -> ParentRouteTarget.SubRoute("RESULTS", MainTab.LEARNING)
            "HOMEWORK", "DIARY" -> ParentRouteTarget.SubRoute("HOMEWORK", MainTab.LEARNING)
            "CURRICULUM", "SYLLABUS" -> ParentRouteTarget.SubRoute("CURRICULUM", MainTab.LEARNING)
            "TIMETABLE" -> ParentRouteTarget.SubRoute("TIMETABLE", MainTab.LEARNING)
            "CALENDAR" -> ParentRouteTarget.SubRoute("CALENDAR", MainTab.LEARNING)
            "LIBRARY" -> ParentRouteTarget.SubRoute("LIBRARY", MainTab.LEARNING)
            "BUS", "BUS_TRACKING", "TRANSPORT" -> ParentRouteTarget.SubRoute("BUS_TRACKING", MainTab.HOME)
            "PROFILE", "SETTINGS" -> ParentRouteTarget.SubRoute("PROFILE", MainTab.HOME)
            "LINK_CHECK" -> ParentRouteTarget.SubRoute("LINK_CHECK", MainTab.HOME)
            else -> ParentRouteTarget.Tab(MainTab.HOME)
        }
    }

    fun resolveSavedTab(raw: String?): MainTab? {
        val key = raw?.trim()?.uppercase(Locale.ROOT).orEmpty()
        return MainTab.entries.firstOrNull { it.name == key }
    }
}

/**
 * Pure back-navigation state helper for bottom tabs: pressing Back from any non-Home tab root
 * returns to [MainTab.HOME], and pressing Back on [MainTab.HOME] returns null so the app exits.
 */
class ParentTabBackStackController(
    initialTab: MainTab = MainTab.HOME,
) {
    var currentTab: MainTab = initialTab
        private set

    fun selectTab(tab: MainTab) {
        currentTab = tab
    }

    fun handleBack(): MainTab? {
        return if (currentTab != MainTab.HOME) {
            currentTab = MainTab.HOME
            MainTab.HOME
        } else {
            null
        }
    }
}
