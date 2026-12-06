# School Parent R8 / ProGuard Rules (Targeted, no broad keeps)
# Consumer ProGuard rules from Firebase, Credential Manager, AdMob, UMP, DataStore,
# Compose, and Coroutines AARs are automatically merged by AGP.
# Below are targeted rules for Play Console & Firebase Crashlytics deobfuscation and runtime reflection hooks.

-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Note: ChildSummaryMapper reads Firestore Map<String, Any?> manually via Kotlin constructors
# without Firestore toObject() or JSON reflection, so com.example.parent.model.* requires no reflection keep.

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

# Firebase Auth, Firestore & Remote Config entry points
-keepclassmembers class com.google.firebase.remoteconfig.FirebaseRemoteConfig { *; }
-keepclassmembers class com.google.firebase.auth.FirebaseAuth { *; }
-keepclassmembers class com.google.firebase.firestore.FirebaseFirestore { *; }

# Google Mobile Ads & User Messaging Platform (UMP) callbacks
-keepclassmembers class * extends com.google.android.gms.ads.AdListener {
    public *;
}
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
