package com.example.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.core.BilingualInput
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoBorderLight
import com.example.ui.theme.MonoMidGray
import com.example.ui.theme.MonoNeutralGray
import com.example.ui.theme.MonoWhite
import com.example.ui.theme.PremiumGoldBorder
import com.example.ui.theme.PremiumGoldDark
import com.example.ui.theme.PremiumGoldSoft
import com.example.ui.theme.RouteEmerald
import com.example.ui.theme.RouteEmeraldDark
import com.example.ui.theme.WhatsAppGreen

@Composable
fun CountryCodePickerButton(
    selectedCountry: CountryCodeOption,
    isEnglish: Boolean,
    onSelect: (CountryCodeOption) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Surface(
            color = MonoWhite,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MonoBorderLight),
            modifier = Modifier
                .height(54.dp)
                .clickable { expanded = true }
                .testTag("country_code_picker")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = "${selectedCountry.iso} ${selectedCountry.dialCode}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MonoBlack
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ArrowDropDown,
                    contentDescription = if (isEnglish) "Select country code" else "اختر كود الدولة",
                    tint = MonoBlack,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            AuthValidation.supportedCountries.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (isEnglish) "${option.labelEn} (${option.dialCode})"
                            else "${option.labelAr} (${option.dialCode})",
                            fontWeight = if (option == selectedCountry) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                    modifier = Modifier.testTag("country_option_${option.iso.lowercase()}")
                )
            }
        }
    }
}

@Composable
fun MerchantRegistrationFields(
    isEnglish: Boolean,
    storeName: String,
    commercialReg: String,
    taxNumber: String,
    commercialFileName: String,
    vatEnabled: Boolean,
    onStoreNameChange: (String) -> Unit,
    onCommercialRegChange: (String) -> Unit,
    onTaxNumberChange: (String) -> Unit,
    onAttachClick: () -> Unit,
    onVatToggle: (Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = storeName,
            onValueChange = { onStoreNameChange(it.take(80)) },
            label = { Text(if (isEnglish) "Store / Business Name" else "اسم المحل / المتجر") },
            leadingIcon = { Icon(Icons.Rounded.Storefront, contentDescription = null, tint = MonoMidGray) },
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
            modifier = Modifier.fillMaxWidth().testTag("auth_store_name_input")
        )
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
                    text = if (isEnglish) "Commercial & Tax File (Optional for 14% VAT invoices)"
                    else "الملف التجاري والضريبي (اختياري لفواتير ضريبة 14%)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MonoBlack,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = commercialReg,
                        onValueChange = { onCommercialRegChange(AuthValidation.normalizeDigits(it).take(30)) },
                        label = { Text(if (isEnglish) "Commercial Reg." else "السجل التجاري") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = taxNumber,
                        onValueChange = { onTaxNumberChange(AuthValidation.normalizeDigits(it).take(30)) },
                        label = { Text(if (isEnglish) "Tax Number" else "الرقم الضريبي") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedButton(
                    onClick = onAttachClick,
                    border = BorderStroke(1.dp, if (commercialFileName.isNotBlank()) RouteEmerald else MonoBorderLight),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("auth_attach_commercial_file_button")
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
                            if (isEnglish) "Attached: $commercialFileName" else "تم إرفاق: $commercialFileName"
                        } else {
                            if (isEnglish) "Attach Commercial File (Optional)" else "إرفاق الملف التجاري (اختياري)"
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
                        text = if (isEnglish) "Enable 14% VAT Invoicing" else "تفعيل ضريبة القيمة المضافة (14%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MonoBlack
                    )
                    Switch(checked = vatEnabled, onCheckedChange = onVatToggle)
                }
            }
        }
    }
}

