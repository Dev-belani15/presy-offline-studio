package com.presy.app.data

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class ScanResult(
    val songs: List<SongEntity>,
    val mediaStoreAccessible: Boolean
)

@Singleton
class AudioLibraryScanner @Inject constructor(
    @ApplicationContext private val context: Context
) {
    suspend fun scanAllAudio(extraTreeUris: List<String> = emptyList()): ScanResult =
        withContext(Dispatchers.IO) {
            val results = LinkedHashMap<Long, SongEntity>()
            val seenPaths = HashSet<String>()
            val seenContentUris = HashSet<String>()
            val (mediaSongs, mediaOk) = scanMediaStore()
            mediaSongs.forEach { song ->
                val normPath = song.filePath.trim().lowercase()
                val normUri = song.contentUri.trim()
                val dupPath = normPath.isNotEmpty() && !seenPaths.add(normPath)
                val dupUri = normUri.isNotEmpty() && !seenContentUris.add(normUri)
                if (!dupPath && !dupUri) {
                    results[song.id] = song
                }
            }
            extraTreeUris.forEach { treeUriStr ->
                runCatching {
                    val treeUri = Uri.parse(treeUriStr)
                    scanSafTree(treeUri).forEach { safSong ->
                        val normUri = safSong.contentUri.trim()
                        val dupUri = normUri.isNotEmpty() && normUri in seenContentUris
                        val dupTrack = results.values.any {
                            it.title.equals(safSong.title, ignoreCase = true) &&
                                kotlin.math.abs(it.durationMs - safSong.durationMs) < 1500L
                        }
                        if (!dupUri && !dupTrack) {
                            if (normUri.isNotEmpty()) seenContentUris.add(normUri)
                            results[safSong.id] = safSong
                        }
                    }
                }
            }
            ScanResult(songs = results.values.toList(), mediaStoreAccessible = mediaOk)
        }

    private fun scanMediaStore(): Pair<List<SongEntity>, Boolean> {
        val songs = mutableListOf<SongEntity>()
        var accessible = false
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.TRACK)
            add(MediaStore.Audio.Media.YEAR)
            add(MediaStore.Audio.Media.DATA)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.DATE_MODIFIED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.ALBUM_ARTIST)
                add(MediaStore.Audio.Media.GENRE)
                add(MediaStore.Audio.Media.DISC_NUMBER)
            }
        }.toTypedArray()

        val selection = buildString {
            append("(${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.MIME_TYPE} LIKE 'audio/%') ")
            append("AND ${MediaStore.Audio.Media.IS_RINGTONE} = 0 ")
            append("AND ${MediaStore.Audio.Media.IS_NOTIFICATION} = 0 ")
            append("AND ${MediaStore.Audio.Media.IS_ALARM} = 0")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                append(" AND ${MediaStore.Audio.Media.IS_PENDING} = 0")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                append(" AND ${MediaStore.Audio.Media.IS_TRASHED} = 0")
            }
        }
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        runCatching {
            context.contentResolver.query(collection, projection, selection, null, sortOrder)?.use { cursor ->
                accessible = true
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val trackCol = cursor.getColumnIndex(MediaStore.Audio.Media.TRACK)
                val yearCol = cursor.getColumnIndex(MediaStore.Audio.Media.YEAR)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val addedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val modifiedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1
                val albumArtistCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ARTIST)
                } else -1
                val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
                } else -1
                val discCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.DISC_NUMBER)
                } else -1

                val artworkBaseUri = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    Uri.parse("content://media/external/audio/albumart")
                } else null

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val durationMs = if (durationCol >= 0) cursor.getLong(durationCol) else 0L
                    val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    if (durationMs <= 0L || size <= 0L) continue

                    val rawTitle = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Unknown Track"
                    val rawArtist = if (artistCol >= 0) cursor.getString(artistCol) else null
                    val artist = rawArtist?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Artist"
                    val rawAlbum = if (albumCol >= 0) cursor.getString(albumCol) else null
                    val album = rawAlbum?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Album"
                    val albumId = if (albumIdCol >= 0) cursor.getLong(albumIdCol) else 0L
                    val albumArtUri = if (artworkBaseUri != null && albumId > 0L) {
                        ContentUris.withAppendedId(artworkBaseUri, albumId).toString()
                    } else ""
                    val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id).toString()
                    val filePath = if (dataCol >= 0) cursor.getString(dataCol).orEmpty() else ""
                    val relPath = if (relPathCol >= 0) cursor.getString(relPathCol).orEmpty() else ""
                    val folderPath = when {
                        filePath.isNotBlank() -> File(filePath).parent ?: "/Music"
                        relPath.isNotBlank() -> relPath.trimEnd('/')
                        else -> "/Music"
                    }
                    val albumArtist = if (albumArtistCol >= 0) cursor.getString(albumArtistCol).orEmpty().ifBlank { artist } else artist
                    val genre = if (genreCol >= 0) cursor.getString(genreCol).orEmpty().ifBlank { "Offline Audio" } else "Offline Audio"
                    val rawTrack = if (trackCol >= 0) cursor.getInt(trackCol) else 0
                    val trackNum = if (rawTrack >= 1000) rawTrack % 1000 else rawTrack
                    val discNum = if (discCol >= 0) cursor.getInt(discCol) else if (rawTrack >= 1000) rawTrack / 1000 else 1
                    val year = if (yearCol >= 0) cursor.getInt(yearCol) else 0
                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty().ifBlank { "audio/mpeg" } else "audio/mpeg"
                    val dateAdded = if (addedCol >= 0) cursor.getLong(addedCol) else 0L
                    val dateModified = if (modifiedCol >= 0) cursor.getLong(modifiedCol) else 0L
                    val bitrate = if (size > 0L && durationMs > 0L) ((size * 8L) / durationMs).toInt().coerceAtLeast(0) else 0
                    val looksLikeAudiobook = mime.contains("m4b", ignoreCase = true) ||
                        filePath.endsWith(".m4b", ignoreCase = true) ||
                        folderPath.contains("audiobook", ignoreCase = true) ||
                        genre.contains("audiobook", ignoreCase = true) ||
                        durationMs >= 20L * 60_000L

                    songs.add(
                        SongEntity(
                            id = id,
                            title = rawTitle,
                            artist = artist,
                            album = album,
                            albumId = albumId,
                            albumArtist = albumArtist,
                            genre = genre,
                            durationMs = durationMs,
                            trackNumber = trackNum,
                            discNumber = discNum,
                            year = year,
                            contentUri = contentUri,
                            albumArtUri = albumArtUri,
                            folderPath = folderPath,
                            filePath = filePath,
                            fileSize = size,
                            mimeType = mime,
                            bitrate = bitrate,
                            dateAddedSec = dateAdded,
                            dateModifiedSec = dateModified,
                            sourceType = "MEDIASTORE",
                            isAudiobook = looksLikeAudiobook
                        )
                    )
                }
            }
        }
        return songs to accessible
    }

    private fun scanSafTree(treeUri: Uri): List<SongEntity> {
        val songs = mutableListOf<SongEntity>()
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val queue = ArrayDeque<Pair<String, String>>()
        queue.add(rootDocId to (rootDocId.substringAfterLast(':', rootDocId)))

        while (queue.isNotEmpty()) {
            val (docId, folderLabel) = queue.removeFirst()
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            )
            runCatching {
                context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    val modCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                    while (cursor.moveToNext()) {
                        val childId = cursor.getString(idCol)
                        val name = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else childId
                        val mime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else ""
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            queue.add(childId to "$folderLabel/$name")
                        } else if (mime.startsWith("audio/") || name.endsWith(".mp3", true) || name.endsWith(".flac", true) || name.endsWith(".m4a", true) || name.endsWith(".m4b", true) || name.endsWith(".wav", true) || name.endsWith(".ogg", true)) {
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                            val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                            val modifiedSec = (if (modCol >= 0) cursor.getLong(modCol) else System.currentTimeMillis()) / 1000L
                            val extracted = extractSafAudioMetadata(docUri, name, folderLabel, mime, size, modifiedSec)
                            if (extracted != null) {
                                songs.add(extracted)
                            }
                        }
                    }
                }
            }
        }
        return songs
    }

    private fun extractSafAudioMetadata(
        docUri: Uri,
        fileName: String,
        folderLabel: String,
        mime: String,
        size: Long,
        modifiedSec: Long
    ): SongEntity? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, docUri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            if (durationMs <= 0L) return null
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() } ?: fileName.substringBeforeLast('.')
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() } ?: "Unknown Artist"
            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.takeIf { it.isNotBlank() } ?: folderLabel.substringAfterLast('/')
            val genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                ?.takeIf { it.isNotBlank() } ?: "Offline Audio"
            val bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toIntOrNull()?.div(1000) ?: 0
            val year = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)?.toIntOrNull() ?: 0
            val syntheticId = fnv1aNegativeId(docUri.toString())
            val looksLikeAudiobook = fileName.endsWith(".m4b", ignoreCase = true) ||
                folderLabel.contains("audiobook", ignoreCase = true) ||
                genre.contains("audiobook", ignoreCase = true) ||
                durationMs >= 20L * 60_000L

            SongEntity(
                id = syntheticId,
                title = title,
                artist = artist,
                album = album,
                albumId = 0L,
                albumArtist = artist,
                genre = genre,
                durationMs = durationMs,
                trackNumber = 0,
                discNumber = 1,
                year = year,
                contentUri = docUri.toString(),
                albumArtUri = "",
                folderPath = folderLabel,
                filePath = "",
                fileSize = size,
                mimeType = mime.ifBlank { "audio/mpeg" },
                bitrate = bitrate,
                dateAddedSec = modifiedSec,
                dateModifiedSec = modifiedSec,
                sourceType = "SAF",
                isAudiobook = looksLikeAudiobook
            )
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun fnv1aNegativeId(input: String): Long {
        var hash = -3750763034362895579L // 0xcbf29ce484222325UL.toLong()
        for (ch in input) {
            hash = hash xor ch.code.toLong()
            hash *= 1099511628211L
        }
        val positive = hash and Long.MAX_VALUE
        return -positive.coerceAtLeast(1L)
    }

    fun tryReadSidecarLrc(song: SongEntity): String? {
        if (song.filePath.isBlank()) return null
        return runCatching {
            val audioFile = File(song.filePath)
            val parent = audioFile.parentFile ?: return null
            if (!audioFile.exists()) return null
            val lrcFile = File(parent, "${audioFile.nameWithoutExtension}.lrc")
            if (lrcFile.exists() && lrcFile.isFile && lrcFile.canRead()) lrcFile.readText() else null
        }.getOrNull()
    }
}
