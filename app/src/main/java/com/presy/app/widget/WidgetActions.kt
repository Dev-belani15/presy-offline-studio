package com.presy.app.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.glance.GlanceId
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.presy.app.data.EbookBookmarkEntity
import com.presy.app.data.EbookFormat
import com.presy.app.data.resolveRestoredQueue
import com.presy.app.data.sortSongsByOrder
import com.presy.app.ui.PresyActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

object PresyWidgetNav {
    const val ACTION_WIDGET_NAV = "com.presy.app.action.WIDGET_NAV"
    const val EXTRA_DESTINATION = "presy_widget_destination"
    const val EXTRA_BOOK_ID = "presy_widget_book_id"

    const val DEST_MUSIC_PLAYER = "MUSIC_PLAYER"
    const val DEST_EBOOK_PLAYER = "EBOOK_PLAYER"
    const val DEST_EBOOK_READER = "EBOOK_READER"

    fun launchAppAction(context: Context, destination: String, bookId: Long = -1L): Action {
        val intent = Intent(context, PresyActivity::class.java).apply {
            action = ACTION_WIDGET_NAV
            data = Uri.parse("presy://widget/$destination/$bookId")
            putExtra(EXTRA_DESTINATION, destination)
            putExtra(EXTRA_BOOK_ID, bookId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return actionStartActivity(intent)
    }
}

private suspend fun loadFilteredWidgetSongs(ep: PresyWidgetEntryPoint): Pair<List<com.presy.app.data.SongEntity>, com.presy.app.data.UserPreferences> {
    val prefs = ep.settingsStore().preferencesFlow.first()
    val allSongs = withContext(Dispatchers.IO) { ep.libraryDao().getAllSongsSync() }
    val excluded = withContext(Dispatchers.IO) {
        ep.libraryDao().observeExcludedFolders().first().map { it.folderPath }.toSet()
    }
    val minDur = if (prefs.hideShortClips) 15_000L else 0L
    val filtered = allSongs.filter { it.folderPath !in excluded && it.durationMs >= minDur }
    val pool = filtered.ifEmpty { allSongs }
    return sortSongsByOrder(pool, prefs.sortOrder) to prefs
}

class MusicPlayPauseAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val ep = PresyWidgetStateUpdater.entryPoint(context)
        val controller = ep.audioPlayerController()
        controller.awaitConnected()
        val current = controller.state.value.currentSong
        var startingPlayback = false
        if (current == null) {
            val (songs, prefs) = loadFilteredWidgetSongs(ep)
            val plan = resolveRestoredQueue(
                availableSongs = songs,
                persistedQueueIds = prefs.queueSongIds,
                persistedQueueIndex = prefs.queueIndex,
                lastSongId = prefs.lastSongId,
                lastPositionMs = prefs.lastPositionMs,
                sortOrder = prefs.sortOrder
            )
            if (plan != null) {
                startingPlayback = true
                withContext(Dispatchers.Main) {
                    ep.ebookTtsPlayer().pause()
                    controller.playSongs(
                        plan.queue,
                        startIndex = plan.startIndex,
                        startPositionMs = plan.startPositionMs,
                        autoPlay = true
                    )
                }
            }
        } else {
            val wasPlaying = controller.state.value.isPlaying
            startingPlayback = !wasPlaying
            withContext(Dispatchers.Main) {
                if (!wasPlaying) {
                    ep.ebookTtsPlayer().pause()
                }
                controller.togglePlayPause()
            }
        }
        if (startingPlayback) {
            controller.awaitPlaybackActive(650L)
        }
        PresyWidgetStateUpdater.syncMusicWidgets(context)
    }
}

class MusicNextAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val ep = PresyWidgetStateUpdater.entryPoint(context)
        val controller = ep.audioPlayerController()
        controller.awaitConnected()
        if (controller.state.value.currentSong == null) {
            val (songs, prefs) = loadFilteredWidgetSongs(ep)
            val plan = resolveRestoredQueue(
                availableSongs = songs,
                persistedQueueIds = prefs.queueSongIds,
                persistedQueueIndex = prefs.queueIndex,
                lastSongId = prefs.lastSongId,
                lastPositionMs = prefs.lastPositionMs,
                sortOrder = prefs.sortOrder
            )
            if (plan != null) {
                val nextIdx = (plan.startIndex + 1) % plan.queue.size
                withContext(Dispatchers.Main) {
                    ep.ebookTtsPlayer().pause()
                    controller.playSongs(plan.queue, startIndex = nextIdx, startPositionMs = 0L, autoPlay = true)
                }
                controller.awaitPlaybackActive(650L)
            }
        } else {
            withContext(Dispatchers.Main) {
                controller.next()
            }
        }
        PresyWidgetStateUpdater.syncMusicWidgets(context)
    }
}

class MusicPrevAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val ep = PresyWidgetStateUpdater.entryPoint(context)
        val controller = ep.audioPlayerController()
        controller.awaitConnected()
        if (controller.state.value.currentSong == null) {
            val (songs, prefs) = loadFilteredWidgetSongs(ep)
            val plan = resolveRestoredQueue(
                availableSongs = songs,
                persistedQueueIds = prefs.queueSongIds,
                persistedQueueIndex = prefs.queueIndex,
                lastSongId = prefs.lastSongId,
                lastPositionMs = prefs.lastPositionMs,
                sortOrder = prefs.sortOrder
            )
            if (plan != null) {
                val prevIdx = if (plan.startIndex > 0) plan.startIndex - 1 else plan.queue.lastIndex
                withContext(Dispatchers.Main) {
                    ep.ebookTtsPlayer().pause()
                    controller.playSongs(plan.queue, startIndex = prevIdx, startPositionMs = 0L, autoPlay = true)
                }
                controller.awaitPlaybackActive(650L)
            }
        } else {
            withContext(Dispatchers.Main) {
                controller.previous()
            }
        }
        PresyWidgetStateUpdater.syncMusicWidgets(context)
    }
}

class MusicShuffleAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val ep = PresyWidgetStateUpdater.entryPoint(context)
        val controller = ep.audioPlayerController()
        controller.awaitConnected()
        withContext(Dispatchers.Main) {
            controller.toggleShuffle()
        }
        PresyWidgetStateUpdater.syncMusicWidgets(context)
    }
}

class MusicRepeatAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val ep = PresyWidgetStateUpdater.entryPoint(context)
        val controller = ep.audioPlayerController()
        controller.awaitConnected()
        withContext(Dispatchers.Main) {
            controller.cycleRepeatMode()
        }
        PresyWidgetStateUpdater.syncMusicWidgets(context)
    }
}

class EbookPlayPauseAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val ep = PresyWidgetStateUpdater.entryPoint(context)
        val tts = ep.ebookTtsPlayer()
        val audio = ep.audioPlayerController()
        val currentState = tts.state.value
        val prefs = runCatching {
            getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)
        }.getOrNull()
        val targetBookId = prefs?.get(PresyEbookPlayerWidgetKeys.BOOK_ID) ?: -1L

        if (currentState.book == null || currentState.document == null) {
            val book = withContext(Dispatchers.IO) {
                (if (targetBookId != -1L) ep.libraryDao().getEbookById(targetBookId) else null)
                    ?: ep.libraryDao().observeAllEbooks().first().firstOrNull()
            } ?: return
            val doc = PresyWidgetBookCache.getOrLoad(book, ep.ebookParser())
            tts.awaitReady(2_500L)
            withContext(Dispatchers.Main) {
                audio.pause()
                tts.openBookAndSpeak(
                    book = book,
                    doc = doc,
                    chapterIndex = book.currentChapterIndex,
                    sentenceIndex = book.currentSentenceIndex,
                    autoPlay = true
                )
            }
        } else {
            val startingPlayback = !currentState.isPlaying
            if (startingPlayback) {
                tts.awaitReady(2_500L)
            }
            withContext(Dispatchers.Main) {
                if (startingPlayback) {
                    audio.pause()
                }
                tts.togglePlayPause()
            }
        }
        PresyWidgetStateUpdater.syncEbookPlayerWidgets(context)
        PresyWidgetStateUpdater.syncEbookReaderWidgets(context)
    }
}

