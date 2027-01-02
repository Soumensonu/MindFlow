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
-keep class com.example.domain.templates.** { *; }
-keep class com.example.data.preferences.ThemeMode { *; }
-keep class com.example.data.preferences.AppLanguage { *; }
-keep class com.example.domain.layout.MapLayoutType { *; }
-keep class com.example.data.local.NodeShape { *; }
-keep class com.example.data.local.ConnectorStyle { *; }
-keep class com.example.data.local.LinkLineStyle { *; }
-keep class com.example.data.local.LinkArrowMode { *; }
-keep class com.example.data.local.FolderIcon { *; }
-keep class com.example.data.local.NodePriority { *; }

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

# AppWidget, Quick Settings Tile & Reminder BroadcastReceiver entrypoints
-keep public class com.example.widget.MindFlowWidgetProvider { *; }
-keep public class com.example.tile.QuickMindFlowTileService { *; }
-keep public class com.example.data.notifications.NodeReminderReceiver { *; }

# Keep Network DTOs, Security configs & Content codecs across R8 optimization
-keepclassmembers class com.example.data.network.** { *; }
-keepclassmembers class com.example.data.security.** { *; }
-keep class com.example.data.security.AiChatHistoryStorage { *; }
-keepclassmembers class com.example.data.media.PreparedMultimodalMedia { *; }
-keepclassmembers class com.example.domain.content.** { *; }
-keepclassmembers class com.example.domain.undo.** { *; }

# XML Pull Parser (OPML 2.0 & FreeMind .mm import/export)
-keep class org.xmlpull.** { *; }
-dontwarn org.xmlpull.**

# AndroidX Credential Manager, Google Identity Services & Play Services Auth (Drive sync)
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class com.google.android.gms.auth.api.identity.** { *; }
-keep class com.google.android.gms.common.api.** { *; }
-keep class com.google.android.gms.tasks.** { *; }
-dontwarn androidx.credentials.**
-dontwarn com.google.android.libraries.identity.googleid.**
-dontwarn com.google.android.gms.auth.**
-dontwarn com.google.android.gms.common.**
-dontwarn com.google.android.gms.tasks.**

# Suppress benign warnings from optional transitive references in release shrinking
-dontwarn java.lang.invoke.StringConcatFactory
-dontwarn javax.annotation.**
-dontwarn org.slf4j.**

