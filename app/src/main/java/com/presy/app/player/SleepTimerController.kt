package com.presy.app.player

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class SleepTimerState(
    val isActive: Boolean = false,
    val remainingMs: Long = 0L,
    val endOfTrackMode: Boolean = false,
    val label: String = "",
    val fadeOutEnabled: Boolean = true
)

@Singleton
class SleepTimerController @Inject constructor() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var timerJob: Job? = null
    private var onFadeVolume: (Float) -> Unit = {}
    private var onExpired: () -> Unit = {}
    private var fadeOutEnabled: Boolean = true

    private val _state = MutableStateFlow(SleepTimerState())
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    fun bindCallbacks(
        onFadeVolume: (Float) -> Unit,
        onExpired: () -> Unit
    ) {
        this.onFadeVolume = onFadeVolume
        this.onExpired = onExpired
    }

    fun setFadeOutEnabled(enabled: Boolean) {
        fadeOutEnabled = enabled
        _state.value = _state.value.copy(fadeOutEnabled = enabled)
        if (!enabled) {
            onFadeVolume(1f)
        }
    }

    fun startMinutes(minutes: Int) {
        if (minutes <= 0) {
            cancel()
            return
        }
        timerJob?.cancel()
        val totalMs = minutes * 60_000L
        val endAtMs = System.currentTimeMillis() + totalMs
        _state.value = SleepTimerState(
            isActive = true,
            remainingMs = totalMs,
            endOfTrackMode = false,
            label = "${minutes}m",
            fadeOutEnabled = fadeOutEnabled
        )
        onFadeVolume(1f)

        val fadeWindowMs = 10_000L
        timerJob = scope.launch {
            while (true) {
                val left = (endAtMs - System.currentTimeMillis()).coerceAtLeast(0L)
                _state.value = _state.value.copy(remainingMs = left, fadeOutEnabled = fadeOutEnabled)
                if (fadeOutEnabled && left in 1L..fadeWindowMs) {
                    val linear = (left.toFloat() / fadeWindowMs.toFloat()).coerceIn(0f, 1f)
                    // Smooth ease-out curve for gentle volume fade
                    val curved = (linear * linear).coerceIn(0.04f, 1f)
                    onFadeVolume(curved)
                } else if (!fadeOutEnabled) {
                    onFadeVolume(1f)
                }
                if (left <= 0L) {
                    _state.value = SleepTimerState(fadeOutEnabled = fadeOutEnabled)
                    onExpired()
                    onFadeVolume(1f)
                    break
                }
                delay(250L)
            }
        }
    }

    fun startEndOfTrack() {
        timerJob?.cancel()
        onFadeVolume(1f)
        _state.value = SleepTimerState(
            isActive = true,
            remainingMs = 0L,
            endOfTrackMode = true,
            label = "End of Track",
            fadeOutEnabled = fadeOutEnabled
        )
    }

    fun notifyTrackEnded(): Boolean {
        if (_state.value.isActive && _state.value.endOfTrackMode) {
            _state.value = SleepTimerState(fadeOutEnabled = fadeOutEnabled)
            onExpired()
            onFadeVolume(1f)
            return true
        }
        return false
    }

    fun cancel() {
        timerJob?.cancel()
        timerJob = null
        _state.value = SleepTimerState(fadeOutEnabled = fadeOutEnabled)
        onFadeVolume(1f)
    }
}
