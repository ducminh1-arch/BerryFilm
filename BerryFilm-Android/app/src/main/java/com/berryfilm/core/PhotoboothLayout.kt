package com.berryfilm.core

import kotlin.math.roundToInt

/**
 * Photobooth (Life4Cuts / 인생네컷) layout and composition maths.
 * Ported from reference-web/public/js/photobooth.js and Section A7.
 * Pure Kotlin — no android.* imports.
 */
data class PhotoboothTheme(
    val id: String,
    val name: String,
    val bg: String,
    val border: String,
    val text: String,
    val sub: String
)

enum class PhotoboothLayoutType {
    STRIP_4,
    GRID_2X2
}

data class IntRect(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int
) {
    val borderRect: IntRect
        get() = IntRect(x - 4, y - 4, width + 8, height + 8)
}

data class PhotoboothDimensions(
    val canvasWidth: Int,
    val canvasHeight: Int,
    val photoWidth: Int,
    val photoHeight: Int,
    val photoRects: List<IntRect>,
    val footerCenterY: Int,
    val stickerY: Int,
    val titleY: Int,
    val subtitleY: Int,
    val dateY: Int
)

object PhotoboothLayout {

    val THEME_PEACH_BERRY = PhotoboothTheme(
        id = "peach_berry",
        name = "Peach Berry",
        bg = "#ffd1dc",
        border = "#ffb3c1",
        text = "#592938",
        sub = "#8c485c"
    )

    val THEME_MINT_CLOUD = PhotoboothTheme(
        id = "mint_cloud",
        name = "Mint Cloud",
        bg = "#d8f3dc",
        border = "#b7e4c7",
        text = "#1b4332",
        sub = "#40916c"
    )

    val THEME_LAVENDER_MIST = PhotoboothTheme(
        id = "lavender_mist",
        name = "Lavender Mist",
        bg = "#e2d9f3",
        border = "#cbb2fe",
        text = "#3c2a63",
        sub = "#684d9f"
    )

    val THEME_BUTTER_VANILLA = PhotoboothTheme(
        id = "butter_vanilla",
        name = "Butter Vanilla",
        bg = "#fefae0",
        border = "#faedcd",
        text = "#5c4d28",
        sub = "#9c824a"
    )

    val THEME_MATTE_CHARCOAL = PhotoboothTheme(
        id = "matte_charcoal",
        name = "Matte Charcoal",
        bg = "#1e2022",
        border = "#2d3033",
        text = "#f0f0f0",
        sub = "#a0a5aa"
    )

    val THEME_PURE_WHITE = PhotoboothTheme(
        id = "pure_white",
        name = "Pure White",
        bg = "#ffffff",
        border = "#eef0f2",
        text = "#1e293b",
        sub = "#64748b"
    )

    val THEMES: List<PhotoboothTheme> = listOf(
        THEME_PEACH_BERRY,
        THEME_MINT_CLOUD,
        THEME_LAVENDER_MIST,
        THEME_BUTTER_VANILLA,
        THEME_MATTE_CHARCOAL,
        THEME_PURE_WHITE
    )

    val DEFAULT_THEME = THEME_PEACH_BERRY

    val STICKERS: List<String> = listOf("🍓", "🎀", "✨", "💖", "📸", "🌸")
    const val DEFAULT_STICKER = "🍓"
    const val DEFAULT_TITLE = "인생네컷"
    const val DEFAULT_SUBTITLE = "BERRYFILM STUDIO"

    fun getThemeById(id: String): PhotoboothTheme =
        THEMES.find { it.id == id } ?: DEFAULT_THEME

    /**
     * Computes a centered aspect-fill (cover) source crop rectangle so a shot of
     * size (srcWidth x srcHeight) fills (dstWidth x dstHeight) uniformly without distortion (A11.2).
     */
    fun computeCoverCropRect(
        srcWidth: Int,
        srcHeight: Int,
        dstWidth: Int,
        dstHeight: Int
    ): IntRect {
        if (srcWidth <= 0 || srcHeight <= 0 || dstWidth <= 0 || dstHeight <= 0) {
            return IntRect(0, 0, srcWidth.coerceAtLeast(1), srcHeight.coerceAtLeast(1))
        }
        val srcAspect = srcWidth.toDouble() / srcHeight.toDouble()
        val dstAspect = dstWidth.toDouble() / dstHeight.toDouble()

        return if (srcAspect > dstAspect) {
            // Source is wider than slot: keep full height, center-crop width
            val cropWidth = (srcHeight * dstAspect).roundToInt().coerceIn(1, srcWidth)
            val cropX = (srcWidth - cropWidth) / 2
            IntRect(cropX, 0, cropWidth, srcHeight)
        } else {
            // Source is taller than or equal to slot: keep full width, center-crop height
            val cropHeight = (srcWidth / dstAspect).roundToInt().coerceIn(1, srcHeight)
            val cropY = (srcHeight - cropHeight) / 2
            IntRect(0, cropY, srcWidth, cropHeight)
        }
    }

    /**
     * Calculates the exact dimensions and coordinate rectangles for the strip or grid photobooth.
     * @param targetWidth Width in pixels (900 for preview, 1200 for HD save).
     * @param layoutType STRIP_4 or GRID_2X2.
     */
    fun calculateDimensions(targetWidth: Int, layoutType: PhotoboothLayoutType): PhotoboothDimensions {
        return when (layoutType) {
            PhotoboothLayoutType.STRIP_4 -> {
                val margin = 50
                val photoGap = 35
                val photoWidth = targetWidth - margin * 2
                val photoHeight = (photoWidth * 0.72).roundToInt()
                val footerHeight = 360
                val totalHeight = margin * 2 + photoHeight * 4 + photoGap * 3 + footerHeight

                val rects = (0 until 4).map { i ->
                    val y = margin + i * (photoHeight + photoGap)
                    IntRect(margin, y, photoWidth, photoHeight)
                }

                val footerCenterY = totalHeight - (footerHeight / 2)
                PhotoboothDimensions(
                    canvasWidth = targetWidth,
                    canvasHeight = totalHeight,
                    photoWidth = photoWidth,
                    photoHeight = photoHeight,
                    photoRects = rects,
                    footerCenterY = footerCenterY,
                    stickerY = footerCenterY - 60,
                    titleY = footerCenterY - 8,
                    subtitleY = footerCenterY + 36,
                    dateY = footerCenterY + 74
                )
            }

            PhotoboothLayoutType.GRID_2X2 -> {
                val margin = 45
                val photoGap = 30
                val photoWidth = ((targetWidth - margin * 2 - photoGap) / 2.0).roundToInt()
                val photoHeight = (photoWidth * 0.78).roundToInt()
                val footerHeight = 260
                val totalHeight = margin * 2 + photoHeight * 2 + photoGap + footerHeight

                val rects = (0 until 4).map { i ->
                    val col = i % 2
                    val row = i / 2
                    val x = margin + col * (photoWidth + photoGap)
                    val y = margin + row * (photoHeight + photoGap)
                    IntRect(x, y, photoWidth, photoHeight)
                }

                val footerCenterY = totalHeight - (footerHeight / 2)
                PhotoboothDimensions(
                    canvasWidth = targetWidth,
                    canvasHeight = totalHeight,
                    photoWidth = photoWidth,
                    photoHeight = photoHeight,
                    photoRects = rects,
                    footerCenterY = footerCenterY,
                    stickerY = footerCenterY - 60,
                    titleY = footerCenterY - 8,
                    subtitleY = footerCenterY + 36,
                    dateY = footerCenterY + 74
                )
            }
        }
    }
}
