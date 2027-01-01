package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.BilingualInput
import com.example.core.CAIRO_DISTRICTS
import com.example.data.AiMarketingDraft
import com.example.data.AppConfigStore
import com.example.data.CampaignStatus
import com.example.data.CampaignType
import com.example.data.ChatMessage
import com.example.data.MarketingCampaign
import com.example.data.MarketingOptimizationAdvice
import com.example.data.PartnerApprovalItem
import com.example.data.ReferralRewardType
import com.example.data.SosRequest
import com.example.data.SosStatus
import com.example.data.UiState
import com.example.ui.components.CairoStreetMapCanvas
import com.example.ui.components.MaskedCallSheet
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmergencyRed
import com.example.ui.theme.EmergencyRedSoft
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoCharcoal
import com.example.ui.theme.MonoWhite
import com.example.ui.theme.NagdaGradients
import com.example.ui.theme.PremiumGold
import com.example.ui.theme.PremiumGoldBright
import com.example.ui.theme.PremiumGoldSoft
import com.example.ui.theme.RoleAdminRed
import com.example.ui.theme.RouteEmerald
import com.example.ui.theme.RouteEmeraldSoft

private val PLATFORMS = listOf("Instagram Reels", "TikTok", "Facebook Ads", "Google Search", "YouTube Shorts")
private val TARGET_AUDIENCES = listOf("أصحاب السيارات الخاصة", "سائقو التطبيقات", "فنيون وورش", "تجار قطع الغيار")

private data class AdminNavItem(val index: Int, val label: String, val icon: ImageVector, val tag: String)

private val ADMIN_NAV_ITEMS = listOf(
    AdminNavItem(0, "غرفة العمليات", Icons.Rounded.Radar, "control_tab_ops"),
    AdminNavItem(1, "الفنيون والتجار والعملاء", Icons.Rounded.Groups, "control_tab_partners"),
    AdminNavItem(2, "المكافآت والدعوات", Icons.Rounded.CardGiftcard, "control_tab_rewards"),
    AdminNavItem(3, "التسويق الذاتي AI", Icons.Rounded.Campaign, "control_tab_marketing")
)

