# School Parent — R8 / Minify & Reflection Review

> Audited against `app/build.gradle.kts`, `app/proguard-rules.pro`, and every `.kt` file under `app/src/main/java/`.

## Summary

- Release builds enable `isMinifyEnabled = true`, `isShrinkResources = true`, `isDebuggable = false`, and apply `getDefaultProguardFile("proguard-android-optimize.txt")` + `app/proguard-rules.pro`.
- A full scan of `app/src/main/java/` found **no** Firestore `.toObject(...)` reflection deserialization, **no** Moshi/Gson/Kotlinx Serialization runtime adapters, and **no** broad `-keep class com.example.parent.**` rules.

## Reflection, Serialization, and SDK Keep Table

| Class / Package | Why | Keep Rule in `app/proguard-rules.pro` |
|---|---|---|
| `com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory` | `ParentAppCheckManager` loads this factory dynamically via `Class.forName(...).getMethod("getInstance")` so debug provider can stay `debugImplementation`-only. Fixed gap where R8 could strip `getInstance()`. | `-keepclassmembers class com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory { public static ** getInstance(...); }` + `-keep class ...` |
| `com.google.firebase.appcheck.AppCheckProviderFactory` / `FirebaseAppCheck` | Cast target & Firebase entry point in `ParentAppCheckManager`. | `-keep interface com.google.firebase.appcheck.AppCheckProviderFactory { *; }` + `-keep class com.google.firebase.appcheck.FirebaseAppCheck { *; }` |
| `com.google.firebase.appcheck.debug.**` | Referenced as a string constant in `ParentAppCheckManager` for debug builds only (`debugImplementation`); stripped from release classpath. | `-dontwarn com.google.firebase.appcheck.debug.**` |
| `com.example.parent.model.*` (`ChildSummary`, etc.) | Mapped manually by `ChildSummaryMapper` from `Map<String, Any?>` Kotlin constructors (zero Firestore `.toObject()` or JSON reflection). | None needed (commented in `app/proguard-rules.pro`) |
| `org.json.JSONArray` (`NoticeUnreadStore`) | Android framework SDK class (`org.json`) stored directly by `NoticeUnreadStore`. | None needed (framework bootclasspath) |
| `androidx.credentials.playservices.CredentialProviderPlayServicesImpl` & `com.google.android.libraries.identity.googleid.**` | Loaded via reflection by AndroidX Credential Manager at runtime for Google Sign-In (`AuthManager`). | `-keep class androidx.credentials.playservices.CredentialProviderPlayServicesImpl { public <init>(android.content.Context); }` + `googleid.**` |
| `com.google.firebase.remoteconfig.FirebaseRemoteConfig`, `FirebaseAuth`, `FirebaseFirestore`, `FirebaseCrashlytics` | Firebase singleton initialization and Crashlytics stack deobfuscation (`SourceFile,LineNumberTable` preserved). | `-keepattributes SourceFile,LineNumberTable`, `-renamesourcefileattribute SourceFile`, and targeted `-keepclassmembers` |
| `com.google.android.gms.ads.AdListener`, `FullScreenContentCallback`, `InterstitialAdLoadCallback`, `AppOpenAd$AppOpenAdLoadCallback`, `AdMobAdapter`, `com.google.android.ump.**` | Google Mobile Ads SDK callbacks (Banner, Interstitial, App Open), `npa=1` adapter extras bundle, and UMP consent callbacks across JNI/Play Services boundary. | Targeted `-keepclassmembers` for `AdListener`, `FullScreenContentCallback`, `InterstitialAdLoadCallback`, `AppOpenAd$AppOpenAdLoadCallback`, `-keep class AdMobAdapter`, and `com.google.android.ump.**` |
| `kotlinx.coroutines.**`, `androidx.datastore.preferences.protobuf.GeneratedMessageLite`, `androidx.compose.runtime.**` | Coroutine dispatcher service loader & DataStore protobuf field reflection. | Targeted `-keepnames` / `<fields>` / runtime keeps + AndroidX AAR consumer rules |
| `androidx.biometric.BiometricPrompt` (`AppLockScreen` / `AndroidBiometricAuthenticator`) | AndroidX AAR bundles its own consumer rules for `BiometricPrompt` callbacks and fragment lifecycle. | Merged automatically from `androidx.biometric:1.1.0` AAR consumer rules |

## APK / AAB Size Note

- **SDK Footprint:** Both `com.google.android.gms:play-services-ads` (`23.6.0`) and `com.google.android.ump:user-messaging-platform` (`3.0.0`) were already present from earlier builds; adding `AppOpenAd`, `AdsPolicy`, `AdManager`, `BannerAd`, and `ConsentManager` introduces **zero new Gradle dependencies**, adding only ~20–30 KB of Kotlin bytecode before R8 shrinking.
- With `isMinifyEnabled = true` and `isShrinkResources = true` in `release`, unused AdMob formats (Native/Rewarded) and debug-only UI/helpers are stripped out, keeping the Play Store AAB compact (~9–12 MB typical compressed download size range).

## Notes

- R8 `mapping.txt` is automatically generated in `app/build/outputs/mapping/release/mapping.txt`, uploaded by `.github/workflows/release-aab.yml`, and automatically ingested by Firebase Crashlytics plugin (`3.0.3`) when `app/google-services.json` is present.
- All release native `.so` alignment checks: this app compiles pure Kotlin + Jetpack Compose + AndroidX + Play Services AARs with **zero custom C/C++ NDK `.so` libraries**, and AGP `9.1.1` / `targetSdk = 36` packages uncompressed/aligned store bundles compatible with Google Play 16 KB page-size requirements.
