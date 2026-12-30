package app.sideb.player.ui.library

import android.app.Application
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.sideb.player.data.AudioFolder
import app.sideb.player.data.HitmosRepository
import app.sideb.player.data.MediaStoreScanner
import app.sideb.player.data.OnlineTrack
import app.sideb.player.data.PlaylistSummary
import app.sideb.player.data.PreferencesRepository
import app.sideb.player.data.Track
import app.sideb.player.data.TrackSortOption
import app.sideb.player.data.normalizeTrackMatchKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.Collator
import java.util.Locale

enum class LibraryTab {
    TRACKS,
    PLAYLISTS,
    ONLINE,
    SETTINGS
}

data class LibraryUiState(
    val hasAudioPermission: Boolean = false,
    val isScanning: Boolean = false,
    val isRefreshing: Boolean = false,
    val hasCompletedInitialScan: Boolean = false,
    val scanErrorMessage: String? = null,
    val totalTracksOnDevice: Int = 0,
    val visibleTracks: List<Track> = emptyList(),
    val favoriteTracks: List<Track> = emptyList(),
    val favoriteOnlineTracks: List<OnlineTrack> = emptyList(),
    val favoriteOnlineTrackIds: Set<Long> = emptySet(),
    val favoriteMatchKeys: Set<String> = emptySet(),
    val recentlyPlayedTracks: List<Track> = emptyList(),
    val mostPlayedTracks: List<Track> = emptyList(),
    val trackPlayCounts: Map<String, Int> = emptyMap(),
    val playlists: List<PlaylistSummary> = emptyList(),
    val visibleFolders: List<AudioFolder> = emptyList(),
    val allFolders: List<AudioFolder> = emptyList(),
    val whitelistConfigured: Boolean = false,
    val allowedFolders: Set<String> = emptySet(),
    val favoriteTrackKeys: Set<String> = emptySet(),
    val hiddenTrackKeys: Set<String> = emptySet(),
    val showShortTracks: Boolean = false,
    val amoledMode: Boolean = false,
    val dynamicColorsEnabled: Boolean = true,
    val hitmosBaseUrl: String = PreferencesRepository.DEFAULT_HITMOS_BASE_URL,
    val sortOption: TrackSortOption = TrackSortOption.DATE_ADDED,
    val selectedTab: LibraryTab = LibraryTab.TRACKS,
    val isSettingsFoldersOpen: Boolean = false,
    val openedFolderPath: String? = null,
    val openedFolderName: String? = null,
    val openedFolderTracks: List<Track> = emptyList(),
    val openedPlaylistId: String? = null,
    val openedPlaylistName: String? = null,
    val isOpenedPlaylistFavorites: Boolean = false,
    val isOpenedPlaylistRecent: Boolean = false,
    val isOpenedPlaylistMostPlayed: Boolean = false,
    val openedPlaylistTracks: List<Track> = emptyList(),
    val isSearchActive: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<Track> = emptyList()
)

private data class ScanState(
    val hasAudioPermission: Boolean = false,
    val isScanning: Boolean = false,
    val isRefreshing: Boolean = false,
    val hasScannedOnce: Boolean = false,
    val scanErrorMessage: String? = null,
    val allTracks: List<Track> = emptyList()
)

private data class LibraryControlsState(
    val selectedTab: LibraryTab = LibraryTab.TRACKS,
    val isSettingsFoldersOpen: Boolean = false,
    val openedFolderPath: String? = null,
    val openedPlaylistId: String? = null,
    val isSearchActive: Boolean = false,
    val searchQuery: String = ""
)

