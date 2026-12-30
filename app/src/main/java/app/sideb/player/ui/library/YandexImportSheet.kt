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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.sideb.player.R
import app.sideb.player.data.ImportedTrackEntry
import app.sideb.player.ui.components.SideBIcons
import app.sideb.player.ui.theme.SideBColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YandexImportSheet(
    state: YandexImportUiState,
    onSelectSource: (MusicImportSource) -> Unit,
    onUrlChange: (String) -> Unit,
    onVkUrlChange: (String) -> Unit,
    onStartImport: () -> Unit,
    onOpenVkBrowser: () -> Unit,
    onStopImport: () -> Unit,
    onReset: () -> Unit,
    onOpenFavorites: () -> Unit,
    onSearchNotFoundTrack: (ImportedTrackEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    val clipboardManager = LocalClipboardManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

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
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(SideBColors.AccentDim),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = SideBIcons.PlaylistAdd,
                        contentDescription = null,
                        tint = SideBColors.Accent,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.music_import_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = SideBColors.TextPrimary
                    )
                    Text(
                        text = stringResource(R.string.music_import_subtitle),
                        style = MaterialTheme.typography.labelMedium,
                        color = SideBColors.TextSecondary,
                        maxLines = 2
                    )
                }
            }

            HorizontalDivider(color = SideBColors.Outline.copy(alpha = 0.7f))

            when (state.stage) {
                YandexImportStage.IDLE,
                YandexImportStage.ERROR -> {
                    ImportSourceSwitcher(
                        selected = state.selectedSource,
                        onSelect = { source ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectSource(source)
                        }
                    )

                    if (state.selectedSource == MusicImportSource.YANDEX) {
                        OutlinedTextField(
                            value = state.urlInput,
                            onValueChange = onUrlChange,
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = "https://music.yandex.ru/playlists/…",
                                    color = SideBColors.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            trailingIcon = {
                                if (state.urlInput.isNotEmpty()) {
                                    IconButton(onClick = { onUrlChange("") }) {
                                        Icon(
                                            imageVector = SideBIcons.Close,
                                            contentDescription = null,
                                            tint = SideBColors.TextSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else {
                                    TextButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            val clipText = clipboardManager.getText()?.text.orEmpty().trim()
                                            if (clipText.isNotEmpty()) {
                                                onUrlChange(clipText)
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.yandex_import_paste),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = SideBColors.Accent
                                        )
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    keyboardController?.hide()
                                    onStartImport()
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
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (state.stage == YandexImportStage.ERROR && !state.errorMessage.isNullOrBlank()) {
                            ImportErrorBanner(state.errorMessage)
                        }

                        Text(
                            text = stringResource(R.string.yandex_import_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SideBColors.TextSecondary
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        Button(
                            onClick = {
                                keyboardController?.hide()
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onStartImport()
                            },
                            enabled = state.urlInput.trim().length >= 8,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SideBColors.Accent,
                                contentColor = SideBColors.OnAccent,
                                disabledContainerColor = SideBColors.SurfaceElevated,
                                disabledContentColor = SideBColors.TextMuted
                            )
                        ) {
                            Text(
                                text = stringResource(R.string.yandex_import_action_start),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = state.vkUrlInput,
                            onValueChange = onVkUrlChange,
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.vk_import_url_placeholder),
                                    color = SideBColors.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            trailingIcon = {
                                if (state.vkUrlInput.isNotEmpty()) {
                                    IconButton(onClick = { onVkUrlChange("") }) {
                                        Icon(
                                            imageVector = SideBIcons.Close,
                                            contentDescription = null,
                                            tint = SideBColors.TextSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else {
                                    TextButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            val clipText = clipboardManager.getText()?.text.orEmpty().trim()
                                            if (clipText.isNotEmpty()) {
                                                onVkUrlChange(clipText)
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.yandex_import_paste),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = SideBColors.Accent
                                        )
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    keyboardController?.hide()
                                    onOpenVkBrowser()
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
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (state.stage == YandexImportStage.ERROR && !state.errorMessage.isNullOrBlank()) {
                            ImportErrorBanner(state.errorMessage)
                        }

                        Text(
                            text = stringResource(R.string.vk_import_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SideBColors.TextSecondary
                        )

                        Text(
                            text = stringResource(R.string.vk_import_privacy_note),
                            style = MaterialTheme.typography.labelMedium,
                            color = SideBColors.TextMuted
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        Button(
                            onClick = {
                                keyboardController?.hide()
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onOpenVkBrowser()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SideBColors.Accent,
                                contentColor = SideBColors.OnAccent
                            )
                        ) {
                            Icon(
                                imageVector = SideBIcons.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.vk_import_action_open),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                YandexImportStage.LOADING_PLAYLIST -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = SideBColors.Accent,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = stringResource(R.string.yandex_import_loading_playlist),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SideBColors.TextSecondary
                        )
                    }
                }

                YandexImportStage.MATCHING -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(SideBColors.Background)
                            .border(0.75.dp, SideBColors.Outline, RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = state.playlistTitle.ifBlank { stringResource(R.string.music_import_title) },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = SideBColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${state.processedCount} / ${state.totalTracks}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = SideBColors.Accent
                            )
                        }

                        LinearProgressIndicator(
                            progress = { state.progressFraction },
                            color = SideBColors.Accent,
                            trackColor = SideBColors.Outline,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                        )

                        if (state.currentTrackLabel.isNotBlank()) {
                            Text(
                                text = state.currentTrackLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = SideBColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        ImportStatsRow(
                            addedCount = state.totalAddedCount,
                            alreadyCount = state.alreadyFavoriteCount,
                            notFoundCount = state.notFoundTracks.size
                        )
                    }

                    Text(
                        text = stringResource(R.string.yandex_import_background_hint),
                        style = MaterialTheme.typography.labelMedium,
                        color = SideBColors.TextMuted
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onStopImport()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, Color(0xFF6B3A3E))
                        ) {
                            Text(
                                text = stringResource(R.string.yandex_import_action_stop),
                                color = Color(0xFFFFA8A8),
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Button(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SideBColors.SurfaceElevated,
                                contentColor = SideBColors.TextPrimary
                            )
                        ) {
                            Text(
                                text = stringResource(R.string.yandex_import_action_hide),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                YandexImportStage.COMPLETED -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(SideBColors.Background)
                            .border(0.75.dp, SideBColors.Outline, RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = SideBIcons.Check,
                                contentDescription = null,
                                tint = SideBColors.Accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (state.wasStoppedEarly) {
                                    stringResource(R.string.yandex_import_stopped_title, state.playlistTitle)
                                } else {
                                    stringResource(R.string.yandex_import_done_title, state.playlistTitle)
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = SideBColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        ImportStatsRow(
                            addedCount = state.totalAddedCount,
                            alreadyCount = state.alreadyFavoriteCount,
                            notFoundCount = state.notFoundTracks.size
                        )
                    }

                    if (state.notFoundTracks.isNotEmpty()) {
                        Text(
                            text = stringResource(
                                R.string.yandex_import_not_found_header,
                                state.notFoundTracks.size
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = SideBColors.TextSecondary
                        )

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(state.notFoundTracks, key = { it.id }) { entry ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(SideBColors.Background)
                                        .border(0.75.dp, SideBColors.Outline.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSearchNotFoundTrack(entry)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = SideBColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = entry.artist,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SideBColors.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = SideBIcons.Search,
                                        contentDescription = null,
                                        tint = SideBColors.Accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onReset()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = CircleShape,
                            border = BorderStroke(0.75.dp, SideBColors.Outline)
                        ) {
                            Text(
                                text = stringResource(R.string.yandex_import_action_another),
                                color = SideBColors.TextPrimary
                            )
                        }

                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenFavorites()
                            },
                            modifier = Modifier
                                .weight(1.25f)
                                .height(48.dp),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SideBColors.Accent,
                                contentColor = SideBColors.OnAccent
                            )
                        ) {
                            Text(
                                text = stringResource(R.string.yandex_import_action_open_favorites),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportSourceSwitcher(
    selected: MusicImportSource,
    onSelect: (MusicImportSource) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(SideBColors.Background)
            .border(0.75.dp, SideBColors.Outline, CircleShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ImportSourceTab(
            label = stringResource(R.string.music_import_tab_yandex),
            selected = selected == MusicImportSource.YANDEX,
            onClick = { onSelect(MusicImportSource.YANDEX) },
            modifier = Modifier.weight(1f)
        )
        ImportSourceTab(
            label = stringResource(R.string.music_import_tab_vk),
            selected = selected == MusicImportSource.VK,
            onClick = { onSelect(MusicImportSource.VK) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ImportSourceTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(CircleShape)
            .background(if (selected) SideBColors.Accent else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) SideBColors.OnAccent else SideBColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ImportErrorBanner(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF332022))
            .border(0.75.dp, Color(0xFF6B3A3E), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFFFFD0D0)
        )
    }
}

@Composable
private fun ImportStatsRow(
    addedCount: Int,
    alreadyCount: Int,
    notFoundCount: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StatPill(
            label = stringResource(R.string.yandex_import_stat_added),
            value = addedCount.toString(),
            accent = addedCount > 0,
            modifier = Modifier.weight(1f)
        )
        StatPill(
            label = stringResource(R.string.yandex_import_stat_existing),
            value = alreadyCount.toString(),
            accent = false,
            modifier = Modifier.weight(1f)
        )
        StatPill(
            label = stringResource(R.string.yandex_import_stat_not_found),
            value = notFoundCount.toString(),
            accent = false,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StatPill(
    label: String,
    value: String,
    accent: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (accent) SideBColors.AccentDim else SideBColors.SurfaceCard)
            .border(
                0.75.dp,
                if (accent) SideBColors.Accent.copy(alpha = 0.4f) else SideBColors.Outline.copy(alpha = 0.7f),
                RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (accent) SideBColors.Accent else SideBColors.TextPrimary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = SideBColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
