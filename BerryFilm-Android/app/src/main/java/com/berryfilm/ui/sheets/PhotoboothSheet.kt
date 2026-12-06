package com.berryfilm.ui.sheets

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berryfilm.R
import com.berryfilm.core.PhotoboothLayout
import com.berryfilm.core.PhotoboothLayoutType
import com.berryfilm.core.PhotoboothTheme
import com.berryfilm.ui.theme.BerryFilmTokens
import com.berryfilm.ui.theme.OutfitFontFamily

private val DARK_SAVE_BG = Color(0xFF2B2D42)
private val DASHED_BORDER_COLOR = Color(0xFFCED4DA)

@Composable
fun PhotoboothSheet(
    visible: Boolean,
    previewBitmap: Bitmap?,
    selectedTheme: PhotoboothTheme,
    selectedLayout: PhotoboothLayoutType,
    customTitle: String,
    selectedSticker: String,
    isShooting: Boolean,
    isSaving: Boolean,
    countdownText: String?,
    onDismiss: () -> Unit,
    onSelectTheme: (PhotoboothTheme) -> Unit,
    onSelectLayout: (PhotoboothLayoutType) -> Unit,
    onTitleChange: (String) -> Unit,
    onSelectSticker: (String) -> Unit,
    onStartSequence: () -> Unit,
    onSaveHdStrip: () -> Unit
) {
    val themeOptions = listOf(
        PhotoboothLayout.THEME_PEACH_BERRY to stringResource(R.string.pb_theme_peach_berry),
        PhotoboothLayout.THEME_MINT_CLOUD to stringResource(R.string.pb_theme_mint_cloud),
        PhotoboothLayout.THEME_LAVENDER_MIST to stringResource(R.string.pb_theme_lavender_mist),
        PhotoboothLayout.THEME_BUTTER_VANILLA to stringResource(R.string.pb_theme_butter_vanilla),
        PhotoboothLayout.THEME_MATTE_CHARCOAL to stringResource(R.string.pb_theme_matte_charcoal),
        PhotoboothLayout.THEME_PURE_WHITE to stringResource(R.string.pb_theme_pure_white)
    )

    val layoutOptions = listOf(
        PhotoboothLayoutType.STRIP_4 to stringResource(R.string.pb_layout_strip_4),
        PhotoboothLayoutType.GRID_2X2 to stringResource(R.string.pb_layout_grid_2x2)
    )

    val stickerOptions = listOf(
        "🍓" to stringResource(R.string.pb_sticker_berry),
        "🎀" to stringResource(R.string.pb_sticker_ribbon),
        "✨" to stringResource(R.string.pb_sticker_sparkles),
        "💖" to stringResource(R.string.pb_sticker_heart),
        "📸" to stringResource(R.string.pb_sticker_camera),
        "🌸" to stringResource(R.string.pb_sticker_cherry)
    )

    BerryFilmModalOverlay(
        visible = visible,
        title = stringResource(R.string.photobooth_title),
        onDismiss = onDismiss
    ) {
        // 1. Live Strip / Grid Preview Box + Countdown Badge
        val previewBoxShape = RoundedCornerShape(16.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 180.dp, max = 320.dp)
                .clip(previewBoxShape)
                .background(BerryFilmTokens.InputBg)
                .drawBehind {
                    val stroke = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                    )
                    val radiusPx = 16.dp.toPx()
                    drawRoundRect(
                        color = DASHED_BORDER_COLOR,
                        style = stroke,
                        cornerRadius = CornerRadius(radiusPx, radiusPx)
                    )
                }
                .padding(10.dp),
            contentAlignment = Alignment.Center
        ) {
            if (previewBitmap != null && !previewBitmap.isRecycled) {
                Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = stringResource(R.string.photobooth_title),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                        .shadow(6.dp, RoundedCornerShape(6.dp))
                        .clip(RoundedCornerShape(6.dp))
                )
            }

            // Centered circular countdown badge (active during countdown / capture)
            androidx.compose.animation.AnimatedVisibility(
                visible = countdownText != null,
                enter = scaleIn(
                    initialScale = 0.4f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                ) + fadeIn(),
                exit = scaleOut(targetScale = 0.6f) + fadeOut()
            ) {
                val badgeText = countdownText.orEmpty()
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(90.dp)
                        .shadow(14.dp, CircleShape, ambientColor = BerryFilmTokens.PrimaryPinkDark, spotColor = BerryFilmTokens.PrimaryPinkDark)
                        .clip(CircleShape)
                        .background(BerryFilmTokens.ShutterInner.copy(alpha = 0.92f))
                ) {
                    Text(
                        text = badgeText,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (badgeText.length > 2) 22.sp else 44.sp,
                        color = Color.White
                    )
                }
            }
        }

        // 2. Configuration Grid (Theme, Layout, Title, Sticker)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LabeledDropdownRow(
                label = stringResource(R.string.pb_theme_label),
                options = themeOptions,
                selectedValue = selectedTheme,
                onSelectValue = onSelectTheme
            )

            LabeledDropdownRow(
                label = stringResource(R.string.pb_layout_label),
                options = layoutOptions,
                selectedValue = selectedLayout,
                onSelectValue = onSelectLayout
            )

            // Title text field
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.pb_title_label),
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    color = BerryFilmTokens.TextPrimary
                )

                val fieldShape = RoundedCornerShape(12.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(fieldShape)
                        .background(BerryFilmTokens.InputBg)
                        .border(1.dp, BerryFilmTokens.InputBorder, fieldShape)
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (customTitle.isEmpty()) {
                        Text(
                            text = stringResource(R.string.pb_title_hint),
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.5.sp,
                            color = BerryFilmTokens.TextSecondary
                        )
                    }
                    BasicTextField(
                        value = customTitle,
                        onValueChange = onTitleChange,
                        singleLine = true,
                        cursorBrush = SolidColor(BerryFilmTokens.PrimaryPink),
                        textStyle = TextStyle(
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.5.sp,
                            color = BerryFilmTokens.TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            LabeledDropdownRow(
                label = stringResource(R.string.pb_sticker_label),
                options = stickerOptions,
                selectedValue = selectedSticker,
                onSelectValue = onSelectSticker
            )
        }

        // 3. Action Buttons
        PrimaryActionButton(
            text = stringResource(R.string.pb_start_btn),
            enabled = !isShooting && !isSaving,
            onClick = onStartSequence
        )

        PrimaryActionButton(
            text = stringResource(R.string.pb_download_btn),
            enabled = !isShooting && !isSaving,
            solidColor = DARK_SAVE_BG,
            onClick = onSaveHdStrip
        )
    }
}
