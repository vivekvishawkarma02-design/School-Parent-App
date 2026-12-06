package com.example.parent.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Describes whether the current device can render translucent liquid glass effects smoothly.
 * Low-RAM devices (<3 GB), `isLowRamDevice`, and pre-Android 12 devices fall back to crisp opaque surfaces
 * with 0 blur and 0 drop shadow.
 */
data class GlassCapability(
    val supportsLiquidGlass: Boolean,
    val reason: String = REASON_CAPABLE,
) {
    companion object {
        const val REASON_CAPABLE = "capable"
        const val REASON_LOW_RAM_FLAG = "low_ram_device"
        const val REASON_LOW_TOTAL_RAM = "under_3gb_ram"
        const val REASON_OLD_SDK = "pre_android_12"
        const val THREE_GB_BYTES = 3L * 1024L * 1024L * 1024L
    }
}

val LocalGlassCapability = staticCompositionLocalOf {
    GlassCapability(supportsLiquidGlass = true, reason = GlassCapability.REASON_CAPABLE)
}

object GlassCapabilityResolver {
    fun resolve(
        isLowRamDevice: Boolean,
        totalRamBytes: Long,
        sdkInt: Int,
    ): GlassCapability {
        if (isLowRamDevice) {
            return GlassCapability(supportsLiquidGlass = false, reason = GlassCapability.REASON_LOW_RAM_FLAG)
        }
        if (totalRamBytes in 1L until GlassCapability.THREE_GB_BYTES) {
            return GlassCapability(supportsLiquidGlass = false, reason = GlassCapability.REASON_LOW_TOTAL_RAM)
        }
        if (sdkInt < Build.VERSION_CODES.S) {
            return GlassCapability(supportsLiquidGlass = false, reason = GlassCapability.REASON_OLD_SDK)
        }
        return GlassCapability(supportsLiquidGlass = true, reason = GlassCapability.REASON_CAPABLE)
    }

    fun detect(context: Context): GlassCapability {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val isLowRam = am?.isLowRamDevice == true
        val memInfo = ActivityManager.MemoryInfo()
        runCatching { am?.getMemoryInfo(memInfo) }
        return resolve(
            isLowRamDevice = isLowRam,
            totalRamBytes = memInfo.totalMem,
            sdkInt = Build.VERSION.SDK_INT,
        )
    }
}
