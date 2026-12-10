package com.presy.app.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class EqPresetSpec(
    val name: String,
    val levelsMillibels: List<Int>
)

data class EqHardwareState(
    val isAttached: Boolean = false,
    val bandCount: Int = 5,
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val bandLabels: List<String> = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz"),
    val presets: List<EqPresetSpec> = defaultPresets()
) {
    companion object {
        fun defaultPresets(): List<EqPresetSpec> = listOf(
            EqPresetSpec("Flat", listOf(0, 0, 0, 0, 0)),
            EqPresetSpec("Bass Boost", listOf(700, 450, 50, -100, 100)),
            EqPresetSpec("Pop", listOf(-150, 300, 550, 350, -150)),
            EqPresetSpec("Rock", listOf(550, 300, -150, 350, 600)),
            EqPresetSpec("Jazz", listOf(400, 250, -150, 250, 450)),
            EqPresetSpec("Vocal", listOf(-250, -100, 550, 600, 150)),
            EqPresetSpec("Electronic", listOf(650, 450, 0, 300, 600)),
            EqPresetSpec("Classical", listOf(450, 250, -50, 350, 500))
        )
    }
}

@Singleton
class EqEffectsController @Inject constructor() {

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var currentSessionId: Int = -1

    private var latestEnabled: Boolean = false
    private var latestBands: List<Int> = listOf(0, 0, 0, 0, 0)
    private var latestBass: Int = 0
    private var latestVirtualizer: Int = 0

    private val _hardwareState = MutableStateFlow(EqHardwareState())
    val hardwareState: StateFlow<EqHardwareState> = _hardwareState.asStateFlow()

    fun attachToAudioSession(audioSessionId: Int) {
        if (audioSessionId <= 0) return
        if (currentSessionId == audioSessionId && equalizer != null) {
            applyCurrentSettings()
            return
        }
        release()
        currentSessionId = audioSessionId

        runCatching {
            val eq = Equalizer(0, audioSessionId)
            val bands = eq.numberOfBands.toInt().coerceIn(1, 5)
            val range = eq.bandLevelRange
            val minMb = range.getOrNull(0)?.toInt() ?: -1500
            val maxMb = range.getOrNull(1)?.toInt() ?: 1500
            val labels = (0 until bands).map { idx ->
                val hz = eq.getCenterFreq(idx.toShort()) / 1000
                if (hz >= 1000) "${hz / 1000}kHz" else "${hz}Hz"
            }
            equalizer = eq
            _hardwareState.value = EqHardwareState(
                isAttached = true,
                bandCount = bands,
                minLevelMb = minMb,
                maxLevelMb = maxMb,
                bandLabels = labels,
                presets = EqHardwareState.defaultPresets()
            )
        }

        runCatching {
            bassBoost = BassBoost(0, audioSessionId)
        }
        runCatching {
            virtualizer = Virtualizer(0, audioSessionId)
        }
        applyCurrentSettings()
    }

    fun updateSettings(
        enabled: Boolean,
        bandLevels: List<Int>,
        bassStrength: Int,
        virtualizerStrength: Int
    ) {
        latestEnabled = enabled
        latestBands = bandLevels
        latestBass = bassStrength.coerceIn(0, 1000)
        latestVirtualizer = virtualizerStrength.coerceIn(0, 1000)
        applyCurrentSettings()
    }

    private fun applyCurrentSettings() {
        val hw = _hardwareState.value
        runCatching {
            equalizer?.let { eq ->
                eq.enabled = latestEnabled
                val count = eq.numberOfBands.toInt().coerceAtMost(latestBands.size)
                for (i in 0 until count) {
                    val clamped = latestBands[i].coerceIn(hw.minLevelMb, hw.maxLevelMb)
                    eq.setBandLevel(i.toShort(), clamped.toShort())
                }
            }
        }
        runCatching {
            bassBoost?.let { bb ->
                bb.enabled = latestEnabled && latestBass > 0
                if (bb.strengthSupported) {
                    bb.setStrength(latestBass.toShort())
                }
            }
        }
        runCatching {
            virtualizer?.let { virt ->
                virt.enabled = latestEnabled && latestVirtualizer > 0
                if (virt.strengthSupported) {
                    virt.setStrength(latestVirtualizer.toShort())
                }
            }
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        currentSessionId = -1
        _hardwareState.value = _hardwareState.value.copy(isAttached = false)
    }
}
