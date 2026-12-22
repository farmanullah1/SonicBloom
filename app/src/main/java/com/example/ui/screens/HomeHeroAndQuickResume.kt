package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.DynamicTrackColors
import com.example.ui.components.FilterRecoveryChipsRow
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.TrackArtwork
import com.example.ui.theme.AlabasterText
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SageTealSoft
import com.example.ui.theme.contrastOnAccent
import com.example.ui.util.ArtworkColorExtractor
import com.example.ui.util.formatDurationMs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun QuickResumeHost(
    quickResumeCandidate: AudioTrack,
    currentTrackId: String?,
    isPlaying: Boolean,
    fallbackPositionMs: Long,
    savedResumePositionMs: Long = quickResumeCandidate.resumePositionMs,
    dynamicColors: DynamicTrackColors = DynamicTrackColors(),
    quickResumePosition: (@Composable () -> Long)?,
    onResumeQuickTrack: ((AudioTrack) -> Unit)?,
    onPlayTracks: (List<AudioTrack>, Int) -> Unit,
    ambientGlowIntensity: Float = 1.0f
) {
    val livePos = quickResumePosition?.invoke() ?: fallbackPositionMs
    val displayPos = if (quickResumeCandidate.id == currentTrackId && livePos > 0L) {
        livePos
    } else {
        savedResumePositionMs
    }
    val context = LocalContext.current
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val isCandidateActive = quickResumeCandidate.id == currentTrackId && dynamicColors.accentColor != null
    val resolvedColors by produceState(
        initialValue = if (isCandidateActive) dynamicColors else DynamicTrackColors(),
        quickResumeCandidate.albumArtUri,
        isCandidateActive,
        dynamicColors,
        isDarkTheme
    ) {
        value = if (isCandidateActive) {
            dynamicColors
        } else {
            withContext(Dispatchers.IO) {
                ArtworkColorExtractor.extractDynamicColors(
                    context = context,
                    albumArtUri = quickResumeCandidate.albumArtUri,
                    isDarkTheme = isDarkTheme
                )
            }
        }
    }

    QuickResumeCard(
        track = quickResumeCandidate,
        savedPositionMs = displayPos,
        isPlaying = isPlaying && quickResumeCandidate.id == currentTrackId,
        dynamicColors = resolvedColors,
        ambientGlowIntensity = ambientGlowIntensity,
        onResume = {
            if (onResumeQuickTrack != null) {
                onResumeQuickTrack(quickResumeCandidate)
            } else {
                onPlayTracks(listOf(quickResumeCandidate), 0)
            }
        },
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@Composable
internal fun QuickResumeCard(
    track: AudioTrack,
    savedPositionMs: Long,
    isPlaying: Boolean,
    onResume: () -> Unit,
    modifier: Modifier = Modifier,
    dynamicColors: DynamicTrackColors = DynamicTrackColors(),
    ambientGlowIntensity: Float = 1.0f
) {
    val clampedGlow = ambientGlowIntensity.takeIf { it.isFinite() }?.coerceIn(0f, 1.5f) ?: 1.0f
    val reduceMotion = LocalReduceMotion.current
    val primaryGlow by animateColorAsState(
        targetValue = dynamicColors.accentColor ?: MaterialTheme.colorScheme.primary,
        animationSpec = tween(if (reduceMotion) 0 else 420),
        label = "quick_resume_primary_glow"
    )
    val secondaryGlow by animateColorAsState(
        targetValue = dynamicColors.surfaceTint ?: MaterialTheme.colorScheme.secondary,
        animationSpec = tween(if (reduceMotion) 0 else 420),
        label = "quick_resume_secondary_glow"
    )
    val glowPulseAlpha = if (isPlaying && !reduceMotion) {
        val pulseTransition = rememberInfiniteTransition(label = "quick_resume_glow_pulse")
        val animatedAlpha by pulseTransition.animateFloat(
            initialValue = 0.16f,
            targetValue = 0.28f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "quick_resume_glow_alpha"
        )
        animatedAlpha
    } else if (isPlaying) {
        0.20f
    } else {
        0.11f
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isPlaying) primaryGlow.copy(alpha = 0.65f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                RoundedCornerShape(18.dp)
            )
            .clip(RoundedCornerShape(18.dp))
            .testTag("home_quick_resume_card")
    ) {
        val rawFraction = if (track.durationMs > 0L && savedPositionMs > 0L) {
            (savedPositionMs.toFloat() / track.durationMs.toFloat())
        } else 0f
        val resumeFraction = if (rawFraction.isFinite()) rawFraction.coerceIn(0f, 1f) else 0f
        Column(
            modifier = Modifier.drawBehind {
                if (clampedGlow > 0f) {
                    val primaryAlpha = (glowPulseAlpha * clampedGlow).coerceIn(0f, 0.55f)
                    val secondaryAlpha = ((if (isPlaying) 0.14f else 0.08f) * clampedGlow).coerceIn(0f, 0.4f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primaryGlow.copy(alpha = primaryAlpha),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.88f, size.height * 0.5f),
                            radius = size.maxDimension * 0.62f
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.5f),
                        radius = size.maxDimension * 0.62f
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                secondaryGlow.copy(alpha = secondaryAlpha),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.12f, size.height * 0.25f),
                            radius = size.maxDimension * 0.52f
                        ),
                        center = Offset(size.width * 0.12f, size.height * 0.25f),
                        radius = size.maxDimension * 0.52f
                    )
                }
            }
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onResume),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TrackArtwork(
                        albumArtUri = track.albumArtUri,
                        size = 56.dp,
                        shape = RoundedCornerShape(12.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isPlaying) {
                                Icon(
                                    imageVector = Icons.Filled.GraphicEq,
                                    contentDescription = null,
                                    tint = primaryGlow,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = stringResource(R.string.home_quick_resume_title),
                                style = MaterialTheme.typography.labelMedium,
                                color = primaryGlow
                            )
                        }
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val posSuffix = if (savedPositionMs > 0L) {
                            " • ${formatDurationMs(savedPositionMs)} / ${formatDurationMs(track.durationMs)}"
                        } else {
                            " • ${formatDurationMs(track.durationMs)}"
                        }
                        Text(
                            text = "${track.artist}$posSuffix",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(primaryGlow)
                        .clickable(onClick = onResume)
                        .testTag("home_quick_resume_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) stringResource(R.string.cd_play_pause) else "Resume",
                        tint = contrastOnAccent(primaryGlow)
                    )
                }
            }
            if (resumeFraction > 0f) {
                LinearProgressIndicator(
                    progress = { resumeFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = primaryGlow,
                    trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                )
            }
        }
    }
}

