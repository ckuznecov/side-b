package app.sideb.player.ui.library

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.sideb.player.data.AudioFolder
import app.sideb.player.data.MediaStoreScanner
import app.sideb.player.data.PreferencesRepository
import app.sideb.player.data.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
    val hasAudioPermission: Boolean = false,
    val isScanning: Boolean = false,
    val hasCompletedInitialScan: Boolean = false,
    val totalTracksOnDevice: Int = 0,
    val visibleTracks: List<Track> = emptyList(),
    val allFolders: List<AudioFolder> = emptyList(),
    val whitelistConfigured: Boolean = false,
    val allowedFolders: Set<String> = emptySet(),
    val favoriteTrackIds: Set<Long> = emptySet()
)

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = PreferencesRepository(application)
    private val scanner = MediaStoreScanner(application.contentResolver)

    private val _hasAudioPermission = MutableStateFlow(false)
    private val _isScanning = MutableStateFlow(false)
    private val _hasScannedOnce = MutableStateFlow(false)
    private val _allTracks = MutableStateFlow<List<Track>>(emptyList())

    val uiState: StateFlow<LibraryUiState> = combine(
        _hasAudioPermission,
        _isScanning,
        _hasScannedOnce,
        _allTracks,
        preferences.preferencesFlow
    ) { hasPermission, isScanning, hasScannedOnce, allTracks, prefs ->
        val folders = buildSortedFolders(allTracks)
        val visibleTracks = if (prefs.whitelistConfigured) {
            allTracks.filter { it.folderPath in prefs.allowedFolders }
        } else {
            allTracks
        }

        LibraryUiState(
            hasAudioPermission = hasPermission,
            isScanning = isScanning,
            hasCompletedInitialScan = hasScannedOnce,
            totalTracksOnDevice = allTracks.size,
            visibleTracks = visibleTracks,
            allFolders = folders,
            whitelistConfigured = prefs.whitelistConfigured,
            allowedFolders = prefs.allowedFolders,
            favoriteTrackIds = prefs.favoriteTrackIds
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LibraryUiState()
    )

    fun onPermissionStatusChanged(granted: Boolean) {
        val wasGranted = _hasAudioPermission.value
        _hasAudioPermission.value = granted
        if (granted && (!wasGranted || !_hasScannedOnce.value)) {
            rescanLibrary()
        }
    }

    fun rescanLibrary() {
        if (!_hasAudioPermission.value || _isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            try {
                _allTracks.value = scanner.scanAudio()
            } finally {
                _isScanning.value = false
                _hasScannedOnce.value = true
            }
        }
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
