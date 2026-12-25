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

/**
 * Custom Nagda Egypt brand emblem:
 * Matte-black rounded square (#111111) with centered bold white Arabic letter "ن",
 * plus an emergency red (#E53935) badge with a white "+" on the physical top-left corner.
 */
@Composable
fun NagdaLogo(
    size: Dp = 88.dp,
    modifier: Modifier = Modifier
) {
    // Force LTR inside the logo container so the red "+" badge always stays on the physical top-left corner
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .size(size + 14.dp)
                .semantics { contentDescription = "شعار نجدة مصر" },
            contentAlignment = Alignment.Center
        ) {
            // Main matte black rounded square with bold white "ن"
            Box(
                modifier = Modifier
                    .size(size)
                    .clip(RoundedCornerShape(size * 0.24f))
                    .background(MonoBlack),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "ن",
                    fontFamily = CairoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = (size.value * 0.56f).sp,
                    color = MonoWhite
                )
            }

            // Red emergency badge (+) on top-left corner with clean white separator border
            val badgeSize = size * 0.36f
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = 2.dp, y = 0.dp)
                    .size(badgeSize)
                    .clip(RoundedCornerShape(badgeSize * 0.28f))
                    .background(EmergencyRed)
                    .border(
                        width = 2.5.dp,
                        color = MonoOffWhite,
                        shape = RoundedCornerShape(badgeSize * 0.28f)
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
