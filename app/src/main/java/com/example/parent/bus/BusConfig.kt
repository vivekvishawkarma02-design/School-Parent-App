package com.example.parent.bus

import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Remote Config flags for "Where is my child's bus" (Parent app).
 * Default kill switch [DEFAULT_BUS_LIVE_ENABLED_PARENT] is strictly `false`
 * until enabled explicitly in Firebase Remote Config.
 */
data class ParentBusConfig(
    val busLiveEnabledParent: Boolean = DEFAULT_BUS_LIVE_ENABLED_PARENT,
    val busLiveStaleMinutes: Long = DEFAULT_BUS_LIVE_STALE_MINUTES,
    val busLiveMaxListenMinutes: Long = DEFAULT_BUS_LIVE_MAX_LISTEN_MINUTES,
    val busStatusRefreshSec: Long = DEFAULT_BUS_STATUS_REFRESH_SEC,
    val busRouteCacheMinutes: Long = DEFAULT_BUS_ROUTE_CACHE_MINUTES,
    val busContractV11EnabledParent: Boolean = DEFAULT_BUS_CONTRACT_V11_ENABLED_PARENT,
) {
    fun clamped(): ParentBusConfig = copy(
        busLiveStaleMinutes = busLiveStaleMinutes.coerceIn(MIN_STALE_MINUTES, MAX_STALE_MINUTES),
        busLiveMaxListenMinutes = busLiveMaxListenMinutes.coerceIn(MIN_MAX_LISTEN_MINUTES, MAX_MAX_LISTEN_MINUTES),
        busStatusRefreshSec = busStatusRefreshSec.coerceIn(MIN_STATUS_REFRESH_SEC, MAX_STATUS_REFRESH_SEC),
        busRouteCacheMinutes = busRouteCacheMinutes.coerceIn(MIN_ROUTE_CACHE_MINUTES, MAX_ROUTE_CACHE_MINUTES),
    )

    val staleThresholdMs: Long
        get() = clamped().busLiveStaleMinutes * 60_000L

    val maxListenDurationMs: Long
        get() = clamped().busLiveMaxListenMinutes * 60_000L

    val statusRefreshIntervalMs: Long
        get() = clamped().busStatusRefreshSec * 1_000L

    val routeCacheTtlMs: Long
        get() = clamped().busRouteCacheMinutes * 60_000L

    companion object {
        const val KEY_BUS_LIVE_ENABLED_PARENT = "bus_live_enabled_parent"
        const val KEY_BUS_CONTRACT_V11_ENABLED_PARENT = "bus_contract_v11_enabled_parent"
        const val KEY_BUS_LIVE_STALE_MINUTES = "bus_live_stale_minutes"
        const val KEY_BUS_LIVE_MAX_LISTEN_MINUTES = "bus_live_max_listen_minutes"
        const val KEY_BUS_STATUS_REFRESH_SEC = "bus_status_refresh_sec"
        const val KEY_BUS_ROUTE_CACHE_MINUTES = "bus_route_cache_minutes"

        const val DEFAULT_BUS_LIVE_ENABLED_PARENT = false
        const val DEFAULT_BUS_CONTRACT_V11_ENABLED_PARENT = true
        const val DEFAULT_BUS_LIVE_STALE_MINUTES = 10L
        const val DEFAULT_BUS_LIVE_MAX_LISTEN_MINUTES = 30L
        const val DEFAULT_BUS_STATUS_REFRESH_SEC = 60L
        const val DEFAULT_BUS_ROUTE_CACHE_MINUTES = 30L

        const val MIN_STALE_MINUTES = 3L
        const val MAX_STALE_MINUTES = 30L

        const val MIN_MAX_LISTEN_MINUTES = 5L
        const val MAX_MAX_LISTEN_MINUTES = 120L

        const val MIN_STATUS_REFRESH_SEC = 30L
        const val MAX_STATUS_REFRESH_SEC = 300L

        const val MIN_ROUTE_CACHE_MINUTES = 5L
        const val MAX_ROUTE_CACHE_MINUTES = 240L

        fun defaultMap(): Map<String, Any> = mapOf(
            KEY_BUS_LIVE_ENABLED_PARENT to DEFAULT_BUS_LIVE_ENABLED_PARENT,
            KEY_BUS_CONTRACT_V11_ENABLED_PARENT to DEFAULT_BUS_CONTRACT_V11_ENABLED_PARENT,
            KEY_BUS_LIVE_STALE_MINUTES to DEFAULT_BUS_LIVE_STALE_MINUTES,
            KEY_BUS_LIVE_MAX_LISTEN_MINUTES to DEFAULT_BUS_LIVE_MAX_LISTEN_MINUTES,
            KEY_BUS_STATUS_REFRESH_SEC to DEFAULT_BUS_STATUS_REFRESH_SEC,
            KEY_BUS_ROUTE_CACHE_MINUTES to DEFAULT_BUS_ROUTE_CACHE_MINUTES,
        )

        fun fromMap(raw: Map<String, Any?>): ParentBusConfig {
            val enabled = parseStrictBooleanFalseDefault(raw[KEY_BUS_LIVE_ENABLED_PARENT])
            val contractV11Enabled = if (raw.containsKey(KEY_BUS_CONTRACT_V11_ENABLED_PARENT)) {
                parseStrictBooleanFalseDefault(raw[KEY_BUS_CONTRACT_V11_ENABLED_PARENT])
            } else {
                DEFAULT_BUS_CONTRACT_V11_ENABLED_PARENT
            }
            val staleMin = parseLongOrDefault(raw[KEY_BUS_LIVE_STALE_MINUTES], DEFAULT_BUS_LIVE_STALE_MINUTES)
            val maxListenMin = parseLongOrDefault(
                raw[KEY_BUS_LIVE_MAX_LISTEN_MINUTES],
                DEFAULT_BUS_LIVE_MAX_LISTEN_MINUTES,
            )
            val refreshSec = parseLongOrDefault(raw[KEY_BUS_STATUS_REFRESH_SEC], DEFAULT_BUS_STATUS_REFRESH_SEC)
            val routeCacheMin = parseLongOrDefault(raw[KEY_BUS_ROUTE_CACHE_MINUTES], DEFAULT_BUS_ROUTE_CACHE_MINUTES)
            return ParentBusConfig(
                busLiveEnabledParent = enabled,
                busLiveStaleMinutes = staleMin,
                busLiveMaxListenMinutes = maxListenMin,
                busStatusRefreshSec = refreshSec,
                busRouteCacheMinutes = routeCacheMin,
                busContractV11EnabledParent = contractV11Enabled,
            ).clamped()
        }

        fun fromRemoteConfig(remoteConfig: FirebaseRemoteConfig): ParentBusConfig {
            val enabled = readStrictBooleanFlag(remoteConfig, KEY_BUS_LIVE_ENABLED_PARENT)
            val contractV11Enabled = readStrictBooleanFlag(
                remoteConfig,
                KEY_BUS_CONTRACT_V11_ENABLED_PARENT,
                defaultWhenStatic = DEFAULT_BUS_CONTRACT_V11_ENABLED_PARENT,
            )

            val staleMin = runCatching {
                remoteConfig.getLong(KEY_BUS_LIVE_STALE_MINUTES)
            }.getOrDefault(DEFAULT_BUS_LIVE_STALE_MINUTES)

            val maxListenMin = runCatching {
                remoteConfig.getLong(KEY_BUS_LIVE_MAX_LISTEN_MINUTES)
            }.getOrDefault(DEFAULT_BUS_LIVE_MAX_LISTEN_MINUTES)

            val refreshSec = runCatching {
                remoteConfig.getLong(KEY_BUS_STATUS_REFRESH_SEC)
            }.getOrDefault(DEFAULT_BUS_STATUS_REFRESH_SEC)

            val routeCacheMin = runCatching {
                remoteConfig.getLong(KEY_BUS_ROUTE_CACHE_MINUTES)
            }.getOrDefault(DEFAULT_BUS_ROUTE_CACHE_MINUTES)

            return ParentBusConfig(
                busLiveEnabledParent = enabled,
                busLiveStaleMinutes = staleMin,
                busLiveMaxListenMinutes = maxListenMin,
                busStatusRefreshSec = refreshSec,
                busRouteCacheMinutes = routeCacheMin,
                busContractV11EnabledParent = contractV11Enabled,
            ).clamped()
        }

        private fun readStrictBooleanFlag(
            remoteConfig: FirebaseRemoteConfig,
            key: String,
            defaultWhenStatic: Boolean = false,
        ): Boolean {
            return runCatching {
                val value = remoteConfig.getValue(key)
                if (value.source == FirebaseRemoteConfig.VALUE_SOURCE_STATIC) {
                    defaultWhenStatic
                } else {
                    value.asString().trim().equals("true", ignoreCase = true)
                }
            }.getOrDefault(defaultWhenStatic)
        }

        internal fun parseStrictBooleanFalseDefault(raw: Any?): Boolean {
            return when (raw) {
                is Boolean -> raw
                is String -> raw.trim().equals("true", ignoreCase = true)
                else -> false
            }
        }

        internal fun parseLongOrDefault(raw: Any?, defaultValue: Long): Long {
            return when (raw) {
                is Long -> raw
                is Int -> raw.toLong()
                is Number -> raw.toLong()
                is String -> raw.trim().toLongOrNull() ?: defaultValue
                else -> defaultValue
            }
        }
    }
}

object BusConfigRegistry {
    private val _config = MutableStateFlow(ParentBusConfig())
    val config: StateFlow<ParentBusConfig> = _config.asStateFlow()

    fun replace(newConfig: ParentBusConfig) {
        _config.value = newConfig.clamped()
    }
}

object AppForegroundRegistry {
    private val _isForeground = MutableStateFlow(true)
    val isForeground: StateFlow<Boolean> = _isForeground.asStateFlow()

    fun setForeground(foreground: Boolean) {
        _isForeground.value = foreground
    }
}
