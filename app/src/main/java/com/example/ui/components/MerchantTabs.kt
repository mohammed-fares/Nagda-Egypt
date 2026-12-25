package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.BilingualInput
import com.example.core.InvoiceLineItem
import com.example.core.InvoicePrintHelper
import com.example.core.VatInvoice
import com.example.data.AiCatalogStore
import com.example.data.AppConfigStore
import com.example.data.AppEdition
import com.example.data.ExtendedProfileStore
import com.example.data.MerchantCatalogItem
import com.example.data.NagdaAiService
import com.example.ui.theme.EmergencyRed
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoCharcoal
import com.example.ui.theme.MonoWhite
import com.example.ui.theme.NagdaGradients
import com.example.ui.theme.PremiumGold
import com.example.ui.theme.PremiumGoldDark
import com.example.ui.theme.PremiumGoldSoft
import com.example.ui.theme.RouteEmerald
import com.example.ui.theme.RouteEmeraldDark
import com.example.ui.theme.RouteEmeraldSoft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val POS_CATEGORIES = listOf("الكل", "كهرباء وبطاريات", "ميكانيكا وعفشة", "فلاتر وزيوت", "فرامل")

fun formatMerchantMoney(egp: Int, currencyCode: String): String =
    if (currencyCode == "USD") "$${"%.0f".format(egp / 49.0)}" else "$egp ج.م"

