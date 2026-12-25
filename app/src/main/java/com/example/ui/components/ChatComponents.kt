package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.AntiFraudUtils
import com.example.core.BilingualInput
import com.example.core.CAIRO_DISTRICTS
import com.example.core.LocationHelper
import com.example.data.ChatMessage
import com.example.data.SosRequest
import com.example.ui.theme.IncidentCrimson
import com.example.ui.theme.NagdaNavy
import com.example.ui.theme.OasisEmerald
import com.example.ui.theme.RescueAmber
import com.example.ui.theme.TransitBlue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val CUSTOMER_QUICK_REPLIES = listOf(
    "أنا واقف على اليمين",
    "شغّلت الفلاشر",
    "قدامك قد إيه؟",
    "العربية مش بتدور خالص",
    "معايا كود الوصول OTP"
)

private val TECH_QUICK_REPLIES = listOf(
    "أنا في الطريق إليك",
    "وصلت قرب الموقع",
    "ممكن توصفلي صوت العطل؟",
    "جهّز كود الوصول OTP",
    "أنا موجود عند العربية"
)

private val ADMIN_QUICK_REPLIES = listOf(
    "غرفة العمليات تتابع الطلب الآن",
    "تم توجيه فني بديل بأقصى سرعة",
    "برجاء الالتزام بالتسعيرة الرسمية داخل التطبيق"
)

private fun formatChatTime(date: Date?): String {
    if (date == null) return "الآن"
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
}

