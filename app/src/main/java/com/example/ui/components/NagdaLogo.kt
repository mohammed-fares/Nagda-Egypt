package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.MonoBorderLight
import com.example.ui.theme.MonoOffWhite
import com.example.ui.theme.PremiumGold

/**
 * Nagda Egypt unified official brand logo (exact 1:1 aspect ratio, zero cropping).
 * Strictly enforces contrast rule:
 * - Light / white surfaces (isDarkSurface = false) -> logo_nagda_light (black "ن" arc + red "+").
 * - Dark / black surfaces & header badges (isDarkSurface = true) -> logo_nagda_dark (white "ن" arc + red "+").
 */
@Composable
fun NagdaLogo(
    size: Dp = 88.dp,
    goldRim: Boolean = false,
    badgeBorderColor: Color = MonoOffWhite,
    modifier: Modifier = Modifier,
    isDarkSurface: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f,
    showBadgeContainer: Boolean = false
) {
    val logoRes = if (isDarkSurface) R.drawable.logo_nagda_dark else R.drawable.logo_nagda_light
    val shape = RoundedCornerShape(size * 0.24f)

    if (showBadgeContainer) {
        val containerBg = if (isDarkSurface) Color(0xFF0B0C10) else Color(0xFFFFFFFF)
        val rimColor = when {
            goldRim -> PremiumGold.copy(alpha = 0.78f)
            isDarkSurface -> Color(0xFF2F323B)
            else -> Color(0xFFD5D8E0)
        }
        val rimWidth = if (goldRim) (size * 0.028f).coerceAtLeast(1.2.dp) else (size * 0.018f).coerceAtLeast(1.dp)
        Box(
            modifier = modifier
                .size(size)
                .aspectRatio(1f)
                .clip(shape)
                .background(containerBg)
                .border(width = rimWidth, color = rimColor, shape = shape)
                .padding((size * 0.08f).coerceAtLeast(2.dp))
                .semantics { contentDescription = "شعار نجدة مصر الرسمي" },
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = logoRes),
                contentDescription = "شعار نجدة مصر",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .aspectRatio(1f)
            )
        }
    } else {
        Box(
            modifier = modifier
                .size(size)
                .aspectRatio(1f)
                .semantics { contentDescription = "شعار نجدة مصر الرسمي" },
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = logoRes),
                contentDescription = "شعار نجدة مصر",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .aspectRatio(1f)
            )
        }
    }
}

/**
 * Crisp drawn Egyptian flag badge (Red / White / Black with minimal gold emblem dot).
 * Renders reliably on all Android versions without emoji font dependencies.
 */
@Composable
fun EgyptFlagBadge(
    modifier: Modifier = Modifier,
    width: Dp = 26.dp,
    height: Dp = 18.dp
) {
    Canvas(
        modifier = modifier
            .size(width = width, height = height)
            .clip(RoundedCornerShape(3.dp))
            .border(0.75.dp, MonoBorderLight, RoundedCornerShape(3.dp))
            .semantics { contentDescription = "علم مصر" }
    ) {
        val stripeH = size.height / 3f
        drawRect(color = Color(0xFFCE1126), topLeft = Offset.Zero, size = Size(size.width, stripeH))
        drawRect(color = Color.White, topLeft = Offset(0f, stripeH), size = Size(size.width, stripeH))
        drawRect(color = Color(0xFF111111), topLeft = Offset(0f, stripeH * 2f), size = Size(size.width, stripeH))
        drawCircle(
            color = Color(0xFFC09300),
            radius = stripeH * 0.26f,
            center = Offset(size.width / 2f, size.height / 2f)
        )
    }
}
