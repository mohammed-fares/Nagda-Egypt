package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.MonoBorderLight
import com.example.ui.theme.MonoOffWhite
import com.example.ui.theme.PremiumGold

/**
 * Nagda Egypt official brand emblem matching the approved identity.
 * Adapts automatically to surface theme:
 * - Dark background -> White icon badge (#FFFFFF) with black "ن" arc and crimson "+" cross.
 * - Light background -> Black icon badge (#0B0C10) with white "ن" arc and crimson "+" cross.
 */
@Composable
fun NagdaLogo(
    size: Dp = 88.dp,
    goldRim: Boolean = false,
    badgeBorderColor: Color = MonoOffWhite,
    modifier: Modifier = Modifier,
    isDarkSurface: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f
) {
    val shape = RoundedCornerShape(size * 0.24f)
    val badgeBg = if (isDarkSurface) Color(0xFFFFFFFF) else Color(0xFF0B0C10)
    val arcColor = if (isDarkSurface) Color(0xFF0B0C10) else Color(0xFFFFFFFF)
    val crossColor = Color(0xFFF42126)
    val outerRimColor = when {
        goldRim -> PremiumGold.copy(alpha = 0.78f)
        isDarkSurface -> Color(0xFFD5D8E0)
        else -> Color(0xFF3A3E47)
    }
    val rimWidth = if (goldRim) (size * 0.028f).coerceAtLeast(1.2.dp) else (size * 0.018f).coerceAtLeast(1.dp)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(badgeBg)
            .border(width = rimWidth, color = outerRimColor, shape = shape)
            .semantics { contentDescription = "شعار نجدة مصر" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            // Open Arabic "ن" arc
            val strokeW = w * 0.135f
            val arcDiameter = w * 0.62f
            val arcTopLeft = Offset((w - arcDiameter) / 2f, h * 0.23f)
            drawArc(
                color = arcColor,
                startAngle = -42f,
                sweepAngle = 264f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = Size(arcDiameter, arcDiameter),
                style = Stroke(width = strokeW, cap = StrokeCap.Butt)
            )
            // Emergency Red "+" cross centered in upper mouth of the arc
            val crossArm = w * 0.29f
            val crossThick = w * 0.10f
            val cx = w / 2f
            val cy = h * 0.305f
            drawRect(
                color = crossColor,
                topLeft = Offset(cx - crossArm / 2f, cy - crossThick / 2f),
                size = Size(crossArm, crossThick)
            )
            drawRect(
                color = crossColor,
                topLeft = Offset(cx - crossThick / 2f, cy - crossArm / 2f),
                size = Size(crossThick, crossArm)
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
