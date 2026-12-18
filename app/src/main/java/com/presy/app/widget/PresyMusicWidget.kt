package com.presy.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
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
import androidx.glance.action.Action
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
import androidx.media3.common.Player
import com.presy.app.R
import com.presy.app.utils.TimeFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class PresyMusicWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PresyMusicWidget()
}

class PresyMusicWidget : GlanceAppWidget() {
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
            val storedPrefs = runCatching {
                getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
            }.getOrNull()

            val ep = PresyWidgetStateUpdater.entryPoint(context)
            val userPrefs = ep.settingsStore().preferencesFlow.first()
            val widgetStyle = storedPrefs?.get(PresyMusicWidgetKeys.WIDGET_STYLE) ?: userPrefs.widgetThemeStyle.name
            val playback = ep.audioPlayerController().state.value

            val activeSong = playback.currentSong ?: run {
                val dao = ep.libraryDao()
                val storedSongId = storedPrefs?.get(PresyMusicWidgetKeys.SONG_ID) ?: -1L
                val candidate = if (storedSongId != -1L) dao.getSongById(storedSongId) else null
                candidate
                    ?: (if (userPrefs.lastSongId != -1L) dao.getSongById(userPrefs.lastSongId) else null)
                    ?: com.presy.app.data.sortSongsByOrder(dao.getAllSongsSync(), userPrefs.sortOrder).firstOrNull()
            }

            val title = activeSong?.title ?: "Tap to Scan Music"
            val artist = activeSong?.artist ?: "No track queued yet"
            val album = activeSong?.album ?: "PRESY"
            val isPlaying = if (playback.currentSong != null) playback.isPlaying else false
            val shuffleEnabled = if (playback.currentSong != null) playback.shuffleEnabled else userPrefs.shuffleEnabled
            val repeatMode = if (playback.currentSong != null) playback.repeatMode else userPrefs.repeatMode
            val artUri = activeSong?.effectiveArtUri.orEmpty()
            val contentUri = activeSong?.contentUri.orEmpty()
            val posMs = if (playback.currentSong != null) playback.positionMs else activeSong?.lastResumePositionMs ?: 0L
            val durMs = if (playback.currentSong != null) playback.durationMs else activeSong?.durationMs ?: 0L
            val timeLabel = if (activeSong != null && durMs > 0L) {
                "${TimeFormatters.formatDuration(posMs)} / ${TimeFormatters.formatDuration(durMs)}"
            } else if (activeSong != null) {
                activeSong.album
            } else {
                "100% Offline Audio"
            }

