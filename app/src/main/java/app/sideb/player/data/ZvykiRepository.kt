package app.sideb.player.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class ZvykiRepository(
    private val hitmosRepository: HitmosRepository
) {

    suspend fun searchTracks(query: String): HitmosSearchResult = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.length < 2) {
            return@withContext HitmosSearchResult.Success(emptyList())
        }

        val searchUrl = BASE_URL.toHttpUrl().newBuilder()
            .addPathSegments("api/search")
            .addQueryParameter("q", cleanQuery)
            .build()

        val request = Request.Builder()
            .url(searchUrl)
            .header("User-Agent", HitmosRepository.USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "ru-RU,ru;q=0.9,en-US;q=0.8,en;q=0.7")
            .header("Referer", "$BASE_URL/")
            .build()

        try {
            hitmosRepository.executeWithDohFallback(request).use { response ->
                val body = response.body?.string().orEmpty()
                if (response.code == 403) {
                    return@withContext HitmosSearchResult.GeoBlocked(BASE_URL)
                }
                if (!response.isSuccessful) {
                    return@withContext HitmosSearchResult.Error("Сервис временно недоступен.")
                }
                val tracks = parseTracksFromHtml(body)
                HitmosSearchResult.Success(tracks)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: UnknownHostException) {
            HitmosSearchResult.Error("Нет подключения к сети. Проверьте интернет.")
        } catch (_: SocketTimeoutException) {
            HitmosSearchResult.Error("Превышено время ожидания ответа.")
        } catch (_: IOException) {
            HitmosSearchResult.Error("Ошибка сети при выполнении поиска.")
        } catch (_: Exception) {
            HitmosSearchResult.Error("Не удалось обработать результаты поиска.")
        }
    }

    internal fun parseTracksFromHtml(html: String): List<OnlineTrack> {
        if (html.isBlank()) return emptyList()

        val collected = LinkedHashMap<Long, OnlineTrack>()

        for (match in LI_TRACK_REGEX.findAll(html)) {
            val attrsRaw = match.groupValues[1]
            val innerHtml = match.groupValues[2]

            val attrs = extractAttributes(attrsRaw)
            val cssClasses = attrs["class"].orEmpty().split(WHITESPACE_REGEX)
            if ("track" !in cssClasses) continue

            val mp3Url = decodeHtmlEntities(attrs["data-mp3"].orEmpty()).trim()
            if (!mp3Url.startsWith("https://", ignoreCase = true) &&
                !mp3Url.startsWith("http://", ignoreCase = true)
            ) {
                continue
            }

            val rawId = attrs["data-id"]?.trim()?.toLongOrNull()
                ?: ((mp3Url.hashCode().toLong() and 0x7FFFFFFFL).coerceAtLeast(1L))
            val scopedId = makeScopedOnlineTrackId(OnlineTrackSource.ZVYKI, rawId)
            if (collected.containsKey(scopedId)) continue

            val durationMs = attrs["data-duration"]?.trim()?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            val durationSec = durationMs / 1000L

            val artistRaw = ARTIST_SPAN_REGEX.find(innerHtml)?.groupValues?.getOrNull(1).orEmpty()
            val titleRaw = TITLE_SPAN_REGEX.find(innerHtml)?.groupValues?.getOrNull(1).orEmpty()

            var artist = cleanHtmlText(artistRaw)
            var title = cleanHtmlText(titleRaw)

            if (title.isEmpty()) continue
            if (artist.isEmpty()) {
                artist = "Неизвестный исполнитель"
            }

            // Если в обоих полях продублирована строка «Исполнитель - Название», аккуратно разделяем
            if (artist.equals(title, ignoreCase = true)) {
                val splitPair = splitCombinedArtistTitle(title)
                if (splitPair != null) {
                    artist = splitPair.first
                    title = splitPair.second
                }
            } else {
                // Убираем лишний дубль исполнителя в начале названия
                for (sep in SEPARATORS) {
                    val prefix = artist + sep
                    if (title.startsWith(prefix, ignoreCase = true) && title.length > prefix.length) {
                        title = title.substring(prefix.length).trim()
                        break
                    }
                }
            }

            if (title.isEmpty()) continue

            collected[scopedId] = OnlineTrack(
                id = scopedId,
                title = title,
                artist = artist,
                durationSec = durationSec,
                playUrl = mp3Url,
                downloadUrl = mp3Url,
                imageUrl = null,
                source = OnlineTrackSource.ZVYKI
            )
        }

        return collected.values.toList()
    }

    private fun extractAttributes(attrsRaw: String): Map<String, String> {
        val map = HashMap<String, String>()
        for (match in ATTR_REGEX.findAll(attrsRaw)) {
            map[match.groupValues[1].lowercase()] = match.groupValues[2]
        }
        return map
    }

    private fun cleanHtmlText(raw: String): String {
        if (raw.isEmpty()) return ""
        val withoutTags = TAG_STRIP_REGEX.replace(raw, "")
        return decodeHtmlEntities(withoutTags)
            .replace(WHITESPACE_REGEX, " ")
            .trim()
    }

    private fun splitCombinedArtistTitle(combined: String): Pair<String, String>? {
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
        const val BASE_URL = "https://zvyki.com"

        private val LI_TRACK_REGEX = Regex(
            "<li\\b([^>]*)>(.*?)</li>",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
        )
        private val ATTR_REGEX = Regex("([a-zA-Z0-9_-]+)\\s*=\\s*\"([^\"]*)\"")
        private val ARTIST_SPAN_REGEX = Regex(
            "<span[^>]*class=\"[^\"]*\\bcartist\\b[^\"]*\"[^>]*>(.*?)</span>",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
        )
        private val TITLE_SPAN_REGEX = Regex(
            "<span[^>]*class=\"[^\"]*\\bctitle\\b[^\"]*\"[^>]*>(.*?)</span>",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
        )
        private val TAG_STRIP_REGEX = Regex("<[^>]+>")
        private val WHITESPACE_REGEX = Regex("\\s+")
        private val NUMERIC_ENTITY_REGEX = Regex("&#(?:[xX]([0-9a-fA-F]+)|([0-9]+));")
        private val SEPARATORS = listOf(" - ", " – ", " — ")
    }
}
