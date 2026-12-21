package app.sideb.player.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import app.sideb.player.data.ArtworkDiskCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ArtworkColorExtractor {

    private const val SAMPLE_SIZE_PX = 36
    private const val HUE_BUCKETS = 24
    private const val CACHE_CAPACITY = 160
    private const val SENTINEL_NONE = 0

    private val colorCache = LruCache<String, Int>(CACHE_CAPACITY)

    suspend fun extractAccentColor(
        context: Context,
        trackUri: Uri
    ): Color? = withContext(Dispatchers.IO) {
        val key = trackUri.toString()
        val cached = synchronized(colorCache) { colorCache.get(key) }
        if (cached != null) {
            return@withContext if (cached == SENTINEL_NONE) null else Color(cached)
        }

        val bitmap = ArtworkDiskCache.loadOrExtractBitmap(
            context = context,
            trackUri = trackUri,
            highRes = false
        )

        val extractedArgb = if (bitmap != null) {
            try {
                extractAccentArgbFromBitmap(bitmap)
            } finally {
                bitmap.recycle()
            }
        } else {
            null
        }

        synchronized(colorCache) {
            colorCache.put(key, extractedArgb ?: SENTINEL_NONE)
        }

        extractedArgb?.let { Color(it) }
    }

    private fun extractAccentArgbFromBitmap(source: Bitmap): Int? {
        if (source.width <= 0 || source.height <= 0) return null

        val scaled = if (source.width > SAMPLE_SIZE_PX || source.height > SAMPLE_SIZE_PX) {
            Bitmap.createScaledBitmap(source, SAMPLE_SIZE_PX, SAMPLE_SIZE_PX, true)
        } else {
            source
        }

        try {
            val width = scaled.width
            val height = scaled.height
            val pixels = IntArray(width * height)
            scaled.getPixels(pixels, 0, width, 0, 0, width, height)

            val scores = FloatArray(HUE_BUCKETS)
            val sumR = FloatArray(HUE_BUCKETS)
            val sumG = FloatArray(HUE_BUCKETS)
            val sumB = FloatArray(HUE_BUCKETS)
            val hsv = FloatArray(3)

            for (pixel in pixels) {
                val alpha = AndroidColor.alpha(pixel)
                if (alpha < 200) continue

                AndroidColor.colorToHSV(pixel, hsv)
                val hue = hsv[0]
                val sat = hsv[1]
                val value = hsv[2]

                if (value < 0.18f || sat < 0.18f) continue
                if (value > 0.96f && sat < 0.15f) continue

                val bucket = ((hue / 360f) * HUE_BUCKETS).toInt().coerceIn(0, HUE_BUCKETS - 1)
                val weight = sat * sat * (0.35f + 0.65f * value)

                scores[bucket] += weight
                sumR[bucket] += AndroidColor.red(pixel) * weight
                sumG[bucket] += AndroidColor.green(pixel) * weight
                sumB[bucket] += AndroidColor.blue(pixel) * weight
            }

            var bestBucket = -1
            var bestScore = 0f
            for (i in 0 until HUE_BUCKETS) {
                if (scores[i] > bestScore) {
                    bestScore = scores[i]
                    bestBucket = i
                }
            }

            if (bestBucket < 0 || bestScore < 1.2f) return null

            val avgR = (sumR[bestBucket] / bestScore).toInt().coerceIn(0, 255)
            val avgG = (sumG[bestBucket] / bestScore).toInt().coerceIn(0, 255)
            val avgB = (sumB[bestBucket] / bestScore).toInt().coerceIn(0, 255)

            AndroidColor.RGBToHSV(avgR, avgG, avgB, hsv)
            hsv[1] = hsv[1].coerceIn(0.42f, 0.78f)
            hsv[2] = hsv[2].coerceIn(0.78f, 0.94f)

            return AndroidColor.HSVToColor(hsv)
        } finally {
            if (scaled !== source) {
                scaled.recycle()
            }
        }
    }
}
