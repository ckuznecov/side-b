package app.sideb.player.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.sideBDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "side_b_preferences"
)

enum class MusicSourceMode {
    PHONE,
    ONLINE,
    BOTH;

    companion object {
        fun fromName(name: String?): MusicSourceMode {
            return entries.firstOrNull { it.name == name } ?: PHONE
        }
    }
}

data class PlaybackSnapshot(
    val lastTrackKey: String? = null,
    val lastPositionMs: Long = 0L,
    val lastQueueSourceId: String? = null,
    val lastRepeatMode: Int = 0
)

data class AudioSettings(
    val playbackSpeed: Float = 1.0f,
    val smoothFadeEnabled: Boolean = true,
    val gaplessEnabled: Boolean = true,
    val equalizerEnabled: Boolean = false,
    val equalizerPresetId: String = DEFAULT_EQ_PRESET_ID,
    val equalizerBandLevelsMb: List<Int> = DEFAULT_EQ_BANDS
) {
    companion object {
        const val MIN_SPEED = 0.5f
        const val MAX_SPEED = 2.0f
        const val DEFAULT_EQ_PRESET_ID = "flat"
        const val CUSTOM_EQ_PRESET_ID = "custom"
        const val EQ_BAND_COUNT = 5
        val DEFAULT_EQ_BANDS = List(EQ_BAND_COUNT) { 0 }
    }
}

data class LibraryPreferences(
    val whitelistConfigured: Boolean = false,
    val allowedFolders: Set<String> = emptySet(),
    val favoriteTrackKeys: Set<String> = emptySet(),
    val favoriteOnlineTracks: List<OnlineTrack> = emptyList(),
    val hiddenTrackKeys: Set<String> = emptySet(),
    val playlists: List<Playlist> = emptyList(),
    val showShortTracks: Boolean = false,
    val sortOption: TrackSortOption = TrackSortOption.DATE_ADDED,
    val playbackSnapshot: PlaybackSnapshot = PlaybackSnapshot(),
    val audioSettings: AudioSettings = AudioSettings(),
    val amoledMode: Boolean = false,
    val dynamicColorsEnabled: Boolean = true,
    val recentTrackKeys: List<String> = emptyList(),
    val trackPlayCounts: Map<String, Int> = emptyMap(),
    val hitmosBaseUrl: String = PreferencesRepository.DEFAULT_HITMOS_BASE_URL,
    val lastUpdateCheckMs: Long = 0L,
    val skippedUpdateVersionCode: Long = 0L,
    val onlineSearchHistory: List<String> = emptyList(),
    val musicSourceMode: MusicSourceMode = MusicSourceMode.PHONE
)

class PreferencesRepository(context: Context) {

    private val dataStore = context.applicationContext.sideBDataStore

    private object Keys {
        val WHITELIST_CONFIGURED = booleanPreferencesKey("whitelist_configured")
        val ALLOWED_FOLDERS = stringSetPreferencesKey("allowed_folders")
        val FAVORITE_TRACK_KEYS = stringSetPreferencesKey("favorite_track_keys")
        val FAVORITE_ONLINE_TRACKS_JSON = stringPreferencesKey("favorite_online_tracks_json")
        val HIDDEN_TRACK_KEYS = stringSetPreferencesKey("hidden_track_keys")
        val CUSTOM_PLAYLISTS_JSON = stringPreferencesKey("custom_playlists_json")
        val SHOW_SHORT_TRACKS = booleanPreferencesKey("show_short_tracks")
        val SORT_OPTION = stringPreferencesKey("sort_option")
        val LAST_TRACK_KEY = stringPreferencesKey("last_track_key")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
        val LAST_QUEUE_SOURCE_ID = stringPreferencesKey("last_queue_source_id")
        val LAST_REPEAT_MODE = intPreferencesKey("last_repeat_mode")

        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val SMOOTH_FADE_ENABLED = booleanPreferencesKey("smooth_fade_enabled")
        val GAPLESS_ENABLED = booleanPreferencesKey("gapless_enabled")
        val EQUALIZER_ENABLED = booleanPreferencesKey("equalizer_enabled")
        val EQUALIZER_PRESET_ID = stringPreferencesKey("equalizer_preset_id")
        val EQUALIZER_BANDS = stringPreferencesKey("equalizer_bands_mb")

