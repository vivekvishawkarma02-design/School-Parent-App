package com.example.parent

import com.example.parent.ads.AdsConfig
import com.example.parent.ads.ParentAdsConfig
import com.example.parent.bus.ParentBusConfig
import com.example.parent.data.RemoteConfigDefaults
import com.example.parent.data.resolveUseFirestoreFromRemoteConfig
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * P27 Part 2 Guard Test:
 * 1. Locks down that sensitive features (Live Bus GPS, Bus Contract v1.1, App Check) default to FALSE in-app.
 * 2. Enforces that EVERY Remote Config key declared in [RemoteConfigDefaults.allDefaults] is explicitly
 *    documented in docs/REMOTE_CONFIG_FLAGS_PARENT.md.
 * 3. Enforces that resolveUseFirestoreFromRemoteConfig behaves as an authoritative kill-switch.
 */
class P27RemoteConfigFlagRegistryTest {

    private fun resolveRepoRoot(): File {
        var current: File? = File(".").absoluteFile
        while (current != null) {
            if (File(current, "settings.gradle.kts").exists() && File(current, "app").isDirectory) {
                return current
            }
            current = current.parentFile
        }
        return File(".").absoluteFile
    }

    @Test
    fun `critical feature flags default to FALSE in app`() {
        assertFalse(
            "bus_live_enabled_parent must default to false until enabled in Remote Config",
            ParentBusConfig.DEFAULT_BUS_LIVE_ENABLED_PARENT,
        )
        assertFalse(
            "bus_contract_v11_enabled_parent must default to false until backend contract is verified",
            ParentBusConfig.DEFAULT_BUS_CONTRACT_V11_ENABLED_PARENT,
        )
        assertFalse(
            "app_check_enabled must default to false until Play Integrity registration is complete",
            RemoteConfigDefaults.DEFAULT_APP_CHECK_ENABLED,
        )

        val busDefaults = ParentBusConfig()
        assertFalse(busDefaults.busLiveEnabledParent)
        assertFalse(busDefaults.busContractV11EnabledParent)
    }

    @Test
    fun `all registered Remote Config keys are documented in REMOTE_CONFIG_FLAGS_PARENT md`() {
        val root = resolveRepoRoot()
        val docFile = File(root, "docs/REMOTE_CONFIG_FLAGS_PARENT.md")
        assertTrue("docs/REMOTE_CONFIG_FLAGS_PARENT.md must exist", docFile.exists())

        val docText = docFile.readText(Charsets.UTF_8)
        val allDefaults = RemoteConfigDefaults.allDefaults()

        assertEquals("Expected exactly 20 Remote Config keys registered in in-app defaults", 20, allDefaults.size)

        val missingFromDoc = mutableListOf<String>()
        for (key in allDefaults.keys) {
            // Check that the exact key is in the doc
            if (!docText.contains("`$key`")) {
                missingFromDoc += key
            }
        }

        assertTrue(
            "Remote Config key(s) registered in code but missing from docs/REMOTE_CONFIG_FLAGS_PARENT.md: $missingFromDoc",
            missingFromDoc.isEmpty(),
        )
    }

    @Test
    fun `ads defaults clamp intervals to safe parent policy bounds`() {
        val ads = ParentAdsConfig()
        assertTrue(ads.adsEnabled)
        assertEquals(10L, ads.interstitialIntervalMin)
        assertEquals(60L, ads.bannerRefreshSec)
        assertEquals(30L, ads.startupIntervalMin)

        val legacyAds = AdsConfig()
        assertTrue(legacyAds.adsEnabled)
        assertTrue(legacyAds.bannerEnabled)
        assertTrue(legacyAds.interstitialEnabled)
        assertEquals(60L, legacyAds.bannerRefreshSeconds)
        assertEquals(300L, legacyAds.interstitialMinGapSeconds)
    }

    @Test
    fun `use_firestore_data_source resolver obeys authoritative remote kill-switch`() {
        // When remote pushes false, it must kill Firestore even if buildConfigDefault is true (release)
        val killed = resolveUseFirestoreFromRemoteConfig(
            buildConfigDefault = true,
            hasFirebaseApp = true,
            fetchSucceeded = true,
            activatedValue = false,
            isActivatedValueFromRemote = true,
        )
        assertFalse("Remote 'false' must act as kill switch in release", killed)

        // When remote pushes true, it enables Firestore
        val enabled = resolveUseFirestoreFromRemoteConfig(
            buildConfigDefault = false,
            hasFirebaseApp = true,
            fetchSucceeded = true,
            activatedValue = true,
            isActivatedValueFromRemote = true,
        )
        assertTrue("Remote 'true' must activate Firestore in debug", enabled)

        // When FirebaseApp is absent, keeps buildConfigDefault
        val noApp = resolveUseFirestoreFromRemoteConfig(
            buildConfigDefault = true,
            hasFirebaseApp = false,
            fetchSucceeded = false,
            activatedValue = null,
            isActivatedValueFromRemote = false,
        )
        assertTrue("Missing FirebaseApp must retain buildConfigDefault", noApp)
    }
}
