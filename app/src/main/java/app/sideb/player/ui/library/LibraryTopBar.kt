package app.sideb.player.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.sideb.player.R
import app.sideb.player.ui.components.SideBIcons
import app.sideb.player.ui.theme.SideBColors

@Composable
fun LibraryTopBar(
    uiState: LibraryUiState,
    onBackClick: () -> Unit,
    onOpenFolderFilter: () -> Unit,
    onRescan: () -> Unit
) {
    val isFolderOpened = uiState.selectedTab == LibraryTab.FOLDERS && uiState.openedFolderPath != null
    val isPlaylistOpened = uiState.selectedTab == LibraryTab.PLAYLISTS && uiState.openedPlaylistId != null
    val showBack = uiState.isSearchActive || isFolderOpened || isPlaylistOpened

    val title = when {
        uiState.isSearchActive -> stringResource(R.string.search_title)
        isFolderOpened && uiState.openedFolderName != null -> uiState.openedFolderName
        isPlaylistOpened && uiState.isOpenedPlaylistFavorites -> stringResource(R.string.tab_favorites)
        isPlaylistOpened && uiState.isOpenedPlaylistRecent -> stringResource(R.string.recently_played_title)
        isPlaylistOpened && uiState.isOpenedPlaylistMostPlayed -> stringResource(R.string.most_played_title)
        isPlaylistOpened && uiState.openedPlaylistName != null -> uiState.openedPlaylistName
        else -> stringResource(R.string.app_name)
    }

    val tracksLabel = pluralStringResource(
        R.plurals.tracks_count,
        uiState.visibleTracks.size,
        uiState.visibleTracks.size
    )
    val folderTracksLabel = pluralStringResource(
        R.plurals.tracks_count,
        uiState.openedFolderTracks.size,
        uiState.openedFolderTracks.size
    )
    val folderCountLabel = pluralStringResource(
        R.plurals.folders_count,
        uiState.visibleFolders.size,
        uiState.visibleFolders.size
    )
    val openedPlaylistTracksLabel = pluralStringResource(
        R.plurals.tracks_count,
        uiState.openedPlaylistTracks.size,
        uiState.openedPlaylistTracks.size
    )
    val playlistsCountLabel = pluralStringResource(
        R.plurals.playlists_count,
        uiState.playlists.size,
        uiState.playlists.size
    )
    val favoritesCountLabel = pluralStringResource(
        R.plurals.tracks_count,
        uiState.favoriteTracks.size,
        uiState.favoriteTracks.size
    )
    val searchResultsLabel = pluralStringResource(
        R.plurals.tracks_count,
        uiState.searchResults.size,
        uiState.searchResults.size
    )

    val subtitle = when {
        uiState.isScanning -> stringResource(R.string.status_updating)
        uiState.isSearchActive -> {
            if (uiState.searchQuery.isBlank()) {
                stringResource(R.string.search_subtitle_empty)
            } else {
                searchResultsLabel
            }
        }
        isFolderOpened -> "$folderTracksLabel · ${uiState.openedFolderPath}"
        uiState.selectedTab == LibraryTab.FOLDERS -> {
            val mode = if (uiState.whitelistConfigured) {
                stringResource(R.string.status_whitelist)
            } else {
                stringResource(R.string.status_all_folders)
            }
            "$folderCountLabel · $mode"
        }
        isPlaylistOpened && uiState.isOpenedPlaylistFavorites -> {
            "${stringResource(R.string.tab_favorites)} · $openedPlaylistTracksLabel"
        }
        isPlaylistOpened && uiState.isOpenedPlaylistRecent -> {
            "${stringResource(R.string.recently_played_short)} · $openedPlaylistTracksLabel"
        }
        isPlaylistOpened && uiState.isOpenedPlaylistMostPlayed -> {
            "${stringResource(R.string.most_played_short)} · $openedPlaylistTracksLabel"
        }
        isPlaylistOpened -> {
            "${stringResource(R.string.playlist_label)} · $openedPlaylistTracksLabel"
        }
        uiState.selectedTab == LibraryTab.PLAYLISTS -> {
            "$playlistsCountLabel · ${stringResource(R.string.tab_favorites)}: $favoritesCountLabel"
        }
        else -> {
            val folderSummary = if (uiState.whitelistConfigured) {
                folderCountLabel
            } else {
                stringResource(R.string.status_all_folders)
            }
            "$tracksLabel · $folderSummary"
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SideBColors.Background)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showBack) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(SideBColors.SurfaceCard)
                        .border(1.dp, SideBColors.Outline, CircleShape)
                ) {
                    Icon(
                        imageVector = SideBIcons.ArrowBack,
                        contentDescription = null,
                        tint = SideBColors.TextPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = SideBColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = SideBColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (!uiState.isSearchActive) {
            Spacer(modifier = Modifier.width(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box {
                    IconButton(
                        onClick = onOpenFolderFilter,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(SideBColors.SurfaceCard)
                            .border(
                                1.dp,
                                if (uiState.whitelistConfigured) {
                                    SideBColors.Accent.copy(alpha = 0.5f)
                                } else {
                                    SideBColors.Outline
                                },
                                CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = SideBIcons.Tune,
                            contentDescription = null,
                            tint = if (uiState.whitelistConfigured) {
                                SideBColors.Accent
                            } else {
                                SideBColors.TextPrimary
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    if (uiState.whitelistConfigured) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(SideBColors.Accent)
                        )
                    }
                }

                IconButton(
                    onClick = onRescan,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(SideBColors.SurfaceCard)
                        .border(1.dp, SideBColors.Outline, CircleShape)
                ) {
                    if (uiState.isScanning) {
                        CircularProgressIndicator(
                            color = SideBColors.Accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = SideBIcons.Refresh,
                            contentDescription = null,
                            tint = SideBColors.TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