            val artBmp = resolveAudioArtworkBitmap(
                context = context,
                albumArtUri = artUri,
                contentUri = contentUri,
                distinctImageCount = 3,
                maxWidthDp = 88,
                maxHeightDp = 88
            )
            InitialMusicSnapshot(
                title = title,
                artist = artist,
                album = album,
                isPlaying = isPlaying,
                shuffleEnabled = shuffleEnabled,
                repeatMode = repeatMode,
                artUri = artUri,
                contentUri = contentUri,
                timeLabel = timeLabel,
                widgetStyle = widgetStyle,
                spiderAvatarBitmap = spiderAvatarBmp,
                darkMaskBitmap = darkMaskBmp,
                lightMaskBitmap = lightMaskBmp,
                artBitmap = artBmp
            )
        }

        provideContent {
            val prefs = currentState<Preferences>()
            val revision = prefs[PresyMusicWidgetKeys.REVISION] ?: 0
            val hasStored = prefs[PresyMusicWidgetKeys.REVISION] != null
            val title = if (hasStored) prefs[PresyMusicWidgetKeys.TITLE].orEmpty() else initialData.title
            val artist = if (hasStored) prefs[PresyMusicWidgetKeys.ARTIST].orEmpty() else initialData.artist
            val album = if (hasStored) prefs[PresyMusicWidgetKeys.ALBUM].orEmpty() else initialData.album
            val isPlaying = if (hasStored) prefs[PresyMusicWidgetKeys.IS_PLAYING] ?: false else initialData.isPlaying
            val shuffleEnabled = if (hasStored) prefs[PresyMusicWidgetKeys.SHUFFLE] ?: false else initialData.shuffleEnabled
            val repeatMode = if (hasStored) prefs[PresyMusicWidgetKeys.REPEAT_MODE] ?: Player.REPEAT_MODE_OFF else initialData.repeatMode
            val artUri = if (hasStored) prefs[PresyMusicWidgetKeys.ART_URI].orEmpty() else initialData.artUri
            val contentUri = if (hasStored) prefs[PresyMusicWidgetKeys.CONTENT_URI].orEmpty() else initialData.contentUri
            val timeLabel = if (hasStored) prefs[PresyMusicWidgetKeys.TIME_LABEL].orEmpty() else initialData.timeLabel
            val widgetStyle = prefs[PresyMusicWidgetKeys.WIDGET_STYLE] ?: initialData.widgetStyle
            val visual = resolveWidgetVisualSpec(widgetStyle)

            val artKey = "$artUri|$contentUri"
            val cachedArtBitmap = remember(revision, artKey) {
                WidgetBitmapCache.get("audio|$artUri|$contentUri|88x88")
                    ?: if (artKey == "${initialData.artUri}|${initialData.contentUri}") {
                        initialData.artBitmap
                    } else {
                        null
                    }
            }

            val size = LocalSize.current
            val (isUltraCompact, isNarrow, isTall) = resolveCapsuleWidgetLayout(
                widthDp = size.width.value,
                heightDp = size.height.value
            )

            val cleanTitle = title.ifBlank { "Tap to Scan Music" }
            val cleanArtist = artist.ifBlank { "Offline Audio" }
            val displayBmp = cachedArtBitmap ?: initialData.spiderAvatarBitmap
            val maskBmp = when (visual.spiderHeroWatermarkRes) {
                R.drawable.spider_widget_mask_art -> initialData.darkMaskBitmap
                R.drawable.spider_widget_mask_light -> initialData.lightMaskBitmap
                else -> null
            }

            val shuffleTint = if (shuffleEnabled) PresyWidgetColors.BlueText else visual.mutedIconTint
            val repeatIcon = if (repeatMode == Player.REPEAT_MODE_ONE) {
                R.drawable.ic_widget_repeat_one
            } else {
                R.drawable.ic_widget_repeat
            }
            val repeatTint = when (repeatMode) {
                Player.REPEAT_MODE_ONE -> PresyWidgetColors.RedText
                Player.REPEAT_MODE_ALL -> PresyWidgetColors.BlueText
                else -> visual.mutedIconTint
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
                                destination = PresyWidgetNav.DEST_MUSIC_PLAYER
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
                        // Expanded 4x2+ Spider-Verse player card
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
                                MusicWidgetArtwork(
                                    bitmap = displayBmp,
                                    title = cleanTitle,
                                    artSize = 68.dp,
                                    visual = visual
                                )
                                Spacer(modifier = GlanceModifier.width(14.dp))
                                Column(
                                    modifier = GlanceModifier.defaultWeight(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (visual.showSpiderBadge) {
                                            Box(
                                                modifier = GlanceModifier
                                                    .cornerRadius(8.dp)
                                                    .background(PresyWidgetColors.SpiderRed)
                                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = if (isPlaying) "SPIDER BEATS" else "PRESY AUDIO",
                                                    style = TextStyle(
                                                        color = PresyWidgetColors.WhiteText,
                                                        fontSize = 8.5.sp,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    maxLines = 1
                                                )
                                            }
                                            if (timeLabel.isNotBlank()) {
                                                Spacer(modifier = GlanceModifier.width(6.dp))
                                            }
                                        }
                                        if (timeLabel.isNotBlank()) {
                                            Text(
                                                text = timeLabel,
                                                style = TextStyle(
                                                    color = visual.accentSubtitle,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    Spacer(modifier = GlanceModifier.height(3.dp))
                                    Text(
                                        text = cleanTitle,
                                        style = TextStyle(
                                            color = visual.primaryText,
                                            fontSize = 15.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        maxLines = 1
                                    )
                                    Text(
                                        text = if (album.isNotBlank()) "$cleanArtist • $album" else cleanArtist,
                                        style = TextStyle(
                                            color = visual.secondaryText,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Normal
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }

                            Spacer(modifier = GlanceModifier.height(10.dp))

                            Row(
                                modifier = GlanceModifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                WidgetIconActionButton(
                                    iconRes = R.drawable.ic_widget_shuffle,
                                    contentDescription = "Toggle shuffle",
                                    tint = shuffleTint,
                                    buttonSize = 36.dp,
                                    iconSize = 19.dp,
                                    onClick = actionRunCallback<MusicShuffleAction>()
                                )
                                Spacer(modifier = GlanceModifier.defaultWeight())
                                WidgetIconActionButton(
                                    iconRes = R.drawable.ic_widget_prev,
                                    contentDescription = "Previous track",
                                    tint = visual.iconTint,
                                    buttonSize = 38.dp,
                                    iconSize = 23.dp,
                                    onClick = actionRunCallback<MusicPrevAction>()
                                )
                                Spacer(modifier = GlanceModifier.defaultWeight())
                                WidgetRoundControlButton(
                                    iconRes = if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    backgroundColor = PresyWidgetColors.SpiderRed,
                                    ringColor = if (visual.showSpiderBadge) PresyWidgetColors.SpiderBlueBright else null,
                                    buttonSize = 44.dp,
                                    iconSize = 22.dp,
                                    onClick = actionRunCallback<MusicPlayPauseAction>()
                                )
                                Spacer(modifier = GlanceModifier.defaultWeight())
                                WidgetIconActionButton(
                                    iconRes = R.drawable.ic_widget_next,
                                    contentDescription = "Next track",
                                    tint = visual.iconTint,
                                    buttonSize = 38.dp,
                                    iconSize = 23.dp,
                                    onClick = actionRunCallback<MusicNextAction>()
                                )
                                Spacer(modifier = GlanceModifier.defaultWeight())
                                WidgetIconActionButton(
                                    iconRes = repeatIcon,
                                    contentDescription = "Cycle repeat",
                                    tint = repeatTint,
                                    buttonSize = 36.dp,
                                    iconSize = 19.dp,
                                    onClick = actionRunCallback<MusicRepeatAction>()
                                )
                            }
                        }
                    } else {
                        // Sleek capsule layout for 180x70 and 250x88
                        Row(
                            modifier = GlanceModifier
                                .fillMaxSize()
                                .padding(
                                    horizontal = if (isNarrow) 12.dp else 14.dp,
                                    vertical = 6.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val artSize = if (isUltraCompact || isNarrow) 46.dp else 54.dp
                            MusicWidgetArtwork(
                                bitmap = displayBmp,
                                title = cleanTitle,
                                artSize = artSize,
                                visual = visual
                            )

                            Spacer(modifier = GlanceModifier.width(if (isNarrow) 10.dp else 12.dp))

                            Column(
                                modifier = GlanceModifier.defaultWeight(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isUltraCompact) {
                                    Text(
                                        text = if (cleanArtist.isNotBlank()) "$cleanTitle — $cleanArtist" else cleanTitle,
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
                                        text = cleanArtist,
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
                                    val sideTouch = if (isNarrow) 30.dp else 28.dp
                                    val playSize = 34.dp

                                    if (!isNarrow) {
                                        WidgetIconActionButton(
                                            iconRes = R.drawable.ic_widget_shuffle,
                                            contentDescription = "Toggle shuffle",
                                            tint = shuffleTint,
                                            buttonSize = sideTouch,
                                            iconSize = 17.dp,
                                            onClick = actionRunCallback<MusicShuffleAction>()
                                        )
                                        Spacer(modifier = GlanceModifier.defaultWeight())
                                    }

                                    WidgetIconActionButton(
                                        iconRes = R.drawable.ic_widget_prev,
                                        contentDescription = "Previous track",
                                        tint = visual.iconTint,
                                        buttonSize = sideTouch,
                                        iconSize = 20.dp,
                                        onClick = actionRunCallback<MusicPrevAction>()
                                    )

                                    Spacer(modifier = GlanceModifier.defaultWeight())

                                    WidgetRoundControlButton(
                                        iconRes = if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                                        contentDescription = if (isPlaying) "Pause" else "Play",
                                        backgroundColor = PresyWidgetColors.SpiderRed,
                                        ringColor = if (visual.showSpiderBadge) PresyWidgetColors.SpiderBlueBright else null,
                                        buttonSize = playSize,
                                        iconSize = 18.dp,
                                        onClick = actionRunCallback<MusicPlayPauseAction>()
                                    )

                                    Spacer(modifier = GlanceModifier.defaultWeight())

                                    WidgetIconActionButton(
                                        iconRes = R.drawable.ic_widget_next,
                                        contentDescription = "Next track",
                                        tint = visual.iconTint,
                                        buttonSize = sideTouch,
                                        iconSize = 20.dp,
                                        onClick = actionRunCallback<MusicNextAction>()
                                    )

                                    if (!isNarrow) {
                                        Spacer(modifier = GlanceModifier.defaultWeight())
                                        WidgetIconActionButton(
                                            iconRes = repeatIcon,
                                            contentDescription = "Cycle repeat",
                                            tint = repeatTint,
                                            buttonSize = sideTouch,
                                            iconSize = 17.dp,
                                            onClick = actionRunCallback<MusicRepeatAction>()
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
            setTextViewText(android.R.id.text1, "PRESY Music Widget — Tap to open")
        }
        AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, fallback)
    }

    private data class InitialMusicSnapshot(
        val title: String,
        val artist: String,
        val album: String,
        val isPlaying: Boolean,
        val shuffleEnabled: Boolean,
        val repeatMode: Int,
        val artUri: String,
        val contentUri: String,
        val timeLabel: String,
        val widgetStyle: String,
        val spiderAvatarBitmap: Bitmap?,
        val darkMaskBitmap: Bitmap?,
        val lightMaskBitmap: Bitmap?,
        val artBitmap: Bitmap?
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
private fun MusicWidgetArtwork(
    bitmap: Bitmap?,
    title: String,
    artSize: Dp,
    visual: WidgetVisualSpec
) {
    Box(
        modifier = GlanceModifier
            .size(artSize)
            .cornerRadius(artSize / 2)
            .background(if (visual.showSpiderBadge) PresyWidgetColors.SpiderBlueBright else PresyWidgetColors.SpiderRed)
            .padding(1.5.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .cornerRadius((artSize - 3.dp) / 2)
                .background(PresyWidgetColors.SpiderRed)
                .padding(1.5.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius((artSize - 6.dp) / 2)
                    .background(visual.artHolderBg),
                contentAlignment = Alignment.Center
            ) {
                if (bitmap != null) {
                    Image(
                        provider = ImageProvider(bitmap),
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = GlanceModifier
                            .fillMaxSize()
                            .cornerRadius((artSize - 6.dp) / 2)
                    )
                } else {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_music_note),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(visual.iconTint),
                        modifier = GlanceModifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun SpiderWidgetWatermarkOverlay(
    bitmap: Bitmap,
    width: Dp,
    height: Dp,
    alignment: Alignment
) {
    Box(
        modifier = GlanceModifier.fillMaxSize(),
        contentAlignment = alignment
    ) {
        Image(
            provider = ImageProvider(bitmap),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = GlanceModifier.width(width).height(height)
        )
    }
}

@Composable
internal fun SpiderWidgetCornerDecorations(
    webWidth: Dp = 54.dp,
    webHeight: Dp = 36.dp
) {
    Column(modifier = GlanceModifier.fillMaxSize()) {
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            Image(
                provider = ImageProvider(R.drawable.ic_spider_web_tl),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = GlanceModifier.width(webWidth).height(webHeight)
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Image(
                provider = ImageProvider(R.drawable.ic_spider_web_tr),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = GlanceModifier.width(webWidth).height(webHeight)
            )
        }
        Spacer(modifier = GlanceModifier.defaultWeight())
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            Image(
                provider = ImageProvider(R.drawable.ic_spider_web_bl),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = GlanceModifier.width(webWidth).height(webHeight)
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Image(
                provider = ImageProvider(R.drawable.ic_spider_web_br),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = GlanceModifier.width(webWidth).height(webHeight)
            )
        }
    }
}

@Composable
internal fun WidgetIconActionButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    tint: androidx.glance.unit.ColorProvider,
    buttonSize: Dp,
    iconSize: Dp,
    onClick: Action
) {
    Box(
        modifier = GlanceModifier
            .size(buttonSize)
            .cornerRadius(buttonSize / 2)
            .clickable(onClick),
        contentAlignment = Alignment.Center
    ) {
        Image(
            provider = ImageProvider(iconRes),
            contentDescription = contentDescription,
            colorFilter = ColorFilter.tint(tint),
            modifier = GlanceModifier.size(iconSize)
        )
    }
}

@Composable
internal fun WidgetRoundControlButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    backgroundColor: Color,
    buttonSize: Dp,
    iconSize: Dp,
    onClick: Action,
    ringColor: Color? = null
) {
    if (ringColor != null) {
        Box(
            modifier = GlanceModifier
                .size(buttonSize)
                .cornerRadius(buttonSize / 2)
                .background(ringColor)
                .padding(1.5.dp)
                .clickable(onClick),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius((buttonSize - 3.dp) / 2)
                    .background(backgroundColor),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(iconRes),
                    contentDescription = contentDescription,
                    colorFilter = ColorFilter.tint(PresyWidgetColors.WhiteText),
                    modifier = GlanceModifier.size(iconSize)
                )
            }
        }
    } else {
        Box(
            modifier = GlanceModifier
                .size(buttonSize)
                .cornerRadius(buttonSize / 2)
                .background(backgroundColor)
                .clickable(onClick),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(iconRes),
                contentDescription = contentDescription,
                colorFilter = ColorFilter.tint(PresyWidgetColors.WhiteText),
                modifier = GlanceModifier.size(iconSize)
            )
        }
    }
}
