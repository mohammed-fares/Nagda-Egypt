package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ChatMessage
import com.example.data.RadarPin
import com.example.data.RadarPinKind
import com.example.ui.theme.EmergencyRed
import com.example.ui.theme.IncidentCrimson
import com.example.ui.theme.MapWaterLight
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.NagdaGradients
import com.example.ui.theme.NagdaNavy
import com.example.ui.theme.NagdaNavyLight
import com.example.ui.theme.OasisEmerald
import com.example.ui.theme.PremiumGold
import com.example.ui.theme.RescueAmber
import com.example.ui.theme.RouteEmerald
import com.example.ui.theme.TransitBlue
import kotlinx.coroutines.delay

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(50.dp),
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun LiveCairoRadarCanvas(
    pins: List<RadarPin>,
    selectedPinId: String?,
    onSelectPin: (RadarPin) -> Unit,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "radarPulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(NagdaGradients.ObsidianGoldCard)
            .border(1.2.dp, PremiumGold.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Subtle radar grid
            val gridColor = Color.White.copy(alpha = 0.08f)
            for (i in 1..4) {
                drawLine(gridColor, Offset(w * i / 5f, 0f), Offset(w * i / 5f, h), strokeWidth = 1f)
                drawLine(gridColor, Offset(0f, h * i / 5f), Offset(w, h * i / 5f), strokeWidth = 1f)
            }

            // Nile River curve rendered in soft Cairo Nile blue
            val nilePath = Path().apply {
                moveTo(w * 0.45f, 0f)
                cubicTo(w * 0.40f, h * 0.30f, w * 0.48f, h * 0.55f, w * 0.41f, h)
            }
            drawPath(nilePath, color = MapWaterLight.copy(alpha = 0.42f), style = Stroke(width = 16f))

            // Ring Road loop outline in warm gold mist
            drawOval(
                color = PremiumGold.copy(alpha = 0.38f),
                topLeft = Offset(w * 0.12f, h * 0.14f),
                size = androidx.compose.ui.geometry.Size(w * 0.76f, h * 0.72f),
                style = Stroke(
                    width = 2.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                )
            )

            // Emerald radar sweep ring
            drawCircle(
                color = RouteEmerald.copy(alpha = (1f - pulse) * 0.42f),
                radius = pulse * (w.coerceAtMost(h) * 0.55f),
                center = Offset(w * 0.5f, h * 0.48f),
                style = Stroke(width = 2.5f)
            )

            // Semantic Pins matching Operations Room Dashboard
            pins.forEach { pin ->
                val cx = w * pin.x
                val cy = h * pin.y
                val pinColor = when (pin.kind) {
                    RadarPinKind.AVAILABLE_TECH -> RouteEmerald
                    RadarPinKind.ACTIVE_JOB -> PremiumGold
                    RadarPinKind.DELAYED_ALERT -> EmergencyRed
                    RadarPinKind.PARTNER_WORKSHOP -> Color(0xFF93C5FD)
                }
                if (pin.kind == RadarPinKind.DELAYED_ALERT || pin.id == selectedPinId) {
                    drawCircle(
                        color = pinColor.copy(alpha = (1f - pulse) * 0.65f),
                        radius = 12f + pulse * 26f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.8f)
                    )
                }
                drawCircle(color = pinColor, radius = if (pin.id == selectedPinId) 12f else 9f, center = Offset(cx, cy))
                drawCircle(color = Color.White, radius = 3.2f, center = Offset(cx, cy))
            }
        }

        // Invisible accessible hit targets for pins
        pins.forEach { pin ->
            androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .padding(
                            start = (maxWidth * pin.x - 24.dp).coerceAtLeast(0.dp),
                            top = (maxHeight * pin.y - 24.dp).coerceAtLeast(0.dp)
                        )
                        .size(48.dp)
                        .clickable { onSelectPin(pin) }
                        .testTag("radar_pin_${pin.id}")
                )
            }
        }

        // Semantic Legend overlay
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
                .border(1.dp, PremiumGold.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                .padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(RouteEmerald, "متاح")
            LegendDot(PremiumGold, "جاري")
            LegendDot(EmergencyRed, "عاجل")
            LegendDot(Color(0xFF93C5FD), "ورشة")
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = Color.White)
    }
}

