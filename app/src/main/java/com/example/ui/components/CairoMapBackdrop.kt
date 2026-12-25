package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.EmergencyRed
import com.example.ui.theme.EmergencyRedDark
import com.example.ui.theme.MapBgDark
import com.example.ui.theme.MapBgLight
import com.example.ui.theme.MapParkDark
import com.example.ui.theme.MapParkLight
import com.example.ui.theme.MapRoadDark
import com.example.ui.theme.MapRoadLight
import com.example.ui.theme.MapWaterDark
import com.example.ui.theme.MapWaterLight
import com.example.ui.theme.MonoWhite
import kotlinx.coroutines.delay

/**
 * Clean, lightweight stylized Cairo/Nile street map canvas used behind the
 * SOS button, searching dispatch radar, and live route tracking view.
 */
@Composable
fun CairoStreetMapCanvas(
    modifier: Modifier = Modifier,
    showRoute: Boolean = false,
    routeProgress: Float = 0.55f,
    routeColor: Color = Color(0xFF10B981),
    subtleAlpha: Float = 1f
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val bgColor = if (isDark) MapBgDark else MapBgLight
    val waterColor = if (isDark) MapWaterDark else MapWaterLight
    val parkColor = if (isDark) MapParkDark else MapParkLight
    val roadMajor = if (isDark) MapRoadDark else MapRoadLight
    val roadMinor = if (isDark) Color(0xFF1D1E22) else Color(0xFFE7EAEE)

    Canvas(modifier = modifier.background(bgColor.copy(alpha = subtleAlpha))) {
        val w = size.width
        val h = size.height

        // Subtle green park patches
        drawRoundRect(
            color = parkColor.copy(alpha = subtleAlpha),
            topLeft = Offset(w * 0.08f, h * 0.14f),
            size = Size(w * 0.22f, h * 0.14f),
            cornerRadius = CornerRadius(18f, 18f)
        )
        drawRoundRect(
            color = parkColor.copy(alpha = subtleAlpha),
            topLeft = Offset(w * 0.68f, h * 0.60f),
            size = Size(w * 0.24f, h * 0.16f),
            cornerRadius = CornerRadius(20f, 20f)
        )
        drawRoundRect(
            color = parkColor.copy(alpha = subtleAlpha),
            topLeft = Offset(w * 0.14f, h * 0.66f),
            size = Size(w * 0.18f, h * 0.12f),
            cornerRadius = CornerRadius(16f, 16f)
        )

        // Nile River curving vertically slightly left-of-center
        val nilePath = Path().apply {
            moveTo(w * 0.40f, -20f)
            cubicTo(w * 0.34f, h * 0.24f, w * 0.44f, h * 0.50f, w * 0.35f, h * 0.78f)
            cubicTo(w * 0.31f, h * 0.90f, w * 0.36f, h * 1.02f, w * 0.34f, h + 20f)
        }
        drawPath(
            path = nilePath,
            color = waterColor.copy(alpha = subtleAlpha),
            style = Stroke(width = w * 0.075f, cap = StrokeCap.Round)
        )

        // Minor street grid
        val cols = 9
        val rows = 10
        for (i in 1 until cols) {
            val x = w * (i.toFloat() / cols)
            drawLine(
                color = roadMinor.copy(alpha = subtleAlpha),
                start = Offset(x, 0f),
                end = Offset(x + (if (i % 2 == 0) 24f else -18f), h),
                strokeWidth = 3f
            )
        }
        for (j in 1 until rows) {
            val y = h * (j.toFloat() / rows)
            drawLine(
                color = roadMinor.copy(alpha = subtleAlpha),
                start = Offset(0f, y),
                end = Offset(w, y + (if (j % 2 == 0) -14f else 22f)),
                strokeWidth = 3f
            )
        }

        // Major arterial roads & bridges across the Nile
        val majors = listOf(
            Offset(0f, h * 0.26f) to Offset(w, h * 0.21f),
            Offset(0f, h * 0.52f) to Offset(w, h * 0.48f),
            Offset(0f, h * 0.78f) to Offset(w, h * 0.72f),
            Offset(w * 0.16f, 0f) to Offset(w * 0.24f, h),
            Offset(w * 0.62f, 0f) to Offset(w * 0.54f, h),
            Offset(w * 0.80f, 0f) to Offset(w * 0.86f, h)
        )
        majors.forEach { (start, end) ->
            drawLine(
                color = roadMajor.copy(alpha = subtleAlpha),
                start = start,
                end = end,
                strokeWidth = 9.5f,
                cap = StrokeCap.Round
            )
        }

        // Optional live emerald route line (Image 2 style)
        if (showRoute) {
            val routePath = Path().apply {
                moveTo(w * 0.34f, h * 0.72f)
                lineTo(w * 0.39f, h * 0.54f)
                lineTo(w * 0.52f, h * 0.46f)
                lineTo(w * 0.62f, h * 0.30f)
                lineTo(w * 0.72f, h * 0.34f)
            }
            drawPath(
                path = routePath,
                color = routeColor.copy(alpha = 0.26f),
                style = Stroke(width = 16f, cap = StrokeCap.Round)
            )
            drawPath(
                path = routePath,
                color = routeColor,
                style = Stroke(width = 7.5f, cap = StrokeCap.Round)
            )

            // Route progress marker dot along bridge/corridor
            val markerX = w * (0.34f + (0.38f * routeProgress.coerceIn(0f, 1f)))
            val markerY = h * (0.72f - (0.38f * routeProgress.coerceIn(0f, 1f)))
            drawCircle(color = Color.White, radius = 14f, center = Offset(markerX, markerY))
            drawCircle(color = routeColor, radius = 9f, center = Offset(markerX, markerY))
        }
    }
}

