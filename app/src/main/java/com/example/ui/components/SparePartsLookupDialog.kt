package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.BilingualInput
import com.example.data.AiCatalogStore
import com.example.data.AppEdition
import com.example.data.ExtendedProfileStore
import com.example.data.SosRequest
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoWhite
import com.example.ui.theme.NagdaGradients
import com.example.ui.theme.PremiumGold
import com.example.ui.theme.PremiumGoldBorder
import com.example.ui.theme.PremiumGoldBright
import com.example.ui.theme.PremiumGoldDark
import com.example.ui.theme.PremiumGoldSoft
import com.example.ui.theme.RouteEmerald
import com.example.ui.theme.RouteEmeraldDark
import com.example.ui.theme.RouteEmeraldSoft
import java.net.URLEncoder

data class RegisteredMerchantListing(
    val id: String,
    val storeName: String,
    val ownerName: String,
    val district: String,
    val distanceLabel: String,
    val rating: Double,
    val hasVatInvoice: Boolean,
    val partName: String,
    val oemCode: String,
    val compatibleCars: String,
    val condition: String,
    val priceEgp: Int,
    val stockQty: Int,
    val merchantId: String? = null,
    val productId: String? = null
)

/**
 * Full-screen Spare Parts Lookup for Technicians:
 * - Pre-filled from the ticket's AI diagnosis report, fault category, and vehicle model
 * - Tab 0: Registered Nagda merchants who currently stock the requested part
 * - Tab 1: External merchant search (Google Maps, Google Web Search, Share formatted RFQ)
 */
