package app.sideb.player.ui.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.sideb.player.R
import app.sideb.player.data.MusicSourceMode
import app.sideb.player.data.OnlineTrack
import app.sideb.player.data.Track
import app.sideb.player.data.TrackDownloader
import app.sideb.player.data.TrackSortOption
import app.sideb.player.data.formatDuration
import app.sideb.player.data.normalizeTrackMatchKey
import app.sideb.player.player.PlaybackUiState
import app.sideb.player.ui.components.AnimatedEqIndicator
import app.sideb.player.ui.components.ShimmerBox
import app.sideb.player.ui.components.SideBIcons
import app.sideb.player.ui.theme.SideBColors
import app.sideb.player.ui.theme.SideBTextStyles
import coil.ImageLoader
import coil.compose.AsyncImage
import java.util.Locale

enum class MusicSubSection {
    ALL,
    FAVORITES,
    PLAYLISTS,
    FOLDERS
}

@Composable
fun MusicSourceSwitcher(
    selectedSource: MusicSourceMode,
    onSelectSource: (MusicSourceMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(SideBColors.SurfaceRecessed)
            .border(0.75.dp, SideBColors.Outline.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        SourceSegmentButton(
            label = stringResource(R.string.source_phone),
            icon = SideBIcons.PhoneDevice,
            selected = selectedSource == MusicSourceMode.PHONE,
            onClick = {
                if (selectedSource != MusicSourceMode.PHONE) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectSource(MusicSourceMode.PHONE)
                }
            },
            modifier = Modifier.weight(1f)
        )

        SourceSegmentButton(
            label = stringResource(R.string.source_online),
            icon = SideBIcons.Globe,
            selected = selectedSource == MusicSourceMode.ONLINE,
            onClick = {
                if (selectedSource != MusicSourceMode.ONLINE) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectSource(MusicSourceMode.ONLINE)
                }
            },
            modifier = Modifier.weight(1f)
        )

        SourceSegmentButton(
            label = stringResource(R.string.source_both),
            icon = SideBIcons.AllSources,
            selected = selectedSource == MusicSourceMode.BOTH,
            onClick = {
                if (selectedSource != MusicSourceMode.BOTH) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectSource(MusicSourceMode.BOTH)
                }
            },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SourceSegmentButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) SideBColors.Accent else Color.Transparent,
        animationSpec = tween(durationMillis = 180),
        label = "source_segment_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) SideBColors.OnAccent else SideBColors.TextSecondary,
        animationSpec = tween(durationMillis = 180),
        label = "source_segment_fg"
    )

    Row(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private data class SubSectionChipSpec(
    val section: MusicSubSection,
    val labelRes: Int,
    val count: Int
)

@Composable
fun MusicSubSectionStrip(
    selectedSection: MusicSubSection,
    includeFolders: Boolean,
    allTracksCount: Int,
    favoritesCount: Int,
    playlistsCount: Int,
    foldersCount: Int,
    onSelectSection: (MusicSubSection) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val chips = remember(includeFolders, allTracksCount, favoritesCount, playlistsCount, foldersCount) {
        buildList {
            add(SubSectionChipSpec(MusicSubSection.ALL, R.string.music_section_all, allTracksCount))
            add(SubSectionChipSpec(MusicSubSection.FAVORITES, R.string.music_section_favorites, favoritesCount))
            add(SubSectionChipSpec(MusicSubSection.PLAYLISTS, R.string.music_section_playlists, playlistsCount))
            if (includeFolders) {
                add(SubSectionChipSpec(MusicSubSection.FOLDERS, R.string.music_section_folders, foldersCount))
            }
        }
    }

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(chips, key = { it.section.name }) { chip ->
            val selected = chip.section == selectedSection
            Row(
                modifier = Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) SideBColors.SurfaceElevated else SideBColors.SurfaceCard)
                    .border(
                        width = 0.75.dp,
                        color = if (selected) {
                            SideBColors.Accent.copy(alpha = 0.55f)
                        } else {
                            SideBColors.Outline.copy(alpha = 0.5f)
                        },
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectSection(chip.section)
                    }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(chip.labelRes),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) SideBColors.Accent else SideBColors.TextPrimary,
                    maxLines = 1
                )
                if (chip.count > 0) {
                    Text(
                        text = chip.count.toString(),
                        style = SideBTextStyles.monoMicro,
                        color = if (selected) SideBColors.Accent.copy(alpha = 0.85f) else SideBColors.TextMuted,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun CombinedTracksContent(
    combinedTracks: List<Track>,
    sortOption: TrackSortOption,
    query: String,
    onlineState: OnlineSearchUiState,
    favoriteTrackKeys: Set<String>,
    favoriteOnlineTrackIds: Set<Long>,
    favoriteMatchKeys: Set<String>,
    downloadedFileNamesLower: Set<String>,
    downloadedArtistTitleLower: Set<String>,
    playbackState: PlaybackUiState,
    imageLoader: ImageLoader,
    listState: LazyListState,
    onQueryChange: (String) -> Unit,
    onSubmitOnlineSearch: () -> Unit,
    onShuffleCombined: () -> Unit,
    onOpenSort: () -> Unit,
    onPlayCombinedAt: (List<Track>, Int, String) -> Unit,
    onPlayOnlineAt: (Int) -> Unit,
    onToggleFavoriteTrack: (Track) -> Unit,
    onToggleOnlineFavorite: (OnlineTrack) -> Unit,
    onDownloadOnlineTrack: (OnlineTrack) -> Unit,
    onCancelOnlineDownload: (Long) -> Unit,
    onOpenTrackMenu: (Track) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val trimmedQuery = query.trim()

    val localMatches = remember(combinedTracks, trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            combinedTracks
        } else {
            combinedTracks.filter { track ->
                track.title.contains(trimmedQuery, ignoreCase = true) ||
                    track.artist.contains(trimmedQuery, ignoreCase = true) ||
                    track.album.contains(trimmedQuery, ignoreCase = true) ||
                    track.folderName.contains(trimmedQuery, ignoreCase = true)
            }
        }
    }

    val onlineMatchesQuery = trimmedQuery.length >= 2 &&
        onlineState.lastSearchedQuery.equals(trimmedQuery, ignoreCase = true)

    Column(modifier = Modifier.fillMaxSize()) {
        CombinedSearchInputRow(
            query = query,
            isLoading = onlineState.isLoading && onlineMatchesQuery,
            onQueryChange = onQueryChange,
            onSubmit = {
                keyboardController?.hide()
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSubmitOnlineSearch()
            }
        )

        if (trimmedQuery.isEmpty() && combinedTracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(SideBColors.SurfaceCard)
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = SideBIcons.AllSources,
                        contentDescription = null,
                        tint = SideBColors.Accent,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = stringResource(R.string.music_both_empty_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = SideBColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.music_both_empty_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SideBColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
            return@Column
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (trimmedQuery.isEmpty()) {
                val canShuffle = combinedTracks.size >= 2
                item(key = "combined_actions_row") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .height(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (canShuffle) SideBColors.Accent else SideBColors.SurfaceCard
                                )
                                .clickable(enabled = canShuffle) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onShuffleCombined()
                                }
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = SideBIcons.Shuffle,
                                contentDescription = null,
                                tint = if (canShuffle) SideBColors.OnAccent else SideBColors.TextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_shuffle),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (canShuffle) SideBColors.OnAccent else SideBColors.TextMuted,
                                maxLines = 1
                            )
                        }

                        Row(
                            modifier = Modifier
                                .height(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(SideBColors.SurfaceCard)
                                .border(0.75.dp, SideBColors.Outline.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onOpenSort()
                                }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = SideBIcons.SwapVert,
                                contentDescription = null,
                                tint = SideBColors.Accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = sortOption.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = SideBColors.TextPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }

                itemsIndexed(
                    items = combinedTracks,
                    key = { _, track -> "both_${track.stableKey}" }
                ) { index, track ->
                    val isFavorite = track.stableKey in favoriteTrackKeys
                    val isCurrent = playbackState.currentTrackKey == track.stableKey
                    TrackRow(
                        track = track,
                        isFavorite = isFavorite,
                        isCurrent = isCurrent,
                        isPlaying = isCurrent && playbackState.isPlaying,
                        showFolderSubtitle = false,
                        imageLoader = imageLoader,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPlayCombinedAt(combinedTracks, index, "both:${sortOption.name}")
                        },
                        onToggleFavorite = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleFavoriteTrack(track)
                        },
                        onOpenMenu = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onOpenTrackMenu(track)
                        }
                    )
                }
            } else {
                // Local / saved matches section
                item(key = "both_search_local_header") {
                    CombinedSectionLabel(
                        title = stringResource(R.string.music_both_local_header),
                        count = localMatches.size
                    )
                }

                if (localMatches.isEmpty()) {
                    item(key = "both_search_local_empty") {
                        Text(
                            text = stringResource(R.string.search_no_results, trimmedQuery),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SideBColors.TextMuted,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                } else {
                    val searchSourceId = "both_search:${trimmedQuery.lowercase(Locale.ROOT)}"
                    itemsIndexed(
                        items = localMatches,
                        key = { _, track -> "both_match_${track.stableKey}" }
                    ) { index, track ->
                        val isFavorite = track.stableKey in favoriteTrackKeys
                        val isCurrent = playbackState.currentTrackKey == track.stableKey
                        TrackRow(
                            track = track,
                            isFavorite = isFavorite,
                            isCurrent = isCurrent,
                            isPlaying = isCurrent && playbackState.isPlaying,
                            showFolderSubtitle = true,
                            imageLoader = imageLoader,
                            onClick = {
                                keyboardController?.hide()
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPlayCombinedAt(localMatches, index, searchSourceId)
                            },
                            onToggleFavorite = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleFavoriteTrack(track)
                            },
                            onOpenMenu = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onOpenTrackMenu(track)
                            }
                        )
                    }
                }

                // Online results section
                item(key = "both_search_online_header") {
                    Spacer(modifier = Modifier.height(10.dp))
                    CombinedSectionLabel(
                        title = stringResource(R.string.music_both_online_header),
                        count = if (onlineMatchesQuery && onlineState.status == OnlineSearchStatus.SUCCESS) {
                            onlineState.results.size
                        } else {
                            null
                        }
                    )
                }

                when {
                    trimmedQuery.length < 2 -> {
                        item(key = "both_online_short_query") {
                            Text(
                                text = stringResource(R.string.online_query_too_short),
                                style = MaterialTheme.typography.bodyMedium,
                                color = SideBColors.TextMuted,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    !onlineMatchesQuery -> {
                        item(key = "both_online_trigger_card") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SideBColors.SurfaceCard)
                                    .border(0.75.dp, SideBColors.Accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                    .clickable {
                                        keyboardController?.hide()
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSubmitOnlineSearch()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = SideBIcons.Globe,
                                    contentDescription = null,
                                    tint = SideBColors.Accent,
                                    modifier = Modifier.size(19.dp)
                                )
                                Text(
                                    text = stringResource(R.string.music_both_online_prompt, trimmedQuery),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SideBColors.TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = SideBIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = SideBColors.Accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    onlineState.status == OnlineSearchStatus.LOADING -> {
                        items(4, key = { "both_shimmer_$it" }) { idx ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ShimmerBox(
                                    modifier = Modifier.size(48.dp),
                                    shape = RoundedCornerShape(9.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    ShimmerBox(
                                        modifier = Modifier
                                            .fillMaxWidth(if (idx % 2 == 0) 0.65f else 0.52f)
                                            .height(13.dp)
                                    )
                                    ShimmerBox(
                                        modifier = Modifier
                                            .fillMaxWidth(0.42f)
                                            .height(10.dp)
                                    )
                                }
                            }
                        }
                    }

                    onlineState.status == OnlineSearchStatus.ERROR -> {
                        item(key = "both_online_error") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SideBColors.SurfaceCard)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = onlineState.errorMessage ?: stringResource(R.string.online_error_generic),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SideBColors.TextSecondary
                                )
                                Button(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSubmitOnlineSearch()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SideBColors.Accent,
                                        contentColor = SideBColors.OnAccent
                                    )
                                ) {
                                    Text(
                                        text = stringResource(R.string.online_action_retry),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    onlineState.status == OnlineSearchStatus.EMPTY -> {
                        item(key = "both_online_empty") {
                            Text(
                                text = stringResource(R.string.search_no_results, trimmedQuery),
                                style = MaterialTheme.typography.bodyMedium,
                                color = SideBColors.TextMuted,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }

                    onlineState.status == OnlineSearchStatus.SUCCESS -> {
                        itemsIndexed(
                            items = onlineState.results,
                            key = { _, track -> "both_online_${track.id}" }
                        ) { index, track ->
                            val isCurrent = playbackState.isCurrentTrackOnline &&
                                playbackState.currentTrackKey == track.stableKey
                            val downloadState = onlineState.downloadStates[track.id] ?: OnlineDownloadState.Idle
                            val matchKey = remember(track.id) {
                                normalizeTrackMatchKey(track.artist, track.title)
                            }
                            val isFavorite = track.id in favoriteOnlineTrackIds ||
                                (matchKey.isNotEmpty() && matchKey in favoriteMatchKeys)
                            val isAlreadyInLibrary = remember(
                                track.id,
                                downloadedFileNamesLower,
                                downloadedArtistTitleLower
                            ) {
                                val expectedFile = TrackDownloader.buildTrackFileName(track)
                                    .lowercase(Locale.ROOT)
                                expectedFile in downloadedFileNamesLower ||
                                    (matchKey.isNotEmpty() && matchKey in downloadedArtistTitleLower)
                            }

                            CombinedOnlineTrackRow(
                                track = track,
                                isFavorite = isFavorite,
                                isCurrent = isCurrent,
                                isPlaying = isCurrent && playbackState.isPlaying,
                                downloadState = downloadState,
                                isAlreadyInLibrary = isAlreadyInLibrary,
                                imageLoader = imageLoader,
                                onPreviewClick = {
                                    keyboardController?.hide()
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onPlayOnlineAt(index)
                                },
                                onToggleFavorite = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleOnlineFavorite(track)
                                },
                                onDownloadClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onDownloadOnlineTrack(track)
                                },
                                onCancelDownload = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onCancelOnlineDownload(track.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CombinedSearchInputRow(
    query: String,
    isLoading: Boolean,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SideBColors.SurfaceCard)
                .border(0.75.dp, SideBColors.Outline.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                .padding(start = 12.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = SideBIcons.Search,
                contentDescription = null,
                tint = SideBColors.Accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.music_both_search_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SideBColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = SideBColors.TextPrimary
                    ),
                    cursorBrush = SolidColor(SideBColors.Accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = SideBIcons.Close,
                        contentDescription = null,
                        tint = SideBColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        val canSearch = query.trim().length >= 2 && !isLoading
        Box(
            modifier = Modifier
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (canSearch) SideBColors.Accent else SideBColors.SurfaceCard)
                .clickable(enabled = query.trim().length >= 2 && !isLoading, onClick = onSubmit)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    color = SideBColors.Accent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(17.dp)
                )
            } else {
                Text(
                    text = stringResource(R.string.online_action_find),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (canSearch) SideBColors.OnAccent else SideBColors.TextMuted
                )
            }
        }
    }
}

@Composable
private fun CombinedSectionLabel(
    title: String,
    count: Int?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title.uppercase(),
            style = SideBTextStyles.monoBadge,
            color = SideBColors.TextSecondary
        )
        if (count != null) {
            Text(
                text = count.toString(),
                style = SideBTextStyles.monoTime,
                color = SideBColors.Accent
            )
        }
    }
}

@Composable
private fun CombinedOnlineTrackRow(
    track: OnlineTrack,
    isFavorite: Boolean,
    isCurrent: Boolean,
    isPlaying: Boolean,
    downloadState: OnlineDownloadState,
    isAlreadyInLibrary: Boolean,
    imageLoader: ImageLoader,
    onPreviewClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDownloadClick: () -> Unit,
    onCancelDownload: () -> Unit
) {
    val rowShape = RoundedCornerShape(12.dp)
    val containerColor = if (isCurrent) SideBColors.SurfaceCard else Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(containerColor)
            .clickable(onClick = onPreviewClick)
            .padding(start = if (isCurrent) 6.dp else 10.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isCurrent) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(28.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(SideBColors.Accent)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }

        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(SideBColors.SurfaceElevated)
                .border(0.5.dp, SideBColors.Outline.copy(alpha = 0.55f), RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = SideBIcons.MusicNote,
                contentDescription = null,
                tint = SideBColors.TextMuted.copy(alpha = 0.65f),
                modifier = Modifier.size(20.dp)
            )
            if (!track.imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = track.imageUrl,
                    contentDescription = null,
                    imageLoader = imageLoader,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xB30C0C0E)),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedEqIndicator(
                        isPlaying = isPlaying,
                        color = SideBColors.Accent,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (isCurrent) SideBColors.Accent else SideBColors.TextPrimary,
                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SideBColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (track.durationMs > 0L) {
                    Text(
                        text = " · ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SideBColors.TextMuted
                    )
                    Text(
                        text = formatDuration(track.durationMs),
                        style = SideBTextStyles.monoTime,
                        color = SideBColors.TextMuted
                    )
                }
            }
            when (downloadState) {
                is OnlineDownloadState.Downloading -> {
                    val percent = if (downloadState.progress >= 0f) {
                        "${(downloadState.progress * 100f).toInt()}%"
                    } else {
                        "…"
                    }
                    Text(
                        text = stringResource(R.string.online_downloading_label, percent),
                        style = SideBTextStyles.monoMicro,
                        color = SideBColors.Accent,
                        maxLines = 1
                    )
                }
                is OnlineDownloadState.Downloaded -> {
                    Text(
                        text = stringResource(R.string.online_downloaded_badge),
                        style = SideBTextStyles.monoMicro,
                        color = SideBColors.Accent,
                        maxLines = 1
                    )
                }
                is OnlineDownloadState.Error -> {
                    Text(
                        text = downloadState.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = SideBColors.Error,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OnlineDownloadState.Idle -> {
                    if (isAlreadyInLibrary) {
                        Text(
                            text = stringResource(R.string.online_in_library_badge),
                            style = SideBTextStyles.monoMicro,
                            color = SideBColors.TextMuted,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.size(40.dp)
        ) {
            Icon(
                imageVector = if (isFavorite) SideBIcons.Favorite else SideBIcons.FavoriteBorder,
                contentDescription = null,
                tint = if (isFavorite) SideBColors.Accent else SideBColors.TextMuted.copy(alpha = 0.65f),
                modifier = Modifier.size(18.dp)
            )
        }

        when (downloadState) {
            is OnlineDownloadState.Downloading -> {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(SideBColors.AccentDim)
                        .clickable(onClick = onCancelDownload),
                    contentAlignment = Alignment.Center
                ) {
                    if (downloadState.progress >= 0f) {
                        CircularProgressIndicator(
                            progress = { downloadState.progress.coerceIn(0f, 1f) },
                            color = SideBColors.Accent,
                            trackColor = SideBColors.Outline,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        CircularProgressIndicator(
                            color = SideBColors.Accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Icon(
                        imageVector = SideBIcons.Close,
                        contentDescription = stringResource(R.string.action_cancel),
                        tint = SideBColors.Accent,
                        modifier = Modifier.size(10.dp)
                    )
                }
            }
            is OnlineDownloadState.Downloaded -> {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(SideBColors.AccentDim),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = SideBIcons.Check,
                        contentDescription = null,
                        tint = SideBColors.Accent,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            is OnlineDownloadState.Error -> {
                IconButton(
                    onClick = onDownloadClick,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(SideBColors.ErrorContainer)
                ) {
                    Icon(
                        imageVector = SideBIcons.Download,
                        contentDescription = stringResource(R.string.online_action_download),
                        tint = SideBColors.ErrorSoft,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            OnlineDownloadState.Idle -> {
                IconButton(
                    onClick = onDownloadClick,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (isAlreadyInLibrary) SideBColors.SurfaceElevated else SideBColors.AccentDim
                        )
                ) {
                    Icon(
                        imageVector = if (isAlreadyInLibrary) SideBIcons.Check else SideBIcons.Download,
                        contentDescription = stringResource(R.string.online_action_download),
                        tint = if (isAlreadyInLibrary) SideBColors.TextSecondary else SideBColors.Accent,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}
