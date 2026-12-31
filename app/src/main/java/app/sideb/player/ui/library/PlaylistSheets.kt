package app.sideb.player.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.sideb.player.R
import app.sideb.player.data.PlaylistSummary
import app.sideb.player.data.Track
import app.sideb.player.data.formatDuration
import app.sideb.player.ui.components.PlaylistArtMosaic
import app.sideb.player.ui.components.SideBIcons
import app.sideb.player.ui.components.TrackArtworkImage
import app.sideb.player.ui.theme.SideBColors
import app.sideb.player.ui.theme.SideBTextStyles
import coil.ImageLoader

@Composable
fun PlaylistNameDialog(
    title: String,
    confirmLabel: String,
    initialName: String = "",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    val focusRequester = remember { FocusRequester() }
    val trimmed = name.trim()

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SideBColors.SurfaceCard,
        titleContentColor = SideBColors.TextPrimary,
        textContentColor = SideBColors.TextSecondary,
        shape = RoundedCornerShape(18.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = SideBColors.TextPrimary
            )
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 60) name = it },
                singleLine = true,
                placeholder = {
                    Text(
                        text = stringResource(R.string.playlist_name_hint),
                        color = SideBColors.TextMuted
                    )
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (trimmed.isNotEmpty()) {
                            onConfirm(trimmed)
                        }
                    }
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = SideBColors.TextPrimary,
                    unfocusedTextColor = SideBColors.TextPrimary,
                    focusedBorderColor = SideBColors.Accent,
                    unfocusedBorderColor = SideBColors.Outline.copy(alpha = 0.7f),
                    cursorColor = SideBColors.Accent,
                    focusedContainerColor = SideBColors.SurfaceRecessed,
                    unfocusedContainerColor = SideBColors.SurfaceRecessed
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    color = SideBColors.TextSecondary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (trimmed.isNotEmpty()) onConfirm(trimmed) },
                enabled = trimmed.isNotEmpty(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SideBColors.Accent,
                    contentColor = SideBColors.OnAccent,
                    disabledContainerColor = SideBColors.SurfaceElevated,
                    disabledContentColor = SideBColors.TextMuted
                )
            ) {
                Text(
                    text = confirmLabel,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )
}

