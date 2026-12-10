package com.presy.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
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
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.presy.app.R
import com.presy.app.data.WidgetThemeStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class PresyEbookPlayerWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PresyEbookPlayerWidget()
}

class PresyEbookPlayerWidget : GlanceAppWidget() {
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition
    override val sizeMode: SizeMode = SizeMode.Responsive(RESPONSIVE_BUCKETS)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initialData = withContext(Dispatchers.IO) {
            val spiderAvatarBmp = decodeDownsampledWidgetBitmapFromResource(
                context = context,
                resId = R.drawable.spider_widget_avatar,
                distinctImageCount = 3,
                maxWidthDp = 72,
                maxHeightDp = 72
            )
            val darkMaskBmp = decodeDownsampledWidgetBitmapFromResource(
                context = context,
                resId = R.drawable.spider_widget_mask_art,
                distinctImageCount = 3,
                maxWidthDp = 148,
                maxHeightDp = 82,
                config = Bitmap.Config.ARGB_8888
            )
            val lightMaskBmp = decodeDownsampledWidgetBitmapFromResource(
                context = context,
                resId = R.drawable.spider_widget_mask_light,
                distinctImageCount = 3,
                maxWidthDp = 148,
                maxHeightDp = 82,
                config = Bitmap.Config.ARGB_8888
            )
            val stored = runCatching {
                getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
            }.getOrNull()

            val ep = PresyWidgetStateUpdater.entryPoint(context)
            val userPrefs = ep.settingsStore().preferencesFlow.first()
            val widgetStyle = stored?.get(PresyEbookPlayerWidgetKeys.WIDGET_STYLE) ?: userPrefs.widgetThemeStyle.name
            val tts = ep.ebookTtsPlayer().state.value
            val dao = ep.libraryDao()
            val storedBookId = stored?.get(PresyEbookPlayerWidgetKeys.BOOK_ID) ?: -1L
            val book = tts.book
                ?: (if (storedBookId != -1L) dao.getEbookById(storedBookId) else null)
                ?: dao.observeAllEbooks().first().firstOrNull()

            val doc = when {
                book == null -> null
                tts.book?.id == book.id && tts.document != null -> tts.document
                else -> runCatching { PresyWidgetBookCache.getOrLoad(book, ep.ebookParser()) }.getOrNull()
            }
            val chIdx = if (tts.book?.id == book?.id) tts.chapterIndex else book?.currentChapterIndex ?: 0
            val senIdx = if (tts.book?.id == book?.id) tts.sentenceIndex else book?.currentSentenceIndex ?: 0
            val chapter = doc?.chapters?.getOrNull(chIdx)

            val bookId = book?.id ?: -1L
            val title = book?.title ?: "No eBook Selected"
            val author = book?.author ?: "PRESY Voice"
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
            val chTitle = chapter?.title?.takeIf { it.isNotBlank() } ?: "Chapter ${chIdx + 1}"
            val chapterLabel = if (book != null) "$chTitle • $pct%" else "Offline eBook TTS"
            val excerpt = if (book == null) {
                "Import an EPUB, PDF, or TXT book to listen offline."
            } else {
                WidgetTextFormatter.formatExcerpt(
                    sentence = chapter?.sentences?.getOrNull(senIdx),
                    fallbackChapterText = chapter?.paragraphs?.firstOrNull(),
                    maxChars = 115
                )
            }
            val coverPath = book?.effectiveCoverModel.orEmpty()
            val isPlaying = if (tts.book != null) tts.isPlaying else false

            val coverBmp = resolveBookCoverBitmap(
                context = context,
                coverModel = coverPath,
                distinctImageCount = 3,
                maxWidthDp = 84,
                maxHeightDp = 108
            )
            InitialEbookPlayerSnapshot(
                bookId = bookId,
                title = title,
                author = author,
                chapterLabel = chapterLabel,
                excerpt = excerpt,
                coverPath = coverPath,
                isPlaying = isPlaying,
                widgetStyle = widgetStyle,
                spiderAvatarBitmap = spiderAvatarBmp,
                darkMaskBitmap = darkMaskBmp,
                lightMaskBitmap = lightMaskBmp,
                coverBitmap = coverBmp
            )
        }

