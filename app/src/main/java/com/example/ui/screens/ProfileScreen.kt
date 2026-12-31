package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContactPhone
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.SocialAuthProvider
import com.example.auth.onSocialProviderSignInClicked
import com.example.core.BilingualInput
import com.example.core.CAIRO_DISTRICTS
import com.example.core.ParsedVehicleSticker
import com.example.core.QrCodeUtils
import com.example.core.StickerAlertNotifier
import com.example.data.AiCatalogStore
import com.example.data.AppConfigStore
import com.example.data.AppEdition
import com.example.data.DEFAULT_TECH_SKILL_OPTIONS
import com.example.data.ExtendedProfile
import com.example.data.ExtendedProfileStore
import com.example.data.FuelType
import com.example.data.InvoiceDoc
import com.example.data.SosRequest
import com.example.data.SosStatus
import com.example.data.Vehicle
import com.example.data.VehiclePrivacySettings
import com.example.data.VehiclePrivacyStore
import com.example.ui.components.AccountSupportLegalCard
import com.example.ui.components.CarStickerGeneratorDialog
import com.example.ui.components.IncomingStickerCallModal
import com.example.ui.components.NagdaLogo
import com.example.ui.components.PublicCarContactScreen
import com.example.ui.components.ReferralRewardsCard
import com.example.ui.components.UniversalPaymentMethodsCard
import com.example.ui.theme.EmergencyRed
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoWhite
import com.example.ui.theme.NagdaGradients
import com.example.ui.theme.PremiumGold
import com.example.ui.theme.PremiumGoldBright
import com.example.ui.theme.RouteEmerald

