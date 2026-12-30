package app.sideb.player.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import org.json.JSONArray
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

sealed interface OnlineSearchResult {
    data class Success(val tracks: List<OnlineTrack>) : OnlineSearchResult
    data class GeoBlocked(val baseUrl: String) : OnlineSearchResult
    data class Error(val message: String) : OnlineSearchResult
}

class HitmosRepository {

    suspend fun searchTracks(
        query: String,
        baseUrl: String = PreferencesRepository.DEFAULT_HITMOS_BASE_URL
    ): OnlineSearchResult = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.length < 2) {
            return@withContext OnlineSearchResult.Success(emptyList())
        }

        val normalizedBase = PreferencesRepository.normalizeHitmosBaseUrl(baseUrl)
        val parsedBase = normalizedBase.toHttpUrlOrNull()
            ?: return@withContext OnlineSearchResult.Error("Не удалось выполнить поиск.")

        val searchUrl = parsedBase.newBuilder()
            .addPathSegment("search")
            .addQueryParameter("q", cleanQuery)
            .build()

        val request = Request.Builder()
            .url(searchUrl)
            .header("User-Agent", SideBNetwork.USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "ru-RU,ru;q=0.9,en-US;q=0.8,en;q=0.7")
            .header("Referer", "$normalizedBase/")
            .build()

        try {
            SideBNetwork.executeWithDohFallback(request).use { response ->
                val body = response.body?.string().orEmpty()
                if (response.code == 403 || isGeoBlockPage(body)) {
                    return@withContext OnlineSearchResult.GeoBlocked(normalizedBase)
                }
                if (!response.isSuccessful) {
                    return@withContext OnlineSearchResult.Error("Сервис временно недоступен.")
                }
                val tracks = parseTracksFromHtml(body, normalizedBase)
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
                    val baseId = if (rawId > 0L) {
                        rawId
                    } else {
                        ((playUrl.ifEmpty { downloadUrl }).hashCode().toLong() and 0x7FFFFFFFL).coerceAtLeast(1L)
                    }
                    val scopedId = makeScopedOnlineTrackId(OnlineTrackSource.HITMOS, baseId)
                    val durationSec = obj.optLong("duration", 0L).coerceAtLeast(0L)
                    val rawImage = obj.optString("image").trim()
                    val imageUrl = if (rawImage.isEmpty() || rawImage.equals("null", ignoreCase = true)) {
                        null
                    } else {
                        resolveUrl(rawImage, baseUrl).ifEmpty { null }
                    }

                    collected.putIfAbsent(
                        scopedId,
                        OnlineTrack(
                            id = scopedId,
                            title = title,
                            artist = artist,
                            durationSec = durationSec,
                            playUrl = playUrl.ifEmpty { downloadUrl },
                            downloadUrl = downloadUrl.ifEmpty { playUrl },
                            imageUrl = imageUrl,
                            source = OnlineTrackSource.HITMOS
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
        // Временные мосты для совместимости между этапами рефакторинга (удаляются на финальном этапе)
        const val USER_AGENT = SideBNetwork.USER_AGENT
        fun buildTrackFileName(track: OnlineTrack): String = TrackDownloader.buildTrackFileName(track)
    }
}
