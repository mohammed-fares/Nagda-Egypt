package com.example.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.SmokeFree
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.TireRepair
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.BilingualInput
import com.example.data.AiDiagnosisResult
import com.example.data.UiState
import com.example.ui.theme.EmergencyRed
import com.example.ui.theme.EmergencyRedDark
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoWhite
import com.example.ui.theme.PremiumGold
import com.example.ui.theme.RouteEmerald
import com.example.ui.theme.RouteEmeraldDark
import com.example.ui.theme.RouteEmeraldSoft

private data class DiagnosisCategoryCard(
    val id: String,
    val label: String,
    val icon: ImageVector
)

private val DIAGNOSIS_CATEGORIES = listOf(
    DiagnosisCategoryCard("ميكانيكا", "ميكانيكا", Icons.Rounded.Build),
    DiagnosisCategoryCard("بطارية", "بطارية وكهرباء", Icons.Rounded.BatteryChargingFull),
    DiagnosisCategoryCard("كاوتش", "كاوتش وإطارات", Icons.Rounded.TireRepair),
    DiagnosisCategoryCard("بنزين", "وقود ومفاتيح", Icons.Rounded.LocalGasStation),
    DiagnosisCategoryCard("سخونة", "سخونة ومبرد", Icons.Rounded.Thermostat),
    DiagnosisCategoryCard("ونش إنقاذ", "ونش إنقاذ", Icons.Rounded.LocalShipping)
)

private data class SymptomPill(
    val label: String,
    val isUrgent: Boolean = false,
    val isDarkDefault: Boolean = false,
    val icon: ImageVector? = null
)

private val SYMPTOM_PILLS = listOf(
    SymptomPill("على طريق سريع", isUrgent = true, icon = Icons.Rounded.Warning),
    SymptomPill("المحرك لا يدور", isDarkDefault = true, icon = Icons.Rounded.Build),
    SymptomPill("يوجد دخان / تسريب", icon = Icons.Rounded.SmokeFree),
    SymptomPill("صوت غريب في السيارة", icon = Icons.Rounded.VolumeUp),
    SymptomPill("عطل كهربائي مفاجئ", icon = Icons.Rounded.ElectricBolt)
)

