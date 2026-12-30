package app.sideb.player.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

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
        private val NON_ALNUM_REGEX = Regex("[^\\p{L}\\p{Nd}]+")
        private val MULTI_SPACE_REGEX = Regex("\\s+")
    }
}
