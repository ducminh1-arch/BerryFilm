package com.berryfilm.camera

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.cos
import kotlin.math.sin

/**
 * Procedural demo-mode frame source for simulators/emulators or when camera permission is denied.
 * Exact port of _drawSampleScene in camera-controller.js.
 */
class DemoSceneDrawer(
    val width: Int = 1280,
    val height: Int = 960
) {
    val bitmap: Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(bitmap)

    private val bgColors = intArrayOf(
        Color.parseColor("#ffeef2"),
        Color.parseColor("#fde2e4"),
        Color.parseColor("#dfe7fd")
    )
    private val bgPositions = floatArrayOf(0f, 0.5f, 1.0f)
    private val bgShader = LinearGradient(
        0f, 0f, width.toFloat(), height.toFloat(),
        bgColors, bgPositions, Shader.TileMode.CLAMP
    )
    private val bgPaint = Paint().apply { shader = bgShader }

    private val lightPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#bde0fe") }
    private val neckPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#ffdfba") }
    private val hairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2b2d42") }
    private val facePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#ffe5d9") }
    private val blushPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(115, 255, 154, 162) }
    private val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3d405b")
        strokeWidth = 4f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val lipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(153, 235, 87, 87) }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 36f
    }

    private val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(102, 0, 0, 0)
    }
    private val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 15f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }

    // Reusable rects
    private val bodyRect = RectF(-220f, 100f, 220f, 420f)
    private val backHairRect = RectF(-140f, -130f, 140f, 210f)
    private val faceRect = RectF(-95f, -80f, 95f, 160f)
    private val leftBlushRect = RectF(-70f, 44f, -20f, 76f)
    private val rightBlushRect = RectF(20f, 44f, 70f, 76f)
    private val leftEyeRect = RectF(-51f, 14f, -19f, 46f)
    private val rightEyeRect = RectF(19f, 14f, 51f, 46f)
    private val smileRect = RectF(-22f, 58f, 22f, 102f)
    private val lipRect = RectF(-15f, 87f, 15f, 103f)
    private val frontHairRect = RectF(-105f, -105f, 105f, 5f)
    private val badgeRect = RectF(30f, 30f, 270f, 74f)

    /**
     * Draws the animated sample scene for the given timestamp in milliseconds.
     */
    fun draw(timeMs: Long): Bitmap {
        val w = width.toFloat()
        val h = height.toFloat()

        // 1. Studio pastel gradient background
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        // 2. Moving soft radial light
        val lightX = w * 0.5f + sin(timeMs * 0.001f) * 100f
        val lightY = h * 0.4f + cos(timeMs * 0.0012f) * 60f
        val radialShader = RadialGradient(
            lightX, lightY, 400f,
            intArrayOf(Color.argb(204, 255, 255, 255), Color.argb(0, 255, 220, 230)),
            floatArrayOf(0.125f, 1.0f),
            Shader.TileMode.CLAMP
        )
        lightPaint.shader = radialShader
        canvas.drawRect(0f, 0f, w, h, lightPaint)

        // 3. Retro Y2K cartoon portrait
        canvas.save()
        canvas.translate(w * 0.5f, h * 0.52f)

        // Body / Pastel shirt
        canvas.drawOval(bodyRect, bodyPaint)

        // Neck
        canvas.drawRect(-35f, 90f, 35f, 170f, neckPaint)

        // Back hair
        canvas.drawOval(backHairRect, hairPaint)

        // Face
        canvas.drawOval(faceRect, facePaint)

        // Blush cheeks
        canvas.drawOval(leftBlushRect, blushPaint)
        canvas.drawOval(rightBlushRect, blushPaint)

        // Eyes (happy closed arcs)
        canvas.drawArc(leftEyeRect, 18f, 144f, false, eyePaint)
        canvas.drawArc(rightEyeRect, 18f, 144f, false, eyePaint)

        // Smile
        canvas.drawArc(smileRect, 18f, 144f, false, eyePaint)

        // Lips
        canvas.drawOval(lipRect, lipPaint)

        // Front hair bangs
        canvas.drawOval(frontHairRect, hairPaint)

        // Strawberry hairclip
        canvas.drawText("🍓", 40f, -40f, textPaint)

        canvas.restore()

        // 4. Sample Mode (Demo) badge in top-left
        canvas.drawRoundRect(badgeRect, 12f, 12f, badgeBgPaint)
        canvas.drawText("● SAMPLE MODE (DEMO)", 48f, 58f, badgeTextPaint)

        return bitmap
    }
}
