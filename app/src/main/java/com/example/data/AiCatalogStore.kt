package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class MerchantCatalogItem(
    val id: String,
    val name: String,
    val category: String, // "كهرباء وبطاريات", "ميكانيكا وعفشة", "فلاتر وزيوت", "فرامل"
    val compatibleCars: String,
    val oemCode: String,
    val priceEgp: Int,
    val stockQty: Int,
    val condition: String = "جديد", // "جديد" / "استيراد"
    val functionLocationAr: String = "تُركّب ضمن منظومة السيارة الأساسية حسب الموديل",
    val suggestedPriceEgp: Int = 0
)

/**
 * Local catalog & POS store for the Merchant edition, supporting manual CRUD,
 * AI catalog imports (image / CSV / PDF / text), visual recognition metadata,
 * and 24/7 AI auto-reply metrics.
 */
class AiCatalogStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        "nagda_merchant_catalog_prefs",
        Context.MODE_PRIVATE
    )

    private val _items = MutableStateFlow(loadItems())
    val items: StateFlow<List<MerchantCatalogItem>> = _items.asStateFlow()

    private val _autoReplyEnabled = MutableStateFlow(prefs.getBoolean("ai_auto_reply_enabled", true))
    val autoReplyEnabled: StateFlow<Boolean> = _autoReplyEnabled.asStateFlow()

    private val _autoRepliesToday = MutableStateFlow(prefs.getInt("ai_replies_today", 28))
    val autoRepliesToday: StateFlow<Int> = _autoRepliesToday.asStateFlow()

    private val _merchantBalanceEgp = MutableStateFlow(prefs.getInt("merchant_balance_egp", 4250))
    val merchantBalanceEgp: StateFlow<Int> = _merchantBalanceEgp.asStateFlow()

    fun setAutoReplyEnabled(enabled: Boolean) {
        _autoReplyEnabled.value = enabled
        prefs.edit().putBoolean("ai_auto_reply_enabled", enabled).apply()
    }

    fun recordAutoReplySent() {
        val next = _autoRepliesToday.value + 1
        _autoRepliesToday.value = next
        prefs.edit().putInt("ai_replies_today", next).apply()
    }

    fun addSaleRevenue(amountEgp: Int) {
        val next = (_merchantBalanceEgp.value + amountEgp).coerceAtLeast(0)
        _merchantBalanceEgp.value = next
        prefs.edit().putInt("merchant_balance_egp", next).apply()
    }

    fun withdrawBalance(amountEgp: Int): Boolean {
        if (amountEgp <= 0 || amountEgp > _merchantBalanceEgp.value) return false
        val next = _merchantBalanceEgp.value - amountEgp
        _merchantBalanceEgp.value = next
        prefs.edit().putInt("merchant_balance_egp", next).apply()
        return true
    }

    fun addOrUpdateItem(item: MerchantCatalogItem) {
        val updated = listOf(item) + _items.value.filterNot { it.id == item.id }
        saveItems(updated)
    }

    fun importItems(newItems: List<MerchantCatalogItem>) {
        if (newItems.isEmpty()) return
        val existingByName = _items.value.associateBy { it.name.trim().lowercase() }.toMutableMap()
        newItems.forEach { item ->
            existingByName[item.name.trim().lowercase()] = item
        }
        saveItems(existingByName.values.toList())
    }

    fun decrementStock(itemId: String, qty: Int = 1) {
        val updated = _items.value.map {
            if (it.id == itemId) it.copy(stockQty = (it.stockQty - qty).coerceAtLeast(0)) else it
        }
        saveItems(updated)
    }

    private fun saveItems(list: List<MerchantCatalogItem>) {
        _items.value = list
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("name", item.name)
                put("category", item.category)
                put("compatibleCars", item.compatibleCars)
                put("oemCode", item.oemCode)
                put("priceEgp", item.priceEgp)
                put("stockQty", item.stockQty)
                put("condition", item.condition)
                put("functionLocationAr", item.functionLocationAr)
                put("suggestedPriceEgp", item.suggestedPriceEgp)
            })
        }
        prefs.edit().putString("catalog_items_json", arr.toString()).apply()
    }

    private fun loadItems(): List<MerchantCatalogItem> {
        val raw = prefs.getString("catalog_items_json", null)
        if (!raw.isNullOrBlank()) {
            try {
                val arr = JSONArray(raw)
                return (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    MerchantCatalogItem(
                        id = o.optString("id", "cat_$i"),
                        name = o.optString("name"),
                        category = o.optString("category", "ميكانيكا وعفشة"),
                        compatibleCars = o.optString("compatibleCars", "متعدد الموديلات"),
                        oemCode = o.optString("oemCode", "OEM-GEN"),
                        priceEgp = o.optInt("priceEgp", 500),
                        stockQty = o.optInt("stockQty", 4),
                        condition = o.optString("condition", "جديد"),
                        functionLocationAr = o.optString("functionLocationAr", "قطعة غيار أصلية"),
                        suggestedPriceEgp = o.optInt("suggestedPriceEgp", o.optInt("priceEgp", 500))
                    )
                }
            } catch (_: Exception) {
                // fallback to default catalog
            }
        }
        return listOf(
            MerchantCatalogItem(
                id = "cat_1",
                name = "بطارية 70 أمبير جاف",
                category = "كهرباء وبطاريات",
                compatibleCars = "جميع السيارات",
                oemCode = "BAT-70AGM",
                priceEgp = 2450,
                stockQty = 12,
                condition = "جديد",
                functionLocationAr = "مصدر الطاقة الأساسي لتشغيل المحرك — أسفل الكبوت يساراً",
                suggestedPriceEgp = 2480
            ),
            MerchantCatalogItem(
                id = "cat_2",
                name = "طلمبة بنزين كاملة",
                category = "ميكانيكا وعفشة",
                compatibleCars = "كيا، هيونداي، بروتون",
                oemCode = "FP-31110",
                priceEgp = 850,
                stockQty = 5,
                condition = "جديد",
                functionLocationAr = "تضخ الوقود من التانك إلى المحرك — داخل خزان الوقود",
                suggestedPriceEgp = 890
            ),
            MerchantCatalogItem(
                id = "cat_3",
                name = "مارش سيارة أصلي (Starter)",
                category = "كهرباء وبطاريات",
                compatibleCars = "بروتون ويرا، لانوس",
                oemCode = "ST-96208",
                priceEgp = 1850,
                stockQty = 2,
                condition = "جديد",
                functionLocationAr = "مسؤول عن تدوير المحرك عند بدء التشغيل — أسفل مجمع السحب",
                suggestedPriceEgp = 1900
            ),
            MerchantCatalogItem(
                id = "cat_4",
                name = "طقم تيل فرامل أمامي",
                category = "فرامل",
                compatibleCars = "تويوتا، نيسان",
                oemCode = "04465-02400",
                priceEgp = 620,
                stockQty = 18,
                condition = "جديد",
                functionLocationAr = "إيقاف العجلات الأمامية وتقليل المسافة — داخل الكاليبر الأمامي",
                suggestedPriceEgp = 650
            ),
            MerchantCatalogItem(
                id = "cat_5",
                name = "فلتر زيت محرك أصلي",
                category = "فلاتر وزيوت",
                compatibleCars = "هيونداي، كيا، ميتسوبيشي",
                oemCode = "26300-35505",
                priceEgp = 185,
                stockQty = 24,
                condition = "جديد",
                functionLocationAr = "تنقية زيت المحرك من الشوائب — أسفل بلوك المحرك",
                suggestedPriceEgp = 195
            )
        )
    }
}
