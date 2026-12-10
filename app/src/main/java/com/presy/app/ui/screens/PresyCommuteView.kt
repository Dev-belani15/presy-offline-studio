package com.presy.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.ui.res.painterResource
import com.presy.app.R
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.presy.app.data.AmbientSoundType
import com.presy.app.player.AmbientUiState
import com.presy.app.player.EbookPlayerUiState
import com.presy.app.player.PlaybackUiState
import com.presy.app.ui.components.AlbumArtworkBox
import com.presy.app.ui.theme.LocalPresyTokens
import com.presy.app.utils.TimeFormatters

@Composable
fun CommuteModeScreen(
    playback: PlaybackUiState,
    ebookPlayerState: EbookPlayerUiState,
    ambientState: AmbientUiState,
    onClose: () -> Unit,
    onToggleAudioPlayPause: () -> Unit,
    onAudioNext: () -> Unit,
    onAudioPrev: () -> Unit,
    onAudioSeekDelta: (Long) -> Unit,
    onSetAudioSpeed: (Float) -> Unit,
    onToggleEbookPlayPause: () -> Unit,
    onEbookBack15: () -> Unit,
    onEbookForward30: () -> Unit,
    onSetTtsSpeed: (Float) -> Unit,
    onCycleAmbientSound: () -> Unit
) {
    val tokens = LocalPresyTokens.current
    val hasSong = playback.currentSong != null
    val hasBook = ebookPlayerState.book != null

    var controlBook by remember(ebookPlayerState.isPlaying, playback.isPlaying) {
        mutableStateOf(
            when {
                ebookPlayerState.isPlaying -> true
                playback.isPlaying -> false
                hasBook && !hasSong -> true
                else -> false
            }
        )
    }

    val useBookMode = controlBook && hasBook

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A0D16), Color(0xFF13192B), Color(0xFF1A0D15))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = tokens.coral.copy(alpha = 0.2f),
                    border = BorderStroke(1.5.dp, tokens.coral)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.DirectionsCar, contentDescription = null, tint = tokens.coral, modifier = Modifier.size(18.dp))
                        Text("COMMUTE COCKPIT", color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelMedium)
                    }
                }

                if (hasSong && hasBook) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (useBookMode) tokens.cyan else tokens.coral,
                        onClick = { controlBook = !controlBook }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (useBookMode) Icons.AutoMirrored.Rounded.MenuBook else Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (useBookMode) "eBook" else "Audio",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = Color(0xFF1F2538),
                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.3f)),
                    onClick = onClose,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Close, contentDescription = "Exit Commute Mode", tint = Color.White)
                    }
                }
            }

            if (!hasSong && !hasBook) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Headphones, contentDescription = null, tint = tokens.coral, modifier = Modifier.size(64.dp))
                    Text("Nothing playing yet", style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.Black)
                    Text(
                        "Start any song, audiobook, or eBook narration first.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(modifier = Modifier.height(40.dp))
            } else {
                val title = if (useBookMode) ebookPlayerState.book.title else playback.currentSong?.title.orEmpty()
                val subtitle = if (useBookMode) {
                    ebookPlayerState.currentChapter?.title ?: "Chapter ${ebookPlayerState.chapterIndex + 1}"
                } else {
                    "${playback.currentSong?.artist.orEmpty()} • ${playback.outputDeviceLabel}"
                }
                val coverUri = if (useBookMode) ebookPlayerState.book.effectiveCoverModel else playback.currentSong?.effectiveArtUri.orEmpty()
                val contentUri = if (useBookMode) "" else playback.currentSong?.contentUri.orEmpty()

                // Big Cover + High Contrast Title
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AlbumArtworkBox(
                        albumArtUri = coverUri,
                        contentUri = contentUri,
                        modifier = Modifier.size(164.dp),
                        cornerRadius = 24.dp,
                        useBrandFallback = coverUri.isBlank() && contentUri.isBlank()
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (useBookMode) {
                        Text(
                            text = ebookPlayerState.currentSentence,
                            style = MaterialTheme.typography.bodyLarge,
                            color = tokens.yellow,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    } else {
                        val dur = playback.durationMs.coerceAtLeast(1L)
                        val progress = (playback.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                color = tokens.coral,
                                trackColor = Color.White.copy(alpha = 0.16f)
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(TimeFormatters.formatDuration(playback.positionMs), color = Color.White.copy(alpha = 0.75f), fontWeight = FontWeight.Bold)
                                Text(TimeFormatters.formatDuration(playback.durationMs), color = Color.White.copy(alpha = 0.75f), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Giant Gloves/Car Friendly Transport Buttons
                Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(88.dp),
                            shape = RoundedCornerShape(24.dp),
                            color = Color(0xFF1D2436),
                            border = BorderStroke(2.dp, tokens.cyan),
                            onClick = { if (useBookMode) onEbookBack15() else onAudioSeekDelta(-15_000L) }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_widget_replay_15),
                                    contentDescription = "Back 15s",
                                    tint = Color.White,
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                        }

                        val playing = if (useBookMode) ebookPlayerState.isPlaying else playback.isPlaying
                        Surface(
                            modifier = Modifier
                                .weight(1.4f)
                                .height(100.dp),
                            shape = RoundedCornerShape(28.dp),
                            color = if (useBookMode) tokens.cyan else tokens.coral,
                            border = BorderStroke(2.dp, Color.White),
                            onClick = { if (useBookMode) onToggleEbookPlayPause() else onToggleAudioPlayPause() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "Play or Pause",
                                    tint = Color.White,
                                    modifier = Modifier.size(54.dp)
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(88.dp),
                            shape = RoundedCornerShape(24.dp),
                            color = Color(0xFF1D2436),
                            border = BorderStroke(2.dp, tokens.cyan),
                            onClick = { if (useBookMode) onEbookForward30() else onAudioSeekDelta(30_000L) }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Forward30, contentDescription = "Forward 30s", tint = Color.White, modifier = Modifier.size(40.dp))
                            }
                        }
                    }

                    // Bottom quick controls: Prev / Speed / Ambient / Next
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!useBookMode) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(58.dp),
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xFF1B2030),
                                onClick = onAudioPrev
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(30.dp))
                                }
                            }
                        }

                        val currentSpeed = if (useBookMode) ebookPlayerState.speed else playback.playbackSpeed
                        val speedOptions = listOf(1.0f, 1.25f, 1.5f, 2.0f)
                        val nextSpeed = speedOptions.firstOrNull { it > currentSpeed + 0.05f } ?: speedOptions.first()
                        Surface(
                            modifier = Modifier
                                .weight(1.2f)
                                .height(58.dp),
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFF1B2030),
                            onClick = { if (useBookMode) onSetTtsSpeed(nextSpeed) else onSetAudioSpeed(nextSpeed) }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                Icon(Icons.Rounded.Speed, contentDescription = null, tint = tokens.yellow, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(TimeFormatters.formatPlaybackSpeed(currentSpeed), color = Color.White, fontWeight = FontWeight.Black)
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .weight(1.3f)
                                .height(58.dp),
                            shape = RoundedCornerShape(18.dp),
                            color = if (ambientState.type != AmbientSoundType.OFF) tokens.cyan.copy(alpha = 0.35f) else Color(0xFF1B2030),
                            onClick = onCycleAmbientSound
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = tokens.cyan, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (ambientState.type == AmbientSoundType.OFF) "Ambient" else ambientState.type.label,
                                    color = Color.White,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1
                                )
                            }
                        }

                        if (!useBookMode) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(58.dp),
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xFF1B2030),
                                onClick = onAudioNext
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(30.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
