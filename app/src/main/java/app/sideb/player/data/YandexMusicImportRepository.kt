package app.sideb.player.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.URLDecoder
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

data class ImportedTrackEntry(
    val id: String,
    val title: String,
    val artist: String,
    val durationSec: Long,
    val coverUrl: String?
)

typealias YandexTrackEntry = ImportedTrackEntry

data class YandexPlaylistPayload(
    val title: String,
    val tracks: List<YandexTrackEntry>
)

sealed interface YandexPlaylistLoadResult {
    data class Success(val payload: YandexPlaylistPayload) : YandexPlaylistLoadResult
    data class Error(val message: String) : YandexPlaylistLoadResult
}

private sealed interface YandexLinkTarget {
    data class PlaylistUuid(val uuid: String) : YandexLinkTarget
    data class UserPlaylist(val owner: String, val kind: String) : YandexLinkTarget
    data class Album(val albumId: String) : YandexLinkTarget
}

class YandexMusicImportRepository {

    private val client: OkHttpClient by lazy {
        SideBNetwork.client.newBuilder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    suspend fun loadPlaylistFromLink(rawInput: String): YandexPlaylistLoadResult = withContext(Dispatchers.IO) {
        val extractedUrl = extractUrlFromInput(rawInput)
            ?: return@withContext YandexPlaylistLoadResult.Error(
                "Вставьте ссылку на плейлист или «Мне нравится» из Яндекс Музыки."
            )

        var target = parseLinkTarget(extractedUrl)
        if (target == null && isYandexMusicUrl(extractedUrl)) {
            val resolvedUrl = resolveRedirectUrl(extractedUrl)
            if (resolvedUrl != null) {
                target = parseLinkTarget(resolvedUrl)
            }
        }

        val resolvedTarget = target
            ?: return@withContext YandexPlaylistLoadResult.Error(
                "Не удалось распознать ссылку. Скопируйте ссылку на «Мне нравится», плейлист или альбом из Яндекс Музыки."
            )

        try {
            when (resolvedTarget) {
                is YandexLinkTarget.PlaylistUuid -> {
                    val encodedUuid = URLEncoder.encode(resolvedTarget.uuid, "UTF-8")
                    fetchPlaylistJson(
                        apiUrl = "$API_BASE/playlist/$encodedUuid?rich-tracks=true"
                    )
                }

                is YandexLinkTarget.UserPlaylist -> {
                    val encodedOwner = URLEncoder.encode(resolvedTarget.owner, "UTF-8")
                    val encodedKind = URLEncoder.encode(resolvedTarget.kind, "UTF-8")
                    fetchPlaylistJson(
                        apiUrl = "$API_BASE/users/$encodedOwner/playlists/$encodedKind?rich-tracks=true"
                    )
                }

                is YandexLinkTarget.Album -> {
                    fetchAlbumJson(
                        apiUrl = "$API_BASE/albums/${resolvedTarget.albumId}/with-tracks"
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: UnknownHostException) {
            YandexPlaylistLoadResult.Error("Нет подключения к сети. Проверьте интернет.")
        } catch (_: SocketTimeoutException) {
            YandexPlaylistLoadResult.Error("Превышено время ожидания ответа от Яндекс Музыки.")
        } catch (_: IOException) {
            YandexPlaylistLoadResult.Error("Ошибка сети при загрузке плейлиста.")
        } catch (_: Exception) {
            YandexPlaylistLoadResult.Error("Не удалось разобрать список треков из Яндекс Музыки.")
        }
    }

    private suspend fun fetchPlaylistJson(apiUrl: String): YandexPlaylistLoadResult {
        val request = buildApiGetRequest(apiUrl)
        executeWithDohFallback(request).use { response ->
            if (response.code == 401 || response.code == 403 || response.code == 451) {
                return YandexPlaylistLoadResult.Error(
                    "Плейлист недоступен. Откройте доступ к нему в Яндекс Музыке и отключите зарубежный VPN."
                )
            }
            if (response.code == 404) {
                return YandexPlaylistLoadResult.Error(
                    "Плейлист не найден или скрыт настройками приватности."
                )
            }
            if (!response.isSuccessful) {
                return YandexPlaylistLoadResult.Error(
                    "Яндекс Музыка временно не отвечает (HTTP ${response.code})."
                )
            }

            val body = response.body?.string().orEmpty()
            if (body.isBlank()) {
                return YandexPlaylistLoadResult.Error("Получен пустой ответ от Яндекс Музыки.")
            }

            val root = JSONObject(body)
            val result = root.optJSONObject("result")
                ?: return YandexPlaylistLoadResult.Error(
                    "Не удалось получить плейлист. Убедитесь, что он открыт для просмотра по ссылке."
                )

            val playlistTitle = result.optString("title").trim().ifEmpty { "Яндекс Музыка" }
            val tracksArray = result.optJSONArray("tracks")
                ?: return YandexPlaylistLoadResult.Error("В этом плейлисте нет доступных треков.")

            val orderedSlots = ArrayList<Pair<String, YandexTrackEntry?>>(tracksArray.length())
            val missingIds = LinkedHashSet<String>()

            for (i in 0 until tracksArray.length()) {
                val item = tracksArray.optJSONObject(i) ?: continue
                val nestedTrack = item.optJSONObject("track")
                val fallbackId = item.optString("id").trim()
                if (nestedTrack != null) {
                    val parsed = parseTrackObject(nestedTrack, fallbackId)
                    if (parsed != null) {
                        orderedSlots.add(parsed.id to parsed)
                    }
                } else if (fallbackId.isNotEmpty()) {
                    orderedSlots.add(fallbackId to null)
                    missingIds.add(fallbackId)
                }
            }

            val hydratedMap = if (missingIds.isNotEmpty()) {
                fetchTracksByIds(missingIds.toList())
            } else {
                emptyMap()
            }

            val finalTracks = ArrayList<YandexTrackEntry>(orderedSlots.size)
            val seenIds = HashSet<String>(orderedSlots.size)
            for ((slotId, directTrack) in orderedSlots) {
                val resolved = directTrack ?: hydratedMap[slotId] ?: continue
                if (seenIds.add(resolved.id)) {
                    finalTracks.add(resolved)
                }
            }

            if (finalTracks.isEmpty()) {
                return YandexPlaylistLoadResult.Error(
                    "В плейлисте не найдено треков для переноса."
                )
            }

            return YandexPlaylistLoadResult.Success(
                YandexPlaylistPayload(
                    title = playlistTitle,
                    tracks = finalTracks
                )
            )
        }
    }

    private suspend fun fetchAlbumJson(apiUrl: String): YandexPlaylistLoadResult {
        val request = buildApiGetRequest(apiUrl)
        executeWithDohFallback(request).use { response ->
            if (response.code == 401 || response.code == 403 || response.code == 451) {
                return YandexPlaylistLoadResult.Error(
                    "Альбом недоступен в текущем регионе. Попробуйте отключить зарубежный VPN."
                )
            }
            if (response.code == 404) {
                return YandexPlaylistLoadResult.Error("Альбом не найден.")
            }
            if (!response.isSuccessful) {
                return YandexPlaylistLoadResult.Error(
                    "Яндекс Музыка временно не отвечает (HTTP ${response.code})."
                )
            }

            val body = response.body?.string().orEmpty()
            val root = JSONObject(body)
            val result = root.optJSONObject("result")
                ?: return YandexPlaylistLoadResult.Error("Не удалось загрузить альбом.")

            val albumTitle = result.optString("title").trim().ifEmpty { "Альбом" }
            val volumes = result.optJSONArray("volumes")
                ?: return YandexPlaylistLoadResult.Error("В альбоме не найдено треков.")

            val tracks = ArrayList<YandexTrackEntry>()
            val seenIds = HashSet<String>()
            for (v in 0 until volumes.length()) {
                val disc = volumes.optJSONArray(v) ?: continue
                for (i in 0 until disc.length()) {
                    val obj = disc.optJSONObject(i) ?: continue
                    val parsed = parseTrackObject(obj, "") ?: continue
                    if (seenIds.add(parsed.id)) {
                        tracks.add(parsed)
                    }
                }
            }

            if (tracks.isEmpty()) {
                return YandexPlaylistLoadResult.Error("В альбоме не найдено треков.")
            }

            return YandexPlaylistLoadResult.Success(
                YandexPlaylistPayload(
                    title = albumTitle,
                    tracks = tracks
                )
            )
        }
    }

    private suspend fun fetchTracksByIds(ids: List<String>): Map<String, YandexTrackEntry> {
        val result = HashMap<String, YandexTrackEntry>(ids.size)
        val chunks = ids.chunked(TRACK_BATCH_SIZE)
        for (chunk in chunks) {
            currentCoroutineContext().ensureActive()
            val formBody = FormBody.Builder()
                .add("track-ids", chunk.joinToString(","))
                .build()
            val request = Request.Builder()
                .url("$API_BASE/tracks")
                .post(formBody)
                .header("User-Agent", HitmosRepository.USER_AGENT)
                .header("Accept", "application/json")
                .header("Accept-Language", "ru-RU,ru;q=0.9,en;q=0.7")
                .build()

            runCatching {
                executeWithDohFallback(request).use { response ->
                    if (!response.isSuccessful) return@use
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank()) return@use
                    val root = JSONObject(body)
                    val arr: JSONArray = root.optJSONArray("result") ?: return@use
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val parsed = parseTrackObject(obj, "") ?: continue
                        result[parsed.id] = parsed
                    }
                }
            }
        }
        return result
    }

    internal fun parseTrackObject(obj: JSONObject, fallbackId: String): YandexTrackEntry? {
        val rawTitle = obj.optString("title").trim()
        if (rawTitle.isEmpty()) return null

        val rawVersion = obj.optString("version").trim()
        val fullTitle = if (
            rawVersion.isNotEmpty() &&
            !rawTitle.contains(rawVersion, ignoreCase = true)
        ) {
            "$rawTitle ($rawVersion)"
        } else {
            rawTitle
        }

        val artistsArr = obj.optJSONArray("artists")
        val artistNames = ArrayList<String>()
        if (artistsArr != null) {
            for (i in 0 until artistsArr.length()) {
                val aObj = artistsArr.optJSONObject(i) ?: continue
                val name = aObj.optString("name").trim()
                if (name.isNotEmpty() && name !in artistNames) {
                    artistNames.add(name)
                }
            }
        }
        val artist = if (artistNames.isNotEmpty()) {
            artistNames.joinToString(", ")
        } else {
            "Неизвестный исполнитель"
        }

        val durationMs = obj.optLong("durationMs", 0L).coerceAtLeast(0L)
        val durationSec = durationMs / 1000L

        val id = obj.optString("id").trim()
            .ifEmpty { obj.optString("realId").trim() }
            .ifEmpty { fallbackId }
            .ifEmpty { "${artist.hashCode()}_${fullTitle.hashCode()}" }

        val rawCover = obj.optString("coverUri").trim()
            .ifEmpty { obj.optString("ogImage").trim() }
            .ifEmpty {
                obj.optJSONArray("albums")
                    ?.optJSONObject(0)
                    ?.optString("coverUri")
                    .orEmpty()
                    .trim()
            }
        val coverUrl = normalizeCoverUrl(rawCover)

        return YandexTrackEntry(
            id = id,
            title = fullTitle,
            artist = artist,
            durationSec = durationSec,
            coverUrl = coverUrl
        )
    }

    private fun normalizeCoverUrl(raw: String): String? {
        if (raw.isBlank() || raw.equals("null", ignoreCase = true)) return null
        val sized = raw.replace("%%", "400x400")
        return when {
            sized.startsWith("https://", ignoreCase = true) -> sized
            sized.startsWith("http://", ignoreCase = true) -> "https://" + sized.removePrefix("http://")
            sized.startsWith("//") -> "https:$sized"
            else -> "https://$sized"
        }
    }

    private suspend fun resolveRedirectUrl(url: String): String? {
        return runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", HitmosRepository.USER_AGENT)
                .header("Accept", "text/html,*/*;q=0.5")
                .build()
            executeWithDohFallback(request).use { response ->
                response.request.url.toString()
            }
        }.getOrNull()
    }

    private fun buildApiGetRequest(url: String): Request {
        return Request.Builder()
            .url(url)
            .header("User-Agent", HitmosRepository.USER_AGENT)
            .header("Accept", "application/json")
            .header("Accept-Language", "ru-RU,ru;q=0.9,en;q=0.7")
            .build()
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
            if (!shouldTryDoh) throw firstError

            currentCoroutineContext().ensureActive()
            if (!SideBNetwork.tryRefreshDohForHost(request.url.host)) {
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

    internal fun extractUrlFromInput(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        val match = URL_EXTRACT_REGEX.find(trimmed)
        if (match != null) {
            return match.value.trimEnd('.', ',', ')', ']', ';')
        }
        if (trimmed.contains("music.yandex.", ignoreCase = true)) {
            val clean = trimmed.substringBefore(' ').trim()
            return if (clean.startsWith("http://", ignoreCase = true) ||
                clean.startsWith("https://", ignoreCase = true)
            ) {
                clean
            } else {
                "https://$clean"
            }
        }
        return null
    }

    private fun isYandexMusicUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.ROOT)
        return lower.contains("music.yandex.") || lower.contains("yandex.ru/music")
    }

    private fun parseLinkTarget(url: String): YandexLinkTarget? {
        val withoutQuery = url.substringBefore('?').substringBefore('#').trimEnd('/')
        UUID_PLAYLIST_REGEX.find(withoutQuery)?.let { m ->
            val uuid = decodeSegment(m.groupValues[1])
            if (uuid.isNotEmpty()) {
                return YandexLinkTarget.PlaylistUuid(uuid)
            }
        }
        USER_PLAYLIST_REGEX.find(withoutQuery)?.let { m ->
            val owner = decodeSegment(m.groupValues[1])
            val kind = decodeSegment(m.groupValues[2])
            if (owner.isNotEmpty() && kind.isNotEmpty()) {
                return YandexLinkTarget.UserPlaylist(owner, kind)
            }
        }
        ALBUM_REGEX.find(withoutQuery)?.let { m ->
            val albumId = m.groupValues[1]
            if (albumId.isNotEmpty()) {
                return YandexLinkTarget.Album(albumId)
            }
        }
        return null
    }

    private fun decodeSegment(segment: String): String {
        return runCatching { URLDecoder.decode(segment, "UTF-8") }.getOrDefault(segment).trim()
    }

    companion object {
        private const val API_BASE = "https://api.music.yandex.net"
        private const val TRACK_BATCH_SIZE = 100

        private val URL_EXTRACT_REGEX = Regex("https?://[^\\s\"'<>]+", RegexOption.IGNORE_CASE)
        private val UUID_PLAYLIST_REGEX = Regex(
            "music\\.yandex\\.[a-z]+/playlists/([A-Za-z0-9._-]+)",
            RegexOption.IGNORE_CASE
        )
        private val USER_PLAYLIST_REGEX = Regex(
            "music\\.yandex\\.[a-z]+/users/([^/]+)/playlists/([0-9]+)",
            RegexOption.IGNORE_CASE
        )
        private val ALBUM_REGEX = Regex(
            "music\\.yandex\\.[a-z]+/album/([0-9]+)",
            RegexOption.IGNORE_CASE
        )
    }
}
