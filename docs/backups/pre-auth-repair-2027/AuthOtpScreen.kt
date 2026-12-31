package com.example.auth

import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneIphone
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.core.BilingualInput
import com.example.data.AppEdition
import com.example.data.NagdaFunctionsClient
import com.example.ui.components.EgyptFlagBadge
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoBorderLight
import com.example.ui.theme.MonoMidGray
import com.example.ui.theme.MonoNeutralGray
import com.example.ui.theme.MonoOffWhite
import com.example.ui.theme.MonoSoftGray
import com.example.ui.theme.MonoWhite
import com.example.ui.theme.PremiumGold
import com.example.ui.theme.PremiumGoldBorder
import com.example.ui.theme.PremiumGoldDark
import com.example.ui.theme.PremiumGoldSoft
import com.example.ui.theme.RouteEmerald
import com.example.ui.theme.RouteEmeraldDark
import com.example.ui.theme.RouteEmeraldSoft
import com.example.ui.theme.WhatsAppGreen
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AuthMethodTab { MOBILE, EMAIL }

private enum class OtpDeliveryChannel(
    val labelAr: String,
    val icon: ImageVector,
    val iconTint: Color,
    val testTag: String
) {
    WHATSAPP("واتساب الرسمي فقط (WhatsApp Only)", Icons.Rounded.Chat, WhatsAppGreen, "otp_channel_whatsapp")
}

/**
 * Screen 2 — AuthOtpScreen (التسجيل واختيار وسيلة رمز التحقق أو حسابات التواصل الاجتماعي)
 * Includes role-specific identity fields (bilingual AR/EN), social sign-in (Google/Gmail,
 * Apple, Facebook, Microsoft, X), and 6-digit OTP verification.
 */
