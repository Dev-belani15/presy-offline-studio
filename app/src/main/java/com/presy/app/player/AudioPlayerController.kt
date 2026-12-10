package com.presy.app.player

import android.content.ComponentName
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.presy.app.data.LibraryDao
import com.presy.app.data.ListeningSessionEntity
import com.presy.app.data.SettingsStore
import com.presy.app.data.SongEntity
import com.presy.app.utils.TimeFormatters
import com.presy.app.widget.PresyWidgetStateUpdater
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

data class PlaybackUiState(
    val currentSong: SongEntity? = null,
    val queue: List<SongEntity> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val playbackSpeed: Float = 1.0f,
    val outputDeviceLabel: String = "Phone Speaker"
)

enum class PreviousTrackAction {
    RESTART_TRACK,
    GO_TO_PREVIOUS,
    WRAP_TO_LAST
}

internal fun resolvePreviousTrackAction(
    positionMs: Long,
    hasPreviousMediaItem: Boolean,
    queueSize: Int,
    restartThresholdMs: Long = 3_500L
): PreviousTrackAction {
    return when {
        positionMs > restartThresholdMs -> PreviousTrackAction.RESTART_TRACK
        hasPreviousMediaItem -> PreviousTrackAction.GO_TO_PREVIOUS
        queueSize > 1 -> PreviousTrackAction.WRAP_TO_LAST
        else -> PreviousTrackAction.RESTART_TRACK
    }
}

