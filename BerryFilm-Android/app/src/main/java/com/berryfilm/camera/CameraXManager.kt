package com.berryfilm.camera

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.util.Log
import android.view.Surface
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Manages CameraX preview lifecycle, prevents duplicate Surface connections,
 * and falls back automatically to ImageAnalysis (RGBA_8888) on LEGACY Camera2 HALs
 * that fail to stream frames to an OES SurfaceTexture.
 */
class CameraXManager(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner,
    private val getFrameCount: () -> Int,
    private val onBitmapFrame: ((Bitmap, Int, Boolean) -> Unit)? = null,
    private val onCameraError: ((Throwable) -> Unit)? = null,
    private val onVideoSizeChanged: ((Int, Int) -> Unit)? = null
) {
    companion object {
        private const val TAG = "CameraXManager"
        private const val OES_WATCHDOG_TIMEOUT_MS = 2500L
    }

    private var cameraProvider: ProcessCameraProvider? = null
    private var preview: Preview? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var camera: Camera? = null

    private var surfaceTexture: SurfaceTexture? = null
    private var pendingSurfaceRequest: SurfaceRequest? = null
    private val providedRequests = Collections.newSetFromMap(WeakHashMap<SurfaceRequest, Boolean>())

    private var watchdogJob: Job? = null
    private var analysisExecutor: ExecutorService? = null

    // Reused buffers for ImageAnalysis RGBA_8888 fallback to eliminate per-frame GC churn
    private var reusableBitmap: Bitmap? = null
    private var reusableTightBuffer: ByteBuffer? = null
    private var reusableRowBytes: ByteArray? = null
    private var lastFallbackWidth = 0
    private var lastFallbackHeight = 0
    private var loggedFirstFallbackFrame = false
    private var loggedOesReceiving = false

    @Volatile
    var isFrontCamera = true
        private set

    @Volatile
    var isUsingImageAnalysisFallback = false
        private set

    private var isBound = false
    private var boundFacingFront: Boolean? = null
    private var boundFallback: Boolean? = null

    init {
        Log.i(TAG, "Initializing ProcessCameraProvider...")
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            try {
                cameraProvider = cameraProviderFuture.get()
                Log.i(TAG, "ProcessCameraProvider obtained successfully")
                startCameraIfReady()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to get ProcessCameraProvider", e)
                onCameraError?.invoke(e)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    /**
     * Set or update the SurfaceTexture provided by the OpenGL renderer.
     * Must be called on the main thread.
     */
    fun setSurfaceTexture(st: SurfaceTexture) {
        if (this.surfaceTexture === st) {
            Log.d(TAG, "setSurfaceTexture: identical SurfaceTexture ($st), skipping duplicate call")
            return
        }
        Log.i(TAG, "setSurfaceTexture called with $st")
        val previousSt = this.surfaceTexture
        this.surfaceTexture = st

        if (isUsingImageAnalysisFallback) {
            Log.i(TAG, "setSurfaceTexture: currently in ImageAnalysis 2D fallback mode, keeping fallback binding")
            return
        }

        // If there is a pending request waiting for a SurfaceTexture, fulfill it immediately
        val request = pendingSurfaceRequest
        if (request != null) {
            pendingSurfaceRequest = null
            provideSurfaceToRequest(request, st)
        } else if (previousSt != null && isBound) {
            // SurfaceTexture was recreated while camera is active -> rebind cleanly
            Log.i(TAG, "SurfaceTexture was replaced while camera is active; restarting camera binding")
            startCameraIfReady(forceRebind = true)
        }
    }

    private fun provideSurfaceToRequest(request: SurfaceRequest, st: SurfaceTexture) {
        if (!providedRequests.add(request)) {
            Log.w(TAG, "provideSurfaceToRequest: SurfaceRequest $request already fulfilled, skipping duplicate Surface creation")
            return
        }

        val width = request.resolution.width
        val height = request.resolution.height
        Log.i(TAG, "provideSurfaceToRequest: setting default buffer size to ${width}x${height}")
        st.setDefaultBufferSize(width, height)
        onVideoSizeChanged?.invoke(width, height)

        val surface = Surface(st)
        Log.i(TAG, "Providing single Surface $surface to SurfaceRequest (${width}x${height})")

        request.provideSurface(surface, ContextCompat.getMainExecutor(context)) { result ->
            val codeStr = when (result.resultCode) {
                SurfaceRequest.Result.RESULT_SURFACE_USED_SUCCESSFULLY -> "RESULT_SURFACE_USED_SUCCESSFULLY"
                SurfaceRequest.Result.RESULT_REQUEST_CANCELLED -> "RESULT_REQUEST_CANCELLED"
                SurfaceRequest.Result.RESULT_INVALID_SURFACE -> "RESULT_INVALID_SURFACE"
                SurfaceRequest.Result.RESULT_SURFACE_ALREADY_PROVIDED -> "RESULT_SURFACE_ALREADY_PROVIDED"
                SurfaceRequest.Result.RESULT_WILL_NOT_PROVIDE_SURFACE -> "RESULT_WILL_NOT_PROVIDE_SURFACE"
                else -> "RESULT_CODE_${result.resultCode}"
            }
            Log.i(TAG, "SurfaceRequest provideSurface completed with result: $codeStr for ${width}x${height}; releasing Surface")
            surface.release()
        }
    }

    fun startCamera() {
        Log.i(TAG, "startCamera requested")
        startCameraIfReady()
    }

    private fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun getOrCreateAnalysisExecutor(): ExecutorService {
        val current = analysisExecutor
        if (current != null && !current.isShutdown) {
            return current
        }
        return Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "BerryFilm-ImageAnalysis")
        }.also { analysisExecutor = it }
    }

    private fun startCameraIfReady(forceRebind: Boolean = false) {
        val provider = cameraProvider
        if (provider == null) {
            Log.i(TAG, "startCameraIfReady: cameraProvider not initialized yet; will start upon provider completion")
            return
        }

        if (!hasCameraPermission()) {
            Log.i(TAG, "startCameraIfReady: CAMERA permission not yet granted, deferring bind")
            return
        }

        if (!forceRebind && isBound && boundFacingFront == isFrontCamera && boundFallback == isUsingImageAnalysisFallback) {
            Log.d(TAG, "startCameraIfReady: camera already bound with facing=$isFrontCamera, fallback=$isUsingImageAnalysisFallback; skipping duplicate bind")
            return
        }

        watchdogJob?.cancel()
        watchdogJob = null

        try {
            imageAnalysis?.clearAnalyzer()
            provider.unbindAll()
            pendingSurfaceRequest = null
            isBound = false

            val cameraSelector = if (isFrontCamera) {
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
                CameraSelector.DEFAULT_BACK_CAMERA
            }

            if (!provider.hasCamera(cameraSelector)) {
                Log.w(TAG, "Selected camera facing (isFront=$isFrontCamera) is unavailable on this device")
                onCameraError?.invoke(IllegalStateException("Camera facing unavailable"))
                return
            }

            if (isUsingImageAnalysisFallback) {
                bindImageAnalysisFallback(provider, cameraSelector)
            } else {
                bindOesPreview(provider, cameraSelector)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Camera binding failed", e)
            isBound = false
            onCameraError?.invoke(e)
        }
    }

    private fun bindOesPreview(provider: ProcessCameraProvider, cameraSelector: CameraSelector) {
        imageAnalysis = null
        val previewUseCase = Preview.Builder().build().also { previewInstance ->
            previewInstance.setSurfaceProvider(ContextCompat.getMainExecutor(context)) { request ->
                val width = request.resolution.width
                val height = request.resolution.height
                Log.i(TAG, "Preview.SurfaceProvider onSurfaceRequested: resolution=${width}x${height}")
                onVideoSizeChanged?.invoke(width, height)

                val st = surfaceTexture
                if (st != null) {
                    provideSurfaceToRequest(request, st)
                } else {
                    Log.i(TAG, "SurfaceTexture not ready yet; storing pendingSurfaceRequest (${width}x${height})")
                    pendingSurfaceRequest = request
                }
            }
        }
        preview = previewUseCase

        camera = provider.bindToLifecycle(lifecycleOwner, cameraSelector, previewUseCase)
        isBound = true
        boundFacingFront = isFrontCamera
        boundFallback = false
        Log.i(TAG, "Camera bound via OES SurfaceTexture Preview (facing=${if (isFrontCamera) "FRONT" else "BACK"})")

        // Start 2.5s watchdog: if SurfaceTexture never receives a frame (FRAMES == 0), switch to ImageAnalysis RGBA_8888 fallback
        watchdogJob = lifecycleOwner.lifecycleScope.launch {
            delay(OES_WATCHDOG_TIMEOUT_MS)
            if (!isActive || !isBound || isUsingImageAnalysisFallback) return@launch

            val frames = getFrameCount()
            if (frames == 0) {
                Log.w(TAG, "Watchdog: 0 frames arrived via OES SurfaceTexture after ${OES_WATCHDOG_TIMEOUT_MS}ms (LEGACY HAL likely stalled). Rebinding with ImageAnalysis (RGBA_8888) 2D fallback!")
                isUsingImageAnalysisFallback = true
                startCameraIfReady(forceRebind = true)
            } else {
                if (!loggedOesReceiving) {
                    loggedOesReceiving = true
                    Log.i(TAG, "Watchdog: Frames are arriving via OES SurfaceTexture (FRAMES=$frames)")
                }
            }
        }
    }

    private fun bindImageAnalysisFallback(provider: ProcessCameraProvider, cameraSelector: CameraSelector) {
        preview = null
        loggedFirstFallbackFrame = false

        val analysisUseCase = ImageAnalysis.Builder()
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()

        analysisUseCase.setAnalyzer(getOrCreateAnalysisExecutor()) { imageProxy ->
            try {
                processFallbackImageProxy(imageProxy)
            } catch (e: Exception) {
                Log.e(TAG, "Error processing ImageAnalysis RGBA_8888 frame", e)
            } finally {
                imageProxy.close()
            }
        }
        imageAnalysis = analysisUseCase

        camera = provider.bindToLifecycle(lifecycleOwner, cameraSelector, analysisUseCase)
        isBound = true
        boundFacingFront = isFrontCamera
        boundFallback = true
        Log.i(TAG, "Camera bound via ImageAnalysis 2D fallback (RGBA_8888, facing=${if (isFrontCamera) "FRONT" else "BACK"})")
    }

    private fun processFallbackImageProxy(imageProxy: ImageProxy) {
        val width = imageProxy.width
        val height = imageProxy.height
        if (width <= 0 || height <= 0 || imageProxy.planes.isEmpty()) return

        val rotationDegrees = imageProxy.imageInfo.rotationDegrees
        val plane = imageProxy.planes[0]
        val buffer = plane.buffer
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride

        var bmp = reusableBitmap
        if (bmp == null || bmp.isRecycled || bmp.width != width || bmp.height != height) {
            bmp?.recycle()
            bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            reusableBitmap = bmp
        }

        val expectedRowBytes = width * 4
        if (pixelStride == 4 && rowStride == expectedRowBytes) {
            buffer.rewind()
            bmp.copyPixelsFromBuffer(buffer)
        } else {
            // Repack strided rows into a single reused direct ByteBuffer (no per-frame allocation)
            val totalTightBytes = expectedRowBytes * height
            var tightBuf = reusableTightBuffer
            if (tightBuf == null || tightBuf.capacity() != totalTightBytes) {
                tightBuf = ByteBuffer.allocateDirect(totalTightBytes).order(ByteOrder.nativeOrder())
                reusableTightBuffer = tightBuf
            }
            tightBuf.clear()
            buffer.rewind()

            var rowBytes = reusableRowBytes
            if (rowBytes == null || rowBytes.size != expectedRowBytes) {
                rowBytes = ByteArray(expectedRowBytes)
                reusableRowBytes = rowBytes
            }
            val dup = buffer.duplicate()
            for (y in 0 until height) {
                dup.position(y * rowStride)
                dup.get(rowBytes, 0, expectedRowBytes)
                tightBuf.put(rowBytes)
            }
            tightBuf.flip()
            bmp.copyPixelsFromBuffer(tightBuf)
        }

        if (!loggedFirstFallbackFrame) {
            loggedFirstFallbackFrame = true
            Log.i(
                TAG,
                "Frames arriving via ImageAnalysis 2D fallback: ${width}x${height}, rotation=$rotationDegrees, rowStride=$rowStride, pixelStride=$pixelStride, front=$isFrontCamera"
            )
        }

        if (width != lastFallbackWidth || height != lastFallbackHeight) {
            lastFallbackWidth = width
            lastFallbackHeight = height
            onVideoSizeChanged?.invoke(width, height)
        }

        onBitmapFrame?.invoke(bmp, rotationDegrees, isFrontCamera)
    }

    fun flipCamera(): Boolean {
        isFrontCamera = !isFrontCamera
        Log.i(TAG, "flipCamera: new facing=${if (isFrontCamera) "FRONT" else "BACK"}, fallback=$isUsingImageAnalysisFallback")
        startCameraIfReady(forceRebind = true)
        return isFrontCamera
    }

    fun stop() {
        watchdogJob?.cancel()
        watchdogJob = null
        try {
            imageAnalysis?.clearAnalyzer()
            cameraProvider?.unbindAll()
            camera = null
            preview = null
            imageAnalysis = null
            pendingSurfaceRequest = null
            isBound = false
            boundFacingFront = null
            boundFallback = null
            Log.i(TAG, "Camera stopped and unbound")
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping camera", e)
        }
    }

    fun release() {
        stop()
        analysisExecutor?.shutdownNow()
        analysisExecutor = null
        reusableBitmap?.recycle()
        reusableBitmap = null
        reusableTightBuffer = null
        reusableRowBytes = null
    }
}
