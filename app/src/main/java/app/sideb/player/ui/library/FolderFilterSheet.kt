package app.sideb.player.ui.library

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.sideb.player.R
import app.sideb.player.data.AudioFolder
import app.sideb.player.ui.components.SideBIcons
import app.sideb.player.ui.theme.SideBColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderFilterSheet(
    folders: List<AudioFolder>,
    whitelistConfigured: Boolean,
    allowedFolders: Set<String>,
    showShortTracks: Boolean,
    amoledMode: Boolean = false,
    dynamicColorsEnabled: Boolean = true,
    onToggleShortTracks: (Boolean) -> Unit,
    onToggleAmoledMode: (Boolean) -> Unit = {},
    onToggleDynamicColors: (Boolean) -> Unit = {},
    onApply: (Set<String>) -> Unit,
    onResetToAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current

    val existingPaths = remember(folders) {
        folders.map { it.path }.toSet()
    }

    var selectedPaths by remember(existingPaths, whitelistConfigured, allowedFolders) {
        mutableStateOf(
            if (whitelistConfigured) {
                allowedFolders.intersect(existingPaths)
            } else {
                existingPaths
            }
        )
    }

    val selectedTracksCount = remember(folders, selectedPaths) {
        folders.filter { it.path in selectedPaths }.sumOf { it.trackCount }
    }
    val allSelected = folders.isNotEmpty() && selectedPaths.size == folders.size
    val canSave = selectedPaths.isNotEmpty()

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
                .padding(bottom = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.folder_sheet_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = SideBColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val tracksLabel = pluralStringResource(
                        R.plurals.tracks_count,
                        selectedTracksCount,
                        selectedTracksCount
                    )
                    Text(
                        text = "Выбрано: ${selectedPaths.size} из ${folders.size} · $tracksLabel",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SideBColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (folders.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedPaths = if (allSelected) {
                                emptySet()
                            } else {
                                existingPaths
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = if (allSelected) {
                                stringResource(R.string.action_clear_all)
                            } else {
                                stringResource(R.string.action_select_all)
                            },
                            color = SideBColors.Accent,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "appearance_header") {
                    Text(
                        text = stringResource(R.string.appearance_section_title),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = SideBColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }

                item(key = "toggle_amoled") {
                    SettingsSwitchRow(
                        title = stringResource(R.string.amoled_mode_title),
                        subtitle = stringResource(R.string.amoled_mode_subtitle),
                        checked = amoledMode,
                        onCheckedChange = { enabled ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleAmoledMode(enabled)
                        }
                    )
                }

                item(key = "toggle_dynamic_colors") {
                    SettingsSwitchRow(
                        title = stringResource(R.string.dynamic_colors_title),
                        subtitle = stringResource(R.string.dynamic_colors_subtitle),
                        checked = dynamicColorsEnabled,
                        onCheckedChange = { enabled ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleDynamicColors(enabled)
                        }
                    )
                }

                item(key = "toggle_short_tracks") {
                    SettingsSwitchRow(
                        title = stringResource(R.string.short_tracks_toggle),
                        subtitle = null,
                        checked = showShortTracks,
                        onCheckedChange = { enabled ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleShortTracks(enabled)
                        }
                    )
                }

                item(key = "folders_divider") {
                    HorizontalDivider(
                        color = SideBColors.Outline,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }

                if (folders.isEmpty()) {
                    item(key = "folders_empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "На устройстве пока не найдено папок с аудио",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SideBColors.TextSecondary
                            )
                        }
                    }
                } else {
                    items(folders, key = { it.path }) { folder ->
                        val isChecked = folder.path in selectedPaths
                        FolderSelectableRow(
                            folder = folder,
                            checked = isChecked,
                            onToggle = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedPaths = if (isChecked) {
                                    selectedPaths - folder.path
                                } else {
                                    selectedPaths + folder.path
                                }
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onResetToAll()
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, SideBColors.Outline)
                ) {
                    Text(
                        text = stringResource(R.string.action_all_folders),
                        color = SideBColors.TextPrimary,
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onApply(selectedPaths)
                        onDismiss()
                    },
                    enabled = canSave,
                    modifier = Modifier
                        .weight(1.35f)
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SideBColors.Accent,
                        contentColor = SideBColors.OnAccent,
                        disabledContainerColor = SideBColors.SurfaceElevated,
                        disabledContentColor = SideBColors.TextMuted
                    )
                ) {
                    Text(
                        text = stringResource(R.string.action_save),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(SideBColors.Background)
            .border(1.dp, SideBColors.Outline, RoundedCornerShape(16.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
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
private fun FolderSelectableRow(
    folder: AudioFolder,
    checked: Boolean,
    onToggle: () -> Unit
) {
    val borderColor = if (checked) SideBColors.Accent.copy(alpha = 0.45f) else SideBColors.Outline
    val containerColor = if (checked) SideBColors.SurfaceElevated else SideBColors.Background
    val countLabel = pluralStringResource(
        R.plurals.tracks_count,
        folder.trackCount,
        folder.trackCount
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (checked) SideBColors.AccentDim else SideBColors.SurfaceCard),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (checked) SideBIcons.FolderOpen else SideBIcons.Folder,
                contentDescription = null,
                tint = if (checked) SideBColors.Accent else SideBColors.TextMuted,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = folder.displayName,
                style = MaterialTheme.typography.titleMedium,
                color = SideBColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = folder.path,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SideBColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    text = " · $countLabel",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SideBColors.TextMuted,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Checkbox(
            checked = checked,
            onCheckedChange = null,
            colors = CheckboxDefaults.colors(
                checkedColor = SideBColors.Accent,
                checkmarkColor = SideBColors.OnAccent,
                uncheckedColor = SideBColors.TextMuted
            )
        )
    }
}
