package app.sideb.player.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.Size
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.key.Keyer
import coil.request.Options

class TrackArtworkKeyer : Keyer<TrackArtwork> {
    override fun key(data: TrackArtwork, options: Options): String {
        val quality = if (data.highRes) "hi" else "lo"
        return "sideb_art_${data.trackUri}_$quality"
    }
}

class AudioArtworkFetcher(
    private val data: TrackArtwork,
    private val options: Options
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val context = options.context
        val targetPx = if (data.highRes) 800 else 320

        val bitmap = if (data.highRes) {
            loadViaMetadataRetriever(context, targetPx) ?: loadViaMediaStore(context, targetPx)
        } else {
            loadViaMediaStore(context, targetPx) ?: loadViaMetadataRetriever(context, targetPx)
        } ?: return null

        return DrawableResult(
            drawable = BitmapDrawable(context.resources, bitmap),
            isSampled = true,
            dataSource = DataSource.DISK
        )
    }

    private fun loadViaMediaStore(context: Context, targetPx: Int): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return try {
            context.contentResolver.loadThumbnail(data.trackUri, Size(targetPx, targetPx), null)
        } catch (_: Exception) {
            null
        }
    }

    private fun loadViaMetadataRetriever(context: Context, targetPx: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, data.trackUri)
            val embedded = retriever.embeddedPicture ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(embedded, 0, embedded.size, bounds)
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(
                    bounds.outWidth,
                    bounds.outHeight,
                    targetPx,
                    targetPx
                )
            }
            BitmapFactory.decodeByteArray(embedded, 0, embedded.size, decodeOptions)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun calculateInSampleSize(
        width: Int,
        height: Int,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    class Factory : Fetcher.Factory<TrackArtwork> {
        override fun create(
            data: TrackArtwork,
            options: Options,
            imageLoader: ImageLoader
        ): Fetcher = AudioArtworkFetcher(data, options)
    }
}

fun createSideBImageLoader(context: Context): ImageLoader {
    return ImageLoader.Builder(context.applicationContext)
        .components {
            add(TrackArtworkKeyer(), TrackArtwork::class.java)
            add(AudioArtworkFetcher.Factory(), TrackArtwork::class.java)
        }
        .crossfade(true)
        .build()
}
