package app.sideb.player.player

import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect
import android.media.audiofx.Equalizer
import androidx.annotation.StringRes
import app.sideb.player.R
import app.sideb.player.data.AudioSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class EqualizerBandSpec(
    val index: Int,
    val centerFreqHz: Int
) {
    val label: String
        get() = when {
            centerFreqHz >= 1000 -> {
                val khz = centerFreqHz / 1000f
                if (khz % 1f == 0f) {
                    "${khz.toInt()} кГц"
                } else {
                    String.format(Locale.ROOT, "%.1f кГц", khz)
                }
            }
            else -> "$centerFreqHz Гц"
        }
}

data class EqualizerHardwareInfo(
    val isSupported: Boolean = true,
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val bands: List<EqualizerBandSpec> = DEFAULT_BAND_SPECS
) {
    companion object {
        val DEFAULT_BAND_SPECS = listOf(
            EqualizerBandSpec(0, 60),
            EqualizerBandSpec(1, 230),
            EqualizerBandSpec(2, 910),
            EqualizerBandSpec(3, 3600),
            EqualizerBandSpec(4, 14000)
        )
    }
}

enum class BuiltInEqPreset(
    val id: String,
    @StringRes val labelRes: Int,
    val bandLevelsMb: List<Int>
) {
    FLAT(AudioSettings.DEFAULT_EQ_PRESET_ID, R.string.eq_preset_flat, listOf(0, 0, 0, 0, 0)),
    BASS("bass_boost", R.string.eq_preset_bass, listOf(550, 350, 0, 50, 150)),
    VOCAL("vocal", R.string.eq_preset_vocal, listOf(-150, 100, 450, 350, 100)),
    ROCK("rock", R.string.eq_preset_rock, listOf(400, 200, -100, 250, 450)),
    ELECTRONIC("electronic", R.string.eq_preset_electronic, listOf(500, 300, -50, 200, 450)),
    ACOUSTIC("acoustic", R.string.eq_preset_acoustic, listOf(200, 150, 250, 300, 150))
}

class AudioEffectsManager(
    private val appContext: Context
) {
    private var equalizer: Equalizer? = null
    private var attachedSessionId: Int = 0
    private var latestSettings: AudioSettings = AudioSettings()

    private val _hardwareInfo = MutableStateFlow(EqualizerHardwareInfo())
    val hardwareInfo: StateFlow<EqualizerHardwareInfo> = _hardwareInfo.asStateFlow()

    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == attachedSessionId) return

        releaseEqualizerOnly()
        attachedSessionId = audioSessionId

        val created = runCatching {
            Equalizer(0, audioSessionId)
        }.getOrNull()

        if (created == null) {
            _hardwareInfo.value = EqualizerHardwareInfo(isSupported = false)
            return
        }

        equalizer = created
        val range = runCatching { created.bandLevelRange }.getOrNull()
        val minMb = range?.getOrNull(0)?.toInt() ?: -1500
        val maxMb = range?.getOrNull(1)?.toInt() ?: 1500
        val count = runCatching { created.numberOfBands.toInt() }.getOrDefault(0)

        val bandSpecs = if (count > 0) {
            val visibleCount = minOf(count, AudioSettings.EQ_BAND_COUNT)
            List(visibleCount) { idx ->
                val freqMhz = runCatching { created.getCenterFreq(idx.toShort()) }.getOrDefault(0)
                val freqHz = (freqMhz / 1000).coerceAtLeast(30)
                EqualizerBandSpec(index = idx, centerFreqHz = freqHz)
            }
        } else {
            EqualizerHardwareInfo.DEFAULT_BAND_SPECS
        }

        _hardwareInfo.value = EqualizerHardwareInfo(
            isSupported = count > 0,
            minLevelMb = minMb,
            maxLevelMb = maxMb,
            bands = bandSpecs
        )

        notifySystemSessionOpened(audioSessionId)
        applySettings(latestSettings)
    }

    fun applySettings(settings: AudioSettings) {
        latestSettings = settings
        val eq = equalizer ?: return
        val info = _hardwareInfo.value
        if (!info.isSupported) return

        runCatching {
            eq.enabled = settings.equalizerEnabled
            val hwBands = eq.numberOfBands.toInt()
            val bandCount = minOf(hwBands, settings.equalizerBandLevelsMb.size)
            for (i in 0 until bandCount) {
                val clamped = settings.equalizerBandLevelsMb[i]
                    .coerceIn(info.minLevelMb, info.maxLevelMb)
                    .toShort()
                eq.setBandLevel(i.toShort(), clamped)
            }
        }
    }

    fun release() {
        val prevSession = attachedSessionId
        releaseEqualizerOnly()
        if (prevSession > 0) {
            notifySystemSessionClosed(prevSession)
        }
        attachedSessionId = 0
    }

    private fun releaseEqualizerOnly() {
        equalizer?.let { eq ->
            runCatching { eq.enabled = false }
            runCatching { eq.release() }
        }
        equalizer = null
    }

    private fun notifySystemSessionOpened(sessionId: Int) {
        runCatching {
            val intent = Intent(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION).apply {
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, appContext.packageName)
                putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
            }
            appContext.sendBroadcast(intent)
        }
    }

    private fun notifySystemSessionClosed(sessionId: Int) {
        runCatching {
            val intent = Intent(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION).apply {
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, appContext.packageName)
            }
            appContext.sendBroadcast(intent)
        }
    }

    companion object {
        fun openSystemEqualizer(context: Context, audioSessionId: Int): Boolean {
            if (audioSessionId <= 0) return false
            val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, audioSessionId)
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val resolved = intent.resolveActivity(context.packageManager) ?: return false
            return runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }
    }
}
