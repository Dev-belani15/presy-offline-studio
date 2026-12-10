package com.presy.app.widget

import android.content.Context
import android.util.Log
import android.util.LruCache
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import com.presy.app.data.EbookEntity
import com.presy.app.data.EbookFormat
import com.presy.app.data.EbookParser
import com.presy.app.data.LibraryDao
import com.presy.app.data.ParsedBookDocument
import com.presy.app.data.SettingsStore
import com.presy.app.player.AudioPlayerController
import com.presy.app.player.EbookTtsPlayer
import com.presy.app.utils.TimeFormatters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@EntryPoint
@InstallIn(SingletonComponent::class)
interface PresyWidgetEntryPoint {
    fun audioPlayerController(): AudioPlayerController
    fun ebookTtsPlayer(): EbookTtsPlayer
    fun libraryDao(): LibraryDao
    fun settingsStore(): SettingsStore
    fun ebookParser(): EbookParser
}

object WidgetTextFormatter {
    fun formatExcerpt(
        sentence: String?,
        fallbackChapterText: String? = null,
        maxChars: Int = 185
    ): String {
        val raw = sequenceOf(sentence, fallbackChapterText)
            .mapNotNull { it?.replace(Regex("\\s+"), " ")?.trim() }
            .firstOrNull { it.isNotBlank() }
            ?: return "Import an EPUB, PDF, TXT, or CBZ book in PRESY to read right from your home screen."

        if (raw.length <= maxChars) return raw
        val sliced = raw.take(maxChars - 1)
        val lastSpace = sliced.lastIndexOf(' ')
        val clean = if (lastSpace > maxChars / 2) sliced.substring(0, lastSpace) else sliced
        return "$clean…"
    }

    fun formatProgress(
        format: String,
        chapterIndex: Int,
        totalChapters: Int,
        pageIndex: Int,
        totalPages: Int,
        isFinished: Boolean
    ): Pair<String, Int> {
        val isPaged = format == EbookFormat.PDF.name || format == EbookFormat.CBZ.name
        val total = if (isPaged) totalPages.coerceAtLeast(1) else totalChapters.coerceAtLeast(1)
        val current = if (isPaged) (pageIndex + 1).coerceIn(1, total) else (chapterIndex + 1).coerceIn(1, total)
        val pct = if (isFinished) {
            100
        } else if (total <= 1) {
            0
        } else {
            ((current.toFloat() / total.toFloat()) * 100f).toInt().coerceIn(0, 100)
        }
        val label = if (isPaged) {
            "Pg $current/$total • $pct%"
        } else {
            "Ch $current/$total • $pct%"
        }
        return label to pct
    }
}

object PresyWidgetBookCache {
    private val cache = LruCache<Long, ParsedBookDocument>(4)

    suspend fun getOrLoad(book: EbookEntity, parser: EbookParser): ParsedBookDocument {
        synchronized(cache) {
            cache.get(book.id)?.let { return it }
        }
        val doc = parser.loadBookDocument(book)
        synchronized(cache) {
            cache.put(book.id, doc)
        }
        return doc
    }

    fun invalidate(bookId: Long) {
        synchronized(cache) {
            cache.remove(bookId)
        }
    }
}

object PresyMusicWidgetKeys {
    val REVISION = intPreferencesKey("music_revision")
    val SONG_ID = longPreferencesKey("music_song_id")
    val TITLE = stringPreferencesKey("music_title")
    val ARTIST = stringPreferencesKey("music_artist")
    val ALBUM = stringPreferencesKey("music_album")
    val IS_PLAYING = booleanPreferencesKey("music_is_playing")
    val SHUFFLE = booleanPreferencesKey("music_shuffle")
    val REPEAT_MODE = intPreferencesKey("music_repeat_mode")
    val ART_URI = stringPreferencesKey("music_art_uri")
    val CONTENT_URI = stringPreferencesKey("music_content_uri")
    val TIME_LABEL = stringPreferencesKey("music_time_label")
    val HAS_TRACK = booleanPreferencesKey("music_has_track")
    val WIDGET_STYLE = stringPreferencesKey("music_widget_style")
}

