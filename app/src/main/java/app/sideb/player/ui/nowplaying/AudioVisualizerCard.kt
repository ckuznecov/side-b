package app.sideb.player.ui.nowplaying

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import app.sideb.player.player.AudioSpectrumSink
import app.sideb.player.ui.theme.SideBColors

@Composable
fun SpectrumBarsVisualizer(
    targetBars: FloatArray,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = SideBColors.Accent
    val outline = SideBColors.Outline
    val barCount = AudioSpectrumSink.BAR_COUNT

    val displayedBars = remember { FloatArray(barCount) }
    val peakCaps = remember { FloatArray(barCount) }
    val peakHoldTimers = remember { FloatArray(barCount) }

    val latestTargets by rememberUpdatedState(targetBars)
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    var frameTick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(isPlaying) {
        var lastFrameNanos = 0L
        while (true) {
            val shouldContinue = withFrameNanos { frameNanos ->
                val dt = if (lastFrameNanos == 0L) {
                    0.016f
                } else {
                    ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
                }
                lastFrameNanos = frameNanos

                val playing = latestIsPlaying
                val targets = latestTargets
                var anyActive = false

                for (i in 0 until barCount) {
                    val target = if (playing) {
                        targets.getOrElse(i) { 0f }.coerceIn(0f, 1f)
                    } else {
                        0f
                    }

                    val current = displayedBars[i]
                    val next = if (target > current) {
                        current + (target - current) * (dt * 26f).coerceAtMost(1f)
                    } else {
                        (current - dt * 1.55f).coerceAtLeast(target)
                    }
                    displayedBars[i] = next

                    val currentPeak = peakCaps[i]
                    if (next >= currentPeak) {
                        peakCaps[i] = next
                        peakHoldTimers[i] = PEAK_HOLD_SECONDS
                    } else if (peakHoldTimers[i] > 0f) {
                        peakHoldTimers[i] = (peakHoldTimers[i] - dt).coerceAtLeast(0f)
                    } else {
                        peakCaps[i] = (currentPeak - dt * 0.72f).coerceAtLeast(next)
                    }

                    if (displayedBars[i] > 0.003f || peakCaps[i] > 0.003f) {
                        anyActive = true
                    }
                }

                frameTick = frameNanos
                playing || anyActive
            }
            if (!shouldContinue) break
        }
    }

    val topTint = remember(accent) { lerp(accent, Color.White, 0.30f) }
    val peakTint = remember(accent) { lerp(accent, Color.White, 0.50f) }

    Canvas(modifier = modifier.fillMaxSize()) {
        // Читаем frameTick, чтобы Canvas перерисовывался синхронно с кадрами
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick

        val horizontalPadding = 22.dp.toPx()
        val topPadding = 34.dp.toPx()
        val bottomPadding = 30.dp.toPx()

        val drawWidth = (size.width - horizontalPadding * 2f).coerceAtLeast(1f)
        val drawHeight = (size.height - topPadding - bottomPadding).coerceAtLeast(1f)
        val baselineY = size.height - bottomPadding

        // Мягкое студийное свечение под полосами
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    accent.copy(alpha = 0.20f),
                    accent.copy(alpha = 0.05f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.5f, baselineY - drawHeight * 0.18f),
                radius = size.width * 0.62f
            )
        )

        // Тонкая опорная линия
        drawLine(
            color = outline.copy(alpha = 0.55f),
            start = Offset(horizontalPadding, baselineY + 6.dp.toPx()),
            end = Offset(size.width - horizontalPadding, baselineY + 6.dp.toPx()),
            strokeWidth = 1.dp.toPx()
        )

        val slotWidth = drawWidth / barCount.toFloat()
        val barWidth = (slotWidth * 0.54f).coerceAtLeast(3.dp.toPx())
        val cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
        val minBarHeight = 5.dp.toPx()
        val peakHeight = 2.6.dp.toPx()
        val peakGap = 3.5.dp.toPx()

        val barBrush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to topTint,
                0.42f to accent,
                1.0f to accent.copy(alpha = 0.38f)
            ),
            startY = topPadding,
            endY = baselineY
        )

        for (i in 0 until barCount) {
            val value = displayedBars[i].coerceIn(0f, 1f)
            val peak = peakCaps[i].coerceIn(0f, 1f)

            val centerX = horizontalPadding + slotWidth * (i + 0.5f)
            val left = centerX - barWidth / 2f
            val barHeight = minBarHeight + (drawHeight - minBarHeight) * value
            val top = baselineY - barHeight

            if (value > 0.01f) {
                drawRoundRect(
                    brush = barBrush,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = cornerRadius
                )
            } else {
                drawRoundRect(
                    color = accent.copy(alpha = 0.30f),
                    topLeft = Offset(left, baselineY - minBarHeight),
                    size = Size(barWidth, minBarHeight),
                    cornerRadius = cornerRadius
                )
            }

            if (peak > 0.04f) {
                val peakBarHeight = minBarHeight + (drawHeight - minBarHeight) * peak
                val peakY = (baselineY - peakBarHeight - peakGap - peakHeight)
                    .coerceAtLeast(topPadding * 0.5f)
                val peakAlpha = ((peak - 0.04f) / 0.25f).coerceIn(0f, 0.92f)

                drawRoundRect(
                    color = peakTint.copy(alpha = peakAlpha),
                    topLeft = Offset(left, peakY),
                    size = Size(barWidth, peakHeight),
                    cornerRadius = CornerRadius(peakHeight / 2f, peakHeight / 2f)
                )
            }
        }
    }
}

private const val PEAK_HOLD_SECONDS = 0.14f
