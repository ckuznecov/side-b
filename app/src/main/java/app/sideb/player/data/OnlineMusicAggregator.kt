package app.sideb.player.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.math.abs

sealed interface OnlineAggregatedSearchResult {
    data class Success(val tracks: List<OnlineTrack>) : OnlineAggregatedSearchResult
    data class Error(val message: String) : OnlineAggregatedSearchResult
}

class OnlineMusicAggregator(context: Context) {

    private val hitmosRepository = HitmosRepository(context.applicationContext)
    private val zvykiRepository = ZvykiRepository(hitmosRepository)

    suspend fun searchTracks(
        query: String,
        hitmosBaseUrl: String = PreferencesRepository.DEFAULT_HITMOS_BASE_URL
    ): OnlineAggregatedSearchResult = supervisorScope {
        val cleanQuery = query.trim()
        if (cleanQuery.length < 2) {
            return@supervisorScope OnlineAggregatedSearchResult.Success(emptyList())
        }

        val hitmosDeferred: Deferred<HitmosSearchResult> = async {
            hitmosRepository.searchTracks(cleanQuery, hitmosBaseUrl)
        }
        val zvykiDeferred: Deferred<HitmosSearchResult> = async {
            zvykiRepository.searchTracks(cleanQuery)
        }

        try {
            val firstPair = select<Pair<OnlineTrackSource, HitmosSearchResult>> {
                hitmosDeferred.onAwait { OnlineTrackSource.HITMOS to it }
                zvykiDeferred.onAwait { OnlineTrackSource.ZVYKI to it }
            }

            val secondSource = if (firstPair.first == OnlineTrackSource.HITMOS) {
                OnlineTrackSource.ZVYKI
            } else {
                OnlineTrackSource.HITMOS
            }
            val secondDeferred = if (secondSource == OnlineTrackSource.HITMOS) {
                hitmosDeferred
            } else {
                zvykiDeferred
            }

            val firstResult = firstPair.second
            val firstHasTracks = firstResult is HitmosSearchResult.Success && firstResult.tracks.isNotEmpty()

            // Если один источник уже вернул треки, ждём второй не дольше 1.5 сек,
            // чтобы заблокированный провайдером источник не тормозил выдачу.
            val secondResult: HitmosSearchResult? = if (firstHasTracks) {
                withTimeoutOrNull(SECOND_SOURCE_GRACE_MS) {
                    secondDeferred.await()
                }
            } else {
                secondDeferred.await()
            }

            if (secondDeferred.isActive) {
                secondDeferred.cancel()
            }

            val hitmosResult = if (firstPair.first == OnlineTrackSource.HITMOS) firstResult else secondResult
            val zvykiResult = if (firstPair.first == OnlineTrackSource.ZVYKI) firstResult else secondResult

            val hitmosTracks = (hitmosResult as? HitmosSearchResult.Success)?.tracks.orEmpty()
            val zvykiTracks = (zvykiResult as? HitmosSearchResult.Success)?.tracks.orEmpty()
            val merged = mergeTracks(hitmosTracks, zvykiTracks)

            if (merged.isNotEmpty()) {
                return@supervisorScope OnlineAggregatedSearchResult.Success(merged)
            }

            val anySucceeded = hitmosResult is HitmosSearchResult.Success ||
                zvykiResult is HitmosSearchResult.Success
            if (anySucceeded) {
                return@supervisorScope OnlineAggregatedSearchResult.Success(emptyList())
            }

            val anyGeoBlocked = hitmosResult is HitmosSearchResult.GeoBlocked ||
                zvykiResult is HitmosSearchResult.GeoBlocked
            val message = if (anyGeoBlocked) {
                "Не удалось загрузить результаты. Проверьте интернет-соединение или настройки VPN."
            } else {
                (hitmosResult as? HitmosSearchResult.Error)?.message
                    ?: (zvykiResult as? HitmosSearchResult.Error)?.message
                    ?: "Не удалось выполнить поиск. Проверьте подключение к интернету."
            }
            OnlineAggregatedSearchResult.Error(message)
        } catch (e: CancellationException) {
            hitmosDeferred.cancel()
            zvykiDeferred.cancel()
            throw e
        }
    }

