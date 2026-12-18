package com.presy.app.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.presy.app.data.AlbumSummary
import com.presy.app.data.ArtistSummary
import com.presy.app.data.EbookEntity
import com.presy.app.data.PlaylistWithCount
import com.presy.app.data.SongEntity
import com.presy.app.ui.components.AddToPlaylistDialog
import com.presy.app.ui.components.AlbumArtworkBox
import com.presy.app.ui.components.BentoCard
import com.presy.app.ui.components.EditTagsDialog
import com.presy.app.ui.components.SongInfoDialog
import com.presy.app.ui.components.SongRowItem
import com.presy.app.ui.components.SpiderComicBackground
import com.presy.app.ui.theme.LocalPresyTokens

private enum class SearchScope(val label: String) {
    ALL("All"),
    SONGS("Songs"),
    EBOOKS("eBooks"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    GENRES("Genres")
}

@Composable
fun OfflineSearchScreen(
    allSongs: List<SongEntity>,
    ebooks: List<EbookEntity>,
    albums: List<AlbumSummary>,
    artists: List<ArtistSummary>,
    playlists: List<PlaylistWithCount>,
    currentSongId: Long?,
    isPlaying: Boolean,
    onPlaySongs: (List<SongEntity>, Int) -> Unit,
    onOpenEbookReader: (EbookEntity) -> Unit,
    onOpenEbookPlayer: (EbookEntity) -> Unit,
    onToggleFavorite: (SongEntity) -> Unit,
    onToggleAudiobook: (SongEntity) -> Unit,
    onPickCustomCover: (SongEntity) -> Unit,
    onPlayNext: (SongEntity) -> Unit,
    onAddToQueue: (List<SongEntity>) -> Unit,
    onAddSongsToPlaylist: (Long, List<Long>) -> Unit,
    onCreatePlaylist: (String, List<Long>) -> Unit,
    onEditSongTags: (SongEntity, String, String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalPresyTokens.current
    var query by remember { mutableStateOf("") }
    var scope by remember { mutableStateOf(SearchScope.ALL) }
    var playlistTargetIds by remember { mutableStateOf<List<Long>?>(null) }
    var editTagTarget by remember { mutableStateOf<SongEntity?>(null) }
    var infoTarget by remember { mutableStateOf<SongEntity?>(null) }

    val q = query.trim().lowercase()
    val genres = remember(allSongs) {
        allSongs.groupBy { it.genre }.entries.sortedByDescending { it.value.size }
    }

    val matchingSongs = remember(allSongs, q) {
        if (q.isEmpty()) allSongs.take(15)
        else allSongs.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q) ||
                it.genre.lowercase().contains(q)
        }
    }
    val matchingBooks = remember(ebooks, q) {
        if (q.isEmpty()) ebooks.take(6)
        else ebooks.filter {
            it.title.lowercase().contains(q) ||
                it.author.lowercase().contains(q) ||
                it.genre.lowercase().contains(q) ||
                it.format.lowercase().contains(q)
        }
    }
    val matchingAlbums = remember(albums, q) {
        if (q.isEmpty()) albums.take(6)
        else albums.filter { it.album.lowercase().contains(q) || it.artist.lowercase().contains(q) }
    }
    val matchingArtists = remember(artists, q) {
        if (q.isEmpty()) artists.take(6)
        else artists.filter { it.artist.lowercase().contains(q) }
    }
    val matchingGenres = remember(genres, q) {
        if (q.isEmpty()) genres.take(6)
        else genres.filter { it.key.lowercase().contains(q) }
    }

    SpiderComicBackground(modifier = modifier) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text(
                    text = "Offline Search",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = tokens.textPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search songs, eBooks, audiobooks, artists...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(SearchScope.entries) { item ->
                    FilterChip(
                        selected = scope == item,
                        onClick = { scope = item },
                        label = { Text(item.label, fontWeight = FontWeight.Bold) }
                    )
                }
            }

            if (allSongs.isEmpty() && ebooks.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Scan audio or import eBooks to search offline.", color = tokens.textSecondary)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if ((scope == SearchScope.ALL || scope == SearchScope.EBOOKS) && matchingBooks.isNotEmpty()) {
                        item {
                            Text(
                                if (q.isEmpty()) "eBooks" else "eBooks (${matchingBooks.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black
                            )
                        }
                        items(matchingBooks.take(8), key = { "eb_${it.id}" }) { book ->
                            BentoCard(
                                backgroundColor = tokens.card,
                                accentColor = tokens.cyan,
                                onClick = { onOpenEbookReader(book) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AlbumArtworkBox(
                                        albumArtUri = book.effectiveCoverModel,
                                        modifier = Modifier.size(width = 42.dp, height = 56.dp),
                                        cornerRadius = 8.dp,
                                        useBrandFallback = book.effectiveCoverModel.isBlank()
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(book.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${book.format} • ${book.author}", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = tokens.cyan,
                                        onClick = { onOpenEbookReader(book) }
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = "Read", tint = Color.White, modifier = Modifier.padding(7.dp).size(18.dp))
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = tokens.coral,
                                        onClick = { onOpenEbookPlayer(book) }
                                    ) {
                                        Icon(Icons.Rounded.Headphones, contentDescription = "Listen", tint = Color.White, modifier = Modifier.padding(7.dp).size(18.dp))
                                    }
                                }
                            }
                        }
                    }

