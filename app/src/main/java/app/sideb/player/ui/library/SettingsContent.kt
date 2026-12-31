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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.sideb.player.R
import app.sideb.player.data.AudioSettings
import app.sideb.player.player.BuiltInEqPreset
import app.sideb.player.player.EqualizerHardwareInfo
import app.sideb.player.ui.components.SideBIcons
import app.sideb.player.ui.nowplaying.formatPlaybackSpeed
import app.sideb.player.ui.theme.SideBColors
import app.sideb.player.ui.theme.SideBTextStyles
import kotlin.math.abs

@Composable
fun SettingsContent(
    allFoldersCount: Int,
    whitelistConfigured: Boolean,
    selectedFoldersCount: Int,
    showShortTracks: Boolean,
    isScanning: Boolean,
    audioSettings: AudioSettings,
    equalizerHardwareInfo: EqualizerHardwareInfo,
    amoledMode: Boolean,
    dynamicColorsEnabled: Boolean,
    recentCount: Int,
    mostPlayedCount: Int,
    appVersionName: String,
    isCheckingUpdate: Boolean,
    availableUpdateVersionName: String?,
    yandexImportProgressLabel: String?,
    listState: LazyListState,
    onOpenWhitelist: () -> Unit,
    onToggleShortTracks: (Boolean) -> Unit,
    onRescan: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenPlaybackSpeed: () -> Unit,
    onSetSmoothFadeEnabled: (Boolean) -> Unit,
    onSetGaplessEnabled: (Boolean) -> Unit,
    onToggleAmoledMode: (Boolean) -> Unit,
    onToggleDynamicColors: (Boolean) -> Unit,
    onClearRecentHistory: () -> Unit,
    onClearPlayStats: () -> Unit,
    onCheckUpdates: () -> Unit,
    onOpenYandexImport: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    val whitelistSubtitle = if (whitelistConfigured) {
        stringResource(R.string.settings_whitelist_selected, selectedFoldersCount, allFoldersCount)
    } else {
        stringResource(R.string.settings_whitelist_all)
    }

    val eqActive = audioSettings.equalizerEnabled && equalizerHardwareInfo.isSupported
    val equalizerSubtitle = if (eqActive) {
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

    val speedModified = abs(audioSettings.playbackSpeed - 1.0f) >= 0.01f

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

    val hasUpdate = !availableUpdateVersionName.isNullOrBlank()
    val updateSubtitle = when {
        isCheckingUpdate -> stringResource(R.string.settings_update_checking)
        hasUpdate -> stringResource(
            R.string.settings_update_available,
            availableUpdateVersionName.orEmpty()
        )
        else -> stringResource(R.string.settings_update_version, appVersionName)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(key = "section_library") {
            SettingsSection(title = stringResource(R.string.settings_section_library_short)) {
                SettingsActionRow(
                    icon = SideBIcons.PlaylistAdd,
                    title = stringResource(R.string.music_import_title),
                    subtitle = yandexImportProgressLabel
                        ?: stringResource(R.string.music_import_settings_subtitle),
                    accentIcon = yandexImportProgressLabel != null,
                    subtitleAccent = yandexImportProgressLabel != null,
                    trailing = {
                        if (yandexImportProgressLabel != null) {
                            CircularProgressIndicator(
                                color = SideBColors.Accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(19.dp)
                            )
                        } else {
                            Icon(
                                imageVector = SideBIcons.ChevronRight,
                                contentDescription = null,
                                tint = SideBColors.TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    },
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenYandexImport()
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
                            modifier = Modifier.size(20.dp)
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
                                modifier = Modifier.size(19.dp)
                            )
                        } else {
                            Icon(
                                imageVector = SideBIcons.ChevronRight,
                                contentDescription = null,
                                tint = SideBColors.TextMuted,
                                modifier = Modifier.size(20.dp)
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

        item(key = "section_audio") {
            SettingsSection(title = stringResource(R.string.settings_section_audio)) {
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
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenEqualizer()
                    }
                )

                SettingsDivider()

                SettingsActionRow(
                    icon = SideBIcons.Speed,
                    title = stringResource(R.string.playback_speed_label),
                    subtitle = stringResource(R.string.settings_playback_speed_subtitle),
                    accentIcon = speedModified,
                    trailing = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SettingsMonoValueBadge(
                                text = formatPlaybackSpeed(audioSettings.playbackSpeed),
                                highlighted = speedModified
                            )
                            Icon(
                                imageVector = SideBIcons.ChevronRight,
                                contentDescription = null,
                                tint = SideBColors.TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    },
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenPlaybackSpeed()
                    }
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

        item(key = "section_data_app") {
            SettingsSection(title = stringResource(R.string.settings_section_data_app)) {
                SettingsActionRow(
                    icon = SideBIcons.History,
                    title = stringResource(R.string.settings_clear_history_title),
                    subtitle = historySubtitle,
                    enabled = recentCount > 0,
                    trailing = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (recentCount > 0) {
                                SettingsMonoValueBadge(
                                    text = recentCount.toString(),
                                    highlighted = false
                                )
                            }
                            Icon(
                                imageVector = SideBIcons.DeleteOutline,
                                contentDescription = null,
                                tint = if (recentCount > 0) {
                                    SideBColors.TextSecondary
                                } else {
                                    SideBColors.TextMuted
                                },
                                modifier = Modifier.size(19.dp)
                            )
                        }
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (mostPlayedCount > 0) {
                                SettingsMonoValueBadge(
                                    text = mostPlayedCount.toString(),
                                    highlighted = false
                                )
                            }
                            Icon(
                                imageVector = SideBIcons.DeleteOutline,
                                contentDescription = null,
                                tint = if (mostPlayedCount > 0) {
                                    SideBColors.TextSecondary
                                } else {
                                    SideBColors.TextMuted
                                },
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    },
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onClearPlayStats()
                    }
                )

                SettingsDivider()

                SettingsActionRow(
                    icon = SideBIcons.Download,
                    title = stringResource(R.string.settings_check_updates_title),
                    subtitle = updateSubtitle,
                    accentIcon = hasUpdate || isCheckingUpdate,
                    subtitleAccent = hasUpdate,
                    enabled = !isCheckingUpdate,
                    trailing = {
                        if (isCheckingUpdate) {
                            CircularProgressIndicator(
                                color = SideBColors.Accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(19.dp)
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SettingsMonoValueBadge(
                                    text = if (hasUpdate) {
                                        "v${availableUpdateVersionName.orEmpty()}"
                                    } else {
                                        "v$appVersionName"
                                    },
                                    highlighted = hasUpdate
                                )
                                Icon(
                                    imageVector = SideBIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = SideBColors.TextMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    },
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCheckUpdates()
                    }
                )
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardShape = RoundedCornerShape(16.dp)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title.uppercase(),
            style = SideBTextStyles.monoBadge,
            color = SideBColors.TextMuted,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(SideBColors.SurfaceCard)
                .border(0.75.dp, SideBColors.Outline.copy(alpha = 0.5f), cardShape),
            content = content
        )
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        thickness = 0.5.dp,
        color = SideBColors.Outline.copy(alpha = 0.55f),
        modifier = Modifier.padding(horizontal = 14.dp)
    )
}

@Composable
private fun SettingsMonoValueBadge(
    text: String,
    highlighted: Boolean
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (highlighted) SideBColors.AccentDim else SideBColors.SurfaceElevated)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = SideBTextStyles.monoTime,
            fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
            color = if (highlighted) SideBColors.Accent else SideBColors.TextSecondary,
            maxLines = 1
        )
    }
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
            .heightIn(min = 60.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.5f)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (accentIcon) SideBColors.AccentDim else SideBColors.SurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (accentIcon) SideBColors.Accent else SideBColors.TextSecondary,
                modifier = Modifier.size(19.dp)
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
            .heightIn(min = 60.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (checked) SideBColors.AccentDim else SideBColors.SurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) SideBColors.Accent else SideBColors.TextSecondary,
                modifier = Modifier.size(19.dp)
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
                uncheckedTrackColor = SideBColors.SurfaceRecessed,
                uncheckedBorderColor = SideBColors.Outline
            )
        )
    }
}
