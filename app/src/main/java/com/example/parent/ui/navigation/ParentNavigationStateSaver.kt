package com.example.parent.ui.navigation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.example.parent.ui.screens.InfoPlaceholderType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class ParentTransientNavState(
    val detailReturnSubScreen: SubScreen = SubScreen.None,
    val subScreen: SubScreen = SubScreen.None,
    val requestedNoticesSegment: Int = 0,
)

/**
 * Pure encoding/decoding helpers for persisting non-PII transient navigation state across
 * Android process death via [SavedStateHandle].
 *
 * Notice/diary [SubScreen.Detail] payloads are intentionally NOT serialized into the saved-state
 * bundle (avoids putting school records or large objects into IPC bundles); restoring from a
 * killed Detail view returns cleanly to [detailReturnSubScreen] (e.g. Homework or the active tab).
 */
internal object ParentTransientNavCodec {
    const val KEY_SUB_SCREEN = "parent_nav_sub_screen"
    const val KEY_DETAIL_RETURN_SUB_SCREEN = "parent_nav_detail_return_sub_screen"
    const val KEY_REQUESTED_NOTICES_SEGMENT = "parent_nav_requested_notices_segment"

    private const val ROUTE_NONE = "NONE"
    private const val ROUTE_HOMEWORK = "HOMEWORK"
    private const val ROUTE_CURRICULUM = "CURRICULUM"
    private const val ROUTE_LIBRARY = "LIBRARY"
    private const val ROUTE_TIMETABLE = "TIMETABLE"
    private const val ROUTE_CALENDAR = "CALENDAR"
    private const val ROUTE_RESULTS = "RESULTS"
    private const val ROUTE_BUS_TRACKING = "BUS_TRACKING"
    private const val ROUTE_MESSENGER = "MESSENGER"
    private const val ROUTE_AI_HELPER = "AI_HELPER"
    private const val ROUTE_USER_PROFILE = "USER_PROFILE"
    private const val ROUTE_PROFILE = "PROFILE"
    private const val ROUTE_LINK_CHECK = "LINK_CHECK"
    private const val ROUTE_LICENSES = "OPEN_SOURCE_LICENSES"
    private const val PREFIX_INFO = "INFO:"

    fun encodeSubScreen(
        subScreen: SubScreen,
        detailReturnFallback: SubScreen = SubScreen.None,
    ): String = when (subScreen) {
        SubScreen.None -> ROUTE_NONE
        SubScreen.Homework -> ROUTE_HOMEWORK
        SubScreen.Curriculum -> ROUTE_CURRICULUM
        SubScreen.Library -> ROUTE_LIBRARY
        SubScreen.Timetable -> ROUTE_TIMETABLE
        SubScreen.Calendar -> ROUTE_CALENDAR
        SubScreen.Results -> ROUTE_RESULTS
        SubScreen.BusTracking -> ROUTE_BUS_TRACKING
        SubScreen.Messenger -> ROUTE_MESSENGER
        SubScreen.AiHelper -> ROUTE_AI_HELPER
        SubScreen.UserProfile -> ROUTE_USER_PROFILE
        SubScreen.Profile -> ROUTE_PROFILE
        SubScreen.LinkCheck -> ROUTE_LINK_CHECK
        SubScreen.OpenSourceLicenses -> ROUTE_LICENSES
        is SubScreen.InfoPlaceholder -> "$PREFIX_INFO${subScreen.type.name}"
        is SubScreen.Detail -> {
            if (detailReturnFallback is SubScreen.Detail) ROUTE_NONE
            else encodeSubScreen(detailReturnFallback, SubScreen.None)
        }
    }

