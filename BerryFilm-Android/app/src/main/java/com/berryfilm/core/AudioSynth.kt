package com.berryfilm.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Kotlin procedural audio synthesizer.
 * Generates low-latency PCM buffers (44.1 kHz) for retro camera sounds.
 * Ported from reference-web/public/js/audio-fx.js and Section A8.
 * Pure Kotlin — no android.* imports.
 */
object AudioSynth {

    const val SAMPLE_RATE = 44100

    /**
     * Evaluates exponential ramp: v(t) = v0 * (v1 / v0)^(t / T)
     */
    fun expRamp(v0: Double, v1: Double, t: Double, duration: Double): Double {
        if (duration <= 0.0) return v1
        if (t <= 0.0) return v0
        if (t >= duration) return v1
        return v0 * (v1 / v0).pow(t / duration)
    }

    /**
     * Evaluates linear ramp: v(t) = v0 + (v1 - v0) * (t / T)
     */
    fun linearRamp(v0: Double, v1: Double, t: Double, duration: Double): Double {
        if (duration <= 0.0) return v1
        if (t <= 0.0) return v0
        if (t >= duration) return v1
        return v0 + (v1 - v0) * (t / duration)
    }

    private fun triangleWave(phase: Double): Double {
        val p = (phase / (2.0 * PI)) % 1.0
        val normP = if (p < 0.0) p + 1.0 else p
        return when {
            normP < 0.25 -> 4.0 * normP
            normP < 0.75 -> 2.0 - 4.0 * normP
            else -> 4.0 * normP - 4.0
        }
    }

    private fun sawtoothWave(phase: Double): Double {
        val p = (phase / (2.0 * PI)) % 1.0
        val normP = if (p < 0.0) p + 1.0 else p
        return 2.0 * normP - 1.0
    }

    /**
     * Converts FloatArray (-1.0..1.0) to ShortArray (16-bit PCM).
     */
    fun toShortArray(samples: FloatArray): ShortArray {
        return ShortArray(samples.size) { i ->
            val clamped = samples[i].coerceIn(-1.0f, 1.0f)
            (clamped * 32767.0f).roundToInt().toShort()
        }
    }

    private fun normalizeIfNeeded(buffer: FloatArray) {
        var peak = 0.0f
        for (v in buffer) {
            val a = abs(v)
            if (a > peak) peak = a
        }
        if (peak > 1.0f) {
            val inv = 1.0f / peak
            for (i in buffer.indices) {
                buffer[i] *= inv
            }
        }
    }

    /**
     * Mechanical shutter click + metallic snap + spring release (≈ 0.13 s).
     * Ported from playShutter() in audio-fx.js.
     */
    fun generateShutter(seed: Long = 42L): FloatArray {
        val totalDuration = 0.13
        val totalSamples = (totalDuration * SAMPLE_RATE).roundToInt()
        val buffer = FloatArray(totalSamples)

        // 1. First Click: Blade Opening (Triangle osc, 1400->120 Hz exp over 0.04s, gain 0.7->0.001 exp over 0.045s, len 0.05s)
        val osc1Len = (0.05 * SAMPLE_RATE).roundToInt()
        var phase1 = 0.0
        for (i in 0 until min(osc1Len, totalSamples)) {
            val t = i.toDouble() / SAMPLE_RATE
            val freq = expRamp(1400.0, 120.0, t, 0.04)
            val gain = if (t <= 0.045) expRamp(0.7, 0.001, t, 0.045) else 0.0
            buffer[i] += (triangleWave(phase1) * gain).toFloat()
            phase1 += 2.0 * PI * freq / SAMPLE_RATE
        }

        // 2. Metallic Snap Noise (Filtered White Noise over 0.08s)
        val noiseLen = (0.08 * SAMPLE_RATE).roundToInt()
        val rawNoise = DoubleArray(noiseLen)
        val rng = Random(seed)
        val decayScale = noiseLen * 0.25
        for (i in 0 until noiseLen) {
            rawNoise[i] = (rng.nextDouble() * 2.0 - 1.0) * exp(-i / decayScale)
        }

        // Biquad Bandpass Filter: 2200 Hz, Q = 3.0 (peak gain 1)
        val w0 = 2.0 * PI * 2200.0 / SAMPLE_RATE
        val alpha = sin(w0) / (2.0 * 3.0)
        val a0 = 1.0 + alpha
        val b0 = alpha / a0
        val b1 = 0.0
        val b2 = -alpha / a0
        val a1 = (-2.0 * cos(w0)) / a0
        val a2 = (1.0 - alpha) / a0

        var x1 = 0.0
        var x2 = 0.0
        var y1 = 0.0
        var y2 = 0.0

        for (i in 0 until min(noiseLen, totalSamples)) {
            val t = i.toDouble() / SAMPLE_RATE
            val x0 = rawNoise[i]
            val y0 = b0 * x0 + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1
            x1 = x0
            y2 = y1
            y1 = y0

            val noiseGain = if (t <= 0.07) expRamp(0.9, 0.01, t, 0.07) else 0.01
            buffer[i] += (y0 * noiseGain).toFloat()
        }

        // 3. Second Click: Blade Closing & Spring Echo (Sine osc, starts at t = 0.06s, 800->80 Hz exp over 0.05s, gain 0.5->0.001 over 0.06s, len 0.07s)
        val startSample = (0.06 * SAMPLE_RATE).roundToInt()
        val osc2Len = (0.07 * SAMPLE_RATE).roundToInt()
        var phase2 = 0.0
        for (i in 0 until osc2Len) {
            val idx = startSample + i
            if (idx >= totalSamples) break
            val tau = i.toDouble() / SAMPLE_RATE
            val freq = expRamp(800.0, 80.0, tau, 0.05)
            val gain = if (tau <= 0.06) expRamp(0.5, 0.001, tau, 0.06) else 0.0
            buffer[idx] += (sin(phase2) * gain).toFloat()
            phase2 += 2.0 * PI * freq / SAMPLE_RATE
        }

        normalizeIfNeeded(buffer)
        return buffer
    }

