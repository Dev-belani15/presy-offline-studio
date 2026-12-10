package com.presy.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class EbookFormat(val label: String) {
    EPUB("EPUB"),
    PDF("PDF"),
    TXT("TXT"),
    CBZ("CBZ")
}

enum class ReaderTheme(val label: String, val bgHex: Long, val textHex: Long, val accentHex: Long) {
    CREAM("Warm Paper", 0xFFFBF7F0L, 0xFF171923L, 0xFFE62429L),
    SEPIA("Vintage Sepia", 0xFFF2E6D0L, 0xFF2B2118L, 0xFFC81E24L),
    SLATE_BLUE("Spider Blue", 0xFF132038L, 0xFFEBF2FFL, 0xFF3B82F6L),
    NIGHT("Midnight Ink", 0xFF0A0C12L, 0xFFEAEFF8L, 0xFFFF2E38L)
}

enum class ReaderFont(val label: String) {
    SERIF("Serif"),
    SANS("Sans"),
    MONO("Mono")
}

enum class HighlightColor(val label: String, val colorHex: Long) {
    RED("Spider Red", 0x55E62429L),
    BLUE("Web Blue", 0x552563EBL),
    YELLOW("Comic Gold", 0x66FACC15L)
}

enum class AmbientSoundType(val label: String, val description: String) {
    OFF("Off", "Silent background"),
    RAIN("Rain", "Soft steady rainfall"),
    FIREPLACE("Fireplace", "Warm cozy crackle"),
    FOREST("Forest", "Night breeze & leaves"),
    VINYL("Vinyl", "Warm turntable hiss"),
    WHITE_NOISE("Focus", "Smooth brown noise")
}

@Entity(tableName = "ebooks")
data class EbookEntity(
    @PrimaryKey val id: Long,
    val title: String,
    val author: String,
    val genre: String,
    val format: String, // EbookFormat.name
    val contentUri: String,
    val coverPath: String = "",
    val customCoverUri: String = "",
    val fileSize: Long = 0L,
    val totalChapters: Int = 1,
    val currentChapterIndex: Int = 0,
    val currentSentenceIndex: Int = 0,
    val currentPageIndex: Int = 0,
    val totalPages: Int = 1,
    val isFinished: Boolean = false,
    val isFavorite: Boolean = false,
    val lastReadAtMs: Long = 0L,
    val dateAddedMs: Long = System.currentTimeMillis()
) {
    val effectiveCoverModel: String
        get() = customCoverUri.ifBlank { coverPath }

    val progressFraction: Float
        get() = when (format) {
            EbookFormat.PDF.name, EbookFormat.CBZ.name -> {
                if (totalPages <= 1) 0f else ((currentPageIndex + 1).toFloat() / totalPages.toFloat()).coerceIn(0f, 1f)
            }
            else -> {
                if (totalChapters <= 1) 0f else ((currentChapterIndex + 1).toFloat() / totalChapters.toFloat()).coerceIn(0f, 1f)
            }
        }
}

@Entity(
    tableName = "ebook_bookmarks",
    foreignKeys = [
        ForeignKey(
            entity = EbookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("bookId")]
)
data class EbookBookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bookId: Long,
    val chapterIndex: Int,
    val chapterTitle: String,
    val pageIndex: Int,
    val sentenceIndex: Int,
    val snippet: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "ebook_highlights",
    foreignKeys = [
        ForeignKey(
            entity = EbookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("bookId")]
)
data class EbookHighlightEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bookId: Long,
    val chapterIndex: Int,
    val sentenceIndex: Int,
    val quoteText: String,
    val note: String = "",
    val colorKey: String = HighlightColor.RED.name,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class ChapterContent(
    val index: Int,
    val title: String,
    val sentences: List<String>,
    val paragraphs: List<String>
) {
    val fullText: String
        get() = paragraphs.joinToString("\n\n")
}

data class ParsedBookDocument(
    val title: String,
    val author: String,
    val genre: String,
    val format: EbookFormat,
    val chapters: List<ChapterContent>,
    val totalPages: Int,
    val cbzEntryNames: List<String> = emptyList()
)
