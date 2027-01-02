plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.secrets)
}

if (file("google-services.json").exists()) {
  apply(plugin = "com.google.gms.google-services")
  apply(plugin = "com.google.firebase.crashlytics")
}

android {
  namespace = "com.example.parent"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  val useFirestoreInDebug =
    (project.findProperty("useFirestore")?.toString()?.toBooleanStrictOrNull() == true)

  val propVersionCode = project.findProperty("versionCode")?.toString()?.toIntOrNull()
  val propVersionName = project.findProperty("versionName")?.toString()?.takeIf { it.isNotBlank() }

  val releaseAdMobAppId = (
    project.findProperty("ADMOB_APP_ID_PARENT")?.toString()
      ?: System.getenv("ADMOB_APP_ID_PARENT")
      ?: project.findProperty("ADMOB_APP_ID")?.toString()
      ?: System.getenv("ADMOB_APP_ID")
    )?.takeIf { it.isNotBlank() } ?: ""
  val releaseAdMobBannerId = (
    project.findProperty("ADMOB_BANNER_PARENT")?.toString()
      ?: System.getenv("ADMOB_BANNER_PARENT")
      ?: project.findProperty("ADMOB_BANNER_ID")?.toString()
      ?: System.getenv("ADMOB_BANNER_ID")
      ?: project.findProperty("ADMOB_BANNER_AD_UNIT_ID")?.toString()
      ?: System.getenv("ADMOB_BANNER_AD_UNIT_ID")
    )?.takeIf { it.isNotBlank() } ?: ""
  val releaseAdMobInterstitialId = (
    project.findProperty("ADMOB_INTERSTITIAL_PARENT")?.toString()
      ?: System.getenv("ADMOB_INTERSTITIAL_PARENT")
      ?: project.findProperty("ADMOB_INTERSTITIAL_ID")?.toString()
      ?: System.getenv("ADMOB_INTERSTITIAL_ID")
      ?: project.findProperty("ADMOB_INTERSTITIAL_AD_UNIT_ID")?.toString()
      ?: System.getenv("ADMOB_INTERSTITIAL_AD_UNIT_ID")
    )?.takeIf { it.isNotBlank() } ?: ""
  val releaseAdMobAppOpenId = (
    project.findProperty("ADMOB_APPOPEN_PARENT")?.toString()
      ?: System.getenv("ADMOB_APPOPEN_PARENT")
      ?: project.findProperty("ADMOB_APPOPEN_ID")?.toString()
      ?: System.getenv("ADMOB_APPOPEN_ID")
    )?.takeIf { it.isNotBlank() } ?: ""

  val googleTestAdMobAppId = "ca-app-pub-3940256099942544~3347511713"

  fun sanitizeConfigString(raw: String?): String =
    (raw ?: "").trim().replace("\\", "\\\\").replace("\"", "\\\"")

  val privacyPolicyUrl = sanitizeConfigString(
    project.findProperty("PRIVACY_POLICY_URL")?.toString() ?: System.getenv("PRIVACY_POLICY_URL"),
  )
  val termsUrl = sanitizeConfigString(
    project.findProperty("TERMS_URL")?.toString() ?: System.getenv("TERMS_URL"),
  )
  val supportEmail = sanitizeConfigString(
    project.findProperty("SUPPORT_EMAIL")?.toString() ?: System.getenv("SUPPORT_EMAIL"),
  )

  val tinyAsrNative = project.findProperty("tinyAsrNative")?.toString() == "true"
  if (tinyAsrNative) {
    externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt") } }
  }

  defaultConfig {
    if (tinyAsrNative) ndk { abiFilters += "arm64-v8a" }
    buildConfigField("boolean", "OFFLINE_ASSISTANT", (project.findProperty("offlineAssistant")?.toString() != "false").toString())
    applicationId = "com.vivek.schoolparent"
    minSdk = 24
    targetSdk = 36
    versionCode = propVersionCode ?: 1
    versionName = propVersionName ?: "1.0"

    buildConfigField(
      "String",
      "GOOGLE_WEB_CLIENT_ID",
      "\"${System.getenv("GOOGLE_WEB_CLIENT_ID") ?: ""}\"",
    )
    buildConfigField("boolean", "APP_CHECK_ENABLED_DEFAULT", "false")
    buildConfigField("String", "PRIVACY_POLICY_URL", "\"$privacyPolicyUrl\"")
    buildConfigField("String", "TERMS_URL", "\"$termsUrl\"")
    buildConfigField("String", "SUPPORT_EMAIL", "\"$supportEmail\"")
    buildConfigField(
      "String",
      "ADMOB_APP_ID_PARENT",
      "\"${sanitizeConfigString(releaseAdMobAppId)}\"",
    )
    buildConfigField(
      "String",
      "ADMOB_BANNER_PARENT",
      "\"${sanitizeConfigString(releaseAdMobBannerId)}\"",
    )
    buildConfigField(
      "String",
      "ADMOB_INTERSTITIAL_PARENT",
      "\"${sanitizeConfigString(releaseAdMobInterstitialId)}\"",
    )
    buildConfigField(
      "String",
      "ADMOB_APPOPEN_PARENT",
      "\"${sanitizeConfigString(releaseAdMobAppOpenId)}\"",
    )
    buildConfigField(
      "String",
      "RELEASE_ADMOB_BANNER_OVERRIDE",
      "\"${sanitizeConfigString(releaseAdMobBannerId)}\"",
    )
    buildConfigField(
      "String",
      "RELEASE_ADMOB_INTERSTITIAL_OVERRIDE",
      "\"${sanitizeConfigString(releaseAdMobInterstitialId)}\"",
    )
    manifestPlaceholders["ADMOB_APP_ID"] =
      releaseAdMobAppId.takeIf { it.isNotBlank() } ?: googleTestAdMobAppId
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = (
        project.findProperty("KEYSTORE_PATH")?.toString()
          ?: System.getenv("KEYSTORE_PATH")
        )?.takeIf { it.isNotBlank() }
      if (keystorePath != null) {
        storeFile = file(keystorePath)
      }
      storePassword = project.findProperty("STORE_PASSWORD")?.toString()
        ?: System.getenv("STORE_PASSWORD")
      keyAlias = (
        project.findProperty("KEY_ALIAS")?.toString()
          ?: System.getenv("KEY_ALIAS")
        )?.takeIf { it.isNotBlank() } ?: "upload"
      keyPassword = project.findProperty("KEY_PASSWORD")?.toString()
        ?: System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isDebuggable = false
      isCrunchPngs = false
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      buildConfigField("boolean", "USE_FIRESTORE_DATA_SOURCE", "true")
      buildConfigField("boolean", "CRASHLYTICS_ENABLED_BY_DEFAULT", "true")
      buildConfigField("boolean", "ALLOW_TEST_AD_IDS", "false")
      // Fallback to official Google test App ID placeholder if secret is empty so build succeeds;
      // runtime AdsConfig disables ads whenever ADMOB_*_PARENT is empty or test-prefixed in release.
      manifestPlaceholders["ADMOB_APP_ID"] =
        releaseAdMobAppId.takeIf { it.isNotBlank() } ?: googleTestAdMobAppId
      manifestPlaceholders["FIREBASE_CRASHLYTICS_COLLECTION_ENABLED"] = "true"
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      isMinifyEnabled = false
      buildConfigField("boolean", "USE_FIRESTORE_DATA_SOURCE", useFirestoreInDebug.toString())
      buildConfigField("boolean", "CRASHLYTICS_ENABLED_BY_DEFAULT", "false")
      buildConfigField("boolean", "ALLOW_TEST_AD_IDS", "true")
      manifestPlaceholders["ADMOB_APP_ID"] = googleTestAdMobAppId
      manifestPlaceholders["FIREBASE_CRASHLYTICS_COLLECTION_ENABLED"] = "false"
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }

  val isReleaseTaskRequested = gradle.startParameter.taskNames.any {
    it.contains("Release", ignoreCase = true)
  }
  if (isReleaseTaskRequested) {
    val testPrefix = "ca-app-pub-3940256099942544"
    val missingIds = buildList {
      if (releaseAdMobAppId.isBlank() || releaseAdMobAppId.startsWith(testPrefix)) add("ADMOB_APP_ID_PARENT")
      if (releaseAdMobBannerId.isBlank() || releaseAdMobBannerId.startsWith(testPrefix)) add("ADMOB_BANNER_PARENT")
      if (releaseAdMobInterstitialId.isBlank() || releaseAdMobInterstitialId.startsWith(testPrefix)) add("ADMOB_INTERSTITIAL_PARENT")
      if (releaseAdMobAppOpenId.isBlank() || releaseAdMobAppOpenId.startsWith(testPrefix)) add("ADMOB_APPOPEN_PARENT")
    }
    if (missingIds.isNotEmpty()) {
      logger.warn(
        "AdMob secrets missing or using test IDs for ${missingIds.joinToString(", ")}. " +
          "Release build will succeed, and affected ad formats will remain disabled at runtime.",
      )
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions {
    unitTests {
      isIncludeAndroidResources = true
      all {
        it.maxHeapSize = "2048m"
        val preCachedRobolectricDir =
          file("/home/appuser/.m2/repository/org/robolectric/android-all-instrumented/16-robolectric-13921718-i7")
        if (preCachedRobolectricDir.exists()) {
          it.systemProperty("robolectric.offline", "true")
          it.systemProperty("robolectric.dependency.dir", preCachedRobolectricDir.absolutePath)
        }
      }
    }
  }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  // implementation(libs.androidx.room.ktx)
  // implementation(libs.androidx.room.runtime)
  // implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  implementation(libs.firebase.firestore)
  implementation(libs.firebase.auth)
  implementation(libs.firebase.config)
  implementation(libs.firebase.crashlytics)
  implementation(libs.androidx.biometric)
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services)
  implementation(libs.googleid)
  implementation(libs.play.services.ads)
  implementation(libs.user.messaging.platform)
  implementation(libs.firebase.appcheck)
  releaseImplementation(libs.firebase.appcheck.playintegrity)
  debugImplementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  // implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  // "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}
