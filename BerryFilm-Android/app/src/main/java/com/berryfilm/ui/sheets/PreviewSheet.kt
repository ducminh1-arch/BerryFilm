package com.berryfilm.ui.sheets

import android.graphics.BitmapFactory
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.berryfilm.R
import com.berryfilm.data.GalleryItem
import com.berryfilm.data.MediaType
import com.berryfilm.ui.theme.BerryFilmTokens
import com.berryfilm.ui.theme.OutfitFontFamily

/**
 * Primary pink-gradient CTA button matching `.action-btn-primary` in reference-web/styles/main.css.
 */
@Composable
fun PrimaryActionButton(
    text: String,
    enabled: Boolean = true,
    solidColor: Color? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    val brush = if (solidColor != null) {
        Brush.linearGradient(colors = listOf(solidColor, solidColor))
    } else {
        Brush.linearGradient(
            colors = listOf(BerryFilmTokens.PrimaryPink, BerryFilmTokens.PrimaryPinkDark)
        )
    }
    val shadowColor = (solidColor ?: BerryFilmTokens.ShutterInner).copy(alpha = 0.35f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 10.dp,
                shape = shape,
                ambientColor = shadowColor,
                spotColor = shadowColor
            )
            .clip(shape)
            .background(brush, alpha = if (enabled) 1f else 0.6f)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 14.dp, horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = Color.White
        )
    }
}

@Composable
fun PreviewSheet(
    visible: Boolean,
    item: GalleryItem?,
    isSaving: Boolean = false,
    onDismiss: () -> Unit,
    onSaveClick: (GalleryItem) -> Unit
) {
    val previewBitmap = remember(item?.id, item?.jpegBytes) {
        val bytes = item?.jpegBytes
        if (bytes != null && bytes.isNotEmpty()) {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } else {
            item?.thumbnail
        }
    }

    BerryFilmModalOverlay(
        visible = visible && item != null,
        title = stringResource(R.string.preview_title),
        onDismiss = onDismiss
    ) {
        if (item != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF111111)),
                contentAlignment = Alignment.Center
            ) {
                if (item.type == MediaType.VIDEO && item.videoFilePath != null) {
                    VideoPlayerView(videoPath = item.videoFilePath)
                } else if (previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.preview_title),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp)
                    )
                }
            }

            val buttonText = if (item.type == MediaType.VIDEO) {
                stringResource(R.string.preview_save_video)
            } else {
                stringResource(R.string.preview_save_photo)
            }

            PrimaryActionButton(
                text = buttonText,
                enabled = !isSaving,
                onClick = { onSaveClick(item) }
            )
        }
    }
}

@Composable
private fun VideoPlayerView(videoPath: String) {
    val context = LocalContext.current
    val videoView = remember(videoPath) {
        VideoView(context).apply {
            val controller = MediaController(context)
            controller.setAnchorView(this)
            setMediaController(controller)
            setVideoPath(videoPath)
            setOnPreparedListener { mp ->
                mp.isLooping = true
                start()
            }
        }
    }

    DisposableEffect(videoPath) {
        onDispose {
            try {
                videoView.stopPlayback()
            } catch (_: Exception) {
            }
        }
    }

    AndroidView(
        factory = {
            FrameLayout(context).apply {
                addView(
                    videoView,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        Gravity.CENTER
                    )
                )
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(340.dp)
    )
}
