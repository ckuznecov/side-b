package app.sideb.player.ui.library

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.sideb.player.R
import app.sideb.player.data.MusicSourceMode
import app.sideb.player.ui.components.SideBIcons
import app.sideb.player.ui.theme.SideBColors

@Composable
fun LibraryTopBar(
    uiState: LibraryUiState,
    onlineState: OnlineSearchUiState,
    onBackClick: () -> Unit,
    onOpenSearch: () -> Unit,
    onRescan: () -> Unit,
    onRefreshOnline: () -> Unit
) {
    val isHomeSubScreen = uiState.selectedTab == LibraryTab.HOME &&
        uiState.homeSubScreen != HomeSubScreen.OVERVIEW
    val isFolderOpened = uiState.selectedTab == LibraryTab.MUSIC && uiState.openedFolderPath != null
    val isPlaylistOpened = uiState.selectedTab == LibraryTab.MUSIC && uiState.openedPlaylistId != null
    val isOnlineSourceView = !uiState.isSearchActive &&
        uiState.selectedTab == LibraryTab.MUSIC &&
        !isFolderOpened &&
        !isPlaylistOpened &&
        uiState.musicSubSection == MusicSubSection.ALL &&
        uiState.musicSourceMode == MusicSourceMode.ONLINE
    val isBothSourceView = !uiState.isSearchActive &&
        uiState.selectedTab == LibraryTab.MUSIC &&
        !isFolderOpened &&
        !isPlaylistOpened &&
        uiState.musicSubSection == MusicSubSection.ALL &&
        uiState.musicSourceMode == MusicSourceMode.BOTH

    val showBack = uiState.isSearchActive || isHomeSubScreen || isFolderOpened || isPlaylistOpened
    val isRootTab = !showBack

    val title = when {
        uiState.isSearchActive -> stringResource(R.string.search_title)
        isHomeSubScreen && uiState.homeSubScreen == HomeSubScreen.RECENT -> {
            stringResource(R.string.recently_played_title)
        }
        isHomeSubScreen && uiState.homeSubScreen == HomeSubScreen.MOST_PLAYED -> {
            stringResource(R.string.most_played_title)
        }
        isFolderOpened && uiState.openedFolderName != null -> uiState.openedFolderName
        isPlaylistOpened && uiState.openedPlaylistName != null -> uiState.openedPlaylistName
        uiState.selectedTab == LibraryTab.HOME -> stringResource(R.string.app_name)
        uiState.selectedTab == LibraryTab.MUSIC -> stringResource(R.string.tab_music)
        else -> stringResource(R.string.tab_settings)
    }

    val tracksLabel = pluralStringResource(
        R.plurals.tracks_count,
        uiState.visibleTracks.size,
        uiState.visibleTracks.size
    )
    val combinedLabel = pluralStringResource(
        R.plurals.tracks_count,
        uiState.combinedTracks.size,
        uiState.combinedTracks.size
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
    val recentCountLabel = pluralStringResource(
        R.plurals.tracks_count,
        uiState.recentlyPlayedTracks.size,
        uiState.recentlyPlayedTracks.size
    )
    val mostPlayedCountLabel = pluralStringResource(
        R.plurals.tracks_count,
        uiState.mostPlayedTracks.size,
        uiState.mostPlayedTracks.size
    )
    val searchResultsLabel = pluralStringResource(
        R.plurals.tracks_count,
        uiState.searchResults.size,
        uiState.searchResults.size
    )
    val onlineResultsLabel = pluralStringResource(
        R.plurals.tracks_count,
        onlineState.results.size,
        onlineState.results.size
    )

    val subtitle = when {
        isOnlineSourceView -> {
            when (onlineState.status) {
                OnlineSearchStatus.LOADING -> stringResource(R.string.online_status_searching)
                OnlineSearchStatus.SUCCESS -> onlineResultsLabel
                else -> stringResource(R.string.music_subtitle_online)
            }
        }
        uiState.isScanning -> stringResource(R.string.status_updating)
        uiState.isSearchActive -> {
            if (uiState.searchQuery.isBlank()) {
                stringResource(R.string.search_subtitle_empty)
            } else {
                searchResultsLabel
            }
        }
        isHomeSubScreen && uiState.homeSubScreen == HomeSubScreen.RECENT -> recentCountLabel
        isHomeSubScreen && uiState.homeSubScreen == HomeSubScreen.MOST_PLAYED -> mostPlayedCountLabel
        isFolderOpened -> "$folderTracksLabel · ${uiState.openedFolderPath}"
        isPlaylistOpened -> "${stringResource(R.string.playlist_label)} · $openedPlaylistTracksLabel"
        uiState.selectedTab == LibraryTab.SETTINGS -> stringResource(R.string.settings_subtitle)
        uiState.selectedTab == LibraryTab.HOME -> {
            if (uiState.visibleTracks.isNotEmpty()) {
                "$tracksLabel · ${stringResource(R.string.home_subtitle)}"
            } else {
                stringResource(R.string.home_subtitle)
            }
        }
        else -> {
            when (uiState.musicSubSection) {
                MusicSubSection.FAVORITES -> favoritesCountLabel
                MusicSubSection.PLAYLISTS -> playlistsCountLabel
                MusicSubSection.FOLDERS -> {
                    val mode = if (uiState.whitelistConfigured) {
                        stringResource(R.string.status_whitelist)
                    } else {
                        stringResource(R.string.status_all_folders)
                    }
                    "$folderCountLabel · $mode"
                }
                MusicSubSection.ALL -> {
                    when (uiState.musicSourceMode) {
                        MusicSourceMode.BOTH -> "$combinedLabel · ${stringResource(R.string.music_subtitle_both)}"
                        MusicSourceMode.ONLINE -> stringResource(R.string.music_subtitle_online)
                        MusicSourceMode.PHONE -> {
                            val folderSummary = if (uiState.whitelistConfigured) {
                                folderCountLabel
                            } else {
                                stringResource(R.string.status_all_folders)
                            }
                            "$tracksLabel · $folderSummary"
                        }
                    }
                }
            }
        }
    }

    val showLocalSearchButton = !uiState.isSearchActive &&
        !isOnlineSourceView &&
        !isBothSourceView &&
        uiState.selectedTab != LibraryTab.SETTINGS

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .statusBarsPadding()
            .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showBack) {
                TopBarActionButton(onClick = onBackClick) {
                    Icon(
                        imageVector = SideBIcons.ArrowBack,
                        contentDescription = null,
                        tint = SideBColors.TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = if (isRootTab) {
                        MaterialTheme.typography.displaySmall
                    } else {
                        MaterialTheme.typography.headlineSmall
                    },
                    fontWeight = FontWeight.Bold,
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (showLocalSearchButton) {
                    TopBarActionButton(onClick = onOpenSearch) {
                        Icon(
                            imageVector = SideBIcons.Search,
                            contentDescription = stringResource(R.string.search_title),
                            tint = SideBColors.TextPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                if (isOnlineSourceView) {
                    val canRefreshOnline = onlineState.lastSearchedQuery.isNotBlank() ||
                        onlineState.query.trim().length >= 2
                    if (canRefreshOnline || onlineState.isLoading) {
                        TopBarActionButton(
                            onClick = onRefreshOnline,
                            enabled = !onlineState.isLoading
                        ) {
                            if (onlineState.isLoading) {
                                CircularProgressIndicator(
                                    color = SideBColors.Accent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(17.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = SideBIcons.Refresh,
                                    contentDescription = stringResource(R.string.online_action_retry),
                                    tint = SideBColors.TextPrimary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                } else {
                    TopBarActionButton(onClick = onRescan) {
                        if (uiState.isScanning) {
                            CircularProgressIndicator(
                                color = SideBColors.Accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(17.dp)
                            )
                        } else {
                            Icon(
                                imageVector = SideBIcons.Refresh,
                                contentDescription = stringResource(R.string.action_rescan),
                                tint = SideBColors.TextPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopBarActionButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(44.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(SideBColors.SurfaceCard.copy(alpha = 0.85f)),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}
