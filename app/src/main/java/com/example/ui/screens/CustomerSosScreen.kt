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
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.TireRepair
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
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
import com.example.core.CAIRO_DISTRICTS
import com.example.core.DetectedLocation
import com.example.core.LocationHelper
import com.example.data.AiDiagnosisResult
import com.example.data.ChatMessage
import com.example.data.SosRequest
import com.example.data.SosStatus
import com.example.data.TechCandidate
import com.example.data.UiState
import com.example.data.Vehicle
import com.example.ui.components.LiveRouteTrackingCanvas
import com.example.ui.components.MaskedCallSheet
import com.example.ui.components.ObdScannerBottomSheet
import com.example.ui.components.ProtectedChatSheet
import com.example.ui.components.StatusPill
import com.example.ui.components.UberStyleSearchingCard
import com.example.ui.theme.IncidentCrimson
import com.example.ui.theme.NagdaNavy
import com.example.ui.theme.OasisEmerald
import com.example.ui.theme.RescueAmber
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
    onNotify: (String) -> Unit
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
    var chatForRequestId by remember { mutableStateOf<String?>(null) }
    var ratingForRequestId by remember { mutableStateOf<String?>(null) }

    val activeDistrict = CAIRO_DISTRICTS.firstOrNull { it.nameAr == selectedDistrict } ?: CAIRO_DISTRICTS.first()
    val activeVehicleLabel = vehicles.firstOrNull()?.fullLabel ?: "سيارة ملاكي (أضف سيارتك من تبويب المركبات)"

    val searchingTicket = sosRequests.firstOrNull { it.statusEnum == SosStatus.SEARCHING }
    val activeTicket = sosRequests.firstOrNull {
        it.statusEnum == SosStatus.ASSIGNED || it.statusEnum == SosStatus.ARRIVED
    }
    val latestCompleted = sosRequests.firstOrNull { it.statusEnum == SosStatus.COMPLETED }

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
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    NagdaNavy.copy(alpha = 0.90f),
                                    NagdaNavy.copy(alpha = 0.62f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill("اطمئن • نحن معك", OasisEmerald, Color.White)
                        StatusPill("القاهرة الكبرى", Color.White.copy(alpha = 0.22f), Color.White)
                    }
                    Column {
                        Text(
                            text = "سلامتك أولاً — نجدة إيجيبت جنبك",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.DirectionsCar, contentDescription = null, tint = RescueAmber, modifier = Modifier.size(16.dp))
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

        // Uber-style Searching & Countdown Card (shown right after submitting SOS)
        if (searchingTicket != null) {
            item {
                UberStyleSearchingCard(
                    ticket = searchingTicket,
                    onSelectTechnician = { candidate -> onAssignMatchedTech(searchingTicket, candidate) },
                    onCancelSearch = { onCancelSearch(searchingTicket) }
                )
            }
        }

        // Active Dispatch Live Tracking Card
        if (activeTicket != null) {
            item {
                ActiveSosTrackingCard(
                    ticket = activeTicket,
                    onCallClick = { showCallSheet = true },
                    onChatClick = { chatForRequestId = activeTicket.id },
                    onEscalateClick = { onEscalateDelay(activeTicket) },
                    onOpenMapClick = {
                        val lat = activeTicket.latitude ?: effectiveLat
                        val lng = activeTicket.longitude ?: effectiveLng
                        LocationHelper.openInGoogleMaps(context, lat, lng, "موقع السيارة - ${activeTicket.district}")
                    }
                )
            }
        }

        // Real GPS Auto-Location & Google Maps Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = OasisEmerald, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تحديد الموقع التلقائي (GPS)", style = MaterialTheme.typography.titleMedium)
                        }
                        if (detectedLocation != null) {
                            StatusPill("GPS مفعّل", OasisEmerald, Color.White)
                        }
                    }

                    Text(
                        text = if (detectedLocation != null) {
                            "الإحداثيات: ${"%.4f".format(effectiveLat)}, ${"%.4f".format(effectiveLng)} — أقرب منطقة: $selectedDistrict"
                        } else {
                            "فعّل تحديد الموقع الذاتي لإرسال مكان سيارتك الدقيق للفني عبر خرائط Google."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                            colors = ButtonDefaults.buttonColors(containerColor = OasisEmerald),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("detect_gps_button")
                        ) {
                            Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("موقعي الآن")
                        }
                        OutlinedButton(
                            onClick = {
                                val ok = LocationHelper.openInGoogleMaps(
                                    context,
                                    effectiveLat,
                                    effectiveLng,
                                    "نجدة إيجيبت - $selectedDistrict"
                                )
                                if (!ok) onNotify("تعذر فتح تطبيق الخرائط على هذا الجهاز.")
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("open_google_maps_button")
                        ) {
                            Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("خرائط Google")
                        }
                        OutlinedButton(
                            onClick = {
                                LocationHelper.shareLocation(context, effectiveLat, effectiveLng, selectedDistrict, landmarkText)
                            },
                            modifier = Modifier.height(48.dp).testTag("share_location_button")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "مشاركة الموقع", modifier = Modifier.size(18.dp))
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CAIRO_DISTRICTS.forEach { district ->
                            val selected = district.nameAr == selectedDistrict
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectDistrict(district.nameAr) },
                                label = { Text(district.nameAr) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NagdaNavy,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag("district_chip_${district.nameAr}")
                            )
                        }
                    }
                }
            }
        }

        // Multi-Modal SOS Request Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(22.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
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
                        Text("طلب استغاثة ذكي", style = MaterialTheme.typography.titleLarge)
                        StatusPill(
                            text = "وصول ~${activeDistrict.defaultSlaMinutes} دق",
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }

                    // Quick Fault Chips (includes ميكانيكا!)
                    Text("اختار العطل السريع:", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QUICK_FAULTS.forEach { item ->
                            FilterChip(
                                selected = selectedFault == item.label,
                                onClick = { selectedFault = item.label },
                                leadingIcon = {
                                    Icon(item.icon, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                label = { Text(item.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NagdaNavy,
                                    selectedLabelColor = Color.White,
                                    selectedLeadingIconColor = RescueAmber
                                ),
                                modifier = Modifier.testTag("fault_chip_${item.label}")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = landmarkText,
                        onValueChange = { landmarkText = it },
                        label = { Text("أقرب علامة مميزة أو محور مروري") },
                        placeholder = { Text("مثال: أمام سيتي ستارز / كوبري 6 أكتوبر") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("landmark_input")
                    )

                    OutlinedTextField(
                        value = descriptionText,
                        onValueChange = { descriptionText = it },
                        label = { Text("اوصف العطل بالعامية المصرية (أو بالصوت)") },
                        placeholder = { Text("مثال: فيه صوت تخبيط في الموتور والعربية بتقطع") },
                        minLines = 2,
                        maxLines = 4,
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
                        enabled = diagnosisState !is UiState.Loading,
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
                            Text("تشخيص ذكي وتقدير التكلفة (AI)")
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

        // Latest Completed Warranty Invoice
        if (latestCompleted != null) {
            item {
                CompletedWarrantyCard(
                    ticket = latestCompleted,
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
        RatingDialog(
            onSubmit = { stars, comment ->
                onRateTicket(ratingForRequestId!!, stars, comment)
                ratingForRequestId = null
            },
            onDismiss = { ratingForRequestId = null }
        )
    }
}

@Composable
private fun ActiveSosTrackingCard(
    ticket: SosRequest,
    onCallClick: () -> Unit,
    onChatClick: () -> Unit,
    onEscalateClick: () -> Unit,
    onOpenMapClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(22.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("تتبع النجدة اللحظي", style = MaterialTheme.typography.titleLarge)
                StatusPill(
                    text = if (ticket.delayedFlag) "إنذار تأخير • غرفة العمليات" else ticket.statusEnum.labelAr,
                    containerColor = when {
                        ticket.delayedFlag -> IncidentCrimson
                        ticket.statusEnum == SosStatus.ARRIVED -> OasisEmerald
                        else -> TransitBlue
                    },
                    contentColor = Color.White
                )
            }

            LiveRouteTrackingCanvas(
                districtName = ticket.district,
                etaMinutes = (ticket.assignedTechEtaMin ?: ticket.slaDeadlineMinutes).toInt(),
                statusArrived = ticket.statusEnum == SosStatus.ARRIVED
            )

            // Extra badges for OBD2 / Media / GPS
            if (!ticket.obdCodes.isNullOrBlank() || !ticket.mediaSummary.isNullOrBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ticket.mediaSummary?.let {
                        StatusPill("مرفق: $it", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    ticket.obdCodes?.let {
                        StatusPill("OBD2: ${it.take(18)}", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                    }
                }
            }

            // 4-Digit Arrival OTP highlight
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("كود التحقق عند الوصول (OTP)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "لا تُعطِ الكود للفني إلا عند وصوله فعلياً بجانب سيارتك",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                        )
                    }
                    Surface(color = NagdaNavy, shape = RoundedCornerShape(10.dp)) {
                        Text(
                            text = ticket.arrivalOtp,
                            style = MaterialTheme.typography.headlineSmall,
                            color = RescueAmber,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp).testTag("customer_arrival_otp")
                        )
                    }
                }
            }

            Text(
                text = "${ticket.assignedTechName ?: "فني طوارئ"} • ${ticket.assignedTechPhoneMasked ?: "010••••4821"}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onCallClick,
                    colors = ButtonDefaults.buttonColors(containerColor = OasisEmerald),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("masked_call_button")
                ) {
                    Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("اتصال")
                }
                OutlinedButton(
                    onClick = onChatClick,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("open_chat_button")
                ) {
                    Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("محادثة")
                }
                OutlinedButton(
                    onClick = onOpenMapClick,
                    modifier = Modifier.height(48.dp).testTag("active_open_map_button")
                ) {
                    Icon(Icons.Rounded.Map, contentDescription = "خرائط Google", modifier = Modifier.size(18.dp))
                }
                OutlinedButton(
                    onClick = onEscalateClick,
                    modifier = Modifier.height(48.dp).testTag("escalate_ops_button")
                ) {
                    Icon(Icons.Rounded.SupportAgent, contentDescription = "تدخل الإدارة", tint = IncidentCrimson, modifier = Modifier.size(18.dp))
                }
            }
        }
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
                Text("فاتورة إلكترونية • ضمان 7 أيام سارٍ", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                text = "${ticket.vehicleLabel} • ${ticket.faultCategory} • الإجمالي: ${ticket.repairTotalEgp + ticket.dispatchFeeEgp} ج.م",
                style = MaterialTheme.typography.bodyMedium
            )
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
