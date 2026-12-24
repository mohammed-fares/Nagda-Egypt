package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.CAIRO_DISTRICTS
import com.example.data.AiMarketingDraft
import com.example.data.CampaignStatus
import com.example.data.CampaignType
import com.example.data.ChatMessage
import com.example.data.MarketingCampaign
import com.example.data.NagdaRepository
import com.example.data.RadarPin
import com.example.data.SosRequest
import com.example.data.UiState
import com.example.ui.components.LiveCairoRadarCanvas
import com.example.ui.components.MaskedCallSheet
import com.example.ui.components.StatusPill
import com.example.ui.theme.IncidentCrimson
import com.example.ui.theme.NagdaNavy
import com.example.ui.theme.OasisEmerald
import com.example.ui.theme.RescueAmber
import com.example.ui.theme.TransitBlue

private val PLATFORMS = listOf("Instagram Reels", "TikTok", "Facebook", "YouTube Shorts", "X")

@Composable
fun ControlPanelScreen(
    sosRequests: List<SosRequest>,
    chatMessages: List<ChatMessage>,
    campaigns: List<MarketingCampaign>,
    marketingDraftState: UiState<AiMarketingDraft>,
    onGenerateMarketing: (topic: String, platform: String, targetDistrict: String) -> Unit,
    onUpdateCampaignStatus: (campaignId: String, status: CampaignStatus) -> Unit,
    onReassignTicket: (SosRequest, String) -> Unit,
    onFlagIncident: (SosRequest) -> Unit
) {
    var selectedSection by remember { mutableIntStateOf(0) } // 0 = Ops Radar, 1 = AI Marketing Studio
    var selectedPin by remember { mutableStateOf<RadarPin?>(NagdaRepository.defaultRadarPins.firstOrNull()) }
    var showConferenceSheet by remember { mutableStateOf(false) }

    // Marketing Studio inputs
    var campaignTopic by remember { mutableStateOf("خدمة شحن البطاريات المتنقلة خلال 20 دقيقة في الزحام") }
    var selectedPlatform by remember { mutableStateOf(PLATFORMS.first()) }
    var targetDistrict by remember { mutableStateOf("مدينة نصر") }

    val delayedTicket = sosRequests.firstOrNull { it.delayedFlag }
    val flaggedMessages = chatMessages.filter { it.flaggedFraud }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("لوحة التحكم المركزية", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedSection == 0,
                        onClick = { selectedSection = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        icon = { Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("control_tab_ops")
                    ) {
                        Text("غرفة العمليات")
                    }
                    SegmentedButton(
                        selected = selectedSection == 1,
                        onClick = { selectedSection = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        icon = { Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("control_tab_marketing")
                    ) {
                        Text("التسويق الذكي AI")
                    }
                }
            }
        }

        if (selectedSection == 0) {
            // Live Cairo Radar
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("رادار القاهرة الكبرى الحي", style = MaterialTheme.typography.titleLarge)
                            StatusPill("مباشر", OasisEmerald, Color.White)
                        }

                        LiveCairoRadarCanvas(
                            pins = NagdaRepository.defaultRadarPins,
                            selectedPinId = selectedPin?.id,
                            onSelectPin = { selectedPin = it }
                        )

                        selectedPin?.let { pin ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("${pin.label} (${pin.district})", style = MaterialTheme.typography.titleSmall)
                                        Text(pin.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    StatusPill(
                                        text = when (pin.kind) {
                                            com.example.data.RadarPinKind.AVAILABLE_TECH -> "متاح"
                                            com.example.data.RadarPinKind.ACTIVE_JOB -> "في الطريق"
                                            com.example.data.RadarPinKind.DELAYED_ALERT -> "إنذار"
                                            com.example.data.RadarPinKind.PARTNER_WORKSHOP -> "شريك"
                                        },
                                        containerColor = when (pin.kind) {
                                            com.example.data.RadarPinKind.AVAILABLE_TECH -> OasisEmerald
                                            com.example.data.RadarPinKind.ACTIVE_JOB -> TransitBlue
                                            com.example.data.RadarPinKind.DELAYED_ALERT -> IncidentCrimson
                                            com.example.data.RadarPinKind.PARTNER_WORKSHOP -> RescueAmber
                                        },
                                        contentColor = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Red Incident Alert Banner
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (delayedTicket != null) MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                imageVector = if (delayedTicket != null) Icons.Rounded.Warning else Icons.Rounded.SupportAgent,
                                contentDescription = null,
                                tint = if (delayedTicket != null) IncidentCrimson else MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (delayedTicket != null) "إنذار تعثر فوري • ${delayedTicket.district}"
                                else "غرفة الإنقاذ السحابية (التحويل الآلي 20ث)",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = if (delayedTicket != null) {
                                "الطلب (${delayedTicket.vehicleLabel}) يحتاج تدخل عاجل. يمكنك دمج العميل والصنايعي في مكالمة ثلاثية أو إعادة توجيه الطلب فوراً."
                            } else {
                                "جميع المكالمات السحابية مسجّلة، ويتم تحويل أي مكالمة لا يرد عليها الفني خلال 20 ثانية تلقائياً لموظف الإدارة."
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { showConferenceSheet = true },
                                colors = ButtonDefaults.buttonColors(containerColor = if (delayedTicket != null) IncidentCrimson else NagdaNavy),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("ops_conference_button")
                            ) {
                                Icon(Icons.Rounded.SupportAgent, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("مكالمة ثلاثية")
                            }
                            if (delayedTicket != null) {
                                OutlinedButton(
                                    onClick = { onReassignTicket(delayedTicket, "محمد علي - إنقاذ سريع") },
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("ops_reassign_button")
                                ) {
                                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("إعادة توجيه")
                                }
                            } else {
                                sosRequests.firstOrNull()?.let { first ->
                                    OutlinedButton(
                                        onClick = { onFlagIncident(first) },
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("simulate_delay_button")
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("اختبار إنذار")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Anti-Fraud 6 Mechanisms Overview
            item {
                Text("منظومة الحماية من التلاعب (6 آليات)", style = MaterialTheme.typography.titleLarge)
            }
            items(NagdaRepository.antiFraudRules, key = { it.index }) { rule ->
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Security, contentDescription = null, tint = OasisEmerald, modifier = Modifier.size(20.dp))
                            Column {
                                Text("${rule.index}. ${rule.title}", style = MaterialTheme.typography.titleSmall)
                                Text(rule.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        StatusPill(rule.statusText, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                    }
                }
            }

            // Omni-channel WhatsApp / Fraud Alert Inbox
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("صندوق المراقبة الموحد (WhatsApp & الشات)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "محاولات تبادل أرقام محجوبة تلقائياً: ${flaggedMessages.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (flaggedMessages.isNotEmpty()) IncidentCrimson else OasisEmerald,
                            fontWeight = FontWeight.Bold
                        )
                        flaggedMessages.take(3).forEach { msg ->
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "تنبيه فلتر الشات: ${msg.text}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // AI Marketing Studio
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = RescueAmber)
                            Text("استوديو الدعاية الآلية (Gemini AI)", style = MaterialTheme.typography.titleLarge)
                        }
                        Text(
                            "يكتب نصوصاً تسويقية باللهجة المصرية، ويقترح سكريبت Reels/TikTok، ويصنف الحملة تلقائياً إلى مجانية توعوية أو ممولة جغرافياً.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = campaignTopic,
                            onValueChange = { campaignTopic = it },
                            label = { Text("فكرة الحملة أو العرض") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth().testTag("marketing_topic_input")
                        )

                        Text("المنصة المستهدفة:", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PLATFORMS.forEach { platform ->
                                FilterChip(
                                    selected = selectedPlatform == platform,
                                    onClick = { selectedPlatform = platform },
                                    label = { Text(platform) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = NagdaNavy,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }

                        Text("الاستهداف الجغرافي:", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CAIRO_DISTRICTS.take(6).forEach { district ->
                                FilterChip(
                                    selected = targetDistrict == district.nameAr,
                                    onClick = { targetDistrict = district.nameAr },
                                    label = { Text(district.nameAr) }
                                )
                            }
                        }

                        Button(
                            onClick = { onGenerateMarketing(campaignTopic, selectedPlatform, targetDistrict) },
                            enabled = marketingDraftState !is UiState.Loading,
                            colors = ButtonDefaults.buttonColors(containerColor = RescueAmber),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("generate_campaign_button")
                        ) {
                            if (marketingDraftState is UiState.Loading) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("جارٍ توليد الحملة وتصنيفها...")
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("توليد وتصنيف الحملة بالذكاء الاصطناعي")
                            }
                        }

                        if (marketingDraftState is UiState.Error) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = marketingDraftState.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Saved AI Campaigns
            item {
                Text("الحملات المولّدة والمجدولة (${campaigns.size})", style = MaterialTheme.typography.titleLarge)
            }

            if (campaigns.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "اضغط «توليد وتصنيف الحملة» بالأعلى لإنشاء أول حملة باللهجة المصرية عبر Gemini وحفظها تلقائياً.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(campaigns, key = { it.id }) { camp ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(
                                    text = camp.typeEnum.labelAr,
                                    containerColor = if (camp.typeEnum == CampaignType.PAID) RescueAmber else OasisEmerald,
                                    contentColor = Color.White
                                )
                                StatusPill(
                                    text = "${camp.platform} • ${camp.targetDistrict}",
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(camp.copyText, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            if (camp.reelScript.isNotBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "🎬 سكريبت الفيديو:\n${camp.reelScript}",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                            Text(
                                text = "⏰ ${camp.publishSlot}  •  📊 ${camp.estimatedRoiTag}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CampaignStatus.entries.forEach { st ->
                                    FilterChip(
                                        selected = camp.statusEnum == st,
                                        onClick = { onUpdateCampaignStatus(camp.id, st) },
                                        leadingIcon = {
                                            if (st == CampaignStatus.SCHEDULED) {
                                                Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                                            }
                                        },
                                        label = { Text(st.labelAr) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConferenceSheet) {
        MaskedCallSheet(
            title = "غرفة عمليات نجدة إيجيبت (WebRTC)",
            maskedNumber = "010••••9000",
            onDismiss = { showConferenceSheet = false },
            onEscalateOps = {}
        )
    }
}
