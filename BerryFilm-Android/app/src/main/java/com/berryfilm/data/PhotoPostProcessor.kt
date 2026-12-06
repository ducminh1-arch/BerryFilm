package com.berryfilm.data

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import com.berryfilm.core.DateStamp
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Post-processes captured FBO Bitmaps (burning Section A6 orange retro date stamp,
 * compressing JPEG at quality 95, generating lightweight thumbnails) and decodes
 * user-picked photos with proper EXIF orientation for OpenGL upload.
 */
object PhotoPostProcessor {

    /**
     * Burns the retro orange date stamp onto the captured Bitmap in-place if enabled (Section A6).
     */
    fun burnDateStamp(bitmap: Bitmap, dateText: String) {
        if (dateText.isBlank()) return
        val canvas = Canvas(bitmap)
        val fontSize = DateStamp.computeFontSize(bitmap.width)
        val padX = DateStamp.paddingRight(bitmap.width)
        val padY = DateStamp.paddingBottom(bitmap.height)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = fontSize
            textAlign = Paint.Align.RIGHT
            color = Color.parseColor("#FF7B25")
            setShadowLayer(8f, 0f, 0f, Color.argb(217, 255, 120, 40))
        }

        val x = bitmap.width - padX
        val y = bitmap.height - padY - paint.fontMetrics.descent
        canvas.drawText(dateText, x, y, paint)
    }

    /**
     * Compresses the bitmap to JPEG bytes (default quality 95 per A6).
     */
    fun compressToJpeg(bitmap: Bitmap, quality: Int = 95): ByteArray {
        return ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            out.toByteArray()
        }
    }

    /**
     * Builds a scaled thumbnail (~360px wide) for smooth Gallery grid rendering.
     */
    fun createThumbnail(source: Bitmap, targetWidth: Int = 360): Bitmap {
        if (source.width <= targetWidth) {
            return source.copy(Bitmap.Config.ARGB_8888, false)
        }
        val aspect = source.height.toFloat() / source.width.toFloat()
        val targetHeight = max(1, (targetWidth * aspect).roundToInt())
        return Bitmap.createScaledBitmap(source, targetWidth, targetHeight, true)
    }

    /**
     * Decodes a Photo Picker Uri into an upright, software-backed ARGB_8888 Bitmap
     * suitable for GLUtils.texImage2D, capped at maxDimension = 2048 px.
     */
    fun loadPickedImage(contentResolver: ContentResolver, uri: Uri, maxDimension: Int = 2048): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(contentResolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width
                val h = info.size.height
                val maxSide = max(w, h)
                if (maxSide > maxDimension && maxSide > 0) {
                    val scale = maxDimension.toFloat() / maxSide.toFloat()
                    decoder.setTargetSize(
                        max(1, (w * scale).roundToInt()),
                        max(1, (h * scale).roundToInt())
                    )
                }
            }
        }

        // Pre-API 28 fallback: read bounds + EXIF orientation, decode with inSampleSize, apply Matrix
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        var sampleSize = 1
        val maxSide = max(boundsOpts.outWidth, boundsOpts.outHeight)
        while (maxSide / sampleSize > maxDimension) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val orientation = contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } ?: ExifInterface.ORIENTATION_NORMAL

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return decoded
        }

        val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (rotated !== decoded) decoded.recycle()
        return rotated
    }
}
