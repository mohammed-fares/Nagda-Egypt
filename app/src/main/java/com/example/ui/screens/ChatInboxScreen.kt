package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppEdition
import com.example.data.ChatMessage
import com.example.data.SosRequest
import com.example.data.SosStatus
import com.example.ui.components.ProtectedChatPanel
import com.example.ui.components.StatusPill
import com.example.ui.theme.IncidentCrimson
import com.example.ui.theme.NagdaNavy
import com.example.ui.theme.OasisEmerald
import com.example.ui.theme.RescueAmber
import com.example.ui.theme.TransitBlue
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ChatInboxScreen(
    edition: AppEdition,
    sosRequests: List<SosRequest>,
    chatMessages: List<ChatMessage>,
    onSendChat: (requestId: String, senderRole: String, text: String) -> Unit
) {
    var openTicketId by remember { mutableStateOf<String?>(null) }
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
                        text = "العودة لكل المحادثات",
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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = NagdaNavy),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(OasisEmerald.copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Forum,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (edition) {
                                AppEdition.CUSTOMER -> "محادثاتك مع الصنايعية"
                                AppEdition.TECHNICIAN -> "محادثاتك مع العملاء"
                                AppEdition.MERCHANT -> "محادثاتك مع الورش والصنايعية"
                                AppEdition.ADMIN -> "مراقبة المحادثات المحمية"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "محادثات مشفّرة لحماية الخصوصية وضمان الـ 7 أيام مع مشاركة روابط خرائط Google المعتمدة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.82f)
                        )
                    }
                }
            }
        }

        if (sosRequests.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .padding(28.dp)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Chat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "لا توجد محادثات بعد",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "بمجرد إرسال طلب استغاثة ستظهر المحادثة المباشرة هنا مع الردود السريعة ومشاركة الموقع.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(sosRequests, key = { it.id }) { ticket ->
                val msgs = groupedByTicket[ticket.id].orEmpty()
                val lastMsg = msgs.lastOrNull()
                val hasFraud = msgs.any { it.flaggedFraud }
                val timeText = lastMsg?.createdAt?.toDate()?.let {
                    SimpleDateFormat("HH:mm", Locale.getDefault()).format(it)
                } ?: ""

                val pillColor = when (ticket.statusEnum) {
                    SosStatus.SEARCHING -> RescueAmber
                    SosStatus.ASSIGNED -> TransitBlue
                    SosStatus.ARRIVED, SosStatus.COMPLETED -> OasisEmerald
                    SosStatus.CANCELLED -> IncidentCrimson
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { openTicketId = ticket.id }
                        .testTag("chat_thread_${ticket.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(pillColor.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = pillColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "${ticket.faultCategory} — ${ticket.district}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = ticket.vehicleLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            StatusPill(
                                text = ticket.statusEnum.labelAr,
                                containerColor = pillColor.copy(alpha = 0.14f),
                                contentColor = pillColor
                            )
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (lastMsg != null) {
                                        val who = when (lastMsg.senderRole) {
                                            "CUSTOMER" -> "العميل"
                                            "TECHNICIAN" -> "الصنايعي"
                                            else -> "العمليات"
                                        }
                                        "$who: ${lastMsg.text.replace("\n", " ")}"
                                    } else {
                                        "اضغط لبدء المحادثة السريعة مع ${if (edition == AppEdition.TECHNICIAN) "العميل" else "الصنايعي"}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                if (timeText.isNotEmpty()) {
                                    Text(
                                        text = timeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatusPill(
                                    text = "${msgs.size} رسالة",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.primary
                                )
                                if (hasFraud) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Warning,
                                            contentDescription = null,
                                            tint = IncidentCrimson,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "رُصدت محاولة حجب",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = IncidentCrimson
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "فتح المحادثة ←",
                                style = MaterialTheme.typography.labelMedium,
                                color = OasisEmerald,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
