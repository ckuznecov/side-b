package app.sideb.player.ui.components

import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.sideb.player.data.Track
import app.sideb.player.data.TrackArtwork
import app.sideb.player.ui.theme.SideBColors
import coil.ImageLoader
import coil.compose.AsyncImage

@Composable
fun AnimatedEqIndicator(
    isPlaying: Boolean,
    color: Color = SideBColors.Accent,
    modifier: Modifier = Modifier.size(18.dp)
) {
    if (!isPlaying) {
        Canvas(modifier = modifier) {
            val barWidth = (size.width * 0.20f).coerceAtLeast(2.dp.toPx())
            val gap = (size.width - barWidth * 3f) / 2f
            val heights = floatArrayOf(0.32f, 0.56f, 0.28f)
            val corner = CornerRadius(barWidth / 2f, barWidth / 2f)
            for (i in 0 until 3) {
                val h = size.height * heights[i]
                val x = i * (barWidth + gap)
                drawRoundRect(
                    color = color.copy(alpha = 0.85f),
                    topLeft = Offset(x, size.height - h),
                    size = Size(barWidth, h),
                    cornerRadius = corner
                )
            }
        }
        return
    }

    val transition = rememberInfiniteTransition(label = "sideb_eq_bars")
    val h0 by transition.animateFloat(
        initialValue = 0.26f,
        targetValue = 0.94f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq_bar_0"
    )
    val h1 by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 0.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 520, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq_bar_1"
    )
    val h2 by transition.animateFloat(
        initialValue = 0.38f,
        targetValue = 0.86f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 370, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq_bar_2"
    )

    Canvas(modifier = modifier) {
        val barWidth = (size.width * 0.20f).coerceAtLeast(2.dp.toPx())
        val gap = (size.width - barWidth * 3f) / 2f
        val heights = floatArrayOf(h0, h1, h2)
        val corner = CornerRadius(barWidth / 2f, barWidth / 2f)
        for (i in 0 until 3) {
            val h = (size.height * heights[i]).coerceAtLeast(barWidth)
            val x = i * (barWidth + gap)
            drawRoundRect(
                color = color,
                topLeft = Offset(x, size.height - h),
                size = Size(barWidth, h),
                cornerRadius = corner
            )
        }
    }
}

