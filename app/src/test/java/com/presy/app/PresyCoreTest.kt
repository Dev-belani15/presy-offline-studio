package com.presy.app

import com.presy.app.data.ChapterContent
import com.presy.app.data.DurationFilter
import com.presy.app.data.EbookFormat
import com.presy.app.data.EbookParser
import com.presy.app.data.LrcParser
import com.presy.app.data.OfflineDictionary
import com.presy.app.data.SmartTrackFilter
import com.presy.app.data.SongEntity
import com.presy.app.data.SongSortOrder
import com.presy.app.data.UserPreferences
import com.presy.app.data.WidgetThemeStyle
import com.presy.app.data.filterAndSortSongs
import com.presy.app.data.resolveRestoredQueue
import com.presy.app.data.sortSongsByOrder
import com.presy.app.player.PreviousTrackAction
import com.presy.app.player.resolvePreviousTrackAction
import com.presy.app.utils.TimeFormatters
import com.presy.app.widget.WidgetTextFormatter
import com.presy.app.widget.resolveCapsuleWidgetLayout
import com.presy.app.widget.resolveReaderWidgetLayout
import com.presy.app.widget.resolveWidgetVisualSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PresyCoreTest {

    @Test
    fun parseSyncedLrcWithMetadataAndMultipleTimestamps() {
        val raw = """
            [ti:Spider Beat]
            [ar:Presy]
            [00:05.50]First line
            [00:12.00][01:02.250]Chorus line
        """.trimIndent()

        val parsed = LrcParser.parse(raw)
        assertTrue(parsed.isSynced)
        assertEquals(3, parsed.lines.size)
        assertEquals(5_500L, parsed.lines[0].timestampMs)
        assertEquals("First line", parsed.lines[0].text)
        assertEquals(12_000L, parsed.lines[1].timestampMs)
        assertEquals("Chorus line", parsed.lines[1].text)
        assertEquals(62_250L, parsed.lines[2].timestampMs)

        assertEquals(-1, LrcParser.findActiveLineIndex(parsed.lines, 4_000L))
        assertEquals(0, LrcParser.findActiveLineIndex(parsed.lines, 5_500L))
        assertEquals(1, LrcParser.findActiveLineIndex(parsed.lines, 30_000L))
        assertEquals(2, LrcParser.findActiveLineIndex(parsed.lines, 70_000L))
    }

    @Test
    fun parsePlainLyricsFallback() {
        val raw = "Line one\nLine two"
        val parsed = LrcParser.parse(raw)
        assertFalse(parsed.isSynced)
        assertEquals(2, parsed.lines.size)
        assertEquals(-1L, parsed.lines[0].timestampMs)
    }

    @Test
    fun formattersAndGreetings() {
        assertEquals("3:05", TimeFormatters.formatDuration(185_000L))
        assertEquals("1:01:02", TimeFormatters.formatDuration(3_662_000L))
        assertEquals("2h 15m", TimeFormatters.formatListeningTime(135 * 60_000L))
        assertEquals("45m", TimeFormatters.formatListeningTime(45 * 60_000L))
        assertEquals("2.0 MB", TimeFormatters.formatFileSize(2L * 1024L * 1024L))
        assertEquals("Good Morning!", TimeFormatters.currentGreeting(9))
        assertEquals("Good Afternoon!", TimeFormatters.currentGreeting(14))
        assertEquals("Good Evening!", TimeFormatters.currentGreeting(19))
        assertEquals("Night Owl Mode!", TimeFormatters.currentGreeting(2))
        assertEquals("Fri", TimeFormatters.shortDayLabel("2026-12-04"))
        assertEquals("1.0x", TimeFormatters.formatPlaybackSpeed(1.0f))
        assertEquals("1.25x", TimeFormatters.formatPlaybackSpeed(1.25f))
        assertEquals("1.5x", TimeFormatters.formatPlaybackSpeed(1.5f))
        assertEquals("2.0x", TimeFormatters.formatPlaybackSpeed(2.0f))
        assertEquals("0 Books", TimeFormatters.formatCount(0, "Book"))
        assertEquals("1 Book", TimeFormatters.formatCount(1, "Book"))
        assertEquals("122 Tracks", TimeFormatters.formatCount(122, "Track"))
    }

    @Test
    fun previousTrackActionHandlesRevertAndWrap() {
        assertEquals(
            PreviousTrackAction.RESTART_TRACK,
            resolvePreviousTrackAction(positionMs = 5_000L, hasPreviousMediaItem = true, queueSize = 5)
        )
        assertEquals(
            PreviousTrackAction.GO_TO_PREVIOUS,
            resolvePreviousTrackAction(positionMs = 1_200L, hasPreviousMediaItem = true, queueSize = 5)
        )
        assertEquals(
            PreviousTrackAction.WRAP_TO_LAST,
            resolvePreviousTrackAction(positionMs = 1_200L, hasPreviousMediaItem = false, queueSize = 5)
        )
        assertEquals(
            PreviousTrackAction.RESTART_TRACK,
            resolvePreviousTrackAction(positionMs = 1_200L, hasPreviousMediaItem = false, queueSize = 1)
        )
    }

    @Test
    fun offlineDictionaryLookupCountsOccurrences() {
        val chapters = listOf(
            ChapterContent(
                index = 0,
                title = "Chapter 1",
                sentences = listOf(
                    "Resilience is essential on a long journey.",
                    "Every journey begins with curiosity."
                ),
                paragraphs = listOf("Resilience is essential on a long journey. Every journey begins with curiosity.")
            )
        )
        val entry = OfflineDictionary.lookup("resilience", chapters)
        assertEquals("resilience", entry.word.lowercase())
        assertTrue(entry.definition.isNotBlank())
        assertEquals(1, entry.inBookMatches)

        val journeyEntry = OfflineDictionary.lookup("journey.", chapters)
        assertEquals(2, journeyEntry.inBookMatches)
    }

    @Test
    fun widgetTextFormatterHandlesExcerptsAndProgress() {
        val clean = WidgetTextFormatter.formatExcerpt(
            sentence = "   With   great   power,\ncomes   great   responsibility.  ",
            maxChars = 100
        )
        assertEquals("With great power, comes great responsibility.", clean)

        val truncated = WidgetTextFormatter.formatExcerpt(
            sentence = "One two three four five six seven eight nine ten eleven twelve",
            maxChars = 24
        )
        assertTrue(truncated.endsWith("…"))
        assertTrue(truncated.length <= 24)

        val fallbackOnly = WidgetTextFormatter.formatExcerpt(
            sentence = "   ",
            fallbackChapterText = "Chapter opening paragraph."
        )
        assertEquals("Chapter opening paragraph.", fallbackOnly)

        val (epubLabel, epubPct) = WidgetTextFormatter.formatProgress(
            format = EbookFormat.EPUB.name,
            chapterIndex = 2,
            totalChapters = 10,
            pageIndex = 0,
            totalPages = 10,
            isFinished = false
        )
        assertEquals("Ch 3/10 • 30%", epubLabel)
        assertEquals(30, epubPct)

        val (pdfLabel, pdfPct) = WidgetTextFormatter.formatProgress(
            format = EbookFormat.PDF.name,
            chapterIndex = 0,
            totalChapters = 1,
            pageIndex = 3,
            totalPages = 8,
            isFinished = false
        )
        assertEquals("Pg 4/8 • 50%", pdfLabel)
        assertEquals(50, pdfPct)

        val (cbzDoneLabel, cbzDonePct) = WidgetTextFormatter.formatProgress(
            format = EbookFormat.CBZ.name,
            chapterIndex = 0,
            totalChapters = 1,
            pageIndex = 11,
            totalPages = 12,
            isFinished = true
        )
        assertEquals("Pg 12/12 • 100%", cbzDoneLabel)
        assertEquals(100, cbzDonePct)
    }

    @Test
    fun widgetResponsiveLayoutThresholdsPreventClipping() {
        // 180x70 compact capsule
        val compact = resolveCapsuleWidgetLayout(180f, 70f)
        assertTrue(compact.isUltraCompact)
        assertTrue(compact.isNarrow)
        assertFalse(compact.isTall)

        // Standard 4x1 / 5x1 bucket (250x88) and Samsung 5x1 (406x97) must show 2 lines
        val standard = resolveCapsuleWidgetLayout(250f, 88f)
        assertFalse(standard.isUltraCompact)
        assertFalse(standard.isNarrow)
        assertFalse(standard.isTall)

        val tall = resolveCapsuleWidgetLayout(320f, 145f)
        assertFalse(tall.isUltraCompact)
        assertTrue(tall.isTall)

        val readerCompact = resolveReaderWidgetLayout(180f, 120f)
        assertTrue(readerCompact.isCompact)
        assertFalse(readerCompact.isWide)
        assertFalse(readerCompact.isTall)

        // Reader widget 250x180 hides Prev/Next text labels to prevent horizontal overflow
        val readerMedium = resolveReaderWidgetLayout(250f, 180f)
        assertFalse(readerMedium.isCompact)
        assertFalse(readerMedium.isWide)
        assertFalse(readerMedium.isTall)

        val readerWide = resolveReaderWidgetLayout(320f, 240f)
        assertFalse(readerWide.isCompact)
        assertTrue(readerWide.isWide)
        assertTrue(readerWide.isTall)
    }

    @Test
    fun epubPathNormalizationAndEntityDecoding() {
        assertEquals(
            "OEBPS/Images/cover.jpg",
            EbookParser.resolveZipRelativePath("OEBPS/Text", "../Images/cover.jpg")
        )
        assertEquals(
            "OEBPS/Text/ch1.xhtml",
            EbookParser.resolveZipRelativePath("OEBPS/Text", "./ch1.xhtml#section-2")
        )
        assertEquals(
            "Images/cover.jpg",
            EbookParser.resolveZipRelativePath("OEBPS", "../../Images/cover.jpg")
        )

        val html = "<p>Spider-Man&#8217;s &ldquo;web&rdquo; &amp; &#x2014; power&#33;</p>"
        val decoded = EbookParser.stripTagsAndDecode(html).trim()
        assertEquals("Spider-Man\u2019s \u201Cweb\u201D & \u2014 power!", decoded)
    }

    @Test
    fun smartTrackFilterAndWidgetStyleSpecWorkCorrectly() {
        val now = 1_800_000_000L
        val sampleSongs = listOf(
            sampleSong(1L, "Alpha", "Artist A", "Album 1", durationMs = 200_000L, dateAddedSec = now - 100L, isFavorite = true, playCount = 0),
            sampleSong(2L, "Beta", "Artist B", "Album 2", durationMs = 120_000L, dateAddedSec = now - 90L * 86_400L, isFavorite = false, playCount = 5)
        )

        assertEquals(
            listOf(1L),
            filterAndSortSongs(sampleSongs, "", SongSortOrder.TITLE_ASC, DurationFilter.ALL, SmartTrackFilter.NEVER_PLAYED, now).map { it.id }
        )
        assertEquals(
            listOf(1L),
            filterAndSortSongs(sampleSongs, "", SongSortOrder.TITLE_ASC, DurationFilter.ALL, SmartTrackFilter.RECENTLY_ADDED, now).map { it.id }
        )
        assertEquals(
            listOf(1L),
            filterAndSortSongs(sampleSongs, "", SongSortOrder.TITLE_ASC, DurationFilter.ALL, SmartTrackFilter.FAVORITES, now).map { it.id }
        )

        val darkSpec = resolveWidgetVisualSpec(WidgetThemeStyle.DARK_SPIDER.name)
        val lightSpec = resolveWidgetVisualSpec(WidgetThemeStyle.LIGHT_COMIC.name)
        val minimalSpec = resolveWidgetVisualSpec(WidgetThemeStyle.MINIMAL.name)
        assertTrue(darkSpec.showSpiderWebs)
        assertTrue(lightSpec.showSpiderWebs)
        assertFalse(minimalSpec.showSpiderWebs)
        assertEquals(WidgetThemeStyle.DARK_SPIDER, resolveWidgetVisualSpec("UNKNOWN").style)
    }

    @Test
    fun userPreferencesDefaultShuffleIsOffAndSortOrderIsAToZ() {
        val defaults = UserPreferences()
        assertFalse(defaults.shuffleEnabled)
        assertEquals(SongSortOrder.TITLE_ASC, defaults.sortOrder)
        assertEquals(0, defaults.repeatMode)
        assertTrue(defaults.queueSongIds.isEmpty())
        assertEquals(0, defaults.queueIndex)
    }

    @Test
    fun sortSongsByOrderDeterministicAcrossAllModes() {
        val s1 = sampleSong(1L, "charlie", "Zed", "B Album", durationMs = 100_000L, dateAddedSec = 10L, playCount = 2)
        val s2 = sampleSong(2L, "Alpha", "Amy", "A Album", durationMs = 300_000L, dateAddedSec = 30L, playCount = 8)
        val s3 = sampleSong(3L, "bravo", "Mid", "C Album", durationMs = 200_000L, dateAddedSec = 20L, playCount = 5)
        val unsorted = listOf(s1, s2, s3)

        assertEquals(listOf(2L, 3L, 1L), sortSongsByOrder(unsorted, SongSortOrder.TITLE_ASC).map { it.id })
        assertEquals(listOf(1L, 3L, 2L), sortSongsByOrder(unsorted, SongSortOrder.TITLE_DESC).map { it.id })
        assertEquals(listOf(2L, 3L, 1L), sortSongsByOrder(unsorted, SongSortOrder.ARTIST_ASC).map { it.id })
        assertEquals(listOf(2L, 1L, 3L), sortSongsByOrder(unsorted, SongSortOrder.ALBUM_ASC).map { it.id })
        assertEquals(listOf(2L, 3L, 1L), sortSongsByOrder(unsorted, SongSortOrder.DURATION_DESC).map { it.id })
        assertEquals(listOf(2L, 3L, 1L), sortSongsByOrder(unsorted, SongSortOrder.DATE_ADDED_DESC).map { it.id })
        assertEquals(listOf(2L, 3L, 1L), sortSongsByOrder(unsorted, SongSortOrder.MOST_PLAYED).map { it.id })
    }

    @Test
    fun resolveRestoredQueuePreservesExactOrderAndIndexAcrossRestartAndDeletions() {
        val alpha = sampleSong(10L, "Alpha", "A", "A1")
        val bravo = sampleSong(20L, "Bravo", "B", "A1")
        val charlie = sampleSong(30L, "Charlie", "C", "A1")
        val delta = sampleSong(40L, "Delta", "D", "A1")
        // Intentionally shuffled input from DB/MediaStore to prove resolveRestoredQueue preserves saved or sorted order
        val availableShuffled = listOf(delta, alpha, charlie, bravo)

        // Case 1: Exact persisted queue IDs + index + position restored
        val exactPlan = resolveRestoredQueue(
            availableSongs = availableShuffled,
            persistedQueueIds = listOf(10L, 20L, 30L, 40L),
            persistedQueueIndex = 1,
            lastSongId = 20L,
            lastPositionMs = 42_000L,
            sortOrder = SongSortOrder.TITLE_ASC
        )
        assertNotNull(exactPlan)
        assertEquals(listOf(10L, 20L, 30L, 40L), exactPlan!!.queue.map { it.id })
        assertEquals(1, exactPlan.startIndex)
        assertEquals(42_000L, exactPlan.startPositionMs)

        // Case 2: Current song was deleted from disk while app was closed; maps cleanly to next surviving item at 0ms
        val afterDelete = listOf(delta, alpha, charlie) // Bravo (20L) deleted
        val deletedCurrentPlan = resolveRestoredQueue(
            availableSongs = afterDelete,
            persistedQueueIds = listOf(10L, 20L, 30L, 40L),
            persistedQueueIndex = 1,
            lastSongId = 20L,
            lastPositionMs = 42_000L,
            sortOrder = SongSortOrder.TITLE_ASC
        )
        assertNotNull(deletedCurrentPlan)
        assertEquals(listOf(10L, 30L, 40L), deletedCurrentPlan!!.queue.map { it.id })
        assertEquals(1, deletedCurrentPlan.startIndex)
        assertEquals(0L, deletedCurrentPlan.startPositionMs)

        // Case 3: No persisted queue IDs (legacy upgrade) falls back to deterministic sortOrder (A-Z)
        val fallbackPlan = resolveRestoredQueue(
            availableSongs = availableShuffled,
            persistedQueueIds = emptyList(),
            persistedQueueIndex = 0,
            lastSongId = 30L,
            lastPositionMs = 15_000L,
            sortOrder = SongSortOrder.TITLE_ASC
        )
        assertNotNull(fallbackPlan)
        assertEquals(listOf(10L, 20L, 30L, 40L), fallbackPlan!!.queue.map { it.id })
        assertEquals(2, fallbackPlan.startIndex)
        assertEquals(15_000L, fallbackPlan.startPositionMs)

        // Case 4: Empty library returns null without crashing
        assertNull(
            resolveRestoredQueue(
                availableSongs = emptyList(),
                persistedQueueIds = listOf(10L),
                persistedQueueIndex = 0,
                lastSongId = 10L,
                lastPositionMs = 1000L,
                sortOrder = SongSortOrder.TITLE_ASC
            )
        )
    }

    private fun sampleSong(
        id: Long,
        title: String,
        artist: String,
        album: String,
        durationMs: Long = 180_000L,
        dateAddedSec: Long = 100L,
        isFavorite: Boolean = false,
        playCount: Int = 0
    ) = SongEntity(
        id = id,
        title = title,
        artist = artist,
        album = album,
        albumId = id,
        albumArtist = artist,
        genre = "Pop",
        durationMs = durationMs,
        trackNumber = id.toInt(),
        discNumber = 1,
        year = 2025,
        contentUri = "",
        albumArtUri = "",
        folderPath = "/Music",
        filePath = "/Music/$title.mp3",
        fileSize = 1000L,
        mimeType = "audio/mpeg",
        bitrate = 320,
        dateAddedSec = dateAddedSec,
        dateModifiedSec = dateAddedSec,
        isFavorite = isFavorite,
        playCount = playCount
    )
}
