package app.sideb.player.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sideBDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "side_b_preferences"
)

data class LibraryPreferences(
    val whitelistConfigured: Boolean = false,
    val allowedFolders: Set<String> = emptySet(),
    val favoriteTrackIds: Set<Long> = emptySet(),
    val hiddenTrackIds: Set<Long> = emptySet(),
    val sortOption: TrackSortOption = TrackSortOption.DATE_ADDED
)

class PreferencesRepository(context: Context) {

    private val dataStore = context.applicationContext.sideBDataStore

    private object Keys {
        val WHITELIST_CONFIGURED = booleanPreferencesKey("whitelist_configured")
        val ALLOWED_FOLDERS = stringSetPreferencesKey("allowed_folders")
        val FAVORITE_TRACK_IDS = stringSetPreferencesKey("favorite_track_ids")
        val HIDDEN_TRACK_IDS = stringSetPreferencesKey("hidden_track_ids")
        val SORT_OPTION = stringPreferencesKey("sort_option")
    }

    val preferencesFlow: Flow<LibraryPreferences> = dataStore.data.map { prefs ->
        val favoriteIds = prefs[Keys.FAVORITE_TRACK_IDS]
            .orEmpty()
            .mapNotNull { it.toLongOrNull() }
            .toSet()

        val hiddenIds = prefs[Keys.HIDDEN_TRACK_IDS]
            .orEmpty()
            .mapNotNull { it.toLongOrNull() }
            .toSet()

        LibraryPreferences(
            whitelistConfigured = prefs[Keys.WHITELIST_CONFIGURED] ?: false,
            allowedFolders = prefs[Keys.ALLOWED_FOLDERS].orEmpty(),
            favoriteTrackIds = favoriteIds,
            hiddenTrackIds = hiddenIds,
            sortOption = TrackSortOption.fromName(prefs[Keys.SORT_OPTION])
        )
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

    suspend fun toggleFavorite(trackId: Long) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_TRACK_IDS].orEmpty().toMutableSet()
            val key = trackId.toString()
            if (!current.add(key)) {
                current.remove(key)
            }
            prefs[Keys.FAVORITE_TRACK_IDS] = current
        }
    }

    suspend fun hideTrack(trackId: Long) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_TRACK_IDS].orEmpty().toMutableSet()
            current.add(trackId.toString())
            prefs[Keys.HIDDEN_TRACK_IDS] = current
        }
    }

    suspend fun unhideTrack(trackId: Long) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_TRACK_IDS].orEmpty().toMutableSet()
            current.remove(trackId.toString())
            prefs[Keys.HIDDEN_TRACK_IDS] = current
        }
    }

    suspend fun saveSortOption(option: TrackSortOption) {
        dataStore.edit { prefs ->
            prefs[Keys.SORT_OPTION] = option.name
        }
    }
}
