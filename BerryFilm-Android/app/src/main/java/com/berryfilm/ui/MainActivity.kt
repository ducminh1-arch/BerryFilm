package com.berryfilm.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.SurfaceTexture
import android.media.MediaMetadataRetriever
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.berryfilm.R
import com.berryfilm.audio.HapticsHelper
import com.berryfilm.audio.SoundEngine
import com.berryfilm.camera.CameraXManager
import com.berryfilm.data.GalleryItem
import com.berryfilm.data.MediaStoreSaver
import com.berryfilm.data.MediaType
import com.berryfilm.data.PhotoPostProcessor
import com.berryfilm.data.PhotoboothComposer
import com.berryfilm.gl.CameraRenderer
import com.berryfilm.gl.CameraTextureView
import com.berryfilm.ui.screens.CameraScreen
import com.berryfilm.ui.theme.BerryFilmTheme
import com.berryfilm.video.FilteredVideoRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    companion object {
        private const val TAG = "MainActivity"
        private const val PB_PREVIEW_WIDTH = 900
        private const val PB_EXPORT_WIDTH = 1200
    }

    private val viewModel: CameraViewModel by viewModels()
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var haptics: HapticsHelper
    private lateinit var soundEngine: SoundEngine

    private var textureView: CameraTextureView? = null
    private var cameraXManager: CameraXManager? = null
    private var pendingLegacySaveAction: (() -> Unit)? = null
    private var photoboothJob: Job? = null
    private var pbPreviewJob: Job? = null

    // Video Recording State
    private var activeRecorder: FilteredVideoRecorder? = null
    private var recordingTimerJob: Job? = null
    private var recordingStartMs: Long = 0L
    private var recordingPresetId: String = ""
    private var recordingPresetName: String = ""
    private var hasAskedRecordAudioPermission: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        haptics = HapticsHelper(applicationContext)
        soundEngine = SoundEngine(applicationContext)

        setContent {
            BerryFilmTheme {
                BerryFilmApp()
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun BerryFilmApp() {
        val uiState by viewModel.uiState.collectAsState()
        var cameraSurfaceTexture by remember { mutableStateOf<SurfaceTexture?>(null) }

        var hasCameraPermission by remember {
            mutableStateOf(
                ContextCompat.checkSelfPermission(
                    this@MainActivity,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
            )
        }

        // Legacy storage permission launcher (API <= 28 only)
        val storagePermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            val pending = pendingLegacySaveAction
            pendingLegacySaveAction = null
            if (granted && pending != null) {
                pending()
            } else if (!granted) {
                Toast.makeText(this@MainActivity, R.string.save_photo_failed, Toast.LENGTH_SHORT).show()
            }
        }

        // Initialize TextureView-based GL renderer (keeps B2 OES + ImageAnalysis pipeline intact)
        val glView = remember {
            CameraTextureView(
                context = this@MainActivity,
                onSurfaceTextureReady = { surfaceTexture ->
                    runOnUiThread {
                        cameraSurfaceTexture = surfaceTexture
                        cameraXManager?.setSurfaceTexture(surfaceTexture)
                    }
                },
                onFpsUpdated = { fps ->
                    runOnUiThread {
                        viewModel.setFps(fps)
                    }
                }
            ).also {
                textureView = it
            }
        }

        // Runtime RECORD_AUDIO permission launcher (only requested when starting first video recording)
        val audioPermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            hasAskedRecordAudioPermission = true
            startVideoRecordingInternal(glView, enableAudio = granted)
        }

        // Initialize CameraXManager with duplicate Surface guard & LEGACY ImageAnalysis fallback
        val cameraManager = remember {
            CameraXManager(
                context = this@MainActivity,
                lifecycleOwner = this@MainActivity,
                getFrameCount = { glView.getFrameCount() },
                onBitmapFrame = { bitmap, rotationDegrees, frontCamera ->
                    glView.updateCameraBitmapFrame(bitmap, rotationDegrees, frontCamera)
                },
                onCameraError = { error ->
                    Log.w(TAG, "Camera unavailable, automatically switching to Demo Mode: ${error.message}")
                    viewModel.setSourceMode(CameraRenderer.SOURCE_DEMO)
                    glView.setSource(CameraRenderer.SOURCE_DEMO)
                },
                onVideoSizeChanged = { w, h ->
                    glView.setVideoSize(w, h)
                }
            ).also { manager ->
                cameraXManager = manager
                val st = glView.surfaceTextureFromRenderer ?: cameraSurfaceTexture
                if (st != null) {
                    manager.setSurfaceTexture(st)
                }
            }
        }

        LaunchedEffect(cameraSurfaceTexture) {
            cameraSurfaceTexture?.let { st ->
                cameraManager.setSurfaceTexture(st)
            }
        }

        // Runtime CAMERA permission launcher (falls back automatically to Demo Mode if denied)
        val permissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            hasCameraPermission = granted
            if (granted) {
                viewModel.setSourceMode(CameraRenderer.SOURCE_CAMERA)
                glView.setSource(CameraRenderer.SOURCE_CAMERA)
                cameraManager.startCamera()
            } else {
                Log.i(TAG, "Camera permission denied -> automatic Demo Mode")
                viewModel.setSourceMode(CameraRenderer.SOURCE_DEMO)
                glView.setSource(CameraRenderer.SOURCE_DEMO)
            }
        }

        // System Photo Picker for Upload button (A5)
        val photoPickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            uri?.let { pickedUri ->
                lifecycleScope.launch(Dispatchers.IO) {
                    try {
                        val bitmap = PhotoPostProcessor.loadPickedImage(contentResolver, pickedUri)
                        if (bitmap != null) {
                            withContext(Dispatchers.Main) {
                                glView.setCustomImage(bitmap)
                                viewModel.setSourceMode(CameraRenderer.SOURCE_IMAGE)
                                soundEngine.playFilmWind()
                            }
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to load picked image", e)
                    }
                }
            }
        }

        LaunchedEffect(Unit) {
            if (!hasCameraPermission) {
                permissionLauncher.launch(Manifest.permission.CAMERA)
            } else {
                viewModel.setSourceMode(CameraRenderer.SOURCE_CAMERA)
                glView.setSource(CameraRenderer.SOURCE_CAMERA)
                cameraManager.startCamera()
            }
        }

        DisposableEffect(Unit) {
            onDispose {
                photoboothJob?.cancel()
                cameraManager.stop()
                glView.releaseGL()
            }
        }

        fun runWithStorageCheck(action: () -> Unit) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                ContextCompat.checkSelfPermission(
                    this@MainActivity,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                pendingLegacySaveAction = action
                storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            } else {
                action()
            }
        }

        CameraScreen(
            state = uiState,
            glView = glView,
            onCycleRatio = {
                viewModel.cycleAspectRatio()
                haptics.ratioCycle()
            },
            onToggleDateStamp = {
                viewModel.toggleDateStamp()
                haptics.dateToggle()
            },
            onFlipCamera = {
                haptics.flipCamera()
                if (hasCameraPermission) {
                    if (uiState.sourceMode != CameraRenderer.SOURCE_CAMERA) {
                        viewModel.setSourceMode(CameraRenderer.SOURCE_CAMERA)
                        glView.setSource(CameraRenderer.SOURCE_CAMERA)
                        cameraManager.startCamera()
                    } else {
                        val isFront = cameraManager.flipCamera()
                        viewModel.setFrontCamera(isFront)
                        glView.setFrontCamera(isFront)
                    }
                } else {
                    viewModel.setSourceMode(CameraRenderer.SOURCE_DEMO)
                    glView.setSource(CameraRenderer.SOURCE_DEMO)
                }
            },
            onToggleVideoMode = {
                viewModel.toggleVideoMode()
                haptics.videoModeToggle()
            },
            onUploadClick = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onSelectPreset = { preset ->
                val updatedParams = viewModel.selectPreset(preset)
                glView.setPreset(preset)
                glView.updateShaderParams(updatedParams)
                haptics.presetChange()
            },
            onGalleryClick = {
                viewModel.openGallerySheet()
            },
            onShutterClick = {
                if (uiState.isVideoMode) {
                    if (uiState.isRecording) {
                        stopVideoRecording()
                    } else {
                        haptics.recordingStart()
                        val hasAudioPerm = ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED

                        if (hasAudioPerm) {
                            startVideoRecordingInternal(glView, enableAudio = true)
                        } else if (!hasAskedRecordAudioPermission) {
                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            // User previously denied RECORD_AUDIO -> proceed silently video-only (A5)
                            startVideoRecordingInternal(glView, enableAudio = false)
                        }
                    }
                } else {
                    captureAndPreviewPhoto(glView, uiState)
                }
            },
            onPhotoboothClick = {
                viewModel.openPhotoboothSheet()
                regeneratePhotoboothPreview()
            },
            onAdjustClick = {
                viewModel.openAdjustSheet()
            },
            onDismissAdjust = {
                viewModel.closeAdjustSheet()
            },
            onGrainChange = { v ->
                glView.updateShaderParams(viewModel.updateShaderParams { it.grainIntensity = v })
            },
            onBloomChange = { v ->
                glView.updateShaderParams(viewModel.updateShaderParams { it.bloomIntensity = v })
            },
            onVignetteChange = { v ->
                glView.updateShaderParams(viewModel.updateShaderParams { it.vignetteIntensity = v })
            },
            onExposureChange = { v ->
                glView.updateShaderParams(viewModel.updateShaderParams { it.exposure = v })
            },
            onWarmthChange = { v ->
                glView.updateShaderParams(viewModel.updateShaderParams { it.warmth = v })
            },
            onLightLeakTypeChange = { type ->
                glView.updateShaderParams(viewModel.updateShaderParams { it.lightLeakType = type })
            },
            onLightLeakIntensityChange = { v ->
                glView.updateShaderParams(viewModel.updateShaderParams { it.lightLeakIntensity = v })
            },
            onDismissGallery = {
                viewModel.closeGallerySheet()
            },
            onGalleryItemClick = { item ->
                viewModel.openPreview(item)
            },
            onSaveGalleryItem = { item ->
                runWithStorageCheck {
                    saveItemToGalleryAlbum(item)
                }
            },
            onDismissPreview = {
                viewModel.closePreview()
            },
            onDismissPhotobooth = {
                cancelPhotoboothSequence()
                viewModel.closePhotoboothSheet()
            },
            onPbSelectTheme = { theme ->
                viewModel.setPbTheme(theme)
                regeneratePhotoboothPreview()
            },
            onPbSelectLayout = { layout ->
                viewModel.setPbLayout(layout)
                regeneratePhotoboothPreview()
            },
            onPbTitleChange = { title ->
                viewModel.setPbTitle(title)
                regeneratePhotoboothPreview()
            },
            onPbSelectSticker = { sticker ->
                viewModel.setPbSticker(sticker)
                regeneratePhotoboothPreview()
            },
            onPbStartSequence = {
                startPhotoboothSequence(glView)
            },
            onPbSaveHd = {
                runWithStorageCheck {
                    savePhotoboothHd()
                }
            }
        )
    }

    private fun startVideoRecordingInternal(glView: CameraTextureView, enableAudio: Boolean) {
        if (activeRecorder != null || viewModel.uiState.value.isRecording) return

        val state = viewModel.uiState.value
        val ratio = state.aspectRatio
        val recorder = FilteredVideoRecorder(
            context = applicationContext,
            width = ratio.videoWidth,
            height = ratio.videoHeight,
            enableAudio = enableAudio
        )

        if (!recorder.start()) {
            Toast.makeText(this, R.string.video_not_supported, Toast.LENGTH_SHORT).show()
            return
        }

        val inputSurface = recorder.inputSurface
        if (inputSurface == null) {
            recorder.stop()
            Toast.makeText(this, R.string.video_not_supported, Toast.LENGTH_SHORT).show()
            return
        }

        activeRecorder = recorder
        recordingPresetId = state.currentPreset.id
        recordingPresetName = state.currentPreset.name
        recordingStartMs = SystemClock.uptimeMillis()

        glView.startRecordingSurface(inputSurface, ratio.videoWidth, ratio.videoHeight)
        viewModel.setRecording(true)

        recordingTimerJob?.cancel()
        recordingTimerJob = lifecycleScope.launch {
            while (isActive) {
                val elapsedSec = ((SystemClock.uptimeMillis() - recordingStartMs) / 1000L).toInt()
                viewModel.setRecordingSeconds(elapsedSec)
                delay(500L)
            }
        }
    }

    private fun stopVideoRecording() {
        val recorder = activeRecorder ?: return
        activeRecorder = null

        recordingTimerJob?.cancel()
        recordingTimerJob = null
        viewModel.setRecording(false)

        val durationSec = max(1, ((SystemClock.uptimeMillis() - recordingStartMs) / 1000.0).roundToInt())
        val presetId = recordingPresetId
        val presetName = recordingPresetName

        // Detach encoder EGLSurface cleanly on GLThread before signaling EOS on MediaCodec
        textureView?.stopRecordingSurface()

        lifecycleScope.launch(Dispatchers.IO) {
            val mp4File = recorder.stop()
            if (mp4File != null && mp4File.exists() && mp4File.length() > 0L) {
                val thumb = extractVideoThumbnail(mp4File)
                val item = GalleryItem(
                    id = System.currentTimeMillis(),
                    type = MediaType.VIDEO,
                    presetId = presetId,
                    presetName = presetName,
                    thumbnail = thumb,
                    videoFilePath = mp4File.absolutePath,
                    durationSec = durationSec
                )

                withContext(Dispatchers.Main) {
                    soundEngine.playFilmWind()
                    viewModel.addGalleryItem(item)
                    viewModel.openPreview(item)
                }
            } else {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MainActivity, R.string.save_video_failed, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun extractVideoThumbnail(mp4File: File): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(mp4File.absolutePath)
            val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
            frame?.let { bmp ->
                val thumb = PhotoPostProcessor.createThumbnail(bmp, targetWidth = 360)
                if (thumb !== bmp && !bmp.isRecycled) bmp.recycle()
                thumb
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not extract video thumbnail", e)
            null
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }

    private fun captureAndPreviewPhoto(glView: CameraTextureView, uiState: CameraUiState) {
        if (uiState.isCapturingPhoto) return
        viewModel.setCapturingPhoto(true)

        // 1. Shutter sound + haptic [40, 25, 30] + 350ms white flash overlay
        soundEngine.playShutter()
        haptics.shutter()
        viewModel.triggerFlash()

        val ratio = uiState.aspectRatio
        val preset = uiState.currentPreset
        val dateStampOn = uiState.isDateStampEnabled
        val dateText = viewModel.refreshDateStamp()

        // 2. Render offscreen FBO on GLThread at exact A5 output resolution
        glView.capturePhoto(ratio.outputWidth, ratio.outputHeight) { rawBitmap ->
            lifecycleScope.launch(Dispatchers.Default) {
                try {
                    if (rawBitmap == null) {
                        withContext(Dispatchers.Main) {
                            viewModel.setCapturingPhoto(false)
                        }
                        return@launch
                    }

                    // 3. Burn orange retro date stamp if enabled
                    if (dateStampOn) {
                        PhotoPostProcessor.burnDateStamp(rawBitmap, dateText)
                    }

                    // 4. Encode JPEG (quality 95) and build thumbnail
                    val jpegBytes = PhotoPostProcessor.compressToJpeg(rawBitmap, quality = 95)
                    val thumbnail = PhotoPostProcessor.createThumbnail(rawBitmap, targetWidth = 360)
                    rawBitmap.recycle()

                    val item = GalleryItem(
                        id = System.currentTimeMillis(),
                        type = MediaType.PHOTO,
                        presetId = preset.id,
                        presetName = preset.name,
                        jpegBytes = jpegBytes,
                        thumbnail = thumbnail
                    )

                    withContext(Dispatchers.Main) {
                        viewModel.addGalleryItem(item)
                        viewModel.openPreview(item)
                        viewModel.setCapturingPhoto(false)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Photo capture post-processing failed", e)
                    withContext(Dispatchers.Main) {
                        viewModel.setCapturingPhoto(false)
                    }
                }
            }
        }

        // 5. Play film-wind sound 400ms after shutter (A6)
        lifecycleScope.launch {
            delay(400L)
            soundEngine.playFilmWind()
        }
    }

    private suspend fun captureFilteredShotSuspend(
        glView: CameraTextureView,
        width: Int,
        height: Int
    ): Bitmap? = suspendCancellableCoroutine { cont ->
        glView.capturePhoto(width, height) { bmp ->
            if (cont.isActive) {
                cont.resume(bmp)
            } else {
                bmp?.recycle()
            }
        }
    }

    private fun scheduleRecycleAfterFrame(bitmaps: List<Bitmap>) {
        if (bitmaps.isEmpty()) return
        mainHandler.postDelayed({
            bitmaps.forEach { bmp ->
                if (!bmp.isRecycled) bmp.recycle()
            }
        }, 450L)
    }

    private fun scheduleRecycleAfterFrame(bitmap: Bitmap?) {
        if (bitmap == null) return
        mainHandler.postDelayed({
            if (!bitmap.isRecycled) bitmap.recycle()
        }, 450L)
    }

    private fun regeneratePhotoboothPreview(explicitShots: List<Bitmap>? = null) {
        pbPreviewJob?.cancel()
        pbPreviewJob = lifecycleScope.launch {
            val state = viewModel.uiState.value
            val shots = explicitShots ?: state.pbShots
            val dateText = viewModel.refreshDateStamp()
            val previewBmp = withContext(Dispatchers.Default) {
                PhotoboothComposer.composeFrame(
                    shots = shots,
                    targetWidth = PB_PREVIEW_WIDTH,
                    theme = state.pbTheme,
                    layoutType = state.pbLayout,
                    title = state.pbTitle,
                    sticker = state.pbSticker,
                    enableDateStamp = state.isDateStampEnabled,
                    dateText = dateText
                )
            }
            val oldPreview = viewModel.replacePbPreviewBitmap(previewBmp)
            if (oldPreview !== previewBmp) {
                scheduleRecycleAfterFrame(oldPreview)
            }
        }
    }

    private fun startPhotoboothSequence(glView: CameraTextureView) {
        if (viewModel.uiState.value.pbIsShooting) return

        photoboothJob?.cancel()
        val oldShots = viewModel.replacePbShots(emptyList())
        scheduleRecycleAfterFrame(oldShots)
        regeneratePhotoboothPreview(emptyList())

        photoboothJob = lifecycleScope.launch {
            val capturedShots = mutableListOf<Bitmap>()
            viewModel.setPbShooting(true)
            try {
                for (shotNum in 1..4) {
                    for (count in 3 downTo 1) {
                        viewModel.setPbCountdown("$count")
                        soundEngine.playBeep(isFinal = false)
                        haptics.beep(isFinal = false)
                        delay(1000L)
                    }

                    viewModel.setPbCountdown("📸 #$shotNum")
                    soundEngine.playBeep(isFinal = true)
                    haptics.beep(isFinal = true)
                    soundEngine.playShutter()
                    haptics.shutter()
                    viewModel.triggerFlash()

                    // Capture current filtered frame at A5 size without burning individual date stamp
                    val ratio = viewModel.uiState.value.aspectRatio
                    val shotBitmap = captureFilteredShotSuspend(glView, ratio.outputWidth, ratio.outputHeight)
                    if (shotBitmap != null) {
                        capturedShots.add(shotBitmap)
                        viewModel.replacePbShots(capturedShots.toList())
                        val state = viewModel.uiState.value
                        val dateText = viewModel.refreshDateStamp()
                        val updatedPreview = withContext(Dispatchers.Default) {
                            PhotoboothComposer.composeFrame(
                                shots = capturedShots.toList(),
                                targetWidth = PB_PREVIEW_WIDTH,
                                theme = state.pbTheme,
                                layoutType = state.pbLayout,
                                title = state.pbTitle,
                                sticker = state.pbSticker,
                                enableDateStamp = state.isDateStampEnabled,
                                dateText = dateText
                            )
                        }
                        val oldPreview = viewModel.replacePbPreviewBitmap(updatedPreview)
                        if (oldPreview !== updatedPreview) {
                            scheduleRecycleAfterFrame(oldPreview)
                        }
                    }

                    if (shotNum < 4) {
                        soundEngine.playFilmWind()
                        delay(1200L)
                    }
                }
            } finally {
                viewModel.setPbCountdown(null)
                viewModel.setPbShooting(false)
            }
        }
    }

    private fun cancelPhotoboothSequence() {
        photoboothJob?.cancel()
        photoboothJob = null
        viewModel.setPbCountdown(null)
        viewModel.setPbShooting(false)
    }

    private fun savePhotoboothHd() {
        val state = viewModel.uiState.value
        if (state.pbIsShooting || state.pbIsSaving) return

        viewModel.setPbSaving(true)
        val shots = state.pbShots
        val theme = state.pbTheme
        val layout = state.pbLayout
        val title = state.pbTitle
        val sticker = state.pbSticker
        val dateEnabled = state.isDateStampEnabled
        val dateText = viewModel.refreshDateStamp()

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val hdBitmap = PhotoboothComposer.composeFrame(
                    shots = shots,
                    targetWidth = PB_EXPORT_WIDTH,
                    theme = theme,
                    layoutType = layout,
                    title = title,
                    sticker = sticker,
                    enableDateStamp = dateEnabled,
                    dateText = dateText
                )

                val jpegBytes = PhotoPostProcessor.compressToJpeg(hdBitmap, quality = 98)
                val thumb = PhotoPostProcessor.createThumbnail(hdBitmap, targetWidth = 360)
                hdBitmap.recycle()

                val timestamp = System.currentTimeMillis()
                val fileName = "BerryFilm_Life4Cuts_$timestamp.jpg"
                val savedUri = MediaStoreSaver.saveJpegPhoto(applicationContext, jpegBytes, fileName)

                val galleryItem = GalleryItem(
                    id = timestamp,
                    type = MediaType.PHOTO,
                    presetId = "life4cuts_${layout.name.lowercase()}",
                    presetName = title.ifBlank { getString(R.string.pb_title_default) },
                    jpegBytes = jpegBytes,
                    thumbnail = thumb
                )

                withContext(Dispatchers.Main) {
                    viewModel.addGalleryItem(galleryItem)
                    viewModel.setPbSaving(false)
                    val msgRes = if (savedUri != null) R.string.save_photo_success else R.string.save_photo_failed
                    Toast.makeText(this@MainActivity, msgRes, Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to compose/save HD Photobooth strip", e)
                withContext(Dispatchers.Main) {
                    viewModel.setPbSaving(false)
                    Toast.makeText(this@MainActivity, R.string.save_photo_failed, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun saveItemToGalleryAlbum(item: GalleryItem) {
        if (viewModel.uiState.value.isSavingMedia) return

        if (item.type == MediaType.VIDEO) {
            val videoPath = item.videoFilePath ?: return
            val sourceFile = File(videoPath)
            if (!sourceFile.exists()) {
                Toast.makeText(this, R.string.save_video_failed, Toast.LENGTH_SHORT).show()
                return
            }

            viewModel.setSavingMedia(true)
            lifecycleScope.launch(Dispatchers.IO) {
                val fileName = "BerryFilm_Video_${item.id}.mp4"
                val savedUri = MediaStoreSaver.saveMp4Video(applicationContext, sourceFile, fileName)
                withContext(Dispatchers.Main) {
                    viewModel.setSavingMedia(false)
                    val msgRes = if (savedUri != null) R.string.save_video_success else R.string.save_video_failed
                    Toast.makeText(this@MainActivity, msgRes, Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            val jpegBytes = item.jpegBytes ?: return
            viewModel.setSavingMedia(true)
            lifecycleScope.launch(Dispatchers.IO) {
                val fileName = "BerryFilm_${item.presetId}_${item.id}.jpg"
                val savedUri = MediaStoreSaver.saveJpegPhoto(applicationContext, jpegBytes, fileName)
                withContext(Dispatchers.Main) {
                    viewModel.setSavingMedia(false)
                    val msgRes = if (savedUri != null) R.string.save_photo_success else R.string.save_photo_failed
                    Toast.makeText(this@MainActivity, msgRes, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshDateStamp()
        textureView?.onResume()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            cameraXManager?.startCamera()
        }
    }

    override fun onPause() {
        super.onPause()
        if (activeRecorder != null) {
            stopVideoRecording()
        }
        cancelPhotoboothSequence()
        cameraXManager?.stop()
        textureView?.onPause()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (activeRecorder != null) {
            stopVideoRecording()
        }
        cancelPhotoboothSequence()
        pbPreviewJob?.cancel()
        soundEngine.release()
        cameraXManager?.release()
        textureView?.releaseGL()

        // Clean up temporary session video cache files
        cacheDir.listFiles { _, name -> name.startsWith("BerryFilm_Video_") && name.endsWith(".mp4") }
            ?.forEach { file ->
                try { file.delete() } catch (_: Exception) {}
            }
    }
}
