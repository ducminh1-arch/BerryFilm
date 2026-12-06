package com.berryfilm.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.berryfilm.R
import com.berryfilm.core.Preset
import com.berryfilm.core.Presets
import com.berryfilm.gl.CameraTextureView
import com.berryfilm.ui.AspectRatioOption
import com.berryfilm.ui.theme.BerryFilmTokens
import com.berryfilm.ui.theme.OutfitFontFamily

@Composable
fun CameraHeader(
    aspectRatioLabel: String,
    isDateStampEnabled: Boolean,
    isVideoMode: Boolean,
    isRecording: Boolean,
    isCompactPhone: Boolean,
    onCycleRatio: () -> Unit,
    onToggleDateStamp: () -> Unit,
    onFlipCamera: () -> Unit,
    onToggleVideoMode: () -> Unit,
    onUploadClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val btnSize = if (isCompactPhone) 35.dp else 38.dp
    val btnGap = if (isCompactPhone) 5.dp else 8.dp
    val lockedAlpha = if (isRecording) 0.35f else 1f

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Brand badge: strawberry + BerryFilm + DIGI-CAM 2000 pill
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Text(
                text = stringResource(R.string.brand_logo),
                fontSize = if (isCompactPhone) 19.sp else 21.sp
            )
            Spacer(modifier = Modifier.width(if (isCompactPhone) 4.dp else 6.dp))
            if (isCompactPhone) {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = stringResource(R.string.brand_title),
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        letterSpacing = (-0.5).sp,
                        color = BerryFilmTokens.BrandText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    ModelTagPill(compact = true)
                }
            } else {
                Text(
                    text = stringResource(R.string.brand_title),
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    letterSpacing = (-0.5).sp,
                    color = BerryFilmTokens.BrandText,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.width(6.dp))
                ModelTagPill(compact = false)
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        // Five header action buttons
        Row(
            horizontalArrangement = Arrangement.spacedBy(btnGap),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.alpha(lockedAlpha)
        ) {
            HeaderIconButton(
                width = null,
                height = btnSize,
                isActive = false,
                enabled = !isRecording,
                contentDesc = stringResource(R.string.cd_ratio_btn),
                onClick = onCycleRatio
            ) {
                Text(
                    text = aspectRatioLabel,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp,
                    color = BerryFilmTokens.TextPrimary,
                    modifier = Modifier.padding(horizontal = if (isCompactPhone) 9.dp else 12.dp)
                )
            }

            HeaderIconButton(
                width = btnSize,
                height = btnSize,
                isActive = isDateStampEnabled,
                enabled = !isRecording,
                contentDesc = stringResource(R.string.cd_date_stamp_btn),
                onClick = onToggleDateStamp
            ) {
                Text(
                    text = stringResource(R.string.date_stamp_toggle_label),
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = if (isDateStampEnabled) Color.White else BerryFilmTokens.TextPrimary
                )
            }

            HeaderIconButton(
                width = btnSize,
                height = btnSize,
                isActive = false,
                enabled = !isRecording,
                contentDesc = stringResource(R.string.cd_flip_cam_btn),
                onClick = onFlipCamera
            ) {
                Text(text = "🔄", fontSize = 15.sp)
            }

            HeaderIconButton(
                width = btnSize,
                height = btnSize,
                isActive = isVideoMode,
                enabled = !isRecording,
                contentDesc = stringResource(R.string.cd_video_mode_btn),
                onClick = onToggleVideoMode
            ) {
                Text(text = "🎥", fontSize = 15.sp)
            }

            HeaderIconButton(
                width = btnSize,
                height = btnSize,
                isActive = false,
                enabled = !isRecording,
                contentDesc = stringResource(R.string.cd_upload_btn),
                onClick = onUploadClick
            ) {
                Text(text = "📁", fontSize = 15.sp)
            }
        }
    }
}