                    if ((scope == SearchScope.ALL || scope == SearchScope.ARTISTS) && matchingArtists.isNotEmpty()) {
                        item {
                            Text(
                                if (q.isEmpty()) "Top Artists" else "Artists (${matchingArtists.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black
                            )
                        }
                        items(matchingArtists.take(8), key = { "ar_${it.artist}" }) { artist ->
                            BentoCard(
                                backgroundColor = tokens.card,
                                accentColor = tokens.yellow,
                                onClick = {
                                    val tracks = allSongs.filter { it.artist == artist.artist }
                                    if (tracks.isNotEmpty()) onPlaySongs(tracks, 0)
                                }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Person, contentDescription = null, tint = tokens.coral)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(artist.artist, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${artist.songCount} tracks", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                                    }
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play artist", tint = tokens.coral)
                                }
                            }
                        }
                    }

                    if ((scope == SearchScope.ALL || scope == SearchScope.ALBUMS) && matchingAlbums.isNotEmpty()) {
                        item {
                            Text(
                                if (q.isEmpty()) "Albums" else "Albums (${matchingAlbums.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black
                            )
                        }
                        items(matchingAlbums.take(8), key = { "al_${it.album}" }) { album ->
                            BentoCard(
                                backgroundColor = tokens.card,
                                accentColor = tokens.cyan,
                                onClick = {
                                    val tracks = allSongs.filter { it.album == album.album }
                                        .sortedWith(
                                            compareBy<SongEntity> { it.discNumber }
                                                .thenBy { it.trackNumber }
                                                .thenBy { it.title.lowercase() }
                                        )
                                    if (tracks.isNotEmpty()) onPlaySongs(tracks, 0)
                                }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AlbumArtworkBox(
                                        albumArtUri = album.albumArtUri,
                                        contentUri = album.sampleContentUri,
                                        modifier = Modifier.size(42.dp),
                                        cornerRadius = 8.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(album.album, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${album.artist} • ${album.songCount} tracks", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                                    }
                                    Icon(Icons.Rounded.Album, contentDescription = null, tint = tokens.cyan)
                                }
                            }
                        }
                    }

                    if ((scope == SearchScope.ALL || scope == SearchScope.GENRES) && matchingGenres.isNotEmpty()) {
                        item {
                            Text(
                                if (q.isEmpty()) "Browse Genres" else "Genres (${matchingGenres.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black
                            )
                        }
                        items(matchingGenres.take(8), key = { "gn_${it.key}" }) { (genre, genreSongs) ->
                            BentoCard(
                                backgroundColor = tokens.card,
                                accentColor = tokens.mint,
                                onClick = { onPlaySongs(genreSongs, 0) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = tokens.mint)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(genre, fontWeight = FontWeight.Bold)
                                    }
                                    Text("${genreSongs.size} tracks", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                                }
                            }
                        }
                    }

                    if (scope == SearchScope.ALL || scope == SearchScope.SONGS) {
                        item {
                            Text(
                                if (q.isEmpty()) "Quick Picks" else "Songs (${matchingSongs.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black
                            )
                        }
                        itemsIndexed(
                            items = matchingSongs,
                            key = { _, s -> "sg_${s.id}" },
                            contentType = { _, _ -> "song_row" }
                        ) { idx, song ->
                            SongRowItem(
                                song = song,
                                isCurrent = song.id == currentSongId,
                                isPlaying = isPlaying,
                                onClick = { onPlaySongs(matchingSongs, idx) },
                                onToggleFavorite = { onToggleFavorite(song) },
                                onPlayNext = { onPlayNext(song) },
                                onAddToQueue = { onAddToQueue(listOf(song)) },
                                onAddToPlaylist = { playlistTargetIds = listOf(song.id) },
                                onEditTags = { editTagTarget = song },
                                onShowInfo = { infoTarget = song },
                                onPickCustomCover = { onPickCustomCover(song) },
                                onToggleAudiobook = { onToggleAudiobook(song) }
                            )
                        }
                    }
                }
            }
        }
    }

    playlistTargetIds?.let { ids ->
        AddToPlaylistDialog(
            playlists = playlists,
            onDismiss = { playlistTargetIds = null },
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
}
