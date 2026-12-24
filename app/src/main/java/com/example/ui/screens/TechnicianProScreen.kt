package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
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
import com.example.ui.components.ProtectedChatSheet
import com.example.ui.components.StatusPill
import com.example.ui.theme.IncidentCrimson
import com.example.ui.theme.NagdaNavy
import com.example.ui.theme.OasisEmerald
import com.example.ui.theme.RescueAmber
import com.example.ui.theme.TransitBlue
import kotlinx.coroutines.delay

@Composable
fun TechnicianProScreen(
    profile: UserProfile?,
    sosRequests: List<SosRequest>,
    chatMessages: List<ChatMessage>,
    transactions: List<WalletTransaction>,
    onVerifyOtp: (SosRequest, String) -> Boolean,
    onCompleteJob: (SosRequest, Long) -> Unit,
    onSendChat: (requestId: String, text: String) -> Unit,
    onUploadKyc: () -> Unit,
    onSelectTier: (SubscriptionTier) -> Unit,
    onTopUpWallet: (Long) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    var otpTarget by remember { mutableStateOf<SosRequest?>(null) }
    var completeTarget by remember { mutableStateOf<SosRequest?>(null) }
    var chatTarget by remember { mutableStateOf<SosRequest?>(null) }
    var selectedScooter by remember { mutableStateOf(ScooterProvider.UBER_SCOOTER) }

    val kycPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUploadKyc()
        }
    }

    val openTickets = sosRequests.filter {
        it.statusEnum == SosStatus.SEARCHING || it.statusEnum == SosStatus.ASSIGNED || it.statusEnum == SosStatus.ARRIVED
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
        // Pro Partner Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_scooter_tech),
                    contentDescription = "فني نجدة إيجيبت على سكوتر",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(NagdaNavy.copy(alpha = 0.94f), NagdaNavy.copy(alpha = 0.52f))
                            )
                        )
                )
                Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill("Nagda Pro", RescueAmber, Color.White)
                        StatusPill(kycEnum.labelAr, OasisEmerald, Color.White)
                    }
                    Column {
                        Text(
                            text = "بوابة الصنايعية والشركاء",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "باقة ${tierEnum.labelAr} • تقييم ${profile?.rating ?: 4.9}★",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                }
            }
        }

        // Wallet & Subscription Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = RescueAmber)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("رصيد المحفظة المالية", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = "${profile?.walletBalanceEgp ?: 1250} ج.م",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                        Button(
                            onClick = { onTopUpWallet(500L) },
                            colors = ButtonDefaults.buttonColors(containerColor = OasisEmerald),
                            modifier = Modifier.height(48.dp).testTag("wallet_topup_button")
                        ) {
                            Icon(Icons.Rounded.AddCard, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("شحن 500 ج.م")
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

                    OutlinedButton(
                        onClick = {
                            kycPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("kyc_upload_button")
                    ) {
                        Icon(Icons.Rounded.Badge, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("تحديث مستندات التحقق الأمني (البطاقة / الفيش / الورشة)")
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
                            "أرسل نداء استغاثة من تبويب «العميل» لاختبار العداد الزمني (SLA) وكود الوصول وطلب السكوتر.",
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
                        if (!ticket.aiDiagnosis.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "تحليل AI: ${ticket.aiDiagnosis}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(8.dp)
                                )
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

                        // OTP Verification or Complete Job
                        if (ticket.statusEnum != SosStatus.ARRIVED) {
                            Button(
                                onClick = { otpTarget = ticket },
                                colors = ButtonDefaults.buttonColors(containerColor = RescueAmber),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("verify_otp_button")
                            ) {
                                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("تأكيد الوصول بكود العميل (OTP)")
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

        // Wallet Ledger
        item {
            Text("حركات المحفظة والتسويات", style = MaterialTheme.typography.titleLarge)
        }
        items(transactions.take(6), key = { it.id }) { tx ->
            val positive = tx.amountEgp >= 0
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = if (positive) OasisEmerald else IncidentCrimson)
                        Spacer(Modifier.width(8.dp))
                        Text(tx.title, style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        text = "${if (positive) "+" else ""}${tx.amountEgp} ج.م",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (positive) OasisEmerald else IncidentCrimson,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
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
                        onValueChange = { if (it.length <= 4) code = it.filter(Char::isDigit) },
                        label = { Text("كود الوصول (4 أرقام)") },
                        singleLine = true,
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
                        onValueChange = { amount = it.filter(Char::isDigit) },
                        label = { Text("قيمة الإصلاح (ج.م)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("repair_total_field")
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onCompleteJob(completeTarget!!, amount.toLongOrNull() ?: 450L)
                    completeTarget = null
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
}
