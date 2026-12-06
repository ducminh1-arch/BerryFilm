package com.berryfilm.gl

import android.content.Context
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import android.view.TextureView
import android.view.ViewGroup
import com.berryfilm.core.Preset
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

data class GLDebugInfo(
    val stage: Int = 0,
    val glError: String = "NO_ERROR",
    val eglStatus: String = "PENDING",
    val surfAvailable: Boolean = false,
    val is2dFallback: Boolean = false,
    val framesReceived: Long = 0L,
    val updateTexCalls: Long = 0L,
    val viewWidth: Int = 0,
    val viewHeight: Int = 0,
    val unit0TexId: Int = 0,
    val unit1TexId: Int = 0,
    val oesLinked: Boolean = false,
    val tex2dLinked: Boolean = false
)

/**
 * TextureView-based OpenGL ES renderer with dedicated EGL14 context and render thread.
 * Eliminates SurfaceView z-ordering and hole-punching issues inside Jetpack Compose.
 */
class CameraTextureView(
    context: Context,
    val onSurfaceTextureReady: ((SurfaceTexture) -> Unit)? = null,
    val onFpsUpdated: ((Int) -> Unit)? = null,
    val onDebugInfoUpdated: ((GLDebugInfo) -> Unit)? = null
) : TextureView(context), TextureView.SurfaceTextureListener {

    companion object {
        private const val TAG = "CameraTextureView"
    }

    val renderer = CameraRenderer(
        onSurfaceTextureReady = { st ->
            onSurfaceTextureReady?.invoke(st)
        },
        onFpsUpdated = onFpsUpdated,
        onDebugInfoUpdated = onDebugInfoUpdated
    )

    val surfaceTextureFromRenderer: SurfaceTexture?
        get() = renderer.surfaceTexture

    private var glThread: GLThread? = null

    init {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        surfaceTextureListener = this
        isOpaque = true
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        Log.i(TAG, "onAttachedToWindow: isAvailable=$isAvailable, size=${width}x${height}")
        surfaceTextureListener = this
        renderer.updateSurfAvailable(isAvailable)
        if (isAvailable) {
            val st = surfaceTexture
            if (st != null && width > 0 && height > 0) {
                Log.i(TAG, "TextureView already available on attach: ${width}x${height}")
                startGLThreadIfNeeded(st, width, height)
            }
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        Log.i(TAG, "onSizeChanged: ${w}x${h} (was ${oldw}x${oldh})")
        if (isAvailable) {
            val st = surfaceTexture
            if (st != null && w > 0 && h > 0) {
                startGLThreadIfNeeded(st, w, h)
            }
        }
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        Log.i(TAG, "onSurfaceTextureAvailable: ${width}x${height}")
        renderer.updateSurfAvailable(true)
        startGLThreadIfNeeded(surface, width, height)
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        Log.i(TAG, "onSurfaceTextureSizeChanged: ${width}x${height}")
        glThread?.onSizeChanged(width, height)
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        Log.i(TAG, "onSurfaceTextureDestroyed")
        renderer.updateSurfAvailable(false)
        glThread?.stopAndRelease()
        glThread = null
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
        // Continuous render loop handles drawing
    }

    private fun startGLThreadIfNeeded(surface: SurfaceTexture, width: Int, height: Int) {
        val current = glThread
        if (current == null || !current.isAlive) {
            Log.i(TAG, "Starting GLThread: surface=$surface, size=${width}x${height}")
            glThread = GLThread(surface, width, height, renderer).also {
                it.start()
            }
        } else {
            if (width > 0 && height > 0) {
                current.onSizeChanged(width, height)
            }
        }
    }

    fun setVideoSize(width: Int, height: Int) {
        renderer.setVideoSize(width, height)
    }

    fun getFrameCount(): Int = renderer.getFrameCount()

    fun updateCameraBitmapFrame(bitmap: Bitmap, rotationDegrees: Int, isFrontCamera: Boolean) {
        renderer.updateCameraBitmapFrame(bitmap, rotationDegrees, isFrontCamera)
    }

    fun setPreset(preset: Preset) {
        val thread = glThread
        if (thread != null && thread.isAlive) {
            thread.queueEvent { renderer.setPreset(preset) }
        } else {
            renderer.setPreset(preset)
        }
    }

    fun updateShaderParams(params: com.berryfilm.core.ShaderParams) {
        val snapshot = params.copy()
        val thread = glThread
        if (thread != null && thread.isAlive) {
            thread.queueEvent { renderer.updateShaderParams(snapshot) }
        } else {
            renderer.updateShaderParams(snapshot)
        }
    }

    fun setSource(source: Int) {
        val thread = glThread
        if (thread != null && thread.isAlive) {
            thread.queueEvent { renderer.setSource(source) }
        } else {
            renderer.setSource(source)
        }
    }

    fun setCustomImage(bitmap: Bitmap) {
        val thread = glThread
        if (thread != null && thread.isAlive) {
            thread.queueEvent { renderer.setCustomImage(bitmap) }
        } else {
            renderer.setCustomImage(bitmap)
        }
    }

    fun setFrontCamera(isFront: Boolean) {
        val thread = glThread
        if (thread != null && thread.isAlive) {
            thread.queueEvent { renderer.isFrontCamera = isFront }
        } else {
            renderer.isFrontCamera = isFront
        }
    }

    fun setDebugStage(stage: Int) {
        val thread = glThread
        if (thread != null && thread.isAlive) {
            thread.queueEvent { renderer.debugStage = stage }
        } else {
            renderer.debugStage = stage
        }
    }

    /**
     * Triggers an offscreen FBO photo capture on the active GL thread at exact output dimensions.
     */
    fun capturePhoto(width: Int, height: Int, onResult: (Bitmap?) -> Unit) {
        val thread = glThread
        if (thread != null && thread.isAlive) {
            thread.queueEvent {
                val bmp = renderer.capturePhotoOffscreen(width, height)
                onResult(bmp)
            }
        } else {
            onResult(null)
        }
    }

    /**
     * Attaches a MediaCodec input Surface to GLThread using a shared EGLContext + EGLSurface.
     */
    fun startRecordingSurface(surface: Surface, width: Int, height: Int) {
        glThread?.startRecordingSurface(surface, width, height)
    }

    /**
     * Detaches and destroys the encoder EGLSurface synchronously on GLThread.
     */
    fun stopRecordingSurface() {
        glThread?.stopRecordingSurface()
    }

    fun onPause() {
        glThread?.onPause()
    }

    fun onResume() {
        glThread?.onResume()
    }

    fun releaseGL() {
        glThread?.stopAndRelease()
        glThread = null
    }

    private class GLThread(
        private val windowSurfaceTexture: SurfaceTexture,
        private var initialWidth: Int,
        private var initialHeight: Int,
        private val renderer: CameraRenderer
    ) : Thread("BerryFilm-GLThread") {

        @Volatile
        private var isRunning = true

        @Volatile
        private var isPaused = false

        private val eventQueue = mutableListOf<() -> Unit>()

        @Volatile
        private var newWidth = initialWidth

        @Volatile
        private var newHeight = initialHeight

        @Volatile
        private var sizeChanged = false

        // Shared EGLContext + EGLSurface for filtered MP4 video recording
        private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
        private var eglConfig: EGLConfig? = null
        private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
        private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE

        private var sharedEncoderContext: EGLContext = EGL14.EGL_NO_CONTEXT
        private var encoderEglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
        private var encoderWidth = 0
        private var encoderHeight = 0
        private var recordingStartNs = 0L
        private var lastVideoFrameNs = 0L

        fun startRecordingSurface(surface: Surface, width: Int, height: Int) {
            queueEvent {
                attachEncoderSurfaceOnGLThread(surface, width, height)
            }
        }

        fun stopRecordingSurface() {
            if (!isAlive) return
            val latch = CountDownLatch(1)
            queueEvent {
                detachEncoderSurfaceOnGLThread()
                latch.countDown()
            }
            try {
                latch.await(1200, TimeUnit.MILLISECONDS)
            } catch (_: InterruptedException) {
            }
        }

        private fun attachEncoderSurfaceOnGLThread(surface: Surface, width: Int, height: Int) {
            detachEncoderSurfaceOnGLThread()
            val cfg = eglConfig ?: return
            if (eglDisplay == EGL14.EGL_NO_DISPLAY || eglContext == EGL14.EGL_NO_CONTEXT) return

            val contextAttribs = intArrayOf(
                EGL14.EGL_CONTEXT_CLIENT_VERSION, 2,
                EGL14.EGL_NONE
            )
            val sharedCtx = EGL14.eglCreateContext(eglDisplay, cfg, eglContext, contextAttribs, 0)
            if (sharedCtx == EGL14.EGL_NO_CONTEXT) {
                Log.e(TAG, "Failed to create shared EGLContext for video encoder: ${getEglErrString()}")
                return
            }

            val encSurf = EGL14.eglCreateWindowSurface(
                eglDisplay,
                cfg,
                surface,
                intArrayOf(EGL14.EGL_NONE),
                0
            )
            if (encSurf == EGL14.EGL_NO_SURFACE) {
                Log.e(TAG, "Failed to create encoder EGLSurface: ${getEglErrString()}")
                EGL14.eglDestroyContext(eglDisplay, sharedCtx)
                return
            }

            sharedEncoderContext = sharedCtx
            encoderEglSurface = encSurf
            encoderWidth = width
            encoderHeight = height
            recordingStartNs = System.nanoTime()
            lastVideoFrameNs = 0L
            Log.i(TAG, "Attached encoder EGLSurface (${width}x${height}) with shared EGLContext")
        }

        private fun detachEncoderSurfaceOnGLThread() {
            if (eglDisplay != EGL14.EGL_NO_DISPLAY && eglSurface != EGL14.EGL_NO_SURFACE && eglContext != EGL14.EGL_NO_CONTEXT) {
                EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
                renderer.restoreViewport()
            }
            if (encoderEglSurface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglDestroySurface(eglDisplay, encoderEglSurface)
                encoderEglSurface = EGL14.EGL_NO_SURFACE
            }
            if (sharedEncoderContext != EGL14.EGL_NO_CONTEXT) {
                EGL14.eglDestroyContext(eglDisplay, sharedEncoderContext)
                sharedEncoderContext = EGL14.EGL_NO_CONTEXT
            }
            encoderWidth = 0
            encoderHeight = 0
        }

        fun onPause() {
            isPaused = true
        }

        fun onResume() {
            isPaused = false
        }

        fun onSizeChanged(w: Int, h: Int) {
            newWidth = w
            newHeight = h
            sizeChanged = true
        }

        fun queueEvent(event: () -> Unit) {
            synchronized(eventQueue) {
                eventQueue.add(event)
            }
        }

        fun stopAndRelease() {
            isRunning = false
            try {
                join(1000)
            } catch (e: InterruptedException) {
                // Thread interrupted
            }
        }

        private fun getEglErrString(): String {
            val err = EGL14.eglGetError()
            return when (err) {
                EGL14.EGL_SUCCESS -> "EGL_SUCCESS"
                EGL14.EGL_NOT_INITIALIZED -> "EGL_NOT_INITIALIZED"
                EGL14.EGL_BAD_ACCESS -> "EGL_BAD_ACCESS"
                EGL14.EGL_BAD_ALLOC -> "EGL_BAD_ALLOC"
                EGL14.EGL_BAD_ATTRIBUTE -> "EGL_BAD_ATTRIBUTE"
                EGL14.EGL_BAD_CONFIG -> "EGL_BAD_CONFIG"
                EGL14.EGL_BAD_CONTEXT -> "EGL_BAD_CONTEXT"
                EGL14.EGL_BAD_CURRENT_SURFACE -> "EGL_BAD_CURRENT_SURFACE"
                EGL14.EGL_BAD_DISPLAY -> "EGL_BAD_DISPLAY"
                EGL14.EGL_BAD_MATCH -> "EGL_BAD_MATCH"
                EGL14.EGL_BAD_NATIVE_PIXMAP -> "EGL_BAD_NATIVE_PIXMAP"
                EGL14.EGL_BAD_NATIVE_WINDOW -> "EGL_BAD_NATIVE_WINDOW"
                EGL14.EGL_BAD_PARAMETER -> "EGL_BAD_PARAMETER"
                EGL14.EGL_BAD_SURFACE -> "EGL_BAD_SURFACE"
                EGL14.EGL_CONTEXT_LOST -> "EGL_CONTEXT_LOST"
                else -> "0x${Integer.toHexString(err)}"
            }
        }

        override fun run() {
            Log.i(TAG, "GLThread run() started on thread: ${currentThread().name}")

            // 1. eglGetDisplay
            eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (eglDisplay == EGL14.EGL_NO_DISPLAY) {
                val errStr = getEglErrString()
                Log.e(TAG, "eglGetDisplay failed: $errStr")
                renderer.updateEglStatus("ERR_DISP: $errStr")
                return
            }

            // 2. eglInitialize
            val version = IntArray(2)
            if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) {
                val errStr = getEglErrString()
                Log.e(TAG, "eglInitialize failed: $errStr")
                renderer.updateEglStatus("ERR_INIT: $errStr")
                return
            }
            Log.i(TAG, "EGL initialized version: ${version[0]}.${version[1]}")

            // 3. eglChooseConfig (RGBA8888 with EGL_RENDERABLE_TYPE = EGL_OPENGL_ES2_BIT)
            val configAttribs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 0,
                EGL14.EGL_STENCIL_SIZE, 0,
                EGL14.EGL_NONE
            )

            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            val chooseOk = EGL14.eglChooseConfig(eglDisplay, configAttribs, 0, configs, 0, 1, numConfigs, 0)
            if (!chooseOk || numConfigs[0] <= 0 || configs[0] == null) {
                val errStr = getEglErrString()
                Log.e(TAG, "eglChooseConfig failed (chooseOk=$chooseOk, numConfigs=${numConfigs[0]}): $errStr")
                renderer.updateEglStatus("ERR_CONFIG: $errStr")
                return
            }
            val chosenConfig = configs[0]!!
            eglConfig = chosenConfig
            Log.i(TAG, "eglChooseConfig succeeded with RGBA8888")

            // 4. eglCreateContext (EGL_CONTEXT_CLIENT_VERSION = 2)
            val contextAttribs = intArrayOf(
                EGL14.EGL_CONTEXT_CLIENT_VERSION, 2,
                EGL14.EGL_NONE
            )
            eglContext = EGL14.eglCreateContext(eglDisplay, chosenConfig, EGL14.EGL_NO_CONTEXT, contextAttribs, 0)
            if (eglContext == EGL14.EGL_NO_CONTEXT) {
                val errStr = getEglErrString()
                Log.e(TAG, "eglCreateContext failed: $errStr")
                renderer.updateEglStatus("ERR_CTX: $errStr")
                return
            }
            Log.i(TAG, "eglCreateContext succeeded")

            // 5. eglCreateWindowSurface
            val surfaceAttribs = intArrayOf(EGL14.EGL_NONE)
            eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, chosenConfig, windowSurfaceTexture, surfaceAttribs, 0)
            if (eglSurface == EGL14.EGL_NO_SURFACE) {
                val errStr = getEglErrString()
                Log.e(TAG, "eglCreateWindowSurface failed: $errStr")
                renderer.updateEglStatus("ERR_SURF: $errStr")
                return
            }
            Log.i(TAG, "eglCreateWindowSurface succeeded")

            // 6. eglMakeCurrent
            if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
                val errStr = getEglErrString()
                Log.e(TAG, "eglMakeCurrent failed: $errStr")
                renderer.updateEglStatus("ERR_MAKE_CURR: $errStr")
                return
            }

            renderer.updateEglStatus("OK")
            Log.i(TAG, "eglMakeCurrent succeeded, EGL is fully operational")

            // Right after eglMakeCurrent succeeds, create GL programs and textures
            GLES20.glDisable(GLES20.GL_DEPTH_TEST)
            GLES20.glDisable(GLES20.GL_CULL_FACE)
            GLES20.glDisable(GLES20.GL_BLEND)

            renderer.onSurfaceCreated(null, null)
            if (initialWidth > 0 && initialHeight > 0) {
                renderer.onSurfaceChanged(null, initialWidth, initialHeight)
            }

            // Render loop (~60 FPS)
            while (isRunning) {
                if (isPaused) {
                    SystemClock.sleep(50)
                    continue
                }
                val frameStart = SystemClock.uptimeMillis()

                // Process pending events
                synchronized(eventQueue) {
                    while (eventQueue.isNotEmpty()) {
                        eventQueue.removeAt(0).invoke()
                    }
                }

                if (sizeChanged) {
                    renderer.onSurfaceChanged(null, newWidth, newHeight)
                    sizeChanged = false
                }

                renderer.onDrawFrame(null)

                // 7. eglSwapBuffers for live viewfinder
                if (!EGL14.eglSwapBuffers(eglDisplay, eglSurface)) {
                    val err = getEglErrString()
                    Log.w(TAG, "eglSwapBuffers failed: $err")
                }

                // 8. Render filtered frame to video encoder EGLSurface at ~30 fps when recording
                if (encoderEglSurface != EGL14.EGL_NO_SURFACE && sharedEncoderContext != EGL14.EGL_NO_CONTEXT &&
                    encoderWidth > 0 && encoderHeight > 0
                ) {
                    val nowNs = System.nanoTime()
                    if (lastVideoFrameNs == 0L || nowNs - lastVideoFrameNs >= 30_000_000L) {
                        lastVideoFrameNs = nowNs
                        if (EGL14.eglMakeCurrent(eglDisplay, encoderEglSurface, encoderEglSurface, sharedEncoderContext)) {
                            GLES20.glViewport(0, 0, encoderWidth, encoderHeight)
                            renderer.drawFilteredPass(
                                targetWidth = encoderWidth,
                                targetHeight = encoderHeight,
                                now = SystemClock.uptimeMillis(),
                                logFirstDraw = false,
                                advanceTime = false
                            )
                            EGLExt.eglPresentationTimeANDROID(eglDisplay, encoderEglSurface, nowNs - recordingStartNs)
                            EGL14.eglSwapBuffers(eglDisplay, encoderEglSurface)
                            EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
                            renderer.restoreViewport()
                        }
                    }
                }

                val elapsed = SystemClock.uptimeMillis() - frameStart
                if (elapsed < 16) {
                    SystemClock.sleep(16 - elapsed)
                }
            }

            // Teardown
            detachEncoderSurfaceOnGLThread()
            renderer.release()
            EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            EGL14.eglDestroySurface(eglDisplay, eglSurface)
            EGL14.eglDestroyContext(eglDisplay, eglContext)
            EGL14.eglTerminate(eglDisplay)
            Log.i(TAG, "GLThread terminated cleanly")
        }
    }
}
