package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.ScooterDeepLinker
import com.example.core.ScooterProvider
import com.example.data.ChatMessage
import com.example.data.KycStatus
import com.example.data.SosRequest
import com.example.data.SosStatus
import com.example.data.SubscriptionTier
import com.example.data.UserProfile
import com.example.data.WalletTransaction
import com.example.core.BilingualInput
import com.example.core.LocationHelper
import com.example.core.ParsedVehicleSticker
import com.example.core.QrCodeUtils
import com.example.data.AppConfigStore
import com.example.data.AppEdition
import com.example.data.ExtendedProfileStore
import com.example.data.VehiclePrivacySettings
import com.example.data.VehiclePrivacyStore
import com.example.ui.components.DiagnosisPrepBriefCard
import com.example.ui.components.FaultVoiceReadoutButton
import com.example.ui.components.ProtectedChatSheet
import com.example.ui.components.PublicCarContactScreen
import com.example.ui.components.QrArrivalScannerScreen
import com.example.ui.components.RegisteredMerchantListing
import com.example.ui.components.SparePartsLookupScreen
import com.example.ui.components.StatusPill
import com.example.ui.components.TechnicianAcceptedSosManagementScreen
import com.example.ui.components.TechnicianResponseCountdownScreen
import com.example.ui.theme.EmergencyRed
import com.example.ui.theme.IncidentCrimson
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoCharcoal
import com.example.ui.theme.MonoWhite
import com.example.ui.theme.NagdaGradients
import com.example.ui.theme.NagdaNavy
import com.example.ui.theme.OasisEmerald
import com.example.ui.theme.PremiumGold
import com.example.ui.theme.PremiumGoldBright
import com.example.ui.theme.PremiumGoldSoft
import com.example.ui.theme.RescueAmber
import com.example.ui.theme.RoleTechBlue
import com.example.ui.theme.RouteEmerald
import com.example.ui.theme.RouteEmeraldDark
import com.example.ui.theme.RouteEmeraldSoft
import com.example.ui.theme.TransitBlue
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay

@Composable
fun TechnicianProScreen(
    profile: UserProfile?,
    sosRequests: List<SosRequest>,
    chatMessages: List<ChatMessage>,
    transactions: List<WalletTransaction>,
    onAcceptSos: (SosRequest) -> Unit,
    onVerifyQr: (SosRequest, String) -> Boolean,
    onVerifyOtp: (SosRequest, String) -> Boolean,
    onCompleteJob: (SosRequest, Long) -> Unit,
    onSendChat: (requestId: String, text: String) -> Unit,
    onUploadKyc: () -> Unit,
    onSelectTier: (SubscriptionTier) -> Unit,
    onTopUpWallet: (Long) -> Unit,
    onWithdrawWallet: (Long, String) -> Unit = { _, _ -> },
    onNotify: (String) -> Unit,
    onOpenChatTicket: ((String) -> Unit)? = null,
    onToggleAvailability: ((String) -> Unit)? = null,
    cloudMerchantListings: List<RegisteredMerchantListing> = emptyList(),
    onCreateAtomicMerchantOrder: ((merchantId: String, productId: String, qty: Int, relatedTicketId: String?, onResult: (Result<String>) -> Unit) -> Unit)? = null
) {
    val context = LocalContext.current
    val privacyStore = remember(context) { VehiclePrivacyStore(context) }
    val configStore = remember(context) { AppConfigStore(context) }
    val profileStore = remember(context) { ExtendedProfileStore(context) }
    val controlConfig by configStore.config.collectAsStateWithLifecycle()
    var techExtProfile by remember(context, profile?.displayName) {
        mutableStateOf(
            profileStore.load(
                edition = AppEdition.TECHNICIAN,
                fallbackName = profile?.displayName ?: "أحمد",
                fallbackContact = "",
                fallbackDistrict = "مدينة نصر"
            )
        )
    }
    var otpTarget by remember { mutableStateOf<SosRequest?>(null) }
    var qrScannerTarget by remember { mutableStateOf<SosRequest?>(null) }
    var publicStickerTarget by remember { mutableStateOf<ParsedVehicleSticker?>(null) }
    var completeTarget by remember { mutableStateOf<SosRequest?>(null) }
    var rateCustomerTarget by remember { mutableStateOf<SosRequest?>(null) }
    var chatTarget by remember { mutableStateOf<SosRequest?>(null) }
    var showWithdrawDialog by remember { mutableStateOf(false) }
    var selectedScooter by remember { mutableStateOf(ScooterProvider.UBER_SCOOTER) }
    var declinedIds by remember { mutableStateOf(setOf<String>()) }
    var reviewTicketId by remember { mutableStateOf<String?>(null) }
    var managedTicketId by remember { mutableStateOf<String?>(null) }
    var partsLookupTicket by remember { mutableStateOf<SosRequest?>(null) }
    var autoPromptedIds by remember { mutableStateOf(setOf<String>()) }

    val kycPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUploadKyc()
        }
    }

    val openTickets = sosRequests.filter {
        (it.statusEnum == SosStatus.SEARCHING ||
            it.statusEnum == SosStatus.WAITING ||
            it.statusEnum == SosStatus.ASSIGNED ||
            it.statusEnum == SosStatus.ACCEPTED ||
            it.statusEnum == SosStatus.ARRIVED ||
            it.statusEnum == SosStatus.IN_PROGRESS) &&
            it.id !in declinedIds
    }
    val incomingSearchingTicket = openTickets.firstOrNull {
        it.statusEnum == SosStatus.SEARCHING || it.statusEnum == SosStatus.WAITING
    }

    LaunchedEffect(incomingSearchingTicket?.id) {
        val nextId = incomingSearchingTicket?.id ?: return@LaunchedEffect
        if (nextId !in autoPromptedIds) {
            autoPromptedIds = autoPromptedIds + nextId
            reviewTicketId = nextId
        }
    }

    LaunchedEffect(chatTarget?.id) {
        chatTarget?.id?.let { onOpenChatTicket?.invoke(it) }
    }

    val lookupTicket = partsLookupTicket
    if (lookupTicket != null) {
        SparePartsLookupScreen(
            ticket = lookupTicket,
            onBack = { partsLookupTicket = null },
            onSendToScooter = { merchantName, partName ->
                val msg = ScooterDeepLinker.launchScooter(
                    context = context,
                    provider = selectedScooter,
                    districtName = lookupTicket.district,
                    pickupLabel = "$merchantName ($partName)",
                    isPartsRunner = true
                )
                onNotify(msg)
            },
            onNotify = onNotify,
            cloudListings = cloudMerchantListings,
            onCreateAtomicOrder = onCreateAtomicMerchantOrder
        )
        return
    }

    // External Public Contact Screen fallback if tech scans an unlinked car sticker
    val externalSticker = publicStickerTarget
    if (externalSticker != null) {
        PublicCarContactScreen(
            sticker = externalSticker,
            privacySettings = VehiclePrivacySettings(),
            privacyStore = privacyStore,
            onBack = { publicStickerTarget = null },
            onNotify = onNotify
        )
        return
    }

    // Full-screen CameraX dual-mode QR arrival scanner
    val scannerTicket = qrScannerTarget
    if (scannerTicket != null) {
        QrArrivalScannerScreen(
            expectedTicketId = scannerTicket.id,
            vehicleLabel = scannerTicket.vehicleLabel,
            onQrDecoded = { payload ->
                val permanentSticker = QrCodeUtils.parseVehicleStickerPayload(payload)
                if (permanentSticker != null) {
                    if (scannerTicket.statusEnum == SosStatus.ASSIGNED || scannerTicket.statusEnum == SosStatus.ACCEPTED) {
                        val candidateOtp = scannerTicket.arrivalOtp
                        val hasLocalPlainOtp = candidateOtp.length == 4 && candidateOtp.all(Char::isDigit)
                        if (hasLocalPlainOtp) {
                            val ok = onVerifyOtp(scannerTicket, candidateOtp)
                            if (ok) {
                                qrScannerTarget = null
                                managedTicketId = scannerTicket.id
                                onNotify("تم تأكيد الوصول عبر استيكر السيارة الدائم (${permanentSticker.memberCode}) ✓")
                            }
                        } else {
                            // Cloud mode masks arrivalOtp from technicians for security; prompt manual 4-digit OTP or arrival QR.
                            qrScannerTarget = null
                            otpTarget = scannerTicket
                            onNotify("تم التعرف على استيكر (${permanentSticker.memberCode}). أدخل كود الوصول (OTP) الظاهر على هاتف العميل.")
                        }
                    } else {
                        qrScannerTarget = null
                        publicStickerTarget = permanentSticker
                    }
                } else {
                    val ok = onVerifyQr(scannerTicket, payload)
                    if (ok) {
                        qrScannerTarget = null
                        managedTicketId = scannerTicket.id
                    }
                }
            },
            onFallbackManualOtp = {
                qrScannerTarget = null
                otpTarget = scannerTicket
            },
            onDismiss = { qrScannerTarget = null }
        )
        return
    }

    val reviewTicket = openTickets.firstOrNull {
        it.id == reviewTicketId && (it.statusEnum == SosStatus.SEARCHING || it.statusEnum == SosStatus.WAITING)
    }
    if (reviewTicket != null) {
        TechnicianResponseCountdownScreen(
            ticket = reviewTicket,
            onAccept = { req ->
                reviewTicketId = null
                onAcceptSos(req)
                managedTicketId = req.id
            },
            onDecline = { req ->
                reviewTicketId = null
                declinedIds = declinedIds + req.id
                onNotify("تم رفض الطلب وتحويله لأقرب فني آخر متاح.")
            },
            onOpenMap = { req ->
                val lat = req.latitude ?: 30.0511
                val lng = req.longitude ?: 31.3656
                LocationHelper.openInGoogleMaps(context, lat, lng, "موقع العميل - ${req.district}")
            },
            onDismiss = { reviewTicketId = null }
        )
        return
    }

    // Automatically route technician to the full Accepted SOS Management screen after approval
    val managedTicket = openTickets.firstOrNull {
        it.id == managedTicketId && (
            it.statusEnum == SosStatus.ASSIGNED ||
                it.statusEnum == SosStatus.ACCEPTED ||
                it.statusEnum == SosStatus.ARRIVED ||
                it.statusEnum == SosStatus.IN_PROGRESS
            )
    }
    if (managedTicket != null) {
        TechnicianAcceptedSosManagementScreen(
            ticket = managedTicket,
            chatCount = chatMessages.count { it.requestId == managedTicket.id },
            onScanCustomerQr = { qrScannerTarget = managedTicket },
            onManualOtp = { otpTarget = managedTicket },
            onCompleteJob = { completeTarget = managedTicket },
            onOpenChat = { chatTarget = managedTicket },
            onOpenMap = {
                val lat = managedTicket.latitude ?: 30.0511
                val lng = managedTicket.longitude ?: 31.3656
                LocationHelper.openInGoogleMaps(context, lat, lng, "موقع العميل - ${managedTicket.district}")
            },
            onLaunchScooter = {
                val msg = ScooterDeepLinker.launchScooter(
                    context = context,
                    provider = selectedScooter,
                    districtName = managedTicket.district
                )
                onNotify(msg)
            },
            onPartsRunner = {
                partsLookupTicket = managedTicket
            },
            onBack = { managedTicketId = null }
        )
        if (otpTarget != null) {
            var code by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { otpTarget = null },
                title = { Text("تأكيد الوصول الفعلي (OTP)") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("أدخل الكود المكون من 4 أرقام الظاهر على شاشة هاتف العميل لصرف عربون الانتقال.")
                        OutlinedTextField(
                            value = code,
                            onValueChange = { code = BilingualInput.filterDigits(it, 4) },
                            label = { Text("كود الوصول (4 أرقام)") },
                            singleLine = true,
                            keyboardOptions = BilingualInput.numberOptions(),
                            modifier = Modifier.fillMaxWidth().testTag("otp_entry_field")
                        )
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        if (onVerifyOtp(otpTarget!!, code)) otpTarget = null
                    }) { Text("تأكيد") }
                },
                dismissButton = {
                    TextButton(onClick = { otpTarget = null }) { Text("إلغاء") }
                }
            )
        }
        if (completeTarget != null) {
            var amount by remember { mutableStateOf("450") }
            AlertDialog(
                onDismissRequest = { completeTarget = null },
                title = { Text("إغلاق الفاتورة وتوزيع المدفوعات") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("أدخل قيمة الإصلاح النهائية (ج.م). تُخصم عمولة المنصة 15% تلقائياً ويُفعّل ضمان 7 أيام للعميل.")
                        OutlinedTextField(
                            value = amount,
                            onValueChange = { amount = BilingualInput.filterDigits(it) },
                            label = { Text("قيمة الإصلاح (ج.م)") },
                            singleLine = true,
                            keyboardOptions = BilingualInput.numberOptions(),
                            modifier = Modifier.fillMaxWidth().testTag("repair_total_field")
                        )
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        val doneTicket = completeTarget!!
                        onCompleteJob(doneTicket, amount.toLongOrNull() ?: 450L)
                        completeTarget = null
                        managedTicketId = null
                        rateCustomerTarget = doneTicket
                    }) { Text("إغلاق وتفعيل الضمان") }
                },
                dismissButton = {
                    TextButton(onClick = { completeTarget = null }) { Text("إلغاء") }
                }
            )
        }
        if (chatTarget != null) {
            val target = chatTarget!!
            ProtectedChatSheet(
                messages = chatMessages.filter { it.requestId == target.id },
                senderRole = "TECHNICIAN",
                ticket = target,
                allowRoleSwitch = false,
                onSend = { _, text -> onSendChat(target.id, text) },
                onDismiss = { chatTarget = null }
            )
        }
        return
    }

    // Countdown tick for 5-minute auto-reassign indicator
    var secondsTick by remember { mutableIntStateOf(298) }
    LaunchedEffect(openTickets.isNotEmpty()) {
        while (openTickets.isNotEmpty() && secondsTick > 0) {
            delay(1000L)
            secondsTick--
        }
    }

    val kycEnum = KycStatus.entries.firstOrNull { it.name == profile?.kycStatus } ?: KycStatus.VERIFIED
    val tierEnum = SubscriptionTier.entries.firstOrNull { it.name == profile?.subscriptionTier } ?: SubscriptionTier.GOLD

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Friendly Greeting Header + Emerald Availability Toggle + Balance Pill (Image 2)
        item {
            val firstName = (techExtProfile.fullName.ifBlank { profile?.displayName ?: "أحمد" })
                .replace("م.", "")
                .trim()
                .split(" ")
                .firstOrNull()
                .orEmpty()
                .ifBlank { "أحمد" }
            val balance = profile?.walletBalanceEgp ?: 2850L
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                .background(RoleTechBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = MonoWhite, modifier = Modifier.size(26.dp))
                        }
                        Column {
                            Text(
                                text = "أهلاً يا أسطى $firstName",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "${techExtProfile.techExperienceYears.ifBlank { "فني معتمد" }} • تقييم ★ ${configStore.averageRatingFor("CUSTOMER_TO_TECH", profile?.rating?.toDouble() ?: 4.9)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        color = PremiumGoldSoft,
                        shape = RoundedCornerShape(50.dp),
                        border = BorderStroke(1.dp, PremiumGold.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = "رصيدك: $balance ج.م",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MonoBlack,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                // Giant Emerald Availability Pill Toggle (Image 2)
                Surface(
                    color = if (techExtProfile.techAvailable) RouteEmerald else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(50.dp),
                    onClick = {
                        val updated = techExtProfile.copy(techAvailable = !techExtProfile.techAvailable)
                        techExtProfile = updated
                        profileStore.save(AppEdition.TECHNICIAN, updated)
                        onToggleAvailability?.invoke(if (updated.techAvailable) "AVAILABLE" else "OFFLINE")
                        onNotify(
                            if (updated.techAvailable) "أنت متاح الآن لاستقبال طلبات الاستغاثة ✓"
                            else "تم إيقاف استقبال الطلبات مؤقتاً."
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("tech_availability_toggle")
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(if (techExtProfile.techAvailable) MonoWhite else EmergencyRed)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (techExtProfile.techAvailable) "أنت متاح الآن ✓ (اضغط للراحة)" else "غير متاح الآن (اضغط للتشغيل)",
                            color = if (techExtProfile.techAvailable) MonoWhite else MonoBlack,
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
            }
        }

        // Matte-Black + Gold Border Wallet & Earnings Card (Image 2)
        item {
            val balance = profile?.walletBalanceEgp ?: 2850L
            val pendingEscrow = openTickets.sumOf { it.dispatchFeeEgp }
            Card(
                colors = CardDefaults.cardColors(containerColor = RoleTechBlue),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.5.dp, PremiumGold.copy(alpha = 0.7f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth().testTag("tech_gold_wallet_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(NagdaGradients.TechnicianBlueCard)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "الرصيد القابل للسحب",
                            style = MaterialTheme.typography.titleSmall,
                            color = MonoWhite.copy(alpha = 0.85f)
                        )
                        Icon(
                            Icons.Rounded.AccountBalanceWallet,
                            contentDescription = null,
                            tint = PremiumGoldBright
                        )
                    }
                    Text(
                        text = "$balance.00 ج.م",
                        fontSize = 36.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PremiumGoldBright
                    )
                    Text(
                        text = "رصيد معلق (بلاغات جارية): $pendingEscrow ج.م",
                        style = MaterialTheme.typography.bodySmall,
                        color = MonoWhite.copy(alpha = 0.72f)
                    )
                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(14.dp),
                        onClick = { showWithdrawDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("tech_withdraw_now_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(NagdaGradients.MetallicGoldButton),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "سحب الأرباح الآن",
                                color = MonoBlack,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp
                            )
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                tint = MonoBlack,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Approved Payout Method Card (InstaPay / Vodafone Cash)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("وسيلة السحب المعتمدة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        TextButton(onClick = { showWithdrawDialog = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تعديل")
                        }
                    }
                    Surface(
                        color = MonoCharcoal,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = controlConfig.defaultPaymentMethod,
                                color = MonoWhite,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "موثق", tint = RouteEmerald, modifier = Modifier.size(20.dp))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onTopUpWallet(500L) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("wallet_topup_button")
                        ) {
                            Icon(Icons.Rounded.AddCard, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("شحن 500 ج.م")
                        }
                        OutlinedButton(
                            onClick = {
                                kycPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("kyc_upload_button")
                        ) {
                            Icon(Icons.Rounded.Badge, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تحديث التوثيق")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(SubscriptionTier.SILVER, SubscriptionTier.GOLD).forEach { tier ->
                            FilterChip(
                                selected = tierEnum == tier,
                                onClick = { onSelectTier(tier) },
                                label = { Text("${tier.labelAr} (${tier.monthlyEgp} ج.م)") },
                                modifier = Modifier.testTag("tier_${tier.name}")
                            )
                        }
                    }
                }
            }
        }

        // Scooter Deep Link Selector
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.TwoWheeler, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("الربط الذكي بتطبيقات السكوتر السريع", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ScooterProvider.entries.forEach { provider ->
                            FilterChip(
                                selected = selectedScooter == provider,
                                onClick = { selectedScooter = provider },
                                label = { Text(provider.displayName) }
                            )
                        }
                    }
                    Text(
                        text = "يملأ التطبيق نقطة الانطلاق والوصول تلقائياً (Deep Link) لتفادي زحام القاهرة أو إحضار قطعة غيار.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }
            }
        }

        // Urgent Incoming SOS Queue
        item {
            Text("نداءات الاستغاثة القريبة (${openTickets.size})", style = MaterialTheme.typography.titleLarge)
        }

        if (openTickets.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = OasisEmerald, modifier = Modifier.size(36.dp))
                        Text("لا توجد طلبات طوارئ مفتوحة الآن", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "عند وصول طلب استغاثة جديد من عميل قريب ستظهر شاشة العد التنازلي والتشخيص الكامل والأدوات وقطع الغيار المطلوبة تلقائياً للموافقة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(openTickets, key = { it.id }) { ticket ->
                val min = secondsTick / 60
                val sec = secondsTick % 60
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = "عاجل • ${ticket.faultCategory}",
                                containerColor = if (ticket.delayedFlag) IncidentCrimson else RescueAmber,
                                contentColor = Color.White
                            )
                            StatusPill(
                                text = "SLA: ${ticket.slaDeadlineMinutes} دق • بونص +50 ج.م",
                                containerColor = TransitBlue.copy(alpha = 0.14f),
                                contentColor = TransitBlue
                            )
                        }

                        Text("${ticket.vehicleLabel} — ${ticket.district}", style = MaterialTheme.typography.titleMedium)
                        Text(ticket.landmark, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                        // Full Diagnosis + Required Tools + Suggested Spare Parts brief
                        DiagnosisPrepBriefCard(
                            ticket = ticket,
                            headerTitle = "التشخيص الكامل والأدوات وقطع الغيار",
                            onOpenMapClick = {
                                val lat = ticket.latitude ?: 30.0511
                                val lng = ticket.longitude ?: 31.3656
                                LocationHelper.openInGoogleMaps(context, lat, lng, "موقع العميل - ${ticket.district}")
                            }
                        )

                        // Real Arabic TextToSpeech readout right on queue card (Image 2)
                        FaultVoiceReadoutButton(ticket = ticket)

                        if (ticket.statusEnum == SosStatus.SEARCHING || ticket.statusEnum == SosStatus.WAITING) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        onAcceptSos(ticket)
                                        managedTicketId = ticket.id
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("inline_accept_sos_${ticket.id}")
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("موافق وقبول")
                                }
                                OutlinedButton(
                                    onClick = { reviewTicketId = ticket.id },
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("open_countdown_review_${ticket.id}")
                                ) {
                                    Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("شاشة العد التنازلي")
                                }
                            }
                        } else {
                            Button(
                                onClick = { managedTicketId = ticket.id },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_managed_sos_${ticket.id}")
                            ) {
                                Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("إدارة الاستغاثة ومسح QR العميل")
                            }
                        }

                        // Auto-reassign 5-minute warning
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Timer, contentDescription = null, tint = IncidentCrimson, modifier = Modifier.size(16.dp))
                            Text(
                                text = "حماية السحب التلقائي (GPS): ${"%02d:%02d".format(min, sec)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = IncidentCrimson
                            )
                        }

                        // Scooter deep link buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val msg = ScooterDeepLinker.launchScooter(
                                        context = context,
                                        provider = selectedScooter,
                                        districtName = ticket.district
                                    )
                                    onNotify(msg)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NagdaNavy),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("launch_scooter_button")
                            ) {
                                Icon(Icons.Rounded.TwoWheeler, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("اطلب سكوتر")
                            }
                            OutlinedButton(
                                onClick = {
                                    val msg = ScooterDeepLinker.launchScooter(
                                        context = context,
                                        provider = selectedScooter,
                                        districtName = ticket.district,
                                        pickupLabel = "أقرب محل قطع غيار متعاقد",
                                        isPartsRunner = true
                                    )
                                    onNotify(msg)
                                },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("parts_runner_button")
                            ) {
                                Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("قطعة غيار")
                            }
                        }

                        // Direct Chat with Customer button
                        val msgCount = chatMessages.count { it.requestId == ticket.id }
                        OutlinedButton(
                            onClick = { chatTarget = ticket },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("tech_chat_customer_button")
                        ) {
                            Icon(Icons.Rounded.Chat, contentDescription = null, tint = OasisEmerald, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (msgCount > 0) "محادثة العميل ($msgCount رسالة)" else "محادثة العميل الآن",
                                color = OasisEmerald
                            )
                        }

                        // QR Scan / OTP Verification or Complete Job
                        if (ticket.statusEnum != SosStatus.ARRIVED && ticket.statusEnum != SosStatus.IN_PROGRESS) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { qrScannerTarget = ticket },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("scan_qr_button_${ticket.id}")
                                ) {
                                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("مسح QR الوصول")
                                }
                                OutlinedButton(
                                    onClick = { otpTarget = ticket },
                                    modifier = Modifier.height(48.dp).testTag("verify_otp_button")
                                ) {
                                    Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("OTP")
                                }
                            }
                            var showExcuseDialog by remember(ticket.id) { mutableStateOf(false) }
                            var excuseDesc by remember(ticket.id) { mutableStateOf("") }
                            val excuseScope = rememberCoroutineScope()
                            OutlinedButton(
                                onClick = { showExcuseDialog = true },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("submit_excuse_button_${ticket.id}")
                            ) {
                                Text("تقديم عذر طارئ للإدارة (تحت المراجعة)")
                            }
                            if (showExcuseDialog) {
                                AlertDialog(
                                    onDismissRequest = { showExcuseDialog = false },
                                    title = { Text("تقديم عذر تأخر طارئ") },
                                    text = {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text("تقديم العذر لا يُلغي الغرامة تلقائياً؛ يخضع لمراجعة الإدارة.")
                                            OutlinedTextField(
                                                value = excuseDesc,
                                                onValueChange = { excuseDesc = it.take(500) },
                                                label = { Text("اشرح الظرف الطارئ (10 أحرف على الأقل)") },
                                                minLines = 2
                                            )
                                        }
                                    },
                                    confirmButton = {
                                        Button(
                                            onClick = {
                                                val desc = excuseDesc.trim()
                                                if (desc.length < 10) {
                                                    onNotify("يرجى كتابة شرح مفصل لا يقل عن 10 أحرف.")
                                                    return@Button
                                                }
                                                showExcuseDialog = false
                                                excuseScope.launch {
                                                    val res = com.example.data.NagdaFunctionsClient().submitLateArrivalExcuse(
                                                        ticketId = ticket.id,
                                                        reasonCode = "SERIOUS_TRAFFIC_INCIDENT",
                                                        description = desc
                                                    )
                                                    res.onSuccess {
                                                        onNotify("تم إرسال العذر الطارئ للإدارة للمراجعة.")
                                                    }.onFailure { err ->
                                                        onNotify(err.localizedMessage ?: "تعذر إرسال العذر الطارئ حالياً.")
                                                    }
                                                }
                                            },
                                            modifier = Modifier.testTag("confirm_submit_excuse_button")
                                        ) {
                                            Text("إرسال للمراجعة")
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { showExcuseDialog = false }) {
                                            Text("إغلاق")
                                        }
                                    }
                                )
                            }
                        } else {
                            Button(
                                onClick = { completeTarget = ticket },
                                colors = ButtonDefaults.buttonColors(containerColor = OasisEmerald),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("complete_job_button")
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("إغلاق الفاتورة وتفعيل ضمان 7 أيام")
                            }
                        }
                    }
                }
            }
        }

        // Clean Transaction & Released Escrow Ledger (Image 2 style)
        item {
            Text(
                text = "سجل المعاملات والعربون المفكوك",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold
            )
        }
        items(transactions.take(6), key = { it.id }) { tx ->
            val positive = tx.amountEgp >= 0
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(if (positive) RouteEmerald else MonoBlack),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (positive) Icons.Rounded.Add else Icons.Rounded.NorthEast,
                                contentDescription = null,
                                tint = MonoWhite,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(tx.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            Surface(
                                color = if (positive) RouteEmeraldSoft else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = if (positive) "مكتمل ✓" else "تم التحويل ✓",
                                    color = if (positive) RouteEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "${if (positive) "+" else ""}${tx.amountEgp} ج.م",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (positive) RouteEmerald else MonoBlack,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }

    if (showWithdrawDialog) {
        var amountStr by remember { mutableStateOf("500") }
        val options = listOf("إنستاباي (InstaPay)", "فودافون كاش", "حساب بنكي (IBAN)")
        var chosen by remember { mutableStateOf(controlConfig.defaultPaymentMethod.takeIf { it in options } ?: options.first()) }
        AlertDialog(
            onDismissRequest = { showWithdrawDialog = false },
            title = { Text("سحب الأرباح الفوري", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("اختر وسيلة السحب والمبلغ المطلوب تحويله فوراً:")
                    options.forEach { opt ->
                        Surface(
                            color = if (chosen == opt) MonoBlack else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (chosen == opt) PremiumGold else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth().clickable { chosen = opt }
                        ) {
                            Text(
                                text = opt,
                                color = if (chosen == opt) MonoWhite else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = BilingualInput.filterDigits(it, 6) },
                        label = { Text("المبلغ المطلوب (ج.م)") },
                        singleLine = true,
                        keyboardOptions = BilingualInput.numberOptions(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        configStore.setDefaultPaymentMethod(chosen)
                        onWithdrawWallet(amountStr.toLongOrNull() ?: 500L, chosen)
                        showWithdrawDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PremiumGold, contentColor = MonoBlack)
                ) { Text("تأكيد السحب الآن", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showWithdrawDialog = false }) { Text("إلغاء") }
            }
        )
    }

    if (otpTarget != null) {
        var code by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { otpTarget = null },
            title = { Text("تأكيد الوصول الفعلي (OTP)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("أدخل الكود المكون من 4 أرقام الظاهر على شاشة هاتف العميل لصرف عربون الانتقال.")
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = BilingualInput.filterDigits(it, 4) },
                        label = { Text("كود الوصول (4 أرقام)") },
                        singleLine = true,
                        keyboardOptions = BilingualInput.numberOptions(),
                        modifier = Modifier.fillMaxWidth().testTag("otp_entry_field")
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (onVerifyOtp(otpTarget!!, code)) otpTarget = null
                }) { Text("تأكيد") }
            },
            dismissButton = {
                TextButton(onClick = { otpTarget = null }) { Text("إلغاء") }
            }
        )
    }

    if (completeTarget != null) {
        var amount by remember { mutableStateOf("450") }
        AlertDialog(
            onDismissRequest = { completeTarget = null },
            title = { Text("إغلاق الفاتورة وتوزيع المدفوعات") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("أدخل قيمة الإصلاح النهائية (ج.م). تُخصم عمولة المنصة 15% تلقائياً ويُفعّل ضمان 7 أيام للعميل.")
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = BilingualInput.filterDigits(it) },
                        label = { Text("قيمة الإصلاح (ج.م)") },
                        singleLine = true,
                        keyboardOptions = BilingualInput.numberOptions(),
                        modifier = Modifier.fillMaxWidth().testTag("repair_total_field")
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val doneTicket = completeTarget!!
                    onCompleteJob(doneTicket, amount.toLongOrNull() ?: 450L)
                    completeTarget = null
                    rateCustomerTarget = doneTicket
                }) { Text("إغلاق وتفعيل الضمان") }
            },
            dismissButton = {
                TextButton(onClick = { completeTarget = null }) { Text("إلغاء") }
            }
        )
    }

    if (rateCustomerTarget != null) {
        val ratedTicket = rateCustomerTarget!!
        var stars by remember { mutableIntStateOf(5) }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rateCustomerTarget = null },
            title = { Text("تقييم العميل", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("قيّم تعاون العميل وسهولة التواصل للطلب ${ratedTicket.vehicleLabel}:")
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
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("ملاحظة سريعة عن العميل (اختياري)") },
                        keyboardOptions = BilingualInput.textOptions(),
                        modifier = Modifier.fillMaxWidth().testTag("tech_rate_customer_comment")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        configStore.submitMutualRating(
                            ticketId = ratedTicket.id,
                            direction = "TECH_TO_CUSTOMER",
                            targetName = "عميل • ${ratedTicket.vehicleLabel}",
                            stars = stars,
                            comment = note
                        )
                        rateCustomerTarget = null
                        onNotify("شكراً لك! تم تسجيل تقييم العميل ($stars★) بنجاح.")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RouteEmerald, contentColor = MonoWhite),
                    modifier = Modifier.testTag("tech_submit_customer_rating_button")
                ) { Text("إرسال التقييم") }
            },
            dismissButton = {
                TextButton(onClick = { rateCustomerTarget = null }) { Text("تخطي") }
            }
        )
    }

    if (chatTarget != null) {
        val target = chatTarget!!
        ProtectedChatSheet(
            messages = chatMessages.filter { it.requestId == target.id },
            senderRole = "TECHNICIAN",
            ticket = target,
            allowRoleSwitch = false,
            onSend = { _, text -> onSendChat(target.id, text) },
            onDismiss = { chatTarget = null }
        )
    }
}