@Composable
private fun ModelTagPill(compact: Boolean) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(BerryFilmTokens.PrimaryPink.copy(alpha = 0.12f))
            .padding(
                horizontal = if (compact) 6.dp else 7.dp,
                vertical = if (compact) 1.dp else 2.dp
            )
    ) {
        Text(
            text = stringResource(R.string.model_tag),
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (compact) 9.sp else 10.sp,
            letterSpacing = 0.5.sp,
            color = BerryFilmTokens.PrimaryPink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HeaderIconButton(
    width: Dp?,
    height: Dp,
    isActive: Boolean,
    enabled: Boolean,
    contentDesc: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.92f else 1f,
        animationSpec = tween(120),
        label = "headerBtnScale"
    )

    val shape = RoundedCornerShape(BerryFilmTokens.RadiusIconBtn)
    val bgColor = if (isActive) BerryFilmTokens.PrimaryPink else Color.White.copy(alpha = 0.8f)
    val borderColor = if (isActive) BerryFilmTokens.PrimaryPink else Color(0xCCE6DCE2)
    val shadowColor = if (isActive) BerryFilmTokens.ShutterInner.copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.08f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .scale(scale)
            .then(if (width != null) Modifier.size(width, height) else Modifier.height(height).defaultMinSize(minWidth = height))
            .shadow(elevation = if (isActive) 6.dp else 2.dp, shape = shape, ambientColor = shadowColor, spotColor = shadowColor)
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .semantics { contentDescription = contentDesc }
    ) {
        content()
    }
}

@Composable
fun ViewfinderViewport(
    glView: CameraTextureView,
    aspectRatio: AspectRatioOption,
    fps: Int,
    isRecording: Boolean,
    recordingSeconds: Int,
    isDateStampEnabled: Boolean,
    dateStampText: String,
    flashTrigger: Int,
    modifier: Modifier = Modifier
) {
    val animatedRatio by animateFloatAsState(
        targetValue = aspectRatio.ratio,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "viewfinderAspect"
    )

    val flashAlpha = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(flashTrigger) {
        if (flashTrigger > 0) {
            flashAlpha.snapTo(0.95f)
            flashAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing)
            )
        }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        // Compute largest rectangle of target portrait aspect ratio fitting safely inside available bounds
        val targetWidth: Dp
        val targetHeight: Dp
        if (maxWidth / animatedRatio <= maxHeight) {
            targetWidth = maxWidth
            targetHeight = maxWidth / animatedRatio
        } else {
            targetHeight = maxHeight
            targetWidth = maxHeight * animatedRatio
        }

        val shape = RoundedCornerShape(BerryFilmTokens.RadiusLcd)

        Box(
            modifier = Modifier
                .size(targetWidth, targetHeight)
                .shadow(14.dp, shape, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.25f))
                .clip(shape)
                .background(Color.Black)
                .border(2.dp, Color(0xFF26232B), shape)
        ) {
            // 1. Live GPU shader surface
            AndroidView(
                factory = { glView },
                modifier = Modifier.fillMaxSize()
            )

            // 2. Retro HUD overlay
            ViewfinderHudOverlay(
                fps = fps,
                isRecording = isRecording,
                recordingSeconds = recordingSeconds,
                isDateStampEnabled = isDateStampEnabled,
                dateStampText = dateStampText
            )

            // 3. Shutter Flash animation (350ms)
            if (flashAlpha.value > 0.001f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = flashAlpha.value))
                )
            }
        }
    }
}

