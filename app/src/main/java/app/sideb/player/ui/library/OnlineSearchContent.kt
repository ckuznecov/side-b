package app.sideb.player.ui.library

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.sideb.player.R
import app.sideb.player.data.HitmosRepository
import app.sideb.player.data.OnlineTrack
import app.sideb.player.data.formatDuration
import app.sideb.player.player.PlaybackUiState
import app.sideb.player.ui.components.SideBIcons
import app.sideb.player.ui.theme.SideBColors
import coil.ImageLoader
import coil.compose.AsyncImage
import java.util.Locale

@Composable
fun OnlineSearchContent(
    onlineState: OnlineSearchUiState,
    playbackState: PlaybackUiState,
    downloadedFileNamesLower: Set<String>,
    downloadedArtistTitleLower: Set<String>,
    imageLoader: ImageLoader,
    listState: LazyListState,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onPlayTrackAt: (Int) -> Unit,
    onDownloadTrack: (OnlineTrack) -> Unit,
    onCancelDownload: (Long) -> Unit,
    onOpenMirrorSettings: () -> Unit
) {
    val context = LocalContext.current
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
                OnlineInfoCard(
                    title = stringResource(R.string.online_idle_title),
                    subtitle = stringResource(
                        R.string.online_idle_subtitle,
                        extractHostLabel(onlineState.baseUrl)
                    ),
                    icon = SideBIcons.Globe
                )
            }

            OnlineSearchStatus.LOADING -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = SideBColors.Accent,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = stringResource(
                                R.string.online_status_searching,
                                extractHostLabel(onlineState.baseUrl)
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SideBColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            OnlineSearchStatus.EMPTY -> {
                OnlineInfoCard(
                    title = stringResource(R.string.online_empty_title),
                    subtitle = stringResource(
                        R.string.search_no_results,
                        onlineState.lastSearchedQuery.ifBlank { onlineState.query.trim() }
                    ),
                    icon = SideBIcons.Search
                )
            }

            OnlineSearchStatus.GEO_BLOCKED -> {
                OnlineGeoBlockedCard(
                    baseUrl = onlineState.baseUrl,
                    query = onlineState.lastSearchedQuery.ifBlank { onlineState.query.trim() },
                    onRetry = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSubmitSearch()
                    },
                    onOpenInBrowser = {
                        val q = onlineState.lastSearchedQuery.ifBlank { onlineState.query.trim() }
                        val uri = Uri.parse(onlineState.baseUrl).buildUpon()
                            .appendPath("search")
                            .apply {
                                if (q.isNotEmpty()) appendQueryParameter("q", q)
                            }
                            .build()
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                        }
                    },
                    onOpenMirrorSettings = onOpenMirrorSettings
                )
            }

            OnlineSearchStatus.ERROR -> {
                OnlineErrorCard(
                    message = onlineState.errorMessage ?: stringResource(R.string.online_error_generic),
                    onRetry = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSubmitSearch()
                    },
                    onOpenMirrorSettings = onOpenMirrorSettings
                )
            }

            OnlineSearchStatus.SUCCESS -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 4.dp,
                        bottom = 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(
                        items = onlineState.results,
                        key = { _, track -> track.id }
                    ) { index, track ->
                        val isCurrent = playbackState.isCurrentTrackOnline &&
                            playbackState.currentTrackKey == track.stableKey
                        val downloadState = onlineState.downloadStates[track.id] ?: OnlineDownloadState.Idle
                        val isAlreadyInLibrary = remember(
                            track.id,
                            downloadedFileNamesLower,
                            downloadedArtistTitleLower
                        ) {
                            val expectedFile = HitmosRepository.buildTrackFileName(track)
                                .lowercase(Locale.ROOT)
                            val artistTitleKey = "${track.artist.trim().lowercase(Locale.ROOT)}|${track.title.trim().lowercase(Locale.ROOT)}"
                            expectedFile in downloadedFileNamesLower || artistTitleKey in downloadedArtistTitleLower
                        }

                        OnlineTrackRow(
                            track = track,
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
private fun OnlineSearchInputRow(
    query: String,
    isLoading: Boolean,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(50.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(SideBColors.SurfaceCard)
                .border(1.dp, SideBColors.Outline, RoundedCornerShape(16.dp))
                .padding(start = 14.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = SideBIcons.Search,
                contentDescription = null,
                tint = SideBColors.Accent,
                modifier = Modifier.size(20.dp)
            )

            Spacer(modifier = Modifier.width(10.dp))

            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.online_search_hint),
                        style = MaterialTheme.typography.titleMedium,
                        color = SideBColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(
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
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = SideBIcons.Close,
                        contentDescription = null,
                        tint = SideBColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        val canSearch = query.trim().length >= 2 && !isLoading
        Box(
            modifier = Modifier
                .height(50.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (canSearch) SideBColors.Accent else SideBColors.SurfaceElevated)
                .border(
                    1.dp,
                    if (canSearch) SideBColors.Accent else SideBColors.Outline,
                    RoundedCornerShape(16.dp)
                )
                .clickable(enabled = !isLoading, onClick = onSubmit)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    color = SideBColors.Accent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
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
    isCurrent: Boolean,
    isPlaying: Boolean,
    downloadState: OnlineDownloadState,
    isAlreadyInLibrary: Boolean,
    imageLoader: ImageLoader,
    onPreviewClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onCancelDownload: () -> Unit
) {
    val containerColor = if (isCurrent) SideBColors.SurfaceElevated else SideBColors.SurfaceCard
    val borderColor = if (isCurrent) SideBColors.Accent.copy(alpha = 0.5f) else Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onPreviewClick)
            .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SideBColors.SurfaceElevated)
                .border(1.dp, SideBColors.Outline, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = SideBIcons.MusicNote,
                contentDescription = null,
                tint = SideBColors.TextMuted,
                modifier = Modifier.size(22.dp)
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
                        .background(Color(0x990E0F12)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) SideBIcons.GraphicEq else SideBIcons.Pause,
                        contentDescription = null,
                        tint = SideBColors.Accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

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
                        text = " · ${formatDuration(track.durationMs)}",
                        style = MaterialTheme.typography.bodyMedium,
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
                        style = MaterialTheme.typography.labelMedium,
                        color = SideBColors.Accent,
                        maxLines = 1
                    )
                }

                is OnlineDownloadState.Downloaded -> {
                    Text(
                        text = stringResource(R.string.online_downloaded_badge),
                        style = MaterialTheme.typography.labelMedium,
                        color = SideBColors.Accent,
                        maxLines = 1
                    )
                }

                is OnlineDownloadState.Error -> {
                    Text(
                        text = downloadState.message,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFE57373),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OnlineDownloadState.Idle -> {
                    if (isAlreadyInLibrary) {
                        Text(
                            text = stringResource(R.string.online_in_library_badge),
                            style = MaterialTheme.typography.labelMedium,
                            color = SideBColors.TextMuted,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        when (downloadState) {
            is OnlineDownloadState.Downloading -> {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SideBColors.AccentDim)
                        .clickable(onClick = onCancelDownload),
                    contentAlignment = Alignment.Center
                ) {
                    if (downloadState.progress >= 0f) {
                        CircularProgressIndicator(
                            progress = { downloadState.progress.coerceIn(0f, 1f) },
                            color = SideBColors.Accent,
                            trackColor = SideBColors.Outline,
                            strokeWidth = 2.4.dp,
                            modifier = Modifier.size(26.dp)
                        )
                    } else {
                        CircularProgressIndicator(
                            color = SideBColors.Accent,
                            strokeWidth = 2.4.dp,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Icon(
                        imageVector = SideBIcons.Close,
                        contentDescription = stringResource(R.string.action_cancel),
                        tint = SideBColors.Accent,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }

            is OnlineDownloadState.Downloaded -> {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SideBColors.AccentDim),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = SideBIcons.Check,
                        contentDescription = stringResource(R.string.online_downloaded_badge),
                        tint = SideBColors.Accent,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            is OnlineDownloadState.Error -> {
                IconButton(
                    onClick = onDownloadClick,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF332022))
                ) {
                    Icon(
                        imageVector = SideBIcons.Download,
                        contentDescription = stringResource(R.string.online_action_download),
                        tint = Color(0xFFFFA8A8),
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            OnlineDownloadState.Idle -> {
                IconButton(
                    onClick = onDownloadClick,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isAlreadyInLibrary) SideBColors.SurfaceElevated else SideBColors.AccentDim
                        )
                ) {
                    Icon(
                        imageVector = if (isAlreadyInLibrary) SideBIcons.Check else SideBIcons.Download,
                        contentDescription = stringResource(R.string.online_action_download),
                        tint = if (isAlreadyInLibrary) SideBColors.TextSecondary else SideBColors.Accent,
                        modifier = Modifier.size(21.dp)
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
    icon: androidx.compose.ui.graphics.vector.ImageVector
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
                .clip(RoundedCornerShape(24.dp))
                .background(SideBColors.SurfaceCard)
                .border(1.dp, SideBColors.Outline, RoundedCornerShape(24.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SideBColors.AccentDim),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = SideBColors.Accent,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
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
}

@Composable
private fun OnlineGeoBlockedCard(
    baseUrl: String,
    query: String,
    onRetry: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onOpenMirrorSettings: () -> Unit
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
                .clip(RoundedCornerShape(24.dp))
                .background(SideBColors.SurfaceCard)
                .border(1.dp, Color(0xFF6B3A3E), RoundedCornerShape(24.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.online_error_geo_blocked_title),
                style = MaterialTheme.typography.headlineSmall,
                color = SideBColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.online_error_geo_blocked_body),
                style = MaterialTheme.typography.bodyMedium,
                color = SideBColors.TextSecondary,
                textAlign = TextAlign.Center
            )
            Text(
                text = extractHostLabel(baseUrl) + if (query.isNotEmpty()) " · «$query»" else "",
                style = MaterialTheme.typography.labelMedium,
                color = SideBColors.TextMuted,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onRetry,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(16.dp),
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenInBrowser,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, SideBColors.Outline)
                ) {
                    Icon(
                        imageVector = SideBIcons.OpenInNew,
                        contentDescription = null,
                        tint = SideBColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.online_action_browser),
                        style = MaterialTheme.typography.labelMedium,
                        color = SideBColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onOpenMirrorSettings,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, SideBColors.Outline)
                ) {
                    Icon(
                        imageVector = SideBIcons.Settings,
                        contentDescription = null,
                        tint = SideBColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.online_action_mirror),
                        style = MaterialTheme.typography.labelMedium,
                        color = SideBColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun OnlineErrorCard(
    message: String,
    onRetry: () -> Unit,
    onOpenMirrorSettings: () -> Unit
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
                .clip(RoundedCornerShape(24.dp))
                .background(SideBColors.SurfaceCard)
                .border(1.dp, SideBColors.Outline, RoundedCornerShape(24.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.online_error_title),
                style = MaterialTheme.typography.headlineSmall,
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
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(16.dp),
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
            OutlinedButton(
                onClick = onOpenMirrorSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, SideBColors.Outline)
            ) {
                Text(
                    text = stringResource(R.string.online_action_mirror),
                    style = MaterialTheme.typography.labelMedium,
                    color = SideBColors.TextPrimary
                )
            }
        }
    }
}

fun extractHostLabel(baseUrl: String): String {
    return runCatching { Uri.parse(baseUrl).host }
        .getOrNull()
        ?.takeIf { it.isNotBlank() }
        ?: baseUrl.removePrefix("https://").removePrefix("http://").trimEnd('/')
}