@Singleton
class AudioPlayerController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val libraryDao: LibraryDao,
    private val settingsStore: SettingsStore,
    private val sleepTimerController: SleepTimerController,
    private val ambientSoundEngine: AmbientSoundEngine,
    private val ebookTtsPlayer: EbookTtsPlayer
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaController: MediaController? = null
    private val controllerReady = CompletableDeferred<MediaController?>()
    private val pendingActions = mutableListOf<(MediaController) -> Unit>()
    private var modeOverriddenByUser = false
    private var pollJob: Job? = null
    private var queueSongs: MutableList<SongEntity> = mutableListOf()
    private var accumulatedListenMs: Long = 0L
    private var lastTickMs: Long = 0L
    private var lastPersistedAtMs: Long = 0L
    private var lastWidgetSongId: Long = -1L
    private var lastWidgetPlaying: Boolean? = null
    private var lastWidgetShuffle: Boolean? = null
    private var lastWidgetRepeat: Int? = null

    private val _state = MutableStateFlow(
        PlaybackUiState(outputDeviceLabel = detectOutputDeviceLabel())
    )
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    init {
        sleepTimerController.bindCallbacks(
            onFadeVolume = { vol ->
                mediaController?.volume = vol
                ambientSoundEngine.setFadeMultiplier(vol)
            },
            onExpired = {
                mediaController?.pause()
                ebookTtsPlayer.pause()
                ambientSoundEngine.stop()
            }
        )
        scope.launch {
            runCatching {
                val prefs = settingsStore.preferencesFlow.first()
                if (!modeOverriddenByUser) {
                    applyPersistedModes(prefs.shuffleEnabled, prefs.repeatMode, prefs.playbackSpeed)
                }
            }
        }
        scope.launch {
            connectToService()
        }
    }

    private fun connectToService() {
        val token = SessionToken(context, ComponentName(context, PresyMediaService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {
                val result = runCatching {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(playerListener)
                    val queued = pendingActions.toList()
                    pendingActions.clear()
                    queued.forEach { action -> action(controller) }
                    syncFromController(controller)
                    controller
                }.getOrNull()
                if (!controllerReady.isCompleted) {
                    controllerReady.complete(result)
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    suspend fun awaitConnected(timeoutMs: Long = 2_500L): MediaController? {
        mediaController?.let { return it }
        return withTimeoutOrNull(timeoutMs) {
            controllerReady.await()
        }
    }

    suspend fun awaitPlaybackActive(timeoutMs: Long = 700L): Boolean {
        if (_state.value.isPlaying) return true
        return withTimeoutOrNull(timeoutMs) {
            state.first { it.isPlaying }
            true
        } ?: _state.value.isPlaying
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val ctrl = mediaController ?: return
            if (isPlaying) {
                lastTickMs = System.currentTimeMillis()
                startPositionPolling()
            } else {
                flushAccumulatedListening()
                stopPositionPolling()
                persistCurrentPosition()
            }
            syncFromController(ctrl)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val ctrl = mediaController ?: return
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                if (sleepTimerController.notifyTrackEnded()) {
                    ctrl.pause()
                }
            }
            flushAccumulatedListening()
            syncFromController(ctrl)
            val current = _state.value.currentSong
            if (current != null) {
                scope.launch(Dispatchers.IO) {
                    libraryDao.incrementPlayCount(current.id, System.currentTimeMillis())
                }
                persistCurrentPosition()
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            mediaController?.let { syncFromController(it) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            mediaController?.let { syncFromController(it) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            mediaController?.let { syncFromController(it) }
        }
    }

    private fun withController(block: (MediaController) -> Unit) {
        val ctrl = mediaController
        if (ctrl != null) {
            block(ctrl)
        } else {
            pendingActions.add(block)
        }
    }

    fun playSongs(songs: List<SongEntity>, startIndex: Int = 0, startPositionMs: Long = 0L, autoPlay: Boolean = true) {
        if (songs.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, songs.lastIndex)
        val maxBinderItems = 250
        val windowedSongs: List<SongEntity>
        val adjustedIndex: Int
        if (songs.size > maxBinderItems) {
            val start = (safeIndex - maxBinderItems / 2).coerceIn(0, songs.size - maxBinderItems)
            windowedSongs = songs.subList(start, start + maxBinderItems)
            adjustedIndex = safeIndex - start
        } else {
            windowedSongs = songs
            adjustedIndex = safeIndex
        }
        queueSongs = windowedSongs.toMutableList()
        val mediaItems = windowedSongs.map { it.toMediaItem() }

        withController { ctrl ->
            ctrl.setMediaItems(mediaItems, adjustedIndex, startPositionMs.coerceAtLeast(0L))
            ctrl.prepare()
            ctrl.volume = 1f
            if (autoPlay) {
                ctrl.play()
            }
            syncFromController(ctrl)
            val chosen = windowedSongs[adjustedIndex]
            if (autoPlay) {
                scope.launch(Dispatchers.IO) {
                    libraryDao.incrementPlayCount(chosen.id, System.currentTimeMillis())
                }
            }
        }
    }

    fun restoreLastSessionIfIdle(allSongs: List<SongEntity>, lastSongId: Long, lastPosMs: Long) {
        if (_state.value.currentSong != null || lastSongId == -1L || allSongs.isEmpty()) return
        val idx = allSongs.indexOfFirst { it.id == lastSongId }
        if (idx >= 0) {
            playSongs(allSongs, startIndex = idx, startPositionMs = lastPosMs, autoPlay = false)
        }
    }

    fun togglePlayPause() {
        withController { ctrl ->
            if (ctrl.isPlaying) ctrl.pause() else {
                if (ctrl.playbackState == Player.STATE_IDLE && queueSongs.isNotEmpty()) {
                    ctrl.prepare()
                }
                ctrl.play()
            }
            syncFromController(ctrl)
        }
    }

    fun pause() {
        withController { ctrl ->
            if (ctrl.isPlaying) {
                ctrl.pause()
                syncFromController(ctrl)
            }
        }
    }

    fun next() {
        withController { ctrl ->
            if (ctrl.playbackState == Player.STATE_IDLE && queueSongs.isNotEmpty()) {
                ctrl.prepare()
            }
            if (ctrl.hasNextMediaItem()) {
                ctrl.seekToNextMediaItem()
            } else if (queueSongs.isNotEmpty()) {
                ctrl.seekTo(0, 0L)
            }
            syncFromController(ctrl)
            persistCurrentPosition()
        }
    }

    fun previous() {
        withController { ctrl ->
            if (ctrl.playbackState == Player.STATE_IDLE && queueSongs.isNotEmpty()) {
                ctrl.prepare()
            }
            when (
                resolvePreviousTrackAction(
                    positionMs = ctrl.currentPosition,
                    hasPreviousMediaItem = ctrl.hasPreviousMediaItem(),
                    queueSize = queueSongs.size
                )
            ) {
                PreviousTrackAction.RESTART_TRACK -> ctrl.seekTo(0L)
                PreviousTrackAction.GO_TO_PREVIOUS -> ctrl.seekToPreviousMediaItem()
                PreviousTrackAction.WRAP_TO_LAST -> ctrl.seekTo(queueSongs.lastIndex, 0L)
            }
            syncFromController(ctrl)
            persistCurrentPosition()
        }
    }

    fun seekTo(positionMs: Long) {
        withController { ctrl ->
            val max = ctrl.duration.takeIf { it > 0L } ?: _state.value.currentSong?.durationMs ?: Long.MAX_VALUE
            val target = positionMs.coerceIn(0L, max)
            ctrl.seekTo(target)
            _state.value = _state.value.copy(positionMs = target)
        }
    }

    fun seekByDeltaMs(deltaMs: Long) {
        withController { ctrl ->
            val max = ctrl.duration.takeIf { it > 0L } ?: _state.value.currentSong?.durationMs ?: Long.MAX_VALUE
            val target = (ctrl.currentPosition + deltaMs).coerceIn(0L, max)
            ctrl.seekTo(target)
            _state.value = _state.value.copy(positionMs = target)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        modeOverriddenByUser = true
        val clean = speed.coerceIn(0.5f, 2.5f)
        withController { ctrl ->
            ctrl.setPlaybackSpeed(clean)
            syncFromController(ctrl)
        }
        scope.launch { settingsStore.setPlaybackSpeed(clean) }
    }

    fun toggleShuffle() {
        modeOverriddenByUser = true
        withController { ctrl ->
            val next = !ctrl.shuffleModeEnabled
            ctrl.shuffleModeEnabled = next
            scope.launch { settingsStore.setShuffleEnabled(next) }
            syncFromController(ctrl)
        }
    }

    fun cycleRepeatMode() {
        modeOverriddenByUser = true
        withController { ctrl ->
            val next = when (ctrl.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
            ctrl.repeatMode = next
            scope.launch { settingsStore.setRepeatMode(next) }
            syncFromController(ctrl)
        }
    }

    fun applyPersistedModes(shuffle: Boolean, repeatMode: Int, speed: Float = 1.0f) {
        withController { ctrl ->
            ctrl.shuffleModeEnabled = shuffle
            ctrl.repeatMode = repeatMode.coerceIn(Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ONE)
            ctrl.setPlaybackSpeed(speed.coerceIn(0.5f, 2.5f))
            syncFromController(ctrl)
        }
    }

    fun playNext(song: SongEntity) {
        withController { ctrl ->
            if (queueSongs.isEmpty()) {
                playSongs(listOf(song), 0)
                return@withController
            }
            val insertIdx = (ctrl.currentMediaItemIndex + 1).coerceIn(0, queueSongs.size)
            queueSongs.add(insertIdx, song)
            ctrl.addMediaItem(insertIdx, song.toMediaItem())
            syncFromController(ctrl)
        }
    }

    fun addToQueue(songs: List<SongEntity>) {
        if (songs.isEmpty()) return
        withController { ctrl ->
            if (queueSongs.isEmpty()) {
                playSongs(songs, 0)
                return@withController
            }
            queueSongs.addAll(songs)
            ctrl.addMediaItems(songs.map { it.toMediaItem() })
            syncFromController(ctrl)
        }
    }

    fun jumpToQueueIndex(index: Int) {
        if (index !in queueSongs.indices) return
        withController { ctrl ->
            ctrl.seekTo(index, 0L)
            if (!ctrl.isPlaying) ctrl.play()
            syncFromController(ctrl)
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        if (fromIndex !in queueSongs.indices || toIndex !in queueSongs.indices || fromIndex == toIndex) return
        withController { ctrl ->
            val item = queueSongs.removeAt(fromIndex)
            queueSongs.add(toIndex, item)
            ctrl.moveMediaItem(fromIndex, toIndex)
            syncFromController(ctrl)
        }
    }

    fun removeQueueItem(index: Int) {
        if (index !in queueSongs.indices) return
        withController { ctrl ->
            queueSongs.removeAt(index)
            ctrl.removeMediaItem(index)
            syncFromController(ctrl)
        }
    }

    fun updateSongInQueue(updated: SongEntity) {
        val idx = queueSongs.indexOfFirst { it.id == updated.id }
        if (idx >= 0) {
            queueSongs[idx] = updated
            _state.value = _state.value.copy(
                queue = queueSongs.toList(),
                currentSong = if (_state.value.currentSong?.id == updated.id) updated else _state.value.currentSong
            )
        }
    }

    fun refreshOutputDevice() {
        _state.value = _state.value.copy(outputDeviceLabel = detectOutputDeviceLabel())
    }

    private fun startPositionPolling() {
        if (pollJob?.isActive == true) return
        pollJob = scope.launch {
            while (true) {
                val ctrl = mediaController ?: break
                val now = System.currentTimeMillis()
                if (ctrl.isPlaying && lastTickMs > 0L) {
                    val delta = (now - lastTickMs).coerceIn(0L, 2_000L)
                    accumulatedListenMs += delta
                }
                lastTickMs = now
                if (accumulatedListenMs >= 10_000L) {
                    flushAccumulatedListening()
                }
                if (now - lastPersistedAtMs >= 5_000L) {
                    lastPersistedAtMs = now
                    persistCurrentPosition()
                }
                syncFromController(ctrl)
                delay(250L)
            }
        }
    }

    private fun stopPositionPolling() {
        pollJob?.cancel()
        pollJob = null
    }

    private fun flushAccumulatedListening() {
        val ms = accumulatedListenMs
        accumulatedListenMs = 0L
        val current = _state.value.currentSong ?: return
        if (ms < 1_000L) return
        scope.launch(Dispatchers.IO) {
            libraryDao.insertListeningSession(
                ListeningSessionEntity(
                    songId = current.id,
                    artist = current.artist,
                    genre = current.genre,
                    dayKey = TimeFormatters.todayDayKey(),
                    listenedMs = ms,
                    mediaType = if (current.isAudiobook) "AUDIOBOOK" else "MUSIC"
                )
            )
        }
    }

    private fun persistCurrentPosition() {
        val ctrl = mediaController ?: return
        val current = _state.value.currentSong ?: return
        val pos = ctrl.currentPosition.coerceAtLeast(0L)
        scope.launch {
            settingsStore.saveLastPlayback(current.id, pos)
            libraryDao.updateResumePosition(current.id, pos, System.currentTimeMillis())
        }
    }

    private fun syncFromController(ctrl: MediaController) {
        val idx = ctrl.currentMediaItemIndex
        val current = queueSongs.getOrNull(idx)
        val rawDuration = ctrl.duration
        val duration = if (rawDuration > 0L) rawDuration else current?.durationMs ?: 0L
        _state.value = PlaybackUiState(
            currentSong = current,
            queue = queueSongs.toList(),
            currentIndex = idx,
            isPlaying = ctrl.isPlaying,
            positionMs = ctrl.currentPosition.coerceAtLeast(0L),
            durationMs = duration,
            shuffleEnabled = ctrl.shuffleModeEnabled,
            repeatMode = ctrl.repeatMode,
            playbackSpeed = ctrl.playbackParameters.speed,
            outputDeviceLabel = detectOutputDeviceLabel()
        )
        val songId = current?.id ?: -1L
        if (
            songId != lastWidgetSongId ||
            ctrl.isPlaying != lastWidgetPlaying ||
            ctrl.shuffleModeEnabled != lastWidgetShuffle ||
            ctrl.repeatMode != lastWidgetRepeat
        ) {
            lastWidgetSongId = songId
            lastWidgetPlaying = ctrl.isPlaying
            lastWidgetShuffle = ctrl.shuffleModeEnabled
            lastWidgetRepeat = ctrl.repeatMode
            PresyWidgetStateUpdater.scheduleMusicSync(context)
        }
    }

    private fun detectOutputDeviceLabel(): String {
        return runCatching {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val devices = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()
            val bt = devices.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S &&
                        it.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
            }
            if (bt != null) {
                val name = bt.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetooth Audio"
                return name
            }
            val wired = devices.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    it.type == AudioDeviceInfo.TYPE_USB_HEADSET
            }
            if (wired != null) "Wired Headphones" else "Phone Speaker"
        }.getOrDefault("Phone Speaker")
    }

    private fun SongEntity.toMediaItem(): MediaItem {
        val art = effectiveArtUri
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(art.takeIf { it.isNotBlank() }?.let { Uri.parse(it) })
            .build()
        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(Uri.parse(contentUri))
            .setMediaMetadata(metadata)
            .build()
    }
}
