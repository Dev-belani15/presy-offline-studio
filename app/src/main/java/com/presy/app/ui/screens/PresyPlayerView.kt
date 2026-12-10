package com.presy.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.ui.res.painterResource
import com.presy.app.R
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.presy.app.data.AmbientSoundType
import com.presy.app.data.AudioBookmarkEntity
import com.presy.app.data.LrcParser
import com.presy.app.data.ParsedLyrics
import com.presy.app.data.PlaylistWithCount
import com.presy.app.data.SongEntity
import com.presy.app.player.AmbientUiState
import com.presy.app.player.PlaybackUiState
import com.presy.app.player.SleepTimerState
import com.presy.app.ui.components.AddToPlaylistDialog
import com.presy.app.ui.components.AlbumArtworkBox
import com.presy.app.ui.components.BentoCard
import com.presy.app.ui.components.EditTagsDialog
import com.presy.app.ui.components.SongInfoDialog
import com.presy.app.ui.components.SpiderComicBackground
import com.presy.app.ui.components.VinylArtworkCard
import com.presy.app.ui.theme.LocalPresyTokens
import com.presy.app.utils.TimeFormatters
import kotlinx.coroutines.flow.Flow
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullPlayerScreen(
    playback: PlaybackUiState,
    sleepTimer: SleepTimerState,
    ambientState: AmbientUiState,
    playlists: List<PlaylistWithCount>,
    observeLyrics: (SongEntity) -> Flow<ParsedLyrics>,
    observeAudioBookmarks: (Long) -> Flow<List<AudioBookmarkEntity>>,
    onClose: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekDelta: (Long) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (SongEntity) -> Unit,
    onToggleAudiobook: (SongEntity) -> Unit,
    onPickCustomCover: (SongEntity) -> Unit,
    onAddAudioBookmark: (Long, Long, String) -> Unit,
    onDeleteAudioBookmark: (Long) -> Unit,
    onSaveLyrics: (Long, String) -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onAddSongsToPlaylist: (Long, List<Long>) -> Unit,
    onCreatePlaylist: (String, List<Long>) -> Unit,
    onEditSongTags: (SongEntity, String, String, String, String) -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onStartSleepTimerMinutes: (Int) -> Unit = {},
    onStartSleepTimerEndOfTrack: () -> Unit = {},
    onCancelSleepTimer: () -> Unit = {},
    onSetSleepTimerFadeOut: (Boolean) -> Unit = {},
    onOpenAmbientSheet: () -> Unit,
    onOpenCommuteMode: () -> Unit,
    onRefreshOutputDevice: () -> Unit
) {
    val tokens = LocalPresyTokens.current
    val song = playback.currentSong

    if (song == null) {
        SpiderComicBackground {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("No track loaded", style = MaterialTheme.typography.titleLarge)
                    Button(onClick = onClose) { Text("Back to Library") }
                }
            }
        }
        return
    }

    var zoomed by remember { mutableStateOf(false) }
    val artworkScale by animateFloatAsState(if (zoomed) 1.07f else 1f, label = "artZoom")
    var showLyrics by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showLyricsEditor by remember { mutableStateOf(false) }
    var showQuickSleepSheet by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showAddToPlaylist by remember { mutableStateOf(false) }
    var showEditTags by remember { mutableStateOf(false) }
    var showSongInfo by remember { mutableStateOf(false) }

    var isDraggingSlider by remember { mutableStateOf(false) }
    var dragPositionMs by remember { mutableFloatStateOf(0f) }

    val parsedLyrics by observeLyrics(song).collectAsState(initial = ParsedLyrics(emptyList(), false))
    val bookmarks by observeAudioBookmarks(song.id).collectAsState(initial = emptyList())
    val activeLyricIndex = remember(parsedLyrics, playback.positionMs) {
        if (parsedLyrics.isSynced) LrcParser.findActiveLineIndex(parsedLyrics.lines, playback.positionMs) else -1
    }
    val lyricsListState = rememberLazyListState()
    LaunchedEffect(activeLyricIndex, showLyrics) {
        if (showLyrics && activeLyricIndex >= 0) {
            runCatching {
                lyricsListState.animateScrollToItem((activeLyricIndex - 2).coerceAtLeast(0))
            }
        }
    }

    val duration = playback.durationMs.coerceAtLeast(1L)
    val displayPos = if (isDraggingSlider) dragPositionMs.toLong() else playback.positionMs.coerceIn(0L, duration)

    SpiderComicBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close player", modifier = Modifier.size(30.dp), tint = tokens.textPrimary)
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = tokens.card,
                    border = BorderStroke(1.5.dp, tokens.borderColor),
                    onClick = onRefreshOutputDevice
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Headphones, contentDescription = null, tint = tokens.coral, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (song.isAudiobook) "Audiobook • ${playback.outputDeviceLabel}" else playback.outputDeviceLabel,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (sleepTimer.isActive) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = tokens.yellow,
                            border = BorderStroke(1.5.dp, tokens.borderColor),
                            onClick = { showQuickSleepSheet = true }
                        ) {
                            Text(
                                text = if (sleepTimer.endOfTrackMode) "EOT" else TimeFormatters.formatDuration(sleepTimer.remainingMs),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF111319),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Options", tint = tokens.textPrimary)
                        }
                        DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Commute / Focus Mode") },
                                leadingIcon = { Icon(Icons.Rounded.DirectionsCar, null) },
                                onClick = { showMoreMenu = false; onOpenCommuteMode() }
                            )
                            DropdownMenuItem(
                                text = { Text("Audio Bookmarks (${bookmarks.size})") },
                                leadingIcon = { Icon(Icons.Rounded.BookmarkAdd, null) },
                                onClick = { showMoreMenu = false; showBookmarksSheet = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Ambient Sound (${ambientState.type.label})") },
                                leadingIcon = { Icon(Icons.Rounded.WaterDrop, null) },
                                onClick = { showMoreMenu = false; onOpenAmbientSheet() }
                            )
                            DropdownMenuItem(
                                text = { Text("Queue (${playback.queue.size})") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, null) },
                                onClick = { showMoreMenu = false; showQueueSheet = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Pick Custom Cover") },
                                leadingIcon = { Icon(Icons.Rounded.Image, null) },
                                onClick = { showMoreMenu = false; onPickCustomCover(song) }
                            )
                            DropdownMenuItem(
                                text = { Text(if (song.isAudiobook) "Move to Music" else "Mark as Audiobook") },
                                leadingIcon = { Icon(Icons.Rounded.Headphones, null) },
                                onClick = { showMoreMenu = false; onToggleAudiobook(song) }
                            )
                            DropdownMenuItem(
                                text = { Text("Add to Playlist") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null) },
                                onClick = { showMoreMenu = false; showAddToPlaylist = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Edit Tags") },
                                leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                onClick = { showMoreMenu = false; showEditTags = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Edit / Paste LRC Lyrics") },
                                leadingIcon = { Icon(Icons.Rounded.Lyrics, null) },
                                onClick = { showMoreMenu = false; showLyricsEditor = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Song Details") },
                                onClick = { showMoreMenu = false; showSongInfo = true }
                            )
                        }
                    }
                }
            }

            // Artwork (Vinyl Peeking Card) OR Lyrics panel
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                if (!showLyrics) {
                    var dragAccum by remember { mutableFloatStateOf(0f) }
                    VinylArtworkCard(
                        albumArtUri = song.effectiveArtUri,
                        contentUri = song.contentUri,
                        modifier = Modifier
                            .graphicsLayer {
                                scaleX = artworkScale
                                scaleY = artworkScale
                            }
                            .pointerInput(song.id) {
                                detectHorizontalDragGestures(
                                    onDragStart = { dragAccum = 0f },
                                    onHorizontalDrag = { _, dragAmount -> dragAccum += dragAmount },
                                    onDragEnd = {
                                        if (dragAccum < -90f) onNext()
                                        else if (dragAccum > 90f) onPrevious()
                                    }
                                )
                            }
                            .combinedClickable(
                                onClick = { zoomed = !zoomed },
                                onLongClick = { showSongInfo = true }
                            )
                    )
                } else {
                    BentoCard(
                        modifier = Modifier.fillMaxSize(),
                        backgroundColor = tokens.card,
                        accentColor = tokens.cyan,
                        cornerRadius = 20.dp
                    ) {
                        Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (parsedLyrics.isSynced) "SYNCED LYRICS (TAP TO SEEK)" else "OFFLINE LYRICS",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.coral,
                                    fontWeight = FontWeight.Black
                                )
                                TextButton(onClick = { showLyricsEditor = true }) {
                                    Text("Edit LRC")
                                }
                            }

                            if (parsedLyrics.lines.isEmpty()) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("No offline .lrc lyrics found for this track.", color = tokens.textSecondary, textAlign = TextAlign.Center)
                                        Button(onClick = { showLyricsEditor = true }) {
                                            Text("Paste or Write Lyrics")
                                        }
                                    }
                                }
                            } else {
                                LazyColumn(
                                    state = lyricsListState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(vertical = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    itemsIndexed(parsedLyrics.lines) { idx, line ->
                                        val isActive = idx == activeLyricIndex
                                        Text(
                                            text = line.text,
                                            style = if (isActive) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
                                            fontWeight = if (isActive) FontWeight.Black else FontWeight.Medium,
                                            color = if (isActive) tokens.coral else tokens.textSecondary,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(enabled = line.timestampMs >= 0L) {
                                                    onSeekTo(line.timestampMs)
                                                }
                                                .padding(vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Title, Artist & Favorite
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${song.artist} • ${song.album}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (song.isAudiobook) {
                    val speeds = listOf(1.0f, 1.25f, 1.5f, 2.0f)
                    val nextSpeed = speeds.firstOrNull { it > playback.playbackSpeed + 0.05f } ?: speeds.first()
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = tokens.cyan,
                        onClick = { onSetSpeed(nextSpeed) },
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        Text(
                            text = TimeFormatters.formatPlaybackSpeed(playback.playbackSpeed),
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
                IconButton(onClick = { onToggleFavorite(song) }) {
                    Icon(
                        imageVector = if (song.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (song.isFavorite) tokens.coral else tokens.textSecondary,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            // Inline Live Synced Lyric Preview lines (matches Screen 2)
            if (!showLyrics && parsedLyrics.lines.isNotEmpty()) {
                val activeIdx = activeLyricIndex.coerceAtLeast(0)
                val prevLine = if (activeIdx > 0) parsedLyrics.lines.getOrNull(activeIdx - 1)?.text.orEmpty() else ""
                val activeLine = parsedLyrics.lines.getOrNull(activeIdx)?.text.orEmpty()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showLyrics = true }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (prevLine.isNotBlank()) {
                        Text(
                            text = prevLine,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = tokens.textSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (activeLine.isNotBlank()) {
                        Text(
                            text = activeLine,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            color = tokens.coral,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Seekbar
            Column {
                Slider(
                    value = displayPos.toFloat(),
                    onValueChange = {
                        isDraggingSlider = true
                        dragPositionMs = it
                    },
                    onValueChangeFinished = {
                        onSeekTo(dragPositionMs.toLong())
                        isDraggingSlider = false
                    },
                    valueRange = 0f..duration.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = tokens.coral,
                        activeTrackColor = tokens.coral,
                        inactiveTrackColor = tokens.elevatedCard
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(TimeFormatters.formatDuration(displayPos), style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                    Text(TimeFormatters.formatDuration(duration), style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                }
            }

            // Main transport controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                if (song.isAudiobook) {
                    IconButton(onClick = { onSeekDelta(-15_000L) }) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_widget_replay_15),
                            contentDescription = "Back 15s",
                            tint = tokens.textPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                } else {
                    IconButton(onClick = onToggleShuffle) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (playback.shuffleEnabled) tokens.coral else tokens.textSecondary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                IconButton(onClick = onPrevious, modifier = Modifier.size(50.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(36.dp), tint = tokens.textPrimary)
                }
                Surface(
                    shape = CircleShape,
                    color = tokens.coral,
                    border = BorderStroke(2.dp, tokens.borderColor),
                    modifier = Modifier.size(72.dp),
                    onClick = onTogglePlayPause
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play or Pause",
                            tint = Color.White,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
                IconButton(onClick = onNext, modifier = Modifier.size(50.dp)) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", modifier = Modifier.size(36.dp), tint = tokens.textPrimary)
                }
                if (song.isAudiobook) {
                    IconButton(onClick = { onSeekDelta(30_000L) }) {
                        Icon(Icons.Rounded.Forward30, contentDescription = "Forward 30s", tint = tokens.textPrimary, modifier = Modifier.size(28.dp))
                    }
                } else {
                    IconButton(onClick = onCycleRepeat) {
                        val repeatIcon = if (playback.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
                        val repeatTint = if (playback.repeatMode != Player.REPEAT_MODE_OFF) tokens.coral else tokens.textSecondary
                        Icon(repeatIcon, contentDescription = "Repeat", tint = repeatTint, modifier = Modifier.size(26.dp))
                    }
                }
            }

            // Bottom 4-Pill Utility Dock: EQ | Lyrics | Sleep | More (matches Screen 2)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PlayerDockPill(
                    label = "EQ",
                    icon = Icons.Rounded.Equalizer,
                    accent = tokens.cyan,
                    isActive = false,
                    onClick = onOpenEqualizer,
                    modifier = Modifier.weight(1f)
                )
                PlayerDockPill(
                    label = "Lyrics",
                    icon = Icons.Rounded.Lyrics,
                    accent = tokens.coral,
                    isActive = showLyrics,
                    onClick = { showLyrics = !showLyrics },
                    modifier = Modifier.weight(1f)
                )
                PlayerDockPill(
                    label = if (ambientState.type != AmbientSoundType.OFF) ambientState.type.label else "Sleep",
                    icon = if (ambientState.type != AmbientSoundType.OFF) Icons.Rounded.WaterDrop else Icons.Rounded.Bedtime,
                    accent = tokens.yellow,
                    isActive = sleepTimer.isActive || ambientState.type != AmbientSoundType.OFF,
                    onClick = { showQuickSleepSheet = true },
                    modifier = Modifier.weight(1f)
                )
                PlayerDockPill(
                    label = "Queue",
                    icon = Icons.Rounded.MoreHoriz,
                    accent = tokens.coral,
                    isActive = showQueueSheet,
                    onClick = { showQueueSheet = true },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (showQueueSheet) {
        ModalBottomSheet(onDismissRequest = { showQueueSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Up Next (${playback.queue.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                    IconButton(onClick = { showQueueSheet = false }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }
                LazyColumn(
                    modifier = Modifier.height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    itemsIndexed(playback.queue, key = { idx, s -> "${idx}_${s.id}" }) { idx, qSong ->
                        val isCurr = idx == playback.currentIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isCurr) tokens.coral.copy(alpha = 0.16f) else tokens.card)
                                .border(BorderStroke(1.dp, if (isCurr) tokens.coral else tokens.borderColor.copy(alpha = 0.35f)), RoundedCornerShape(12.dp))
                                .clickable { onJumpToQueueIndex(idx) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AlbumArtworkBox(
                                albumArtUri = qSong.effectiveArtUri,
                                modifier = Modifier.size(40.dp),
                                cornerRadius = 8.dp,
                                contentUri = qSong.contentUri
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    qSong.title,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isCurr) tokens.coral else tokens.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    qSong.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onMoveQueueItem(idx, idx - 1) }, enabled = idx > 0) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Up")
                            }
                            IconButton(onClick = { onMoveQueueItem(idx, idx + 1) }, enabled = idx < playback.queue.lastIndex) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Down")
                            }
                            IconButton(onClick = { onRemoveQueueItem(idx) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = tokens.coral)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBookmarksSheet) {
        var bookmarkLabel by remember { mutableStateOf("") }
        ModalBottomSheet(onDismissRequest = { showBookmarksSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Audio Bookmarks", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bookmarkLabel,
                        onValueChange = { bookmarkLabel = it },
                        placeholder = { Text("Note at ${TimeFormatters.formatDuration(displayPos)}") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            onAddAudioBookmark(song.id, displayPos, bookmarkLabel)
                            bookmarkLabel = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.coral)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                    }
                }
                if (bookmarks.isEmpty()) {
                    Text("No bookmarks yet for this track.", color = tokens.textSecondary, modifier = Modifier.padding(bottom = 24.dp))
                } else {
                    LazyColumn(
                        modifier = Modifier.height(260.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(bookmarks, key = { it.id }) { bm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(tokens.card)
                                    .border(BorderStroke(1.dp, tokens.borderColor.copy(alpha = 0.4f)), RoundedCornerShape(12.dp))
                                    .clickable {
                                        onSeekTo(bm.positionMs)
                                        showBookmarksSheet = false
                                    }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(bm.label, fontWeight = FontWeight.Bold)
                                    Text(TimeFormatters.formatDuration(bm.positionMs), style = MaterialTheme.typography.bodySmall, color = tokens.coral)
                                }
                                IconButton(onClick = { onDeleteAudioBookmark(bm.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = tokens.coral)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLyricsEditor) {
        val initialRaw = remember(parsedLyrics) {
            parsedLyrics.lines.joinToString("\n") { line ->
                if (line.timestampMs >= 0L) {
                    val m = (line.timestampMs / 60_000L)
                    val s = (line.timestampMs % 60_000L) / 1000L
                    val cs = (line.timestampMs % 1000L) / 10L
                    String.format(Locale.US, "[%02d:%02d.%02d]%s", m, s, cs, line.text)
                } else line.text
            }
        }
        var rawText by remember(song.id, initialRaw) { mutableStateOf(initialRaw) }
        AlertDialog(
            onDismissRequest = { showLyricsEditor = false },
            title = { Text("Offline Lyrics (.lrc or plain)") },
            text = {
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    placeholder = { Text("[00:12.00]Paste synced LRC or plain lyrics...") },
                    minLines = 6,
                    maxLines = 12,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveLyrics(song.id, rawText)
                        showLyricsEditor = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.coral)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showLyricsEditor = false }) { Text("Cancel") }
            }
        )
    }

    if (showAddToPlaylist) {
        AddToPlaylistDialog(
            playlists = playlists,
            onDismiss = { showAddToPlaylist = false },
            onSelectPlaylist = { plId -> onAddSongsToPlaylist(plId, listOf(song.id)) },
            onCreateAndAdd = { name -> onCreatePlaylist(name, listOf(song.id)) }
        )
    }

    if (showEditTags) {
        EditTagsDialog(
            song = song,
            onDismiss = { showEditTags = false },
            onSave = { t, ar, al, g -> onEditSongTags(song, t, ar, al, g) }
        )
    }

    if (showSongInfo) {
        SongInfoDialog(song = song, onDismiss = { showSongInfo = false })
    }

    if (showQuickSleepSheet) {
        QuickSleepTimerModalSheet(
            sleepTimer = sleepTimer,
            ambientState = ambientState,
            onStartMinutes = {
                onStartSleepTimerMinutes(it)
                showQuickSleepSheet = false
            },
            onStartEndOfTrack = {
                onStartSleepTimerEndOfTrack()
                showQuickSleepSheet = false
            },
            onCancel = onCancelSleepTimer,
            onSetFadeOut = onSetSleepTimerFadeOut,
            onOpenAmbientSheet = {
                showQuickSleepSheet = false
                onOpenAmbientSheet()
            },
            onOpenCustomTimer = {
                showQuickSleepSheet = false
                onOpenSleepTimer()
            },
            onDismiss = { showQuickSleepSheet = false }
        )
    }
}

@Composable
private fun PlayerDockPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalPresyTokens.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (isActive) accent else tokens.card,
        border = BorderStroke(1.5.dp, tokens.borderColor),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isActive) Color.White else accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Black,
                color = if (isActive) Color.White else tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
