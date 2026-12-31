package app.sideb.player.ui.nowplaying

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.sideb.player.R
import app.sideb.player.data.formatDuration
import app.sideb.player.player.QueueItem
import app.sideb.player.player.RemovedQueueEntry
import app.sideb.player.ui.components.AnimatedEqIndicator
import app.sideb.player.ui.components.SideBIcons
import app.sideb.player.ui.components.TrackArtworkImage
import app.sideb.player.ui.theme.SideBColors
import app.sideb.player.ui.theme.SideBTextStyles
import coil.ImageLoader
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(
    queue: List<QueueItem>,
    currentIndex: Int,
    isPlaying: Boolean,
    shuffleEnabled: Boolean,
    imageLoader: ImageLoader,
    onSelectIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (Int) -> RemovedQueueEntry?,
    onRestoreItem: (RemovedQueueEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val undoLabel = stringResource(R.string.action_undo)

    val latestOnMoveItem by rememberUpdatedState(onMoveItem)
    val latestOnRemoveItem by rememberUpdatedState(onRemoveItem)
    val latestOnRestoreItem by rememberUpdatedState(onRestoreItem)

    var localQueue by remember { mutableStateOf(queue) }
    var draggedUid by remember { mutableStateOf<Long?>(null) }
    var dragStartIndex by remember { mutableIntStateOf(-1) }
    var dragCurrentIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    val currentPlayingUid = remember(queue, currentIndex) {
        queue.getOrNull(currentIndex)?.uid
    }

    LaunchedEffect(queue, draggedUid) {
        if (draggedUid == null) {
            localQueue = queue
        }
    }

    LaunchedEffect(Unit) {
        if (currentIndex in queue.indices) {
            listState.scrollToItem((currentIndex - 1).coerceAtLeast(0))
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SideBColors.SurfaceCard,
        contentColor = SideBColors.TextPrimary,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.queue_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = SideBColors.TextPrimary
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        val positionText = if (currentIndex in queue.indices) {
                            "${currentIndex + 1} / ${queue.size}"
                        } else {
                            "${queue.size}"
                        }
                        val shuffleSuffix = if (shuffleEnabled) " · SHUFFLE" else ""
                        Text(
                            text = "$positionText$shuffleSuffix",
                            style = SideBTextStyles.monoTime,
                            color = if (shuffleEnabled) SideBColors.Accent else SideBColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Потяни за значок справа для порядка · свайп влево — убрать",
                    style = MaterialTheme.typography.labelMedium,
                    color = SideBColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(thickness = 0.5.dp, color = SideBColors.Outline.copy(alpha = 0.65f))
                Spacer(modifier = Modifier.height(8.dp))

                if (localQueue.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.queue_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SideBColors.TextSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 460.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        itemsIndexed(
                            items = localQueue,
                            key = { _, item -> item.uid }
                        ) { index, item ->
                            val isDragging = draggedUid == item.uid
                            val isCurrent = currentPlayingUid != null && item.uid == currentPlayingUid

                            val dismissState = rememberSwipeToDismissBoxState(
                                confirmValueChange = { value ->
                                    value == SwipeToDismissBoxValue.EndToStart
                                }
                            )

                            LaunchedEffect(dismissState.currentValue) {
                                if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
                                    val liveIndex = localQueue.indexOfFirst { it.uid == item.uid }
                                    if (liveIndex >= 0) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val removed = latestOnRemoveItem(liveIndex)
                                        if (removed != null) {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            val result = snackbarHostState.showSnackbar(
                                                message = "Убрано из очереди: ${removed.title}",
                                                actionLabel = undoLabel,
                                                duration = SnackbarDuration.Short
                                            )
                                            if (result == SnackbarResult.ActionPerformed) {
                                                latestOnRestoreItem(removed)
                                            }
                                        }
                                    }
                                }
                            }

                            val itemModifier = if (isDragging) {
                                Modifier
                                    .zIndex(1f)
                                    .graphicsLayer {
                                        translationY = dragOffsetY
                                        scaleX = 1.02f
                                        scaleY = 1.02f
                                    }
                            } else {
                                Modifier.animateItem()
                            }

                            SwipeToDismissBox(
                                state = dismissState,
                                enableDismissFromStartToEnd = false,
                                enableDismissFromEndToStart = draggedUid == null,
                                modifier = itemModifier,
                                backgroundContent = {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(SideBColors.ErrorDismissBackground)
                                            .padding(horizontal = 20.dp),
                                        contentAlignment = Alignment.CenterEnd
                                    ) {
                                        Icon(
                                            imageVector = SideBIcons.DeleteOutline,
                                            contentDescription = "Убрать из очереди",
                                            tint = SideBColors.ErrorDismissIcon,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                }
                            ) {
                                QueueItemRow(
                                    item = item,
                                    isCurrent = isCurrent,
                                    isPlaying = isCurrent && isPlaying,
                                    isDragging = isDragging,
                                    imageLoader = imageLoader,
                                    onSelect = {
                                        if (draggedUid == null) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectIndex(index)
                                        }
                                    },
                                    dragHandleModifier = Modifier.pointerInput(item.uid) {
                                        detectDragGestures(
                                            onDragStart = {
                                                val startIdx = localQueue.indexOfFirst { it.uid == item.uid }
                                                if (startIdx >= 0) {
                                                    draggedUid = item.uid
                                                    dragStartIndex = startIdx
                                                    dragCurrentIndex = startIdx
                                                    dragOffsetY = 0f
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                }
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                if (draggedUid != item.uid) return@detectDragGestures

                                                dragOffsetY += dragAmount.y
                                                val layoutInfo = listState.layoutInfo
                                                val visibleItems = layoutInfo.visibleItemsInfo
                                                val currentInfo = visibleItems.firstOrNull { it.key == item.uid }
                                                    ?: return@detectDragGestures

                                                val currentTop = currentInfo.offset + dragOffsetY
                                                val currentBottom = currentTop + currentInfo.size
                                                val currentCenter = (currentTop + currentBottom) / 2f

                                                val targetInfo = visibleItems.firstOrNull { candidate ->
                                                    candidate.key != item.uid &&
                                                        candidate.index in localQueue.indices &&
                                                        currentCenter >= candidate.offset &&
                                                        currentCenter <= candidate.offset + candidate.size
                                                }

                                                if (targetInfo != null && dragCurrentIndex in localQueue.indices) {
                                                    val from = dragCurrentIndex
                                                    val to = targetInfo.index
                                                    if (from != to) {
                                                        val updated = localQueue.toMutableList()
                                                        val moved = updated.removeAt(from)
                                                        updated.add(to, moved)
                                                        localQueue = updated
                                                        dragOffsetY -= (targetInfo.offset - currentInfo.offset)
                                                        dragCurrentIndex = to
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                }

                                                val edgeThreshold = 96f
                                                val scrollDelta = when {
                                                    currentTop < layoutInfo.viewportStartOffset + edgeThreshold -> -14f
                                                    currentBottom > layoutInfo.viewportEndOffset - edgeThreshold -> 14f
                                                    else -> 0f
                                                }
                                                if (scrollDelta != 0f) {
                                                    scope.launch { listState.scrollBy(scrollDelta) }
                                                }
                                            },
                                            onDragEnd = {
                                                val start = dragStartIndex
                                                val end = dragCurrentIndex
                                                draggedUid = null
                                                dragStartIndex = -1
                                                dragCurrentIndex = -1
                                                dragOffsetY = 0f
                                                if (start >= 0 && end >= 0 && start != end) {
                                                    latestOnMoveItem(start, end)
                                                }
                                            },
                                            onDragCancel = {
                                                draggedUid = null
                                                dragStartIndex = -1
                                                dragCurrentIndex = -1
                                                dragOffsetY = 0f
                                                localQueue = queue
                                            }
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = SideBColors.SurfaceElevated,
                    contentColor = SideBColors.TextPrimary,
                    actionColor = SideBColors.Accent,
                    shape = RoundedCornerShape(14.dp)
                )
            }
        }
    }
}

@Composable
private fun QueueItemRow(
    item: QueueItem,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isDragging: Boolean,
    imageLoader: ImageLoader,
    onSelect: () -> Unit,
    dragHandleModifier: Modifier
) {
    val rowShape = RoundedCornerShape(12.dp)
    val containerColor = when {
        isDragging -> SideBColors.SurfaceElevated
        isCurrent -> SideBColors.SurfaceRecessed
        else -> Color.Transparent
    }
    val borderColor = if (isDragging) SideBColors.Accent else Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(containerColor)
            .border(0.75.dp, borderColor, rowShape)
            .clickable(onClick = onSelect)
            .padding(start = if (isCurrent) 6.dp else 8.dp, end = 2.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isCurrent) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(26.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(SideBColors.Accent)
            )
            Spacer(modifier = Modifier.width(7.dp))
        }

        val thumbShape = RoundedCornerShape(9.dp)
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(thumbShape)
                .background(SideBColors.SurfaceElevated)
                .border(
                    0.5.dp,
                    if (isCurrent) SideBColors.Accent.copy(alpha = 0.45f) else SideBColors.Outline.copy(alpha = 0.55f),
                    thumbShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = SideBIcons.MusicNote,
                contentDescription = null,
                tint = SideBColors.TextMuted.copy(alpha = 0.65f),
                modifier = Modifier.size(19.dp)
            )
            TrackArtworkImage(
                isOnline = item.isOnline,
                trackUri = item.trackUri,
                albumId = item.albumId,
                artworkUri = item.artworkUri,
                imageLoader = imageLoader,
                modifier = Modifier.fillMaxSize()
            )
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xB30C0C0E)),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedEqIndicator(
                        isPlaying = isPlaying,
                        color = SideBColors.Accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isCurrent) SideBColors.Accent else SideBColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.artist,
                    style = MaterialTheme.typography.labelMedium,
                    color = SideBColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (item.durationMs > 0L) {
                    Text(
                        text = " · ",
                        style = MaterialTheme.typography.labelMedium,
                        color = SideBColors.TextMuted,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = formatDuration(item.durationMs),
                        style = SideBTextStyles.monoTime,
                        color = SideBColors.TextMuted,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(4.dp))

        Box(
            modifier = dragHandleModifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = SideBIcons.DragHandle,
                contentDescription = "Перетащить трек в очереди",
                tint = if (isDragging) SideBColors.Accent else SideBColors.TextSecondary,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}