@Composable
fun DeletePlaylistDialog(
    playlistName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SideBColors.SurfaceCard,
        shape = RoundedCornerShape(18.dp),
        title = {
            Text(
                text = stringResource(R.string.playlist_delete_title),
                style = MaterialTheme.typography.headlineSmall,
                color = SideBColors.TextPrimary
            )
        },
        text = {
            Text(
                text = stringResource(R.string.playlist_delete_message, playlistName),
                style = MaterialTheme.typography.bodyMedium,
                color = SideBColors.TextSecondary
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    color = SideBColors.TextSecondary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SideBColors.ErrorAction,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = stringResource(R.string.action_delete),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    trackTitle: String,
    trackKey: String,
    playlists: List<PlaylistSummary>,
    imageLoader: ImageLoader,
    onTogglePlaylist: (PlaylistSummary) -> Unit,
    onCreateNewPlaylist: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SideBColors.SurfaceCard,
        contentColor = SideBColors.TextPrimary,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Text(
                text = stringResource(R.string.playlist_add_to_title),
                style = MaterialTheme.typography.headlineSmall,
                color = SideBColors.TextPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = trackTitle,
                style = MaterialTheme.typography.bodyMedium,
                color = SideBColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(thickness = 0.5.dp, color = SideBColors.Outline.copy(alpha = 0.65f))
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SideBColors.AccentDim)
                    .border(
                        0.75.dp,
                        SideBColors.Accent.copy(alpha = 0.4f),
                        RoundedCornerShape(12.dp)
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCreateNewPlaylist()
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(SideBColors.Accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = SideBIcons.Add,
                        contentDescription = null,
                        tint = SideBColors.OnAccent,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.playlist_create_new),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = SideBColors.Accent
                )
            }

            if (playlists.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(playlists, key = { it.id }) { summary ->
                        val isInPlaylist = trackKey in summary.playlist.trackKeys
                        val countLabel = pluralStringResource(
                            R.plurals.tracks_count,
                            summary.trackCount,
                            summary.trackCount
                        )
                        val rowShape = RoundedCornerShape(12.dp)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 58.dp)
                                .clip(rowShape)
                                .background(
                                    if (isInPlaylist) SideBColors.SurfaceElevated else SideBColors.SurfaceRecessed
                                )
                                .border(
                                    0.75.dp,
                                    if (isInPlaylist) {
                                        SideBColors.Accent.copy(alpha = 0.45f)
                                    } else {
                                        SideBColors.Outline.copy(alpha = 0.45f)
                                    },
                                    rowShape
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onTogglePlaylist(summary)
                                }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlaylistArtMosaic(
                                tracks = summary.tracks,
                                imageLoader = imageLoader,
                                modifier = Modifier.size(42.dp),
                                cornerRadius = 9.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = summary.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SideBColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = countLabel,
                                    style = SideBTextStyles.monoTime,
                                    color = SideBColors.TextSecondary
                                )
                            }
                            Checkbox(
                                checked = isInPlaylist,
                                onCheckedChange = null,
                                colors = CheckboxDefaults.colors(
                                    checkedColor = SideBColors.Accent,
                                    checkmarkColor = SideBColors.OnAccent,
                                    uncheckedColor = SideBColors.TextMuted
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistActionsSheet(
    summary: PlaylistSummary,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    val countLabel = pluralStringResource(
        R.plurals.tracks_count,
        summary.trackCount,
        summary.trackCount
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SideBColors.SurfaceCard,
        contentColor = SideBColors.TextPrimary,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SideBColors.SurfaceRecessed)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text(
                    text = summary.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = SideBColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = countLabel,
                    style = SideBTextStyles.monoTime,
                    color = SideBColors.TextSecondary
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(thickness = 0.5.dp, color = SideBColors.Outline.copy(alpha = 0.65f))
            Spacer(modifier = Modifier.height(6.dp))

            if (summary.tracks.isNotEmpty()) {
                SheetActionRow(
                    icon = SideBIcons.PlayArrow,
                    label = stringResource(R.string.action_play_all),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPlay()
                    }
                )
            }
            if (summary.tracks.size >= 2) {
                SheetActionRow(
                    icon = SideBIcons.Shuffle,
                    label = stringResource(R.string.action_shuffle),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onShuffle()
                    }
                )
            }
            SheetActionRow(
                icon = SideBIcons.Edit,
                label = stringResource(R.string.action_rename),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onRename()
                }
            )
            SheetActionRow(
                icon = SideBIcons.DeleteOutline,
                label = stringResource(R.string.action_delete),
                tint = SideBColors.Error,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDelete()
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTracksPickerSheet(
    playlistName: String,
    existingTrackKeys: Set<String>,
    allTracks: List<Track>,
    imageLoader: ImageLoader,
    onAddTracks: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current

    val availableTracks = remember(allTracks, existingTrackKeys) {
        allTracks.filterNot { it.stableKey in existingTrackKeys }
    }
    var filterQuery by remember { mutableStateOf("") }
    var selectedKeys by remember { mutableStateOf(emptySet<String>()) }

    val filteredTracks = remember(availableTracks, filterQuery) {
        val q = filterQuery.trim()
        if (q.isEmpty()) {
            availableTracks
        } else {
            availableTracks.filter { track ->
                track.title.contains(q, ignoreCase = true) ||
                    track.artist.contains(q, ignoreCase = true) ||
                    track.album.contains(q, ignoreCase = true)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SideBColors.SurfaceCard,
        contentColor = SideBColors.TextPrimary,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 18.dp)
        ) {
            Text(
                text = stringResource(R.string.playlist_add_tracks_title),
                style = MaterialTheme.typography.headlineSmall,
                color = SideBColors.TextPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = playlistName,
                style = MaterialTheme.typography.bodyMedium,
                color = SideBColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (availableTracks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.playlist_all_tracks_added),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SideBColors.TextSecondary
                    )
                }
            } else {
                OutlinedTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.playlist_add_tracks_search_hint),
                            color = SideBColors.TextMuted
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = SideBIcons.Search,
                            contentDescription = null,
                            tint = SideBColors.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = SideBColors.TextPrimary,
                        unfocusedTextColor = SideBColors.TextPrimary,
                        focusedBorderColor = SideBColors.Accent,
                        unfocusedBorderColor = SideBColors.Outline.copy(alpha = 0.65f),
                        cursorColor = SideBColors.Accent,
                        focusedContainerColor = SideBColors.SurfaceRecessed,
                        unfocusedContainerColor = SideBColors.SurfaceRecessed
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredTracks, key = { it.id }) { track ->
                        val isSelected = track.stableKey in selectedKeys
                        val rowShape = RoundedCornerShape(12.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(rowShape)
                                .background(
                                    if (isSelected) SideBColors.SurfaceElevated else SideBColors.SurfaceRecessed
                                )
                                .border(
                                    0.75.dp,
                                    if (isSelected) {
                                        SideBColors.Accent.copy(alpha = 0.45f)
                                    } else {
                                        SideBColors.Outline.copy(alpha = 0.4f)
                                    },
                                    rowShape
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedKeys = if (isSelected) {
                                        selectedKeys - track.stableKey
                                    } else {
                                        selectedKeys + track.stableKey
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlaylistThumbnail(
                                previewTrack = track,
                                imageLoader = imageLoader,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SideBColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = track.artist,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SideBColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (track.durationMs > 0L) {
                                        Text(
                                            text = " · ",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = SideBColors.TextMuted
                                        )
                                        Text(
                                            text = formatDuration(track.durationMs),
                                            style = SideBTextStyles.monoTime,
                                            color = SideBColors.TextMuted
                                        )
                                    }
                                }
                            }
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = null,
                                colors = CheckboxDefaults.colors(
                                    checkedColor = SideBColors.Accent,
                                    checkmarkColor = SideBColors.OnAccent,
                                    uncheckedColor = SideBColors.TextMuted
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val orderedKeys = availableTracks
                            .map { it.stableKey }
                            .filter { it in selectedKeys }
                        onAddTracks(orderedKeys)
                        onDismiss()
                    },
                    enabled = selectedKeys.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SideBColors.Accent,
                        contentColor = SideBColors.OnAccent,
                        disabledContainerColor = SideBColors.SurfaceElevated,
                        disabledContentColor = SideBColors.TextMuted
                    )
                ) {
                    Text(
                        text = if (selectedKeys.isEmpty()) {
                            stringResource(R.string.action_add_tracks)
                        } else {
                            stringResource(R.string.playlist_add_selected, selectedKeys.size)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun PlaylistThumbnail(
    previewTrack: Track?,
    imageLoader: ImageLoader,
    modifier: Modifier = Modifier
) {
    val thumbShape = RoundedCornerShape(9.dp)
    Box(
        modifier = modifier
            .clip(thumbShape)
            .background(SideBColors.SurfaceElevated)
            .border(0.5.dp, SideBColors.Outline.copy(alpha = 0.55f), thumbShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = SideBIcons.PlaylistPlay,
            contentDescription = null,
            tint = SideBColors.Accent,
            modifier = Modifier.size(19.dp)
        )
        if (previewTrack != null) {
            TrackArtworkImage(
                track = previewTrack,
                imageLoader = imageLoader,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    tint: Color = SideBColors.TextPrimary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (tint == SideBColors.TextPrimary) SideBColors.TextSecondary else tint,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = tint
        )
    }
}