/**
 * Step 1 of 2: Smart Problem Diagnosis Screen faithfully matching reference Image 3.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartDiagnosisScreen(
    activeVehicleLabel: String,
    selectedFault: String,
    landmarkText: String,
    descriptionText: String,
    selectedPhotoBitmap: Bitmap?,
    attachedObdCodes: String,
    diagnosisState: UiState<AiDiagnosisResult>,
    onSelectFault: (String) -> Unit,
    onLandmarkChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onVoiceClick: () -> Unit,
    onPhotoClick: () -> Unit,
    onObdClick: () -> Unit,
    onRunAiDiagnosis: () -> Unit,
    onSubmitDiagnosis: (selectedSymptoms: List<String>) -> Unit,
    onCancel: () -> Unit
) {
    var selectedSymptoms by remember { mutableStateOf(setOf("على طريق سريع", "المحرك لا يدور")) }

    BackHandler { onCancel() }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .testTag("smart_diagnosis_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Header matching Image 3
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onCancel,
                            modifier = Modifier.testTag("diagnosis_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "رجوع"
                            )
                        }
                        NagdaLogo(
                            size = 30.dp,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "نجدة مصر - شاشة تشخيص المشكلة الذكي",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "خطوة 1 من 2 • تم تأمين موقعك ✓",
                                style = MaterialTheme.typography.labelSmall,
                                color = RouteEmeraldDark,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        TextButton(
                            onClick = onCancel,
                            modifier = Modifier.testTag("diagnosis_cancel_button")
                        ) {
                            Text(
                                text = "إلغاء البلاغ",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Emerald Confirmation Banner
                Surface(
                    color = RouteEmeraldSoft,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, RouteEmerald.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(RouteEmerald.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(RouteEmerald)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "تم إرسال موقعك وبياناتك للوحة التحكم بنجاح",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = RouteEmeraldDark,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = RouteEmeraldDark,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Text(
                                text = "بياناتك آمنة، حدد المشكلة بلمسة واحدة لإرسال الفني المناسب.",
                                style = MaterialTheme.typography.bodySmall,
                                color = RouteEmeraldDark.copy(alpha = 0.85f)
                            )
                        }
                    }
                }

                // Active Vehicle Bar
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DirectionsCar,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "السيارة النشطة: $activeVehicleLabel",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = "نشطة ✓",
                            style = MaterialTheme.typography.labelSmall,
                            color = RouteEmeraldDark,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // 2x3 Fault Category Card Grid (Image 3 Signature)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DIAGNOSIS_CATEGORIES.chunked(3).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { cat ->
                                val isSelected = selectedFault == cat.id
                                Surface(
                                    color = if (isSelected) MonoBlack else MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) PremiumGold else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    shadowElevation = if (isSelected) 6.dp else 1.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(108.dp)
                                        .clickable { onSelectFault(cat.id) }
                                        .testTag("diag_grid_${cat.id}")
                                ) {
                                    Box(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                                        if (isSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(PremiumGold),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = MonoBlack,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                        Column(
                                            modifier = Modifier.align(Alignment.Center),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = cat.icon,
                                                contentDescription = cat.label,
                                                tint = if (isSelected) PremiumGold else MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(30.dp)
                                            )
                                            Text(
                                                text = cat.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) MonoWhite else MaterialTheme.colorScheme.onSurface,
                                                textAlign = TextAlign.Center,
                                                maxLines = 2
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // One-Tap Symptom Pills
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "حدد الحالة بلمسة واحدة:",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SYMPTOM_PILLS.forEach { pill ->
                            val isActive = pill.label in selectedSymptoms
                            val bg = when {
                                isActive && pill.isUrgent -> EmergencyRed
                                isActive -> MonoBlack
                                else -> MaterialTheme.colorScheme.surface
                            }
                            val fg = if (isActive) MonoWhite else MaterialTheme.colorScheme.onSurface
                            val border = when {
                                isActive && pill.isUrgent -> EmergencyRed
                                isActive -> MonoBlack
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }
                            Surface(
                                color = bg,
                                shape = RoundedCornerShape(50.dp),
                                border = BorderStroke(1.dp, border),
                                modifier = Modifier
                                    .clickable {
                                        selectedSymptoms = if (isActive) selectedSymptoms - pill.label
                                        else selectedSymptoms + pill.label
                                    }
                                    .testTag("symptom_pill_${pill.label}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    pill.icon?.let {
                                        Icon(
                                            imageVector = it,
                                            contentDescription = null,
                                            tint = if (isActive) fg else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = pill.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = fg
                                    )
                                }
                            }
                        }
                    }
                }

                // Note + Photo + Voice Bar (Image 3 Bottom Input Bar)
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = descriptionText,
                            onValueChange = onDescriptionChange,
                            placeholder = { Text("أضف ملاحظة أو وصف سريع للعطل...") },
                            minLines = 1,
                            maxLines = 3,
                            keyboardOptions = BilingualInput.textOptions(),
                            modifier = Modifier.fillMaxWidth().testTag("diag_description_input")
                        )
                        OutlinedTextField(
                            value = landmarkText,
                            onValueChange = onLandmarkChange,
                            placeholder = { Text("أقرب علامة مميزة أو محور مروري...") },
                            singleLine = true,
                            keyboardOptions = BilingualInput.textOptions(),
                            modifier = Modifier.fillMaxWidth().testTag("diag_landmark_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onVoiceClick,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmergencyRed,
                                    contentColor = MonoWhite
                                ),
                                shape = RoundedCornerShape(50.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("diag_voice_button")
                            ) {
                                Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("تسجيل صوتي", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onPhotoClick,
                                shape = RoundedCornerShape(50.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("diag_photo_button")
                            ) {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("صورة")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onObdClick,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Memory, contentDescription = null, tint = RouteEmeraldDark, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (attachedObdCodes.isBlank()) "فحص OBD2" else "OBD2 مرفق")
                            }
                            OutlinedButton(
                                onClick = onRunAiDiagnosis,
                                enabled = diagnosisState !is UiState.Loading,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                if (diagnosisState is UiState.Loading) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = PremiumGold, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(4.dp))
                                Text("تحليل AI")
                            }
                        }

                        AnimatedVisibility(visible = selectedPhotoBitmap != null) {
                            selectedPhotoBitmap?.let { bmp ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .padding(8.dp)
                                ) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "صورة العطل",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp))
                                    )
                                    Text(
                                        text = "تم إرفاق صورة العطل للفني",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        if (diagnosisState is UiState.Success) {
                            Surface(
                                color = RouteEmeraldSoft,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${diagnosisState.data.diagnosisSummary} (${diagnosisState.data.estimatedCostRangeEgp})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RouteEmeraldDark,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Sticky Gradient Primary Submit Button (Image 3 Signature)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(MonoBlack, Color(0xFF3E1418), EmergencyRedDark)
                                )
                            )
                            .clickable { onSubmitDiagnosis(selectedSymptoms.toList()) }
                            .testTag("submit_diagnosis_cta")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "إرسال التشخيص وطلب أقرب فني",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MonoWhite
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = MonoWhite,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Text(
                        text = "فترة الاستجابة المتوقعة: 2-3 دقائق",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
