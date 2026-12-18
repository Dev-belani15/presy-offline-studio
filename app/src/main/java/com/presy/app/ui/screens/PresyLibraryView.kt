package com.presy.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.presy.app.data.AlbumSummary
import com.presy.app.data.ArtistSummary
import com.presy.app.data.DurationFilter
import com.presy.app.data.EbookEntity
import com.presy.app.data.PlaylistWithCount
import com.presy.app.data.SmartTrackFilter
import com.presy.app.data.SongEntity
import com.presy.app.data.SongSortOrder
import com.presy.app.data.WatchedFolderEntity
import com.presy.app.ui.components.AddToPlaylistDialog
import com.presy.app.ui.components.AlbumArtworkBox
import com.presy.app.ui.components.BatchEditTagsDialog
import com.presy.app.ui.components.BentoCard
import com.presy.app.ui.components.CreatePlaylistDialog
import com.presy.app.ui.components.EditTagsDialog
import com.presy.app.ui.components.SongInfoDialog
import com.presy.app.ui.components.SongRowItem
import com.presy.app.ui.components.SpiderComicBackground
import com.presy.app.ui.theme.LocalPresyTokens
import com.presy.app.utils.TimeFormatters
import kotlinx.coroutines.flow.Flow

private val LIBRARY_TABS = listOf("Songs", "Albums", "Artists", "Playlists", "Folders", "Favourites", "eBooks", "Audiobooks")

