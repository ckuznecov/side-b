package app.sideb.player.ui.nowplaying

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.sideb.player.R
import app.sideb.player.data.AudioSettings
import app.sideb.player.player.BuiltInEqPreset
import app.sideb.player.player.EqualizerHardwareInfo
import app.sideb.player.player.SleepTimerMode
import app.sideb.player.player.SleepTimerState
import app.sideb.player.ui.components.SideBIcons
import app.sideb.player.ui.theme.SideBColors
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(
    sleepTimer: SleepTimerState,
    onSelectMinutes: (Int) -> Unit,
    onSelectEndOfTrack: () -> Unit,
    onCancelTimer: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SideBColors.SurfaceCard,
        contentColor = SideBColors.TextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Text(
                text = stringResource(R.string.sleep_timer_title),
                style = MaterialTheme.typography.headlineSmall,
                color = SideBColors.TextPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.sleep_timer_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = SideBColors.TextSecondary
            )

            if (sleepTimer.isActive) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SideBColors.AccentDim)
                        .border(
                            1.dp,
                            SideBColors.Accent.copy(alpha = 0.45f),
                            RoundedCornerShape(16.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = SideBIcons.Bedtime,
                        contentDescription = null,
                        tint = SideBColors.Accent,
                        modifier = Modifier.size(20.dp)
                    )
                    val activeText = when {
                        sleepTimer.isFadingOut -> stringResource(R.string.sleep_timer_fading)
                        sleepTimer.mode == SleepTimerMode.END_OF_TRACK && sleepTimer.remainingMs > 0L -> {
                            "${stringResource(R.string.sleep_timer_end_of_track)} · ${formatSleepRemaining(sleepTimer.remainingMs)}"
                        }
                        sleepTimer.mode == SleepTimerMode.END_OF_TRACK -> {
                            stringResource(R.string.sleep_timer_end_of_track)
                        }
                        else -> stringResource(
                            R.string.sleep_timer_remaining,
                            formatSleepRemaining(sleepTimer.remainingMs)
                        )
                    }
                    Text(
                        text = activeText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = SideBColors.Accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = SideBColors.Outline)
            Spacer(modifier = Modifier.height(12.dp))

            val presets = listOf(
                15 to stringResource(R.string.sleep_timer_15_min),
                30 to stringResource(R.string.sleep_timer_30_min),
                45 to stringResource(R.string.sleep_timer_45_min),
                60 to stringResource(R.string.sleep_timer_60_min)
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.take(2).forEach { (minutes, label) ->
                        SleepPresetTile(
                            label = label,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectMinutes(minutes)
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.drop(2).forEach { (minutes, label) ->
                        SleepPresetTile(
                            label = label,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectMinutes(minutes)
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                val isEotSelected = sleepTimer.mode == SleepTimerMode.END_OF_TRACK
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isEotSelected) SideBColors.SurfaceElevated else SideBColors.Background)
                        .border(
                            1.dp,
                            if (isEotSelected) SideBColors.Accent.copy(alpha = 0.5f) else SideBColors.Outline,
                            RoundedCornerShape(16.dp)
                        )
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectEndOfTrack()
                            onDismiss()
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.sleep_timer_end_of_track),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (isEotSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isEotSelected) SideBColors.Accent else SideBColors.TextPrimary
                    )
                    if (isEotSelected) {
                        Icon(
                            imageVector = SideBIcons.Check,
                            contentDescription = null,
                            tint = SideBColors.Accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (sleepTimer.isActive) {
                Spacer(modifier = Modifier.height(14.dp))
                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onCancelTimer()
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color(0xFF6B3A3E))
                ) {
                    Text(
                        text = stringResource(R.string.sleep_timer_cancel),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFFFA8A8)
                    )
                }
            }
        }
    }
}

