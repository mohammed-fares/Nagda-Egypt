package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.BilingualInput
import com.example.data.SosRequest
import com.example.data.SosStatus
import com.example.ui.theme.EmergencyRed
import com.example.ui.theme.EmergencyRedSoft
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoCharcoal
import com.example.ui.theme.MonoWhite
import com.example.ui.theme.PremiumGold
import com.example.ui.theme.PremiumGoldSoft
import com.example.ui.theme.RouteEmerald
import com.example.ui.theme.RouteEmeraldSoft
import com.example.ui.theme.WhatsAppGreen

private val MapBlue = Color(0xFF1D6CE0)

@Composable
fun TechnicianAcceptedSosManagementScreen(
    ticket: SosRequest,
    chatCount: Int,
    onScanCustomerQr: () -> Unit,
    onManualOtp: () -> Unit,
    onCompleteJob: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenMap: () -> Unit,
    onLaunchScooter: () -> Unit,
    onPartsRunner: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val isArrived = ticket.statusEnum == SosStatus.ARRIVED
    var laborAmountText by remember { mutableStateOf("350") }
    val laborAmount = laborAmountText.toLongOrNull() ?: 350L
    val deposit = ticket.dispatchFeeEgp
    val totalAmount = deposit + laborAmount
    val shortId = ticket.id.takeLast(3).uppercase().ifBlank { "849" }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .testTag("tech_accepted_sos_management_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Matte-black rounded header matching Image 3
            Surface(
                color = MonoBlack,
                shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("back_from_managed_sos_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "العودة",
                                    tint = MonoWhite
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(EmergencyRed)
                            )
                            Text(
                                text = "#SOS-$shortId • بلاغ طوارئ نشط",
                                style = MaterialTheme.typography.titleMedium,
                                color = MonoWhite,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Surface(
                            color = MonoCharcoal,
                            shape = RoundedCornerShape(50.dp),
                            border = BorderStroke(1.dp, PremiumGold),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable { onOpenChat() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = PremiumGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "غرفة العمليات",
                                    color = PremiumGold,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // 4-step high-contrast timeline
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TechTimelineStep(number = "1", label = "تم القبول", completed = true, active = false)
                        TechTimelineBar(active = true, color = RouteEmerald)
                        TechTimelineStep(number = "2", label = "في الطريق", completed = true, active = !isArrived)
                        TechTimelineBar(active = isArrived, color = PremiumGold)
                        TechTimelineStep(number = "3", label = "جاري الإصلاح", completed = false, active = isArrived)
                        TechTimelineBar(active = false, color = MonoWhite.copy(alpha = 0.2f))
                        TechTimelineStep(number = "4", label = "إتمام وتسليم", completed = false, active = false)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Big simple Customer card with 3 large circular action buttons
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(28.dp))
                                }
                                Column {
                                    Text(
                                        text = "العميل • ${ticket.vehicleLabel}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.LocationOn,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "${ticket.district}${if (ticket.landmark.isNotBlank()) "، ${ticket.landmark}" else ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        // 3 huge intuitive circular action buttons (Call / Chat / Map)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                        .background(WhatsAppGreen)
                                        .clickable { onOpenChat() }
                                        .testTag("managed_call_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Call, contentDescription = "اتصال بالعميل", tint = MonoWhite, modifier = Modifier.size(24.dp))
                                }
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clickable { onOpenChat() }
                                        .testTag("managed_chat_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(CircleShape)
                                            .background(MonoBlack),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Chat, contentDescription = "محادثة العميل", tint = MonoWhite, modifier = Modifier.size(22.dp))
                                    }
                                    if (chatCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(EmergencyRed),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = chatCount.coerceAtMost(9).toString(),
                                                color = MonoWhite,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                        .background(MapBlue.copy(alpha = 0.14f))
                                        .clickable { onOpenMap() }
                                        .testTag("managed_map_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Map, contentDescription = "فتح الخريطة", tint = MapBlue, modifier = Modifier.size(24.dp))
                                }
                            }

                            Surface(
                                color = if (isArrived) RouteEmeraldSoft else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = if (isArrived) RouteEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isArrived) "تم الوصول للموقع" else "وصول ${ticket.assignedTechEtaMin ?: ticket.slaDeadlineMinutes} دق",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isArrived) RouteEmerald else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // Diagnosis + 2 huge Quick Action Tiles
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(20.dp))
                            Text(
                                text = "تفاصيل التشخيص وتنفيذ الخدمة",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(color = MonoBlack, shape = RoundedCornerShape(50.dp)) {
                                Text(
                                    text = "🔧 ${ticket.faultCategory}",
                                    color = MonoWhite,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                            if (ticket.aiUrgency != null || ticket.descriptionText.isNotBlank()) {
                                Surface(
                                    color = EmergencyRedSoft,
                                    shape = RoundedCornerShape(50.dp),
                                    border = BorderStroke(1.dp, EmergencyRed.copy(alpha = 0.4f))
                                ) {
                                    Text(
                                        text = ticket.aiUrgency ?: "عطل طارئ",
                                        color = EmergencyRed,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                            Surface(
                                color = PremiumGoldSoft,
                                shape = RoundedCornerShape(50.dp),
                                border = BorderStroke(1.dp, PremiumGold.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = "⚡ استجابة سريعة",
                                    color = MonoBlack,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }

                        if (!ticket.aiDiagnosis.isNullOrBlank()) {
                            Text(
                                text = ticket.aiDiagnosis,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        } else if (ticket.descriptionText.isNotBlank()) {
                            Text(
                                text = ticket.descriptionText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        // 2 huge tiles: QR/OTP Verification + Parts Request from Merchant
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = if (isArrived) PremiumGoldSoft.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.5.dp, PremiumGold),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 124.dp)
                                    .clickable { onScanCustomerQr() }
                                    .testTag("managed_scan_qr_button")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.QrCodeScanner,
                                        contentDescription = "مسح QR",
                                        tint = PremiumGold,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Text(
                                        text = "مسح QR / كود OTP",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        textAlign = TextAlign.Center
                                    )
                                    Surface(
                                        color = if (isArrived) RouteEmeraldSoft else MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = if (isArrived) "تم الفك: $deposit ج.م ✓" else "فك عربون $deposit ج.م",
                                            color = if (isArrived) RouteEmerald else MaterialTheme.colorScheme.onSurface,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 124.dp)
                                    .clickable { onPartsRunner() }
                                    .testTag("managed_parts_runner_button")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Settings,
                                        contentDescription = "طلب قطعة غيار",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Text(
                                        text = "طلب قطعة غيار من تاجر",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        textAlign = TextAlign.Center
                                    )
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Text(
                                            text = "إرسال تسعير فوري ←",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (!isArrived) {
                            OutlinedButton(
                                onClick = onManualOtp,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("managed_manual_otp_button")
                            ) {
                                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("أو أدخل كود العميل (4 أرقام)", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Simple Finance Summary Card
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                            Text(
                                text = "العربون المضمون:",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$deposit ج.م ${if (isArrived) "✓" else "(معلق)"}",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isArrived) RouteEmerald else PremiumGold,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = laborAmountText,
                                onValueChange = { laborAmountText = BilingualInput.filterDigits(it, 6) },
                                label = { Text("مصنعية / قطع غيار (ج.م)") },
                                singleLine = true,
                                keyboardOptions = BilingualInput.numberOptions(),
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text("الإجمالي", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = "$totalAmount ج.م",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                        Text(
                            text = "الدفع: كاش / إنستاباي / فودافون كاش / فيزا بنكية",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Sticky Giant Matte-Black + Emerald Border Primary Button
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (isArrived) {
                        Button(
                            onClick = onCompleteJob,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MonoBlack,
                                contentColor = MonoWhite
                            ),
                            border = BorderStroke(2.dp, RouteEmerald),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("sticky_complete_job_button")
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = RouteEmerald, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("إنهاء المهمة وإغلاق البلاغ بنجاح", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                        }
                    } else {
                        Button(
                            onClick = onScanCustomerQr,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MonoBlack,
                                contentColor = MonoWhite
                            ),
                            border = BorderStroke(2.dp, PremiumGold),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("sticky_scan_qr_button")
                        ) {
                            Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = PremiumGold, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("مسح QR العميل لتأكيد الوصول", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                        Text(
                            text = "سيتم تحرير الحساب وإخطار غرفة العمليات فور الضغط",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TechTimelineStep(
    number: String,
    label: String,
    completed: Boolean,
    active: Boolean
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(
                    when {
                        completed -> RouteEmerald
                        active -> PremiumGold
                        else -> MonoWhite.copy(alpha = 0.14f)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (completed) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = MonoWhite, modifier = Modifier.size(17.dp))
            } else {
                Text(
                    text = number,
                    color = if (active) MonoBlack else MonoWhite.copy(alpha = 0.7f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
        Text(
            text = label,
            color = when {
                completed -> RouteEmerald
                active -> PremiumGold
                else -> MonoWhite.copy(alpha = 0.65f)
            },
            fontSize = 10.sp,
            fontWeight = if (active || completed) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

@Composable
private fun TechTimelineBar(active: Boolean, color: Color) {
    Box(
        modifier = Modifier
            .width(24.dp)
            .height(3.dp)
            .clip(RoundedCornerShape(50))
            .background(color)
    )
}
