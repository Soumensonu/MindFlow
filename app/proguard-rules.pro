# MindFlow R8 / ProGuard keep rules

# Keep source file and line numbers for readable crash stack traces (filenames masked)
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room Database, Entities, DAOs & generated *_Impl classes
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep @androidx.room.Database class * { *; }
-keep class **_Impl { *; }
-keepclassmembers class com.example.data.local.** { *; }
-dontwarn androidx.room.paging.**

# MindFlow Backup/Restore, Export & AI JSON DTO models (safe across R8 field shrinking)
-keep class com.example.domain.backup.** { *; }
-keep class com.example.domain.ai.** { *; }
-keep class com.example.domain.export.** { *; }
-keep class com.example.data.preferences.ThemeMode { *; }
-keep class com.example.data.preferences.AppLanguage { *; }
-keep class com.example.domain.layout.MapLayoutType { *; }
-keep class com.example.data.local.NodeShape { *; }
-keep class com.example.data.local.LinkLineStyle { *; }

# Keep org.json classes referenced directly by offline JSON import/export & backup
-keep class org.json.** { *; }

# AndroidX FileProvider & SplashScreen
-keep class androidx.core.content.FileProvider { *; }
-keep class androidx.core.splashscreen.** { *; }

# Platform BiometricPrompt callbacks & AppLock manager
-keep class android.hardware.biometrics.** { *; }
-keepclassmembers class * extends android.hardware.biometrics.BiometricPrompt$AuthenticationCallback {
    public *;
}

# Preserve Kotlin metadata and enums safely for Compose Navigation & DataStore
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
