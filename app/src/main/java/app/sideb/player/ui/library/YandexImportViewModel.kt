package app.sideb.player.ui.library

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.sideb.player.data.ImportedTrackEntry
import app.sideb.player.data.OnlineMusicAggregator
import app.sideb.player.data.OnlineTrack
import app.sideb.player.data.PreferencesRepository
import app.sideb.player.data.Track
import app.sideb.player.data.VkMusicImportRepository
import app.sideb.player.data.YandexMusicImportRepository
import app.sideb.player.data.YandexPlaylistLoadResult
import app.sideb.player.data.normalizeTrackMatchKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MusicImportSource {
    YANDEX,
    VK
}

enum class YandexImportStage {
    IDLE,
    LOADING_PLAYLIST,
    MATCHING,
    COMPLETED,
    ERROR
}

data class YandexImportUiState(
    val selectedSource: MusicImportSource = MusicImportSource.YANDEX,
    val urlInput: String = "",
    val vkUrlInput: String = "",
    val stage: YandexImportStage = YandexImportStage.IDLE,
    val playlistTitle: String = "",
    val totalTracks: Int = 0,
    val processedCount: Int = 0,
    val addedOnlineCount: Int = 0,
    val addedLocalCount: Int = 0,
    val alreadyFavoriteCount: Int = 0,
    val notFoundTracks: List<ImportedTrackEntry> = emptyList(),
    val currentTrackLabel: String = "",
    val wasStoppedEarly: Boolean = false,
    val errorMessage: String? = null
) {
    val isRunning: Boolean
        get() = stage == YandexImportStage.LOADING_PLAYLIST || stage == YandexImportStage.MATCHING

    val progressFraction: Float
        get() = if (totalTracks > 0) {
            (processedCount.toFloat() / totalTracks.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val totalAddedCount: Int
        get() = addedOnlineCount + addedLocalCount
}

class YandexImportViewModel(application: Application) : AndroidViewModel(application) {

    private val yandexRepo = YandexMusicImportRepository()
    private val vkRepo = VkMusicImportRepository()
    private val aggregator = OnlineMusicAggregator(application)
    private val preferences = PreferencesRepository(application)

    private val _uiState = MutableStateFlow(YandexImportUiState())
    val uiState: StateFlow<YandexImportUiState> = _uiState.asStateFlow()

    private var importJob: Job? = null
    @Volatile
    private var stopRequested = false

    fun onSelectSource(source: MusicImportSource) {
        if (_uiState.value.isRunning) return
        _uiState.update { state ->
            val nextStage = if (state.stage == YandexImportStage.ERROR) YandexImportStage.IDLE else state.stage
            state.copy(
                selectedSource = source,
                stage = nextStage,
                errorMessage = null
            )
        }
    }

    fun onUrlChange(newUrl: String) {
        val limited = if (newUrl.length <= 512) newUrl else newUrl.take(512)
        _uiState.update { state ->
            if (state.stage == YandexImportStage.ERROR) {
                state.copy(urlInput = limited, stage = YandexImportStage.IDLE, errorMessage = null)
            } else {
                state.copy(urlInput = limited)
            }
        }
    }

    fun onVkUrlChange(newUrl: String) {
        val limited = if (newUrl.length <= 512) newUrl else newUrl.take(512)
        _uiState.update { state ->
            if (state.stage == YandexImportStage.ERROR) {
                state.copy(vkUrlInput = limited, stage = YandexImportStage.IDLE, errorMessage = null)
            } else {
                state.copy(vkUrlInput = limited)
            }
        }
    }

    fun startImport(
        localTracks: List<Track>,
        favoriteTrackKeys: Set<String>,
        favoriteMatchKeys: Set<String>
    ) {
        if (importJob?.isActive == true) return
        val rawUrl = _uiState.value.urlInput.trim()
        if (rawUrl.isEmpty()) {
            _uiState.update {
                it.copy(
                    stage = YandexImportStage.ERROR,
                    errorMessage = "Вставьте ссылку на плейлист или «Мне нравится» из Яндекс Музыки."
                )
            }
            return
        }

        stopRequested = false
        importJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    stage = YandexImportStage.LOADING_PLAYLIST,
                    playlistTitle = "",
                    totalTracks = 0,
                    processedCount = 0,
                    addedOnlineCount = 0,
                    addedLocalCount = 0,
                    alreadyFavoriteCount = 0,
                    notFoundTracks = emptyList(),
                    currentTrackLabel = "",
                    wasStoppedEarly = false,
                    errorMessage = null
                )
            }

            when (val loadResult = yandexRepo.loadPlaylistFromLink(rawUrl)) {
                is YandexPlaylistLoadResult.Error -> {
                    _uiState.update {
                        it.copy(
                            stage = YandexImportStage.ERROR,
                            errorMessage = loadResult.message
                        )
                    }
                }

                is YandexPlaylistLoadResult.Success -> {
                    matchAndSaveEntries(
                        playlistTitle = loadResult.payload.title,
                        tracks = loadResult.payload.tracks,
                        localTracks = localTracks,
                        favoriteTrackKeys = favoriteTrackKeys,
                        favoriteMatchKeys = favoriteMatchKeys
                    )
                }
            }
        }
    }

    fun startVkImport(
        localTracks: List<Track>,
        favoriteTrackKeys: Set<String>,
        favoriteMatchKeys: Set<String>
    ) {
        if (importJob?.isActive == true) return
        val rawUrl = _uiState.value.vkUrlInput.trim()
        if (rawUrl.isEmpty()) {
            _uiState.update {
                it.copy(
                    stage = YandexImportStage.ERROR,
                    errorMessage = "Вставьте ссылку на открытый плейлист VK."
                )
            }
            return
        }

        stopRequested = false
        importJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    stage = YandexImportStage.LOADING_PLAYLIST,
                    playlistTitle = "",
                    totalTracks = 0,
                    processedCount = 0,
                    addedOnlineCount = 0,
                    addedLocalCount = 0,
                    alreadyFavoriteCount = 0,
                    notFoundTracks = emptyList(),
                    currentTrackLabel = "",
                    wasStoppedEarly = false,
                    errorMessage = null
                )
            }

            when (val loadResult = vkRepo.loadPlaylistFromLink(rawUrl)) {
                is YandexPlaylistLoadResult.Error -> {
                    _uiState.update {
                        it.copy(
                            stage = YandexImportStage.ERROR,
                            errorMessage = loadResult.message
                        )
                    }
                }

                is YandexPlaylistLoadResult.Success -> {
                    matchAndSaveEntries(
                        playlistTitle = loadResult.payload.title,
                        tracks = loadResult.payload.tracks,
                        localTracks = localTracks,
                        favoriteTrackKeys = favoriteTrackKeys,
                        favoriteMatchKeys = favoriteMatchKeys
                    )
                }
            }
        }
    }

    fun startImportFromEntries(
        playlistTitle: String,
        tracks: List<ImportedTrackEntry>,
        localTracks: List<Track>,
        favoriteTrackKeys: Set<String>,
        favoriteMatchKeys: Set<String>
    ) {
        if (importJob?.isActive == true) return
        if (tracks.isEmpty()) {
            _uiState.update {
                it.copy(
                    stage = YandexImportStage.ERROR,
                    errorMessage = "Список треков пуст. Откройте «Мою музыку» или плейлист и нажмите «Собрать треки»."
                )
            }
            return
        }

        stopRequested = false
        importJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    stage = YandexImportStage.MATCHING,
                    playlistTitle = playlistTitle.ifBlank { "VK Музыка" },
                    totalTracks = tracks.size,
                    processedCount = 0,
                    addedOnlineCount = 0,
                    addedLocalCount = 0,
                    alreadyFavoriteCount = 0,
                    notFoundTracks = emptyList(),
                    currentTrackLabel = "",
                    wasStoppedEarly = false,
                    errorMessage = null
                )
            }

            matchAndSaveEntries(
                playlistTitle = playlistTitle.ifBlank { "VK Музыка" },
                tracks = tracks,
                localTracks = localTracks,
                favoriteTrackKeys = favoriteTrackKeys,
                favoriteMatchKeys = favoriteMatchKeys
            )
        }
    }

    private suspend fun matchAndSaveEntries(
        playlistTitle: String,
        tracks: List<ImportedTrackEntry>,
        localTracks: List<Track>,
        favoriteTrackKeys: Set<String>,
        favoriteMatchKeys: Set<String>
    ) {
        val localByMatchKey = HashMap<String, Track>(localTracks.size)
        localTracks.forEach { track ->
            val key = normalizeTrackMatchKey(track.artist, track.title)
            if (key.isNotEmpty()) {
                localByMatchKey.putIfAbsent(key, track)
            }
        }

        val knownFavoriteMatches = HashSet(favoriteMatchKeys)
        val hitmosBaseUrl = runCatching { preferences.readHitmosBaseUrl() }
            .getOrDefault(PreferencesRepository.DEFAULT_HITMOS_BASE_URL)

        _uiState.update {
            it.copy(
                stage = YandexImportStage.MATCHING,
                playlistTitle = playlistTitle,
                totalTracks = tracks.size
            )
        }

        val pendingOnlineBatch = ArrayList<OnlineTrack>(FLUSH_BATCH_SIZE)
        val pendingLocalKeys = ArrayList<String>(FLUSH_BATCH_SIZE)
        val notFound = ArrayList<ImportedTrackEntry>()

        var processed = 0
        var addedOnline = 0
        var addedLocal = 0
        var alreadyFav = 0
        var didNetworkSearchPrev = false

        suspend fun flushPending() {
            if (pendingOnlineBatch.isNotEmpty()) {
                preferences.addFavoriteOnlineTracksBatch(pendingOnlineBatch.toList())
                pendingOnlineBatch.clear()
            }
            if (pendingLocalKeys.isNotEmpty()) {
                preferences.addLocalFavoritesBatch(pendingLocalKeys.toList())
                pendingLocalKeys.clear()
            }
        }

        try {
            for (entry in tracks) {
                if (stopRequested) break

                _uiState.update {
                    it.copy(
                        currentTrackLabel = "${entry.artist} — ${entry.title}",
                        processedCount = processed,
                        addedOnlineCount = addedOnline,
                        addedLocalCount = addedLocal,
                        alreadyFavoriteCount = alreadyFav
                    )
                }

                val matchKey = normalizeTrackMatchKey(entry.artist, entry.title)
                val localMatch = matchKey.takeIf { it.isNotEmpty() }?.let { localByMatchKey[it] }

                when {
                    matchKey.isNotEmpty() && matchKey in knownFavoriteMatches -> {
                        alreadyFav++
                        didNetworkSearchPrev = false
                    }

                    localMatch != null -> {
                        if (localMatch.stableKey in favoriteTrackKeys) {
                            alreadyFav++
                        } else {
                            pendingLocalKeys.add(localMatch.stableKey)
                            addedLocal++
                        }
                        if (matchKey.isNotEmpty()) knownFavoriteMatches.add(matchKey)
                        didNetworkSearchPrev = false
                    }

                    else -> {
                        if (didNetworkSearchPrev) {
                            delay(SEARCH_THROTTLE_MS)
                        }
                        if (stopRequested) break

                        val matchedOnline = aggregator.findBestMatch(
                            artist = entry.artist,
                            title = entry.title,
                            durationSec = entry.durationSec,
                            fallbackCoverUrl = entry.coverUrl,
                            hitmosBaseUrl = hitmosBaseUrl
                        )
                        didNetworkSearchPrev = true

                        if (matchedOnline != null) {
                            pendingOnlineBatch.add(matchedOnline)
                            addedOnline++
                            if (matchKey.isNotEmpty()) knownFavoriteMatches.add(matchKey)
                        } else {
                            notFound.add(entry)
                        }
                    }
                }

                processed++
                if (pendingOnlineBatch.size + pendingLocalKeys.size >= FLUSH_BATCH_SIZE) {
                    flushPending()
                }

                _uiState.update {
                    it.copy(
                        processedCount = processed,
                        addedOnlineCount = addedOnline,
                        addedLocalCount = addedLocal,
                        alreadyFavoriteCount = alreadyFav,
                        notFoundTracks = notFound.toList()
                    )
                }
            }

            flushPending()

            _uiState.update {
                it.copy(
                    stage = YandexImportStage.COMPLETED,
                    processedCount = processed,
                    addedOnlineCount = addedOnline,
                    addedLocalCount = addedLocal,
                    alreadyFavoriteCount = alreadyFav,
                    notFoundTracks = notFound.toList(),
                    currentTrackLabel = "",
                    wasStoppedEarly = stopRequested && processed < tracks.size
                )
            }
        } catch (e: CancellationException) {
            runCatching { flushPending() }
            throw e
        }
    }

    fun stopImport() {
        stopRequested = true
    }

    fun resetToInput() {
        if (importJob?.isActive == true) return
        val keepSource = _uiState.value.selectedSource
        _uiState.update {
            YandexImportUiState(selectedSource = keepSource)
        }
    }

    override fun onCleared() {
        stopRequested = true
        importJob?.cancel()
        super.onCleared()
    }

    companion object {
        private const val FLUSH_BATCH_SIZE = 10
        private const val SEARCH_THROTTLE_MS = 450L
    }
}