private val CONTACT_METHODS = listOf("واتساب", "مكالمة", "SMS", "بريد إلكتروني")
private val CUSTOMER_PAYMENT_METHODS = listOf("كاش", "إنستاباي", "فودافون كاش", "بطاقة بنكية")
private val PAYOUT_METHODS = listOf("إنستاباي", "فودافون كاش", "حساب بنكي", "تحويل بريدي")
private val TECH_VEHICLES = listOf("موتوسيكل سريع", "فان خدمة", "ونش إنقاذ")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    edition: AppEdition,
    userDisplayName: String,
    userContact: String,
    isGuestMode: Boolean,
    vehicles: List<Vehicle>,
    sosRequests: List<SosRequest>,
    onSaveProfileIdentity: (displayName: String, phone: String, district: String) -> Unit,
    onAddVehicle: (brand: String, model: String, year: Long, fuelType: String, plateNumber: String, color: String?) -> Unit,
    onUpdateVehicle: (id: String, brand: String, model: String, year: Long, fuelType: String, plateNumber: String, color: String?) -> Unit,
    onDeleteVehicle: (String) -> Unit,
    onLinkGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onNotify: (String) -> Unit,
    onOpenControlPanel: (() -> Unit)? = null,
    onQuickWalletAction: ((isWithdraw: Boolean, methodLabel: String) -> Unit)? = null,
    invoices: List<InvoiceDoc> = emptyList()
) {
    val context = LocalContext.current
    val store = remember(context) { ExtendedProfileStore(context) }
    val privacyStore = remember(context) { VehiclePrivacyStore(context) }
    val configStore = remember(context) { AppConfigStore(context) }
    val catalogStore = remember(context) { AiCatalogStore(context) }
    val alertThreads by privacyStore.threads.collectAsStateWithLifecycle()
    val privacyCache = remember { mutableStateMapOf<String, VehiclePrivacySettings>() }

    var draft by remember(edition, userDisplayName, userContact) {
        mutableStateOf(
            store.load(
                edition = edition,
                fallbackName = userDisplayName,
                fallbackContact = userContact,
                fallbackDistrict = "مدينة نصر"
            )
        )
    }

    var showAddVehicleDialog by remember { mutableStateOf(false) }
    var editVehicleTarget by remember { mutableStateOf<Vehicle?>(null) }
    var qrVehicleTarget by remember { mutableStateOf<Vehicle?>(null) }
    var previewPublicPortalVehicle by remember { mutableStateOf<Vehicle?>(null) }
    var incomingCallVehicle by remember { mutableStateOf<Vehicle?>(null) }
    val warranties = sosRequests.filter { it.statusEnum == SosStatus.COMPLETED && it.warrantyActive }

    // Full-screen preview of the Public Car Contact Screen (external scan view)
    val portalVehicle = previewPublicPortalVehicle
    if (portalVehicle != null) {
        val sticker = ParsedVehicleSticker(
            memberCode = QrCodeUtils.buildPermanentMemberCode(portalVehicle),
            brandModel = "${portalVehicle.brand} ${portalVehicle.model}".trim(),
            color = portalVehicle.color?.takeIf { it.isNotBlank() } ?: "غير محدد",
            year = portalVehicle.year.toInt()
        )
        val settings = privacyCache[portalVehicle.id] ?: privacyStore.getPrivacy(portalVehicle.id)
        PublicCarContactScreen(
            sticker = sticker,
            privacySettings = settings,
            privacyStore = privacyStore,
            onBack = { previewPublicPortalVehicle = null },
            onNotify = onNotify
        )
        return
    }

    // Full-screen Incoming Sticker Call Modal for the car owner
    val callVehicle = incomingCallVehicle
    if (callVehicle != null) {
        val code = QrCodeUtils.buildPermanentMemberCode(callVehicle)
        IncomingStickerCallModal(
            vehicleLabel = callVehicle.fullLabel,
            memberCode = code,
            onQuickReplyTwoMinutes = {
                val thread = alertThreads.firstOrNull { it.memberCode == code }
                    ?: privacyStore.createAlertThread(
                        memberCode = code,
                        vehicleLabel = callVehicle.fullLabel,
                        vehicleColor = callVehicle.color.orEmpty(),
                        alertType = "مكالمة صوتية عبر الاستيكر",
                        messageText = "طلب تواصل عاجل مع مالك السيارة",
                        hasPhotoAttachment = false
                    )
                privacyStore.appendMessage(thread.id, "OWNER", "أنا قادم خلال دقيقتين إن شاء الله.")
                StickerAlertNotifier.postUrgentStickerNotification(
                    context = context,
                    title = "تم إرسال الرد السريع",
                    body = "تم إبلاغ الواقف بجانب السيارة: أنا قادم خلال دقيقتين."
                )
                onNotify("تم إرسال الرد السريع: أنا قادم خلال دقيقتين")
                incomingCallVehicle = null
            },
            onMuteTemporarily = {
                privacyStore.muteCallsTemporarily()
                onNotify("تم كتم مكالمات الاستيكر مؤقتاً لمدة 15 دقيقة لحماية خصوصيتك.")
                incomingCallVehicle = null
            },
            onDismiss = { incomingCallVehicle = null }
        )
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("profile_screen_${edition.roleKey}"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Profile Header Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MonoBlack),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.3.dp, PremiumGold.copy(alpha = 0.7f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(NagdaGradients.ObsidianGoldCard)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(modifier = Modifier.size(54.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(PremiumGold.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = when (edition) {
                                            AppEdition.CUSTOMER -> Icons.Rounded.Person
                                            AppEdition.TECHNICIAN -> Icons.Rounded.Build
                                            AppEdition.MERCHANT -> Icons.Rounded.Storefront
                                            AppEdition.ADMIN -> Icons.Rounded.AdminPanelSettings
                                        },
                                        contentDescription = null,
                                        tint = PremiumGoldBright,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                if (!isGuestMode) {
                                    Icon(
                                        imageVector = Icons.Rounded.Verified,
                                        contentDescription = "موثّق",
                                        tint = RouteEmerald,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .align(Alignment.BottomEnd)
                                    )
                                }
                            }
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    NagdaLogo(size = 24.dp, isDarkSurface = true)
                                    Text(
                                        text = draft.fullName.ifBlank { userDisplayName },
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MonoWhite,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                Text(
                                    text = "${edition.titleAr} • ${if (isGuestMode) "محلي على الجهاز" else "سحابي موثّق"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PremiumGoldBright
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            border = BorderStroke(1.dp, EmergencyRed.copy(alpha = 0.78f)),
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("sign_out_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                tint = EmergencyRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("خروج", color = MonoWhite, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (isGuestMode) {
                        val scope = rememberCoroutineScope()
                        val credentialManager = remember(context) { CredentialManager.create(context) }
                        Button(
                            onClick = onLinkGoogle,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PremiumGold,
                                contentColor = MonoBlack
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("link_google_button")
                        ) {
                            Text("ربط بحساب Google / Gmail للمزامنة السحابية", fontWeight = FontWeight.ExtraBold)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                SocialAuthProvider.APPLE to "Apple",
                                SocialAuthProvider.FACEBOOK to "فيسبوك",
                                SocialAuthProvider.MICROSOFT to "Microsoft"
                            ).forEach { (provider, label) ->
                                OutlinedButton(
                                    onClick = {
                                        onSocialProviderSignInClicked(
                                            provider = provider,
                                            context = context,
                                            credentialManager = credentialManager,
                                            scope = scope,
                                            onAuthSuccess = { onNotify("تم ربط حسابك عبر $label بنجاح ✓") },
                                            onAuthError = onNotify
                                        )
                                    },
                                    border = BorderStroke(1.dp, PremiumGold.copy(alpha = 0.6f)),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("profile_link_${provider.name.lowercase()}")
                                ) {
                                    Text(label, color = MonoWhite, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 1: Personal & Contact Data (All Editions)
        item {
            ProfileSectionCard(
                title = "البيانات الشخصية ووسائل التواصل",
                icon = Icons.Rounded.ContactPhone
            ) {
                OutlinedTextField(
                    value = draft.fullName,
                    onValueChange = { draft = draft.copy(fullName = it) },
                    label = { Text("الاسم الكامل (عربي / English)") },
                    singleLine = true,
                    keyboardOptions = BilingualInput.textOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth().testTag("profile_name_input")
                )
                OutlinedTextField(
                    value = draft.phone,
                    onValueChange = { draft = draft.copy(phone = BilingualInput.sanitizePhoneText(it, 20)) },
                    label = { Text("رقم الهاتف (+20)") },
                    placeholder = { Text("010xxxxxxxx") },
                    singleLine = true,
                    keyboardOptions = BilingualInput.phoneOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth().testTag("profile_phone_input")
                )
                OutlinedTextField(
                    value = draft.whatsapp,
                    onValueChange = { draft = draft.copy(whatsapp = BilingualInput.sanitizePhoneText(it, 20)) },
                    label = { Text("رقم واتساب للتواصل") },
                    singleLine = true,
                    keyboardOptions = BilingualInput.phoneOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth().testTag("profile_whatsapp_input")
                )
                OutlinedTextField(
                    value = draft.email,
                    onValueChange = { draft = draft.copy(email = it) },
                    label = { Text("البريد الإلكتروني") },
                    singleLine = true,
                    keyboardOptions = BilingualInput.emailOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth().testTag("profile_email_input")
                )
                OutlinedTextField(
                    value = draft.address,
                    onValueChange = { draft = draft.copy(address = it) },
                    label = { Text("العنوان التفصيلي (عربي / English)") },
                    singleLine = true,
                    keyboardOptions = BilingualInput.textOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "المنطقة الرئيسية:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CAIRO_DISTRICTS.forEach { d ->
                        FilterChip(
                            selected = draft.district == d.nameAr,
                            onClick = { draft = draft.copy(district = d.nameAr) },
                            label = { Text(d.nameAr) }
                        )
                    }
                }
                Text(
                    text = "وسيلة التواصل المفضلة:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CONTACT_METHODS.forEach { method ->
                        FilterChip(
                            selected = draft.preferredContact == method,
                            onClick = { draft = draft.copy(preferredContact = method) },
                            label = { Text(method) }
                        )
                    }
                }
            }
        }

        // Section 2: Edition-Specific Settings (Payment / Payout / Store / Workshop / Admin)
        when (edition) {
            AppEdition.CUSTOMER -> {
                item {
                    ProfileSectionCard(
                        title = "آلية الدفع وجهة الاتصال للطوارئ",
                        icon = Icons.Rounded.AccountBalanceWallet
                    ) {
                        Text(
                            text = "وسيلة الدفع المفضلة:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CUSTOMER_PAYMENT_METHODS.forEach { method ->
                                FilterChip(
                                    selected = draft.paymentMethod == method,
                                    onClick = { draft = draft.copy(paymentMethod = method) },
                                    label = { Text(method) }
                                )
                            }
                        }
                        if (draft.paymentMethod != "كاش") {
                            OutlinedTextField(
                                value = draft.paymentAccountRef,
                                onValueChange = { draft = draft.copy(paymentAccountRef = BilingualInput.normalizeDigits(it)) },
                                label = { Text("رقم المحفظة / حساب إنستاباي / آخر 4 أرقام للبطاقة") },
                                singleLine = true,
                                keyboardOptions = BilingualInput.textOptions(preferEnglish = true),
                                modifier = Modifier.fillMaxWidth().testTag("profile_payment_ref_input")
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = "شخص للطوارئ (اختياري):",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = draft.emergencyContactName,
                            onValueChange = { draft = draft.copy(emergencyContactName = it) },
                            label = { Text("الاسم") },
                            singleLine = true,
                            keyboardOptions = BilingualInput.textOptions(imeAction = ImeAction.Next),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = draft.emergencyContactPhone,
                            onValueChange = { draft = draft.copy(emergencyContactPhone = BilingualInput.sanitizePhoneText(it, 20)) },
                            label = { Text("رقم الهاتف للطوارئ") },
                            singleLine = true,
                            keyboardOptions = BilingualInput.phoneOptions(imeAction = ImeAction.Done),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            AppEdition.TECHNICIAN -> {
                item {
                    ProfileSectionCard(
                        title = "بيانات العمل واستلام الأرباح والمستحقات",
                        icon = Icons.Rounded.AccountBalanceWallet
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("متاح لاستقبال طلبات الاستغاثة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("إيقاف مؤقت إذا كنت خارج الخدمة الآن", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = draft.techAvailable,
                                onCheckedChange = { draft = draft.copy(techAvailable = it) }
                            )
                        }
                        OutlinedTextField(
                            value = draft.techSpecialty,
                            onValueChange = { draft = draft.copy(techSpecialty = it) },
                            label = { Text("التخصص الرئيسي (عربي / English)") },
                            singleLine = true,
                            keyboardOptions = BilingualInput.textOptions(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = draft.techExperienceYears,
                            onValueChange = { draft = draft.copy(techExperienceYears = BilingualInput.normalizeDigits(it)) },
                            label = { Text("سنوات الخبرة (مثال: 7 سنوات خبرة)") },
                            singleLine = true,
                            keyboardOptions = BilingualInput.textOptions(),
                            modifier = Modifier.fillMaxWidth().testTag("profile_tech_experience_input")
                        )
                        Text(
                            text = "المهارات والتخصصات التي تظهر للعميل عند قبول الطلب:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        var customSkillInput by remember { mutableStateOf("") }
                        val allSkills = (DEFAULT_TECH_SKILL_OPTIONS + draft.techSkills).distinct()
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            allSkills.forEach { skill ->
                                val selected = skill in draft.techSkills
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        val nextSkills = if (selected) {
                                            draft.techSkills - skill
                                        } else {
                                            draft.techSkills + skill
                                        }
                                        draft = draft.copy(techSkills = nextSkills)
                                    },
                                    label = { Text(skill) },
                                    modifier = Modifier.testTag("tech_skill_chip_$skill")
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = customSkillInput,
                                onValueChange = { customSkillInput = it },
                                label = { Text("إضافة مهارة أو خدمة أخرى (عربي / English)") },
                                singleLine = true,
                                keyboardOptions = BilingualInput.textOptions(),
                                modifier = Modifier.weight(1f).testTag("custom_skill_input")
                            )
                            Button(
                                onClick = {
                                    val trimmed = customSkillInput.trim()
                                    if (trimmed.isNotEmpty() && trimmed !in draft.techSkills) {
                                        draft = draft.copy(techSkills = draft.techSkills + trimmed)
                                        customSkillInput = ""
                                    }
                                },
                                modifier = Modifier.height(52.dp).testTag("add_custom_skill_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "إضافة مهارة")
                            }
                        }
                        OutlinedTextField(
                            value = draft.techServicesSummary,
                            onValueChange = { draft = draft.copy(techServicesSummary = it) },
                            label = { Text("الخدمات التي تقدمها (عربي / English)") },
                            minLines = 2,
                            keyboardOptions = BilingualInput.textOptions(),
                            modifier = Modifier.fillMaxWidth().testTag("profile_tech_services_input")
                        )
                        OutlinedTextField(
                            value = draft.workshopName,
                            onValueChange = { draft = draft.copy(workshopName = it) },
                            label = { Text("اسم الورشة أو المركز (عربي / English)") },
                            singleLine = true,
                            keyboardOptions = BilingualInput.textOptions(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = draft.coverageDistricts,
                            onValueChange = { draft = draft.copy(coverageDistricts = it) },
                            label = { Text("مناطق التغطية (عربي / English)") },
                            keyboardOptions = BilingualInput.textOptions(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "وسيلة التحرك:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TECH_VEHICLES.forEach { v ->
                                FilterChip(
                                    selected = draft.techVehicleMode == v,
                                    onClick = { draft = draft.copy(techVehicleMode = v) },
                                    label = { Text(v) }
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = "آلية استلام القوم والأرباح:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PAYOUT_METHODS.forEach { m ->
                                FilterChip(
                                    selected = draft.payoutMethod == m,
                                    onClick = { draft = draft.copy(payoutMethod = m) },
                                    label = { Text(m) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = draft.payoutAccountHolder,
                            onValueChange = { draft = draft.copy(payoutAccountHolder = it) },
                            label = { Text("اسم صاحب الحساب / المحفظة") },
                            singleLine = true,
                            keyboardOptions = BilingualInput.textOptions(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = draft.payoutAccountNumber,
                            onValueChange = { draft = draft.copy(payoutAccountNumber = BilingualInput.normalizeDigits(it)) },
                            label = { Text("رقم الحساب / فودافون كاش / عنوان إنستاباي") },
                            singleLine = true,
                            keyboardOptions = BilingualInput.textOptions(preferEnglish = true),
                            modifier = Modifier.fillMaxWidth().testTag("profile_payout_account_input")
                        )
                    }
                }
            }
            AppEdition.MERCHANT -> {
                item {
                    ProfileSectionCard(
                        title = "بيانات المتجر وآلية الدفع واستلام المستحقات",
                        icon = Icons.Rounded.Storefront
                    ) {
                        OutlinedTextField(
                            value = draft.storeName,
                            onValueChange = { draft = draft.copy(storeName = it) },
                            label = { Text("اسم المتجر / محل قطع الغيار (عربي / English)") },
                            singleLine = true,
                            keyboardOptions = BilingualInput.textOptions(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = draft.commercialReg,
                            onValueChange = { draft = draft.copy(commercialReg = BilingualInput.normalizeDigits(it)) },
                            label = { Text("السجل التجاري / البطاقة الضريبية") },
                            singleLine = true,
                            keyboardOptions = BilingualInput.textOptions(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = draft.workingHours,
                            onValueChange = { draft = draft.copy(workingHours = it) },
                            label = { Text("مواعيد العمل (عربي / English)") },
                            singleLine = true,
                            keyboardOptions = BilingualInput.textOptions(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = draft.merchantCategories,
                            onValueChange = { draft = draft.copy(merchantCategories = it) },
                            label = { Text("الأقسام والماركات المتوفرة (عربي / English)") },
                            keyboardOptions = BilingualInput.textOptions(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = draft.acceptedPaymentMethods,
                            onValueChange = { draft = draft.copy(acceptedPaymentMethods = it) },
                            label = { Text("طرق الدفع المقبولة من العملاء") },
                            singleLine = true,
                            keyboardOptions = BilingualInput.textOptions(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("توفير خدمة توصيل القطع للورش", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Switch(
                                checked = draft.merchantDeliveryAvailable,
                                onCheckedChange = { draft = draft.copy(merchantDeliveryAvailable = it) }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "تفعيل الوكيل الذكي للرد التلقائي 24/7",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "يجيب تلقائياً عن التوافر والسعر من المخزن الذكي",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = draft.aiAutoReplyEnabled,
                                onCheckedChange = { enabled ->
                                    draft = draft.copy(aiAutoReplyEnabled = enabled)
                                    catalogStore.setAutoReplyEnabled(enabled)
                                },
                                modifier = Modifier.testTag("merchant_profile_ai_autoreply_switch")
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = "آلية استلام مستحقات المبيعات:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PAYOUT_METHODS.forEach { m ->
                                FilterChip(
                                    selected = draft.payoutMethod == m,
                                    onClick = { draft = draft.copy(payoutMethod = m) },
                                    label = { Text(m) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = draft.payoutAccountHolder,
                            onValueChange = { draft = draft.copy(payoutAccountHolder = it) },
                            label = { Text("اسم صاحب الحساب / الشركة") },
                            singleLine = true,
                            keyboardOptions = BilingualInput.textOptions(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = draft.payoutAccountNumber,
                            onValueChange = { draft = draft.copy(payoutAccountNumber = BilingualInput.normalizeDigits(it)) },
                            label = { Text("رقم الحساب البنكي / المحفظة / إنستاباي") },
                            singleLine = true,
                            keyboardOptions = BilingualInput.textOptions(preferEnglish = true),
                            modifier = Modifier.fillMaxWidth().testTag("profile_payout_account_input")
                        )
                    }
                }
            }
            AppEdition.ADMIN -> {
                item {
                    ProfileSectionCard(
                        title = "إعدادات حساب الإدارة وغرفة العمليات",
                        icon = Icons.Rounded.AdminPanelSettings
                    ) {
                        OutlinedTextField(
                            value = draft.adminTitle,
                            onValueChange = { draft = draft.copy(adminTitle = it) },
                            label = { Text("المسمى الوظيفي / القسم (عربي / English)") },
                            singleLine = true,
                            keyboardOptions = BilingualInput.textOptions(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("تنبيهات التأخير الحرجة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("إشعار فوري عند تجاوز أي فني مدة الوصول المقررة", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = draft.adminCriticalAlerts,
                                onCheckedChange = { draft = draft.copy(adminCriticalAlerts = it) }
                            )
                        }
                    }
                }
            }
        }

        // Save Profile Button
        item {
            Button(
                onClick = {
                    store.save(edition, draft)
                    if (edition == AppEdition.MERCHANT) {
                        catalogStore.setAutoReplyEnabled(draft.aiAutoReplyEnabled)
                    }
                    onSaveProfileIdentity(
                        draft.fullName.ifBlank { userDisplayName },
                        draft.phone,
                        draft.district
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_profile_button")
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("حفظ تعديلات الملف الشخصي", fontWeight = FontWeight.Bold)
            }
        }

        // Customer Vehicles CRUD + Smart Sticker QR
        if (edition == AppEdition.CUSTOMER) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "سياراتي المسجلة (${vehicles.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Button(
                        onClick = { showAddVehicleDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.height(48.dp).testTag("add_vehicle_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("إضافة سيارة")
                    }
                }
            }

            if (vehicles.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "أضف بيانات سيارتك (الماركة، الموديل، سنة الصنع، اللوحة، اللون) ليصل الفني جاهزاً بالأدوات وقطع الغيار المناسبة وتوليد استيكر QR للسيارة.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(vehicles, key = { it.id }) { vehicle ->
                    val fuelLabel = FuelType.entries.firstOrNull { it.name == vehicle.fuelType }?.labelAr ?: vehicle.fuelType
                    val privacy = privacyCache[vehicle.id] ?: remember(vehicle.id) { privacyStore.getPrivacy(vehicle.id) }
                    val memberCode = remember(vehicle) { QrCodeUtils.buildPermanentMemberCode(vehicle) }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.DirectionsCar, contentDescription = null)
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(vehicle.fullLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "لوحة: ${vehicle.plateNumber} • $fuelLabel${vehicle.color?.let { " • $it" }.orEmpty()}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "كود الاستيكر الدائم: $memberCode",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row {
                                    IconButton(
                                        onClick = { qrVehicleTarget = vehicle },
                                        modifier = Modifier.testTag("qr_vehicle_${vehicle.id}")
                                    ) {
                                        Icon(Icons.Rounded.QrCode2, contentDescription = "استيكر QR السيارة")
                                    }
                                    IconButton(
                                        onClick = { editVehicleTarget = vehicle },
                                        modifier = Modifier.testTag("edit_vehicle_${vehicle.id}")
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "تعديل السيارة")
                                    }
                                    IconButton(
                                        onClick = { onDeleteVehicle(vehicle.id) },
                                        modifier = Modifier.testTag("delete_vehicle_${vehicle.id}")
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "حذف السيارة")
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            // Privacy Toggles per vehicle
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "السماح باستقبال تنبيهات الركن والطوارئ عبر الاستيكر",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Switch(
                                    checked = privacy.allowParkingAlerts,
                                    onCheckedChange = { enabled ->
                                        val updated = privacy.copy(allowParkingAlerts = enabled)
                                        privacyCache[vehicle.id] = updated
                                        privacyStore.setPrivacy(vehicle.id, updated)
                                        onNotify(
                                            if (enabled) "تم تفعيل تنبيهات الركن والطوارئ لهذه السيارة."
                                            else "تم إيقاف تنبيهات الركن والطوارئ لهذه السيارة."
                                        )
                                    },
                                    modifier = Modifier.testTag("toggle_parking_alerts_${vehicle.id}")
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "السماح بالمكالمات الصوتية المجهولة عبر الاستيكر",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Switch(
                                    checked = privacy.allowAnonymousCalls,
                                    onCheckedChange = { enabled ->
                                        val updated = privacy.copy(allowAnonymousCalls = enabled)
                                        privacyCache[vehicle.id] = updated
                                        privacyStore.setPrivacy(vehicle.id, updated)
                                        onNotify(
                                            if (enabled) "تم السماح بالمكالمات الصوتية المجهولة لهذه السيارة."
                                            else "تم إيقاف المكالمات الصوتية المجهولة لهذه السيارة."
                                        )
                                    },
                                    modifier = Modifier.testTag("toggle_anonymous_calls_${vehicle.id}")
                                )
                            }
                        }
                    }
                }
            }

            if (alertThreads.isNotEmpty()) {
                item {
                    Text(
                        text = "تنبيهات الاستيكر الواردة (${alertThreads.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(alertThreads.take(5), key = { it.id }) { thread ->
                    val lastMsg = thread.messages.lastOrNull()?.text.orEmpty()
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "${thread.alertType} • ${thread.memberCode}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = lastMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = {
                                    privacyStore.appendMessage(thread.id, "OWNER", "أنا قادم خلال دقيقتين إن شاء الله.")
                                    onNotify("تم إرسال رد سريع لصاحب التنبيه.")
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Reply, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("رد سريع: أنا قادم خلال دقيقتين")
                            }
                        }
                    }
                }
            }

            if (warranties.isNotEmpty()) {
                item {
                    Text(
                        text = "ضمانات الصيانة النشطة (7 أيام)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(warranties, key = { it.id }) { ticket ->
                    val inv = invoices.firstOrNull { it.ticketId == ticket.id }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Verified, contentDescription = null)
                            Column {
                                Text("${ticket.vehicleLabel} — ${ticket.faultCategory}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (inv != null) {
                                        "فاتورة رسمية #${inv.invoiceId.takeLast(6)}: ${inv.totalEgp} ج.م • ضمان ضد تكرار العطل سارٍ"
                                    } else {
                                        "فاتورة مسجلة: ${ticket.repairTotalEgp + ticket.dispatchFeeEgp} ج.م • ضمان ضد تكرار العطل سارٍ"
                                    },
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }

        // Universal Payment & Payout Methods (All Editions)
        item {
            UniversalPaymentMethodsCard(
                edition = edition,
                configStore = configStore,
                onQuickWalletAction = { isWithdraw, methodLabel ->
                    if (onQuickWalletAction != null) {
                        onQuickWalletAction(isWithdraw, methodLabel)
                    } else {
                        onNotify(
                            if (isWithdraw) "تم تسجيل طلب السحب عبر $methodLabel."
                            else "تم تفعيل وسيلة الدفع: $methodLabel."
                        )
                    }
                },
                onNotify = onNotify
            )
        }

        // Referral & Contacts Invite Rewards (Dynamic from Control Panel)
        item {
            ReferralRewardsCard(
                userDisplayName = draft.fullName.ifBlank { userDisplayName },
                configStore = configStore,
                onNotify = onNotify
            )
        }

        // Support, Privacy, Legal Rights (Law 151/2020), Admin Dashboard Link & Logout
        item {
            AccountSupportLegalCard(
                onOpenControlPanel = onOpenControlPanel,
                onSignOut = onSignOut,
                onNotify = onNotify
            )
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        text = "تُحفظ جميع تعديلات ملفك الشخصي تلقائياً، وتُزامن بياناتك الأساسية مع حسابك السحابي عند ربط Google.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showAddVehicleDialog) {
        VehicleEditorDialog(
            title = "إضافة سيارة جديدة",
            initial = null,
            onSave = { brand, model, year, fuel, plate, color ->
                onAddVehicle(brand, model, year, fuel, plate, color)
                showAddVehicleDialog = false
            },
            onDismiss = { showAddVehicleDialog = false }
        )
    }

    editVehicleTarget?.let { target ->
        VehicleEditorDialog(
            title = "تعديل بيانات السيارة",
            initial = target,
            onSave = { brand, model, year, fuel, plate, color ->
                onUpdateVehicle(target.id, brand, model, year, fuel, plate, color)
                editVehicleTarget = null
            },
            onDismiss = { editVehicleTarget = null }
        )
    }

    qrVehicleTarget?.let { v ->
        CarStickerGeneratorDialog(
            vehicle = v,
            onPreviewPublicPortal = { target ->
                qrVehicleTarget = null
                previewPublicPortalVehicle = target
            },
            onTestIncomingCall = { target ->
                qrVehicleTarget = null
                incomingCallVehicle = target
            },
            onNotify = onNotify,
            onDismiss = { qrVehicleTarget = null }
        )
    }
}

@Composable
private fun ProfileSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            content()
        }
    }
}

@Composable
private fun VehicleEditorDialog(
    title: String,
    initial: Vehicle?,
    onSave: (String, String, Long, String, String, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var brand by remember(initial) { mutableStateOf(initial?.brand ?: "Hyundai") }
    var model by remember(initial) { mutableStateOf(initial?.model ?: "Elantra CN7") }
    var year by remember(initial) { mutableStateOf((initial?.year ?: 2022L).toString()) }
    var plate by remember(initial) { mutableStateOf(initial?.plateNumber ?: "أ ب ج 1234") }
    var color by remember(initial) { mutableStateOf(initial?.color ?: "رمادي") }
    var fuel by remember(initial) {
        mutableStateOf(
            FuelType.entries.firstOrNull { it.name == initial?.fuelType } ?: FuelType.PETROL
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text("الماركة (عربي / English)") }, singleLine = true, keyboardOptions = BilingualInput.textOptions(imeAction = ImeAction.Next), modifier = Modifier.fillMaxWidth().testTag("vehicle_brand_input"))
                OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("الموديل (عربي / English)") }, singleLine = true, keyboardOptions = BilingualInput.textOptions(imeAction = ImeAction.Next), modifier = Modifier.fillMaxWidth().testTag("vehicle_model_input"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = year, onValueChange = { year = BilingualInput.filterDigits(it, 4) }, label = { Text("السنة") }, singleLine = true, keyboardOptions = BilingualInput.numberOptions(imeAction = ImeAction.Next), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = color, onValueChange = { color = it }, label = { Text("اللون") }, singleLine = true, keyboardOptions = BilingualInput.textOptions(imeAction = ImeAction.Next), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = plate, onValueChange = { plate = it }, label = { Text("رقم اللوحة (عربي / English)") }, singleLine = true, keyboardOptions = BilingualInput.textOptions(imeAction = ImeAction.Done), modifier = Modifier.fillMaxWidth().testTag("vehicle_plate_input"))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(FuelType.PETROL, FuelType.GAS, FuelType.HYBRID, FuelType.ELECTRIC).forEach { ft ->
                        FilterChip(
                            selected = fuel == ft,
                            onClick = { fuel = ft },
                            label = { Text(ft.labelAr) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(brand, model, year.toLongOrNull() ?: 2022L, fuel.name, plate, color) },
                modifier = Modifier.testTag("save_vehicle_button")
            ) {
                Text("حفظ السيارة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