private data class CachedLibraryData(
    val hasAudioPermission: Boolean = false,
    val isScanning: Boolean = false,
    val isRefreshing: Boolean = false,
    val hasCompletedInitialScan: Boolean = false,
    val scanErrorMessage: String? = null,
    val totalTracksOnDevice: Int = 0,
    val visibleTracks: List<Track> = emptyList(),
    val favoriteTracks: List<Track> = emptyList(),
    val favoriteOnlineTracks: List<OnlineTrack> = emptyList(),
    val favoriteOnlineTrackIds: Set<Long> = emptySet(),
    val favoriteMatchKeys: Set<String> = emptySet(),
    val recentlyPlayedTracks: List<Track> = emptyList(),
    val mostPlayedTracks: List<Track> = emptyList(),
    val trackPlayCounts: Map<String, Int> = emptyMap(),
    val playlists: List<PlaylistSummary> = emptyList(),
    val visibleFolders: List<AudioFolder> = emptyList(),
    val allFolders: List<AudioFolder> = emptyList(),
    val whitelistConfigured: Boolean = false,
    val allowedFolders: Set<String> = emptySet(),
    val favoriteTrackKeys: Set<String> = emptySet(),
    val hiddenTrackKeys: Set<String> = emptySet(),
    val showShortTracks: Boolean = false,
    val amoledMode: Boolean = false,
    val dynamicColorsEnabled: Boolean = true,
    val hitmosBaseUrl: String = PreferencesRepository.DEFAULT_HITMOS_BASE_URL,
    val sortOption: TrackSortOption = TrackSortOption.DATE_ADDED
)

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = PreferencesRepository(application)
    private val scanner = MediaStoreScanner(application.contentResolver)

    private val _scanState = MutableStateFlow(ScanState())
    private val _controlsState = MutableStateFlow(LibraryControlsState())

    private var observerRegistered = false
    private var debounceScanJob: Job? = null
    private var lastScanFinishedElapsedMs = 0L

    private val mediaStoreObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            scheduleDebouncedRescan()
        }

        override fun onChange(selfChange: Boolean, uri: Uri?) {
            scheduleDebouncedRescan()
        }
    }

    private val russianCollator: Collator = Collator.getInstance(Locale.forLanguageTag("ru")).apply {
        strength = Collator.PRIMARY
    }

    private val cachedLibraryFlow = combine(
        _scanState,
        preferences.preferencesFlow
    ) { scan, prefs ->
        val activeTracks = if (prefs.hiddenTrackKeys.isEmpty()) {
            scan.allTracks
        } else {
            scan.allTracks.filterNot { it.stableKey in prefs.hiddenTrackKeys }
        }

        val allFolders = buildSortedFolders(activeTracks)

        val filteredTracks = if (prefs.whitelistConfigured) {
            activeTracks.filter { it.folderPath in prefs.allowedFolders }
        } else {
            activeTracks
        }

        val sortedVisibleTracks = sortTracks(filteredTracks, prefs.sortOption)
        val visibleFolders = buildSortedFolders(filteredTracks)

        // Сопоставляем сохранённые онлайн-избранные с локальными файлами, чтобы при наличии
        // скачанной копии играть её офлайн без дублей.
        val localByFileName = HashMap<String, Track>(sortedVisibleTracks.size)
        val localByMatchKey = HashMap<String, Track>(sortedVisibleTracks.size)
        sortedVisibleTracks.forEach { track ->
            val fileKey = track.displayName.trim().lowercase(Locale.ROOT)
            if (fileKey.isNotEmpty()) {
                localByFileName.putIfAbsent(fileKey, track)
            }
            val matchKey = normalizeTrackMatchKey(track.artist, track.title)
            if (matchKey.isNotEmpty()) {
                localByMatchKey.putIfAbsent(matchKey, track)
            }
        }

        val effectiveFavoriteKeys = prefs.favoriteTrackKeys.toMutableSet()
        val combinedFavorites = ArrayList<Track>()
        val addedStableKeys = HashSet<String>()

        sortedVisibleTracks.forEach { track ->
            if (track.stableKey in prefs.favoriteTrackKeys && addedStableKeys.add(track.stableKey)) {
                combinedFavorites.add(track)
            }
        }

        prefs.favoriteOnlineTracks.forEach { onlineTrack ->
            val expectedFile = HitmosRepository.buildTrackFileName(onlineTrack).lowercase(Locale.ROOT)
            val matchKey = normalizeTrackMatchKey(onlineTrack.artist, onlineTrack.title)
            val localMatch = localByFileName[expectedFile]
                ?: matchKey.takeIf { it.isNotEmpty() }?.let { localByMatchKey[it] }

            if (localMatch != null) {
                effectiveFavoriteKeys.add(localMatch.stableKey)
                if (addedStableKeys.add(localMatch.stableKey)) {
                    combinedFavorites.add(localMatch)
                }
            } else {
                val asTrack = onlineTrack.toFavoriteTrack()
                effectiveFavoriteKeys.add(asTrack.stableKey)
                if (addedStableKeys.add(asTrack.stableKey)) {
                    combinedFavorites.add(asTrack)
                }
            }
        }

        val favoriteTracks = sortTracks(combinedFavorites, prefs.sortOption)
        val favoriteOnlineTrackIds = prefs.favoriteOnlineTracks.mapTo(HashSet()) { it.id }
        val favoriteMatchKeys = HashSet<String>(favoriteTracks.size)
        favoriteTracks.forEach { track ->
            val key = normalizeTrackMatchKey(track.artist, track.title)
            if (key.isNotEmpty()) favoriteMatchKeys.add(key)
        }

        val tracksByKey = sortedVisibleTracks.associateBy { it.stableKey }
        val playlistSummaries = prefs.playlists.map { playlist ->
            val resolvedTracks = playlist.trackKeys.mapNotNull { key -> tracksByKey[key] }
            PlaylistSummary(
                playlist = playlist,
                tracks = resolvedTracks
            )
        }

        val recentlyPlayedTracks = prefs.recentTrackKeys.mapNotNull { key -> tracksByKey[key] }
        val mostPlayedTracks = prefs.trackPlayCounts.entries
            .asSequence()
            .filter { it.value > 0 }
            .mapNotNull { (key, count) -> tracksByKey[key]?.let { it to count } }
            .sortedWith { a, b ->
                val countCmp = b.second.compareTo(a.second)
                if (countCmp != 0) countCmp else russianCollator.compare(a.first.title, b.first.title)
            }
            .take(MOST_PLAYED_LIMIT)
            .map { it.first }
            .toList()

        CachedLibraryData(
            hasAudioPermission = scan.hasAudioPermission,
            isScanning = scan.isScanning,
            isRefreshing = scan.isRefreshing,
            hasCompletedInitialScan = scan.hasScannedOnce,
            scanErrorMessage = scan.scanErrorMessage,
            totalTracksOnDevice = activeTracks.size,
            visibleTracks = sortedVisibleTracks,
            favoriteTracks = favoriteTracks,
            favoriteOnlineTracks = prefs.favoriteOnlineTracks,
            favoriteOnlineTrackIds = favoriteOnlineTrackIds,
            favoriteMatchKeys = favoriteMatchKeys,
            recentlyPlayedTracks = recentlyPlayedTracks,
            mostPlayedTracks = mostPlayedTracks,
            trackPlayCounts = prefs.trackPlayCounts,
            playlists = playlistSummaries,
            visibleFolders = visibleFolders,
            allFolders = allFolders,
            whitelistConfigured = prefs.whitelistConfigured,
            allowedFolders = prefs.allowedFolders,
            favoriteTrackKeys = effectiveFavoriteKeys,
            hiddenTrackKeys = prefs.hiddenTrackKeys,
            showShortTracks = prefs.showShortTracks,
            amoledMode = prefs.amoledMode,
            dynamicColorsEnabled = prefs.dynamicColorsEnabled,
            hitmosBaseUrl = prefs.hitmosBaseUrl,
            sortOption = prefs.sortOption
        )
    }.flowOn(Dispatchers.Default)

    val uiState: StateFlow<LibraryUiState> = combine(
        cachedLibraryFlow,
        _controlsState
    ) { cached, controls ->
        val validOpenedFolder = controls.openedFolderPath?.takeIf { path ->
            cached.visibleFolders.any { it.path == path }
        }
        val openedFolderName = validOpenedFolder?.let { path ->
            cached.visibleFolders.firstOrNull { it.path == path }?.displayName
        }
        val openedFolderTracks = if (validOpenedFolder != null) {
            cached.visibleTracks.filter { it.folderPath == validOpenedFolder }
        } else {
            emptyList()
        }

        val isOpenedFavorites = controls.openedPlaylistId == FAVORITES_PLAYLIST_ID
        val isOpenedRecent = controls.openedPlaylistId == RECENT_PLAYLIST_ID
        val isOpenedMostPlayed = controls.openedPlaylistId == MOST_PLAYED_PLAYLIST_ID
        val isSpecialPlaylist = isOpenedFavorites || isOpenedRecent || isOpenedMostPlayed

        val openedPlaylistSummary = if (!isSpecialPlaylist && controls.openedPlaylistId != null) {
            cached.playlists.firstOrNull { it.id == controls.openedPlaylistId }
        } else {
            null
        }
        val validOpenedPlaylistId = when {
            isSpecialPlaylist -> controls.openedPlaylistId
            openedPlaylistSummary != null -> openedPlaylistSummary.id
            else -> null
        }
        val openedPlaylistTracks = when {
            isOpenedFavorites -> cached.favoriteTracks
            isOpenedRecent -> cached.recentlyPlayedTracks
            isOpenedMostPlayed -> cached.mostPlayedTracks
            openedPlaylistSummary != null -> openedPlaylistSummary.tracks
            else -> emptyList()
        }

        val query = controls.searchQuery.trim()
        val searchResults = if (controls.isSearchActive && query.isNotEmpty()) {
            cached.visibleTracks.filter { track ->
                track.title.contains(query, ignoreCase = true) ||
                    track.artist.contains(query, ignoreCase = true) ||
                    track.album.contains(query, ignoreCase = true) ||
                    track.folderName.contains(query, ignoreCase = true)
            }
        } else {
            emptyList()
        }

        LibraryUiState(
            hasAudioPermission = cached.hasAudioPermission,
            isScanning = cached.isScanning,
            isRefreshing = cached.isRefreshing,
            hasCompletedInitialScan = cached.hasCompletedInitialScan,
            scanErrorMessage = cached.scanErrorMessage,
            totalTracksOnDevice = cached.totalTracksOnDevice,
            visibleTracks = cached.visibleTracks,
            favoriteTracks = cached.favoriteTracks,
            favoriteOnlineTracks = cached.favoriteOnlineTracks,
            favoriteOnlineTrackIds = cached.favoriteOnlineTrackIds,
            favoriteMatchKeys = cached.favoriteMatchKeys,
            recentlyPlayedTracks = cached.recentlyPlayedTracks,
            mostPlayedTracks = cached.mostPlayedTracks,
            trackPlayCounts = cached.trackPlayCounts,
            playlists = cached.playlists,
            visibleFolders = cached.visibleFolders,
            allFolders = cached.allFolders,
            whitelistConfigured = cached.whitelistConfigured,
            allowedFolders = cached.allowedFolders,
            favoriteTrackKeys = cached.favoriteTrackKeys,
            hiddenTrackKeys = cached.hiddenTrackKeys,
            showShortTracks = cached.showShortTracks,
            amoledMode = cached.amoledMode,
            dynamicColorsEnabled = cached.dynamicColorsEnabled,
            hitmosBaseUrl = cached.hitmosBaseUrl,
            sortOption = cached.sortOption,
            selectedTab = controls.selectedTab,
            isSettingsFoldersOpen = controls.isSettingsFoldersOpen || validOpenedFolder != null,
            openedFolderPath = validOpenedFolder,
            openedFolderName = openedFolderName,
            openedFolderTracks = openedFolderTracks,
            openedPlaylistId = validOpenedPlaylistId,
            openedPlaylistName = openedPlaylistSummary?.name,
            isOpenedPlaylistFavorites = isOpenedFavorites,
            isOpenedPlaylistRecent = isOpenedRecent,
            isOpenedPlaylistMostPlayed = isOpenedMostPlayed,
            openedPlaylistTracks = openedPlaylistTracks,
            isSearchActive = controls.isSearchActive,
            searchQuery = controls.searchQuery,
            searchResults = searchResults
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = LibraryUiState()
        )

    fun onPermissionStatusChanged(granted: Boolean) {
        val current = _scanState.value
        _scanState.update { it.copy(hasAudioPermission = granted) }
        if (granted) {
            registerObserverIfNeeded()
            if (!current.hasAudioPermission || !current.hasScannedOnce) {
                rescanLibrary(showPullIndicator = false)
            }
        } else {
            unregisterObserverIfNeeded()
        }
    }

    fun onResumeRescanIfNeeded() {
        val current = _scanState.value
        if (!current.hasAudioPermission || !current.hasScannedOnce || current.isScanning) return
        if (SystemClock.elapsedRealtime() - lastScanFinishedElapsedMs < RESUME_RESCAN_COOLDOWN_MS) return
        rescanLibrary(showPullIndicator = false)
    }

    fun rescanLibrary(showPullIndicator: Boolean = false) {
        val current = _scanState.value
        if (!current.hasAudioPermission || current.isScanning) return

        viewModelScope.launch {
            _scanState.update {
                it.copy(
                    isScanning = true,
                    isRefreshing = showPullIndicator,
                    scanErrorMessage = null
                )
            }
            try {
                val showShort = preferences.readShowShortTracks()
                val minDuration = if (showShort) {
                    MediaStoreScanner.SHORT_TRACKS_MIN_DURATION_MS
                } else {
                    MediaStoreScanner.DEFAULT_MIN_DURATION_MS
                }
                val scanned = scanner.scanAudio(minDurationMs = minDuration)
                lastScanFinishedElapsedMs = SystemClock.elapsedRealtime()
                _scanState.update {
                    it.copy(
                        allTracks = scanned,
                        isScanning = false,
                        isRefreshing = false,
                        hasScannedOnce = true,
                        scanErrorMessage = null
                    )
                }
            } catch (e: SecurityException) {
                _scanState.update {
                    it.copy(
                        isScanning = false,
                        isRefreshing = false,
                        hasScannedOnce = true,
                        scanErrorMessage = "Нет доступа к медиатеке: ${e.message ?: "ошибка прав"}"
                    )
                }
            } catch (e: Exception) {
                _scanState.update {
                    it.copy(
                        isScanning = false,
                        isRefreshing = false,
                        hasScannedOnce = true,
                        scanErrorMessage = "Не удалось просканировать музыку: ${e.message ?: "ошибка чтения"}"
                    )
                }
            }
        }
    }

    private fun scheduleDebouncedRescan() {
        if (!_scanState.value.hasAudioPermission) return
        debounceScanJob?.cancel()
        debounceScanJob = viewModelScope.launch {
            delay(1_500L)
            rescanLibrary(showPullIndicator = false)
        }
    }

    private fun registerObserverIfNeeded() {
        if (observerRegistered) return
        runCatching {
            getApplication<Application>().contentResolver.registerContentObserver(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                true,
                mediaStoreObserver
            )
            observerRegistered = true
        }
    }

    private fun unregisterObserverIfNeeded() {
        if (!observerRegistered) return
        runCatching {
            getApplication<Application>().contentResolver.unregisterContentObserver(mediaStoreObserver)
        }
        observerRegistered = false
    }

    fun selectTab(tab: LibraryTab) {
        _controlsState.update { current ->
            val keepSettingsNav = tab == LibraryTab.SETTINGS && current.selectedTab != LibraryTab.SETTINGS
            val keepPlaylist = tab == LibraryTab.PLAYLISTS && current.selectedTab != LibraryTab.PLAYLISTS
            current.copy(
                selectedTab = tab,
                isSettingsFoldersOpen = if (keepSettingsNav) current.isSettingsFoldersOpen else false,
                openedFolderPath = if (keepSettingsNav) current.openedFolderPath else null,
                openedPlaylistId = if (keepPlaylist) current.openedPlaylistId else null,
                isSearchActive = false,
                searchQuery = ""
            )
        }
    }

    fun openSettingsFolders() {
        _controlsState.update {
            it.copy(
                selectedTab = LibraryTab.SETTINGS,
                isSettingsFoldersOpen = true,
                openedFolderPath = null
            )
        }
    }

    fun closeSettingsFolders() {
        _controlsState.update {
            it.copy(
                isSettingsFoldersOpen = false,
                openedFolderPath = null
            )
        }
    }

    fun openFolder(folderPath: String) {
        _controlsState.update {
            it.copy(
                selectedTab = LibraryTab.SETTINGS,
                isSettingsFoldersOpen = true,
                openedFolderPath = folderPath
            )
        }
    }

    fun navigateToFolder(folderPath: String) {
        if (folderPath.isBlank()) return
        _controlsState.update {
            it.copy(
                selectedTab = LibraryTab.SETTINGS,
                isSettingsFoldersOpen = true,
                openedFolderPath = folderPath,
                isSearchActive = false,
                searchQuery = ""
            )
        }
    }

    fun closeFolder() {
        _controlsState.update {
            it.copy(
                isSettingsFoldersOpen = true,
                openedFolderPath = null
            )
        }
    }

    fun openFavoritesPlaylist() {
        _controlsState.update {
            it.copy(
                selectedTab = LibraryTab.PLAYLISTS,
                openedPlaylistId = FAVORITES_PLAYLIST_ID
            )
        }
    }

    fun openRecentlyPlayedPlaylist() {
        _controlsState.update {
            it.copy(
                selectedTab = LibraryTab.PLAYLISTS,
                openedPlaylistId = RECENT_PLAYLIST_ID
            )
        }
    }

    fun openMostPlayedPlaylist() {
        _controlsState.update {
            it.copy(
                selectedTab = LibraryTab.PLAYLISTS,
                openedPlaylistId = MOST_PLAYED_PLAYLIST_ID
            )
        }
    }

    fun openPlaylist(playlistId: String) {
        _controlsState.update {
            it.copy(
                selectedTab = LibraryTab.PLAYLISTS,
                openedPlaylistId = playlistId
            )
        }
    }

    fun closePlaylist() {
        _controlsState.update { it.copy(openedPlaylistId = null) }
    }

    fun setSearchActive(active: Boolean) {
        _controlsState.update {
            it.copy(
                isSearchActive = active,
                searchQuery = if (active) it.searchQuery else ""
            )
        }
    }

    fun onSearchQueryChange(query: String) {
        _controlsState.update { it.copy(searchQuery = query) }
    }

    fun saveAllowedFolders(folders: Set<String>) {
        viewModelScope.launch {
            preferences.saveAllowedFolders(folders)
        }
    }

    fun resetFolderWhitelist() {
        viewModelScope.launch {
            preferences.resetFolderWhitelist()
        }
    }

    fun setAmoledMode(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setAmoledMode(enabled)
        }
    }

    fun setDynamicColorsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setDynamicColorsEnabled(enabled)
        }
    }

    fun setHitmosBaseUrl(url: String, onSaved: ((String) -> Unit)? = null) {
        viewModelScope.launch {
            val saved = preferences.setHitmosBaseUrl(url)
            onSaved?.invoke(saved)
        }
    }

    fun resetHitmosBaseUrl() {
        viewModelScope.launch {
            preferences.resetHitmosBaseUrl()
        }
    }

    fun clearRecentHistory() {
        viewModelScope.launch {
            preferences.clearRecentHistory()
        }
    }

    fun clearPlayStats() {
        viewModelScope.launch {
            preferences.clearPlayStats()
        }
    }

    fun setShowShortTracks(show: Boolean) {
        viewModelScope.launch {
            preferences.setShowShortTracks(show)
            val minDuration = if (show) {
                MediaStoreScanner.SHORT_TRACKS_MIN_DURATION_MS
            } else {
                MediaStoreScanner.DEFAULT_MIN_DURATION_MS
            }
            if (_scanState.value.hasAudioPermission) {
                _scanState.update { it.copy(isScanning = true, scanErrorMessage = null) }
                try {
                    val scanned = scanner.scanAudio(minDurationMs = minDuration)
                    lastScanFinishedElapsedMs = SystemClock.elapsedRealtime()
                    _scanState.update {
                        it.copy(
                            allTracks = scanned,
                            isScanning = false,
                            hasScannedOnce = true
                        )
                    }
                } catch (e: Exception) {
                    _scanState.update {
                        it.copy(
                            isScanning = false,
                            hasScannedOnce = true,
                            scanErrorMessage = e.message ?: "Ошибка сканирования"
                        )
                    }
                }
            }
        }
    }

    fun toggleFavorite(stableKey: String) {
        val currentState = uiState.value
        val matchedTrack = currentState.favoriteTracks.firstOrNull { it.stableKey == stableKey }
            ?: currentState.visibleTracks.firstOrNull { it.stableKey == stableKey }
        if (matchedTrack != null) {
            toggleFavoriteTrack(matchedTrack)
        } else {
            viewModelScope.launch {
                preferences.toggleFavorite(stableKey)
            }
        }
    }

    fun toggleFavoriteTrack(track: Track) {
        val currentState = uiState.value
        viewModelScope.launch {
            if (track.isOnline) {
                val onlineId = track.onlineTrackId ?: return@launch
                val matchKey = normalizeTrackMatchKey(track.artist, track.title)
                preferences.removeFavoriteOnlineTrack(onlineId, matchKey)
            } else {
                val isCurrentlyFav = track.stableKey in currentState.favoriteTrackKeys
                if (isCurrentlyFav) {
                    preferences.setLocalFavorite(track.stableKey, false)
                    preferences.removeFavoriteOnlineTrackByMatch(track.artist, track.title)
                } else {
                    preferences.setLocalFavorite(track.stableKey, true)
                }
            }
        }
    }

    fun toggleOnlineFavorite(
        onlineTrack: OnlineTrack,
        onResult: ((Boolean) -> Unit)? = null
    ) {
        val currentState = uiState.value
        val expectedFile = HitmosRepository.buildTrackFileName(onlineTrack).lowercase(Locale.ROOT)
        val matchKey = normalizeTrackMatchKey(onlineTrack.artist, onlineTrack.title)
        val localMatch = currentState.visibleTracks.firstOrNull { local ->
            local.displayName.trim().lowercase(Locale.ROOT) == expectedFile ||
                (matchKey.isNotEmpty() && normalizeTrackMatchKey(local.artist, local.title) == matchKey)
        }

        val isCurrentlyFav = onlineTrack.id in currentState.favoriteOnlineTrackIds ||
            (matchKey.isNotEmpty() && matchKey in currentState.favoriteMatchKeys) ||
            (localMatch != null && localMatch.stableKey in currentState.favoriteTrackKeys)

        viewModelScope.launch {
            if (isCurrentlyFav) {
                preferences.removeFavoriteOnlineTrack(onlineTrack.id, matchKey)
                if (localMatch != null) {
                    preferences.setLocalFavorite(localMatch.stableKey, false)
                }
                onResult?.invoke(false)
            } else {
                if (localMatch != null) {
                    preferences.setLocalFavorite(localMatch.stableKey, true)
                } else {
                    preferences.addFavoriteOnlineTrack(onlineTrack)
                }
                onResult?.invoke(true)
            }
        }
    }

    fun hideTrack(stableKey: String) {
        viewModelScope.launch {
            preferences.hideTrack(stableKey)
        }
    }

    fun unhideTrack(stableKey: String) {
        viewModelScope.launch {
            preferences.unhideTrack(stableKey)
        }
    }

    fun setSortOption(option: TrackSortOption) {
        viewModelScope.launch {
            preferences.saveSortOption(option)
        }
    }

    fun createPlaylist(
        name: String,
        initialTrackKey: String? = null,
        onCreated: ((String) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val initialKeys = if (initialTrackKey.isNullOrBlank()) emptyList() else listOf(initialTrackKey)
            val created = preferences.createPlaylist(name, initialKeys)
            if (created != null) {
                onCreated?.invoke(created.name)
            }
        }
    }

    fun renamePlaylist(playlistId: String, newName: String) {
        viewModelScope.launch {
            preferences.renamePlaylist(playlistId, newName)
        }
    }

    fun deletePlaylist(playlistId: String) {
        if (_controlsState.value.openedPlaylistId == playlistId) {
            _controlsState.update { it.copy(openedPlaylistId = null) }
        }
        viewModelScope.launch {
            preferences.deletePlaylist(playlistId)
        }
    }

    fun toggleTrackInPlaylist(
        playlistId: String,
        trackKey: String,
        onResult: ((Boolean) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val added = preferences.toggleTrackInPlaylist(playlistId, trackKey)
            onResult?.invoke(added)
        }
    }

    fun addTracksToPlaylist(playlistId: String, trackKeys: List<String>) {
        viewModelScope.launch {
            preferences.addTracksToPlaylist(playlistId, trackKeys)
        }
    }

    fun removeTrackFromPlaylist(playlistId: String, trackKey: String) {
        viewModelScope.launch {
            preferences.removeTrackFromPlaylist(playlistId, trackKey)
        }
    }

    fun restoreTrackToPlaylist(playlistId: String, trackKey: String, visibleIndex: Int) {
        val summary = uiState.value.playlists.firstOrNull { it.id == playlistId } ?: return
        val visibleKeys = summary.tracks.map { it.stableKey }.filterNot { it == trackKey }.toMutableList()
        val insertIndex = visibleIndex.coerceIn(0, visibleKeys.size)
        visibleKeys.add(insertIndex, trackKey)

        val visibleSet = visibleKeys.toSet()
        val preservedHiddenKeys = summary.playlist.trackKeys.filterNot { it in visibleSet }
        viewModelScope.launch {
            preferences.reorderPlaylistTracks(playlistId, visibleKeys + preservedHiddenKeys)
        }
    }

    fun moveTrackInPlaylist(playlistId: String, fromIndex: Int, toIndex: Int) {
        val summary = uiState.value.playlists.firstOrNull { it.id == playlistId } ?: return
        val visibleKeys = summary.tracks.map { it.stableKey }.toMutableList()
        if (fromIndex !in visibleKeys.indices || toIndex !in visibleKeys.indices || fromIndex == toIndex) {
            return
        }
        val moved = visibleKeys.removeAt(fromIndex)
        visibleKeys.add(toIndex, moved)

        val visibleSet = visibleKeys.toSet()
        val preservedHiddenKeys = summary.playlist.trackKeys.filterNot { it in visibleSet }
        viewModelScope.launch {
            preferences.reorderPlaylistTracks(playlistId, visibleKeys + preservedHiddenKeys)
        }
    }

    override fun onCleared() {
        debounceScanJob?.cancel()
        unregisterObserverIfNeeded()
        super.onCleared()
    }

    private fun sortTracks(tracks: List<Track>, option: TrackSortOption): List<Track> {
        if (tracks.size <= 1) return tracks
        return when (option) {
            TrackSortOption.DATE_ADDED -> tracks.sortedByDescending { it.dateAddedSec }
            TrackSortOption.TITLE -> tracks.sortedWith { a, b ->
                val primary = russianCollator.compare(a.title, b.title)
                if (primary != 0) primary else russianCollator.compare(a.artist, b.artist)
            }
            TrackSortOption.ARTIST -> tracks.sortedWith { a, b ->
                val primary = russianCollator.compare(a.artist, b.artist)
                if (primary != 0) primary else russianCollator.compare(a.title, b.title)
            }
        }
    }

    private fun buildSortedFolders(tracks: List<Track>): List<AudioFolder> {
        return tracks
            .groupBy { it.folderPath }
            .map { (path, folderTracks) ->
                AudioFolder(
                    path = path,
                    displayName = path.substringAfterLast('/', path),
                    trackCount = folderTracks.size
                )
            }
            .sortedWith(
                compareBy<AudioFolder> { folder ->
                    val lower = folder.path.lowercase()
                    when {
                        lower == "music" || lower.startsWith("music/") -> 0
                        lower == "download" || lower.startsWith("download/") -> 1
                        else -> 2
                    }
                }.thenByDescending { it.trackCount }
                    .thenBy { it.path.lowercase() }
            )
    }

    companion object {
        const val FAVORITES_PLAYLIST_ID = "__sideb_favorites__"
        const val RECENT_PLAYLIST_ID = "__sideb_recent__"
        const val MOST_PLAYED_PLAYLIST_ID = "__sideb_most_played__"
        private const val MOST_PLAYED_LIMIT = 50
        private const val RESUME_RESCAN_COOLDOWN_MS = 3_000L
    }
}
