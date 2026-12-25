package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.AntiFraudUtils
import com.example.core.BilingualInput
import com.example.core.ParsedVehicleSticker
import com.example.core.StickerAlertNotifier
import com.example.data.StickerAlertThread
import com.example.data.VehiclePrivacySettings
import com.example.data.VehiclePrivacyStore
import com.example.ui.theme.EmergencyRed
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoWhite
import kotlinx.coroutines.delay

private val QUICK_STICKER_ALERTS = listOf(
    "سيارتك تغلق الطريق" to Icons.Rounded.Block,
    "نسيت الأنوار مفتوحة" to Icons.Rounded.LightMode,
    "تنبيه طارئ بجانب السيارة" to Icons.Rounded.Warning
)

@Composable
fun PublicCarContactScreen(
    sticker: ParsedVehicleSticker,
    privacySettings: VehiclePrivacySettings,
    privacyStore: VehiclePrivacyStore,
    onBack: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedAlert by remember { mutableStateOf(QUICK_STICKER_ALERTS.first().first) }
    var customMessage by remember { mutableStateOf("") }
    var attachedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var activeThread by remember { mutableStateOf<StickerAlertThread?>(null) }
    var showAnonymousCall by remember { mutableStateOf(false) }
    var rateLimitSeconds by remember {
        mutableIntStateOf(privacyStore.getCallRateLimitRemainingSeconds(sticker.memberCode).toInt())
    }

    LaunchedEffect(rateLimitSeconds) {
        if (rateLimitSeconds > 0) {
            delay(1000L)
            rateLimitSeconds--
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            privacyStore.recordCallAttempt(sticker.memberCode)
            rateLimitSeconds = privacyStore.getCallRateLimitRemainingSeconds(sticker.memberCode).toInt()
            StickerAlertNotifier.playAlertToneAndVibrate(context, isCallRing = true)
            showAnonymousCall = true
        } else {
            onNotify("يرجى السماح بإذن الميكروفون لإجراء المكالمة الصوتية الآمنة.")
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            attachedPhotoUri = uri
            onNotify("تم إرفاق الصورة السريعة مع التنبيه")
        }
    }

    BackHandler {
        when {
            showAnonymousCall -> showAnonymousCall = false
            activeThread != null -> activeThread = null
            else -> onBack()
        }
    }

    if (showAnonymousCall) {
        AnonymousVoiceCallScreen(
            vehicleLabel = "${sticker.brandModel} (${sticker.year})",
            memberCode = sticker.memberCode,
            isIncomingOwnerView = false,
            onEndCall = { showAnonymousCall = false }
        )
        return
    }

    if (activeThread != null) {
        AnonymousStickerChatView(
            thread = activeThread!!,
            onSendReply = { text ->
                val filtered = AntiFraudUtils.filterChatMessage(text)
                if (filtered.sanitized.isNotBlank()) {
                    privacyStore.appendMessage(activeThread!!.id, "VISITOR", filtered.sanitized)
                    activeThread = privacyStore.threads.value.firstOrNull { it.id == activeThread!!.id } ?: activeThread
                    if (filtered.flagged) {
                        onNotify("تم إخفاء رقم الهاتف أو الرابط لحماية خصوصيتك وخصوصية المالك.")
                    }
                }
            },
            onBack = { activeThread = null }
        )
        return
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .testTag("public_car_contact_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("public_portal_back_button")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "بوابة التواصل السريع مع المالك",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "خصوصية تامة — لا تظهر أرقام الهواتف أو الأسماء",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "خصوصية محمية",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(end = 10.dp)
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Privacy-Safe Vehicle Info Card (NO owner name, NO phone, NO plate!)
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DirectionsCar,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${sticker.brandModel} (${sticker.year})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "اللون: ${sticker.color} • الكود: ${sticker.memberCode}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                            )
                            Text(
                                text = "بيانات المالك ورقم الهاتف مخفية تماماً",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f)
                            )
                        }
                    }
                }

                // Anonymous Voice Call CTA with Rate Limiting (2 calls / 10 min)
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                when {
                                    !privacySettings.allowAnonymousCalls -> {
                                        onNotify("المالك أوقف المكالمات الصوتية المجهولة مؤقتاً. يمكنك إرسال تنبيه نصي.")
                                    }
                                    privacyStore.isCallsTemporarilyMuted() -> {
                                        onNotify("المالك كتم المكالمات مؤقتاً. يرجى إرسال رسالة سريعة بدلاً من ذلك.")
                                    }
                                    rateLimitSeconds > 0 -> {
                                        val mins = rateLimitSeconds / 60
                                        val secs = rateLimitSeconds % 60
                                        onNotify("حماية ضد الإزعاج: يُسمح بمكالمتين كل 10 دقائق. حاول بعد %02d:%02d".format(mins, secs))
                                    }
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                                        PackageManager.PERMISSION_GRANTED -> {
                                        privacyStore.recordCallAttempt(sticker.memberCode)
                                        rateLimitSeconds = privacyStore.getCallRateLimitRemainingSeconds(sticker.memberCode).toInt()
                                        StickerAlertNotifier.playAlertToneAndVibrate(context, isCallRing = true)
                                        showAnonymousCall = true
                                    }
                                    else -> micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (privacySettings.allowAnonymousCalls && rateLimitSeconds == 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                contentColor = if (privacySettings.allowAnonymousCalls && rateLimitSeconds == 0) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("public_anonymous_call_button")
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "مكالمة صوتية سريعة مع المالك (رقمك محمي)",
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = when {
                                !privacySettings.allowAnonymousCalls ->
                                    "المكالمات الصوتية معطّلة من إعدادات خصوصية هذه السيارة."
                                rateLimitSeconds > 0 ->
                                    "تم بلوغ الحد الآمن (مكالمتان / 10 دقائق) • متبقٍ ${"%02d:%02d".format(rateLimitSeconds / 60, rateLimitSeconds % 60)}"
                                else ->
                                    "مدة المكالمة بحد أقصى دقيقتين • بحد أقصى محاولتان كل 10 دقائق لمنع الإزعاج."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Quick Text Alerts Card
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
                        Text(
                            text = "أو اختر تنبيهاً سريعاً بضغطة واحدة:",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        QUICK_STICKER_ALERTS.forEach { (label, icon) ->
                            val selected = selectedAlert == label
                            Surface(
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(12.dp),
                                onClick = { selectedAlert = label },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("sticker_quick_alert_$label")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = customMessage,
                            onValueChange = { customMessage = it.take(240) },
                            label = { Text("رسالة قصيرة إضافية (اختياري)") },
                            placeholder = { Text("مثال: أنا واقف خلف السيارة أمام المدخل...") },
                            minLines = 2,
                            maxLines = 3,
                            keyboardOptions = BilingualInput.textOptions(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sticker_custom_message_input")
                        )

                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("sticker_attach_photo_button")
                        ) {
                            Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (attachedPhotoUri != null) "تم إرفاق صورة سريعة ✓" else "إرفاق صورة سريعة (اختياري)"
                            )
                        }

                        Button(
                            onClick = {
                                if (!privacySettings.allowParkingAlerts) {
                                    onNotify("المالك أوقف استقبال تنبيهات الركن عبر الاستيكر في إعدادات السيارة.")
                                    return@Button
                                }
                                val msgBody = if (customMessage.isBlank()) selectedAlert else "$selectedAlert — $customMessage"
                                val filtered = AntiFraudUtils.filterChatMessage(msgBody)
                                val thread = privacyStore.createAlertThread(
                                    memberCode = sticker.memberCode,
                                    vehicleLabel = "${sticker.brandModel} (${sticker.year})",
                                    vehicleColor = sticker.color,
                                    alertType = selectedAlert,
                                    messageText = filtered.sanitized,
                                    hasPhotoAttachment = attachedPhotoUri != null
                                )
                                StickerAlertNotifier.playAlertToneAndVibrate(context, isCallRing = false)
                                StickerAlertNotifier.postUrgentStickerNotification(
                                    context = context,
                                    title = "تنبيه عاجل لسيارتك (${sticker.brandModel})",
                                    body = selectedAlert
                                )
                                activeThread = thread
                                customMessage = ""
                                attachedPhotoUri = null
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmergencyRed,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("send_sticker_alert_button")
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("إرسال تنبيه فوري للمالك", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Bottom Invite Card to Download Nagda Egypt & Get Protection Sticker
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        NagdaLogo(size = 48.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "احمِ سيارتك بـ «نجدة مصر»",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "حمّل التطبيق واحصل على استيكر حماية ذكي خاص بسيارتك وتواصل آمن دون إظهار رقم هاتفك.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnonymousStickerChatView(
    thread: StickerAlertThread,
    onSendReply: (String) -> Unit,
    onBack: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .testTag("anonymous_sticker_chat_view")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("محادثة فورية مجهولة الهوية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${thread.vehicleLabel} • ${thread.alertType}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(thread.messages, key = { it.id }) { msg ->
                    val isVisitor = msg.sender == "VISITOR"
                    val isSystem = msg.sender == "SYSTEM"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = when {
                            isSystem -> Arrangement.Center
                            isVisitor -> Arrangement.End
                            else -> Arrangement.Start
                        }
                    ) {
                        Surface(
                            color = when {
                                isSystem -> MaterialTheme.colorScheme.surfaceVariant
                                isVisitor -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.surface
                            },
                            border = if (!isSystem && !isVisitor) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = msg.text,
                                style = if (isSystem) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium,
                                color = when {
                                    isSystem -> MaterialTheme.colorScheme.onSurfaceVariant
                                    isVisitor -> MaterialTheme.colorScheme.onPrimary
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = { Text("اكتب ردك للمالك (بدون أرقام هواتف)...") },
                        singleLine = true,
                        keyboardOptions = BilingualInput.textOptions(),
                        modifier = Modifier.weight(1f).testTag("anonymous_chat_input")
                    )
                    IconButton(
                        onClick = {
                            onSendReply(input)
                            input = ""
                        },
                        modifier = Modifier.testTag("anonymous_chat_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "إرسال")
                    }
                }
            }
        }
    }
}

/**
 * Full-screen anonymous voice call interface capped at 02:00 minutes with
 * mute toggle, hangup button, and live timer. Uses real RECORD_AUDIO permission
 * and ringtone audio cue without exposing phone numbers.
 */
@Composable
fun AnonymousVoiceCallScreen(
    vehicleLabel: String,
    memberCode: String,
    isIncomingOwnerView: Boolean,
    onEndCall: () -> Unit
) {
    var connected by remember { mutableStateOf(isIncomingOwnerView) }
    var muted by remember { mutableStateOf(false) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    val maxSeconds = VehiclePrivacyStore.MAX_CALL_DURATION_SECONDS

    LaunchedEffect(connected) {
        if (!connected) {
            delay(2800L)
            connected = true
        }
    }

    LaunchedEffect(connected) {
        if (connected) {
            while (elapsedSeconds < maxSeconds) {
                delay(1000L)
                elapsedSeconds++
            }
            onEndCall()
        }
    }

    BackHandler { onEndCall() }

    val mins = elapsedSeconds / 60
    val secs = elapsedSeconds % 60
    val remaining = (maxSeconds - elapsedSeconds).coerceAtLeast(0)

    Surface(
        color = MonoBlack,
        modifier = Modifier
            .fillMaxSize()
            .testTag("anonymous_voice_call_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 28.dp)
            ) {
                Surface(
                    color = MonoWhite.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(50.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = MonoWhite, modifier = Modifier.size(16.dp))
                        Text(
                            text = "مكالمة صوتية مجهولة الهوية — الأرقام مخفية",
                            style = MaterialTheme.typography.labelSmall,
                            color = MonoWhite
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .clip(CircleShape)
                        .background(MonoWhite.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DirectionsCar,
                        contentDescription = null,
                        tint = MonoWhite,
                        modifier = Modifier.size(52.dp)
                    )
                }
                Text(
                    text = vehicleLabel,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MonoWhite,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = memberCode,
                    style = MaterialTheme.typography.bodySmall,
                    color = MonoWhite.copy(alpha = 0.7f)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (connected) {
                        "متصل الآن • %02d:%02d".format(mins, secs)
                    } else {
                        "جاري الرنين على مالك السيارة..."
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (connected) MonoWhite else MonoWhite.copy(alpha = 0.85f),
                    fontWeight = FontWeight.Bold
                )
                AnimatedVisibility(visible = connected) {
                    Text(
                        text = "الحد الأقصى للمكالمة دقيقتان (متبقٍ %02d:%02d)".format(remaining / 60, remaining % 60),
                        style = MaterialTheme.typography.labelSmall,
                        color = MonoWhite.copy(alpha = 0.65f)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "ملاحظة: ربط الصوت المباشر عبر الإنترنت (WebRTC) يتطلب خادم إشارات مفعّل بين جهازين مختلفين.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MonoWhite.copy(alpha = 0.5f),
                    textAlign = TextAlign.Center
                )
            }

            // Mute + Hangup Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = if (muted) MonoWhite else MonoWhite.copy(alpha = 0.16f),
                        shape = CircleShape,
                        onClick = { muted = !muted },
                        modifier = Modifier
                            .size(64.dp)
                            .testTag("call_mute_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (muted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                contentDescription = if (muted) "إلغاء كتم الصوت" else "كتم الصوت",
                                tint = if (muted) MonoBlack else MonoWhite,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    Text(
                        text = if (muted) "الصوت مكتوم" else "كتم الصوت",
                        style = MaterialTheme.typography.labelSmall,
                        color = MonoWhite
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = EmergencyRed,
                        shape = CircleShape,
                        onClick = onEndCall,
                        modifier = Modifier
                            .size(68.dp)
                            .testTag("call_hangup_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.CallEnd,
                                contentDescription = "إنهاء المكالمة",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    Text(
                        text = "إنهاء المكالمة",
                        style = MaterialTheme.typography.labelSmall,
                        color = MonoWhite
                    )
                }
            }
        }
    }
}