@Composable
fun WhatsAppOtpVerificationStep(
    isEnglish: Boolean,
    authMode: AuthMode,
    contactDisplay: String,
    otpValue: String,
    resendSeconds: Int,
    isBusy: Boolean,
    errorMessage: String?,
    onOtpChange: (String) -> Unit,
    onResendClick: () -> Unit,
    onChangeNumberClick: () -> Unit,
    onVerifyClick: () -> Unit,
    modifier: Modifier = Modifier,
    previewOtpCode: String? = null,
    onFillPreviewOtp: (() -> Unit)? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Chat,
                contentDescription = null,
                tint = WhatsAppGreen,
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = if (isEnglish) "Enter 6-Digit WhatsApp Code" else "أدخل الرمز المكون من 6 أرقام",
                style = MaterialTheme.typography.headlineSmall,
                color = MonoBlack,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = contactDisplay,
                    style = MaterialTheme.typography.titleMedium,
                    color = MonoBlack,
                    fontWeight = FontWeight.Bold
                )
            }
            if (!previewOtpCode.isNullOrBlank()) {
                Surface(
                    color = Color(0xFFFFF8E1),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, Color(0xFFF59E0B)),
                    modifier = Modifier.fillMaxWidth().testTag("debug_preview_otp_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isEnglish) {
                                "Preview Test Mode — Temporary OTP (not sent via live WhatsApp)"
                            } else {
                                "وضع المعاينة التجريبي — رمز تحقق مؤقت (لحين تفعيل الربط الفعلي)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF92400E),
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = previewOtpCode.chunked(3).joinToString(" "),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MonoBlack,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.testTag("debug_preview_otp_code")
                            )
                        }
                        if (onFillPreviewOtp != null) {
                            OutlinedButton(
                                onClick = onFillPreviewOtp,
                                border = BorderStroke(1.dp, Color(0xFFD97706)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(48.dp).testTag("fill_preview_otp_button")
                            ) {
                                Text(
                                    text = if (isEnglish) "Fill Code Automatically" else "تعبئة الرمز تلقائياً",
                                    color = Color(0xFF92400E),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            } else {
                Surface(
                    color = PremiumGoldSoft,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, PremiumGoldBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isEnglish) {
                            "Sent via official Meta WhatsApp Business only (no SMS or Email OTP). " +
                                if (authMode == AuthMode.REGISTER) "A new Firebase account will be created automatically."
                                else "You will sign in to your existing account."
                        } else {
                            "تم الإرسال عبر واتساب الرسمي فقط (بدون SMS أو بريد). " +
                                if (authMode == AuthMode.REGISTER) "سيتم إنشاء حسابك تلقائياً بعد التأكيد."
                                else "سيتم تسجيل دخولك إلى حسابك الحالي."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = PremiumGoldDark,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                BasicTextField(
                    value = otpValue,
                    onValueChange = { onOtpChange(AuthValidation.normalizeDigits(it).take(6)) },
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
                Surface(
                    color = Color(0xFFFDECEC),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFB71C1C),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (resendSeconds > 0) {
                Text(
                    text = if (isEnglish) "Resend code in ${resendSeconds}s"
                    else "إعادة إرسال الرمز خلال $resendSeconds ثانية",
                    style = MaterialTheme.typography.bodySmall,
                    color = MonoNeutralGray
                )
            } else {
                TextButton(
                    onClick = onResendClick,
                    enabled = !isBusy,
                    modifier = Modifier.testTag("otp_resend_button")
                ) {
                    Text(
                        text = if (isEnglish) "Resend WhatsApp Code" else "إعادة إرسال الرمز عبر واتساب",
                        color = MonoBlack,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            TextButton(
                onClick = onChangeNumberClick,
                modifier = Modifier.testTag("otp_change_number_button")
            ) {
                Text(
                    text = if (isEnglish) "Change phone number" else "تغيير رقم الهاتف",
                    color = MonoMidGray
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Button(
                onClick = onVerifyClick,
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("verify_otp_submit_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MonoWhite, strokeWidth = 2.dp)
                } else {
                    Text(
                        text = if (isEnglish) "Verify & Continue" else "تأكيد الرمز والمتابعة",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
