package app.sideb.player.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.sideb.player.R
import app.sideb.player.data.AudioSettings
import app.sideb.player.data.PreferencesRepository
import app.sideb.player.player.BuiltInEqPreset
import app.sideb.player.player.EqualizerHardwareInfo
import app.sideb.player.ui.components.SideBIcons
import app.sideb.player.ui.nowplaying.formatPlaybackSpeed
import app.sideb.player.ui.theme.SideBColors
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun SettingsContent(
    visibleFoldersCount: Int,
    allFoldersCount: Int,
    whitelistConfigured: Boolean,
    selectedFoldersCount: Int,
    showShortTracks: Boolean,
    isScanning: Boolean,
    audioSettings: AudioSettings,
    equalizerHardwareInfo: EqualizerHardwareInfo,
    amoledMode: Boolean,
    dynamicColorsEnabled: Boolean,
    hitmosBaseUrl: String,
    recentCount: Int,
    mostPlayedCount: Int,
    listState: LazyListState,
    onOpenFolders: () -> Unit,
    onOpenWhitelist: () -> Unit,
    onToggleShortTracks: (Boolean) -> Unit,
    onRescan: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onSetSmoothFadeEnabled: (Boolean) -> Unit,
    onSetGaplessEnabled: (Boolean) -> Unit,
    onToggleAmoledMode: (Boolean) -> Unit,
    onToggleDynamicColors: (Boolean) -> Unit,
    onOpenMirrorDialog: () -> Unit,
    onClearRecentHistory: () -> Unit,
    onClearPlayStats: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    val foldersSubtitle = if (visibleFoldersCount > 0) {
        pluralStringResource(R.plurals.folders_count, visibleFoldersCount, visibleFoldersCount)
    } else {
        stringResource(R.string.settings_folders_empty)
    }

    val whitelistSubtitle = if (whitelistConfigured) {
        stringResource(R.string.settings_whitelist_selected, selectedFoldersCount, allFoldersCount)
    } else {
        stringResource(R.string.settings_whitelist_all)
    }

    val equalizerSubtitle = if (audioSettings.equalizerEnabled && equalizerHardwareInfo.isSupported) {
        val presetLabel = BuiltInEqPreset.entries
            .firstOrNull { it.id == audioSettings.equalizerPresetId }
            ?.let { stringResource(it.labelRes) }
            ?: if (audioSettings.equalizerPresetId == AudioSettings.CUSTOM_EQ_PRESET_ID) {
                stringResource(R.string.eq_preset_custom)
            } else {
                stringResource(R.string.eq_preset_flat)
            }
        stringResource(R.string.settings_eq_on_preset, presetLabel)
    } else {
        stringResource(R.string.settings_eq_off)
    }

    val historySubtitle = if (recentCount > 0) {
        val countLabel = pluralStringResource(R.plurals.tracks_count, recentCount, recentCount)
        stringResource(R.string.settings_history_count, countLabel)
    } else {
        stringResource(R.string.settings_clear_history_empty)
    }

    val statsSubtitle = if (mostPlayedCount > 0) {
        val countLabel = pluralStringResource(R.plurals.tracks_count, mostPlayedCount, mostPlayedCount)
        stringResource(R.string.settings_stats_count, countLabel)
    } else {
        stringResource(R.string.settings_clear_stats_empty)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "section_library") {
            SettingsSection(title = stringResource(R.string.settings_section_library)) {
                SettingsActionRow(
                    icon = SideBIcons.FolderOpen,
                    title = stringResource(R.string.settings_folders_title),
                    subtitle = foldersSubtitle,
                    accentIcon = true,
                    trailing = {
                        Icon(
                            imageVector = SideBIcons.ChevronRight,
                            contentDescription = null,
                            tint = SideBColors.TextMuted,
                            modifier = Modifier.size(21.dp)
                        )
                    },
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenFolders()
                    }
                )

                SettingsDivider()

                SettingsActionRow(
                    icon = SideBIcons.Tune,
                    title = stringResource(R.string.settings_whitelist_title),
                    subtitle = whitelistSubtitle,
                    accentIcon = whitelistConfigured,
                    subtitleAccent = whitelistConfigured,
                    trailing = {
                        Icon(
                            imageVector = SideBIcons.ChevronRight,
                            contentDescription = null,
                            tint = SideBColors.TextMuted,
                            modifier = Modifier.size(21.dp)
                        )
                    },
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenWhitelist()
                    }
                )

                SettingsDivider()

                SettingsSwitchRow(
                    icon = SideBIcons.MusicNote,
                    title = stringResource(R.string.short_tracks_toggle),
                    subtitle = stringResource(R.string.settings_short_tracks_subtitle),
                    checked = showShortTracks,
                    onCheckedChange = { enabled ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleShortTracks(enabled)
                    }
                )

                SettingsDivider()

                SettingsActionRow(
                    icon = SideBIcons.Refresh,
                    title = stringResource(R.string.settings_rescan_title),
                    subtitle = if (isScanning) {
                        stringResource(R.string.settings_rescan_running)
                    } else {
                        stringResource(R.string.settings_rescan_subtitle)
                    },
                    accentIcon = isScanning,
                    enabled = !isScanning,
                    trailing = {
                        if (isScanning) {
                            CircularProgressIndicator(
                                color = SideBColors.Accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                imageVector = SideBIcons.ChevronRight,
                                contentDescription = null,
                                tint = SideBColors.TextMuted,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    },
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRescan()
                    }
                )
            }
        }

        item(key = "section_online") {
            val isCustomMirror = hitmosBaseUrl != PreferencesRepository.DEFAULT_HITMOS_BASE_URL
            SettingsSection(title = stringResource(R.string.settings_section_online)) {
                SettingsActionRow(
                    icon = SideBIcons.Globe,
                    title = stringResource(R.string.settings_mirror_title),
                    subtitle = hitmosBaseUrl,
                    accentIcon = isCustomMirror,
                    subtitleAccent = isCustomMirror,
                    trailing = {
                        Icon(
                            imageVector = SideBIcons.ChevronRight,
                            contentDescription = null,
                            tint = SideBColors.TextMuted,
                            modifier = Modifier.size(21.dp)
                        )
                    },
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenMirrorDialog()
                    }
                )
            }
        }

        item(key = "section_audio") {
            SettingsSection(title = stringResource(R.string.settings_section_audio)) {
                val eqActive = audioSettings.equalizerEnabled && equalizerHardwareInfo.isSupported
                SettingsActionRow(
                    icon = SideBIcons.Equalizer,
                    title = stringResource(R.string.equalizer_title),
                    subtitle = equalizerSubtitle,
                    accentIcon = eqActive,
                    subtitleAccent = eqActive,
                    trailing = {
                        Icon(
                            imageVector = SideBIcons.ChevronRight,
                            contentDescription = null,
                            tint = SideBColors.TextMuted,
                            modifier = Modifier.size(21.dp)
                        )
                    },
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenEqualizer()
                    }
                )

                SettingsDivider()

                PlaybackSpeedSettingsBlock(
                    playbackSpeed = audioSettings.playbackSpeed,
                    onSetPlaybackSpeed = onSetPlaybackSpeed
                )

                SettingsDivider()

                SettingsSwitchRow(
                    icon = SideBIcons.GraphicEq,
                    title = stringResource(R.string.smooth_fade_title),
                    subtitle = stringResource(R.string.smooth_fade_subtitle),
                    checked = audioSettings.smoothFadeEnabled,
                    onCheckedChange = { enabled ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetSmoothFadeEnabled(enabled)
                    }
                )

                SettingsDivider()

                SettingsSwitchRow(
                    icon = SideBIcons.LibraryMusic,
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

        item(key = "section_appearance") {
            SettingsSection(title = stringResource(R.string.appearance_section_title)) {
                SettingsSwitchRow(
                    icon = SideBIcons.Contrast,
                    title = stringResource(R.string.amoled_mode_title),
                    subtitle = stringResource(R.string.amoled_mode_subtitle),
                    checked = amoledMode,
                    onCheckedChange = { enabled ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleAmoledMode(enabled)
                    }
                )

                SettingsDivider()

                SettingsSwitchRow(
                    icon = SideBIcons.Palette,
                    title = stringResource(R.string.dynamic_colors_title),
                    subtitle = stringResource(R.string.dynamic_colors_subtitle),
                    checked = dynamicColorsEnabled,
                    onCheckedChange = { enabled ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleDynamicColors(enabled)
                    }
                )
            }
        }

        item(key = "section_history") {
            SettingsSection(title = stringResource(R.string.settings_section_history)) {
                SettingsActionRow(
                    icon = SideBIcons.History,
                    title = stringResource(R.string.settings_clear_history_title),
                    subtitle = historySubtitle,
                    enabled = recentCount > 0,
                    trailing = {
                        Icon(
                            imageVector = SideBIcons.DeleteOutline,
                            contentDescription = null,
                            tint = if (recentCount > 0) {
                                SideBColors.TextSecondary
                            } else {
                                SideBColors.TextMuted
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onClearRecentHistory()
                    }
                )

                SettingsDivider()

                SettingsActionRow(
                    icon = SideBIcons.BarChart,
                    title = stringResource(R.string.settings_clear_stats_title),
                    subtitle = statsSubtitle,
                    enabled = mostPlayedCount > 0,
                    trailing = {
                        Icon(
                            imageVector = SideBIcons.DeleteOutline,
                            contentDescription = null,
                            tint = if (mostPlayedCount > 0) {
                                SideBColors.TextSecondary
                            } else {
                                SideBColors.TextMuted
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onClearPlayStats()
                    }
                )
            }
        }
    }
}

@Composable
fun HitmosMirrorDialog(
    currentUrl: String,
    onSave: (String) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember(currentUrl) { mutableStateOf(currentUrl) }
    val trimmed = text.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SideBColors.SurfaceCard,
        titleContentColor = SideBColors.TextPrimary,
        textContentColor = SideBColors.TextSecondary,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = stringResource(R.string.settings_mirror_dialog_title),
                style = MaterialTheme.typography.headlineSmall,
                color = SideBColors.TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.settings_mirror_dialog_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SideBColors.TextSecondary
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 120) text = it },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = PreferencesRepository.DEFAULT_HITMOS_BASE_URL,
                            color = SideBColors.TextMuted
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (trimmed.isNotEmpty()) {
                                onSave(trimmed)
                            }
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = SideBColors.TextPrimary,
                        unfocusedTextColor = SideBColors.TextPrimary,
                        focusedBorderColor = SideBColors.Accent,
                        unfocusedBorderColor = SideBColors.Outline,
                        cursorColor = SideBColors.Accent,
                        focusedContainerColor = SideBColors.Background,
                        unfocusedContainerColor = SideBColors.Background
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (currentUrl != PreferencesRepository.DEFAULT_HITMOS_BASE_URL) {
                    TextButton(onClick = onReset) {
                        Text(
                            text = stringResource(R.string.action_reset),
                            color = SideBColors.Accent
                        )
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = SideBColors.TextSecondary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (trimmed.isNotEmpty()) onSave(trimmed) },
                enabled = trimmed.isNotEmpty(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SideBColors.Accent,
                    contentColor = SideBColors.OnAccent,
                    disabledContainerColor = SideBColors.SurfaceElevated,
                    disabledContentColor = SideBColors.TextMuted
                )
            ) {
                Text(
                    text = stringResource(R.string.action_save),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = SideBColors.TextSecondary,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(SideBColors.SurfaceCard)
                .border(1.dp, SideBColors.Outline, RoundedCornerShape(20.dp)),
            content = content
        )
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        color = SideBColors.Outline,
        modifier = Modifier.padding(horizontal = 14.dp)
    )
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentIcon: Boolean = false,
    subtitleAccent: Boolean = false,
    enabled: Boolean = true,
    trailing: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.55f)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (accentIcon) SideBColors.AccentDim else SideBColors.SurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (accentIcon) SideBColors.Accent else SideBColors.TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = SideBColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = if (subtitleAccent) SideBColors.Accent else SideBColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(10.dp))
        trailing()
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (checked) SideBColors.AccentDim else SideBColors.SurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) SideBColors.Accent else SideBColors.TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = SideBColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = SideBColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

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

@Composable
private fun PlaybackSpeedSettingsBlock(
    playbackSpeed: Float,
    onSetPlaybackSpeed: (Float) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val quickSpeeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
    val isNonDefault = abs(playbackSpeed - 1.0f) >= 0.01f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isNonDefault) SideBColors.AccentDim else SideBColors.SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SideBIcons.Speed,
                    contentDescription = null,
                    tint = if (isNonDefault) SideBColors.Accent else SideBColors.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = stringResource(R.string.playback_speed_label),
                style = MaterialTheme.typography.titleMedium,
                color = SideBColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isNonDefault) {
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
                        text = formatPlaybackSpeed(playbackSpeed),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = SideBColors.Accent
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Slider(
            value = playbackSpeed,
            onValueChange = { raw ->
                val snapped = ((raw * 20f).roundToInt() / 20f)
                    .coerceIn(AudioSettings.MIN_SPEED, AudioSettings.MAX_SPEED)
                if (abs(snapped - playbackSpeed) >= 0.01f) {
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

        Spacer(modifier = Modifier.height(2.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            quickSpeeds.forEach { presetSpeed ->
                val selected = abs(playbackSpeed - presetSpeed) < 0.02f
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (selected) SideBColors.AccentDim else SideBColors.Background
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
}
