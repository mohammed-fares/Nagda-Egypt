package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.TireRepair
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.MoreTime
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.BilingualInput
import com.example.core.CAIRO_DISTRICTS
import com.example.core.DetectedLocation
import com.example.core.LocationHelper
import com.example.core.ParsedVehicleSticker
import com.example.core.QrCodeUtils
import com.example.data.AiDiagnosisResult
import com.example.data.AppConfigStore
import com.example.data.AppEdition
import com.example.data.ChatMessage
import com.example.data.ExtendedProfileStore
import com.example.data.InvoiceDoc
import com.example.data.SosRequest
import com.example.data.SosStatus
import com.example.data.TechCandidate
import com.example.data.UiState
import com.example.data.Vehicle
import com.example.data.VehiclePrivacySettings
import com.example.data.VehiclePrivacyStore
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.ui.text.style.TextAlign
import com.example.ui.components.CairoStreetMapCanvas
import com.example.ui.components.CustomerSearchCountdownScreen
import com.example.ui.components.DiagnosisPrepBriefCard
import com.example.ui.components.HoldToSosButton
import com.example.ui.components.LiveRouteTrackingCanvas
import com.example.ui.components.LiveTrackingMapView
import com.example.ui.components.MaskedCallSheet
import com.example.ui.components.NagdaLogo
import com.example.ui.components.ObdScannerBottomSheet
import com.example.ui.components.ProtectedChatSheet
import com.example.ui.components.PublicCarContactScreen
import com.example.ui.components.QrArrivalScannerScreen
import com.example.ui.components.QrCodeImage
import com.example.ui.components.SmartDiagnosisScreen
import com.example.ui.components.StatusPill
import com.example.ui.components.UberStyleSearchingCard
import com.example.ui.theme.EmergencyRed
import com.example.ui.theme.IncidentCrimson
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoCharcoal
import com.example.ui.theme.MonoWhite
import com.example.ui.theme.NagdaGradients
import com.example.ui.theme.NagdaNavy
import com.example.ui.theme.OasisEmerald
import com.example.ui.theme.PremiumGold
import com.example.ui.theme.PremiumGoldDark
import com.example.ui.theme.PremiumGoldSoft
import com.example.ui.theme.RescueAmber
import com.example.ui.theme.RouteEmerald
import com.example.ui.theme.RouteEmeraldDark
import com.example.ui.theme.RouteEmeraldSoft
import com.example.ui.theme.TransitBlue

private data class FaultChipItem(val label: String, val icon: ImageVector)

private val QUICK_FAULTS = listOf(
    FaultChipItem("ميكانيكا", Icons.Rounded.Build),
    FaultChipItem("بطارية", Icons.Rounded.BatteryChargingFull),
    FaultChipItem("كاوتش", Icons.Rounded.TireRepair),
    FaultChipItem("سخونة", Icons.Rounded.Thermostat),
    FaultChipItem("كهرباء", Icons.Rounded.ElectricBolt),
    FaultChipItem("بنزين", Icons.Rounded.LocalGasStation),
    FaultChipItem("ونش إنقاذ", Icons.Rounded.LocalShipping)
)

private fun specialistTitleForFault(faultCategory: String): String = when {
    faultCategory.contains("بطارية") -> "فني كهرباء وبطاريات"
    faultCategory.contains("ميكانيكا") -> "فني ميكانيكا سيارات"
    faultCategory.contains("كاوتش") || faultCategory.contains("إطار") -> "فني كاوتش وبنشر"
    faultCategory.contains("سخونة") || faultCategory.contains("حرارة") || faultCategory.contains("تبريد") -> "فني تبريد ومحرك"
    faultCategory.contains("كهرباء") -> "فني كهرباء سيارات"
    faultCategory.contains("بنزين") || faultCategory.contains("وقود") -> "فني تزويد وقود وطوارئ"
    faultCategory.contains("ونش") -> "سائق ونش إنقاذ"
    else -> "فني صيانة طرق (${faultCategory.ifBlank { "طوارئ" }})"
}

