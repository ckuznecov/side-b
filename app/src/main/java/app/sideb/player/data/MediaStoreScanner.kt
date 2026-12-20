package app.sideb.player.data

import android.content.ContentResolver
import android.content.ContentUris
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MediaStoreScanner(
    private val contentResolver: ContentResolver
) {

    suspend fun scanAudio(minDurationMs: Long = DEFAULT_MIN_DURATION_MS): List<Track> =
        withContext(Dispatchers.IO) {
            val tracks = mutableListOf<Track>()

            val projection = buildList {
                add(MediaStore.Audio.Media._ID)
                add(MediaStore.Audio.Media.TITLE)
                add(MediaStore.Audio.Media.ARTIST)
                add(MediaStore.Audio.Media.ALBUM)
                add(MediaStore.Audio.Media.ALBUM_ID)
                add(MediaStore.Audio.Media.DURATION)
                add(MediaStore.Audio.Media.DATE_ADDED)
                add(MediaStore.Audio.Media.SIZE)
                add(MediaStore.Audio.Media.DISPLAY_NAME)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    add(MediaStore.Audio.Media.RELATIVE_PATH)
                    add(MediaStore.Audio.Media.VOLUME_NAME)
                } else {
                    @Suppress("DEPRECATION")
                    add(MediaStore.Audio.Media.DATA)
                }
            }.toTypedArray()

            val selection =
                "${MediaStore.Audio.Media.DURATION} >= ? AND ${MediaStore.Audio.Media.SIZE} > 0"
            val selectionArgs = arrayOf(minDurationMs.coerceAtLeast(0L).toString())
            val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

            val cursor = contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder
            ) ?: return@withContext emptyList()

            cursor.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dateAddedCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val sizeCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val displayNameCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)

                val relativePathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    c.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else {
                    -1
                }
                val volumeNameCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    c.getColumnIndex(MediaStore.Audio.Media.VOLUME_NAME)
                } else {
                    -1
                }

                @Suppress("DEPRECATION")
                val dataCol = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    c.getColumnIndex(MediaStore.Audio.Media.DATA)
                } else {
                    -1
                }

                val externalRoot = Environment.getExternalStorageDirectory().path.trimEnd('/')

                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    val rawTitle = c.getString(titleCol).orEmpty().trim()
                    val rawArtist = c.getString(artistCol).orEmpty().trim()
                    val rawAlbum = c.getString(albumCol).orEmpty().trim()
                    val albumId = c.getLong(albumIdCol)
                    val durationMs = c.getLong(durationCol)
                    val dateAddedSec = c.getLong(dateAddedCol)
                    val sizeBytes = c.getLong(sizeCol)
                    val displayName = c.getString(displayNameCol).orEmpty().trim()

                    val title = when {
                        rawTitle.isNotEmpty() && !rawTitle.equals("<unknown>", ignoreCase = true) -> rawTitle
                        displayName.isNotEmpty() -> displayName.substringBeforeLast('.')
                        else -> "Без названия"
                    }

                    val artist = if (rawArtist.isEmpty() || rawArtist.equals("<unknown>", ignoreCase = true)) {
                        "Неизвестный исполнитель"
                    } else {
                        rawArtist
                    }

                    val album = if (rawAlbum.isEmpty() || rawAlbum.equals("<unknown>", ignoreCase = true)) {
                        "Без альбома"
                    } else {
                        rawAlbum
                    }

                    val folderPath = extractFolderPath(
                        relativePath = if (relativePathCol >= 0) c.getString(relativePathCol) else null,
                        volumeName = if (volumeNameCol >= 0) c.getString(volumeNameCol) else null,
                        legacyDataPath = if (dataCol >= 0) c.getString(dataCol) else null,
                        externalRoot = externalRoot
                    )
                    val folderName = folderPath.substringAfterLast('/', folderPath)

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    )

                    val stableKey = buildStableTrackKey(
                        folderPath = folderPath,
                        displayName = displayName,
                        title = title,
                        durationMs = durationMs
                    )

                    tracks.add(
                        Track(
                            id = id,
                            stableKey = stableKey,
                            displayName = displayName,
                            title = title,
                            artist = artist,
                            album = album,
                            durationMs = durationMs,
                            dateAddedSec = dateAddedSec,
                            folderPath = folderPath,
                            folderName = folderName,
                            contentUri = contentUri,
                            albumId = albumId,
                            sizeBytes = sizeBytes
                        )
                    )
                }
            }

            tracks
        }

    private fun extractFolderPath(
        relativePath: String?,
        volumeName: String?,
        legacyDataPath: String?,
        externalRoot: String
    ): String {
        if (!relativePath.isNullOrBlank()) {
            val clean = relativePath.trim().trim('/')
            val isRemovableVolume = !volumeName.isNullOrBlank() &&
                !volumeName.equals(MediaStore.VOLUME_EXTERNAL_PRIMARY, ignoreCase = true) &&
                !volumeName.equals("external", ignoreCase = true)

            return when {
                isRemovableVolume && clean.isNotEmpty() -> "SD/$clean"
                isRemovableVolume -> "SD"
                clean.isNotEmpty() -> clean
                else -> ROOT_FOLDER_LABEL
            }
        }

        if (!legacyDataPath.isNullOrBlank()) {
            val parent = legacyDataPath.substringBeforeLast('/', "")
            if (parent == externalRoot) {
                return ROOT_FOLDER_LABEL
            }
            if (parent.startsWith("$externalRoot/")) {
                val rel = parent.removePrefix("$externalRoot/").trim('/')
                return rel.ifEmpty { ROOT_FOLDER_LABEL }
            }
            // Отделяем пути на SD-карте (/storage/XXXX-XXXX/Music) от внутренней памяти
            if (parent.startsWith("/storage/")) {
                val afterStorage = parent.removePrefix("/storage/").trim('/')
                val volumeId = afterStorage.substringBefore('/')
                val rest = afterStorage.substringAfter('/', "")
                return if (rest.isNotEmpty()) {
                    "SD ($volumeId)/$rest"
                } else if (volumeId.isNotEmpty()) {
                    "SD ($volumeId)"
                } else {
                    ROOT_FOLDER_LABEL
                }
            }
            val fallback = parent.trim('/')
            return fallback.ifEmpty { ROOT_FOLDER_LABEL }
        }

        return ROOT_FOLDER_LABEL
    }

    companion object {
        const val DEFAULT_MIN_DURATION_MS = 30_000L
        const val SHORT_TRACKS_MIN_DURATION_MS = 3_000L
        private const val ROOT_FOLDER_LABEL = "Внутренняя память"
    }
}
