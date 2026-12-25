package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

enum class ReferralRewardType(val labelAr: String) {
    CASH("مكافأة نقدية"),
    GIFT("هدية / قسيمة صيانة")
}

data class PartnerApprovalItem(
    val id: String,
    val name: String,
    val roleLabel: String, // "فني ميكانيكا" / "تاجر قطع غيار" / "عميل مسجل"
    val district: String,
    val status: String, // "PENDING", "APPROVED", "REJECTED", "SUSPENDED"
    val accountKind: String = "TECH", // "TECH", "MERCHANT", "CUSTOMER"
    val docsLabel: String = "بطاقة + رخصة ورشة",
    val ratingAvg: Double = 4.8,
    val ratingCount: Int = 12
)

data class MutualRatingRecord(
    val id: String,
    val ticketId: String,
    val direction: String, // "CUSTOMER_TO_TECH" or "TECH_TO_CUSTOMER"
    val targetName: String,
    val stars: Int,
    val comment: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class AppControlConfig(
    val responseWindowSeconds: Int = 45,
    val autoReassignEnabled: Boolean = true,
    val geoLock50mEnabled: Boolean = true,
    val aiMarketingAutoPilotEnabled: Boolean = true,
    val referralRewardEnabled: Boolean = true,
    val referralRewardType: ReferralRewardType = ReferralRewardType.CASH,
    val referralRewardAmountEgp: Int = 50,
    val referralGiftLabel: String = "فحص كمبيوتر مجاني للسيارة",
    val referralBalanceEgp: Int = 150,
    val invitesSentCount: Int = 3,
    val adminDashboardUrl: String = "https://admin.nagda-egypt.com/dashboard",
    val savedPaymentMethods: List<String> = listOf("كاش", "فيزا / ماستركارد بنكية", "إنستاباي (InstaPay)", "فودافون كاش"),
    val defaultPaymentMethod: String = "إنستاباي (InstaPay)"
)

/**
 * Shared local configuration store driven by the Control Panel so referral
 * rewards, response SLA timers, payment methods, AI auto-pilot, mutual ratings,
 * and account moderation (Tech / Merchant / Customer) update live everywhere.
 */
class AppConfigStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        "nagda_control_config_prefs",
        Context.MODE_PRIVATE
    )

    companion object {
        const val ADMIN_DASHBOARD_LINK = "https://admin.nagda-egypt.com/dashboard"
    }

    private val _config = MutableStateFlow(loadConfig())
    val config: StateFlow<AppControlConfig> = _config.asStateFlow()

    private val _partners = MutableStateFlow(loadPartners())
    val partners: StateFlow<List<PartnerApprovalItem>> = _partners.asStateFlow()

    private val _ratings = MutableStateFlow(loadRatings())
    val ratings: StateFlow<List<MutualRatingRecord>> = _ratings.asStateFlow()

    fun updateDispatchSettings(
        responseWindowSeconds: Int,
        autoReassignEnabled: Boolean,
        geoLock50mEnabled: Boolean
    ) {
        val next = _config.value.copy(
            responseWindowSeconds = responseWindowSeconds.coerceIn(15, 120),
            autoReassignEnabled = autoReassignEnabled,
            geoLock50mEnabled = geoLock50mEnabled
        )
        saveConfig(next)
    }

    fun setAiAutoPilot(enabled: Boolean) {
        saveConfig(_config.value.copy(aiMarketingAutoPilotEnabled = enabled))
    }

    fun updateReferralRewardConfig(
        enabled: Boolean,
        rewardType: ReferralRewardType,
        amountEgp: Int,
        giftLabel: String
    ) {
        val next = _config.value.copy(
            referralRewardEnabled = enabled,
            referralRewardType = rewardType,
            referralRewardAmountEgp = amountEgp.coerceAtLeast(0),
            referralGiftLabel = giftLabel.trim().ifBlank { "خصم صيانة خاص" }
        )
        saveConfig(next)
    }

    fun recordReferralInviteSent() {
        val cur = _config.value
        val bonus = if (cur.referralRewardEnabled && cur.referralRewardType == ReferralRewardType.CASH) {
            cur.referralRewardAmountEgp
        } else {
            0
        }
        saveConfig(
            cur.copy(
                invitesSentCount = cur.invitesSentCount + 1,
                referralBalanceEgp = cur.referralBalanceEgp + bonus
            )
        )
    }

    fun addPaymentMethod(method: String) {
        val cur = _config.value
        val clean = method.trim()
        if (clean.isEmpty()) return
        val updatedList = (cur.savedPaymentMethods + clean).distinct()
        saveConfig(cur.copy(savedPaymentMethods = updatedList, defaultPaymentMethod = clean))
    }

    fun setDefaultPaymentMethod(method: String) {
        saveConfig(_config.value.copy(defaultPaymentMethod = method))
    }

    fun updatePartnerStatus(id: String, newStatus: String) {
        val updated = _partners.value.map {
            if (it.id == id) it.copy(status = newStatus) else it
        }
        savePartners(updated)
    }

    fun submitMutualRating(
        ticketId: String,
        direction: String,
        targetName: String,
        stars: Int,
        comment: String
    ) {
        val safeStars = stars.coerceIn(1, 5)
        val entry = MutualRatingRecord(
            id = "rat_${System.currentTimeMillis()}",
            ticketId = ticketId,
            direction = direction,
            targetName = targetName.ifBlank { if (direction == "TECH_TO_CUSTOMER") "عميل نجدة مصر" else "فني نجدة مصر" },
            stars = safeStars,
            comment = comment.trim()
        )
        val updatedRatings = listOf(entry) + _ratings.value.filterNot {
            it.ticketId == ticketId && it.direction == direction
        }
        _ratings.value = updatedRatings
        val arr = JSONArray()
        updatedRatings.take(50).forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("ticketId", r.ticketId)
                put("direction", r.direction)
                put("targetName", r.targetName)
                put("stars", r.stars)
                put("comment", r.comment)
                put("timestampMillis", r.timestampMillis)
            })
        }
        prefs.edit().putString("mutual_ratings_list", arr.toString()).apply()

        // Update matching account's running average when visible in moderation list
        val updatedPartners = _partners.value.map { p ->
            val match = (direction == "CUSTOMER_TO_TECH" && p.accountKind == "TECH" && targetName.contains(p.name.take(6))) ||
                (direction == "TECH_TO_CUSTOMER" && p.accountKind == "CUSTOMER")
            if (match) {
                val total = p.ratingAvg * p.ratingCount + safeStars
                val nextCount = p.ratingCount + 1
                p.copy(ratingAvg = ((total / nextCount) * 10.0).toInt() / 10.0, ratingCount = nextCount)
            } else p
        }
        savePartners(updatedPartners)
    }

    fun hasRated(ticketId: String, direction: String): Boolean =
        _ratings.value.any { it.ticketId == ticketId && it.direction == direction }

    fun averageRatingFor(direction: String, fallback: Double = 4.9): Double {
        val list = _ratings.value.filter { it.direction == direction }
        if (list.isEmpty()) return fallback
        val avg = list.map { it.stars }.average()
        return ((avg * 10.0).toInt()) / 10.0
    }

    private fun savePartners(updated: List<PartnerApprovalItem>) {
        _partners.value = updated
        val arr = JSONArray()
        updated.forEach { p ->
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("roleLabel", p.roleLabel)
                put("district", p.district)
                put("status", p.status)
                put("accountKind", p.accountKind)
                put("docsLabel", p.docsLabel)
                put("ratingAvg", p.ratingAvg)
                put("ratingCount", p.ratingCount)
            })
        }
        prefs.edit().putString("partners_list", arr.toString()).apply()
    }

    private fun saveConfig(c: AppControlConfig) {
        _config.value = c
        val payArr = JSONArray()
        c.savedPaymentMethods.forEach { payArr.put(it) }
        prefs.edit()
            .putInt("resp_window_sec", c.responseWindowSeconds)
            .putBoolean("auto_reassign", c.autoReassignEnabled)
            .putBoolean("geo_lock_50m", c.geoLock50mEnabled)
            .putBoolean("ai_autopilot", c.aiMarketingAutoPilotEnabled)
            .putBoolean("ref_enabled", c.referralRewardEnabled)
            .putString("ref_type", c.referralRewardType.name)
            .putInt("ref_amount", c.referralRewardAmountEgp)
            .putString("ref_gift", c.referralGiftLabel)
            .putInt("ref_balance", c.referralBalanceEgp)
            .putInt("ref_count", c.invitesSentCount)
            .putString("saved_pay_methods", payArr.toString())
            .putString("default_pay_method", c.defaultPaymentMethod)
            .apply()
    }

    private fun loadConfig(): AppControlConfig {
        val payRaw = prefs.getString("saved_pay_methods", null)
        val payList = if (payRaw != null) {
            try {
                val arr = JSONArray(payRaw)
                (0 until arr.length()).map { arr.getString(it) }
            } catch (_: Exception) {
                listOf("كاش", "فيزا / ماستركارد بنكية", "إنستاباي (InstaPay)", "فودافون كاش")
            }
        } else {
            listOf("كاش", "فيزا / ماستركارد بنكية", "إنستاباي (InstaPay)", "فودافون كاش")
        }
        val refTypeName = prefs.getString("ref_type", ReferralRewardType.CASH.name)
        val refType = ReferralRewardType.entries.firstOrNull { it.name == refTypeName } ?: ReferralRewardType.CASH

        return AppControlConfig(
            responseWindowSeconds = prefs.getInt("resp_window_sec", 45),
            autoReassignEnabled = prefs.getBoolean("auto_reassign", true),
            geoLock50mEnabled = prefs.getBoolean("geo_lock_50m", true),
            aiMarketingAutoPilotEnabled = prefs.getBoolean("ai_autopilot", true),
            referralRewardEnabled = prefs.getBoolean("ref_enabled", true),
            referralRewardType = refType,
            referralRewardAmountEgp = prefs.getInt("ref_amount", 50),
            referralGiftLabel = prefs.getString("ref_gift", "فحص كمبيوتر مجاني للسيارة") ?: "فحص كمبيوتر مجاني للسيارة",
            referralBalanceEgp = prefs.getInt("ref_balance", 150),
            invitesSentCount = prefs.getInt("ref_count", 3),
            savedPaymentMethods = payList,
            defaultPaymentMethod = prefs.getString("default_pay_method", "إنستاباي (InstaPay)") ?: "إنستاباي (InstaPay)"
        )
    }

    private fun loadRatings(): List<MutualRatingRecord> {
        val raw = prefs.getString("mutual_ratings_list", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                MutualRatingRecord(
                    id = o.optString("id"),
                    ticketId = o.optString("ticketId"),
                    direction = o.optString("direction", "CUSTOMER_TO_TECH"),
                    targetName = o.optString("targetName"),
                    stars = o.optInt("stars", 5),
                    comment = o.optString("comment"),
                    timestampMillis = o.optLong("timestampMillis", System.currentTimeMillis())
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun loadPartners(): List<PartnerApprovalItem> {
        val raw = prefs.getString("partners_list", null)
        if (raw != null) {
            try {
                val arr = JSONArray(raw)
                val parsed = (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    PartnerApprovalItem(
                        id = o.optString("id"),
                        name = o.optString("name"),
                        roleLabel = o.optString("roleLabel"),
                        district = o.optString("district"),
                        status = o.optString("status", "PENDING"),
                        accountKind = o.optString("accountKind", if (o.optString("roleLabel").contains("تاجر")) "MERCHANT" else "TECH"),
                        docsLabel = o.optString("docsLabel", "بطاقة + مستندات موثقة"),
                        ratingAvg = o.optDouble("ratingAvg", 4.8),
                        ratingCount = o.optInt("ratingCount", 12)
                    )
                }
                if (parsed.any { it.accountKind == "CUSTOMER" }) return parsed
                return parsed + defaultCustomers()
            } catch (_: Exception) {
                // fallback below
            }
        }
        return listOf(
            PartnerApprovalItem("p1", "م. أحمد محمود", "فني ميكانيكا وكهرباء", "مدينة نصر", "APPROVED", "TECH", "بطاقة + رخصة ورشة", 4.9, 142),
            PartnerApprovalItem("p2", "م. كريم حسني", "فني ميكانيكا محركات", "الجيزة", "PENDING", "TECH", "بطاقة + رخصة ورشة", 4.7, 19),
            PartnerApprovalItem("p3", "محمود عبد السلام", "فني بطاريات وإطارات", "المعادي", "PENDING", "TECH", "بطاقة + شهادة خبرة", 4.8, 28),
            PartnerApprovalItem("p4", "مركز النور لقطع الغيار", "تاجر قطع غيار معتمد", "الهرم والجيزة", "PENDING", "MERCHANT", "سجل تجاري + بطاقة ضريبية", 4.8, 64),
            PartnerApprovalItem("p5", "كريم سعيد", "ونش إنقاذ سريع", "التجمع الخامس", "APPROVED", "TECH", "رخصة ونش + بطاقة", 4.9, 88)
        ) + defaultCustomers()
    }

    private fun defaultCustomers(): List<PartnerApprovalItem> = listOf(
        PartnerApprovalItem("c1", "محمد فارس", "عميل • بروتون ويرا 2004", "محور صفط اللبن", "APPROVED", "CUSTOMER", "هوية موثقة + استيكر QR", 4.9, 18),
        PartnerApprovalItem("c2", "سارة محمود", "عميلة • هيونداي إلنترا", "مصر الجديدة", "APPROVED", "CUSTOMER", "حساب موثق", 4.8, 9),
        PartnerApprovalItem("c3", "طارق عبد الله", "عميل • نيسان صني", "شبرا", "PENDING", "CUSTOMER", "قيد المراجعة", 4.2, 4)
    )
}
