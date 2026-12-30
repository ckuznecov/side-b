package app.sideb.player.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeoutOrNull
import java.util.EnumMap
import kotlin.math.abs

sealed interface OnlineAggregatedSearchResult {
    data class Success(val tracks: List<OnlineTrack>) : OnlineAggregatedSearchResult
    data class Error(val message: String) : OnlineAggregatedSearchResult
}

private data class VariantRule(
    val id: String,
    val regex: Regex,
    val penalty: Int
)

private data class SearchQueryContext(
    val normQuery: String,
    val queryTokens: List<String>,
    val wantedVariantIds: Set<String>,
    val wantsShort: Boolean,
    val wantsLong: Boolean
)

class OnlineMusicAggregator(context: Context) {

    private val musifyRepository = MusifyRepository()
    private val hitmosRepository = HitmosRepository()
    private val zvykiRepository = ZvykiRepository()
    private val trackDownloader = TrackDownloader(context.applicationContext)

    suspend fun searchTracks(
        query: String,
        hitmosBaseUrl: String = PreferencesRepository.DEFAULT_HITMOS_BASE_URL
    ): OnlineAggregatedSearchResult = supervisorScope {
        val cleanQuery = query.trim()
        if (cleanQuery.length < 2) {
            return@supervisorScope OnlineAggregatedSearchResult.Success(emptyList())
        }

        val musifyDeferred: Deferred<OnlineSearchResult> = async {
            musifyRepository.searchTracks(cleanQuery)
        }
        val hitmosDeferred: Deferred<OnlineSearchResult> = async {
            hitmosRepository.searchTracks(cleanQuery, hitmosBaseUrl)
        }
        val zvykiDeferred: Deferred<OnlineSearchResult> = async {
            zvykiRepository.searchTracks(cleanQuery)
        }

        val pending = mutableListOf(
            OnlineTrackSource.MUSIFY to musifyDeferred,
            OnlineTrackSource.HITMOS to hitmosDeferred,
            OnlineTrackSource.ZVYKI to zvykiDeferred
        )
        val completed = EnumMap<OnlineTrackSource, OnlineSearchResult>(OnlineTrackSource::class.java)

        try {
            var graceDeadlineNanos: Long? = null

            while (pending.isNotEmpty()) {
                val remainingGraceMs = graceDeadlineNanos?.let { deadline ->
                    ((deadline - System.nanoTime()) / 1_000_000L).coerceAtLeast(0L)
                }
                if (remainingGraceMs != null && remainingGraceMs <= 0L) {
                    break
                }

                val nextCompleted: Pair<OnlineTrackSource, OnlineSearchResult>? = if (remainingGraceMs != null) {
                    withTimeoutOrNull(remainingGraceMs) {
                        select<Pair<OnlineTrackSource, OnlineSearchResult>> {
                            pending.forEach { (source, deferred) ->
                                deferred.onAwait { source to it }
                            }
                        }
                    }
                } else {
                    select<Pair<OnlineTrackSource, OnlineSearchResult>> {
                        pending.forEach { (source, deferred) ->
                            deferred.onAwait { source to it }
                        }
                    }
                }

                if (nextCompleted == null) {
                    break
                }

                val (source, result) = nextCompleted
                completed[source] = result
                pending.removeAll { it.first == source }

                val nowNanos = System.nanoTime()
                val musifyDone = OnlineTrackSource.MUSIFY in completed
                val musifyHasTracks = (completed[OnlineTrackSource.MUSIFY] as? OnlineSearchResult.Success)
                    ?.tracks
                    ?.isNotEmpty() == true
                val anyHasTracks = completed.values.any {
                    it is OnlineSearchResult.Success && it.tracks.isNotEmpty()
                }

                if (anyHasTracks) {
                    // Приоритетному источнику (musify) даём расширенное окно, если резервный ответил раньше.
                    // Когда приоритетный уже ответил (с треками или без), резервные ждём недолго.
                    val windowMs = if (musifyHasTracks || musifyDone) {
                        FALLBACK_SOURCES_GRACE_MS
                    } else {
                        PRIMARY_SOURCE_GRACE_MS
                    }
                    val candidateDeadline = nowNanos + windowMs * 1_000_000L
                    graceDeadlineNanos = graceDeadlineNanos?.let { minOf(it, candidateDeadline) }
                        ?: candidateDeadline
                }
            }

            pending.forEach { (_, deferred) ->
                if (deferred.isActive) deferred.cancel()
            }

            val musifyResult = completed[OnlineTrackSource.MUSIFY]
            val hitmosResult = completed[OnlineTrackSource.HITMOS]
            val zvykiResult = completed[OnlineTrackSource.ZVYKI]

            val merged = mergeTracks(
                (musifyResult as? OnlineSearchResult.Success)?.tracks.orEmpty(),
                (hitmosResult as? OnlineSearchResult.Success)?.tracks.orEmpty(),
                (zvykiResult as? OnlineSearchResult.Success)?.tracks.orEmpty()
            )

            if (merged.isNotEmpty()) {
                return@supervisorScope OnlineAggregatedSearchResult.Success(
                    rankSearchResults(cleanQuery, merged)
                )
            }

            val results = listOfNotNull(musifyResult, hitmosResult, zvykiResult)
            val anySucceeded = results.any { it is OnlineSearchResult.Success }
            if (anySucceeded) {
                return@supervisorScope OnlineAggregatedSearchResult.Success(emptyList())
            }

            val anyGeoBlocked = results.any { it is OnlineSearchResult.GeoBlocked }
            val message = if (anyGeoBlocked) {
                "Не удалось загрузить результаты. Проверьте интернет-соединение или настройки VPN."
            } else {
                results.firstNotNullOfOrNull { (it as? OnlineSearchResult.Error)?.message }
                    ?: "Не удалось выполнить поиск. Проверьте подключение к интернету."
            }
            OnlineAggregatedSearchResult.Error(message)
        } catch (e: CancellationException) {
            musifyDeferred.cancel()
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
    ): TrackDownloadResult {
        val referer = when (track.source) {
            OnlineTrackSource.MUSIFY -> MusifyRepository.BASE_URL
            OnlineTrackSource.HITMOS -> PreferencesRepository.normalizeHitmosBaseUrl(hitmosBaseUrl)
            OnlineTrackSource.ZVYKI -> ZvykiRepository.BASE_URL
        }
        return trackDownloader.downloadTrack(
            track = track,
            refererBaseUrl = referer,
            onProgress = onProgress
        )
    }

    internal fun mergeTracks(vararg lists: List<OnlineTrack>): List<OnlineTrack> {
        val totalCapacity = lists.sumOf { it.size }
        if (totalCapacity == 0) return emptyList()

        val result = ArrayList<OnlineTrack>(totalCapacity)
        val seenIds = HashSet<Long>(totalCapacity)
        val indexBySignature = HashMap<String, Int>(totalCapacity)

        for (list in lists) {
            for (track in list) {
                if (!seenIds.add(track.id)) continue
                val signature = normalizeTrackMatchKey(track.artist, track.title)
                val existingIdx = if (signature.isNotEmpty()) indexBySignature[signature] else null

                if (existingIdx == null) {
                    if (signature.isNotEmpty()) {
                        indexBySignature[signature] = result.size
                    }
                    result.add(track)
                } else {
                    result[existingIdx] = pickBetterDuplicate(result[existingIdx], track)
                }
            }
        }

        return result
    }

    internal fun rankSearchResults(query: String, tracks: List<OnlineTrack>): List<OnlineTrack> {
        if (tracks.size <= 1) return tracks
        val ctx = buildQueryContext(query)
        if (ctx.normQuery.isEmpty()) return tracks

        return tracks
            .mapIndexed { idx, track ->
                IndexedScoredTrack(
                    track = track,
                    score = scoreSearchResult(track, ctx),
                    originalIndex = idx
                )
            }
            .sortedWith(
                compareByDescending<IndexedScoredTrack> { it.score }
                    .thenBy { it.originalIndex }
            )
            .map { it.track }
    }

    private data class IndexedScoredTrack(
        val track: OnlineTrack,
        val score: Int,
        val originalIndex: Int
    )

    private fun pickBetterDuplicate(existing: OnlineTrack, incoming: OnlineTrack): OnlineTrack {
        val existingScore = metadataQualityScore(existing)
        val incomingScore = metadataQualityScore(incoming)
        return if (incomingScore > existingScore) {
            incoming.copy(
                imageUrl = incoming.imageUrl ?: existing.imageUrl,
                durationSec = if (incoming.durationSec > 0L) incoming.durationSec else existing.durationSec
            )
        } else {
            existing.copy(
                imageUrl = existing.imageUrl ?: incoming.imageUrl,
                durationSec = if (existing.durationSec > 0L) existing.durationSec else incoming.durationSec
            )
        }
    }

    private fun metadataQualityScore(track: OnlineTrack): Int {
        var score = when (track.source) {
            OnlineTrackSource.MUSIFY -> 40
            OnlineTrackSource.HITMOS -> 20
            OnlineTrackSource.ZVYKI -> 10
        }
        if (!track.imageUrl.isNullOrBlank()) score += 10
        if (track.durationSec > 0L) score += 6
        return score
    }

    private fun buildQueryContext(query: String): SearchQueryContext {
        val normQuery = normalizeTrackText(query)
        val rawTokens = normQuery.split(' ').filter { it.isNotEmpty() }
        val filtered = rawTokens.filter { it.length >= 2 }
        val queryTokens = if (filtered.isNotEmpty()) filtered else rawTokens

        val wantedVariants = HashSet<String>()
        for (rule in VARIANT_RULES) {
            if (rule.regex.containsMatchIn(normQuery)) {
                wantedVariants.add(rule.id)
            }
        }

        val wantsShort = SHORT_QUERY_REGEX.containsMatchIn(normQuery)
        val wantsLong = LONG_QUERY_REGEX.containsMatchIn(normQuery)

        return SearchQueryContext(
            normQuery = normQuery,
            queryTokens = queryTokens,
            wantedVariantIds = wantedVariants,
            wantsShort = wantsShort,
            wantsLong = wantsLong
        )
    }

    private fun scoreSearchResult(track: OnlineTrack, ctx: SearchQueryContext): Int {
        val normArtist = normalizeTrackText(track.artist)
        val normTitle = normalizeTrackText(track.title)
        val cleanTitle = normalizeTrackText(stripBrackets(track.title)).ifEmpty { normTitle }
        val combined = "$normArtist $normTitle".trim()
        val combinedClean = "$normArtist $cleanTitle".trim()

        val allTrackTokens = tokenizeSet(combined)
        val cleanTrackTokens = tokenizeSet(combinedClean)
        val artistTokens = tokenizeSet(normArtist)
        val titleTokens = tokenizeSet(cleanTitle)

        var score = 0

        // 1. Полнота и точность совпадения с запросом
        if (ctx.queryTokens.isNotEmpty()) {
            var matchedWeight = 0f
            var cleanMatchedCount = 0
            var matchedInArtist = false
            var matchedInTitle = false

            for (qToken in ctx.queryTokens) {
                val exactMatch = qToken in allTrackTokens
                val prefixMatch = !exactMatch && qToken.length >= 3 &&
                    allTrackTokens.any { it.startsWith(qToken) }
                if (exactMatch) {
                    matchedWeight += 1f
                } else if (prefixMatch) {
                    matchedWeight += 0.72f
                }

                if (qToken in cleanTrackTokens || (qToken.length >= 3 && cleanTrackTokens.any { it.startsWith(qToken) })) {
                    cleanMatchedCount++
                }
                if (qToken in artistTokens || (qToken.length >= 3 && artistTokens.any { it.startsWith(qToken) })) {
                    matchedInArtist = true
                }
                if (qToken in titleTokens || (qToken.length >= 3 && titleTokens.any { it.startsWith(qToken) })) {
                    matchedInTitle = true
                }
            }

            val coverage = matchedWeight / ctx.queryTokens.size.toFloat()
            score += (coverage * 85f).toInt()

            if (cleanMatchedCount == ctx.queryTokens.size) {
                score += 22
            }
            if (matchedInArtist && matchedInTitle) {
                score += 20
                val extraTitleTokens = titleTokens.count { tToken ->
                    tToken !in FEATURE_WORDS &&
                        ctx.queryTokens.none { q -> tToken == q || (q.length >= 3 && tToken.startsWith(q)) }
                }
                score -= minOf(extraTitleTokens * 9, 27)
            }
        }

        // Бонусы за точное совпадение фразы
        when {
            combinedClean == ctx.normQuery || cleanTitle == ctx.normQuery -> score += 45
            normTitle == ctx.normQuery -> score += 38
            normArtist == ctx.normQuery -> score += 28
            combinedClean.contains(ctx.normQuery) || cleanTitle.contains(ctx.normQuery) -> score += 22
            combined.contains(ctx.normQuery) -> score += 10
        }

        // 2. Жёсткое понижение ремиксов, slowed, каверов, минусовок и т.п., если их не просили в запросе
        val variantPenalty = computeUnwantedVariantPenalty(
            rawTitle = track.title,
            combinedNormalized = combined,
            queryNormalized = ctx.normQuery,
            wantedVariantIds = ctx.wantedVariantIds
        )
        if (variantPenalty < 0) {
            score += variantPenalty
        } else {
            score += 18
        }

        // 3. Проверка длительности (отсекаем рингтоны/сниппеты и 40-минутные миксы)
        val duration = track.durationSec
        if (duration > 0L) {
            score += when {
                duration < 45L && !ctx.wantsShort -> -55
                duration < 75L && !ctx.wantsShort -> -18
                duration > 900L && !ctx.wantsLong -> -45
                duration in 90L..480L -> 8
                else -> 0
            }
        }

        // 4. Приоритет основного источника (не перекрывает штраф за ремикс и неточное совпадение)
        score += when (track.source) {
            OnlineTrackSource.MUSIFY -> 14
            OnlineTrackSource.HITMOS -> 4
            OnlineTrackSource.ZVYKI -> 0
        }

        // 5. Небольшой приоритет карточкам с обложкой и длительностью
        if (!track.imageUrl.isNullOrBlank()) score += 6
        if (duration > 0L) score += 4

        return score
    }

    private fun computeUnwantedVariantPenalty(
        rawTitle: String,
        combinedNormalized: String,
        queryNormalized: String,
        wantedVariantIds: Set<String>
    ): Int {
        var worstPenalty = 0
        var triggeredCount = 0

        for (rule in VARIANT_RULES) {
            if (rule.id in wantedVariantIds) continue
            if (rule.regex.containsMatchIn(combinedNormalized)) {
                triggeredCount++
                if (rule.penalty < worstPenalty) {
                    worstPenalty = rule.penalty
                }
            }
        }

        if (triggeredCount > 0) {
            val extra = minOf((triggeredCount - 1) * 15, 30)
            return worstPenalty - extra
        }

        // Проверяем текст внутри скобок в названии: фиты и remastered оставляем,
        // а неизвестные пометки версии (не указанные в запросе) слегка понижаем.
        for (match in BRACKETS_REGEX.findAll(rawTitle)) {
            val inside = normalizeTrackText(match.value)
            if (inside.isEmpty()) continue
            if (SAFE_BRACKET_REGEX.containsMatchIn(inside)) continue
            if (queryNormalized.isNotEmpty() && queryNormalized.contains(inside)) continue
            return -18
        }

        return 0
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

        val targetNormTitle = normalizeTrackText(stripBrackets(targetTitle)).ifEmpty { normalizeTrackText(targetTitle) }
        val targetNormFullTitle = normalizeTrackText(targetTitle)
        val targetTitleTokens = tokenizeSet(targetNormTitle)
        val targetArtists = targetArtist.split(',', '&', ';', '/')
            .map { normalizeTrackText(it) }
            .filter { it.isNotEmpty() }
        val targetArtistTokens = targetArtists.flatMap { tokenizeSet(it) }.toSet()
        val targetFullCombined = normalizeTrackText("$targetArtist $targetTitle")
        val targetWantedVariants = VARIANT_RULES
            .filter { it.regex.containsMatchIn(targetFullCombined) }
            .mapTo(HashSet()) { it.id }

        for (candidate in candidates) {
            val score = scoreCandidate(
                candidate = candidate,
                targetNormTitle = targetNormTitle,
                targetNormFullTitle = targetNormFullTitle,
                targetTitleTokens = targetTitleTokens,
                targetArtists = targetArtists,
                targetArtistTokens = targetArtistTokens,
                targetFullCombined = targetFullCombined,
                targetWantedVariants = targetWantedVariants,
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
        targetWantedVariants: Set<String>,
        targetDurationSec: Long
    ): Int {
        val candNormTitle = normalizeTrackText(candidate.title)
        val candCleanTitle = normalizeTrackText(stripBrackets(candidate.title)).ifEmpty { candNormTitle }
        val candNormArtist = normalizeTrackText(candidate.artist)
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
                val candTokens = tokenizeSet(candNormTitle)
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
                val candArtistTokens = tokenizeSet(candCombined)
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
        val variantPenalty = computeUnwantedVariantPenalty(
            rawTitle = candidate.title,
            combinedNormalized = candCombined,
            queryNormalized = targetFullCombined,
            wantedVariantIds = targetWantedVariants
        )
        if (variantPenalty <= -80) {
            score -= 36
        } else if (variantPenalty < 0) {
            score -= 10
        }

        // 5. Приоритет основного источника при равной релевантности
        score += when (candidate.source) {
            OnlineTrackSource.MUSIFY -> 8
            OnlineTrackSource.HITMOS -> 3
            OnlineTrackSource.ZVYKI -> 0
        }

        // 6. Небольшой бонус за наличие обложки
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

    private fun tokenizeSet(normalized: String): Set<String> {
        if (normalized.isEmpty()) return emptySet()
        val parts = normalized.split(' ').filter { it.isNotEmpty() }
        val longParts = parts.filter { it.length >= 2 }
        return if (longParts.isNotEmpty()) longParts.toSet() else parts.toSet()
    }

    companion object {
        private const val PRIMARY_SOURCE_GRACE_MS = 2_800L
        private const val FALLBACK_SOURCES_GRACE_MS = 1_000L
        private const val MIN_ACCEPT_SCORE = 46
        private const val STRONG_MATCH_SCORE = 85
        private val MULTI_SPACE_REGEX = Regex("\\s+")
        private val BRACKETS_REGEX = Regex("[(\\[{][^)\\]}]*[)\\]}]")

        private val FEATURE_WORDS = setOf("feat", "ft", "featuring", "vs", "prod")

        private val SAFE_BRACKET_REGEX = Regex(
            "(?:^|\\s)(?:feat|ft|featuring|при\\s+уч|original|orig|remaster(?:ed)?|explicit|clean|album\\s+version|single\\s+version|bonus\\s+track|deluxe)(?:\\s|$)"
        )

        private val SHORT_QUERY_REGEX = Regex(
            "(?:^|\\s)(?:ringtone|рингтон|звонок|intro|интро|snippet|сниппет|skit|скит)(?:\\s|$)"
        )
        private val LONG_QUERY_REGEX = Regex(
            "(?:^|\\s)(?:mix|микс|megamix|мегамикс|set|сет|concert|концерт|album|альбом|playlist|подборка)(?:\\s|$)"
        )

        // Границы слов через (?<!\p{L}) / (?!\p{L}) корректно работают и с латиницей, и с кириллицей
        private fun wordRegex(pattern: String): Regex {
            return Regex("(?<![\\p{L}\\p{Nd}])(?:$pattern)(?![\\p{L}\\p{Nd}])")
        }

        private val VARIANT_RULES = listOf(
            VariantRule(
                id = "remix",
                regex = wordRegex("remix|rmx|ремикс|ремікс|rework|bootleg|бутлег|mashup|мешап|мэшап|flip|club\\s+mix|dance\\s+mix|extended(?:\\s+mix|\\s+version)?|vip\\s+mix|dub\\s+mix|radio\\s+edit"),
                penalty = -115
            ),
            VariantRule(
                id = "speed_reverb",
                regex = wordRegex("slowed|slow\\s+reverb|reverb|реверб|замедлен[\\p{L}]*|speed\\s*up|sped\\s*up|ускорен[\\p{L}]*|nightcore|найткор|daycore|pitched"),
                penalty = -115
            ),
            VariantRule(
                id = "bass_8d",
                regex = wordRegex("bass\\s*boost(?:ed)?|басс\\s*буст|басс|8d|16d|3d\\s+audio|super\\s+slowed"),
                penalty = -115
            ),
            VariantRule(
                id = "tiktok_edit",
                regex = wordRegex("tiktok|tik\\s+tok|тик\\s*ток|edit|эдит|phonk|фонк|hardstyle|хардстайл|lofi|lo\\s+fi|drill\\s+remix|trap\\s+remix"),
                penalty = -105
            ),
            VariantRule(
                id = "cover_karaoke",
                regex = wordRegex("cover|кавер|tribute|трибьют|karaoke|караоке|instrumental|инструментал|минус(?:овка)?|minus|acapella|акапелла|backing\\s+track|parody|пародия|type\\s+beat"),
                penalty = -105
            ),
            VariantRule(
                id = "ringtone_snippet",
                regex = wordRegex("ringtone|рингтон|на\\s+звонок|snippet|сниппет|teaser|тизер|demo|демо"),
                penalty = -100
            ),
            VariantRule(
                id = "acoustic_live",
                regex = wordRegex("acoustic|акустик[\\p{L}]*|unplugged|piano\\s+version|guitar\\s+version|music\\s+box|8\\s*bit|chiptune|lullaby|live|лайв|концерт[\\p{L}]*"),
                penalty = -85
            ),
            VariantRule(
                id = "dj",
                regex = wordRegex("dj|диджей"),
                penalty = -85
            )
        )
    }
}
