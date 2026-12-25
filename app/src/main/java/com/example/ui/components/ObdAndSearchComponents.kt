package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.BilingualInput
import com.example.core.ObdBluetoothHelper
import com.example.core.ObdPairedDevice
import com.example.core.ObdScanResult
import com.example.data.NagdaRepository
import com.example.data.SosRequest
import com.example.data.TechCandidate
import com.example.ui.theme.IncidentCrimson
import com.example.ui.theme.NagdaNavy
import com.example.ui.theme.NagdaNavyLight
import com.example.ui.theme.OasisEmerald
import com.example.ui.theme.RescueAmber
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun UberStyleSearchingCard(
    ticket: SosRequest,
    onSelectTechnician: (TechCandidate) -> Unit,
    onCancelSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalSeconds = 45
    var remainingSeconds by remember(ticket.id) { mutableIntStateOf(totalSeconds) }
    val candidates = remember(ticket.district, ticket.faultCategory) {
        NagdaRepository.matchTechniciansFor(ticket.district, ticket.faultCategory)
    }

    LaunchedEffect(ticket.id) {
        while (remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds--
        }
        // Automatically match the closest best-rated specialist when countdown completes
        candidates.firstOrNull()?.let { onSelectTechnician(it) }
    }

    val elapsed = totalSeconds - remainingSeconds
    val showCandidates = elapsed >= 4
    val progress = elapsed.toFloat() / totalSeconds.toFloat()

    val statusPhase = when {
        elapsed < 4 -> "جارٍ تحديد موقعك وفحص الفنيين المتاحين حول ${ticket.district}…"
        elapsed < 10 -> "تم العثور على ${candidates.size} فنيين تخصص «${ticket.faultCategory}» — اختر الأنسب أو انتظر التخصيص التلقائي"
        else -> "تتم الآن مقارنة المسافة وزمن الوصول لاختيار الأقرب إليك تلقائياً…"
    }

    val transition = rememberInfiniteTransition(label = "uberSearchPulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = modifier.fillMaxWidth().testTag("uber_searching_card")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "جارٍ البحث عن أقرب متخصص",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "${ticket.faultCategory} • ${ticket.district}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = NagdaNavy,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "00:${remainingSeconds.toString().padStart(2, '0')}",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp).testTag("search_countdown_timer")
                    )
                }
            }

            // Serene Pulsing Radar Animation
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.horizontalGradient(listOf(NagdaNavy, NagdaNavyLight)))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val maxR = size.minDimension * 0.65f
                    drawCircle(
                        color = OasisEmerald.copy(alpha = (1f - pulse) * 0.5f),
                        radius = 18f + pulse * maxR,
                        center = center,
                        style = Stroke(width = 3f)
                    )
                    val second = (pulse + 0.5f) % 1f
                    drawCircle(
                        color = Color.White.copy(alpha = (1f - second) * 0.35f),
                        radius = 18f + second * maxR,
                        center = center,
                        style = Stroke(width = 2f)
                    )
                    drawCircle(color = OasisEmerald, radius = 26f, center = center)
                    drawCircle(color = Color.White, radius = 10f, center = center)
                }

                Icon(
                    imageVector = Icons.Rounded.DirectionsCar,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.align(Alignment.Center).size(20.dp)
                )

                Surface(
                    color = Color.Black.copy(alpha = 0.28f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp, start = 12.dp, end = 12.dp)
                ) {
                    Text(
                        text = statusPhase,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                color = OasisEmerald,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50.dp))
            )

            AnimatedVisibility(visible = showCandidates) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "الأقرب والأكثر توافقاً مع خدمتك:",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    candidates.forEachIndexed { idx, candidate ->
                        Surface(
                            color = if (idx == 0) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(candidate.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        if (idx == 0) {
                                            StatusPill("الأقرب", OasisEmerald, Color.White)
                                        }
                                    }
                                    Text(
                                        text = "${candidate.specialty} • ${candidate.vehicleMode}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("${candidate.distanceKm} • ${candidate.etaMinutes} دق", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.Star, contentDescription = null, tint = RescueAmber, modifier = Modifier.size(14.dp))
                                            Text(candidate.rating, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                                Button(
                                    onClick = { onSelectTechnician(candidate) },
                                    colors = ButtonDefaults.buttonColors(containerColor = if (idx == 0) OasisEmerald else NagdaNavy),
                                    modifier = Modifier.height(48.dp).testTag("pick_tech_${candidate.id}")
                                ) {
                                    Icon(Icons.Rounded.TwoWheeler, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("اختيار")
                                }
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onCancelSearch,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("cancel_search_button")
            ) {
                Text("إلغاء البحث واسترجاع العربون", color = IncidentCrimson)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ObdScannerBottomSheet(
    currentObdCodes: String,
    onAttachObdResult: (codesSummary: String, triggerAi: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pairedDevices by remember { mutableStateOf<List<ObdPairedDevice>>(emptyList()) }
    var statusMessage by remember { mutableStateOf("اضغط «البحث عن قطعة الفحص» لقراءة أجهزة البلوتوث المقترنة (ELM327 / OBD2).") }
    var isScanning by remember { mutableStateOf(false) }
    var scanResult by remember { mutableStateOf<ObdScanResult?>(null) }
    var manualCodeInput by remember { mutableStateOf(currentObdCodes) }

    val requiredBtPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
        } else {
            emptyArray()
        }
    }

    val loadDevices: () -> Unit = {
        val result = ObdBluetoothHelper.listPairedDevices(context)
        result.onSuccess { devices ->
            pairedDevices = devices
            statusMessage = if (devices.isEmpty()) {
                "لا توجد أجهزة بلوتوث مقترنة حالياً. قم بإقران قطعة ELM327 من إعدادات البلوتوث أو أدخل كود الفحص يدوياً."
            } else {
                "تم العثور على ${devices.size} جهاز مقترن. اختر قطعة الفحص OBD2 لبدء القراءة."
            }
        }.onFailure { err ->
            statusMessage = err.localizedMessage ?: "تعذر الوصول للبلوتوث."
        }
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants.values.all { it }
        if (granted) {
            loadDevices()
        } else {
            statusMessage = "تم رفض صلاحية البلوتوث. يمكنك إدخال كود الفحص يدوياً أو منح الصلاحية من الإعدادات."
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Memory, contentDescription = null, tint = OasisEmerald)
                        Text("قطعة فحص السيارة (OBD2 Bluetooth)", style = MaterialTheme.typography.titleLarge)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                    }
                }
                Text(
                    text = "اتصل بقطعة الفحص ELM327 بالبلوتوث لقراءة أكواد الأعطال (DTC) وحرارة المحرك وإرسالها مباشرة للذكاء الاصطناعي والفني.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                Button(
                    onClick = {
                        if (requiredBtPermissions.isNotEmpty()) {
                            btPermissionLauncher.launch(requiredBtPermissions)
                        } else {
                            loadDevices()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NagdaNavy),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("obd_scan_devices_button")
                ) {
                    Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("البحث عن قطعة الفحص بالبلوتوث")
                }
            }

            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.BluetoothConnected, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        }
                        Text(statusMessage, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            if (pairedDevices.isNotEmpty()) {
                items(pairedDevices, key = { it.address }) { dev ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(dev.name, style = MaterialTheme.typography.titleSmall)
                                    if (dev.isLikelyObd) StatusPill("OBD2", OasisEmerald, Color.White)
                                }
                                Text(dev.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Button(
                                onClick = {
                                    isScanning = true
                                    statusMessage = "جارٍ الاتصال بـ ${dev.name} وقراءة كمبيوتر السيارة…"
                                    scope.launch {
                                        val res = ObdBluetoothHelper.readElm327Snapshot(context, dev.address)
                                        isScanning = false
                                        res.onSuccess { data ->
                                            scanResult = data
                                            manualCodeInput = if (data.dtcCodes.isNotEmpty()) data.dtcCodes.joinToString(", ") else data.rawSummary
                                            statusMessage = data.rawSummary
                                        }.onFailure { err ->
                                            statusMessage = err.localizedMessage ?: "تعذرت القراءة."
                                        }
                                    }
                                },
                                enabled = !isScanning,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("قراءة")
                            }
                        }
                    }
                }
            }

            scanResult?.let { data ->
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("نتيجة الفحص المباشر", style = MaterialTheme.typography.titleSmall)
                            Text(data.rawSummary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            item {
                Text("أو أدخل/اختر كود الفحص (DTC) مباشرة:", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = manualCodeInput,
                    onValueChange = { manualCodeInput = BilingualInput.normalizeDigits(it) },
                    label = { Text("كود العطل (مثال: P0300, P0171)") },
                    singleLine = true,
                    keyboardOptions = BilingualInput.textOptions(preferEnglish = true),
                    modifier = Modifier.fillMaxWidth().testTag("obd_manual_code_input")
                )
            }

            item {
                ObdBluetoothHelper.commonCairoObdCodes.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { (code, label) ->
                            FilterChip(
                                selected = manualCodeInput.contains(code),
                                onClick = {
                                    manualCodeInput = if (manualCodeInput.isBlank()) "$code ($label)"
                                    else if (manualCodeInput.contains(code)) manualCodeInput
                                    else "$manualCodeInput, $code"
                                },
                                label = { Text(code) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (manualCodeInput.isNotBlank()) {
                                onAttachObdResult(manualCodeInput.trim(), false)
                                onDismiss()
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("obd_attach_button")
                    ) {
                        Text("إرفاق بالطلب")
                    }
                    Button(
                        onClick = {
                            if (manualCodeInput.isNotBlank()) {
                                onAttachObdResult(manualCodeInput.trim(), true)
                                onDismiss()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = OasisEmerald),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("obd_analyze_ai_button")
                    ) {
                        Text("تحليل بالذكاء AI")
                    }
                }
            }
        }
    }
}