object PresyEbookPlayerWidgetKeys {
    val REVISION = intPreferencesKey("ebook_player_revision")
    val BOOK_ID = longPreferencesKey("ebook_player_book_id")
    val TITLE = stringPreferencesKey("ebook_player_title")
    val AUTHOR = stringPreferencesKey("ebook_player_author")
    val CHAPTER_LABEL = stringPreferencesKey("ebook_player_chapter_label")
    val EXCERPT = stringPreferencesKey("ebook_player_excerpt")
    val COVER_PATH = stringPreferencesKey("ebook_player_cover_path")
    val IS_PLAYING = booleanPreferencesKey("ebook_player_is_playing")
    val PROGRESS_PCT = intPreferencesKey("ebook_player_progress_pct")
    val HAS_BOOK = booleanPreferencesKey("ebook_player_has_book")
    val WIDGET_STYLE = stringPreferencesKey("ebook_player_widget_style")
}

object PresyEbookReaderWidgetKeys {
    val REVISION = intPreferencesKey("ebook_reader_revision")
    val BOOK_ID = longPreferencesKey("ebook_reader_book_id")
    val TITLE = stringPreferencesKey("ebook_reader_title")
    val AUTHOR = stringPreferencesKey("ebook_reader_author")
    val FORMAT = stringPreferencesKey("ebook_reader_format")
    val CHAPTER_INDEX = intPreferencesKey("ebook_reader_chapter_idx")
    val SENTENCE_INDEX = intPreferencesKey("ebook_reader_sentence_idx")
    val PAGE_INDEX = intPreferencesKey("ebook_reader_page_idx")
    val CHAPTER_TITLE = stringPreferencesKey("ebook_reader_chapter_title")
    val EXCERPT = stringPreferencesKey("ebook_reader_excerpt")
    val PROGRESS_LABEL = stringPreferencesKey("ebook_reader_progress_label")
    val PROGRESS_PCT = intPreferencesKey("ebook_reader_progress_pct")
    val COVER_PATH = stringPreferencesKey("ebook_reader_cover_path")
    val IS_BOOKMARKED = booleanPreferencesKey("ebook_reader_is_bookmarked")
    val HAS_BOOK = booleanPreferencesKey("ebook_reader_has_book")
    val WIDGET_STYLE = stringPreferencesKey("ebook_reader_widget_style")
}

object PresyWidgetStateUpdater {
    private const val TAG = "PresyWidgetUpdater"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncLock = Any()
    private var musicSyncJob: Job? = null
    private var ebookSyncJob: Job? = null

    fun entryPoint(context: Context): PresyWidgetEntryPoint =
        EntryPointAccessors.fromApplication(context.applicationContext, PresyWidgetEntryPoint::class.java)

    fun scheduleMusicSync(context: Context, debounceMs: Long = 150L) {
        val appCtx = context.applicationContext
        synchronized(syncLock) {
            musicSyncJob?.cancel()
            musicSyncJob = scope.launch {
                if (debounceMs > 0L) delay(debounceMs)
                runCatching { syncMusicWidgets(appCtx) }
                    .onFailure { Log.w(TAG, "syncMusicWidgets failed", it) }
            }
        }
    }

    fun scheduleEbookSync(context: Context, debounceMs: Long = 150L) {
        val appCtx = context.applicationContext
        synchronized(syncLock) {
            ebookSyncJob?.cancel()
            ebookSyncJob = scope.launch {
                if (debounceMs > 0L) delay(debounceMs)
                runCatching {
                    syncEbookPlayerWidgets(appCtx)
                    syncEbookReaderWidgets(appCtx)
                }.onFailure { Log.w(TAG, "syncEbookWidgets failed", it) }
            }
        }
    }