    suspend fun findBestMatch(
        artist: String,
        title: String,
        durationSec: Long,
        fallbackCoverUrl: String? = null,
        hitmosBaseUrl: String = PreferencesRepository.DEFAULT_HITMOS_BASE_URL
    ): OnlineTrack? {
        val primaryArtist = artist.split(',', '&', ';').firstOrNull()?.trim().orEmpty()
        val cleanTitle = stripBrackets(title).ifBlank { title.trim() }

        val primaryQuery = buildString {
            if (primaryArtist.isNotEmpty() && !primaryArtist.equals("Неизвестный исполнитель", ignoreCase = true)) {
                append(primaryArtist)
                append(' ')
            }
            append(cleanTitle)
        }.trim()

        val firstCandidates = when (val res = searchTracks(primaryQuery, hitmosBaseUrl)) {
            is OnlineAggregatedSearchResult.Success -> res.tracks
            is OnlineAggregatedSearchResult.Error -> emptyList()
        }

        var best = selectBestCandidate(firstCandidates, artist, title, durationSec)

        if (best == null || best.second < STRONG_MATCH_SCORE) {
            val secondaryQuery = if (artist.contains(',') && artist.trim() != primaryArtist) {
                "${artist.trim()} $cleanTitle".take(90)
            } else if (cleanTitle != title.trim()) {
                "$primaryArtist ${title.trim()}".trim().take(90)
            } else {
                ""
            }
            if (secondaryQuery.length >= 2 && !secondaryQuery.equals(primaryQuery, ignoreCase = true)) {
                val extra = when (val res = searchTracks(secondaryQuery, hitmosBaseUrl)) {
                    is OnlineAggregatedSearchResult.Success -> res.tracks
                    is OnlineAggregatedSearchResult.Error -> emptyList()
                }
                val secondBest = selectBestCandidate(extra, artist, title, durationSec)
                if (secondBest != null && (best == null || secondBest.second > best.second)) {
                    best = secondBest
                }
            }
        }

        val winner = best?.takeIf { it.second >= MIN_ACCEPT_SCORE }?.first ?: return null
        return if (winner.imageUrl.isNullOrBlank() && !fallbackCoverUrl.isNullOrBlank()) {
            winner.copy(imageUrl = fallbackCoverUrl)
        } else {
            winner
        }
    }

    suspend fun downloadTrack(
        track: OnlineTrack,
        hitmosBaseUrl: String = PreferencesRepository.DEFAULT_HITMOS_BASE_URL,
        onProgress: (Float) -> Unit
    ): HitmosDownloadResult {
        val referer = when (track.source) {
            OnlineTrackSource.HITMOS -> PreferencesRepository.normalizeHitmosBaseUrl(hitmosBaseUrl)
            OnlineTrackSource.ZVYKI -> ZvykiRepository.BASE_URL
        }
        return hitmosRepository.downloadTrack(
            track = track,
            refererBaseUrl = referer,
            onProgress = onProgress
        )
    }

    internal fun mergeTracks(
        primaryTracks: List<OnlineTrack>,
        secondaryTracks: List<OnlineTrack>
    ): List<OnlineTrack> {
        val result = ArrayList<OnlineTrack>(primaryTracks.size + secondaryTracks.size)
        val seenIds = HashSet<Long>()
        val seenSignatures = HashSet<String>()

        fun append(list: List<OnlineTrack>) {
            for (track in list) {
                if (!seenIds.add(track.id)) continue
                val signature = buildDedupSignature(track)
                if (signature.isNotEmpty() && !seenSignatures.add(signature)) continue
                result.add(track)
            }
        }

        // Сначала треки с обложками, затем дополняем уникальными из второго источника
        append(primaryTracks)
        append(secondaryTracks)
        return result
    }

    private fun selectBestCandidate(
        candidates: List<OnlineTrack>,
        targetArtist: String,
        targetTitle: String,
        targetDurationSec: Long
    ): Pair<OnlineTrack, Int>? {
        if (candidates.isEmpty()) return null
        var bestTrack: OnlineTrack? = null
        var bestScore = Int.MIN_VALUE

        val targetNormTitle = normalizeForDedup(stripBrackets(targetTitle)).ifEmpty { normalizeForDedup(targetTitle) }
        val targetNormFullTitle = normalizeForDedup(targetTitle)
        val targetTitleTokens = tokenize(targetNormTitle)
        val targetArtists = targetArtist.split(',', '&', ';', '/')
            .map { normalizeForDedup(it) }
            .filter { it.isNotEmpty() }
        val targetArtistTokens = targetArtists.flatMap { tokenize(it) }.toSet()
        val targetFullCombined = normalizeForDedup("$targetArtist $targetTitle")

        for (candidate in candidates) {
            val score = scoreCandidate(
                candidate = candidate,
                targetNormTitle = targetNormTitle,
                targetNormFullTitle = targetNormFullTitle,
                targetTitleTokens = targetTitleTokens,
                targetArtists = targetArtists,
                targetArtistTokens = targetArtistTokens,
                targetFullCombined = targetFullCombined,
                targetDurationSec = targetDurationSec
            )
            if (score > bestScore) {
                bestScore = score
                bestTrack = candidate
            }
        }

        return bestTrack?.let { it to bestScore }
    }

