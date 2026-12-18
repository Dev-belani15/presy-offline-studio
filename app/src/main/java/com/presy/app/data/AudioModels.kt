package com.presy.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val albumArtist: String,
    val genre: String,
    val durationMs: Long,
    val trackNumber: Int,
    val discNumber: Int,
    val year: Int,
    val contentUri: String,
    val albumArtUri: String,
    val folderPath: String,
    val filePath: String,
    val fileSize: Long,
    val mimeType: String,
    val bitrate: Int,
    val dateAddedSec: Long,
    val dateModifiedSec: Long,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedAtMs: Long = 0L,
    val lastResumePositionMs: Long = 0L,
    val sourceType: String = "MEDIASTORE",
    val isAudiobook: Boolean = false,
    val customArtUri: String = ""
) {
    val effectiveArtUri: String
        get() = customArtUri.ifBlank { albumArtUri }
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "songId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SongEntity::class,
            parentColumns = ["id"],
            childColumns = ["songId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId"), Index("songId")]
)
data class PlaylistSongCrossRef(
    val playlistId: Long,
    val songId: Long,
    val position: Int
)

@Entity(
    tableName = "listening_sessions",
    indices = [Index("dayKey"), Index("songId")]
)
data class ListeningSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val songId: Long,
    val artist: String,
    val genre: String,
    val dayKey: String,
    val listenedMs: Long,
    val timestampMs: Long = System.currentTimeMillis(),
    val mediaType: String = "MUSIC" // MUSIC, EBOOK, AUDIOBOOK
)

@Entity(
    tableName = "audio_bookmarks",
    indices = [Index("songId")]
)
data class AudioBookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val songId: Long,
    val positionMs: Long,
    val label: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "lyrics")
data class LyricsEntity(
    @PrimaryKey val songId: Long,
    val rawText: String,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "watched_folders")
data class WatchedFolderEntity(
    @PrimaryKey val treeUri: String,
    val displayName: String,
    val isIncluded: Boolean = true,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "excluded_folders")
data class ExcludedFolderEntity(
    @PrimaryKey val folderPath: String
)

data class AlbumSummary(
    val album: String,
    val albumId: Long,
    val artist: String,
    val albumArtUri: String,
    val songCount: Int,
    val totalDurationMs: Long,
    val sampleContentUri: String = ""
)

data class ArtistSummary(
    val artist: String,
    val songCount: Int,
    val albumCount: Int,
    val albumArtUri: String,
    val sampleContentUri: String = ""
)

data class PlaylistWithCount(
    val id: Long,
    val name: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val songCount: Int
)

data class DailyListenStat(
    val dayKey: String,
    val totalMs: Long
)

data class DailyMediaStat(
    val dayKey: String,
    val mediaType: String,
    val totalMs: Long
)

data class NameDurationStat(
    val name: String,
    val totalMs: Long
)

data class LibraryCounts(
    val songCount: Int = 0,
    val albumCount: Int = 0,
    val artistCount: Int = 0,
    val playlistCount: Int = 0,
    val ebookCount: Int = 0,
    val audiobookCount: Int = 0
)

enum class SongSortOrder(val label: String) {
    TITLE_ASC("Title (A-Z)"),
    TITLE_DESC("Title (Z-A)"),
    ARTIST_ASC("Artist (A-Z)"),
    ALBUM_ASC("Album (A-Z)"),
    DURATION_DESC("Longest First"),
    DATE_ADDED_DESC("Recently Added"),
    MOST_PLAYED("Most Played")
}

enum class DurationFilter(val label: String, val minMs: Long) {
    ALL("All", 0L),
    HIDE_SHORT("15s+", 15_000L),
    ONE_MIN_PLUS("1m+", 60_000L),
    THREE_MIN_PLUS("3m+", 180_000L)
}

enum class SmartTrackFilter(val label: String) {
    ALL("All"),
    NEVER_PLAYED("Never Played"),
    RECENTLY_ADDED("Added Recently"),
    FAVORITES("Favourites")
}

private val titleAscComparator = compareBy<SongEntity>(
    { it.title.lowercase() },
    { it.artist.lowercase() },
    { it.album.lowercase() },
    { it.discNumber },
    { it.trackNumber },
    { it.id }
)

private val titleDescComparator = compareByDescending<SongEntity> { it.title.lowercase() }
    .thenBy { it.artist.lowercase() }
    .thenBy { it.album.lowercase() }
    .thenBy { it.discNumber }
    .thenBy { it.trackNumber }
    .thenBy { it.id }

