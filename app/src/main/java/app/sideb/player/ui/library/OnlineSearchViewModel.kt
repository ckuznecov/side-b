package app.sideb.player.ui.library

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.sideb.player.R
import app.sideb.player.data.HitmosDownloadResult
import app.sideb.player.data.HitmosRepository
import app.sideb.player.data.HitmosSearchResult
import app.sideb.player.data.OnlineTrack
import app.sideb.player.data.PreferencesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class OnlineSearchStatus {
    IDLE,
    LOADING,
    SUCCESS,
    EMPTY,
    GEO_BLOCKED,
    ERROR
}

sealed interface OnlineDownloadState {
    data object Idle : OnlineDownloadState
    data class Downloading(val progress: Float) : OnlineDownloadState
    data object Downloaded : OnlineDownloadState
    data class Error(val message: String) : OnlineDownloadState
}

data class OnlineSearchUiState(
    val query: String = "",
    val lastSearchedQuery: String = "",
    val baseUrl: String = PreferencesRepository.DEFAULT_HITMOS_BASE_URL,
    val status: OnlineSearchStatus = OnlineSearchStatus.IDLE,
    val results: List<OnlineTrack> = emptyList(),
    val errorMessage: String? = null,
    val downloadStates: Map<Long, OnlineDownloadState> = emptyMap()
) {
    val isLoading: Boolean
        get() = status == OnlineSearchStatus.LOADING
}

class OnlineSearchViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = PreferencesRepository(application)
    private val repository = HitmosRepository(application)

    private val _uiState = MutableStateFlow(OnlineSearchUiState())
    val uiState: StateFlow<OnlineSearchUiState> = _uiState.asStateFlow()

    private val _messageEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messageEvents: SharedFlow<String> = _messageEvents.asSharedFlow()

    private val _downloadCompletedEvents = MutableSharedFlow<OnlineTrack>(extraBufferCapacity = 8)
    val downloadCompletedEvents: SharedFlow<OnlineTrack> = _downloadCompletedEvents.asSharedFlow()

    private var searchJob: Job? = null
    private val downloadJobs = mutableMapOf<Long, Job>()
    private val knownTracks = LinkedHashMap<Long, OnlineTrack>()

    init {
        viewModelScope.launch {
            preferences.preferencesFlow
                .map { it.hitmosBaseUrl }
                .distinctUntilChanged()
                .collectLatest { url ->
                    _uiState.update { it.copy(baseUrl = url) }
                }
        }
    }

    fun onQueryChange(newQuery: String) {
        val limited = if (newQuery.length <= 120) newQuery else newQuery.take(120)
        _uiState.update { state ->
            if (limited.isBlank()) {
                searchJob?.cancel()
                state.copy(
                    query = "",
                    lastSearchedQuery = "",
                    status = OnlineSearchStatus.IDLE,
                    results = emptyList(),
                    errorMessage = null
                )
            } else {
                state.copy(query = limited)
            }
        }
    }

    fun search(explicitQuery: String? = null) {
        val targetQuery = (explicitQuery ?: _uiState.value.query).trim()
        if (targetQuery.length < 2) {
            _messageEvents.tryEmit(getApplication<Application>().getString(R.string.online_query_too_short))
            return
        }

        val currentBaseUrl = _uiState.value.baseUrl
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    query = targetQuery,
                    lastSearchedQuery = targetQuery,
                    status = OnlineSearchStatus.LOADING,
                    errorMessage = null
                )
            }

            when (val result = repository.searchTracks(targetQuery, currentBaseUrl)) {
                is HitmosSearchResult.Success -> {
                    result.tracks.forEach { track ->
                        knownTracks[track.id] = track
                    }
                    trimKnownTracks()
                    _uiState.update { state ->
                        state.copy(
                            status = if (result.tracks.isEmpty()) {
                                OnlineSearchStatus.EMPTY
                            } else {
                                OnlineSearchStatus.SUCCESS
                            },
                            results = result.tracks,
                            errorMessage = null
                        )
                    }
                }

                is HitmosSearchResult.GeoBlocked -> {
                    _uiState.update { state ->
                        state.copy(
                            status = OnlineSearchStatus.GEO_BLOCKED,
                            results = emptyList(),
                            errorMessage = getApplication<Application>().getString(
                                R.string.online_error_geo_blocked_body
                            )
                        )
                    }
                }

                is HitmosSearchResult.Error -> {
                    _uiState.update { state ->
                        state.copy(
                            status = OnlineSearchStatus.ERROR,
                            results = emptyList(),
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun refreshCurrentSearch() {
        val query = _uiState.value.lastSearchedQuery.ifBlank { _uiState.value.query }.trim()
        if (query.length >= 2) {
            search(query)
        }
    }

    fun findKnownTrack(trackId: Long): OnlineTrack? {
        return knownTracks[trackId] ?: _uiState.value.results.firstOrNull { it.id == trackId }
    }

    fun downloadTrack(track: OnlineTrack) {
        val existingJob = downloadJobs[track.id]
        if (existingJob?.isActive == true) {
            return
        }

        knownTracks[track.id] = track
        val baseUrl = _uiState.value.baseUrl

        val job = viewModelScope.launch {
            updateDownloadState(track.id, OnlineDownloadState.Downloading(progress = -1f))
            try {
                val result = repository.downloadTrack(
                    track = track,
                    baseUrl = baseUrl,
                    onProgress = { progress ->
                        updateDownloadState(track.id, OnlineDownloadState.Downloading(progress))
                    }
                )
                when (result) {
                    is HitmosDownloadResult.Success -> {
                        preferences.ensureFolderAllowedIfWhitelisted(result.folderPath)
                        updateDownloadState(track.id, OnlineDownloadState.Downloaded)
                        _downloadCompletedEvents.tryEmit(track)
                        _messageEvents.tryEmit(
                            getApplication<Application>().getString(
                                R.string.snackbar_online_downloaded,
                                track.title
                            )
                        )
                    }

                    is HitmosDownloadResult.Error -> {
                        updateDownloadState(track.id, OnlineDownloadState.Error(result.message))
                        _messageEvents.tryEmit(result.message)
                    }
                }
            } catch (e: CancellationException) {
                updateDownloadState(track.id, OnlineDownloadState.Idle)
                throw e
            } finally {
                downloadJobs.remove(track.id)
            }
        }

        downloadJobs[track.id] = job
    }

    fun cancelDownload(trackId: Long) {
        downloadJobs.remove(trackId)?.cancel()
        updateDownloadState(trackId, OnlineDownloadState.Idle)
    }

    private fun updateDownloadState(trackId: Long, state: OnlineDownloadState) {
        _uiState.update { current ->
            current.copy(
                downloadStates = current.downloadStates + (trackId to state)
            )
        }
    }

    private fun trimKnownTracks() {
        while (knownTracks.size > MAX_KNOWN_TRACKS) {
            val firstKey = knownTracks.keys.firstOrNull() ?: break
            knownTracks.remove(firstKey)
        }
    }

    override fun onCleared() {
        searchJob?.cancel()
        downloadJobs.values.forEach { it.cancel() }
        downloadJobs.clear()
        super.onCleared()
    }

    companion object {
        private const val MAX_KNOWN_TRACKS = 300
    }
}