@Composable
internal fun HeroStudioBanner(
    trackCount: Int,
    albumCount: Int,
    onShuffleAll: () -> Unit
) {
    val badgeAccent = if (MaterialTheme.colorScheme.secondary.luminance() > 0.35f) {
        MaterialTheme.colorScheme.secondary
    } else {
        SageTealSoft
    }
    val heroAccent = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .heightIn(min = 184.dp)
            .clip(RoundedCornerShape(22.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
    ) {
        Image(
            painter = painterResource(R.drawable.img_sonicbloom_hero),
            contentDescription = stringResource(R.string.app_name),
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            ObsidianNight.copy(alpha = 0.88f),
                            ObsidianNight.copy(alpha = 0.48f),
                            ObsidianNight.copy(alpha = 0.14f)
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            ObsidianNight.copy(alpha = 0.36f),
                            ObsidianNight.copy(alpha = 0.84f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 184.dp)
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = ObsidianNight.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.border(
                        1.dp,
                        badgeAccent.copy(alpha = 0.45f),
                        RoundedCornerShape(50)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = badgeAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.home_hero_eyebrow),
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeAccent
                        )
                    }
                }

                if (trackCount > 0) {
                    Text(
                        text = "${pluralStringResource(R.plurals.home_track_count_short, trackCount, trackCount)} • ${pluralStringResource(R.plurals.home_album_count_short, albumCount, albumCount)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = AlabasterText
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = AlabasterText
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.home_hero_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AlabasterText.copy(alpha = 0.82f)
                    )
                }

                if (trackCount > 0) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(heroAccent)
                            .clickable(onClick = onShuffleAll)
                            .testTag("hero_shuffle_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shuffle,
                            contentDescription = stringResource(R.string.action_shuffle_all),
                            tint = contrastOnAccent(heroAccent)
                        )
                    }
                }
            }
        }
    }
}