    suspend fun syncMusicWidgets(context: Context) {
        val appCtx = context.applicationContext
        val glanceManager = GlanceAppWidgetManager(appCtx)
        val glanceIds = glanceManager.getGlanceIds(PresyMusicWidget::class.java)
        if (glanceIds.isEmpty()) return

        val ep = entryPoint(appCtx)
        val userPrefs = ep.settingsStore().preferencesFlow.first()
        val playback = ep.audioPlayerController().state.value
        val activeSong = playback.currentSong ?: run {
            val dao = ep.libraryDao()
            val lastSong = if (userPrefs.lastSongId != -1L) {
                dao.getSongById(userPrefs.lastSongId)
            } else {
                null
            }
            lastSong ?: dao.getAllSongsSync().firstOrNull()
        }

        val artUri = activeSong?.effectiveArtUri.orEmpty()
        val contentUri = activeSong?.contentUri.orEmpty()
        if (activeSong != null) {
            resolveAudioArtworkBitmap(
                context = appCtx,
                albumArtUri = artUri,
                contentUri = contentUri,
                distinctImageCount = 2,
                maxWidthDp = 88,
                maxHeightDp = 88
            )
        }

        val posMs = if (playback.currentSong != null) playback.positionMs else activeSong?.lastResumePositionMs ?: 0L
        val durMs = if (playback.currentSong != null) playback.durationMs else activeSong?.durationMs ?: 0L
        val timeLabel = if (activeSong != null && durMs > 0L) {
            "${TimeFormatters.formatDuration(posMs)} / ${TimeFormatters.formatDuration(durMs)}"
        } else if (activeSong != null) {
            activeSong.album
        } else {
            "100% Offline Audio"
        }
        val shuffleEnabled = if (playback.currentSong != null) playback.shuffleEnabled else userPrefs.shuffleEnabled
        val repeatMode = if (playback.currentSong != null) playback.repeatMode else userPrefs.repeatMode

        val widget = PresyMusicWidget()
        for (glanceId in glanceIds) {
            updateAppWidgetState(appCtx, glanceId) { prefs ->
                prefs[PresyMusicWidgetKeys.REVISION] = (prefs[PresyMusicWidgetKeys.REVISION] ?: 0) + 1
                prefs[PresyMusicWidgetKeys.SONG_ID] = activeSong?.id ?: -1L
                prefs[PresyMusicWidgetKeys.TITLE] = activeSong?.title ?: "Tap to Scan Music"
                prefs[PresyMusicWidgetKeys.ARTIST] = activeSong?.artist ?: "No track queued yet"
                prefs[PresyMusicWidgetKeys.ALBUM] = activeSong?.album ?: "PRESY"
                prefs[PresyMusicWidgetKeys.IS_PLAYING] = playback.isPlaying
                prefs[PresyMusicWidgetKeys.SHUFFLE] = shuffleEnabled
                prefs[PresyMusicWidgetKeys.REPEAT_MODE] = repeatMode
                prefs[PresyMusicWidgetKeys.ART_URI] = artUri
                prefs[PresyMusicWidgetKeys.CONTENT_URI] = contentUri
                prefs[PresyMusicWidgetKeys.TIME_LABEL] = timeLabel
                prefs[PresyMusicWidgetKeys.HAS_TRACK] = activeSong != null
                prefs[PresyMusicWidgetKeys.WIDGET_STYLE] = userPrefs.widgetThemeStyle.name
            }
            widget.update(appCtx, glanceId)
        }
    }

