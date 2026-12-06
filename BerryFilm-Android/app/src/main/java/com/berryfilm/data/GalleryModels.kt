package com.berryfilm.data

import android.graphics.Bitmap

enum class MediaType {
    PHOTO,
    VIDEO
}

/**
 * In-memory session gallery entry (Section A6 & A9).
 */
data class GalleryItem(
    val id: Long,
    val type: MediaType,
    val presetId: String,
    val presetName: String,
    val jpegBytes: ByteArray? = null,
    val thumbnail: Bitmap? = null,
    val videoFilePath: String? = null,
    val durationSec: Int = 0
)
