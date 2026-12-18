package com.presy.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryDao {

    @Query("SELECT * FROM songs ORDER BY title COLLATE NOCASE ASC")
    fun observeAllSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs ORDER BY title COLLATE NOCASE ASC")
    suspend fun getAllSongsSync(): List<SongEntity>

    @Query("SELECT * FROM songs WHERE id IN (:ids)")
    suspend fun getSongsByIds(ids: List<Long>): List<SongEntity>

    @Query("SELECT * FROM songs WHERE id = :songId LIMIT 1")
    suspend fun getSongById(songId: Long): SongEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSongs(songs: List<SongEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSong(song: SongEntity)

    @Query("DELETE FROM songs WHERE id IN (:ids)")
    suspend fun deleteSongsByIds(ids: List<Long>)

    @Transaction
    suspend fun syncScannedSongs(scanned: List<SongEntity>) {
        val existingById = getAllSongsSync().associateBy { it.id }
        val merged = scanned.map { fresh ->
            val old = existingById[fresh.id]
            if (old != null) {
                fresh.copy(
                    isFavorite = old.isFavorite,
                    playCount = old.playCount,
                    lastPlayedAtMs = old.lastPlayedAtMs,
                    lastResumePositionMs = old.lastResumePositionMs,
                    isAudiobook = old.isAudiobook,
                    customArtUri = old.customArtUri
                )
            } else {
                fresh
            }
        }
        val incomingIds = merged.map { it.id }.toSet()
        val staleIds = existingById.keys.filter { it !in incomingIds }
        if (staleIds.isNotEmpty()) {
            staleIds.chunked(500).forEach { deleteSongsByIds(it) }
        }
        if (merged.isNotEmpty()) {
            merged.chunked(500).forEach { upsertSongs(it) }
        }
    }

    @Query("UPDATE songs SET isFavorite = :favorite WHERE id = :songId")
    suspend fun setFavorite(songId: Long, favorite: Boolean)

    @Query("UPDATE songs SET playCount = playCount + 1, lastPlayedAtMs = :playedAtMs WHERE id = :songId")
    suspend fun incrementPlayCount(songId: Long, playedAtMs: Long)

    @Query("UPDATE songs SET lastResumePositionMs = :positionMs, lastPlayedAtMs = :playedAtMs WHERE id = :songId")
    suspend fun updateResumePosition(songId: Long, positionMs: Long, playedAtMs: Long)

    @Query("UPDATE songs SET title = :title, artist = :artist, album = :album, genre = :genre WHERE id = :songId")
    suspend fun updateSongMetadata(songId: Long, title: String, artist: String, album: String, genre: String)

    @Query("UPDATE songs SET customArtUri = :artUri WHERE id = :songId")
    suspend fun updateSongCustomArt(songId: Long, artUri: String)

    @Query("UPDATE songs SET customArtUri = :artUri WHERE album = :albumName")
    suspend fun updateAlbumCustomArt(albumName: String, artUri: String)

    @Query("UPDATE songs SET isAudiobook = :isAudiobook WHERE id = :songId")
    suspend fun setSongAudiobook(songId: Long, isAudiobook: Boolean)

    @Transaction
    suspend fun batchUpdateSongTags(songIds: List<Long>, artist: String?, album: String?, genre: String?) {
        val current = getAllSongsSync().filter { it.id in songIds }
        val updated = current.map { s ->
            s.copy(
                artist = artist?.takeIf { it.isNotBlank() } ?: s.artist,
                album = album?.takeIf { it.isNotBlank() } ?: s.album,
                genre = genre?.takeIf { it.isNotBlank() } ?: s.genre
            )
        }
        if (updated.isNotEmpty()) upsertSongs(updated)
    }

    // Audio Bookmarks
    @Query("SELECT * FROM audio_bookmarks WHERE songId = :songId ORDER BY positionMs ASC")
    fun observeAudioBookmarks(songId: Long): Flow<List<AudioBookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAudioBookmark(bookmark: AudioBookmarkEntity): Long

    @Query("DELETE FROM audio_bookmarks WHERE id = :id")
    suspend fun deleteAudioBookmark(id: Long)

    // Playlists
    @Query(
        """
        SELECT p.id, p.name, p.createdAtMs, p.updatedAtMs, COUNT(ps.songId) AS songCount
        FROM playlists p
        LEFT JOIN playlist_songs ps ON p.id = ps.playlistId
        GROUP BY p.id
        ORDER BY p.updatedAtMs DESC
        """
    )
    fun observePlaylists(): Flow<List<PlaylistWithCount>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name, updatedAtMs = :updatedAtMs WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, name: String, updatedAtMs: Long = System.currentTimeMillis())

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query(
        """
        SELECT s.* FROM songs s
        INNER JOIN playlist_songs ps ON s.id = ps.songId
        WHERE ps.playlistId = :playlistId
        ORDER BY ps.position ASC
        """
    )
    fun observeSongsInPlaylist(playlistId: Long): Flow<List<SongEntity>>

    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun getMaxPlaylistPosition(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistSongRefs(refs: List<PlaylistSongCrossRef>)

    @Query("UPDATE playlists SET updatedAtMs = :updatedAtMs WHERE id = :playlistId")
    suspend fun touchPlaylist(playlistId: Long, updatedAtMs: Long = System.currentTimeMillis())

    @Transaction
    suspend fun addSongsToPlaylist(playlistId: Long, songIds: List<Long>) {
        var nextPos = getMaxPlaylistPosition(playlistId) + 1
        val refs = songIds.distinct().map { songId ->
            PlaylistSongCrossRef(playlistId = playlistId, songId = songId, position = nextPos++)
        }
        insertPlaylistSongRefs(refs)
        touchPlaylist(playlistId)
    }

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long)

    @Query("SELECT * FROM playlist_songs WHERE playlistId = :playlistId ORDER BY position ASC")
    suspend fun getPlaylistRefsSync(playlistId: Long): List<PlaylistSongCrossRef>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylistRefs(refs: List<PlaylistSongCrossRef>)

    @Transaction
    suspend fun moveSongInPlaylist(playlistId: Long, fromIndex: Int, toIndex: Int) {
        val list = getPlaylistRefsSync(playlistId).toMutableList()
        if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) return
        val item = list.removeAt(fromIndex)
        list.add(toIndex, item)
        val reindexed = list.mapIndexed { idx, ref -> ref.copy(position = idx) }
        upsertPlaylistRefs(reindexed)
        touchPlaylist(playlistId)
    }

    // Lyrics
    @Query("SELECT * FROM lyrics WHERE songId = :songId LIMIT 1")
    fun observeLyrics(songId: Long): Flow<LyricsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLyrics(lyrics: LyricsEntity)

    // Folders
    @Query("SELECT * FROM watched_folders ORDER BY addedAtMs DESC")
    fun observeWatchedFolders(): Flow<List<WatchedFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatchedFolder(folder: WatchedFolderEntity)

    @Query("DELETE FROM watched_folders WHERE treeUri = :treeUri")
    suspend fun removeWatchedFolder(treeUri: String)

    @Query("SELECT * FROM excluded_folders")
    fun observeExcludedFolders(): Flow<List<ExcludedFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addExcludedFolder(folder: ExcludedFolderEntity)

    @Query("DELETE FROM excluded_folders WHERE folderPath = :folderPath")
    suspend fun removeExcludedFolder(folderPath: String)

    // eBooks
    @Query("SELECT * FROM ebooks ORDER BY lastReadAtMs DESC, dateAddedMs DESC")
    fun observeAllEbooks(): Flow<List<EbookEntity>>

    @Query("SELECT * FROM ebooks WHERE id = :bookId LIMIT 1")
    fun observeEbook(bookId: Long): Flow<EbookEntity?>

    @Query("SELECT * FROM ebooks WHERE id = :bookId LIMIT 1")
    suspend fun getEbookById(bookId: Long): EbookEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEbook(book: EbookEntity)

    @Query("DELETE FROM ebooks WHERE id = :bookId")
    suspend fun deleteEbook(bookId: Long)

    @Query(
        """
        UPDATE ebooks
        SET currentChapterIndex = :chapterIndex,
            currentSentenceIndex = :sentenceIndex,
            currentPageIndex = :pageIndex,
            lastReadAtMs = :readAtMs,
            isFinished = :isFinished
        WHERE id = :bookId
        """
    )
    suspend fun updateEbookProgress(
        bookId: Long,
        chapterIndex: Int,
        sentenceIndex: Int,
        pageIndex: Int,
        readAtMs: Long,
        isFinished: Boolean
    )

    @Query("UPDATE ebooks SET customCoverUri = :coverUri WHERE id = :bookId")
    suspend fun updateEbookCustomCover(bookId: Long, coverUri: String)

    @Query("UPDATE ebooks SET isFavorite = :favorite WHERE id = :bookId")
    suspend fun setEbookFavorite(bookId: Long, favorite: Boolean)

    @Query("UPDATE ebooks SET title = :title, author = :author, genre = :genre WHERE id = :bookId")
    suspend fun updateEbookMetadata(bookId: Long, title: String, author: String, genre: String)

    // eBook Bookmarks
    @Query("SELECT * FROM ebook_bookmarks WHERE bookId = :bookId ORDER BY createdAtMs DESC")
    fun observeEbookBookmarks(bookId: Long): Flow<List<EbookBookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEbookBookmark(bookmark: EbookBookmarkEntity): Long

    @Query("DELETE FROM ebook_bookmarks WHERE id = :id")
    suspend fun deleteEbookBookmark(id: Long)

    // eBook Highlights & Notes
    @Query("SELECT * FROM ebook_highlights WHERE bookId = :bookId ORDER BY chapterIndex ASC, sentenceIndex ASC")
    fun observeEbookHighlights(bookId: Long): Flow<List<EbookHighlightEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEbookHighlight(highlight: EbookHighlightEntity): Long

    @Query("DELETE FROM ebook_highlights WHERE id = :id")
    suspend fun deleteEbookHighlight(id: Long)

    // Listening & Reading Stats
    @Insert
    suspend fun insertListeningSession(session: ListeningSessionEntity)

    @Query("SELECT COALESCE(SUM(listenedMs), 0) FROM listening_sessions")
    fun observeTotalListeningMs(): Flow<Long>

    @Query("SELECT dayKey, COALESCE(SUM(listenedMs), 0) AS totalMs FROM listening_sessions GROUP BY dayKey ORDER BY dayKey DESC LIMIT 30")
    fun observeDailyListeningStats(): Flow<List<DailyListenStat>>

    @Query("SELECT dayKey, mediaType, COALESCE(SUM(listenedMs), 0) AS totalMs FROM listening_sessions GROUP BY dayKey, mediaType ORDER BY dayKey DESC LIMIT 90")
    fun observeDailyMediaStats(): Flow<List<DailyMediaStat>>

    @Query("SELECT artist AS name, COALESCE(SUM(listenedMs), 0) AS totalMs FROM listening_sessions WHERE artist != '' GROUP BY artist ORDER BY totalMs DESC LIMIT 5")
    fun observeTopArtistsStats(): Flow<List<NameDurationStat>>

    @Query("SELECT genre AS name, COALESCE(SUM(listenedMs), 0) AS totalMs FROM listening_sessions WHERE genre != '' GROUP BY genre ORDER BY totalMs DESC LIMIT 5")
    fun observeTopGenresStats(): Flow<List<NameDurationStat>>

    @Query("DELETE FROM listening_sessions")
    suspend fun clearListeningSessions()

    @Query("UPDATE songs SET playCount = 0, lastPlayedAtMs = 0, lastResumePositionMs = 0")
    suspend fun resetPlayHistoryOnSongs()

    @Transaction
    suspend fun clearAllListeningHistory() {
        clearListeningSessions()
        resetPlayHistoryOnSongs()
    }
}
