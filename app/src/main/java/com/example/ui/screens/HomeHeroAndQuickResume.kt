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
import androidx.compose.runtime.remember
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
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.AudioTrack
import com.example.data.model.DynamicTrackColors
import com.example.ui.components.FilterRecoveryChipsRow
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.TrackArtwork
import com.example.ui.components.liquidGlassSurface
import com.example.ui.components.studioGlassBorder
import com.example.ui.theme.LiquidDarkBg
import com.example.ui.theme.LiquidDarkText
import com.example.ui.theme.LiquidLightText
import com.example.ui.theme.LocalReduceMotion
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

    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardShape = RoundedCornerShape(22.dp)
    Surface(
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = cardShape,
        shadowElevation = if (isPlaying) 6.dp else if (isDarkTheme) 4.dp else 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = cardShape,
                isDark = isDarkTheme,
                baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                surfaceAlpha = if (isDarkTheme) 0.78f else 0.88f,
                accentColor = primaryGlow,
                accentRimAlpha = if (isPlaying) 0.40f else 0.0f
            )
            .clip(cardShape)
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
    onShuffleAll: () -> Unit,
    totalDurationMs: Long = 0L,
    losslessCount: Int = 0,
    isPlaying: Boolean = false
) {
    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current
    val isDarkHero = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val heroAccent = MaterialTheme.colorScheme.primary
    val onHeroText = if (isDarkHero) LiquidDarkText else LiquidLightText
    val onHeroMuted = if (isDarkHero) LiquidDarkText.copy(alpha = 0.78f) else LiquidLightText.copy(alpha = 0.72f)
    val badgeBg = if (isDarkHero) LiquidDarkBg.copy(alpha = 0.62f) else Color.White.copy(alpha = 0.78f)
    val heroShape = RoundedCornerShape(26.dp)
    val heroRequest = remember(context) {
        ImageRequest.Builder(context)
            .data(R.drawable.img_sonicbloom_hero)
            .crossfade(true)
            .build()
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .heightIn(min = 188.dp)
            .liquidGlassSurface(
                shape = heroShape,
                isDark = isDarkHero,
                baseColor = if (isDarkHero) LiquidDarkBg else Color.White,
                surfaceAlpha = 0.90f,
                accentColor = heroAccent,
                accentRimAlpha = if (isDarkHero) 0.22f else 0.16f
            )
    ) {
        if (isPreview) {
            Image(
                painter = painterResource(R.drawable.img_sonicbloom_hero),
                contentDescription = stringResource(R.string.app_name),
                contentScale = ContentScale.Crop,
                alpha = if (isDarkHero) 0.52f else 1.0f,
                modifier = Modifier.matchParentSize()
            )
        } else {
            AsyncImage(
                model = heroRequest,
                placeholder = painterResource(R.drawable.img_sonicbloom_hero),
                error = painterResource(R.drawable.img_sonicbloom_hero),
                contentDescription = stringResource(R.string.app_name),
                contentScale = ContentScale.Crop,
                alpha = if (isDarkHero) 0.52f else 1.0f,
                modifier = Modifier.matchParentSize()
            )
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        colors = if (isDarkHero) {
                            listOf(
                                LiquidDarkBg.copy(alpha = 0.90f),
                                LiquidDarkBg.copy(alpha = 0.56f),
                                LiquidDarkBg.copy(alpha = 0.16f)
                            )
                        } else {
                            listOf(
                                Color.White.copy(alpha = 0.92f),
                                Color.White.copy(alpha = 0.56f),
                                Color.White.copy(alpha = 0.08f)
                            )
                        }
                    )
                )
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = if (isDarkHero) {
                            listOf(
                                Color.White.copy(alpha = 0.06f),
                                Color.Transparent,
                                LiquidDarkBg.copy(alpha = 0.72f)
                            )
                        } else {
                            listOf(
                                Color.White.copy(alpha = 0.18f),
                                Color.Transparent,
                                Color.White.copy(alpha = 0.32f)
                            )
                        }
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 188.dp)
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = badgeBg,
                    shape = CircleShape,
                    modifier = Modifier.studioGlassBorder(
                        shape = CircleShape,
                        isDark = isDarkHero,
                        accentColor = heroAccent,
                        accentRimAlpha = 0.28f,
                        strokeWidth = 0.75.dp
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
                            tint = heroAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.home_hero_eyebrow),
                            style = MaterialTheme.typography.labelSmall,
                            color = onHeroText
                        )
                    }
                }

                if (trackCount > 0) {
                    val runtimePart = if (totalDurationMs > 0L) " • ${formatDurationMs(totalDurationMs)}" else ""
                    Surface(
                        color = badgeBg,
                        shape = CircleShape,
                        modifier = Modifier.studioGlassBorder(
                            shape = CircleShape,
                            isDark = isDarkHero,
                            strokeWidth = 0.75.dp
                        )
                    ) {
                        Text(
                            text = "${pluralStringResource(R.plurals.home_track_count_short, trackCount, trackCount)} • ${pluralStringResource(R.plurals.home_album_count_short, albumCount, albumCount)}$runtimePart",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = onHeroText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            color = onHeroText
                        )
                        if (isPlaying) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(heroAccent)
                                    .testTag("hero_live_dot")
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.home_hero_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = onHeroMuted
                    )
                    if (losslessCount > 0) {
                        Surface(
                            color = heroAccent.copy(alpha = if (isDarkHero) 0.22f else 0.16f),
                            shape = CircleShape,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .testTag("hero_lossless_badge")
                        ) {
                            Text(
                                text = "$losslessCount lossless",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = if (isDarkHero) heroAccent else onHeroText,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }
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
