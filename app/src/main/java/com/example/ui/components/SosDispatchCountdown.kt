package com.example.ui.components

import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.DiagnosisToolkit
import com.example.core.TechnicianPrepBrief
import com.example.data.AppConfigStore
import com.example.data.NagdaRepository
import com.example.data.SosRequest
import com.example.data.TechCandidate
import com.example.ui.theme.EmergencyRed
import com.example.ui.theme.EmergencyRedSoft
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoCharcoal
import com.example.ui.theme.MonoWhite
import com.example.ui.theme.PremiumGold
import com.example.ui.theme.PremiumGoldDark
import com.example.ui.theme.PremiumGoldSoft
import com.example.ui.theme.RouteEmerald
import com.example.ui.theme.RouteEmeraldDark
import com.example.ui.theme.RouteEmeraldSoft
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * Reusable real Android TextToSpeech controller configured for Arabic (Egypt fallback to Arabic).
 */
@Composable
fun rememberArabicTtsSpeaker(): (String) -> Unit {
    val context = LocalContext.current
    var ready by remember { mutableStateOf(false) }
    val tts = remember(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val eg = Locale("ar", "EG")
                val res = instance?.setLanguage(eg)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    instance?.setLanguage(Locale("ar"))
                }
                instance?.setSpeechRate(0.95f)
                ready = true
            }
        }
        instance
    }
    DisposableEffect(tts) {
        onDispose {
            tts?.stop()
            tts?.shutdown()
        }
    }
    return remember(tts, ready) {
        { text: String ->
            if (ready) {
                tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "nagda_fault_${System.currentTimeMillis()}")
            }
        }
    }
}

