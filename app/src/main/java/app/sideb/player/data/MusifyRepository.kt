package app.sideb.player.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class MusifyRepository {

    suspend fun searchTracks(query: String): OnlineSearchResult = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.length < 2) {
            return@withContext OnlineSearchResult.Success(emptyList())
        }

        val searchUrl = BASE_URL.toHttpUrl().newBuilder()
            .addPathSegment("search")
            .addQueryParameter("searchText", cleanQuery)
            .build()

        val request = Request.Builder()
            .url(searchUrl)
            .header("User-Agent", SideBNetwork.USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "ru-RU,ru;q=0.9,en-US;q=0.8,en;q=0.7")
            .header("Referer", "$BASE_URL/")
            .build()

        try {
            SideBNetwork.executeWithDohFallback(request).use { response ->
                val body = response.body?.string().orEmpty()
                if (response.code == 403 || response.code == 503 || isBlockedOrChallenge(body)) {
                    return@withContext OnlineSearchResult.GeoBlocked(BASE_URL)
                }
                if (!response.isSuccessful) {
                    return@withContext OnlineSearchResult.Error("Сервис временно недоступен.")
                }
                val tracks = parseTracksFromHtml(body)
                OnlineSearchResult.Success(tracks)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: UnknownHostException) {
            OnlineSearchResult.Error("Нет подключения к сети. Проверьте интернет.")
        } catch (_: SocketTimeoutException) {
            OnlineSearchResult.Error("Превышено время ожидания ответа.")
        } catch (_: IOException) {
            OnlineSearchResult.Error("Ошибка сети при выполнении поиска.")
        } catch (_: Exception) {
            OnlineSearchResult.Error("Не удалось обработать результаты поиска.")
        }
    }

    internal fun parseTracksFromHtml(html: String): List<OnlineTrack> {
        if (html.isBlank()) return emptyList()

        val matches = ITEM_OPEN_REGEX.findAll(html).toList()
        if (matches.isEmpty()) return emptyList()

        val collected = LinkedHashMap<Long, OnlineTrack>(matches.size)

        for (i in matches.indices) {
            val match = matches[i]
            val openAttrs = extractAttributes(match.groupValues[1])

            if (openAttrs["data-copyrighted"].equals("true", ignoreCase = true)) {
                continue
            }

            val rawId = openAttrs["data-song-id"]?.trim()?.toLongOrNull() ?: continue
            if (rawId <= 0L) continue

            val scopedId = makeScopedOnlineTrackId(OnlineTrackSource.MUSIFY, rawId)
            if (collected.containsKey(scopedId)) continue

            val sliceStart = match.range.last + 1
            val sliceEnd = if (i + 1 < matches.size) {
                matches[i + 1].range.first
            } else {
                minOf(html.length, sliceStart + MAX_CARD_SLICE_CHARS)
            }
            if (sliceStart >= sliceEnd) continue
            val cardBody = html.substring(sliceStart, sliceEnd)

            var artist = cleanText(openAttrs["data-artist"].orEmpty())
            var title = cleanText(openAttrs["data-name"].orEmpty())

            if (artist.isEmpty() || title.isEmpty()) {
                val combinedTitle = DATA_TITLE_REGEX.find(cardBody)?.groupValues?.getOrNull(1).orEmpty()
                val split = splitArtistTitle(cleanText(combinedTitle))
                if (split != null) {
                    if (artist.isEmpty()) artist = split.first
                    if (title.isEmpty()) title = split.second
                }
            }

            if (title.isEmpty()) continue
            if (artist.isEmpty()) {
                artist = "Неизвестный исполнитель"
            }

            val rawDuration = openAttrs["data-duration"]
                ?: DATA_DURATION_REGEX.find(cardBody)?.groupValues?.getOrNull(1)
            val durationSec = parseDurationSec(rawDuration)

            val rawArt = openAttrs["data-art"]
                ?: DATA_ART_REGEX.find(cardBody)?.groupValues?.getOrNull(1)
                ?: COVER_IMG_SRC_REGEX.find(cardBody)?.groupValues?.getOrNull(1)
            val imageUrl = resolveUrl(rawArt.orEmpty()).ifEmpty { null }

            // На musify.club /track/dl/... закрыт авторизацией, а /track/play/{id} отдаёт 302 на подписанный MP3 с Range.
            val streamUrl = "$BASE_URL/track/play/$rawId"

            collected[scopedId] = OnlineTrack(
                id = scopedId,
                title = title,
                artist = artist,
                durationSec = durationSec,
                playUrl = streamUrl,
                downloadUrl = streamUrl,
                imageUrl = imageUrl,
                source = OnlineTrackSource.MUSIFY
            )
        }

        return collected.values.toList()
    }

    private fun isBlockedOrChallenge(html: String): Boolean {
        return html.contains("cf-browser-verification", ignoreCase = true) ||
            html.contains("Just a moment...", ignoreCase = true) ||
            html.contains("Checking your browser", ignoreCase = true)
    }

    private fun extractAttributes(attrsRaw: String): Map<String, String> {
        val map = HashMap<String, String>()
        for (match in ATTR_REGEX.findAll(attrsRaw)) {
            map[match.groupValues[1].lowercase()] = match.groupValues[2]
        }
        return map
    }

    private fun cleanText(raw: String): String {
        if (raw.isBlank()) return ""
        return decodeHtmlEntities(raw)
            .replace(WHITESPACE_REGEX, " ")
            .trim()
    }

    private fun splitArtistTitle(combined: String): Pair<String, String>? {
        for (sep in SEPARATORS) {
            val idx = combined.indexOf(sep)
            if (idx > 0 && idx + sep.length < combined.length) {
                val left = combined.substring(0, idx).trim()
                val right = combined.substring(idx + sep.length).trim()
                if (left.isNotEmpty() && right.isNotEmpty()) {
                    return left to right
                }
            }
        }
        return null
    }

    private fun parseDurationSec(raw: String?): Long {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty()) return 0L
        val parts = clean.split(':')
        if (parts.size !in 2..3) return clean.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        var total = 0L
        for (part in parts) {
            val value = part.trim().toLongOrNull() ?: return 0L
            if (value < 0L) return 0L
            total = total * 60L + value
        }
        return total
    }

    private fun resolveUrl(raw: String): String {
        val clean = decodeHtmlEntities(raw).trim()
        if (clean.isEmpty() || clean.equals("null", ignoreCase = true)) return ""
        return when {
            clean.startsWith("https://", ignoreCase = true) -> clean
            clean.startsWith("http://", ignoreCase = true) -> clean
            clean.startsWith("//") -> "https:$clean"
            clean.startsWith("/") -> "$BASE_URL$clean"
            else -> ""
        }
    }

    companion object {
        const val BASE_URL = "https://musify.club"
        private const val MAX_CARD_SLICE_CHARS = 8_192

        private val ITEM_OPEN_REGEX = Regex(
            "<(?:div|li)\\b([^>]*class\\s*=\\s*\"[^\"]*\\bplaylist__item\\b[^\"]*\"[^>]*)>",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
        )
        private val ATTR_REGEX = Regex("([a-zA-Z0-9_-]+)\\s*=\\s*\"([^\"]*)\"")
        private val DATA_TITLE_REGEX = Regex("data-title\\s*=\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE)
        private val DATA_DURATION_REGEX = Regex("data-duration\\s*=\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE)
        private val DATA_ART_REGEX = Regex("data-art\\s*=\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE)
        private val COVER_IMG_SRC_REGEX = Regex(
            "<img[^>]*src\\s*=\\s*\"([^\"]+)\"[^>]*class\\s*=\\s*\"[^\"]*tracklist__cover[^\"]*\"",
            RegexOption.IGNORE_CASE
        )
        private val WHITESPACE_REGEX = Regex("\\s+")
        private val SEPARATORS = listOf(" - ", " – ", " — ")
    }
}
