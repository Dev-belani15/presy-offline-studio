package com.presy.app.player

import android.content.ComponentName
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.presy.app.data.LibraryDao
import com.presy.app.data.ListeningSessionEntity
import com.presy.app.data.SettingsStore
import com.presy.app.data.SongEntity
import com.presy.app.data.UserPreferences
import com.presy.app.data.resolveRestoredQueue
import com.presy.app.utils.TimeFormatters
import com.presy.app.widget.PresyWidgetStateUpdater
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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

internal fun SongEntity.toMediaItem(): MediaItem {
    val art = effectiveArtUri.ifBlank { contentUri }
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

@Singleton
class AudioPlayerController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val libraryDao: LibraryDao,
    private val settingsStore: SettingsStore,
    private val sleepTimerController: SleepTimerController,
    private val ambientSoundEngine: AmbientSoundEngine,
    private val ebookTtsPlayer: EbookTtsPlayer
) {
    companion object {
        @Volatile
        var isControllerAttached: Boolean = false
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaController: MediaController? = null
    private val controllerReady = CompletableDeferred<MediaController?>()
    private val pendingActions = mutableListOf<(MediaController) -> Unit>()
    private var modeOverriddenByUser = false
    private var pollJob: Job? = null
    private var queueSongs: MutableList<SongEntity> = mutableListOf()
    private var isSyncingFromLiveService = false
    private var consecutiveErrorCount = 0
    private var accumulatedListenMs: Long = 0L
    private var lastTickMs: Long = 0L
    private var lastPersistedAtMs: Long = 0L
    private var lastWidgetSongId: Long = -1L
    private var lastWidgetPlaying: Boolean? = null
    private var lastWidgetShuffle: Boolean? = null
    private var lastWidgetRepeat: Int? = null
    private var cachedOutputDeviceLabel: String = "Phone Speaker"

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val _playerMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val playerMessages: SharedFlow<String> = _playerMessages.asSharedFlow()

    private val connectStarted = java.util.concurrent.atomic.AtomicBoolean(false)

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
            refreshOutputDevice()
        }
        scope.launch {
            runCatching {
                val prefs = settingsStore.preferencesFlow.first()
                if (!modeOverriddenByUser) {
                    applyPersistedModes(prefs.shuffleEnabled, prefs.repeatMode, prefs.playbackSpeed)
                }
            }
        }
        // Let the first splash frame render before binding MediaSessionService on the main thread.
        scope.launch(Dispatchers.Main) {
            delay(120L)
            connectToService()
        }
    }

    private fun connectToService() {
        if (!connectStarted.compareAndSet(false, true)) return
        val token = SessionToken(context, ComponentName(context, PresyMediaService::class.java))
        val future = MediaController.Builder(context, token)
            .setListener(object : MediaController.Listener {
                override fun onDisconnected(controller: MediaController) {
                    isControllerAttached = false
                    stopPositionPolling()
                    if (mediaController === controller) {
                        mediaController = null
                    }
                }
            })
            .buildAsync()
        future.addListener(
            {
                val result = runCatching {
                    val controller = future.get()
                    mediaController = controller
                    isControllerAttached = true
                    controller.addListener(playerListener)
                    val queued = pendingActions.toList()
                    pendingActions.clear()
                    if (queued.isNotEmpty()) {
                        queued.forEach { action -> action(controller) }
                    } else if (queueSongs.isEmpty() && controller.mediaItemCount > 0) {
                        reconstructPlaceholdersFromController(controller)
                        syncQueueFromLiveController(controller)
                    }
                    syncFromController(controller)
                    if (controller.isPlaying) {
                        lastTickMs = System.currentTimeMillis()
                        startPositionPolling()
                    }
                    controller
                }.getOrNull()
                if (!controllerReady.isCompleted) {
                    controllerReady.complete(result)
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private fun reconstructPlaceholdersFromController(ctrl: MediaController) {
        val count = ctrl.mediaItemCount
        if (count <= 0) return
        val restored = ArrayList<SongEntity>(count)
        for (i in 0 until count) {
            val item = ctrl.getMediaItemAt(i)
            val id = item.mediaId.toLongOrNull() ?: -(i + 1L)
            val meta = item.mediaMetadata
            restored.add(
                SongEntity(
                    id = id,
                    title = meta.title?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown Track",
                    artist = meta.artist?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown Artist",
                    album = meta.albumTitle?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown Album",
                    albumId = 0L,
                    albumArtist = meta.artist?.toString().orEmpty(),
                    genre = "Offline Audio",
                    durationMs = 0L,
                    trackNumber = 0,
                    discNumber = 1,
                    year = 0,
                    contentUri = item.localConfiguration?.uri?.toString().orEmpty(),
                    albumArtUri = meta.artworkUri?.toString().orEmpty(),
                    folderPath = "",
                    filePath = "",
                    fileSize = 0L,
                    mimeType = "audio/mpeg",
                    bitrate = 0,
                    dateAddedSec = 0L,
                    dateModifiedSec = 0L
                )
            )
        }
        queueSongs = restored
    }

    private fun syncQueueFromLiveController(ctrl: MediaController) {
        if (isSyncingFromLiveService) return
        isSyncingFromLiveService = true
        scope.launch {
            try {
                val count = ctrl.mediaItemCount
                if (count <= 0) return@launch
                val ids = (0 until count).mapNotNull { ctrl.getMediaItemAt(it).mediaId.toLongOrNull() }
                val dbSongs = withContext(Dispatchers.IO) {
                    ids.chunked(500).flatMap { chunk -> libraryDao.getSongsByIds(chunk) }
                }.associateBy { it.id }

                val currentCtrl = mediaController ?: return@launch
                if (currentCtrl.mediaItemCount != count) return@launch
                val matched = (0 until count).mapIndexed { idx, itemIdx ->
                    val item = currentCtrl.getMediaItemAt(itemIdx)
                    val id = item.mediaId.toLongOrNull()
                    val existing = if (id != null) dbSongs[id] else null
                    existing ?: queueSongs.getOrNull(idx) ?: SongEntity(
                        id = id ?: -(idx + 1L),
                        title = item.mediaMetadata.title?.toString() ?: "Unknown Track",
                        artist = item.mediaMetadata.artist?.toString() ?: "Unknown Artist",
                        album = item.mediaMetadata.albumTitle?.toString() ?: "Unknown Album",
                        albumId = 0L,
                        albumArtist = "",
                        genre = "Offline Audio",
                        durationMs = 0L,
                        trackNumber = 0,
                        discNumber = 1,
                        year = 0,
                        contentUri = item.localConfiguration?.uri?.toString().orEmpty(),
                        albumArtUri = item.mediaMetadata.artworkUri?.toString().orEmpty(),
                        folderPath = "",
                        filePath = "",
                        fileSize = 0L,
                        mimeType = "audio/mpeg",
                        bitrate = 0,
                        dateAddedSec = 0L,
                        dateModifiedSec = 0L
                    )
                }
                queueSongs = matched.toMutableList()
                syncFromController(currentCtrl)
            } finally {
                isSyncingFromLiveService = false
            }
        }
    }

    suspend fun awaitConnected(timeoutMs: Long = 2_500L): MediaController? {
        mediaController?.let { return it }
        connectToService()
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
                consecutiveErrorCount = 0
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
            if (queueSongs.isEmpty() && ctrl.mediaItemCount > 0) {
                reconstructPlaceholdersFromController(ctrl)
                syncQueueFromLiveController(ctrl)
            }
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                if (sleepTimerController.notifyTrackEnded()) {
                    ctrl.pause()
                }
            }
            flushAccumulatedListening()
            syncFromController(ctrl)
            val current = _state.value.currentSong
            if (current != null) {
                val isActualPlayTransition = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK ||
                    ctrl.playWhenReady
                if (isActualPlayTransition) {
                    scope.launch(Dispatchers.IO) {
                        libraryDao.incrementPlayCount(current.id, System.currentTimeMillis())
                    }
                }
                persistCurrentPosition()
                persistQueueSnapshot(ctrl)
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            mediaController?.let { syncFromController(it) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            mediaController?.let { syncFromController(it) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val ctrl = mediaController ?: return
            if (playbackState == Player.STATE_READY) {
                consecutiveErrorCount = 0
            }
            syncFromController(ctrl)
        }

        override fun onPlayerError(error: PlaybackException) {
            val ctrl = mediaController ?: return
            handlePlaybackError(ctrl)
        }
    }

    private fun handlePlaybackError(ctrl: MediaController) {
        if (queueSongs.isEmpty()) {
            _playerMessages.tryEmit("Unable to play audio file")
            syncFromController(ctrl)
            return
        }
        val badIdx = ctrl.currentMediaItemIndex
        val wasPlaying = ctrl.playWhenReady
        val badSong = queueSongs.getOrNull(badIdx)
        consecutiveErrorCount++

        _playerMessages.tryEmit(
            if (badSong != null) "Skipped unavailable track: ${badSong.title}"
            else "Skipped unavailable audio track"
        )

        if (queueSongs.size <= 1 || consecutiveErrorCount >= queueSongs.size) {
            if (badIdx in queueSongs.indices) {
                queueSongs.removeAt(badIdx)
                runCatching { ctrl.removeMediaItem(badIdx) }
            }
            consecutiveErrorCount = 0
            ctrl.pause()
            syncFromController(ctrl)
            persistQueueSnapshot(ctrl)
            return
        }

        if (badIdx in queueSongs.indices) {
            val nextIdx = if (badIdx < queueSongs.lastIndex) badIdx else 0
            queueSongs.removeAt(badIdx)
            ctrl.removeMediaItem(badIdx)
            ctrl.seekTo(nextIdx, 0L)
            ctrl.prepare()
            if (wasPlaying) {
                ctrl.play()
            }
        } else {
            ctrl.prepare()
        }
        syncFromController(ctrl)
        persistQueueSnapshot(ctrl)
    }

    private fun withController(block: (MediaController) -> Unit) {
        val ctrl = mediaController
        if (ctrl != null) {
            block(ctrl)
        } else {
            pendingActions.add(block)
            connectToService()
        }
    }

    fun playSongs(
        songs: List<SongEntity>,
        startIndex: Int = 0,
        startPositionMs: Long = 0L,
        autoPlay: Boolean = true
    ) {
        if (songs.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, songs.lastIndex)
        val safePos = startPositionMs.coerceAtLeast(0L)
        consecutiveErrorCount = 0
        queueSongs = songs.toMutableList()
        val chosen = queueSongs[safeIndex]

        _state.value = _state.value.copy(
            currentSong = chosen,
            queue = queueSongs.toList(),
            currentIndex = safeIndex,
            isPlaying = autoPlay,
            positionMs = safePos,
            durationMs = chosen.durationMs
        )

        val allIds = queueSongs.map { it.id }
        scope.launch {
            settingsStore.savePlaybackQueue(allIds, safeIndex, chosen.id, safePos)
        }

        val mediaItems = queueSongs.map { it.toMediaItem() }
        withController { ctrl ->
            setMediaItemsSafely(ctrl, mediaItems, safeIndex, safePos)
            ctrl.prepare()
            ctrl.volume = 1f
            if (autoPlay) {
                ctrl.play()
            } else {
                ctrl.pause()
            }
            syncFromController(ctrl)
            if (autoPlay) {
                scope.launch(Dispatchers.IO) {
                    libraryDao.incrementPlayCount(chosen.id, System.currentTimeMillis())
                }
            }
        }
    }

    private fun setMediaItemsSafely(
        ctrl: MediaController,
        mediaItems: List<MediaItem>,
        startIndex: Int,
        startPosMs: Long
    ) {
        val total = mediaItems.size
        if (total <= 150) {
            ctrl.setMediaItems(mediaItems, startIndex, startPosMs)
            return
        }
        val windowSize = 100
        val initStart = (startIndex - windowSize / 2).coerceIn(0, total - windowSize)
        val initEnd = (initStart + windowSize).coerceAtMost(total)
        ctrl.setMediaItems(mediaItems.subList(initStart, initEnd), startIndex - initStart, startPosMs)

        if (initStart > 0) {
            var insertPos = 0
            mediaItems.subList(0, initStart).chunked(100).forEach { chunk ->
                ctrl.addMediaItems(insertPos, chunk)
                insertPos += chunk.size
            }
        }
        if (initEnd < total) {
            mediaItems.subList(initEnd, total).chunked(100).forEach { chunk ->
                ctrl.addMediaItems(chunk)
            }
        }
    }

    fun restoreLastSessionIfIdle(availableSongs: List<SongEntity>, prefs: UserPreferences) {
        if (queueSongs.isNotEmpty() || _state.value.currentSong != null) return
        if ((mediaController?.mediaItemCount ?: 0) > 0) return
        if (!prefs.resumeLastTrack || availableSongs.isEmpty()) return
        if (prefs.lastSongId == -1L && prefs.queueSongIds.isEmpty()) return

        val plan = resolveRestoredQueue(
            availableSongs = availableSongs,
            persistedQueueIds = prefs.queueSongIds,
            persistedQueueIndex = prefs.queueIndex,
            lastSongId = prefs.lastSongId,
            lastPositionMs = prefs.lastPositionMs,
            sortOrder = prefs.sortOrder
        ) ?: return

        val chosen = plan.queue[plan.startIndex]
        queueSongs = plan.queue.toMutableList()
        _state.value = _state.value.copy(
            currentSong = chosen,
            queue = queueSongs.toList(),
            currentIndex = plan.startIndex,
            isPlaying = false,
            positionMs = plan.startPositionMs,
            durationMs = chosen.durationMs
        )

        val mediaItems = queueSongs.map { it.toMediaItem() }
        withController { ctrl ->
            if (ctrl.mediaItemCount > 0) {
                reconstructPlaceholdersFromController(ctrl)
                syncQueueFromLiveController(ctrl)
                syncFromController(ctrl)
                return@withController
            }
            setMediaItemsSafely(ctrl, mediaItems, plan.startIndex, plan.startPositionMs)
            ctrl.prepare()
            ctrl.volume = 1f
            ctrl.pause()
            syncFromController(ctrl)
        }
    }

    suspend fun restorePersistedQueueIfIdle(): Boolean {
        awaitConnected()
        if (queueSongs.isNotEmpty() || _state.value.currentSong != null) return true
        val ctrl = mediaController
        if (ctrl != null && ctrl.mediaItemCount > 0) {
            reconstructPlaceholdersFromController(ctrl)
            syncQueueFromLiveController(ctrl)
            syncFromController(ctrl)
            return true
        }
        val prefs = settingsStore.preferencesFlow.first()
        val allSongs = withContext(Dispatchers.IO) { libraryDao.getAllSongsSync() }
        val excluded = withContext(Dispatchers.IO) {
            libraryDao.observeExcludedFolders().first().map { it.folderPath }.toSet()
        }
        val minDur = if (prefs.hideShortClips) 15_000L else 0L
        val filtered = allSongs.filter { it.folderPath !in excluded && it.durationMs >= minDur }
            .ifEmpty { allSongs }
        val plan = resolveRestoredQueue(
            availableSongs = filtered,
            persistedQueueIds = prefs.queueSongIds,
            persistedQueueIndex = prefs.queueIndex,
            lastSongId = prefs.lastSongId,
            lastPositionMs = prefs.lastPositionMs,
            sortOrder = prefs.sortOrder
        ) ?: return false

        withContext(Dispatchers.Main.immediate) {
            playSongs(
                songs = plan.queue,
                startIndex = plan.startIndex,
                startPositionMs = plan.startPositionMs,
                autoPlay = false
            )
        }
        return true
    }

    fun togglePlayPause() {
        withController { ctrl ->
            if (ctrl.isPlaying) {
                ctrl.pause()
            } else {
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
                val firstIdx = ctrl.currentTimeline
                    .takeIf { !it.isEmpty }
                    ?.getFirstWindowIndex(ctrl.shuffleModeEnabled)
                    ?: 0
                ctrl.seekTo(firstIdx, 0L)
            }
            syncFromController(ctrl)
            persistCurrentPosition()
            persistQueueSnapshot(ctrl)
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
                PreviousTrackAction.WRAP_TO_LAST -> {
                    val lastIdx = ctrl.currentTimeline
                        .takeIf { !it.isEmpty }
                        ?.getLastWindowIndex(ctrl.shuffleModeEnabled)
                        ?: queueSongs.lastIndex
                    ctrl.seekTo(lastIdx, 0L)
                }
            }
            syncFromController(ctrl)
            persistCurrentPosition()
            persistQueueSnapshot(ctrl)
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
            persistQueueSnapshot(ctrl)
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
            songs.chunked(100).forEach { chunk ->
                ctrl.addMediaItems(chunk.map { it.toMediaItem() })
            }
            syncFromController(ctrl)
            persistQueueSnapshot(ctrl)
        }
    }

    fun jumpToQueueIndex(index: Int) {
        if (index !in queueSongs.indices) return
        withController { ctrl ->
            ctrl.seekTo(index, 0L)
            if (ctrl.playbackState == Player.STATE_IDLE) {
                ctrl.prepare()
            }
            if (!ctrl.isPlaying) ctrl.play()
            syncFromController(ctrl)
            persistQueueSnapshot(ctrl)
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        if (fromIndex !in queueSongs.indices || toIndex !in queueSongs.indices || fromIndex == toIndex) return
        withController { ctrl ->
            val item = queueSongs.removeAt(fromIndex)
            queueSongs.add(toIndex, item)
            ctrl.moveMediaItem(fromIndex, toIndex)
            syncFromController(ctrl)
            persistQueueSnapshot(ctrl)
        }
    }

    fun removeQueueItem(index: Int) {
        if (index !in queueSongs.indices) return
        withController { ctrl ->
            queueSongs.removeAt(index)
            ctrl.removeMediaItem(index)
            syncFromController(ctrl)
            persistQueueSnapshot(ctrl)
        }
    }

    fun updateSongInQueue(updated: SongEntity) {
        var changed = false
        for (i in queueSongs.indices) {
            if (queueSongs[i].id == updated.id) {
                queueSongs[i] = updated
                changed = true
            }
        }
        if (changed) {
            _state.value = _state.value.copy(
                queue = queueSongs.toList(),
                currentSong = if (_state.value.currentSong?.id == updated.id) updated else _state.value.currentSong
            )
        }
    }

    fun refreshOutputDevice() {
        scope.launch {
            val label = withContext(Dispatchers.IO) { detectOutputDeviceLabel() }
            cachedOutputDeviceLabel = label
            _state.value = _state.value.copy(outputDeviceLabel = label)
        }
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
        val idx = ctrl.currentMediaItemIndex.takeIf { it in queueSongs.indices } ?: _state.value.currentIndex
        scope.launch {
            settingsStore.saveLastPlayback(current.id, pos, idx.coerceAtLeast(0))
            withContext(Dispatchers.IO) {
                libraryDao.updateResumePosition(current.id, pos, System.currentTimeMillis())
            }
        }
    }

    private fun persistQueueSnapshot(ctrl: MediaController? = mediaController) {
        val ids = queueSongs.map { it.id }
        val idx = (ctrl?.currentMediaItemIndex ?: _state.value.currentIndex)
            .coerceIn(0, (ids.size - 1).coerceAtLeast(0))
        val curSong = queueSongs.getOrNull(idx)
        val pos = (ctrl?.currentPosition ?: _state.value.positionMs).coerceAtLeast(0L)
        scope.launch {
            settingsStore.savePlaybackQueue(ids, idx, curSong?.id ?: -1L, pos)
        }
    }

    private fun syncFromController(ctrl: MediaController) {
        val idx = ctrl.currentMediaItemIndex
        val current = queueSongs.getOrNull(idx)
        val safeIndex = if (current != null) idx else -1
        val rawDuration = ctrl.duration
        val duration = if (rawDuration > 0L) rawDuration else current?.durationMs ?: 0L
        _state.value = PlaybackUiState(
            currentSong = current,
            queue = queueSongs.toList(),
            currentIndex = safeIndex,
            isPlaying = ctrl.isPlaying,
            positionMs = ctrl.currentPosition.coerceAtLeast(0L),
            durationMs = duration,
            shuffleEnabled = ctrl.shuffleModeEnabled,
            repeatMode = ctrl.repeatMode,
            playbackSpeed = ctrl.playbackParameters.speed,
            outputDeviceLabel = cachedOutputDeviceLabel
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
}
