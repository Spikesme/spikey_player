# Project-specific ProGuard rules for Spikey Player

# Preserve line numbers and source file names for easier debugging of stack traces
-keepattributes SourceFile,LineNumberTable

# Preserve models used by Gson/Retrofit for JSON serialization/deserialization
-keep class com.skriptforge.spikeyplayer.model.** { *; }
-keep class com.skriptforge.spikeyplayer.data.radio.** { *; }

# Gson specific rules
-keepattributes Signature
-keepattributes *Annotation*
-dontwarn sun.misc.**
-keep class com.google.gson.** { *; }

# Retrofit specific rules
-dontwarn retrofit2.**
-keep class retrofit2.** { *; }
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations

# OkHttp specific rules
-dontwarn okhttp3.**
-keep class okhttp3.** { *; }
-dontwarn okio.**

# Media3 / ExoPlayer rules
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Keep Compose related classes that might be stripped
-keep class androidx.compose.** { *; }