@Composable
fun FaultVoiceReadoutButton(
    ticket: SosRequest,
    modifier: Modifier = Modifier
) {
    val speak = rememberArabicTtsSpeaker()
    val readoutText = remember(ticket.id, ticket.faultCategory, ticket.vehicleLabel, ticket.district, ticket.dispatchFeeEgp) {
        buildString {
            append("طلب إنقاذ جديد قريب منك. ")
            append("نوع العطل: ${ticket.faultCategory}. ")
            append("السيارة: ${ticket.vehicleLabel}. ")
            append("الموقع: ${ticket.district}، ${ticket.landmark}. ")
            if (ticket.descriptionText.isNotBlank()) {
                append("وصف العميل: ${ticket.descriptionText}. ")
            }
            append("العربون المضمون: ${ticket.dispatchFeeEgp} جنيه مصري يُفك فور الوصول.")
        }
    }
    Surface(
        color = MonoBlack,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, PremiumGold.copy(alpha = 0.55f)),
        onClick = { speak(readoutText) },
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("tts_read_fault_button")
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = PremiumGold, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = "اضغط لسماع تفاصيل العطل بصوت واضح",
                style = MaterialTheme.typography.titleSmall,
                color = MonoWhite,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Rounded.VolumeUp, contentDescription = "تشغيل القراءة الصوتية", tint = MonoWhite, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun CircularCountdownRing(
    remainingSeconds: Int,
    totalSeconds: Int,
    subtitle: String,
    ringSize: Dp = 152.dp,
    modifier: Modifier = Modifier
) {
    val safeTotal = totalSeconds.coerceAtLeast(1)
    val fraction = (remainingSeconds.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(durationMillis = 350),
        label = "countdownSweep"
    )
    val isUrgent = remainingSeconds <= 10
    val activeColor = if (isUrgent) EmergencyRed else MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.outlineVariant

    Box(
        modifier = modifier.size(ringSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 10.dp.toPx()
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawArc(
                color = activeColor,
                startAngle = -90f,
                sweepAngle = animatedFraction * 360f,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "00:${remainingSeconds.toString().padStart(2, '0')}",
                style = MaterialTheme.typography.headlineLarge,
                color = if (isUrgent) EmergencyRed else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.testTag("dispatch_countdown_digits")
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Full diagnosis brief shared between the customer search countdown screen
 * and the technician acceptance screen so both sides see the exact fault,
 * required tools, and suggested spare parts before dispatch confirmation.
 */
@Composable
fun DiagnosisPrepBriefCard(
    ticket: SosRequest,
    brief: TechnicianPrepBrief = remember(ticket) { DiagnosisToolkit.buildPrepBrief(ticket) },
    headerTitle: String = "التشخيص الكامل المرسل للفني",
    onOpenMapClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DirectionsCar,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = headerTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    color = if (brief.urgencyLabel.contains("عاجل")) EmergencyRed else MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(50.dp)
                ) {
                    Text(
                        text = brief.urgencyLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Vehicle, Fault & Location Summary
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = brief.faultHeadline,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "التخصص المطلوب: ${brief.recommendedSpecialist} • التكلفة المتوقعة: ${brief.estimatedCostRangeEgp}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${ticket.district} — ${ticket.landmark}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (onOpenMapClick != null) {
                        OutlinedButton(
                            onClick = onOpenMapClick,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("brief_open_map_button")
                        ) {
                            Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("فتح موقع العميل على خرائط Google")
                        }
                    }
                }
            }

            // Customer full description
            if (ticket.descriptionText.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "وصف العطل من العميل:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = ticket.descriptionText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // AI Diagnosis summary
            if (!ticket.aiDiagnosis.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "نتيجة التشخيص الذكي:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = ticket.aiDiagnosis,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            // Attached media / OBD2 pills
            if (!ticket.obdCodes.isNullOrBlank() || !ticket.mediaSummary.isNullOrBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ticket.obdCodes?.let { codes ->
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(50.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
                                Text(
                                    text = "OBD2: ${codes.take(18)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    ticket.mediaSummary?.let { media ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(50.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.PhotoCamera, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(14.dp))
                                Text(
                                    text = "مرفق: $media",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Required Tools Section
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Handyman,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "الأدوات المطلوبة من الفني:",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                brief.requiredTools.forEach { tool ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onSurface)
                        )
                        Text(
                            text = tool,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Suggested Spare Parts Section
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "قطع الغيار المحتمل إحضارها:",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    brief.suggestedSpareParts.forEach { part ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onSurfaceVariant)
                            )
                            Text(
                                text = part,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Safety Tip
            brief.safetyNote?.let { tip ->
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "تنبيه السلامة: $tip",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Map-backed Customer Searching & 45s Countdown screen matching reference Image 5.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomerSearchCountdownScreen(
    ticket: SosRequest,
    onSelectTechnician: (TechCandidate) -> Unit,
    onCancelSearch: () -> Unit,
    onMinimizeToHome: () -> Unit
) {
    val context = LocalContext.current
    val controlConfig by remember(context) { AppConfigStore(context) }.config.collectAsStateWithLifecycle()
    val brief = remember(ticket) { DiagnosisToolkit.buildPrepBrief(ticket) }
    val totalSeconds = controlConfig.responseWindowSeconds.coerceIn(15, 120)
    var remainingSeconds by remember(ticket.id, totalSeconds) { mutableIntStateOf(totalSeconds) }
    val candidates = remember(ticket.district, ticket.faultCategory) {
        NagdaRepository.matchTechniciansFor(ticket.district, ticket.faultCategory)
    }

    BackHandler { onMinimizeToHome() }

    LaunchedEffect(ticket.id) {
        while (remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds--
        }
        candidates.firstOrNull()?.let { onSelectTechnician(it) }
    }

    val shortTicketCode = "#SOS-${ticket.id.takeLast(3).uppercase()}"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("customer_countdown_full_screen")
    ) {
        // Full stylized Cairo map backdrop (Image 5)
        CairoStreetMapCanvas(
            modifier = Modifier.fillMaxSize(),
            showRoute = false
        )

        // Floating Top Bar: Cancel | Pulsing Status | Ticket ID
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                shape = RoundedCornerShape(50.dp),
                shadowElevation = 4.dp,
                onClick = onCancelSearch,
                modifier = Modifier.testTag("cancel_search_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = EmergencyRed, modifier = Modifier.size(16.dp))
                    Text("إلغاء الطلب", style = MaterialTheme.typography.labelMedium, color = EmergencyRed, fontWeight = FontWeight.Bold)
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                shape = RoundedCornerShape(50.dp),
                shadowElevation = 4.dp,
                modifier = Modifier.padding(horizontal = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(EmergencyRed)
                    )
                    Text(
                        text = "جاري توجيه البلاغ لأقرب فني...",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                shape = RoundedCornerShape(50.dp),
                shadowElevation = 4.dp
            ) {
                Text(
                    text = shortTicketCode,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                )
            }
        }

        // Floating Nearby Technician Pins on Map (Image 5)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .align(Alignment.TopCenter)
                .padding(top = 72.dp, start = 16.dp, end = 16.dp)
        ) {
            // Tech Pin 1 (Top Left)
            FloatingTechMapPin(
                label = "فني طوارئ • 8 دق",
                subLabel = "3.1 كم",
                icon = Icons.Rounded.TwoWheeler,
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 18.dp, end = 10.dp)
            )
            // Tech Pin 2 (Mid Right)
            FloatingTechMapPin(
                label = "فني ميكانيكا • 3 دق",
                subLabel = "1.2 كم",
                icon = Icons.Rounded.Build,
                modifier = Modifier.align(Alignment.CenterStart).padding(bottom = 36.dp)
            )
            // Center Customer Pin with Pulsing Red Halo
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.align(Alignment.Center)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(50.dp),
                    shadowElevation = 4.dp
                ) {
                    Text(
                        text = "موقعك الحالي",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(EmergencyRed.copy(alpha = 0.20f)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(EmergencyRed),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.DirectionsCar, contentDescription = null, tint = MonoWhite, modifier = Modifier.size(18.dp))
                    }
                }
            }
            // Tech Pin 3 (Bottom Left)
            FloatingTechMapPin(
                label = "ونش إنقاذ • 6 دق",
                subLabel = "2.4 كم",
                icon = Icons.Rounded.LocalShipping,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 6.dp, bottom = 12.dp)
            )
        }

        // Bottom Rounded White Countdown Sheet (Image 5)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Sheet Drag Handle
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(42.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50.dp))
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )

                // Countdown Ring + Waiting Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier.size(84.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val frac = (remainingSeconds.toFloat() / totalSeconds.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawArc(
                                color = EmergencyRedSoft,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = EmergencyRed,
                                startAngle = -90f,
                                sweepAngle = frac * 360f,
                                useCenter = false,
                                style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "00:${remainingSeconds.toString().padStart(2, '0')}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MonoBlack,
                                modifier = Modifier.testTag("dispatch_countdown_digits")
                            )
                            Text("ثانية", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "في انتظار قبول الفني للتشخيص",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "مهلة الرد المحددة من لوحة التحكم • ${ticket.district}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Compact Diagnosis Pills Card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FlowRow(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(color = MonoBlack, shape = RoundedCornerShape(50.dp)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Build, contentDescription = null, tint = MonoWhite, modifier = Modifier.size(13.dp))
                                Text(ticket.faultCategory, style = MaterialTheme.typography.labelSmall, color = MonoWhite, fontWeight = FontWeight.Bold)
                            }
                        }
                        Surface(color = EmergencyRedSoft, shape = RoundedCornerShape(50.dp), border = BorderStroke(1.dp, EmergencyRed.copy(alpha = 0.35f))) {
                            Text(
                                text = brief.urgencyLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = EmergencyRed,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(50.dp)) {
                            Text(
                                text = ticket.vehicleLabel.take(26),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // Quick Select Closest Matched Tech (after 3s or direct)
                candidates.firstOrNull()?.let { top ->
                    Button(
                        onClick = { onSelectTechnician(top) },
                        colors = ButtonDefaults.buttonColors(containerColor = MonoBlack, contentColor = MonoWhite),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pick_tech_${top.id}")
                    ) {
                        Icon(Icons.Rounded.TwoWheeler, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تأكيد أقرب فني متاح: ${top.name} (${top.etaMinutes} دق)", fontWeight = FontWeight.Bold)
                    }
                }

                // Warm Gold Security Strip (Image 5)
                Surface(
                    color = PremiumGoldSoft,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, PremiumGold.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = PremiumGoldDark, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "بلاغك مراقب ومؤمن مباشرة من غرفة عمليات نجدة مصر",
                            style = MaterialTheme.typography.labelSmall,
                            color = PremiumGoldDark,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                OutlinedButton(
                    onClick = onMinimizeToHome,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("minimize_countdown_button")
                ) {
                    Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("العودة للشاشة الرئيسية / المتابعة بالخلفية", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun FloatingTechMapPin(
    label: String,
    subLabel: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shape = RoundedCornerShape(14.dp),
        shadowElevation = 4.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(PremiumGoldSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = PremiumGoldDark, modifier = Modifier.size(15.dp))
            }
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text(subLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
            }
        }
    }
}

/**
 * Dramatic Urgent Incoming SOS Dispatch Screen for Technicians matching reference Image 6.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TechnicianResponseCountdownScreen(
    ticket: SosRequest,
    onAccept: (SosRequest) -> Unit,
    onDecline: (SosRequest) -> Unit,
    onOpenMap: (SosRequest) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val controlConfig by remember(context) { AppConfigStore(context) }.config.collectAsStateWithLifecycle()
    val brief = remember(ticket) { DiagnosisToolkit.buildPrepBrief(ticket) }
    val totalSeconds = controlConfig.responseWindowSeconds.coerceIn(15, 120)
    var remainingSeconds by remember(ticket.id, totalSeconds) { mutableIntStateOf(totalSeconds) }

    BackHandler { onDismiss() }

    LaunchedEffect(ticket.id) {
        while (remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds--
        }
        onDecline(ticket)
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .testTag("technician_response_countdown_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Dark Matte-Black + Crimson Border Urgent Header Card (Image 6)
                Surface(
                    color = MonoBlack,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.5.dp, EmergencyRed.copy(alpha = 0.85f)),
                    shadowElevation = 10.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                color = EmergencyRed.copy(alpha = 0.20f),
                                shape = RoundedCornerShape(50.dp),
                                border = BorderStroke(1.dp, EmergencyRed)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = EmergencyRed, modifier = Modifier.size(15.dp))
                                    Text(
                                        text = "طلب استغاثة عاجل جديد!",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MonoWhite,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                            Text(
                                text = "الموقع: يبعد ~2 كم • الوصول خلال ${ticket.slaDeadlineMinutes} دقائق",
                                style = MaterialTheme.typography.bodySmall,
                                color = MonoWhite.copy(alpha = 0.86f)
                            )
                            Surface(
                                color = MonoCharcoal,
                                shape = RoundedCornerShape(50.dp)
                            ) {
                                Text(
                                    text = "محدد من لوحة التحكم • ${ticket.district}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MonoWhite.copy(alpha = 0.72f),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(Modifier.width(10.dp))

                        Box(
                            modifier = Modifier.size(86.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val frac = (remainingSeconds.toFloat() / totalSeconds.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawArc(
                                    color = MonoCharcoal,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = EmergencyRed,
                                    startAngle = -90f,
                                    sweepAngle = frac * 360f,
                                    useCenter = false,
                                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "00:${remainingSeconds.toString().padStart(2, '0')}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MonoWhite,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.testTag("dispatch_countdown_digits")
                                )
                                Text("ثانية", style = MaterialTheme.typography.labelSmall, color = MonoWhite.copy(alpha = 0.7f))
                            }
                        }
                    }
                }

                // Full Customer Diagnosis Card (Image 6)
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                text = "التشخيص الكامل للمشكلة (من العميل)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.DirectionsCar, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(
                                    text = ticket.vehicleLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = ticket.faultCategory,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                color = MonoBlack,
                                shape = RoundedCornerShape(50.dp),
                                border = BorderStroke(1.dp, PremiumGold)
                            ) {
                                Text(
                                    text = ticket.faultCategory,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PremiumGold,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Surface(color = EmergencyRed, shape = RoundedCornerShape(50.dp)) {
                                Text(
                                    text = brief.urgencyLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MonoWhite,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        if (ticket.descriptionText.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "«${ticket.descriptionText}»",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        if (!ticket.mediaSummary.isNullOrBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("مرفقات العميل: ${ticket.mediaSummary}", style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        // Guaranteed Escrow Emerald Pill (Image 2 style)
                        Surface(
                            color = RouteEmeraldSoft,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, RouteEmerald.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "💰 عربون مضمون: ${ticket.dispatchFeeEgp} ج.م (يُفك فور الوصول)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = RouteEmeraldDark,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }

                        // Real Arabic TextToSpeech Readout Button (Image 2)
                        FaultVoiceReadoutButton(ticket = ticket)
                    }
                }

                // Floating Location & Guaranteed Deposit Card (Image 6)
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = PremiumGoldSoft,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, PremiumGold.copy(alpha = 0.55f))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "العربون المضمون",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PremiumGoldDark
                                )
                                Text(
                                    text = "${ticket.dispatchFeeEgp} ج.م",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PremiumGoldDark,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "✓ تم حجز المبلغ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RouteEmeraldDark,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("العنوان:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = "${ticket.district} / ${ticket.landmark}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(12.dp))
                        ) {
                            CairoStreetMapCanvas(showRoute = true, routeProgress = 0.45f)
                            IconButton(
                                onClick = { onOpenMap(ticket) },
                                modifier = Modifier.align(Alignment.Center)
                            ) {
                                Icon(Icons.Rounded.Map, contentDescription = "فتح الخريطة", tint = MonoBlack, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                // Expandable full tools & spare parts brief
                DiagnosisPrepBriefCard(
                    ticket = ticket,
                    brief = brief,
                    headerTitle = "الأدوات وقطع الغيار المقترحة",
                    onOpenMapClick = { onOpenMap(ticket) }
                )
            }

            // Sticky Accept / Decline Bottom Bar (Image 6)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onAccept(ticket) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RouteEmerald,
                                contentColor = MonoWhite
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1.75f)
                                .height(58.dp)
                                .testTag("tech_accept_sos_button")
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = MonoWhite, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(6.dp))
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "قبول الطلب والانطلاق",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "اضغط للقبول والتحرك فوراً",
                                    fontSize = 10.sp,
                                    color = MonoWhite.copy(alpha = 0.88f)
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { onDecline(ticket) },
                            border = BorderStroke(1.5.dp, EmergencyRed.copy(alpha = 0.75f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(0.95f)
                                .height(58.dp)
                                .testTag("tech_decline_sos_button")
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, tint = EmergencyRed, modifier = Modifier.size(18.dp))
                                    Text("رفض", color = EmergencyRed, fontWeight = FontWeight.ExtraBold)
                                }
                                Text("تخطي الطلب", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                        Text(
                            text = "الطلب مراقب ومؤمن من غرفة عمليات نجدة مصر",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