@Composable
fun ControlPanelScreen(
    sosRequests: List<SosRequest>,
    chatMessages: List<ChatMessage>,
    campaigns: List<MarketingCampaign>,
    marketingDraftState: UiState<AiMarketingDraft>,
    optimizationState: UiState<MarketingOptimizationAdvice> = UiState.Idle,
    onGenerateMarketing: (
        topic: String,
        platform: String,
        targetDistrict: String,
        preferredMode: CampaignType?,
        targetAudience: String,
        budgetEgp: Int
    ) -> Unit,
    onOptimizeCampaign: (MarketingCampaign, String) -> Unit = { _, _ -> },
    onUpdateCampaignStatus: (campaignId: String, status: CampaignStatus) -> Unit,
    onReassignTicket: (SosRequest, String) -> Unit,
    onFlagIncident: (SosRequest) -> Unit,
    onNotify: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val configStore = remember(context) { AppConfigStore(context) }
    val config by configStore.config.collectAsStateWithLifecycle()
    val partners by configStore.partners.collectAsStateWithLifecycle()
    val mutualRatings by configStore.ratings.collectAsStateWithLifecycle()

    var selectedSection by remember { mutableIntStateOf(0) }
    var partnerKindFilter by remember { mutableStateOf("ALL") } // ALL, TECH, MERCHANT, CUSTOMER
    var searchQuery by remember { mutableStateOf("") }
    var showConferenceSheet by remember { mutableStateOf(false) }

    // Editable dispatch SLA state synced from store
    var slaSeconds by remember(config.responseWindowSeconds) { mutableFloatStateOf(config.responseWindowSeconds.toFloat()) }
    var autoReassign by remember(config.autoReassignEnabled) { mutableStateOf(config.autoReassignEnabled) }
    var geoLock50m by remember(config.geoLock50mEnabled) { mutableStateOf(config.geoLock50mEnabled) }

    // Editable referral reward state synced from store
    var refEnabled by remember(config.referralRewardEnabled) { mutableStateOf(config.referralRewardEnabled) }
    var refType by remember(config.referralRewardType) { mutableStateOf(config.referralRewardType) }
    var refAmountText by remember(config.referralRewardAmountEgp) { mutableStateOf(config.referralRewardAmountEgp.toString()) }
    var refGiftText by remember(config.referralGiftLabel) { mutableStateOf(config.referralGiftLabel) }

    // Autonomous AI Marketing inputs
    var campaignTopic by remember { mutableStateOf("خدمة شحن البطاريات والإنقاذ خلال 15 دقيقة على طرق القاهرة") }
    var campaignMode by remember { mutableStateOf(CampaignType.PAID) }
    var selectedPlatform by remember { mutableStateOf(PLATFORMS.first()) }
    var targetDistrict by remember { mutableStateOf("مدينة نصر") }
    var targetAudience by remember { mutableStateOf(TARGET_AUDIENCES.first()) }
    var budgetText by remember { mutableStateOf("1000") }

    val activeTickets = sosRequests.filter {
        it.statusEnum != SosStatus.COMPLETED && it.statusEnum != SosStatus.CANCELLED
    }
    val focusedTicket = activeTickets.firstOrNull() ?: sosRequests.firstOrNull()
    val flaggedCount = chatMessages.count { it.flaggedFraud }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val showSidebar = maxWidth >= 840.dp

        Row(modifier = Modifier.fillMaxSize()) {
            // Matte-black desktop/tablet sidebar matching Image 1
            if (showSidebar) {
                Surface(
                    color = RoleAdminRed,
                    modifier = Modifier
                        .width(220.dp)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .background(NagdaGradients.AdminRedCard)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.padding(vertical = 8.dp)) {
                            Text("نجدة مصر", color = MonoWhite, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                            Text("لوحة التحكم والإدارة", color = PremiumGoldBright, style = MaterialTheme.typography.labelSmall)
                        }
                        HorizontalDivider(color = PremiumGold.copy(alpha = 0.2f))
                        ADMIN_NAV_ITEMS.forEach { item ->
                            val active = selectedSection == item.index
                            Surface(
                                color = if (active) PremiumGold.copy(alpha = 0.16f) else Color.Transparent,
                                shape = RoundedCornerShape(12.dp),
                                border = if (active) BorderStroke(1.dp, PremiumGold.copy(alpha = 0.65f)) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedSection = item.index }
                                    .testTag(item.tag)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = null,
                                        tint = if (active) PremiumGoldBright else MonoWhite.copy(alpha = 0.72f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = item.label,
                                        color = if (active) MonoWhite else MonoWhite.copy(alpha = 0.82f),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Surface(
                            color = MonoCharcoal,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, PremiumGold.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("م. محمد فارس", color = MonoWhite, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                Text("المدير العام", color = RouteEmerald, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            // Main Content Feed
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header + Copyable/Shareable Direct Control Panel Link
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "لوحة القيادة وغرفة العمليات اللحظية",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "متصل ومزامن • ${activeTickets.size} بلاغات نشطة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RouteEmerald,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Surface(
                                color = RouteEmeraldSoft,
                                shape = RoundedCornerShape(50.dp)
                            ) {
                                Text(
                                    text = "مباشر Live",
                                    color = RouteEmerald,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        // Direct Deep Link Pill
                        Surface(
                            color = RoleAdminRed,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, PremiumGold.copy(alpha = 0.65f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Link, contentDescription = null, tint = PremiumGold, modifier = Modifier.size(18.dp))
                                Text(
                                    text = AppConfigStore.ADMIN_DASHBOARD_LINK,
                                    color = MonoWhite,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cb.setPrimaryClip(ClipData.newPlainText("admin_url", AppConfigStore.ADMIN_DASHBOARD_LINK))
                                        onNotify("تم نسخ رابط لوحة التحكم: ${AppConfigStore.ADMIN_DASHBOARD_LINK}")
                                    },
                                    modifier = Modifier.testTag("copy_admin_link_button")
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "نسخ رابط لوحة التحكم", tint = PremiumGold, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, "رابط لوحة تحكم نجدة مصر:\n${AppConfigStore.ADMIN_DASHBOARD_LINK}")
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(Intent.createChooser(share, "مشاركة رابط لوحة التحكم"))
                                    },
                                    modifier = Modifier.testTag("share_admin_link_button")
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = "مشاركة رابط لوحة التحكم", tint = MonoWhite, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        if (!showSidebar) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ADMIN_NAV_ITEMS.forEach { item ->
                                    val selected = selectedSection == item.index
                                    FilterChip(
                                        selected = selected,
                                        onClick = { selectedSection = item.index },
                                        leadingIcon = { Icon(item.icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        label = { Text(item.label, fontWeight = FontWeight.Bold) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MonoBlack,
                                            selectedLabelColor = MonoWhite,
                                            selectedLeadingIconColor = PremiumGold
                                        ),
                                        modifier = Modifier.testTag(item.tag)
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("بحث برقم البلاغ، الهاتف، أو لوحة السيارة...") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            keyboardOptions = BilingualInput.textOptions(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                when (selectedSection) {
                    // TAB 0: Live Ops Room & Map (Image 1)
                    0 -> {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    AdminKpiCard(
                                        title = "بلاغات SOS نشطة",
                                        value = "${activeTickets.size} بلاغات",
                                        subtitle = "جاري المتابعة والتوجيه",
                                        accentColor = EmergencyRed,
                                        modifier = Modifier.weight(1f)
                                    )
                                    AdminKpiCard(
                                        title = "فنيون متصلون",
                                        value = "${partners.count { it.status == "APPROVED" } + 36} فني",
                                        subtitle = "في النطاق الجغرافي النشط",
                                        accentColor = RouteEmerald,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    AdminKpiCard(
                                        title = "متوسط زمن الوصول",
                                        value = "6.2 دقيقة",
                                        subtitle = "من الطلب حتى الوصول",
                                        accentColor = MonoBlack,
                                        modifier = Modifier.weight(1f)
                                    )
                                    AdminKpiCard(
                                        title = "مهلة رد الفني المفعلة",
                                        value = "${config.responseWindowSeconds} ثانية",
                                        subtitle = "محددة لجميع الفنيين",
                                        accentColor = PremiumGold,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        // Live Map with Pulsing Pin & Popup
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("خريطة الطوارئ الحية — القاهرة الكبرى", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                        StatusPill("Live", RouteEmerald, Color.White)
                                    }

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(220.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                    ) {
                                        CairoStreetMapCanvas(
                                            modifier = Modifier.fillMaxSize(),
                                            showRoute = true,
                                            routeProgress = 0.62f,
                                            routeColor = RouteEmerald
                                        )
                                        // Pulsing SOS Pin overlay
                                        Surface(
                                            color = EmergencyRed,
                                            shape = CircleShape,
                                            shadowElevation = 6.dp,
                                            modifier = Modifier
                                                .align(Alignment.Center)
                                                .padding(bottom = 60.dp)
                                                .size(44.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text("SOS", color = MonoWhite, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                                            }
                                        }
                                        // Action Popup overlay at bottom
                                        focusedTicket?.let { t ->
                                            Surface(
                                                color = MaterialTheme.colorScheme.surface,
                                                shape = RoundedCornerShape(14.dp),
                                                shadowElevation = 8.dp,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .fillMaxWidth()
                                                    .padding(8.dp)
                                            ) {
                                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Text(
                                                        text = "🔴 بلاغ #SOS-${t.id.takeLast(3)} • ${t.district}",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = EmergencyRed
                                                    )
                                                    Text(
                                                        text = "${t.vehicleLabel} • ${t.faultCategory} • العربون ${t.dispatchFeeEgp} ج.م",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        OutlinedButton(
                                                            onClick = { showConferenceSheet = true },
                                                            modifier = Modifier.weight(1f).height(48.dp)
                                                        ) { Text("اتصال بالعميل", fontSize = 11.sp, maxLines = 1) }
                                                        OutlinedButton(
                                                            onClick = { onReassignTicket(t, "م. أحمد محمود — إنقاذ") },
                                                            modifier = Modifier.weight(1f).height(48.dp)
                                                        ) { Text("تعيين فني", fontSize = 11.sp, maxLines = 1) }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Dispatch SLA Settings Card (synced to AppConfigStore)
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Rounded.Tune, contentDescription = null)
                                        Text("إعدادات التوجيه والمهلة الزمنية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("مهلة قبول الفني للطلب (بالثواني):", style = MaterialTheme.typography.bodySmall)
                                        Text("${slaSeconds.toInt()} ثانية", fontWeight = FontWeight.ExtraBold, color = PremiumGold)
                                    }
                                    Slider(
                                        value = slaSeconds,
                                        onValueChange = { slaSeconds = it },
                                        valueRange = 15f..120f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = MonoBlack,
                                            activeTrackColor = MonoBlack
                                        )
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("تحويل تلقائي للفني التالي عند انتهاء المهلة", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                        Switch(checked = autoReassign, onCheckedChange = { autoReassign = it })
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("قفل القرب الجغرافي (50 متر) لاستيكر QR", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                        Switch(checked = geoLock50m, onCheckedChange = { geoLock50m = it })
                                    }
                                    Button(
                                        onClick = {
                                            configStore.updateDispatchSettings(slaSeconds.toInt(), autoReassign, geoLock50m)
                                            onNotify("تم حفظ وتطبيق إعدادات التوجيه (${slaSeconds.toInt()} ثانية) فوراً.")
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_dispatch_settings_button")
                                    ) {
                                        Text("حفظ وتطبيق فوراً على النظام", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        // Latest Incoming Tickets & Fraud Alerts
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("أحدث البلاغات الواردة (${sosRequests.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                if (flaggedCount > 0) {
                                    Surface(color = EmergencyRedSoft, shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            text = "محاولات محجوبة: $flaggedCount",
                                            color = EmergencyRed,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                        val filteredTickets = if (searchQuery.isBlank()) sosRequests else sosRequests.filter {
                            it.vehicleLabel.contains(searchQuery, true) || it.district.contains(searchQuery, true) || it.id.contains(searchQuery, true)
                        }
                        items(filteredTickets.take(5), key = { it.id }) { req ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("#SOS-${req.id.takeLast(3)} • ${req.vehicleLabel}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                        Text("${req.district} • ${req.faultCategory}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        StatusPill(
                                            text = req.statusEnum.labelAr,
                                            containerColor = if (req.delayedFlag) EmergencyRed else MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = if (req.delayedFlag) MonoWhite else MaterialTheme.colorScheme.onSurface
                                        )
                                        IconButton(onClick = { onFlagIncident(req) }) {
                                            Icon(Icons.Rounded.Warning, contentDescription = "تصعيد", tint = EmergencyRed)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // TAB 1: Technicians, Merchants & Customers Moderation Queue + Mutual Ratings Log
                    1 -> {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "إدارة واعتماد وتعليق الفنيين والتجار والعملاء",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(
                                        "ALL" to "الكل (${partners.size})",
                                        "TECH" to "فنيون (${partners.count { it.accountKind == "TECH" }})",
                                        "MERCHANT" to "تجار (${partners.count { it.accountKind == "MERCHANT" }})",
                                        "CUSTOMER" to "عملاء (${partners.count { it.accountKind == "CUSTOMER" }})"
                                    ).forEach { (key, label) ->
                                        FilterChip(
                                            selected = partnerKindFilter == key,
                                            onClick = { partnerKindFilter = key },
                                            label = { Text(label, fontWeight = FontWeight.Bold) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MonoBlack,
                                                selectedLabelColor = PremiumGold
                                            ),
                                            modifier = Modifier.testTag("admin_filter_$key")
                                        )
                                    }
                                }
                            }
                        }
                        val filteredPartners = partners.filter { p ->
                            val kindOk = partnerKindFilter == "ALL" || p.accountKind == partnerKindFilter
                            val q = searchQuery.trim()
                            val qOk = q.isEmpty() || p.name.contains(q, true) || p.district.contains(q, true) || p.roleLabel.contains(q, true)
                            kindOk && qOk
                        }
                        items(filteredPartners, key = { it.id }) { partner ->
                            PartnerApprovalCard(
                                partner = partner,
                                onApprove = {
                                    configStore.updatePartnerStatus(partner.id, "APPROVED")
                                    onNotify("تم اعتماد ${partner.name} وتفعيل حسابه.")
                                },
                                onSuspend = {
                                    configStore.updatePartnerStatus(partner.id, "SUSPENDED")
                                    onNotify("تم تعليق حساب ${partner.name} مؤقتاً.")
                                },
                                onReject = {
                                    configStore.updatePartnerStatus(partner.id, "REJECTED")
                                    onNotify("تم رفض حساب ${partner.name}.")
                                }
                            )
                        }

                        if (mutualRatings.isNotEmpty()) {
                            item {
                                Text(
                                    text = "أحدث التقييمات المتبادلة (فني ↔ عميل) (${mutualRatings.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            items(mutualRatings.take(8), key = { it.id }) { r ->
                                val isCustomerToTech = r.direction == "CUSTOMER_TO_TECH"
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (isCustomerToTech) "تقييم عميل ← فني" else "تقييم فني ← عميل",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isCustomerToTech) RouteEmerald else PremiumGold,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                            Text(
                                                text = "${r.stars}.0 ★",
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MonoBlack
                                            )
                                        }
                                        Text(r.targetName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                        if (r.comment.isNotBlank()) {
                                            Text("«${r.comment}»", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // TAB 2: Referral Rewards & Gift Settings (synced to ProfileScreen)
                    2 -> {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, PremiumGold),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = PremiumGold)
                                        Text("إعدادات مكافآت دعوة الأصدقاء والهدايا", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                    }
                                    Text(
                                        text = "تظهر القيمة أو الهدية المحددة هنا فوراً في بطاقة الدعوات داخل حساب جميع العملاء والفنيين والتجار.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("تفعيل برنامج المكافآت", fontWeight = FontWeight.Bold)
                                        Switch(checked = refEnabled, onCheckedChange = { refEnabled = it })
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ReferralRewardType.entries.forEach { rt ->
                                            FilterChip(
                                                selected = refType == rt,
                                                onClick = { refType = rt },
                                                label = { Text(rt.labelAr) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MonoBlack,
                                                    selectedLabelColor = MonoWhite
                                                )
                                            )
                                        }
                                    }
                                    if (refType == ReferralRewardType.CASH) {
                                        OutlinedTextField(
                                            value = refAmountText,
                                            onValueChange = { refAmountText = BilingualInput.filterDigits(it, 5) },
                                            label = { Text("قيمة المكافأة النقدية لكل دعوة (ج.م)") },
                                            singleLine = true,
                                            keyboardOptions = BilingualInput.numberOptions(),
                                            modifier = Modifier.fillMaxWidth().testTag("admin_reward_amount_input")
                                        )
                                    } else {
                                        OutlinedTextField(
                                            value = refGiftText,
                                            onValueChange = { refGiftText = it },
                                            label = { Text("اسم الهدية أو قسيمة الصيانة (عربي / English)") },
                                            singleLine = true,
                                            keyboardOptions = BilingualInput.textOptions(),
                                            modifier = Modifier.fillMaxWidth().testTag("admin_reward_gift_input")
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            configStore.updateReferralRewardConfig(
                                                enabled = refEnabled,
                                                rewardType = refType,
                                                amountEgp = refAmountText.toIntOrNull() ?: 50,
                                                giftLabel = refGiftText
                                            )
                                            onNotify("تم تحديث مكافآت الدعوات وتطبيقها على التطبيق فوراً ✅")
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = PremiumGold, contentColor = MonoBlack),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_reward_config_button")
                                    ) {
                                        Text("حفظ وتحديث المكافآت في كل التطبيقات", fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                            }
                        }
                    }

                    // TAB 3: Autonomous AI Paid & Organic Marketing / Ads Engine (Image 1)
                    3 -> {
                        // AI Auto-Pilot 24/7 Hero Toggle Card
                        item {
                            Surface(
                                color = MonoBlack,
                                shape = RoundedCornerShape(22.dp),
                                border = BorderStroke(1.5.dp, if (config.aiMarketingAutoPilotEnabled) RouteEmerald else PremiumGold),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                            Surface(
                                                color = RouteEmeraldSoft,
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = "+42% نمو",
                                                    color = RouteEmerald,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                            Column {
                                                Text(
                                                    text = "محرك التسويق الذاتي 24/7",
                                                    color = MonoWhite,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    style = MaterialTheme.typography.titleSmall
                                                )
                                                Text(
                                                    text = if (config.aiMarketingAutoPilotEnabled) "نشط • Auto-Pilot" else "متوقف مؤقتاً",
                                                    color = if (config.aiMarketingAutoPilotEnabled) RouteEmerald else PremiumGold,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        Switch(
                                            checked = config.aiMarketingAutoPilotEnabled,
                                            onCheckedChange = { enabled ->
                                                configStore.setAiAutoPilot(enabled)
                                                onNotify(
                                                    if (enabled) "تم تشغيل النشر والتسويق الذاتي التلقائي 24/7 ✓"
                                                    else "تم إيقاف التشغيل التلقائي مؤقتاً."
                                                )
                                            },
                                            modifier = Modifier.testTag("admin_ai_autopilot_switch")
                                        )
                                    }

                                    Text(
                                        text = "تشغيل النشر والتسويق الذاتي التلقائي وتوزيع الميزانيات بين الأدوات المدفوعة والمجانية:",
                                        color = MonoWhite.copy(alpha = 0.78f),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf("Google Ads AI", "Meta Ads (FB/IG)", "TikTok Ads", "محتوى AI مجاني").forEach { tool ->
                                            Surface(
                                                color = MonoCharcoal,
                                                shape = RoundedCornerShape(50.dp),
                                                border = BorderStroke(1.dp, PremiumGold.copy(alpha = 0.5f))
                                            ) {
                                                Text(
                                                    text = "● $tool",
                                                    color = MonoWhite,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(22.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = PremiumGold)
                                        Text("إنشاء وتحسين الحملات الإعلانية الذكية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                    }
                                    Text(
                                        text = "أنشئ وأدر حملات مدفوعة ومجانية وحدد الفئات المستهدفة وحسّن الأداء ذاتياً عبر Gemini.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = campaignMode == CampaignType.PAID,
                                            onClick = { campaignMode = CampaignType.PAID },
                                            label = { Text("إعلان مدفوع (Paid)") },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MonoBlack,
                                                selectedLabelColor = PremiumGold
                                            )
                                        )
                                        FilterChip(
                                            selected = campaignMode == CampaignType.ORGANIC,
                                            onClick = { campaignMode = CampaignType.ORGANIC },
                                            label = { Text("نشر مجاني (Organic)") },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = RouteEmerald,
                                                selectedLabelColor = MonoWhite
                                            )
                                        )
                                    }

                                    OutlinedTextField(
                                        value = campaignTopic,
                                        onValueChange = { campaignTopic = it },
                                        label = { Text("فكرة الحملة / العرض التسويقي (عربي / English)") },
                                        minLines = 2,
                                        keyboardOptions = BilingualInput.textOptions(),
                                        modifier = Modifier.fillMaxWidth().testTag("marketing_topic_input")
                                    )

                                    if (campaignMode == CampaignType.PAID) {
                                        OutlinedTextField(
                                            value = budgetText,
                                            onValueChange = { budgetText = BilingualInput.filterDigits(it, 6) },
                                            label = { Text("الميزانية المقترحة (ج.م)") },
                                            singleLine = true,
                                            keyboardOptions = BilingualInput.numberOptions(),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }

                                    Text("الفئة المستهدفة:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        TARGET_AUDIENCES.forEach { aud ->
                                            FilterChip(
                                                selected = targetAudience == aud,
                                                onClick = { targetAudience = aud },
                                                label = { Text(aud) }
                                            )
                                        }
                                    }

                                    Text("المنصة:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        PLATFORMS.forEach { p ->
                                            FilterChip(
                                                selected = selectedPlatform == p,
                                                onClick = { selectedPlatform = p },
                                                label = { Text(p) }
                                            )
                                        }
                                    }

                                    Text("المنطقة الجغرافية:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        CAIRO_DISTRICTS.take(6).forEach { d ->
                                            FilterChip(
                                                selected = targetDistrict == d.nameAr,
                                                onClick = { targetDistrict = d.nameAr },
                                                label = { Text(d.nameAr) }
                                            )
                                        }
                                    }

                                    Button(
                                        onClick = {
                                            onGenerateMarketing(
                                                campaignTopic,
                                                selectedPlatform,
                                                targetDistrict,
                                                campaignMode,
                                                targetAudience,
                                                budgetText.toIntOrNull() ?: 500
                                            )
                                        },
                                        enabled = marketingDraftState !is UiState.Loading,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        border = BorderStroke(1.dp, PremiumGold),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("generate_campaign_button")
                                    ) {
                                        if (marketingDraftState is UiState.Loading) {
                                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = PremiumGold, strokeWidth = 2.dp)
                                            Spacer(Modifier.width(8.dp))
                                            Text("جاري توليد خطة الحملة...")
                                        } else {
                                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = PremiumGold, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("توليد الحملة وخطة الاستهداف بالذكاء الاصطناعي", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        // Real-time AI Optimization Advice Card
                        if (optimizationState is UiState.Success) {
                            item {
                                val adv = optimizationState.data
                                Surface(
                                    color = MonoBlack,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.5.dp, RouteEmerald),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("✨ ${adv.headline} (${adv.expectedLift})", color = RouteEmerald, fontWeight = FontWeight.ExtraBold)
                                        Text("• الجمهور: ${adv.audienceAdvice}", color = MonoWhite, style = MaterialTheme.typography.bodySmall)
                                        Text("• الميزانية والوقت: ${adv.budgetAndBidAdvice}", color = MonoWhite, style = MaterialTheme.typography.bodySmall)
                                        Text("• تحسين المحتوى: ${adv.creativeFix}", color = PremiumGold, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }

                        item {
                            Text("الحملات النشطة والمراقبة (${campaigns.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        }

                        items(campaigns, key = { it.id }) { camp ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        StatusPill(
                                            text = if (camp.typeEnum == CampaignType.PAID) "مدفوع Paid" else "مجاني Organic",
                                            containerColor = if (camp.typeEnum == CampaignType.PAID) MonoBlack else RouteEmerald,
                                            contentColor = if (camp.typeEnum == CampaignType.PAID) PremiumGold else MonoWhite
                                        )
                                        Text("${camp.platform} • ${camp.targetDistrict}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(camp.copyText, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text("⏰ ${camp.publishSlot} • 📊 ${camp.estimatedRoiTag}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                            CampaignStatus.entries.forEach { st ->
                                                FilterChip(
                                                    selected = camp.statusEnum == st,
                                                    onClick = { onUpdateCampaignStatus(camp.id, st) },
                                                    label = { Text(st.labelAr) }
                                                )
                                            }
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { onOptimizeCampaign(camp, "زيادة التحويلات وخفض تكلفة الاستحواذ للجمهور: $targetAudience") },
                                        enabled = optimizationState !is UiState.Loading,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth().height(48.dp)
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("تحسين أداء الحملة ذاتياً (AI Optimize)")
                                    }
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
            title = "غرفة عمليات نجدة مصر (WebRTC)",
            maskedNumber = "010••••9000",
            onDismiss = { showConferenceSheet = false },
            onEscalateOps = {}
        )
    }
}

@Composable
private fun AdminKpiCard(
    title: String,
    value: String,
    subtitle: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = accentColor)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PartnerApprovalCard(
    partner: PartnerApprovalItem,
    onApprove: () -> Unit,
    onSuspend: () -> Unit,
    onReject: () -> Unit
) {
    val (statusLabel, statusBg, statusFg) = when (partner.status) {
        "APPROVED" -> Triple("معتمد ✓", RouteEmeraldSoft, RouteEmerald)
        "SUSPENDED" -> Triple("معلّق مؤقتاً", PremiumGoldSoft, MonoBlack)
        "REJECTED" -> Triple("مرفوض", EmergencyRedSoft, EmergencyRed)
        else -> Triple("قيد المراجعة", PremiumGoldSoft, MonoBlack)
    }
    val kindBadge = when (partner.accountKind) {
        "MERCHANT" -> "تاجر"
        "CUSTOMER" -> "عميل"
        else -> "فني"
    }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("$kindBadge • ${partner.name}", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleSmall)
                    Text("${partner.roleLabel} • ${partner.district}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = "المستندات: ${partner.docsLabel} • التقييم: ★ ${partner.ratingAvg} (${partner.ratingCount})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(color = statusBg, shape = RoundedCornerShape(8.dp)) {
                    Text(statusLabel, color = statusFg, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = onApprove,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1.1f).height(48.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = RouteEmerald, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("اعتماد", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = onSuspend,
                    border = BorderStroke(1.dp, PremiumGold),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("تعليق", color = MonoBlack, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onReject,
                    border = BorderStroke(1.dp, EmergencyRed.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(0.9f).height(48.dp)
                ) {
                    Text("رفض", color = EmergencyRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
