package com.example.ui.components

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContactPhone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SupportAgent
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.BilingualInput
import com.example.core.ContactsInviteHelper
import com.example.core.DeviceContactItem
import com.example.data.AppConfigStore
import com.example.data.AppEdition
import com.example.data.ReferralRewardType
import com.example.ui.theme.EmergencyRed
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoWhite
import com.example.ui.theme.NagdaGradients
import com.example.ui.theme.PremiumGold
import com.example.ui.theme.PremiumGoldBright
import com.example.ui.theme.PremiumGoldSoft
import com.example.ui.theme.RouteEmerald
import com.example.ui.theme.RouteEmeraldSoft

private val STANDARD_PAYMENT_OPTIONS = listOf(
    "كاش",
    "فيزا / ماستركارد بنكية",
    "إنستاباي (InstaPay)",
    "فودافون كاش",
    "حساب بنكي (IBAN)",
    "Apple Pay"
)

private val SUPPORT_CATEGORIES = listOf(
    "مشكلة في طلب استغاثة",
    "الدفع أو المحفظة",
    "استيكر QR والخصوصية",
    "تفعيل حساب فني / تاجر",
    "اقتراح أو شكوى عامة"
)

@Composable
fun ReferralRewardsCard(
    userDisplayName: String,
    configStore: AppConfigStore,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val config by configStore.config.collectAsStateWithLifecycle()
    var showContactsDialog by remember { mutableStateOf(false) }
    var loadedContacts by remember { mutableStateOf<List<DeviceContactItem>>(emptyList()) }
    var contactSearch by remember { mutableStateOf("") }

    val referralCode = remember(userDisplayName) {
        val clean = userDisplayName.filter { it.isLetterOrDigit() }.take(4).ifBlank { "NGD" }.uppercase()
        "NGD-$clean-2026"
    }
    val rewardText = if (!config.referralRewardEnabled) {
        "برنامج المكافآت متوقف مؤقتاً"
    } else if (config.referralRewardType == ReferralRewardType.CASH) {
        "${config.referralRewardAmountEgp} ج.م كاش لكل دعوة"
    } else {
        config.referralGiftLabel
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            loadedContacts = ContactsInviteHelper.loadPhoneContacts(context)
            showContactsDialog = true
        } else {
            onNotify("يمكنك مشاركة رابط الدعوة مباشرة بدون إذن الأسماء.")
            ContactsInviteHelper.shareInvite(context, referralCode, rewardText)
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MonoBlack),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.3.dp, PremiumGold),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("referral_rewards_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(NagdaGradients.ObsidianGoldCard)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(PremiumGold.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CardGiftcard,
                            contentDescription = null,
                            tint = PremiumGold
                        )
                    }
                    Column {
                        Text(
                            text = "ادعُ أصدقاءك واربح مكافآت",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MonoWhite
                        )
                        Text(
                            text = rewardText,
                            style = MaterialTheme.typography.bodySmall,
                            color = PremiumGold
                        )
                    }
                }
                Surface(
                    color = PremiumGold.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, PremiumGold.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "${config.referralBalanceEgp} ج.م",
                        color = PremiumGold,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Surface(
                color = MonoWhite.copy(alpha = 0.08f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, PremiumGold.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "كود الدعوة الخاص بك • ${config.invitesSentCount} دعوات",
                            style = MaterialTheme.typography.labelSmall,
                            color = MonoWhite.copy(alpha = 0.72f)
                        )
                        Text(
                            text = referralCode,
                            style = MaterialTheme.typography.titleMedium,
                            color = MonoWhite,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    IconButton(
                        onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("referral_code", referralCode))
                            onNotify("تم نسخ كود الدعوة: $referralCode")
                        },
                        modifier = Modifier.testTag("copy_referral_code_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "نسخ كود الدعوة",
                            tint = PremiumGold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val hasPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.READ_CONTACTS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasPerm) {
                            loadedContacts = ContactsInviteHelper.loadPhoneContacts(context)
                            showContactsDialog = true
                        } else {
                            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PremiumGold,
                        contentColor = MonoBlack
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("invite_from_contacts_button")
                ) {
                    Icon(Icons.Rounded.ContactPhone, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("من قائمة الأسماء", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = {
                        ContactsInviteHelper.shareInvite(context, referralCode, rewardText)
                        configStore.recordReferralInviteSent()
                        onNotify("تم فتح المشاركة وتسجيل الدعوة ضمن رصيد مكافآتك.")
                    },
                    border = BorderStroke(1.dp, MonoWhite.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("share_referral_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, tint = MonoWhite, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("مشاركة الرابط", color = MonoWhite, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            Text(
                text = "قيمة المكافأة أو الهدية يتم تحديثها تلقائياً من لوحة التحكم المركزية.",
                style = MaterialTheme.typography.labelSmall,
                color = MonoWhite.copy(alpha = 0.65f)
            )
        }
    }

    if (showContactsDialog) {
        val filtered = remember(loadedContacts, contactSearch) {
            if (contactSearch.isBlank()) loadedContacts
            else loadedContacts.filter {
                it.name.contains(contactSearch, ignoreCase = true) || it.phone.contains(contactSearch)
            }
        }
        AlertDialog(
            onDismissRequest = { showContactsDialog = false },
            title = { Text("اختر صديقاً من جهات الاتصال", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = contactSearch,
                        onValueChange = { contactSearch = it },
                        label = { Text("ابحث بالاسم أو الرقم") },
                        singleLine = true,
                        keyboardOptions = BilingualInput.textOptions(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (filtered.isEmpty()) {
                        Text(
                            text = "لا توجد أسماء مطابقة على الجهاز حالياً. يمكنك استخدام زر المشاركة المباشرة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 280.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(filtered, key = { it.id }) { contact ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(contact.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(contact.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Button(
                                            onClick = {
                                                ContactsInviteHelper.shareInvite(context, referralCode, rewardText, contact.name)
                                                configStore.recordReferralInviteSent()
                                                onNotify("تم تجهيز دعوة ${contact.name} وتسجيل المكافأة.")
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = MonoBlack, contentColor = MonoWhite),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("دعوة")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showContactsDialog = false }) { Text("إغلاق") }
            }
        )
    }
}

@Composable
fun UniversalPaymentMethodsCard(
    edition: AppEdition,
    configStore: AppConfigStore,
    onQuickWalletAction: (isWithdraw: Boolean, methodLabel: String) -> Unit,
    onNotify: (String) -> Unit
) {
    val config by configStore.config.collectAsStateWithLifecycle()
    var showAddMethodDialog by remember { mutableStateOf(false) }

    val roleActionLabel = when (edition) {
        AppEdition.CUSTOMER -> "شحن / تفعيل وسيلة دفع"
        AppEdition.TECHNICIAN -> "طلب سحب أرباح الآن"
        AppEdition.MERCHANT -> "سحب مستحقات المبيعات"
        AppEdition.ADMIN -> "إضافة وسيلة معتمدة"
    }
    val isWithdrawRole = edition == AppEdition.TECHNICIAN || edition == AppEdition.MERCHANT

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("universal_payment_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    Icon(Icons.Rounded.CreditCard, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(
                        text = "طرق الدفع والسحب الإلكتروني",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                TextButton(
                    onClick = { showAddMethodDialog = true },
                    modifier = Modifier.testTag("add_payment_method_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("إضافة")
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                STANDARD_PAYMENT_OPTIONS.forEach { method ->
                    val isSelected = config.defaultPaymentMethod == method
                    val isApplePay = method == "Apple Pay"
                    Surface(
                        color = if (isSelected) MonoBlack else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) PremiumGold else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable {
                                if (isApplePay) {
                                    onNotify("Apple Pay مدعوم لعملاء أجهزة iOS؛ على أندرويد يُرجى اختيار فيزا أو إنستاباي أو المحافظ.")
                                } else {
                                    configStore.setDefaultPaymentMethod(method)
                                    onNotify("تم اعتماد «$method» كوسيلة افتراضية.")
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = when {
                                        method.contains("كاش") -> Icons.Rounded.Payments
                                        method.contains("حساب") || method.contains("إنستاباي") -> Icons.Rounded.AccountBalanceWallet
                                        else -> Icons.Rounded.CreditCard
                                    },
                                    contentDescription = null,
                                    tint = if (isSelected) PremiumGold else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = method,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) MonoWhite else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (isApplePay) {
                                        Text(
                                            text = "متاح لمستخدمي iOS فقط • البطاقات والمحافظ على أندرويد",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSelected) MonoWhite.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "الوسيلة الافتراضية",
                                    tint = RouteEmerald,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = { onQuickWalletAction(isWithdrawRole, config.defaultPaymentMethod) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isWithdrawRole) PremiumGold else MonoBlack,
                    contentColor = if (isWithdrawRole) MonoBlack else MonoWhite
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("payment_quick_action_button")
            ) {
                Text(roleActionLabel, fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showAddMethodDialog) {
        var customMethod by remember { mutableStateOf("") }
        var customRef by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddMethodDialog = false },
            title = { Text("إضافة وسيلة دفع أو سحب", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customMethod,
                        onValueChange = { customMethod = it },
                        label = { Text("اسم الوسيلة (عربي / English)") },
                        singleLine = true,
                        keyboardOptions = BilingualInput.textOptions(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customRef,
                        onValueChange = { customRef = BilingualInput.normalizeDigits(it) },
                        label = { Text("رقم المحفظة / IBAN / آخر 4 أرقام") },
                        singleLine = true,
                        keyboardOptions = BilingualInput.textOptions(preferEnglish = true),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val label = listOf(customMethod.trim(), customRef.trim())
                            .filter { it.isNotEmpty() }
                            .joinToString(" • ")
                        if (label.isNotEmpty()) {
                            configStore.addPaymentMethod(label)
                            onNotify("تمت إضافة وسيلة الدفع: $label")
                        }
                        showAddMethodDialog = false
                    }
                ) { Text("حفظ الوسيلة") }
            },
            dismissButton = {
                TextButton(onClick = { showAddMethodDialog = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
fun AccountSupportLegalCard(
    onOpenControlPanel: (() -> Unit)?,
    onSignOut: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    var showSupportDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showLegalDialog by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("support_legal_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "الدعم الفني والخصوصية والأمان القانوني",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            AccountLinkRow(
                icon = Icons.Rounded.SupportAgent,
                title = "الدعم الفني للمشكلات",
                subtitle = "تواصل فوري لحل مشكلات الطلبات أو الحساب أو الدفع",
                tag = "open_support_dialog_button",
                onClick = { showSupportDialog = true }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            AccountLinkRow(
                icon = Icons.Rounded.PrivacyTip,
                title = "صفحة الخصوصية والقواعد",
                subtitle = "حماية رقم الهاتف وبيانات الموقع وقواعد الاستخدام",
                tag = "open_privacy_dialog_button",
                onClick = { showPrivacyDialog = true }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            AccountLinkRow(
                icon = Icons.Rounded.Gavel,
                title = "الأمان وحفظ الحقوق طبقاً لنص القانون",
                subtitle = "قانون حماية البيانات المصري رقم 151 لسنة 2020 وضمان العربون",
                tag = "open_legal_dialog_button",
                onClick = { showLegalDialog = true }
            )

            if (onOpenControlPanel != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AccountLinkRow(
                    icon = Icons.Rounded.AdminPanelSettings,
                    title = "رابط لوحة التحكم المركزية",
                    subtitle = AppConfigStore.ADMIN_DASHBOARD_LINK,
                    tag = "open_control_panel_link_button",
                    tint = PremiumGold,
                    onClick = onOpenControlPanel
                )
            }

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmergencyRed,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("account_logout_full_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("تسجيل الخروج من الحساب", fontWeight = FontWeight.ExtraBold)
            }
        }
    }

    if (showSupportDialog) {
        var selectedCat by remember { mutableStateOf(SUPPORT_CATEGORIES.first()) }
        var message by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSupportDialog = false },
            title = { Text("التواصل مع الدعم الفني", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SUPPORT_CATEGORIES.forEach { cat ->
                            FilterChip(
                                selected = selectedCat == cat,
                                onClick = { selectedCat = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text("اشرح المشكلة بإيجاز (عربي / English)") },
                        minLines = 3,
                        keyboardOptions = BilingualInput.textOptions(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "البريد المباشر: support@nagda-egypt.com",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val summary = "التصنيف: $selectedCat\nالتفاصيل: ${message.ifBlank { "أحتاج مساعدة من الدعم الفني." }}"
                        ContactsInviteHelper.openSupportEmailOrShare(context, summary)
                        onNotify("تم فتح قناة إرسال التذكرة إلى الدعم الفني.")
                        showSupportDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MonoBlack, contentColor = MonoWhite)
                ) { Text("إرسال للدعم") }
            },
            dismissButton = {
                TextButton(onClick = { showSupportDialog = false }) { Text("إلغاء") }
            }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("الخصوصية والقواعد المعتمدة", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("• لا يُعرض رقم هاتف مالك السيارة نهائياً لأي طرف خارجي عند مسح استيكر QR.", style = MaterialTheme.typography.bodySmall)
                    Text("• يُستخدم الموقع الجغرافي (GPS) فقط أثناء طلب الاستغاثة أو تأكيد وصول الفني.", style = MaterialTheme.typography.bodySmall)
                    Text("• يتم حجب أي محاولة لتبادل أرقام شخصية خارج الشات الآمن لحماية ضمان الـ 7 أيام.", style = MaterialTheme.typography.bodySmall)
                    Text("• يُطلب إذن الوصول لقائمة الأسماء فقط عند رغبتك في دعوة الأصدقاء، ولا يتم تخزين جهات اتصالك على أي خادم.", style = MaterialTheme.typography.bodySmall)
                    Text("• يحق لك تعديل بياناتك أو طلب حذف حسابك في أي وقت من خلال الدعم الفني.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = { showPrivacyDialog = false }) { Text("فهمت") }
            }
        )
    }

    if (showLegalDialog) {
        AlertDialog(
            onDismissRequest = { showLegalDialog = false },
            title = { Text("الأمان وحفظ الحقوق طبقاً لنص القانون", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("• تخضع جميع البيانات الشخصية لأحكام قانون حماية البيانات الشخصية المصري رقم 151 لسنة 2020.", style = MaterialTheme.typography.bodySmall)
                    Text("• تُحجز رسوم الانتقال (العربون) داخل نظام ضمان مالي محمي (Escrow) ولا تُصرف إلا بعد مسح استيكر QR أو إدخال كود OTP.", style = MaterialTheme.typography.bodySmall)
                    Text("• جميع الحقوق الفكرية والعلامة التجارية «نجدة مصر» وتصميمات الاستيكر الذكي محفوظة قانوناً.", style = MaterialTheme.typography.bodySmall)
                    Text("• يضمن التطبيق فواتير إلكترونية مفصلة للقطع والمصنعية لحماية حقوق العميل والفني والتاجر.", style = MaterialTheme.typography.bodySmall)
                    Surface(
                        color = RouteEmeraldSoft,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "مسجل وفق قواعد الخصوصية والأمان وحماية المستهلك بجمهورية مصر العربية.",
                            style = MaterialTheme.typography.labelSmall,
                            color = RouteEmerald,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showLegalDialog = false }) { Text("موافق") }
            }
        )
    }
}

@Composable
private fun AccountLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tag: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (tint == PremiumGold) PremiumGoldSoft else MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