        val AMOLED_MODE = booleanPreferencesKey("amoled_mode")
        val DYNAMIC_COLORS_ENABLED = booleanPreferencesKey("dynamic_colors_enabled")
        val RECENT_TRACK_KEYS_JSON = stringPreferencesKey("recent_track_keys_json")
        val TRACK_PLAY_COUNTS_JSON = stringPreferencesKey("track_play_counts_json")
        val HITMOS_BASE_URL = stringPreferencesKey("hitmos_base_url")
        val LAST_UPDATE_CHECK_MS = longPreferencesKey("last_update_check_ms")
        val SKIPPED_UPDATE_VERSION_CODE = longPreferencesKey("skipped_update_version_code")
        val ONLINE_SEARCH_HISTORY_JSON = stringPreferencesKey("online_search_history_json")
        val MUSIC_SOURCE_MODE = stringPreferencesKey("music_source_mode")
    }

    val preferencesFlow: Flow<LibraryPreferences> = dataStore.data.map { prefs ->
        val rawSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f
        val safeSpeed = rawSpeed.coerceIn(AudioSettings.MIN_SPEED, AudioSettings.MAX_SPEED)
        LibraryPreferences(
            whitelistConfigured = prefs[Keys.WHITELIST_CONFIGURED] ?: false,
            allowedFolders = prefs[Keys.ALLOWED_FOLDERS].orEmpty(),
            favoriteTrackKeys = prefs[Keys.FAVORITE_TRACK_KEYS].orEmpty(),
            favoriteOnlineTracks = decodeOnlineTracks(prefs[Keys.FAVORITE_ONLINE_TRACKS_JSON]),
            hiddenTrackKeys = prefs[Keys.HIDDEN_TRACK_KEYS].orEmpty(),
            playlists = decodePlaylists(prefs[Keys.CUSTOM_PLAYLISTS_JSON]),
            showShortTracks = prefs[Keys.SHOW_SHORT_TRACKS] ?: false,
            sortOption = TrackSortOption.fromName(prefs[Keys.SORT_OPTION]),
            playbackSnapshot = PlaybackSnapshot(
                lastTrackKey = prefs[Keys.LAST_TRACK_KEY],
                lastPositionMs = (prefs[Keys.LAST_POSITION_MS] ?: 0L).coerceAtLeast(0L),
                lastQueueSourceId = prefs[Keys.LAST_QUEUE_SOURCE_ID],
                lastRepeatMode = prefs[Keys.LAST_REPEAT_MODE] ?: 0
            ),
            audioSettings = AudioSettings(
                playbackSpeed = safeSpeed,
                smoothFadeEnabled = prefs[Keys.SMOOTH_FADE_ENABLED] ?: true,
                gaplessEnabled = prefs[Keys.GAPLESS_ENABLED] ?: true,
                equalizerEnabled = prefs[Keys.EQUALIZER_ENABLED] ?: false,
                equalizerPresetId = prefs[Keys.EQUALIZER_PRESET_ID]
                    ?.takeIf { it.isNotBlank() }
                    ?: AudioSettings.DEFAULT_EQ_PRESET_ID,
                equalizerBandLevelsMb = decodeEqualizerBands(prefs[Keys.EQUALIZER_BANDS])
            ),
            amoledMode = prefs[Keys.AMOLED_MODE] ?: false,
            dynamicColorsEnabled = prefs[Keys.DYNAMIC_COLORS_ENABLED] ?: true,
            recentTrackKeys = decodeRecentTrackKeys(prefs[Keys.RECENT_TRACK_KEYS_JSON]),
            trackPlayCounts = decodeTrackPlayCounts(prefs[Keys.TRACK_PLAY_COUNTS_JSON]),
            hitmosBaseUrl = normalizeHitmosBaseUrl(prefs[Keys.HITMOS_BASE_URL]),
            lastUpdateCheckMs = (prefs[Keys.LAST_UPDATE_CHECK_MS] ?: 0L).coerceAtLeast(0L),
            skippedUpdateVersionCode = (prefs[Keys.SKIPPED_UPDATE_VERSION_CODE] ?: 0L).coerceAtLeast(0L),
            onlineSearchHistory = decodeRecentTrackKeys(prefs[Keys.ONLINE_SEARCH_HISTORY_JSON]),
            musicSourceMode = MusicSourceMode.fromName(prefs[Keys.MUSIC_SOURCE_MODE])
        )
    }

