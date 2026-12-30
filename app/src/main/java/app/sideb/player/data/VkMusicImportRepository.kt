package app.sideb.player.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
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
import java.net.UnknownHostException
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

private data class VkLinkTarget(
    val ownerId: String,
    val playlistId: String,
    val accessHash: String,
    val preferredDomain: String
) {
    val isAllAudioSection: Boolean
        get() = playlistId == "-1"
}

class VkMusicImportRepository {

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
                "Вставьте ссылку на плейлист VK (например, vk.ru/music/playlist/... или ссылку из «Поделиться»)."
            )

        var target = parseLinkTarget(extractedUrl)
        if (target == null && isVkShortOrMusicUrl(extractedUrl)) {
            val resolved = resolveRedirectUrl(extractedUrl)
            if (resolved != null) {
                target = parseLinkTarget(resolved)
            }
        }

        val resolvedTarget = target
            ?: return@withContext YandexPlaylistLoadResult.Error(
                "Не удалось распознать ссылку VK. Скопируйте ссылку на открытый плейлист VK через «Поделиться»."
            )

        try {
            val refererSlug = buildString {
                append(resolvedTarget.ownerId)
                append('_')
                append(resolvedTarget.playlistId)
                if (resolvedTarget.accessHash.isNotEmpty()) {
                    append('_')
                    append(resolvedTarget.accessHash)
                }
            }
            val initialPageUrl = if (resolvedTarget.isAllAudioSection) {
                "https://${resolvedTarget.preferredDomain}/audios${resolvedTarget.ownerId}"
            } else {
                "https://${resolvedTarget.preferredDomain}/music/playlist/$refererSlug"
            }

            // Прогреваем сессионные куки VK и фиксируем фактический домен после редиректа (vk.ru / vk.com)
            val effectiveHost = warmupVkCookies(initialPageUrl) ?: resolvedTarget.preferredDomain
            val effectiveReferer = if (resolvedTarget.isAllAudioSection) {
                "https://$effectiveHost/audios${resolvedTarget.ownerId}"
            } else {
                "https://$effectiveHost/music/playlist/$refererSlug"
            }

            var playlistTitle = "VK Музыка"
            val collectedTracks = ArrayList<ImportedTrackEntry>()
            val seenIds = HashSet<String>()
            var offset = 0

            for (page in 0 until MAX_PAGES) {
                currentCoroutineContext().ensureActive()
                if (page > 0) {
                    delay(PAGE_DELAY_MS)
                }

                val pageResponse = fetchSectionPage(
                    host = effectiveHost,
                    referer = effectiveReferer,
                    target = resolvedTarget,
                    offset = offset
                ) ?: break

                val playlistObj = extractPlaylistObject(pageResponse)
                if (playlistObj == null) {
                    if (page == 0) {
                        return@withContext YandexPlaylistLoadResult.Error(
                            if (resolvedTarget.isAllAudioSection) {
                                "Раздел «Моя музыка» скрыт настройками приватности. Добавьте треки в открытый плейлист VK и вставьте ссылку на него."
                            } else {
                                "Плейлист VK недоступен по ссылке. Убедитесь, что плейлист открыт, и скопируйте ссылку через «Поделиться»."
                            }
                        )
                    }
                    break
                }

                if (page == 0) {
                    val rawTitle = decodeHtmlEntities(playlistObj.optString("title")).trim()
                    if (rawTitle.isNotEmpty()) {
                        playlistTitle = rawTitle
                    }
                }

                val listArr = playlistObj.optJSONArray("list")
                val pageParsedCount = if (listArr != null) {
                    appendTracksFromList(listArr, collectedTracks, seenIds)
                } else {
                    0
                }

                val hasMore = playlistObj.optBoolean("hasMore", false) ||
                    playlistObj.optInt("hasMore", 0) == 1
                val nextOffset = playlistObj.optInt("nextOffset", -1)

                if (!hasMore || pageParsedCount <= 0) {
                    break
                }

                val candidateNext = if (nextOffset > offset) nextOffset else offset + pageParsedCount
                if (candidateNext <= offset) {
                    break
                }
                offset = candidateNext
            }

            if (collectedTracks.isEmpty()) {
                return@withContext YandexPlaylistLoadResult.Error(
                    if (resolvedTarget.isAllAudioSection) {
                        "Не удалось прочитать «Мою музыку» без входа (доступ ограничен). Сделайте плейлист в VK, скопируйте на него ссылку и вставьте сюда."
                    } else {
                        "В этом плейлисте VK не найдено доступных треков. Проверьте, что плейлист открыт по ссылке."
                    }
                )
            }

            YandexPlaylistLoadResult.Success(
                YandexPlaylistPayload(
                    title = playlistTitle,
                    tracks = collectedTracks
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: UnknownHostException) {
            YandexPlaylistLoadResult.Error("Нет подключения к сети. Проверьте интернет.")
        } catch (_: SocketTimeoutException) {
            YandexPlaylistLoadResult.Error("Превышено время ожидания ответа от VK.")
        } catch (_: IOException) {
            YandexPlaylistLoadResult.Error("Ошибка сети при загрузке плейлиста VK.")
        } catch (_: Exception) {
            YandexPlaylistLoadResult.Error("Не удалось разобрать плейлист VK.")
        }
    }

    private suspend fun warmupVkCookies(pageUrl: String): String? {
        val request = Request.Builder()
            .url(pageUrl)
            .header("User-Agent", DESKTOP_USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "ru-RU,ru;q=0.9,en-US;q=0.8,en;q=0.7")
            .build()

        return runCatching {
            executeWithDohFallback(request).use { response ->
                val finalHost = response.request.url.host.lowercase(Locale.ROOT)
                if (finalHost == "vk.ru" || finalHost == "vk.com") {
                    finalHost
                } else if (finalHost.endsWith(".vk.ru")) {
                    "vk.ru"
                } else if (finalHost.endsWith(".vk.com")) {
                    "vk.com"
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private suspend fun fetchSectionPage(
        host: String,
        referer: String,
        target: VkLinkTarget,
        offset: Int
    ): JSONObject? {
        val formBody = FormBody.Builder()
            .add("al", "1")
            .add("access_hash", target.accessHash)
            .add("claim", "0")
            .add("is_loading_all", "1")
            .add("offset", offset.toString())
            .add("owner_id", target.ownerId)
            .add("playlist_id", target.playlistId)
            .add("type", "playlist")
            .build()

        val request = Request.Builder()
            .url("https://$host/al_audio.php?act=load_section")
            .post(formBody)
            .header("User-Agent", DESKTOP_USER_AGENT)
            .header("X-Requested-With", "XMLHttpRequest")
            .header("Referer", referer)
            .header("Origin", "https://$host")
            .header("Accept", "*/*")
            .header("Accept-Language", "ru-RU,ru;q=0.9,en;q=0.7")
            .build()

        executeWithDohFallback(request).use { response ->
            if (!response.isSuccessful) return null
            val body = response.body ?: return null
            val rawBytes = body.bytes()
            if (rawBytes.isEmpty()) return null

            val declaredCharset = body.contentType()?.charset(null)
            val decodedText = decodeVkBytes(rawBytes, declaredCharset).trim()
            val cleaned = if (decodedText.startsWith("<!--")) {
                decodedText.removePrefix("<!--").trim()
            } else {
                decodedText
            }
            if (!cleaned.startsWith("{")) return null
            return runCatching { JSONObject(cleaned) }.getOrNull()
        }
    }

    private fun decodeVkBytes(bytes: ByteArray, declaredCharset: Charset?): String {
        if (declaredCharset != null) {
            return String(bytes, declaredCharset)
        }
        val strictUtf8 = runCatching {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        }.getOrNull()
        return strictUtf8 ?: String(bytes, WINDOWS_1251)
    }

    private fun extractPlaylistObject(root: JSONObject): JSONObject? {
        val payload = root.optJSONArray("payload") ?: return null
        val inner = payload.optJSONArray(1) ?: return null
        for (i in 0 until inner.length()) {
            val candidate = inner.optJSONObject(i) ?: continue
            if (candidate.has("list") || candidate.optString("type").equals("playlist", ignoreCase = true)) {
                return candidate
            }
        }
        return null
    }

    private fun appendTracksFromList(
        listArr: JSONArray,
        out: MutableList<ImportedTrackEntry>,
        seenIds: MutableSet<String>
    ): Int {
        var added = 0
        for (i in 0 until listArr.length()) {
            val tuple = listArr.optJSONArray(i) ?: continue
            if (tuple.length() < 6) continue

            val trackId = tuple.optLong(0, 0L)
            val ownerId = tuple.optLong(1, 0L)
            val rawTitle = decodeHtmlEntities(tuple.optString(3)).trim()
            val rawArtist = decodeHtmlEntities(tuple.optString(4)).trim()
                .ifEmpty { "Неизвестный исполнитель" }
            if (rawTitle.isEmpty()) continue

            val subtitle = if (tuple.length() > 16) {
                decodeHtmlEntities(tuple.optString(16)).trim()
            } else {
                ""
            }
            val fullTitle = if (
                subtitle.isNotEmpty() &&
                !rawTitle.contains(subtitle, ignoreCase = true)
            ) {
                "$rawTitle ($subtitle)"
            } else {
                rawTitle
            }

            val durationSec = tuple.optLong(5, 0L).coerceAtLeast(0L)
            val coverRaw = if (tuple.length() > 14) tuple.optString(14) else ""
            val coverUrl = pickBestCoverUrl(coverRaw)

            val stableId = if (trackId != 0L) {
                "vk_${ownerId}_$trackId"
            } else {
                "vk_${rawArtist.hashCode()}_${fullTitle.hashCode()}_$i"
            }
            if (!seenIds.add(stableId)) continue

            out.add(
                ImportedTrackEntry(
                    id = stableId,
                    title = fullTitle,
                    artist = rawArtist,
                    durationSec = durationSec,
                    coverUrl = coverUrl
                )
            )
            added++
        }
        return added
    }

    private fun pickBestCoverUrl(raw: String): String? {
        if (raw.isBlank()) return null
        val urls = raw.split(',')
            .map { it.trim() }
            .filter { it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true) }
        if (urls.isEmpty()) return null
        return urls.firstOrNull { it.contains("300x300") || it.contains("600x600") }
            ?: urls.first()
    }

    private suspend fun resolveRedirectUrl(url: String): String? {
        return runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", DESKTOP_USER_AGENT)
                .header("Accept", "text/html,*/*;q=0.5")
                .build()
            executeWithDohFallback(request).use { response ->
                response.request.url.toString()
            }
        }.getOrNull()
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

    private fun extractUrlFromInput(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        val match = URL_EXTRACT_REGEX.find(trimmed)
        if (match != null) {
            return match.value.trimEnd('.', ',', ')', ']', ';')
        }
        val lower = trimmed.lowercase(Locale.ROOT)
        if (lower.contains("vk.com") || lower.contains("vk.ru") || lower.contains("vk.cc")) {
            val token = trimmed.substringBefore(' ').trim()
            return if (token.startsWith("http://", ignoreCase = true) ||
                token.startsWith("https://", ignoreCase = true)
            ) {
                token
            } else {
                "https://$token"
            }
        }
        return null
    }

    private fun isVkShortOrMusicUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.ROOT)
        return lower.contains("vk.cc/") || lower.contains("vk.com/") || lower.contains("vk.ru/")
    }

    private fun parseLinkTarget(url: String): VkLinkTarget? {
        val decoded = runCatching { URLDecoder.decode(url, "UTF-8") }.getOrDefault(url)
        val domain = if (decoded.lowercase(Locale.ROOT).contains("vk.com")) "vk.com" else "vk.ru"

        Z_PLAYLIST_REGEX.find(decoded)?.let { m ->
            val ownerId = m.groupValues[1]
            val playlistId = m.groupValues[2]
            val accessHash = m.groupValues[3]
            return VkLinkTarget(ownerId, playlistId, accessHash, domain)
        }

        PATH_PLAYLIST_REGEX.find(decoded)?.let { m ->
            val ownerId = m.groupValues[1]
            val playlistId = m.groupValues[2]
            val accessHash = m.groupValues[3]
            return VkLinkTarget(ownerId, playlistId, accessHash, domain)
        }

        AUDIOS_OWNER_REGEX.find(decoded)?.let { m ->
            val ownerId = m.groupValues[1]
            if (ownerId.isNotEmpty() && ownerId != "0") {
                return VkLinkTarget(ownerId, "-1", "", domain)
            }
        }

        return null
    }

    private fun decodeHtmlEntities(input: String): String {
        if (!input.contains('&')) return input
        val named = input
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#039;", "'")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")

        if (!named.contains("&#")) return named

        return NUMERIC_ENTITY_REGEX.replace(named) { m ->
            val hex = m.groupValues[1]
            val dec = m.groupValues[2]
            val codePoint = if (hex.isNotEmpty()) {
                hex.toIntOrNull(16)
            } else {
                dec.toIntOrNull(10)
            }
            if (codePoint != null && Character.isValidCodePoint(codePoint)) {
                String(Character.toChars(codePoint))
            } else {
                m.value
            }
        }
    }

    companion object {
        private const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        private const val MAX_PAGES = 40
        private const val PAGE_DELAY_MS = 160L
        private val WINDOWS_1251: Charset = Charset.forName("windows-1251")

        private val URL_EXTRACT_REGEX = Regex("https?://[^\\s\"'<>]+", RegexOption.IGNORE_CASE)
        private val Z_PLAYLIST_REGEX = Regex(
            "audio_playlist(-?[0-9]+)_([0-9]+)(?:[/ _]([A-Za-z0-9]+))?",
            RegexOption.IGNORE_CASE
        )
        private val PATH_PLAYLIST_REGEX = Regex(
            "/(?:music/)?(?:playlist|album)/(-?[0-9]+)_([0-9]+)(?:_([A-Za-z0-9]+))?",
            RegexOption.IGNORE_CASE
        )
        private val AUDIOS_OWNER_REGEX = Regex(
            "/audios(-?[0-9]+)(?:[/?#]|$)",
            RegexOption.IGNORE_CASE
        )
        private val NUMERIC_ENTITY_REGEX = Regex("&#(?:[xX]([0-9a-fA-F]+)|([0-9]+));")
    }
}
