package com.presy.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.widget.RemoteViews
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.presy.app.R
import com.presy.app.data.EbookFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class PresyEbookReaderWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PresyEbookReaderWidget()
}

class PresyEbookReaderWidget : GlanceAppWidget() {
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition
    override val sizeMode: SizeMode = SizeMode.Responsive(RESPONSIVE_BUCKETS)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initialData = withContext(Dispatchers.IO) {
            val spiderAvatarBmp = decodeDownsampledWidgetBitmapFromResource(
                context = context,
                resId = R.drawable.spider_widget_avatar,
                distinctImageCount = 3,
                maxWidthDp = 64,
                maxHeightDp = 64
            )
            val darkMaskBmp = decodeDownsampledWidgetBitmapFromResource(
                context = context,
                resId = R.drawable.spider_widget_mask_art,
                distinctImageCount = 3,
                maxWidthDp = 160,
                maxHeightDp = 90,
                config = Bitmap.Config.ARGB_8888
            )
            val lightMaskBmp = decodeDownsampledWidgetBitmapFromResource(
                context = context,
                resId = R.drawable.spider_widget_mask_light,
                distinctImageCount = 3,
                maxWidthDp = 160,
                maxHeightDp = 90,
                config = Bitmap.Config.ARGB_8888
            )
            val stored = runCatching {
                getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
            }.getOrNull()

            val ep = PresyWidgetStateUpdater.entryPoint(context)
            val userPrefs = ep.settingsStore().preferencesFlow.first()
            val widgetStyle = stored?.get(PresyEbookReaderWidgetKeys.WIDGET_STYLE) ?: userPrefs.widgetThemeStyle.name
            val dao = ep.libraryDao()
            val storedBookId = stored?.get(PresyEbookReaderWidgetKeys.BOOK_ID) ?: -1L
            val book = (if (storedBookId != -1L) dao.getEbookById(storedBookId) else null)
                ?: dao.observeAllEbooks().first().firstOrNull()
                ?: ep.ebookTtsPlayer().state.value.book

            val doc = book?.let {
                runCatching { PresyWidgetBookCache.getOrLoad(it, ep.ebookParser()) }.getOrNull()
            }
            val chIdx = book?.currentChapterIndex?.coerceAtLeast(0) ?: 0
            val senIdx = book?.currentSentenceIndex?.coerceAtLeast(0) ?: 0
            val pgIdx = book?.currentPageIndex?.coerceAtLeast(0) ?: 0
            val chapter = doc?.chapters?.getOrNull(chIdx)

            val bookId = book?.id ?: -1L
            val title = book?.title ?: "PRESY Reader"
            val author = book?.author ?: "Offline Library"
            val chapterTitle = chapter?.title?.takeIf { it.isNotBlank() }
                ?: if (book?.format == EbookFormat.PDF.name || book?.format == EbookFormat.CBZ.name) {
                    "Page ${pgIdx + 1}"
                } else {
                    "Chapter ${chIdx + 1}"
                }
            val excerpt = if (book == null) {
                "Import an EPUB, PDF, TXT, or CBZ eBook in PRESY to read live excerpts and step through lines on your home screen."
            } else if (book.format == EbookFormat.CBZ.name) {
                "Comic page ${pgIdx + 1} of ${book.totalPages.coerceAtLeast(1)} ready — tap Read to view full Spider-Panel artwork."
            } else {
                WidgetTextFormatter.formatExcerpt(
                    sentence = chapter?.sentences?.getOrNull(senIdx),
                    fallbackChapterText = chapter?.paragraphs?.firstOrNull(),
                    maxChars = 190
                )
            }
            val (progressLabel, progressPct) = if (book != null) {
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
            val coverPath = book?.effectiveCoverModel.orEmpty()
            val isBookmarked = if (book != null) {
                val bookmarks = runCatching { dao.observeEbookBookmarks(book.id).first() }.getOrDefault(emptyList())
                val isPaged = book.format == EbookFormat.PDF.name || book.format == EbookFormat.CBZ.name
                bookmarks.any { if (isPaged) it.pageIndex == pgIdx else it.chapterIndex == chIdx }
            } else {
                false
            }

            val coverBmp = resolveBookCoverBitmap(
                context = context,
                coverModel = coverPath,
                distinctImageCount = 3,
                maxWidthDp = 72,
                maxHeightDp = 96
            )
            InitialReaderSnapshot(
                bookId = bookId,
                title = title,
                author = author,
                chapterTitle = chapterTitle,
                excerpt = excerpt,
                progressLabel = progressLabel,
                progressPct = progressPct,
                coverPath = coverPath,
                isBookmarked = isBookmarked,
                widgetStyle = widgetStyle,
                spiderAvatarBitmap = spiderAvatarBmp,
                darkMaskBitmap = darkMaskBmp,
                lightMaskBitmap = lightMaskBmp,
                coverBitmap = coverBmp
            )
        }

        provideContent {
            val prefs = currentState<Preferences>()
            val revision = prefs[PresyEbookReaderWidgetKeys.REVISION] ?: 0
            val hasStored = prefs[PresyEbookReaderWidgetKeys.REVISION] != null
            val bookId = if (hasStored) prefs[PresyEbookReaderWidgetKeys.BOOK_ID] ?: -1L else initialData.bookId
            val title = if (hasStored) prefs[PresyEbookReaderWidgetKeys.TITLE].orEmpty() else initialData.title
            val author = if (hasStored) prefs[PresyEbookReaderWidgetKeys.AUTHOR].orEmpty() else initialData.author
            val chapterTitle = if (hasStored) prefs[PresyEbookReaderWidgetKeys.CHAPTER_TITLE].orEmpty() else initialData.chapterTitle
            val excerpt = if (hasStored) prefs[PresyEbookReaderWidgetKeys.EXCERPT].orEmpty() else initialData.excerpt
            val progressLabel = if (hasStored) prefs[PresyEbookReaderWidgetKeys.PROGRESS_LABEL].orEmpty() else initialData.progressLabel
            val progressPct = if (hasStored) prefs[PresyEbookReaderWidgetKeys.PROGRESS_PCT] ?: 0 else initialData.progressPct
            val coverPath = if (hasStored) prefs[PresyEbookReaderWidgetKeys.COVER_PATH].orEmpty() else initialData.coverPath
            val isBookmarked = if (hasStored) prefs[PresyEbookReaderWidgetKeys.IS_BOOKMARKED] ?: false else initialData.isBookmarked
            val widgetStyle = prefs[PresyEbookReaderWidgetKeys.WIDGET_STYLE] ?: initialData.widgetStyle
            val visual = resolveWidgetVisualSpec(widgetStyle)

            val cachedCoverBitmap = remember(revision, coverPath) {
                WidgetBitmapCache.get("book|$coverPath|72x96")
                    ?: if (coverPath == initialData.coverPath) {
                        initialData.coverBitmap
                    } else {
                        null
                    }
            }

            val size = LocalSize.current
            val (isCompact, isWide, isTall) = resolveReaderWidgetLayout(
                widthDp = size.width.value,
                heightDp = size.height.value
            )

            val maskBmp = when (visual.spiderHeroWatermarkRes) {
                R.drawable.spider_widget_mask_art -> initialData.darkMaskBitmap
                R.drawable.spider_widget_mask_light -> initialData.lightMaskBitmap
                else -> null
            }

            GlanceTheme {
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .appWidgetBackground()
                        .background(ImageProvider(visual.readerBgRes))
                        .cornerRadius(26.dp)
                        .clickable(
                            PresyWidgetNav.launchAppAction(
                                context = context,
                                destination = PresyWidgetNav.DEST_EBOOK_READER,
                                bookId = bookId
                            )
                        )
                ) {
                    if (maskBmp != null) {
                        SpiderWidgetWatermarkOverlay(
                            bitmap = maskBmp,
                            width = if (isCompact) 118.dp else 160.dp,
                            height = if (isCompact) 66.dp else 90.dp,
                            alignment = Alignment.TopEnd
                        )
                    }

                    if (visual.showSpiderWebs) {
                        SpiderWidgetCornerDecorations(
                            webWidth = if (isCompact) 42.dp else 54.dp,
                            webHeight = if (isCompact) 28.dp else 36.dp
                        )
                    }

                    Column(
                        modifier = GlanceModifier
                            .fillMaxSize()
                            .padding(
                                horizontal = if (isCompact) 10.dp else 14.dp,
                                vertical = if (isCompact) 8.dp else 12.dp
                            )
                    ) {
                        Row(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!isCompact) {
                                val displayBmp = cachedCoverBitmap ?: initialData.spiderAvatarBitmap
                                Box(
                                    modifier = GlanceModifier
                                        .width(38.dp)
                                        .height(50.dp)
                                        .cornerRadius(11.dp)
                                        .background(if (visual.showSpiderBadge) PresyWidgetColors.SpiderBlueBright else PresyWidgetColors.SpiderRed)
                                        .padding(1.5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = GlanceModifier
                                            .fillMaxSize()
                                            .cornerRadius(9.5.dp)
                                            .background(PresyWidgetColors.SpiderRed)
                                            .padding(1.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = GlanceModifier
                                                .fillMaxSize()
                                                .cornerRadius(8.5.dp)
                                                .background(visual.artHolderBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (displayBmp != null) {
                                                Image(
                                                    provider = ImageProvider(displayBmp),
                                                    contentDescription = title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = GlanceModifier.fillMaxSize().cornerRadius(8.5.dp)
                                                )
                                            } else {
                                                Image(
                                                    provider = ImageProvider(R.drawable.ic_widget_book),
                                                    contentDescription = null,
                                                    colorFilter = ColorFilter.tint(visual.iconTint),
                                                    modifier = GlanceModifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = GlanceModifier.width(10.dp))
                            }

                            Column(modifier = GlanceModifier.defaultWeight()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = GlanceModifier
                                            .cornerRadius(8.dp)
                                            .background(PresyWidgetColors.SpiderRed)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = progressLabel.ifBlank { "READER" },
                                            style = TextStyle(
                                                color = PresyWidgetColors.WhiteText,
                                                fontSize = 8.5.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            maxLines = 1
                                        )
                                    }
                                    if (!isCompact && chapterTitle.isNotBlank()) {
                                        Spacer(modifier = GlanceModifier.width(6.dp))
                                        Text(
                                            text = chapterTitle,
                                            style = TextStyle(
                                                color = visual.accentSubtitle,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            maxLines = 1
                                        )
                                    }
                                }

                                Spacer(modifier = GlanceModifier.height(2.dp))

                                Text(
                                    text = title.ifBlank { "PRESY Reader" },
                                    style = TextStyle(
                                        color = visual.primaryText,
                                        fontSize = if (isCompact) 12.5.sp else 14.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1
                                )

                                if (!isCompact) {
                                    Text(
                                        text = author,
                                        style = TextStyle(
                                            color = visual.secondaryText,
                                            fontSize = 11.sp
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }

                            Spacer(modifier = GlanceModifier.width(6.dp))

                            Box(
                                modifier = GlanceModifier
                                    .size(if (isCompact) 30.dp else 34.dp)
                                    .cornerRadius(if (isCompact) 15.dp else 17.dp)
                                    .background(
                                        if (isBookmarked) PresyWidgetColors.SpiderRed else visual.buttonBg
                                    )
                                    .clickable(actionRunCallback<EbookReaderBookmarkAction>()),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    provider = ImageProvider(
                                        if (isBookmarked) R.drawable.ic_widget_bookmark_filled
                                        else R.drawable.ic_widget_bookmark
                                    ),
                                    contentDescription = "Bookmark passage",
                                    colorFilter = ColorFilter.tint(
                                        if (isBookmarked) PresyWidgetColors.GoldIconTint else visual.iconTint
                                    ),
                                    modifier = GlanceModifier.size(if (isCompact) 16.dp else 18.dp)
                                )
                            }
                        }

                        Spacer(modifier = GlanceModifier.height(if (isCompact) 4.dp else 7.dp))

                        Box(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .defaultWeight()
                                .cornerRadius(if (isCompact) 12.dp else 16.dp)
                                .background(visual.readerPaperBg)
                                .padding(
                                    horizontal = if (isCompact) 9.dp else 12.dp,
                                    vertical = if (isCompact) 5.dp else 9.dp
                                ),
                            contentAlignment = Alignment.TopStart
                        ) {
                            Text(
                                text = excerpt,
                                style = TextStyle(
                                    color = visual.readerPaperText,
                                    fontSize = if (isCompact) 11.sp else 13.sp,
                                    fontFamily = FontFamily.Serif,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = if (isTall) 6 else if (isCompact) 2 else 4
                            )
                        }

                        Spacer(modifier = GlanceModifier.height(if (isCompact) 4.dp else 7.dp))

                        val btnHeight = if (isCompact) 28.dp else 32.dp
                        val btnRadius = if (isCompact) 14.dp else 16.dp
                        Row(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = GlanceModifier
                                    .height(btnHeight)
                                    .cornerRadius(btnRadius)
                                    .background(visual.buttonBg)
                                    .clickable(actionRunCallback<EbookReaderPrevLineAction>())
                                    .padding(horizontal = if (isWide) 10.dp else 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Image(
                                        provider = ImageProvider(R.drawable.ic_widget_prev),
                                        contentDescription = "Previous passage",
                                        colorFilter = ColorFilter.tint(visual.iconTint),
                                        modifier = GlanceModifier.size(14.dp)
                                    )
                                    if (isWide) {
                                        Spacer(modifier = GlanceModifier.width(3.dp))
                                        Text(
                                            text = "Prev",
                                            style = TextStyle(
                                                color = visual.primaryText,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = GlanceModifier.width(5.dp))

                            Box(
                                modifier = GlanceModifier
                                    .height(btnHeight)
                                    .cornerRadius(btnRadius)
                                    .background(visual.buttonBg)
                                    .clickable(actionRunCallback<EbookReaderNextLineAction>())
                                    .padding(horizontal = if (isWide) 10.dp else 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (isWide) {
                                        Text(
                                            text = "Next",
                                            style = TextStyle(
                                                color = visual.primaryText,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            maxLines = 1
                                        )
                                        Spacer(modifier = GlanceModifier.width(3.dp))
                                    }
                                    Image(
                                        provider = ImageProvider(R.drawable.ic_widget_next),
                                        contentDescription = "Next passage",
                                        colorFilter = ColorFilter.tint(visual.iconTint),
                                        modifier = GlanceModifier.size(14.dp)
                                    )
                                }
                            }

                            Spacer(modifier = GlanceModifier.defaultWeight())

                            if (!isCompact) {
                                Box(
                                    modifier = GlanceModifier
                                        .height(btnHeight)
                                        .cornerRadius(btnRadius)
                                        .background(PresyWidgetColors.SpiderBlue)
                                        .clickable(
                                            PresyWidgetNav.launchAppAction(
                                                context = context,
                                                destination = PresyWidgetNav.DEST_EBOOK_PLAYER,
                                                bookId = bookId
                                            )
                                        )
                                        .padding(horizontal = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Image(
                                            provider = ImageProvider(R.drawable.ic_widget_headphones),
                                            contentDescription = "Listen",
                                            colorFilter = ColorFilter.tint(PresyWidgetColors.WhiteText),
                                            modifier = GlanceModifier.size(14.dp)
                                        )
                                        Spacer(modifier = GlanceModifier.width(4.dp))
                                        Text(
                                            text = "Listen",
                                            style = TextStyle(
                                                color = PresyWidgetColors.WhiteText,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            maxLines = 1
                                        )
                                    }
                                }
                                Spacer(modifier = GlanceModifier.width(6.dp))
                            }

                            Box(
                                modifier = GlanceModifier
                                    .height(btnHeight)
                                    .cornerRadius(btnRadius)
                                    .background(PresyWidgetColors.SpiderRed)
                                    .clickable(
                                        PresyWidgetNav.launchAppAction(
                                            context = context,
                                            destination = PresyWidgetNav.DEST_EBOOK_READER,
                                            bookId = bookId
                                        )
                                    )
                                    .padding(horizontal = if (isCompact) 9.dp else 11.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Image(
                                        provider = ImageProvider(R.drawable.ic_widget_book),
                                        contentDescription = "Open Reader",
                                        colorFilter = ColorFilter.tint(PresyWidgetColors.WhiteText),
                                        modifier = GlanceModifier.size(14.dp)
                                    )
                                    Spacer(modifier = GlanceModifier.width(4.dp))
                                    Text(
                                        text = if (progressPct > 0) "Read" else "Open",
                                        style = TextStyle(
                                            color = PresyWidgetColors.WhiteText,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onCompositionError(
        context: Context,
        glanceId: GlanceId,
        appWidgetId: Int,
        throwable: Throwable
    ) {
        val fallback = RemoteViews(context.packageName, android.R.layout.simple_list_item_1).apply {
            setTextViewText(android.R.id.text1, "PRESY eBook Reader Widget — Tap to open")
        }
        AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, fallback)
    }

    private data class InitialReaderSnapshot(
        val bookId: Long,
        val title: String,
        val author: String,
        val chapterTitle: String,
        val excerpt: String,
        val progressLabel: String,
        val progressPct: Int,
        val coverPath: String,
        val isBookmarked: Boolean,
        val widgetStyle: String,
        val spiderAvatarBitmap: Bitmap?,
        val darkMaskBitmap: Bitmap?,
        val lightMaskBitmap: Bitmap?,
        val coverBitmap: Bitmap?
    )

    companion object {
        private val RESPONSIVE_BUCKETS = setOf(
            DpSize(180.dp, 120.dp),
            DpSize(250.dp, 180.dp),
            DpSize(320.dp, 240.dp)
        )
    }
}
