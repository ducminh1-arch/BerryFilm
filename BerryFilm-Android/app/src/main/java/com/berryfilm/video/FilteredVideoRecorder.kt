package com.berryfilm.video

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.util.Log
import android.view.Surface
import java.io.File

/**
 * Hardware-accelerated MP4 recorder using MediaCodec (COLOR_FormatSurface, H.264 @ 5 Mbps, 30 fps)
 * + optional AudioRecord (AAC 44.1 kHz mono @ 128 kbps) + MediaMuxer.
 * Works reliably across modern and LEGACY Camera2 devices.
 */
class FilteredVideoRecorder(
    private val context: Context,
    val width: Int,
    val height: Int,
    private val enableAudio: Boolean
) {
    companion object {
        private const val TAG = "FilteredVideoRecorder"
        private const val VIDEO_MIME = MediaFormat.MIMETYPE_VIDEO_AVC
        private const val AUDIO_MIME = MediaFormat.MIMETYPE_AUDIO_AAC
        private const val VIDEO_BITRATE = 5_000_000
        private const val VIDEO_FPS = 30
        private const val VIDEO_IFRAME_INTERVAL = 1
        private const val AUDIO_SAMPLE_RATE = 44100
        private const val AUDIO_BITRATE = 128_000
        private const val CODEC_TIMEOUT_US = 10_000L
    }

    val outputFile = File(context.cacheDir, "BerryFilm_Video_${System.currentTimeMillis()}.mp4")
    var inputSurface: Surface? = null
        private set

    private var videoCodec: MediaCodec? = null
    private var audioCodec: MediaCodec? = null
    private var audioRecord: AudioRecord? = null
    private var mediaMuxer: MediaMuxer? = null

    private val muxerLock = Object()
    private var videoTrackIndex = -1
    private var audioTrackIndex = -1
    private var muxerStarted = false

    @Volatile
    private var audioActive = enableAudio

    @Volatile
    private var isRecording = false

    private var videoDrainThread: Thread? = null
    private var audioEncodeThread: Thread? = null
    private var lastVideoPtsUs = -1L

    fun start(): Boolean {
        return try {
            // 1. Setup Video MediaCodec (H.264 Surface input)
            val videoFormat = MediaFormat.createVideoFormat(VIDEO_MIME, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, VIDEO_BITRATE)
                setInteger(MediaFormat.KEY_FRAME_RATE, VIDEO_FPS)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, VIDEO_IFRAME_INTERVAL)
            }
            val vCodec = MediaCodec.createEncoderByType(VIDEO_MIME)
            vCodec.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = vCodec.createInputSurface()
            vCodec.start()
            videoCodec = vCodec

            // 2. Setup AudioRecord + AAC MediaCodec if permitted
            if (audioActive) {
                audioActive = setupAudioPipeline()
            }

            // 3. Setup MediaMuxer
            mediaMuxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            isRecording = true

            // 4. Start background drain/capture threads
            videoDrainThread = Thread({ drainVideoLoop() }, "BerryFilm-VideoDrain").apply { start() }
            if (audioActive) {
                audioEncodeThread = Thread({ captureAndEncodeAudioLoop() }, "BerryFilm-AudioEncode").apply { start() }
            }

            Log.i(TAG, "Started MP4 recording: ${width}x${height} @ ${VIDEO_FPS}fps, audio=$audioActive -> ${outputFile.name}")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start FilteredVideoRecorder", e)
            releaseResources()
            if (outputFile.exists()) outputFile.delete()
            false
        }
    }

    @SuppressLint("MissingPermission")
    private fun setupAudioPipeline(): Boolean {
        return try {
            val minBuf = AudioRecord.getMinBufferSize(
                AUDIO_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) return false

            val recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                AUDIO_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuf * 2, 4096)
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                return false
            }

            val audioFormat = MediaFormat.createAudioFormat(AUDIO_MIME, AUDIO_SAMPLE_RATE, 1).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, AUDIO_BITRATE)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
            }
            val aCodec = MediaCodec.createEncoderByType(AUDIO_MIME)
            aCodec.configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            aCodec.start()
            recorder.startRecording()

            audioRecord = recorder
            audioCodec = aCodec
            true
        } catch (e: Exception) {
            Log.w(TAG, "Audio capture unavailable, continuing with video-only MP4: ${e.message}")
            try { audioRecord?.release() } catch (_: Exception) {}
            try { audioCodec?.release() } catch (_: Exception) {}
            audioRecord = null
            audioCodec = null
            false
        }
    }

    private fun registerTrackAndStartMuxer(isVideo: Boolean, format: MediaFormat) {
        synchronized(muxerLock) {
            val muxer = mediaMuxer ?: return
            if (isVideo) {
                if (videoTrackIndex < 0) {
                    videoTrackIndex = muxer.addTrack(format)
                }
            } else {
                if (audioTrackIndex < 0) {
                    audioTrackIndex = muxer.addTrack(format)
                }
            }

            if (!muxerStarted && videoTrackIndex >= 0 && (!audioActive || audioTrackIndex >= 0)) {
                muxer.start()
                muxerStarted = true
                Log.i(TAG, "MediaMuxer started (videoTrack=$videoTrackIndex, audioTrack=$audioTrackIndex)")
                muxerLock.notifyAll()
            }
        }
    }

    private fun waitForMuxerStart(): Boolean {
        synchronized(muxerLock) {
            var attempts = 0
            while (!muxerStarted && attempts < 25) {
                if (!isRecording && videoTrackIndex < 0) return false
                try {
                    muxerLock.wait(80)
                } catch (_: InterruptedException) {
                    break
                }
                attempts++
            }
            // If audio never initialized in time while video is ready, drop audio so video saves cleanly
            if (!muxerStarted && videoTrackIndex >= 0 && audioActive) {
                Log.w(TAG, "Audio track timed out; starting MediaMuxer in video-only mode")
                audioActive = false
                mediaMuxer?.start()
                muxerStarted = true
                muxerLock.notifyAll()
            }
            return muxerStarted
        }
    }

    private fun drainVideoLoop() {
        val codec = videoCodec ?: return
        val bufferInfo = MediaCodec.BufferInfo()

        while (true) {
            val outIndex = try {
                codec.dequeueOutputBuffer(bufferInfo, CODEC_TIMEOUT_US)
            } catch (e: Exception) {
                Log.w(TAG, "Video dequeueOutputBuffer ended: ${e.message}")
                break
            }

            if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                registerTrackAndStartMuxer(isVideo = true, format = codec.outputFormat)
            } else if (outIndex >= 0) {
                val encodedData = codec.getOutputBuffer(outIndex)
                if (encodedData != null) {
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bufferInfo.size > 0) {
                        if (waitForMuxerStart()) {
                            synchronized(muxerLock) {
                                if (muxerStarted && videoTrackIndex >= 0) {
                                    if (bufferInfo.presentationTimeUs <= lastVideoPtsUs) {
                                        bufferInfo.presentationTimeUs = lastVideoPtsUs + 1L
                                    }
                                    lastVideoPtsUs = bufferInfo.presentationTimeUs
                                    encodedData.position(bufferInfo.offset)
                                    encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                    mediaMuxer?.writeSampleData(videoTrackIndex, encodedData, bufferInfo)
                                }
                            }
                        }
                    }
                }
                codec.releaseOutputBuffer(outIndex, false)
                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                    break
                }
            } else if (outIndex == MediaCodec.INFO_TRY_AGAIN_LATER && !isRecording) {
                // Keep draining until EOS arrives after signalEndOfInputStream()
            }
        }
    }

    private fun captureAndEncodeAudioLoop() {
        val recorder = audioRecord ?: return
        val codec = audioCodec ?: return
        val bufferInfo = MediaCodec.BufferInfo()
        val readBuf = ByteArray(2048)
        var totalSamplesRead = 0L
        var eosQueued = false

        while (true) {
            if (isRecording) {
                val readBytes = recorder.read(readBuf, 0, readBuf.size)
                if (readBytes > 0) {
                    val inIndex = codec.dequeueInputBuffer(CODEC_TIMEOUT_US)
                    if (inIndex >= 0) {
                        val inBuf = codec.getInputBuffer(inIndex)
                        if (inBuf != null) {
                            inBuf.clear()
                            inBuf.put(readBuf, 0, readBytes)
                            val ptsUs = (totalSamplesRead * 1_000_000L) / AUDIO_SAMPLE_RATE
                            totalSamplesRead += readBytes / 2
                            codec.queueInputBuffer(inIndex, 0, readBytes, ptsUs, 0)
                        }
                    }
                }
            } else if (!eosQueued) {
                val inIndex = codec.dequeueInputBuffer(CODEC_TIMEOUT_US)
                if (inIndex >= 0) {
                    val ptsUs = (totalSamplesRead * 1_000_000L) / AUDIO_SAMPLE_RATE
                    codec.queueInputBuffer(inIndex, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    eosQueued = true
                }
            }

            // Drain available AAC packets
            while (true) {
                val outIndex = codec.dequeueOutputBuffer(bufferInfo, 0)
                if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    registerTrackAndStartMuxer(isVideo = false, format = codec.outputFormat)
                } else if (outIndex >= 0) {
                    val encodedData = codec.getOutputBuffer(outIndex)
                    if (encodedData != null && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bufferInfo.size > 0) {
                        if (waitForMuxerStart()) {
                            synchronized(muxerLock) {
                                if (muxerStarted && audioTrackIndex >= 0) {
                                    encodedData.position(bufferInfo.offset)
                                    encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                    mediaMuxer?.writeSampleData(audioTrackIndex, encodedData, bufferInfo)
                                }
                            }
                        }
                    }
                    codec.releaseOutputBuffer(outIndex, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        return
                    }
                } else {
                    break
                }
            }

            if (!isRecording && eosQueued) {
                // Give codec a brief moment to emit EOS
                try { Thread.sleep(5) } catch (_: InterruptedException) { break }
            }
        }
    }

    /**
     * Stops encoding, flushes EOS, finalizes MP4, and returns the MP4 file if valid.
     * Call AFTER detaching the encoder EGLSurface on GLThread.
     */
    fun stop(): File? {
        isRecording = false

        try {
            videoCodec?.signalEndOfInputStream()
        } catch (e: Exception) {
            Log.w(TAG, "signalEndOfInputStream warning: ${e.message}")
        }

        try {
            audioEncodeThread?.join(2000L)
        } catch (_: InterruptedException) {}

        try {
            videoDrainThread?.join(3000L)
        } catch (_: InterruptedException) {}

        releaseResources()

        return if (outputFile.exists() && outputFile.length() > 0L) {
            Log.i(TAG, "MP4 finalized: ${outputFile.absolutePath} (${outputFile.length()} bytes)")
            outputFile
        } else {
            if (outputFile.exists()) outputFile.delete()
            Log.w(TAG, "MP4 output was empty or missing")
            null
        }
    }

    private fun releaseResources() {
        try { audioRecord?.stop() } catch (_: Exception) {}
        try { audioRecord?.release() } catch (_: Exception) {}
        audioRecord = null

        try { audioCodec?.stop() } catch (_: Exception) {}
        try { audioCodec?.release() } catch (_: Exception) {}
        audioCodec = null

        try { videoCodec?.stop() } catch (_: Exception) {}
        try { videoCodec?.release() } catch (_: Exception) {}
        videoCodec = null

        synchronized(muxerLock) {
            if (muxerStarted) {
                try { mediaMuxer?.stop() } catch (e: Exception) {
                    Log.w(TAG, "MediaMuxer stop warning: ${e.message}")
                }
            }
            try { mediaMuxer?.release() } catch (_: Exception) {}
            mediaMuxer = null
            muxerStarted = false
        }
    }
}
