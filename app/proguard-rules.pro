# School Parent R8 / ProGuard Rules (Targeted, no broad keeps)
# Consumer ProGuard rules from Firebase, Credential Manager, AdMob, UMP, DataStore,
# Compose, and Coroutines AARs are automatically merged by AGP.
# Below are targeted rules for Play Console & Firebase Crashlytics deobfuscation and runtime reflection hooks.

-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# Note: ChildSummaryMapper reads Firestore Map<String, Any?> manually via Kotlin constructors
# without Firestore toObject() or JSON reflection, and NoticeUnreadStore uses Android SDK
# org.json.JSONArray, so com.example.parent.model.* requires no reflection keep.

# ParentAppCheckManager resolves AppCheckProviderFactory subclasses dynamically via Class.forName().getMethod("getInstance")
-keepclassmembers class com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory {
    public static ** getInstance(...);
}
-keep class com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
-keep interface com.google.firebase.appcheck.AppCheckProviderFactory { *; }
-keep class com.google.firebase.appcheck.FirebaseAppCheck { *; }
# Debug provider is only bundled in debugImplementation; avoid R8 warnings in release shrinks
-dontwarn com.google.firebase.appcheck.debug.**

# Credential Manager + Google ID Play Services provider instantiation via reflection
-keep class androidx.credentials.playservices.CredentialProviderPlayServicesImpl {
    public <init>(android.content.Context);
}
-keepclassmembers class androidx.credentials.playservices.** {
    public <init>(...);
}
-keep class com.google.android.libraries.identity.googleid.** {
    *;
}

# Firebase Auth, Firestore, Remote Config & Crashlytics entry points
-keepclassmembers class com.google.firebase.remoteconfig.FirebaseRemoteConfig { *; }
-keepclassmembers class com.google.firebase.auth.FirebaseAuth { *; }
-keepclassmembers class com.google.firebase.firestore.FirebaseFirestore { *; }
-keepclassmembers class com.google.firebase.crashlytics.FirebaseCrashlytics { *; }

# Google Mobile Ads (Banner, Interstitial, AppOpen) & User Messaging Platform (UMP) callbacks
-keepclassmembers class * extends com.google.android.gms.ads.AdListener {
    public *;
}
-keepclassmembers class * extends com.google.android.gms.ads.FullScreenContentCallback {
    public *;
}
-keepclassmembers class * extends com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback {
    public *;
}
-keepclassmembers class * extends com.google.android.gms.ads.appopen.AppOpenAd$AppOpenAdLoadCallback {
    public *;
}
-keep class com.google.ads.mediation.admob.AdMobAdapter { *; }
-keep class com.google.android.ump.** {
    public protected *;
}

# DataStore & Kotlin Coroutines runtime dispatchers
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# Compose runtime stability
-keepclassmembers class androidx.compose.runtime.** { *; }

# Suppress harmless warnings for optional compile-time annotations inside transitive SDKs
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