        provideContent {
            val prefs = currentState<Preferences>()
            val revision = prefs[PresyEbookPlayerWidgetKeys.REVISION] ?: 0
            val hasStored = prefs[PresyEbookPlayerWidgetKeys.REVISION] != null
            val bookId = if (hasStored) prefs[PresyEbookPlayerWidgetKeys.BOOK_ID] ?: -1L else initialData.bookId
            val title = if (hasStored) prefs[PresyEbookPlayerWidgetKeys.TITLE].orEmpty() else initialData.title
            val author = if (hasStored) prefs[PresyEbookPlayerWidgetKeys.AUTHOR].orEmpty() else initialData.author
            val chapterLabel = if (hasStored) prefs[PresyEbookPlayerWidgetKeys.CHAPTER_LABEL].orEmpty() else initialData.chapterLabel
            val excerpt = if (hasStored) prefs[PresyEbookPlayerWidgetKeys.EXCERPT].orEmpty() else initialData.excerpt
            val coverPath = if (hasStored) prefs[PresyEbookPlayerWidgetKeys.COVER_PATH].orEmpty() else initialData.coverPath
            val isPlaying = if (hasStored) prefs[PresyEbookPlayerWidgetKeys.IS_PLAYING] ?: false else initialData.isPlaying
            val widgetStyle = prefs[PresyEbookPlayerWidgetKeys.WIDGET_STYLE] ?: initialData.widgetStyle
            val visual = resolveWidgetVisualSpec(widgetStyle)

            val cachedCoverBitmap = remember(revision, coverPath) {
                WidgetBitmapCache.get("book|$coverPath|84x108")
                    ?: if (coverPath == initialData.coverPath) {
                        initialData.coverBitmap
                    } else {
                        null
                    }
            }

            val size = LocalSize.current
            val (isUltraCompact, isNarrow, isTall) = resolveCapsuleWidgetLayout(
                widthDp = size.width.value,
                heightDp = size.height.value
            )
            val cleanTitle = title.ifBlank { "No eBook Selected" }
            val displayBmp = cachedCoverBitmap ?: initialData.spiderAvatarBitmap
            val maskBmp = when (visual.spiderHeroWatermarkRes) {
                R.drawable.spider_widget_mask_art -> initialData.darkMaskBitmap
                R.drawable.spider_widget_mask_light -> initialData.lightMaskBitmap
                else -> null
            }
            val bookIconTint = if (visual.style == WidgetThemeStyle.LIGHT_COMIC) {
                PresyWidgetColors.DarkGoldIconTint
            } else {
                PresyWidgetColors.GoldIconTint
            }

            GlanceTheme {
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .appWidgetBackground()
                        .background(ImageProvider(visual.capsuleBgRes))
                        .cornerRadius(32.dp)
                        .clickable(
                            PresyWidgetNav.launchAppAction(
                                context = context,
                                destination = PresyWidgetNav.DEST_EBOOK_PLAYER,
                                bookId = bookId
                            )
                        )
                ) {
                    if (maskBmp != null) {
                        SpiderWidgetWatermarkOverlay(
                            bitmap = maskBmp,
                            width = if (isTall) 186.dp else 148.dp,
                            height = if (isTall) 104.dp else 82.dp,
                            alignment = Alignment.CenterEnd
                        )
                    }

                    if (visual.showSpiderWebs) {
                        SpiderWidgetCornerDecorations(
                            webWidth = if (isUltraCompact) 44.dp else 54.dp,
                            webHeight = if (isUltraCompact) 28.dp else 36.dp
                        )
                    }

                    if (isTall) {
                        Column(
                            modifier = GlanceModifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                EbookPlayerWidgetCover(
                                    bitmap = displayBmp,
                                    title = cleanTitle,
                                    coverW = 56.dp,
                                    coverH = 76.dp,
                                    visual = visual
                                )
                                Spacer(modifier = GlanceModifier.width(12.dp))
                                Column(
                                    modifier = GlanceModifier.defaultWeight(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (visual.showSpiderBadge) {
                                        Box(
                                            modifier = GlanceModifier
                                                .cornerRadius(8.dp)
                                                .background(PresyWidgetColors.SpiderBlue)
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (isPlaying) "SPIDEY NARRATING" else "SPIDEY VOICE",
                                                style = TextStyle(
                                                    color = PresyWidgetColors.WhiteText,
                                                    fontSize = 8.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                maxLines = 1
                                            )
                                        }
                                        Spacer(modifier = GlanceModifier.height(3.dp))
                                    }
                                    Text(
                                        text = cleanTitle,
                                        style = TextStyle(
                                            color = visual.primaryText,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        maxLines = 1
                                    )
                                    Text(
                                        text = chapterLabel.ifBlank { author },
                                        style = TextStyle(
                                            color = visual.accentSubtitle,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        maxLines = 1
                                    )
                                    Spacer(modifier = GlanceModifier.height(3.dp))
                                    Text(
                                        text = excerpt,
                                        style = TextStyle(
                                            color = visual.secondaryText,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Normal
                                        ),
                                        maxLines = 2
                                    )
                                }
                            }

                            Spacer(modifier = GlanceModifier.height(10.dp))

                            Row(
                                modifier = GlanceModifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                WidgetIconActionButton(
                                    iconRes = R.drawable.ic_widget_replay_15,
                                    contentDescription = "Rewind 15 seconds",
                                    tint = visual.iconTint,
                                    buttonSize = 36.dp,
                                    iconSize = 21.dp,
                                    onClick = actionRunCallback<EbookBack15Action>()
                                )
                                Spacer(modifier = GlanceModifier.defaultWeight())
                                WidgetRoundControlButton(
                                    iconRes = if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                                    contentDescription = if (isPlaying) "Pause" else "Listen",
                                    backgroundColor = PresyWidgetColors.SpiderBlueBright,
                                    ringColor = if (visual.showSpiderBadge) PresyWidgetColors.SpiderRed else null,
                                    buttonSize = 44.dp,
                                    iconSize = 22.dp,
                                    onClick = actionRunCallback<EbookPlayPauseAction>()
                                )
                                Spacer(modifier = GlanceModifier.defaultWeight())
                                WidgetIconActionButton(
                                    iconRes = R.drawable.ic_widget_forward_30,
                                    contentDescription = "Forward 30 seconds",
                                    tint = visual.iconTint,
                                    buttonSize = 36.dp,
                                    iconSize = 21.dp,
                                    onClick = actionRunCallback<EbookForward30Action>()
                                )
                                Spacer(modifier = GlanceModifier.defaultWeight())
                                WidgetIconActionButton(
                                    iconRes = R.drawable.ic_widget_book,
                                    contentDescription = "Read eBook",
                                    tint = bookIconTint,
                                    buttonSize = 36.dp,
                                    iconSize = 19.dp,
                                    onClick = PresyWidgetNav.launchAppAction(
                                        context = context,
                                        destination = PresyWidgetNav.DEST_EBOOK_READER,
                                        bookId = bookId
                                    )
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = GlanceModifier
                                .fillMaxSize()
                                .padding(
                                    horizontal = if (isNarrow) 12.dp else 14.dp,
                                    vertical = 6.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val coverW = if (isUltraCompact || isNarrow) 38.dp else 46.dp
                            val coverH = if (isUltraCompact || isNarrow) 50.dp else 60.dp
                            EbookPlayerWidgetCover(
                                bitmap = displayBmp,
                                title = cleanTitle,
                                coverW = coverW,
                                coverH = coverH,
                                visual = visual
                            )

                            Spacer(modifier = GlanceModifier.width(if (isNarrow) 10.dp else 12.dp))

                            Column(
                                modifier = GlanceModifier.defaultWeight(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isUltraCompact) {
                                    Text(
                                        text = if (chapterLabel.isNotBlank()) "$cleanTitle • $chapterLabel" else cleanTitle,
                                        style = TextStyle(
                                            color = visual.primaryText,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        maxLines = 1
                                    )
                                } else {
                                    Text(
                                        text = cleanTitle,
                                        style = TextStyle(
                                            color = visual.primaryText,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        maxLines = 1
                                    )
                                    Text(
                                        text = chapterLabel.ifBlank { author },
                                        style = TextStyle(
                                            color = visual.secondaryText,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Normal
                                        ),
                                        maxLines = 1
                                    )
                                }

                                Spacer(modifier = GlanceModifier.height(3.dp))

                                Row(
                                    modifier = GlanceModifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val sideTouch = 30.dp
                                    val playSize = 34.dp

                                    WidgetIconActionButton(
                                        iconRes = R.drawable.ic_widget_replay_15,
                                        contentDescription = "Rewind 15 seconds",
                                        tint = visual.iconTint,
                                        buttonSize = sideTouch,
                                        iconSize = 19.dp,
                                        onClick = actionRunCallback<EbookBack15Action>()
                                    )

                                    Spacer(modifier = GlanceModifier.defaultWeight())

                                    WidgetRoundControlButton(
                                        iconRes = if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                                        contentDescription = if (isPlaying) "Pause" else "Listen",
                                        backgroundColor = PresyWidgetColors.SpiderBlueBright,
                                        ringColor = if (visual.showSpiderBadge) PresyWidgetColors.SpiderRed else null,
                                        buttonSize = playSize,
                                        iconSize = 18.dp,
                                        onClick = actionRunCallback<EbookPlayPauseAction>()
                                    )

                                    Spacer(modifier = GlanceModifier.defaultWeight())

                                    WidgetIconActionButton(
                                        iconRes = R.drawable.ic_widget_forward_30,
                                        contentDescription = "Forward 30 seconds",
                                        tint = visual.iconTint,
                                        buttonSize = sideTouch,
                                        iconSize = 19.dp,
                                        onClick = actionRunCallback<EbookForward30Action>()
                                    )

                                    if (!isNarrow) {
                                        Spacer(modifier = GlanceModifier.defaultWeight())
                                        WidgetIconActionButton(
                                            iconRes = R.drawable.ic_widget_book,
                                            contentDescription = "Read eBook",
                                            tint = bookIconTint,
                                            buttonSize = sideTouch,
                                            iconSize = 18.dp,
                                            onClick = PresyWidgetNav.launchAppAction(
                                                context = context,
                                                destination = PresyWidgetNav.DEST_EBOOK_READER,
                                                bookId = bookId
                                            )
                                        )
                                    }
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
            setTextViewText(android.R.id.text1, "PRESY eBook Player Widget — Tap to open")
        }
        AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, fallback)
    }

    private data class InitialEbookPlayerSnapshot(
        val bookId: Long,
        val title: String,
        val author: String,
        val chapterLabel: String,
        val excerpt: String,
        val coverPath: String,
        val isPlaying: Boolean = false,
        val widgetStyle: String,
        val spiderAvatarBitmap: Bitmap?,
        val darkMaskBitmap: Bitmap?,
        val lightMaskBitmap: Bitmap?,
        val coverBitmap: Bitmap?
    )

    companion object {
        private val RESPONSIVE_BUCKETS = setOf(
            DpSize(180.dp, 70.dp),
            DpSize(250.dp, 88.dp),
            DpSize(320.dp, 160.dp)
        )
    }
}

@Composable
private fun EbookPlayerWidgetCover(
    bitmap: Bitmap?,
    title: String,
    coverW: Dp,
    coverH: Dp,
    visual: WidgetVisualSpec
) {
    Box(
        modifier = GlanceModifier
            .width(coverW)
            .height(coverH)
            .cornerRadius(13.dp)
            .background(if (visual.showSpiderBadge) PresyWidgetColors.SpiderRed else PresyWidgetColors.SpiderBlueBright)
            .padding(1.5.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .cornerRadius(11.5.dp)
                .background(PresyWidgetColors.SpiderBlueBright)
                .padding(1.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(10.5.dp)
                    .background(visual.artHolderBg),
                contentAlignment = Alignment.Center
            ) {
                if (bitmap != null) {
                    Image(
                        provider = ImageProvider(bitmap),
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = GlanceModifier.fillMaxSize().cornerRadius(10.5.dp)
                    )
                } else {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_headphones),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(visual.iconTint),
                        modifier = GlanceModifier.size(20.dp)
                    )
                }
            }
        }
    }
}
