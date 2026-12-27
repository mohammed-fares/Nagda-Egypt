package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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
 * Nagda Egypt official brand emblem matching the user's approved identity:
 * Deep obsidian (#0C0B10) rounded square with subtle inner ring, bold white
 * open Arabic "ن" crescent curve, and centered crimson (#FE3030) "+" cross.
 */
@Composable
fun NagdaLogo(
    size: Dp = 88.dp,
    goldRim: Boolean = false,
    badgeBorderColor: Color = MonoOffWhite,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(size * 0.24f)
    val outerRimColor = if (goldRim) PremiumGold.copy(alpha = 0.78f) else Color(0xFF3A3E47)
    val rimWidth = if (goldRim) (size * 0.028f).coerceAtLeast(1.2.dp) else (size * 0.018f).coerceAtLeast(1.dp)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Color(0xFF0B0C10))
            .border(width = rimWidth, color = outerRimColor, shape = shape)
            .semantics { contentDescription = "شعار نجدة مصر" },
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_nagda_fg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
        )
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
        // Top red stripe
        drawRect(color = Color(0xFFCE1126), topLeft = Offset.Zero, size = Size(size.width, stripeH))
        // Middle white stripe
        drawRect(color = Color.White, topLeft = Offset(0f, stripeH), size = Size(size.width, stripeH))
        // Bottom black stripe
        drawRect(color = Color(0xFF111111), topLeft = Offset(0f, stripeH * 2f), size = Size(size.width, stripeH))
        // Subtle gold eagle mark centered
        drawCircle(
            color = Color(0xFFC09300),
            radius = stripeH * 0.26f,
            center = Offset(size.width / 2f, size.height / 2f)
        )
    }
}