@Composable
fun ProtectedChatPanel(
    messages: List<ChatMessage>,
    senderRole: String,
    ticket: SosRequest? = null,
    allowRoleSwitch: Boolean = false,
    onSenderRoleChange: ((String) -> Unit)? = null,
    onSend: (role: String, text: String) -> Unit,
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var draft by remember { mutableStateOf("") }
    var activeRole by remember(senderRole) { mutableStateOf(senderRole) }
    val listState = rememberLazyListState()

    val hasLiveWarning = remember(draft) { AntiFraudUtils.previewHasBlockedContent(draft) }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val quickReplies = when (activeRole) {
        "TECHNICIAN" -> TECH_QUICK_REPLIES
        "ADMIN", "SYSTEM" -> ADMIN_QUICK_REPLIES
        else -> CUSTOMER_QUICK_REPLIES
    }

    val sendRoleForStorage = if (activeRole == "ADMIN") "SYSTEM" else activeRole

    Column(
        modifier = modifier
            .fillMaxWidth()
            .imePadding()
    ) {
        // Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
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
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(OasisEmerald.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = OasisEmerald,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = if (ticket != null) {
                                    "محادثة طلب #${ticket.id.takeLast(4)} • ${ticket.faultCategory}"
                                } else {
                                    "محادثة محمية بين العميل والصنايعي"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (ticket != null) {
                                    "${ticket.district} • ${ticket.statusEnum.labelAr}"
                                } else {
                                    "حجب تلقائي لأرقام الهواتف والروابط غير الموثقة"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (onClose != null) {
                        IconButton(onClick = onClose, modifier = Modifier.testTag("close_chat_button")) {
                            Icon(Icons.Rounded.Close, contentDescription = "إغلاق المحادثة")
                        }
                    }
                }

                // Protection note pill
                Surface(
                    color = OasisEmerald.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = OasisEmerald,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "محادثة مشفّرة ومحمية لحفظ ضمان الـ 7 أيام — يمكنك مشاركة رابط خرائط Google المعتمد فقط.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (allowRoleSwitch) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "CUSTOMER" to "إرسال كـ العميل",
                            "TECHNICIAN" to "إرسال كـ الصنايعي",
                            "ADMIN" to "إرسال كـ العمليات"
                        ).forEach { (role, label) ->
                            FilterChip(
                                selected = activeRole == role,
                                onClick = {
                                    activeRole = role
                                    onSenderRoleChange?.invoke(role)
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("chat_role_$role")
                            )
                        }
                    }
                }
            }
        }

        // Messages list
        if (messages.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Chat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Text(
                        text = "ابدأ المحادثة مع ${if (activeRole == "TECHNICIAN") "العميل" else "الصنايعي"}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "استخدم الردود السريعة بالأسفل أو شارك موقعك على الخريطة لتسريع الوصول.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    ChatMessageBubble(
                        message = msg,
                        currentViewRole = sendRoleForStorage,
                        onOpenMaps = { url ->
                            LocationHelper.openUrl(context, url)
                        }
                    )
                }
            }
        }

        // Quick replies + smart one-tap actions
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(top = 6.dp, bottom = 10.dp, start = 12.dp, end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Contextual smart action chip
                if (activeRole == "CUSTOMER") {
                    AssistChip(
                        onClick = {
                            val district = CAIRO_DISTRICTS.firstOrNull { it.nameAr == ticket?.district }
                                ?: CAIRO_DISTRICTS.first()
                            val lat = ticket?.latitude ?: district.lat
                            val lng = ticket?.longitude ?: district.lng
                            val link = LocationHelper.buildGoogleMapsUrl(lat, lng)
                            val landmarkNote = ticket?.landmark?.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()
                            onSend(sendRoleForStorage, "موقعي الحالي على الخريطة$landmarkNote\n$link")
                        },
                        label = { Text("إرسال الموقع", style = MaterialTheme.typography.labelSmall) },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = OasisEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = OasisEmerald.copy(alpha = 0.12f)
                        ),
                        modifier = Modifier.testTag("chat_send_location_chip")
                    )
                } else if (activeRole == "TECHNICIAN") {
                    AssistChip(
                        onClick = {
                            val eta = ticket?.assignedTechEtaMin ?: 10L
                            onSend(sendRoleForStorage, "أنا في الطريق إليك — الوصول المتوقع خلال $eta دقائق بإذن الله.")
                        },
                        label = { Text("تحديث وقت الوصول", style = MaterialTheme.typography.labelSmall) },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = RescueAmber,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = RescueAmber.copy(alpha = 0.14f)
                        ),
                        modifier = Modifier.testTag("chat_send_eta_chip")
                    )
                }

                quickReplies.forEach { reply ->
                    AssistChip(
                        onClick = { onSend(sendRoleForStorage, reply) },
                        label = { Text(reply, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            // Live anti-fraud warning before sending
            AnimatedVisibility(visible = hasLiveWarning) {
                Surface(
                    color = RescueAmber.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = RescueAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "تنبيه حماية: سيتم إخفاء أرقام الهواتف أو الروابط الخارجية تلقائياً لحفظ حقك وضمانك.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Composer row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = {
                        Text(
                            text = if (activeRole == "TECHNICIAN") {
                                "اكتب رسالة للعميل..."
                            } else {
                                "اكتب رسالتك للصنايعي..."
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    keyboardOptions = BilingualInput.textOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (draft.isNotBlank()) {
                                onSend(sendRoleForStorage, draft)
                                draft = ""
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )
                IconButton(
                    onClick = {
                        if (draft.isNotBlank()) {
                            onSend(sendRoleForStorage, draft)
                            draft = ""
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (draft.isNotBlank()) OasisEmerald else MaterialTheme.colorScheme.primary)
                        .testTag("send_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "إرسال",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessage,
    currentViewRole: String,
    onOpenMaps: (String) -> Unit
) {
    val isSystem = message.senderRole == "SYSTEM"
    val isMine = message.senderRole == currentViewRole
    val safeMapsLink = remember(message.text) { AntiFraudUtils.extractSafeMapsLink(message.text) }
    val cleanDisplayText = remember(message.text, safeMapsLink) {
        if (safeMapsLink != null) message.text.replace(safeMapsLink, "").trim() else message.text
    }

    if (isSystem) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.widthIn(max = 320.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.SupportAgent,
                        contentDescription = null,
                        tint = TransitBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Column {
                        Text(
                            text = cleanDisplayText.ifBlank { message.text },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "غرفة العمليات • ${formatChatTime(message.createdAt?.toDate())}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                        )
                    }
                }
            }
        }
        return
    }

    val bubbleColor = when {
        message.flaggedFraud -> MaterialTheme.colorScheme.errorContainer
        isMine -> NagdaNavy
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val textColor = when {
        message.flaggedFraud -> MaterialTheme.colorScheme.onErrorContainer
        isMine -> Color.White
        else -> MaterialTheme.colorScheme.onSurface
    }
    val roleLabel = if (message.senderRole == "TECHNICIAN") "الصنايعي" else "العميل"
    val roleIcon = if (message.senderRole == "TECHNICIAN") Icons.Rounded.Build else Icons.Rounded.Person

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = bubbleColor,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isMine) 18.dp else 4.dp,
                bottomEnd = if (isMine) 4.dp else 18.dp
            ),
            shadowElevation = if (isMine) 1.dp else 0.dp,
            modifier = Modifier.widthIn(max = 290.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = roleIcon,
                        contentDescription = null,
                        tint = if (isMine) RescueAmber else OasisEmerald,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = roleLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isMine) Color.White.copy(alpha = 0.85f) else OasisEmerald
                    )
                    if (message.flaggedFraud) {
                        Icon(
                            Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = IncidentCrimson,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "تم الحجب للحماية",
                            style = MaterialTheme.typography.labelSmall,
                            color = IncidentCrimson,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (cleanDisplayText.isNotBlank()) {
                    Text(
                        text = cleanDisplayText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = textColor
                    )
                }

                if (safeMapsLink != null) {
                    Surface(
                        color = if (isMine) Color.White.copy(alpha = 0.14f) else OasisEmerald.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenMaps(safeMapsLink) }
                            .testTag("chat_open_maps_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Map,
                                contentDescription = "فتح الموقع على خرائط Google",
                                tint = if (isMine) RescueAmber else OasisEmerald,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "موقع جغرافي موثّق",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = textColor
                                )
                                Text(
                                    text = "اضغط للفتح في خرائط Google",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = textColor.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = formatChatTime(message.createdAt?.toDate()),
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.68f)
                    )
                    if (isMine) {
                        Icon(
                            imageVector = Icons.Rounded.DoneAll,
                            contentDescription = "تم التسليم",
                            tint = RescueAmber,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProtectedChatSheet(
    messages: List<ChatMessage>,
    senderRole: String,
    ticket: SosRequest? = null,
    allowRoleSwitch: Boolean = true,
    onSend: (role: String, text: String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null
    ) {
        ProtectedChatPanel(
            messages = messages,
            senderRole = senderRole,
            ticket = ticket,
            allowRoleSwitch = allowRoleSwitch,
            onSend = onSend,
            onClose = onDismiss,
            modifier = Modifier.height(540.dp)
        )
    }
}
