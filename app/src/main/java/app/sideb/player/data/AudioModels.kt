package app.sideb.player.data

import android.net.Uri
import java.util.Locale

data class Track(
    val id: Long,
    val stableKey: String,
    val displayName: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val dateAddedSec: Long,
    val folderPath: String,
    val folderName: String,
    val contentUri: Uri,
    val albumId: Long,
    val sizeBytes: Long,
    val isOnline: Boolean = false,
    val artworkUrl: String? = null,
    val downloadUrl: String? = null,
    val onlineSource: OnlineTrackSource? = null
) {
    val onlineTrackId: Long?
        get() = if (isOnline) kotlin.math.abs(id) else null
}

enum class OnlineTrackSource(val idPrefix: Long) {
    HITMOS(1L),
    ZVYKI(2L);

    companion object {
        fun fromName(name: String?): OnlineTrackSource {
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: HITMOS
        }
    }
}

fun makeScopedOnlineTrackId(source: OnlineTrackSource, rawId: Long): Long {
    val safeRaw = rawId.coerceAtLeast(1L) and 0x00FFFFFFFFFFFFFFL
    return (source.idPrefix shl 56) or safeRaw
}

data class OnlineTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val durationSec: Long,
    val playUrl: String,
    val downloadUrl: String,
    val imageUrl: String?,
    val source: OnlineTrackSource = OnlineTrackSource.HITMOS,
    val addedAtSec: Long = System.currentTimeMillis() / 1000L
) {
    val stableKey: String
        get() = "online:$id"

    val durationMs: Long
        get() = (durationSec.coerceAtLeast(0L)) * 1000L

    fun toFavoriteTrack(): Track {
        return Track(
            id = -id,
            stableKey = stableKey,
            displayName = HitmosRepository.buildTrackFileName(this),
            title = title,
            artist = artist,
            album = "Избранное",
            durationMs = durationMs,
            dateAddedSec = addedAtSec,
            folderPath = "",
            folderName = "",
            contentUri = Uri.parse(playUrl),
            albumId = 0L,
            sizeBytes = 0L,
            isOnline = true,
            artworkUrl = imageUrl,
            downloadUrl = downloadUrl,
            onlineSource = source
        )
    }
}

fun Track.toOnlineTrackOrNull(): OnlineTrack? {
    if (!isOnline) return null
    val play = contentUri.toString().trim()
    if (play.isEmpty()) return null
    val resolvedId = kotlin.math.abs(id).coerceAtLeast(1L)
    return OnlineTrack(
        id = resolvedId,
        title = title,
        artist = artist,
        durationSec = (durationMs / 1000L).coerceAtLeast(0L),
        playUrl = play,
        downloadUrl = downloadUrl?.takeIf { it.isNotBlank() } ?: play,
        imageUrl = artworkUrl,
        source = onlineSource ?: OnlineTrackSource.HITMOS,
        addedAtSec = dateAddedSec
    )
}

private val MATCH_NON_ALNUM_REGEX = Regex("[^\\p{L}\\p{Nd}]+")
private val MATCH_MULTI_SPACE_REGEX = Regex("\\s+")

fun normalizeTrackMatchKey(artist: String, title: String): String {
    val cleanArtist = artist
        .lowercase(Locale.ROOT)
        .replace('ё', 'е')
        .replace(MATCH_NON_ALNUM_REGEX, " ")
        .replace(MATCH_MULTI_SPACE_REGEX, " ")
        .trim()
    val cleanTitle = title
        .lowercase(Locale.ROOT)
        .replace('ё', 'е')
        .replace(MATCH_NON_ALNUM_REGEX, " ")
        .replace(MATCH_MULTI_SPACE_REGEX, " ")
        .trim()
    if (cleanArtist.isEmpty() && cleanTitle.isEmpty()) return ""
    return "$cleanArtist|$cleanTitle"
}

data class AudioFolder(
    val path: String,
    val displayName: String,
    val trackCount: Int
)

data class TrackArtwork(
    val trackUri: Uri,
    val albumId: Long,
    val highRes: Boolean = false
)

data class Playlist(
    val id: String,
    val name: String,
    val trackKeys: List<String> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis()
)

data class PlaylistSummary(
    val playlist: Playlist,
    val tracks: List<Track>
) {
    val id: String get() = playlist.id
    val name: String get() = playlist.name
    val trackCount: Int get() = tracks.size
    val previewTrack: Track? get() = tracks.firstOrNull()
}

enum class TrackSortOption(
    val title: String,
    val shortLabel: String
) {
    DATE_ADDED("По дате добавления", "Сначала новые"),
    TITLE("По названию (А–Я)", "По названию"),
    ARTIST("По исполнителю (А–Я)", "По исполнителю");

    companion object {
        fun fromName(name: String?): TrackSortOption {
            return entries.firstOrNull { it.name == name } ?: DATE_ADDED
        }
    }
}

fun buildStableTrackKey(
    folderPath: String,
    displayName: String,
    title: String,
    durationMs: Long
): String {
    val filePart = displayName.trim().lowercase(Locale.ROOT)
    val folderPart = folderPath.trim().lowercase(Locale.ROOT)
    return if (filePart.isNotEmpty()) {
        "$folderPart|$filePart"
    } else {
        "$folderPart|${title.trim().lowercase(Locale.ROOT)}|$durationMs"
    }
}

fun formatDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "0:00"
    val totalSeconds = durationMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
    }
}

fun formatFileSize(sizeBytes: Long): String {
    if (sizeBytes <= 0L) return "Неизвестно"
    val kb = sizeBytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 100.0 -> String.format(Locale.ROOT, "%.0f МБ", mb)
        mb >= 1.0 -> String.format(Locale.ROOT, "%.1f МБ", mb)
        kb >= 1.0 -> String.format(Locale.ROOT, "%.0f КБ", kb)
        else -> "$sizeBytes Б"
    }
}

fun pluralizeTracks(count: Int): String {
    val mod100 = count % 100
    val mod10 = count % 10
    val word = when {
        mod100 in 11..14 -> "треков"
        mod10 == 1 -> "трек"
        mod10 in 2..4 -> "трека"
        else -> "треков"
    }
    return "$count $word"
}

fun pluralizeFolders(count: Int): String {
    val mod100 = count % 100
    val mod10 = count % 10
    val word = when {
        mod100 in 11..14 -> "папок"
        mod10 == 1 -> "папка"
        mod10 in 2..4 -> "папки"
        else -> "папок"
    }
    return "$count $word"
}