@Composable
private fun ViewfinderHudOverlay(
    fps: Int,
    isRecording: Boolean,
    recordingSeconds: Int,
    isDateStampEnabled: Boolean,
    dateStampText: String
) {
    val infiniteTransition = rememberInfiniteTransition(label = "liveIndicatorPulse")
    val livePulseAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "liveDotAlpha"
    )
    val livePulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "liveDotScale"
    )

    val dateAlpha by animateFloatAsState(
        targetValue = if (isDateStampEnabled) 1f else 0f,
        animationSpec = tween(200),
        label = "dateStampAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        // Top HUD row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // REC 60FPS live indicator
            HudBadge {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .scale(livePulseScale)
                            .alpha(livePulseAlpha)
                            .clip(CircleShape)
                            .background(BerryFilmTokens.LiveGreen)
                    )
                    Text(
                        text = stringResource(R.string.hud_rec_live),
                        color = BerryFilmTokens.LiveGreen,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.5.sp,
                        letterSpacing = 0.5.sp
                    )
                }
            }

            // Recording timer badge (visible only while recording)
            if (isRecording) {
                val mins = (recordingSeconds / 60).toString().padStart(2, '0')
                val secs = (recordingSeconds % 60).toString().padStart(2, '0')
                HudBadge {
                    Text(
                        text = stringResource(R.string.hud_rec_timer_format, "$mins:$secs"),
                        color = BerryFilmTokens.RecLightRed,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.5.sp,
                        letterSpacing = 0.5.sp
                    )
                }
            }

            // Live FPS badge
            HudBadge {
                Text(
                    text = stringResource(R.string.hud_fps_format, fps),
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp,
                    letterSpacing = 0.5.sp
                )
            }
        }

        // Center 44x44 reticle with thin cross
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(44.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(1.5.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            )
            // Horizontal crosshair line (44 + 16 = 60dp total width)
            Box(
                modifier = Modifier
                    .width(60.dp)
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.5f))
            )
            // Vertical crosshair line (44 + 16 = 60dp total height)
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(60.dp)
                    .background(Color.White.copy(alpha = 0.5f))
            )
        }

        // Bottom HUD row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            HudBadge {
                Text(
                    text = stringResource(R.string.hud_iso),
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp,
                    letterSpacing = 0.5.sp
                )
            }

            Text(
                text = dateStampText,
                style = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.5.sp,
                    color = BerryFilmTokens.DateOrange,
                    letterSpacing = 1.5.sp,
                    shadow = Shadow(
                        color = BerryFilmTokens.DateOrange.copy(alpha = 0.85f),
                        offset = Offset.Zero,
                        blurRadius = 12f
                    )
                ),
                modifier = Modifier.alpha(dateAlpha)
            )
        }
    }
}

@Composable
private fun HudBadge(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(BerryFilmTokens.HudBadgeBg)
            .border(1.dp, BerryFilmTokens.HudBadgeBorder, shape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
fun PresetCarousel(
    selectedPreset: Preset,
    onSelectPreset: (Preset) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(Presets.ALL, key = { it.id }) { preset ->
            PresetPill(
                preset = preset,
                isSelected = preset.id == selectedPreset.id,
                onClick = { onSelectPreset(preset) }
            )
        }
    }
}

@Composable
private fun PresetPill(
    preset: Preset,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.03f else 1f,
        animationSpec = tween(220),
        label = "presetScale"
    )
    val lift by animateDpAsState(
        targetValue = if (isSelected) (-2).dp else 0.dp,
        animationSpec = tween(220),
        label = "presetLift"
    )

    val dotColor = remember(preset.colorTag) {
        try {
            Color(android.graphics.Color.parseColor(preset.colorTag))
        } catch (_: Exception) {
            Color.White
        }
    }

    val shape = RoundedCornerShape(BerryFilmTokens.RadiusPresetPill)
    val bgColor = if (isSelected) Color.White else Color.White.copy(alpha = 0.7f)
    val borderColor = if (isSelected) BerryFilmTokens.PrimaryPink else Color(0xCCDCD2DA)
    val shadowElevation = if (isSelected) 8.dp else 1.dp
    val shadowColor = if (isSelected) BerryFilmTokens.PrimaryPink.copy(alpha = 0.4f) else Color.Black.copy(alpha = 0.05f)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .offset(y = lift)
            .scale(scale)
            .shadow(shadowElevation, shape, ambientColor = shadowColor, spotColor = shadowColor)
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(dotColor)
                .border(1.5.dp, Color.White, CircleShape)
        )
        Column {
            Text(
                text = preset.name,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
                lineHeight = 14.sp,
                color = BerryFilmTokens.TextPrimary
            )
            Text(
                text = preset.krName,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 10.sp,
                color = BerryFilmTokens.TextSecondary
            )
        }
    }
}

@Composable
fun ControlDeck(
    isVideoMode: Boolean,
    isRecording: Boolean,
    onGalleryClick: () -> Unit,
    onShutterClick: () -> Unit,
    onPhotoboothClick: () -> Unit,
    onAdjustClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lockedAlpha = if (isRecording) 0.35f else 1f

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        DeckButton(
            icon = "🖼️",
            label = stringResource(R.string.deck_gallery_label),
            contentDesc = stringResource(R.string.cd_gallery_btn),
            enabled = !isRecording,
            alpha = lockedAlpha,
            onClick = onGalleryClick
        )

        ShutterButton(
            isVideoMode = isVideoMode,
            isRecording = isRecording,
            contentDesc = when {
                isRecording -> stringResource(R.string.cd_shutter_recording)
                isVideoMode -> stringResource(R.string.cd_shutter_video_armed)
                else -> stringResource(R.string.cd_shutter_photo)
            },
            onClick = onShutterClick
        )

        DeckButton(
            icon = "🎞️",
            label = stringResource(R.string.deck_4cuts_label),
            contentDesc = stringResource(R.string.cd_photobooth_btn),
            enabled = !isRecording,
            alpha = lockedAlpha,
            onClick = onPhotoboothClick
        )

        DeckButton(
            icon = "⚙️",
            label = stringResource(R.string.deck_adjust_label),
            contentDesc = stringResource(R.string.cd_adjust_btn),
            enabled = !isRecording,
            alpha = lockedAlpha,
            onClick = onAdjustClick
        )
    }
}

