package com.presy.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.StringReader
import java.util.Locale
import java.util.zip.ZipFile
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EbookParser @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val booksDir: File by lazy {
        File(context.filesDir, "presy_books").apply { mkdirs() }
    }
    private val coversDir: File by lazy {
        File(context.filesDir, "presy_book_covers").apply { mkdirs() }
    }

    suspend fun importEbookFromUri(uri: Uri): EbookEntity = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(uri) ?: "Offline Book"
        val ext = displayName.substringAfterLast('.', "").lowercase(Locale.US)
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase(Locale.US)
        val format = when {
            ext == "epub" || mime.contains("epub") -> EbookFormat.EPUB
            ext == "pdf" || mime.contains("pdf") -> EbookFormat.PDF
            ext == "cbz" || mime.contains("cbz") -> EbookFormat.CBZ
            else -> EbookFormat.TXT
        }

        val id = fnv1aId("${uri}_$displayName")
        val safeExt = when (format) {
            EbookFormat.EPUB -> "epub"
            EbookFormat.PDF -> "pdf"
            EbookFormat.CBZ -> "cbz"
            EbookFormat.TXT -> ext.ifBlank { "txt" }
        }
        val destFile = File(booksDir, "$id.$safeExt")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(destFile).use { output ->
                input.copyTo(output)
            }
        } ?: error("Cannot read selected file")

        val fallbackTitle = displayName.substringBeforeLast('.').ifBlank { "Untitled Book" }
        var title = fallbackTitle
        var author = "Offline Author"
        var genre = when (format) {
            EbookFormat.CBZ -> "Comics"
            EbookFormat.PDF -> "Document"
            else -> "Literature"
        }
        var coverPath = ""
        val totalChapters: Int
        val totalPages: Int
        try {
            when (format) {
                EbookFormat.EPUB -> {
                    val meta = parseEpubQuickMeta(destFile, id)
                    if (meta.title.isNotBlank()) title = meta.title
                    if (meta.author.isNotBlank()) author = meta.author
                    if (meta.genre.isNotBlank()) genre = meta.genre
                    coverPath = meta.coverPath
                    totalChapters = meta.chapterCount.coerceAtLeast(1)
                    totalPages = totalChapters
                }
                EbookFormat.PDF -> {
                    val pdfInfo = extractPdfMeta(destFile, id)
                    totalPages = pdfInfo.first.coerceAtLeast(1)
                    totalChapters = totalPages
                    coverPath = pdfInfo.second
                }
                EbookFormat.CBZ -> {
                    val cbzInfo = extractCbzMeta(destFile, id)
                    totalPages = cbzInfo.first.coerceAtLeast(1)
                    totalChapters = totalPages
                    coverPath = cbzInfo.second
                }
                EbookFormat.TXT -> {
                    val doc = parseTxtFile(destFile, fallbackTitle)
                    totalChapters = doc.chapters.size.coerceAtLeast(1)
                    totalPages = totalChapters
                }
            }

            EbookEntity(
                id = id,
                title = title,
                author = author,
                genre = genre,
                format = format.name,
                contentUri = destFile.absolutePath,
                coverPath = coverPath,
                fileSize = destFile.length(),
                totalChapters = totalChapters,
                totalPages = totalPages,
                lastReadAtMs = 0L,
                dateAddedMs = System.currentTimeMillis()
            )
        } catch (t: Throwable) {
            runCatching { destFile.delete() }
            if (coverPath.isNotBlank()) {
                runCatching { File(coverPath).delete() }
            }
            throw t
        }
    }

    suspend fun loadBookDocument(book: EbookEntity): ParsedBookDocument = withContext(Dispatchers.IO) {
        val file = File(book.contentUri)
        val format = runCatching { EbookFormat.valueOf(book.format) }.getOrDefault(EbookFormat.TXT)
        if (!file.exists()) {
            return@withContext ParsedBookDocument(
                title = book.title,
                author = book.author,
                genre = book.genre,
                format = format,
                chapters = listOf(ChapterContent(0, "Missing File", listOf("Original book file could not be found."), listOf("Original book file could not be found."))),
                totalPages = 1
            )
        }
        when (format) {
            EbookFormat.EPUB -> parseEpubFull(file, book.title, book.author, book.genre)
            EbookFormat.TXT -> parseTxtFile(file, book.title, book.author, book.genre)
            EbookFormat.PDF -> loadPdfDocumentMeta(file, book)
            EbookFormat.CBZ -> loadCbzDocumentMeta(file, book)
        }
    }

    suspend fun renderPdfPage(book: EbookEntity, pageIndex: Int, targetWidthPx: Int = 1080): Bitmap? =
        withContext(Dispatchers.IO) {
            val file = File(book.contentUri)
            if (!file.exists()) return@withContext null
            runCatching {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        if (renderer.pageCount <= 0) return@withContext null
                        val safeIdx = pageIndex.coerceIn(0, renderer.pageCount - 1)
                        renderer.openPage(safeIdx).use { page ->
                            val scale = (targetWidthPx.toFloat() / page.width.coerceAtLeast(1)).coerceIn(0.5f, 2.5f)
                            val w = (page.width * scale).toInt().coerceIn(300, 2200)
                            val h = (page.height * scale).toInt().coerceIn(300, 3200)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            Canvas(bmp).drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bmp
                        }
                    }
                }
            }.getOrNull()
        }

    suspend fun renderCbzPage(book: EbookEntity, entryName: String, maxSizePx: Int = 1400): Bitmap? =
        withContext(Dispatchers.IO) {
            val file = File(book.contentUri)
            if (!file.exists()) return@withContext null
            runCatching {
                ZipFile(file).use { zip ->
                    val entry = zip.getEntry(entryName) ?: return@withContext null
                    val bytes = zip.getInputStream(entry).use { it.readBytes() }
                    decodeSampledBitmap(bytes, maxSizePx)
                }
            }.getOrNull()
        }

    fun deleteBookFiles(book: EbookEntity) {
        runCatching { File(book.contentUri).delete() }
        if (book.coverPath.isNotBlank()) {
            runCatching { File(book.coverPath).delete() }
        }
    }

    private fun loadPdfDocumentMeta(file: File, book: EbookEntity): ParsedBookDocument {
        val chapters = mutableListOf<ChapterContent>()
        var pageCount = book.totalPages.coerceAtLeast(1)
        runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    pageCount = renderer.pageCount.coerceAtLeast(1)
                    val curIdx = book.currentPageIndex.coerceIn(0, pageCount - 1)
                    val extractStart = if (pageCount <= 25) 0 else (curIdx - 2).coerceAtLeast(0)
                    val extractEnd = if (pageCount <= 25) pageCount - 1 else (curIdx + 10).coerceAtMost(pageCount - 1)
                    for (i in 0 until pageCount) {
                        val extractedLines: List<String> = if (Build.VERSION.SDK_INT >= 35 && i in extractStart..extractEnd) {
                            runCatching<List<String>> {
                                renderer.openPage(i).use { page ->
                                    page.textContents
                                        .map { content -> content.text.trim() }
                                        .filter { it.isNotBlank() }
                                }
                            }.getOrDefault(emptyList())
                        } else emptyList()

                        val paragraphs = if (extractedLines.isNotEmpty()) {
                            listOf(extractedLines.joinToString(" "))
                        } else {
                            listOf("PDF Page ${i + 1} of $pageCount")
                        }
                        val sentences = splitIntoSentences(paragraphs)
                        chapters.add(
                            ChapterContent(
                                index = i,
                                title = "Page ${i + 1}",
                                sentences = sentences,
                                paragraphs = paragraphs
                            )
                        )
                    }
                }
            }
        }
        if (chapters.isEmpty()) {
            chapters.add(ChapterContent(0, "Page 1", listOf("PDF Document"), listOf("PDF Document")))
        }
        return ParsedBookDocument(
            title = book.title,
            author = book.author,
            genre = book.genre,
            format = EbookFormat.PDF,
            chapters = chapters,
            totalPages = pageCount
        )
    }

    private fun loadCbzDocumentMeta(file: File, book: EbookEntity): ParsedBookDocument {
        val entries = runCatching {
            ZipFile(file).use { zip ->
                zip.entries().asSequence()
                    .filter { !it.isDirectory && isImageFile(it.name) }
                    .map { it.name }
                    .sortedWith(naturalOrderComparator())
                    .toList()
            }
        }.getOrDefault(emptyList())

        val total = entries.size.coerceAtLeast(1)
        val chapters = (0 until total).map { idx ->
            ChapterContent(
                index = idx,
                title = "Issue Page ${idx + 1}",
                sentences = listOf("Comic page ${idx + 1} of $total"),
                paragraphs = listOf("Comic page ${idx + 1} of $total")
            )
        }
        return ParsedBookDocument(
            title = book.title,
            author = book.author,
            genre = book.genre,
            format = EbookFormat.CBZ,
            chapters = chapters,
            totalPages = total,
            cbzEntryNames = entries
        )
    }

    private fun extractPdfMeta(file: File, bookId: Long): Pair<Int, String> {
        return runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount.coerceAtLeast(1)
                    var coverPath = ""
                    if (count > 0) {
                        renderer.openPage(0).use { page ->
                            val bmp = Bitmap.createBitmap(480, (480f * page.height / page.width.coerceAtLeast(1)).toInt().coerceIn(300, 900), Bitmap.Config.ARGB_8888)
                            Canvas(bmp).drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val out = File(coversDir, "${bookId}_cover.jpg")
                            FileOutputStream(out).use { fos -> bmp.compress(Bitmap.CompressFormat.JPEG, 85, fos) }
                            bmp.recycle()
                            coverPath = out.absolutePath
                        }
                    }
                    count to coverPath
                }
            }
        }.getOrDefault(1 to "")
    }

    private fun extractCbzMeta(file: File, bookId: Long): Pair<Int, String> {
        return runCatching {
            ZipFile(file).use { zip ->
                val entries = zip.entries().asSequence()
                    .filter { !it.isDirectory && isImageFile(it.name) }
                    .map { it.name }
                    .sortedWith(naturalOrderComparator())
                    .toList()
                var coverPath = ""
                val first = entries.firstOrNull()?.let { zip.getEntry(it) }
                if (first != null) {
                    val bytes = zip.getInputStream(first).use { it.readBytes() }
                    decodeSampledBitmap(bytes, 512)?.let { bmp ->
                        val out = File(coversDir, "${bookId}_cover.jpg")
                        FileOutputStream(out).use { fos -> bmp.compress(Bitmap.CompressFormat.JPEG, 85, fos) }
                        bmp.recycle()
                        coverPath = out.absolutePath
                    }
                }
                entries.size.coerceAtLeast(1) to coverPath
            }
        }.getOrDefault(1 to "")
    }

    private data class EpubQuickMeta(
        val title: String = "",
        val author: String = "",
        val genre: String = "",
        val coverPath: String = "",
        val chapterCount: Int = 1
    )

    private fun parseEpubQuickMeta(file: File, bookId: Long): EpubQuickMeta {
        return runCatching {
            ZipFile(file).use { zip ->
                val opfPath = findOpfPath(zip) ?: return@use EpubQuickMeta()
                val opfDir = opfPath.substringBeforeLast('/', "")
                val opfBytes = zip.getEntry(opfPath)?.let { zip.getInputStream(it).use { s -> s.readBytes() } }
                    ?: return@use EpubQuickMeta()
                val opfData = parseOpf(String(opfBytes, Charsets.UTF_8), opfDir)

                var coverOutPath = ""
                val coverHref = opfData.coverItemHref
                if (!coverHref.isNullOrBlank()) {
                    val coverEntry = findZipEntryCaseInsensitive(zip, coverHref)
                    if (coverEntry != null) {
                        val bytes = zip.getInputStream(coverEntry).use { it.readBytes() }
                        decodeSampledBitmap(bytes, 512)?.let { bmp ->
                            val out = File(coversDir, "${bookId}_cover.jpg")
                            FileOutputStream(out).use { fos -> bmp.compress(Bitmap.CompressFormat.JPEG, 88, fos) }
                            bmp.recycle()
                            coverOutPath = out.absolutePath
                        }
                    }
                }

                EpubQuickMeta(
                    title = opfData.title,
                    author = opfData.author,
                    genre = opfData.genre,
                    coverPath = coverOutPath,
                    chapterCount = opfData.spineHrefs.size.coerceAtLeast(1)
                )
            }
        }.getOrDefault(EpubQuickMeta())
    }

    private fun parseEpubFull(
        file: File,
        fallbackTitle: String,
        fallbackAuthor: String,
        fallbackGenre: String
    ): ParsedBookDocument {
        val chapters = mutableListOf<ChapterContent>()
        var title = fallbackTitle
        var author = fallbackAuthor
        var genre = fallbackGenre

        runCatching {
            ZipFile(file).use { zip ->
                val opfPath = findOpfPath(zip) ?: return@use
                val opfDir = opfPath.substringBeforeLast('/', "")
                val opfBytes = zip.getEntry(opfPath)?.let { zip.getInputStream(it).use { s -> s.readBytes() } }
                    ?: return@use
                val opfData = parseOpf(String(opfBytes, Charsets.UTF_8), opfDir)
                if (opfData.title.isNotBlank()) title = opfData.title
                if (opfData.author.isNotBlank()) author = opfData.author
                if (opfData.genre.isNotBlank()) genre = opfData.genre

                val ncxTitles = opfData.ncxHref?.let { ncxPath ->
                    findZipEntryCaseInsensitive(zip, ncxPath)?.let { entry ->
                        val ncxXml = zip.getInputStream(entry).use { String(it.readBytes(), Charsets.UTF_8) }
                        parseNcxTitles(ncxXml, opfDir)
                    }
                }.orEmpty()

                var chIdx = 0
                opfData.spineHrefs.forEach { href ->
                    val entry = findZipEntryCaseInsensitive(zip, href) ?: return@forEach
                    val html = zip.getInputStream(entry).use { String(it.readBytes(), Charsets.UTF_8) }
                    val paragraphs = htmlToParagraphs(html)
                    if (paragraphs.isNotEmpty()) {
                        val heading = ncxTitles[href] ?: extractHtmlTitle(html) ?: "Chapter ${chIdx + 1}"
                        val sentences = splitIntoSentences(paragraphs)
                        if (sentences.isNotEmpty()) {
                            chapters.add(
                                ChapterContent(
                                    index = chIdx,
                                    title = heading,
                                    sentences = sentences,
                                    paragraphs = paragraphs
                                )
                            )
                            chIdx++
                        }
                    }
                }
            }
        }

        if (chapters.isEmpty()) {
            chapters.add(
                ChapterContent(
                    index = 0,
                    title = "Chapter 1",
                    sentences = listOf("Unable to extract readable chapters from this EPUB."),
                    paragraphs = listOf("Unable to extract readable chapters from this EPUB.")
                )
            )
        }

        return ParsedBookDocument(
            title = title,
            author = author,
            genre = genre,
            format = EbookFormat.EPUB,
            chapters = chapters,
            totalPages = chapters.size
        )
    }

    private fun parseTxtFile(
        file: File,
        fallbackTitle: String,
        fallbackAuthor: String = "Offline Author",
        fallbackGenre: String = "Literature"
    ): ParsedBookDocument {
        val raw = runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
        val normalized = raw.replace("\r\n", "\n").replace("\r", "\n")
        val rawBlocks = normalized.split(Regex("\\n\\s*\\n"))
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .filter { it.isNotBlank() }

        val chapterRegex = Regex("""^(chapter|part|prologue|epilogue)\b.*""", RegexOption.IGNORE_CASE)
        val chapters = mutableListOf<ChapterContent>()
        var currentTitle = "Chapter 1"
        val currentParagraphs = mutableListOf<String>()
        var currentCharCount = 0

        fun flushChapter() {
            if (currentParagraphs.isEmpty()) return
            val copyParas = currentParagraphs.toList()
            val sentences = splitIntoSentences(copyParas)
            if (sentences.isNotEmpty()) {
                chapters.add(
                    ChapterContent(
                        index = chapters.size,
                        title = currentTitle,
                        sentences = sentences,
                        paragraphs = copyParas
                    )
                )
            }
            currentParagraphs.clear()
            currentCharCount = 0
        }

        rawBlocks.forEach { block ->
            val isHeading = block.length < 70 && chapterRegex.matches(block)
            if (isHeading) {
                if (currentParagraphs.isNotEmpty()) flushChapter()
                currentTitle = block
            } else {
                currentParagraphs.add(block)
                currentCharCount += block.length
                if (currentCharCount >= 3200) {
                    flushChapter()
                    currentTitle = "Section ${chapters.size + 1}"
                }
            }
        }
        flushChapter()

        if (chapters.isEmpty()) {
            chapters.add(ChapterContent(0, "Chapter 1", listOf("Empty document."), listOf("Empty document.")))
        }

        return ParsedBookDocument(
            title = fallbackTitle,
            author = fallbackAuthor,
            genre = fallbackGenre,
            format = EbookFormat.TXT,
            chapters = chapters,
            totalPages = chapters.size
        )
    }

    private data class OpfParsedData(
        val title: String = "",
        val author: String = "",
        val genre: String = "",
        val coverItemHref: String? = null,
        val ncxHref: String? = null,
        val spineHrefs: List<String> = emptyList()
    )

    private fun findOpfPath(zip: ZipFile): String? {
        val containerEntry = zip.getEntry("META-INF/container.xml") ?: return null
        val xml = zip.getInputStream(containerEntry).use { String(it.readBytes(), Charsets.UTF_8) }
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        parser.setInput(StringReader(xml))
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name.equals("rootfile", ignoreCase = true)) {
                val path = parser.getAttributeValue(null, "full-path")
                if (!path.isNullOrBlank()) return path
            }
            event = parser.next()
        }
        return null
    }

    private fun parseOpf(opfXml: String, opfDir: String): OpfParsedData {
        var title = ""
        var author = ""
        var genre = ""
        var coverId: String? = null
        var tocId: String? = null
        val manifest = LinkedHashMap<String, ManifestItem>()
        val spineIds = mutableListOf<String>()

        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(opfXml))
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                val tag = parser.name.lowercase(Locale.US)
                when (tag) {
                    "title" -> if (title.isBlank()) title = runCatching { parser.nextText().trim() }.getOrDefault("")
                    "creator" -> if (author.isBlank()) author = runCatching { parser.nextText().trim() }.getOrDefault("")
                    "subject" -> if (genre.isBlank()) genre = runCatching { parser.nextText().trim() }.getOrDefault("")
                    "meta" -> {
                        val name = parser.getAttributeValue(null, "name")
                        if (name == "cover") {
                            coverId = parser.getAttributeValue(null, "content")
                        }
                    }
                    "item" -> {
                        val id = parser.getAttributeValue(null, "id").orEmpty()
                        val href = parser.getAttributeValue(null, "href").orEmpty()
                        val mediaType = parser.getAttributeValue(null, "media-type").orEmpty()
                        val props = parser.getAttributeValue(null, "properties").orEmpty()
                        if (id.isNotBlank() && href.isNotBlank()) {
                            val resolved = resolveZipRelativePath(opfDir, href)
                            manifest[id] = ManifestItem(id, resolved, mediaType, props)
                            if (coverId == null && (props.contains("cover-image") || id.contains("cover", ignoreCase = true)) && mediaType.startsWith("image/")) {
                                coverId = id
                            }
                        }
                    }
                    "spine" -> {
                        tocId = parser.getAttributeValue(null, "toc")
                    }
                    "itemref" -> {
                        val idref = parser.getAttributeValue(null, "idref")
                        if (!idref.isNullOrBlank()) spineIds.add(idref)
                    }
                }
            }
            event = parser.next()
        }

        val spineHrefs = spineIds.mapNotNull { manifest[it]?.href }
        val coverHref = coverId?.let { manifest[it]?.href }
            ?: manifest.values.firstOrNull { it.mediaType.startsWith("image/") && it.href.contains("cover", ignoreCase = true) }?.href
        val ncxHref = tocId?.let { manifest[it]?.href }
            ?: manifest.values.firstOrNull { it.mediaType.contains("dtbncx") }?.href

        return OpfParsedData(title, author, genre, coverHref, ncxHref, spineHrefs)
    }

    private data class ManifestItem(
        val id: String,
        val href: String,
        val mediaType: String,
        val properties: String
    )

    private fun parseNcxTitles(ncxXml: String, opfDir: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        runCatching {
            val parser = XmlPullParserFactory.newInstance().newPullParser()
            parser.setInput(StringReader(ncxXml))
            var currentLabel = ""
            var insideNavLabel = false
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        when (parser.name.lowercase(Locale.US)) {
                            "navlabel" -> insideNavLabel = true
                            "text" -> if (insideNavLabel) {
                                currentLabel = runCatching { parser.nextText().trim() }.getOrDefault("")
                            }
                            "content" -> {
                                val src = parser.getAttributeValue(null, "src").orEmpty().substringBefore('#')
                                if (src.isNotBlank() && currentLabel.isNotBlank()) {
                                    val resolved = resolveZipRelativePath(opfDir, src)
                                    map.putIfAbsent(resolved, currentLabel)
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name.equals("navlabel", ignoreCase = true)) {
                            insideNavLabel = false
                        }
                    }
                }
                event = parser.next()
            }
        }
        return map
    }

    private fun findZipEntryCaseInsensitive(zip: ZipFile, path: String): java.util.zip.ZipEntry? {
        zip.getEntry(path)?.let { return it }
        val decoded = Uri.decode(path)
        zip.getEntry(decoded)?.let { return it }
        val target = decoded.lowercase(Locale.US)
        return zip.entries().asSequence().firstOrNull { it.name.lowercase(Locale.US) == target }
    }

    private fun extractHtmlTitle(html: String): String? {
        val match = Regex("""<(?:h1|h2|title)[^>]*>(.*?)</(?:h1|h2|title)>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(html)
        val raw = match?.groupValues?.getOrNull(1)?.let { stripTagsAndDecode(it) }?.trim()
        return raw?.takeIf { it.isNotBlank() && it.length <= 80 }
    }

    private fun htmlToParagraphs(html: String): List<String> {
        val noHead = html
            .replace(Regex("""<head[^>]*>.*?</head>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("""<script[^>]*>.*?</script>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("""<style[^>]*>.*?</style>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")

        val withBreaks = noHead
            .replace(Regex("""<(?:br|hr)\s*/?>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""</(?:p|div|h1|h2|h3|h4|h5|h6|li|blockquote|section)>""", RegexOption.IGNORE_CASE), "\n\n")

        val stripped = stripTagsAndDecode(withBreaks)
        return stripped.split(Regex("""\n\s*\n"""))
            .map { it.replace(Regex("""\s+"""), " ").trim() }
            .filter { it.isNotBlank() }
    }

    private fun splitIntoSentences(paragraphs: List<String>): List<String> {
        val sentences = mutableListOf<String>()
        paragraphs.forEach { para ->
            val parts = para.split(Regex("""(?<=[.!?])\s+"""))
                .map { it.trim() }
                .filter { it.isNotBlank() }
            if (parts.isEmpty()) {
                if (para.isNotBlank()) sentences.add(para)
            } else {
                sentences.addAll(parts)
            }
        }
        return sentences
    }

    private fun decodeSampledBitmap(bytes: ByteArray, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample.coerceAtLeast(1) }
        return BitmapFactory.decodeStream(ByteArrayInputStream(bytes), null, opts)
    }

    private fun isImageFile(name: String): Boolean {
        val lower = name.lowercase(Locale.US)
        return lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp")
    }

    private fun naturalOrderComparator(): Comparator<String> = Comparator { a, b ->
        val numA = Regex("""\d+""").findAll(a).lastOrNull()?.value?.toLongOrNull()
        val numB = Regex("""\d+""").findAll(b).lastOrNull()?.value?.toLongOrNull()
        if (numA != null && numB != null && numA != numB) numA.compareTo(numB)
        else a.compareTo(b, ignoreCase = true)
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun fnv1aId(input: String): Long {
        var hash = -3750763034362895579L
        for (ch in input) {
            hash = hash xor ch.code.toLong()
            hash *= 1099511628211L
        }
        return (hash and Long.MAX_VALUE).coerceAtLeast(1L)
    }

    companion object {
        private val NUMERIC_ENTITY_REGEX = Regex("""&#(x?[0-9a-fA-F]+);""")

        internal fun resolveZipRelativePath(baseDir: String, relHref: String): String {
            val clean = relHref.substringBefore('#').trim()
            if (clean.startsWith("/")) {
                return normalizeZipSegments(clean.trimStart('/'))
            }
            val combined = if (baseDir.isBlank()) clean else "$baseDir/$clean"
            return normalizeZipSegments(combined)
        }

        private fun normalizeZipSegments(rawPath: String): String {
            val stack = ArrayDeque<String>()
            rawPath.split('/').forEach { part ->
                when {
                    part.isEmpty() || part == "." -> Unit
                    part == ".." -> if (stack.isNotEmpty()) stack.removeLast()
                    else -> stack.addLast(part)
                }
            }
            return stack.joinToString("/")
        }

        internal fun stripTagsAndDecode(input: String): String {
            val noTags = input.replace(Regex("""<[^>]+>"""), " ")
            val named = noTags
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&apos;", "'")
                .replace("&lsquo;", "\u2018")
                .replace("&rsquo;", "\u2019")
                .replace("&ldquo;", "\u201C")
                .replace("&rdquo;", "\u201D")
                .replace("&mdash;", "\u2014")
                .replace("&ndash;", "\u2013")
                .replace("&hellip;", "...")
            return NUMERIC_ENTITY_REGEX.replace(named) { match ->
                val raw = match.groupValues[1]
                val codePoint = if (raw.startsWith("x", ignoreCase = true)) {
                    raw.substring(1).toIntOrNull(16)
                } else {
                    raw.toIntOrNull(10)
                }
                if (codePoint != null && Character.isValidCodePoint(codePoint) && !Character.isISOControl(codePoint)) {
                    String(Character.toChars(codePoint))
                } else {
                    match.value
                }
            }
        }
    }
}