    fun decodeSubScreen(raw: String?): SubScreen {
        val value = raw?.trim().orEmpty()
        return when {
            value == ROUTE_HOMEWORK -> SubScreen.Homework
            value == ROUTE_CURRICULUM -> SubScreen.Curriculum
            value == ROUTE_LIBRARY -> SubScreen.Library
            value == ROUTE_TIMETABLE -> SubScreen.Timetable
            value == ROUTE_CALENDAR -> SubScreen.Calendar
            value == ROUTE_RESULTS -> SubScreen.Results
            value == ROUTE_BUS_TRACKING -> SubScreen.BusTracking
            value == ROUTE_MESSENGER -> SubScreen.Messenger
            value == ROUTE_AI_HELPER -> SubScreen.AiHelper
            value == ROUTE_USER_PROFILE -> SubScreen.UserProfile
            value == ROUTE_PROFILE -> SubScreen.Profile
            value == ROUTE_LINK_CHECK -> SubScreen.LinkCheck
            value == ROUTE_LICENSES -> SubScreen.OpenSourceLicenses
            value.startsWith(PREFIX_INFO) -> {
                val typeName = value.removePrefix(PREFIX_INFO)
                val type = InfoPlaceholderType.entries.firstOrNull { it.name == typeName }
                if (type != null) SubScreen.InfoPlaceholder(type) else SubScreen.None
            }
            else -> SubScreen.None
        }
    }

    fun sanitizeNoticesSegment(segment: Int): Int = segment.coerceIn(0, 1)
}

/**
 * Small [SavedStateHandle]-backed ViewModel holding transient sub-screen navigation state
 * (`subScreen`, `detailReturnSubScreen`, `requestedNoticesSegment`) so it survives process death
 * without adding lines to `ParentAppViewModel.kt`.
 */
internal class ParentNavigationStateViewModel(
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val mutableNavState = MutableStateFlow(
        ParentTransientNavState(
            detailReturnSubScreen = ParentTransientNavCodec.decodeSubScreen(
                savedStateHandle.get<String>(ParentTransientNavCodec.KEY_DETAIL_RETURN_SUB_SCREEN),
            ),
            subScreen = ParentTransientNavCodec.decodeSubScreen(
                savedStateHandle.get<String>(ParentTransientNavCodec.KEY_SUB_SCREEN),
            ),
            requestedNoticesSegment = ParentTransientNavCodec.sanitizeNoticesSegment(
                savedStateHandle.get<Int>(ParentTransientNavCodec.KEY_REQUESTED_NOTICES_SEGMENT) ?: 0,
            ),
        ),
    )
    val navState: StateFlow<ParentTransientNavState> = mutableNavState.asStateFlow()

    val detailReturnSubScreen: SubScreen
        get() = mutableNavState.value.detailReturnSubScreen

    val subScreen: SubScreen
        get() = mutableNavState.value.subScreen

    val requestedNoticesSegment: Int
        get() = mutableNavState.value.requestedNoticesSegment

    fun navigateTo(next: SubScreen) {
        val current = mutableNavState.value
        mutableNavState.value = current.copy(subScreen = next)
        savedStateHandle[ParentTransientNavCodec.KEY_SUB_SCREEN] =
            ParentTransientNavCodec.encodeSubScreen(next, current.detailReturnSubScreen)
    }

    fun updateDetailReturn(target: SubScreen) {
        val safeTarget = if (target is SubScreen.Detail) SubScreen.None else target
        val current = mutableNavState.value
        mutableNavState.value = current.copy(detailReturnSubScreen = safeTarget)
        savedStateHandle[ParentTransientNavCodec.KEY_DETAIL_RETURN_SUB_SCREEN] =
            ParentTransientNavCodec.encodeSubScreen(safeTarget, SubScreen.None)
        if (current.subScreen is SubScreen.Detail) {
            savedStateHandle[ParentTransientNavCodec.KEY_SUB_SCREEN] =
                ParentTransientNavCodec.encodeSubScreen(current.subScreen, safeTarget)
        }
    }

    fun updateNoticesSegment(segment: Int) {
        val clean = ParentTransientNavCodec.sanitizeNoticesSegment(segment)
        mutableNavState.value = mutableNavState.value.copy(requestedNoticesSegment = clean)
        savedStateHandle[ParentTransientNavCodec.KEY_REQUESTED_NOTICES_SEGMENT] = clean
    }

    fun reset() {
        mutableNavState.value = ParentTransientNavState()
        savedStateHandle.remove<String>(ParentTransientNavCodec.KEY_SUB_SCREEN)
        savedStateHandle.remove<String>(ParentTransientNavCodec.KEY_DETAIL_RETURN_SUB_SCREEN)
        savedStateHandle.remove<Int>(ParentTransientNavCodec.KEY_REQUESTED_NOTICES_SEGMENT)
    }
}
