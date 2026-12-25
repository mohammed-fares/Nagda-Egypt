package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.BilingualInput
import com.example.data.FuelType
import com.example.data.NagdaRepository
import com.example.data.SosRequest
import com.example.data.SosStatus
import com.example.data.Vehicle
import com.example.ui.components.StatusPill
import com.example.ui.theme.NagdaNavy
import com.example.ui.theme.OasisEmerald
import com.example.ui.theme.RescueAmber

@Composable
fun GarageHubScreen(
    userDisplayName: String,
    userEmail: String,
    isGuestMode: Boolean,
    vehicles: List<Vehicle>,
    sosRequests: List<SosRequest>,
    onAddVehicle: (brand: String, model: String, year: Long, fuelType: String, plateNumber: String, color: String?) -> Unit,
    onDeleteVehicle: (String) -> Unit,
    onLinkGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onNotify: (String) -> Unit
) {
    var showAddVehicleDialog by remember { mutableStateOf(false) }
    val warranties = sosRequests.filter { it.statusEnum == SosStatus.COMPLETED && it.warrantyActive }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Account Summary Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = NagdaNavy),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = userDisplayName.ifBlank { if (isGuestMode) "مستخدم ضيف" else "عضو نجدة إيجيبت" },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                                StatusPill(
                                    text = if (isGuestMode) "محلي" else "سحابي",
                                    containerColor = if (isGuestMode) RescueAmber else OasisEmerald,
                                    contentColor = Color.White
                                )
                            }
                            Text(
                                text = if (isGuestMode) "بياناتك محفوظة على جهازك فقط" else userEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier.height(48.dp).testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = RescueAmber, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("خروج", color = Color.White)
                        }
                    }
                    if (isGuestMode) {
                        Button(
                            onClick = onLinkGoogle,
                            colors = ButtonDefaults.buttonColors(containerColor = RescueAmber),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("link_google_button")
                        ) {
                            Text("ربط بحساب Google للمزامنة السحابية")
                        }
                    }
                }
            }
        }

        // My Vehicles CRUD
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("سياراتي المسجلة (${vehicles.size})", style = MaterialTheme.typography.titleLarge)
                Button(
                    onClick = { showAddVehicleDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = RescueAmber),
                    modifier = Modifier.height(48.dp).testTag("add_vehicle_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("إضافة سيارة")
                }
            }
        }

        if (vehicles.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "أضف بيانات سيارتك (الماركة، الموديل، سنة الصنع، اللوحة) ليصل الصنايعي جاهزاً بقطع الغيار المناسبة.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(vehicles, key = { it.id }) { vehicle ->
                val fuelLabel = FuelType.entries.firstOrNull { it.name == vehicle.fuelType }?.labelAr ?: vehicle.fuelType
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.DirectionsCar, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(vehicle.fullLabel, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "لوحة: ${vehicle.plateNumber} • $fuelLabel${vehicle.color?.let { " • $it" }.orEmpty()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = { onDeleteVehicle(vehicle.id) },
                            modifier = Modifier.testTag("delete_vehicle_${vehicle.id}")
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = "حذف السيارة", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // Active 7-Day Warranties
        if (warranties.isNotEmpty()) {
            item {
                Text("ضمانات الصيانة النشطة (7 أيام)", style = MaterialTheme.typography.titleLarge)
            }
            items(warranties, key = { it.id }) { ticket ->
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Verified, contentDescription = null, tint = OasisEmerald)
                        Column {
                            Text("${ticket.vehicleLabel} — ${ticket.faultCategory}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "فاتورة مسجلة: ${ticket.repairTotalEgp + ticket.dispatchFeeEgp} ج.م • ضمان ضد تكرار العطل سارٍ",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        // Partner Workshops & Oil Centers
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(145.dp)
                    .clip(RoundedCornerShape(22.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_partner_garage),
                    contentDescription = "مركز صيانة شريك لنجدة إيجيبت",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(NagdaNavy.copy(alpha = 0.90f), Color.Transparent)
                            )
                        )
                        .padding(16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Column {
                        StatusPill("مراكز معتمدة", OasisEmerald, Color.White)
                        Spacer(Modifier.height(6.dp))
                        Text("شبكة الورش وغيار الزيوت", style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Text("تحويل الحالات الكبيرة بحجز مسبق", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
                    }
                }
            }
        }

        items(NagdaRepository.partnerWorkshops) { workshop ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Storefront, contentDescription = null, tint = RescueAmber, modifier = Modifier.size(18.dp))
                            Text(workshop.name, style = MaterialTheme.typography.titleSmall)
                        }
                        Text("${workshop.district} • ${workshop.openHours}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(workshop.services, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Star, contentDescription = null, tint = RescueAmber, modifier = Modifier.size(16.dp))
                        Text(workshop.rating, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Common Fault Academy (SEO / Knowledge Hub)
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("أكاديمية الأعطال الشائعة في مصر", style = MaterialTheme.typography.titleLarge)
            }
        }

        items(NagdaRepository.faultAcademy) { guide ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(guide.title, style = MaterialTheme.typography.titleSmall)
                        StatusPill(guide.badge, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                    Text("العرض: ${guide.symptom}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("التصرف السريع: ${guide.action}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // B2B Fleet Banner
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Business, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("بوابة الشركات والأساطيل (B2B)", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "عقود صيانة شهرية وفواتير ضريبية موحدة لإدارة أسطول شركتك بالقاهرة الكبرى.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Button(
                        onClick = { onNotify("تم تسجيل طلب تواصل فريق الشركات (B2B) لـ NagdaEgypt.eg") },
                        colors = ButtonDefaults.buttonColors(containerColor = NagdaNavy),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("تواصل")
                    }
                }
            }
        }
    }

    if (showAddVehicleDialog) {
        AddVehicleDialog(
            onAdd = { brand, model, year, fuel, plate, color ->
                onAddVehicle(brand, model, year, fuel, plate, color)
                showAddVehicleDialog = false
            },
            onDismiss = { showAddVehicleDialog = false }
        )
    }
}

@Composable
private fun AddVehicleDialog(
    onAdd: (String, String, Long, String, String, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var brand by remember { mutableStateOf("Hyundai") }
    var model by remember { mutableStateOf("Elantra CN7") }
    var year by remember { mutableStateOf("2022") }
    var plate by remember { mutableStateOf("أ ب ج 1234") }
    var color by remember { mutableStateOf("رمادي") }
    var fuel by remember { mutableStateOf(FuelType.PETROL) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة سيارة جديدة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text("الماركة (عربي / English)") }, singleLine = true, keyboardOptions = BilingualInput.textOptions(), modifier = Modifier.fillMaxWidth().testTag("vehicle_brand_input"))
                OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("الموديل (عربي / English)") }, singleLine = true, keyboardOptions = BilingualInput.textOptions(), modifier = Modifier.fillMaxWidth().testTag("vehicle_model_input"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = year, onValueChange = { year = BilingualInput.filterDigits(it, 4) }, label = { Text("السنة") }, singleLine = true, keyboardOptions = BilingualInput.numberOptions(), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = color, onValueChange = { color = it }, label = { Text("اللون") }, singleLine = true, keyboardOptions = BilingualInput.textOptions(), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = plate, onValueChange = { plate = it }, label = { Text("رقم اللوحة (عربي / English)") }, singleLine = true, keyboardOptions = BilingualInput.textOptions(), modifier = Modifier.fillMaxWidth().testTag("vehicle_plate_input"))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(FuelType.PETROL, FuelType.GAS, FuelType.HYBRID).forEach { ft ->
                        FilterChip(
                            selected = fuel == ft,
                            onClick = { fuel = ft },
                            label = { Text(ft.labelAr) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(brand, model, year.toLongOrNull() ?: 2022L, fuel.name, plate, color) },
                modifier = Modifier.testTag("save_vehicle_button")
            ) {
                Text("حفظ السيارة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
