package app.sideb.player.ui.nowplaying

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import app.sideb.player.data.TrackArtwork
import app.sideb.player.data.formatDuration
import app.sideb.player.player.PlaybackUiState
import app.sideb.player.ui.theme.SideBColors
import coil.ImageLoader
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun NowPlayingScreen(
    playbackState: PlaybackUiState,
    isFavorite: Boolean,
    imageLoader: ImageLoader,
    onToggleFavorite: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val dragOffsetY = remember { Animatable(0f) }

    var showQueueSheet by remember { mutableStateOf(false) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(playbackState.currentTrackId) {
        isScrubbing = false
    }

    BackHandler(enabled = !showQueueSheet) {
        onDismiss()
    }

    val displayedFraction = if (isScrubbing) scrubFraction else playbackState.progressFraction
    val displayedPositionMs = if (isScrubbing) {
        (scrubFraction * playbackState.durationMs).toLong()
    } else {
        playbackState.positionMs
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(0, dragOffsetY.value.roundToInt()) }
            .background(SideBColors.Background)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onVerticalDrag = { _, dragAmount ->
                        scope.launch {
                            val next = (dragOffsetY.value + dragAmount).coerceAtLeast(0f)
                            dragOffsetY.snapTo(next)
                        }
                    },
                    onDragEnd = {
                        if (dragOffsetY.value > 220f) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDismiss()
                        } else {
                            scope.launch {
                                dragOffsetY.animateTo(
                                    0f,
                                    spring(stiffness = Spring.StiffnessMediumLow)
                                )
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            dragOffsetY.animateTo(
                                0f,
                                spring(stiffness = Spring.StiffnessMediumLow)
                            )
                        }
                    }
                )
            }
    ) {
        // Мягкое приглушённое свечение в цветах обложки
        AmbientArtworkBackdrop(
            playbackState = playbackState,
            imageLoader = imageLoader
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Верхняя панель: свернуть + индикатор позиции в очереди
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDismiss()
                    },
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(SideBColors.SurfaceCard.copy(alpha = 0.72f))
                        .border(1.dp, SideBColors.Outline.copy(alpha = 0.8f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Свернуть плеер",
                        tint = SideBColors.TextPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp)
                ) {
                    Text(
                        text = "СЕЙЧАС ИГРАЕТ",
                        style = MaterialTheme.typography.labelMedium,
                        color = SideBColors.TextSecondary,
                        maxLines = 1
                    )
                    val albumLabel = playbackState.currentAlbum
                        .takeIf { it.isNotBlank() && it != "Без альбома" }
                        ?: "Side B"
                    Text(
                        text = albumLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SideBColors.TextPrimary,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showQueueSheet = true
                    },
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(SideBColors.SurfaceCard.copy(alpha = 0.72f))
                        .border(1.dp, SideBColors.Outline.copy(alpha = 0.8f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QueueMusic,
                        contentDescription = "Очередь воспроизведения",
                        tint = SideBColors.TextPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            // Центральная зона: крупная обложка
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 340.dp)
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(28.dp))
                        .background(SideBColors.SurfaceCard)
                        .border(
                            1.dp,
                            SideBColors.Outline.copy(alpha = 0.9f),
                            RoundedCornerShape(28.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = SideBColors.TextMuted,
                        modifier = Modifier.size(64.dp)
                    )
                    val trackUri = playbackState.currentTrackUri
                    if (trackUri != null) {
                        AsyncImage(
                            model = remember(trackUri, playbackState.currentAlbumId) {
                                TrackArtwork(
                                    trackUri = trackUri,
                                    albumId = playbackState.currentAlbumId,
                                    highRes = true
                                )
                            },
                            contentDescription = "Обложка трека",
                            imageLoader = imageLoader,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // Нижняя зона (под большой палец): название, прогресс, кнопки, очередь
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Название, исполнитель, избранное
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playbackState.currentTitle.ifEmpty { "Без названия" },
                            style = MaterialTheme.typography.headlineSmall,
                            color = SideBColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = playbackState.currentArtist.ifEmpty { "Неизвестный исполнитель" },
                            style = MaterialTheme.typography.titleMedium,
                            color = SideBColors.TextSecondary,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleFavorite()
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (isFavorite) SideBColors.AccentDim else SideBColors.SurfaceCard
                            )
                            .border(
                                1.dp,
                                if (isFavorite) {
                                    SideBColors.Accent.copy(alpha = 0.45f)
                                } else {
                                    SideBColors.Outline
                                },
                                CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = if (isFavorite) "Убрать из избранного" else "В избранное",
                            tint = if (isFavorite) SideBColors.Accent else SideBColors.TextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Ползунок перемотки и тайминги
                Column(modifier = Modifier.fillMaxWidth()) {
                    Slider(
                        value = displayedFraction,
                        onValueChange = { fraction ->
                            isScrubbing = true
                            scrubFraction = fraction
                        },
                        onValueChangeFinished = {
                            val targetMs = (scrubFraction * playbackState.durationMs).toLong()
                            onSeekTo(targetMs)
                            isScrubbing = false
                        },
                        enabled = playbackState.durationMs > 0L,
                        colors = SliderDefaults.colors(
                            thumbColor = SideBColors.Accent,
                            activeTrackColor = SideBColors.Accent,
                            inactiveTrackColor = SideBColors.Outline,
                            disabledThumbColor = SideBColors.TextMuted,
                            disabledActiveTrackColor = SideBColors.TextMuted,
                            disabledInactiveTrackColor = SideBColors.Outline
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatDuration(displayedPositionMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = SideBColors.TextSecondary
                        )
                        Text(
                            text = formatDuration(playbackState.durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = SideBColors.TextSecondary
                        )
                    }
                }

                // Главная панель управления
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleShuffle()
                        },
                        modifier = Modifier.size(46.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Перемешать",
                            tint = if (playbackState.shuffleEnabled) {
                                SideBColors.Accent
                            } else {
                                SideBColors.TextMuted
                            },
                            modifier = Modifier.size(23.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSkipPrevious()
                        },
                        enabled = playbackState.hasPrevious,
                        modifier = Modifier.size(54.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Предыдущий трек",
                            tint = if (playbackState.hasPrevious) {
                                SideBColors.TextPrimary
                            } else {
                                SideBColors.TextMuted
                            },
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(SideBColors.Accent)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onTogglePlayPause()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (playbackState.isPlaying) {
                                Icons.Rounded.Pause
                            } else {
                                Icons.Rounded.PlayArrow
                            },
                            contentDescription = if (playbackState.isPlaying) "Пауза" else "Воспроизвести",
                            tint = SideBColors.OnAccent,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSkipNext()
                        },
                        enabled = playbackState.hasNext,
                        modifier = Modifier.size(54.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Следующий трек",
                            tint = if (playbackState.hasNext) {
                                SideBColors.TextPrimary
                            } else {
                                SideBColors.TextMuted
                            },
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    val repeatIcon = if (playbackState.repeatMode == Player.REPEAT_MODE_ONE) {
                        Icons.Rounded.RepeatOne
                    } else {
                        Icons.Rounded.Repeat
                    }
                    val repeatActive = playbackState.repeatMode != Player.REPEAT_MODE_OFF

                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCycleRepeat()
                        },
                        modifier = Modifier.size(46.dp)
                    ) {
                        Icon(
                            imageVector = repeatIcon,
                            contentDescription = "Режим повтора",
                            tint = if (repeatActive) SideBColors.Accent else SideBColors.TextMuted,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }

                // Компактная кнопка очереди в самом низу
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    val queueLabel = if (playbackState.currentIndex >= 0 && playbackState.queueSize > 0) {
                        "Очередь · ${playbackState.currentIndex + 1} из ${playbackState.queueSize}"
                    } else {
                        "Очередь"
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(SideBColors.SurfaceCard)
                            .border(1.dp, SideBColors.Outline, RoundedCornerShape(16.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showQueueSheet = true
                            }
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QueueMusic,
                            contentDescription = null,
                            tint = SideBColors.Accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = queueLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = SideBColors.TextPrimary
                        )
                    }
                }
            }
        }
    }

    if (showQueueSheet) {
        QueueSheet(
            queue = playbackState.queue,
            currentIndex = playbackState.currentIndex,
            isPlaying = playbackState.isPlaying,
            shuffleEnabled = playbackState.shuffleEnabled,
            imageLoader = imageLoader,
            onSelectIndex = onPlayQueueIndex,
            onMoveItem = onMoveQueueItem,
            onRemoveItem = onRemoveQueueItem,
            onDismiss = { showQueueSheet = false }
        )
    }
}

@Composable
private fun AmbientArtworkBackdrop(
    playbackState: PlaybackUiState,
    imageLoader: ImageLoader
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Нежное базовое свечение, если у трека нет встроенной обложки
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            SideBColors.Accent.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        radius = 900f
                    )
                )
        )

        val trackUri = playbackState.currentTrackUri
        if (trackUri != null) {
            AsyncImage(
                model = remember(trackUri, playbackState.currentAlbumId) {
                    TrackArtwork(
                        trackUri = trackUri,
                        albumId = playbackState.currentAlbumId,
                        highRes = false
                    )
                },
                contentDescription = null,
                imageLoader = imageLoader,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.24f)
                    .blur(radius = 80.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
            )
        }

        // Спокойное затемнение к нижней зоне управления и фону AMOLED
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to SideBColors.Background.copy(alpha = 0.55f),
                            0.42f to SideBColors.Background.copy(alpha = 0.76f),
                            0.74f to SideBColors.Background.copy(alpha = 0.95f),
                            1.0f to SideBColors.Background
                        )
                    )
                )
        )
    }
}
