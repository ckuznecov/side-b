package app.sideb.player.ui.nowplaying

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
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
import app.sideb.player.ui.theme.SideBTextStyles
import kotlin.math.ceil

@Composable
fun SpectrumBarsVisualizer(
    targetBars: FloatArray,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = SideBColors.Accent
    val outline = SideBColors.Outline
    val mutedText = SideBColors.TextMuted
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
                        current + (target - current) * (dt * 28f).coerceAtMost(1f)
                    } else {
                        (current - dt * 1.65f).coerceAtLeast(target)
                    }
                    displayedBars[i] = next

                    val currentPeak = peakCaps[i]
                    if (next >= currentPeak) {
                        peakCaps[i] = next
                        peakHoldTimers[i] = PEAK_HOLD_SECONDS
                    } else if (peakHoldTimers[i] > 0f) {
                        peakHoldTimers[i] = (peakHoldTimers[i] - dt).coerceAtLeast(0f)
                    } else {
                        peakCaps[i] = (currentPeak - dt * 0.78f).coerceAtLeast(next)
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

    val topTint = remember(accent) { lerp(accent, Color.White, 0.34f) }
    val peakTint = remember(accent) { lerp(accent, Color.White, 0.56f) }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Read frameTick so Canvas redraws synchronously with display frames
            @Suppress("UNUSED_VARIABLE")
            val tick = frameTick

            val horizontalPadding = 18.dp.toPx()
            val topPadding = 32.dp.toPx()
            val bottomPadding = 34.dp.toPx()

            val drawWidth = (size.width - horizontalPadding * 2f).coerceAtLeast(1f)
            val drawHeight = (size.height - topPadding - bottomPadding).coerceAtLeast(1f)
            val baselineY = size.height - bottomPadding

            // Subtle analog studio console glow
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.16f),
                        accent.copy(alpha = 0.04f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, baselineY - drawHeight * 0.22f),
                    radius = size.width * 0.58f
                )
            )

            // Studio dB reference grid hairlines
            val gridCount = 4
            for (g in 0..gridCount) {
                val y = topPadding + (drawHeight * g / gridCount.toFloat())
                drawLine(
                    color = outline.copy(alpha = if (g == gridCount) 0.65f else 0.24f),
                    start = Offset(horizontalPadding, y),
                    end = Offset(size.width - horizontalPadding, y),
                    strokeWidth = if (g == gridCount) 1.dp.toPx() else 0.6.dp.toPx()
                )
            }

            val slotWidth = drawWidth / barCount.toFloat()
            val barWidth = (slotWidth * 0.62f).coerceAtLeast(3.dp.toPx())
            val segGap = 2.2.dp.toPx()
            val totalSegments = LED_SEGMENTS
            val segHeight = ((drawHeight - segGap * (totalSegments - 1)) / totalSegments)
                .coerceAtLeast(2.dp.toPx())
            val cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())

            for (i in 0 until barCount) {
                val value = displayedBars[i].coerceIn(0f, 1f)
                val peak = peakCaps[i].coerceIn(0f, 1f)

                val centerX = horizontalPadding + slotWidth * (i + 0.5f)
                val left = centerX - barWidth / 2f

                val activeSegments = if (value > 0.015f) {
                    ceil(value * totalSegments).toInt().coerceIn(1, totalSegments)
                } else {
                    0
                }
                val peakSegmentIndex = if (peak > 0.04f) {
                    ((peak * totalSegments).toInt()).coerceIn(0, totalSegments - 1)
                } else {
                    -1
                }

                // Draw faint unlit LED baseline cell so deck looks alive even on pause
                val baseCellTop = baselineY - segHeight
                drawRoundRect(
                    color = accent.copy(alpha = 0.20f),
                    topLeft = Offset(left, baseCellTop),
                    size = Size(barWidth, segHeight),
                    cornerRadius = cornerRadius
                )

                // Draw lit segmented LED stack
                for (s in 0 until activeSegments) {
                    val frac = s.toFloat() / (totalSegments - 1).toFloat()
                    val segTop = baselineY - (s + 1) * segHeight - s * segGap
                    val segColor = when {
                        frac > 0.78f -> topTint
                        frac > 0.35f -> accent
                        else -> accent.copy(alpha = 0.62f + frac * 0.9f)
                    }
                    drawRoundRect(
                        color = segColor,
                        topLeft = Offset(left, segTop),
                        size = Size(barWidth, segHeight),
                        cornerRadius = cornerRadius
                    )
                }

                // Draw crisp peak-hold LED cap
                if (peakSegmentIndex >= activeSegments && peakSegmentIndex >= 0) {
                    val peakTop = baselineY - (peakSegmentIndex + 1) * segHeight - peakSegmentIndex * segGap
                    val peakAlpha = ((peak - 0.04f) / 0.22f).coerceIn(0f, 0.95f)
                    drawRoundRect(
                        color = peakTint.copy(alpha = peakAlpha),
                        topLeft = Offset(left, peakTop),
                        size = Size(barWidth, segHeight),
                        cornerRadius = cornerRadius
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            FREQ_LABELS.forEach { label ->
                Text(
                    text = label,
                    style = SideBTextStyles.monoMicro,
                    color = mutedText.copy(alpha = 0.8f),
                    maxLines = 1
                )
            }
        }
    }
}

private const val LED_SEGMENTS = 16
private const val PEAK_HOLD_SECONDS = 0.16f
private val FREQ_LABELS = listOf("60Hz", "250Hz", "1kHz", "4kHz", "14kHz")
