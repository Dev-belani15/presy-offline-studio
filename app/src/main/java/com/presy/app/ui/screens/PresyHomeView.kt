package com.presy.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.presy.app.data.EbookEntity
import com.presy.app.data.LibraryCounts
import com.presy.app.data.SongEntity
import com.presy.app.ui.components.AlbumArtworkBox
import com.presy.app.ui.components.BentoCard
import com.presy.app.ui.components.SpiderBrandWordmark
import com.presy.app.ui.components.SpiderComicBackground
import com.presy.app.ui.components.SpiderHeroBanner
import com.presy.app.ui.theme.LocalPresyTokens
import com.presy.app.utils.TimeFormatters

@Composable
fun HomeDashboardScreen(
    userName: String,
    hasAudioPermission: Boolean,
    isScanning: Boolean,
    counts: LibraryCounts,
    allSongs: List<SongEntity>,
    ebooks: List<EbookEntity>,
    recentlyPlayed: List<SongEntity>,
    recentlyAdded: List<SongEntity>,
    favorites: List<SongEntity>,
    mostPlayed: List<SongEntity>,
    recommended: List<SongEntity>,
    onRequestPermission: () -> Unit,
    onRescan: () -> Unit,
    onShuffleAll: () -> Unit,
    onOpenLibraryTab: (Int) -> Unit,
    onImportEbook: () -> Unit,
    onOpenEbookReader: (EbookEntity) -> Unit,
    onOpenEbookPlayer: (EbookEntity) -> Unit,
    onPlaySongList: (List<SongEntity>, Int) -> Unit,
    onResumeSong: (SongEntity) -> Unit,
    onOpenStats: () -> Unit,
    onOpenCommuteMode: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalPresyTokens.current

    SpiderComicBackground(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Spider-Verse Brand Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SpiderBrandWordmark()

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HeaderComicButton(
                            onClick = onOpenCommuteMode,
                            tint = tokens.cyan
                        ) {
                            Icon(Icons.Rounded.DirectionsCar, contentDescription = "Commute Mode", tint = tokens.cyan, modifier = Modifier.size(19.dp))
                        }
                        HeaderComicButton(
                            onClick = onRescan,
                            tint = tokens.coral
                        ) {
                            if (isScanning) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = tokens.coral)
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Rescan", tint = tokens.textPrimary, modifier = Modifier.size(19.dp))
                            }
                        }
                        HeaderComicButton(
                            onClick = onOpenSettings,
                            tint = tokens.borderColor
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = tokens.textPrimary, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }

            // Spider-Hero Greeting Banner
            item {
                val summaryParts = buildList {
                    if (counts.songCount > 0) add(TimeFormatters.formatCount(counts.songCount, "Track"))
                    if (counts.ebookCount > 0) add(TimeFormatters.formatCount(counts.ebookCount, "Book"))
                    if (counts.audiobookCount > 0) add(TimeFormatters.formatCount(counts.audiobookCount, "Audiobook"))
                }
                val summaryText = if (summaryParts.isNotEmpty()) {
                    "${summaryParts.joinToString(" • ")} • Tap for Stats"
                } else {
                    "100% Offline • Tap Rescan or Add eBook"
                }
                SpiderHeroBanner(
                    greeting = TimeFormatters.currentGreeting(),
                    userName = userName,
                    summaryText = summaryText,
                    onClick = onOpenStats
                )
            }

            // Friendly Empty-Library Welcome Card
            if (hasAudioPermission && allSongs.isEmpty() && ebooks.isEmpty()) {
                item {
                    BentoCard(
                        backgroundColor = tokens.card,
                        accentColor = tokens.cyan
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Ready for Your Offline Library",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = tokens.textPrimary
                            )
                            Text(
                                text = "Tap Rescan to discover MP3/FLAC/M4B audio on your device, or import an EPUB, PDF, TXT, or CBZ book.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textSecondary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onRescan,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = tokens.coral,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Text("Rescan Audio", fontWeight = FontWeight.Black)
                                }
                                Button(
                                    onClick = onImportEbook,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = tokens.cyan,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Text("Import eBook", fontWeight = FontWeight.Black)
                                }
                            }
                        }
                    }
                }
            }

            // Permission / Empty prompt
            if (!hasAudioPermission) {
                item {
                    BentoCard(
                        backgroundColor = tokens.coral,
                        accentColor = tokens.yellow
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Grant Offline Audio Access",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "PRESY works 100% offline. Allow audio access to index your MP3, FLAC, M4B audiobooks, or import EPUB/PDF/CBZ books anytime.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onRequestPermission,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = tokens.yellow,
                                        contentColor = Color(0xFF111319)
                                    )
                                ) {
                                    Text("Allow Audio", fontWeight = FontWeight.Black)
                                }
                                Button(
                                    onClick = onImportEbook,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = tokens.cyan,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Text("Import Book", fontWeight = FontWeight.Black)
                                }
                            }
                        }
                    }
                }
            }

            // 2x2 Spider-Verse Bento Grid: Music (Red) | eBooks (Blue) | Audiobooks (Gold) | Stats (Ink)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SpiderBentoTile(
                            title = "Music",
                            subtitle = TimeFormatters.formatCount(counts.songCount, "Track"),
                            icon = Icons.Rounded.MusicNote,
                            backgroundColor = tokens.coral,
                            contentColor = Color.White,
                            onClick = { onOpenLibraryTab(0) },
                            modifier = Modifier.weight(1f)
                        )
                        SpiderBentoTile(
                            title = "eBooks",
                            subtitle = TimeFormatters.formatCount(counts.ebookCount, "Book"),
                            icon = Icons.AutoMirrored.Rounded.MenuBook,
                            backgroundColor = tokens.cyan,
                            contentColor = Color.White,
                            onClick = { onOpenLibraryTab(6) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SpiderBentoTile(
                            title = "Audiobooks",
                            subtitle = TimeFormatters.formatCount(counts.audiobookCount, "Title"),
                            icon = Icons.Rounded.Headphones,
                            backgroundColor = tokens.yellow,
                            contentColor = Color(0xFF111319),
                            shadowAccent = tokens.ink,
                            onClick = { onOpenLibraryTab(7) },
                            modifier = Modifier.weight(1f)
                        )
                        SpiderBentoTile(
                            title = "Stats",
                            subtitle = "View Insights",
                            icon = Icons.Rounded.BarChart,
                            backgroundColor = Color(0xFF131829),
                            contentColor = Color.White,
                            shadowAccent = tokens.coral,
                            onClick = onOpenStats,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Quick Actions: Shuffle All Music + Import Book
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (allSongs.isNotEmpty()) {
                        BentoCard(
                            modifier = Modifier.weight(1.35f),
                            backgroundColor = tokens.coral,
                            accentColor = tokens.ink,
                            onClick = onShuffleAll
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = Color.White)
                                    Column {
                                        Text("SHUFFLE ALL", style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Black)
                                        Text(TimeFormatters.formatCount(allSongs.size, "track"), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
                                    }
                                }
                                Surface(shape = CircleShape, color = tokens.yellow, modifier = Modifier.size(30.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color(0xFF111319), modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                    BentoCard(
                        modifier = Modifier.weight(1f),
                        backgroundColor = tokens.card,
                        accentColor = tokens.cyan,
                        onClick = onImportEbook
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = tokens.cyan)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add eBook", fontWeight = FontWeight.Black, color = tokens.textPrimary)
                        }
                    }
                }
            }

            // Continue Listening & Reading
            val recentSong = recentlyPlayed.firstOrNull()
            val recentBook = ebooks.firstOrNull { it.lastReadAtMs > 0L } ?: ebooks.firstOrNull()
            if (recentSong != null || recentBook != null) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Continue Listening & Reading",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Black,
                                color = tokens.textPrimary
                            )
                            Text(
                                text = "See All →",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.coral,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.clickable {
                                    onOpenLibraryTab(if (recentSong != null) 0 else 6)
                                }
                            )
                        }

                        recentSong?.let { continueSong ->
                            BentoCard(
                                backgroundColor = tokens.card,
                                accentColor = tokens.coral,
                                onClick = { onResumeSong(continueSong) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AlbumArtworkBox(
                                        albumArtUri = continueSong.effectiveArtUri,
                                        contentUri = continueSong.contentUri,
                                        modifier = Modifier.size(56.dp),
                                        cornerRadius = 12.dp,
                                        useBrandFallback = continueSong.effectiveArtUri.isBlank()
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (continueSong.isAudiobook) "AUDIOBOOK" else "MUSIC",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.coral,
                                            fontWeight = FontWeight.Black
                                        )
                                        Text(
                                            text = continueSong.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = tokens.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${continueSong.artist} • ${TimeFormatters.formatDuration(continueSong.lastResumePositionMs)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = tokens.coral,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume", tint = Color.White)
                                        }
                                    }
                                }
                            }
                        }

                        recentBook?.let { book ->
                            BentoCard(
                                backgroundColor = tokens.card,
                                accentColor = tokens.cyan,
                                onClick = { onOpenEbookReader(book) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AlbumArtworkBox(
                                        albumArtUri = book.effectiveCoverModel,
                                        modifier = Modifier.size(width = 48.dp, height = 64.dp),
                                        cornerRadius = 10.dp,
                                        useBrandFallback = book.effectiveCoverModel.isBlank()
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = "${book.format} • ${(book.progressFraction * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.cyan,
                                            fontWeight = FontWeight.Black
                                        )
                                        Text(
                                            text = book.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = tokens.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        LinearProgressIndicator(
                                            progress = { book.progressFraction },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp)
                                                .clip(RoundedCornerShape(4.dp)),
                                            color = tokens.cyan,
                                            trackColor = tokens.elevatedCard
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = tokens.coral,
                                        onClick = { onOpenEbookPlayer(book) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Rounded.Headphones, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                            Text("Listen", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Black)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (ebooks.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = tokens.cyan, modifier = Modifier.size(20.dp))
                                Text("Your eBooks", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = tokens.textPrimary)
                            }
                            Text(
                                text = "See all",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.cyan,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { onOpenLibraryTab(6) }
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(ebooks.take(10), key = { "hb_${it.id}" }) { book ->
                                BentoCard(
                                    modifier = Modifier.width(136.dp),
                                    backgroundColor = tokens.card,
                                    accentColor = tokens.cyan,
                                    onClick = { onOpenEbookReader(book) }
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        AlbumArtworkBox(
                                            albumArtUri = book.effectiveCoverModel,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(145.dp),
                                            cornerRadius = 10.dp,
                                            useBrandFallback = book.effectiveCoverModel.isBlank()
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(book.title, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${book.format} • ${book.author}", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (favorites.isNotEmpty()) {
                item {
                    SongCarouselSection(
                        title = "Favourites",
                        badgeText = "${favorites.size}",
                        accent = tokens.coral,
                        songs = favorites,
                        onSeeAll = { onOpenLibraryTab(5) },
                        onSongClick = { idx -> onPlaySongList(favorites, idx) }
                    )
                }
            }

            if (recentlyPlayed.isNotEmpty()) {
                item {
                    SongCarouselSection(
                        title = "Recently Played",
                        badgeText = "HISTORY",
                        accent = tokens.cyan,
                        songs = recentlyPlayed,
                        onSeeAll = null,
                        onSongClick = { idx -> onPlaySongList(recentlyPlayed, idx) }
                    )
                }
            }

            if (recentlyAdded.isNotEmpty()) {
                item {
                    SongCarouselSection(
                        title = "Recently Added",
                        badgeText = "FRESH",
                        accent = tokens.yellow,
                        songs = recentlyAdded,
                        onSeeAll = { onOpenLibraryTab(0) },
                        onSongClick = { idx -> onPlaySongList(recentlyAdded, idx) }
                    )
                }
            }

            if (mostPlayed.isNotEmpty()) {
                item {
                    SongCarouselSection(
                        title = "Most Played",
                        badgeText = "TOP",
                        accent = tokens.mint,
                        songs = mostPlayed,
                        onSeeAll = null,
                        onSongClick = { idx -> onPlaySongList(mostPlayed, idx) }
                    )
                }
            }

            if (recommended.isNotEmpty()) {
                item {
                    SongCarouselSection(
                        title = "Recommended Mix",
                        badgeText = "FOR YOU",
                        accent = tokens.coral,
                        songs = recommended,
                        onSeeAll = null,
                        onSongClick = { idx -> onPlaySongList(recommended, idx) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderComicButton(
    onClick: () -> Unit,
    tint: Color,
    content: @Composable () -> Unit
) {
    val tokens = LocalPresyTokens.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = tokens.card,
        border = BorderStroke(1.5.dp, if (tokens.isDark) tint.copy(alpha = 0.65f) else tokens.borderColor),
        modifier = Modifier.size(38.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun SpiderBentoTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    backgroundColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shadowAccent: Color? = null
) {
    val tokens = LocalPresyTokens.current
    BentoCard(
        modifier = modifier,
        backgroundColor = backgroundColor,
        accentColor = shadowAccent ?: tokens.ink,
        onClick = onClick
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle Spider-Web & Halftone corner motif inside tile
            Canvas(modifier = Modifier.matchParentSize()) {
                val webCol = contentColor.copy(alpha = 0.14f)
                val origin = Offset(size.width, 0f)
                for (angle in 105..170 step 20) {
                    val rad = Math.toRadians(angle.toDouble())
                    drawLine(
                        color = webCol,
                        start = origin,
                        end = Offset(
                            origin.x + (kotlin.math.cos(rad) * size.width * 0.55f).toFloat(),
                            origin.y + (kotlin.math.sin(rad) * size.width * 0.55f).toFloat()
                        ),
                        strokeWidth = 1.6f
                    )
                }
                for (r in listOf(0.24f, 0.42f)) {
                    drawCircle(
                        color = webCol,
                        radius = size.width * r,
                        center = origin,
                        style = Stroke(width = 1.4f)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 13.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = contentColor.copy(alpha = 0.18f),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(icon, contentDescription = title, tint = contentColor, modifier = Modifier.size(19.dp))
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = contentColor.copy(alpha = 0.88f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = contentColor
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = contentColor.copy(alpha = 0.88f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SongCarouselSection(
    title: String,
    badgeText: String,
    accent: Color,
    songs: List<SongEntity>,
    onSeeAll: (() -> Unit)?,
    onSongClick: (Int) -> Unit
) {
    val tokens = LocalPresyTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = tokens.textPrimary
                )
                Surface(
                    color = accent.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = tokens.textPrimary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            if (onSeeAll != null) {
                Text(
                    text = "See all",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.coral,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(onClick = onSeeAll)
                )
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(songs.take(12), key = { _, song -> "${title}_${song.id}" }) { index, song ->
                BentoCard(
                    modifier = Modifier.width(142.dp),
                    backgroundColor = tokens.card,
                    accentColor = accent,
                    onClick = { onSongClick(index) }
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        AlbumArtworkBox(
                            albumArtUri = song.effectiveArtUri,
                            contentUri = song.contentUri,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(118.dp),
                            cornerRadius = 10.dp,
                            useBrandFallback = song.effectiveArtUri.isBlank()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = tokens.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = song.artist,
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
