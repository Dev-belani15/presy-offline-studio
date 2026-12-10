package com.presy.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.presy.app.data.AmbientSoundType
import com.presy.app.data.EbookEntity
import com.presy.app.data.SongEntity
import com.presy.app.ui.components.FloatingSpiderMiniPlayer
import com.presy.app.ui.components.SpiderLaunchIntroOverlay
import com.presy.app.ui.screens.AmbientMixerModalSheet
import com.presy.app.ui.screens.CommuteModeScreen
import com.presy.app.ui.screens.EbookPlayerScreen
import com.presy.app.ui.screens.EbookReaderScreen
import com.presy.app.ui.screens.EqualizerToolScreen
import com.presy.app.ui.screens.FullPlayerScreen
import com.presy.app.ui.screens.HomeDashboardScreen
import com.presy.app.ui.screens.LibraryBrowserScreen
import com.presy.app.ui.screens.ListeningStatsToolScreen
import com.presy.app.ui.screens.MoreToolsHubScreen
import com.presy.app.ui.screens.OfflineSearchScreen
import com.presy.app.ui.screens.SettingsToolScreen
import com.presy.app.ui.screens.SleepTimerToolScreen
import com.presy.app.ui.screens.ToolSection
import com.presy.app.ui.theme.LocalPresyTokens
import com.presy.app.ui.theme.PresyTheme
import com.presy.app.widget.PresyWidgetNav
import dagger.hilt.android.AndroidEntryPoint

private data class WidgetLaunchRequest(
    val seq: Long,
    val destination: String,
    val bookId: Long
)

private enum class TopDestination(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    LIBRARY("Library", Icons.Rounded.LibraryMusic),
    SEARCH("Search", Icons.Rounded.Search),
    MORE("More", Icons.Rounded.MoreHoriz)
}

private sealed interface CoverPickTarget {
    data class Song(val song: SongEntity) : CoverPickTarget
    data class Album(val albumName: String) : CoverPickTarget
    data class Ebook(val book: EbookEntity) : CoverPickTarget
}

