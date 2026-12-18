package com.presy.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.presy.app.R
import com.presy.app.data.PlaylistWithCount
import com.presy.app.data.SongArtFetcher
import com.presy.app.data.SongArtKey
import com.presy.app.data.SongEntity
import com.presy.app.ui.theme.LocalPresyTokens
import com.presy.app.utils.TimeFormatters

@Composable
fun BentoCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color? = null,
    accentColor: Color? = null,
    cornerRadius: Dp? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalPresyTokens.current
    val shape = RoundedCornerShape(cornerRadius ?: tokens.cardRadius)
    val bg = backgroundColor ?: tokens.card
    val shadowOffset = tokens.shadowOffset
    val shadowColor = when {
        accentColor != null && accentColor != tokens.ink -> accentColor
        tokens.isDark -> Color(0xFF283354)
        else -> tokens.borderColor
    }
    val strokeColor = if (tokens.isDark && accentColor != null && accentColor != tokens.ink) {
        accentColor.copy(alpha = 0.72f)
    } else {
        tokens.borderColor
    }

    Box(modifier = modifier) {
        if (shadowOffset > 0.dp) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(x = shadowOffset, y = shadowOffset)
                    .clip(shape)
                    .background(shadowColor)
            )
        }
        val surfaceModifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .border(BorderStroke(tokens.borderWidth, strokeColor), shape)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }

        Box(modifier = surfaceModifier, content = content)
    }
}

@Composable
fun AlbumArtworkBox(
    albumArtUri: String,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    useBrandFallback: Boolean = false,
    contentUri: String = ""
) {
    val tokens = LocalPresyTokens.current
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (useBrandFallback) tokens.coral else tokens.elevatedCard)
            .border(BorderStroke(1.5.dp, tokens.borderColor), shape),
        contentAlignment = Alignment.Center
    ) {
        if (useBrandFallback) {
            Image(
                painter = painterResource(id = R.drawable.presy_logo),
                contentDescription = "PRESY artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = tokens.coral,
                modifier = Modifier.size(28.dp)
            )
        }
        val model: Any? = remember(contentUri, albumArtUri) {
            when {
                contentUri.isNotBlank() && SongArtFetcher.isKnownMissing(contentUri, albumArtUri) -> null
                contentUri.isNotBlank() -> SongArtKey(contentUri = contentUri, albumArtUri = albumArtUri)
                albumArtUri.isNotBlank() -> albumArtUri
                else -> null
            }
        }
        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = "Album art",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

private val SongRowShape = RoundedCornerShape(14.dp)

@Composable
fun SongRowItem(
    song: SongEntity,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onEditTags: () -> Unit,
    onShowInfo: () -> Unit,
    modifier: Modifier = Modifier,
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    onLongClick: () -> Unit = {},
    onPickCustomCover: (() -> Unit)? = null,
    onToggleAudiobook: (() -> Unit)? = null
) {
    val tokens = LocalPresyTokens.current
    var menuExpanded by remember { mutableStateOf(false) }
    val durationLabel = remember(song.durationMs) { " • ${TimeFormatters.formatDuration(song.durationMs)}" }

    val rowBg = when {
        isSelected -> tokens.yellow.copy(alpha = 0.25f)
        isCurrent -> tokens.coral.copy(alpha = 0.14f)
        else -> tokens.card
    }
    val shape = SongRowShape

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(rowBg)
            .border(
                BorderStroke(if (isCurrent || isSelected) 2.dp else 1.dp, if (isCurrent) tokens.coral else tokens.borderColor.copy(alpha = 0.45f)),
                shape
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectionMode) {
            Icon(
                imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (isSelected) tokens.coral else tokens.textSecondary,
                modifier = Modifier
                    .padding(end = 10.dp)
                    .size(22.dp)
            )
        }

        AlbumArtworkBox(
            albumArtUri = song.effectiveArtUri,
            modifier = Modifier.size(48.dp),
            cornerRadius = 10.dp,
            contentUri = song.contentUri
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (isCurrent) tokens.coral else tokens.textPrimary,
                fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    text = durationLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.textSecondary
                )
                if (isCurrent && isPlaying) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "PLAYING",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.coral,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }

        IconButton(onClick = onToggleFavorite) {
            Icon(
                imageVector = if (song.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "Favorite",
                tint = if (song.isFavorite) tokens.coral else tokens.textSecondary
            )
        }

        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Song options",
                    tint = tokens.textSecondary
                )
            }
            if (menuExpanded) {
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Play Next") },
                        onClick = { menuExpanded = false; onPlayNext() }
                    )
                    DropdownMenuItem(
                        text = { Text("Add to Queue") },
                        onClick = { menuExpanded = false; onAddToQueue() }
                    )
                    DropdownMenuItem(
                        text = { Text("Add to Playlist") },
                        onClick = { menuExpanded = false; onAddToPlaylist() }
                    )
                    DropdownMenuItem(
                        text = { Text("Edit Tags") },
                        onClick = { menuExpanded = false; onEditTags() }
                    )
                    if (onPickCustomCover != null) {
                        DropdownMenuItem(
                            text = { Text("Pick Custom Cover") },
                            onClick = { menuExpanded = false; onPickCustomCover() }
                        )
                    }
                    if (onToggleAudiobook != null) {
                        DropdownMenuItem(
                            text = { Text(if (song.isAudiobook) "Move to Music" else "Mark as Audiobook") },
                            onClick = { menuExpanded = false; onToggleAudiobook() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Song Details") },
                        onClick = { menuExpanded = false; onShowInfo() }
                    )
                }
            }
        }
    }
}

