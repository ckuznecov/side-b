package app.sideb.player.data

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.SocketTimeoutException
import java.util.Locale

sealed interface TrackDownloadResult {
    data class Success(
        val fileName: String,
        val folderPath: String,
        val savedUri: Uri?
    ) : TrackDownloadResult

    data class Error(val message: String) : TrackDownloadResult
}

class TrackDownloader(
    private val appContext: Context
) {

    suspend fun downloadTrack(
        track: OnlineTrack,
        refererBaseUrl: String,
        onProgress: (Float) -> Unit
    ): TrackDownloadResult = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val hasWrite = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasWrite) {
                return@withContext TrackDownloadResult.Error(
                    "Нет разрешения на запись файлов. Разрешите доступ к памяти в настройках приложения."
                )
            }
        }

        val cleanReferer = refererBaseUrl.trim().trimEnd('/') + "/"
        val candidateUrls = listOf(track.downloadUrl, track.playUrl)
            .map { it.trim() }
            .filter {
                it.startsWith("https://", ignoreCase = true) ||
                    it.startsWith("http://", ignoreCase = true)
            }
            .distinct()

        if (candidateUrls.isEmpty()) {
            return@withContext TrackDownloadResult.Error("У трека нет ссылки для скачивания")
        }

        val fileName = buildTrackFileName(track)
        var lastError = "Не удалось скачать файл"

        for (url in candidateUrls) {
            currentCoroutineContext().ensureActive()
            val attempt = tryDownloadUrl(
                url = url,
                referer = cleanReferer,
                track = track,
                fileName = fileName,
                onProgress = onProgress
            )
            when (attempt) {
                is TrackDownloadResult.Success -> return@withContext attempt
                is TrackDownloadResult.Error -> lastError = attempt.message
            }
        }

        TrackDownloadResult.Error(lastError)
    }

    private suspend fun tryDownloadUrl(
        url: String,
        referer: String,
        track: OnlineTrack,
        fileName: String,
        onProgress: (Float) -> Unit
    ): TrackDownloadResult {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", SideBNetwork.USER_AGENT)
            .header("Referer", referer)
            .header("Accept", "audio/mpeg,audio/*;q=0.9,*/*;q=0.5")
            .header("Accept-Encoding", "identity")
            .build()

        try {
            SideBNetwork.executeWithDohFallback(request).use { response ->
                if (response.code == 403) {
                    return TrackDownloadResult.Error("Аудиофайл временно недоступен.")
                }
                if (!response.isSuccessful) {
                    return TrackDownloadResult.Error("Ошибка скачивания (HTTP ${response.code})")
                }
                val body = response.body
                    ?: return TrackDownloadResult.Error("Пустой ответ сервера")

                val contentType = body.contentType()?.toString().orEmpty().lowercase(Locale.ROOT)
                if (contentType.contains("text/html")) {
                    return TrackDownloadResult.Error("Не удалось получить аудиофайл")
                }

                val contentLength = body.contentLength()
                val savedUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    saveViaMediaStore(
                        track = track,
                        fileName = fileName,
                        contentLength = contentLength,
                        streamProvider = { body.byteStream() },
                        onProgress = onProgress
                    )
                } else {
                    saveViaLegacyStorage(
                        fileName = fileName,
                        contentLength = contentLength,
                        streamProvider = { body.byteStream() },
                        onProgress = onProgress
                    )
                }

                onProgress(1f)
                return TrackDownloadResult.Success(
                    fileName = fileName,
                    folderPath = DOWNLOAD_FOLDER_PATH,
                    savedUri = savedUri
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SocketTimeoutException) {
            return TrackDownloadResult.Error("Таймаут скачивания файла")
        } catch (_: IOException) {
            return TrackDownloadResult.Error("Ошибка сети или записи файла")
        } catch (_: Exception) {
            return TrackDownloadResult.Error("Не удалось сохранить файл")
        }
    }

    private suspend fun saveViaMediaStore(
        track: OnlineTrack,
        fileName: String,
        contentLength: Long,
        streamProvider: () -> InputStream,
        onProgress: (Float) -> Unit
    ): Uri {
        val resolver = appContext.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg")
            put(MediaStore.Audio.Media.TITLE, track.title)
            put(MediaStore.Audio.Media.ARTIST, track.artist)
            put(MediaStore.Audio.Media.IS_MUSIC, 1)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Audio.Media.RELATIVE_PATH, "$DOWNLOAD_FOLDER_PATH/")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
        }

        val itemUri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Не удалось создать запись в MediaStore")

        var completed = false
        try {
            val out = resolver.openOutputStream(itemUri)
                ?: throw IOException("Не удалось открыть поток записи")
            out.use { outputStream ->
                streamProvider().use { inputStream ->
                    copyStreamWithProgress(
                        input = inputStream,
                        output = outputStream,
                        contentLength = contentLength,
                        onProgress = onProgress
                    )
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val finalizeValues = ContentValues().apply {
                    put(MediaStore.Audio.Media.IS_PENDING, 0)
                }
                resolver.update(itemUri, finalizeValues, null, null)
            }
            completed = true
            return itemUri
        } finally {
            if (!completed) {
                runCatching { resolver.delete(itemUri, null, null) }
            }
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun saveViaLegacyStorage(
        fileName: String,
        contentLength: Long,
        streamProvider: () -> InputStream,
        onProgress: (Float) -> Unit
    ): Uri {
        val musicRoot = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
        val targetDir = File(musicRoot, DOWNLOAD_SUBFOLDER)
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            throw IOException("Не удалось создать папку ${targetDir.path}")
        }

        val finalFile = resolveUniqueFile(targetDir, fileName)
        val tempFile = File(targetDir, "${finalFile.name}.part")
        var completed = false
        try {
            FileOutputStream(tempFile).use { outputStream ->
                streamProvider().use { inputStream ->
                    copyStreamWithProgress(
                        input = inputStream,
                        output = outputStream,
                        contentLength = contentLength,
                        onProgress = onProgress
                    )
                }
            }
            if (!tempFile.renameTo(finalFile)) {
                throw IOException("Не удалось переименовать загруженный файл")
            }
            completed = true
            MediaScannerConnection.scanFile(
                appContext,
                arrayOf(finalFile.absolutePath),
                arrayOf("audio/mpeg"),
                null
            )
            return Uri.fromFile(finalFile)
        } finally {
            if (!completed) {
                runCatching { tempFile.delete() }
            }
        }
    }

    private suspend fun copyStreamWithProgress(
        input: InputStream,
        output: OutputStream,
        contentLength: Long,
        onProgress: (Float) -> Unit
    ) {
        val buffer = ByteArray(16 * 1024)
        var downloadedBytes = 0L
        var lastEmitMs = 0L

        while (true) {
            currentCoroutineContext().ensureActive()
            val read = input.read(buffer)
            if (read <= 0) break
            output.write(buffer, 0, read)
            downloadedBytes += read

            val now = SystemClock.elapsedRealtime()
            if (now - lastEmitMs >= PROGRESS_EMIT_INTERVAL_MS) {
                lastEmitMs = now
                val progress = if (contentLength > 0L) {
                    (downloadedBytes.toFloat() / contentLength.toFloat()).coerceIn(0f, 0.99f)
                } else {
                    -1f
                }
                onProgress(progress)
            }
        }

        if (downloadedBytes <= 0L) {
            throw IOException("Получен пустой аудиофайл")
        }
        output.flush()
    }

    private fun resolveUniqueFile(dir: File, desiredName: String): File {
        var candidate = File(dir, desiredName)
        if (!candidate.exists()) return candidate
        val base = desiredName.substringBeforeLast('.')
        val ext = desiredName.substringAfterLast('.', "mp3")
        var counter = 1
        while (candidate.exists() && counter < 1000) {
            candidate = File(dir, "$base ($counter).$ext")
            counter++
        }
        return candidate
    }

    companion object {
        const val DOWNLOAD_SUBFOLDER = "Side B"
        const val DOWNLOAD_FOLDER_PATH = "Music/Side B"
        private const val PROGRESS_EMIT_INTERVAL_MS = 65L
        private val FORBIDDEN_FILE_CHARS_REGEX = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]")
        private val MULTI_SPACE_REGEX = Regex("\\s+")

        fun buildTrackFileName(track: OnlineTrack): String {
            val artistPart = sanitizeFilePart(track.artist)
            val titlePart = sanitizeFilePart(track.title)
            val combined = when {
                artistPart.isNotEmpty() && titlePart.isNotEmpty() -> "$artistPart - $titlePart"
                titlePart.isNotEmpty() -> titlePart
                artistPart.isNotEmpty() -> artistPart
                else -> "track_${track.id}"
            }
            val trimmed = combined.take(120).trim().trimEnd('.')
            val safeBase = trimmed.ifEmpty { "track_${track.id}" }
            return "$safeBase.mp3"
        }

        private fun sanitizeFilePart(raw: String): String {
            return raw
                .replace(FORBIDDEN_FILE_CHARS_REGEX, " ")
                .replace(MULTI_SPACE_REGEX, " ")
                .trim()
        }
    }
}
