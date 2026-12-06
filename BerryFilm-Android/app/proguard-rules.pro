# BerryFilm Release ProGuard / R8 Rules

# Keep core DSP, presets, LUTs, and audio synthesis classes
-keep class com.berryfilm.core.** { *; }

# Keep OpenGL ES renderer, shader programs, and offscreen capture pipeline
-keep class com.berryfilm.gl.** { *; }

# Keep CameraX manager & camera fallback state
-keep class com.berryfilm.camera.** { *; }

# Keep MediaCodec / MediaMuxer video recorder pipeline
-keep class com.berryfilm.video.** { *; }

# CameraX & Lifecycle reflection / service discovery
-keep class androidx.camera.** { *; }
-dontwarn androidx.camera.**

# Kotlin coroutines & metadata
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**