class EbookBack15Action : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val ep = PresyWidgetStateUpdater.entryPoint(context)
        val tts = ep.ebookTtsPlayer()
        if (tts.state.value.book == null || tts.state.value.document == null) {
            val prefs = runCatching {
                getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)
            }.getOrNull()
            val targetBookId = prefs?.get(PresyEbookPlayerWidgetKeys.BOOK_ID) ?: -1L
            val book = withContext(Dispatchers.IO) {
                (if (targetBookId != -1L) ep.libraryDao().getEbookById(targetBookId) else null)
                    ?: ep.libraryDao().observeAllEbooks().first().firstOrNull()
            } ?: return
            val doc = PresyWidgetBookCache.getOrLoad(book, ep.ebookParser())
            withContext(Dispatchers.Main) {
                tts.openBookAndSpeak(
                    book = book,
                    doc = doc,
                    chapterIndex = book.currentChapterIndex,
                    sentenceIndex = book.currentSentenceIndex,
                    autoPlay = false
                )
                tts.skipBackward15s()
            }
        } else {
            withContext(Dispatchers.Main) {
                tts.skipBackward15s()
            }
        }
        PresyWidgetStateUpdater.syncEbookPlayerWidgets(context)
        PresyWidgetStateUpdater.syncEbookReaderWidgets(context)
    }
}

class EbookForward30Action : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val ep = PresyWidgetStateUpdater.entryPoint(context)
        val tts = ep.ebookTtsPlayer()
        if (tts.state.value.book == null || tts.state.value.document == null) {
            val prefs = runCatching {
                getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)
            }.getOrNull()
            val targetBookId = prefs?.get(PresyEbookPlayerWidgetKeys.BOOK_ID) ?: -1L
            val book = withContext(Dispatchers.IO) {
                (if (targetBookId != -1L) ep.libraryDao().getEbookById(targetBookId) else null)
                    ?: ep.libraryDao().observeAllEbooks().first().firstOrNull()
            } ?: return
            val doc = PresyWidgetBookCache.getOrLoad(book, ep.ebookParser())
            withContext(Dispatchers.Main) {
                tts.openBookAndSpeak(
                    book = book,
                    doc = doc,
                    chapterIndex = book.currentChapterIndex,
                    sentenceIndex = book.currentSentenceIndex,
                    autoPlay = false
                )
                tts.skipForward30s()
            }
        } else {
            withContext(Dispatchers.Main) {
                tts.skipForward30s()
            }
        }
        PresyWidgetStateUpdater.syncEbookPlayerWidgets(context)
        PresyWidgetStateUpdater.syncEbookReaderWidgets(context)
    }
}

class EbookReaderPrevLineAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        stepEbookReader(context, glanceId, delta = -1)
    }
}

class EbookReaderNextLineAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        stepEbookReader(context, glanceId, delta = 1)
    }
}

class EbookReaderBookmarkAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val ep = PresyWidgetStateUpdater.entryPoint(context)
        val dao = ep.libraryDao()
        val prefs = runCatching {
            getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)
        }.getOrNull()
        val bookId = prefs?.get(PresyEbookReaderWidgetKeys.BOOK_ID) ?: -1L
        val book = withContext(Dispatchers.IO) {
            if (bookId != -1L) dao.getEbookById(bookId) else null
        } ?: withContext(Dispatchers.IO) { dao.observeAllEbooks().first().firstOrNull() } ?: return

        val chapterTitle = prefs?.get(PresyEbookReaderWidgetKeys.CHAPTER_TITLE)
            ?: "Chapter ${book.currentChapterIndex + 1}"
        val snippet = prefs?.get(PresyEbookReaderWidgetKeys.EXCERPT)
            ?: book.title

        withContext(Dispatchers.IO) {
            val existing = dao.observeEbookBookmarks(book.id).first()
            val isPaged = book.format == EbookFormat.PDF.name || book.format == EbookFormat.CBZ.name
            val matching = existing.filter {
                if (isPaged) it.pageIndex == book.currentPageIndex
                else it.chapterIndex == book.currentChapterIndex
            }
            if (matching.isNotEmpty()) {
                matching.forEach { dao.deleteEbookBookmark(it.id) }
            } else {
                dao.insertEbookBookmark(
                    EbookBookmarkEntity(
                        bookId = book.id,
                        chapterIndex = book.currentChapterIndex,
                        chapterTitle = chapterTitle,
                        pageIndex = book.currentPageIndex,
                        sentenceIndex = book.currentSentenceIndex,
                        snippet = snippet.take(120)
                    )
                )
            }
        }
        PresyWidgetStateUpdater.syncEbookReaderWidgets(context, bookOverride = book)
    }
}