@Composable
fun CreatePlaylistDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Playlist") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Playlist Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onCreate(name)
                        onDismiss()
                    }
                }
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AddToPlaylistDialog(
    playlists: List<PlaylistWithCount>,
    onDismiss: () -> Unit,
    onSelectPlaylist: (Long) -> Unit,
    onCreateAndAdd: (String) -> Unit
) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to Playlist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Create new...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (newName.isNotBlank()) {
                                onCreateAndAdd(newName)
                                onDismiss()
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                    }
                }
                if (playlists.isEmpty()) {
                    Text(
                        "No playlists yet. Create one above!",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    LazyColumn(modifier = Modifier.height(200.dp)) {
                        items(playlists, key = { it.id }) { pl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectPlaylist(pl.id)
                                        onDismiss()
                                    }
                                    .padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(pl.name, fontWeight = FontWeight.Bold)
                                Text("${pl.songCount} tracks", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun EditTagsDialog(
    song: SongEntity,
    onDismiss: () -> Unit,
    onSave: (title: String, artist: String, album: String, genre: String) -> Unit
) {
    var title by remember { mutableStateOf(song.title) }
    var artist by remember { mutableStateOf(song.artist) }
    var album by remember { mutableStateOf(song.album) }
    var genre by remember { mutableStateOf(song.genre) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Track Tags") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(value = artist, onValueChange = { artist = it }, label = { Text("Artist") }, singleLine = true)
                OutlinedTextField(value = album, onValueChange = { album = it }, label = { Text("Album") }, singleLine = true)
                OutlinedTextField(value = genre, onValueChange = { genre = it }, label = { Text("Genre") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(title, artist, album, genre)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = LocalPresyTokens.current.coral)
            ) { Text("Save") }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun SongInfoDialog(
    song: SongEntity,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(song.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Artist: ${song.artist}")
                Text("Album: ${song.album}")
                Text("Genre: ${song.genre}")
                Text("Duration: ${TimeFormatters.formatDuration(song.durationMs)}")
                Text("Format: ${song.mimeType} • ${song.bitrate} kbps")
                Text("Size: ${TimeFormatters.formatFileSize(song.fileSize)}")
                Text("Folder: ${song.folderPath}")
                Text("Type: ${if (song.isAudiobook) "Audiobook" else "Music Track"}")
                Text("Plays: ${song.playCount}")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun BatchEditTagsDialog(
    selectedCount: Int,
    onDismiss: () -> Unit,
    onSave: (artist: String?, album: String?, genre: String?) -> Unit
) {
    var artist by remember { mutableStateOf("") }
    var album by remember { mutableStateOf("") }
    var genre by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Batch Edit $selectedCount Track(s)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Leave any field blank to keep existing values.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalPresyTokens.current.textSecondary
                )
                OutlinedTextField(value = artist, onValueChange = { artist = it }, label = { Text("Artist (optional)") }, singleLine = true)
                OutlinedTextField(value = album, onValueChange = { album = it }, label = { Text("Album (optional)") }, singleLine = true)
                OutlinedTextField(value = genre, onValueChange = { genre = it }, label = { Text("Genre (optional)") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(artist.takeIf { it.isNotBlank() }, album.takeIf { it.isNotBlank() }, genre.takeIf { it.isNotBlank() })
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = LocalPresyTokens.current.coral)
            ) { Text("Apply") }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
