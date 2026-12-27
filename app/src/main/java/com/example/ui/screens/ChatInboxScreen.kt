package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppEdition
import com.example.data.ChatMessage
import com.example.data.SosRequest
import com.example.data.SosStatus
import com.example.data.VehiclePrivacyStore
import com.example.ui.components.ProtectedChatPanel
import com.example.ui.theme.EmergencyRed
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoWhite
import com.example.ui.theme.PremiumGold
import com.example.ui.theme.PremiumGoldDark
import com.example.ui.theme.PremiumGoldSoft
import com.example.ui.theme.RouteEmerald
import com.example.ui.theme.RouteEmeraldDark
import com.example.ui.theme.RouteEmeraldSoft
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Redesigned Chats & Alerts Inbox faithfully matching reference Image 7:
 * Segmented filter (الكل / غير مقروءة), active ticket card with green border,
 * Operations Room shield card, golden Car QR Sticker privacy alert card, and
 * closed ticket history cards.
 */
@Composable
fun ChatInboxScreen(
    edition: AppEdition,
    sosRequests: List<SosRequest>,
    chatMessages: List<ChatMessage>,
    onSendChat: (requestId: String, senderRole: String, text: String) -> Unit,
    onOpenThread: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val privacyStore = remember(context) { VehiclePrivacyStore(context) }
    val stickerAlerts by privacyStore.threads.collectAsStateWithLifecycle()

    var openTicketId by remember { mutableStateOf<String?>(null) }
    var filterUnreadOnly by remember { mutableStateOf(false) }

    LaunchedEffect(openTicketId) {
        openTicketId?.let { onOpenThread?.invoke(it) }
    }

    val openTicket = sosRequests.firstOrNull { it.id == openTicketId }

    if (openTicket != null) {
        BackHandler { openTicketId = null }
        val threadMessages = remember(chatMessages, openTicket.id) {
            chatMessages.filter { it.requestId == openTicket.id }
        }
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { openTicketId = null },
                        modifier = Modifier.testTag("chat_inbox_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "العودة لقائمة المحادثات"
                        )
                    }
                    Text(
                        text = "العودة للمحادثات والتنبيهات",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            ProtectedChatPanel(
                messages = threadMessages,
                senderRole = if (edition == AppEdition.MERCHANT) "TECHNICIAN" else edition.roleKey,
                ticket = openTicket,
                allowRoleSwitch = edition == AppEdition.ADMIN,
                onSend = { role, text -> onSendChat(openTicket.id, role, text) },
                modifier = Modifier.weight(1f)
            )
        }
        return
    }

    val groupedByTicket = remember(chatMessages) {
        chatMessages.groupBy { it.requestId }
    }
    val activeTickets = sosRequests.filter {
        it.statusEnum == SosStatus.ASSIGNED ||
            it.statusEnum == SosStatus.ACCEPTED ||
            it.statusEnum == SosStatus.ARRIVED ||
            it.statusEnum == SosStatus.IN_PROGRESS ||
            it.statusEnum == SosStatus.SEARCHING ||
            it.statusEnum == SosStatus.WAITING
    }
    val closedTickets = sosRequests.filter {
        it.statusEnum == SosStatus.COMPLETED || it.statusEnum == SosStatus.CANCELLED
    }
    val totalActiveCount = activeTickets.size + stickerAlerts.size + 1

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("chats_alerts_inbox_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header with Segmented Toggle: الكل | غير مقروءة (Image 7)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "المحادثات والتنبيهات",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "$totalActiveCount محادثات وتنبيهات نشطة",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(50.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        Surface(
                            color = if (!filterUnreadOnly) MonoBlack else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(50.dp),
                            onClick = { filterUnreadOnly = false },
                            modifier = Modifier.testTag("filter_chats_all")
                        ) {
                            Text(
                                text = "الكل",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (!filterUnreadOnly) MonoWhite else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                        Surface(
                            color = if (filterUnreadOnly) MonoBlack else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(50.dp),
                            onClick = { filterUnreadOnly = true },
                            modifier = Modifier.testTag("filter_chats_unread")
                        ) {
                            Text(
                                text = "غير مقروءة",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (filterUnreadOnly) MonoWhite else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }

        // 1. Active SOS Request Chat Cards (Emerald Border — Image 7)
        items(activeTickets, key = { "act_${it.id}" }) { ticket ->
            val msgs = groupedByTicket[ticket.id].orEmpty()
            val lastMsg = msgs.lastOrNull()
            val timeText = lastMsg?.createdAt?.toDate()?.let {
                SimpleDateFormat("HH:mm", Locale.getDefault()).format(it)
            } ?: "الآن"
            val shortId = "#SOS-${ticket.id.takeLast(3).uppercase()}"

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.3.dp, RouteEmerald.copy(alpha = 0.72f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { openTicketId = ticket.id }
                    .testTag("chat_thread_${ticket.id}")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(modifier = Modifier.size(48.dp)) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(RouteEmeraldSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = RouteEmeraldDark, modifier = Modifier.size(26.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .align(Alignment.BottomEnd)
                                .clip(CircleShape)
                                .background(RouteEmerald)
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = ticket.assignedTechName ?: "فني ${ticket.faultCategory}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(timeText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        Surface(
                            color = RouteEmerald,
                            shape = RoundedCornerShape(50.dp)
                        ) {
                            Text(
                                text = "طلب نشط $shortId",
                                style = MaterialTheme.typography.labelSmall,
                                color = MonoWhite,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }

                        Text(
                            text = lastMsg?.text?.replace("\n", " ")
                                ?: "اضغط لفتح المحادثة المباشرة وتأكيد الموقع",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        color = MonoBlack,
                        shape = CircleShape,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Call, contentDescription = "اتصال", tint = MonoWhite, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // 2. Nagda Egypt Operations Room Card (Image 7)
        item(key = "ops_room_card") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MonoBlack),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = PremiumGold, modifier = Modifier.size(24.dp))
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("غرفة عمليات نجدة مصر", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                            Icon(Icons.Rounded.Verified, contentDescription = null, tint = RouteEmerald, modifier = Modifier.size(15.dp))
                        }
                        Text(
                            text = "جميع بلاغاتك ومحادثاتك مؤمنة ومراقبة لضمان سرعة الوصول وحماية العربون.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(50.dp)
                        ) {
                            Text(
                                text = "متابعة مباشرة",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }

        // 3. Car QR Sticker Anonymous Alert Cards (Warm Gold Border — Image 7)
        if (stickerAlerts.isNotEmpty()) {
            items(stickerAlerts, key = { "stk_${it.id}" }) { alert ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.2.dp, PremiumGold),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(PremiumGoldSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = PremiumGoldDark, modifier = Modifier.size(26.dp))
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "تنبيه استيكر السيارة (${alert.vehicleLabel})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = alert.messages.lastOrNull()?.text ?: alert.alertType,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                            Surface(
                                color = PremiumGoldSoft,
                                shape = RoundedCornerShape(50.dp),
                                border = BorderStroke(1.dp, PremiumGold.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = PremiumGoldDark, modifier = Modifier.size(12.dp))
                                    Text(
                                        text = "حماية الخصوصية مفعّلة",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PremiumGoldDark,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Closed / Completed SOS Ticket History Cards (Image 7)
        if (!filterUnreadOnly) {
            items(closedTickets, key = { "cls_${it.id}" }) { ticket ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { openTicketId = ticket.id }
                        .testTag("chat_thread_${ticket.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = ticket.assignedTechName ?: "${ticket.faultCategory} — ${ticket.district}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "شكراً لتعاملك مع نجدة مصر، تم إغلاق البلاغ.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(50.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(12.dp))
                                    Text("تم الإغلاق", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (activeTickets.isEmpty() && stickerAlerts.isEmpty() && closedTickets.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(34.dp))
                        Text("لا توجد محادثات أخرى حتى الآن", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "ستظهر محادثات الاستغاثة وتنبيهات استيكر سيارتك هنا فور حدوثها.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
