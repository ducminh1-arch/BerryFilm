package com.berryfilm.core

/**
 * Filter and shader parameters matching webgl-engine.js and Section A3/A4.
 * Pure Kotlin — no android.* imports.
 */
data class ShaderParams(
    var lutIntensity: Float = 1.0f,
    var bloomIntensity: Float = 0.18f,
    var grainIntensity: Float = 0.07f,
    var vignetteIntensity: Float = 0.15f,
    var lightLeakIntensity: Float = 0.0f,
    var lightLeakType: Int = 0, // 0: None, 1: Top Right, 2: Left Streak, 3: Bottom Warm
    var exposure: Float = 0.06f,
    var contrast: Float = 1.04f,
    var warmth: Float = 0.04f,
    var tint: Float = 0.01f,
    var flipX: Boolean = false
) {
    /**
     * Overwrites grain, bloom, vignette, exposure, warmth with preset values.
     * Does not touch contrast, tint, or light-leak settings (A3/A4).
     */
    fun applyPreset(preset: Preset) {
        grainIntensity = preset.grain
        bloomIntensity = preset.bloom
        vignetteIntensity = preset.vignette
        exposure = preset.exposure
        warmth = preset.warmth
    }

    fun copy(): ShaderParams = ShaderParams(
        lutIntensity = lutIntensity,
        bloomIntensity = bloomIntensity,
        grainIntensity = grainIntensity,
        vignetteIntensity = vignetteIntensity,
        lightLeakIntensity = lightLeakIntensity,
        lightLeakType = lightLeakType,
        exposure = exposure,
        contrast = contrast,
        warmth = warmth,
        tint = tint,
        flipX = flipX
    )
}
