package com.berryfilm.ui.sheets

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.berryfilm.R
import com.berryfilm.core.ShaderParams
import com.berryfilm.ui.theme.BerryFilmTokens
import com.berryfilm.ui.theme.OutfitFontFamily
import kotlin.math.roundToInt

/**
 * Shared modal container matching Section A2 & reference-web/styles/main.css.
 */
@Composable
fun BerryFilmModalOverlay(
    visible: Boolean,
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(180))
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(BerryFilmTokens.ModalOverlay)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .safeDrawingPadding()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            val maxCardHeight = maxHeight * 0.9f
            val cardShape = RoundedCornerShape(BerryFilmTokens.RadiusModal)

            AnimatedVisibility(
                visible = visible,
                enter = scaleIn(initialScale = 0.96f, animationSpec = tween(220)) + fadeIn(tween(200)),
                exit = scaleOut(targetScale = 0.96f, animationSpec = tween(160)) + fadeOut(tween(160))
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 440.dp)
                        .fillMaxWidth()
                        .heightIn(max = maxCardHeight)
                        .shadow(24.dp, cardShape)
                        .clip(cardShape)
                        .background(Color.White)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {} // Consume clicks inside card so backdrop doesn't dismiss
                        )
                        .padding(22.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = title,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            color = BerryFilmTokens.TextPrimary
                        )

                        val closeDesc = stringResource(R.string.cd_close_modal)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(BerryFilmTokens.CloseBtnBg)
                                .clickable(role = Role.Button, onClick = onDismiss)
                                .semantics { contentDescription = closeDesc }
                        ) {
                            Text(
                                text = "✕",
                                fontSize = 16.sp,
                                color = BerryFilmTokens.TextSecondary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    content()
                }
            }
        }
    }
}

@Composable
fun AdjustSheet(
    visible: Boolean,
    params: ShaderParams,
    onDismiss: () -> Unit,
    onGrainChange: (Float) -> Unit,
    onBloomChange: (Float) -> Unit,
    onVignetteChange: (Float) -> Unit,
    onExposureChange: (Float) -> Unit,
    onWarmthChange: (Float) -> Unit,
    onLightLeakTypeChange: (Int) -> Unit,
    onLightLeakIntensityChange: (Float) -> Unit
) {
    BerryFilmModalOverlay(
        visible = visible,
        title = stringResource(R.string.adjust_title),
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AdjustSliderRow(
                label = stringResource(R.string.adjust_grain_label),
                value = params.grainIntensity,
                range = 0f..0.35f,
                step = 0.01f,
                unit = "%",
                onValueChange = onGrainChange
            )

            AdjustSliderRow(
                label = stringResource(R.string.adjust_bloom_label),
                value = params.bloomIntensity,
                range = 0f..0.5f,
                step = 0.01f,
                unit = "%",
                onValueChange = onBloomChange
            )

            AdjustSliderRow(
                label = stringResource(R.string.adjust_vignette_label),
                value = params.vignetteIntensity,
                range = 0f..0.6f,
                step = 0.01f,
                unit = "%",
                onValueChange = onVignetteChange
            )

            AdjustSliderRow(
                label = stringResource(R.string.adjust_exposure_label),
                value = params.exposure,
                range = -0.3f..0.3f,
                step = 0.01f,
                unit = "",
                onValueChange = onExposureChange
            )

            AdjustSliderRow(
                label = stringResource(R.string.adjust_warmth_label),
                value = params.warmth,
                range = -0.15f..0.15f,
                step = 0.01f,
                unit = "",
                onValueChange = onWarmthChange
            )

            LightLeakTypePickerRow(
                selectedType = params.lightLeakType,
                onSelectType = onLightLeakTypeChange
            )

            AdjustSliderRow(
                label = stringResource(R.string.adjust_leak_intensity_label),
                value = params.lightLeakIntensity,
                range = 0f..0.8f,
                step = 0.02f,
                unit = "%",
                onValueChange = onLightLeakIntensityChange
            )
        }
    }
}

@Composable
private fun AdjustSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    unit: String,
    onValueChange: (Float) -> Unit
) {
    val displayText = "${(value * 100f).roundToInt()}$unit"

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
                color = BerryFilmTokens.TextPrimary
            )
            Text(
                text = displayText,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                color = BerryFilmTokens.PrimaryPink
            )
        }

        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = { raw ->
                val quantized = ((raw / step).roundToInt() * step)
                    .coerceIn(range.start, range.endInclusive)
                onValueChange(quantized)
            },
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = BerryFilmTokens.PrimaryPink,
                activeTrackColor = BerryFilmTokens.PrimaryPink,
                inactiveTrackColor = BerryFilmTokens.SliderTrackInactive
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
        )
    }
}

@Composable
private fun LightLeakTypePickerRow(
    selectedType: Int,
    onSelectType: (Int) -> Unit
) {
    val options = listOf(
        0 to stringResource(R.string.adjust_leak_type_0),
        1 to stringResource(R.string.adjust_leak_type_1),
        2 to stringResource(R.string.adjust_leak_type_2),
        3 to stringResource(R.string.adjust_leak_type_3)
    )
    LabeledDropdownRow(
        label = stringResource(R.string.adjust_leak_type_label),
        options = options,
        selectedValue = selectedType,
        onSelectValue = onSelectType
    )
}

@Composable
fun <T> LabeledDropdownRow(
    label: String,
    options: List<Pair<T, String>>,
    selectedValue: T,
    enabled: Boolean = true,
    onSelectValue: (T) -> Unit
) {
    val selectedLabel = options.firstOrNull { it.first == selectedValue }?.second ?: options.firstOrNull()?.second.orEmpty()
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.5.sp,
            color = BerryFilmTokens.TextPrimary
        )

        Box(modifier = Modifier.fillMaxWidth()) {
            val fieldShape = RoundedCornerShape(12.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(fieldShape)
                    .background(BerryFilmTokens.InputBg)
                    .border(1.dp, BerryFilmTokens.InputBorder, fieldShape)
                    .clickable(enabled = enabled, role = Role.DropdownList) { expanded = true }
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = selectedLabel,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                    color = BerryFilmTokens.TextPrimary
                )
                Text(
                    text = if (expanded) "▲" else "▼",
                    fontSize = 10.sp,
                    color = BerryFilmTokens.TextSecondary
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.background(Color.White)
            ) {
                options.forEach { (optionValue, labelText) ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = labelText,
                                fontFamily = OutfitFontFamily,
                                fontWeight = if (optionValue == selectedValue) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.5.sp,
                                color = if (optionValue == selectedValue) BerryFilmTokens.PrimaryPink else BerryFilmTokens.TextPrimary
                            )
                        },
                        onClick = {
                            onSelectValue(optionValue)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}
