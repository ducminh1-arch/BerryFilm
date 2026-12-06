package com.berryfilm.gl

import android.content.Context
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.GLSurfaceView
import com.berryfilm.core.Preset

/**
 * GLSurfaceView hosting the CameraRenderer on a dedicated GL thread.
 */
class CameraGLSurfaceView(
    context: Context,
    onSurfaceTextureReady: ((SurfaceTexture) -> Unit)? = null,
    onFpsUpdated: ((Int) -> Unit)? = null
) : GLSurfaceView(context) {

    val renderer: CameraRenderer

    val surfaceTexture: SurfaceTexture?
        get() = renderer.surfaceTexture

    init {
        setEGLContextClientVersion(2)
        setZOrderMediaOverlay(true) // Ensure SurfaceView is above the window background
        renderer = CameraRenderer(
            onSurfaceTextureReady = { st ->
                onSurfaceTextureReady?.invoke(st)
            },
            onFpsUpdated = onFpsUpdated
        )
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun setPreset(preset: Preset) {
        queueEvent {
            renderer.setPreset(preset)
        }
    }

    fun setSource(source: Int) {
        queueEvent {
            renderer.setSource(source)
        }
    }

    fun setCustomImage(bitmap: Bitmap) {
        queueEvent {
            renderer.setCustomImage(bitmap)
        }
    }

    fun setFrontCamera(isFront: Boolean) {
        queueEvent {
            renderer.isFrontCamera = isFront
        }
    }

    fun setDebugStage(stage: Int) {
        queueEvent {
            renderer.debugStage = stage
        }
    }

    fun releaseGL() {
        queueEvent {
            renderer.release()
        }
    }
}