    val audioSettingsFlow: Flow<AudioSettings> = preferencesFlow.map { it.audioSettings }

    suspend fun readPlaybackSnapshot(): PlaybackSnapshot {
        return preferencesFlow.first().playbackSnapshot
    }

    suspend fun readShowShortTracks(): Boolean {
        return preferencesFlow.first().showShortTracks
    }

    suspend fun readHitmosBaseUrl(): String {
        return preferencesFlow.first().hitmosBaseUrl
    }

    suspend fun readLastUpdateCheckMs(): Long {
        return preferencesFlow.first().lastUpdateCheckMs
    }

    suspend fun setLastUpdateCheckMs(timestampMs: Long) {
        dataStore.edit { prefs ->
            prefs[Keys.LAST_UPDATE_CHECK_MS] = timestampMs.coerceAtLeast(0L)
        }
    }

    suspend fun readSkippedUpdateVersionCode(): Long {
        return preferencesFlow.first().skippedUpdateVersionCode
    }

    suspend fun setSkippedUpdateVersionCode(versionCode: Long) {
        dataStore.edit { prefs ->
            prefs[Keys.SKIPPED_UPDATE_VERSION_CODE] = versionCode.coerceAtLeast(0L)
        }
    }

    suspend fun setMusicSourceMode(mode: MusicSourceMode) {
        dataStore.edit { prefs ->
            prefs[Keys.MUSIC_SOURCE_MODE] = mode.name
        }
    }

    suspend fun addOnlineSearchQuery(rawQuery: String) {
        val clean = rawQuery.trim()
        if (clean.length < 2) return
        dataStore.edit { prefs ->
            val current = decodeRecentTrackKeys(prefs[Keys.ONLINE_SEARCH_HISTORY_JSON])
            val updated = buildList {
                add(clean)
                current.forEach { existing ->
                    if (!existing.equals(clean, ignoreCase = true) && size < MAX_ONLINE_SEARCH_HISTORY) {
                        add(existing)
                    }
                }
            }
            prefs[Keys.ONLINE_SEARCH_HISTORY_JSON] = encodeRecentTrackKeys(updated)
        }
    }

    suspend fun removeOnlineSearchQuery(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        dataStore.edit { prefs ->
            val current = decodeRecentTrackKeys(prefs[Keys.ONLINE_SEARCH_HISTORY_JSON])
            val updated = current.filterNot { it.equals(clean, ignoreCase = true) }
            prefs[Keys.ONLINE_SEARCH_HISTORY_JSON] = encodeRecentTrackKeys(updated)
        }
    }

