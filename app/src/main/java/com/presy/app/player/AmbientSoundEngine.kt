package com.presy.app.player

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.presy.app.data.AmbientSoundType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Random
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.sin

data class AmbientUiState(
    val type: AmbientSoundType = AmbientSoundType.OFF,
    val volume: Float = 0.35f,
    val isPlaying: Boolean = false
)

@Singleton
class AmbientSoundEngine @Inject constructor() {
    private val _state = MutableStateFlow(AmbientUiState())
    val state: StateFlow<AmbientUiState> = _state.asStateFlow()

    @Volatile private var currentType: AmbientSoundType = AmbientSoundType.OFF
    @Volatile private var baseVolume: Float = 0.35f
    @Volatile private var fadeMultiplier: Float = 1f

    private val running = AtomicBoolean(false)
    private var workerThread: Thread? = null
    private var audioTrack: AudioTrack? = null

    fun configure(type: AmbientSoundType, volume: Float) {
        baseVolume = volume.coerceIn(0f, 1f)
        val typeChanged = currentType != type
        currentType = type
        _state.value = AmbientUiState(
            type = type,
            volume = baseVolume,
            isPlaying = type != AmbientSoundType.OFF
        )

        if (type == AmbientSoundType.OFF) {
            stop()
        } else {
            runCatching {
                audioTrack?.setVolume((baseVolume * fadeMultiplier).coerceIn(0f, 1f))
            }
            if (typeChanged || !running.get()) {
                startLoop()
            }
        }
    }

    fun setFadeMultiplier(multiplier: Float) {
        fadeMultiplier = multiplier.coerceIn(0f, 1f)
        runCatching {
            audioTrack?.setVolume((baseVolume * fadeMultiplier).coerceIn(0f, 1f))
        }
    }

    private fun startLoop() {
        stopWorkerOnly()
        if (currentType == AmbientSoundType.OFF) return
        running.set(true)
        workerThread = Thread {
            val sampleRate = 22050
            val bufSamples = 2048
            val minBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(bufSamples * 2)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBytes * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull()

            if (track == null) {
                running.set(false)
                return@Thread
            }

            audioTrack = track
            runCatching {
                track.setVolume((baseVolume * fadeMultiplier).coerceIn(0f, 1f))
                track.play()
            }

            val pcm = ShortArray(bufSamples)
            val rnd = Random(42L)
            var brown = 0.0
            var lowPass = 0.0
            var lfoPhase = 0.0
            var dropEnv = 0.0
            var crackleEnv = 0.0

            while (running.get() && currentType != AmbientSoundType.OFF) {
                val activeType = currentType
                for (i in pcm.indices) {
                    val white = rnd.nextDouble() * 2.0 - 1.0
                    brown = (brown + 0.03 * white) / 1.03
                    lfoPhase += 0.00018
                    if (lfoPhase > Math.PI * 2.0) lfoPhase -= Math.PI * 2.0
                    val breeze = 0.72 + 0.28 * sin(lfoPhase)

                    val sample = when (activeType) {
                        AmbientSoundType.RAIN -> {
                            lowPass = lowPass * 0.84 + white * 0.16
                            if (rnd.nextDouble() < 0.0014) dropEnv = 0.55
                            dropEnv *= 0.992
                            (lowPass * 1.45 + brown * 0.9 + dropEnv * white * 0.35) * breeze
                        }
                        AmbientSoundType.FIREPLACE -> {
                            lowPass = lowPass * 0.94 + brown * 0.06
                            if (rnd.nextDouble() < 0.0007) crackleEnv = 0.85
                            crackleEnv *= 0.96
                            lowPass * 1.9 + crackleEnv * white * 0.45
                        }
                        AmbientSoundType.FOREST -> {
                            lowPass = lowPass * 0.91 + white * 0.09
                            (lowPass * 0.95 + brown * 0.65) * (0.55 + 0.45 * sin(lfoPhase * 0.7))
                        }
                        AmbientSoundType.VINYL -> {
                            lowPass = lowPass * 0.80 + white * 0.20
                            val pop = if (rnd.nextDouble() < 0.00035) (rnd.nextDouble() - 0.5) * 0.7 else 0.0
                            brown * 0.65 + lowPass * 0.22 + pop
                        }
                        AmbientSoundType.WHITE_NOISE -> {
                            brown * 1.45 + white * 0.12
                        }
                        AmbientSoundType.OFF -> 0.0
                    }

                    val scaled = (sample.coerceIn(-1.0, 1.0) * 18000.0).toInt()
                    pcm[i] = scaled.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                val written = runCatching { track.write(pcm, 0, pcm.size) }.getOrDefault(-1)
                if (written < 0) break
            }

            runCatching {
                track.pause()
                track.flush()
                track.release()
            }
            if (audioTrack === track) audioTrack = null
        }.apply {
            name = "PresyAmbientThread"
            isDaemon = true
            start()
        }
    }

    private fun stopWorkerOnly() {
        running.set(false)
        workerThread?.let { t ->
            runCatching { t.join(250L) }
        }
        workerThread = null
    }

    fun stop() {
        currentType = AmbientSoundType.OFF
        stopWorkerOnly()
        runCatching {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        }
        audioTrack = null
        _state.value = AmbientUiState(type = AmbientSoundType.OFF, volume = baseVolume, isPlaying = false)
    }
}