@Composable
fun TrackCoverThumb(
    track: Track,
    imageLoader: ImageLoader,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    iconSize: Dp = 20.dp
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(SideBColors.SurfaceElevated)
            .border(0.75.dp, SideBColors.Outline.copy(alpha = 0.65f), shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = SideBIcons.MusicNote,
            contentDescription = null,
            tint = SideBColors.TextMuted.copy(alpha = 0.7f),
            modifier = Modifier.size(iconSize)
        )
        TrackArtworkImage(
            track = track,
            imageLoader = imageLoader,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun TrackArtworkImage(
    track: Track,
    imageLoader: ImageLoader,
    modifier: Modifier = Modifier,
    highRes: Boolean = false,
    contentDescription: String? = null
) {
    val remoteUri = remember(track.isOnline, track.artworkUrl) {
        if (track.isOnline) {
            track.artworkUrl?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
        } else {
            null
        }
    }
    TrackArtworkImage(
        isOnline = track.isOnline,
        trackUri = track.contentUri,
        albumId = track.albumId,
        artworkUri = remoteUri,
        imageLoader = imageLoader,
        modifier = modifier,
        highRes = highRes,
        contentDescription = contentDescription
    )
}

@Composable
fun TrackArtworkImage(
    isOnline: Boolean,
    trackUri: Uri?,
    albumId: Long,
    artworkUri: Uri?,
    imageLoader: ImageLoader,
    modifier: Modifier = Modifier,
    highRes: Boolean = false,
    contentDescription: String? = null,
    onLoaded: ((Uri) -> Unit)? = null,
    onError: ((Uri) -> Unit)? = null
) {
    if (isOnline) {
        if (artworkUri != null) {
            AsyncImage(
                model = artworkUri,
                contentDescription = contentDescription,
                imageLoader = imageLoader,
                contentScale = ContentScale.Crop,
                onSuccess = onLoaded?.let { cb -> { cb(artworkUri) } },
                onError = onError?.let { cb -> { cb(artworkUri) } },
                modifier = modifier
            )
        }
    } else if (trackUri != null) {
        AsyncImage(
            model = remember(trackUri, albumId, highRes) {
                TrackArtwork(
                    trackUri = trackUri,
                    albumId = albumId,
                    highRes = highRes
                )
            },
            contentDescription = contentDescription,
            imageLoader = imageLoader,
            contentScale = ContentScale.Crop,
            onSuccess = onLoaded?.let { cb -> { cb(trackUri) } },
            onError = onError?.let { cb -> { cb(trackUri) } },
            modifier = modifier
        )
    }
}

@Composable
fun PlaylistArtMosaic(
    tracks: List<Track>,
    imageLoader: ImageLoader,
    fallbackIcon: ImageVector = SideBIcons.PlaylistPlay,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    accentGradient: Boolean = false
) {
    val shape = RoundedCornerShape(cornerRadius)
    val distinctSamples = remember(tracks) {
        val unique = ArrayList<Track>(4)
        val seenKeys = HashSet<String>()
        for (track in tracks) {
            val artKey = if (track.isOnline) {
                track.artworkUrl?.takeIf { it.isNotBlank() } ?: track.stableKey
            } else if (track.albumId > 0L) {
                "album:${track.albumId}"
            } else {
                track.stableKey
            }
            if (seenKeys.add(artKey)) {
                unique.add(track)
                if (unique.size == 4) break
            }
        }
        if (unique.size < 4 && tracks.size >= 4) {
            for (track in tracks) {
                if (unique.none { it.stableKey == track.stableKey }) {
                    unique.add(track)
                    if (unique.size == 4) break
                }
            }
        }
        unique
    }

    val backgroundBrush = if (accentGradient) {
        Brush.linearGradient(
            colors = listOf(
                SideBColors.Accent.copy(alpha = 0.28f),
                SideBColors.SurfaceElevated
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                SideBColors.SurfaceElevated,
                SideBColors.SurfaceCard
            )
        )
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(backgroundBrush)
            .border(0.75.dp, SideBColors.Outline.copy(alpha = 0.7f), shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = fallbackIcon,
            contentDescription = null,
            tint = SideBColors.Accent.copy(alpha = 0.85f),
            modifier = Modifier.size(28.dp)
        )

        when {
            distinctSamples.size >= 4 -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        MosaicCell(
                            track = distinctSamples[0],
                            imageLoader = imageLoader,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        Spacer(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(SideBColors.Background.copy(alpha = 0.65f))
                        )
                        MosaicCell(
                            track = distinctSamples[1],
                            imageLoader = imageLoader,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                    Spacer(
                        modifier = Modifier
                            .height(1.dp)
                            .fillMaxWidth()
                            .background(SideBColors.Background.copy(alpha = 0.65f))
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        MosaicCell(
                            track = distinctSamples[2],
                            imageLoader = imageLoader,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        Spacer(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(SideBColors.Background.copy(alpha = 0.65f))
                        )
                        MosaicCell(
                            track = distinctSamples[3],
                            imageLoader = imageLoader,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }

            distinctSamples.isNotEmpty() -> {
                TrackArtworkImage(
                    track = distinctSamples.first(),
                    imageLoader = imageLoader,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun MosaicCell(
    track: Track,
    imageLoader: ImageLoader,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.background(SideBColors.SurfaceElevated),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = SideBIcons.MusicNote,
            contentDescription = null,
            tint = SideBColors.TextMuted.copy(alpha = 0.35f),
            modifier = Modifier.size(16.dp)
        )
        TrackArtworkImage(
            track = track,
            imageLoader = imageLoader,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(10.dp)
) {
    val transition = rememberInfiniteTransition(label = "sideb_shimmer")
    val shift by transition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_shift"
    )
    val base = SideBColors.SurfaceElevated
    val highlight = SideBColors.Outline.copy(alpha = 0.85f)

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(base, highlight, base),
                    start = Offset(shift * 420f - 220f, 0f),
                    end = Offset(shift * 420f + 220f, 120f)
                )
            )
    )
}

fun formatTotalCollectionDuration(tracks: List<Track>): String {
    val totalMs = tracks.sumOf { it.durationMs.coerceAtLeast(0L) }
    val totalMinutes = ((totalMs + 30_000L) / 60_000L).toInt()
    if (totalMinutes <= 0) return ""
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0 && minutes > 0 -> "$hours ч $minutes мин"
        hours > 0 -> "$hours ч"
        else -> "$minutes мин"
    }
}