@Composable
fun LibraryBrowserScreen(
    selectedTabIndex: Int,
    onSelectTab: (Int) -> Unit,
    visibleSongs: List<SongEntity>,
    musicTracks: List<SongEntity>,
    audiobooks: List<SongEntity>,
    ebooks: List<EbookEntity>,
    rawAllSongs: List<SongEntity>,
    favorites: List<SongEntity>,
    albums: List<AlbumSummary>,
    artists: List<ArtistSummary>,
    playlists: List<PlaylistWithCount>,
    watchedFolders: List<WatchedFolderEntity>,
    excludedFolders: Set<String>,
    currentSongId: Long?,
    isPlaying: Boolean,
    sortOrder: SongSortOrder,
    onChangeSortOrder: (SongSortOrder) -> Unit,
    sortAndFilter: (List<SongEntity>, String, SongSortOrder, DurationFilter, SmartTrackFilter) -> List<SongEntity>,
    observePlaylistSongs: (Long) -> Flow<List<SongEntity>>,
    onPlaySongs: (List<SongEntity>, Int) -> Unit,
    onShufflePlay: (List<SongEntity>) -> Unit,
    onToggleFavorite: (SongEntity) -> Unit,
    onToggleAudiobook: (SongEntity) -> Unit,
    onPickSongCustomCover: (SongEntity) -> Unit,
    onPickAlbumCustomCover: (String) -> Unit,
    onPlayNext: (SongEntity) -> Unit,
    onAddToQueue: (List<SongEntity>) -> Unit,
    onCreatePlaylist: (String, List<Long>) -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onAddSongsToPlaylist: (Long, List<Long>) -> Unit,
    onRemoveSongFromPlaylist: (Long, Long) -> Unit,
    onMovePlaylistSong: (Long, Int, Int) -> Unit,
    onEditSongTags: (SongEntity, String, String, String, String) -> Unit,
    onBatchEditSongTags: (List<Long>, String?, String?, String?) -> Unit,
    onToggleExcludeFolder: (String) -> Unit,
    onLaunchFolderPicker: () -> Unit,
    onRemoveSafFolder: (String) -> Unit,
    onImportEbook: () -> Unit,
    onOpenEbookReader: (EbookEntity) -> Unit,
    onOpenEbookPlayer: (EbookEntity) -> Unit,
    onToggleEbookFavorite: (EbookEntity) -> Unit,
    onMarkEbookFinished: (EbookEntity, Boolean) -> Unit,
    onUpdateEbookMetadata: (EbookEntity, String, String, String) -> Unit,
    onPickEbookCustomCover: (EbookEntity) -> Unit,
    onDeleteEbook: (EbookEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalPresyTokens.current
    var searchFilter by remember { mutableStateOf("") }
    var durationFilter by remember { mutableStateOf(DurationFilter.ALL) }
    var smartFilter by remember { mutableStateOf(SmartTrackFilter.ALL) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    var selectedAlbum by remember { mutableStateOf<String?>(null) }
    var selectedArtist by remember { mutableStateOf<String?>(null) }
    var selectedPlaylist by remember { mutableStateOf<PlaylistWithCount?>(null) }
    var selectedFolder by remember { mutableStateOf<String?>(null) }

    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    var showBatchEditDialog by remember { mutableStateOf(false) }

    var showCreatePlaylist by remember { mutableStateOf(false) }
    var playlistTargetSongs by remember { mutableStateOf<List<Long>?>(null) }
    var editTagTarget by remember { mutableStateOf<SongEntity?>(null) }
    var infoTarget by remember { mutableStateOf<SongEntity?>(null) }
    var renamePlaylistTarget by remember { mutableStateOf<PlaylistWithCount?>(null) }
    var editBookTarget by remember { mutableStateOf<EbookEntity?>(null) }

    BackHandler(
        enabled = selectionMode || selectedAlbum != null || selectedArtist != null || selectedPlaylist != null || selectedFolder != null
    ) {
        when {
            selectionMode -> {
                selectionMode = false
                selectedIds = emptySet()
            }
            selectedAlbum != null -> selectedAlbum = null
            selectedArtist != null -> selectedArtist = null
            selectedPlaylist != null -> selectedPlaylist = null
            selectedFolder != null -> selectedFolder = null
        }
    }

    SpiderComicBackground(modifier = modifier) {
        Column(modifier = Modifier.fillMaxSize()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(LIBRARY_TABS) { index, label ->
                    val selected = selectedTabIndex == index
                    val activeColor = when (index) {
                        6 -> tokens.cyan
                        7 -> tokens.yellow
                        else -> tokens.coral
                    }
                    val activeText = if (index == 7) Color(0xFF111319) else Color.White
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) activeColor else tokens.card,
                        border = BorderStroke(if (selected) 2.dp else 1.dp, tokens.borderColor),
                        onClick = {
                            selectedAlbum = null
                            selectedArtist = null
                            selectedPlaylist = null
                            selectedFolder = null
                            selectionMode = false
                            selectedIds = emptySet()
                            onSelectTab(index)
                        }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Black,
                            color = if (selected) activeText else tokens.textPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            if (selectionMode) {
                Surface(
                    color = tokens.yellow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(2.dp, tokens.borderColor)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "${selectedIds.size} selected",
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF141414)
                        )
                        Row {
                            IconButton(onClick = {
                                val chosen = sortAndFilter(
                                    visibleSongs.filter { it.id in selectedIds },
                                    "",
                                    sortOrder,
                                    DurationFilter.ALL,
                                    SmartTrackFilter.ALL
                                )
                                if (chosen.isNotEmpty()) onPlaySongs(chosen, 0)
                                selectionMode = false
                                selectedIds = emptySet()
                            }) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play selected", tint = Color(0xFF141414))
                            }
                            IconButton(onClick = {
                                val chosen = sortAndFilter(
                                    visibleSongs.filter { it.id in selectedIds },
                                    "",
                                    sortOrder,
                                    DurationFilter.ALL,
                                    SmartTrackFilter.ALL
                                )
                                onAddToQueue(chosen)
                                selectionMode = false
                                selectedIds = emptySet()
                            }) {
                                Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = "Queue selected", tint = Color(0xFF141414))
                            }
                            IconButton(onClick = { showBatchEditDialog = true }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Batch edit tags", tint = Color(0xFF141414))
                            }
                            IconButton(onClick = {
                                playlistTargetSongs = selectedIds.toList()
                            }) {
                                Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = "Add to playlist", tint = Color(0xFF141414))
                            }
                            IconButton(onClick = {
                                selectionMode = false
                                selectedIds = emptySet()
                            }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Cancel selection", tint = Color(0xFF141414))
                            }
                        }
                    }
                }
            }

            when {
                selectedAlbum != null -> {
                    val albumName = selectedAlbum.orEmpty()
                    val albumTracks = musicTracks.filter { it.album == albumName }
                        .sortedWith(
                            compareBy<SongEntity> { it.discNumber }
                                .thenBy { it.trackNumber }
                                .thenBy { it.title.lowercase() }
                        )
                    DetailTracksPane(
                        title = albumName,
                        subtitle = "${albumTracks.size} tracks • ${albumTracks.firstOrNull()?.artist ?: ""}",
                        songs = albumTracks,
                        currentSongId = currentSongId,
                        isPlaying = isPlaying,
                        onBack = { selectedAlbum = null },
                        onPlayAll = { onPlaySongs(albumTracks, 0) },
                        onShuffle = { onShufflePlay(albumTracks) },
                        onPickAlbumCover = { onPickAlbumCustomCover(albumName) },
                        onPlayAt = { idx -> onPlaySongs(albumTracks, idx) },
                        onToggleFavorite = onToggleFavorite,
                        onPlayNext = onPlayNext,
                        onAddToQueue = { onAddToQueue(listOf(it)) },
                        onAddToPlaylist = { playlistTargetSongs = listOf(it.id) },
                        onEditTags = { editTagTarget = it },
                        onPickCustomCover = onPickSongCustomCover,
                        onToggleAudiobook = onToggleAudiobook,
                        onShowInfo = { infoTarget = it }
                    )
                }

                selectedArtist != null -> {
                    val artistTracks = musicTracks.filter { it.artist == selectedArtist }
                        .sortedBy { it.title.lowercase() }
                    DetailTracksPane(
                        title = selectedArtist.orEmpty(),
                        subtitle = "${artistTracks.size} tracks",
                        songs = artistTracks,
                        currentSongId = currentSongId,
                        isPlaying = isPlaying,
                        onBack = { selectedArtist = null },
                        onPlayAll = { onPlaySongs(artistTracks, 0) },
                        onShuffle = { onShufflePlay(artistTracks) },
                        onPickAlbumCover = null,
                        onPlayAt = { idx -> onPlaySongs(artistTracks, idx) },
                        onToggleFavorite = onToggleFavorite,
                        onPlayNext = onPlayNext,
                        onAddToQueue = { onAddToQueue(listOf(it)) },
                        onAddToPlaylist = { playlistTargetSongs = listOf(it.id) },
                        onEditTags = { editTagTarget = it },
                        onPickCustomCover = onPickSongCustomCover,
                        onToggleAudiobook = onToggleAudiobook,
                        onShowInfo = { infoTarget = it }
                    )
                }

                selectedPlaylist != null -> {
                    val pl = selectedPlaylist!!
                    val plSongs by observePlaylistSongs(pl.id).collectAsState(initial = emptyList())
                    PlaylistDetailPane(
                        playlist = pl,
                        songs = plSongs,
                        currentSongId = currentSongId,
                        isPlaying = isPlaying,
                        onBack = { selectedPlaylist = null },
                        onPlayAll = { onPlaySongs(plSongs, 0) },
                        onShuffle = { onShufflePlay(plSongs) },
                        onPlayAt = { idx -> onPlaySongs(plSongs, idx) },
                        onMoveUp = { idx -> if (idx > 0) onMovePlaylistSong(pl.id, idx, idx - 1) },
                        onMoveDown = { idx -> if (idx < plSongs.lastIndex) onMovePlaylistSong(pl.id, idx, idx + 1) },
                        onRemoveTrack = { songId -> onRemoveSongFromPlaylist(pl.id, songId) }
                    )
                }

                selectedFolder != null -> {
                    val folderPath = selectedFolder.orEmpty()
                    val folderTracks = rawAllSongs.filter { it.folderPath == folderPath }
                        .sortedBy { it.title.lowercase() }
                    DetailTracksPane(
                        title = folderPath.substringAfterLast('/', folderPath).ifBlank { folderPath },
                        subtitle = "${folderTracks.size} tracks • $folderPath",
                        songs = folderTracks,
                        currentSongId = currentSongId,
                        isPlaying = isPlaying,
                        onBack = { selectedFolder = null },
                        onPlayAll = { onPlaySongs(folderTracks, 0) },
                        onShuffle = { onShufflePlay(folderTracks) },
                        onPickAlbumCover = null,
                        onPlayAt = { idx -> onPlaySongs(folderTracks, idx) },
                        onToggleFavorite = onToggleFavorite,
                        onPlayNext = onPlayNext,
                        onAddToQueue = { onAddToQueue(listOf(it)) },
                        onAddToPlaylist = { playlistTargetSongs = listOf(it.id) },
                        onEditTags = { editTagTarget = it },
                        onPickCustomCover = onPickSongCustomCover,
                        onToggleAudiobook = onToggleAudiobook,
                        onShowInfo = { infoTarget = it }
                    )
                }

                selectedTabIndex == 0 || selectedTabIndex == 5 || selectedTabIndex == 7 -> {
                    val baseList = when (selectedTabIndex) {
                        5 -> favorites
                        7 -> audiobooks
                        else -> musicTracks
                    }
                    val activeSmartFilter = if (selectedTabIndex == 5 && smartFilter == SmartTrackFilter.FAVORITES) {
                        SmartTrackFilter.ALL
                    } else {
                        smartFilter
                    }
                    val displayed = remember(baseList, searchFilter, sortOrder, durationFilter, activeSmartFilter) {
                        sortAndFilter(baseList, searchFilter, sortOrder, durationFilter, activeSmartFilter)
                    }

                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = searchFilter,
                                onValueChange = { searchFilter = it },
                                placeholder = {
                                    Text(
                                        when (selectedTabIndex) {
                                            5 -> "Filter favourites..."
                                            7 -> "Filter audiobooks..."
                                            else -> "Filter songs..."
                                        }
                                    )
                                },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            Box {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = tokens.card,
                                    border = BorderStroke(1.5.dp, tokens.borderColor),
                                    onClick = { sortMenuExpanded = true }
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.Sort,
                                        contentDescription = "Sort",
                                        modifier = Modifier.padding(12.dp),
                                        tint = tokens.textPrimary
                                    )
                                }
                                DropdownMenu(
                                    expanded = sortMenuExpanded,
                                    onDismissRequest = { sortMenuExpanded = false }
                                ) {
                                    SongSortOrder.entries.forEach { order ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    order.label,
                                                    fontWeight = if (order == sortOrder) FontWeight.Black else FontWeight.Normal
                                                )
                                            },
                                            onClick = {
                                                sortMenuExpanded = false
                                                onChangeSortOrder(order)
                                            }
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = tokens.yellow,
                                border = BorderStroke(1.5.dp, tokens.borderColor),
                                onClick = { onShufflePlay(displayed) }
                            ) {
                                Icon(
                                    Icons.Rounded.Shuffle,
                                    contentDescription = "Shuffle",
                                    modifier = Modifier.padding(12.dp),
                                    tint = Color(0xFF141414)
                                )
                            }
                        }

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val smartOptions = if (selectedTabIndex == 5) {
                                SmartTrackFilter.entries.filter { it != SmartTrackFilter.FAVORITES }
                            } else {
                                SmartTrackFilter.entries
                            }
                            items(smartOptions) { sFilter ->
                                FilterChip(
                                    selected = activeSmartFilter == sFilter,
                                    onClick = { smartFilter = sFilter },
                                    label = { Text(sFilter.label, fontWeight = if (activeSmartFilter == sFilter) FontWeight.Black else FontWeight.Medium) }
                                )
                            }
                            items(DurationFilter.entries.filter { it != DurationFilter.ALL }) { dFilter ->
                                FilterChip(
                                    selected = durationFilter == dFilter,
                                    onClick = {
                                        durationFilter = if (durationFilter == dFilter) DurationFilter.ALL else dFilter
                                    },
                                    label = { Text(dFilter.label) }
                                )
                            }
                        }

                        if (displayed.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = when (selectedTabIndex) {
                                        5 -> "Tap the heart on any song to save it here."
                                        7 -> "No audiobooks found. Place M4B/MP3 books in an Audiobook folder or tap menu -> Mark as Audiobook."
                                        else -> "No matching tracks."
                                    },
                                    color = tokens.textSecondary,
                                    modifier = Modifier.padding(horizontal = 24.dp)
                                )
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                itemsIndexed(
                                    items = displayed,
                                    key = { _, s -> s.id },
                                    contentType = { _, _ -> "song_row" }
                                ) { idx, song ->
                                    val isSel = song.id in selectedIds
                                    val isCurrentRow = song.id == currentSongId
                                    SongRowItem(
                                        song = song,
                                        isCurrent = isCurrentRow,
                                        isPlaying = isPlaying && isCurrentRow,
                                        selectionMode = selectionMode,
                                        isSelected = isSel,
                                        onClick = {
                                            if (selectionMode) {
                                                selectedIds = if (isSel) selectedIds - song.id else selectedIds + song.id
                                                if (selectedIds.isEmpty()) selectionMode = false
                                            } else {
                                                onPlaySongs(displayed, idx)
                                            }
                                        },
                                        onLongClick = {
                                            selectionMode = true
                                            selectedIds = selectedIds + song.id
                                        },
                                        onToggleFavorite = { onToggleFavorite(song) },
                                        onPlayNext = { onPlayNext(song) },
                                        onAddToQueue = { onAddToQueue(listOf(song)) },
                                        onAddToPlaylist = { playlistTargetSongs = listOf(song.id) },
                                        onEditTags = { editTagTarget = song },
                                        onShowInfo = { infoTarget = song },
                                        onPickCustomCover = { onPickSongCustomCover(song) },
                                        onToggleAudiobook = { onToggleAudiobook(song) }
                                    )
                                }
                            }
                        }
                    }
                }

                selectedTabIndex == 1 -> {
                    if (albums.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No albums indexed yet.", color = tokens.textSecondary)
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 120.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(albums, key = { it.album }) { album ->
                                BentoCard(
                                    backgroundColor = tokens.card,
                                    accentColor = tokens.cyan,
                                    onClick = { selectedAlbum = album.album }
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        AlbumArtworkBox(
                                            albumArtUri = album.albumArtUri,
                                            contentUri = album.sampleContentUri,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(130.dp),
                                            cornerRadius = 10.dp
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            album.album,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${album.artist} • ${album.songCount} tracks",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                selectedTabIndex == 2 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(artists, key = { it.artist }) { artist ->
                            BentoCard(
                                backgroundColor = tokens.card,
                                accentColor = tokens.yellow,
                                onClick = { selectedArtist = artist.artist }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AlbumArtworkBox(
                                        albumArtUri = artist.albumArtUri,
                                        contentUri = artist.sampleContentUri,
                                        modifier = Modifier.size(50.dp),
                                        cornerRadius = 25.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(artist.artist, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${artist.songCount} tracks • ${artist.albumCount} albums",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                selectedTabIndex == 3 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Button(
                                onClick = { showCreatePlaylist = true },
                                colors = ButtonDefaults.buttonColors(containerColor = tokens.coral),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Create New Playlist", fontWeight = FontWeight.Black)
                            }
                        }
                        items(playlists, key = { it.id }) { pl ->
                            var plMenu by remember { mutableStateOf(false) }
                            BentoCard(
                                backgroundColor = tokens.card,
                                accentColor = tokens.mint,
                                onClick = { selectedPlaylist = pl }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pl.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                        Text("${pl.songCount} tracks", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                                    }
                                    Box {
                                        IconButton(onClick = { plMenu = true }) {
                                            Icon(Icons.Rounded.MoreVert, contentDescription = "Playlist menu")
                                        }
                                        DropdownMenu(expanded = plMenu, onDismissRequest = { plMenu = false }) {
                                            DropdownMenuItem(
                                                text = { Text("Rename") },
                                                leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                                onClick = { plMenu = false; renamePlaylistTarget = pl }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Delete") },
                                                leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                                                onClick = { plMenu = false; onDeletePlaylist(pl.id) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                selectedTabIndex == 4 -> {
                    val folderMap = remember(rawAllSongs) {
                        rawAllSongs.groupBy { it.folderPath }.entries.sortedBy { it.key.lowercase() }
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Button(
                                onClick = onLaunchFolderPicker,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = tokens.cyan,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.CreateNewFolder, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Custom Folder (SAF)", fontWeight = FontWeight.Black)
                            }
                        }

                        if (watchedFolders.isNotEmpty()) {
                            item {
                                Text("Custom SAF Folders", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                            }
                            items(watchedFolders, key = { it.treeUri }) { wf ->
                                BentoCard(backgroundColor = tokens.card, accentColor = tokens.cyan) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(wf.displayName, fontWeight = FontWeight.Bold)
                                            Text("Granted SAF tree", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                                        }
                                        IconButton(onClick = { onRemoveSafFolder(wf.treeUri) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Remove SAF folder", tint = tokens.coral)
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Text("Scanned Folders (Tap to Browse • Switch to Exclude)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                        }

                        items(folderMap, key = { it.key }) { (folder, folderSongs) ->
                            val isIncluded = folder !in excludedFolders
                            val totalFolderMs = folderSongs.sumOf { it.durationMs }
                            BentoCard(
                                backgroundColor = tokens.card,
                                accentColor = if (isIncluded) tokens.yellow else tokens.borderColor,
                                onClick = { selectedFolder = folder }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Folder, contentDescription = null, tint = tokens.yellow)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            folder.substringAfterLast('/', folder).ifBlank { folder },
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${folderSongs.size} tracks • ${TimeFormatters.formatListeningTime(totalFolderMs)} • $folder",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Switch(
                                        checked = isIncluded,
                                        onCheckedChange = { onToggleExcludeFolder(folder) }
                                    )
                                }
                            }
                        }
                    }
                }

                selectedTabIndex == 6 -> {
                    EbooksTabPane(
                        ebooks = ebooks,
                        onImportEbook = onImportEbook,
                        onOpenReader = onOpenEbookReader,
                        onOpenPlayer = onOpenEbookPlayer,
                        onToggleFavorite = onToggleEbookFavorite,
                        onMarkFinished = onMarkEbookFinished,
                        onEditDetails = { editBookTarget = it },
                        onPickCover = onPickEbookCustomCover,
                        onDelete = onDeleteEbook
                    )
                }
            }
        }
    }

    if (showCreatePlaylist) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylist = false },
            onCreate = { name -> onCreatePlaylist(name, emptyList()) }
        )
    }

    if (showBatchEditDialog) {
        BatchEditTagsDialog(
            selectedCount = selectedIds.size,
            onDismiss = { showBatchEditDialog = false },
            onSave = { ar, al, g ->
                onBatchEditSongTags(selectedIds.toList(), ar, al, g)
                selectionMode = false
                selectedIds = emptySet()
            }
        )
    }

    playlistTargetSongs?.let { ids ->
        AddToPlaylistDialog(
            playlists = playlists,
            onDismiss = { playlistTargetSongs = null },
            onSelectPlaylist = { plId -> onAddSongsToPlaylist(plId, ids) },
            onCreateAndAdd = { name -> onCreatePlaylist(name, ids) }
        )
    }

    editTagTarget?.let { song ->
        EditTagsDialog(
            song = song,
            onDismiss = { editTagTarget = null },
            onSave = { t, ar, al, g -> onEditSongTags(song, t, ar, al, g) }
        )
    }

    infoTarget?.let { song ->
        SongInfoDialog(song = song, onDismiss = { infoTarget = null })
    }

    editBookTarget?.let { book ->
        EditEbookMetadataDialog(
            book = book,
            onDismiss = { editBookTarget = null },
            onSave = { title, author, genre ->
                onUpdateEbookMetadata(book, title, author, genre)
            }
        )
    }

    renamePlaylistTarget?.let { pl ->
        var newName by remember(pl) { mutableStateOf(pl.name) }
        AlertDialog(
            onDismissRequest = { renamePlaylistTarget = null },
            title = { Text("Rename Playlist") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenamePlaylist(pl.id, newName)
                    renamePlaylistTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamePlaylistTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun EbooksTabPane(
    ebooks: List<EbookEntity>,
    onImportEbook: () -> Unit,
    onOpenReader: (EbookEntity) -> Unit,
    onOpenPlayer: (EbookEntity) -> Unit,
    onToggleFavorite: (EbookEntity) -> Unit,
    onMarkFinished: (EbookEntity, Boolean) -> Unit,
    onEditDetails: (EbookEntity) -> Unit,
    onPickCover: (EbookEntity) -> Unit,
    onDelete: (EbookEntity) -> Unit
) {
    val tokens = LocalPresyTokens.current
    var filterMode by remember { mutableIntStateOf(0) } // 0 All, 1 Reading, 2 Finished

    val filtered = remember(ebooks, filterMode) {
        when (filterMode) {
            1 -> ebooks.filter { !it.isFinished }
            2 -> ebooks.filter { it.isFinished }
            else -> ebooks
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onImportEbook,
                colors = ButtonDefaults.buttonColors(containerColor = tokens.cyan, contentColor = Color.White),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Import eBook (EPUB/PDF/TXT/CBZ)", fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(selected = filterMode == 0, onClick = { filterMode = 0 }, label = { Text("All (${ebooks.size})") })
            FilterChip(selected = filterMode == 1, onClick = { filterMode = 1 }, label = { Text("Reading") })
            FilterChip(selected = filterMode == 2, onClick = { filterMode = 2 }, label = { Text("Finished") })
        }

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = "Tap Import eBook above to add offline EPUB, PDF, TXT, or CBZ comic books.",
                    color = tokens.textSecondary
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { book ->
                    var menuOpen by remember { mutableStateOf(false) }
                    BentoCard(
                        backgroundColor = tokens.card,
                        accentColor = if (book.isFinished) tokens.yellow else tokens.cyan,
                        onClick = { onOpenReader(book) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AlbumArtworkBox(
                                albumArtUri = book.effectiveCoverModel,
                                modifier = Modifier.size(width = 62.dp, height = 86.dp),
                                cornerRadius = 10.dp,
                                useBrandFallback = book.effectiveCoverModel.isBlank()
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = tokens.cyan.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = book.format,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.cyan,
                                            fontWeight = FontWeight.Black,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (book.isFinished) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Finished", tint = tokens.mint, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Text(book.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${book.author} • ${book.genre}", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                LinearProgressIndicator(
                                    progress = { book.progressFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = tokens.cyan,
                                    trackColor = tokens.elevatedCard
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = tokens.cyan,
                                        onClick = { onOpenReader(book) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                            Text("Read", style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Black)
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = tokens.coral,
                                        onClick = { onOpenPlayer(book) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Rounded.Headphones, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                            Text("Listen", style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Black)
                                        }
                                    }
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                IconButton(onClick = { onToggleFavorite(book) }) {
                                    Icon(
                                        imageVector = if (book.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = "Favorite book",
                                        tint = if (book.isFavorite) tokens.coral else tokens.textSecondary
                                    )
                                }
                                Box {
                                    IconButton(onClick = { menuOpen = true }) {
                                        Icon(Icons.Rounded.MoreVert, contentDescription = "Book options")
                                    }
                                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                        DropdownMenuItem(
                                            text = { Text(if (book.isFinished) "Mark as Reading" else "Mark Finished") },
                                            onClick = { menuOpen = false; onMarkFinished(book, !book.isFinished) }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Edit Details") },
                                            onClick = { menuOpen = false; onEditDetails(book) }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Pick Custom Cover") },
                                            onClick = { menuOpen = false; onPickCover(book) }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Remove Book") },
                                            onClick = { menuOpen = false; onDelete(book) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditEbookMetadataDialog(
    book: EbookEntity,
    onDismiss: () -> Unit,
    onSave: (title: String, author: String, genre: String) -> Unit
) {
    var title by remember { mutableStateOf(book.title) }
    var author by remember { mutableStateOf(book.author) }
    var genre by remember { mutableStateOf(book.genre) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Book Details") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(value = author, onValueChange = { author = it }, label = { Text("Author") }, singleLine = true)
                OutlinedTextField(value = genre, onValueChange = { genre = it }, label = { Text("Genre") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(title, author, genre)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = LocalPresyTokens.current.cyan)
            ) { Text("Save") }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun DetailTracksPane(
    title: String,
    subtitle: String,
    songs: List<SongEntity>,
    currentSongId: Long?,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onPickAlbumCover: (() -> Unit)?,
    onPlayAt: (Int) -> Unit,
    onToggleFavorite: (SongEntity) -> Unit,
    onPlayNext: (SongEntity) -> Unit,
    onAddToQueue: (SongEntity) -> Unit,
    onAddToPlaylist: (SongEntity) -> Unit,
    onEditTags: (SongEntity) -> Unit,
    onPickCustomCover: (SongEntity) -> Unit,
    onToggleAudiobook: (SongEntity) -> Unit,
    onShowInfo: (SongEntity) -> Unit
) {
    val tokens = LocalPresyTokens.current
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
            }
            if (onPickAlbumCover != null) {
                IconButton(onClick = onPickAlbumCover) {
                    Icon(Icons.Rounded.Image, contentDescription = "Pick album cover", tint = tokens.yellow)
                }
            }
            IconButton(onClick = onPlayAll) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play all", tint = tokens.coral)
            }
            IconButton(onClick = onShuffle) {
                Icon(Icons.Rounded.Shuffle, contentDescription = "Shuffle", tint = tokens.cyan)
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(
                items = songs,
                key = { _, s -> s.id },
                contentType = { _, _ -> "song_row" }
            ) { idx, song ->
                SongRowItem(
                    song = song,
                    isCurrent = song.id == currentSongId,
                    isPlaying = isPlaying,
                    onClick = { onPlayAt(idx) },
                    onToggleFavorite = { onToggleFavorite(song) },
                    onPlayNext = { onPlayNext(song) },
                    onAddToQueue = { onAddToQueue(song) },
                    onAddToPlaylist = { onAddToPlaylist(song) },
                    onEditTags = { onEditTags(song) },
                    onShowInfo = { onShowInfo(song) },
                    onPickCustomCover = { onPickCustomCover(song) },
                    onToggleAudiobook = { onToggleAudiobook(song) }
                )
            }
        }
    }
}

@Composable
private fun PlaylistDetailPane(
    playlist: PlaylistWithCount,
    songs: List<SongEntity>,
    currentSongId: Long?,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onPlayAt: (Int) -> Unit,
    onMoveUp: (Int) -> Unit,
    onMoveDown: (Int) -> Unit,
    onRemoveTrack: (Long) -> Unit
) {
    val tokens = LocalPresyTokens.current
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(playlist.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                Text("${songs.size} tracks", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
            }
            IconButton(onClick = onPlayAll) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play playlist", tint = tokens.coral)
            }
            IconButton(onClick = onShuffle) {
                Icon(Icons.Rounded.Shuffle, contentDescription = "Shuffle playlist", tint = tokens.cyan)
            }
        }

        if (songs.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("This playlist is empty. Add songs from the Songs tab.", color = tokens.textSecondary)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(
                items = songs,
                key = { _, s -> s.id },
                contentType = { _, _ -> "song_row" }
            ) { idx, song ->
                    val isCurr = song.id == currentSongId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isCurr) tokens.coral.copy(alpha = 0.14f) else tokens.card)
                            .border(BorderStroke(1.dp, tokens.borderColor.copy(alpha = 0.4f)), RoundedCornerShape(14.dp))
                            .clickable { onPlayAt(idx) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AlbumArtworkBox(
                            albumArtUri = song.effectiveArtUri,
                            modifier = Modifier.size(44.dp),
                            cornerRadius = 8.dp,
                            contentUri = song.contentUri
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                song.title,
                                fontWeight = FontWeight.Bold,
                                color = if (isCurr) tokens.coral else tokens.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${song.artist} • ${TimeFormatters.formatDuration(song.durationMs)}${if (isCurr && isPlaying) " • PLAYING" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onMoveUp(idx) }, enabled = idx > 0) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up")
                        }
                        IconButton(onClick = { onMoveDown(idx) }, enabled = idx < songs.lastIndex) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down")
                        }
                        IconButton(onClick = { onRemoveTrack(song.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = tokens.coral)
                        }
                    }
                }
            }
        }
    }
}
