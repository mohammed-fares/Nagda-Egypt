package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.BilingualInput
import com.example.core.InvoiceLineItem
import com.example.data.AiCatalogStore
import com.example.data.AppEdition
import com.example.data.ExtendedProfileStore
import com.example.data.MerchantCatalogItem
import com.example.data.MerchantOrderDoc
import com.example.data.MerchantProductDoc
import com.example.data.PartBroadcastRequest
import com.example.ui.components.MerchantAiVaultTabContent
import com.example.ui.components.MerchantPosTabContent
import com.example.ui.components.MerchantWalletTabContent
import com.example.ui.components.VatInvoicePreviewDialog
import com.example.ui.components.formatMerchantMoney
import com.example.ui.theme.EmergencyRed
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoWhite
import com.example.ui.theme.PremiumGold
import com.example.ui.theme.PremiumGoldDark
import com.example.ui.theme.PremiumGoldSoft
import com.example.ui.theme.RouteEmerald
import com.example.ui.theme.RouteEmeraldDark
import com.example.ui.theme.RouteEmeraldSoft

@Composable
fun MerchantPosScreen(
    currencyCode: String,
    isEnglish: Boolean,
    onToggleCurrency: () -> Unit,
    onNotify: (String) -> Unit,
    isGuestMode: Boolean = true,
    merchantUid: String? = null,
    cloudProducts: List<MerchantProductDoc> = emptyList(),
    cloudOrders: List<MerchantOrderDoc> = emptyList(),
    onSyncProduct: ((MerchantCatalogItem) -> Unit)? = null,
    onUpdateOrderStatus: ((merchantId: String, orderId: String, nextStatus: String) -> Unit)? = null
) {
    val context = LocalContext.current
    val catalogStore = remember(context) { AiCatalogStore(context) }
    val merchantBalance by catalogStore.merchantBalanceEgp.collectAsStateWithLifecycle()
    var activeTab by remember { mutableIntStateOf(0) } // 0=الطلبات, 1=POS, 2=المخزن الذكي AI, 3=محفظتي
    var orderFilter by remember { mutableStateOf("PENDING") } // PENDING / QUOTED / COMPLETED
    var invoicedOrderIds by remember { mutableStateOf(setOf<String>()) }
    var invoiceTargetOrder by remember { mutableStateOf<PartBroadcastRequest?>(null) }

    val merchantExt = remember(context, activeTab, invoiceTargetOrder) {
        ExtendedProfileStore(context).load(
            edition = AppEdition.MERCHANT,
            fallbackName = "مركز النيل لقطع الغيار",
            fallbackContact = "",
            fallbackDistrict = "مدينة نصر"
        )
    }

    val requests = remember {
        mutableStateListOf(
            PartBroadcastRequest(
                id = "req_101",
                partName = if (isEnglish) "Front Brake Pads" else "تيل فرامل أمامي",
                oemCode = "OEM: 04465-02400",
                carModel = "تويوتا كورولا 2021",
                workshopName = "ورشة الأسطى أحمد — شبرا",
                distanceMeters = 800,
                requestedMinutesAgo = 1
            ),
            PartBroadcastRequest(
                id = "req_102",
                partName = if (isEnglish) "Radiator Cooling Fan" else "مروحة تبريد الريداتير",
                oemCode = "OEM: 25380-F2000",
                carModel = "هيونداي إلنترا CN7 2022",
                workshopName = "مركز النصر للصيانة — مدينة نصر",
                distanceMeters = 1450,
                requestedMinutesAgo = 3
            ),
            PartBroadcastRequest(
                id = "req_103",
                partName = if (isEnglish) "Ignition Coil Set" else "طقم مباين إشعال",
                oemCode = "OEM: 27301-2B010",
                carModel = "كيا سيراتو 2019",
                workshopName = "ورشة المعادي السريعة",
                distanceMeters = 2100,
                requestedMinutesAgo = 5
            )
        )
    }
    val inlinePrices = remember { mutableStateMapOf("req_101" to "650", "req_102" to "1450", "req_103" to "1150") }
    val inlineConditions = remember { mutableStateMapOf("req_101" to "جديد", "req_102" to "جديد", "req_103" to "استيراد") }

    val pendingCount = if (!isGuestMode) {
        cloudOrders.count { it.status == "PENDING" }
    } else {
        requests.count { it.status == "PENDING" }
    }
    val deliveringCount = if (!isGuestMode) {
        cloudOrders.count { it.status == "ACCEPTED" || it.status == "READY" || it.status == "DISPATCHED" }
    } else {
        requests.count { it.status == "QUOTED" }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Persistent Store Header matching Image 5
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            modifier = Modifier.size(44.dp).clip(CircleShape).background(MonoBlack),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Storefront, contentDescription = null, tint = PremiumGold, modifier = Modifier.size(22.dp))
                        }
                        Column {
                            Text(
                                text = merchantExt.storeName.ifBlank { "مركز النيل لقطع الغيار" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(color = RouteEmeraldSoft, shape = RoundedCornerShape(50.dp)) {
                                    Text(
                                        text = "● متصل للطلبات",
                                        color = RouteEmeraldDark,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(50.dp),
                                    onClick = onToggleCurrency
                                ) {
                                    Text(
                                        text = currencyCode,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        color = PremiumGoldSoft,
                        shape = RoundedCornerShape(50.dp),
                        border = BorderStroke(1.dp, PremiumGold.copy(alpha = 0.6f)),
                        onClick = { activeTab = 3 }
                    ) {
                        Text(
                            text = formatMerchantMoney(merchantBalance, currencyCode),
                            color = MonoBlack,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }

                // 4 Sub-Tabs: الطلبات | نقطة البيع POS | المخزن الذكي AI | محفظتي
                val tabs = listOf(
                    Triple(0, "الطلبات ($pendingCount)", Icons.Rounded.LocalShipping),
                    Triple(1, "نقطة البيع POS", Icons.Rounded.PointOfSale),
                    Triple(2, "المخزن الذكي AI", Icons.Rounded.SmartToy),
                    Triple(3, "محفظتي وحسابي", Icons.Rounded.AccountBalanceWallet)
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tabs.forEach { (idx, label, icon) ->
                        val selected = activeTab == idx
                        FilterChip(
                            selected = selected,
                            onClick = { activeTab = idx },
                            leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(label, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MonoBlack,
                                selectedLabelColor = MonoWhite,
                                selectedLeadingIconColor = PremiumGold
                            ),
                            modifier = Modifier.testTag("merchant_tab_$idx")
                        )
                    }
                }
            }
        }

        when (activeTab) {
            1 -> MerchantPosTabContent(
                catalogStore = catalogStore,
                currencyCode = currencyCode,
                isEnglish = isEnglish,
                onNotify = onNotify
            )
            2 -> MerchantAiVaultTabContent(
                catalogStore = catalogStore,
                currencyCode = currencyCode,
                onNotify = onNotify
            )
            3 -> MerchantWalletTabContent(
                catalogStore = catalogStore,
                currencyCode = currencyCode,
                onNotify = onNotify
            )
            else -> {
                if (!isGuestMode) {
                    val shownCloud = when (orderFilter) {
                        "PENDING" -> cloudOrders.filter { it.status == "PENDING" }
                        "QUOTED" -> cloudOrders.filter { it.status == "ACCEPTED" || it.status == "READY" || it.status == "DISPATCHED" }
                        else -> cloudOrders.filter { it.status == "COMPLETED" || it.status == "UNAVAILABLE" || it.status == "CANCELLED" }
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().testTag("merchant_cloud_orders_list"),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Surface(
                                color = RouteEmeraldSoft,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "وضع المزامنة السحابية الحقيقية • ${cloudProducts.size} منتج متزامن • ${cloudOrders.size} طلب فعلي",
                                    color = RouteEmeraldDark,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                        item {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = orderFilter == "PENDING",
                                    onClick = { orderFilter = "PENDING" },
                                    label = { Text("طلبات جديدة ($pendingCount)", fontWeight = FontWeight.Bold) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MonoBlack,
                                        selectedLabelColor = PremiumGold
                                    )
                                )
                                FilterChip(
                                    selected = orderFilter == "QUOTED",
                                    onClick = { orderFilter = "QUOTED" },
                                    label = { Text("قيد التجهيز ($deliveringCount)", fontWeight = FontWeight.Bold) }
                                )
                                FilterChip(
                                    selected = orderFilter == "COMPLETED",
                                    onClick = { orderFilter = "COMPLETED" },
                                    label = { Text("مكتملة / ملغاة", fontWeight = FontWeight.Bold) }
                                )
                            }
                        }
                        if (shownCloud.isEmpty()) {
                            item {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(24.dp).fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = RouteEmerald, modifier = Modifier.size(34.dp))
                                        Text("لا توجد طلبات سحابية في هذا القسم حالياً", fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "عند إرسال فني أو عميل لطلب شراء قطعة غيار من متجرك سيظهر هنا فوراً من قاعدة البيانات المركزية.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            items(shownCloud, key = { it.id }) { ord ->
                                val oId = ord.id
                                val mId = ord.merchantId.ifBlank { merchantUid.orEmpty() }
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    shape = RoundedCornerShape(20.dp),
                                    border = BorderStroke(1.5.dp, if (ord.status == "PENDING") PremiumGold else MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth().testTag("cloud_order_card_$oId")
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("طلب #$oId", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleSmall)
                                            Surface(
                                                color = if (ord.status == "PENDING") PremiumGoldSoft else RouteEmeraldSoft,
                                                shape = RoundedCornerShape(50.dp)
                                            ) {
                                                Text(
                                                    text = ord.status,
                                                    color = if (ord.status == "PENDING") PremiumGoldDark else RouteEmeraldDark,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        Text(ord.partName.ifBlank { "قطعة غيار" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "الكمية: ${ord.qty} • الإجمالي: ${formatMerchantMoney(ord.totalEgp.toInt(), currencyCode)}" +
                                                if (!ord.relatedTicketId.isNullOrBlank()) " • مرتبط بالبلاغ #${ord.relatedTicketId}" else "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (mId.isNotBlank() && onUpdateOrderStatus != null) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                when (ord.status) {
                                                    "PENDING" -> {
                                                        Button(
                                                            onClick = { onUpdateOrderStatus(mId, oId, "ACCEPTED") },
                                                            colors = ButtonDefaults.buttonColors(
                                                                containerColor = MaterialTheme.colorScheme.primary,
                                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                                            ),
                                                            modifier = Modifier.weight(1f).height(48.dp)
                                                        ) { Text("قبول وتجهيز") }
                                                        OutlinedButton(
                                                            onClick = { onUpdateOrderStatus(mId, oId, "UNAVAILABLE") },
                                                            modifier = Modifier.weight(1f).height(48.dp)
                                                        ) { Text("غير متوفر", color = EmergencyRed) }
                                                    }
                                                    "ACCEPTED" -> {
                                                        Button(
                                                            onClick = { onUpdateOrderStatus(mId, oId, "READY") },
                                                            colors = ButtonDefaults.buttonColors(containerColor = RouteEmerald, contentColor = MonoWhite),
                                                            modifier = Modifier.weight(1f).height(48.dp)
                                                        ) { Text("جاهز للتسليم") }
                                                    }
                                                    "READY" -> {
                                                        Button(
                                                            onClick = { onUpdateOrderStatus(mId, oId, "DISPATCHED") },
                                                            colors = ButtonDefaults.buttonColors(containerColor = RouteEmerald, contentColor = MonoWhite),
                                                            modifier = Modifier.weight(1f).height(48.dp)
                                                        ) { Text("تم التسليم للمندوب") }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                val shown = when (orderFilter) {
                    "PENDING" -> requests.filter { it.status == "PENDING" }
                    "QUOTED" -> requests.filter { it.status == "QUOTED" }
                    else -> requests.filter { it.status == "COMPLETED" || it.status == "UNAVAILABLE" }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Surface(
                            color = PremiumGoldSoft,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, PremiumGold.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "وضع المعاينة المحلية (زائر) — اربط حساب Google لعرض طلبات Firestore الفعلية.",
                                color = PremiumGoldDark,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = orderFilter == "PENDING",
                                onClick = { orderFilter = "PENDING" },
                                label = { Text("طلبات تسعير عاجلة ($pendingCount)", fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MonoBlack,
                                    selectedLabelColor = PremiumGold
                                )
                            )
                            FilterChip(
                                selected = orderFilter == "QUOTED",
                                onClick = { orderFilter = "QUOTED" },
                                label = { Text("قيد التوصيل ($deliveringCount)", fontWeight = FontWeight.Bold) }
                            )
                            FilterChip(
                                selected = orderFilter == "COMPLETED",
                                onClick = { orderFilter = "COMPLETED" },
                                label = { Text("مكتملة / مؤرشفة", fontWeight = FontWeight.Bold) }
                            )
                        }
                    }

                    if (shown.isEmpty()) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp).fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = RouteEmerald, modifier = Modifier.size(34.dp))
                                    Text("لا توجد طلبات في هذا القسم حالياً", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        items(shown, key = { it.id }) { req ->
                            val curPrice = inlinePrices[req.id] ?: "650"
                            val curCondition = inlineConditions[req.id] ?: "جديد"
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.5.dp, if (req.status == "PENDING") PremiumGold else MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = if (req.status == "PENDING") PremiumGoldSoft else RouteEmeraldSoft,
                                            shape = RoundedCornerShape(50.dp)
                                        ) {
                                            Text(
                                                text = if (req.status == "PENDING") "⚡ عاجل • منذ ${req.requestedMinutesAgo} دق" else if (req.status == "QUOTED") "تم إرسال العرض ✓" else "مغلق",
                                                color = if (req.status == "PENDING") PremiumGoldDark else RouteEmeraldDark,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                        Text("${req.distanceMeters} م", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = MonoBlack)
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(req.partName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                            Text("${req.carModel} • ${req.oemCode}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(req.workshopName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }

                                    if (req.status == "PENDING") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            listOf("جديد", "استيراد").forEach { cond ->
                                                FilterChip(
                                                    selected = curCondition == cond,
                                                    onClick = { inlineConditions[req.id] = cond },
                                                    label = { Text(cond, fontWeight = FontWeight.Bold) },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = MonoBlack,
                                                        selectedLabelColor = PremiumGold
                                                    )
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            OutlinedTextField(
                                                value = curPrice,
                                                onValueChange = { inlinePrices[req.id] = BilingualInput.filterDigits(it, 6) },
                                                label = { Text("السعر (ج.م)") },
                                                singleLine = true,
                                                keyboardOptions = BilingualInput.numberOptions(),
                                                modifier = Modifier.width(120.dp).testTag("inline_price_${req.id}")
                                            )
                                            Button(
                                                onClick = {
                                                    val p = curPrice.toIntOrNull() ?: 650
                                                    val idx = requests.indexOfFirst { it.id == req.id }
                                                    if (idx >= 0) {
                                                        requests[idx] = req.copy(status = "QUOTED", quotedPriceEgp = p, quotedCondition = curCondition)
                                                    }
                                                    catalogStore.addSaleRevenue((p * 0.1).toInt().coerceAtLeast(35))
                                                    onNotify("تم إرسال عرض السعر (${formatMerchantMoney(p, currencyCode)} - $curCondition) للورشة فوراً ✓")
                                                },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.primary,
                                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                                ),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f).height(52.dp).testTag("merchant_available_${req.id}")
                                            ) {
                                                Text("إرسال عرض السعر", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                                Spacer(Modifier.width(4.dp))
                                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val idx = requests.indexOfFirst { it.id == req.id }
                                                if (idx >= 0) requests[idx] = req.copy(status = "UNAVAILABLE")
                                                onNotify("تم تسجيل القطعة غير متوفرة وإبلاغ الورشة.")
                                            },
                                            border = BorderStroke(1.dp, EmergencyRed.copy(alpha = 0.5f)),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("merchant_unavailable_${req.id}")
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = null, tint = EmergencyRed, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("غير متوفر بالمخزن", color = EmergencyRed, fontWeight = FontWeight.Bold)
                                        }
                                    } else if (req.status == "QUOTED") {
                                        val isInvoiced = req.id in invoicedOrderIds
                                        Surface(
                                            color = RouteEmeraldSoft,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "عرضك المرسل: ${formatMerchantMoney(req.quotedPriceEgp ?: 0, currencyCode)} • ${req.quotedCondition} — جاري التوصيل للورشة",
                                                color = RouteEmeraldDark,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                        if (isInvoiced) {
                                            Surface(
                                                color = RouteEmeraldSoft,
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, RouteEmerald),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = RouteEmeraldDark, modifier = Modifier.size(16.dp))
                                                    Text(
                                                        text = "تم إرفاق الفاتورة بالقطعة ✓",
                                                        color = RouteEmeraldDark,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.ExtraBold
                                                    )
                                                }
                                            }
                                        }
                                        Button(
                                            onClick = { invoiceTargetOrder = req },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (isInvoiced) MonoBlack else PremiumGold,
                                                contentColor = if (isInvoiced) PremiumGold else MonoBlack
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("merchant_issue_invoice_${req.id}")
                                        ) {
                                            Icon(
                                                imageVector = if (isInvoiced) Icons.Rounded.Print else Icons.Rounded.ReceiptLong,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = if (isInvoiced) "إعادة طباعة الفاتورة الضريبية" else "إصدار وطباعة فاتورة ضريبية (لإرفاقها بالقطعة)",
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }

    invoiceTargetOrder?.let { order ->
        VatInvoicePreviewDialog(
            storeName = merchantExt.storeName.ifBlank { "مركز النيل لقطع الغيار" },
            merchantName = merchantExt.fullName.ifBlank { "التاجر المعتمد" },
            commercialReg = merchantExt.commercialReg,
            taxNumber = merchantExt.taxNumber,
            customerLabel = "${order.workshopName} — ${order.carModel}",
            lines = listOf(
                InvoiceLineItem(
                    name = order.partName,
                    oemCode = order.oemCode,
                    qty = 1,
                    unitPriceEgp = order.quotedPriceEgp ?: 0
                )
            ),
            defaultIncludeVat = merchantExt.vatEnabled,
            currencyCode = currencyCode,
            confirmButtonLabel = "تأكيد إرفاق الفاتورة بالقطعة",
            onDismiss = { invoiceTargetOrder = null },
            onConfirm = { invoice ->
                invoicedOrderIds = invoicedOrderIds + order.id
                invoiceTargetOrder = null
                onNotify("تم اعتماد الفاتورة ${invoice.invoiceNumber} وإرفاقها بقطعة الغيار قبل خروجها ✓")
            },
            onNotify = onNotify
        )
    }
}