/**
 * Giant concentric glowing red SOS button matching reference Images 1 & 4.
 * Supports real 3-second hold-to-activate with animated progress arc, while a
 * quick tap also opens the Smart Diagnosis step smoothly so users are never stuck.
 */
@Composable
fun HoldToSosButton(
    onTriggerSos: () -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 186.dp,
    holdDurationMillis: Long = 3000L
) {
    val haptic = LocalHapticFeedback.current
    var isHolding by remember { mutableStateOf(false) }
    var holdProgress by remember { mutableFloatStateOf(0f) }

    val infinite = rememberInfiniteTransition(label = "sosPulse")
    val pulseScale by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )
    val outerGlowAlpha by infinite.animateFloat(
        initialValue = 0.14f,
        targetValue = 0.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowAlpha"
    )

    LaunchedEffect(isHolding) {
        if (isHolding) {
            val stepMs = 40L
            var elapsed = 0L
            while (isHolding && elapsed < holdDurationMillis) {
                delay(stepMs)
                elapsed += stepMs
                holdProgress = (elapsed.toFloat() / holdDurationMillis.toFloat()).coerceIn(0f, 1f)
            }
            if (isHolding && holdProgress >= 1f) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                isHolding = false
                holdProgress = 0f
                onTriggerSos()
            }
        } else {
            holdProgress = 0f
        }
    }

    val smoothProgress by animateFloatAsState(
        targetValue = holdProgress,
        animationSpec = tween(60),
        label = "holdArc"
    )

    val outerContainerSize = buttonSize + 68.dp

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(outerContainerSize)
            .testTag("sos_hold_button")
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isHolding = true
                        val released = tryAwaitRelease()
                        isHolding = false
                        if (released && holdProgress < 1f) {
                            // Allow instant tap to open Smart Diagnosis as a fast fallback too
                            onTriggerSos()
                        }
                    }
                )
            }
    ) {
        // Concentric glowing rings
        Box(
            modifier = Modifier
                .size(outerContainerSize)
                .scale(pulseScale)
                .clip(CircleShape)
                .background(EmergencyRed.copy(alpha = outerGlowAlpha * 0.55f))
        )
        Box(
            modifier = Modifier
                .size(buttonSize + 36.dp)
                .scale(1f + (pulseScale - 1f) * 0.6f)
                .clip(CircleShape)
                .background(EmergencyRed.copy(alpha = outerGlowAlpha * 1.15f))
        )

        // Real hold progress arc track
        Canvas(modifier = Modifier.size(buttonSize + 22.dp)) {
            drawArc(
                color = EmergencyRed.copy(alpha = 0.25f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
            )
            if (smoothProgress > 0.01f) {
                drawArc(
                    color = EmergencyRed,
                    startAngle = -90f,
                    sweepAngle = smoothProgress * 360f,
                    useCenter = false,
                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        // Matte Crimson 3D Sphere Center
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(buttonSize)
                .shadow(16.dp, CircleShape, ambientColor = EmergencyRed, spotColor = EmergencyRed)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFEF5350),
                            EmergencyRed,
                            EmergencyRedDark
                        )
                    )
                )
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                Text(
                    text = "SOS",
                    fontSize = 42.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MonoWhite,
                    letterSpacing = 2.sp
                )
                Text(
                    text = "استغاثة عاجلة",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MonoWhite
                )
                Text(
                    text = if (isHolding) "جاري الإرسال..." else "اضغط مطولاً لمدة 3 ثوانٍ",
                    style = MaterialTheme.typography.labelSmall,
                    color = MonoWhite.copy(alpha = 0.90f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp)
                )
                if (isHolding) {
                    CircularProgressIndicator(
                        progress = { smoothProgress },
                        color = MonoWhite,
                        trackColor = MonoWhite.copy(alpha = 0.28f),
                        strokeWidth = 3.dp,
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .size(22.dp)
                    )
                }
            }
        }
    }
}