@Composable
private fun SleepPresetTile(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(SideBColors.Background)
            .border(1.dp, SideBColors.Outline, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = SideBColors.TextPrimary,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioSettingsSheet(
    audioSettings: AudioSettings,
    onSetPlaybackSpeed: (Float) -> Unit,
    onSetSmoothFadeEnabled: (Boolean) -> Unit,
    onSetGaplessEnabled: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    val quickSpeeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SideBColors.SurfaceCard,
        contentColor = SideBColors.TextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp)
        ) {
            Text(
                text = stringResource(R.string.audio_settings_title),
                style = MaterialTheme.typography.headlineSmall,
                color = SideBColors.TextPrimary
            )
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = SideBColors.Outline)
            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(SideBColors.Background)
                    .border(1.dp, SideBColors.Outline, RoundedCornerShape(18.dp))
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.playback_speed_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = SideBColors.TextPrimary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (abs(audioSettings.playbackSpeed - 1.0f) >= 0.01f) {
                            TextButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSetPlaybackSpeed(1.0f)
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.action_reset),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SideBColors.TextSecondary
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(SideBColors.AccentDim)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = formatPlaybackSpeed(audioSettings.playbackSpeed),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = SideBColors.Accent
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Slider(
                    value = audioSettings.playbackSpeed,
                    onValueChange = { raw ->
                        val snapped = ((raw * 20f).roundToInt() / 20f)
                            .coerceIn(AudioSettings.MIN_SPEED, AudioSettings.MAX_SPEED)
                        if (abs(snapped - audioSettings.playbackSpeed) >= 0.01f) {
                            onSetPlaybackSpeed(snapped)
                        }
                    },
                    valueRange = AudioSettings.MIN_SPEED..AudioSettings.MAX_SPEED,
                    steps = 29,
                    colors = SliderDefaults.colors(
                        thumbColor = SideBColors.Accent,
                        activeTrackColor = SideBColors.Accent,
                        inactiveTrackColor = SideBColors.Outline,
                        activeTickColor = Color.Transparent,
                        inactiveTickColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickSpeeds.forEach { presetSpeed ->
                        val selected = abs(audioSettings.playbackSpeed - presetSpeed) < 0.02f
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) SideBColors.AccentDim else SideBColors.SurfaceCard
                                )
                                .border(
                                    1.dp,
                                    if (selected) {
                                        SideBColors.Accent.copy(alpha = 0.5f)
                                    } else {
                                        SideBColors.Outline
                                    },
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSetPlaybackSpeed(presetSpeed)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = formatPlaybackSpeed(presetSpeed),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) SideBColors.Accent else SideBColors.TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            AudioToggleRow(
                title = stringResource(R.string.smooth_fade_title),
                subtitle = stringResource(R.string.smooth_fade_subtitle),
                checked = audioSettings.smoothFadeEnabled,
                onCheckedChange = { enabled ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSetSmoothFadeEnabled(enabled)
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            AudioToggleRow(
                title = stringResource(R.string.gapless_title),
                subtitle = stringResource(R.string.gapless_subtitle),
                checked = audioSettings.gaplessEnabled,
                onCheckedChange = { enabled ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSetGaplessEnabled(enabled)
                }
            )
        }
    }
}

@Composable
private fun AudioToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SideBColors.Background)
            .border(1.dp, SideBColors.Outline, RoundedCornerShape(16.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = SideBColors.TextPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = SideBColors.TextSecondary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = SideBColors.OnAccent,
                checkedTrackColor = SideBColors.Accent,
                uncheckedThumbColor = SideBColors.TextSecondary,
                uncheckedTrackColor = SideBColors.SurfaceElevated,
                uncheckedBorderColor = SideBColors.Outline
            )
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerSheet(
    audioSettings: AudioSettings,
    hardwareInfo: EqualizerHardwareInfo,
    onSetEnabled: (Boolean) -> Unit,
    onSelectPreset: (BuiltInEqPreset) -> Unit,
    onBandLevelChange: (Int, Int) -> Unit,
    onReset: () -> Unit,
    onOpenSystemEqualizer: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    val isCustom = audioSettings.equalizerPresetId == AudioSettings.CUSTOM_EQ_PRESET_ID

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SideBColors.SurfaceCard,
        contentColor = SideBColors.TextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.equalizer_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = SideBColors.TextPrimary
                )

                TextButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onReset()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_reset),
                        color = SideBColors.Accent,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SideBColors.Background)
                    .border(1.dp, SideBColors.Outline, RoundedCornerShape(16.dp))
                    .clickable(enabled = hardwareInfo.isSupported) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetEnabled(!audioSettings.equalizerEnabled)
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.equalizer_toggle),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (hardwareInfo.isSupported) SideBColors.TextPrimary else SideBColors.TextMuted,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Switch(
                    checked = audioSettings.equalizerEnabled && hardwareInfo.isSupported,
                    enabled = hardwareInfo.isSupported,
                    onCheckedChange = { enabled ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetEnabled(enabled)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = SideBColors.OnAccent,
                        checkedTrackColor = SideBColors.Accent,
                        uncheckedThumbColor = SideBColors.TextSecondary,
                        uncheckedTrackColor = SideBColors.SurfaceElevated,
                        uncheckedBorderColor = SideBColors.Outline
                    )
                )
            }

            if (!hardwareInfo.isSupported) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.equalizer_unsupported),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SideBColors.TextSecondary
                )
            } else {
                Spacer(modifier = Modifier.height(12.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(BuiltInEqPreset.entries, key = { it.id }) { preset ->
                        val selected = audioSettings.equalizerPresetId == preset.id
                        Box(
                            modifier = Modifier
                                .height(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) SideBColors.AccentDim else SideBColors.Background
                                )
                                .border(
                                    1.dp,
                                    if (selected) {
                                        SideBColors.Accent.copy(alpha = 0.55f)
                                    } else {
                                        SideBColors.Outline
                                    },
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectPreset(preset)
                                }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(preset.labelRes),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) SideBColors.Accent else SideBColors.TextPrimary
                            )
                        }
                    }

                    if (isCustom) {
                        item(key = "preset_custom_chip") {
                            Box(
                                modifier = Modifier
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SideBColors.AccentDim)
                                    .border(
                                        1.dp,
                                        SideBColors.Accent.copy(alpha = 0.55f),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.eq_preset_custom),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SideBColors.Accent
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                val minMb = hardwareInfo.minLevelMb.toFloat()
                val maxMb = hardwareInfo.maxLevelMb.toFloat().coerceAtLeast(minMb + 100f)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(SideBColors.Background)
                        .border(1.dp, SideBColors.Outline, RoundedCornerShape(18.dp))
                        .alpha(if (audioSettings.equalizerEnabled) 1f else 0.55f)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    hardwareInfo.bands.forEach { band ->
                        val levelMb = audioSettings.equalizerBandLevelsMb
                            .getOrElse(band.index) { 0 }
                            .coerceIn(hardwareInfo.minLevelMb, hardwareInfo.maxLevelMb)
                        val db = levelMb / 100f
                        val dbText = when {
                            abs(db) < 0.05f -> "0.0 дБ"
                            db > 0f -> String.format(Locale.ROOT, "+%.1f дБ", db)
                            else -> String.format(Locale.ROOT, "%.1f дБ", db)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = band.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = SideBColors.TextSecondary,
                                modifier = Modifier.width(62.dp),
                                maxLines = 1
                            )

                            Slider(
                                value = levelMb.toFloat(),
                                onValueChange = { raw ->
                                    val snapped = ((raw / 50f).roundToInt() * 50)
                                        .coerceIn(hardwareInfo.minLevelMb, hardwareInfo.maxLevelMb)
                                    if (snapped != levelMb) {
                                        onBandLevelChange(band.index, snapped)
                                    }
                                },
                                valueRange = minMb..maxMb,
                                colors = SliderDefaults.colors(
                                    thumbColor = SideBColors.Accent,
                                    activeTrackColor = SideBColors.Accent,
                                    inactiveTrackColor = SideBColors.Outline
                                ),
                                modifier = Modifier.weight(1f)
                            )

                            Text(
                                text = dbText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = if (abs(levelMb) > 0 && audioSettings.equalizerEnabled) {
                                    SideBColors.Accent
                                } else {
                                    SideBColors.TextMuted
                                },
                                modifier = Modifier.width(56.dp),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenSystemEqualizer()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SideBColors.SurfaceElevated,
                    contentColor = SideBColors.TextPrimary
                )
            ) {
                Icon(
                    imageVector = SideBIcons.Equalizer,
                    contentDescription = null,
                    tint = SideBColors.Accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.equalizer_system_button),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

fun formatPlaybackSpeed(speed: Float): String {
    val hundredths = (speed * 100f).roundToInt()
    return when {
        hundredths % 100 == 0 -> String.format(Locale.ROOT, "%.1fx", speed)
        hundredths % 10 == 0 -> String.format(Locale.ROOT, "%.1fx", speed)
        else -> String.format(Locale.ROOT, "%.2fx", speed)
    }
}

fun formatSleepRemaining(remainingMs: Long): String {
    if (remainingMs <= 0L) return "0:00"
    val totalSeconds = (remainingMs + 999L) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
    }
}
