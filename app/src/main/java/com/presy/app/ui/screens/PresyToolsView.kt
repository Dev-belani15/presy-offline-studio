package com.presy.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.presy.app.R
import com.presy.app.data.AmbientSoundType
import com.presy.app.data.DailyMediaStat
import com.presy.app.data.EbookEntity
import com.presy.app.data.NameDurationStat
import com.presy.app.data.ThemeMode
import com.presy.app.data.UserPreferences
import com.presy.app.data.VisualStyle
import com.presy.app.data.WidgetThemeStyle
import com.presy.app.player.AmbientUiState
import com.presy.app.player.EqHardwareState
import com.presy.app.player.SleepTimerState
import com.presy.app.ui.components.BentoCard
import com.presy.app.ui.components.SpiderComicBackground
import com.presy.app.ui.theme.LocalPresyTokens
import com.presy.app.utils.TimeFormatters

enum class ToolSection(val title: String) {
    HUB("More & Tools"),
    EQUALIZER("5-Band Equalizer"),
    SLEEP_TIMER("Sleep Timer"),
    STATISTICS("Stats"),
    SETTINGS("Settings")
}

@Composable
fun MoreToolsHubScreen(
    sleepTimer: SleepTimerState,
    ambientState: AmbientUiState,
    eqEnabled: Boolean,
    totalListeningMs: Long,
    booksFinishedCount: Int,
    onOpenSection: (ToolSection) -> Unit,
    onOpenAmbientSheet: () -> Unit,
    onOpenCommuteMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalPresyTokens.current
    SpiderComicBackground(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "More & Studio Tools",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = tokens.textPrimary
                )
            }
            item {
                ToolHubTile(
                    title = "Ambient Sound Mixer",
                    subtitle = if (ambientState.type == AmbientSoundType.OFF) {
                        "Rain, Fireplace, Forest, Vinyl & Focus Noise"
                    } else {
                        "Playing ${ambientState.type.label} (${(ambientState.volume * 100).toInt()}%)"
                    },
                    icon = Icons.Rounded.WaterDrop,
                    accent = tokens.cyan,
                    onClick = onOpenAmbientSheet
                )
            }
            item {
                ToolHubTile(
                    title = "Commute & Focus Cockpit",
                    subtitle = "Giant high-contrast buttons for driving & walking",
                    icon = Icons.Rounded.DirectionsCar,
                    accent = tokens.yellow,
                    onClick = onOpenCommuteMode
                )
            }
            item {
                ToolHubTile(
                    title = "5-Band Equalizer & Bass",
                    subtitle = if (eqEnabled) "Active • Custom & Preset FX" else "Off • Tap to tune audio",
                    icon = Icons.Rounded.Equalizer,
                    accent = tokens.coral,
                    onClick = { onOpenSection(ToolSection.EQUALIZER) }
                )
            }
            item {
                ToolHubTile(
                    title = "Smart Sleep Timer",
                    subtitle = if (sleepTimer.isActive) {
                        if (sleepTimer.endOfTrackMode) "Stopping at end of track"
                        else "Fading out in ${TimeFormatters.formatDuration(sleepTimer.remainingMs)}"
                    } else "Presets, custom minutes & 15s smooth fade-out",
                    icon = Icons.Rounded.Bedtime,
                    accent = tokens.cyan,
                    onClick = { onOpenSection(ToolSection.SLEEP_TIMER) }
                )
            }
            item {
                ToolHubTile(
                    title = "Listening & Reading Stats",
                    subtitle = "${TimeFormatters.formatListeningTime(totalListeningMs)} logged • $booksFinishedCount books finished",
                    icon = Icons.Rounded.BarChart,
                    accent = tokens.yellow,
                    onClick = { onOpenSection(ToolSection.STATISTICS) }
                )
            }
            item {
                ToolHubTile(
                    title = "Settings & Appearance",
                    subtitle = "Spider Comic / Clean Studio, goal, name & library scan",
                    icon = Icons.Rounded.Settings,
                    accent = tokens.mint,
                    onClick = { onOpenSection(ToolSection.SETTINGS) }
                )
            }
            item {
                BentoCard(backgroundColor = tokens.card, accentColor = tokens.coral) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.presy_logo),
                            contentDescription = "PRESY",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(BorderStroke(1.5.dp, tokens.borderColor), RoundedCornerShape(12.dp))
                        )
                        Column {
                            Text("PRESY Offline Audio & eBook Studio", fontWeight = FontWeight.Black, color = tokens.textPrimary)
                            Text(
                                "100% offline • Zero internet permission • MP3, FLAC, M4B, EPUB, PDF & CBZ",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolHubTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    val tokens = LocalPresyTokens.current
    BentoCard(
        backgroundColor = tokens.card,
        accentColor = accent,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent,
                border = BorderStroke(1.5.dp, tokens.borderColor),
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = Color(0xFF141414))
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = tokens.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
            }
        }
    }
}

