package app.sideb.player.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import app.sideb.player.data.OnlineTrack
import app.sideb.player.data.TrackDownloader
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnlineSearchContent(
    onlineState: OnlineSearchUiState,
    playbackState: PlaybackUiState,
    favoriteOnlineTrackIds: Set<Long>,
    favoriteMatchKeys: Set<String>,
    downloadedFileNamesLower: Set<String>,
    downloadedArtistTitleLower: Set<String>,
    imageLoader: ImageLoader,
    listState: LazyListState,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onSelectRecentQuery: (String) -> Unit,
    onRemoveRecentQuery: (String) -> Unit,
    onClearRecentQueries: () -> Unit,
    onPlayTrackAt: (Int) -> Unit,
    onToggleFavorite: (OnlineTrack) -> Unit,
    onDownloadTrack: (OnlineTrack) -> Unit,
    onCancelDownload: (Long) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current

    Column(modifier = Modifier.fillMaxSize()) {
        OnlineSearchInputRow(
            query = onlineState.query,
            isLoading = onlineState.isLoading,
            onQueryChange = onQueryChange,
            onSubmit = {
                keyboardController?.hide()
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSubmitSearch()
            }
        )

        when (onlineState.status) {
            OnlineSearchStatus.IDLE -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (onlineState.recentQueries.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.online_recent_searches_title).uppercase(),
                                    style = SideBTextStyles.monoBadge,
                                    color = SideBColors.TextSecondary
                                )
                                TextButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onClearRecentQueries()
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_clear),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SideBColors.TextSecondary
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                onlineState.recentQueries.forEach { queryText ->
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(SideBColors.SurfaceCard)
                                            .clickable {
                                                keyboardController?.hide()
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onSelectRecentQuery(queryText)
                                            }
                                            .padding(start = 10.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = SideBIcons.History,
                                            contentDescription = null,
                                            tint = SideBColors.TextMuted,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = queryText,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = SideBColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onRemoveRecentQuery(queryText)
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = SideBIcons.Close,
                                                contentDescription = stringResource(R.string.online_recent_remove),
                                                tint = SideBColors.TextMuted,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OnlineInfoCard(
                        title = stringResource(R.string.online_idle_title),
                        subtitle = stringResource(R.string.online_idle_subtitle),
                        icon = SideBIcons.Globe
                    )
                }
            }

            OnlineSearchStatus.LOADING -> {
                OnlineShimmerPlaceholderList()
            }

            OnlineSearchStatus.EMPTY -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    OnlineInfoCard(
                        title = stringResource(R.string.online_empty_title),
                        subtitle = stringResource(
                            R.string.search_no_results,
                            onlineState.lastSearchedQuery.ifBlank { onlineState.query.trim() }
                        ),
                        icon = SideBIcons.Search
                    )
                }
            }

            OnlineSearchStatus.ERROR -> {
                OnlineErrorCard(
                    message = onlineState.errorMessage ?: stringResource(R.string.online_error_generic),
                    onRetry = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSubmitSearch()
                    }
                )
            }

            OnlineSearchStatus.SUCCESS -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 8.dp,
                        end = 8.dp,
                        top = 4.dp,
                        bottom = 22.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    itemsIndexed(
                        items = onlineState.results,
                        key = { _, track -> track.id }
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

                        OnlineTrackRow(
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
                                onPlayTrackAt(index)
                            },
                            onToggleFavorite = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleFavorite(track)
                            },
                            onDownloadClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onDownloadTrack(track)
                            },
                            onCancelDownload = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onCancelDownload(track.id)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnlineShimmerPlaceholderList() {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        userScrollEnabled = false,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(8) { index ->
            val titleFraction = when (index % 3) {
                0 -> 0.68f
                1 -> 0.54f
                else -> 0.76f
            }
            val artistFraction = when (index % 2) {
                0 -> 0.42f
                else -> 0.52f
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                            .fillMaxWidth(titleFraction)
                            .height(13.dp),
                        shape = RoundedCornerShape(6.dp)
                    )
                    ShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth(artistFraction)
                            .height(10.dp),
                        shape = RoundedCornerShape(5.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                ShimmerBox(
                    modifier = Modifier.size(36.dp),
                    shape = CircleShape
                )
            }
        }
    }
}

@Composable
private fun OnlineSearchInputRow(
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
                        text = stringResource(R.string.online_search_hint),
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
                .clickable(enabled = !isLoading, onClick = onSubmit)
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
private fun OnlineTrackRow(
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
                .border(
                    width = 0.5.dp,
                    color = if (isCurrent) {
                        SideBColors.Accent.copy(alpha = 0.45f)
                    } else {
                        SideBColors.Outline.copy(alpha = 0.55f)
                    },
                    shape = RoundedCornerShape(9.dp)
                ),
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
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
                        color = SideBColors.TextMuted,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = formatDuration(track.durationMs),
                        style = SideBTextStyles.monoTime,
                        color = SideBColors.TextMuted,
                        maxLines = 1,
                        softWrap = false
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
                contentDescription = if (isFavorite) {
                    stringResource(R.string.action_remove_from_favorites)
                } else {
                    stringResource(R.string.tab_favorites)
                },
                tint = if (isFavorite) SideBColors.Accent else SideBColors.TextMuted.copy(alpha = 0.65f),
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(modifier = Modifier.width(2.dp))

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
                        contentDescription = stringResource(R.string.online_downloaded_badge),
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

@Composable
private fun OnlineInfoCard(
    title: String,
    subtitle: String,
    icon: ImageVector
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(SideBColors.SurfaceCard)
            .border(0.75.dp, SideBColors.Outline.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SideBColors.AccentDim),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = SideBColors.Accent,
                modifier = Modifier.size(22.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = SideBColors.TextPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = SideBColors.TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun OnlineErrorCard(
    message: String,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(SideBColors.SurfaceCard)
                .border(0.75.dp, SideBColors.Outline.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.online_error_title),
                style = MaterialTheme.typography.titleLarge,
                color = SideBColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = SideBColors.TextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onRetry,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SideBColors.Accent,
                    contentColor = SideBColors.OnAccent
                )
            ) {
                Text(
                    text = stringResource(R.string.online_action_retry),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
