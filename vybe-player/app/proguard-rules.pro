# Media3: several classes are instantiated reflectively by the session/extractor layer.
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Room generated implementations
-keep class com.vybe.player.data.db.** { *; }

# Hilt / Dagger generated components
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }
-keep class com.vybe.player.di.** { *; }

# Coil video decoder uses MediaMetadataRetriever reflectively on some API levels
-dontwarn coil3.**
-dontwarn okhttp3.**
-dontwarn okio.**
