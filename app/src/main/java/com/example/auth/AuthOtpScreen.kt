package com.example.auth

import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneIphone
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.BuildConfig
import com.example.core.BilingualInput
import com.example.data.AppEdition
import com.example.data.NagdaFunctionsClient
import com.example.ui.components.NagdaLogo
import java.security.SecureRandom
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoBorderLight
import com.example.ui.theme.MonoMidGray
import com.example.ui.theme.MonoNeutralGray
import com.example.ui.theme.MonoOffWhite
import com.example.ui.theme.MonoWhite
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

/**
 * Screen 2 — AuthOtpScreen (Redesigned Independent 4-Method Authentication)
 * Supports Register & Sign In independently (NO Google/Apple prerequisite for Phone or Email!):
 * 1) Continue with Phone / WhatsApp (Official Meta WhatsApp Business OTP -> Firebase Custom Token)
 * 2) Continue with Email (Firebase createUserWithEmailAndPassword / signInWithEmailAndPassword + Reset)
 * 3) Continue with Google (Jetpack Credential Manager)
 * 4) Continue with Apple (Firebase OAuthProvider)
 */
@Composable
fun AuthOtpScreen(
    selectedEdition: AppEdition,
    isEnglish: Boolean = false,
    onToggleLanguage: () -> Unit = {},
    onBack: () -> Unit,
    onFirebaseAuthSuccess: (identity: OnboardingIdentity) -> Unit = {},
    onOtpVerified: (identity: OnboardingIdentity) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val functionsClient = remember { NagdaFunctionsClient() }

    var authMode by remember { mutableStateOf(AuthMode.REGISTER) }
    var primaryMethod by remember { mutableStateOf(AuthPrimaryMethod.PHONE_WHATSAPP) }
    var selectedCountry by remember { mutableStateOf(AuthValidation.supportedCountries.first()) }

    var fullName by remember { mutableStateOf("") }
    var storeName by remember { mutableStateOf("") }
    var commercialReg by remember { mutableStateOf("") }
    var taxNumber by remember { mutableStateOf("") }
    var commercialFileName by remember { mutableStateOf("") }
    var commercialFileUri by remember { mutableStateOf("") }
    var vatEnabled by remember { mutableStateOf(true) }

    var phoneDigits by remember { mutableStateOf("") }
    var emailText by remember { mutableStateOf("") }
    var passwordText by remember { mutableStateOf("") }
    var confirmPasswordText by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    var isOtpStep by remember { mutableStateOf(false) }
    var activeChallengeId by remember { mutableStateOf("") }
    var verifiedE164 by remember { mutableStateOf("") }
    var otpValue by remember { mutableStateOf("") }
    var resendSeconds by remember { mutableIntStateOf(60) }

    var isBusy by remember { mutableStateOf(false) }
    var busyProvider by remember { mutableStateOf<SocialAuthProvider?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    // Debug/Preview-only temporary OTP state (strictly gated by BuildConfig.DEBUG; never active in release!)
    var isDebugPreviewOtpMode by remember { mutableStateOf(false) }
    var debugPreviewOtpCode by remember { mutableStateOf<String?>(null) }
    var debugOtpAttempts by remember { mutableIntStateOf(0) }

    fun generateSecureDebugOtp(): String {
        val code = 100000 + SecureRandom().nextInt(900000)
        return code.toString()
    }

    fun launchDebugPreviewOtp(targetContact: String) {
        if (!BuildConfig.DEBUG) return
        isDebugPreviewOtpMode = true
        debugPreviewOtpCode = generateSecureDebugOtp()
        debugOtpAttempts = 0
        verifiedE164 = targetContact
        otpValue = ""
        resendSeconds = 60
        errorMessage = null
        infoMessage = null
        isOtpStep = true
    }

    val commercialDocPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            commercialFileUri = uri.toString()
            val displayName = try {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            } catch (_: Exception) {
                null
            }
            commercialFileName = displayName?.takeIf { it.isNotBlank() } ?: "commercial_register.pdf"
        }
    }

    fun buildIdentity(contact: String, methodTag: String, fallbackName: String = ""): OnboardingIdentity {
        val currentUser = Firebase.auth.currentUser
        return OnboardingIdentity(
            edition = selectedEdition,
            contactLabel = contact.ifBlank { currentUser?.email.orEmpty().ifBlank { currentUser?.phoneNumber.orEmpty() } },
            displayName = fullName.trim().ifBlank { currentUser?.displayName.orEmpty().ifBlank { fallbackName } },
            storeName = storeName.trim(),
            commercialReg = commercialReg.trim(),
            taxNumber = taxNumber.trim(),
            commercialRegFileName = commercialFileName.trim(),
            commercialRegUri = commercialFileUri.trim(),
            vatEnabled = vatEnabled,
            authMethod = methodTag
        )
    }

    fun triggerSocialSignIn(provider: SocialAuthProvider) {
        errorMessage = null
        infoMessage = null
        busyProvider = provider
        onSocialProviderSignInClicked(
            provider = provider,
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = {
                busyProvider = null
                val user = Firebase.auth.currentUser
                onFirebaseAuthSuccess(
                    buildIdentity(
                        contact = user?.email.orEmpty(),
                        methodTag = if (provider == SocialAuthProvider.GOOGLE) "google" else "apple"
                    )
                )
            },
            onAuthCancelled = { busyProvider = null },
            onAuthError = { msg ->
                busyProvider = null
                errorMessage = msg
            }
        )
    }

    fun requestWhatsAppCode() {
        errorMessage = null
        infoMessage = null
        if (authMode == AuthMode.REGISTER) {
            AuthValidation.validateFullName(fullName, isEnglish)?.let {
                errorMessage = it
                return
            }
            if (selectedEdition == AppEdition.MERCHANT && storeName.trim().length < 2) {
                errorMessage = if (isEnglish) "Please enter your store name." else "يرجى كتابة اسم المحل أو المتجر."
                return
            }
        }
        AuthValidation.validatePhone(phoneDigits, selectedCountry, isEnglish)?.let {
            errorMessage = it
            return
        }

        isBusy = true
        scope.launch {
            val res = functionsClient.requestWhatsAppAuthOtp(
                rawPhone = phoneDigits,
                countryCode = selectedCountry.dialCode,
                mode = authMode.name,
                fullName = fullName,
                requestedRole = selectedEdition.roleKey
            )
            isBusy = false
            res.onSuccess { map ->
                if (map["ok"] as? Boolean == true) {
                    isDebugPreviewOtpMode = false
                    debugPreviewOtpCode = null
                    activeChallengeId = (map["challengeId"] as? String).orEmpty()
                    verifiedE164 = (map["e164"] as? String).orEmpty()
                    otpValue = ""
                    resendSeconds = (map["resendCooldownSec"] as? Number)?.toInt() ?: 60
                    isOtpStep = true
                } else {
                    val status = (map["status"] as? String).orEmpty()
                    if (BuildConfig.DEBUG && status == "WHATSAPP_BUSINESS_API_NOT_CONFIGURED") {
                        launchDebugPreviewOtp("${selectedCountry.dialCode} $phoneDigits")
                    } else {
                        errorMessage = if (isEnglish) {
                            (map["messageEn"] as? String) ?: "Official WhatsApp OTP is currently unavailable. Please use Email, Google, or Apple."
                        } else {
                            (map["messageAr"] as? String) ?: "خدمة التحقق عبر واتساب الرسمي غير متاحة حالياً. يمكنك المتابعة بالبريد الإلكتروني أو Google أو Apple."
                        }
                    }
                }
            }.onFailure { err ->
                if (BuildConfig.DEBUG) {
                    launchDebugPreviewOtp("${selectedCountry.dialCode} $phoneDigits")
                } else {
                    errorMessage = err.localizedMessage ?: if (isEnglish) {
                        "Could not reach WhatsApp verification service. Please try again."
                    } else {
                        "تعذر الاتصال بخدمة واتساب الرسمية حالياً. يرجى المحاولة لاحقاً."
                    }
                }
            }
        }
    }

    fun submitEmailAuth() {
        errorMessage = null
        infoMessage = null
        if (authMode == AuthMode.REGISTER) {
            AuthValidation.validateFullName(fullName, isEnglish)?.let { errorMessage = it; return }
            if (selectedEdition == AppEdition.MERCHANT && storeName.trim().length < 2) {
                errorMessage = if (isEnglish) "Please enter your store name." else "يرجى كتابة اسم المحل أو المتجر."
                return
            }
        }
        AuthValidation.validateEmail(emailText, isEnglish)?.let { errorMessage = it; return }
        if (authMode == AuthMode.REGISTER) {
            AuthValidation.validatePassword(passwordText, isEnglish)?.let { errorMessage = it; return }
            AuthValidation.validatePasswordConfirmation(passwordText, confirmPasswordText, isEnglish)?.let {
                errorMessage = it; return
            }
        } else if (passwordText.isBlank()) {
            errorMessage = if (isEnglish) "Please enter your password." else "يرجى إدخال كلمة المرور."
            return
        }

        isBusy = true
        if (authMode == AuthMode.REGISTER) {
            registerWithEmailPassword(
                displayName = fullName,
                email = emailText,
                password = passwordText,
                isEnglish = isEnglish,
                scope = scope,
                onSuccess = {
                    isBusy = false
                    onFirebaseAuthSuccess(buildIdentity(emailText.trim(), "email_password"))
                },
                onError = { msg ->
                    isBusy = false
                    errorMessage = msg
                }
            )
        } else {
            signInWithEmailPassword(
                email = emailText,
                password = passwordText,
                isEnglish = isEnglish,
                scope = scope,
                onSuccess = {
                    isBusy = false
                    onFirebaseAuthSuccess(buildIdentity(emailText.trim(), "email_password"))
                },
                onError = { msg ->
                    isBusy = false
                    errorMessage = msg
                }
            )
        }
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

    val contactDisplay = verifiedE164.ifBlank { "${selectedCountry.dialCode} $phoneDigits" }
    val layoutDir = if (isEnglish) LayoutDirection.Ltr else LayoutDirection.Rtl

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        Box(modifier = Modifier.fillMaxSize().background(MonoOffWhite)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .widthIn(max = 480.dp)
                    .align(Alignment.Center)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                if (isOtpStep) {
                                    isOtpStep = false
                                    otpValue = ""
                                    errorMessage = null
                                } else onBack()
                            },
                            modifier = Modifier.testTag("auth_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = if (isEnglish) "Back" else "رجوع",
                                tint = MonoBlack
                            )
                        }
                        NagdaLogo(
                            size = 32.dp,
                            isDarkSurface = false,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = when {
                                isOtpStep -> if (isEnglish) "Verify WhatsApp Code" else "تأكيد رمز واتساب"
                                authMode == AuthMode.REGISTER -> if (isEnglish) "Create Account" else "إنشاء حساب جديد"
                                else -> if (isEnglish) "Sign In" else "تسجيل الدخول"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = MonoBlack,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    TextButton(
                        onClick = onToggleLanguage,
                        modifier = Modifier.testTag("auth_otp_language_toggle")
                    ) {
                        Text(
                            text = if (isEnglish) "عربي" else "EN",
                            color = MonoBlack,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (isOtpStep) {
                    WhatsAppOtpVerificationStep(
                        modifier = Modifier.weight(1f),
                        isEnglish = isEnglish,
                        authMode = authMode,
                        contactDisplay = contactDisplay,
                        otpValue = otpValue,
                        resendSeconds = resendSeconds,
                        isBusy = isBusy,
                        errorMessage = errorMessage,
                        previewOtpCode = if (BuildConfig.DEBUG && isDebugPreviewOtpMode) debugPreviewOtpCode else null,
                        onFillPreviewOtp = if (BuildConfig.DEBUG && isDebugPreviewOtpMode) {
                            {
                                debugPreviewOtpCode?.let {
                                    otpValue = it
                                    errorMessage = null
                                }
                            }
                        } else null,
                        onOtpChange = { otpValue = it; errorMessage = null },
                        onResendClick = {
                            if (BuildConfig.DEBUG && isDebugPreviewOtpMode) {
                                launchDebugPreviewOtp(contactDisplay)
                            } else {
                                requestWhatsAppCode()
                            }
                        },
                        onChangeNumberClick = {
                            isOtpStep = false
                            isDebugPreviewOtpMode = false
                            debugPreviewOtpCode = null
                            otpValue = ""
                            errorMessage = null
                        },
                        onVerifyClick = {
                            if (otpValue.length < 6) {
                                errorMessage = if (isEnglish) "Enter all 6 digits." else "يرجى إدخال الأرقام الستة كاملة."
                                return@WhatsAppOtpVerificationStep
                            }
                            if (BuildConfig.DEBUG && isDebugPreviewOtpMode) {
                                val expected = debugPreviewOtpCode
                                if (expected != null && otpValue == expected) {
                                    debugPreviewOtpCode = null
                                    isDebugPreviewOtpMode = false
                                    errorMessage = null
                                    onOtpVerified(buildIdentity(contactDisplay, "debug_preview_otp"))
                                } else {
                                    debugOtpAttempts++
                                    val remaining = (5 - debugOtpAttempts).coerceAtLeast(0)
                                    if (remaining == 0) {
                                        debugPreviewOtpCode = generateSecureDebugOtp()
                                        debugOtpAttempts = 0
                                        otpValue = ""
                                        errorMessage = if (isEnglish) {
                                            "Too many attempts. A new temporary preview code was generated."
                                        } else {
                                            "تم تجاوز الحد الأقصى للمحاولات. تم توليد رمز معاينة مؤقت جديد."
                                        }
                                    } else {
                                        errorMessage = if (isEnglish) {
                                            "Incorrect code. Remaining attempts: $remaining"
                                        } else {
                                            "رمز التحقق غير صحيح. المحاولات المتبقية: $remaining"
                                        }
                                    }
                                }
                                return@WhatsAppOtpVerificationStep
                            }
                            isBusy = true
                            scope.launch {
                                val res = functionsClient.verifyWhatsAppAuthOtp(
                                    challengeId = activeChallengeId,
                                    code = otpValue,
                                    storeName = storeName,
                                    commercialReg = commercialReg,
                                    taxNumber = taxNumber
                                )
                                res.onSuccess { map ->
                                    val customToken = (map["customToken"] as? String).orEmpty()
                                    if (map["verified"] as? Boolean == true && customToken.isNotBlank()) {
                                        signInWithWhatsAppCustomToken(
                                            customToken = customToken,
                                            isEnglish = isEnglish,
                                            scope = scope,
                                            onSuccess = {
                                                isBusy = false
                                                onFirebaseAuthSuccess(buildIdentity(contactDisplay, "whatsapp_otp"))
                                            },
                                            onError = { msg ->
                                                isBusy = false
                                                errorMessage = msg
                                            }
                                        )
                                    } else {
                                        isBusy = false
                                        errorMessage = if (isEnglish) {
                                            (map["messageEn"] as? String) ?: "Incorrect OTP code."
                                        } else {
                                            (map["messageAr"] as? String) ?: "رمز التحقق غير صحيح."
                                        }
                                    }
                                }.onFailure { err ->
                                    isBusy = false
                                    errorMessage = err.localizedMessage ?: if (isEnglish) {
                                        "Failed to verify code."
                                    } else {
                                        "تعذر التحقق من الرمز عبر الخادم."
                                    }
                                }
                            }
                        }
                    )
                } else {
                    // Register | Sign In Mode Segmented Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MonoWhite)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            AuthMode.REGISTER to (if (isEnglish) "Register" else "إنشاء حساب"),
                            AuthMode.SIGN_IN to (if (isEnglish) "Sign In" else "تسجيل الدخول")
                        ).forEach { (mode, label) ->
                            val selected = authMode == mode
                            Surface(
                                color = if (selected) MonoBlack else Color.Transparent,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable {
                                        authMode = mode
                                        errorMessage = null
                                        infoMessage = null
                                    }
                                    .testTag(if (mode == AuthMode.REGISTER) "auth_mode_register" else "auth_mode_signin")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        color = if (selected) MonoWhite else MonoMidGray,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }

                    // 4 Visible Methods — Tabs for Phone/WhatsApp & Email
                    Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        MethodTab(
                            title = if (isEnglish) "Phone / WhatsApp" else "الموبايل / واتساب",
                            selected = primaryMethod == AuthPrimaryMethod.PHONE_WHATSAPP,
                            onClick = { primaryMethod = AuthPrimaryMethod.PHONE_WHATSAPP; errorMessage = null; infoMessage = null },
                            modifier = Modifier.weight(1f).testTag("tab_mobile")
                        )
                        MethodTab(
                            title = if (isEnglish) "Email" else "البريد الإلكتروني",
                            selected = primaryMethod == AuthPrimaryMethod.EMAIL_PASSWORD,
                            onClick = { primaryMethod = AuthPrimaryMethod.EMAIL_PASSWORD; errorMessage = null; infoMessage = null },
                            modifier = Modifier.weight(1f).testTag("tab_email")
                        )
                    }
                    HorizontalDivider(color = MonoBorderLight, thickness = 1.dp)

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Role pill
                        Surface(
                            color = PremiumGoldSoft,
                            shape = RoundedCornerShape(50.dp),
                            border = BorderStroke(1.dp, PremiumGoldBorder)
                        ) {
                            Text(
                                text = if (isEnglish) "App: ${selectedEdition.titleEn}" else "الدخول إلى: ${selectedEdition.titleAr}",
                                style = MaterialTheme.typography.labelMedium,
                                color = PremiumGoldDark,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }

                        if (authMode == AuthMode.REGISTER) {
                            OutlinedTextField(
                                value = fullName,
                                onValueChange = { fullName = it.take(80); errorMessage = null },
                                label = {
                                    Text(
                                        when (selectedEdition) {
                                            AppEdition.TECHNICIAN -> if (isEnglish) "Technician Name" else "اسم الفني / اسم الشهرة"
                                            AppEdition.MERCHANT -> if (isEnglish) "Owner / Merchant Name" else "اسم التاجر / المالك"
                                            else -> if (isEnglish) "Full Name" else "الاسم الكامل"
                                        }
                                    )
                                },
                                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, tint = MonoMidGray) },
                                singleLine = true,
                                keyboardOptions = BilingualInput.textOptions(imeAction = ImeAction.Next),
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors(),
                                modifier = Modifier.fillMaxWidth().testTag("auth_full_name_input")
                            )

                            if (selectedEdition == AppEdition.MERCHANT) {
                                MerchantRegistrationFields(
                                    isEnglish = isEnglish,
                                    storeName = storeName,
                                    commercialReg = commercialReg,
                                    taxNumber = taxNumber,
                                    commercialFileName = commercialFileName,
                                    vatEnabled = vatEnabled,
                                    onStoreNameChange = { storeName = it; errorMessage = null },
                                    onCommercialRegChange = { commercialReg = it },
                                    onTaxNumberChange = { taxNumber = it },
                                    onAttachClick = { commercialDocPicker.launch(arrayOf("application/pdf", "image/*")) },
                                    onVatToggle = { vatEnabled = it }
                                )
                            }
                        }

                        if (primaryMethod == AuthPrimaryMethod.PHONE_WHATSAPP) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CountryCodePickerButton(
                                    selectedCountry = selectedCountry,
                                    isEnglish = isEnglish,
                                    onSelect = { selectedCountry = it; errorMessage = null }
                                )
                                OutlinedTextField(
                                    value = phoneDigits,
                                    onValueChange = {
                                        phoneDigits = AuthValidation.normalizeDigits(it).take(selectedCountry.maxDigits)
                                        errorMessage = null
                                    },
                                    label = { Text(if (isEnglish) "Mobile Number" else "رقم الموبايل") },
                                    placeholder = { Text("10X XXX XXXX", color = MonoNeutralGray) },
                                    singleLine = true,
                                    keyboardOptions = BilingualInput.phoneOptions(imeAction = ImeAction.Done),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors(),
                                    modifier = Modifier.weight(1f).testTag("auth_phone_input")
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Chat, contentDescription = null, tint = WhatsAppGreen, modifier = Modifier.size(16.dp))
                                Text(
                                    text = if (isEnglish) "OTP sent via official Meta WhatsApp Business only (no SMS/Email)."
                                    else "يصل رمز التحقق عبر واتساب الرسمي فقط (بدون SMS أو بريد).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MonoMidGray
                                )
                            }
                        } else {
                            OutlinedTextField(
                                value = emailText,
                                onValueChange = { emailText = it; errorMessage = null },
                                label = { Text(if (isEnglish) "Email Address" else "البريد الإلكتروني") },
                                placeholder = { Text("name@example.com", color = MonoNeutralGray) },
                                leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null, tint = MonoMidGray) },
                                singleLine = true,
                                keyboardOptions = BilingualInput.emailOptions(imeAction = ImeAction.Next),
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors(),
                                modifier = Modifier.fillMaxWidth().testTag("auth_email_input")
                            )
                            OutlinedTextField(
                                value = passwordText,
                                onValueChange = { passwordText = it; errorMessage = null },
                                label = { Text(if (isEnglish) "Password" else "كلمة المرور") },
                                leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = MonoMidGray) },
                                trailingIcon = {
                                    IconButton(onClick = { showPassword = !showPassword }) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = if (isEnglish) "Toggle password" else "إظهار/إخفاء كلمة المرور"
                                        )
                                    }
                                },
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors(),
                                modifier = Modifier.fillMaxWidth().testTag("auth_password_input")
                            )
                            if (authMode == AuthMode.REGISTER) {
                                OutlinedTextField(
                                    value = confirmPasswordText,
                                    onValueChange = { confirmPasswordText = it; errorMessage = null },
                                    label = { Text(if (isEnglish) "Confirm Password" else "تأكيد كلمة المرور") },
                                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = MonoMidGray) },
                                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors(),
                                    modifier = Modifier.fillMaxWidth().testTag("auth_confirm_password_input")
                                )
                                Text(
                                    text = if (isEnglish) "Min 8 chars with uppercase, lowercase, and a number."
                                    else "8 أحرف على الأقل تشمل حرفاً كبيراً وحرفاً صغيراً ورقماً.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MonoMidGray
                                )
                            } else {
                                TextButton(
                                    onClick = {
                                        errorMessage = null
                                        sendPasswordResetEmail(
                                            email = emailText,
                                            isEnglish = isEnglish,
                                            scope = scope,
                                            onSuccess = { msg -> infoMessage = msg },
                                            onError = { msg -> errorMessage = msg }
                                        )
                                    },
                                    modifier = Modifier.align(Alignment.End).testTag("auth_forgot_password_button")
                                ) {
                                    Text(
                                        text = if (isEnglish) "Forgot password?" else "نسيت كلمة المرور؟",
                                        color = MonoBlack,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        if (!errorMessage.isNullOrBlank()) {
                            Surface(
                                color = Color(0xFFFDECEC),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = errorMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFB71C1C),
                                        textAlign = TextAlign.Center
                                    )
                                    if (BuildConfig.DEBUG) {
                                        OutlinedButton(
                                            onClick = {
                                                val target = if (primaryMethod == AuthPrimaryMethod.EMAIL_PASSWORD) {
                                                    emailText.trim().ifBlank { "preview@nagda-egypt.com" }
                                                } else {
                                                    "${selectedCountry.dialCode} ${phoneDigits.ifBlank { "1000000000" }}"
                                                }
                                                launchDebugPreviewOtp(target)
                                            },
                                            border = BorderStroke(1.dp, Color(0xFFD97706)),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.height(48.dp).testTag("open_preview_otp_button")
                                        ) {
                                            Text(
                                                text = if (isEnglish) "Continue to Preview OTP Page"
                                                else "التحويل إلى صفحة OTP (وضع المعاينة)",
                                                color = Color(0xFF92400E),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (!infoMessage.isNullOrBlank()) {
                            Surface(
                                color = RouteEmeraldSoft,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, RouteEmerald.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = infoMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RouteEmeraldDark,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                if (primaryMethod == AuthPrimaryMethod.PHONE_WHATSAPP) requestWhatsAppCode()
                                else submitEmailAuth()
                            },
                            enabled = !isBusy && busyProvider == null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag(
                                    if (primaryMethod == AuthPrimaryMethod.PHONE_WHATSAPP) "send_otp_button"
                                    else "email_auth_submit_button"
                                )
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MonoWhite, strokeWidth = 2.dp)
                            } else {
                                Text(
                                    text = when {
                                        primaryMethod == AuthPrimaryMethod.PHONE_WHATSAPP ->
                                            if (isEnglish) "Continue with Phone / WhatsApp" else "المتابعة برقم الموبايل / واتساب"
                                        authMode == AuthMode.REGISTER ->
                                            if (isEnglish) "Create Email Account" else "إنشاء حساب بالبريد الإلكتروني"
                                        else ->
                                            if (isEnglish) "Sign In with Email" else "تسجيل الدخول بالبريد الإلكتروني"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HorizontalDivider(modifier = Modifier.weight(1f), color = MonoBorderLight)
                            Text(
                                text = if (isEnglish) "Or continue with" else "أو المتابعة عبر",
                                style = MaterialTheme.typography.labelSmall,
                                color = MonoMidGray,
                                fontWeight = FontWeight.Bold
                            )
                            HorizontalDivider(modifier = Modifier.weight(1f), color = MonoBorderLight)
                        }

                        // Option 3: Google
                        OutlinedButton(
                            onClick = { triggerSocialSignIn(SocialAuthProvider.GOOGLE) },
                            enabled = !isBusy && busyProvider == null,
                            border = BorderStroke(1.2.dp, MonoBorderLight),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = MonoWhite, contentColor = MonoBlack),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag(SocialAuthProvider.GOOGLE.testTag)
                        ) {
                            if (busyProvider == SocialAuthProvider.GOOGLE) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MonoBlack)
                            } else {
                                Box(
                                    modifier = Modifier.size(24.dp).clip(CircleShape).background(Color(0xFFF3F4F6)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("G", fontWeight = FontWeight.ExtraBold, color = Color(0xFFDB4437), fontSize = 14.sp)
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = if (isEnglish) "Continue with Google" else "المتابعة بحساب Google",
                                    fontWeight = FontWeight.Bold,
                                    color = MonoBlack
                                )
                            }
                        }

                        // Option 4: Apple
                        Button(
                            onClick = { triggerSocialSignIn(SocialAuthProvider.APPLE) },
                            enabled = !isBusy && busyProvider == null,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag(SocialAuthProvider.APPLE.testTag)
                        ) {
                            if (busyProvider == SocialAuthProvider.APPLE) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MonoWhite)
                            } else {
                                Icon(Icons.Rounded.PhoneIphone, contentDescription = null, tint = MonoWhite, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (isEnglish) "Continue with Apple" else "المتابعة بحساب Apple",
                                    fontWeight = FontWeight.Bold,
                                    color = MonoWhite
                                )
                            }
                        }

                        Text(
                            text = if (isEnglish) "By continuing, you agree to Nagda Egypt's Terms & Privacy Policy."
                            else "بالمتابعة، أنت توافق على الشروط والأحكام وسياسة الخصوصية.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MonoNeutralGray,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MethodTab(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom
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
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MonoWhite,
    unfocusedContainerColor = MonoWhite,
    focusedBorderColor = MonoBlack,
    unfocusedBorderColor = MonoBorderLight,
    focusedLabelColor = MonoBlack
)