fun sortSongsByOrder(songs: List<SongEntity>, sortOrder: SongSortOrder): List<SongEntity> {
    if (songs.size <= 1) return songs
    return when (sortOrder) {
        SongSortOrder.TITLE_ASC -> songs.sortedWith(titleAscComparator)
        SongSortOrder.TITLE_DESC -> songs.sortedWith(titleDescComparator)
        SongSortOrder.ARTIST_ASC -> songs.sortedWith(
            compareBy<SongEntity>(
                { it.artist.lowercase() },
                { it.album.lowercase() },
                { it.discNumber },
                { it.trackNumber },
                { it.title.lowercase() },
                { it.id }
            )
        )
        SongSortOrder.ALBUM_ASC -> songs.sortedWith(
            compareBy<SongEntity>(
                { it.album.lowercase() },
                { it.discNumber },
                { it.trackNumber },
                { it.title.lowercase() },
                { it.id }
            )
        )
        SongSortOrder.DURATION_DESC -> songs.sortedWith(
            compareByDescending<SongEntity> { it.durationMs }
                .thenBy { it.title.lowercase() }
                .thenBy { it.id }
        )
        SongSortOrder.DATE_ADDED_DESC -> songs.sortedWith(
            compareByDescending<SongEntity> { it.dateAddedSec }
                .thenBy { it.title.lowercase() }
                .thenBy { it.id }
        )
        SongSortOrder.MOST_PLAYED -> songs.sortedWith(
            compareByDescending<SongEntity> { it.playCount }
                .thenBy { it.title.lowercase() }
                .thenBy { it.id }
        )
    }
}

fun filterAndSortSongs(
    songs: List<SongEntity>,
    query: String,
    sortOrder: SongSortOrder,
    durationFilter: DurationFilter,
    smartFilter: SmartTrackFilter = SmartTrackFilter.ALL,
    nowEpochSec: Long = System.currentTimeMillis() / 1000L
): List<SongEntity> {
    val q = query.trim().lowercase()
    val recentCutoffSec = nowEpochSec - 30L * 86_400L
    val filtered = songs.filter { song ->
        val matchesDuration = song.durationMs >= durationFilter.minMs
        val matchesSmart = when (smartFilter) {
            SmartTrackFilter.ALL -> true
            SmartTrackFilter.NEVER_PLAYED -> song.playCount == 0
            SmartTrackFilter.RECENTLY_ADDED -> song.dateAddedSec >= recentCutoffSec
            SmartTrackFilter.FAVORITES -> song.isFavorite
        }
        val matchesQuery = q.isEmpty() ||
            song.title.lowercase().contains(q) ||
            song.artist.lowercase().contains(q) ||
            song.album.lowercase().contains(q)
        matchesDuration && matchesSmart && matchesQuery
    }
    return sortSongsByOrder(filtered, sortOrder)
}

data class RestoredQueuePlan(
    val queue: List<SongEntity>,
    val startIndex: Int,
    val startPositionMs: Long
)

fun resolveRestoredQueue(
    availableSongs: List<SongEntity>,
    persistedQueueIds: List<Long>,
    persistedQueueIndex: Int,
    lastSongId: Long,
    lastPositionMs: Long,
    sortOrder: SongSortOrder
): RestoredQueuePlan? {
    if (availableSongs.isEmpty()) return null
    val byId = availableSongs.associateBy { it.id }

    if (persistedQueueIds.isNotEmpty()) {
        val restoredQueue = mutableListOf<SongEntity>()
        var adjustedIndex = -1
        val safeOldIdx = persistedQueueIndex.coerceIn(0, persistedQueueIds.lastIndex)
        var exactCurrentPreserved = false

        persistedQueueIds.forEachIndexed { oldIdx, songId ->
            val song = byId[songId] ?: return@forEachIndexed
            val newIdx = restoredQueue.size
            restoredQueue.add(song)
            if (oldIdx == safeOldIdx) {
                adjustedIndex = newIdx
                if (song.id == lastSongId || lastSongId == -1L) {
                    exactCurrentPreserved = true
                }
            } else if (adjustedIndex == -1 && oldIdx > safeOldIdx) {
                adjustedIndex = newIdx
            }
        }

        if (restoredQueue.isNotEmpty()) {
            if (lastSongId != -1L && !exactCurrentPreserved) {
                val matchedIdx = restoredQueue.indexOfFirst { it.id == lastSongId }
                if (matchedIdx >= 0) {
                    adjustedIndex = matchedIdx
                    exactCurrentPreserved = true
                }
            }
            val finalIdx = adjustedIndex.coerceIn(0, restoredQueue.lastIndex)
            val finalSong = restoredQueue[finalIdx]
            val safePos = if (exactCurrentPreserved || finalSong.id == lastSongId) {
                val maxDur = finalSong.durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
                lastPositionMs.coerceIn(0L, maxDur)
            } else {
                0L
            }
            return RestoredQueuePlan(
                queue = restoredQueue,
                startIndex = finalIdx,
                startPositionMs = safePos
            )
        }
    }

    val sortedFallback = sortSongsByOrder(availableSongs, sortOrder)
    val fallbackIdx = if (lastSongId != -1L) {
        sortedFallback.indexOfFirst { it.id == lastSongId }.coerceAtLeast(0)
    } else 0
    val chosen = sortedFallback[fallbackIdx]
    val safePos = if (chosen.id == lastSongId) {
        val maxDur = chosen.durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
        lastPositionMs.coerceIn(0L, maxDur)
    } else 0L
    return RestoredQueuePlan(
        queue = sortedFallback,
        startIndex = fallbackIdx,
        startPositionMs = safePos
    )
}
