package com.example.auth

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppEdition
import com.example.ui.components.EgyptFlagBadge
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoBorderLight
import com.example.ui.theme.MonoMidGray
import com.example.ui.theme.MonoNeutralGray
import com.example.ui.theme.MonoOffWhite
import com.example.ui.theme.MonoSoftGray
import com.example.ui.theme.MonoWhite
import com.example.ui.theme.WhatsAppGreen
import kotlinx.coroutines.delay
import kotlin.random.Random

private enum class AuthMethodTab { MOBILE, EMAIL }

private enum class OtpDeliveryChannel(
    val labelAr: String,
    val icon: ImageVector,
    val iconTint: Color,
    val testTag: String
) {
    WHATSAPP("واتساب (WhatsApp)", Icons.Rounded.Chat, WhatsAppGreen, "otp_channel_whatsapp"),
    SMS("رسالة نصية (SMS)", Icons.Rounded.Sms, MonoMidGray, "otp_channel_sms"),
    EMAIL("البريد الإلكتروني (Email)", Icons.Rounded.Email, MonoMidGray, "otp_channel_email")
}

/**
 * Screen 2 — AuthOtpScreen (التسجيل واختيار وسيلة رمز التحقق)
 * Includes both the contact/channel selection screen and the 6-digit OTP verification step.
 */
@Composable
fun AuthOtpScreen(
    selectedEdition: AppEdition,
    onBack: () -> Unit,
    onOtpVerified: (contactLabel: String) -> Unit
) {
    var activeTab by remember { mutableStateOf(AuthMethodTab.MOBILE) }
    var phoneDigits by remember { mutableStateOf("") }
    var emailText by remember { mutableStateOf("") }
    var selectedChannel by remember { mutableStateOf(OtpDeliveryChannel.WHATSAPP) }

    var isOtpStep by remember { mutableStateOf(false) }
    var otpValue by remember { mutableStateOf("") }
    var expectedOtp by remember { mutableStateOf("") }
    var resendSeconds by remember { mutableIntStateOf(45) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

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
                                if (selectedChannel == OtpDeliveryChannel.EMAIL) {
                                    selectedChannel = OtpDeliveryChannel.WHATSAPP
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("tab_mobile")
                        )
                        UnderlineAuthTab(
                            title = "البريد الإلكتروني",
                            selected = activeTab == AuthMethodTab.EMAIL,
                            onClick = {
                                activeTab = AuthMethodTab.EMAIL
                                errorMessage = null
                                selectedChannel = OtpDeliveryChannel.EMAIL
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
                            color = MonoSoftGray,
                            shape = RoundedCornerShape(50.dp)
                        ) {
                            Text(
                                text = "الدخول إلى: ${selectedEdition.titleAr}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MonoBlack,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }

                        // Contact Input Field
                        if (activeTab == AuthMethodTab.MOBILE) {
                            OutlinedTextField(
                                value = phoneDigits,
                                onValueChange = { raw ->
                                    val digits = raw.filter(Char::isDigit).take(11)
                                    phoneDigits = digits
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
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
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
                                label = { Text("البريد الإلكتروني") },
                                placeholder = { Text("name@example.com", color = MonoNeutralGray) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Email, contentDescription = null, tint = MonoMidGray)
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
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
                                val valid = if (activeTab == AuthMethodTab.MOBILE) {
                                    phoneDigits.length in 10..11
                                } else {
                                    emailText.contains("@") && emailText.contains(".")
                                }
                                if (!valid) {
                                    errorMessage = if (activeTab == AuthMethodTab.MOBILE) {
                                        "يرجى إدخال رقم موبايل مصري صحيح (10 أو 11 رقم)."
                                    } else {
                                        "يرجى إدخال بريد إلكتروني صحيح."
                                    }
                                    return@Button
                                }
                                expectedOtp = Random.nextInt(100000, 999999).toString()
                                otpValue = ""
                                resendSeconds = 45
                                errorMessage = null
                                isOtpStep = true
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

                        // Honest local preview notice so user knows no live SMS gateway is billed
                        Surface(
                            color = MonoSoftGray,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MonoBorderLight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "رمز التحقق التجريبي للتجربة داخل التطبيق:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MonoNeutralGray
                                )
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = expectedOtp.chunked(3).joinToString(" "),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MonoBlack,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 3.sp
                                    )
                                }
                            }
                        }

                        // 6 Individual OTP Digit Boxes
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            BasicTextField(
                                value = otpValue,
                                onValueChange = { raw ->
                                    val digits = raw.filter(Char::isDigit).take(6)
                                    otpValue = digits
                                    errorMessage = null
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
                                    expectedOtp = Random.nextInt(100000, 999999).toString()
                                    otpValue = ""
                                    resendSeconds = 45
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
                                if (otpValue != expectedOtp) {
                                    errorMessage = "رمز التحقق غير مطابق، راجع الرمز المعروض أعلاه."
                                    return@Button
                                }
                                onOtpVerified(contactDisplay)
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
        color = MonoWhite,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MonoBlack else MonoBorderLight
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
                            color = if (selected) MonoBlack else MonoNeutralGray,
                            shape = CircleShape
                        )
                )
                Text(
                    text = channel.labelAr,
                    style = MaterialTheme.typography.titleSmall,
                    color = MonoBlack,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                )
            }

            Icon(
                imageVector = channel.icon,
                contentDescription = null,
                tint = channel.iconTint,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
