package app.sideb.player.data

import android.net.Uri
import java.util.Locale

data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val dateAddedSec: Long,
    val folderPath: String,
    val folderName: String,
    val contentUri: Uri,
    val albumId: Long,
    val sizeBytes: Long
)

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
