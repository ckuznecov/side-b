package app.sideb.player.player

import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin

@OptIn(UnstableApi::class)
class AudioSpectrumSink(
    private val isActiveProvider: () -> Boolean,
    private val onBandsUpdated: (FloatArray) -> Unit
) : TeeAudioProcessor.AudioBufferSink {

    private var sampleRateHz: Int = DEFAULT_SAMPLE_RATE
    private var channelCount: Int = 2
    private var encoding: Int = C.ENCODING_PCM_16BIT

    private val ringBuffer = FloatArray(FFT_SIZE)
    private var writeIndex = 0
    private var accumulatedSamples = 0
    private var lastEmitElapsedMs = 0L

    private val hannWindow = FloatArray(FFT_SIZE) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))).toFloat()
    }
    private val fftReal = FloatArray(FFT_SIZE)
    private val fftImag = FloatArray(FFT_SIZE)
    private val magnitudes = FloatArray(FFT_SIZE / 2)
    private val bandValues = FloatArray(BAR_COUNT)

    override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
        this.sampleRateHz = sampleRateHz.takeIf { it > 0 } ?: DEFAULT_SAMPLE_RATE
        this.channelCount = channelCount.coerceAtLeast(1)
        this.encoding = encoding
        writeIndex = 0
        accumulatedSamples = 0
        ringBuffer.fill(0f)
        bandValues.fill(0f)
        onBandsUpdated(FloatArray(BAR_COUNT))
    }

    override fun handleBuffer(buffer: ByteBuffer) {
        if (!isActiveProvider()) return
        val channels = channelCount
        if (channels <= 0 || !buffer.hasRemaining()) return

        val readBuf = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        var pushed = 0

        when (encoding) {
            C.ENCODING_PCM_16BIT -> {
                val frameBytes = channels * 2
                while (readBuf.remaining() >= frameBytes) {
                    var sum = 0f
                    for (ch in 0 until channels) {
                        sum += readBuf.short.toFloat() * INV_PCM_16
                    }
                    pushSample(sum / channels)
                    pushed++
                }
            }

            C.ENCODING_PCM_FLOAT -> {
                val frameBytes = channels * 4
                while (readBuf.remaining() >= frameBytes) {
                    var sum = 0f
                    for (ch in 0 until channels) {
                        sum += readBuf.float
                    }
                    pushSample(sum / channels)
                    pushed++
                }
            }

            C.ENCODING_PCM_24BIT -> {
                val frameBytes = channels * 3
                while (readBuf.remaining() >= frameBytes) {
                    var sum = 0f
                    for (ch in 0 until channels) {
                        val b0 = readBuf.get().toInt() and 0xFF
                        val b1 = readBuf.get().toInt() and 0xFF
                        val b2 = readBuf.get().toInt()
                        val sample24 = b0 or (b1 shl 8) or (b2 shl 16)
                        sum += sample24.toFloat() * INV_PCM_24
                    }
                    pushSample(sum / channels)
                    pushed++
                }
            }

            C.ENCODING_PCM_32BIT -> {
                val frameBytes = channels * 4
                while (readBuf.remaining() >= frameBytes) {
                    var sum = 0f
                    for (ch in 0 until channels) {
                        sum += readBuf.int.toFloat() * INV_PCM_32
                    }
                    pushSample(sum / channels)
                    pushed++
                }
            }

            else -> return
        }

        if (pushed == 0 || accumulatedSamples < FFT_SIZE) return

        val now = SystemClock.elapsedRealtime()
        if (now - lastEmitElapsedMs < EMIT_INTERVAL_MS) return
        lastEmitElapsedMs = now

        computeSpectrum()
        onBandsUpdated(bandValues.copyOf())
    }

    private fun pushSample(sample: Float) {
        ringBuffer[writeIndex] = sample.coerceIn(-1f, 1f)
        writeIndex = (writeIndex + 1) and FFT_MASK
        if (accumulatedSamples < FFT_SIZE) {
            accumulatedSamples++
        }
    }

    private fun computeSpectrum() {
        for (i in 0 until FFT_SIZE) {
            val idx = (writeIndex + i) and FFT_MASK
            fftReal[i] = ringBuffer[idx] * hannWindow[i]
            fftImag[i] = 0f
        }

        runRadix2Fft(fftReal, fftImag)

        val halfSize = FFT_SIZE / 2
        val normFactor = 2f / FFT_SIZE.toFloat()
        for (bin in 0 until halfSize) {
            magnitudes[bin] = hypot(fftReal[bin], fftImag[bin]) * normFactor
        }

        val nyquist = (sampleRateHz / 2f).coerceAtLeast(8000f)
        val minFreq = 55f
        val maxFreq = minOf(14_000f, nyquist * 0.92f)
        val freqRatio = (maxFreq / minFreq).toDouble()
        val binHz = sampleRateHz.toFloat() / FFT_SIZE.toFloat()

        for (bar in 0 until BAR_COUNT) {
            val t0 = bar.toDouble() / BAR_COUNT.toDouble()
            val t1 = (bar + 1).toDouble() / BAR_COUNT.toDouble()

            val f0 = (minFreq * freqRatio.pow(t0)).toFloat()
            val f1 = (minFreq * freqRatio.pow(t1)).toFloat()

            val exactStart = (f0 / binHz).coerceIn(1f, (halfSize - 2).toFloat())
            val exactEnd = (f1 / binHz).coerceIn(exactStart, (halfSize - 1).toFloat())

            val rawMagnitude = if (exactEnd - exactStart < 1f) {
                val center = (exactStart + exactEnd) * 0.5f
                val lowIdx = center.toInt().coerceIn(1, halfSize - 2)
                val frac = center - lowIdx
                magnitudes[lowIdx] * (1f - frac) + magnitudes[lowIdx + 1] * frac
            } else {
                val startIdx = exactStart.toInt().coerceIn(1, halfSize - 1)
                val endIdx = exactEnd.toInt().coerceIn(startIdx, halfSize - 1)
                var peak = 0f
                var avg = 0f
                val count = (endIdx - startIdx + 1).coerceAtLeast(1)
                for (b in startIdx..endIdx) {
                    val m = magnitudes[b]
                    if (m > peak) peak = m
                    avg += m
                }
                avg /= count
                peak * 0.65f + avg * 0.35f
            }

            // Перцептивное выравнивание: слегка сдерживаем суббас и поднимаем верха
            val progress = bar.toFloat() / (BAR_COUNT - 1).toFloat()
            val perceptualWeight = 0.72f + progress * 1.15f
            val weighted = rawMagnitude * perceptualWeight

            val normalized = (ln(1f + weighted * 22f) / 2.85f).coerceIn(0f, 1f)
            val shaped = normalized.pow(1.12f)

            val prev = bandValues[bar]
            bandValues[bar] = if (shaped > prev) {
                prev * 0.25f + shaped * 0.75f
            } else {
                prev * 0.55f + shaped * 0.45f
            }
        }
    }

    private fun runRadix2Fft(real: FloatArray, imag: FloatArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]
                real[i] = real[j]
                real[j] = tr
                val ti = imag[i]
                imag[i] = imag[j]
                imag[j] = ti
            }
        }

        var len = 2
        while (len <= n) {
            val halfLen = len shr 1
            val angleStep = -2.0 * PI / len
            val wLenReal = cos(angleStep).toFloat()
            val wLenImag = sin(angleStep).toFloat()

            var start = 0
            while (start < n) {
                var wReal = 1f
                var wImag = 0f
                for (k in 0 until halfLen) {
                    val evenIdx = start + k
                    val oddIdx = evenIdx + halfLen

                    val oddR = real[oddIdx] * wReal - imag[oddIdx] * wImag
                    val oddI = real[oddIdx] * wImag + imag[oddIdx] * wReal

                    real[oddIdx] = real[evenIdx] - oddR
                    imag[oddIdx] = imag[evenIdx] - oddI
                    real[evenIdx] += oddR
                    imag[evenIdx] += oddI

                    val nextWReal = wReal * wLenReal - wImag * wLenImag
                    wImag = wReal * wLenImag + wImag * wLenReal
                    wReal = nextWReal
                }
                start += len
            }
            len = len shl 1
        }
    }

    companion object {
        const val BAR_COUNT = 24
        private const val FFT_SIZE = 512
        private const val FFT_MASK = FFT_SIZE - 1
        private const val DEFAULT_SAMPLE_RATE = 44_100
        private const val EMIT_INTERVAL_MS = 24L
        private const val INV_PCM_16 = 1f / 32_768f
        private const val INV_PCM_24 = 1f / 8_388_608f
        private const val INV_PCM_32 = 1f / 2_147_483_648f
    }
}
