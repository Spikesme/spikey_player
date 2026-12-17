package com.skriptforge.spikeyplayer.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skriptforge.spikeyplayer.R
import com.skriptforge.spikeyplayer.playback.AudioEffectSettings
import com.skriptforge.spikeyplayer.playback.AudioEffectsInfo
import com.skriptforge.spikeyplayer.playback.EqPreset
import kotlin.math.roundToInt

/** Bottom Sheet "Klang": Hauptschalter, Presets, Equalizer-Bänder, Bass Boost und Virtualizer. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioEffectsSheet(
    settings: AudioEffectSettings,
    info: AudioEffectsInfo,
    onDismiss: () -> Unit,
    onSetEnabled: (Boolean) -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onSetBandLevel: (band: Int, level: Int) -> Unit,
    onSetBassBoost: (Int) -> Unit,
    onSetVirtualizer: (Int) -> Unit,
    onReset: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF1A1A1A)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.fx_title),
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Switch(checked = settings.enabled, onCheckedChange = onSetEnabled)
            }

            val sliderColors = effectSliderColors(settings.enabled)

            if (info.hasEqualizer) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EqPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = settings.presetId == preset.id,
                            onClick = { onSelectPreset(preset) },
                            label = { Text(stringResource(preset.labelRes)) },
                            colors = FilterChipDefaults.filterChipColors(
                                labelColor = Color.LightGray,
                                selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
                if (settings.presetId == null) {
                    Text(
                        stringResource(R.string.fx_preset_custom),
                        color = Color.Gray,
                        fontSize = 12.sp
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    info.bandFrequenciesHz.forEachIndexed { band, frequency ->
                        val level = settings.bandLevels.getOrElse(band) { 0 }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(R.string.fx_db, formatDb(level)),
                                color = if (settings.enabled) Color.White else Color.Gray,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                            VerticalSlider(
                                value = level.toFloat(),
                                onValueChange = { onSetBandLevel(band, it.roundToInt()) },
                                valueRange = info.minBandLevel.toFloat()..info.maxBandLevel.toFloat(),
                                colors = sliderColors,
                                modifier = Modifier.height(170.dp)
                            )
                            Text(
                                text = formatFrequency(frequency),
                                color = Color.Gray,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (info.bassBoostSupported) {
                Spacer(modifier = Modifier.height(16.dp))
                StrengthSlider(
                    label = stringResource(R.string.fx_bass_boost),
                    strength = settings.bassBoostStrength,
                    onStrengthChange = onSetBassBoost,
                    colors = sliderColors
                )
            }

            if (info.virtualizerSupported) {
                Spacer(modifier = Modifier.height(8.dp))
                StrengthSlider(
                    label = stringResource(R.string.fx_virtualizer),
                    strength = settings.virtualizerStrength,
                    onStrengthChange = onSetVirtualizer,
                    colors = sliderColors
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Headphones,
                        contentDescription = null,
                        tint = Color.Gray,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.fx_virtualizer_hint), color = Color.Gray, fontSize = 12.sp)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onReset) { Text(stringResource(R.string.fx_reset)) }
            }
        }
    }
}

@Composable
private fun StrengthSlider(
    label: String,
    strength: Int,
    onStrengthChange: (Int) -> Unit,
    colors: SliderColors
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, modifier = Modifier.weight(1f))
        Text(
            stringResource(R.string.fx_percent, strength * 100 / AudioEffectSettings.MAX_STRENGTH),
            color = Color.Gray,
            fontSize = 13.sp
        )
    }
    Slider(
        value = strength.toFloat(),
        onValueChange = { onStrengthChange(it.roundToInt()) },
        valueRange = 0f..AudioEffectSettings.MAX_STRENGTH.toFloat(),
        colors = colors
    )
}

/**
 * Compose hat keinen senkrechten Slider: ein normaler Slider wird um 270° gedreht und mit
 * vertauschten Maßen gemessen. Die Höhe des Modifiers bestimmt die Länge; unten ist das Minimum.
 */
@Composable
private fun VerticalSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    colors: SliderColors,
    modifier: Modifier = Modifier
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        colors = colors,
        modifier = modifier
            .graphicsLayer {
                rotationZ = 270f
                transformOrigin = TransformOrigin(0f, 0f)
            }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(
                    Constraints(
                        minWidth = constraints.minHeight,
                        maxWidth = constraints.maxHeight,
                        minHeight = constraints.minWidth,
                        maxHeight = constraints.maxWidth
                    )
                )
                layout(placeable.height, placeable.width) {
                    placeable.place(-placeable.width, 0)
                }
            }
    )
}

/** Bei ausgeschaltetem Klang bleiben die Regler bedienbar (schalten ihn ein), sind aber grau. */
@Composable
private fun effectSliderColors(enabled: Boolean): SliderColors {
    val active = if (enabled) MaterialTheme.colorScheme.primary else Color.Gray
    return SliderDefaults.colors(
        thumbColor = active,
        activeTrackColor = active,
        inactiveTrackColor = Color.Gray.copy(alpha = 0.3f)
    )
}

/** Millibel → "+3", "0", "−2" (ganze dB). */
private fun formatDb(levelMillibel: Int): String {
    val db = (levelMillibel / 100f).roundToInt()
    return if (db > 0) "+$db" else db.toString()
}

@Composable
private fun formatFrequency(hz: Int): String {
    if (hz < 1000) return stringResource(R.string.fx_hz, hz)
    val tenths = (hz / 100f).roundToInt()
    return if (tenths % 10 == 0) {
        stringResource(R.string.fx_khz_int, tenths / 10)
    } else {
        stringResource(R.string.fx_khz, tenths / 10f)
    }
}
