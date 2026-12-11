# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# Keep line numbers for crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep NotificationHelper to prevent stripping of channel constants
-keep class com.eventos.banana.util.NotificationHelper { *; }

# Firestore model classes (CRITICAL: prevents R8 from renaming fields used by CustomClassMapper)
-keep class com.eventos.banana.domain.model.** { *; }
-keepclassmembers class com.eventos.banana.domain.model.** { *; }

# ⚠️ DTOs in data.remote.model MUST also be kept — Firestore uses toObject() on these
-keep class com.eventos.banana.data.remote.model.** { *; }
-keepclassmembers class com.eventos.banana.data.remote.model.** { *; }

# Keep all Kotlin synthetic getter methods for boolean properties (isXxx)
# These are used by Firestore CustomClassMapper to detect properties
-keepclassmembers class com.eventos.banana.** {
    boolean is*();
    void set*(boolean);
    ** get*();
    void set**(**);
}

# BuildConfig (Secrets)
-keep class com.eventos.banana.BuildConfig { *; }

# Keep Kotlin serialization (if used)
-keepattributes *Annotation*
-keep class kotlin.Metadata { *; }

# 🔒 Strip debug logs in production (security + performance)
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}