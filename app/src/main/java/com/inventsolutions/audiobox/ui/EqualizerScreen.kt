package com.inventsolutions.audiobox.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inventsolutions.audiobox.playback.PlaybackUiState
import kotlin.math.roundToInt

private val EqualizerEmerald = Color(0xFF10B981)
private val EqualizerSurface = Color(0xFF101312)
private val EqualizerTextSecondary = Color(0xFF929B96)

@Composable
fun EqualizerScreen(
    state: PlaybackUiState,
    onBack: () -> Unit,
    onEqualizerEnabled: (Boolean) -> Unit,
    onBassEnabled: (Boolean) -> Unit,
    onBassStrength: (Int) -> Unit,
    onBandLevel: (Int, Int) -> Unit,
    onPresetSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.fillMaxSize().background(Color.Black)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Column(Modifier.weight(1f)) {
                Text("SOUND", color = EqualizerEmerald, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("Equalizer", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            }
            Icon(Icons.Rounded.Equalizer, contentDescription = null, tint = EqualizerEmerald)
        }
        Spacer(Modifier.height(22.dp))

        if (!state.equalizerAvailable) {
            Card(colors = CardDefaults.cardColors(containerColor = EqualizerSurface), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(18.dp)) {
                    Text("Audio effects unavailable", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "This device or audio output does not expose a compatible equalizer for the current playback session.",
                        color = EqualizerTextSecondary, fontSize = 13.sp
                    )
                }
            }
        } else {
            Card(colors = CardDefaults.cardColors(containerColor = EqualizerSurface), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("BASS BOOST", color = Color.White, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                            Text("Give low frequencies more weight", color = EqualizerTextSecondary, fontSize = 12.sp)
                        }
                        Switch(checked = state.bassBoostEnabled, onCheckedChange = onBassEnabled)
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Bass strength", color = EqualizerTextSecondary, fontSize = 12.sp)
                        Spacer(Modifier.weight(1f))
                        Text("${(state.bassStrength / 10f).roundToInt()}%", color = EqualizerEmerald, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = state.bassStrength.toFloat(),
                        onValueChange = { onBassStrength(it.roundToInt()) },
                        valueRange = 0f..1000f,
                        enabled = state.bassBoostEnabled
                    )
                    Text("Start around 40–60% for fuller bass without overpowering vocals.", color = EqualizerTextSecondary, fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(14.dp))
            Card(colors = CardDefaults.cardColors(containerColor = EqualizerSurface), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("EQUALIZER", color = Color.White, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                            Text("Fine-tune the sound profile", color = EqualizerTextSecondary, fontSize = 12.sp)
                        }
                        Switch(checked = state.equalizerEnabled, onCheckedChange = onEqualizerEnabled)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "Custom", "Bass Booster", "Deep Bass", "Hip-Hop", "R&B",
                            "Dance", "Bass Reducer", "Flat", "Rock", "Pop",
                            "Vocal Booster", "Acoustic", "Classical", "Jazz", "Electronic", "Treble Booster"
                        ).forEach { preset ->
                            FilterChip(
                                selected = state.equalizerPreset == preset,
                                onClick = { onPresetSelected(preset) },
                                label = { Text(preset, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EqualizerEmerald.copy(alpha = 0.18f),
                                    selectedLabelColor = EqualizerEmerald,
                                    labelColor = EqualizerTextSecondary
                                )
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    state.equalizerBands.forEach { band ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(band.label, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(end = 12.dp))
                            Slider(
                                modifier = Modifier.weight(1f),
                                value = band.level.toFloat(),
                                onValueChange = { onBandLevel(band.index, it.roundToInt()) },
                                valueRange = band.minLevel.toFloat()..band.maxLevel.toFloat(),
                                enabled = state.equalizerEnabled
                            )
                            Text(
                                if (band.level >= 0) "+${band.level / 100} dB" else "${band.level / 100} dB",
                                color = EqualizerTextSecondary, fontSize = 10.sp,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                    Text(
                        "Bass profiles are first. Choose one, then fine-tune the bands below. Changes are saved automatically.",
                        color = EqualizerTextSecondary, fontSize = 11.sp
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("Effects apply to AudioBox playback and are saved on this device.", color = EqualizerTextSecondary, fontSize = 11.sp)
    }
}
