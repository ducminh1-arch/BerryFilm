package com.berryfilm.gl

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.berryfilm.camera.DemoSceneDrawer
import com.berryfilm.core.LutGenerator
import com.berryfilm.core.Preset
import com.berryfilm.core.Presets
import com.berryfilm.core.ShaderParams
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * High-performance OpenGL ES 2.0/3.0 renderer.
 * Runs the A3 fragment shader pass in real-time on the dedicated GL thread.
 */
class CameraRenderer(
    private val onSurfaceTextureReady: ((SurfaceTexture) -> Unit)? = null,
    private val onFpsUpdated: ((Int) -> Unit)? = null,
    private val onDebugInfoUpdated: ((GLDebugInfo) -> Unit)? = null
) : GLSurfaceView.Renderer {

    companion object {
        private const val TAG = "BerryFilmGLDebug"

        const val SOURCE_CAMERA = 0
        const val SOURCE_DEMO = 1
        const val SOURCE_IMAGE = 2

        private val QUAD_DATA = floatArrayOf(
            // X, Y, U, V
            -1.0f, -1.0f, 0.0f, 0.0f,
             1.0f, -1.0f, 1.0f, 0.0f,
            -1.0f,  1.0f, 0.0f, 1.0f,
             1.0f,  1.0f, 1.0f, 1.0f
        )
    }

    private val vertexBuffer: FloatBuffer = ByteBuffer.allocateDirect(QUAD_DATA.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(QUAD_DATA)
            position(0)
        }

    // GL Programs and Textures
    var oesProgram = 0
        private set
    var tex2dProgram = 0
        private set
    var oesTexId = 0
        private set
    var lutTexId = 0
        private set
    var frame2dTexId = 0
        private set

    @Volatile
    var surfaceTexture: SurfaceTexture? = null
        private set

    val frameAvailable = AtomicBoolean(false)
    val surfaceTextureFrameCount = AtomicInteger(0)
    val updateTexImageCount = AtomicInteger(0)

    @Volatile
    var hasCameraFrame = false
    private var loggedFirstOesDraw = false

    @Volatile
    var videoWidth: Int = 0
    @Volatile
    var videoHeight: Int = 0

    fun setVideoSize(width: Int, height: Int) {
        videoWidth = width
        videoHeight = height
        if (width > 0 && height > 0) {
            val minDim = minOf(width, height).toFloat()
            val maxDim = maxOf(width, height).toFloat()
            streamAspect = minDim / maxDim
            Log.i(TAG, "setVideoSize: ${width}x${height}, streamAspect=$streamAspect")
        }
    }

    private val texMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private val identityMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private val bitmapMatrix = FloatArray(16).apply {
        Matrix.setIdentityM(this, 0)
        Matrix.scaleM(this, 0, 1f, -1f, 1f)
        Matrix.translateM(this, 0, 0f, -1f, 0f)
    }

    // State & Parameters
    @Volatile
    var currentSource = SOURCE_CAMERA
        private set

    @Volatile
    var isFrontCamera = true

    @Volatile
    var currentPreset: Preset = Presets.DEFAULT
        private set

    val shaderParams = ShaderParams().apply { applyPreset(Presets.DEFAULT) }

    private val lutGenerator = LutGenerator()
    @Volatile
    private var lutNeedsUpload = true

    @Volatile
    private var customBitmap: Bitmap? = null
    @Volatile
    private var customBitmapNeedsUpload = false

    private val demoSceneDrawer = DemoSceneDrawer()

    // Viewport dimensions (0 until surfaceChanged)
    private var viewportWidth = 0
    private var viewportHeight = 0

    // Stream aspect ratio (width / height in portrait orientation)
    @Volatile
    var streamAspect = 9.0f / 16.0f // standard 1080x1920

    // Frame-based animation and FPS counter
    private var shaderTime = 0.0f
    private var frameCount = 0
    private var lastFpsTimestamp = 0L

    // Debugging fields
    @Volatile
    var debugStage: Int = 0 // 0=full, 1=raw source, 2=LUT texture, 3=magenta, 4=LUT only

    @Volatile
    var eglStatus: String = "INIT"

    @Volatile
    var surfAvailable: Boolean = false

    private var lastUpdateTexImageError: String = "none"
    private var lastDebugLogTime = 0L
    private var lastGlError = GLES20.GL_NO_ERROR

    // ImageAnalysis RGBA_8888 2D fallback state (for LEGACY Camera2 HALs)
    private val cameraBitmapLock = Any()
    @Volatile
    var isCamera2DFallback: Boolean = false
        private set
    private var cameraStagingBitmap: Bitmap? = null
    private var cameraStagingBuffer: ByteBuffer? = null
    private var cameraBitmapNeedsUpload: Boolean = false
    private var cameraBitmapRotation: Int = 0
    private var cameraBitmapIsFront: Boolean = true
    private var loggedFirstFallbackDraw: Boolean = false
    private val cameraBitmapMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }

    fun getFrameCount(): Int = surfaceTextureFrameCount.get()

    /**
     * Feeds a decoded RGBA_8888 camera bitmap from ImageAnalysis into the 2D GL pipeline.
     * Reuses an internal staging bitmap so the analyzer's mutable bitmap is never mutated concurrently
     * while GLUtils.texImage2D reads on the GL thread.
     */
    fun updateCameraBitmapFrame(bitmap: Bitmap, rotationDegrees: Int, isFrontCamera: Boolean) {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return

        synchronized(cameraBitmapLock) {
            val neededBytes = w * h * 4
            var buf = cameraStagingBuffer
            if (buf == null || buf.capacity() != neededBytes) {
                buf = ByteBuffer.allocateDirect(neededBytes).order(ByteOrder.nativeOrder())
                cameraStagingBuffer = buf
            }
            var staging = cameraStagingBitmap
            if (staging == null || staging.width != w || staging.height != h) {
                staging?.recycle()
                staging = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                cameraStagingBitmap = staging
            }
            buf.rewind()
            bitmap.copyPixelsToBuffer(buf)
            buf.rewind()
            staging.copyPixelsFromBuffer(buf)

            cameraBitmapRotation = rotationDegrees
            cameraBitmapIsFront = isFrontCamera
            cameraBitmapNeedsUpload = true
            isCamera2DFallback = true
        }

        videoWidth = w
        videoHeight = h
        hasCameraFrame = true
        surfaceTextureFrameCount.incrementAndGet()
    }

    private fun updateCameraBitmapMatrix(rotationDegrees: Int) {
        Matrix.setIdentityM(cameraBitmapMatrix, 0)
        // Column-major 4x4 matrix transforming OpenGL screen coords (0,0 bottom-left .. 1,1 top-right)
        // into GLUtils.texImage2D coords (0,0 top-left of bitmap .. 1,1 bottom-right), with clockwise rotation.
        when (((rotationDegrees % 360) + 360) % 360) {
            0 -> {
                // u = sx, v = 1 - sy
                cameraBitmapMatrix[0] = 1f; cameraBitmapMatrix[4] = 0f; cameraBitmapMatrix[12] = 0f
                cameraBitmapMatrix[1] = 0f; cameraBitmapMatrix[5] = -1f; cameraBitmapMatrix[13] = 1f
            }
            90 -> {
                // u = 1 - sy, v = 1 - sx
                cameraBitmapMatrix[0] = 0f; cameraBitmapMatrix[4] = -1f; cameraBitmapMatrix[12] = 1f
                cameraBitmapMatrix[1] = -1f; cameraBitmapMatrix[5] = 0f; cameraBitmapMatrix[13] = 1f
            }
            180 -> {
                // u = 1 - sx, v = sy
                cameraBitmapMatrix[0] = -1f; cameraBitmapMatrix[4] = 0f; cameraBitmapMatrix[12] = 1f
                cameraBitmapMatrix[1] = 0f; cameraBitmapMatrix[5] = 1f; cameraBitmapMatrix[13] = 0f
            }
            270 -> {
                // u = sy, v = sx
                cameraBitmapMatrix[0] = 0f; cameraBitmapMatrix[4] = 1f; cameraBitmapMatrix[12] = 0f
                cameraBitmapMatrix[1] = 1f; cameraBitmapMatrix[5] = 0f; cameraBitmapMatrix[13] = 0f
            }
        }
    }

    fun updateEglStatus(status: String) {
        eglStatus = status
        dispatchDebugInfo()
    }

    fun updateSurfAvailable(available: Boolean) {
        surfAvailable = available
        dispatchDebugInfo()
    }

    fun dispatchDebugInfo() {
        val errorString = if (lastGlError == GLES20.GL_NO_ERROR) "NO_ERROR" else "0x${Integer.toHexString(lastGlError)}"
        val linkOes = (oesProgram != 0) && IntArray(1).also { GLES20.glGetProgramiv(oesProgram, GLES20.GL_LINK_STATUS, it, 0) }[0] == GLES20.GL_TRUE
        val link2d = (tex2dProgram != 0) && IntArray(1).also { GLES20.glGetProgramiv(tex2dProgram, GLES20.GL_LINK_STATUS, it, 0) }[0] == GLES20.GL_TRUE
        val useOesTex = (currentSource == SOURCE_CAMERA && !isCamera2DFallback && surfaceTexture != null)

        val debugInfo = GLDebugInfo(
            stage = debugStage,
            glError = errorString,
            eglStatus = eglStatus,
            surfAvailable = surfAvailable,
            is2dFallback = isCamera2DFallback,
            framesReceived = surfaceTextureFrameCount.get().toLong(),
            updateTexCalls = updateTexImageCount.get().toLong(),
            viewWidth = viewportWidth,
            viewHeight = viewportHeight,
            unit0TexId = if (useOesTex) oesTexId else frame2dTexId,
            unit1TexId = lutTexId,
            oesLinked = linkOes,
            tex2dLinked = link2d
        )
        onDebugInfoUpdated?.invoke(debugInfo)
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        Log.i(TAG, "onSurfaceCreated on GL thread: ${Thread.currentThread().name}")
        GLShaderUtil.hasHighpSupport()

        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glDisable(GLES20.GL_BLEND)

        // 1. Compile OES and 2D shader programs
        Log.i(TAG, "Creating OES program...")
        oesProgram = GLShaderUtil.createProgram(
            GLShaderUtil.VERTEX_SHADER_SOURCE,
            GLShaderUtil.createFragmentShaderSource(isOes = true)
        )
        Log.i(TAG, "Creating 2D program...")
        tex2dProgram = GLShaderUtil.createProgram(
            GLShaderUtil.VERTEX_SHADER_SOURCE,
            GLShaderUtil.createFragmentShaderSource(isOes = false)
        )

        // 2. Create Textures
        oesTexId = GLTextureHelper.createOESTexture()
        lutTexId = GLTextureHelper.createLutTexture()
        frame2dTexId = GLTextureHelper.create2DTexture()
        Log.i(TAG, "GL programs & textures created: OES_prog=$oesProgram, 2D_prog=$tex2dProgram, OES_tex=$oesTexId, LUT_tex=$lutTexId, 2D_tex=$frame2dTexId")

        // 3. Setup SurfaceTexture for CameraX
        surfaceTexture?.release()
        val st = SurfaceTexture(oesTexId)
        val mainHandler = Handler(Looper.getMainLooper())
        st.setOnFrameAvailableListener({
            val count = surfaceTextureFrameCount.incrementAndGet()
            frameAvailable.set(true)
            if (count == 1 || count % 300 == 0) {
                Log.i(TAG, "onFrameAvailable: received frame #$count on MainLooper")
            }
        }, mainHandler)
        surfaceTexture = st
        Log.i(TAG, "SurfaceTexture created with oesTexId=$oesTexId; listener attached with MainLooper")
        onSurfaceTextureReady?.invoke(st)

        lutNeedsUpload = true
        GLES20.glClearColor(0.0f, 0.0f, 0.0f, 1.0f)
        dispatchDebugInfo()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        Log.i(TAG, "onSurfaceChanged: $width x $height")
        viewportWidth = if (width > 0) width else 0
        viewportHeight = if (height > 0) height else 0
        if (viewportWidth > 0 && viewportHeight > 0) {
            GLES20.glViewport(0, 0, viewportWidth, viewportHeight)
        }
        dispatchDebugInfo()
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = SystemClock.uptimeMillis()

        // 1. Unconditional BufferQueue draining: NEVER gate updateTexImage() behind UI flags!
        // On LEGACY Camera2 HAL, if updateTexImage() is not called promptly when a frame arrives,
        // the BufferQueue fills up and the Camera HAL halts all subsequent frames (#2, #3, ...).
        val st = surfaceTexture
        if (st != null && frameAvailable.getAndSet(false)) {
            try {
                st.updateTexImage()
                st.getTransformMatrix(texMatrix)
                val updCount = updateTexImageCount.incrementAndGet()
                hasCameraFrame = true
                if (updCount == 1 || updCount % 300 == 0) {
                    Log.i(TAG, "updateTexImage: call #$updCount unconditionally drained buffer on GL thread")
                }
            } catch (e: Exception) {
                lastUpdateTexImageError = e.message ?: "update error"
                Log.e(TAG, "updateTexImage error: ${e.message}", e)
            }
        }

        // 2. Unconditional debug update every second
        if (now - lastDebugLogTime >= 1000L) {
            lastDebugLogTime = now
            dispatchDebugInfo()
        }

        // 3. Validate viewport and active program
        if (viewportWidth <= 0 || viewportHeight <= 0) {
            onFpsUpdated?.invoke(0)
            return
        }

        val drawn = drawFilteredPass(
            targetWidth = viewportWidth,
            targetHeight = viewportHeight,
            now = now,
            logFirstDraw = true
        )
        if (!drawn) {
            onFpsUpdated?.invoke(0)
            return
        }

        // 10. Frame successfully drawn: increment FPS counter!
        frameCount++
        if (now - lastFpsTimestamp >= 1000L) {
            val fps = ((frameCount * 1000L) / (now - lastFpsTimestamp)).toInt()
            onFpsUpdated?.invoke(fps)
            frameCount = 0
            lastFpsTimestamp = now
        }
    }

    /**
     * Restores the live viewfinder viewport after rendering to an offscreen FBO or encoder surface.
     */
    internal fun restoreViewport() {
        if (viewportWidth > 0 && viewportHeight > 0) {
            GLES20.glViewport(0, 0, viewportWidth, viewportHeight)
        }
    }

    /**
     * Renders the active source (OES camera, 2D camera fallback, demo scene, or uploaded image)
     * through the filter shader at the given target dimensions (screen viewport, offscreen FBO, or video encoder surface).
     */
    internal fun drawFilteredPass(
        targetWidth: Int,
        targetHeight: Int,
        now: Long,
        logFirstDraw: Boolean,
        advanceTime: Boolean = true
    ): Boolean {
        val st = surfaceTexture
        val isCameraSource = (currentSource == SOURCE_CAMERA)
        val useOesPath = (isCameraSource && !isCamera2DFallback && st != null)
        val use2DCameraPath = (isCameraSource && isCamera2DFallback)
        val activeProgram = if (useOesPath) oesProgram else tex2dProgram
        if (activeProgram == 0) return false

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        // Upload LUT if preset changed
        if (lutNeedsUpload) {
            val lutData = lutGenerator.getLutData(currentPreset.id)
            GLTextureHelper.uploadLutData(lutTexId, lutData)
            lutNeedsUpload = false
        }

        GLES20.glUseProgram(activeProgram)

        // Bind Main Texture (Unit 0) & resolve matrix
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        val matrixToUse: FloatArray
        var fallbackBmpWidth = 0
        var fallbackBmpHeight = 0
        var fallbackRotation = 0
        var fallbackFrontCam = isFrontCamera

        if (useOesPath) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)
            matrixToUse = texMatrix
        } else if (use2DCameraPath) {
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0)
            synchronized(cameraBitmapLock) {
                val staging = cameraStagingBitmap
                if (staging != null) {
                    if (cameraBitmapNeedsUpload) {
                        GLTextureHelper.uploadBitmap(frame2dTexId, staging)
                        cameraBitmapNeedsUpload = false
                        updateTexImageCount.incrementAndGet()
                    }
                    fallbackBmpWidth = staging.width
                    fallbackBmpHeight = staging.height
                }
                fallbackRotation = cameraBitmapRotation
                fallbackFrontCam = cameraBitmapIsFront
            }
            updateCameraBitmapMatrix(fallbackRotation)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, frame2dTexId)
            matrixToUse = cameraBitmapMatrix
        } else if (currentSource == SOURCE_DEMO) {
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0)
            val demoBitmap = demoSceneDrawer.draw(now)
            GLTextureHelper.uploadBitmap(frame2dTexId, demoBitmap)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, frame2dTexId)
            matrixToUse = bitmapMatrix
        } else {
            // SOURCE_IMAGE
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0)
            customBitmap?.let { bmp ->
                if (customBitmapNeedsUpload) {
                    GLTextureHelper.uploadBitmap(frame2dTexId, bmp)
                    customBitmapNeedsUpload = false
                }
            }
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, frame2dTexId)
            matrixToUse = bitmapMatrix
        }
        val uMainLoc = GLES20.glGetUniformLocation(activeProgram, "u_MainTexture")
        GLES20.glUniform1i(uMainLoc, 0)

        // Bind LUT Texture (Unit 1)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, lutTexId)
        val uLutLoc = GLES20.glGetUniformLocation(activeProgram, "u_LutTexture")
        GLES20.glUniform1i(uLutLoc, 1)

        // Calculate aspect-fill center crop scale (guarded against 0 / NaN)
        val viewAspect = if (targetHeight > 0) targetWidth.toFloat() / targetHeight.toFloat() else 1f
        val sAspect = when {
            currentSource == SOURCE_DEMO -> 1280f / 960f
            currentSource == SOURCE_IMAGE && customBitmap != null -> {
                val bw = customBitmap!!.width.toFloat()
                val bh = customBitmap!!.height.toFloat()
                if (bh > 0f) bw / bh else 1f
            }
            use2DCameraPath && fallbackBmpWidth > 0 && fallbackBmpHeight > 0 -> {
                val rot = ((fallbackRotation % 360) + 360) % 360
                if (rot == 90 || rot == 270) {
                    fallbackBmpHeight.toFloat() / fallbackBmpWidth.toFloat()
                } else {
                    fallbackBmpWidth.toFloat() / fallbackBmpHeight.toFloat()
                }
            }
            videoWidth > 0 && videoHeight > 0 -> {
                val minDim = minOf(videoWidth, videoHeight).toFloat()
                val maxDim = maxOf(videoWidth, videoHeight).toFloat()
                minDim / maxDim
            }
            streamAspect > 0.01f -> streamAspect
            else -> 9f / 16f
        }

        val cropScaleX: Float
        val cropScaleY: Float
        if (viewAspect > 0.01f && sAspect > 0.01f && !viewAspect.isNaN() && !sAspect.isNaN()) {
            if (viewAspect > sAspect) {
                cropScaleX = 1.0f
                cropScaleY = (sAspect / viewAspect).coerceIn(0.01f, 1.0f)
            } else {
                cropScaleX = (viewAspect / sAspect).coerceIn(0.01f, 1.0f)
                cropScaleY = 1.0f
            }
        } else {
            cropScaleX = 1.0f
            cropScaleY = 1.0f
        }

        // Set Uniforms
        if (advanceTime) {
            shaderTime += 0.016f
        }

        val uTexMatrixLoc = GLES20.glGetUniformLocation(activeProgram, "u_TexMatrix")
        val uCropScaleLoc = GLES20.glGetUniformLocation(activeProgram, "u_CropScale")
        val uFlipXLoc = GLES20.glGetUniformLocation(activeProgram, "u_FlipX")
        val uTimeLoc = GLES20.glGetUniformLocation(activeProgram, "u_Time")
        val uResolutionLoc = GLES20.glGetUniformLocation(activeProgram, "u_Resolution")
        val uDebugStageLoc = GLES20.glGetUniformLocation(activeProgram, "u_DebugStage")
        val uLutIntensityLoc = GLES20.glGetUniformLocation(activeProgram, "u_LutIntensity")
        val uBloomIntensityLoc = GLES20.glGetUniformLocation(activeProgram, "u_BloomIntensity")
        val uGrainIntensityLoc = GLES20.glGetUniformLocation(activeProgram, "u_GrainIntensity")
        val uVignetteIntensityLoc = GLES20.glGetUniformLocation(activeProgram, "u_VignetteIntensity")
        val uLightLeakIntensityLoc = GLES20.glGetUniformLocation(activeProgram, "u_LightLeakIntensity")
        val uLightLeakTypeLoc = GLES20.glGetUniformLocation(activeProgram, "u_LightLeakType")
        val uExposureLoc = GLES20.glGetUniformLocation(activeProgram, "u_Exposure")
        val uContrastLoc = GLES20.glGetUniformLocation(activeProgram, "u_Contrast")
        val uWarmthLoc = GLES20.glGetUniformLocation(activeProgram, "u_Warmth")
        val uTintLoc = GLES20.glGetUniformLocation(activeProgram, "u_Tint")

        val uFlipXValue = resolveFlipX(
            useOesCamera = useOesPath,
            use2DCameraFallback = use2DCameraPath,
            frontCamera = if (use2DCameraPath) fallbackFrontCam else isFrontCamera
        )

        GLES20.glUniformMatrix4fv(uTexMatrixLoc, 1, false, matrixToUse, 0)
        GLES20.glUniform2f(uCropScaleLoc, cropScaleX, cropScaleY)
        GLES20.glUniform1i(uFlipXLoc, uFlipXValue)
        GLES20.glUniform1f(uTimeLoc, shaderTime)
        GLES20.glUniform2f(uResolutionLoc, targetWidth.toFloat(), targetHeight.toFloat())
        if (uDebugStageLoc >= 0) {
            GLES20.glUniform1i(uDebugStageLoc, debugStage)
        }

        GLES20.glUniform1f(uLutIntensityLoc, shaderParams.lutIntensity)
        GLES20.glUniform1f(uBloomIntensityLoc, shaderParams.bloomIntensity)
        GLES20.glUniform1f(uGrainIntensityLoc, shaderParams.grainIntensity)
        GLES20.glUniform1f(uVignetteIntensityLoc, shaderParams.vignetteIntensity)
        GLES20.glUniform1f(uLightLeakIntensityLoc, shaderParams.lightLeakIntensity)
        GLES20.glUniform1i(uLightLeakTypeLoc, shaderParams.lightLeakType)
        GLES20.glUniform1f(uExposureLoc, shaderParams.exposure)
        GLES20.glUniform1f(uContrastLoc, shaderParams.contrast)
        GLES20.glUniform1f(uWarmthLoc, shaderParams.warmth)
        GLES20.glUniform1f(uTintLoc, shaderParams.tint)

        // Draw Fullscreen Quad
        val aPositionLoc = GLES20.glGetAttribLocation(activeProgram, "a_Position")
        val aTexCoordLoc = GLES20.glGetAttribLocation(activeProgram, "a_TexCoord")

        vertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(aPositionLoc)
        GLES20.glVertexAttribPointer(aPositionLoc, 2, GLES20.GL_FLOAT, false, 16, vertexBuffer)

        vertexBuffer.position(2)
        GLES20.glEnableVertexAttribArray(aTexCoordLoc)
        GLES20.glVertexAttribPointer(aTexCoordLoc, 2, GLES20.GL_FLOAT, false, 16, vertexBuffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        GLES20.glDisableVertexAttribArray(aPositionLoc)
        GLES20.glDisableVertexAttribArray(aTexCoordLoc)

        lastGlError = GLES20.glGetError()

        if (logFirstDraw) {
            if (useOesPath && !loggedFirstOesDraw) {
                loggedFirstOesDraw = true
                val errStr = if (lastGlError == GLES20.GL_NO_ERROR) "NO_ERROR" else "0x${Integer.toHexString(lastGlError)}"
                val matrixStr = matrixToUse.joinToString(prefix = "[", postfix = "]") { String.format("%.2f", it) }
                Log.i(TAG, "First successful OES glDrawArrays! GL_ERR=$errStr, texMatrix=$matrixStr, cropScale=($cropScaleX, $cropScaleY), flipX=$uFlipXValue")
            } else if (use2DCameraPath && !loggedFirstFallbackDraw && fallbackBmpWidth > 0) {
                loggedFirstFallbackDraw = true
                val errStr = if (lastGlError == GLES20.GL_NO_ERROR) "NO_ERROR" else "0x${Integer.toHexString(lastGlError)}"
                Log.i(TAG, "First successful ImageAnalysis 2D fallback glDrawArrays! GL_ERR=$errStr, size=${fallbackBmpWidth}x${fallbackBmpHeight}, rot=$fallbackRotation, flipX=$uFlipXValue, cropScale=($cropScaleX, $cropScaleY)")
            }
        }
        return true
    }

    /**
     * Captures the current filtered viewfinder source at exact output size (width x height)
     * via an offscreen OpenGL FBO, flipping rows vertically so the returned Bitmap is upright.
     * Must be executed on the GL thread (via CameraTextureView.capturePhoto).
     */
    fun capturePhotoOffscreen(width: Int, height: Int): Bitmap? {
        if (width <= 0 || height <= 0) return null

        // Drain any latest OES frame first so capture has the freshest frame
        val st = surfaceTexture
        if (st != null && frameAvailable.getAndSet(false)) {
            try {
                st.updateTexImage()
                st.getTransformMatrix(texMatrix)
                updateTexImageCount.incrementAndGet()
                hasCameraFrame = true
            } catch (e: Exception) {
                Log.e(TAG, "capturePhotoOffscreen updateTexImage error", e)
            }
        }

        val fboIds = IntArray(1)
        val texIds = IntArray(1)
        GLES20.glGenFramebuffers(1, fboIds, 0)
        GLES20.glGenTextures(1, texIds, 0)
        val fboId = fboIds[0]
        val fboTexId = texIds[0]

        if (fboId == 0 || fboTexId == 0) {
            if (fboId != 0) GLES20.glDeleteFramebuffers(1, fboIds, 0)
            if (fboTexId != 0) GLES20.glDeleteTextures(1, texIds, 0)
            return null
        }

        return try {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fboTexId)
            GLES20.glTexImage2D(
                GLES20.GL_TEXTURE_2D,
                0,
                GLES20.GL_RGBA,
                width,
                height,
                0,
                GLES20.GL_RGBA,
                GLES20.GL_UNSIGNED_BYTE,
                null
            )
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)

            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboId)
            GLES20.glFramebufferTexture2D(
                GLES20.GL_FRAMEBUFFER,
                GLES20.GL_COLOR_ATTACHMENT0,
                GLES20.GL_TEXTURE_2D,
                fboTexId,
                0
            )

            val status = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
            if (status != GLES20.GL_FRAMEBUFFER_COMPLETE) {
                Log.e(TAG, "Offscreen FBO incomplete: 0x${Integer.toHexString(status)}")
                return null
            }

            GLES20.glViewport(0, 0, width, height)
            val ok = drawFilteredPass(
                targetWidth = width,
                targetHeight = height,
                now = SystemClock.uptimeMillis(),
                logFirstDraw = false
            )
            if (!ok) return null

            GLES20.glFinish()
            GLES20.glPixelStorei(GLES20.GL_PACK_ALIGNMENT, 1)

            val totalBytes = width * height * 4
            val rawBuffer = ByteBuffer.allocateDirect(totalBytes).order(ByteOrder.nativeOrder())
            GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, rawBuffer)

            // Vertical flip: glReadPixels outputs bottom-to-top rows; Android Bitmap expects top-to-bottom rows
            val rowStride = width * 4
            val rowBytes = ByteArray(rowStride)
            val flippedBuffer = ByteBuffer.allocateDirect(totalBytes).order(ByteOrder.nativeOrder())
            for (y in height - 1 downTo 0) {
                rawBuffer.position(y * rowStride)
                rawBuffer.get(rowBytes, 0, rowStride)
                flippedBuffer.put(rowBytes)
            }
            flippedBuffer.rewind()

            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                copyPixelsFromBuffer(flippedBuffer)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Offscreen photo capture failed", e)
            null
        } finally {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glDeleteTextures(1, texIds, 0)
            GLES20.glDeleteFramebuffers(1, fboIds, 0)
            if (viewportWidth > 0 && viewportHeight > 0) {
                GLES20.glViewport(0, 0, viewportWidth, viewportHeight)
            }
        }
    }

    /**
     * Resolves u_FlipX (0 or 1) consistently for both live viewfinder rendering
     * and offscreen photo capture (Phase B4/B5):
     * - OES SurfaceTexture preview: 0 (Android's SurfaceTexture transform already mirrors LENS_FACING_FRONT)
     * - ImageAnalysis 2D camera fallback: 1 for front camera, 0 for back camera
     * - Demo scene and uploaded static images: 0
     */
    fun resolveFlipX(
        useOesCamera: Boolean = (currentSource == SOURCE_CAMERA && !isCamera2DFallback && surfaceTexture != null),
        use2DCameraFallback: Boolean = (currentSource == SOURCE_CAMERA && isCamera2DFallback),
        frontCamera: Boolean = if (use2DCameraFallback) cameraBitmapIsFront else isFrontCamera
    ): Int {
        return when {
            useOesCamera -> 0
            use2DCameraFallback -> if (frontCamera) 1 else 0
            else -> 0
        }
    }

    /**
     * Switch color preset (safe to call from any thread).
     */
    fun setPreset(preset: Preset) {
        currentPreset = preset
        shaderParams.applyPreset(preset)
        lutNeedsUpload = true
    }

    /**
     * Live-update shader parameters from the Adjust sheet (call on GL thread via queueEvent).
     */
    fun updateShaderParams(params: ShaderParams) {
        shaderParams.lutIntensity = params.lutIntensity
        shaderParams.bloomIntensity = params.bloomIntensity
        shaderParams.grainIntensity = params.grainIntensity
        shaderParams.vignetteIntensity = params.vignetteIntensity
        shaderParams.lightLeakIntensity = params.lightLeakIntensity
        shaderParams.lightLeakType = params.lightLeakType
        shaderParams.exposure = params.exposure
        shaderParams.contrast = params.contrast
        shaderParams.warmth = params.warmth
        shaderParams.tint = params.tint
    }

    /**
     * Switch frame source (safe to call from any thread).
     */
    fun setSource(source: Int) {
        currentSource = source
    }

    /**
     * Set a custom image from gallery/photo picker (safe to call from any thread).
     */
    fun setCustomImage(bitmap: Bitmap) {
        customBitmap = bitmap
        customBitmapNeedsUpload = true
        currentSource = SOURCE_IMAGE
    }

    /**
     * Releases all OpenGL resources on the GL thread (Pitfall 4).
     */
    fun release() {
        if (oesProgram != 0) {
            GLES20.glDeleteProgram(oesProgram)
            oesProgram = 0
        }
        if (tex2dProgram != 0) {
            GLES20.glDeleteProgram(tex2dProgram)
            tex2dProgram = 0
        }
        val textures = intArrayOf(oesTexId, lutTexId, frame2dTexId)
        GLES20.glDeleteTextures(3, textures, 0)
        oesTexId = 0
        lutTexId = 0
        frame2dTexId = 0

        surfaceTexture?.release()
        surfaceTexture = null

        synchronized(cameraBitmapLock) {
            cameraStagingBitmap?.recycle()
            cameraStagingBitmap = null
            cameraStagingBuffer = null
        }
    }
}
