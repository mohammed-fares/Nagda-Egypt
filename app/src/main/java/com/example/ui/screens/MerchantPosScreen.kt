package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.PartBroadcastRequest
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoWhite

private fun formatMoney(egp: Int, currencyCode: String): String {
    return if (currencyCode == "USD") {
        val usd = (egp / 49.0)
        "$${"%.0f".format(usd)}"
    } else {
        "$egp ج.م"
    }
}

@Composable
fun MerchantPosScreen(
    currencyCode: String,
    isEnglish: Boolean,
    onToggleCurrency: () -> Unit,
    onNotify: (String) -> Unit
) {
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

    var quoteTarget by remember { mutableStateOf<PartBroadcastRequest?>(null) }
    val pendingRequests = requests.filter { it.status == "PENDING" }
    val answeredRequests = requests.filter { it.status != "PENDING" }
    val dailySalesEgp = 12450 + answeredRequests.filter { it.status == "QUOTED" }.sumOf { it.quotedPriceEgp ?: 0 }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // High-Contrast Monochrome Sales Header (Blueprint v5.0 Page 5)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MonoBlack),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (isEnglish) "Merchant POS • Live Feed" else "منظومة قطع الغيار — لوحة التاجر",
                                style = MaterialTheme.typography.titleMedium,
                                color = MonoWhite,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isEnglish) "Instant broadcast receiver (< 3s response)" else "جهاز استقبال لحظي لطلبات الورش القريبة",
                                style = MaterialTheme.typography.bodySmall,
                                color = MonoWhite.copy(alpha = 0.72f)
                            )
                        }
                        Surface(
                            color = MonoWhite.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(50.dp),
                            onClick = onToggleCurrency
                        ) {
                            Text(
                                text = if (currencyCode == "USD") "USD / ج.م" else "ج.م / USD",
                                style = MaterialTheme.typography.labelSmall,
                                color = MonoWhite,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = MonoWhite.copy(alpha = 0.14f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = if (isEnglish) "Today's Sales" else "مبيعات اليوم",
                                style = MaterialTheme.typography.labelSmall,
                                color = MonoWhite.copy(alpha = 0.68f)
                            )
                            Text(
                                text = formatMoney(dailySalesEgp, currencyCode),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MonoWhite,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (isEnglish) "Avg Response" else "سرعة الاستجابة",
                                style = MaterialTheme.typography.labelSmall,
                                color = MonoWhite.copy(alpha = 0.68f)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Speed,
                                    contentDescription = null,
                                    tint = MonoWhite,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isEnglish) "2.4 sec" else "2.4 ثانية",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MonoWhite,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Critical Lock-Screen Alert Preview Banner (Blueprint v5.0 Page 5)
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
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
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isEnglish) "Critical Lock-Screen Alert Ready" else "نظام التنبيه الحرج فوق شاشة القفل مفعّل",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Vibration,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (isEnglish) "Pulse vibration [0,600,200,600,200,800]" else "اهتزاز نبضي + رنين مستمر للطلبات العاجلة",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Incoming Pending Request Cards
        item {
            Text(
                text = if (isEnglish) "Incoming Broadcasts (${pendingRequests.size})" else "الطلبات الواردة قيد الانتظار (${pendingRequests.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (pendingRequests.isEmpty()) {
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
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = if (isEnglish) "All incoming requests answered" else "تم الرد على جميع الطلبات الواردة",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isEnglish) "You are ranked high for fast responses." else "سرعة استجابتك ترفع ترتيب متجرك في البحث.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(pendingRequests, key = { it.id }) { req ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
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
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(50.dp)
                            ) {
                                Text(
                                    text = if (isEnglish) "URGENT • ${req.requestedMinutesAgo}m ago" else "عاجل • منذ ${req.requestedMinutesAgo} دقيقة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = "${req.distanceMeters} م",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Inventory2,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Column {
                                Text(
                                    text = req.partName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "${req.carModel} • ${req.oemCode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Text(
                            text = req.workshopName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Exact 2-Button Ultra-Fast POS Response (Blueprint v5.0 Page 5)
                        Button(
                            onClick = { quoteTarget = req },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("merchant_available_${req.id}")
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isEnglish) "Available + Enter Price & Condition" else "متوفر + إدخال السعر والحالة",
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                val idx = requests.indexOfFirst { it.id == req.id }
                                if (idx >= 0) {
                                    requests[idx] = req.copy(status = "UNAVAILABLE")
                                }
                                onNotify(
                                    if (isEnglish) "Marked unavailable instantly."
                                    else "تم تسجيل القطعة غير متوفرة وإبلاغ الصنايعي فوراً."
                                )
                            },
                            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("merchant_unavailable_${req.id}")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isEnglish) "Not Available (Out of Stock)" else "غير متوفر (ليس بالمخزن)",
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Smart QR Sticker Traffic Note
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isEnglish) {
                            "Public QR sticker scans bring direct street orders straight into your feed."
                        } else {
                            "مسح الاستيكر الذكي على السيارات في الشارع يجلب طلبات إضافية مباشرة لمتجرك."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Answered History
        if (answeredRequests.isNotEmpty()) {
            item {
                Text(
                    text = if (isEnglish) "Recent Responses" else "الردود الأخيرة",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(answeredRequests, key = { it.id }) { req ->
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
                            Text(req.partName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(req.workshopName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (req.status == "QUOTED") {
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(50.dp)
                            ) {
                                Text(
                                    text = "${formatMoney(req.quotedPriceEgp ?: 0, currencyCode)} • ${req.quotedCondition}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        } else {
                            Text(
                                text = if (isEnglish) "Unavailable" else "غير متوفر",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (quoteTarget != null) {
        val target = quoteTarget!!
        var priceText by remember { mutableStateOf("850") }
        var condition by remember { mutableStateOf(if (isEnglish) "OEM Original" else "أصلي") }
        AlertDialog(
            onDismissRequest = { quoteTarget = null },
            title = {
                Text(
                    text = if (isEnglish) "Send Price Quote" else "إرسال تسعيرة للقطعة",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${target.partName} — ${target.carModel}", style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it.filter(Char::isDigit) },
                        label = { Text(if (isEnglish) "Price (EGP)" else "السعر بالجنيه المصري (EGP)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("merchant_quote_price_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            if (isEnglish) "OEM Original" else "أصلي",
                            if (isEnglish) "Imported Used" else "استيراد"
                        ).forEach { opt ->
                            FilterChip(
                                selected = condition == opt,
                                onClick = { condition = opt },
                                label = { Text(opt) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val price = priceText.toIntOrNull() ?: 850
                        val idx = requests.indexOfFirst { it.id == target.id }
                        if (idx >= 0) {
                            requests[idx] = target.copy(
                                status = "QUOTED",
                                quotedPriceEgp = price,
                                quotedCondition = condition
                            )
                        }
                        quoteTarget = null
                        onNotify(
                            if (isEnglish) "Quote sent: ${formatMoney(price, currencyCode)} ($condition)"
                            else "تم إرسال عرضك (${formatMoney(price, currencyCode)} - $condition) للورشة فوراً."
                        )
                    },
                    modifier = Modifier.testTag("merchant_send_quote_button")
                ) {
                    Text(if (isEnglish) "Send Quote" else "إرسال العرض")
                }
            },
            dismissButton = {
                TextButton(onClick = { quoteTarget = null }) {
                    Text(if (isEnglish) "Cancel" else "إلغاء")
                }
            }
        )
    }
}
