package com.presy.app.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        SongEntity::class,
        PlaylistEntity::class,
        PlaylistSongCrossRef::class,
        ListeningSessionEntity::class,
        LyricsEntity::class,
        WatchedFolderEntity::class,
        ExcludedFolderEntity::class,
        AudioBookmarkEntity::class,
        EbookEntity::class,
        EbookBookmarkEntity::class,
        EbookHighlightEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class LibraryDatabase : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao
}
