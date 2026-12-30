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
import okhttp3.Call
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import javax.net.ssl.SSLException

sealed interface HitmosSearchResult {
    data class Success(val tracks: List<OnlineTrack>) : HitmosSearchResult
    data class GeoBlocked(val baseUrl: String) : HitmosSearchResult
    data class Error(val message: String) : HitmosSearchResult
}

sealed interface HitmosDownloadResult {
    data class Success(
        val fileName: String,
        val folderPath: String,
        val savedUri: Uri?
    ) : HitmosDownloadResult

    data class Error(val message: String) : HitmosDownloadResult
}

class HitmosRepository(
    private val appContext: Context
) {
    private val client: OkHttpClient
        get() = SideBNetwork.client

    suspend fun searchTracks(
        query: String,
        baseUrl: String
    ): HitmosSearchResult = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.length < 2) {
            return@withContext HitmosSearchResult.Success(emptyList())
        }

        val normalizedBase = PreferencesRepository.normalizeHitmosBaseUrl(baseUrl)
        val parsedBase = normalizedBase.toHttpUrlOrNull()
            ?: return@withContext HitmosSearchResult.Error("Некорректный адрес зеркала: $baseUrl")

        val searchUrl = parsedBase.newBuilder()
            .addPathSegment("search")
            .addQueryParameter("q", cleanQuery)
            .build()

        val request = Request.Builder()
            .url(searchUrl)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "ru-RU,ru;q=0.9,en-US;q=0.8,en;q=0.7")
            .header("Referer", "$normalizedBase/")
            .build()

        try {
            executeWithDohFallback(request).use { response ->
                val body = response.body?.string().orEmpty()
                if (response.code == 403 || isGeoBlockPage(body)) {
                    return@withContext HitmosSearchResult.GeoBlocked(normalizedBase)
                }
                if (!response.isSuccessful) {
                    return@withContext HitmosSearchResult.Error(
                        "Сервер ответил ошибкой HTTP ${response.code}"
                    )
                }
                val tracks = parseTracksFromHtml(body, normalizedBase)
                HitmosSearchResult.Success(tracks)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: UnknownHostException) {
            HitmosSearchResult.Error("Не удалось подключиться к $normalizedBase. Проверьте интернет или смените зеркало.")
        } catch (_: SocketTimeoutException) {
            HitmosSearchResult.Error("Превышено время ожидания ответа от сайта.")
        } catch (e: IOException) {
            HitmosSearchResult.Error("Ошибка сети: ${e.message ?: "не удалось выполнить запрос"}")
        } catch (e: Exception) {
            HitmosSearchResult.Error("Не удалось разобрать ответ сайта: ${e.message ?: "неизвестная ошибка"}")
        }
    }

    suspend fun downloadTrack(
        track: OnlineTrack,
        baseUrl: String,
        onProgress: (Float) -> Unit
    ): HitmosDownloadResult = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val hasWrite = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasWrite) {
                return@withContext HitmosDownloadResult.Error(
                    "Нет разрешения на запись файлов. Разрешите доступ к памяти в настройках приложения."
                )
            }
        }

        val normalizedBase = PreferencesRepository.normalizeHitmosBaseUrl(baseUrl)
        val candidateUrls = listOf(track.downloadUrl, track.playUrl)
            .map { it.trim() }
            .filter { it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true) }
            .distinct()

        if (candidateUrls.isEmpty()) {
            return@withContext HitmosDownloadResult.Error("У трека нет ссылки для скачивания")
        }

        val fileName = buildTrackFileName(track)
        var lastError = "Не удалось скачать файл"

        for (url in candidateUrls) {
            currentCoroutineContext().ensureActive()
            val attempt = tryDownloadUrl(
                url = url,
                referer = "$normalizedBase/",
                track = track,
                fileName = fileName,
                onProgress = onProgress
            )
            when (attempt) {
                is HitmosDownloadResult.Success -> return@withContext attempt
                is HitmosDownloadResult.Error -> lastError = attempt.message
            }
        }

        HitmosDownloadResult.Error(lastError)
    }

    private suspend fun executeWithDohFallback(request: Request): Response {
        var activeCall: Call? = null
        try {
            currentCoroutineContext().ensureActive()
            val firstCall = client.newCall(request)
            activeCall = firstCall
            return firstCall.execute()
        } catch (e: CancellationException) {
            activeCall?.cancel()
            throw e
        } catch (firstError: IOException) {
            val shouldTryDoh = firstError is SocketTimeoutException ||
                firstError is UnknownHostException ||
                firstError is ConnectException ||
                firstError is SSLException

            if (!shouldTryDoh) {
                throw firstError
            }

            currentCoroutineContext().ensureActive()
            val refreshed = SideBNetwork.tryRefreshDohForHost(request.url.host)
            if (!refreshed) {
                throw firstError
            }

            currentCoroutineContext().ensureActive()
            val retryCall = client.newCall(request)
            activeCall = retryCall
            return try {
                retryCall.execute()
            } catch (e: CancellationException) {
                retryCall.cancel()
                throw e
            }
        }
    }

    private suspend fun tryDownloadUrl(
        url: String,
        referer: String,
        track: OnlineTrack,
        fileName: String,
        onProgress: (Float) -> Unit
    ): HitmosDownloadResult {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Referer", referer)
            .header("Accept", "audio/mpeg,audio/*;q=0.9,*/*;q=0.5")
            .header("Accept-Encoding", "identity")
            .build()

        try {
            executeWithDohFallback(request).use { response ->
                if (response.code == 403) {
                    return HitmosDownloadResult.Error("Доступ к аудиофайлу ограничен (403)")
                }
                if (!response.isSuccessful) {
                    return HitmosDownloadResult.Error("Ошибка скачивания HTTP ${response.code}")
                }
                val body = response.body
                    ?: return HitmosDownloadResult.Error("Пустой ответ сервера")

                val contentType = body.contentType()?.toString().orEmpty().lowercase(Locale.ROOT)
                if (contentType.contains("text/html")) {
                    return HitmosDownloadResult.Error("Сайт вернул HTML вместо аудиофайла")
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
                return HitmosDownloadResult.Success(
                    fileName = fileName,
                    folderPath = DOWNLOAD_FOLDER_PATH,
                    savedUri = savedUri
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SocketTimeoutException) {
            return HitmosDownloadResult.Error("Таймаут скачивания файла")
        } catch (e: IOException) {
            return HitmosDownloadResult.Error("Ошибка записи или сети: ${e.message ?: "сбой"}")
        } catch (e: Exception) {
            return HitmosDownloadResult.Error("Не удалось сохранить файл: ${e.message ?: "сбой"}")
        }
    }

    private suspend fun saveViaMediaStore(
        track: OnlineTrack,
        fileName: String,
        contentLength: Long,
        streamProvider: () -> java.io.InputStream,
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
        streamProvider: () -> java.io.InputStream,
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
        input: java.io.InputStream,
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

    private fun isGeoBlockPage(html: String): Boolean {
        return html.contains("Ошибка 403", ignoreCase = true) ||
            html.contains("Доступ к сайту ограничен", ignoreCase = true)
    }

    internal fun parseTracksFromHtml(html: String, baseUrl: String): List<OnlineTrack> {
        val flightStream = extractNextFlightStream(html)
        val fromFlight = extractTrackListFromText(flightStream, baseUrl)
        if (fromFlight.isNotEmpty()) {
            return fromFlight
        }
        return extractTrackListFromText(html, baseUrl)
    }

    private fun extractNextFlightStream(html: String): String {
        val marker = "self.__next_f.push([1,"
        val result = StringBuilder()
        var searchFrom = 0

        while (searchFrom < html.length) {
            val idx = html.indexOf(marker, searchFrom)
            if (idx < 0) break

            var pos = idx + marker.length
            while (pos < html.length && html[pos].isWhitespace()) {
                pos++
            }
            if (pos >= html.length || html[pos] != '"') {
                searchFrom = pos + 1
                continue
            }

            val endQuote = findClosingQuote(html, pos)
            if (endQuote < 0) break

            val jsonStringLiteral = html.substring(pos, endQuote + 1)
            val decoded = runCatching {
                JSONArray("[$jsonStringLiteral]").getString(0)
            }.getOrNull()
            if (decoded != null) {
                result.append(decoded)
            }
            searchFrom = endQuote + 1
        }
        return result.toString()
    }

    private fun extractTrackListFromText(text: String, baseUrl: String): List<OnlineTrack> {
        if (text.isEmpty()) return emptyList()
        val marker = "\"list\":["
        val collected = LinkedHashMap<Long, OnlineTrack>()
        var searchFrom = 0

        while (searchFrom < text.length) {
            val idx = text.indexOf(marker, searchFrom)
            if (idx < 0) break

            val arrayStart = idx + marker.length - 1
            val arrayEnd = findMatchingBracket(text, arrayStart)
            if (arrayEnd < 0) {
                searchFrom = idx + marker.length
                continue
            }

            val arrayJson = text.substring(arrayStart, arrayEnd + 1)
            val jsonArray = runCatching { JSONArray(arrayJson) }.getOrNull()
            if (jsonArray != null && jsonArray.length() > 0) {
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.optJSONObject(i) ?: continue
                    val rawPlay = obj.optString("play").trim()
                    val rawDownload = obj.optString("download").trim()
                    val playUrl = resolveUrl(rawPlay, baseUrl)
                    val downloadUrl = resolveUrl(rawDownload.ifEmpty { rawPlay }, baseUrl)
                    if (playUrl.isEmpty() && downloadUrl.isEmpty()) continue

                    val title = obj.optString("title").trim().ifEmpty { "Без названия" }
                    val artist = obj.optString("artist").trim().ifEmpty { "Неизвестный исполнитель" }
                    val rawId = obj.optLong("id", 0L)
                    val stableId = if (rawId > 0L) {
                        rawId
                    } else {
                        ((playUrl.ifEmpty { downloadUrl }).hashCode().toLong() and 0x7FFFFFFFL).coerceAtLeast(1L)
                    }
                    val durationSec = obj.optLong("duration", 0L).coerceAtLeast(0L)
                    val rawImage = obj.optString("image").trim()
                    val imageUrl = if (rawImage.isEmpty() || rawImage.equals("null", ignoreCase = true)) {
                        null
                    } else {
                        resolveUrl(rawImage, baseUrl).ifEmpty { null }
                    }

                    collected.putIfAbsent(
                        stableId,
                        OnlineTrack(
                            id = stableId,
                            title = title,
                            artist = artist,
                            durationSec = durationSec,
                            playUrl = playUrl.ifEmpty { downloadUrl },
                            downloadUrl = downloadUrl.ifEmpty { playUrl },
                            imageUrl = imageUrl
                        )
                    )
                }
            }

            searchFrom = arrayEnd + 1
        }

        return collected.values.toList()
    }

    private fun resolveUrl(raw: String, baseUrl: String): String {
        val clean = raw.trim()
        if (clean.isEmpty() || clean.equals("null", ignoreCase = true)) return ""
        return when {
            clean.startsWith("https://", ignoreCase = true) -> clean
            clean.startsWith("http://", ignoreCase = true) -> clean
            clean.startsWith("//") -> "https:$clean"
            clean.startsWith("/") -> "${baseUrl.trimEnd('/')}$clean"
            else -> ""
        }
    }

    private fun findClosingQuote(text: String, openQuoteIndex: Int): Int {
        var i = openQuoteIndex + 1
        var escaped = false
        while (i < text.length) {
            val ch = text[i]
            if (escaped) {
                escaped = false
            } else if (ch == '\\') {
                escaped = true
            } else if (ch == '"') {
                return i
            }
            i++
        }
        return -1
    }

    private fun findMatchingBracket(text: String, openBracketIndex: Int): Int {
        if (openBracketIndex !in text.indices || text[openBracketIndex] != '[') return -1
        var depth = 0
        var inString = false
        var escaped = false
        var i = openBracketIndex

        while (i < text.length) {
            val ch = text[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
            } else {
                when (ch) {
                    '"' -> inString = true
                    '[' -> depth++
                    ']' -> {
                        depth--
                        if (depth == 0) return i
                    }
                }
            }
            i++
        }
        return -1
    }

    companion object {
        const val DOWNLOAD_SUBFOLDER = "Side B"
        const val DOWNLOAD_FOLDER_PATH = "Music/Side B"
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        private const val PROGRESS_EMIT_INTERVAL_MS = 65L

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
                .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        }
    }
}
