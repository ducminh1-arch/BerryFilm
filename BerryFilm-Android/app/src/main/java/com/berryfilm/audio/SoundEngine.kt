package com.berryfilm.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.util.Log
import com.berryfilm.core.AudioSynth

/**
 * Low-latency synthesized camera audio player backed by AudioSynth PCM buffers
 * and AudioTrack(MODE_STATIC) at 44.1 kHz.
 * Respects device ringer/silent mode normally (Section A8).
 */
class SoundEngine(context: Context) {

    companion object {
        private const val TAG = "SoundEngine"
    }

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val shutterTrack: AudioTrack?
    private val filmWindTrack: AudioTrack?
    private val beepNormalTrack: AudioTrack?
    private val beepFinalTrack: AudioTrack?

    @Volatile
    var isMuted: Boolean = false

    init {
        shutterTrack = buildStaticTrack(AudioSynth.toShortArray(AudioSynth.generateShutter()))
        filmWindTrack = buildStaticTrack(AudioSynth.toShortArray(AudioSynth.generateFilmWind()))
        beepNormalTrack = buildStaticTrack(AudioSynth.toShortArray(AudioSynth.generateBeep(isFinal = false)))
        beepFinalTrack = buildStaticTrack(AudioSynth.toShortArray(AudioSynth.generateBeep(isFinal = true)))
    }

    private fun buildStaticTrack(samples: ShortArray): AudioTrack? {
        if (samples.isEmpty()) return null
        return try {
            val bufferBytes = samples.size * 2
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val format = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(AudioSynth.SAMPLE_RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()

            AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(format)
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
                .apply {
                    write(samples, 0, samples.size)
                }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to initialize static AudioTrack", e)
            null
        }
    }

    private fun shouldPlayAudio(): Boolean {
        if (isMuted) return false
        val ringerMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        return ringerMode == AudioManager.RINGER_MODE_NORMAL
    }

    private fun playStaticTrack(track: AudioTrack?) {
        if (track == null || !shouldPlayAudio()) return
        synchronized(track) {
            try {
                if (track.state != AudioTrack.STATE_INITIALIZED) return
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                }
                track.stop()
                track.reloadStaticData()
                track.play()
            } catch (e: Exception) {
                Log.w(TAG, "AudioTrack playback error", e)
            }
        }
    }

    fun playShutter() = playStaticTrack(shutterTrack)

    fun playFilmWind() = playStaticTrack(filmWindTrack)

    fun playBeep(isFinal: Boolean = false) {
        playStaticTrack(if (isFinal) beepFinalTrack else beepNormalTrack)
    }

    fun release() {
        listOf(shutterTrack, filmWindTrack, beepNormalTrack, beepFinalTrack).forEach { track ->
            try {
                track?.stop()
                track?.release()
            } catch (_: Exception) {
                // Ignore release errors
            }
        }
    }
}
