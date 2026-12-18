package com.presy.app.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.presy.app.data.LibraryDao
import com.presy.app.data.SettingsStore
import com.presy.app.data.resolveRestoredQueue
import com.presy.app.ui.PresyActivity
import com.presy.app.widget.PresyWidgetStateUpdater
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors
import javax.inject.Inject

@UnstableApi
private class PresyMediaBitmapLoader(
    private val context: Context
) : BitmapLoader {
    private val executor = Executors.newFixedThreadPool(2)
    private val cache = LruCache<String, Bitmap>(16)

    override fun supportsMimeType(mimeType: String): Boolean = mimeType.startsWith("image/")

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
        val future = SettableFuture.create<Bitmap>()
        executor.execute {
            val bmp = runCatching {
                decodeSampledBytes(data, 512)
            }.getOrNull()
            if (bmp != null) future.set(bmp)
            else future.setException(IllegalArgumentException("Unable to decode artwork bytes"))
        }
        return future
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        val future = SettableFuture.create<Bitmap>()
        val key = uri.toString()
        cache.get(key)?.let { cached ->
            if (!cached.isRecycled) {
                future.set(cached)
                return future
            }
        }
        executor.execute {
            val bmp = runCatching { loadBitmapInternal(uri) }.getOrNull()
            if (bmp != null) {
                cache.put(key, bmp)
                future.set(bmp)
            } else {
                future.setException(IllegalArgumentException("No artwork found for $uri"))
            }
        }
        return future
    }

    private fun loadBitmapInternal(uri: Uri): Bitmap? {
        if (uri.scheme == "file" || uri.scheme.isNullOrBlank()) {
            val path = uri.path ?: return null
            val f = File(path)
            if (f.exists() && f.isFile) {
                return decodeSampledFile(path, 512)
            }
            return null
        }
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
        if (mime.startsWith("image/") || uri.toString().contains("albumart")) {
            val streamBmp = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?.let { decodeSampledBytes(it, 512) }
            }.getOrNull()
            if (streamBmp != null) return streamBmp
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val thumb = runCatching {
                context.contentResolver.loadThumbnail(uri, Size(512, 512), null)
            }.getOrNull()
            if (thumb != null) return thumb
        }
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.embeddedPicture?.let { decodeSampledBytes(it, 512) }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun decodeSampledFile(path: String, reqSize: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqSize, reqSize)
        }
        return BitmapFactory.decodeFile(path, opts)
    }

    private fun decodeSampledBytes(bytes: ByteArray, reqSize: Int): Bitmap? {
        if (bytes.isEmpty()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqSize, reqSize)
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (height > reqH || width > reqW) {
            val halfH = height / 2
            val halfW = width / 2
            while (halfH / inSampleSize >= reqH && halfW / inSampleSize >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}

@AndroidEntryPoint
class PresyMediaService : MediaSessionService() {

    @Inject
    lateinit var eqEffectsController: EqEffectsController

    @Inject
    lateinit var settingsStore: SettingsStore

    @Inject
    lateinit var libraryDao: LibraryDao

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null
    private var appliedInitialPlaybackModes = false
    private var isSettingModesFromStore = false
    private var headlessErrorCount = 0

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        player.pauseAtEndOfMediaItems = false

        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                eqEffectsController.attachToAudioSession(audioSessionId)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    headlessErrorCount = 0
                }
                if (!AudioPlayerController.isControllerAttached && player.mediaItemCount > 0) {
                    if (!isPlaying) {
                        persistHeadlessPlayback(player)
                    }
                    PresyWidgetStateUpdater.scheduleMusicSync(this@PresyMediaService)
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (!AudioPlayerController.isControllerAttached && player.mediaItemCount > 0) {
                    persistHeadlessPlayback(player)
                    PresyWidgetStateUpdater.scheduleMusicSync(this@PresyMediaService)
                }
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                if (!AudioPlayerController.isControllerAttached && appliedInitialPlaybackModes && !isSettingModesFromStore) {
                    serviceScope.launch {
                        settingsStore.setShuffleEnabled(shuffleModeEnabled)
                    }
                    PresyWidgetStateUpdater.scheduleMusicSync(this@PresyMediaService)
                }
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                if (!AudioPlayerController.isControllerAttached && appliedInitialPlaybackModes && !isSettingModesFromStore) {
                    serviceScope.launch {
                        settingsStore.setRepeatMode(repeatMode)
                    }
                    PresyWidgetStateUpdater.scheduleMusicSync(this@PresyMediaService)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (AudioPlayerController.isControllerAttached) return
                val count = player.mediaItemCount
                if (count <= 1 || headlessErrorCount >= count) {
                    headlessErrorCount = 0
                    player.pause()
                    return
                }
                headlessErrorCount++
                val badIdx = player.currentMediaItemIndex
                val wasPlaying = player.playWhenReady
                if (badIdx in 0 until count) {
                    val nextIdx = if (badIdx < count - 1) badIdx else 0
                    player.removeMediaItem(badIdx)
                    player.seekTo(nextIdx, 0L)
                    player.prepare()
                    if (wasPlaying) player.play()
                    persistHeadlessPlayback(player)
                }
            }
        })
        if (player.audioSessionId != C.AUDIO_SESSION_ID_UNSET && player.audioSessionId > 0) {
            eqEffectsController.attachToAudioSession(player.audioSessionId)
        }

        val activityIntent = Intent(this, PresyActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            activityIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val sessionCallback = object : MediaSession.Callback {
            override fun onPlaybackResumption(
                mediaSession: MediaSession,
                controller: MediaSession.ControllerInfo,
                isForPlayback: Boolean
            ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
                val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
                serviceScope.launch(Dispatchers.IO) {
                    val result = runCatching {
                        val prefs = settingsStore.preferencesFlow.first()
                        val allSongs = libraryDao.getAllSongsSync()
                        val excluded = libraryDao.observeExcludedFolders().first().map { it.folderPath }.toSet()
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
                        )
                        if (plan == null) {
                            null
                        } else {
                            serviceScope.launch(Dispatchers.Main.immediate) {
                                isSettingModesFromStore = true
                                try {
                                    player.shuffleModeEnabled = prefs.shuffleEnabled
                                    player.repeatMode = prefs.repeatMode
                                    player.setPlaybackSpeed(prefs.playbackSpeed)
                                } finally {
                                    isSettingModesFromStore = false
                                }
                            }
                            if (!isForPlayback) {
                                val current = plan.queue[plan.startIndex]
                                MediaSession.MediaItemsWithStartPosition(
                                    listOf(current.toMediaItem()),
                                    0,
                                    plan.startPositionMs
                                )
                            } else {
                                MediaSession.MediaItemsWithStartPosition(
                                    plan.queue.map { it.toMediaItem() },
                                    plan.startIndex,
                                    plan.startPositionMs
                                )
                            }
                        }
                    }.getOrNull()
                    if (result != null) {
                        future.set(result)
                    } else {
                        future.setException(UnsupportedOperationException("No persisted queue to resume"))
                    }
                }
                return future
            }
        }

        exoPlayer = player
        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityPendingIntent)
            .setBitmapLoader(PresyMediaBitmapLoader(this))
            .setCallback(sessionCallback)
            .build()

        serviceScope.launch {
            settingsStore.preferencesFlow.collectLatest { prefs ->
                player.setHandleAudioBecomingNoisy(prefs.autoPauseOnDisconnect)
                player.pauseAtEndOfMediaItems = false
                if (!appliedInitialPlaybackModes) {
                    appliedInitialPlaybackModes = true
                    if (player.mediaItemCount == 0) {
                        isSettingModesFromStore = true
                        try {
                            player.shuffleModeEnabled = prefs.shuffleEnabled
                            player.repeatMode = prefs.repeatMode
                            player.setPlaybackSpeed(prefs.playbackSpeed)
                        } finally {
                            isSettingModesFromStore = false
                        }
                    }
                }
                eqEffectsController.updateSettings(
                    enabled = prefs.eqEnabled,
                    bandLevels = prefs.eqBandLevels,
                    bassStrength = prefs.bassBoostStrength,
                    virtualizerStrength = prefs.virtualizerStrength
                )
            }
        }
    }

    private fun persistHeadlessPlayback(player: ExoPlayer) {
        val count = player.mediaItemCount
        if (count <= 0) return
        val idx = player.currentMediaItemIndex.coerceIn(0, count - 1)
        val ids = (0 until count).mapNotNull { player.getMediaItemAt(it).mediaId.toLongOrNull() }
        val currentId = player.currentMediaItem?.mediaId?.toLongOrNull() ?: ids.getOrNull(idx) ?: -1L
        val pos = player.currentPosition.coerceAtLeast(0L)
        serviceScope.launch {
            if (ids.size == count) {
                settingsStore.savePlaybackQueue(ids, idx, currentId, pos)
            } else if (currentId > 0L) {
                settingsStore.saveLastPlayback(currentId, pos, idx)
            }
            if (currentId > 0L) {
                withContext(Dispatchers.IO) {
                    libraryDao.updateResumePosition(currentId, pos, System.currentTimeMillis())
                }
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        exoPlayer?.let { persistHeadlessPlayback(it) }
        serviceScope.cancel()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        exoPlayer = null
        eqEffectsController.release()
        super.onDestroy()
    }
}
