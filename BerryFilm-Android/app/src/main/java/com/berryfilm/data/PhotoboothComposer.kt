package com.berryfilm.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import com.berryfilm.core.DateStamp
import com.berryfilm.core.PhotoboothLayout
import com.berryfilm.core.PhotoboothLayoutType
import com.berryfilm.core.PhotoboothTheme
import java.util.Calendar

/**
 * Composes 4-shot Life4Cuts (인생네컷) strips and 2x2 grids onto an Android Canvas
 * using the exact coordinate maths from PhotoboothLayout (Section A7 & A11.2).
 */
object PhotoboothComposer {

    private val PLACEHOLDER_BG = Color.parseColor("#F3F4F6")
    private val PLACEHOLDER_TEXT = Color.parseColor("#9CA3AF")
    private val FOOTER_DATE_ORANGE = Color.parseColor("#FF6B35")

    fun composeFrame(
        shots: List<Bitmap>,
        targetWidth: Int,
        theme: PhotoboothTheme,
        layoutType: PhotoboothLayoutType,
        title: String,
        sticker: String,
        enableDateStamp: Boolean,
        dateText: String = currentDateText()
    ): Bitmap {
        val dims = PhotoboothLayout.calculateDimensions(targetWidth, layoutType)
        val bitmap = Bitmap.createBitmap(dims.canvasWidth, dims.canvasHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Pastel / Studio Background
        canvas.drawColor(Color.parseColor(theme.bg))

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor(theme.border)
        }
        val placeholderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = PLACEHOLDER_BG
        }
        val placeholderTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = PLACEHOLDER_TEXT
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = if (layoutType == PhotoboothLayoutType.STRIP_4) 32f else 28f
            textAlign = Paint.Align.CENTER
        }
        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        // 2. Draw 4 photo slots (or placeholders) with 4 px theme borders & cover-crop
        for (i in 0 until 4) {
            val slot = dims.photoRects[i]
            val border = slot.borderRect
            canvas.drawRect(
                border.x.toFloat(),
                border.y.toFloat(),
                (border.x + border.width).toFloat(),
                (border.y + border.height).toFloat(),
                borderPaint
            )

            val shot = shots.getOrNull(i)
            if (shot != null && !shot.isRecycled) {
                val crop = PhotoboothLayout.computeCoverCropRect(
                    srcWidth = shot.width,
                    srcHeight = shot.height,
                    dstWidth = slot.width,
                    dstHeight = slot.height
                )
                val srcRect = Rect(crop.x, crop.y, crop.x + crop.width, crop.y + crop.height)
                val dstRect = Rect(slot.x, slot.y, slot.x + slot.width, slot.y + slot.height)
                canvas.drawBitmap(shot, srcRect, dstRect, bitmapPaint)
            } else {
                canvas.drawRect(
                    slot.x.toFloat(),
                    slot.y.toFloat(),
                    (slot.x + slot.width).toFloat(),
                    (slot.y + slot.height).toFloat(),
                    placeholderPaint
                )
                val centerX = slot.x + slot.width / 2f
                val middleY = slot.y + slot.height / 2f -
                    (placeholderTextPaint.ascent() + placeholderTextPaint.descent()) / 2f
                canvas.drawText("Shot #${i + 1}", centerX, middleY, placeholderTextPaint)
            }
        }

        // 3. Draw centered Footer (Sticker, Title, Subtitle, Date)
        val centerX = dims.canvasWidth / 2f

        if (sticker.isNotBlank()) {
            val stickerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 48f
                textAlign = Paint.Align.CENTER
            }
            val y = dims.stickerY - (stickerPaint.ascent() + stickerPaint.descent()) / 2f
            canvas.drawText(sticker, centerX, y, stickerPaint)
        }

        val resolvedTitle = title.ifBlank { PhotoboothLayout.DEFAULT_TITLE }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(theme.text)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 44f
            letterSpacing = 4f / 44f
            textAlign = Paint.Align.CENTER
        }
        val titleY = dims.titleY - (titlePaint.ascent() + titlePaint.descent()) / 2f
        canvas.drawText(resolvedTitle, centerX, titleY, titlePaint)

        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(theme.sub)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 20f
            letterSpacing = 6f / 20f
            textAlign = Paint.Align.CENTER
        }
        val subtitleY = dims.subtitleY - (subtitlePaint.ascent() + subtitlePaint.descent()) / 2f
        canvas.drawText(PhotoboothLayout.DEFAULT_SUBTITLE, centerX, subtitleY, subtitlePaint)

        if (enableDateStamp && dateText.isNotBlank()) {
            val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = FOOTER_DATE_ORANGE
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textSize = 24f
                textAlign = Paint.Align.CENTER
            }
            val dateY = dims.dateY - (datePaint.ascent() + datePaint.descent()) / 2f
            canvas.drawText(dateText, centerX, dateY, datePaint)
        }

        return bitmap
    }

    private fun currentDateText(): String {
        val cal = Calendar.getInstance()
        return DateStamp.format(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH)
        )
    }
}
