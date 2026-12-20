package app.sideb.player.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.sideBDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "side_b_preferences"
)

data class PlaybackSnapshot(
    val lastTrackKey: String? = null,
    val lastPositionMs: Long = 0L,
    val lastQueueSourceId: String? = null,
    val lastRepeatMode: Int = 0
)

data class LibraryPreferences(
    val whitelistConfigured: Boolean = false,
    val allowedFolders: Set<String> = emptySet(),
    val favoriteTrackKeys: Set<String> = emptySet(),
    val hiddenTrackKeys: Set<String> = emptySet(),
    val showShortTracks: Boolean = false,
    val sortOption: TrackSortOption = TrackSortOption.DATE_ADDED,
    val playbackSnapshot: PlaybackSnapshot = PlaybackSnapshot()
)

class PreferencesRepository(context: Context) {

    private val dataStore = context.applicationContext.sideBDataStore

    private object Keys {
        val WHITELIST_CONFIGURED = booleanPreferencesKey("whitelist_configured")
        val ALLOWED_FOLDERS = stringSetPreferencesKey("allowed_folders")
        val FAVORITE_TRACK_KEYS = stringSetPreferencesKey("favorite_track_keys")
        val HIDDEN_TRACK_KEYS = stringSetPreferencesKey("hidden_track_keys")
        val SHOW_SHORT_TRACKS = booleanPreferencesKey("show_short_tracks")
        val SORT_OPTION = stringPreferencesKey("sort_option")
        val LAST_TRACK_KEY = stringPreferencesKey("last_track_key")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
        val LAST_QUEUE_SOURCE_ID = stringPreferencesKey("last_queue_source_id")
        val LAST_REPEAT_MODE = intPreferencesKey("last_repeat_mode")
    }

    val preferencesFlow: Flow<LibraryPreferences> = dataStore.data.map { prefs ->
        LibraryPreferences(
            whitelistConfigured = prefs[Keys.WHITELIST_CONFIGURED] ?: false,
            allowedFolders = prefs[Keys.ALLOWED_FOLDERS].orEmpty(),
            favoriteTrackKeys = prefs[Keys.FAVORITE_TRACK_KEYS].orEmpty(),
            hiddenTrackKeys = prefs[Keys.HIDDEN_TRACK_KEYS].orEmpty(),
            showShortTracks = prefs[Keys.SHOW_SHORT_TRACKS] ?: false,
            sortOption = TrackSortOption.fromName(prefs[Keys.SORT_OPTION]),
            playbackSnapshot = PlaybackSnapshot(
                lastTrackKey = prefs[Keys.LAST_TRACK_KEY],
                lastPositionMs = (prefs[Keys.LAST_POSITION_MS] ?: 0L).coerceAtLeast(0L),
                lastQueueSourceId = prefs[Keys.LAST_QUEUE_SOURCE_ID],
                lastRepeatMode = prefs[Keys.LAST_REPEAT_MODE] ?: 0
            )
        )
    }

    suspend fun readPlaybackSnapshot(): PlaybackSnapshot {
        return preferencesFlow.first().playbackSnapshot
    }

    suspend fun readShowShortTracks(): Boolean {
        return preferencesFlow.first().showShortTracks
    }

    suspend fun saveAllowedFolders(folders: Set<String>) {
        dataStore.edit { prefs ->
            prefs[Keys.WHITELIST_CONFIGURED] = true
            prefs[Keys.ALLOWED_FOLDERS] = folders
        }
    }

    suspend fun resetFolderWhitelist() {
        dataStore.edit { prefs ->
            prefs[Keys.WHITELIST_CONFIGURED] = false
            prefs[Keys.ALLOWED_FOLDERS] = emptySet()
        }
    }

    suspend fun toggleFavorite(stableKey: String) {
        if (stableKey.isBlank()) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_TRACK_KEYS].orEmpty().toMutableSet()
            if (!current.add(stableKey)) {
                current.remove(stableKey)
            }
            prefs[Keys.FAVORITE_TRACK_KEYS] = current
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
}
