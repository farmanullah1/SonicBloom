package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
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
import com.example.ui.components.liquidGlassSurface
import com.example.ui.components.studioGlassBorder
import com.example.ui.theme.LiquidDarkBg
import com.example.ui.theme.LiquidDarkText
import com.example.ui.theme.LiquidLightText
import com.example.ui.theme.contrastOnAccent
import com.example.ui.util.formatDurationMs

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
