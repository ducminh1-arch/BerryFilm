package com.berryfilm.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 3D Color LUT Engine & Korean Film Preset Generator.
 * Generates 512x512 RGBA byte buffer (64x64x64 3D LUT laid out as 8x8 tiles of 64x64).
 * Exact port of reference-web/public/js/lut-generator.js.
 * Pure Kotlin — no android.* imports.
 */
class LutGenerator {

    companion object {
        const val LUT_SIZE = 64
        const val TEX_SIZE = 512
        const val BUFFER_SIZE = TEX_SIZE * TEX_SIZE * 4 // 1,048,576 bytes

        fun smoothCurve(v: Double, strength: Double = 1.0): Double {
            val curved = v * v * (3.0 - 2.0 * v)
            return v * (1.0 - strength) + curved * strength
        }

        fun clamp01(v: Double): Double = if (v < 0.0) 0.0 else if (v > 1.0) 1.0 else v

        fun toByte(v: Double): Int = clamp01(v).times(255.0).roundToInt()
    }

    data class ColorRgb(val r: Double, val g: Double, val b: Double)

    private val cache = mutableMapOf<String, ByteArray>()

    /**
     * Mathematical color grading transformation per preset.
     * Exact port of _applyPresetMath in lut-generator.js.
     */
    fun applyPresetMath(r: Double, g: Double, b: Double, presetId: String): ColorRgb {
        var cr = r
        var cg = g
        var cb = b

        val luma = 0.299 * cr + 0.587 * cg + 0.114 * cb

        when (presetId) {
            "berry_pink" -> {
                // 1. Lifted blacks with mauve/pastel pink in shadows
                val shadowLift = 0.07
                cr = cr * (1.0 - shadowLift) + shadowLift * 1.15
                cg = cg * (1.0 - shadowLift) + shadowLift * 0.95
                cb = cb * (1.0 - shadowLift) + shadowLift * 1.10

                // 2. Korean Creamy Skin tone (lift midtones, push peach pink, reduce yellow)
                val midMask = sin(luma * PI)
                cr += midMask * 0.085
                cg += midMask * 0.025
                cb += midMask * 0.055

                // 3. Highlight roll-off (creamy highlights)
                if (luma > 0.6) {
                    val highMask = (luma - 0.6) / 0.4
                    cr += highMask * 0.04
                    cg += highMask * 0.02
                    cb -= highMask * 0.02
                }

                // 4. Soft S-Curve
                cr = smoothCurve(cr, 0.95)
                cg = smoothCurve(cg, 0.95)
                cb = smoothCurve(cb, 0.95)
            }

            "y2k_digicam" -> {
                // Lift shadows slightly
                cr = cr * 0.94 + 0.03
                cg = cg * 0.95 + 0.045
                cb = cb * 0.96 + 0.06

                // Punchy contrast
                cr = cr.pow(1.12) * 1.08
                cg = cg.pow(1.08) * 1.05
                cb = cb.pow(1.04) * 1.04

                // Flash highlight brightness
                if (luma > 0.7) {
                    val h = (luma - 0.7) / 0.3
                    cr += h * 0.06
                    cg += h * 0.06
                    cb += h * 0.07
                }
            }

            "seoul_pastel" -> {
                val lift = 0.09
                cr = cr * (1.0 - lift) + lift * 1.05
                cg = cg * (1.0 - lift) + lift * 1.02
                cb = cb * (1.0 - lift) + lift * 1.12

                // Desaturate slightly and tint
                val avg = (cr + cg + cb) / 3.0
                cr = avg * 0.25 + cr * 0.75 + 0.02
                cg = avg * 0.20 + cg * 0.80 + 0.01
                cb = avg * 0.15 + cb * 0.85 + 0.04
            }

            "kodak_gold" -> {
                // Warm shadows
                cr = cr.pow(0.92) * 1.08 + 0.03
                cg = cg.pow(0.96) * 1.02 + 0.02
                cb = cb.pow(1.15) * 0.92

                // Golden highlight
                if (luma > 0.5) {
                    val h = (luma - 0.5) / 0.5
                    cr += h * 0.08
                    cg += h * 0.05
                    cb -= h * 0.04
                }
            }

            "life4cuts_bw" -> {
                var bw = 0.32 * cr + 0.55 * cg + 0.13 * cb
                bw = bw * 0.92 + 0.05
                bw = bw.pow(0.95)
                if (bw > 0.4) {
                    bw += sin((bw - 0.4) * PI) * 0.08
                }
                cr = bw
                cg = bw
                cb = bw
            }

            "summer_breeze" -> {
                cr = cr.pow(1.04) * 1.02
                cg = cg.pow(0.95) * 1.05 + 0.02
                cb = cb.pow(0.90) * 1.10 + 0.04

                // Boost cyan and magenta
                if (cg > cr && cb > cr) {
                    cb += 0.08
                    cg += 0.04
                }
                if (cr > cg && cb > cg) {
                    cr += 0.06
                }
            }

            "neutral" -> {
                // Identity
            }
        }

        return ColorRgb(cr, cg, cb)
    }

    /**
     * Computes the output RGB byte values (0..255) for input color floats (0..1).
     */
    fun lutByte(r: Float, g: Float, b: Float, presetId: String): Triple<Int, Int, Int> {
        val transformed = applyPresetMath(r.toDouble(), g.toDouble(), b.toDouble(), presetId)
        return Triple(
            toByte(transformed.r),
            toByte(transformed.g),
            toByte(transformed.b)
        )
    }

    /**
     * Generates a 512x512 RGBA byte buffer (1,048,576 bytes) for the given preset.
     */
    fun getLutData(presetId: String): ByteArray {
        cache[presetId]?.let { return it }

        val size = LUT_SIZE
        val texSize = TEX_SIZE
        val buffer = ByteArray(BUFFER_SIZE)

        for (y in 0 until texSize) {
            for (x in 0 until texSize) {
                val blockX = x / size
                val blockY = y / size
                val blockIndex = blockY * 8 + blockX // 0..63

                val r = (x % size).toDouble() / (size - 1).toDouble()
                val g = (y % size).toDouble() / (size - 1).toDouble()
                val b = blockIndex.toDouble() / (size - 1).toDouble()

                val transformed = applyPresetMath(r, g, b, presetId)

                val pixelIndex = (y * texSize + x) * 4
                buffer[pixelIndex] = toByte(transformed.r).toByte()
                buffer[pixelIndex + 1] = toByte(transformed.g).toByte()
                buffer[pixelIndex + 2] = toByte(transformed.b).toByte()
                buffer[pixelIndex + 3] = 255.toByte()
            }
        }

        cache[presetId] = buffer
        return buffer
    }
}
