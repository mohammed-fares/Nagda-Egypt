package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.EmergencyRed
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoBorderLight
import com.example.ui.theme.MonoOffWhite
import com.example.ui.theme.MonoWhite
import com.example.ui.theme.NagdaGradients
import com.example.ui.theme.PremiumGold

/**
 * Custom Nagda Egypt brand emblem:
 * Obsidian rounded square with subtle depth sheen, centered bold white Arabic letter "ن",
 * plus an emergency crimson (#E53935) badge with a crisp white "+" on the top-left corner.
 */
@Composable
fun NagdaLogo(
    size: Dp = 88.dp,
    goldRim: Boolean = false,
    badgeBorderColor: Color = MonoOffWhite,
    modifier: Modifier = Modifier
) {
    // Force LTR inside the logo container so the red "+" badge always stays on the physical top-left corner
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        val outerPad = (size * 0.14f).coerceAtLeast(4.dp)
        Box(
            modifier = modifier
                .size(size + outerPad)
                .semantics { contentDescription = "شعار نجدة مصر" },
            contentAlignment = Alignment.Center
        ) {
            val shape = RoundedCornerShape(size * 0.24f)
            Box(
                modifier = Modifier
                    .size(size)
                    .clip(shape)
                    .background(if (goldRim) NagdaGradients.ObsidianGoldCard else NagdaGradients.ObsidianSurface)
                    .border(
                        width = if (goldRim) (size * 0.025f).coerceAtLeast(1.dp) else 0.dp,
                        color = if (goldRim) PremiumGold.copy(alpha = 0.72f) else Color.Transparent,
                        shape = shape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "ن",
                    fontFamily = CairoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = (size.value * 0.54f).sp,
                    color = MonoWhite
                )
            }

            // Red emergency badge (+) on top-left corner with crisp separator border
            val badgeSize = size * 0.36f
            val badgeShape = RoundedCornerShape(badgeSize * 0.28f)
            val borderW = (size * 0.03f).coerceIn(1.2.dp, 2.5.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (size * 0.01f), y = 0.dp)
                    .size(badgeSize)
                    .clip(badgeShape)
                    .background(EmergencyRed)
                    .border(
                        width = borderW,
                        color = badgeBorderColor,
                        shape = badgeShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(badgeSize * 0.52f)) {
                    val stroke = this.size.minDimension * 0.26f
                    val center = this.size.width / 2f
                    val pad = this.size.width * 0.08f
                    drawLine(
                        color = MonoWhite,
                        start = Offset(center, pad),
                        end = Offset(center, this.size.height - pad),
                        strokeWidth = stroke
                    )
                    drawLine(
                        color = MonoWhite,
                        start = Offset(pad, center),
                        end = Offset(this.size.width - pad, center),
                        strokeWidth = stroke
                    )
                }
            }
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