@Composable
private fun DeckButton(
    icon: String,
    label: String,
    contentDesc: String,
    enabled: Boolean,
    alpha: Float,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.92f else 1f,
        animationSpec = tween(120),
        label = "deckBtnScale"
    )
    val shape = RoundedCornerShape(BerryFilmTokens.RadiusDeckBtn)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .alpha(alpha)
            .scale(scale)
            .defaultMinSize(minWidth = 52.dp, minHeight = 52.dp)
            .shadow(4.dp, shape, ambientColor = Color.Black.copy(alpha = 0.08f), spotColor = Color.Black.copy(alpha = 0.08f))
            .clip(shape)
            .background(Color.White.copy(alpha = 0.85f))
            .border(1.dp, Color(0xE6E6DCE2), shape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .semantics { contentDescription = contentDesc }
    ) {
        Text(text = icon, fontSize = 17.sp)
        Text(
            text = label,
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.3.sp,
            color = BerryFilmTokens.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ShutterButton(
    isVideoMode: Boolean,
    isRecording: Boolean,
    contentDesc: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val outerScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = tween(120),
        label = "shutterOuterScale"
    )
    val innerSize by animateDpAsState(
        targetValue = when {
            isRecording -> 30.dp
            isPressed -> 44.dp
            else -> 50.dp
        },
        animationSpec = tween(150),
        label = "shutterInnerSize"
    )
    val innerCorner by animateDpAsState(
        targetValue = if (isRecording) 8.dp else 25.dp,
        animationSpec = tween(150),
        label = "shutterInnerCorner"
    )

    val outerBrush = if (isVideoMode || isRecording) {
        Brush.radialGradient(
            colors = listOf(Color.White, BerryFilmTokens.RecOuterRed, BerryFilmTokens.RecOuterDarkRed),
            center = Offset(26f, 22f)
        )
    } else {
        Brush.radialGradient(
            colors = listOf(Color.White, BerryFilmTokens.ShutterOuter, BerryFilmTokens.ShutterOuterRim),
            center = Offset(26f, 22f)
        )
    }

    val innerBrush = if (isVideoMode || isRecording) {
        Brush.linearGradient(listOf(BerryFilmTokens.RecLightRed, BerryFilmTokens.RecRed))
    } else {
        Brush.linearGradient(listOf(BerryFilmTokens.PrimaryPink, BerryFilmTokens.ShutterInner))
    }

    val shadowColor = if (isVideoMode || isRecording) {
        BerryFilmTokens.RecRed.copy(alpha = 0.45f)
    } else {
        BerryFilmTokens.ShutterInner.copy(alpha = 0.4f)
    }

    val pulseTransition = rememberInfiniteTransition(label = "recShutterPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "recPulseScale"
    )

    Box(contentAlignment = Alignment.Center) {
        if (isRecording) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .scale(pulseScale)
                    .clip(CircleShape)
                    .background(BerryFilmTokens.RecRed.copy(alpha = 0.25f))
            )
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .scale(outerScale)
                .size(76.dp)
                .shadow(12.dp, CircleShape, ambientColor = shadowColor, spotColor = shadowColor)
                .clip(CircleShape)
                .background(outerBrush)
                .border(3.5.dp, Color.White, CircleShape)
                .clickable(
                    role = Role.Button,
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                )
                .semantics { contentDescription = contentDesc }
        ) {
            Box(
                modifier = Modifier
                    .size(innerSize)
                    .shadow(6.dp, RoundedCornerShape(innerCorner), ambientColor = shadowColor, spotColor = shadowColor)
                    .clip(RoundedCornerShape(innerCorner))
                    .background(innerBrush)
            )
        }
    }
}