private suspend fun stepEbookReader(context: Context, glanceId: GlanceId, delta: Int) {
    val ep = PresyWidgetStateUpdater.entryPoint(context)
    val dao = ep.libraryDao()
    val prefs = runCatching {
        getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)
    }.getOrNull()
    val bookId = prefs?.get(PresyEbookReaderWidgetKeys.BOOK_ID) ?: -1L
    val book = withContext(Dispatchers.IO) {
        if (bookId != -1L) dao.getEbookById(bookId) else null
    } ?: withContext(Dispatchers.IO) { dao.observeAllEbooks().first().firstOrNull() } ?: return

    val doc = PresyWidgetBookCache.getOrLoad(book, ep.ebookParser())
    val chapters = doc.chapters
    if (chapters.isEmpty()) return

    val isPaged = book.format == EbookFormat.PDF.name || book.format == EbookFormat.CBZ.name
    var chIdx = book.currentChapterIndex.coerceIn(0, chapters.lastIndex)
    var senIdx = book.currentSentenceIndex.coerceAtLeast(0)
    var pgIdx = book.currentPageIndex.coerceIn(0, (doc.totalPages - 1).coerceAtLeast(0))

    if (isPaged) {
        pgIdx = (pgIdx + delta).coerceIn(0, (doc.totalPages - 1).coerceAtLeast(0))
        chIdx = pgIdx.coerceIn(0, chapters.lastIndex)
        senIdx = 0
    } else {
        if (delta > 0) {
            val chSentences = chapters[chIdx].sentences
            if (senIdx + 1 < chSentences.size) {
                senIdx++
            } else if (chIdx + 1 < chapters.size) {
                chIdx++
                senIdx = 0
            }
        } else {
            if (senIdx > 0) {
                senIdx--
            } else if (chIdx > 0) {
                chIdx--
                senIdx = (chapters[chIdx].sentences.size - 1).coerceAtLeast(0)
            }
        }
        pgIdx = chIdx
    }

    val isFinished = book.isFinished || (
        chIdx >= chapters.lastIndex &&
            senIdx >= (chapters[chIdx].sentences.size - 1).coerceAtLeast(0)
        )
    val now = System.currentTimeMillis()
    withContext(Dispatchers.IO) {
        dao.updateEbookProgress(
            bookId = book.id,
            chapterIndex = chIdx,
            sentenceIndex = senIdx,
            pageIndex = pgIdx,
            readAtMs = now,
            isFinished = isFinished
        )
    }

    val updatedBook = book.copy(
        currentChapterIndex = chIdx,
        currentSentenceIndex = senIdx,
        currentPageIndex = pgIdx,
        lastReadAtMs = now,
        isFinished = isFinished
    )

    val tts = ep.ebookTtsPlayer()
    if (tts.state.value.book?.id == updatedBook.id && !tts.state.value.isPlaying) {
        withContext(Dispatchers.Main) {
            tts.openBookAndSpeak(updatedBook, doc, chIdx, senIdx, autoPlay = false)
        }
    }

    val chapter = chapters.getOrNull(chIdx)
    val chapterTitle = chapter?.title?.takeIf { it.isNotBlank() }
        ?: if (isPaged) "Page ${pgIdx + 1}" else "Chapter ${chIdx + 1}"
    val snippet = if (book.format == EbookFormat.CBZ.name) {
        "Comic page ${pgIdx + 1} of ${doc.totalPages.coerceAtLeast(1)} ready — tap Read to view full Spider-Panel artwork."
    } else {
        WidgetTextFormatter.formatExcerpt(
            sentence = chapter?.sentences?.getOrNull(senIdx),
            fallbackChapterText = chapter?.paragraphs?.firstOrNull(),
            maxChars = 190
        )
    }

    PresyWidgetStateUpdater.syncEbookReaderWidgets(
        context = context,
        bookOverride = updatedBook,
        chapterTitleOverride = chapterTitle,
        excerptOverride = snippet
    )
    PresyWidgetStateUpdater.syncEbookPlayerWidgets(context)
}