@Composable
fun MerchantPosTabContent(
    catalogStore: AiCatalogStore,
    currencyCode: String,
    isEnglish: Boolean,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val profileStore = remember(context) { ExtendedProfileStore(context) }
    val items by catalogStore.items.collectAsStateWithLifecycle()
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("الكل") }
    var showAddDialog by remember { mutableStateOf(false) }
    var pendingInvoiceLines by remember { mutableStateOf<List<InvoiceLineItem>?>(null) }
    val cart = remember { mutableStateMapOf<String, Int>() }

    val filtered = remember(items, search, selectedCategory) {
        items.filter { item ->
            val catOk = selectedCategory == "الكل" || item.category == selectedCategory
            val q = search.trim()
            val qOk = q.isEmpty() || item.name.contains(q, true) || item.oemCode.contains(q, true) || item.compatibleCars.contains(q, true)
            catOk && qOk
        }
    }

    val cartTotalItems = cart.values.sum()
    val cartTotalEgp = cart.entries.sumOf { (id, qty) ->
        (items.firstOrNull { it.id == id }?.priceEgp ?: 0) * qty
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = if (cartTotalItems > 0) 104.dp else 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Button(
                    onClick = { showAddDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = MonoBlack, contentColor = MonoWhite),
                    border = BorderStroke(1.5.dp, PremiumGold),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("merchant_add_item_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = PremiumGold)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isEnglish) "Add New Part" else "إضافة صنف جديد للمخزن",
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text(if (isEnglish) "Search part, OEM or car..." else "ابحث باسم القطعة، الكود OEM، أو الموديل...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = BilingualInput.textOptions(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("merchant_pos_search")
                )
            }

            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    POS_CATEGORIES.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MonoBlack,
                                selectedLabelColor = MonoWhite
                            )
                        )
                    }
                }
            }

            // 2-column floating product grid inside LazyColumn
            val rows = filtered.chunked(2)
            items(rows.size) { rowIdx ->
                val pair = rows[rowIdx]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { item ->
                        PosProductCard(
                            item = item,
                            currencyCode = currencyCode,
                            qtyInCart = cart[item.id] ?: 0,
                            onAdd = {
                                val next = (cart[item.id] ?: 0) + 1
                                if (next <= item.stockQty) {
                                    cart[item.id] = next
                                } else {
                                    onNotify("الكمية المتاحة من ${item.name} هي ${item.stockQty} فقط.")
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // Floating matte-black bottom cart bar
        if (cartTotalItems > 0) {
            Surface(
                color = MonoBlack,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.5.dp, PremiumGold),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(14.dp)
                    .testTag("merchant_cart_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier.size(38.dp).clip(CircleShape).background(MonoCharcoal),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.ShoppingCart, contentDescription = null, tint = PremiumGold, modifier = Modifier.size(18.dp))
                        }
                        Column {
                            Text("$cartTotalItems أصناف بالسلة", color = MonoWhite, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(formatMerchantMoney(cartTotalEgp, currencyCode), color = PremiumGold, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    Button(
                        onClick = {
                            val lines = cart.entries.mapNotNull { (id, qty) ->
                                val item = items.firstOrNull { it.id == id } ?: return@mapNotNull null
                                InvoiceLineItem(
                                    name = item.name,
                                    oemCode = item.oemCode,
                                    qty = qty,
                                    unitPriceEgp = item.priceEgp
                                )
                            }
                            if (lines.isNotEmpty()) {
                                pendingInvoiceLines = lines
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PremiumGold, contentColor = MonoBlack),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp).testTag("merchant_checkout_button")
                    ) {
                        Text("إصدار فاتورة / دفع", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }

    pendingInvoiceLines?.let { lines ->
        val merchantExt = remember(context, lines) {
            profileStore.load(
                edition = AppEdition.MERCHANT,
                fallbackName = "تاجر معتمد",
                fallbackContact = "",
                fallbackDistrict = "مدينة نصر"
            )
        }
        VatInvoicePreviewDialog(
            storeName = merchantExt.storeName.ifBlank { "مركز النيل لقطع الغيار" },
            merchantName = merchantExt.fullName.ifBlank { "صاحب المتجر" },
            commercialReg = merchantExt.commercialReg,
            taxNumber = merchantExt.taxNumber,
            customerLabel = "عميل مباشر — نقطة البيع POS",
            lines = lines,
            defaultIncludeVat = merchantExt.vatEnabled,
            currencyCode = currencyCode,
            confirmButtonLabel = "تأكيد وحفظ البيع",
            onDismiss = { pendingInvoiceLines = null },
            onConfirm = { invoice ->
                cart.forEach { (id, qty) -> catalogStore.decrementStock(id, qty) }
                catalogStore.addSaleRevenue(invoice.grandTotalEgp)
                cart.clear()
                pendingInvoiceLines = null
                onNotify(
                    "تم إصدار الفاتورة ${invoice.invoiceNumber} وإضافة ${formatMerchantMoney(invoice.grandTotalEgp, currencyCode)} لمحفظتك ✓"
                )
            },
            onNotify = onNotify
        )
    }

    if (showAddDialog) {
        AddCatalogItemDialog(
            onDismiss = { showAddDialog = false },
            onSave = { newItem ->
                catalogStore.addOrUpdateItem(newItem)
                showAddDialog = false
                onNotify("تمت إضافة «${newItem.name}» للمخزن ونقطة البيع ✓")
            }
        )
    }
}

@Composable
private fun PosProductCard(
    item: MerchantCatalogItem,
    currencyCode: String,
    qtyInCart: Int,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lowStock = item.stockQty <= 3
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, if (qtyInCart > 0) PremiumGold else MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = if (lowStock) PremiumGoldSoft else RouteEmeraldSoft,
                    shape = RoundedCornerShape(50.dp)
                ) {
                    Text(
                        text = if (item.stockQty == 0) "نفد" else "متاح ${item.stockQty}",
                        color = if (lowStock) PremiumGoldDark else RouteEmeraldDark,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = item.condition,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = MonoBlack, modifier = Modifier.size(26.dp))
            }

            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${item.compatibleCars} • ${item.oemCode}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatMerchantMoney(item.priceEgp, currencyCode),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MonoBlack
                )
                IconButton(
                    onClick = onAdd,
                    modifier = Modifier.testTag("pos_add_${item.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (qtyInCart > 0) RouteEmerald else MonoBlack),
                        contentAlignment = Alignment.Center
                    ) {
                        if (qtyInCart > 0) {
                            Text("$qtyInCart", color = MonoWhite, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                        } else {
                            Icon(Icons.Rounded.Add, contentDescription = "إضافة للسلة", tint = MonoWhite, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MerchantAiVaultTabContent(
    catalogStore: AiCatalogStore,
    currencyCode: String,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val aiService = remember { NagdaAiService() }
    val items by catalogStore.items.collectAsStateWithLifecycle()
    val autoReplyEnabled by catalogStore.autoReplyEnabled.collectAsStateWithLifecycle()
    val repliesToday by catalogStore.autoRepliesToday.collectAsStateWithLifecycle()

    var isAnalyzing by remember { mutableStateOf(false) }
    var isReplying by remember { mutableStateOf(false) }
    var pasteText by remember { mutableStateOf("") }
    var questionText by remember { mutableStateOf("هل متاح طلمبة بنزين لبروتون ويرا؟ والسعر كام؟") }
    var aiReplyResult by remember { mutableStateOf<String?>(null) }

    fun decodeBitmap(uri: Uri): Bitmap? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ -> decoder.isMutableRequired = false }
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
    } catch (_: Exception) {
        null
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isAnalyzing = true
            scope.launch {
                try {
                    val bmp = withContext(Dispatchers.IO) { decodeBitmap(uri) }
                    val parsed = aiService.analyzeCatalogUpload(rawText = "", catalogImage = bmp)
                    catalogStore.importItems(parsed)
                    onNotify("تم تحليل الصورة بالذكاء الاصطناعي وإضافة ${parsed.size} صنف للمخزن ✓")
                } catch (e: Exception) {
                    onNotify("تعذر تحليل الصورة حالياً: ${e.message ?: "حاول مرة أخرى"}")
                } finally {
                    isAnalyzing = false
                }
            }
        }
    }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            isAnalyzing = true
            scope.launch {
                try {
                    val textContent = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText().take(4000) }.orEmpty()
                    }
                    val parsed = aiService.analyzeCatalogUpload(
                        rawText = textContent.ifBlank { "كتالوج قطع غيار مرفوع بصيغة ملف" },
                        catalogImage = null
                    )
                    catalogStore.importItems(parsed)
                    onNotify("تمت قراءة الملف وتحديث المخزن بـ ${parsed.size} صنف ذكي ✓")
                } catch (e: Exception) {
                    onNotify("تعذر قراءة الملف: ${e.message ?: "تأكد من الصيغة"}")
                } finally {
                    isAnalyzing = false
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // AI Auto-Reply 24/7 Switch Card
        item {
            Surface(
                color = MonoBlack,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.5.dp, if (autoReplyEnabled) RouteEmerald else MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier.size(44.dp).clip(CircleShape).background(if (autoReplyEnabled) RouteEmerald else MonoCharcoal),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.SmartToy, contentDescription = null, tint = MonoWhite, modifier = Modifier.size(22.dp))
                        }
                        Column {
                            Text(
                                text = if (autoReplyEnabled) "الرد التلقائي AI مفعّل 24/7 ✓" else "الرد التلقائي AI متوقف",
                                color = MonoWhite,
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "ردود فورية منجزة اليوم: $repliesToday • يطابق التوافر والسعر تلقائياً",
                                color = if (autoReplyEnabled) RouteEmerald else MonoWhite.copy(alpha = 0.65f),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                    Switch(
                        checked = autoReplyEnabled,
                        onCheckedChange = {
                            catalogStore.setAutoReplyEnabled(it)
                            onNotify(if (it) "تم تشغيل الرد التلقائي الذكي 24/7 ✓" else "تم إيقاف الرد التلقائي مؤقتاً.")
                        },
                        modifier = Modifier.testTag("merchant_ai_autoreply_switch")
                    )
                }
            }
        }

        // Dashed Gold-Bordered Upload Zone (Image 7)
        item {
            Box(modifier = Modifier.fillMaxWidth()) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawRoundRect(
                        color = PremiumGold,
                        cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
                        style = Stroke(
                            width = 2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 12f), 0f)
                        )
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(PremiumGoldSoft.copy(alpha = 0.45f))
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = PremiumGoldDark, modifier = Modifier.size(34.dp))
                    Text(
                        text = "رفع كتالوج أو فاتورة لتحليلها بالذكاء الاصطناعي",
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.titleSmall,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "يدعم الصور (كشف بصري للقطعة) وملفات CSV / TXT / PDF مع تحديد وظيفة القطعة والسعر السوقي المقترح",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            enabled = !isAnalyzing,
                            colors = ButtonDefaults.buttonColors(containerColor = MonoBlack, contentColor = MonoWhite),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("ai_upload_image_button")
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = PremiumGold, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("صورة كتالوج", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { docPicker.launch(arrayOf("text/*", "application/pdf", "text/csv")) },
                            enabled = !isAnalyzing,
                            border = BorderStroke(1.2.dp, MonoBlack),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("ai_upload_doc_button")
                        ) {
                            Icon(Icons.Rounded.Description, contentDescription = null, tint = MonoBlack, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("ملف CSV/PDF", color = MonoBlack, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedTextField(
                        value = pasteText,
                        onValueChange = { pasteText = it },
                        placeholder = { Text("أو الصق قائمة قطع الغيار والأسعار هنا...") },
                        minLines = 2,
                        keyboardOptions = BilingualInput.textOptions(),
                        modifier = Modifier.fillMaxWidth().testTag("ai_catalog_paste_input")
                    )
                    if (pasteText.isNotBlank()) {
                        Button(
                            onClick = {
                                isAnalyzing = true
                                scope.launch {
                                    try {
                                        val parsed = aiService.analyzeCatalogUpload(pasteText, null)
                                        catalogStore.importItems(parsed)
                                        pasteText = ""
                                        onNotify("تم استخراج ${parsed.size} صنف وحفظها في المخزن الذكي ✓")
                                    } catch (e: Exception) {
                                        onNotify("تعذر التحليل: ${e.message ?: "حاول مرة أخرى"}")
                                    } finally {
                                        isAnalyzing = false
                                    }
                                }
                            },
                            enabled = !isAnalyzing,
                            colors = ButtonDefaults.buttonColors(containerColor = PremiumGold, contentColor = MonoBlack),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تحليل القائمة وإضافتها للمخزن", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    if (isAnalyzing) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = PremiumGoldDark, strokeWidth = 2.dp)
                            Text("جاري التحليل البصري واستخراج الأسعار...", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Live 24/7 AI Auto-Reply Tester
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("اختبار الرد التلقائي الذكي (محاكاة سؤال عميل)", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = questionText,
                            onValueChange = { questionText = it },
                            singleLine = true,
                            keyboardOptions = BilingualInput.textOptions(),
                            modifier = Modifier.weight(1f).testTag("ai_reply_question_input")
                        )
                        Button(
                            onClick = {
                                if (questionText.isBlank()) return@Button
                                isReplying = true
                                scope.launch {
                                    try {
                                        val reply = aiService.generateMerchantAutoReply(questionText, items)
                                        aiReplyResult = reply
                                        catalogStore.recordAutoReplySent()
                                    } catch (e: Exception) {
                                        aiReplyResult = "تعذر الاتصال بالوكيل الذكي حالياً: ${e.message ?: "أعد المحاولة"}"
                                    } finally {
                                        isReplying = false
                                    }
                                }
                            },
                            enabled = !isReplying && autoReplyEnabled,
                            colors = ButtonDefaults.buttonColors(containerColor = RouteEmerald, contentColor = MonoWhite),
                            modifier = Modifier.height(52.dp).testTag("ai_reply_send_button")
                        ) {
                            if (isReplying) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MonoWhite, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "إرسال", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    aiReplyResult?.let { reply ->
                        Surface(
                            color = RouteEmeraldSoft,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, RouteEmerald.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(reply, color = RouteEmeraldDark, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(10.dp))
                        }
                    }
                }
            }
        }

        // Parsed Inventory Table (Image 7)
        item {
            Text(
                text = "حالة قاعدة البيانات والردود الفورية (${items.size} صنف)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
        }
        items(items, key = { it.id }) { item ->
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(item.name, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text(formatMerchantMoney(item.priceEgp, currencyCode), fontWeight = FontWeight.ExtraBold, color = MonoBlack)
                    }
                    Text(
                        text = "${item.oemCode} • ${item.compatibleCars} • متاح: ${item.stockQty}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "الوظيفة والموقع: ${item.functionLocationAr}",
                        style = MaterialTheme.typography.bodySmall,
                        color = RouteEmeraldDark
                    )
                    if (item.suggestedPriceEgp > 0) {
                        Text(
                            text = "السعر السوقي المقترح (AI): ${formatMerchantMoney(item.suggestedPriceEgp, currencyCode)}",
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MerchantWalletTabContent(
    catalogStore: AiCatalogStore,
    currencyCode: String,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val configStore = remember(context) { AppConfigStore(context) }
    val profileStore = remember(context) { ExtendedProfileStore(context) }
    var merchantExt by remember(context) {
        mutableStateOf(
            profileStore.load(
                edition = AppEdition.MERCHANT,
                fallbackName = "تاجر معتمد",
                fallbackContact = "",
                fallbackDistrict = "مدينة نصر"
            )
        )
    }
    var ownerNameInput by remember(merchantExt.fullName) { mutableStateOf(merchantExt.fullName) }
    var storeNameInput by remember(merchantExt.storeName) { mutableStateOf(merchantExt.storeName) }
    var commercialRegInput by remember(merchantExt.commercialReg) { mutableStateOf(merchantExt.commercialReg) }
    var taxNumberInput by remember(merchantExt.taxNumber) { mutableStateOf(merchantExt.taxNumber) }
    var commercialFileName by remember(merchantExt.commercialRegFileName) { mutableStateOf(merchantExt.commercialRegFileName) }
    var commercialFileUri by remember(merchantExt.commercialRegUri) { mutableStateOf(merchantExt.commercialRegUri) }
    var vatEnabledInput by remember(merchantExt.vatEnabled) { mutableStateOf(merchantExt.vatEnabled) }

    val commercialDocPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val pickedName = uri.lastPathSegment?.substringAfterLast('/')?.take(42).orEmpty()
                .ifBlank { "سجل_تجاري_مرفق.pdf" }
            commercialFileName = pickedName
            commercialFileUri = uri.toString()
            val updated = merchantExt.copy(
                commercialRegFileName = pickedName,
                commercialRegUri = uri.toString()
            )
            profileStore.save(AppEdition.MERCHANT, updated)
            merchantExt = updated
            onNotify("تم إرفاق الملف التجاري «$pickedName» بنجاح ✓")
        }
    }

    val balanceEgp by catalogStore.merchantBalanceEgp.collectAsStateWithLifecycle()
    val repliesToday by catalogStore.autoRepliesToday.collectAsStateWithLifecycle()
    var showWithdraw by remember { mutableStateOf(false) }

    val payoutChips = listOf("إنستا باي", "تحويل بنكي / Visa", "Apple Pay (iOS فقط)", "فودافون كاش", "نقدي")
    var selectedPayout by remember { mutableStateOf(payoutChips.first()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                color = Color.Transparent,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.5.dp, PremiumGold),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(NagdaGradients.ObsidianGoldCard)
                    .testTag("merchant_gold_wallet_card")
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("رصيد المتجر القابل للسحب", color = MonoWhite.copy(alpha = 0.85f), style = MaterialTheme.typography.titleSmall)
                        Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = PremiumGold)
                    }
                    Text(
                        text = formatMerchantMoney(balanceEgp, currencyCode),
                        fontSize = 34.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PremiumGold
                    )
                    Text(
                        text = "ردود AI الذكية اليوم: $repliesToday • عمولة فورية مضمونة",
                        color = RouteEmerald,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Button(
                        onClick = { showWithdraw = true },
                        colors = ButtonDefaults.buttonColors(containerColor = PremiumGold, contentColor = MonoBlack),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("merchant_withdraw_button")
                    ) {
                        Text("سحب الأرباح الآن", fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Store Info, Optional Commercial Reg File, VAT 14% Toggle & Printer Test Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, PremiumGold.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().testTag("merchant_store_tax_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(36.dp).clip(CircleShape).background(MonoBlack),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Storefront, contentDescription = null, tint = PremiumGold, modifier = Modifier.size(18.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("بيانات المتجر والفواتير الضريبية والطابعة", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleSmall)
                            Text("السجل والملف التجاري اختياري لإصدار فواتير القيمة المضافة", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    OutlinedTextField(
                        value = storeNameInput,
                        onValueChange = { storeNameInput = it },
                        label = { Text("اسم المحل / المتجر (عربي / English)") },
                        singleLine = true,
                        keyboardOptions = BilingualInput.textOptions(),
                        modifier = Modifier.fillMaxWidth().testTag("merchant_wallet_store_name")
                    )
                    OutlinedTextField(
                        value = ownerNameInput,
                        onValueChange = { ownerNameInput = it },
                        label = { Text("اسم التاجر / المسؤول (عربي / English)") },
                        singleLine = true,
                        keyboardOptions = BilingualInput.textOptions(),
                        modifier = Modifier.fillMaxWidth().testTag("merchant_wallet_owner_name")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = commercialRegInput,
                            onValueChange = { commercialRegInput = BilingualInput.normalizeDigits(it) },
                            label = { Text("السجل التجاري (اختياري)") },
                            singleLine = true,
                            keyboardOptions = BilingualInput.textOptions(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = taxNumberInput,
                            onValueChange = { taxNumberInput = BilingualInput.normalizeDigits(it) },
                            label = { Text("الرقم الضريبي (اختياري)") },
                            singleLine = true,
                            keyboardOptions = BilingualInput.textOptions(),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedButton(
                        onClick = { commercialDocPicker.launch(arrayOf("application/pdf", "image/*")) },
                        border = BorderStroke(1.dp, if (commercialFileName.isNotBlank()) RouteEmerald else MonoBlack),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("merchant_attach_commercial_doc")
                    ) {
                        Icon(
                            imageVector = if (commercialFileName.isNotBlank()) Icons.Rounded.CheckCircle else Icons.Rounded.AttachFile,
                            contentDescription = null,
                            tint = if (commercialFileName.isNotBlank()) RouteEmeraldDark else MonoBlack,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (commercialFileName.isNotBlank()) "مرفق: $commercialFileName" else "إرفاق الملف التجاري (PDF / صورة - اختياري)",
                            color = if (commercialFileName.isNotBlank()) RouteEmeraldDark else MonoBlack,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("تفعيل ضريبة القيمة المضافة (14%)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                            Text("تُضاف تلقائياً للفواتير الصادرة من POS والطلبات", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = vatEnabledInput,
                            onCheckedChange = { vatEnabledInput = it },
                            modifier = Modifier.testTag("merchant_vat_switch")
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val updated = merchantExt.copy(
                                    fullName = ownerNameInput.trim(),
                                    storeName = storeNameInput.trim(),
                                    commercialReg = commercialRegInput.trim(),
                                    taxNumber = taxNumberInput.trim(),
                                    commercialRegFileName = commercialFileName,
                                    commercialRegUri = commercialFileUri,
                                    vatEnabled = vatEnabledInput
                                )
                                profileStore.save(AppEdition.MERCHANT, updated)
                                merchantExt = updated
                                onNotify("تم حفظ بيانات المتجر والفواتير الضريبية بنجاح ✓")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MonoBlack, contentColor = MonoWhite),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("merchant_save_store_btn")
                        ) {
                            Text("حفظ البيانات", fontWeight = FontWeight.ExtraBold)
                        }
                        OutlinedButton(
                            onClick = {
                                val testInvoice = InvoicePrintHelper.buildInvoice(
                                    storeName = storeNameInput.ifBlank { "مركز النيل لقطع الغيار" },
                                    merchantName = ownerNameInput.ifBlank { "التاجر المعتمد" },
                                    commercialReg = commercialRegInput,
                                    taxNumber = taxNumberInput,
                                    customerLabel = "اختبار طابعة الكاشير / POS",
                                    lines = listOf(
                                        InvoiceLineItem("قطعة غيار تجريبية (اختبار طباعة)", "OEM-TEST", 1, 100)
                                    ),
                                    includeVat = vatEnabledInput,
                                    attachedToPackage = true
                                )
                                InvoicePrintHelper.printViaAndroidPrintManager(context, testInvoice, onNotify)
                            },
                            border = BorderStroke(1.dp, PremiumGoldDark),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp).testTag("merchant_test_printer_btn")
                        ) {
                            Icon(Icons.Rounded.Print, contentDescription = "اختبار الطابعة", tint = PremiumGoldDark, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("اختبار الطابعة", color = PremiumGoldDark, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("طرق السحب والتحصيل المعتمدة", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        payoutChips.forEach { method ->
                            FilterChip(
                                selected = selectedPayout == method,
                                onClick = {
                                    selectedPayout = method
                                    onNotify("تم اعتماد «$method» كوسيلة تحصيل أساسية.")
                                },
                                label = { Text(method) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MonoBlack,
                                    selectedLabelColor = PremiumGold
                                )
                            )
                        }
                    }
                    Text(
                        text = "ملاحظة شفافية: يتوفر Apple Pay لمستخدمي iOS، بينما يستخدم Android البطاقات وإنستا باي والمحافظ الإلكترونية.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            ReferralRewardsCard(
                userDisplayName = storeNameInput.ifBlank { "مركز النيل لقطع الغيار" },
                configStore = configStore,
                onNotify = onNotify
            )
        }

        item {
            AccountSupportLegalCard(
                onOpenControlPanel = null,
                onSignOut = { onNotify("يمكنك تسجيل الخروج من تبويب حسابي.") },
                onNotify = onNotify
            )
        }
    }

    if (showWithdraw) {
        var amountText by remember { mutableStateOf("1000") }
        AlertDialog(
            onDismissRequest = { showWithdraw = false },
            title = { Text("سحب أرباح المتجر", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("سيتم التحويل إلى: $selectedPayout")
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = BilingualInput.filterDigits(it, 6) },
                        label = { Text("المبلغ (ج.م)") },
                        singleLine = true,
                        keyboardOptions = BilingualInput.numberOptions(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = amountText.toIntOrNull() ?: 0
                        if (catalogStore.withdrawBalance(amt)) {
                            onNotify("تم طلب سحب $amt ج.م عبر $selectedPayout بنجاح ✓")
                        } else {
                            onNotify("المبلغ أكبر من الرصيد المتاح ($balanceEgp ج.م).")
                        }
                        showWithdraw = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PremiumGold, contentColor = MonoBlack)
                ) { Text("تأكيد السحب", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showWithdraw = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun AddCatalogItemDialog(
    onDismiss: () -> Unit,
    onSave: (MerchantCatalogItem) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var car by remember { mutableStateOf("") }
    var oem by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("650") }
    var qty by remember { mutableStateOf("5") }
    var category by remember { mutableStateOf("ميكانيكا وعفشة") }
    var condition by remember { mutableStateOf("جديد") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة صنف جديد للمخزن", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم القطعة (عربي / English)") }, singleLine = true, keyboardOptions = BilingualInput.textOptions(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = car, onValueChange = { car = it }, label = { Text("السيارات المتوافقة (عربي / English)") }, singleLine = true, keyboardOptions = BilingualInput.textOptions(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = oem, onValueChange = { oem = BilingualInput.normalizeDigits(it) }, label = { Text("كود OEM (اختياري)") }, singleLine = true, keyboardOptions = BilingualInput.textOptions(preferEnglish = true), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = price, onValueChange = { price = BilingualInput.filterDigits(it) }, label = { Text("السعر") }, singleLine = true, keyboardOptions = BilingualInput.numberOptions(), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = qty, onValueChange = { qty = BilingualInput.filterDigits(it) }, label = { Text("الكمية") }, singleLine = true, keyboardOptions = BilingualInput.numberOptions(), modifier = Modifier.weight(1f))
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("كهرباء وبطاريات", "ميكانيكا وعفشة", "فلاتر وزيوت", "فرامل").forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("جديد", "استيراد").forEach { cond ->
                        FilterChip(selected = condition == cond, onClick = { condition = cond }, label = { Text(cond) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim().ifBlank { "قطعة غيار جديدة" }
                    onSave(
                        MerchantCatalogItem(
                            id = "cat_${System.currentTimeMillis()}",
                            name = cleanName,
                            category = category,
                            compatibleCars = car.trim().ifBlank { "متعدد الموديلات" },
                            oemCode = oem.trim().ifBlank { "OEM-${(1000..9999).random()}" },
                            priceEgp = price.toIntOrNull()?.coerceAtLeast(1) ?: 500,
                            stockQty = qty.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                            condition = condition
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = MonoBlack, contentColor = MonoWhite)
            ) { Text("حفظ وإضافة") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

/**
 * Shared VAT invoice preview & Android PrintManager / POS cashier print dialog
 * used by both Merchant POS checkout and Merchant order dispatch.
 */
@Composable
fun VatInvoicePreviewDialog(
    storeName: String,
    merchantName: String,
    commercialReg: String,
    taxNumber: String,
    customerLabel: String,
    lines: List<InvoiceLineItem>,
    defaultIncludeVat: Boolean,
    currencyCode: String,
    confirmButtonLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (VatInvoice) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    var includeVat by remember { mutableStateOf(defaultIncludeVat) }
    var attachedToPackage by remember { mutableStateOf(true) }

    val invoice = remember(storeName, merchantName, commercialReg, taxNumber, customerLabel, lines, includeVat, attachedToPackage) {
        InvoicePrintHelper.buildInvoice(
            storeName = storeName,
            merchantName = merchantName,
            commercialReg = commercialReg,
            taxNumber = taxNumber,
            customerLabel = customerLabel,
            lines = lines,
            includeVat = includeVat,
            attachedToPackage = attachedToPackage
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = PremiumGoldDark)
                Text(
                    text = if (includeVat) "فاتورة ضريبية (VAT 14%)" else "فاتورة مبيعات",
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "$storeName • ${invoice.invoiceNumber}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MonoBlack
                )
                Text(
                    text = "المستلم: $customerLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (commercialReg.isNotBlank() || taxNumber.isNotBlank()) {
                    Text(
                        text = listOfNotNull(
                            commercialReg.takeIf(String::isNotBlank)?.let { "س.ت: $it" },
                            taxNumber.takeIf(String::isNotBlank)?.let { "ضريبي: $it" }
                        ).joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = RouteEmeraldDark
                    )
                }
                HorizontalDivider()
                lines.forEach { line ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${line.name} × ${line.qty}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = formatMerchantMoney(line.lineTotalEgp, currencyCode),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("إضافة ضريبة القيمة المضافة 14%", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    Switch(checked = includeVat, onCheckedChange = { includeVat = it })
                }
                if (includeVat) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("قيمة الضريبة (14%)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatMerchantMoney(invoice.vatAmountEgp, currencyCode), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    }
                }
                Surface(
                    color = PremiumGoldSoft,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("الإجمالي المستحق", fontWeight = FontWeight.ExtraBold)
                        Text(formatMerchantMoney(invoice.grandTotalEgp, currencyCode), fontWeight = FontWeight.ExtraBold, color = MonoBlack)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = attachedToPackage,
                        onCheckedChange = { attachedToPackage = it },
                        colors = CheckboxDefaults.colors(checkedColor = RouteEmerald)
                    )
                    Text(
                        text = "تم إرفاق الفاتورة بقطعة الغيار قبل خروجها من المحل",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { InvoicePrintHelper.printViaAndroidPrintManager(context, invoice, onNotify) },
                        border = BorderStroke(1.dp, MonoBlack),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("invoice_print_btn")
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = null, tint = MonoBlack, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("طباعة / كاشير", color = MonoBlack, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { InvoicePrintHelper.shareInvoiceReceipt(context, invoice) },
                        border = BorderStroke(1.dp, PremiumGoldDark),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("invoice_share_btn")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = PremiumGoldDark, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("مشاركة", color = PremiumGoldDark, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(invoice) },
                colors = ButtonDefaults.buttonColors(containerColor = MonoBlack, contentColor = PremiumGold),
                modifier = Modifier.height(48.dp).testTag("invoice_confirm_btn")
            ) {
                Text(confirmButtonLabel, fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}

