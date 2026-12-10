package com.presy.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.ui.res.painterResource
import com.presy.app.R
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presy.app.data.AmbientSoundType
import com.presy.app.player.AmbientUiState
import com.presy.app.player.EbookPlayerUiState
import com.presy.app.player.SleepTimerState
import com.presy.app.ui.components.AlbumArtworkBox
import com.presy.app.ui.components.BentoCard
import com.presy.app.ui.components.SpiderCitySkylineOverlay
import com.presy.app.ui.components.SpiderComicBackground
import com.presy.app.ui.theme.LocalPresyTokens
import com.presy.app.utils.TimeFormatters
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EbookPlayerScreen(
    state: EbookPlayerUiState,
    ambientState: AmbientUiState,
    sleepTimer: SleepTimerState,
    onClose: () -> Unit,
    onSwitchToRead: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipBack15: () -> Unit,
    onSkipForward30: () -> Unit,
    onSeekSentence: (Int) -> Unit,
    onSelectChapter: (Int) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetPitch: (Float) -> Unit,
    onSelectVoice: (String) -> Unit,
    onSetAmbientSound: (AmbientSoundType) -> Unit,
    onSetAmbientVolume: (Float) -> Unit,
    onOpenSleepTimer: () -> Unit,
    onStartSleepTimerMinutes: (Int) -> Unit = {},
    onStartSleepTimerEndOfTrack: () -> Unit = {},
    onCancelSleepTimer: () -> Unit = {},
    onSetSleepTimerFadeOut: (Boolean) -> Unit = {}
) {
    val tokens = LocalPresyTokens.current
    val book = state.book
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showVoiceSheet by remember { mutableStateOf(false) }
    var showAmbientSheet by remember { mutableStateOf(false) }
    var showChaptersSheet by remember { mutableStateOf(false) }
    var showQuickSleepSheet by remember { mutableStateOf(false) }

    if (book == null) {
        SpiderComicBackground {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Select any eBook to start listening.", color = tokens.textSecondary)
            }
        }
        return
    }

    val currentChapter = state.currentChapter
    val sentences = currentChapter?.sentences.orEmpty()
    val maxIdx = (sentences.size - 1).coerceAtLeast(1)

    SpiderComicBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            SpiderCitySkylineOverlay(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(145.dp)
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
            // Header: Back | EBOOK PLAYER | Read Toggle Pill (Matches Screen 4)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = tokens.textPrimary)
                }
                Text(
                    text = "EBOOK PLAYER",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = tokens.textPrimary
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = tokens.card,
                    border = BorderStroke(1.5.dp, tokens.borderColor),
                    onClick = onSwitchToRead
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = tokens.cyan, modifier = Modifier.size(16.dp))
                        Text("Read", fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelLarge, color = tokens.textPrimary)
                    }
                }
            }

            // Cover + Book Info Row (Matches Screen 4)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AlbumArtworkBox(
                    albumArtUri = book.effectiveCoverModel,
                    modifier = Modifier.size(width = 98.dp, height = 136.dp),
                    cornerRadius = 14.dp,
                    useBrandFallback = book.effectiveCoverModel.isBlank()
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                        color = tokens.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = currentChapter?.title ?: "Chapter ${state.chapterIndex + 1}",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.cyan,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { showChaptersSheet = true }
                    )
                    Text(
                        text = "${book.author} • Tap chapter to switch",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }
            }

            // Live Narrated Karaoke Highlight Box (Matches Screen 4)
            BentoCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                backgroundColor = tokens.card,
                accentColor = tokens.coral,
                cornerRadius = 20.dp
            ) {
                val activeText = state.currentSentence.ifBlank { "Tap Play to begin offline narration..." }
                val prevText = sentences.getOrNull(state.sentenceIndex - 1).orEmpty()
                val nextText = sentences.getOrNull(state.sentenceIndex + 1).orEmpty()

                val annotatedActive = buildAnnotatedString {
                    val start = state.highlightStart
                    val end = state.highlightEnd
                    if (start in 0 until end && end <= activeText.length) {
                        withStyle(SpanStyle(background = tokens.coral.copy(alpha = 0.25f), color = tokens.textPrimary)) {
                            append(activeText.substring(0, start))
                        }
                        withStyle(SpanStyle(background = tokens.coral, color = Color.White, fontWeight = FontWeight.Black)) {
                            append(activeText.substring(start, end))
                        }
                        withStyle(SpanStyle(background = tokens.coral.copy(alpha = 0.25f), color = tokens.textPrimary)) {
                            append(activeText.substring(end))
                        }
                    } else {
                        withStyle(SpanStyle(background = tokens.coral.copy(alpha = 0.24f), color = tokens.textPrimary, fontWeight = FontWeight.Bold)) {
                            append(activeText)
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    if (prevText.isNotBlank()) {
                        Text(
                            text = prevText,
                            fontFamily = FontFamily.Serif,
                            fontSize = 15.sp,
                            color = tokens.textSecondary.copy(alpha = 0.7f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(bottom = 10.dp)
                        )
                    }
                    Text(
                        text = annotatedActive,
                        fontFamily = FontFamily.Serif,
                        fontSize = 20.sp,
                        lineHeight = 29.sp
                    )
                    if (nextText.isNotBlank()) {
                        Text(
                            text = nextText,
                            fontFamily = FontFamily.Serif,
                            fontSize = 15.sp,
                            color = tokens.textSecondary.copy(alpha = 0.7f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Transport: -15s | Red Pause/Play | +30s + Scrubber
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconButton(onClick = onSkipBack15, modifier = Modifier.size(54.dp)) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_widget_replay_15),
                        contentDescription = "-15s",
                        tint = tokens.textPrimary,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = tokens.coral,
                    border = BorderStroke(2.dp, tokens.borderColor),
                    modifier = Modifier.size(72.dp),
                    onClick = onTogglePlayPause
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play or Pause",
                            tint = Color.White,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }
                IconButton(onClick = onSkipForward30, modifier = Modifier.size(54.dp)) {
                    Icon(Icons.Rounded.Forward30, contentDescription = "+30s", tint = tokens.textPrimary, modifier = Modifier.size(34.dp))
                }
            }

            Column {
                Slider(
                    value = state.sentenceIndex.toFloat().coerceIn(0f, maxIdx.toFloat()),
                    onValueChange = { onSeekSentence(it.toInt()) },
                    valueRange = 0f..maxIdx.toFloat(),
                    colors = SliderDefaults.colors(thumbColor = tokens.coral, activeTrackColor = tokens.coral)
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "Line ${state.sentenceIndex + 1} of ${sentences.size.coerceAtLeast(1)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary
                    )
                    Text(
                        "Ch ${state.chapterIndex + 1} / ${(state.document?.chapters?.size ?: 1)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary
                    )
                }
            }

            // Bottom 4 Action Pills: Speed | Voice | Rain | Timer (Matches Screen 4)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EbookStudioPill(
                    label = if (state.speed != 1.0f) TimeFormatters.formatPlaybackSpeed(state.speed) else "Speed",
                    icon = Icons.Rounded.Speed,
                    accent = tokens.coral,
                    active = state.speed != 1.0f,
                    onClick = { showSpeedSheet = true },
                    modifier = Modifier.weight(1f)
                )
                EbookStudioPill(
                    label = "Voice",
                    icon = Icons.Rounded.RecordVoiceOver,
                    accent = tokens.cyan,
                    active = state.selectedVoiceId.isNotBlank(),
                    onClick = { showVoiceSheet = true },
                    modifier = Modifier.weight(1f)
                )
                EbookStudioPill(
                    label = if (ambientState.type == AmbientSoundType.OFF) "Rain" else ambientState.type.label,
                    icon = Icons.Rounded.WaterDrop,
                    accent = tokens.cyan,
                    active = ambientState.isPlaying,
                    onClick = { showAmbientSheet = true },
                    modifier = Modifier.weight(1f)
                )
                EbookStudioPill(
                    label = if (sleepTimer.isActive) {
                        if (sleepTimer.endOfTrackMode) "EOT" else TimeFormatters.formatDuration(sleepTimer.remainingMs)
                    } else "Timer",
                    icon = Icons.Rounded.Bedtime,
                    accent = tokens.yellow,
                    active = sleepTimer.isActive,
                    onClick = { showQuickSleepSheet = true },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        }
    }

    if (showSpeedSheet) {
        ModalBottomSheet(onDismissRequest = { showSpeedSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Narration Speed & Pitch", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.8f, 1.0f, 1.2f, 1.5f, 2.0f).forEach { spd ->
                        FilterChip(
                            selected = kotlin.math.abs(state.speed - spd) < 0.05f,
                            onClick = { onSetSpeed(spd) },
                            label = { Text("${spd}x", fontWeight = FontWeight.Bold) }
                        )
                    }
                }
                Text("Speed: ${String.format(Locale.US, "%.2fx", state.speed)}", fontWeight = FontWeight.Bold)
                Slider(value = state.speed, onValueChange = onSetSpeed, valueRange = 0.6f..2.4f)
                Text("Pitch: ${String.format(Locale.US, "%.2f", state.pitch)}", fontWeight = FontWeight.Bold)
                Slider(value = state.pitch, onValueChange = onSetPitch, valueRange = 0.7f..1.4f)
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showVoiceSheet) {
        ModalBottomSheet(onDismissRequest = { showVoiceSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Offline Narrator Voices", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                if (state.availableVoices.isEmpty()) {
                    Text("Using system default offline voice.", color = tokens.textSecondary)
                } else {
                    LazyColumn(modifier = Modifier.height(280.dp)) {
                        items(state.availableVoices, key = { it.id }) { voice ->
                            val selected = state.selectedVoiceId == voice.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectVoice(voice.id)
                                        showVoiceSheet = false
                                    }
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(voice.label, fontWeight = if (selected) FontWeight.Black else FontWeight.Medium)
                                if (selected) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = tokens.coral)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    if (showAmbientSheet) {
        AmbientMixerModalSheet(
            ambientState = ambientState,
            onSelectSound = onSetAmbientSound,
            onSetVolume = onSetAmbientVolume,
            onDismiss = { showAmbientSheet = false }
        )
    }

    if (showChaptersSheet) {
        val chapters = state.document?.chapters.orEmpty()
        ModalBottomSheet(onDismissRequest = { showChaptersSheet = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Text("Select Chapter", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.height(300.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
                    items(chapters, key = { it.index }) { ch ->
                        val active = ch.index == state.chapterIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectChapter(ch.index)
                                    showChaptersSheet = false
                                }
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(ch.title, fontWeight = if (active) FontWeight.Black else FontWeight.Medium, color = if (active) tokens.coral else tokens.textPrimary)
                            if (active) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = tokens.coral)
                        }
                    }
                }
            }
        }
    }

    if (showQuickSleepSheet) {
        QuickSleepTimerModalSheet(
            sleepTimer = sleepTimer,
            ambientState = ambientState,
            onStartMinutes = {
                onStartSleepTimerMinutes(it)
                showQuickSleepSheet = false
            },
            onStartEndOfTrack = {
                onStartSleepTimerEndOfTrack()
                showQuickSleepSheet = false
            },
            onCancel = onCancelSleepTimer,
            onSetFadeOut = onSetSleepTimerFadeOut,
            onOpenAmbientSheet = {
                showQuickSleepSheet = false
                showAmbientSheet = true
            },
            onOpenCustomTimer = {
                showQuickSleepSheet = false
                onOpenSleepTimer()
            },
            onDismiss = { showQuickSleepSheet = false }
        )
    }
}

@Composable
private fun EbookStudioPill(
    label: String,
    icon: ImageVector,
    accent: Color,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalPresyTokens.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (active) accent else tokens.card,
        border = BorderStroke(1.5.dp, tokens.borderColor),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) Color.White else accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Black,
                color = if (active) Color.White else tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AmbientMixerModalSheet(
    ambientState: AmbientUiState,
    onSelectSound: (AmbientSoundType) -> Unit,
    onSetVolume: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalPresyTokens.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Ambient Sound Mixer (100% Offline)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
            Text("Layer soothing rain, fireplace, or vinyl behind any eBook or song.", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AmbientSoundType.entries.take(3).forEach { sound ->
                    FilterChip(
                        selected = ambientState.type == sound,
                        onClick = { onSelectSound(sound) },
                        label = { Text(sound.label, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AmbientSoundType.entries.drop(3).forEach { sound ->
                    FilterChip(
                        selected = ambientState.type == sound,
                        onClick = { onSelectSound(sound) },
                        label = { Text(sound.label, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Text("Ambient Volume: ${(ambientState.volume * 100).toInt()}%", fontWeight = FontWeight.Bold)
            Slider(
                value = ambientState.volume,
                onValueChange = onSetVolume,
                valueRange = 0.05f..1f,
                enabled = ambientState.type != AmbientSoundType.OFF
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickSleepTimerModalSheet(
    sleepTimer: SleepTimerState,
    ambientState: AmbientUiState,
    onStartMinutes: (Int) -> Unit,
    onStartEndOfTrack: () -> Unit,
    onCancel: () -> Unit,
    onSetFadeOut: (Boolean) -> Unit,
    onOpenAmbientSheet: () -> Unit,
    onOpenCustomTimer: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalPresyTokens.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Sleep Timer", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                    Text(
                        text = when {
                            !sleepTimer.isActive -> "Tap a quick preset to pause playback automatically"
                            sleepTimer.endOfTrackMode -> "Pausing after current track finishes"
                            else -> "Pausing in ${TimeFormatters.formatDuration(sleepTimer.remainingMs)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (sleepTimer.isActive) tokens.coral else tokens.textSecondary,
                        fontWeight = if (sleepTimer.isActive) FontWeight.Bold else FontWeight.Normal
                    )
                }
                if (sleepTimer.isActive) {
                    TextButton(onClick = onCancel) {
                        Text("Turn Off", color = tokens.coral, fontWeight = FontWeight.Black)
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 30, 45, 60).forEach { mins ->
                    val selected = sleepTimer.isActive && !sleepTimer.endOfTrackMode && sleepTimer.label == "${mins}m"
                    FilterChip(
                        selected = selected,
                        onClick = { onStartMinutes(mins) },
                        label = { Text("${mins}m", fontWeight = FontWeight.Black) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onStartEndOfTrack,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (sleepTimer.endOfTrackMode) tokens.coral else tokens.cyan,
                        contentColor = Color.White
                    )
                ) {
                    Text("End of Track", fontWeight = FontWeight.Black)
                }
                OutlinedButton(
                    onClick = onOpenCustomTimer,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Custom...", fontWeight = FontWeight.Bold)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Smooth 10s Fade-Out", fontWeight = FontWeight.Bold, color = tokens.textPrimary)
                    Text("Gently lower volume before pausing", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                }
                Switch(
                    checked = sleepTimer.fadeOutEnabled,
                    onCheckedChange = onSetFadeOut
                )
            }

            OutlinedButton(
                onClick = onOpenAmbientSheet,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = tokens.cyan, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (ambientState.type == AmbientSoundType.OFF) "Ambient Sound Mixer (Off)" else "Ambient: ${ambientState.type.label}",
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