@Composable
fun EqualizerToolScreen(
    prefs: UserPreferences,
    hardware: EqHardwareState,
    onBack: () -> Unit,
    onSetEnabled: (Boolean) -> Unit,
    onSelectPreset: (Int) -> Unit,
    onSetBandLevel: (Int, Int) -> Unit,
    onSetBassBoost: (Int) -> Unit,
    onSetVirtualizer: (Int) -> Unit
) {
    val tokens = LocalPresyTokens.current
    val minMb = hardware.minLevelMb.toFloat()
    val maxMb = hardware.maxLevelMb.toFloat().coerceAtLeast(minMb + 100f)

    SpiderComicBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                ToolTopHeader(title = "5-Band Equalizer", onBack = onBack)
            }
            item {
                BentoCard(backgroundColor = tokens.card, accentColor = tokens.coral) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Audio Effects Engine", fontWeight = FontWeight.Black, color = tokens.textPrimary)
                            Text(
                                if (hardware.isAttached) "Attached to active audio session" else "Play any track to attach live DSP",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }
                        Switch(checked = prefs.eqEnabled, onCheckedChange = onSetEnabled)
                    }
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(hardware.presets) { idx, preset ->
                        FilterChip(
                            selected = prefs.eqPresetIndex == idx,
                            onClick = { onSelectPreset(idx) },
                            label = { Text(preset.name, fontWeight = FontWeight.Bold) }
                        )
                    }
                }
            }
            item {
                BentoCard(backgroundColor = tokens.card, accentColor = tokens.cyan) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Frequency Bands (dB)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                        for (i in 0 until hardware.bandCount.coerceAtMost(prefs.eqBandLevels.size)) {
                            val levelMb = prefs.eqBandLevels[i]
                            val dbLabel = String.format(java.util.Locale.US, "%+.1f dB", levelMb / 100f)
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(hardware.bandLabels.getOrElse(i) { "Band ${i + 1}" }, fontWeight = FontWeight.Bold)
                                    Text(dbLabel, color = tokens.coral, fontWeight = FontWeight.Bold)
                                }
                                Slider(
                                    value = levelMb.toFloat().coerceIn(minMb, maxMb),
                                    onValueChange = { onSetBandLevel(i, it.toInt()) },
                                    valueRange = minMb..maxMb,
                                    enabled = prefs.eqEnabled,
                                    colors = SliderDefaults.colors(thumbColor = tokens.coral, activeTrackColor = tokens.coral)
                                )
                            }
                        }
                    }
                }
            }
            item {
                BentoCard(backgroundColor = tokens.card, accentColor = tokens.yellow) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Bass Boost", fontWeight = FontWeight.Bold)
                            Text("${prefs.bassBoostStrength / 10}%", color = tokens.coral, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = prefs.bassBoostStrength.toFloat(),
                            onValueChange = { onSetBassBoost(it.toInt()) },
                            valueRange = 0f..1000f,
                            enabled = prefs.eqEnabled
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("3D Virtualizer", fontWeight = FontWeight.Bold)
                            Text("${prefs.virtualizerStrength / 10}%", color = tokens.cyan, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = prefs.virtualizerStrength.toFloat(),
                            onValueChange = { onSetVirtualizer(it.toInt()) },
                            valueRange = 0f..1000f,
                            enabled = prefs.eqEnabled
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SleepTimerToolScreen(
    sleepTimer: SleepTimerState,
    onBack: () -> Unit,
    onStartMinutes: (Int) -> Unit,
    onStartEndOfTrack: () -> Unit,
    onCancel: () -> Unit,
    onSetFadeOut: (Boolean) -> Unit = {}
) {
    val tokens = LocalPresyTokens.current
    var customMin by remember { mutableStateOf("25") }

    SpiderComicBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { ToolTopHeader(title = "Smart Sleep Timer", onBack = onBack) }
            item {
                BentoCard(
                    backgroundColor = if (sleepTimer.isActive) tokens.coral else tokens.card,
                    accentColor = tokens.yellow
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = when {
                                !sleepTimer.isActive -> "Timer Inactive"
                                sleepTimer.endOfTrackMode -> "Pausing After Current Track"
                                else -> TimeFormatters.formatDuration(sleepTimer.remainingMs)
                            },
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Black,
                            color = if (sleepTimer.isActive) Color.White else tokens.textPrimary
                        )
                        Text(
                            text = if (sleepTimer.fadeOutEnabled) {
                                "Includes smooth 10-second fade-out for audio, eBook TTS, and ambient sounds."
                            } else {
                                "Fade-out disabled — pauses cleanly at timer end."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (sleepTimer.isActive) Color.White.copy(alpha = 0.9f) else tokens.textSecondary
                        )
                        if (sleepTimer.isActive) {
                            Button(
                                onClick = onCancel,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = tokens.yellow,
                                    contentColor = Color(0xFF141414)
                                )
                            ) {
                                Text("Cancel Timer", fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            }
            item {
                BentoCard(backgroundColor = tokens.card, accentColor = tokens.coral) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        SettingsSwitchRow(
                            title = "Smooth 10s Fade-Out",
                            subtitle = "Gently lower volume over the final 10 seconds",
                            checked = sleepTimer.fadeOutEnabled,
                            onCheckedChange = onSetFadeOut
                        )
                    }
                }
            }
            item {
                Text("Quick Presets", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 45, 60).forEach { mins ->
                        Button(
                            onClick = { onStartMinutes(mins) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = tokens.card, contentColor = tokens.textPrimary),
                            border = BorderStroke(1.5.dp, tokens.borderColor)
                        ) {
                            Text("${mins}m", fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
            item {
                BentoCard(backgroundColor = tokens.card, accentColor = tokens.cyan) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Custom Duration (Minutes)", fontWeight = FontWeight.Black)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = customMin,
                                onValueChange = { value -> customMin = value.filter { it.isDigit() }.take(3) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    val mins = customMin.toIntOrNull() ?: 20
                                    onStartMinutes(mins.coerceIn(1, 360))
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = tokens.coral)
                            ) { Text("Start", fontWeight = FontWeight.Black) }
                        }
                        Button(
                            onClick = onStartEndOfTrack,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = tokens.cyan, contentColor = Color.White)
                        ) {
                            Text("Stop After Current Track", fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ListeningStatsToolScreen(
    totalListeningMs: Long,
    monthlyGoalMinutes: Int,
    ebooks: List<EbookEntity>,
    dailyMediaStats: List<DailyMediaStat>,
    topArtists: List<NameDurationStat>,
    topGenres: List<NameDurationStat>,
    onUpdateGoalMinutes: (Int) -> Unit,
    onBack: () -> Unit
) {
    val tokens = LocalPresyTokens.current
    val dayKeys = remember { TimeFormatters.lastSevenDayKeys() }

    val totalMinutes = (totalListeningMs / 60_000L).toInt()
    val booksReadCount = remember(ebooks) {
        ebooks.count { it.lastReadAtMs > 0L || it.currentChapterIndex > 0 || it.currentPageIndex > 0 || it.isFinished }
    }
    val booksFinishedCount = remember(ebooks) { ebooks.count { it.isFinished } }

    // Group daily stats by dayKey -> (musicMs, ebookMs, audiobookMs)
    val groupedBars = remember(dayKeys, dailyMediaStats) {
        val lookup = dailyMediaStats.groupBy { it.dayKey }
        dayKeys.map { key ->
            val rows = lookup[key].orEmpty()
            val music = rows.filter { it.mediaType == "MUSIC" }.sumOf { it.totalMs }
            val ebook = rows.filter { it.mediaType == "EBOOK" }.sumOf { it.totalMs }
            val audioBook = rows.filter { it.mediaType == "AUDIOBOOK" }.sumOf { it.totalMs }
            Triple(music, ebook, audioBook)
        }
    }
    val maxBarMs = remember(groupedBars) {
        groupedBars.flatMap { listOf(it.first, it.second, it.third) }.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    }

    val goalTarget = monthlyGoalMinutes.coerceAtLeast(30)
    val goalRatio = (totalMinutes.toFloat() / goalTarget.toFloat()).coerceIn(0f, 1f)
    val goalPct = (goalRatio * 100f).toInt()
    var showEditGoal by remember { mutableStateOf(false) }

    val totalGenreMs = remember(topGenres) { topGenres.sumOf { it.totalMs }.coerceAtLeast(1L) }

    SpiderComicBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { ToolTopHeader(title = "Stats", onBack = onBack) }

            // 3 Top Summary Cards: Min Listened (Red) | Books Read (Blue) | Finished (Gold)
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatSummaryPillCard(
                        icon = Icons.Rounded.Headphones,
                        value = totalMinutes.toString(),
                        label = "Min Listened",
                        tint = tokens.coral,
                        modifier = Modifier.weight(1f)
                    )
                    StatSummaryPillCard(
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        value = booksReadCount.toString(),
                        label = "Books Read",
                        tint = tokens.cyan,
                        modifier = Modifier.weight(1f)
                    )
                    StatSummaryPillCard(
                        icon = Icons.Rounded.EmojiEvents,
                        value = booksFinishedCount.toString(),
                        label = "Finished",
                        tint = tokens.yellow,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Your Progress: Grouped Mon–Sun 3-Bar Chart (Music / eBooks / Audiobooks)
            item {
                BentoCard(backgroundColor = tokens.card, accentColor = tokens.cyan) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Your Progress", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ChartLegendDot(label = "Music", color = tokens.coral)
                                ChartLegendDot(label = "eBooks", color = tokens.cyan)
                                ChartLegendDot(label = "Audio", color = tokens.yellow)
                            }
                        }

                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(138.dp)
                        ) {
                            val daysCount = groupedBars.size.coerceAtLeast(1)
                            val groupW = size.width / daysCount
                            val barW = (groupW * 0.22f).coerceAtLeast(8f)
                            val gap = 4f
                            groupedBars.forEachIndexed { idx, (m, e, a) ->
                                val groupStart = idx * groupW + (groupW - (barW * 3 + gap * 2)) / 2f
                                val values = listOf(
                                    m to tokens.coral,
                                    e to tokens.cyan,
                                    a to tokens.yellow
                                )
                                values.forEachIndexed { bIdx, (ms, color) ->
                                    val ratio = (ms.toFloat() / maxBarMs.toFloat()).coerceIn(0f, 1f)
                                    val h = if (ms == 0L) 8f else (size.height * ratio).coerceAtLeast(12f)
                                    val left = groupStart + bIdx * (barW + gap)
                                    drawRoundRect(
                                        color = color,
                                        topLeft = Offset(left, size.height - h),
                                        size = Size(barW, h),
                                        cornerRadius = CornerRadius(6f, 6f)
                                    )
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            dayKeys.forEach { key ->
                                Text(
                                    text = TimeFormatters.shortDayLabel(key),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Reading & Listening Goal Circular Ring (No Streak!)
            item {
                BentoCard(
                    backgroundColor = tokens.card,
                    accentColor = tokens.coral,
                    onClick = { showEditGoal = true }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Box(modifier = Modifier.size(94.dp), contentAlignment = Alignment.Center) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = 12.dp.toPx()
                                drawArc(
                                    color = tokens.elevatedCard,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = tokens.coral,
                                    startAngle = -90f,
                                    sweepAngle = 360f * goalRatio,
                                    useCenter = false,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                            }
                            Text(
                                text = "$goalPct%",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Black,
                                color = tokens.textPrimary
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Reading & Listening Goal",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = tokens.textPrimary
                            )
                            Text(
                                text = "$totalMinutes / $goalTarget mins",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Black,
                                color = tokens.coral
                            )
                            Text(
                                text = "Tap card to customize goal",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }
                    }
                }
            }

            // Top Genres with Progress Bars (Matches Screen 5)
            item {
                BentoCard(backgroundColor = tokens.card, accentColor = tokens.mint) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Top Genres", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                        if (topGenres.isEmpty()) {
                            Text("Listen to songs or read eBooks to see your genre mix.", color = tokens.textSecondary)
                        } else {
                            val dotColors = listOf(tokens.cyan, tokens.coral, tokens.yellow, tokens.mint)
                            topGenres.take(4).forEachIndexed { idx, item ->
                                val share = (item.totalMs.toFloat() / totalGenreMs.toFloat()).coerceIn(0.02f, 1f)
                                val pct = ((item.totalMs.toFloat() / totalGenreMs.toFloat()) * 100f).toInt()
                                val dotColor = dotColors[idx % dotColors.size]
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                    Text(
                                        text = item.name,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(86.dp)
                                    )
                                    LinearProgressIndicator(
                                        progress = { share },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(6.dp)),
                                        color = tokens.coral,
                                        trackColor = tokens.elevatedCard
                                    )
                                    Text("$pct%", fontWeight = FontWeight.Black, color = tokens.textPrimary)
                                }
                            }
                        }
                    }
                }
            }

            // Top Artists
            item {
                BentoCard(backgroundColor = tokens.card, accentColor = tokens.yellow) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Top Artists & Authors", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                        if (topArtists.isEmpty()) {
                            Text("Play audio or listen to books to unlock insights.", color = tokens.textSecondary)
                        } else {
                            topArtists.forEachIndexed { idx, item ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${idx + 1}. ${item.name}", fontWeight = FontWeight.Bold)
                                    Text(TimeFormatters.formatListeningTime(item.totalMs), color = tokens.coral, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditGoal) {
        var goalInput by remember { mutableStateOf(goalTarget.toString()) }
        AlertDialog(
            onDismissRequest = { showEditGoal = false },
            title = { Text("Set Goal (Minutes)") },
            text = {
                OutlinedTextField(
                    value = goalInput,
                    onValueChange = { v -> goalInput = v.filter { it.isDigit() }.take(5) },
                    label = { Text("Target Minutes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val mins = goalInput.toIntOrNull() ?: 500
                        onUpdateGoalMinutes(mins.coerceIn(30, 10_000))
                        showEditGoal = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.coral)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditGoal = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StatSummaryPillCard(
    icon: ImageVector,
    value: String,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val tokens = LocalPresyTokens.current
    BentoCard(
        modifier = modifier,
        backgroundColor = tint.copy(alpha = if (tokens.isDark) 0.22f else 0.15f),
        accentColor = tint,
        cornerRadius = 16.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, color = tokens.textPrimary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun ChartLegendDot(label: String, color: Color) {
    val tokens = LocalPresyTokens.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
    }
}

@Composable
fun SettingsToolScreen(
    prefs: UserPreferences,
    onBack: () -> Unit,
    onSetUserName: (String) -> Unit,
    onSetGoalMinutes: (Int) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetVisualStyle: (VisualStyle) -> Unit,
    onSetWidgetThemeStyle: (WidgetThemeStyle) -> Unit,
    onSetGapless: (Boolean) -> Unit,
    onSetResumeLast: (Boolean) -> Unit,
    onSetAutoPause: (Boolean) -> Unit,
    onSetHideShortClips: (Boolean) -> Unit,
    onRescan: () -> Unit,
    onClearHistory: () -> Unit
) {
    val tokens = LocalPresyTokens.current
    var confirmClear by remember { mutableStateOf(false) }
    var nameDraft by remember(prefs.userName) { mutableStateOf(prefs.userName) }
    var goalDraft by remember(prefs.monthlyGoalMinutes) { mutableStateOf(prefs.monthlyGoalMinutes.toString()) }

    SpiderComicBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { ToolTopHeader(title = "Settings", onBack = onBack) }

            item {
                BentoCard(backgroundColor = tokens.card, accentColor = tokens.yellow) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Profile & Goal", fontWeight = FontWeight.Black)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = nameDraft,
                                onValueChange = { nameDraft = it },
                                label = { Text("Your Name") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { onSetUserName(nameDraft) },
                                colors = ButtonDefaults.buttonColors(containerColor = tokens.coral)
                            ) { Text("Save") }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = goalDraft,
                                onValueChange = { v -> goalDraft = v.filter { it.isDigit() }.take(5) },
                                label = { Text("Goal (Minutes)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { onSetGoalMinutes(goalDraft.toIntOrNull() ?: 500) },
                                colors = ButtonDefaults.buttonColors(containerColor = tokens.cyan)
                            ) { Text("Set") }
                        }
                    }
                }
            }

            item {
                BentoCard(backgroundColor = tokens.card, accentColor = tokens.coral) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Theme Mode", fontWeight = FontWeight.Black)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = prefs.themeMode == mode,
                                    onClick = { onSetThemeMode(mode) },
                                    label = { Text(mode.label) }
                                )
                            }
                        }
                        Text("Visual Style", fontWeight = FontWeight.Black)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VisualStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = prefs.visualStyle == style,
                                    onClick = { onSetVisualStyle(style) },
                                    label = { Text(style.label) }
                                )
                            }
                        }
                        Text("Home Widget Style", fontWeight = FontWeight.Black)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(WidgetThemeStyle.entries) { _, wStyle ->
                                FilterChip(
                                    selected = prefs.widgetThemeStyle == wStyle,
                                    onClick = { onSetWidgetThemeStyle(wStyle) },
                                    label = { Text(wStyle.label) }
                                )
                            }
                        }
                    }
                }
            }

            item {
                BentoCard(backgroundColor = tokens.card, accentColor = tokens.cyan) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SettingsSwitchRow("Gapless Playback", "Seamless transitions between album tracks", prefs.gaplessPlayback, onSetGapless)
                        SettingsSwitchRow("Resume Last Track", "Restore queue & position on launch", prefs.resumeLastTrack, onSetResumeLast)
                        SettingsSwitchRow("Auto-Pause on Disconnect", "Pause when headphones unplug", prefs.autoPauseOnDisconnect, onSetAutoPause)
                        SettingsSwitchRow("Hide Short Clips (<15s)", "Filter ringtones and notification sounds", prefs.hideShortClips, onSetHideShortClips)
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onRescan,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.cyan, contentColor = Color.White)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Rescan", fontWeight = FontWeight.Black)
                    }
                    Button(
                        onClick = { confirmClear = true },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.coral)
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Clear Stats", fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear Listening History?") },
            text = { Text("This resets play counts, recently played, and listening time charts. Your files, playlists, and eBooks stay untouched.") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearHistory()
                        confirmClear = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.coral)
                ) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val tokens = LocalPresyTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontWeight = FontWeight.Bold, color = tokens.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ToolTopHeader(title: String, onBack: () -> Unit) {
    val tokens = LocalPresyTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = tokens.textPrimary)
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Black,
            color = tokens.textPrimary
        )
    }
}
