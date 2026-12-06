package com.berryfilm.audio

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Haptic feedback patterns matching Section A6 and reference-web/public/js/audio-fx.js.
 */
class HapticsHelper(context: Context) {

    companion object {
        val PATTERN_SHUTTER = longArrayOf(40, 25, 30)
        val PATTERN_BEEP = longArrayOf(25)
        val PATTERN_FINAL_BEEP = longArrayOf(60)
        val PATTERN_PRESET = longArrayOf(20)
        val PATTERN_FLIP = longArrayOf(25)
        val PATTERN_DATE_TOGGLE = longArrayOf(15)
        val PATTERN_RATIO = longArrayOf(20)
        val PATTERN_VIDEO_MODE = longArrayOf(20)
        val PATTERN_REC_START = longArrayOf(30)
    }

    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (_: Exception) {
        null
    }

    fun trigger(durationsMs: LongArray) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator() || durationsMs.isEmpty()) return

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (durationsMs.size == 1) {
                    vib.vibrate(
                        VibrationEffect.createOneShot(
                            durationsMs[0].coerceAtLeast(1L),
                            VibrationEffect.DEFAULT_AMPLITUDE
                        )
                    )
                } else {
                    // Convert [on, off, on, ...] into VibrationEffect.createWaveform([0, on, off, on, ...], -1)
                    val timings = LongArray(durationsMs.size + 1)
                    timings[0] = 0L
                    for (i in durationsMs.indices) {
                        timings[i + 1] = durationsMs[i]
                    }
                    vib.vibrate(VibrationEffect.createWaveform(timings, -1))
                }
            } else {
                @Suppress("DEPRECATION")
                if (durationsMs.size == 1) {
                    vib.vibrate(durationsMs[0])
                } else {
                    val timings = LongArray(durationsMs.size + 1)
                    timings[0] = 0L
                    for (i in durationsMs.indices) {
                        timings[i + 1] = durationsMs[i]
                    }
                    vib.vibrate(timings, -1)
                }
            }
        } catch (_: Exception) {
            // Ignore vibration errors on unsupported or restricted devices
        }
    }

    fun shutter() = trigger(PATTERN_SHUTTER)
    fun beep(isFinal: Boolean = false) = trigger(if (isFinal) PATTERN_FINAL_BEEP else PATTERN_BEEP)
    fun presetChange() = trigger(PATTERN_PRESET)
    fun flipCamera() = trigger(PATTERN_FLIP)
    fun dateToggle() = trigger(PATTERN_DATE_TOGGLE)
    fun ratioCycle() = trigger(PATTERN_RATIO)
    fun videoModeToggle() = trigger(PATTERN_VIDEO_MODE)
    fun recordingStart() = trigger(PATTERN_REC_START)
}
