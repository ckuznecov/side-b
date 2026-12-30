package app.sideb.player.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.key.Keyer
import coil.request.Options
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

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
        val bitmap = ArtworkDiskCache.loadOrExtractBitmap(
            context = context,
            trackUri = data.trackUri,
            highRes = data.highRes
        ) ?: return null

        return DrawableResult(
            drawable = BitmapDrawable(context.resources, bitmap),
            isSampled = true,
            dataSource = DataSource.DISK
        )
    }

    class Factory : Fetcher.Factory<TrackArtwork> {
        override fun create(
            data: TrackArtwork,
            options: Options,
            imageLoader: ImageLoader
        ): Fetcher = AudioArtworkFetcher(data, options)
    }
}

object ArtworkDiskCache {

    private const val CACHE_DIR_NAME = "sideb_artwork_cache"
    private const val MAX_CACHE_FILES = 400
    private const val MAX_REMOTE_IMAGE_BYTES = 5 * 1024 * 1024
    private const val TRIM_EVERY_WRITES = 25
    private const val STALE_TMP_AGE_MS = 60_000L
    private const val HEX_CHARS = "0123456789abcdef"

    private val writeCounter = AtomicInteger(0)
    private val trimLock = Any()

    fun loadOrExtractBitmap(
        context: Context,
        trackUri: Uri,
        highRes: Boolean
    ): Bitmap? {
        val targetPx = if (highRes) 800 else 320
        val cacheFile = getCacheFile(context, trackUri, highRes)

        if (cacheFile.exists() && cacheFile.length() > 0L) {
            val cached = runCatching { BitmapFactory.decodeFile(cacheFile.absolutePath) }.getOrNull()
            if (cached != null) {
                cacheFile.setLastModified(System.currentTimeMillis())
                return cached
            }
            cacheFile.delete()
        }

        val scheme = trackUri.scheme?.lowercase(Locale.ROOT)
        val extracted: Bitmap = when {
            scheme == "http" || scheme == "https" -> loadRemoteImage(trackUri, targetPx)
            highRes -> loadViaMetadataRetriever(context, trackUri, targetPx)
                ?: loadViaMediaStore(context, trackUri, targetPx)
            else -> loadViaMediaStore(context, trackUri, targetPx)
                ?: loadViaMetadataRetriever(context, trackUri, targetPx)
        } ?: return null

        writeToDiskCache(cacheFile, extracted)
        if (writeCounter.incrementAndGet() % TRIM_EVERY_WRITES == 0) {
            trimCacheIfNeeded(cacheFile.parentFile)
        }
        return extracted
    }

    private fun loadRemoteImage(uri: Uri, targetPx: Int): Bitmap? {
        val pathLower = uri.path.orEmpty().lowercase(Locale.ROOT)
        if (pathLower.endsWith(".mp3") ||
            pathLower.endsWith(".m4a") ||
            pathLower.endsWith(".aac") ||
            pathLower.endsWith(".ogg") ||
            pathLower.endsWith(".flac") ||
            pathLower.endsWith(".wav")
        ) {
            return null
        }

        return try {
            val request = Request.Builder()
                .url(uri.toString())
                .header("Accept", "image/*")
                .build()

            SideBNetwork.imageClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body ?: return null
                val contentType = body.contentType()?.toString().orEmpty().lowercase(Locale.ROOT)
                if (contentType.isNotEmpty() && !contentType.startsWith("image/")) {
                    return null
                }

                val bytes = body.byteStream().use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_REMOTE_IMAGE_BYTES) return null
                        out.write(buf, 0, read)
                    }
                    out.toByteArray()
                }

                if (bytes.isEmpty()) return null
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = calculateInSampleSize(
                        bounds.outWidth,
                        bounds.outHeight,
                        targetPx,
                        targetPx
                    )
                }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun getCacheFile(context: Context, trackUri: Uri, highRes: Boolean): File {
        val dir = File(context.cacheDir, CACHE_DIR_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        val quality = if (highRes) "hi" else "lo"
        val hash = sha256("${trackUri}_$quality").take(24)
        return File(dir, "$hash.jpg")
    }

    private fun writeToDiskCache(file: File, bitmap: Bitmap) {
        val dir = file.parentFile ?: return
        var tmp: File? = null
        try {
            tmp = File.createTempFile("${file.name}.", ".tmp", dir)
            FileOutputStream(tmp).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            if (!tmp.renameTo(file)) {
                tmp.delete()
            }
        } catch (_: Exception) {
            tmp?.let { runCatching { it.delete() } }
        }
    }

    private fun trimCacheIfNeeded(dir: File?) {
        if (dir == null || !dir.exists()) return
        synchronized(trimLock) {
            val files = dir.listFiles() ?: return
            val now = System.currentTimeMillis()
            val jpgFiles = ArrayList<File>(files.size)
            for (file in files) {
                if (file.name.endsWith(".tmp")) {
                    if (now - file.lastModified() > STALE_TMP_AGE_MS) {
                        runCatching { file.delete() }
                    }
                } else {
                    jpgFiles.add(file)
                }
            }
            if (jpgFiles.size <= MAX_CACHE_FILES) return
            val sorted = jpgFiles.sortedBy { it.lastModified() }
            val toRemove = sorted.size - MAX_CACHE_FILES
            for (i in 0 until toRemove) {
                runCatching { sorted[i].delete() }
            }
        }
    }

    private fun loadViaMediaStore(context: Context, trackUri: Uri, targetPx: Int): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return try {
            context.contentResolver.loadThumbnail(trackUri, Size(targetPx, targetPx), null)
        } catch (_: Exception) {
            null
        }
    }

    private fun loadViaMetadataRetriever(context: Context, trackUri: Uri, targetPx: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, trackUri)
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

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return buildString(digest.size * 2) {
            for (byte in digest) {
                val value = byte.toInt() and 0xFF
                append(HEX_CHARS[value ushr 4])
                append(HEX_CHARS[value and 0x0F])
            }
        }
    }
}