@Composable
fun CustomerSosScreen(
    selectedDistrict: String,
    vehicles: List<Vehicle>,
    sosRequests: List<SosRequest>,
    chatMessages: List<ChatMessage>,
    diagnosisState: UiState<AiDiagnosisResult>,
    onSelectDistrict: (String) -> Unit,
    onRunAiDiagnosis: (description: String, faultCategory: String, vehicleLabel: String, photoBitmap: Bitmap?) -> Unit,
    onCreateSos: (
        vehicleLabel: String,
        landmark: String,
        faultCategory: String,
        descriptionText: String,
        latitude: Double?,
        longitude: Double?,
        locationLink: String?,
        mediaSummary: String?,
        obdCodes: String?
    ) -> Unit,
    onAssignMatchedTech: (SosRequest, TechCandidate) -> Unit,
    onCancelSearch: (SosRequest) -> Unit,
    onEscalateDelay: (SosRequest) -> Unit,
    onSendChat: (requestId: String, text: String) -> Unit,
    onRateTicket: (requestId: String, rating: Int, comment: String) -> Unit,
    onNotify: (String) -> Unit,
    invoices: List<InvoiceDoc> = emptyList(),
    onOpenChatTicket: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    var selectedFault by remember { mutableStateOf("ميكانيكا") }
    var landmarkText by remember { mutableStateOf("") }
    var descriptionText by remember { mutableStateOf("") }
    var selectedPhotoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var attachedVideoLabel by remember { mutableStateOf<String?>(null) }
    var attachedObdCodes by remember { mutableStateOf("") }

    var detectedLocation by remember { mutableStateOf<DetectedLocation?>(null) }
    var pendingCameraAction by remember { mutableStateOf<String?>(null) } // "photo" or "video"

    var showCallSheet by remember { mutableStateOf(false) }
    var showObdSheet by remember { mutableStateOf(false) }
    var showSmartDiagnosis by remember { mutableStateOf(false) }
    var showPublicScanner by remember { mutableStateOf(false) }
    var scannedSticker by remember { mutableStateOf<ParsedVehicleSticker?>(null) }
    val privacyStore = remember(context) { VehiclePrivacyStore(context) }
    var chatForRequestId by remember { mutableStateOf<String?>(null) }
    var ratingForRequestId by remember { mutableStateOf<String?>(null) }
    var countdownMinimized by remember { mutableStateOf(false) }

    val activeDistrict = CAIRO_DISTRICTS.firstOrNull { it.nameAr == selectedDistrict } ?: CAIRO_DISTRICTS.first()
    val activeVehicleLabel = vehicles.firstOrNull()?.fullLabel ?: "سيارة ملاكي (أضف سيارتك من تبويب المركبات)"

    val waitingTicket = sosRequests.firstOrNull { it.statusEnum == SosStatus.WAITING }
    val searchingTicket = sosRequests.firstOrNull { it.statusEnum == SosStatus.SEARCHING }
    val activeTicket = sosRequests.firstOrNull {
        it.statusEnum == SosStatus.ASSIGNED ||
            it.statusEnum == SosStatus.ACCEPTED ||
            it.statusEnum == SosStatus.ARRIVED ||
            it.statusEnum == SosStatus.IN_PROGRESS
    }
    val hasOngoingSos = waitingTicket != null || searchingTicket != null || activeTicket != null
    val latestCompleted = sosRequests.firstOrNull { it.statusEnum == SosStatus.COMPLETED }
    val latestInvoice = remember(invoices, latestCompleted?.id) {
        latestCompleted?.let { done -> invoices.firstOrNull { it.ticketId == done.id } }
    }

    LaunchedEffect(hasOngoingSos) {
        if (hasOngoingSos) {
            showSmartDiagnosis = false
        }
    }

    LaunchedEffect(searchingTicket?.id) {
        if (searchingTicket != null) {
            countdownMinimized = false
        }
    }

    LaunchedEffect(chatForRequestId) {
        chatForRequestId?.let { onOpenChatTicket?.invoke(it) }
    }

    // --- GPS Permission & Auto-Location ---
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            val loc = LocationHelper.getBestLastKnownLocation(context)
            if (loc != null) {
                detectedLocation = loc
                onSelectDistrict(loc.nearestDistrict)
                onNotify("تم تحديد موقعك بدقة واختيار أقرب منطقة: ${loc.nearestDistrict} 📍")
            } else {
                // Fallback gracefully to active district coordinates for Google Maps sharing
                val fallback = DetectedLocation(
                    latitude = activeDistrict.lat,
                    longitude = activeDistrict.lng,
                    nearestDistrict = activeDistrict.nameAr,
                    mapsUrl = LocationHelper.buildGoogleMapsUrl(activeDistrict.lat, activeDistrict.lng)
                )
                detectedLocation = fallback
                onNotify("تم تفعيل الموقع التقريبي لمنطقة ${activeDistrict.nameAr}. يمكنك تعديل المنطقة أو فتح الخريطة.")
            }
        } else {
            onNotify("تم رفض صلاحية الموقع. يمكنك اختيار منطقتك يدوياً من القائمة.")
        }
    }

    LaunchedEffect(Unit) {
        val existing = LocationHelper.getBestLastKnownLocation(context)
        if (existing != null) {
            detectedLocation = existing
        }
    }

    // --- Zero-Permission Photo & Video Picker ---
    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri).orEmpty()
            if (mime.startsWith("video")) {
                attachedVideoLabel = "فيديو مرفق للعطل (${uri.lastPathSegment?.takeLast(12) ?: "MP4"})"
                onNotify("تم إرفاق الفيديو بنجاح للطلب 🎬")
            } else {
                try {
                    val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        val source = ImageDecoder.createSource(context.contentResolver, uri)
                        ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                            decoder.isMutableRequired = true
                            decoder.setTargetSize(768, 768)
                        }
                    } else {
                        @Suppress("DEPRECATION")
                        MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                    }
                    selectedPhotoBitmap = bmp
                    onNotify("تم إرفاق صورة العطل لتحليلها بالذكاء الاصطناعي 📸")
                } catch (_: Exception) {
                    onNotify("تعذر قراءة الصورة المختارة")
                }
            }
        }
    }

    // --- Direct Camera Photo & Video Capture ---
    val takePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bmp: Bitmap? ->
        if (bmp != null) {
            selectedPhotoBitmap = bmp
            onNotify("تم التقاط الصورة مباشرة وجاهزة للتحليل الذكي 📸")
        }
    }

    val recordVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data?.data != null) {
            attachedVideoLabel = "فيديو مسجّل مباشرة للعطل"
            onNotify("تم تسجيل الفيديو وإرفاقه بطلب الاستغاثة 🎥")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            when (pendingCameraAction) {
                "photo" -> try {
                    takePhotoLauncher.launch(null)
                } catch (_: Exception) {
                    onNotify("تعذر فتح الكاميرا على هذا الجهاز")
                }
                "video" -> try {
                    val intent = Intent(MediaStore.ACTION_VIDEO_CAPTURE).apply {
                        putExtra(MediaStore.EXTRA_DURATION_LIMIT, 15)
                    }
                    recordVideoLauncher.launch(intent)
                } catch (_: Exception) {
                    onNotify("تعذر فتح تسجيل الفيديو على هذا الجهاز")
                }
            }
        } else {
            onNotify("يرجى منح صلاحية الكاميرا للتصوير المباشر أو استخدام زر الرفع من المعرض.")
        }
        pendingCameraAction = null
    }

    // --- Egyptian Arabic Speech Dictation ---
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                descriptionText = if (descriptionText.isBlank()) spoken else "$descriptionText - $spoken"
                onNotify("تم تحويل التسجيل الصوتي إلى نص بنجاح 🎙️")
            }
        }
    }

    val effectiveLat = detectedLocation?.latitude ?: activeDistrict.lat
    val effectiveLng = detectedLocation?.longitude ?: activeDistrict.lng
    val effectiveMapsUrl = detectedLocation?.mapsUrl ?: LocationHelper.buildGoogleMapsUrl(effectiveLat, effectiveLng)

    // Full-screen Public Car Contact Screen when scanning another car's windshield QR sticker
    val activeScannedSticker = scannedSticker
    if (activeScannedSticker != null) {
        PublicCarContactScreen(
            sticker = activeScannedSticker,
            privacySettings = VehiclePrivacySettings(),
            privacyStore = privacyStore,
            onBack = { scannedSticker = null },
            onNotify = onNotify
        )
        return
    }

    // Full-screen CameraX scanner for external bystanders scanning any Nagda windshield sticker
    if (showPublicScanner) {
        QrArrivalScannerScreen(
            expectedTicketId = "PUBLIC",
            vehicleLabel = "استيكر سيارة نجدة مصر",
            onQrDecoded = { payload ->
                val parsed = QrCodeUtils.parseVehicleStickerPayload(payload)
                if (parsed != null) {
                    showPublicScanner = false
                    scannedSticker = parsed
                } else {
                    onNotify("الرمز الممسوح ليس استيكر سيارة نجدة مصر صالحاً.")
                }
            },
            onFallbackManualOtp = {
                showPublicScanner = false
            },
            onDismiss = { showPublicScanner = false }
        )
        return
    }

    // Full-screen Step 1 of 2 Smart Diagnosis Screen (strictly blocked while an ongoing SOS exists)
    if (showSmartDiagnosis && !hasOngoingSos) {
        SmartDiagnosisScreen(
            activeVehicleLabel = activeVehicleLabel,
            selectedFault = selectedFault,
            landmarkText = landmarkText,
            descriptionText = descriptionText,
            selectedPhotoBitmap = selectedPhotoBitmap,
            attachedObdCodes = attachedObdCodes,
            diagnosisState = diagnosisState,
            onSelectFault = { selectedFault = it },
            onLandmarkChange = { landmarkText = it },
            onDescriptionChange = { descriptionText = it },
            onVoiceClick = {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG")
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "احكي العطل بالعامية المصرية")
                }
                try {
                    speechLauncher.launch(intent)
                } catch (_: Exception) {
                    onNotify("خدمة الإملاء الصوتي غير متوفرة على هذا الجهاز حالياً")
                }
            },
            onPhotoClick = {
                mediaPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onObdClick = { showObdSheet = true },
            onRunAiDiagnosis = {
                onRunAiDiagnosis(descriptionText.trim(), selectedFault, activeVehicleLabel, selectedPhotoBitmap)
            },
            onSubmitDiagnosis = { symptoms ->
                val symptomSummary = symptoms.joinToString(" • ")
                val fullDesc = listOfNotNull(
                    descriptionText.trim().takeIf { it.isNotBlank() },
                    symptomSummary.takeIf { it.isNotBlank() }
                ).joinToString(" — ")
                val mediaTag = buildList {
                    if (selectedPhotoBitmap != null) add("صورة")
                    if (attachedVideoLabel != null) add("فيديو")
                }.joinToString(" + ").ifBlank { null }

                onCreateSos(
                    activeVehicleLabel,
                    landmarkText,
                    selectedFault,
                    fullDesc,
                    effectiveLat,
                    effectiveLng,
                    effectiveMapsUrl,
                    mediaTag,
                    attachedObdCodes.takeIf { it.isNotBlank() }
                )
                showSmartDiagnosis = false
                landmarkText = ""
                descriptionText = ""
                selectedPhotoBitmap = null
                attachedVideoLabel = null
                attachedObdCodes = ""
            },
            onCancel = { showSmartDiagnosis = false }
        )
        return
    }

    // Dedicated full-screen countdown & diagnosis preview screen shown right after submitting diagnosis
    if (searchingTicket != null && !countdownMinimized) {
        CustomerSearchCountdownScreen(
            ticket = searchingTicket,
            onSelectTechnician = { candidate -> onAssignMatchedTech(searchingTicket, candidate) },
            onCancelSearch = { onCancelSearch(searchingTicket) },
            onMinimizeToHome = { countdownMinimized = true }
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Serene Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(164.dp)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_cairo_hero),
                    contentDescription = "طوارئ طرق القاهرة الكبرى",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(NagdaGradients.HeroOverlay)
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill("اطمئن • نحن معك", RouteEmerald, Color.White)
                        StatusPill("القاهرة الكبرى", Color.White.copy(alpha = 0.22f), Color.White)
                    }
                    Column {
                        Text(
                            text = "سلامتك أولاً — نجدة مصر جنبك",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.DirectionsCar, contentDescription = null, tint = PremiumGold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = activeVehicleLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.90f)
                            )
                        }
                    }
                }
            }
        }

        // Quick External Car Sticker Scanner Entry (Image 2 Floating Card)
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 1.dp,
                onClick = { showPublicScanner = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("scan_public_sticker_button")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        Icons.Rounded.QrCodeScanner,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "مسح استيكر سيارة (تواصل سريع)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Hide Hold-to-SOS centerpiece completely while an ongoing SOS operation is in progress
        if (!hasOngoingSos) {
            item {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(276.dp)
                        .clip(RoundedCornerShape(24.dp))
                ) {
                    CairoStreetMapCanvas(
                        modifier = Modifier.fillMaxSize(),
                        subtleAlpha = 0.55f
                    )
                    HoldToSosButton(
                        onTriggerSos = { showSmartDiagnosis = true },
                        buttonSize = 176.dp
                    )
                }
            }
        } else {
            // Clear active-operation lock banner explaining new SOS requests are hidden until completion
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.2.dp, PremiumGold.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("active_sos_exclusive_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NagdaLogo(size = 32.dp, isDarkSurface = true)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "عملية الإغاثة الحالية قيد المتابعة",
                                style = MaterialTheme.typography.titleSmall,
                                color = MonoWhite,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "تم إخفاء خيارات طلب استغاثة أو تشخيص جديد تلقائياً لحين انتهاء العملية الحالية بأمان.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MonoWhite.copy(alpha = 0.78f)
                            )
                        }
                    }
                }
            }
        }

        // Waitlist banner when all verified technicians are currently busy (central server status = WAITING)
        if (waitingTicket != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = PremiumGoldSoft),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.3.dp, PremiumGold),
                    modifier = Modifier.fillMaxWidth().testTag("customer_waiting_ticket_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "طلبك محفوظ في قائمة الانتظار",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MonoBlack
                            )
                            StatusPill("WAITING", PremiumGoldDark, MonoWhite)
                        }
                        Text(
                            text = waitingTicket.aiSafetyTip?.takeIf { it.isNotBlank() }
                                ?: "جميع الفنيين المعتمدين مشغولون حالياً، سيصلك أول فني متاح تلقائياً بمجرد تحرره.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MonoBlack.copy(alpha = 0.85f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { chatForRequestId = waitingTicket.id },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("متابعة المحادثة")
                            }
                            OutlinedButton(
                                onClick = { onCancelSearch(waitingTicket) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("إلغاء الطلب", color = EmergencyRed)
                            }
                        }
                    }
                }
            }
        }

        // Uber-style Searching & Countdown Card (shown if customer minimized full countdown screen)
        if (searchingTicket != null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { countdownMinimized = false },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("reopen_countdown_button")
                    ) {
                        Text("عرض شاشة البحث والعد التنازلي على الخريطة")
                    }
                    UberStyleSearchingCard(
                        ticket = searchingTicket,
                        onSelectTechnician = { candidate -> onAssignMatchedTech(searchingTicket, candidate) },
                        onCancelSearch = { onCancelSearch(searchingTicket) }
                    )
                }
            }
        }

        // Active Dispatch Live Tracking Card with Real Interactive Map, Live Countdown & +5 Min Grace
        if (activeTicket != null) {
            item {
                ActiveSosTrackingCard(
                    ticket = activeTicket,
                    fallbackLat = effectiveLat,
                    fallbackLng = effectiveLng,
                    onCallClick = { showCallSheet = true },
                    onChatClick = { chatForRequestId = activeTicket.id },
                    onEscalateClick = { onEscalateDelay(activeTicket) },
                    onNotify = onNotify,
                    onOpenMapClick = {
                        val lat = activeTicket.latitude ?: effectiveLat
                        val lng = activeTicket.longitude ?: effectiveLng
                        LocationHelper.openInGoogleMaps(context, lat, lng, "موقع السيارة - ${activeTicket.district}")
                    }
                )
            }
        }

        // Clean GPS Auto-Location Card (Image 1)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MonoBlack, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تحديد الموقع التلقائي (GPS)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        if (detectedLocation != null) {
                            StatusPill("GPS مفعّل", RouteEmerald, Color.White)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier.weight(1.1f).height(48.dp).testTag("detect_gps_button")
                        ) {
                            Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("موقعي الآن", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                val ok = LocationHelper.openInGoogleMaps(
                                    context,
                                    effectiveLat,
                                    effectiveLng,
                                    "نجدة مصر - $selectedDistrict"
                                )
                                if (!ok) onNotify("تعذر فتح تطبيق الخرائط على هذا الجهاز.")
                            },
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("open_google_maps_button")
                        ) {
                            Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("خرائط")
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = CircleShape,
                            onClick = {
                                LocationHelper.shareLocation(context, effectiveLat, effectiveLng, selectedDistrict, landmarkText)
                            },
                            modifier = Modifier.size(48.dp).testTag("share_location_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Share, contentDescription = "مشاركة الموقع", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CAIRO_DISTRICTS.forEach { district ->
                            val selected = district.nameAr == selectedDistrict
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectDistrict(district.nameAr) },
                                label = { Text(district.nameAr) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("district_chip_${district.nameAr}")
                            )
                        }
                    }
                }
            }
        }

        // Strictly hide new SOS / diagnosis triggers while an ongoing SOS operation exists
        if (!hasOngoingSos) {
            // Quick Fault Chips Row (Image 1)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QUICK_FAULTS.forEach { item ->
                        val isSelected = selectedFault == item.label
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedFault = item.label
                                showSmartDiagnosis = true
                            },
                            leadingIcon = {
                                Icon(item.icon, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            label = { Text(item.label, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("fault_chip_${item.label}")
                        )
                    }
                }
            }

            // Nearest Landmark input right beneath chips (Image 1)
            item {
                OutlinedTextField(
                    value = landmarkText,
                    onValueChange = { landmarkText = it },
                    label = { Text("أقرب علامة مميزة أو محور مروري (عربي / English)") },
                    placeholder = { Text("مثال: أمام سيتي ستارز / City Stars") },
                    singleLine = true,
                    keyboardOptions = BilingualInput.textOptions(),
                    modifier = Modifier.fillMaxWidth().testTag("landmark_input")
                )
            }

            // Detailed Multi-Modal Request Form (kept expandable/below fold so home stays ultra-clean like Image 1)
            item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(22.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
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
                        Text("تشخيص متقدم وإرفاق الوسائط", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        StatusPill(
                            text = "وصول ~${activeDistrict.defaultSlaMinutes} دق",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (activeTicket != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("duplicate_sos_guard_banner")
                        ) {
                            Text(
                                text = "لديك طلب إغاثة قائم بالفعل. يمكنك متابعة حالة الطلب الحالي، ولن تتمكن من إنشاء تشخيص أو طلب إغاثة جديد حتى انتهاء العملية الحالية.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (activeTicket != null) {
                                onNotify("لديك طلب إغاثة قائم بالفعل. يمكنك متابعة حالة الطلب الحالي، ولن تتمكن من إنشاء تشخيص أو طلب إغاثة جديد حتى انتهاء العملية الحالية.")
                            } else {
                                showSmartDiagnosis = true
                            }
                        },
                        enabled = !hasOngoingSos,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_smart_diagnosis_button")
                    ) {
                        Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (activeTicket != null) "الطلب النشط قيد التنفيذ (التشخيص الجديد موقوف)"
                            else "فتح شاشة تشخيص المشكلة الذكي (خطوة 1 من 2)",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedTextField(
                        value = descriptionText,
                        onValueChange = { descriptionText = it },
                        label = { Text("اوصف العطل بالعربية أو الإنجليزية (أو بالصوت)") },
                        placeholder = { Text("مثال: صوت تخبيط في الموتور / engine knocking") },
                        minLines = 2,
                        maxLines = 4,
                        keyboardOptions = BilingualInput.textOptions(),
                        modifier = Modifier.fillMaxWidth().testTag("fault_description_input")
                    )

                    // Multi-Modal Media Actions (Voice, Gallery Photo/Video, Direct Camera, Direct Video)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG")
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "احكي العطل بالعامية المصرية")
                                }
                                try {
                                    speechLauncher.launch(intent)
                                } catch (_: Exception) {
                                    onNotify("خدمة الإملاء الصوتي غير متوفرة على هذا الجهاز حالياً")
                                }
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("voice_input_button")
                        ) {
                            Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("صوت")
                        }
                        OutlinedButton(
                            onClick = {
                                mediaPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("media_picker_button")
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("صورة/فيديو")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                pendingCameraAction = "photo"
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("direct_camera_photo_button")
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تصوير مباشر")
                        }
                        OutlinedButton(
                            onClick = {
                                pendingCameraAction = "video"
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("direct_camera_video_button")
                        ) {
                            Icon(Icons.Rounded.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("فيديو مباشر")
                        }
                    }

                    // Advanced OBD2 Bluetooth Diagnostic Scanner Button
                    OutlinedButton(
                        onClick = { showObdSheet = true },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_obd_scanner_button")
                    ) {
                        Icon(Icons.Rounded.Memory, contentDescription = null, tint = OasisEmerald, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (attachedObdCodes.isBlank()) "ربط قطعة فحص السيارة (OBD2 Bluetooth)"
                            else "أكواد فحص مرفقة: $attachedObdCodes"
                        )
                    }

                    // Attached Photo Preview
                    AnimatedVisibility(visible = selectedPhotoBitmap != null) {
                        selectedPhotoBitmap?.let { bmp ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(8.dp)
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "صورة العطل المرفقة",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp))
                                )
                                Text(
                                    text = "صورة مرفقة وجاهزة للتحليل عبر Gemini",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { selectedPhotoBitmap = null }) {
                                    Text("إزالة")
                                }
                            }
                        }
                    }

                    // Attached Video Preview Badge
                    AnimatedVisibility(visible = attachedVideoLabel != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Videocam, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text(attachedVideoLabel.orEmpty(), style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = { attachedVideoLabel = null }) {
                                Text("إزالة")
                            }
                        }
                    }

                    // Gemini AI Diagnosis Button
                    Button(
                        onClick = {
                            val combined = buildString {
                                append(descriptionText.trim())
                                if (attachedObdCodes.isNotBlank()) {
                                    append(" | قراءة قطعة الفحص OBD2: $attachedObdCodes")
                                }
                                if (attachedVideoLabel != null) {
                                    append(" | مرفق فيديو للعطل")
                                }
                            }
                            onRunAiDiagnosis(combined, selectedFault, activeVehicleLabel, selectedPhotoBitmap)
                        },
                        enabled = diagnosisState !is UiState.Loading && activeTicket == null,
                        colors = ButtonDefaults.buttonColors(containerColor = NagdaNavy),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_diagnose_button")
                    ) {
                        if (diagnosisState is UiState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("جارٍ التشخيص بالذكاء الاصطناعي...")
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = RescueAmber, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (activeTicket != null) "موقوف حتى انتهاء طلب الإغاثة الحالي"
                                else "تشخيص ذكي وتقدير التكلفة (AI)"
                            )
                        }
                    }

                    // AI Result Display
                    when (diagnosisState) {
                        is UiState.Success -> AiDiagnosisResultCard(result = diagnosisState.data)
                        is UiState.Error -> {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = diagnosisState.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                        else -> Unit
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Transparent Escrow Pricing Breakdown
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            PriceRow("رسوم الانتقال والفحص المبدئي", "${activeDistrict.baseDispatchFeeEgp} ج.م")
                            PriceRow("انتقال سريع عبر سكوتر", "${activeDistrict.baseScooterFeeEgp} ج.م")
                            PriceRow(
                                "إجمالي عربون الجدية المعلق (Escrow)",
                                "${activeDistrict.baseDispatchFeeEgp + activeDistrict.baseScooterFeeEgp} ج.م",
                                emphasized = true
                            )
                            Text(
                                text = "يُحجز المبلغ بأمان ولا يُصرف للصنايعي إلا بعد إدخال كود الوصول السري (OTP) على هاتفك.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val mediaTag = buildList {
                                if (selectedPhotoBitmap != null) add("صورة")
                                if (attachedVideoLabel != null) add("فيديو")
                            }.joinToString(" + ").ifBlank { null }

                            onCreateSos(
                                activeVehicleLabel,
                                landmarkText,
                                selectedFault,
                                descriptionText,
                                effectiveLat,
                                effectiveLng,
                                effectiveMapsUrl,
                                mediaTag,
                                attachedObdCodes.takeIf { it.isNotBlank() }
                            )
                            landmarkText = ""
                            descriptionText = ""
                            selectedPhotoBitmap = null
                            attachedVideoLabel = null
                            attachedObdCodes = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = OasisEmerald),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("submit_sos_button")
                    ) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("ابدأ البحث عن أقرب متخصص (45 ثانية)", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        }

        // Latest Completed Warranty Invoice
        if (latestCompleted != null) {
            item {
                CompletedWarrantyCard(
                    ticket = latestCompleted,
                    invoice = latestInvoice,
                    onRateClick = { ratingForRequestId = latestCompleted.id }
                )
            }
        }
    }

    if (showObdSheet) {
        ObdScannerBottomSheet(
            currentObdCodes = attachedObdCodes,
            onAttachObdResult = { summary, triggerAi ->
                attachedObdCodes = summary
                onNotify("تم إرفاق قراءة قطعة الفحص بالطلب: $summary")
                if (triggerAi) {
                    onRunAiDiagnosis(
                        "$descriptionText | فحص OBD2: $summary",
                        selectedFault,
                        activeVehicleLabel,
                        selectedPhotoBitmap
                    )
                }
            },
            onDismiss = { showObdSheet = false }
        )
    }

    if (showCallSheet && activeTicket != null) {
        MaskedCallSheet(
            title = activeTicket.assignedTechName ?: "الصنايعي المعتمد",
            maskedNumber = activeTicket.assignedTechPhoneMasked ?: "010••••4821",
            onDismiss = { showCallSheet = false },
            onEscalateOps = { onEscalateDelay(activeTicket) }
        )
    }

    if (chatForRequestId != null) {
        val reqId = chatForRequestId!!
        val targetTicket = sosRequests.firstOrNull { it.id == reqId }
        ProtectedChatSheet(
            messages = chatMessages.filter { it.requestId == reqId },
            senderRole = "CUSTOMER",
            ticket = targetTicket,
            allowRoleSwitch = false,
            onSend = { _, text -> onSendChat(reqId, text) },
            onDismiss = { chatForRequestId = null }
        )
    }

    if (ratingForRequestId != null) {
        val reqId = ratingForRequestId!!
        val ratedTicket = sosRequests.firstOrNull { it.id == reqId }
        val ratingStore = remember(context) { AppConfigStore(context) }
        RatingDialog(
            onSubmit = { stars, comment ->
                ratingStore.submitMutualRating(
                    ticketId = reqId,
                    direction = "CUSTOMER_TO_TECH",
                    targetName = ratedTicket?.assignedTechName ?: "فني نجدة مصر",
                    stars = stars,
                    comment = comment
                )
                onRateTicket(reqId, stars, comment)
                ratingForRequestId = null
            },
            onDismiss = { ratingForRequestId = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveSosTrackingCard(
    ticket: SosRequest,
    fallbackLat: Double,
    fallbackLng: Double,
    onCallClick: () -> Unit,
    onChatClick: () -> Unit,
    onEscalateClick: () -> Unit,
    onNotify: (String) -> Unit,
    onOpenMapClick: () -> Unit
) {
    val context = LocalContext.current
    val assignedSpecialty = remember(ticket.faultCategory) {
        specialistTitleForFault(ticket.faultCategory)
    }
    val techProfile = remember(context, ticket.assignedTechName, assignedSpecialty) {
        ExtendedProfileStore(context).load(
            edition = AppEdition.TECHNICIAN,
            fallbackName = ticket.assignedTechName ?: assignedSpecialty,
            fallbackContact = "",
            fallbackDistrict = ticket.district
        )
    }
    val techRatingAvg = remember(context, ticket.id) {
        AppConfigStore(context).averageRatingFor("CUSTOMER_TO_TECH", 4.9)
    }
    val isArrived = ticket.statusEnum == SosStatus.ARRIVED || ticket.statusEnum == SosStatus.IN_PROGRESS
    val initialEtaMin = (ticket.assignedTechEtaMin ?: ticket.slaDeadlineMinutes).toInt().coerceAtLeast(1)
    var showFullDetails by remember(ticket.id) { mutableStateOf(false) }

    // Live authoritative/local countdown deadline state for technician arrival
    val initialAssignedAtMs = remember(ticket.id) {
        val tsMs = ticket.updatedAt?.toDate()?.time ?: ticket.createdAt?.toDate()?.time
        val now = System.currentTimeMillis()
        if (tsMs != null && tsMs <= now && (now - tsMs) < initialEtaMin * 60_000L * 2) tsMs else now
    }
    var arrivalDeadlineMs by remember(ticket.id, initialEtaMin) {
        mutableLongStateOf(initialAssignedAtMs + initialEtaMin * 60_000L)
    }
    var totalDurationMs by remember(ticket.id, initialEtaMin) {
        mutableLongStateOf(initialEtaMin * 60_000L)
    }
    var customerExtensionsUsed by remember(ticket.id) { mutableIntStateOf(0) }
    var extendingInFlight by remember(ticket.id) { mutableStateOf(false) }
    var nowMs by remember(ticket.id) { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(ticket.id, isArrived, arrivalDeadlineMs) {
        while (!isArrived) {
            nowMs = System.currentTimeMillis()
            if (nowMs >= arrivalDeadlineMs) break
            delay(1000L)
        }
        nowMs = System.currentTimeMillis()
    }

    val remainingMs = (arrivalDeadlineMs - nowMs).coerceAtLeast(0L)
    val remainingSec = (remainingMs / 1000L).toInt()
    val remMinPart = remainingSec / 60
    val remSecPart = remainingSec % 60
    val countdownLabel = "%02d:%02d".format(remMinPart, remSecPart)
    val isOverdue = !isArrived && (remainingSec <= 0 || ticket.delayedFlag)
    val isNearDeadline = !isArrived && !isOverdue && remainingSec <= 120
    val elapsedFraction = if (isArrived) {
        1f
    } else {
        (1f - (remainingMs.toFloat() / totalDurationMs.coerceAtLeast(1L).toFloat())).coerceIn(0.08f, 0.96f)
    }

    val customerLat = ticket.latitude ?: fallbackLat
    val customerLng = ticket.longitude ?: fallbackLng
    val startTechLat = customerLat - 0.018
    val startTechLng = customerLng - 0.022
    val techLat = startTechLat + (customerLat - startTechLat) * elapsedFraction.toDouble()
    val techLng = startTechLng + (customerLng - startTechLng) * elapsedFraction.toDouble()

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier.fillMaxWidth().testTag("active_sos_tracking_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Real Interactive OpenStreetMap + Leaflet Live Tracking Map with Moving Technician & Route
            LiveTrackingMapView(
                customerLat = customerLat,
                customerLng = customerLng,
                technicianLat = techLat,
                technicianLng = techLng,
                statusBadgeText = when {
                    isArrived -> "تم وصول الفني لموقعك ✓"
                    isOverdue -> "انتهى وقت الوصول المحدد • $countdownLabel"
                    else -> "الفني في الطريق إليك • متبقي $countdownLabel"
                },
                isDelayed = isOverdue,
                isArrived = isArrived,
                routeProgress = elapsedFraction,
                onOpenExternalMaps = onOpenMapClick,
                isRouteSimulated = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(256.dp)
            )

            // Prominent Live Arrival Countdown Banner
            if (!isArrived) {
                Surface(
                    color = when {
                        isOverdue -> MaterialTheme.colorScheme.errorContainer
                        isNearDeadline -> PremiumGoldSoft
                        else -> MonoBlack
                    },
                    shape = RoundedCornerShape(0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("arrival_countdown_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = null,
                                    tint = when {
                                        isOverdue -> EmergencyRed
                                        isNearDeadline -> PremiumGoldDark
                                        else -> PremiumGold
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = when {
                                        isOverdue -> "انتهى الوقت المحدد لوصول الفني"
                                        isNearDeadline -> "الفني على وشك الوصول (متبقي أقل من دقيقتين)"
                                        else -> "العد التنازلي لوصول الفني إليك"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        isOverdue -> MaterialTheme.colorScheme.onErrorContainer
                                        isNearDeadline -> MonoBlack
                                        else -> MonoWhite
                                    }
                                )
                            }
                            Text(
                                text = countdownLabel,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = when {
                                    isOverdue -> EmergencyRed
                                    isNearDeadline -> PremiumGoldDark
                                    else -> PremiumGold
                                },
                                modifier = Modifier.testTag("arrival_countdown_digits")
                            )
                        }
                        LinearProgressIndicator(
                            progress = { if (isOverdue) 1f else elapsedFraction },
                            color = when {
                                isOverdue -> EmergencyRed
                                isNearDeadline -> PremiumGoldDark
                                else -> RouteEmerald
                            },
                            trackColor = if (isOverdue || isNearDeadline) MonoBlack.copy(alpha = 0.14f) else MonoWhite.copy(alpha = 0.22f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50.dp))
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Technician Info Row + Green Call + Black Chat (Image 2)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(26.dp))
                        }
                        Column {
                            Text(
                                text = ticket.assignedTechName ?: assignedSpecialty,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "$assignedSpecialty • ${techProfile.techExperienceYears.ifBlank { "معتمد" }} • ★ $techRatingAvg",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("active_tech_specialty_label")
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            color = RouteEmerald,
                            shape = CircleShape,
                            onClick = onCallClick,
                            modifier = Modifier.size(48.dp).testTag("masked_call_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Call, contentDescription = "اتصال محمي", tint = MonoWhite, modifier = Modifier.size(20.dp))
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape,
                            onClick = onChatClick,
                            modifier = Modifier.size(48.dp).testTag("open_chat_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Chat, contentDescription = "محادثة", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }

                // Technician Skills, Experience & Services Card (visible to customer on acceptance)
                if (techProfile.techSkills.isNotEmpty() || techProfile.techServicesSummary.isNotBlank()) {
                    Surface(
                        color = RouteEmeraldSoft.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, RouteEmerald.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth().testTag("accepted_tech_skills_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Verified, contentDescription = null, tint = RouteEmerald, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "خبرات وتخصصات الفني المختص ($assignedSpecialty)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = RouteEmeraldDark,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            if (techProfile.techSkills.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    techProfile.techSkills.take(6).forEach { skill ->
                                        Surface(
                                            color = MonoWhite,
                                            shape = RoundedCornerShape(50.dp),
                                            border = BorderStroke(1.dp, RouteEmerald.copy(alpha = 0.4f))
                                        ) {
                                            Text(
                                                text = "✓ $skill",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MonoBlack,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            if (techProfile.techServicesSummary.isNotBlank()) {
                                Text(
                                    text = techProfile.techServicesSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MonoBlack.copy(alpha = 0.78f)
                                )
                            }
                        }
                    }
                }

                // Premium Matte-Black + Gold Arrival QR & OTP Card (Image 2 Signature)
                Surface(
                    color = MonoBlack,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.5.dp, PremiumGold),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isArrived) "تم تأكيد الوصول بنجاح ✓" else "كود تأكيد الوصول وفك العربون",
                                style = MaterialTheme.typography.titleSmall,
                                color = MonoWhite,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Surface(
                                color = MonoCharcoal,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, PremiumGold.copy(alpha = 0.65f))
                            ) {
                                Text(
                                    text = ticket.arrivalOtp,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = PremiumGold,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier
                                        .padding(horizontal = 16.dp, vertical = 6.dp)
                                        .testTag("customer_arrival_otp")
                                )
                            }
                            Text(
                                text = "يُمسح بواسطة الفني فور وصوله لبدء الخدمة",
                                style = MaterialTheme.typography.labelSmall,
                                color = MonoWhite.copy(alpha = 0.72f)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = PremiumGold, modifier = Modifier.size(13.dp))
                                Text("آمن ومحمى", style = MaterialTheme.typography.labelSmall, color = MonoWhite.copy(alpha = 0.85f))
                            }
                        }

                        if (!isArrived) {
                            Spacer(Modifier.width(12.dp))
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Surface(
                                    color = MonoWhite,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    QrCodeImage(
                                        payload = QrCodeUtils.buildArrivalQrPayload(ticket),
                                        contentDescription = "رمز QR لتأكيد وصول الفني للطلب ${ticket.id}",
                                        size = 96.dp,
                                        modifier = Modifier.padding(6.dp).testTag("customer_arrival_qr")
                                    )
                                }
                                Text(
                                    text = "امسح عند الوصول",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MonoWhite.copy(alpha = 0.75f)
                                )
                            }
                        }
                    }
                }

                // 3-Step Emerald Timeline (Image 2)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TimelineDot("تم القبول ✓", done = true, active = false)
                    Box(modifier = Modifier.weight(1f).height(2.5.dp).background(RouteEmerald))
                    TimelineDot("في الطريق (نشط)", done = isArrived, active = !isArrived)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(2.5.dp)
                            .background(if (isArrived) RouteEmerald else MaterialTheme.colorScheme.outlineVariant)
                    )
                    TimelineDot("تأكيد الوصول", done = isArrived, active = false)
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Split Footer Actions (Image 2)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { showFullDetails = !showFullDetails },
                        modifier = Modifier.weight(1f).testTag("toggle_active_sos_details_button")
                    ) {
                        Text(
                            text = if (showFullDetails) "إخفاء التفاصيل" else "تفاصيل العربون (${ticket.dispatchFeeEgp} ج.م)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    TextButton(
                        onClick = onEscalateClick,
                        modifier = Modifier.weight(1f).testTag("escalate_ops_button")
                    ) {
                        Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = EmergencyRed, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("غرفة العمليات", color = EmergencyRed, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }

                // SLA Delay Support, Customer +5 Min Grace Extension & Penalty-Free Cancellation Controls
                val slaScope = rememberCoroutineScope()
                if (!isArrived) {
                    val remainingExtensions = (3 - customerExtensionsUsed).coerceAtLeast(0)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Customer "+5 Minutes" Grace Extension button (after technician calls asking for 5 extra mins)
                        if (isOverdue || isNearDeadline || customerExtensionsUsed > 0) {
                            Button(
                                onClick = {
                                    if (remainingExtensions <= 0 || extendingInFlight) return@Button
                                    extendingInFlight = true
                                    val base = maxOf(System.currentTimeMillis(), arrivalDeadlineMs)
                                    val nextDeadline = base + 5 * 60_000L
                                    arrivalDeadlineMs = nextDeadline
                                    totalDurationMs = maxOf(totalDurationMs, 5 * 60_000L)
                                    nowMs = System.currentTimeMillis()
                                    customerExtensionsUsed += 1
                                    onNotify("تم منح الفني 5 دقائق إضافية ✓ (المتبقي من التمديدات: ${3 - customerExtensionsUsed})")
                                    slaScope.launch {
                                        com.example.data.NagdaFunctionsClient().customerExtendArrivalBy5Min(
                                            ticketId = ticket.id
                                        )
                                        extendingInFlight = false
                                    }
                                },
                                enabled = remainingExtensions > 0 && !extendingInFlight,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = RouteEmerald,
                                    contentColor = MonoWhite
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("customer_grant_5min_button")
                            ) {
                                Icon(Icons.Rounded.MoreTime, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (remainingExtensions > 0) {
                                        "منح الفني 5 دقائق إضافية ($remainingExtensions متبقية)"
                                    } else {
                                        "تم استخدام الحد الأقصى للتمديد (3 مرات)"
                                    },
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                slaScope.launch {
                                    com.example.data.NagdaFunctionsClient().reportTechnicianDelay(
                                        ticketId = ticket.id,
                                        problemDescription = "تأخر الفني عن الموعد المتوقع للوصول"
                                    )
                                }
                                onEscalateClick()
                            },
                            border = BorderStroke(1.2.dp, RescueAmber),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("technician_delayed_support_button")
                        ) {
                            Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = RescueAmber, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "تأخر الفني؟ تواصل مع إدارة نجدة مصر",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (isOverdue) {
                            OutlinedButton(
                                onClick = {
                                    slaScope.launch {
                                        com.example.data.NagdaFunctionsClient().cancelSosAfterDeadline(
                                            ticketId = ticket.id
                                        )
                                    }
                                },
                                border = BorderStroke(1.2.dp, EmergencyRed),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("cancel_without_penalty_button")
                            ) {
                                Text(
                                    text = "إلغاء الطلب دون خصم",
                                    color = EmergencyRed,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = showFullDetails) {
                    DiagnosisPrepBriefCard(
                        ticket = ticket,
                        headerTitle = "جميع تفاصيل الاستغاثة المقبولة",
                        onOpenMapClick = onOpenMapClick
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineDot(label: String, done: Boolean, active: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(
                    when {
                        done -> RouteEmerald
                        active -> RouteEmeraldSoft
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            when {
                done -> Icon(Icons.Rounded.Check, contentDescription = null, tint = MonoWhite, modifier = Modifier.size(12.dp))
                active -> Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(RouteEmerald))
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (done || active) RouteEmeraldDark else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (done || active) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun AiDiagnosisResultCard(result: AiDiagnosisResult) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().testTag("ai_diagnosis_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = OasisEmerald, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("تشخيص Gemini الذكي", style = MaterialTheme.typography.titleSmall)
                }
                StatusPill(
                    text = result.urgencyLabel,
                    containerColor = if (result.urgencyLabel.contains("عاجل")) IncidentCrimson else RescueAmber,
                    contentColor = Color.White
                )
            }
            Text(text = result.diagnosisSummary, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = "التخصص المطلوب: ${result.recommendedSpecialist} • التكلفة المتوقعة: ${result.estimatedCostRangeEgp}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "نصيحة سلامة: ${result.safetyTip}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
            if (result.likelyParts.isNotEmpty()) {
                Text(
                    text = "قطع/أدوات محتملة: ${result.likelyParts.joinToString(" • ")}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun CompletedWarrantyCard(
    ticket: SosRequest,
    invoice: InvoiceDoc? = null,
    onRateClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Verified, contentDescription = null, tint = OasisEmerald)
                Text(
                    text = if (invoice != null) "فاتورة رسمية #${invoice.invoiceId.takeLast(6)} • ضمان 7 أيام"
                    else "فاتورة إلكترونية • ضمان 7 أيام سارٍ",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            val totalDisplay = invoice?.totalEgp ?: (ticket.repairTotalEgp + ticket.dispatchFeeEgp)
            Text(
                text = "${ticket.vehicleLabel} • ${ticket.faultCategory} • الإجمالي: $totalDisplay ج.م",
                style = MaterialTheme.typography.bodyMedium
            )
            if (invoice != null) {
                Text(
                    text = "إصلاح: ${invoice.repairAmountEgp} ج.م • قطع غيار: ${invoice.partsAmountEgp} ج.م • عربون: ${invoice.depositAmountEgp} ج.م • ضريبة: ${invoice.vatEgp} ج.م",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (ticket.customerRating != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = RescueAmber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("تقييمك: ${ticket.customerRating}/5 — ${ticket.ratingComment.orEmpty()}", style = MaterialTheme.typography.bodySmall)
                }
            } else {
                OutlinedButton(
                    onClick = onRateClick,
                    modifier = Modifier.height(48.dp).testTag("rate_service_button")
                ) {
                    Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("تقييم الصنايعي والخدمة")
                }
            }
        }
    }
}

@Composable
private fun PriceRow(label: String, value: String, emphasized: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = label,
            style = if (emphasized) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            text = value,
            style = if (emphasized) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            color = if (emphasized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun RatingDialog(
    onSubmit: (Int, String) -> Unit,
    onDismiss: () -> Unit
) {
    var stars by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تقييم الخدمة والالتزام بالموعد") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..5).forEach { value ->
                        FilterChip(
                            selected = stars >= value,
                            onClick = { stars = value },
                            label = { Text("$value★") }
                        )
                    }
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("ملاحظاتك عن الأمانة وجودة الإصلاح") },
                    keyboardOptions = BilingualInput.textOptions(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSubmit(stars, comment) }) { Text("حفظ التقييم") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
