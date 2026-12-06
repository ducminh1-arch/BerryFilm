package com.berryfilm.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.berryfilm.core.PhotoboothLayoutType
import com.berryfilm.core.PhotoboothTheme
import com.berryfilm.core.Preset
import com.berryfilm.data.GalleryItem
import com.berryfilm.gl.CameraTextureView
import com.berryfilm.ui.CameraUiState
import com.berryfilm.ui.components.CameraHeader
import com.berryfilm.ui.components.ControlDeck
import com.berryfilm.ui.components.PresetCarousel
import com.berryfilm.ui.components.ViewfinderViewport
import com.berryfilm.ui.sheets.AdjustSheet
import com.berryfilm.ui.sheets.GallerySheet
import com.berryfilm.ui.sheets.PhotoboothSheet
import com.berryfilm.ui.sheets.PreviewSheet
import com.berryfilm.ui.theme.BerryFilmTokens

@Composable
fun CameraScreen(
    state: CameraUiState,
    glView: CameraTextureView,
    onCycleRatio: () -> Unit,
    onToggleDateStamp: () -> Unit,
    onFlipCamera: () -> Unit,
    onToggleVideoMode: () -> Unit,
    onUploadClick: () -> Unit,
    onSelectPreset: (Preset) -> Unit,
    onGalleryClick: () -> Unit,
    onShutterClick: () -> Unit,
    onPhotoboothClick: () -> Unit,
    onAdjustClick: () -> Unit,
    onDismissAdjust: () -> Unit,
    onGrainChange: (Float) -> Unit,
    onBloomChange: (Float) -> Unit,
    onVignetteChange: (Float) -> Unit,
    onExposureChange: (Float) -> Unit,
    onWarmthChange: (Float) -> Unit,
    onLightLeakTypeChange: (Int) -> Unit,
    onLightLeakIntensityChange: (Float) -> Unit,
    onDismissGallery: () -> Unit,
    onGalleryItemClick: (GalleryItem) -> Unit,
    onSaveGalleryItem: (GalleryItem) -> Unit,
    onDismissPreview: () -> Unit,
    onDismissPhotobooth: () -> Unit,
    onPbSelectTheme: (PhotoboothTheme) -> Unit,
    onPbSelectLayout: (PhotoboothLayoutType) -> Unit,
    onPbTitleChange: (String) -> Unit,
    onPbSelectSticker: (String) -> Unit,
    onPbStartSequence: () -> Unit,
    onPbSaveHd: () -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isPhone = maxWidth <= 480.dp
        val isCompactPhone = maxWidth <= 405.dp

        val outerModifier = if (isPhone) {
            Modifier
                .fillMaxSize()
                .background(BerryFilmTokens.CameraBodyPhone)
        } else {
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            BerryFilmTokens.PageGradientStart,
                            BerryFilmTokens.PageGradientMid,
                            BerryFilmTokens.PageGradientEnd
                        )
                    )
                )
        }

        Box(
            modifier = outerModifier,
            contentAlignment = Alignment.Center
        ) {
            val deviceShape = RoundedCornerShape(BerryFilmTokens.RadiusCamera)
            val cardModifier = if (isPhone) {
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 20.dp)
            } else {
                Modifier
                    .safeDrawingPadding()
                    .padding(16.dp)
                    .widthIn(max = 440.dp)
                    .fillMaxWidth()
                    .shadow(28.dp, deviceShape, ambientColor = Color(0x59BA96A6), spotColor = Color(0x59BA96A6))
                    .clip(deviceShape)
                    .background(Color.White.copy(alpha = 0.85f))
                    .border(1.5.dp, Color.White.copy(alpha = 0.95f), deviceShape)
                    .padding(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 24.dp)
            }

            Column(
                modifier = cardModifier,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Header
                CameraHeader(
                    aspectRatioLabel = state.aspectRatio.label,
                    isDateStampEnabled = state.isDateStampEnabled,
                    isVideoMode = state.isVideoMode,
                    isRecording = state.isRecording,
                    isCompactPhone = isCompactPhone,
                    onCycleRatio = onCycleRatio,
                    onToggleDateStamp = onToggleDateStamp,
                    onFlipCamera = onFlipCamera,
                    onToggleVideoMode = onToggleVideoMode,
                    onUploadClick = onUploadClick
                )

                // 2. Viewfinder with HUD & Flash overlay
                ViewfinderViewport(
                    glView = glView,
                    aspectRatio = state.aspectRatio,
                    fps = state.fps,
                    isRecording = state.isRecording,
                    recordingSeconds = state.recordingSeconds,
                    isDateStampEnabled = state.isDateStampEnabled,
                    dateStampText = state.dateStampText,
                    flashTrigger = state.flashTrigger,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )

                // 3. Preset Carousel
                PresetCarousel(
                    selectedPreset = state.currentPreset,
                    onSelectPreset = onSelectPreset
                )

                // 4. Bottom Control Deck
                ControlDeck(
                    isVideoMode = state.isVideoMode,
                    isRecording = state.isRecording,
                    onGalleryClick = onGalleryClick,
                    onShutterClick = onShutterClick,
                    onPhotoboothClick = onPhotoboothClick,
                    onAdjustClick = onAdjustClick
                )
            }

            // Adjust Modal Sheet (A4)
            AdjustSheet(
                visible = state.isAdjustSheetOpen,
                params = state.shaderParams,
                onDismiss = onDismissAdjust,
                onGrainChange = onGrainChange,
                onBloomChange = onBloomChange,
                onVignetteChange = onVignetteChange,
                onExposureChange = onExposureChange,
                onWarmthChange = onWarmthChange,
                onLightLeakTypeChange = onLightLeakTypeChange,
                onLightLeakIntensityChange = onLightLeakIntensityChange
            )

            // Life4Cuts Photobooth Modal Sheet (A7)
            PhotoboothSheet(
                visible = state.isPhotoboothSheetOpen,
                previewBitmap = state.pbPreviewBitmap,
                selectedTheme = state.pbTheme,
                selectedLayout = state.pbLayout,
                customTitle = state.pbTitle,
                selectedSticker = state.pbSticker,
                isShooting = state.pbIsShooting,
                isSaving = state.pbIsSaving,
                countdownText = state.pbCountdownText,
                onDismiss = onDismissPhotobooth,
                onSelectTheme = onPbSelectTheme,
                onSelectLayout = onPbSelectLayout,
                onTitleChange = onPbTitleChange,
                onSelectSticker = onPbSelectSticker,
                onStartSequence = onPbStartSequence,
                onSaveHdStrip = onPbSaveHd
            )

            // Gallery Modal Sheet (A6)
            GallerySheet(
                visible = state.isGallerySheetOpen,
                items = state.galleryItems,
                onDismiss = onDismissGallery,
                onItemClick = onGalleryItemClick,
                onSaveItemClick = onSaveGalleryItem
            )

            // Preview Modal Sheet (A6 - layered above Gallery)
            PreviewSheet(
                visible = state.isPreviewSheetOpen,
                item = state.previewItem,
                isSaving = state.isSavingMedia,
                onDismiss = onDismissPreview,
                onSaveClick = onSaveGalleryItem
            )
        }
    }
}