    suspend fun syncEbookPlayerWidgets(context: Context) {
        val appCtx = context.applicationContext
        val glanceManager = GlanceAppWidgetManager(appCtx)
        val glanceIds = glanceManager.getGlanceIds(PresyEbookPlayerWidget::class.java)
        if (glanceIds.isEmpty()) return

        val ep = entryPoint(appCtx)
        val ttsState = ep.ebookTtsPlayer().state.value
        val dao = ep.libraryDao()
        val book = ttsState.book ?: dao.observeAllEbooks().first().firstOrNull()
        val doc = when {
            book == null -> null
            ttsState.book?.id == book.id && ttsState.document != null -> ttsState.document
            else -> runCatching { PresyWidgetBookCache.getOrLoad(book, ep.ebookParser()) }.getOrNull()
        }

        val chIdx = if (ttsState.book?.id == book?.id) ttsState.chapterIndex else book?.currentChapterIndex ?: 0
        val senIdx = if (ttsState.book?.id == book?.id) ttsState.sentenceIndex else book?.currentSentenceIndex ?: 0
        val chapter = doc?.chapters?.getOrNull(chIdx)
        val chapterTitle = chapter?.title?.takeIf { it.isNotBlank() }
            ?: "Chapter ${chIdx + 1}"
        val sentence = chapter?.sentences?.getOrNull(senIdx)
        val excerpt = if (book == null) {
            "Import an EPUB, PDF, or TXT book to listen offline with TTS narration."
        } else {
            WidgetTextFormatter.formatExcerpt(
                sentence = sentence,
                fallbackChapterText = chapter?.paragraphs?.firstOrNull(),
                maxChars = 115
            )
        }
        val (_, pct) = if (book != null) {
            WidgetTextFormatter.formatProgress(
                format = book.format,
                chapterIndex = chIdx,
                totalChapters = doc?.chapters?.size ?: book.totalChapters,
                pageIndex = book.currentPageIndex,
                totalPages = doc?.totalPages ?: book.totalPages,
                isFinished = book.isFinished
            )
        } else {
            "" to 0
        }

        val coverPath = book?.effectiveCoverModel.orEmpty()
        if (coverPath.isNotBlank()) {
            resolveBookCoverBitmap(appCtx, coverPath, distinctImageCount = 2, maxWidthDp = 84, maxHeightDp = 108)
        }

        val userPrefs = ep.settingsStore().preferencesFlow.first()
        val widget = PresyEbookPlayerWidget()
        for (glanceId in glanceIds) {
            updateAppWidgetState(appCtx, glanceId) { prefs ->
                prefs[PresyEbookPlayerWidgetKeys.REVISION] = (prefs[PresyEbookPlayerWidgetKeys.REVISION] ?: 0) + 1
                prefs[PresyEbookPlayerWidgetKeys.BOOK_ID] = book?.id ?: -1L
                prefs[PresyEbookPlayerWidgetKeys.TITLE] = book?.title ?: "No eBook Selected"
                prefs[PresyEbookPlayerWidgetKeys.AUTHOR] = book?.author ?: "PRESY Voice"
                prefs[PresyEbookPlayerWidgetKeys.CHAPTER_LABEL] = if (book != null) "$chapterTitle • $pct%" else "Offline eBook TTS"
                prefs[PresyEbookPlayerWidgetKeys.EXCERPT] = excerpt
                prefs[PresyEbookPlayerWidgetKeys.COVER_PATH] = coverPath
                prefs[PresyEbookPlayerWidgetKeys.IS_PLAYING] = ttsState.isPlaying
                prefs[PresyEbookPlayerWidgetKeys.PROGRESS_PCT] = pct
                prefs[PresyEbookPlayerWidgetKeys.HAS_BOOK] = book != null
                prefs[PresyEbookPlayerWidgetKeys.WIDGET_STYLE] = userPrefs.widgetThemeStyle.name
            }
            widget.update(appCtx, glanceId)
        }
    }

