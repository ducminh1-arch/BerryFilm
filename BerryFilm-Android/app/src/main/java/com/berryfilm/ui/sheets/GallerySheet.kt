package com.berryfilm.ui.sheets

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berryfilm.R
import com.berryfilm.data.GalleryItem
import com.berryfilm.data.MediaType
import com.berryfilm.ui.theme.BerryFilmTokens
import com.berryfilm.ui.theme.OutfitFontFamily

@Composable
fun GallerySheet(
    visible: Boolean,
    items: List<GalleryItem>,
    onDismiss: () -> Unit,
    onItemClick: (GalleryItem) -> Unit,
    onSaveItemClick: (GalleryItem) -> Unit
) {
    BerryFilmModalOverlay(
        visible = visible,
        title = stringResource(R.string.gallery_title),
        onDismiss = onDismiss
    ) {
        if (items.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = stringResource(R.string.gallery_empty_title),
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    color = BerryFilmTokens.TextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.gallery_empty_subtitle),
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 13.sp,
                    color = BerryFilmTokens.TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            val rows = items.chunked(2)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GalleryGridCard(
                            item = rowItems[0],
                            onClick = { onItemClick(rowItems[0]) },
                            onSaveClick = { onSaveItemClick(rowItems[0]) },
                            modifier = Modifier.weight(1f)
                        )
                        if (rowItems.size > 1) {
                            GalleryGridCard(
                                item = rowItems[1],
                                onClick = { onItemClick(rowItems[1]) },
                                onSaveClick = { onSaveItemClick(rowItems[1]) },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryGridCard(
    item: GalleryItem,
    onClick: () -> Unit,
    onSaveClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(12.dp)
    val infoLabel = if (item.type == MediaType.VIDEO) {
        val mins = (item.durationSec / 60).toString().padStart(2, '0')
        val secs = (item.durationSec % 60).toString().padStart(2, '0')
        "🎥 $mins:$secs"
    } else {
        item.presetId.uppercase()
    }
    val downloadDesc = stringResource(R.string.gallery_download)

    Box(
        modifier = modifier
            .aspectRatio(4f / 3f)
            .shadow(4.dp, cardShape, ambientColor = Color.Black.copy(alpha = 0.08f))
            .clip(cardShape)
            .background(BerryFilmTokens.CloseBtnBg)
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        item.thumbnail?.let { thumb ->
            Image(
                bitmap = thumb.asImageBitmap(),
                contentDescription = infoLabel,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (item.type == MediaType.VIDEO) {
            Text(
                text = "▶",
                fontSize = 24.sp,
                color = Color.White,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                    )
                )
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = infoLabel,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )

            Text(
                text = "💾",
                fontSize = 14.sp,
                modifier = Modifier
                    .clickable(role = Role.Button, onClick = onSaveClick)
                    .padding(start = 6.dp)
                    .semantics { contentDescription = downloadDesc }
            )
        }
    }
}
