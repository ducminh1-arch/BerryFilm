package com.berryfilm.core

/**
 * 7 colour presets for BerryFilm.
 * Ported from reference-web/public/js/lut-generator.js.
 * Pure Kotlin — no android.* imports.
 */
data class Preset(
    val id: String,
    val name: String,
    val krName: String,
    val desc: String,
    val colorTag: String,
    val grain: Float,
    val bloom: Float,
    val vignette: Float,
    val exposure: Float,
    val warmth: Float
)

object Presets {
    val BERRY_PINK = Preset(
        id = "berry_pink",
        name = "Berry Pink",
        krName = "베리 핑크",
        desc = "Tone da trắng hồng tự nhiên, highlight kem mộng mơ, bóng tím pastel nhẹ",
        colorTag = "#ffb6c1",
        grain = 0.07f,
        bloom = 0.18f,
        vignette = 0.15f,
        exposure = 0.06f,
        warmth = 0.04f
    )

    val Y2K_DIGICAM = Preset(
        id = "y2k_digicam",
        name = "Digi-Cam 2000",
        krName = "디카 2000",
        desc = "Màu máy ảnh KTS Y2K cảm biến CCD, tương phản sắc nét, bóng ngả xanh cyan",
        colorTag = "#6ee7b7",
        grain = 0.05f,
        bloom = 0.22f,
        vignette = 0.22f,
        exposure = 0.08f,
        warmth = -0.05f
    )

    val SEOUL_PASTEL = Preset(
        id = "seoul_pastel",
        name = "Seoul Mood",
        krName = "서울 무드",
        desc = "Phong cách quán cafe Seoul trong trẻo, tương phản mềm mại, màu sắc êm dịu",
        colorTag = "#c4b5fd",
        grain = 0.06f,
        bloom = 0.16f,
        vignette = 0.12f,
        exposure = 0.05f,
        warmth = 0.02f
    )

    val KODAK_GOLD = Preset(
        id = "kodak_gold",
        name = "Classic 35mm",
        krName = "필름 골드",
        desc = "Chất film nhựa 35mm hoài cổ, ánh vàng hoàng hôn ấm áp, màu film đậm đà",
        colorTag = "#fcd34d",
        grain = 0.12f,
        bloom = 0.14f,
        vignette = 0.30f,
        exposure = 0.02f,
        warmth = 0.15f
    )

    val LIFE4CUTS_BW = Preset(
        id = "life4cuts_bw",
        name = "Life4Cuts Mono",
        krName = "인생네컷 흑백",
        desc = "Đen trắng Photobooth studio Hàn Quốc, tone da sáng bừng, bóng nhung mềm",
        colorTag = "#9ca3af",
        grain = 0.09f,
        bloom = 0.20f,
        vignette = 0.25f,
        exposure = 0.05f,
        warmth = 0.00f
    )

    val SUMMER_BREEZE = Preset(
        id = "summer_breeze",
        name = "Summer Breeze",
        krName = "청량 여름",
        desc = "Tone xanh ngọc bích biển đảo Jeju, nắng trong veo rực rỡ và tươi mát",
        colorTag = "#38bdf8",
        grain = 0.06f,
        bloom = 0.15f,
        vignette = 0.18f,
        exposure = 0.07f,
        warmth = -0.04f
    )

    val NEUTRAL = Preset(
        id = "neutral",
        name = "Original Clean",
        krName = "원본",
        desc = "Màu sắc gốc không qua bộ lọc màu",
        colorTag = "#e2e8f0",
        grain = 0.00f,
        bloom = 0.00f,
        vignette = 0.00f,
        exposure = 0.00f,
        warmth = 0.00f
    )

    val ALL: List<Preset> = listOf(
        BERRY_PINK,
        Y2K_DIGICAM,
        SEOUL_PASTEL,
        KODAK_GOLD,
        LIFE4CUTS_BW,
        SUMMER_BREEZE,
        NEUTRAL
    )

    val DEFAULT: Preset = BERRY_PINK

    fun getById(id: String): Preset = ALL.find { it.id == id } ?: DEFAULT
}
