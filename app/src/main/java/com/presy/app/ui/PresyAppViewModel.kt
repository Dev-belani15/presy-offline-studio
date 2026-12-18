package com.presy.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.presy.app.data.AlbumSummary
import com.presy.app.data.AmbientSoundType
import com.presy.app.data.ArtistSummary
import com.presy.app.data.AudioBookmarkEntity
import com.presy.app.data.AudioLibraryScanner
import com.presy.app.data.DailyMediaStat
import com.presy.app.data.DurationFilter
import com.presy.app.data.EbookBookmarkEntity
import com.presy.app.data.EbookEntity
import com.presy.app.data.EbookHighlightEntity
import com.presy.app.data.EbookParser
import com.presy.app.data.ExcludedFolderEntity
import com.presy.app.data.HighlightColor
import com.presy.app.data.LibraryCounts
import com.presy.app.data.LibraryDao
import com.presy.app.data.ListeningSessionEntity
import com.presy.app.data.LrcParser
import com.presy.app.data.LyricsEntity
import com.presy.app.data.NameDurationStat
import com.presy.app.data.ParsedBookDocument
import com.presy.app.data.ParsedLyrics
import com.presy.app.data.PlaylistEntity
import com.presy.app.data.PlaylistWithCount
import com.presy.app.data.ReaderFont
import com.presy.app.data.ReaderTheme
import com.presy.app.data.SettingsStore
import com.presy.app.data.SmartTrackFilter
import com.presy.app.data.SongArtFetcher
import com.presy.app.data.SongEntity
import com.presy.app.data.SongSortOrder
import com.presy.app.data.ThemeMode
import com.presy.app.data.UserPreferences
import com.presy.app.data.VisualStyle
import com.presy.app.data.WatchedFolderEntity
import com.presy.app.data.WidgetThemeStyle
import com.presy.app.data.filterAndSortSongs
import com.presy.app.data.resolveRestoredQueue
import com.presy.app.data.sortSongsByOrder
import com.presy.app.player.AmbientSoundEngine
import com.presy.app.player.AmbientUiState
import com.presy.app.player.AudioPlayerController
import com.presy.app.player.EbookPlayerUiState
import com.presy.app.player.EbookTtsPlayer
import com.presy.app.player.EqEffectsController
import com.presy.app.player.EqHardwareState
import com.presy.app.player.PlaybackUiState
import com.presy.app.player.SleepTimerController
import com.presy.app.player.SleepTimerState
import com.presy.app.utils.TimeFormatters
import com.presy.app.widget.PresyWidgetBookCache
import com.presy.app.widget.PresyWidgetStateUpdater
import com.presy.app.widget.WidgetBitmapCache
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import java.util.concurrent.atomic.AtomicBoolean