    suspend fun syncEbookReaderWidgets(
        context: Context,
        bookOverride: EbookEntity? = null,
        chapterTitleOverride: String? = null,
        excerptOverride: String? = null
    ) {
        val appCtx = context.applicationContext
        val glanceManager = GlanceAppWidgetManager(appCtx)
        val glanceIds = glanceManager.getGlanceIds(PresyEbookReaderWidget::class.java)
        if (glanceIds.isEmpty()) return

        val ep = entryPoint(appCtx)
        val dao = ep.libraryDao()
        val ttsBook = ep.ebookTtsPlayer().state.value.book
        val book = bookOverride ?: dao.observeAllEbooks().first().firstOrNull() ?: ttsBook

        val doc = if (book != null && excerptOverride == null) {
            runCatching { PresyWidgetBookCache.getOrLoad(book, ep.ebookParser()) }.getOrNull()
        } else {
            null
        }

        val chIdx = book?.currentChapterIndex?.coerceAtLeast(0) ?: 0
        val senIdx = book?.currentSentenceIndex?.coerceAtLeast(0) ?: 0
        val pgIdx = book?.currentPageIndex?.coerceAtLeast(0) ?: 0

        val chapter = doc?.chapters?.getOrNull(chIdx)
        val chapterTitle = chapterTitleOverride
            ?: chapter?.title?.takeIf { it.isNotBlank() }
            ?: if (book?.format == EbookFormat.PDF.name || book?.format == EbookFormat.CBZ.name) {
                "Page ${pgIdx + 1}"
            } else {
                "Chapter ${chIdx + 1}"
            }

        val sentence = chapter?.sentences?.getOrNull(senIdx)
        val excerpt = excerptOverride ?: if (book == null) {
            "Import an EPUB, PDF, TXT, or CBZ eBook in PRESY to read live excerpts and step through lines on your home screen."
        } else if (book.format == EbookFormat.CBZ.name) {
            "Comic page ${pgIdx + 1} of ${book.totalPages.coerceAtLeast(1)} ready — tap Read to view full Spider-Panel artwork."
        } else {
            WidgetTextFormatter.formatExcerpt(
                sentence = sentence,
                fallbackChapterText = chapter?.paragraphs?.firstOrNull(),
                maxChars = 190
            )
        }

        val (progressLabel, pct) = if (book != null) {
            WidgetTextFormatter.formatProgress(
                format = book.format,
                chapterIndex = chIdx,
                totalChapters = doc?.chapters?.size ?: book.totalChapters,
                pageIndex = pgIdx,
                totalPages = doc?.totalPages ?: book.totalPages,
                isFinished = book.isFinished
            )
        } else {
            "No Book" to 0
        }

        val isBookmarked = if (book != null) {
            val bookmarks = runCatching { dao.observeEbookBookmarks(book.id).first() }.getOrDefault(emptyList())
            val isPaged = book.format == EbookFormat.PDF.name || book.format == EbookFormat.CBZ.name
            bookmarks.any { if (isPaged) it.pageIndex == pgIdx else it.chapterIndex == chIdx }
        } else {
            false
        }

        val coverPath = book?.effectiveCoverModel.orEmpty()
        if (coverPath.isNotBlank()) {
            resolveBookCoverBitmap(appCtx, coverPath, distinctImageCount = 2, maxWidthDp = 72, maxHeightDp = 96)
        }

        val userPrefs = ep.settingsStore().preferencesFlow.first()
        val widget = PresyEbookReaderWidget()
        for (glanceId in glanceIds) {
            updateAppWidgetState(appCtx, glanceId) { prefs ->
                prefs[PresyEbookReaderWidgetKeys.REVISION] = (prefs[PresyEbookReaderWidgetKeys.REVISION] ?: 0) + 1
                prefs[PresyEbookReaderWidgetKeys.BOOK_ID] = book?.id ?: -1L
                prefs[PresyEbookReaderWidgetKeys.TITLE] = book?.title ?: "PRESY Reader"
                prefs[PresyEbookReaderWidgetKeys.AUTHOR] = book?.author ?: "Offline Library"
                prefs[PresyEbookReaderWidgetKeys.FORMAT] = book?.format ?: EbookFormat.EPUB.name
                prefs[PresyEbookReaderWidgetKeys.CHAPTER_INDEX] = chIdx
                prefs[PresyEbookReaderWidgetKeys.SENTENCE_INDEX] = senIdx
                prefs[PresyEbookReaderWidgetKeys.PAGE_INDEX] = pgIdx
                prefs[PresyEbookReaderWidgetKeys.CHAPTER_TITLE] = chapterTitle
                prefs[PresyEbookReaderWidgetKeys.EXCERPT] = excerpt
                prefs[PresyEbookReaderWidgetKeys.PROGRESS_LABEL] = progressLabel
                prefs[PresyEbookReaderWidgetKeys.PROGRESS_PCT] = pct
                prefs[PresyEbookReaderWidgetKeys.COVER_PATH] = coverPath
                prefs[PresyEbookReaderWidgetKeys.IS_BOOKMARKED] = isBookmarked
                prefs[PresyEbookReaderWidgetKeys.HAS_BOOK] = book != null
                prefs[PresyEbookReaderWidgetKeys.WIDGET_STYLE] = userPrefs.widgetThemeStyle.name
            }
            widget.update(appCtx, glanceId)
        }
    }
}
