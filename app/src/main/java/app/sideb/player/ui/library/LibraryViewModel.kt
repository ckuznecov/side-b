package app.sideb.player.ui.library

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.sideb.player.data.AudioFolder
import app.sideb.player.data.MediaStoreScanner
import app.sideb.player.data.PreferencesRepository
import app.sideb.player.data.Track
import app.sideb.player.data.TrackSortOption
import kotlinx.coroutines.Dispatchers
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

enum class LibraryTab(val label: String) {
    TRACKS("Треки"),
    FOLDERS("Папки"),
    FAVORITES("Избранное")
}

data class LibraryUiState(
    val hasAudioPermission: Boolean = false,
    val isScanning: Boolean = false,
    val hasCompletedInitialScan: Boolean = false,
    val totalTracksOnDevice: Int = 0,
    val visibleTracks: List<Track> = emptyList(),
    val favoriteTracks: List<Track> = emptyList(),
    val visibleFolders: List<AudioFolder> = emptyList(),
    val allFolders: List<AudioFolder> = emptyList(),
    val whitelistConfigured: Boolean = false,
    val allowedFolders: Set<String> = emptySet(),
    val favoriteTrackIds: Set<Long> = emptySet(),
    val sortOption: TrackSortOption = TrackSortOption.DATE_ADDED,
    val selectedTab: LibraryTab = LibraryTab.TRACKS,
    val openedFolderPath: String? = null,
    val openedFolderName: String? = null,
    val openedFolderTracks: List<Track> = emptyList(),
    val isSearchActive: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<Track> = emptyList()
)

private data class ScanState(
    val hasAudioPermission: Boolean = false,
    val isScanning: Boolean = false,
    val hasScannedOnce: Boolean = false,
    val allTracks: List<Track> = emptyList()
)

private data class LibraryControlsState(
    val selectedTab: LibraryTab = LibraryTab.TRACKS,
    val openedFolderPath: String? = null,
    val isSearchActive: Boolean = false,
    val searchQuery: String = ""
)

private data class CachedLibraryData(
    val hasAudioPermission: Boolean = false,
    val isScanning: Boolean = false,
    val hasCompletedInitialScan: Boolean = false,
    val totalTracksOnDevice: Int = 0,
    val visibleTracks: List<Track> = emptyList(),
    val favoriteTracks: List<Track> = emptyList(),
    val visibleFolders: List<AudioFolder> = emptyList(),
    val allFolders: List<AudioFolder> = emptyList(),
    val whitelistConfigured: Boolean = false,
    val allowedFolders: Set<String> = emptySet(),
    val favoriteTrackIds: Set<Long> = emptySet(),
    val sortOption: TrackSortOption = TrackSortOption.DATE_ADDED
)

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = PreferencesRepository(application)
    private val scanner = MediaStoreScanner(application.contentResolver)

    private val _scanState = MutableStateFlow(ScanState())
    private val _controlsState = MutableStateFlow(LibraryControlsState())

    private val russianCollator: Collator = Collator.getInstance(Locale.forLanguageTag("ru")).apply {
        strength = Collator.PRIMARY
    }

    // Тяжёлая фильтрация, группировка и сортировка кэшируются отдельно от поиска и переключения папок
    private val cachedLibraryFlow = combine(
        _scanState,
        preferences.preferencesFlow
    ) { scan, prefs ->
        val activeTracks = if (prefs.hiddenTrackIds.isEmpty()) {
            scan.allTracks
        } else {
            scan.allTracks.filterNot { it.id in prefs.hiddenTrackIds }
        }

        val allFolders = buildSortedFolders(activeTracks)

        val filteredTracks = if (prefs.whitelistConfigured) {
            activeTracks.filter { it.folderPath in prefs.allowedFolders }
        } else {
            activeTracks
        }

        val sortedVisibleTracks = sortTracks(filteredTracks, prefs.sortOption)
        val visibleFolders = buildSortedFolders(filteredTracks)
        val favoriteTracks = sortedVisibleTracks.filter { it.id in prefs.favoriteTrackIds }

        CachedLibraryData(
            hasAudioPermission = scan.hasAudioPermission,
            isScanning = scan.isScanning,
            hasCompletedInitialScan = scan.hasScannedOnce,
            totalTracksOnDevice = activeTracks.size,
            visibleTracks = sortedVisibleTracks,
            favoriteTracks = favoriteTracks,
            visibleFolders = visibleFolders,
            allFolders = allFolders,
            whitelistConfigured = prefs.whitelistConfigured,
            allowedFolders = prefs.allowedFolders,
            favoriteTrackIds = prefs.favoriteTrackIds,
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
            hasCompletedInitialScan = cached.hasCompletedInitialScan,
            totalTracksOnDevice = cached.totalTracksOnDevice,
            visibleTracks = cached.visibleTracks,
            favoriteTracks = cached.favoriteTracks,
            visibleFolders = cached.visibleFolders,
            allFolders = cached.allFolders,
            whitelistConfigured = cached.whitelistConfigured,
            allowedFolders = cached.allowedFolders,
            favoriteTrackIds = cached.favoriteTrackIds,
            sortOption = cached.sortOption,
            selectedTab = controls.selectedTab,
            openedFolderPath = validOpenedFolder,
            openedFolderName = openedFolderName,
            openedFolderTracks = openedFolderTracks,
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
        if (granted && (!current.hasAudioPermission || !current.hasScannedOnce)) {
            rescanLibrary()
        }
    }

    fun rescanLibrary() {
        val current = _scanState.value
        if (!current.hasAudioPermission || current.isScanning) return

        viewModelScope.launch {
            _scanState.update { it.copy(isScanning = true) }
            try {
                val scanned = scanner.scanAudio()
                _scanState.update {
                    it.copy(
                        allTracks = scanned,
                        isScanning = false,
                        hasScannedOnce = true
                    )
                }
            } catch (_: Exception) {
                _scanState.update {
                    it.copy(
                        isScanning = false,
                        hasScannedOnce = true
                    )
                }
            }
        }
    }

    fun selectTab(tab: LibraryTab) {
        _controlsState.update { current ->
            val keepFolder = tab == LibraryTab.FOLDERS && current.selectedTab != LibraryTab.FOLDERS
            current.copy(
                selectedTab = tab,
                openedFolderPath = if (keepFolder) current.openedFolderPath else null,
                isSearchActive = false,
                searchQuery = ""
            )
        }
    }

    fun openFolder(folderPath: String) {
        _controlsState.update {
            it.copy(
                selectedTab = LibraryTab.FOLDERS,
                openedFolderPath = folderPath
            )
        }
    }

    fun navigateToFolder(folderPath: String) {
        if (folderPath.isBlank()) return
        _controlsState.update {
            it.copy(
                selectedTab = LibraryTab.FOLDERS,
                openedFolderPath = folderPath,
                isSearchActive = false,
                searchQuery = ""
            )
        }
    }

    fun closeFolder() {
        _controlsState.update { it.copy(openedFolderPath = null) }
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

    fun toggleFavorite(trackId: Long) {
        viewModelScope.launch {
            preferences.toggleFavorite(trackId)
        }
    }

    fun hideTrack(trackId: Long) {
        viewModelScope.launch {
            preferences.hideTrack(trackId)
        }
    }

    fun unhideTrack(trackId: Long) {
        viewModelScope.launch {
            preferences.unhideTrack(trackId)
        }
    }

    fun setSortOption(option: TrackSortOption) {
        viewModelScope.launch {
            preferences.saveSortOption(option)
        }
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
}