@HiltViewModel
class PresyAppViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val libraryDao: LibraryDao,
    private val scanner: AudioLibraryScanner,
    private val ebookParser: EbookParser,
    private val settingsStore: SettingsStore,
    private val playerController: AudioPlayerController,
    private val eqEffectsController: EqEffectsController,
    private val sleepTimerController: SleepTimerController,
    private val ebookTtsPlayer: EbookTtsPlayer,
    private val ambientSoundEngine: AmbientSoundEngine
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = settingsStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    /** UI-facing preferences stripped of high-frequency playback progress fields so 5s ticks don't recompose the tree. */
    val uiPreferences: StateFlow<UserPreferences> = settingsStore.preferencesFlow
        .map {
            it.copy(
                lastSongId = -1L,
                lastPositionMs = 0L,
                queueSongIds = emptyList(),
                queueIndex = 0
            )
        }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    val playback: StateFlow<PlaybackUiState> = playerController.state
    val currentSongId: StateFlow<Long?> = playerController.state
        .map { it.currentSong?.id }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val isAudioPlaying: StateFlow<Boolean> = playerController.state
        .map { it.isPlaying }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val sleepTimer: StateFlow<SleepTimerState> = sleepTimerController.state
    val eqHardware: StateFlow<EqHardwareState> = eqEffectsController.hardwareState
    val ebookPlayerState: StateFlow<EbookPlayerUiState> = ebookTtsPlayer.state
    val ambientState: StateFlow<AmbientUiState> = ambientSoundEngine.state

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _activeReaderBook = MutableStateFlow<EbookEntity?>(null)
    val activeReaderBook: StateFlow<EbookEntity?> = _activeReaderBook.asStateFlow()

    private val _activeReaderDocument = MutableStateFlow<ParsedBookDocument?>(null)
    val activeReaderDocument: StateFlow<ParsedBookDocument?> = _activeReaderDocument.asStateFlow()

    private val _isLoadingBook = MutableStateFlow(false)
    val isLoadingBook: StateFlow<Boolean> = _isLoadingBook.asStateFlow()

    val watchedFolders: StateFlow<List<WatchedFolderEntity>> = libraryDao.observeWatchedFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val excludedFolders: StateFlow<Set<String>> = libraryDao.observeExcludedFolders()
        .map { list -> list.map { it.folderPath }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val rawAllSongs: StateFlow<List<SongEntity>> = libraryDao.observeAllSongs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val hideShortClipsFlow: Flow<Boolean> = settingsStore.preferencesFlow
        .map { it.hideShortClips }
        .distinctUntilChanged()

    val visibleSongs: StateFlow<List<SongEntity>> = combine(
        rawAllSongs,
        excludedFolders,
        hideShortClipsFlow
    ) { songs, excluded, hideShort ->
        val minDur = if (hideShort) 15_000L else 0L
        songs.filter { it.folderPath !in excluded && it.durationMs >= minDur }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val musicTracks: StateFlow<List<SongEntity>> = visibleSongs.map { list ->
        list.filter { !it.isAudiobook }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val audiobooks: StateFlow<List<SongEntity>> = visibleSongs.map { list ->
        list.filter { it.isAudiobook }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val ebooks: StateFlow<List<EbookEntity>> = libraryDao.observeAllEbooks()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val albums: StateFlow<List<AlbumSummary>> = musicTracks.map { songs ->
        songs.groupBy { it.album }.values.map { group ->
            val first = group.first()
            val artSong = group.firstOrNull { it.effectiveArtUri.isNotBlank() } ?: first
            AlbumSummary(
                album = first.album,
                albumId = first.albumId,
                artist = first.albumArtist.ifBlank { first.artist },
                albumArtUri = artSong.effectiveArtUri,
                songCount = group.size,
                totalDurationMs = group.sumOf { it.durationMs },
                sampleContentUri = artSong.contentUri
            )
        }.sortedBy { it.album.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val artists: StateFlow<List<ArtistSummary>> = musicTracks.map { songs ->
        songs.groupBy { it.artist }.values.map { group ->
            val first = group.first()
            val artSong = group.firstOrNull { it.effectiveArtUri.isNotBlank() } ?: first
            ArtistSummary(
                artist = first.artist,
                songCount = group.size,
                albumCount = group.map { it.album }.distinct().size,
                albumArtUri = artSong.effectiveArtUri,
                sampleContentUri = artSong.contentUri
            )
        }.sortedBy { it.artist.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playlists: StateFlow<List<PlaylistWithCount>> = libraryDao.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favorites: StateFlow<List<SongEntity>> = visibleSongs.map { songs ->
        songs.filter { it.isFavorite }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentlyPlayed: StateFlow<List<SongEntity>> = visibleSongs.map { songs ->
        songs.filter { it.lastPlayedAtMs > 0L }.sortedByDescending { it.lastPlayedAtMs }.take(20)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentlyAdded: StateFlow<List<SongEntity>> = visibleSongs.map { songs ->
        songs.sortedByDescending { it.dateAddedSec }.take(20)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val mostPlayed: StateFlow<List<SongEntity>> = visibleSongs.map { songs ->
        songs.filter { it.playCount > 0 }.sortedByDescending { it.playCount }.take(20)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recommended: StateFlow<List<SongEntity>> = visibleSongs.map { songs ->
        if (songs.isEmpty()) emptyList()
        else {
            val favGenres = songs.filter { it.isFavorite || it.playCount > 1 }.map { it.genre }.toSet()
            val priority = songs.filter { it.genre in favGenres && it.playCount == 0 }
            val pool = (priority + songs.sortedBy { it.playCount }).distinctBy { it.id }
            pool.take(12)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val counts: StateFlow<LibraryCounts> = combine(
        musicTracks,
        albums,
        artists,
        playlists,
        combine(ebooks, audiobooks) { eb, ab -> eb.size to ab.size }
    ) { m, al, ar, pl, (ebCount, abCount) ->
        LibraryCounts(
            songCount = m.size,
            albumCount = al.size,
            artistCount = ar.size,
            playlistCount = pl.size,
            ebookCount = ebCount,
            audiobookCount = abCount
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryCounts())

    val totalListeningMs: StateFlow<Long> = libraryDao.observeTotalListeningMs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    val dailyMediaStats: StateFlow<List<DailyMediaStat>> = libraryDao.observeDailyMediaStats()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val topArtists: StateFlow<List<NameDurationStat>> = libraryDao.observeTopArtistsStats()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val topGenres: StateFlow<List<NameDurationStat>> = libraryDao.observeTopGenresStats()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val startupSyncStarted = AtomicBoolean(false)

    init {
        viewModelScope.launch {
            val prefs = settingsStore.preferencesFlow.first()
            playerController.applyPersistedModes(prefs.shuffleEnabled, prefs.repeatMode, prefs.playbackSpeed)
            eqEffectsController.updateSettings(
                enabled = prefs.eqEnabled,
                bandLevels = prefs.eqBandLevels,
                bassStrength = prefs.bassBoostStrength,
                virtualizerStrength = prefs.virtualizerStrength
            )
            ebookTtsPlayer.applyTtsSettings(prefs.ttsSpeed, prefs.ttsPitch, prefs.ttsVoiceName)
            ambientSoundEngine.configure(prefs.ambientSound, prefs.ambientVolume)
        }
        viewModelScope.launch {
            playerController.playerMessages.collect { msg ->
                _statusMessage.value = msg
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun postMessage(message: String) {
        _statusMessage.value = message
    }

    fun ensureStartupLibrarySync() {
        if (!startupSyncStarted.compareAndSet(false, true)) return
        viewModelScope.launch {
            // Fast path: immediately hydrate queue from Room cache in the background while splash plays
            val prefs = settingsStore.preferencesFlow.first()
            if (prefs.resumeLastTrack && (prefs.lastSongId != -1L || prefs.queueSongIds.isNotEmpty())) {
                val cached = withContext(Dispatchers.IO) { libraryDao.getAllSongsSync() }
                if (cached.isNotEmpty()) {
                    val excluded = excludedFolders.value
                    val minDur = if (prefs.hideShortClips) 15_000L else 0L
                    val eligible = cached.filter { it.folderPath !in excluded && it.durationMs >= minDur }
                        .ifEmpty { cached }
                    playerController.restoreLastSessionIfIdle(eligible, prefs)
                }
            }
            rescanLibrary(restoreIfIdle = true)
        }
    }

    fun ensureTrackLoadedForWidget() {
        if (playerController.state.value.currentSong != null) return
        viewModelScope.launch {
            if (playerController.restorePersistedQueueIfIdle()) return@launch
            val prefs = settingsStore.preferencesFlow.first()
            val raw = visibleSongs.value.ifEmpty {
                withContext(Dispatchers.IO) { libraryDao.getAllSongsSync() }
            }
            val pool = sortSongsByOrder(raw, prefs.sortOrder)
            if (pool.isNotEmpty()) {
                val plan = resolveRestoredQueue(
                    availableSongs = pool,
                    persistedQueueIds = prefs.queueSongIds,
                    persistedQueueIndex = prefs.queueIndex,
                    lastSongId = prefs.lastSongId,
                    lastPositionMs = prefs.lastPositionMs,
                    sortOrder = prefs.sortOrder
                )
                if (plan != null) {
                    playerController.playSongs(
                        songs = plan.queue,
                        startIndex = plan.startIndex,
                        startPositionMs = plan.startPositionMs,
                        autoPlay = false
                    )
                } else {
                    playerController.playSongs(pool, startIndex = 0, startPositionMs = 0L, autoPlay = false)
                }
            }
        }
    }

    fun rescanLibrary(restoreIfIdle: Boolean = false) {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            runCatching {
                val extraUris = libraryDao.observeWatchedFolders().first()
                    .filter { it.isIncluded }
                    .map { it.treeUri }
                val scanResult = scanner.scanAllAudio(extraUris)
                if (scanResult.mediaStoreAccessible || scanResult.songs.isNotEmpty()) {
                    libraryDao.syncScannedSongs(scanResult.songs)
                    SongArtFetcher.clearNegativeCache()
                }
                if (restoreIfIdle) {
                    val prefs = settingsStore.preferencesFlow.first()
                    if (prefs.resumeLastTrack && (prefs.lastSongId != -1L || prefs.queueSongIds.isNotEmpty())) {
                        val all = withContext(Dispatchers.IO) { libraryDao.getAllSongsSync() }
                        val excluded = withContext(Dispatchers.IO) {
                            libraryDao.observeExcludedFolders().first().map { it.folderPath }.toSet()
                        }
                        val minDur = if (prefs.hideShortClips) 15_000L else 0L
                        val eligible = all.filter { it.folderPath !in excluded && it.durationMs >= minDur }
                            .ifEmpty { all }
                        playerController.restoreLastSessionIfIdle(eligible, prefs)
                    }
                }
                _statusMessage.value = "Library synced: ${scanResult.songs.size} audio files"
                PresyWidgetStateUpdater.scheduleMusicSync(context)
            }.onFailure {
                _statusMessage.value = "Scan error: ${it.localizedMessage ?: "Permission required"}"
            }
            _isScanning.value = false
        }
    }

    fun addSafFolder(treeUri: Uri, displayName: String) {
        viewModelScope.launch {
            libraryDao.upsertWatchedFolder(
                WatchedFolderEntity(treeUri = treeUri.toString(), displayName = displayName)
            )
            rescanLibrary()
        }
    }

    fun removeSafFolder(treeUri: String) {
        viewModelScope.launch {
            libraryDao.removeWatchedFolder(treeUri)
            rescanLibrary()
        }
    }

    fun toggleFolderExclusion(folderPath: String) {
        viewModelScope.launch {
            if (folderPath in excludedFolders.value) {
                libraryDao.removeExcludedFolder(folderPath)
            } else {
                libraryDao.addExcludedFolder(ExcludedFolderEntity(folderPath))
            }
        }
    }

    fun sortAndFilterSongs(
        songs: List<SongEntity>,
        query: String,
        sortOrder: SongSortOrder,
        durationFilter: DurationFilter,
        smartFilter: SmartTrackFilter = SmartTrackFilter.ALL,
        nowEpochSec: Long = System.currentTimeMillis() / 1000L
    ): List<SongEntity> = filterAndSortSongs(
        songs = songs,
        query = query,
        sortOrder = sortOrder,
        durationFilter = durationFilter,
        smartFilter = smartFilter,
        nowEpochSec = nowEpochSec
    )

    // Audio Playback actions
    fun playSongs(songs: List<SongEntity>, startIndex: Int = 0) {
        ebookTtsPlayer.pause()
        playerController.playSongs(songs, startIndex = startIndex, startPositionMs = 0L, autoPlay = true)
    }

    fun resumeSong(song: SongEntity) {
        ebookTtsPlayer.pause()
        val baseList = visibleSongs.value.ifEmpty { listOf(song) }
        val sorted = sortSongsByOrder(baseList, preferences.value.sortOrder)
        val idx = sorted.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        playerController.playSongs(sorted, startIndex = idx, startPositionMs = song.lastResumePositionMs, autoPlay = true)
    }

    fun shuffleAndPlay(songs: List<SongEntity>) {
        if (songs.isEmpty()) return
        ebookTtsPlayer.pause()
        playerController.playSongs(songs.shuffled(), startIndex = 0, startPositionMs = 0L, autoPlay = true)
    }

    fun togglePlayPause() = playerController.togglePlayPause()
    fun next() = playerController.next()
    fun previous() = playerController.previous()
    fun seekTo(ms: Long) = playerController.seekTo(ms)
    fun seekByDeltaMs(deltaMs: Long) = playerController.seekByDeltaMs(deltaMs)
    fun setPlaybackSpeed(speed: Float) = playerController.setPlaybackSpeed(speed)
    fun toggleShuffle() = playerController.toggleShuffle()
    fun cycleRepeatMode() = playerController.cycleRepeatMode()
    fun playNext(song: SongEntity) {
        playerController.playNext(song)
        _statusMessage.value = "Playing next: ${song.title}"
    }

    fun addToQueue(songs: List<SongEntity>) {
        playerController.addToQueue(songs)
        _statusMessage.value = "Added ${songs.size} track(s) to queue"
    }

    fun jumpToQueueIndex(index: Int) = playerController.jumpToQueueIndex(index)
    fun moveQueueItem(from: Int, to: Int) = playerController.moveQueueItem(from, to)
    fun removeQueueItem(index: Int) = playerController.removeQueueItem(index)
    fun refreshOutputDevice() = playerController.refreshOutputDevice()

    // Song metadata, Audiobooks, Custom Covers, Audio Bookmarks
    fun toggleFavorite(song: SongEntity) {
        val updatedFav = !song.isFavorite
        viewModelScope.launch(Dispatchers.IO) {
            libraryDao.setFavorite(song.id, updatedFav)
        }
        playerController.updateSongInQueue(song.copy(isFavorite = updatedFav))
    }

    fun toggleSongAudiobook(song: SongEntity) {
        val next = !song.isAudiobook
        viewModelScope.launch(Dispatchers.IO) {
            libraryDao.setSongAudiobook(song.id, next)
        }
        playerController.updateSongInQueue(song.copy(isAudiobook = next))
        _statusMessage.value = if (next) "Marked as Audiobook" else "Moved to Music"
    }

    fun updateSongTags(song: SongEntity, title: String, artist: String, album: String, genre: String) {
        val cleanTitle = title.trim().ifBlank { song.title }
        val cleanArtist = artist.trim().ifBlank { song.artist }
        val cleanAlbum = album.trim().ifBlank { song.album }
        val cleanGenre = genre.trim().ifBlank { song.genre }
        viewModelScope.launch(Dispatchers.IO) {
            libraryDao.updateSongMetadata(song.id, cleanTitle, cleanArtist, cleanAlbum, cleanGenre)
        }
        playerController.updateSongInQueue(
            song.copy(title = cleanTitle, artist = cleanArtist, album = cleanAlbum, genre = cleanGenre)
        )
        PresyWidgetStateUpdater.scheduleMusicSync(context)
        _statusMessage.value = "Updated tags for $cleanTitle"
    }

    fun batchUpdateSongTags(songIds: List<Long>, artist: String?, album: String?, genre: String?) {
        if (songIds.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            libraryDao.batchUpdateSongTags(songIds, artist, album, genre)
        }
        PresyWidgetStateUpdater.scheduleMusicSync(context)
        _statusMessage.value = "Updated tags on ${songIds.size} track(s)"
    }

    fun updateSongCustomCover(song: SongEntity, pickedImageUri: Uri) {
        viewModelScope.launch {
            val savedPath = copyCoverImageLocally(pickedImageUri, "song_${song.id}") ?: return@launch
            withContext(Dispatchers.IO) {
                libraryDao.updateSongCustomArt(song.id, savedPath)
            }
            WidgetBitmapCache.clear()
            playerController.updateSongInQueue(song.copy(customArtUri = savedPath))
            PresyWidgetStateUpdater.scheduleMusicSync(context)
            _statusMessage.value = "Updated custom cover art"
        }
    }

    fun updateAlbumCustomCover(albumName: String, pickedImageUri: Uri) {
        viewModelScope.launch {
            val savedPath = copyCoverImageLocally(pickedImageUri, "album_${albumName.hashCode()}") ?: return@launch
            withContext(Dispatchers.IO) {
                libraryDao.updateAlbumCustomArt(albumName, savedPath)
            }
            WidgetBitmapCache.clear()
            PresyWidgetStateUpdater.scheduleMusicSync(context)
            _statusMessage.value = "Updated cover for $albumName"
        }
    }

    fun observeAudioBookmarks(songId: Long): Flow<List<AudioBookmarkEntity>> =
        libraryDao.observeAudioBookmarks(songId)

    fun addAudioBookmark(songId: Long, positionMs: Long, label: String) {
        val clean = label.trim().ifBlank { "Bookmark at ${TimeFormatters.formatDuration(positionMs)}" }
        viewModelScope.launch(Dispatchers.IO) {
            libraryDao.insertAudioBookmark(
                AudioBookmarkEntity(songId = songId, positionMs = positionMs, label = clean)
            )
        }
        _statusMessage.value = "Audio bookmark saved"
    }

    fun deleteAudioBookmark(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            libraryDao.deleteAudioBookmark(id)
        }
    }

    // Lyrics
    fun observeLyricsForSong(song: SongEntity): Flow<ParsedLyrics> {
        return libraryDao.observeLyrics(song.id)
            .map { entity ->
                val raw = entity?.rawText ?: scanner.tryReadSidecarLrc(song).orEmpty()
                LrcParser.parse(raw)
            }
            .flowOn(Dispatchers.IO)
    }

    fun saveLyrics(songId: Long, rawText: String) {
        viewModelScope.launch(Dispatchers.IO) {
            libraryDao.upsertLyrics(LyricsEntity(songId = songId, rawText = rawText))
        }
        _statusMessage.value = "Lyrics saved"
    }

    // Playlists
    fun observePlaylistSongs(playlistId: Long): Flow<List<SongEntity>> =
        libraryDao.observeSongsInPlaylist(playlistId)

    fun createPlaylist(name: String, songIds: List<Long> = emptyList()) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val id = libraryDao.insertPlaylist(PlaylistEntity(name = clean))
            if (songIds.isNotEmpty()) {
                libraryDao.addSongsToPlaylist(id, songIds)
            }
        }
        _statusMessage.value = "Created playlist \"$clean\""
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            libraryDao.renamePlaylist(playlistId, clean)
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            libraryDao.deletePlaylist(playlistId)
        }
        _statusMessage.value = "Playlist deleted"
    }

    fun addSongsToPlaylist(playlistId: Long, songIds: List<Long>) {
        if (songIds.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            libraryDao.addSongsToPlaylist(playlistId, songIds)
        }
        _statusMessage.value = "Added ${songIds.size} song(s) to playlist"
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            libraryDao.removeSongFromPlaylist(playlistId, songId)
        }
    }

    fun movePlaylistSong(playlistId: Long, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            libraryDao.moveSongInPlaylist(playlistId, fromIndex, toIndex)
        }
    }

    // eBooks Import, Reader, Player, Highlights, Bookmarks
    fun resolveBookForWidget(bookId: Long, onResolved: (EbookEntity?) -> Unit) {
        viewModelScope.launch {
            val book = withContext(Dispatchers.IO) {
                (if (bookId != -1L) libraryDao.getEbookById(bookId) else null)
                    ?: libraryDao.observeAllEbooks().first().firstOrNull()
            }
            onResolved(book)
        }
    }

    fun importEbook(uri: Uri) {
        viewModelScope.launch {
            _isLoadingBook.value = true
            runCatching {
                val book = ebookParser.importEbookFromUri(uri)
                withContext(Dispatchers.IO) {
                    libraryDao.upsertEbook(book)
                }
                PresyWidgetBookCache.invalidate(book.id)
                PresyWidgetStateUpdater.scheduleEbookSync(context)
                _statusMessage.value = "Imported \"${book.title}\" (${book.format})"
            }.onFailure {
                _statusMessage.value = "Could not import book: ${it.localizedMessage ?: "Unsupported file"}"
            }
            _isLoadingBook.value = false
        }
    }

    fun openEbookInReader(book: EbookEntity, onLoaded: () -> Unit = {}) {
        viewModelScope.launch {
            _isLoadingBook.value = true
            val freshBook = withContext(Dispatchers.IO) { libraryDao.getEbookById(book.id) } ?: book
            val doc = ebookParser.loadBookDocument(freshBook)
            _activeReaderBook.value = freshBook
            _activeReaderDocument.value = doc
            _isLoadingBook.value = false
            PresyWidgetStateUpdater.scheduleEbookSync(context)
            onLoaded()
        }
    }

    fun openEbookInPlayer(
        book: EbookEntity,
        chapterIndex: Int? = null,
        sentenceIndex: Int? = null,
        autoPlay: Boolean = true,
        onReady: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isLoadingBook.value = true
            val freshBook = withContext(Dispatchers.IO) { libraryDao.getEbookById(book.id) } ?: book
            val doc = if (_activeReaderBook.value?.id == freshBook.id && _activeReaderDocument.value != null) {
                _activeReaderDocument.value!!
            } else {
                ebookParser.loadBookDocument(freshBook)
            }
            _activeReaderBook.value = freshBook
            _activeReaderDocument.value = doc
            val ch = chapterIndex ?: freshBook.currentChapterIndex
            val sen = sentenceIndex ?: freshBook.currentSentenceIndex
            if (autoPlay && playback.value.isPlaying) {
                playerController.togglePlayPause()
            }
            ebookTtsPlayer.openBookAndSpeak(freshBook, doc, ch, sen, autoPlay)
            _isLoadingBook.value = false
            onReady()
        }
    }

    fun syncActiveReaderFromTtsPlayer() {
        val ttsState = ebookTtsPlayer.state.value
        val b = ttsState.book ?: return
        val updated = b.copy(
            currentChapterIndex = ttsState.chapterIndex,
            currentSentenceIndex = ttsState.sentenceIndex,
            currentPageIndex = ttsState.chapterIndex,
            lastReadAtMs = System.currentTimeMillis()
        )
        _activeReaderBook.value = updated
        if (ttsState.document != null) {
            _activeReaderDocument.value = ttsState.document
        }
    }

    fun updateReaderPosition(
        bookId: Long,
        chapterIndex: Int,
        sentenceIndex: Int,
        pageIndex: Int,
        isFinished: Boolean
    ) {
        val now = System.currentTimeMillis()
        val cur = _activeReaderBook.value
        if (cur?.id == bookId) {
            _activeReaderBook.value = cur.copy(
                currentChapterIndex = chapterIndex,
                currentSentenceIndex = sentenceIndex,
                currentPageIndex = pageIndex,
                lastReadAtMs = now,
                isFinished = isFinished
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            libraryDao.updateEbookProgress(bookId, chapterIndex, sentenceIndex, pageIndex, now, isFinished)
            PresyWidgetStateUpdater.scheduleEbookSync(context, debounceMs = 450L)
        }
    }

    fun logReadingSession(book: EbookEntity, listenedMs: Long) {
        if (listenedMs < 2_000L) return
        viewModelScope.launch(Dispatchers.IO) {
            libraryDao.insertListeningSession(
                ListeningSessionEntity(
                    songId = -book.id,
                    artist = book.author,
                    genre = book.genre,
                    dayKey = TimeFormatters.todayDayKey(),
                    listenedMs = listenedMs,
                    mediaType = "EBOOK"
                )
            )
        }
    }

    fun deleteEbook(book: EbookEntity) {
        if (ebookTtsPlayer.state.value.book?.id == book.id) {
            ebookTtsPlayer.pause()
        }
        PresyWidgetBookCache.invalidate(book.id)
        viewModelScope.launch(Dispatchers.IO) {
            libraryDao.deleteEbook(book.id)
            ebookParser.deleteBookFiles(book)
            PresyWidgetStateUpdater.scheduleEbookSync(context)
        }
        _statusMessage.value = "Removed \"${book.title}\""
    }

    fun toggleEbookFavorite(book: EbookEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            libraryDao.setEbookFavorite(book.id, !book.isFavorite)
        }
    }

    fun markEbookFinished(book: EbookEntity, finished: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            libraryDao.updateEbookProgress(
                bookId = book.id,
                chapterIndex = book.currentChapterIndex,
                sentenceIndex = book.currentSentenceIndex,
                pageIndex = book.currentPageIndex,
                readAtMs = System.currentTimeMillis(),
                isFinished = finished
            )
            PresyWidgetStateUpdater.scheduleEbookSync(context)
        }
        _statusMessage.value = if (finished) "Marked book as Finished" else "Marked book as Reading"
    }

    fun updateEbookMetadata(book: EbookEntity, title: String, author: String, genre: String) {
        val cleanTitle = title.trim().ifBlank { book.title }
        val cleanAuthor = author.trim().ifBlank { book.author }
        val cleanGenre = genre.trim().ifBlank { book.genre }
        viewModelScope.launch(Dispatchers.IO) {
            libraryDao.updateEbookMetadata(book.id, cleanTitle, cleanAuthor, cleanGenre)
            PresyWidgetStateUpdater.scheduleEbookSync(context)
        }
        if (_activeReaderBook.value?.id == book.id) {
            _activeReaderBook.value = _activeReaderBook.value?.copy(
                title = cleanTitle,
                author = cleanAuthor,
                genre = cleanGenre
            )
        }
        _statusMessage.value = "Updated book details"
    }

    fun updateEbookCustomCover(book: EbookEntity, pickedImageUri: Uri) {
        viewModelScope.launch {
            val savedPath = copyCoverImageLocally(pickedImageUri, "ebook_${book.id}") ?: return@launch
            withContext(Dispatchers.IO) {
                libraryDao.updateEbookCustomCover(book.id, savedPath)
            }
            WidgetBitmapCache.clear()
            if (_activeReaderBook.value?.id == book.id) {
                _activeReaderBook.value = _activeReaderBook.value?.copy(customCoverUri = savedPath)
            }
            PresyWidgetStateUpdater.scheduleEbookSync(context)
            _statusMessage.value = "Updated book cover"
        }
    }

    fun observeEbookBookmarks(bookId: Long): Flow<List<EbookBookmarkEntity>> =
        libraryDao.observeEbookBookmarks(bookId)

    fun addEbookBookmark(
        bookId: Long,
        chapterIndex: Int,
        chapterTitle: String,
        pageIndex: Int,
        sentenceIndex: Int,
        snippet: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            libraryDao.insertEbookBookmark(
                EbookBookmarkEntity(
                    bookId = bookId,
                    chapterIndex = chapterIndex,
                    chapterTitle = chapterTitle,
                    pageIndex = pageIndex,
                    sentenceIndex = sentenceIndex,
                    snippet = snippet.take(120)
                )
            )
            PresyWidgetStateUpdater.scheduleEbookSync(context)
        }
        _statusMessage.value = "Bookmark saved"
    }

    fun deleteEbookBookmark(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            libraryDao.deleteEbookBookmark(id)
            PresyWidgetStateUpdater.scheduleEbookSync(context)
        }
    }

    fun observeEbookHighlights(bookId: Long): Flow<List<EbookHighlightEntity>> =
        libraryDao.observeEbookHighlights(bookId)

    fun addEbookHighlight(
        bookId: Long,
        chapterIndex: Int,
        sentenceIndex: Int,
        quoteText: String,
        note: String,
        color: HighlightColor
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            libraryDao.insertEbookHighlight(
                EbookHighlightEntity(
                    bookId = bookId,
                    chapterIndex = chapterIndex,
                    sentenceIndex = sentenceIndex,
                    quoteText = quoteText,
                    note = note.trim(),
                    colorKey = color.name
                )
            )
        }
        _statusMessage.value = "Highlight saved"
    }

    fun deleteEbookHighlight(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            libraryDao.deleteEbookHighlight(id)
        }
    }

    suspend fun loadPdfPage(book: EbookEntity, pageIndex: Int): Bitmap? =
        ebookParser.renderPdfPage(book, pageIndex)

    suspend fun loadCbzPage(book: EbookEntity, entryName: String): Bitmap? =
        ebookParser.renderCbzPage(book, entryName)

    // TTS & Ambient Audio Controls
    fun toggleEbookTtsPlayPause() {
        if (!ebookTtsPlayer.state.value.isPlaying && playback.value.isPlaying) {
            playerController.togglePlayPause()
        }
        ebookTtsPlayer.togglePlayPause()
    }

    fun toggleOrStartReaderTts(book: EbookEntity, chapterIndex: Int, sentenceIndex: Int) {
        val currentTts = ebookTtsPlayer.state.value
        val doc = currentTts.document
        if (currentTts.book?.id == book.id && doc != null) {
            if (!currentTts.isPlaying && currentTts.chapterIndex != chapterIndex) {
                if (playback.value.isPlaying) {
                    playerController.togglePlayPause()
                }
                ebookTtsPlayer.openBookAndSpeak(book, doc, chapterIndex, sentenceIndex, autoPlay = true)
            } else {
                toggleEbookTtsPlayPause()
            }
        } else {
            openEbookInPlayer(book, chapterIndex = chapterIndex, sentenceIndex = sentenceIndex, autoPlay = true) {}
        }
    }

    fun skipEbookTtsBack15() = ebookTtsPlayer.skipBackward15s()
    fun skipEbookTtsForward30() = ebookTtsPlayer.skipForward30s()
    fun seekEbookTtsSentence(index: Int) = ebookTtsPlayer.seekToSentence(index)
    fun selectEbookTtsChapter(index: Int) = ebookTtsPlayer.selectChapter(index)

    fun setTtsSpeed(speed: Float) {
        val prefs = preferences.value
        ebookTtsPlayer.applyTtsSettings(speed, prefs.ttsPitch, prefs.ttsVoiceName)
        viewModelScope.launch { settingsStore.setTtsSpeed(speed) }
    }

    fun setTtsPitch(pitch: Float) {
        val prefs = preferences.value
        ebookTtsPlayer.applyTtsSettings(prefs.ttsSpeed, pitch, prefs.ttsVoiceName)
        viewModelScope.launch { settingsStore.setTtsPitch(pitch) }
    }

    fun setTtsVoice(voiceId: String) {
        val prefs = preferences.value
        ebookTtsPlayer.applyTtsSettings(prefs.ttsSpeed, prefs.ttsPitch, voiceId)
        viewModelScope.launch { settingsStore.setTtsVoiceName(voiceId) }
    }

    fun setAmbientSound(type: AmbientSoundType) {
        val vol = preferences.value.ambientVolume
        ambientSoundEngine.configure(type, vol)
        viewModelScope.launch { settingsStore.setAmbientSound(type) }
    }

    fun setAmbientVolume(volume: Float) {
        val type = preferences.value.ambientSound
        ambientSoundEngine.configure(type, volume)
        viewModelScope.launch { settingsStore.setAmbientVolume(volume) }
    }

    // Equalizer
    fun setEqEnabled(enabled: Boolean) {
        val prefs = preferences.value
        saveAndApplyEq(enabled, prefs.eqPresetIndex, prefs.eqBandLevels, prefs.bassBoostStrength, prefs.virtualizerStrength)
    }

    fun selectEqPreset(presetIndex: Int) {
        val presets = eqHardware.value.presets
        val chosen = presets.getOrNull(presetIndex) ?: return
        val prefs = preferences.value
        saveAndApplyEq(true, presetIndex, chosen.levelsMillibels, prefs.bassBoostStrength, prefs.virtualizerStrength)
    }

    fun setEqBandLevel(bandIndex: Int, levelMb: Int) {
        val prefs = preferences.value
        val updated = prefs.eqBandLevels.toMutableList()
        if (bandIndex in updated.indices) {
            updated[bandIndex] = levelMb
        }
        saveAndApplyEq(true, -1, updated, prefs.bassBoostStrength, prefs.virtualizerStrength)
    }

    fun setBassBoost(strength: Int) {
        val prefs = preferences.value
        saveAndApplyEq(prefs.eqEnabled, prefs.eqPresetIndex, prefs.eqBandLevels, strength, prefs.virtualizerStrength)
    }

    fun setVirtualizer(strength: Int) {
        val prefs = preferences.value
        saveAndApplyEq(prefs.eqEnabled, prefs.eqPresetIndex, prefs.eqBandLevels, prefs.bassBoostStrength, strength)
    }

    private fun saveAndApplyEq(
        enabled: Boolean,
        presetIndex: Int,
        bands: List<Int>,
        bass: Int,
        virt: Int
    ) {
        eqEffectsController.updateSettings(enabled, bands, bass, virt)
        viewModelScope.launch {
            settingsStore.setEqSettings(enabled, presetIndex, bands, bass, virt)
        }
    }

    // Sleep timer
    fun startSleepTimerMinutes(minutes: Int) {
        sleepTimerController.startMinutes(minutes)
        _statusMessage.value = "Sleep timer set for ${minutes}m"
    }

    fun startSleepTimerEndOfTrack() {
        sleepTimerController.startEndOfTrack()
        _statusMessage.value = "Playback will pause after current track"
    }

    fun cancelSleepTimer() {
        sleepTimerController.cancel()
        _statusMessage.value = "Sleep timer cancelled"
    }

    fun setSleepTimerFadeOut(enabled: Boolean) {
        sleepTimerController.setFadeOutEnabled(enabled)
    }

    // Reader & App Settings
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsStore.setThemeMode(mode) }
    fun setVisualStyle(style: VisualStyle) = viewModelScope.launch { settingsStore.setVisualStyle(style) }
    fun setWidgetThemeStyle(style: WidgetThemeStyle) {
        viewModelScope.launch {
            settingsStore.setWidgetThemeStyle(style)
            PresyWidgetStateUpdater.scheduleMusicSync(context, debounceMs = 0L)
            PresyWidgetStateUpdater.scheduleEbookSync(context, debounceMs = 0L)
        }
    }
    fun setUserName(name: String) = viewModelScope.launch { settingsStore.setUserName(name) }
    fun setMonthlyGoalMinutes(mins: Int) = viewModelScope.launch { settingsStore.setMonthlyGoalMinutes(mins) }
    fun setGaplessPlayback(enabled: Boolean) = viewModelScope.launch { settingsStore.setGaplessPlayback(enabled) }
    fun setResumeLastTrack(enabled: Boolean) = viewModelScope.launch { settingsStore.setResumeLastTrack(enabled) }
    fun setAutoPauseOnDisconnect(enabled: Boolean) = viewModelScope.launch { settingsStore.setAutoPauseOnDisconnect(enabled) }
    fun setHideShortClips(enabled: Boolean) = viewModelScope.launch { settingsStore.setHideShortClips(enabled) }
    fun setSortOrder(order: SongSortOrder) = viewModelScope.launch { settingsStore.setSortOrder(order) }

    fun setReaderTheme(theme: ReaderTheme) = viewModelScope.launch { settingsStore.setReaderTheme(theme) }
    fun setReaderFont(font: ReaderFont) = viewModelScope.launch { settingsStore.setReaderFont(font) }
    fun setReaderFontSize(sizeSp: Float) = viewModelScope.launch { settingsStore.setReaderFontSize(sizeSp) }
    fun setReaderLineHeight(lineHeight: Float) = viewModelScope.launch { settingsStore.setReaderLineHeight(lineHeight) }
    fun setReaderBrightness(brightness: Float) = viewModelScope.launch { settingsStore.setReaderBrightness(brightness) }

    fun clearListeningHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            libraryDao.clearAllListeningHistory()
        }
        _statusMessage.value = "Listening history cleared"
    }

    private suspend fun copyCoverImageLocally(uri: Uri, prefix: String): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(context.filesDir, "presy_custom_covers").apply { mkdirs() }
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sample = 1
                while (bounds.outWidth / sample > 800 || bounds.outHeight / sample > 800) {
                    sample *= 2
                }
                val bmp = BitmapFactory.decodeByteArray(
                    bytes,
                    0,
                    bytes.size,
                    BitmapFactory.Options().apply { inSampleSize = sample.coerceAtLeast(1) }
                ) ?: return@withContext null
                val outFile = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
                FileOutputStream(outFile).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 90, fos)
                }
                bmp.recycle()
                outFile.absolutePath
            }.getOrNull()
        }
}
