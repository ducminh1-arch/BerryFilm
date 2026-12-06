package com.berryfilm.ui

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import com.berryfilm.core.DateStamp
import com.berryfilm.core.PhotoboothLayout
import com.berryfilm.core.PhotoboothLayoutType
import com.berryfilm.core.PhotoboothTheme
import com.berryfilm.core.Preset
import com.berryfilm.core.Presets
import com.berryfilm.core.ShaderParams
import com.berryfilm.data.GalleryItem
import com.berryfilm.gl.CameraRenderer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Calendar

enum class AspectRatioOption(
    val label: String,
    val ratio: Float,
    val outputWidth: Int,
    val outputHeight: Int,
    val videoWidth: Int,
    val videoHeight: Int
) {
    RATIO_4_3("4:3", 3f / 4f, 1080, 1440, 720, 960),
    RATIO_1_1("1:1", 1f, 1080, 1080, 720, 720),
    RATIO_9_16("9:16", 9f / 16f, 1080, 1920, 720, 1280);

    fun next(): AspectRatioOption = when (this) {
        RATIO_4_3 -> RATIO_1_1
        RATIO_1_1 -> RATIO_9_16
        RATIO_9_16 -> RATIO_4_3
    }
}

data class CameraUiState(
    val currentPreset: Preset = Presets.DEFAULT,
    val shaderParams: ShaderParams = ShaderParams().apply { applyPreset(Presets.DEFAULT) },
    val aspectRatio: AspectRatioOption = AspectRatioOption.RATIO_4_3,
    val isDateStampEnabled: Boolean = true,
    val dateStampText: String = "",
    val isFrontCamera: Boolean = true,
    val isVideoMode: Boolean = false,
    val isRecording: Boolean = false,
    val recordingSeconds: Int = 0,
    val fps: Int = 0,
    val sourceMode: Int = CameraRenderer.SOURCE_CAMERA,
    val isAdjustSheetOpen: Boolean = false,
    val isGallerySheetOpen: Boolean = false,
    val isPreviewSheetOpen: Boolean = false,
    val previewItem: GalleryItem? = null,
    val galleryItems: List<GalleryItem> = emptyList(),
    val isCapturingPhoto: Boolean = false,
    val isSavingMedia: Boolean = false,
    val flashTrigger: Int = 0,
    // Photobooth (Life4Cuts) State
    val isPhotoboothSheetOpen: Boolean = false,
    val pbTheme: PhotoboothTheme = PhotoboothLayout.DEFAULT_THEME,
    val pbLayout: PhotoboothLayoutType = PhotoboothLayoutType.STRIP_4,
    val pbTitle: String = PhotoboothLayout.DEFAULT_TITLE,
    val pbSticker: String = PhotoboothLayout.DEFAULT_STICKER,
    val pbShots: List<Bitmap> = emptyList(),
    val pbPreviewBitmap: Bitmap? = null,
    val pbIsShooting: Boolean = false,
    val pbCountdownText: String? = null,
    val pbIsSaving: Boolean = false
)

class CameraViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(
        CameraUiState(dateStampText = currentFormattedDate())
    )
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    fun currentFormattedDate(): String {
        val cal = Calendar.getInstance()
        return DateStamp.format(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun refreshDateStamp(): String {
        val formatted = currentFormattedDate()
        _uiState.update { it.copy(dateStampText = formatted) }
        return formatted
    }

    fun selectPreset(preset: Preset): ShaderParams {
        val updated = _uiState.value.shaderParams.copy().apply {
            applyPreset(preset)
        }
        _uiState.update {
            it.copy(
                currentPreset = preset,
                shaderParams = updated
            )
        }
        return updated
    }

    fun updateShaderParams(transform: (ShaderParams) -> Unit): ShaderParams {
        val updated = _uiState.value.shaderParams.copy().apply(transform)
        _uiState.update { it.copy(shaderParams = updated) }
        return updated
    }

    fun cycleAspectRatio(): AspectRatioOption {
        val next = _uiState.value.aspectRatio.next()
        _uiState.update { it.copy(aspectRatio = next) }
        return next
    }

    fun toggleDateStamp(): Boolean {
        val next = !_uiState.value.isDateStampEnabled
        _uiState.update {
            it.copy(
                isDateStampEnabled = next,
                dateStampText = currentFormattedDate()
            )
        }
        return next
    }

    fun setFrontCamera(isFront: Boolean) {
        _uiState.update { it.copy(isFrontCamera = isFront) }
    }

    fun toggleVideoMode(): Boolean {
        if (_uiState.value.isRecording) return _uiState.value.isVideoMode
        val next = !_uiState.value.isVideoMode
        _uiState.update { it.copy(isVideoMode = next) }
        return next
    }

    fun setRecording(recording: Boolean) {
        _uiState.update {
            it.copy(
                isRecording = recording,
                recordingSeconds = if (recording) 0 else it.recordingSeconds
            )
        }
    }

    fun setRecordingSeconds(seconds: Int) {
        _uiState.update { it.copy(recordingSeconds = seconds) }
    }

    fun triggerFlash() {
        _uiState.update { it.copy(flashTrigger = it.flashTrigger + 1) }
    }

    fun setFps(fps: Int) {
        _uiState.update { it.copy(fps = fps) }
    }

    fun setSourceMode(mode: Int) {
        _uiState.update { it.copy(sourceMode = mode) }
    }

    fun openAdjustSheet() {
        _uiState.update { it.copy(isAdjustSheetOpen = true) }
    }

    fun closeAdjustSheet() {
        _uiState.update { it.copy(isAdjustSheetOpen = false) }
    }

    fun openGallerySheet() {
        _uiState.update { it.copy(isGallerySheetOpen = true) }
    }

    fun closeGallerySheet() {
        _uiState.update { it.copy(isGallerySheetOpen = false) }
    }

    fun addGalleryItem(item: GalleryItem) {
        _uiState.update { it.copy(galleryItems = listOf(item) + it.galleryItems) }
    }

    fun openPreview(item: GalleryItem) {
        _uiState.update {
            it.copy(
                previewItem = item,
                isPreviewSheetOpen = true
            )
        }
    }

    fun closePreview() {
        _uiState.update { it.copy(isPreviewSheetOpen = false) }
    }

    fun setCapturingPhoto(capturing: Boolean) {
        _uiState.update { it.copy(isCapturingPhoto = capturing) }
    }

    fun setSavingMedia(saving: Boolean) {
        _uiState.update { it.copy(isSavingMedia = saving) }
    }

    // Photobooth mutators
    fun openPhotoboothSheet() {
        _uiState.update { it.copy(isPhotoboothSheetOpen = true) }
    }

    fun closePhotoboothSheet() {
        _uiState.update {
            it.copy(
                isPhotoboothSheetOpen = false,
                pbIsShooting = false,
                pbCountdownText = null
            )
        }
    }

    fun setPbTheme(theme: PhotoboothTheme) {
        _uiState.update { it.copy(pbTheme = theme) }
    }

    fun setPbLayout(layout: PhotoboothLayoutType) {
        _uiState.update { it.copy(pbLayout = layout) }
    }

    fun setPbTitle(title: String) {
        _uiState.update { it.copy(pbTitle = title) }
    }

    fun setPbSticker(sticker: String) {
        _uiState.update { it.copy(pbSticker = sticker) }
    }

    fun replacePbShots(shots: List<Bitmap>): List<Bitmap> {
        val old = _uiState.value.pbShots
        _uiState.update { it.copy(pbShots = shots) }
        return old
    }

    fun replacePbPreviewBitmap(bitmap: Bitmap?): Bitmap? {
        val old = _uiState.value.pbPreviewBitmap
        _uiState.update { it.copy(pbPreviewBitmap = bitmap) }
        return old
    }

    fun setPbShooting(shooting: Boolean) {
        _uiState.update { it.copy(pbIsShooting = shooting) }
    }

    fun setPbCountdown(text: String?) {
        _uiState.update { it.copy(pbCountdownText = text) }
    }

    fun setPbSaving(saving: Boolean) {
        _uiState.update { it.copy(pbIsSaving = saving) }
    }

    override fun onCleared() {
        super.onCleared()
        _uiState.value.galleryItems.forEach { item ->
            item.thumbnail?.let { bmp ->
                if (!bmp.isRecycled) bmp.recycle()
            }
        }
        _uiState.value.pbShots.forEach { bmp ->
            if (!bmp.isRecycled) bmp.recycle()
        }
        _uiState.value.pbPreviewBitmap?.let { bmp ->
            if (!bmp.isRecycled) bmp.recycle()
        }
    }
}