@Composable
fun AuthOtpScreen(
    selectedEdition: AppEdition,
    onBack: () -> Unit,
    onSocialAuthSuccess: (identity: OnboardingIdentity) -> Unit = {},
    onOtpVerified: (identity: OnboardingIdentity) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var activeTab by remember { mutableStateOf(AuthMethodTab.MOBILE) }
    var fullName by remember { mutableStateOf("") }
    var storeName by remember { mutableStateOf("") }
    var commercialReg by remember { mutableStateOf("") }
    var taxNumber by remember { mutableStateOf("") }
    var commercialFileName by remember { mutableStateOf("") }
    var commercialFileUri by remember { mutableStateOf("") }
    var vatEnabled by remember { mutableStateOf(true) }
    var phoneDigits by remember { mutableStateOf("") }
    var emailText by remember { mutableStateOf("") }
    var selectedChannel by remember { mutableStateOf(OtpDeliveryChannel.WHATSAPP) }
    var busyProvider by remember { mutableStateOf<SocialAuthProvider?>(null) }

    val commercialDocPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            commercialFileUri = uri.toString()
            val displayName = try {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
            } catch (_: Exception) {
                null
            }
            commercialFileName = displayName?.takeIf { it.isNotBlank() } ?: "commercial_register.pdf"
        }
    }

    var isOtpStep by remember { mutableStateOf(false) }
    var otpValue by remember { mutableStateOf("") }
    var expectedOtp by remember { mutableStateOf("") }
    var resendSeconds by remember { mutableIntStateOf(45) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun triggerSocialSignIn(provider: SocialAuthProvider) {
        errorMessage = null
        busyProvider = provider
        onSocialProviderSignInClicked(
            provider = provider,
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = {
                busyProvider = null
                val user = Firebase.auth.currentUser
                onSocialAuthSuccess(
                    OnboardingIdentity(
                        edition = selectedEdition,
                        contactLabel = user?.email.orEmpty().ifBlank { emailText.trim() },
                        displayName = fullName.trim().ifBlank { user?.displayName.orEmpty() },
                        storeName = storeName.trim(),
                        commercialReg = commercialReg.trim(),
                        taxNumber = taxNumber.trim(),
                        commercialRegFileName = commercialFileName.trim(),
                        commercialRegUri = commercialFileUri.trim(),
                        vatEnabled = vatEnabled
                    )
                )
            },
            onAuthCancelled = {
                busyProvider = null
            },
            onAuthError = { msg ->
                busyProvider = null
                errorMessage = msg
            }
        )
    }

    LaunchedEffect(isOtpStep, resendSeconds) {
        if (isOtpStep && resendSeconds > 0) {
            delay(1000L)
            resendSeconds--
        }
    }

    BackHandler {
        if (isOtpStep) {
            isOtpStep = false
            otpValue = ""
            errorMessage = null
        } else {
            onBack()
        }
    }

    val contactDisplay = if (activeTab == AuthMethodTab.MOBILE) {
        "+20 ${phoneDigits.ifBlank { "10XXXXXXXX" }}"
    } else {
        emailText.trim()
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MonoOffWhite)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .widthIn(max = 480.dp)
                    .align(Alignment.Center)
            ) {
                // Top Bar with Back Arrow on Start (Right in RTL)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (isOtpStep) {
                                isOtpStep = false
                                otpValue = ""
                                errorMessage = null
                            } else {
                                onBack()
                            }
                        },
                        modifier = Modifier.testTag("auth_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "رجوع",
                            tint = MonoBlack
                        )
                    }
                    Text(
                        text = if (isOtpStep) "تأكيد رمز التحقق (OTP)" else "تسجيل الدخول / إنشاء حساب",
                        style = MaterialTheme.typography.titleLarge,
                        color = MonoBlack,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (!isOtpStep) {
                    // Underline Tabs: رقم الموبايل | البريد الإلكتروني
                    Row(modifier = Modifier.fillMaxWidth()) {
                        UnderlineAuthTab(
                            title = "رقم الموبايل",
                            selected = activeTab == AuthMethodTab.MOBILE,
                            onClick = {
                                activeTab = AuthMethodTab.MOBILE
                                errorMessage = null
                                selectedChannel = OtpDeliveryChannel.WHATSAPP
                            },
                            modifier = Modifier.weight(1f).testTag("tab_mobile")
                        )
                        UnderlineAuthTab(
                            title = "البريد الإلكتروني",
                            selected = activeTab == AuthMethodTab.EMAIL,
                            onClick = {
                                activeTab = AuthMethodTab.EMAIL
                                errorMessage = "تم إيقاف إرسال رمز OTP عبر البريد الإلكتروني والـ SMS. يمكنك المتابعة عبر Google أو Apple أو واتساب الرسمي."
                                selectedChannel = OtpDeliveryChannel.WHATSAPP
                            },
                            modifier = Modifier.weight(1f).testTag("tab_email")
                        )
                    }
                    HorizontalDivider(color = MonoBorderLight, thickness = 1.dp)

                    // Scrollable form body
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 22.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        // Selected Role Tag
                        Surface(
                            color = PremiumGoldSoft,
                            shape = RoundedCornerShape(50.dp),
                            border = BorderStroke(1.dp, PremiumGoldBorder)
                        ) {
                            Text(
                                text = "الدخول إلى: ${selectedEdition.titleAr}",
                                style = MaterialTheme.typography.labelMedium,
                                color = PremiumGoldDark,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }

                        // Role-specific Identity Registration Fields
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            val nameLabel = when (selectedEdition) {
                                AppEdition.CUSTOMER -> "الاسم الكامل للعميل"
                                AppEdition.TECHNICIAN -> "اسم الفني / اسم الشهرة"
                                AppEdition.MERCHANT -> "اسم التاجر / المالك"
                                AppEdition.ADMIN -> "اسم المسؤول"
                            }
                            OutlinedTextField(
                                value = fullName,
                                onValueChange = { fullName = it.take(60); errorMessage = null },
                                label = { Text(nameLabel) },
                                placeholder = {
                                    Text(
                                        when (selectedEdition) {
                                            AppEdition.TECHNICIAN -> "مثال: أحمد محمود"
                                            AppEdition.MERCHANT -> "مثال: طارق فتحي"
                                            else -> "مثال: محمد فارس"
                                        },
                                        color = MonoNeutralGray
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Person, contentDescription = null, tint = MonoMidGray)
                                },
                                singleLine = true,
                                keyboardOptions = BilingualInput.textOptions(imeAction = ImeAction.Next),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MonoWhite,
                                    unfocusedContainerColor = MonoWhite,
                                    focusedBorderColor = MonoBlack,
                                    unfocusedBorderColor = MonoBorderLight,
                                    focusedLabelColor = MonoBlack
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_full_name_input")
                            )

                            if (selectedEdition == AppEdition.TECHNICIAN && fullName.isNotBlank()) {
                                Surface(
                                    color = RouteEmeraldSoft,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, RouteEmerald.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "سيتم الترحيب بك داخل التطبيق: «أهلاً يا أسطى ${fullName.trim().split(" ").first()}» ✓",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = RouteEmeraldDark,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }

                            if (selectedEdition == AppEdition.MERCHANT) {
                                OutlinedTextField(
                                    value = storeName,
                                    onValueChange = { storeName = it.take(80); errorMessage = null },
                                    label = { Text("اسم المحل / المتجر") },
                                    placeholder = { Text("مثال: مركز النيل لقطع الغيار", color = MonoNeutralGray) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Storefront, contentDescription = null, tint = MonoMidGray)
                                    },
                                    singleLine = true,
                                    keyboardOptions = BilingualInput.textOptions(imeAction = ImeAction.Next),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = MonoWhite,
                                        unfocusedContainerColor = MonoWhite,
                                        focusedBorderColor = MonoBlack,
                                        unfocusedBorderColor = MonoBorderLight,
                                        focusedLabelColor = MonoBlack
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_store_name_input")
                                )

                                // Optional Commercial File & Tax Card Section for VAT Invoicing
                                Surface(
                                    color = MonoWhite,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, MonoBorderLight),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "الملف التجاري والضريبي (اختياري لإصدار فواتير ضريبة القيمة المضافة 14%)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MonoBlack,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = commercialReg,
                                                onValueChange = { commercialReg = BilingualInput.normalizeDigits(it).take(30) },
                                                label = { Text("السجل التجاري") },
                                                singleLine = true,
                                                keyboardOptions = BilingualInput.textOptions(imeAction = ImeAction.Next),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedTextField(
                                                value = taxNumber,
                                                onValueChange = { taxNumber = BilingualInput.normalizeDigits(it).take(30) },
                                                label = { Text("الرقم الضريبي") },
                                                singleLine = true,
                                                keyboardOptions = BilingualInput.textOptions(imeAction = ImeAction.Next),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                commercialDocPicker.launch(arrayOf("application/pdf", "image/*"))
                                            },
                                            border = BorderStroke(
                                                1.dp,
                                                if (commercialFileName.isNotBlank()) RouteEmerald else MonoBorderLight
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("auth_attach_commercial_file_button")
                                        ) {
                                            Icon(
                                                imageVector = if (commercialFileName.isNotBlank()) Icons.Rounded.CheckCircle else Icons.Rounded.AttachFile,
                                                contentDescription = null,
                                                tint = if (commercialFileName.isNotBlank()) RouteEmeraldDark else MonoBlack,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = if (commercialFileName.isNotBlank()) {
                                                    "تم إرفاق: $commercialFileName"
                                                } else {
                                                    "إرفاق الملف التجاري (PDF / صورة) — اختياري"
                                                },
                                                color = if (commercialFileName.isNotBlank()) RouteEmeraldDark else MonoBlack,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "تفعيل فاتورة ضريبة القيمة المضافة (14%)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MonoBlack
                                            )
                                            Switch(
                                                checked = vatEnabled,
                                                onCheckedChange = { vatEnabled = it }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Contact Input Field
                        if (activeTab == AuthMethodTab.MOBILE) {
                            OutlinedTextField(
                                value = phoneDigits,
                                onValueChange = { raw ->
                                    phoneDigits = BilingualInput.filterDigits(raw, maxLength = 11)
                                    errorMessage = null
                                },
                                label = { Text("رقم الهاتف المحمول") },
                                placeholder = {
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text("+20 10X XXX XXXX", color = MonoNeutralGray)
                                    }
                                },
                                prefix = {
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text(
                                            text = "+20  ",
                                            color = MonoBlack,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                },
                                leadingIcon = {
                                    Box(modifier = Modifier.padding(start = 10.dp)) {
                                        EgyptFlagBadge()
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = BilingualInput.phoneOptions(imeAction = ImeAction.Done),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MonoWhite,
                                    unfocusedContainerColor = MonoWhite,
                                    focusedBorderColor = MonoBlack,
                                    unfocusedBorderColor = MonoBorderLight,
                                    focusedLabelColor = MonoBlack
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_phone_input")
                            )
                        } else {
                            OutlinedTextField(
                                value = emailText,
                                onValueChange = {
                                    emailText = it
                                    errorMessage = null
                                },
                                label = { Text("البريد الإلكتروني (عربي / English)") },
                                placeholder = { Text("name@example.com", color = MonoNeutralGray) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Email, contentDescription = null, tint = MonoMidGray)
                                },
                                singleLine = true,
                                keyboardOptions = BilingualInput.emailOptions(imeAction = ImeAction.Done),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MonoWhite,
                                    unfocusedContainerColor = MonoWhite,
                                    focusedBorderColor = MonoBlack,
                                    unfocusedBorderColor = MonoBorderLight,
                                    focusedLabelColor = MonoBlack
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_email_input")
                            )
                        }

                        // OTP Delivery Channel Radio Cards
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "اختر وسيلة استلام كود التحقق (OTP):",
                                style = MaterialTheme.typography.titleSmall,
                                color = MonoBlack,
                                fontWeight = FontWeight.Bold
                            )

                            OtpDeliveryChannel.entries.forEach { channel ->
                                OtpChannelRadioCard(
                                    channel = channel,
                                    selected = selectedChannel == channel,
                                    onClick = { selectedChannel = channel }
                                )
                            }
                        }

                        // Social Sign-In Section (Google/Gmail, Apple, Facebook, Microsoft, X)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HorizontalDivider(modifier = Modifier.weight(1f), color = MonoBorderLight)
                                Text(
                                    text = "أو التسجيل السريع عبر حساباتك",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MonoMidGray,
                                    fontWeight = FontWeight.Bold
                                )
                                HorizontalDivider(modifier = Modifier.weight(1f), color = MonoBorderLight)
                            }

                            // Primary: Google / Gmail
                            OutlinedButton(
                                onClick = { triggerSocialSignIn(SocialAuthProvider.GOOGLE) },
                                enabled = busyProvider == null,
                                border = BorderStroke(1.2.dp, MonoBorderLight),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = MonoWhite,
                                    contentColor = MonoBlack
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag(SocialAuthProvider.GOOGLE.testTag)
                            ) {
                                if (busyProvider == SocialAuthProvider.GOOGLE) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MonoBlack)
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFF3F4F6)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("G", fontWeight = FontWeight.ExtraBold, color = Color(0xFFDB4437), fontSize = 14.sp)
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "المتابعة بحساب Google / Gmail",
                                        fontWeight = FontWeight.Bold,
                                        color = MonoBlack
                                    )
                                }
                            }

                            // Secondary: Apple
                            Button(
                                onClick = { triggerSocialSignIn(SocialAuthProvider.APPLE) },
                                enabled = busyProvider == null,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MonoBlack,
                                    contentColor = MonoWhite
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag(SocialAuthProvider.APPLE.testTag)
                            ) {
                                if (busyProvider == SocialAuthProvider.APPLE) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MonoWhite)
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.PhoneIphone,
                                        contentDescription = null,
                                        tint = MonoWhite,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "المتابعة بحساب Apple",
                                        fontWeight = FontWeight.Bold,
                                        color = MonoWhite
                                    )
                                }
                            }

                            // Additional Social Providers Row: Facebook | Microsoft | X
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val extras = listOf(
                                    Triple(SocialAuthProvider.FACEBOOK, "f", Color(0xFF1877F2)),
                                    Triple(SocialAuthProvider.MICROSOFT, "MS", Color(0xFF0078D4)),
                                    Triple(SocialAuthProvider.TWITTER, "𝕏", MonoBlack)
                                )
                                extras.forEach { (provider, glyph, glyphColor) ->
                                    OutlinedButton(
                                        onClick = { triggerSocialSignIn(provider) },
                                        enabled = busyProvider == null,
                                        border = BorderStroke(1.dp, MonoBorderLight),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = MonoWhite,
                                            contentColor = MonoBlack
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag(provider.testTag)
                                    ) {
                                        if (busyProvider == provider) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = glyphColor)
                                        } else {
                                            Text(glyph, fontWeight = FontWeight.ExtraBold, color = glyphColor, fontSize = 14.sp)
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = when (provider) {
                                                    SocialAuthProvider.FACEBOOK -> "فيسبوك"
                                                    SocialAuthProvider.MICROSOFT -> "مايكروسوفت"
                                                    else -> "X"
                                                },
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (!errorMessage.isNullOrBlank()) {
                            Surface(
                                color = Color(0xFFFDECEC),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFB71C1C),
                                    modifier = Modifier.padding(12.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    // Bottom Primary Action
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (fullName.trim().length < 2) {
                                    errorMessage = when (selectedEdition) {
                                        AppEdition.TECHNICIAN -> "يرجى كتابة اسمك أولاً ليتم الترحيب بك داخل التطبيق."
                                        AppEdition.MERCHANT -> "يرجى كتابة اسم التاجر / المالك أولاً."
                                        else -> "يرجى كتابة الاسم الكامل أولاً."
                                    }
                                    return@Button
                                }
                                if (selectedEdition == AppEdition.MERCHANT && storeName.trim().length < 2) {
                                    errorMessage = "يرجى كتابة اسم المحل أو المتجر."
                                    return@Button
                                }
                                if (activeTab != AuthMethodTab.MOBILE) {
                                    errorMessage = "تم إيقاف إرسال رمز OTP عبر البريد الإلكتروني والـ SMS. استخدم رقم الموبايل (واتساب الرسمي) أو تسجيل الدخول عبر Google / Apple."
                                    return@Button
                                }
                                if (phoneDigits.length !in 10..11) {
                                    errorMessage = "يرجى إدخال رقم موبايل مصري صحيح (10 أو 11 رقم)."
                                    return@Button
                                }
                                if (Firebase.auth.currentUser == null) {
                                    errorMessage = "يجب تسجيل الدخول أولاً عبر Google أو Apple قبل توثيق رقم الهاتف عبر واتساب الرسمي."
                                    return@Button
                                }
                                errorMessage = null
                                scope.launch {
                                    val res = NagdaFunctionsClient().requestWhatsAppOtp(rawPhone = "+20$phoneDigits")
                                    res.onSuccess { map ->
                                        val ok = map["ok"] as? Boolean ?: false
                                        if (ok) {
                                            expectedOtp = ""
                                            otpValue = ""
                                            resendSeconds = 60
                                            isOtpStep = true
                                        } else {
                                            errorMessage = (map["messageAr"] as? String)
                                                ?: "خدمة التحقق عبر واتساب الرسمي غير مفعّلة حالياً. يرجى المحاولة لاحقاً (لا يوجد إرسال عبر SMS أو البريد)."
                                        }
                                    }.onFailure { err ->
                                        errorMessage = err.localizedMessage
                                            ?: "تعذر الاتصال بخدمة واتساب الرسمية حالياً. يرجى المحاولة لاحقاً."
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MonoBlack,
                                contentColor = MonoWhite
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("send_otp_button")
                        ) {
                            Text(
                                text = "إرسال كود التحقق",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "بالمتابعة، أنت توافق على الشروط والأحكام",
                            style = MaterialTheme.typography.bodySmall,
                            color = MonoNeutralGray
                        )
                    }
                } else {
                    // 6-Digit OTP Verification Step
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 22.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Text(
                            text = "أدخل الرمز المكون من 6 أرقام",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MonoBlack,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "الوسيلة المختارة: ${selectedChannel.labelAr}\nإلى: $contactDisplay",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MonoNeutralGray,
                            textAlign = TextAlign.Center
                        )

                        // Honest local preview notice styled in warm champagne gold
                        Surface(
                            color = PremiumGoldSoft,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, PremiumGoldBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "تم إرسال رمز التحقق عبر واتساب الرسمي فقط (بدون SMS أو بريد إلكتروني).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PremiumGoldDark,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        // 6 Individual OTP Digit Boxes
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            BasicTextField(
                                value = otpValue,
                                onValueChange = { raw ->
                                    otpValue = BilingualInput.filterDigits(raw, maxLength = 6)
                                    errorMessage = null
                                },
                                keyboardOptions = BilingualInput.numberOptions(imeAction = ImeAction.Done),
                                modifier = Modifier.testTag("otp_code_input"),
                                decorationBox = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                                    ) {
                                        repeat(6) { idx ->
                                            val char = otpValue.getOrNull(idx)?.toString() ?: ""
                                            val isFocusedBox = otpValue.length == idx
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(58.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(MonoWhite)
                                                    .border(
                                                        width = if (isFocusedBox || char.isNotEmpty()) 2.dp else 1.dp,
                                                        color = if (isFocusedBox || char.isNotEmpty()) MonoBlack else MonoBorderLight,
                                                        shape = RoundedCornerShape(12.dp)
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = char,
                                                    style = MaterialTheme.typography.headlineSmall,
                                                    color = MonoBlack,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                            }
                                        }
                                    }
                                }
                            )
                        }

                        if (!errorMessage.isNullOrBlank()) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFB71C1C),
                                textAlign = TextAlign.Center
                            )
                        }

                        // Resend timer
                        if (resendSeconds > 0) {
                            Text(
                                text = "إعادة إرسال الرمز خلال ${resendSeconds} ثانية",
                                style = MaterialTheme.typography.bodySmall,
                                color = MonoNeutralGray
                            )
                        } else {
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        val res = NagdaFunctionsClient().requestWhatsAppOtp(rawPhone = "+20$phoneDigits")
                                        res.onSuccess { map ->
                                            if (map["ok"] as? Boolean == true) {
                                                otpValue = ""
                                                resendSeconds = 60
                                            } else {
                                                errorMessage = (map["messageAr"] as? String)
                                                    ?: "خدمة التحقق عبر واتساب الرسمي غير مفعّلة حالياً."
                                            }
                                        }.onFailure { err ->
                                            errorMessage = err.localizedMessage ?: "تعذر إعادة إرسال الرمز عبر واتساب."
                                        }
                                    }
                                }
                            ) {
                                Text("إعادة إرسال الرمز الآن", color = MonoBlack, fontWeight = FontWeight.Bold)
                            }
                        }

                        TextButton(onClick = { isOtpStep = false; otpValue = ""; errorMessage = null }) {
                            Text("تغيير الرقم أو وسيلة الاستلام", color = MonoMidGray)
                        }
                    }

                    // Verify Button
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp)
                    ) {
                        Button(
                            onClick = {
                                if (otpValue.length < 6) {
                                    errorMessage = "يرجى إدخال الأرقام الستة كاملة."
                                    return@Button
                                }
                                scope.launch {
                                    val res = NagdaFunctionsClient().verifyWhatsAppOtp(code = otpValue)
                                    res.onSuccess { map ->
                                        if (map["verified"] as? Boolean == true) {
                                            onOtpVerified(
                                                OnboardingIdentity(
                                                    edition = selectedEdition,
                                                    contactLabel = contactDisplay,
                                                    displayName = fullName.trim(),
                                                    storeName = storeName.trim(),
                                                    commercialReg = commercialReg.trim(),
                                                    taxNumber = taxNumber.trim(),
                                                    commercialRegFileName = commercialFileName.trim(),
                                                    commercialRegUri = commercialFileUri.trim(),
                                                    vatEnabled = vatEnabled
                                                )
                                            )
                                        } else {
                                            val left = (map["remainingAttempts"] as? Number)?.toInt()
                                            errorMessage = if (left != null) {
                                                "رمز التحقق غير صحيح. المحاولات المتبقية: $left"
                                            } else {
                                                "رمز التحقق غير صحيح."
                                            }
                                        }
                                    }.onFailure { err ->
                                        errorMessage = err.localizedMessage ?: "تعذر التحقق من الرمز عبر الخادم."
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MonoBlack,
                                contentColor = MonoWhite
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("verify_otp_submit_button")
                        ) {
                            Text(
                                text = "تأكيد الرمز والمتابعة",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnderlineAuthTab(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(top = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = if (selected) MonoBlack else MonoNeutralGray,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(bottom = 10.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .background(if (selected) MonoBlack else Color.Transparent)
        )
    }
}

@Composable
private fun OtpChannelRadioCard(
    channel: OtpDeliveryChannel,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) MonoBlack else MonoWhite,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) PremiumGold else MonoBorderLight
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clickable(onClick = onClick)
            .testTag(channel.testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .border(
                            width = if (selected) 6.dp else 1.5.dp,
                            color = if (selected) PremiumGold else MonoNeutralGray,
                            shape = CircleShape
                        )
                )
                Text(
                    text = channel.labelAr,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) MonoWhite else MonoBlack,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                )
            }

            Icon(
                imageVector = channel.icon,
                contentDescription = null,
                tint = if (selected && channel != OtpDeliveryChannel.WHATSAPP) PremiumGold else channel.iconTint,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