@AndroidEntryPoint
class PresyActivity : ComponentActivity() {
    private val widgetRequestState = mutableStateOf<WidgetLaunchRequest?>(null)
    private var widgetSeq = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        consumeIntent(intent)
        setContent {
            PresyRootApp(
                widgetRequest = widgetRequestState.value,
                onConsumeWidgetRequest = { widgetRequestState.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeIntent(intent)
    }

    private fun consumeIntent(intent: Intent?) {
        val dest = intent?.getStringExtra(PresyWidgetNav.EXTRA_DESTINATION) ?: return
        val bookId = intent.getLongExtra(PresyWidgetNav.EXTRA_BOOK_ID, -1L)
        intent.removeExtra(PresyWidgetNav.EXTRA_DESTINATION)
        intent.removeExtra(PresyWidgetNav.EXTRA_BOOK_ID)
        widgetSeq++
        widgetRequestState.value = WidgetLaunchRequest(seq = widgetSeq, destination = dest, bookId = bookId)
    }
}

@Composable
private fun PresyRootApp(
    widgetRequest: WidgetLaunchRequest? = null,
    onConsumeWidgetRequest: () -> Unit = {},
    viewModel: PresyAppViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsState()
    val playback by viewModel.playback.collectAsState()
    val sleepTimer by viewModel.sleepTimer.collectAsState()
    val eqHardware by viewModel.eqHardware.collectAsState()
    val ebookPlayerState by viewModel.ebookPlayerState.collectAsState()
    val ambientState by viewModel.ambientState.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()

    val activeReaderBook by viewModel.activeReaderBook.collectAsState()
    val activeReaderDocument by viewModel.activeReaderDocument.collectAsState()
    val isLoadingBook by viewModel.isLoadingBook.collectAsState()

    val visibleSongs by viewModel.visibleSongs.collectAsState()
    val musicTracks by viewModel.musicTracks.collectAsState()
    val audiobooks by viewModel.audiobooks.collectAsState()
    val ebooks by viewModel.ebooks.collectAsState()
    val rawAllSongs by viewModel.rawAllSongs.collectAsState()
    val albums by viewModel.albums.collectAsState()
    val artists by viewModel.artists.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsState()
    val recentlyAdded by viewModel.recentlyAdded.collectAsState()
    val mostPlayed by viewModel.mostPlayed.collectAsState()
    val recommended by viewModel.recommended.collectAsState()
    val counts by viewModel.counts.collectAsState()
    val totalListeningMs by viewModel.totalListeningMs.collectAsState()
    val dailyMediaStats by viewModel.dailyMediaStats.collectAsState()
    val topArtists by viewModel.topArtists.collectAsState()
    val topGenres by viewModel.topGenres.collectAsState()
    val watchedFolders by viewModel.watchedFolders.collectAsState()
    val excludedFolders by viewModel.excludedFolders.collectAsState()

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val audioGranted = results[audioPermission] == true ||
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        hasAudioPermission = audioGranted
        if (audioGranted) {
            viewModel.rescanLibrary(restoreIfIdle = true)
        }
    }

    val requestPermissions = {
        val perms = buildList {
            add(audioPermission)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        permissionLauncher.launch(perms)
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val displayName = uri.lastPathSegment?.substringAfterLast(':') ?: "Music Folder"
            viewModel.addSafFolder(uri, displayName)
        }
    }

    val ebookPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.importEbook(uri)
        }
    }

    var pendingCoverTarget by remember { mutableStateOf<CoverPickTarget?>(null) }
    val coverPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        val target = pendingCoverTarget
        pendingCoverTarget = null
        if (uri != null && target != null) {
            when (target) {
                is CoverPickTarget.Song -> viewModel.updateSongCustomCover(target.song, uri)
                is CoverPickTarget.Album -> viewModel.updateAlbumCustomCover(target.albumName, uri)
                is CoverPickTarget.Ebook -> viewModel.updateEbookCustomCover(target.book, uri)
            }
        }
    }

    val launchEbookImport = {
        ebookPickerLauncher.launch(
            arrayOf(
                "application/epub+zip",
                "application/pdf",
                "text/plain",
                "text/html",
                "text/markdown",
                "application/x-cbz",
                "application/vnd.comicbook+zip",
                "application/zip",
                "*/*"
            )
        )
    }

    var hasPromptedPermission by rememberSaveable { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, audioPermission) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val nowGranted = ContextCompat.checkSelfPermission(context, audioPermission) ==
                    PackageManager.PERMISSION_GRANTED
                if (nowGranted != hasAudioPermission) {
                    hasAudioPermission = nowGranted
                    if (nowGranted) {
                        viewModel.rescanLibrary(restoreIfIdle = true)
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        if (hasAudioPermission) {
            viewModel.rescanLibrary(restoreIfIdle = true)
        } else if (!hasPromptedPermission) {
            hasPromptedPermission = true
            requestPermissions()
        }
    }

    var currentDestination by rememberSaveable { mutableStateOf(TopDestination.HOME) }
    var libraryTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var activeToolSection by rememberSaveable { mutableStateOf(ToolSection.HUB) }

    var showFullPlayer by rememberSaveable { mutableStateOf(false) }
    var showEbookReader by rememberSaveable { mutableStateOf(false) }
    var showEbookPlayer by rememberSaveable { mutableStateOf(false) }
    var showCommuteMode by rememberSaveable { mutableStateOf(false) }
    var showAmbientSheet by rememberSaveable { mutableStateOf(false) }
    var showLaunchIntro by rememberSaveable { mutableStateOf(widgetRequest == null) }

    LaunchedEffect(widgetRequest?.seq) {
        val req = widgetRequest ?: return@LaunchedEffect
        showLaunchIntro = false
        when (req.destination) {
            PresyWidgetNav.DEST_MUSIC_PLAYER -> {
                showEbookReader = false
                showEbookPlayer = false
                showCommuteMode = false
                viewModel.ensureTrackLoadedForWidget()
                showFullPlayer = true
                onConsumeWidgetRequest()
            }
            PresyWidgetNav.DEST_EBOOK_PLAYER -> {
                showFullPlayer = false
                showEbookReader = false
                showCommuteMode = false
                viewModel.resolveBookForWidget(req.bookId) { book ->
                    if (book != null) {
                        val active = ebookPlayerState.book
                        if (active != null && (req.bookId == -1L || active.id == req.bookId)) {
                            showEbookPlayer = true
                        } else {
                            viewModel.openEbookInPlayer(book, autoPlay = false) {
                                showEbookPlayer = true
                            }
                        }
                    } else {
                        currentDestination = TopDestination.LIBRARY
                        viewModel.postMessage("Import an eBook first to use the eBook Player")
                    }
                    onConsumeWidgetRequest()
                }
            }
            PresyWidgetNav.DEST_EBOOK_READER -> {
                showFullPlayer = false
                showEbookPlayer = false
                showCommuteMode = false
                viewModel.resolveBookForWidget(req.bookId) { book ->
                    if (book != null) {
                        viewModel.openEbookInReader(book) {
                            showEbookReader = true
                        }
                    } else {
                        currentDestination = TopDestination.LIBRARY
                        viewModel.postMessage("Import an eBook first to open the Reader")
                    }
                    onConsumeWidgetRequest()
                }
            }
            else -> onConsumeWidgetRequest()
        }
    }

    BackHandler(
        enabled = showCommuteMode || showEbookPlayer || showEbookReader || showFullPlayer ||
            (currentDestination == TopDestination.MORE && activeToolSection != ToolSection.HUB) ||
            currentDestination != TopDestination.HOME
    ) {
        when {
            showCommuteMode -> showCommuteMode = false
            showEbookPlayer -> showEbookPlayer = false
            showEbookReader -> showEbookReader = false
            showFullPlayer -> showFullPlayer = false
            currentDestination == TopDestination.MORE && activeToolSection != ToolSection.HUB ->
                activeToolSection = ToolSection.HUB
            currentDestination != TopDestination.HOME ->
                currentDestination = TopDestination.HOME
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    PresyTheme(themeMode = prefs.themeMode, visualStyle = prefs.visualStyle) {
        val tokens = LocalPresyTokens.current
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = tokens.canvas,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    Column {
                        FloatingSpiderMiniPlayer(
                            playback = playback,
                            activeEbookTitle = ebookPlayerState.book?.title,
                            activeEbookAuthor = ebookPlayerState.book?.author,
                            activeEbookCover = ebookPlayerState.book?.effectiveCoverModel.orEmpty(),
                            isEbookPlaying = ebookPlayerState.isPlaying,
                            ebookProgress = ebookPlayerState.progressFraction,
                            onTogglePlayPause = { viewModel.togglePlayPause() },
                            onPrevious = { viewModel.previous() },
                            onNext = { viewModel.next() },
                            onToggleEbookPlayPause = { viewModel.toggleEbookTtsPlayPause() },
                            onEbookBack15 = { viewModel.skipEbookTtsBack15() },
                            onEbookForward30 = { viewModel.skipEbookTtsForward30() },
                            onOpenBookPlayer = { showEbookPlayer = true },
                            onOpenNowPlaying = { showFullPlayer = true }
                        )
                        HorizontalDivider(
                            thickness = tokens.borderWidth,
                            color = tokens.borderColor.copy(alpha = if (tokens.isDark) 0.55f else 0.85f)
                        )
                        NavigationBar(
                            containerColor = tokens.card
                        ) {
                            TopDestination.entries.forEach { dest ->
                                val selected = currentDestination == dest
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        currentDestination = dest
                                        if (dest != TopDestination.MORE) {
                                            activeToolSection = ToolSection.HUB
                                        }
                                    },
                                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                                    label = {
                                        Text(
                                            dest.label,
                                            fontWeight = if (selected) FontWeight.Black else FontWeight.Medium
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Color.White,
                                        selectedTextColor = tokens.coral,
                                        indicatorColor = tokens.coral,
                                        unselectedIconColor = tokens.textSecondary,
                                        unselectedTextColor = tokens.textSecondary
                                    )
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                when (currentDestination) {
                    TopDestination.HOME -> {
                        HomeDashboardScreen(
                            userName = prefs.userName,
                            hasAudioPermission = hasAudioPermission,
                            isScanning = isScanning,
                            counts = counts,
                            allSongs = musicTracks,
                            ebooks = ebooks,
                            recentlyPlayed = recentlyPlayed,
                            recentlyAdded = recentlyAdded,
                            favorites = favorites,
                            mostPlayed = mostPlayed,
                            recommended = recommended,
                            onRequestPermission = requestPermissions,
                            onRescan = { viewModel.rescanLibrary() },
                            onShuffleAll = { viewModel.shuffleAndPlay(musicTracks) },
                            onOpenLibraryTab = { tab ->
                                libraryTabIndex = tab
                                currentDestination = TopDestination.LIBRARY
                            },
                            onImportEbook = launchEbookImport,
                            onOpenEbookReader = { book ->
                                viewModel.openEbookInReader(book) {
                                    showEbookReader = true
                                }
                            },
                            onOpenEbookPlayer = { book ->
                                viewModel.openEbookInPlayer(book, autoPlay = true) {
                                    showEbookPlayer = true
                                }
                            },
                            onPlaySongList = { list, idx -> viewModel.playSongs(list, idx) },
                            onResumeSong = { song -> viewModel.resumeSong(song) },
                            onOpenStats = {
                                activeToolSection = ToolSection.STATISTICS
                                currentDestination = TopDestination.MORE
                            },
                            onOpenCommuteMode = { showCommuteMode = true },
                            onOpenSettings = {
                                activeToolSection = ToolSection.SETTINGS
                                currentDestination = TopDestination.MORE
                            },
                            modifier = Modifier.padding(innerPadding)
                        )
                    }

                    TopDestination.LIBRARY -> {
                        LibraryBrowserScreen(
                            selectedTabIndex = libraryTabIndex,
                            onSelectTab = { libraryTabIndex = it },
                            visibleSongs = visibleSongs,
                            musicTracks = musicTracks,
                            audiobooks = audiobooks,
                            ebooks = ebooks,
                            rawAllSongs = rawAllSongs,
                            favorites = favorites,
                            albums = albums,
                            artists = artists,
                            playlists = playlists,
                            watchedFolders = watchedFolders,
                            excludedFolders = excludedFolders,
                            currentSongId = playback.currentSong?.id,
                            isPlaying = playback.isPlaying,
                            sortOrder = prefs.sortOrder,
                            onChangeSortOrder = { viewModel.setSortOrder(it) },
                            sortAndFilter = { songs, q, order, dur, smart -> viewModel.sortAndFilterSongs(songs, q, order, dur, smart) },
                            observePlaylistSongs = { plId -> viewModel.observePlaylistSongs(plId) },
                            onPlaySongs = { songs, idx -> viewModel.playSongs(songs, idx) },
                            onShufflePlay = { songs -> viewModel.shuffleAndPlay(songs) },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onToggleAudiobook = { viewModel.toggleSongAudiobook(it) },
                            onPickSongCustomCover = { song ->
                                pendingCoverTarget = CoverPickTarget.Song(song)
                                coverPickerLauncher.launch("image/*")
                            },
                            onPickAlbumCustomCover = { albumName ->
                                pendingCoverTarget = CoverPickTarget.Album(albumName)
                                coverPickerLauncher.launch("image/*")
                            },
                            onPlayNext = { viewModel.playNext(it) },
                            onAddToQueue = { viewModel.addToQueue(it) },
                            onCreatePlaylist = { name, ids -> viewModel.createPlaylist(name, ids) },
                            onRenamePlaylist = { id, name -> viewModel.renamePlaylist(id, name) },
                            onDeletePlaylist = { viewModel.deletePlaylist(it) },
                            onAddSongsToPlaylist = { plId, ids -> viewModel.addSongsToPlaylist(plId, ids) },
                            onRemoveSongFromPlaylist = { plId, sId -> viewModel.removeSongFromPlaylist(plId, sId) },
                            onMovePlaylistSong = { plId, from, to -> viewModel.movePlaylistSong(plId, from, to) },
                            onEditSongTags = { s, t, ar, al, g -> viewModel.updateSongTags(s, t, ar, al, g) },
                            onBatchEditSongTags = { ids, ar, al, g -> viewModel.batchUpdateSongTags(ids, ar, al, g) },
                            onToggleExcludeFolder = { viewModel.toggleFolderExclusion(it) },
                            onLaunchFolderPicker = { folderPickerLauncher.launch(null) },
                            onRemoveSafFolder = { viewModel.removeSafFolder(it) },
                            onImportEbook = launchEbookImport,
                            onOpenEbookReader = { book ->
                                viewModel.openEbookInReader(book) { showEbookReader = true }
                            },
                            onOpenEbookPlayer = { book ->
                                viewModel.openEbookInPlayer(book, autoPlay = true) { showEbookPlayer = true }
                            },
                            onToggleEbookFavorite = { viewModel.toggleEbookFavorite(it) },
                            onMarkEbookFinished = { book, finished -> viewModel.markEbookFinished(book, finished) },
                            onUpdateEbookMetadata = { b, t, au, g -> viewModel.updateEbookMetadata(b, t, au, g) },
                            onPickEbookCustomCover = { book ->
                                pendingCoverTarget = CoverPickTarget.Ebook(book)
                                coverPickerLauncher.launch("image/*")
                            },
                            onDeleteEbook = { viewModel.deleteEbook(it) },
                            modifier = Modifier.padding(innerPadding)
                        )
                    }

                    TopDestination.SEARCH -> {
                        OfflineSearchScreen(
                            allSongs = visibleSongs,
                            ebooks = ebooks,
                            albums = albums,
                            artists = artists,
                            playlists = playlists,
                            currentSongId = playback.currentSong?.id,
                            isPlaying = playback.isPlaying,
                            onPlaySongs = { songs, idx -> viewModel.playSongs(songs, idx) },
                            onOpenEbookReader = { book ->
                                viewModel.openEbookInReader(book) { showEbookReader = true }
                            },
                            onOpenEbookPlayer = { book ->
                                viewModel.openEbookInPlayer(book, autoPlay = true) { showEbookPlayer = true }
                            },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onToggleAudiobook = { viewModel.toggleSongAudiobook(it) },
                            onPickCustomCover = { song ->
                                pendingCoverTarget = CoverPickTarget.Song(song)
                                coverPickerLauncher.launch("image/*")
                            },
                            onPlayNext = { viewModel.playNext(it) },
                            onAddToQueue = { viewModel.addToQueue(it) },
                            onAddSongsToPlaylist = { plId, ids -> viewModel.addSongsToPlaylist(plId, ids) },
                            onCreatePlaylist = { name, ids -> viewModel.createPlaylist(name, ids) },
                            onEditSongTags = { s, t, ar, al, g -> viewModel.updateSongTags(s, t, ar, al, g) },
                            modifier = Modifier.padding(innerPadding)
                        )
                    }

                    TopDestination.MORE -> {
                        Box(modifier = Modifier.padding(innerPadding)) {
                            when (activeToolSection) {
                                ToolSection.HUB -> MoreToolsHubScreen(
                                    sleepTimer = sleepTimer,
                                    ambientState = ambientState,
                                    eqEnabled = prefs.eqEnabled,
                                    totalListeningMs = totalListeningMs,
                                    booksFinishedCount = ebooks.count { it.isFinished },
                                    onOpenSection = { activeToolSection = it },
                                    onOpenAmbientSheet = { showAmbientSheet = true },
                                    onOpenCommuteMode = { showCommuteMode = true }
                                )

                                ToolSection.EQUALIZER -> EqualizerToolScreen(
                                    prefs = prefs,
                                    hardware = eqHardware,
                                    onBack = { activeToolSection = ToolSection.HUB },
                                    onSetEnabled = { viewModel.setEqEnabled(it) },
                                    onSelectPreset = { viewModel.selectEqPreset(it) },
                                    onSetBandLevel = { b, lvl -> viewModel.setEqBandLevel(b, lvl) },
                                    onSetBassBoost = { viewModel.setBassBoost(it) },
                                    onSetVirtualizer = { viewModel.setVirtualizer(it) }
                                )

                                ToolSection.SLEEP_TIMER -> SleepTimerToolScreen(
                                    sleepTimer = sleepTimer,
                                    onBack = { activeToolSection = ToolSection.HUB },
                                    onStartMinutes = { viewModel.startSleepTimerMinutes(it) },
                                    onStartEndOfTrack = { viewModel.startSleepTimerEndOfTrack() },
                                    onCancel = { viewModel.cancelSleepTimer() },
                                    onSetFadeOut = { viewModel.setSleepTimerFadeOut(it) }
                                )

                                ToolSection.STATISTICS -> ListeningStatsToolScreen(
                                    totalListeningMs = totalListeningMs,
                                    monthlyGoalMinutes = prefs.monthlyGoalMinutes,
                                    ebooks = ebooks,
                                    dailyMediaStats = dailyMediaStats,
                                    topArtists = topArtists,
                                    topGenres = topGenres,
                                    onUpdateGoalMinutes = { viewModel.setMonthlyGoalMinutes(it) },
                                    onBack = { activeToolSection = ToolSection.HUB }
                                )

                                ToolSection.SETTINGS -> SettingsToolScreen(
                                    prefs = prefs,
                                    onBack = { activeToolSection = ToolSection.HUB },
                                    onSetUserName = { viewModel.setUserName(it) },
                                    onSetGoalMinutes = { viewModel.setMonthlyGoalMinutes(it) },
                                    onSetThemeMode = { viewModel.setThemeMode(it) },
                                    onSetVisualStyle = { viewModel.setVisualStyle(it) },
                                    onSetWidgetThemeStyle = { viewModel.setWidgetThemeStyle(it) },
                                    onSetGapless = { viewModel.setGaplessPlayback(it) },
                                    onSetResumeLast = { viewModel.setResumeLastTrack(it) },
                                    onSetAutoPause = { viewModel.setAutoPauseOnDisconnect(it) },
                                    onSetHideShortClips = { viewModel.setHideShortClips(it) },
                                    onRescan = { viewModel.rescanLibrary() },
                                    onClearHistory = { viewModel.clearListeningHistory() }
                                )
                            }
                        }
                    }
                }
            }

            // Full Audio / Audiobook Player Overlay (Screen 2)
            AnimatedVisibility(
                visible = showFullPlayer,
                enter = slideInVertically { it },
                exit = slideOutVertically { it }
            ) {
                FullPlayerScreen(
                    playback = playback,
                    sleepTimer = sleepTimer,
                    ambientState = ambientState,
                    playlists = playlists,
                    observeLyrics = { song -> viewModel.observeLyricsForSong(song) },
                    observeAudioBookmarks = { songId -> viewModel.observeAudioBookmarks(songId) },
                    onClose = { showFullPlayer = false },
                    onTogglePlayPause = { viewModel.togglePlayPause() },
                    onNext = { viewModel.next() },
                    onPrevious = { viewModel.previous() },
                    onSeekTo = { viewModel.seekTo(it) },
                    onSeekDelta = { viewModel.seekByDeltaMs(it) },
                    onSetSpeed = { viewModel.setPlaybackSpeed(it) },
                    onToggleShuffle = { viewModel.toggleShuffle() },
                    onCycleRepeat = { viewModel.cycleRepeatMode() },
                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                    onToggleAudiobook = { viewModel.toggleSongAudiobook(it) },
                    onPickCustomCover = { song ->
                        pendingCoverTarget = CoverPickTarget.Song(song)
                        coverPickerLauncher.launch("image/*")
                    },
                    onAddAudioBookmark = { sId, pos, lbl -> viewModel.addAudioBookmark(sId, pos, lbl) },
                    onDeleteAudioBookmark = { viewModel.deleteAudioBookmark(it) },
                    onSaveLyrics = { id, raw -> viewModel.saveLyrics(id, raw) },
                    onJumpToQueueIndex = { viewModel.jumpToQueueIndex(it) },
                    onMoveQueueItem = { f, t -> viewModel.moveQueueItem(f, t) },
                    onRemoveQueueItem = { viewModel.removeQueueItem(it) },
                    onAddSongsToPlaylist = { plId, ids -> viewModel.addSongsToPlaylist(plId, ids) },
                    onCreatePlaylist = { name, ids -> viewModel.createPlaylist(name, ids) },
                    onEditSongTags = { s, t, ar, al, g -> viewModel.updateSongTags(s, t, ar, al, g) },
                    onOpenEqualizer = {
                        showFullPlayer = false
                        activeToolSection = ToolSection.EQUALIZER
                        currentDestination = TopDestination.MORE
                    },
                    onOpenSleepTimer = {
                        showFullPlayer = false
                        activeToolSection = ToolSection.SLEEP_TIMER
                        currentDestination = TopDestination.MORE
                    },
                    onStartSleepTimerMinutes = { viewModel.startSleepTimerMinutes(it) },
                    onStartSleepTimerEndOfTrack = { viewModel.startSleepTimerEndOfTrack() },
                    onCancelSleepTimer = { viewModel.cancelSleepTimer() },
                    onSetSleepTimerFadeOut = { viewModel.setSleepTimerFadeOut(it) },
                    onOpenAmbientSheet = { showAmbientSheet = true },
                    onOpenCommuteMode = { showCommuteMode = true },
                    onRefreshOutputDevice = { viewModel.refreshOutputDevice() }
                )
            }

            // eBook Reader Overlay (Screen 3)
            AnimatedVisibility(
                visible = showEbookReader && activeReaderBook != null,
                enter = slideInVertically { it },
                exit = slideOutVertically { it }
            ) {
                activeReaderBook?.let { readerBook ->
                    EbookReaderScreen(
                        book = readerBook,
                        document = activeReaderDocument,
                        isLoading = isLoadingBook,
                        prefs = prefs,
                        ttsState = ebookPlayerState,
                        observeBookmarks = { viewModel.observeEbookBookmarks(it) },
                        observeHighlights = { viewModel.observeEbookHighlights(it) },
                        loadPdfPage = { b, p -> viewModel.loadPdfPage(b, p) },
                        loadCbzPage = { b, e -> viewModel.loadCbzPage(b, e) },
                        onClose = { showEbookReader = false },
                        onUpdatePosition = { ch, sen, pg, fin ->
                            viewModel.updateReaderPosition(readerBook.id, ch, sen, pg, fin)
                        },
                        onLogReadingMs = { ms -> viewModel.logReadingSession(readerBook, ms) },
                        onToggleReaderTts = { ch, sen ->
                            viewModel.toggleOrStartReaderTts(readerBook, ch, sen)
                        },
                        onReaderTtsBack15 = { viewModel.skipEbookTtsBack15() },
                        onReaderTtsForward30 = { viewModel.skipEbookTtsForward30() },
                        onOpenListenMode = { ch, sen ->
                            showEbookReader = false
                            viewModel.openEbookInPlayer(readerBook, ch, sen, autoPlay = true) {
                                showEbookPlayer = true
                            }
                        },
                        onAddBookmark = { ch, title, pg, sen, snip ->
                            viewModel.addEbookBookmark(readerBook.id, ch, title, pg, sen, snip)
                        },
                        onDeleteBookmark = { viewModel.deleteEbookBookmark(it) },
                        onAddHighlight = { ch, sen, quote, note, color ->
                            viewModel.addEbookHighlight(readerBook.id, ch, sen, quote, note, color)
                        },
                        onDeleteHighlight = { viewModel.deleteEbookHighlight(it) },
                        onSetReaderTheme = { viewModel.setReaderTheme(it) },
                        onSetReaderFont = { viewModel.setReaderFont(it) },
                        onSetReaderFontSize = { viewModel.setReaderFontSize(it) },
                        onSetReaderLineHeight = { viewModel.setReaderLineHeight(it) },
                        onSetReaderBrightness = { viewModel.setReaderBrightness(it) },
                        onNotifyMessage = { viewModel.postMessage(it) }
                    )
                }
            }

            // eBook TTS Player Overlay (Screen 4)
            AnimatedVisibility(
                visible = showEbookPlayer,
                enter = slideInVertically { it },
                exit = slideOutVertically { it }
            ) {
                EbookPlayerScreen(
                    state = ebookPlayerState,
                    ambientState = ambientState,
                    sleepTimer = sleepTimer,
                    onClose = { showEbookPlayer = false },
                    onSwitchToRead = {
                        viewModel.syncActiveReaderFromTtsPlayer()
                        showEbookPlayer = false
                        showEbookReader = true
                    },
                    onTogglePlayPause = { viewModel.toggleEbookTtsPlayPause() },
                    onSkipBack15 = { viewModel.skipEbookTtsBack15() },
                    onSkipForward30 = { viewModel.skipEbookTtsForward30() },
                    onSeekSentence = { viewModel.seekEbookTtsSentence(it) },
                    onSelectChapter = { viewModel.selectEbookTtsChapter(it) },
                    onSetSpeed = { viewModel.setTtsSpeed(it) },
                    onSetPitch = { viewModel.setTtsPitch(it) },
                    onSelectVoice = { viewModel.setTtsVoice(it) },
                    onSetAmbientSound = { viewModel.setAmbientSound(it) },
                    onSetAmbientVolume = { viewModel.setAmbientVolume(it) },
                    onOpenSleepTimer = {
                        showEbookPlayer = false
                        activeToolSection = ToolSection.SLEEP_TIMER
                        currentDestination = TopDestination.MORE
                    },
                    onStartSleepTimerMinutes = { viewModel.startSleepTimerMinutes(it) },
                    onStartSleepTimerEndOfTrack = { viewModel.startSleepTimerEndOfTrack() },
                    onCancelSleepTimer = { viewModel.cancelSleepTimer() },
                    onSetSleepTimerFadeOut = { viewModel.setSleepTimerFadeOut(it) }
                )
            }

            // Commute / Focus Cockpit Overlay
            AnimatedVisibility(
                visible = showCommuteMode,
                enter = slideInVertically { it },
                exit = slideOutVertically { it }
            ) {
                CommuteModeScreen(
                    playback = playback,
                    ebookPlayerState = ebookPlayerState,
                    ambientState = ambientState,
                    onClose = { showCommuteMode = false },
                    onToggleAudioPlayPause = { viewModel.togglePlayPause() },
                    onAudioNext = { viewModel.next() },
                    onAudioPrev = { viewModel.previous() },
                    onAudioSeekDelta = { viewModel.seekByDeltaMs(it) },
                    onSetAudioSpeed = { viewModel.setPlaybackSpeed(it) },
                    onToggleEbookPlayPause = { viewModel.toggleEbookTtsPlayPause() },
                    onEbookBack15 = { viewModel.skipEbookTtsBack15() },
                    onEbookForward30 = { viewModel.skipEbookTtsForward30() },
                    onSetTtsSpeed = { viewModel.setTtsSpeed(it) },
                    onCycleAmbientSound = {
                        val all = AmbientSoundType.entries
                        val nextIdx = (all.indexOf(ambientState.type) + 1) % all.size
                        viewModel.setAmbientSound(all[nextIdx])
                    }
                )
            }

            if (showAmbientSheet) {
                AmbientMixerModalSheet(
                    ambientState = ambientState,
                    onSelectSound = { viewModel.setAmbientSound(it) },
                    onSetVolume = { viewModel.setAmbientVolume(it) },
                    onDismiss = { showAmbientSheet = false }
                )
            }

            AnimatedVisibility(
                visible = showLaunchIntro,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                SpiderLaunchIntroOverlay(
                    onFinished = { showLaunchIntro = false }
                )
            }
        }
    }
}