    private fun scoreCandidate(
        candidate: OnlineTrack,
        targetNormTitle: String,
        targetNormFullTitle: String,
        targetTitleTokens: Set<String>,
        targetArtists: List<String>,
        targetArtistTokens: Set<String>,
        targetFullCombined: String,
        targetDurationSec: Long
    ): Int {
        val candNormTitle = normalizeForDedup(candidate.title)
        val candCleanTitle = normalizeForDedup(stripBrackets(candidate.title)).ifEmpty { candNormTitle }
        val candNormArtist = normalizeForDedup(candidate.artist)
        val candCombined = "$candNormArtist $candNormTitle"

        var score = 0

        // 1. Название трека
        val titleMatches = when {
            candNormTitle == targetNormFullTitle || candCleanTitle == targetNormTitle -> {
                score += 55
                true
            }
            targetNormTitle.length >= 3 && (candNormTitle.contains(targetNormTitle) || targetNormTitle.contains(candCleanTitle)) -> {
                score += 36
                true
            }
            else -> {
                val candTokens = tokenize(candNormTitle)
                if (targetTitleTokens.isNotEmpty()) {
                    val overlap = targetTitleTokens.count { it in candTokens }
                    val ratio = overlap.toFloat() / targetTitleTokens.size.toFloat()
                    if (ratio >= 0.75f) {
                        score += 30
                        true
                    } else if (ratio >= 0.5f) {
                        score += 18
                        true
                    } else {
                        false
                    }
                } else {
                    false
                }
            }
        }
        if (!titleMatches) return -100

        // 2. Исполнитель
        if (targetArtists.isNotEmpty()) {
            val exactArtistMatch = targetArtists.any { ta ->
                candNormArtist == ta || candNormArtist.contains(ta) || ta.contains(candNormArtist)
            }
            if (exactArtistMatch) {
                score += 40
            } else {
                val candArtistTokens = tokenize(candCombined)
                val overlap = targetArtistTokens.count { it in candArtistTokens }
                if (overlap > 0 && targetArtistTokens.isNotEmpty()) {
                    val ratio = overlap.toFloat() / targetArtistTokens.size.toFloat()
                    score += (ratio * 30f).toInt()
                } else {
                    score -= 22
                }
            }
        }

        // 3. Длительность (сильный сигнал для выбора оригинала)
        if (targetDurationSec > 0L && candidate.durationSec > 0L) {
            val diff = abs(targetDurationSec - candidate.durationSec)
            score += when {
                diff <= 3L -> 24
                diff <= 7L -> 15
                diff <= 15L -> 6
                diff <= 30L -> -4
                diff <= 60L -> -18
                else -> -32
            }
        }

        // 4. Штраф за случайные ремиксы / slowed / bass boosted / каверы, если их не было в исходнике
        for (variant in UNWANTED_VARIANT_TOKENS) {
            val wantedInTarget = targetFullCombined.contains(variant)
            if (!wantedInTarget && candCombined.contains(variant)) {
                score -= 26
                break
            }
        }

        // 5. Небольшой бонус за наличие обложки
        if (!candidate.imageUrl.isNullOrBlank()) {
            score += 5
        }

        return score
    }

    private fun stripBrackets(raw: String): String {
        return BRACKETS_REGEX.replace(raw, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
    }

    private fun tokenize(normalized: String): Set<String> {
        if (normalized.isEmpty()) return emptySet()
        return normalized.split(' ')
            .filter { it.length >= 2 }
            .toSet()
    }

    private fun buildDedupSignature(track: OnlineTrack): String {
        val artist = normalizeForDedup(track.artist)
        val title = normalizeForDedup(track.title)
        if (artist.isEmpty() && title.isEmpty()) return ""
        return "$artist|$title"
    }

    private fun normalizeForDedup(raw: String): String {
        return raw
            .lowercase(Locale.ROOT)
            .replace('ё', 'е')
            .replace(NON_ALNUM_REGEX, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
    }

    companion object {
        private const val SECOND_SOURCE_GRACE_MS = 1_500L
        private const val MIN_ACCEPT_SCORE = 46
        private const val STRONG_MATCH_SCORE = 85
        private val NON_ALNUM_REGEX = Regex("[^\\p{L}\\p{Nd}]+")
        private val MULTI_SPACE_REGEX = Regex("\\s+")
        private val BRACKETS_REGEX = Regex("[(\\[{][^)\\]}]*[)\\]}]")
        private val UNWANTED_VARIANT_TOKENS = listOf(
            "remix", "ремикс", "rmx", "slowed", "speed up", "sped up", "nightcore",
            "bass boosted", "bassboost", "8d", "cover", "кавер", "karaoke", "караоке",
            "instrumental", "минус", "ringtone", "рингтон", "mashup", "мешап", "live"
        )
    }
}