    suspend fun clearOnlineSearchHistory() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.ONLINE_SEARCH_HISTORY_JSON)
        }
    }

    suspend fun saveAllowedFolders(folders: Set<String>) {
        dataStore.edit { prefs ->
            prefs[Keys.WHITELIST_CONFIGURED] = true
            prefs[Keys.ALLOWED_FOLDERS] = folders
        }
    }

    suspend fun ensureFolderAllowedIfWhitelisted(folderPath: String) {
        val clean = folderPath.trim().trim('/')
        if (clean.isEmpty()) return
        dataStore.edit { prefs ->
            if (prefs[Keys.WHITELIST_CONFIGURED] == true) {
                val current = prefs[Keys.ALLOWED_FOLDERS].orEmpty()
                if (clean !in current) {
                    prefs[Keys.ALLOWED_FOLDERS] = current + clean
                }
            }
        }
    }

    suspend fun resetFolderWhitelist() {
        dataStore.edit { prefs ->
            prefs[Keys.WHITELIST_CONFIGURED] = false
            prefs[Keys.ALLOWED_FOLDERS] = emptySet()
        }
    }

    suspend fun setHitmosBaseUrl(rawUrl: String): String {
        val normalized = normalizeHitmosBaseUrl(rawUrl)
        dataStore.edit { prefs ->
            prefs[Keys.HITMOS_BASE_URL] = normalized
        }
        return normalized
    }

    suspend fun resetHitmosBaseUrl() {
        dataStore.edit { prefs ->
            prefs[Keys.HITMOS_BASE_URL] = DEFAULT_HITMOS_BASE_URL
        }
    }

    suspend fun toggleFavorite(stableKey: String): Boolean {
        if (stableKey.isBlank()) return false
        var added = false
        dataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_TRACK_KEYS].orEmpty().toMutableSet()
            if (current.add(stableKey)) {
                added = true
            } else {
                current.remove(stableKey)
                added = false
            }
            prefs[Keys.FAVORITE_TRACK_KEYS] = current
        }
        return added
    }

    suspend fun setLocalFavorite(stableKey: String, favorite: Boolean) {
        if (stableKey.isBlank()) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_TRACK_KEYS].orEmpty().toMutableSet()
            if (favorite) {
                current.add(stableKey)
            } else {
                current.remove(stableKey)
            }
            prefs[Keys.FAVORITE_TRACK_KEYS] = current
        }
    }

    suspend fun addFavoriteOnlineTrack(track: OnlineTrack) {
        val targetMatch = normalizeTrackMatchKey(track.artist, track.title)
        val stamped = track.copy(addedAtSec = System.currentTimeMillis() / 1000L)
        dataStore.edit { prefs ->
            val current = decodeOnlineTracks(prefs[Keys.FAVORITE_ONLINE_TRACKS_JSON])
            val filtered = current.filterNot { existing ->
                existing.id == track.id ||
                    (targetMatch.isNotEmpty() && normalizeTrackMatchKey(existing.artist, existing.title) == targetMatch)
            }
            val updated = (listOf(stamped) + filtered).take(MAX_FAVORITE_ONLINE_TRACKS)
            prefs[Keys.FAVORITE_ONLINE_TRACKS_JSON] = encodeOnlineTracks(updated)
        }
    }

    suspend fun addFavoriteOnlineTracksBatch(tracks: List<OnlineTrack>): Int {
        if (tracks.isEmpty()) return 0
        var addedCount = 0
        val baseTimeSec = System.currentTimeMillis() / 1000L
        dataStore.edit { prefs ->
            val current = decodeOnlineTracks(prefs[Keys.FAVORITE_ONLINE_TRACKS_JSON])
            val existingIds = current.mapTo(HashSet(current.size)) { it.id }
            val existingMatches = current.mapNotNullTo(HashSet(current.size)) {
                normalizeTrackMatchKey(it.artist, it.title).takeIf { key -> key.isNotEmpty() }
            }

            val toAdd = ArrayList<OnlineTrack>(tracks.size)
            tracks.forEachIndexed { idx, track ->
                val matchKey = normalizeTrackMatchKey(track.artist, track.title)
                val duplicate = track.id in existingIds ||
                    (matchKey.isNotEmpty() && matchKey in existingMatches)
                if (!duplicate) {
                    existingIds.add(track.id)
                    if (matchKey.isNotEmpty()) existingMatches.add(matchKey)
                    toAdd.add(track.copy(addedAtSec = (baseTimeSec - idx).coerceAtLeast(1L)))
                }
            }

            addedCount = toAdd.size
            if (toAdd.isNotEmpty()) {
                val updated = (toAdd + current).take(MAX_FAVORITE_ONLINE_TRACKS)
                prefs[Keys.FAVORITE_ONLINE_TRACKS_JSON] = encodeOnlineTracks(updated)
            }
        }
        return addedCount
    }

    suspend fun addLocalFavoritesBatch(stableKeys: Collection<String>) {
        val clean = stableKeys.filter { it.isNotBlank() }
        if (clean.isEmpty()) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_TRACK_KEYS].orEmpty().toMutableSet()
            if (current.addAll(clean)) {
                prefs[Keys.FAVORITE_TRACK_KEYS] = current
            }
        }
    }

    suspend fun removeFavoriteOnlineTrack(onlineTrackId: Long, matchKey: String = "") {
        dataStore.edit { prefs ->
            val current = decodeOnlineTracks(prefs[Keys.FAVORITE_ONLINE_TRACKS_JSON])
            val updated = current.filterNot { existing ->
                existing.id == onlineTrackId ||
                    (matchKey.isNotEmpty() && normalizeTrackMatchKey(existing.artist, existing.title) == matchKey)
            }
            if (updated.size != current.size) {
                prefs[Keys.FAVORITE_ONLINE_TRACKS_JSON] = encodeOnlineTracks(updated)
            }
        }
    }

    suspend fun removeFavoriteOnlineTrackByMatch(artist: String, title: String) {
        val matchKey = normalizeTrackMatchKey(artist, title)
        if (matchKey.isEmpty()) return
        dataStore.edit { prefs ->
            val current = decodeOnlineTracks(prefs[Keys.FAVORITE_ONLINE_TRACKS_JSON])
            val updated = current.filterNot { existing ->
                normalizeTrackMatchKey(existing.artist, existing.title) == matchKey
            }
            if (updated.size != current.size) {
                prefs[Keys.FAVORITE_ONLINE_TRACKS_JSON] = encodeOnlineTracks(updated)
            }
        }
    }

    suspend fun updateFavoriteOnlineTrackStream(oldTrackId: Long, freshTrack: OnlineTrack) {
        dataStore.edit { prefs ->
            val current = decodeOnlineTracks(prefs[Keys.FAVORITE_ONLINE_TRACKS_JSON])
            var changed = false
            val updated = current.map { existing ->
                if (existing.id == oldTrackId) {
                    changed = true
                    existing.copy(
                        playUrl = freshTrack.playUrl,
                        downloadUrl = freshTrack.downloadUrl,
                        imageUrl = freshTrack.imageUrl ?: existing.imageUrl,
                        durationSec = if (freshTrack.durationSec > 0L) freshTrack.durationSec else existing.durationSec,
                        source = freshTrack.source
                    )
                } else {
                    existing
                }
            }
            if (changed) {
                prefs[Keys.FAVORITE_ONLINE_TRACKS_JSON] = encodeOnlineTracks(updated)
            }
        }
    }

    suspend fun hideTrack(stableKey: String) {
        if (stableKey.isBlank()) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_TRACK_KEYS].orEmpty().toMutableSet()
            current.add(stableKey)
            prefs[Keys.HIDDEN_TRACK_KEYS] = current
        }
    }

    suspend fun unhideTrack(stableKey: String) {
        if (stableKey.isBlank()) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_TRACK_KEYS].orEmpty().toMutableSet()
            current.remove(stableKey)
            prefs[Keys.HIDDEN_TRACK_KEYS] = current
        }
    }

    suspend fun createPlaylist(
        name: String,
        initialTrackKeys: List<String> = emptyList()
    ): Playlist? {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return null
        val uniqueKeys = initialTrackKeys.filter { it.isNotBlank() }.distinct()
        val created = Playlist(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            trackKeys = uniqueKeys,
            createdAtMs = System.currentTimeMillis()
        )
        updatePlaylists { current -> listOf(created) + current }
        return created
    }

    suspend fun renamePlaylist(playlistId: String, newName: String) {
        val cleanName = newName.trim()
        if (playlistId.isBlank() || cleanName.isEmpty()) return
        updatePlaylists { current ->
            current.map { playlist ->
                if (playlist.id == playlistId) playlist.copy(name = cleanName) else playlist
            }
        }
    }

    suspend fun deletePlaylist(playlistId: String) {
        if (playlistId.isBlank()) return
        updatePlaylists { current ->
            current.filterNot { it.id == playlistId }
        }
    }

    suspend fun toggleTrackInPlaylist(playlistId: String, trackKey: String): Boolean {
        if (playlistId.isBlank() || trackKey.isBlank()) return false
        var added = false
        updatePlaylists { current ->
            current.map { playlist ->
                if (playlist.id != playlistId) {
                    playlist
                } else if (trackKey in playlist.trackKeys) {
                    added = false
                    playlist.copy(trackKeys = playlist.trackKeys.filterNot { it == trackKey })
                } else {
                    added = true
                    playlist.copy(trackKeys = playlist.trackKeys + trackKey)
                }
            }
        }
        return added
    }

    suspend fun addTracksToPlaylist(playlistId: String, trackKeys: List<String>) {
        val cleanKeys = trackKeys.filter { it.isNotBlank() }.distinct()
        if (playlistId.isBlank() || cleanKeys.isEmpty()) return
        updatePlaylists { current ->
            current.map { playlist ->
                if (playlist.id != playlistId) {
                    playlist
                } else {
                    val existing = playlist.trackKeys.toSet()
                    val toAppend = cleanKeys.filterNot { it in existing }
                    playlist.copy(trackKeys = playlist.trackKeys + toAppend)
                }
            }
        }
    }

    suspend fun removeTrackFromPlaylist(playlistId: String, trackKey: String) {
        if (playlistId.isBlank() || trackKey.isBlank()) return
        updatePlaylists { current ->
            current.map { playlist ->
                if (playlist.id != playlistId) {
                    playlist
                } else {
                    playlist.copy(trackKeys = playlist.trackKeys.filterNot { it == trackKey })
                }
            }
        }
    }

    suspend fun reorderPlaylistTracks(playlistId: String, orderedTrackKeys: List<String>) {
        if (playlistId.isBlank()) return
        val cleanOrdered = orderedTrackKeys.filter { it.isNotBlank() }.distinct()
        updatePlaylists { current ->
            current.map { playlist ->
                if (playlist.id != playlistId) {
                    playlist
                } else {
                    playlist.copy(trackKeys = cleanOrdered)
                }
            }
        }
    }

    suspend fun setShowShortTracks(show: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.SHOW_SHORT_TRACKS] = show
        }
    }

    suspend fun saveSortOption(option: TrackSortOption) {
        dataStore.edit { prefs ->
            prefs[Keys.SORT_OPTION] = option.name
        }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        val safe = speed.coerceIn(AudioSettings.MIN_SPEED, AudioSettings.MAX_SPEED)
        dataStore.edit { prefs ->
            prefs[Keys.PLAYBACK_SPEED] = safe
        }
    }

    suspend fun setSmoothFadeEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.SMOOTH_FADE_ENABLED] = enabled
        }
    }

    suspend fun setGaplessEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.GAPLESS_ENABLED] = enabled
        }
    }

    suspend fun setEqualizerEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.EQUALIZER_ENABLED] = enabled
        }
    }

    suspend fun applyEqualizerPreset(presetId: String, bandLevelsMb: List<Int>) {
        val normalized = normalizeBandLevels(bandLevelsMb)
        dataStore.edit { prefs ->
            prefs[Keys.EQUALIZER_ENABLED] = true
            prefs[Keys.EQUALIZER_PRESET_ID] = presetId
            prefs[Keys.EQUALIZER_BANDS] = normalized.joinToString(",")
        }
    }

    suspend fun updateEqualizerBand(bandIndex: Int, levelMb: Int) {
        if (bandIndex !in 0 until AudioSettings.EQ_BAND_COUNT) return
        dataStore.edit { prefs ->
            val current = decodeEqualizerBands(prefs[Keys.EQUALIZER_BANDS]).toMutableList()
            current[bandIndex] = levelMb.coerceIn(-1500, 1500)
            prefs[Keys.EQUALIZER_ENABLED] = true
            prefs[Keys.EQUALIZER_PRESET_ID] = AudioSettings.CUSTOM_EQ_PRESET_ID
            prefs[Keys.EQUALIZER_BANDS] = current.joinToString(",")
        }
    }

    suspend fun resetEqualizer() {
        dataStore.edit { prefs ->
            prefs[Keys.EQUALIZER_PRESET_ID] = AudioSettings.DEFAULT_EQ_PRESET_ID
            prefs[Keys.EQUALIZER_BANDS] = AudioSettings.DEFAULT_EQ_BANDS.joinToString(",")
        }
    }

    suspend fun setAmoledMode(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.AMOLED_MODE] = enabled
        }
    }

    suspend fun setDynamicColorsEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.DYNAMIC_COLORS_ENABLED] = enabled
        }
    }

    suspend fun recordTrackPlay(stableKey: String) {
        if (stableKey.isBlank()) return
        dataStore.edit { prefs ->
            val currentRecent = decodeRecentTrackKeys(prefs[Keys.RECENT_TRACK_KEYS_JSON])
            val updatedRecent = buildList {
                add(stableKey)
                currentRecent.forEach { key ->
                    if (key != stableKey && size < MAX_RECENT_TRACKS) {
                        add(key)
                    }
                }
            }
            prefs[Keys.RECENT_TRACK_KEYS_JSON] = encodeRecentTrackKeys(updatedRecent)

            val counts = decodeTrackPlayCounts(prefs[Keys.TRACK_PLAY_COUNTS_JSON]).toMutableMap()
            val nextCount = ((counts[stableKey] ?: 0) + 1).coerceAtMost(999_999)
            counts[stableKey] = nextCount
            val trimmedCounts = if (counts.size > MAX_STAT_ENTRIES) {
                counts.entries
                    .sortedByDescending { it.value }
                    .take(MAX_STAT_ENTRIES)
                    .associate { it.key to it.value }
            } else {
                counts
            }
            prefs[Keys.TRACK_PLAY_COUNTS_JSON] = encodeTrackPlayCounts(trimmedCounts)
        }
    }

    suspend fun clearRecentHistory() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.RECENT_TRACK_KEYS_JSON)
        }
    }

    suspend fun clearPlayStats() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.TRACK_PLAY_COUNTS_JSON)
        }
    }

    suspend fun savePlaybackSnapshot(
        trackKey: String?,
        positionMs: Long,
        queueSourceId: String?,
        repeatMode: Int
    ) {
        dataStore.edit { prefs ->
            if (trackKey.isNullOrBlank()) {
                prefs.remove(Keys.LAST_TRACK_KEY)
            } else {
                prefs[Keys.LAST_TRACK_KEY] = trackKey
            }
            prefs[Keys.LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
            if (queueSourceId.isNullOrBlank()) {
                prefs.remove(Keys.LAST_QUEUE_SOURCE_ID)
            } else {
                prefs[Keys.LAST_QUEUE_SOURCE_ID] = queueSourceId
            }
            prefs[Keys.LAST_REPEAT_MODE] = repeatMode
        }
    }

    private suspend fun updatePlaylists(transform: (List<Playlist>) -> List<Playlist>) {
        dataStore.edit { prefs ->
            val current = decodePlaylists(prefs[Keys.CUSTOM_PLAYLISTS_JSON])
            val updated = transform(current)
            prefs[Keys.CUSTOM_PLAYLISTS_JSON] = encodePlaylists(updated)
        }
    }

    private fun decodeOnlineTracks(raw: String?): List<OnlineTrack> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            val seenIds = HashSet<Long>(array.length())
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optLong("id", 0L)
                    val title = obj.optString("title").trim()
                    val playUrl = obj.optString("playUrl").trim()
                    if (id <= 0L || title.isEmpty() || playUrl.isEmpty()) continue
                    if (!seenIds.add(id)) continue

                    val artist = obj.optString("artist").trim().ifEmpty { "Неизвестный исполнитель" }
                    val downloadUrl = obj.optString("downloadUrl").trim().ifEmpty { playUrl }
                    val rawImage = obj.optString("imageUrl").trim()
                    val imageUrl = rawImage.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
                    val durationSec = obj.optLong("durationSec", 0L).coerceAtLeast(0L)
                    val source = OnlineTrackSource.fromName(obj.optString("source"))
                    val addedAtSec = obj.optLong("addedAtSec", 0L).coerceAtLeast(0L)

                    add(
                        OnlineTrack(
                            id = id,
                            title = title,
                            artist = artist,
                            durationSec = durationSec,
                            playUrl = playUrl,
                            downloadUrl = downloadUrl,
                            imageUrl = imageUrl,
                            source = source,
                            addedAtSec = addedAtSec
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeOnlineTracks(tracks: List<OnlineTrack>): String {
        val array = JSONArray()
        tracks.forEach { track ->
            val obj = JSONObject().apply {
                put("id", track.id)
                put("title", track.title)
                put("artist", track.artist)
                put("durationSec", track.durationSec)
                put("playUrl", track.playUrl)
                put("downloadUrl", track.downloadUrl)
                if (track.imageUrl != null) {
                    put("imageUrl", track.imageUrl)
                }
                put("source", track.source.name)
                put("addedAtSec", track.addedAtSec)
            }
            array.put(obj)
        }
        return array.toString()
    }

    private fun decodePlaylists(raw: String?): List<Playlist> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val name = obj.optString("name").trim()
                    if (id.isEmpty() || name.isEmpty()) continue
                    val keysArray = obj.optJSONArray("trackKeys")
                    val keys = buildList {
                        if (keysArray != null) {
                            for (j in 0 until keysArray.length()) {
                                val key = keysArray.optString(j)
                                if (key.isNotBlank() && key !in this) {
                                    add(key)
                                }
                            }
                        }
                    }
                    add(
                        Playlist(
                            id = id,
                            name = name,
                            trackKeys = keys,
                            createdAtMs = obj.optLong("createdAtMs", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodePlaylists(playlists: List<Playlist>): String {
        val array = JSONArray()
        playlists.forEach { playlist ->
            val keysArray = JSONArray()
            playlist.trackKeys.forEach { keysArray.put(it) }
            val obj = JSONObject().apply {
                put("id", playlist.id)
                put("name", playlist.name)
                put("trackKeys", keysArray)
                put("createdAtMs", playlist.createdAtMs)
            }
            array.put(obj)
        }
        return array.toString()
    }

    private fun decodeRecentTrackKeys(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val key = array.optString(i)
                    if (key.isNotBlank() && key !in this) {
                        add(key)
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeRecentTrackKeys(keys: List<String>): String {
        val array = JSONArray()
        keys.forEach { array.put(it) }
        return array.toString()
    }

    private fun decodeTrackPlayCounts(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val result = LinkedHashMap<String, Int>(obj.length())
            val iterator = obj.keys()
            while (iterator.hasNext()) {
                val key = iterator.next()
                val count = obj.optInt(key, 0)
                if (key.isNotBlank() && count > 0) {
                    result[key] = count
                }
            }
            result
        }.getOrDefault(emptyMap())
    }

    private fun encodeTrackPlayCounts(counts: Map<String, Int>): String {
        val obj = JSONObject()
        counts.forEach { (key, count) ->
            if (key.isNotBlank() && count > 0) {
                obj.put(key, count)
            }
        }
        return obj.toString()
    }

    private fun decodeEqualizerBands(raw: String?): List<Int> {
        if (raw.isNullOrBlank()) return AudioSettings.DEFAULT_EQ_BANDS
        val parsed = raw.split(",").mapNotNull { it.trim().toIntOrNull() }
        return normalizeBandLevels(parsed)
    }

    private fun normalizeBandLevels(levels: List<Int>): List<Int> {
        return List(AudioSettings.EQ_BAND_COUNT) { idx ->
            levels.getOrElse(idx) { 0 }.coerceIn(-1500, 1500)
        }
    }

    companion object {
        const val DEFAULT_HITMOS_BASE_URL = "https://rus.hitmos.fm"
        private const val MAX_RECENT_TRACKS = 50
        private const val MAX_STAT_ENTRIES = 500
        private const val MAX_FAVORITE_ONLINE_TRACKS = 3000
        private const val MAX_ONLINE_SEARCH_HISTORY = 10

        fun normalizeHitmosBaseUrl(raw: String?): String {
            val trimmed = raw.orEmpty().trim()
            if (trimmed.isEmpty()) return DEFAULT_HITMOS_BASE_URL
            val withScheme = when {
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
                trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.removePrefix("http://")
                else -> "https://$trimmed"
            }
            val parsed = runCatching { java.net.URI(withScheme) }.getOrNull()
            val host = parsed?.host?.trim().orEmpty()
            if (host.isEmpty() || !host.contains('.')) {
                return DEFAULT_HITMOS_BASE_URL
            }
            val portPart = if (parsed != null && parsed.port > 0 && parsed.port != 443) {
                ":${parsed.port}"
            } else {
                ""
            }
            return "https://$host$portPart"
        }
    }
}