    /**
     * Vintage film winding ratchet sound (≈ 0.35 s).
     * 5 clicks starting at 0.08s, spaced 0.06s apart.
     * Ported from playFilmWind() in audio-fx.js.
     */
    fun generateFilmWind(): FloatArray {
        val totalDuration = 0.35
        val totalSamples = (totalDuration * SAMPLE_RATE).roundToInt()
        val buffer = FloatArray(totalSamples)

        val startTime = 0.08
        val clickDuration = 0.03

        for (clickIndex in 0 until 5) {
            val clickStart = startTime + clickIndex * 0.06
            val startSample = (clickStart * SAMPLE_RATE).roundToInt()
            val clickSamples = (clickDuration * SAMPLE_RATE).roundToInt()
            val startFreq = 600.0 + clickIndex * 80.0
            var phase = 0.0

            for (i in 0 until clickSamples) {
                val idx = startSample + i
                if (idx >= totalSamples) break
                val tau = i.toDouble() / SAMPLE_RATE
                val freq = expRamp(startFreq, 200.0, tau, 0.025)
                val gain = if (tau <= 0.025) expRamp(0.25, 0.001, tau, 0.025) else 0.0
                buffer[idx] += (sawtoothWave(phase) * gain).toFloat()
                phase += 2.0 * PI * freq / SAMPLE_RATE
            }
        }

        normalizeIfNeeded(buffer)
        return buffer
    }

    /**
     * Photobooth countdown beep.
     * Normal: 880 Hz, 0.08s.
     * Final: 1760 Hz, 0.15s.
     * Ported from playBeep() in audio-fx.js.
     */
    fun generateBeep(isFinal: Boolean): FloatArray {
        val duration = if (isFinal) 0.15 else 0.08
        val freq = if (isFinal) 1760.0 else 880.0
        val totalSamples = (duration * SAMPLE_RATE).roundToInt()
        val buffer = FloatArray(totalSamples)

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val gain = expRamp(0.3, 0.001, t, duration)
            buffer[i] = (sin(2.0 * PI * freq * t) * gain).toFloat()
        }

        normalizeIfNeeded(buffer)
        return buffer
    }

    /**
     * Flash charge capacitor sound (0.65 s).
     * Sine 200->3200 Hz exp over 0.6s; gain 0.08 -> 0.18 linear at 0.45s -> 0.001 exp at 0.65s.
     * Ported from playFlashCharge() in audio-fx.js.
     */
    fun generateFlashCharge(): FloatArray {
        val duration = 0.65
        val totalSamples = (duration * SAMPLE_RATE).roundToInt()
        val buffer = FloatArray(totalSamples)

        var phase = 0.0
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val freq = expRamp(200.0, 3200.0, t, 0.6)
            val gain = if (t <= 0.45) {
                linearRamp(0.08, 0.18, t, 0.45)
            } else {
                expRamp(0.18, 0.001, t - 0.45, 0.20)
            }
            buffer[i] = (sin(phase) * gain).toFloat()
            phase += 2.0 * PI * freq / SAMPLE_RATE
        }

        normalizeIfNeeded(buffer)
        return buffer
    }
}
