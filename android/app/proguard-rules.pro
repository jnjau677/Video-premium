# Media3 / ExoPlayer keeps constructors reachable via reflection in a few places.
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Keep the JSON DTOs readable by kotlinx.serialization / org.json reflection-free code
# and avoid R8 stripping our model names during debugging.
-keepnames class com.premium.videoplayer.data.model.** { *; }

# OkHttp / Coil
-dontwarn okhttp3.**
-dontwarn okio.**