@Composable
fun SparePartsLookupScreen(
    ticket: SosRequest,
    onBack: () -> Unit,
    onSendToScooter: (merchantName: String, partName: String) -> Unit,
    onNotify: (String) -> Unit,
    cloudListings: List<RegisteredMerchantListing> = emptyList(),
    onCreateAtomicOrder: ((merchantId: String, productId: String, qty: Int, relatedTicketId: String?, onResult: (Result<String>) -> Unit) -> Unit)? = null
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val catalogStore = remember(context) { AiCatalogStore(context) }
    val catalogItems by catalogStore.items.collectAsStateWithLifecycle()
    val merchantProfile = remember(context) {
        ExtendedProfileStore(context).load(
            edition = AppEdition.MERCHANT,
            fallbackName = "أحمد عبد الله",
            fallbackContact = "",
            fallbackDistrict = "مدينة نصر"
        )
    }

    val recommendedPartDefault = remember(ticket.faultCategory, ticket.aiDiagnosis) {
        when {
            ticket.faultCategory.contains("بطارية") -> "بطارية"
            ticket.faultCategory.contains("فرامل") -> "تيل فرامل"
            ticket.faultCategory.contains("سخونة") || ticket.faultCategory.contains("تبريد") -> "مروحة"
            ticket.faultCategory.contains("بنزين") -> "طلمبة بنزين"
            ticket.faultCategory.contains("كهرباء") -> "مارش"
            ticket.aiDiagnosis?.contains("بطارية") == true -> "بطارية"
            ticket.aiDiagnosis?.contains("مارش") == true -> "مارش"
            ticket.aiDiagnosis?.contains("طلمبة") == true -> "طلمبة بنزين"
            ticket.aiDiagnosis?.contains("تيل") == true -> "تيل فرامل"
            else -> ticket.faultCategory.ifBlank { "قطعة غيار" }
        }
    }

    var activeTab by remember { mutableIntStateOf(0) } // 0=تجار التطبيق, 1=بحث خارج التطبيق
    var searchQuery by remember { mutableStateOf(recommendedPartDefault) }
    var externalNote by remember {
        mutableStateOf(
            buildString {
                append(ticket.aiDiagnosis?.takeIf { it.isNotBlank() } ?: ticket.descriptionText)
                if (!ticket.obdCodes.isNullOrBlank()) {
                    append(" • أكواد OBD: ${ticket.obdCodes}")
                }
            }
        )
    }
    var requestedIds by remember { mutableStateOf(setOf<String>()) }

    // Combine cloud-synced listings (if present), active merchant store inventory, and registered partner stores
    val allListings = remember(cloudListings, catalogItems, merchantProfile) {
        val activeStoreName = merchantProfile.storeName.ifBlank { "مركز النيل لقطع الغيار" }
        val activeOwnerName = merchantProfile.fullName.ifBlank { "التاجر المعتمد" }
        val fromActiveStore = catalogItems.filter { it.stockQty > 0 }.map { item ->
            RegisteredMerchantListing(
                id = "live_${item.id}",
                storeName = activeStoreName,
                ownerName = activeOwnerName,
                district = merchantProfile.district.ifBlank { "مدينة نصر" },
                distanceLabel = "0.9 كم",
                rating = 4.9,
                hasVatInvoice = merchantProfile.vatEnabled && merchantProfile.taxNumber.isNotBlank(),
                partName = item.name,
                oemCode = item.oemCode,
                compatibleCars = item.compatibleCars,
                condition = item.condition,
                priceEgp = item.priceEgp,
                stockQty = item.stockQty
            )
        }
        val partnerListings = listOf(
            RegisteredMerchantListing(
                id = "p_noor_1",
                storeName = "مركز النور لقطع الغيار",
                ownerName = "م. كريم عبد الله",
                district = "مصر الجديدة",
                distanceLabel = "1.6 كم",
                rating = 4.8,
                hasVatInvoice = true,
                partName = "طقم تيل فرامل أمامي أصلي",
                oemCode = "04465-02400",
                compatibleCars = "تويوتا، هيونداي، كيا",
                condition = "جديد",
                priceEgp = 640,
                stockQty = 11
            ),
            RegisteredMerchantListing(
                id = "p_fath_1",
                storeName = "الفتح أوتو بارتس",
                ownerName = "أ. طارق فتحي",
                district = "التجمع الخامس",
                distanceLabel = "2.4 كم",
                rating = 4.9,
                hasVatInvoice = true,
                partName = "بطارية 70 أمبير جافة بضمان سنة",
                oemCode = "BAT-70PRO",
                compatibleCars = "جميع السيارات الملاكي",
                condition = "جديد",
                priceEgp = 2390,
                stockQty = 7
            ),
            RegisteredMerchantListing(
                id = "p_shobra_1",
                storeName = "أولاد حسن لقطع الغيار",
                ownerName = "الحاج حسن إبراهيم",
                district = "شبرا / وسط البلد",
                distanceLabel = "3.1 كم",
                rating = 4.7,
                hasVatInvoice = false,
                partName = "مارش ودينامو استيراد ياباني وكوري",
                oemCode = "ST-IMP-2026",
                compatibleCars = "بروتون، لانوس، كيا، هيونداي",
                condition = "استيراد",
                priceEgp = 1350,
                stockQty = 4
            ),
            RegisteredMerchantListing(
                id = "p_tawfik_1",
                storeName = "التوفيقية ستور المعتمد",
                ownerName = "أ. سامي توفيق",
                district = "التوفيقية",
                distanceLabel = "3.8 كم",
                rating = 4.9,
                hasVatInvoice = true,
                partName = "مروحة تبريد ريداتير + ثرموستات",
                oemCode = "25380-F2000",
                compatibleCars = "هيونداي إلنترا، كيا سيراتو، إم جي",
                condition = "جديد",
                priceEgp = 1480,
                stockQty = 6
            )
        )
        if (cloudListings.isNotEmpty()) {
            (cloudListings + fromActiveStore).distinctBy { it.id }
        } else {
            fromActiveStore + partnerListings
        }
    }

    val filteredListings = remember(allListings, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) allListings
        else allListings.filter {
            it.partName.contains(q, true) ||
                it.compatibleCars.contains(q, true) ||
                it.oemCode.contains(q, true) ||
                it.storeName.contains(q, true)
        }
    }

    val externalSearchFullQuery = remember(searchQuery, ticket.vehicleLabel, ticket.district) {
        "محل قطع غيار سيارات ${searchQuery.trim()} ${ticket.vehicleLabel} ${ticket.district}".trim()
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .testTag("spare_parts_lookup_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Obsidian Top Header
            Surface(
                color = MonoBlack,
                shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(NagdaGradients.ObsidianGoldCard)
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("parts_lookup_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "رجوع",
                                tint = MonoWhite
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "طلب قطع غيار ومطابقة التجار",
                                style = MaterialTheme.typography.titleMedium,
                                color = MonoWhite,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "${ticket.vehicleLabel} • ${ticket.district}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PremiumGoldBright
                            )
                        }
                    }

                    // Diagnosis Recommendation Banner
                    Surface(
                        color = MonoWhite.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, PremiumGold.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = PremiumGoldBright, modifier = Modifier.size(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "تقرير التشخيص المرفق (${ticket.faultCategory})",
                                    color = PremiumGoldBright,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = ticket.aiDiagnosis?.takeIf { it.isNotBlank() } ?: ticket.descriptionText,
                                    color = MonoWhite.copy(alpha = 0.9f),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2
                                )
                            }
                        }
                    }

                    // Mode Tabs
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            0 to "تجار التطبيق (${filteredListings.size})",
                            1 to "بحث خارج التطبيق"
                        ).forEach { (idx, label) ->
                            val selected = activeTab == idx
                            Surface(
                                color = if (selected) PremiumGold else MonoWhite.copy(alpha = 0.1f),
                                shape = RoundedCornerShape(50.dp),
                                onClick = { activeTab = idx },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("parts_tab_$idx")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        color = if (selected) MonoBlack else MonoWhite,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("القطعة المطلوبة أو موديل السيارة (عربي / English)") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        keyboardOptions = BilingualInput.textOptions(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("parts_search_input")
                    )
                }

                // Quick tags from car/fault
                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(recommendedPartDefault, "بطارية", "تيل فرامل", "طلمبة بنزين", "مارش", "مروحة", "فلتر زيت")
                            .distinct()
                            .forEach { tag ->
                                FilterChip(
                                    selected = searchQuery.equals(tag, ignoreCase = true),
                                    onClick = { searchQuery = tag },
                                    label = { Text(tag, fontWeight = FontWeight.Bold) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MonoBlack,
                                        selectedLabelColor = PremiumGoldBright
                                    )
                                )
                            }
                    }
                }

                if (activeTab == 0) {
                    val shown = if (filteredListings.isNotEmpty()) filteredListings else allListings
                    if (filteredListings.isEmpty()) {
                        item {
                            Surface(
                                color = PremiumGoldSoft,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, PremiumGoldBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "لم نجد مطابقة حرفية لـ «$searchQuery». يمكنك اختيار أحد التجار أدناه أو استخدام تبويب «بحث خارج التطبيق».",
                                    color = PremiumGoldDark,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }

                    items(shown, key = { it.id }) { listing ->
                        val isRequested = listing.id in requestedIds
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, if (isRequested) RouteEmerald else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("merchant_listing_${listing.id}")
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
                                                .background(MonoBlack),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Storefront, contentDescription = null, tint = PremiumGoldBright, modifier = Modifier.size(20.dp))
                                        }
                                        Column {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(listing.storeName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                                Icon(Icons.Rounded.Verified, contentDescription = null, tint = RouteEmerald, modifier = Modifier.size(14.dp))
                                            }
                                            Text(
                                                text = "${listing.district} • ${listing.distanceLabel} • ★ ${listing.rating}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${listing.priceEgp} ج.م",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = RouteEmeraldDark
                                    )
                                }

                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(listing.partName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "${listing.compatibleCars} • ${listing.oemCode} • ${listing.condition} • متوفر ${listing.stockQty}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (listing.hasVatInvoice) {
                                        Surface(color = PremiumGoldSoft, shape = RoundedCornerShape(50.dp)) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = PremiumGoldDark, modifier = Modifier.size(13.dp))
                                                Text("فاتورة ضريبية 14%", color = PremiumGoldDark, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                    Surface(color = RouteEmeraldSoft, shape = RoundedCornerShape(50.dp)) {
                                        Text("توصيل سكوتر سريع", color = RouteEmeraldDark, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            val mId = listing.merchantId
                                            val pId = listing.productId
                                            if (onCreateAtomicOrder != null && !mId.isNullOrBlank() && !pId.isNullOrBlank()) {
                                                onCreateAtomicOrder(mId, pId, 1, ticket.id) { res ->
                                                    res.onSuccess {
                                                        requestedIds = requestedIds + listing.id
                                                    }
                                                }
                                            } else {
                                                requestedIds = requestedIds + listing.id
                                                onNotify("تم تسجيل طلب معاينة محلية لـ «${listing.partName}» لدى ${listing.storeName} (بدون خصم سحابي).")
                                            }
                                        },
                                        enabled = !isRequested,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isRequested) RouteEmerald else MonoBlack,
                                            contentColor = MonoWhite
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Icon(
                                            if (isRequested) Icons.Rounded.CheckCircle else Icons.Rounded.Inventory2,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (isRequested) "تم الطلب ✓" else "طلب من التاجر", fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { onSendToScooter(listing.storeName, listing.partName) },
                                        border = BorderStroke(1.dp, RouteEmerald),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Rounded.TwoWheeler, contentDescription = null, tint = RouteEmeraldDark, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("مندوب", color = RouteEmeraldDark, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // External Merchant Search based on Diagnosis Report + Vehicle Model
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.2.dp, PremiumGoldBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Public, contentDescription = null, tint = PremiumGoldDark)
                                    Text(
                                        text = "البحث الذكي عن تاجر خارج التطبيق",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                Text(
                                    text = "نُنشئ تلقائياً عبارة البحث وتقرير الاحتياج بناءً على التشخيص، توصيات الفني، القطعة المطلوبة، ونوع السيارة.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Rounded.DirectionsCar, contentDescription = null, tint = MonoBlack, modifier = Modifier.size(16.dp))
                                            Text("السيارة: ${ticket.vehicleLabel}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = RouteEmeraldDark, modifier = Modifier.size(16.dp))
                                            Text("المنطقة: ${ticket.district}", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = externalNote,
                                    onValueChange = { externalNote = it },
                                    label = { Text("توصيات الفني وملخص التشخيص (عربي / English)") },
                                    minLines = 3,
                                    keyboardOptions = BilingualInput.textOptions(),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Button(
                                    onClick = {
                                        openExternalMapsSearch(context, externalSearchFullQuery, onNotify)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = RouteEmerald, contentColor = MonoWhite),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("external_search_maps_button")
                                ) {
                                    Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("بحث على خرائط جوجل عن أقرب تاجر", fontWeight = FontWeight.ExtraBold)
                                }

                                Button(
                                    onClick = {
                                        openExternalWebSearch(context, externalSearchFullQuery, onNotify)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MonoBlack, contentColor = MonoWhite),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("external_search_web_button")
                                ) {
                                    Icon(Icons.Rounded.Search, contentDescription = null, tint = PremiumGoldBright, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("بحث في الويب بالقطعة ونوع السيارة", fontWeight = FontWeight.ExtraBold)
                                }

                                OutlinedButton(
                                    onClick = {
                                        shareExternalPartRequest(
                                            context = context,
                                            partName = searchQuery.trim().ifBlank { recommendedPartDefault },
                                            vehicleLabel = ticket.vehicleLabel,
                                            district = ticket.district,
                                            diagnosisReport = externalNote
                                        )
                                    },
                                    border = BorderStroke(1.2.dp, PremiumGold),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("external_share_rfq_button")
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, tint = PremiumGoldDark, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("مشاركة تقرير القطعة لتاجر خارجي (واتساب)", color = PremiumGoldDark, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun openExternalMapsSearch(context: Context, query: String, onNotify: (String) -> Unit) {
    try {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=$encoded"))
        context.startActivity(intent)
    } catch (_: Exception) {
        onNotify("تعذر فتح تطبيق الخرائط على هذا الجهاز.")
    }
}

private fun openExternalWebSearch(context: Context, query: String, onNotify: (String) -> Unit) {
    try {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encoded"))
        context.startActivity(intent)
    } catch (_: Exception) {
        onNotify("تعذر فتح المتصفح على هذا الجهاز.")
    }
}

private fun shareExternalPartRequest(
    context: Context,
    partName: String,
    vehicleLabel: String,
    district: String,
    diagnosisReport: String
) {
    val msg = buildString {
        appendLine("🔧 طلب تسعير قطعة غيار — عبر فني نجدة مصر")
        appendLine("القطعة المطلوبة: $partName")
        appendLine("نوع وموديل السيارة: $vehicleLabel")
        appendLine("المنطقة: $district")
        appendLine("ملخص التشخيص وتوصية الفني:")
        appendLine(diagnosisReport.trim())
        appendLine("يرجى تأكيد التوفر والسعر (شامل فاتورة ضريبية إن وُجدت).")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "طلب قطعة غيار: $partName — $vehicleLabel")
        putExtra(Intent.EXTRA_TEXT, msg)
    }
    context.startActivity(Intent.createChooser(intent, "مشاركة طلب القطعة مع تاجر خارجي"))
}
