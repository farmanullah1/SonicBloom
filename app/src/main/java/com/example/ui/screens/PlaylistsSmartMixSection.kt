package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.data.model.SmartPlaylistType
import com.example.ui.components.SmartMixCoverTile
import com.example.ui.components.liquidGlassSurface
import com.example.ui.theme.LiquidDarkBg
import com.example.ui.theme.LiquidDarkText
import com.example.ui.theme.LiquidLightText

@Composable
internal fun SmartPlaylistCard(
    title: String,
    trackCount: Int,
    icon: ImageVector,
    accentColor: Color,
    isSelected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    smartType: SmartPlaylistType? = null
) {
    Surface(
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                RoundedCornerShape(16.dp)
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (smartType != null) {
                SmartMixCoverTile(
                    type = smartType,
                    size = 46.dp,
                    accentColor = MaterialTheme.colorScheme.primary,
                    secondaryColor = MaterialTheme.colorScheme.secondary,
                    tertiaryColor = MaterialTheme.colorScheme.tertiary
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = pluralStringResource(R.plurals.playlist_track_count, trackCount, trackCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun SmartMixShowcaseBanner() {
    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val bannerShape = RoundedCornerShape(20.dp)
    val onBanner = if (isDark) LiquidDarkText else LiquidLightText
    val onBannerMuted = if (isDark) LiquidDarkText.copy(alpha = 0.78f) else LiquidLightText.copy(alpha = 0.70f)
    val bgRequest = remember(context) {
        ImageRequest.Builder(context)
            .data(R.drawable.img_smart_mix_studio)
            .crossfade(true)
            .build()
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(62.dp)
            .liquidGlassSurface(
                shape = bannerShape,
                isDark = isDark,
                baseColor = if (isDark) LiquidDarkBg else Color.White,
                surfaceAlpha = 0.88f,
                accentColor = MaterialTheme.colorScheme.primary,
                accentRimAlpha = if (isDark) 0.16f else 0.12f
            )
            .testTag("smart_mix_showcase_banner")
    ) {
        if (isPreview) {
            Image(
                painter = painterResource(R.drawable.img_smart_mix_studio),
                contentDescription = stringResource(R.string.cd_smart_mix_artwork),
                contentScale = ContentScale.Crop,
                alpha = if (isDark) 0.45f else 0.90f,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            AsyncImage(
                model = bgRequest,
                placeholder = painterResource(R.drawable.img_smart_mix_studio),
                error = painterResource(R.drawable.img_smart_mix_studio),
                contentDescription = stringResource(R.string.cd_smart_mix_artwork),
                contentScale = ContentScale.Crop,
                alpha = if (isDark) 0.45f else 0.90f,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = if (isDark) {
                            listOf(
                                LiquidDarkBg.copy(alpha = 0.90f),
                                LiquidDarkBg.copy(alpha = 0.62f),
                                LiquidDarkBg.copy(alpha = 0.24f)
                            )
                        } else {
                            listOf(
                                Color.White.copy(alpha = 0.92f),
                                Color.White.copy(alpha = 0.66f),
                                Color.White.copy(alpha = 0.18f)
                            )
                        }
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Smart Auto-Mixes",
                style = MaterialTheme.typography.titleMedium,
                color = onBanner,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.smart_mix_showcase_title),
                style = MaterialTheme.typography.labelSmall,
                color = onBannerMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
