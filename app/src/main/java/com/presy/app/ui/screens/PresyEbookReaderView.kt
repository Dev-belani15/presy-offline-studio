package com.presy.app.ui.screens

import android.app.Activity
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presy.app.data.EbookBookmarkEntity
import com.presy.app.data.EbookEntity
import com.presy.app.data.EbookFormat
import com.presy.app.data.EbookHighlightEntity
import com.presy.app.data.HighlightColor
import com.presy.app.data.OfflineDictionary
import com.presy.app.data.ParsedBookDocument
import com.presy.app.data.ReaderFont
import com.presy.app.data.ReaderTheme
import com.presy.app.data.UserPreferences
import com.presy.app.player.EbookPlayerUiState
import com.presy.app.ui.components.AlbumArtworkBox
import com.presy.app.ui.components.SpiderQuoteCardExporter
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EbookReaderScreen(
    book: EbookEntity,
    document: ParsedBookDocument?,
    isLoading: Boolean,
    prefs: UserPreferences,
    ttsState: EbookPlayerUiState = EbookPlayerUiState(),
    observeBookmarks: (Long) -> Flow<List<EbookBookmarkEntity>>,
    observeHighlights: (Long) -> Flow<List<EbookHighlightEntity>>,
    loadPdfPage: suspend (EbookEntity, Int) -> Bitmap?,
    loadCbzPage: suspend (EbookEntity, String) -> Bitmap?,
    onClose: () -> Unit,
    onUpdatePosition: (chapterIdx: Int, sentenceIdx: Int, pageIdx: Int, isFinished: Boolean) -> Unit,
    onLogReadingMs: (Long) -> Unit,
    onToggleReaderTts: (chapterIdx: Int, sentenceIdx: Int) -> Unit = { _, _ -> },
    onReaderTtsBack15: () -> Unit = {},
    onReaderTtsForward30: () -> Unit = {},
    onOpenListenMode: (chapterIdx: Int, sentenceIdx: Int) -> Unit,
    onAddBookmark: (chapterIdx: Int, chapterTitle: String, pageIdx: Int, sentenceIdx: Int, snippet: String) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onAddHighlight: (chapterIdx: Int, sentenceIdx: Int, quote: String, note: String, color: HighlightColor) -> Unit,
    onDeleteHighlight: (Long) -> Unit,
    onSetReaderTheme: (ReaderTheme) -> Unit,
    onSetReaderFont: (ReaderFont) -> Unit,
    onSetReaderFontSize: (Float) -> Unit,
    onSetReaderLineHeight: (Float) -> Unit,
    onSetReaderBrightness: (Float) -> Unit,
    onNotifyMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val bookmarks by observeBookmarks(book.id).collectAsState(initial = emptyList())
    val highlights by observeHighlights(book.id).collectAsState(initial = emptyList())

    var chapterIndex by remember(book.id) { mutableIntStateOf(book.currentChapterIndex.coerceAtLeast(0)) }
    var sentenceIndex by remember(book.id) { mutableIntStateOf(book.currentSentenceIndex.coerceAtLeast(0)) }
    var pageIndex by remember(book.id) { mutableIntStateOf(book.currentPageIndex.coerceAtLeast(0)) }
    var scrollTrigger by remember(book.id) { mutableIntStateOf(1) }

    LaunchedEffect(book.id, book.currentChapterIndex, book.currentSentenceIndex, book.currentPageIndex) {
        val extCh = book.currentChapterIndex.coerceAtLeast(0)
        val extSen = book.currentSentenceIndex.coerceAtLeast(0)
        val extPg = book.currentPageIndex.coerceAtLeast(0)
        if (extCh != chapterIndex || extSen != sentenceIndex || extPg != pageIndex) {
            chapterIndex = extCh
            sentenceIndex = extSen
            pageIndex = extPg
            scrollTrigger++
        }
    }

    var showTocSheet by remember { mutableStateOf(false) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var showAaSheet by remember { mutableStateOf(false) }
    var showBrightnessSheet by remember { mutableStateOf(false) }
    var zenMode by remember { mutableStateOf(false) }
    var activeSentenceMenu by remember { mutableStateOf<Pair<Int, String>?>(null) }

    BackHandler(enabled = zenMode) {
        zenMode = false
    }

    // Manage screen brightness inside reader and restore on exit
    DisposableEffect(activity, prefs.readerBrightness) {
        val window = activity?.window
        val orig = window?.attributes?.screenBrightness ?: -1f
        if (window != null && prefs.readerBrightness >= 0f) {
            val lp = window.attributes
            lp.screenBrightness = prefs.readerBrightness.coerceIn(0.05f, 1f)
            window.attributes = lp
        }
        onDispose {
            if (window != null) {
                val lp = window.attributes
                lp.screenBrightness = orig
                window.attributes = lp
            }
        }
    }

    // Track active reading time (every 15 seconds)
    LaunchedEffect(book.id) {
        while (true) {
            delay(15_000L)
            onLogReadingMs(15_000L)
        }
    }

    val rTheme = prefs.readerTheme
    val bgColor = Color(rTheme.bgHex)
    val textColor = Color(rTheme.textHex)
    val accentColor = Color(rTheme.accentHex)
    val fontFamily = when (prefs.readerFont) {
        ReaderFont.SERIF -> FontFamily.Serif
        ReaderFont.SANS -> FontFamily.SansSerif
        ReaderFont.MONO -> FontFamily.Monospace
    }

    val format = runCatching { EbookFormat.valueOf(book.format) }.getOrDefault(EbookFormat.TXT)
    val chapters = document?.chapters.orEmpty()
    val safeChIdx = chapterIndex.coerceIn(0, (chapters.size - 1).coerceAtLeast(0))
    val currentChapter = chapters.getOrNull(safeChIdx)
    val chapterSentences = currentChapter?.sentences.orEmpty()

    val isBookmarkedHere = bookmarks.any {
        if (format == EbookFormat.PDF || format == EbookFormat.CBZ) it.pageIndex == pageIndex
        else it.chapterIndex == safeChIdx
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Bar + Progress Bar (auto-hidden in Tap-Center Zen Mode)
        AnimatedVisibility(
            visible = !zenMode,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = textColor)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { showTocSheet = true },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (format == EbookFormat.PDF || format == EbookFormat.CBZ) {
                                "Page ${pageIndex + 1} / ${(document?.totalPages ?: book.totalPages).coerceAtLeast(1)}"
                            } else {
                                currentChapter?.title ?: book.title
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = book.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = textColor.copy(alpha = 0.68f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (format == EbookFormat.EPUB || format == EbookFormat.TXT) {
                            IconButton(onClick = { showSearchSheet = true }) {
                                Icon(Icons.Rounded.Search, contentDescription = "Search book", tint = textColor)
                            }
                        }
                        IconButton(onClick = { showTocSheet = true }) {
                            Icon(Icons.AutoMirrored.Rounded.FormatListBulleted, contentDescription = "Chapters & Bookmarks", tint = textColor)
                        }
                        IconButton(onClick = { zenMode = true }) {
                            Icon(Icons.Rounded.Fullscreen, contentDescription = "Zen full-screen mode", tint = textColor)
                        }
                        IconButton(onClick = {
                            val isPaged = format == EbookFormat.PDF || format == EbookFormat.CBZ
                            val matching = bookmarks.filter {
                                if (isPaged) it.pageIndex == pageIndex else it.chapterIndex == safeChIdx
                            }
                            if (matching.isNotEmpty()) {
                                matching.forEach { onDeleteBookmark(it.id) }
                                onNotifyMessage("Bookmark removed")
                            } else {
                                val snippet = if (isPaged) {
                                    "${book.title} — Page ${pageIndex + 1}"
                                } else {
                                    chapterSentences.getOrNull(sentenceIndex) ?: currentChapter?.title ?: book.title
                                }
                                onAddBookmark(
                                    safeChIdx,
                                    currentChapter?.title ?: "Page ${pageIndex + 1}",
                                    pageIndex,
                                    sentenceIndex,
                                    snippet
                                )
                            }
                        }) {
                            Icon(
                                imageVector = if (isBookmarkedHere) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = "Bookmark",
                                tint = if (isBookmarkedHere) accentColor else textColor
                            )
                        }
                    }
                }

                val progress = if (format == EbookFormat.PDF || format == EbookFormat.CBZ) {
                    val total = (document?.totalPages ?: 1).coerceAtLeast(1)
                    ((pageIndex + 1).toFloat() / total.toFloat()).coerceIn(0f, 1f)
                } else {
                    val total = chapters.size.coerceAtLeast(1)
                    ((safeChIdx + 1).toFloat() / total.toFloat()).coerceIn(0f, 1f)
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = accentColor,
                    trackColor = textColor.copy(alpha = 0.12f)
                )
            }
        }

        val isPagedFormat = format == EbookFormat.PDF || format == EbookFormat.CBZ
        val totalPagesOrChapters = if (isPagedFormat) {
            (document?.totalPages ?: book.totalPages).coerceAtLeast(1)
        } else {
            chapters.size.coerceAtLeast(1)
        }
        val currentPageOrChapter = if (isPagedFormat) pageIndex else safeChIdx
        val isThisBookInTts = ttsState.book?.id == book.id

        // Main Content Area (Unobstructed — no floating overlay buttons blocking text or pages)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (isLoading || document == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = accentColor)
                }
            } else if (isPagedFormat) {
                // Visual Page Renderer (PDF / CBZ) with swipe + edge-tap page turning
                var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
                var loadingPage by remember { mutableStateOf(true) }
                var zoomScale by remember(pageIndex) { mutableFloatStateOf(1f) }
                var dragAccum by remember(pageIndex) { mutableFloatStateOf(0f) }
                val transformState = rememberTransformableState { zoomChange, _, _ ->
                    zoomScale = (zoomScale * zoomChange).coerceIn(1f, 3.2f)
                }

                LaunchedEffect(book.id, pageIndex, format) {
                    loadingPage = true
                    pageBitmap = if (format == EbookFormat.PDF) {
                        loadPdfPage(book, pageIndex)
                    } else {
                        val entry = document.cbzEntryNames.getOrNull(pageIndex)
                        if (entry != null) loadCbzPage(book, entry) else null
                    }
                    loadingPage = false
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .transformable(transformState)
                        .pointerInput(pageIndex, document.totalPages, zoomScale) {
                            detectHorizontalDragGestures(
                                onDragStart = { dragAccum = 0f },
                                onHorizontalDrag = { _, dragAmount ->
                                    if (zoomScale <= 1.05f) dragAccum += dragAmount
                                },
                                onDragEnd = {
                                    if (zoomScale <= 1.05f) {
                                        if (dragAccum < -90f && pageIndex < document.totalPages - 1) {
                                            pageIndex++
                                            onUpdatePosition(pageIndex, 0, pageIndex, pageIndex >= document.totalPages - 1)
                                        } else if (dragAccum > 90f && pageIndex > 0) {
                                            pageIndex--
                                            onUpdatePosition(pageIndex, 0, pageIndex, false)
                                        }
                                    }
                                    dragAccum = 0f
                                }
                            )
                        }
                        .pointerInput(pageIndex, document.totalPages, zoomScale) {
                            detectTapGestures { tapOffset ->
                                if (zoomScale <= 1.05f) {
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    if (tapOffset.x < w * 0.22f && pageIndex > 0) {
                                        pageIndex--
                                        onUpdatePosition(pageIndex, 0, pageIndex, false)
                                    } else if (tapOffset.x > w * 0.78f && pageIndex < document.totalPages - 1) {
                                        pageIndex++
                                        onUpdatePosition(pageIndex, 0, pageIndex, pageIndex >= document.totalPages - 1)
                                    } else {
                                        zenMode = !zenMode
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (loadingPage) {
                        CircularProgressIndicator(color = accentColor)
                    } else if (pageBitmap != null) {
                        Image(
                            bitmap = pageBitmap!!.asImageBitmap(),
                            contentDescription = "Book page ${pageIndex + 1}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = zoomScale
                                    scaleY = zoomScale
                                }
                                .clip(RoundedCornerShape(10.dp))
                        )
                    } else {
                        Text("Could not render page ${pageIndex + 1}", color = textColor)
                    }
                }
            } else {
                // Reflowable EPUB / TXT Reader
                val chapterHighlights = remember(highlights, safeChIdx) {
                    highlights.filter { it.chapterIndex == safeChIdx }.associateBy { it.sentenceIndex }
                }
                val listState = rememberLazyListState()
                val headerItemsCount = if (safeChIdx == 0 && book.effectiveCoverModel.isNotBlank()) 2 else 1
                LaunchedEffect(book.id, safeChIdx, scrollTrigger) {
                    if (sentenceIndex > 0) {
                        val targetItem = (sentenceIndex + headerItemsCount).coerceAtMost(chapterSentences.size + headerItemsCount - 1)
                        runCatching { listState.scrollToItem(targetItem) }
                    } else {
                        runCatching { listState.scrollToItem(0) }
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures { zenMode = !zenMode }
                        },
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (safeChIdx == 0 && book.effectiveCoverModel.isNotBlank()) {
                        item {
                            AlbumArtworkBox(
                                albumArtUri = book.effectiveCoverModel,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp),
                                cornerRadius = 16.dp
                            )
                        }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = currentChapter?.title ?: "Chapter ${safeChIdx + 1}",
                                style = MaterialTheme.typography.headlineSmall,
                                fontFamily = fontFamily,
                                fontWeight = FontWeight.Black,
                                color = textColor
                            )
                            Text(
                                text = "Tap page for Zen Mode • Long-press line to highlight & define",
                                style = MaterialTheme.typography.labelSmall,
                                color = textColor.copy(alpha = 0.50f)
                            )
                        }
                    }

                    itemsIndexed(chapterSentences, key = { idx, _ -> "${safeChIdx}_$idx" }) { sIdx, sentence ->
                        val hl = chapterHighlights[sIdx]
                        val hlColor = hl?.let {
                            runCatching { Color(HighlightColor.valueOf(it.colorKey).colorHex) }.getOrNull()
                        }
                        val isCurrentlySpoken = isThisBookInTts &&
                            ttsState.chapterIndex == safeChIdx &&
                            ttsState.sentenceIndex == sIdx
                        val annotated = buildAnnotatedString {
                            if (hlColor != null) {
                                withStyle(SpanStyle(background = hlColor)) {
                                    append(sentence)
                                }
                            } else if (isCurrentlySpoken) {
                                withStyle(SpanStyle(background = accentColor.copy(alpha = 0.20f))) {
                                    append(sentence)
                                }
                            } else {
                                append(sentence)
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .combinedClickable(
                                    onClick = { zenMode = !zenMode },
                                    onLongClick = {
                                        sentenceIndex = sIdx
                                        onUpdatePosition(safeChIdx, sIdx, safeChIdx, false)
                                        activeSentenceMenu = sIdx to sentence
                                    }
                                )
                                .padding(vertical = 2.dp)
                        ) {
                            Text(
                                text = annotated,
                                fontSize = prefs.readerFontSizeSp.sp,
                                lineHeight = (prefs.readerFontSizeSp * prefs.readerLineHeight).sp,
                                fontFamily = fontFamily,
                                color = textColor
                            )
                            if (hl != null && hl.note.isNotBlank()) {
                                Surface(
                                    color = accentColor.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    Text(
                                        text = "Note: ${hl.note}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accentColor,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Chapter Navigation Footer at natural end of chapter
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Button(
                                onClick = {
                                    if (safeChIdx > 0) {
                                        chapterIndex = safeChIdx - 1
                                        sentenceIndex = 0
                                        onUpdatePosition(chapterIndex, 0, chapterIndex, false)
                                    }
                                },
                                enabled = safeChIdx > 0,
                                colors = ButtonDefaults.buttonColors(containerColor = accentColor)
                            ) {
                                Text("Prev Chapter")
                            }
                            Button(
                                onClick = {
                                    if (safeChIdx < chapters.lastIndex) {
                                        chapterIndex = safeChIdx + 1
                                        sentenceIndex = 0
                                        onUpdatePosition(chapterIndex, 0, chapterIndex, false)
                                    } else {
                                        onUpdatePosition(safeChIdx, sentenceIndex, safeChIdx, true)
                                        onNotifyMessage("Book completed!")
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = accentColor)
                            ) {
                                Text(if (safeChIdx < chapters.lastIndex) "Next Chapter" else "Finish Book")
                            }
                        }
                    }
                }
            }
        }

        // Clean, Uncluttered Docked Bottom Bar (Auto-hidden in Tap-Center Zen Mode)
        AnimatedVisibility(
            visible = !zenMode,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Surface(
                color = bgColor,
                border = BorderStroke(1.dp, textColor.copy(alpha = 0.14f)),
                modifier = Modifier.fillMaxWidth()
            ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Row 1: Unobtrusive Page/Chapter Switcher + Direct Play/Pause/Skip Controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Compact Pager (never overlaps book content)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = {
                                if (isPagedFormat) {
                                    if (pageIndex > 0) {
                                        pageIndex--
                                        onUpdatePosition(pageIndex, 0, pageIndex, false)
                                    }
                                } else if (safeChIdx > 0) {
                                    chapterIndex = safeChIdx - 1
                                    sentenceIndex = 0
                                    onUpdatePosition(chapterIndex, 0, chapterIndex, false)
                                }
                            },
                            enabled = currentPageOrChapter > 0,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                Icons.Rounded.ChevronLeft,
                                contentDescription = if (isPagedFormat) "Previous page" else "Previous chapter",
                                tint = if (currentPageOrChapter > 0) textColor else textColor.copy(alpha = 0.28f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = textColor.copy(alpha = 0.08f),
                            onClick = { showTocSheet = true }
                        ) {
                            Text(
                                text = if (isPagedFormat) {
                                    "${pageIndex + 1} / $totalPagesOrChapters"
                                } else {
                                    "Ch ${safeChIdx + 1}/$totalPagesOrChapters"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = textColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                if (isPagedFormat) {
                                    if (pageIndex < totalPagesOrChapters - 1) {
                                        pageIndex++
                                        onUpdatePosition(pageIndex, 0, pageIndex, pageIndex >= totalPagesOrChapters - 1)
                                    }
                                } else if (safeChIdx < chapters.lastIndex) {
                                    chapterIndex = safeChIdx + 1
                                    sentenceIndex = 0
                                    onUpdatePosition(chapterIndex, 0, chapterIndex, false)
                                }
                            },
                            enabled = currentPageOrChapter < totalPagesOrChapters - 1,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = if (isPagedFormat) "Next page" else "Next chapter",
                                tint = if (currentPageOrChapter < totalPagesOrChapters - 1) {
                                    textColor
                                } else {
                                    textColor.copy(alpha = 0.28f)
                                },
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // Direct Listen / Play / Pause / Skip (works directly in reader without stuffing UI)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isThisBookInTts) {
                            IconButton(
                                onClick = onReaderTtsBack15,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Replay10,
                                    contentDescription = "Rewind",
                                    tint = textColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = accentColor,
                                onClick = {
                                    val targetCh = if (isPagedFormat) pageIndex else safeChIdx
                                    onToggleReaderTts(targetCh, sentenceIndex)
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (ttsState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (ttsState.isPlaying) "Pause audio" else "Play audio",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = onReaderTtsForward30,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Forward30,
                                    contentDescription = "Forward",
                                    tint = textColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = accentColor,
                                onClick = {
                                    val targetCh = if (isPagedFormat) pageIndex else safeChIdx
                                    onToggleReaderTts(targetCh, sentenceIndex)
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Listen", tint = Color.White, modifier = Modifier.size(16.dp))
                                    Text("Play", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Black)
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                val targetCh = if (isPagedFormat) pageIndex else safeChIdx
                                onOpenListenMode(targetCh, sentenceIndex)
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Headphones,
                                contentDescription = "Full audio player",
                                tint = if (isThisBookInTts) accentColor else textColor.copy(alpha = 0.78f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = textColor.copy(alpha = 0.10f))

                // Row 2: Aa | 4 Theme Dots | Brightness
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Aa",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = textColor,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showAaSheet = true }
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        ReaderTheme.entries.forEach { themeOption ->
                            val selected = prefs.readerTheme == themeOption
                            Box(
                                modifier = Modifier
                                    .size(if (selected) 26.dp else 22.dp)
                                    .clip(CircleShape)
                                    .background(Color(themeOption.bgHex))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.5.dp,
                                        color = if (selected) accentColor else textColor.copy(alpha = 0.4f),
                                        shape = CircleShape
                                    )
                                    .clickable { onSetReaderTheme(themeOption) }
                            )
                        }
                    }

                    IconButton(onClick = { showBrightnessSheet = true }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Brightness6, contentDescription = "Brightness", tint = textColor)
                    }
                }
            }
        }
        }
    }

    // Sentence Action Dialog: Highlight (Red/Blue/Yellow) + Note + Dictionary + Quote Image Card + Listen from here
    activeSentenceMenu?.let { (sIdx, sentenceText) ->
        var noteText by remember(sIdx) { mutableStateOf("") }
        var selectedHlColor by remember(sIdx) { mutableStateOf(HighlightColor.RED) }
        val firstLongWord = remember(sentenceText) {
            sentenceText.split(Regex("\\s+"))
                .firstOrNull { it.length >= 5 }
                ?: sentenceText.substringBefore(' ')
        }
        val dictResult = remember(firstLongWord, chapters) {
            OfflineDictionary.lookup(firstLongWord, chapters)
        }

        AlertDialog(
            onDismissRequest = { activeSentenceMenu = null },
            title = { Text("Line Actions & Highlight") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "\"${sentenceText.take(160)}${if (sentenceText.length > 160) "..." else ""}\"",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${dictResult.word} (${dictResult.partOfSpeech})", fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelLarge)
                            Text(dictResult.definition, style = MaterialTheme.typography.bodySmall)
                            if (dictResult.inBookMatches > 0) {
                                Text("Found ${dictResult.inBookMatches}x in book", style = MaterialTheme.typography.labelSmall, color = accentColor)
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HighlightColor.entries.forEach { hc ->
                            FilterChip(
                                selected = selectedHlColor == hc,
                                onClick = { selectedHlColor = hc },
                                label = { Text(hc.label.substringBefore(' ')) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("Optional Note") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            val saved = SpiderQuoteCardExporter.saveQuoteCard(
                                context = context,
                                quote = sentenceText,
                                bookTitle = book.title,
                                author = book.author
                            )
                            onNotifyMessage(if (saved != null) "Quote Card saved to $saved" else "Could not export card")
                            activeSentenceMenu = null
                        }) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Quote Card")
                        }
                        TextButton(onClick = {
                            activeSentenceMenu = null
                            onOpenListenMode(safeChIdx, sIdx)
                        }) {
                            Icon(Icons.Rounded.Headphones, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Listen Here")
                        }
                        val existingHl = highlights.firstOrNull { it.chapterIndex == safeChIdx && it.sentenceIndex == sIdx }
                        if (existingHl != null) {
                            TextButton(onClick = {
                                onDeleteHighlight(existingHl.id)
                                activeSentenceMenu = null
                            }) {
                                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Un-highlight")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddHighlight(safeChIdx, sIdx, sentenceText, noteText, selectedHlColor)
                        activeSentenceMenu = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor)
                ) { Text("Highlight") }
            },
            dismissButton = {
                TextButton(onClick = { activeSentenceMenu = null }) { Text("Close") }
            }
        )
    }

    // Aa Typography Sheet
    if (showAaSheet) {
        ModalBottomSheet(onDismissRequest = { showAaSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Typography & Reader Style", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReaderFont.entries.forEach { f ->
                        FilterChip(
                            selected = prefs.readerFont == f,
                            onClick = { onSetReaderFont(f) },
                            label = { Text(f.label, fontWeight = FontWeight.Bold) }
                        )
                    }
                }
                Text("Font Size: ${prefs.readerFontSizeSp.toInt()}sp", fontWeight = FontWeight.Bold)
                Slider(
                    value = prefs.readerFontSizeSp,
                    onValueChange = onSetReaderFontSize,
                    valueRange = 14f..28f
                )
                Text("Line Spacing: ${String.format(java.util.Locale.US, "%.2fx", prefs.readerLineHeight)}", fontWeight = FontWeight.Bold)
                Slider(
                    value = prefs.readerLineHeight,
                    onValueChange = onSetReaderLineHeight,
                    valueRange = 1.25f..2.1f
                )
                Spacer(modifier = Modifier.height(18.dp))
            }
        }
    }

    // Brightness Sheet
    if (showBrightnessSheet) {
        ModalBottomSheet(onDismissRequest = { showBrightnessSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Reader Brightness", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                val sliderVal = if (prefs.readerBrightness < 0f) 0.5f else prefs.readerBrightness
                Slider(
                    value = sliderVal,
                    onValueChange = onSetReaderBrightness,
                    valueRange = 0.05f..1f
                )
                TextButton(onClick = {
                    onSetReaderBrightness(-1f)
                    showBrightnessSheet = false
                }) {
                    Text("Use System Brightness")
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Table of Contents + Bookmarks + Highlights Sheet
    if (showTocSheet) {
        var tocTab by remember { mutableIntStateOf(0) }
        ModalBottomSheet(onDismissRequest = { showTocSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = tocTab == 0, onClick = { tocTab = 0 }, label = { Text("Chapters (${chapters.size})") })
                    FilterChip(selected = tocTab == 1, onClick = { tocTab = 1 }, label = { Text("Bookmarks (${bookmarks.size})") })
                    FilterChip(selected = tocTab == 2, onClick = { tocTab = 2 }, label = { Text("Highlights (${highlights.size})") })
                }

                when (tocTab) {
                    0 -> LazyColumn(modifier = Modifier.height(320.dp)) {
                        itemsIndexed(chapters) { idx, ch ->
                            val active = idx == (if (format == EbookFormat.PDF || format == EbookFormat.CBZ) pageIndex else safeChIdx)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        chapterIndex = idx
                                        pageIndex = idx
                                        sentenceIndex = 0
                                        onUpdatePosition(idx, 0, idx, false)
                                        showTocSheet = false
                                    }
                                    .padding(vertical = 10.dp, horizontal = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = ch.title,
                                    fontWeight = if (active) FontWeight.Black else FontWeight.Medium,
                                    color = if (active) accentColor else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                if (active) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = accentColor)
                            }
                        }
                    }
                    1 -> LazyColumn(modifier = Modifier.height(320.dp)) {
                        items(bookmarks, key = { it.id }) { bm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        chapterIndex = bm.chapterIndex
                                        pageIndex = bm.pageIndex
                                        sentenceIndex = bm.sentenceIndex
                                        scrollTrigger++
                                        onUpdatePosition(bm.chapterIndex, bm.sentenceIndex, bm.pageIndex, false)
                                        showTocSheet = false
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(bm.chapterTitle, fontWeight = FontWeight.Bold)
                                    Text(bm.snippet, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Remove")
                                }
                            }
                        }
                    }
                    else -> LazyColumn(modifier = Modifier.height(320.dp)) {
                        items(highlights, key = { it.id }) { hl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        chapterIndex = hl.chapterIndex
                                        sentenceIndex = hl.sentenceIndex
                                        scrollTrigger++
                                        onUpdatePosition(hl.chapterIndex, hl.sentenceIndex, hl.chapterIndex, false)
                                        showTocSheet = false
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("\"${hl.quoteText}\"", maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                                    if (hl.note.isNotBlank()) {
                                        Text("Note: ${hl.note}", style = MaterialTheme.typography.bodySmall, color = accentColor)
                                    }
                                }
                                IconButton(onClick = {
                                    val saved = SpiderQuoteCardExporter.saveQuoteCard(
                                        context = context,
                                        quote = hl.quoteText,
                                        bookTitle = book.title,
                                        author = book.author
                                    )
                                    onNotifyMessage(if (saved != null) "Quote Card saved to $saved" else "Could not export card")
                                }) {
                                    Icon(Icons.Rounded.Share, contentDescription = "Export quote card")
                                }
                                IconButton(onClick = { onDeleteHighlight(hl.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete")
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    // Search Inside Book Sheet
    if (showSearchSheet) {
        var bookQuery by remember { mutableStateOf("") }
        val matches = remember(bookQuery, chapters) {
            val q = bookQuery.trim().lowercase()
            if (q.length < 2) emptyList()
            else chapters.flatMap { ch ->
                ch.sentences.mapIndexedNotNull { sIdx, line ->
                    if (line.lowercase().contains(q)) Triple(ch.index, sIdx, "${ch.title}: $line") else null
                }
            }.take(40)
        }
        ModalBottomSheet(onDismissRequest = { showSearchSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Search Inside Book", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                OutlinedTextField(
                    value = bookQuery,
                    onValueChange = { bookQuery = it },
                    placeholder = { Text("Search keywords, names, quotes...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(modifier = Modifier.height(300.dp)) {
                    items(matches) { (chIdx, sIdx, preview) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    chapterIndex = chIdx
                                    sentenceIndex = sIdx
                                    scrollTrigger++
                                    onUpdatePosition(chIdx, sIdx, chIdx, false)
                                    showSearchSheet = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(preview, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }
}
