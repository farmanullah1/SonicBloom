package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.playback.PlaybackUiState
import com.example.ui.components.liquidGlassSurface
import com.example.ui.util.formatDurationMs
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Minimal pure-black AMOLED nightstand clock designed for late-night listening with
 * adjustable dimming, sleep timer readout, and large low-glare transport controls.
 */
@Composable
fun BedsideClockScreen(
    playbackState: PlaybackUiState,
    onClose: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)

    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var dimLevel by remember { mutableFloatStateOf(0.82f) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            val waitMs = 15_000L - (nowMs % 15_000L)
            delay(waitMs.coerceIn(1_000L, 15_000L))
        }
    }

    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val dateFmt = remember { SimpleDateFormat("EEE, MMM d", Locale.getDefault()) }
    val timeText = remember(nowMs) { timeFmt.format(Date(nowMs)) }
    val dateText = remember(nowMs) { dateFmt.format(Date(nowMs)).uppercase(Locale.getDefault()) }
    val track = playbackState.currentTrack
    val warmTint = MaterialTheme.colorScheme.primary
    val softText = Color(0xFFEAE3DD)
    val mutedText = Color(0xFF8F8680)

    Surface(
        color = Color.Black,
        contentColor = softText,
        modifier = modifier
            .fillMaxSize()
            .testTag("bedside_clock_screen")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .alpha(dimLevel.coerceIn(0.22f, 1.0f)),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Bedtime, contentDescription = null, tint = warmTint, modifier = Modifier.size(18.dp))
                        Text(
                            text = "NIGHTSTAND",
                            style = MaterialTheme.typography.labelMedium,
                            color = warmTint
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (playbackState.sleepTimer.isActive) {
                            Surface(
                                color = Color.Transparent,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .liquidGlassSurface(
                                        shape = RoundedCornerShape(999.dp),
                                        isDark = true,
                                        baseColor = Color(0xFF191513),
                                        surfaceAlpha = 0.62f,
                                        accentColor = warmTint
                                    )
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable(onClick = onOpenSleepTimer)
                                    .testTag("bedside_sleep_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Filled.Timer, contentDescription = null, tint = warmTint, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = if (playbackState.sleepTimer.stopAfterCurrentTrack) {
                                            "End of track"
                                        } else {
                                            "${formatDurationMs(playbackState.sleepTimer.remainingMs)} • ${com.example.ui.util.formatClockEta(playbackState.sleepTimer.remainingMs, nowMs)}"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = warmTint
                                    )
                                }
                            }
                        } else {
                            IconButton(
                                onClick = onOpenSleepTimer,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("bedside_sleep_button")
                            ) {
                                Icon(Icons.Filled.Timer, contentDescription = stringResource(R.string.cd_sleep_timer), tint = mutedText)
                            }
                        }

                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("bedside_exit_button")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Exit Bedside Clock", tint = softText)
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 84.sp,
                            lineHeight = 90.sp,
                            fontWeight = FontWeight.Light,
                            fontFeatureSettings = "tnum"
                        ),
                        color = softText,
                        maxLines = 1,
                        modifier = Modifier.testTag("bedside_clock_time")
                    )
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 2.sp),
                        color = mutedText
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    if (track != null) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = softText.copy(alpha = 0.9f),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = mutedText,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = "Nothing playing",
                            style = MaterialTheme.typography.bodyLarge,
                            color = mutedText
                        )
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onSkipPrevious,
                            modifier = Modifier
                                .size(64.dp)
                                .testTag("bedside_prev_button")
                        ) {
                            Icon(Icons.Filled.SkipPrevious, contentDescription = stringResource(R.string.cd_previous_track), tint = mutedText, modifier = Modifier.size(34.dp))
                        }

                        Surface(
                            color = Color.Transparent,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(76.dp)
                                .liquidGlassSurface(
                                    shape = CircleShape,
                                    isDark = true,
                                    baseColor = Color(0xFF1A1614),
                                    surfaceAlpha = 0.68f,
                                    accentColor = warmTint
                                )
                                .clip(CircleShape)
                                .clickable(onClick = onTogglePlayPause)
                                .testTag("bedside_play_pause_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (playbackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = stringResource(R.string.cd_play_pause),
                                    tint = warmTint,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = onSkipNext,
                            modifier = Modifier
                                .size(64.dp)
                                .testTag("bedside_next_button")
                        ) {
                            Icon(Icons.Filled.SkipNext, contentDescription = stringResource(R.string.cd_next_track), tint = mutedText, modifier = Modifier.size(34.dp))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Dim", style = MaterialTheme.typography.labelSmall, color = mutedText)
                        Slider(
                            value = dimLevel,
                            onValueChange = { dimLevel = it },
                            valueRange = 0.25f..1.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = warmTint.copy(alpha = 0.85f),
                                activeTrackColor = warmTint.copy(alpha = 0.6f),
                                inactiveTrackColor = Color(0xFF2A2624)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("bedside_dim_slider")
                        )
                        Text(
                            text = "${(dimLevel * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = mutedText
                        )
                    }
                }
            }
        }
    }
}