@Composable
fun LiveRouteTrackingCanvas(
    districtName: String,
    etaMinutes: Int,
    statusArrived: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "scooterTrack")
    val progress by transition.animateFloat(
        initialValue = if (statusArrived) 0.95f else 0.25f,
        targetValue = if (statusArrived) 0.98f else 0.78f,
        animationSpec = infiniteRepeatable(
            animation = tween(3600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "progress"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(120.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(NagdaGradients.ObsidianGoldCard)
            .border(1.dp, PremiumGold.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .padding(12.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val start = Offset(size.width * 0.14f, size.height * 0.58f)
            val end = Offset(size.width * 0.86f, size.height * 0.42f)
            val current = Offset(
                x = start.x + (end.x - start.x) * progress,
                y = start.y + (end.y - start.y) * progress
            )

            // Dashed full route
            drawLine(
                color = Color.White.copy(alpha = 0.28f),
                start = start,
                end = end,
                strokeWidth = 6f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
            )
            // Covered emerald route
            drawLine(color = RouteEmerald, start = start, end = current, strokeWidth = 7f)

            // Customer car marker
            drawCircle(color = RouteEmerald.copy(alpha = 0.28f), radius = 20f, center = end)
            drawCircle(color = RouteEmerald, radius = 11f, center = end)
            drawCircle(color = Color.White, radius = 4.5f, center = end)

            // Scooter tech marker in glowing gold
            drawCircle(color = PremiumGold.copy(alpha = 0.32f), radius = 22f, center = current)
            drawCircle(color = PremiumGold, radius = 11f, center = current)
            drawCircle(color = MonoBlack, radius = 4f, center = current)
        }

        Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            StatusPill(
                text = "📍 $districtName",
                containerColor = Color.White.copy(alpha = 0.14f),
                contentColor = Color.White
            )
            StatusPill(
                text = if (statusArrived) "وصل الفني ✓" else "الوصول خلال $etaMinutes دق",
                containerColor = if (statusArrived) RouteEmerald else PremiumGold,
                contentColor = if (statusArrived) Color.White else MonoBlack
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaskedCallSheet(
    title: String,
    maskedNumber: String,
    onDismiss: () -> Unit,
    onEscalateOps: () -> Unit
) {
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var conferenceEnabled by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (elapsedSeconds < 25) {
            delay(1000L)
            elapsedSeconds++
        }
    }

    val autoForwarded = elapsedSeconds >= 20

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = if (autoForwarded) IncidentCrimson else OasisEmerald,
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (autoForwarded) Icons.Rounded.SupportAgent else Icons.Rounded.Call,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            Text(text = title, style = MaterialTheme.typography.titleLarge)
            Text(
                text = "رقم مقنّع للحماية: $maskedNumber",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                color = if (autoForwarded) IncidentCrimson.copy(alpha = 0.12f) else TransitBlue.copy(alpha = 0.1f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = when {
                            conferenceEnabled -> "مكالمة ثلاثية نشطة: العميل + الصنايعي + غرفة العمليات"
                            autoForwarded -> "لم يرد الصنايعي خلال 20 ثانية — تم تحويل المكالمة تلقائياً لغرفة عمليات نجدة إيجيبت!"
                            else -> "جاري الاتصال السحابي المسجّل... (${elapsedSeconds}ث / تحويل آلي عند 20ث)"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (autoForwarded) IncidentCrimson else MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { conferenceEnabled = true; onEscalateOps() },
                    colors = ButtonDefaults.buttonColors(containerColor = NagdaNavy),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("three_way_call_button")
                ) {
                    Icon(Icons.Rounded.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("مكالمة ثلاثية")
                }
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = IncidentCrimson),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("end_call_button")
                ) {
                    Icon(Icons.Rounded.CallEnd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("إنهاء")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

