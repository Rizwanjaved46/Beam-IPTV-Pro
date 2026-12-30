# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# --- Beam IPTV release (R8) rules, Batch 5-lite ---
# Most libraries below ship consumer rules; these are conservative
# extra keeps for reflection-based lookups. App code is still shrunk
# and obfuscated. Test the release APK before publishing.

# Keep line numbers so release stack traces stay readable.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room: generated database/DAO implementations are looked up by name.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class **_Impl { *; }
-dontwarn androidx.room.**

# Media3/ExoPlayer: extractors and renderers are loaded reflectively.
-keep class androidx.media3.extractor.** { *; }
-keep class androidx.media3.exoplayer.** { *; }
-keep class androidx.media3.datasource.** { *; }
-keep class androidx.media3.ui.** { *; }
-dontwarn androidx.media3.**

# OkHttp / Okio optional platform classes.
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Coil: image loader components discovered via ServiceLoader.
-keep class coil.** { *; }
-dontwarn coil.**

# Kotlin coroutines / DataStore optional references.
-dontwarn kotlinx.coroutines.**
-dontwarn androidx.datastore.**
