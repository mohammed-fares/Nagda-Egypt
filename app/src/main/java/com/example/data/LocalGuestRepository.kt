package com.example.data

import android.content.Context
import com.example.core.AntiFraudUtils
import com.example.core.CAIRO_DISTRICTS
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private const val PREFS_NAME = "nagda_guest_local_store"
private const val KEY_PROFILE = "guest_profile"
private const val KEY_VEHICLES = "guest_vehicles"
private const val KEY_SOS = "guest_sos"
private const val KEY_CHAT = "guest_chat"
private const val KEY_CAMPAIGNS = "guest_campaigns"
private const val KEY_TXS = "guest_txs"

/**
 * Local device-only repository used when the user enters without a Google account.
 * Stores all user records in SharedPreferences so data survives restarts without
 * touching Firestore or requiring authentication.
 */
class LocalGuestRepository(context: Context) : NagdaDataSource {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val profileFlow = MutableStateFlow(loadProfile())
    private val vehiclesFlow = MutableStateFlow(loadVehicles())
    // Start with empty SOS requests on launch so no default technician appears before a customer requests help.
    private val sosFlow = MutableStateFlow<List<SosRequest>>(emptyList())
    private val chatFlow = MutableStateFlow(loadChatMessages())
    private val campaignsFlow = MutableStateFlow(loadCampaigns())
    private val txFlow = MutableStateFlow(loadTransactions())

    private fun newId(prefix: String): String = "${prefix}_${UUID.randomUUID().toString().take(8)}"

    override fun observeProfile(): Flow<UserProfile?> = profileFlow.asStateFlow()

    override suspend fun ensureUserProfile(displayName: String, district: String): Result<Unit> {
        if (profileFlow.value == null) {
            val profile = UserProfile(
                id = "guest_local",
                userId = "guest_local",
                displayName = displayName.ifBlank { "مستخدم ضيف" },
                district = district,
                preferredRole = "CUSTOMER",
                rating = 0.0,
                cancellationCount = 0L,
                kycStatus = "PENDING",
                subscriptionTier = "NONE",
                walletBalanceEgp = 0L,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            saveProfile(profile)
        }
        return Result.success(Unit)
    }

    override suspend fun updateProfileFields(
        displayName: String?,
        phone: String?,
        district: String?,
        preferredRole: String?,
        kycStatus: String?,
        subscriptionTier: String?,
        walletDeltaEgp: Long?,
        currentWalletBalance: Long
    ): Result<Unit> {
        val current = profileFlow.value ?: UserProfile(
            id = "guest_local",
            userId = "guest_local",
            displayName = displayName?.takeIf { it.isNotBlank() } ?: "مستخدم ضيف",
            phone = phone,
            district = district ?: "مدينة نصر",
            preferredRole = preferredRole ?: "CUSTOMER",
            walletBalanceEgp = currentWalletBalance
        )
        val newBalance = walletDeltaEgp?.let { (current.walletBalanceEgp + it).coerceIn(0L, 1_000_000L) }
            ?: current.walletBalanceEgp
        val updated = current.copy(
            displayName = displayName?.trim()?.takeIf { it.isNotEmpty() }?.take(80) ?: current.displayName,
            phone = phone?.trim()?.take(30) ?: current.phone,
            district = district ?: current.district,
            preferredRole = preferredRole ?: current.preferredRole,
            kycStatus = kycStatus ?: current.kycStatus,
            subscriptionTier = subscriptionTier ?: current.subscriptionTier,
            walletBalanceEgp = newBalance,
            updatedAt = Timestamp.now()
        )
        saveProfile(updated)
        return Result.success(Unit)
    }

    override fun observeVehicles(): Flow<List<Vehicle>> = vehiclesFlow.asStateFlow()

    override suspend fun addVehicle(
        brand: String,
        model: String,
        year: Long,
        fuelType: String,
        plateNumber: String,
        color: String?
    ): Result<Unit> {
        val item = Vehicle(
            id = newId("veh"),
            brand = brand.trim().take(50),
            model = model.trim().take(60),
            year = year.coerceIn(1970L, 2030L),
            fuelType = fuelType,
            plateNumber = plateNumber.trim().take(30),
            color = color?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        saveVehicles(listOf(item) + vehiclesFlow.value)
        return Result.success(Unit)
    }

    override suspend fun updateVehicle(
        vehicleId: String,
        brand: String,
        model: String,
        year: Long,
        fuelType: String,
        plateNumber: String,
        color: String?
    ): Result<Unit> {
        val updated = vehiclesFlow.value.map { item ->
            if (item.id == vehicleId) {
                item.copy(
                    brand = brand.trim().take(50),
                    model = model.trim().take(60),
                    year = year.coerceIn(1970L, 2030L),
                    fuelType = fuelType,
                    plateNumber = plateNumber.trim().take(30),
                    color = color?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
                    updatedAt = Timestamp.now()
                )
            } else item
        }
        saveVehicles(updated)
        return Result.success(Unit)
    }

    override suspend fun deleteVehicle(vehicleId: String): Result<Unit> {
        saveVehicles(vehiclesFlow.value.filterNot { it.id == vehicleId })
        return Result.success(Unit)
    }

    override fun observeSosRequests(): Flow<List<SosRequest>> = sosFlow.asStateFlow()

    override suspend fun createSosRequest(
        vehicleLabel: String,
        districtName: String,
        landmark: String,
        faultCategory: String,
        descriptionText: String,
        diagnosis: AiDiagnosisResult?,
        currentWalletBalance: Long,
        latitude: Double?,
        longitude: Double?,
        locationLink: String?,
        mediaSummary: String?,
        obdCodes: String?
    ): Result<String> {
        val ongoingStatuses = setOf(
            SosStatus.WAITING,
            SosStatus.SEARCHING,
            SosStatus.ASSIGNED,
            SosStatus.ACCEPTED,
            SosStatus.ARRIVED,
            SosStatus.IN_PROGRESS
        )
        val existingOngoing = sosFlow.value.firstOrNull { it.statusEnum in ongoingStatuses }
        if (existingOngoing != null) {
            return Result.failure(
                IllegalStateException("لديك طلب إغاثة جارٍ بالفعل (${existingOngoing.statusEnum.labelAr}). لا يمكنك إنشاء طلب جديد قبل إغلاق الطلب الحالي.")
            )
        }
        val district = CAIRO_DISTRICTS.firstOrNull { it.nameAr == districtName } ?: CAIRO_DISTRICTS.first()
        val id = newId("sos")
        val ticket = SosRequest(
            id = id,
            vehicleLabel = vehicleLabel.trim().ifBlank { "سيارة خاصة" }.take(120),
            district = district.nameAr,
            landmark = landmark.trim().ifBlank { "أقرب محور رئيسي في ${district.nameAr}" }.take(160),
            faultCategory = faultCategory.trim().take(60),
            descriptionText = descriptionText.trim().ifBlank { "طلب مساعدة سريعة: $faultCategory" }.take(1000),
            aiDiagnosis = diagnosis?.diagnosisSummary,
            aiEstimatedEgp = diagnosis?.estimatedCostRangeEgp,
            aiUrgency = diagnosis?.urgencyLabel,
            aiRecommendedRole = diagnosis?.recommendedSpecialist,
            aiSafetyTip = diagnosis?.safetyTip,
            arrivalOtp = AntiFraudUtils.generateArrivalOtp(),
            status = SosStatus.SEARCHING.name,
            assignedTechEtaMin = district.defaultSlaMinutes.toLong(),
            slaDeadlineMinutes = district.defaultSlaMinutes.toLong(),
            dispatchFeeEgp = district.baseDispatchFeeEgp.toLong(),
            scooterFeeEgp = district.baseScooterFeeEgp.toLong(),
            repairTotalEgp = 0L,
            escrowHeld = true,
            warrantyActive = false,
            delayedFlag = false,
            latitude = latitude,
            longitude = longitude,
            locationLink = locationLink,
            mediaSummary = mediaSummary,
            obdCodes = obdCodes,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        saveSosRequests(listOf(ticket) + sosFlow.value)

        val holdTotal = (district.baseDispatchFeeEgp + district.baseScooterFeeEgp).toLong()
        addWalletTransaction(
            title = "حجز عربون جدية (Escrow) - ${district.nameAr}",
            amountEgp = -holdTotal,
            txType = "ESCROW_HOLD",
            referenceId = id
        )
        sendChatMessage(
            requestId = id,
            senderRole = "SYSTEM",
            rawText = "تم تأمين الطلب بكود الوصول السري. يُمنع تبادل أرقام الهواتف للحفاظ على الضمان."
        )
        updateProfileFields(walletDeltaEgp = -holdTotal, currentWalletBalance = currentWalletBalance)
        return Result.success(id)
    }

    override suspend fun updateSosStatus(
        requestId: String,
        newStatus: SosStatus,
        repairTotalEgp: Long?,
        escrowHeld: Boolean?,
        warrantyActive: Boolean?,
        delayedFlag: Boolean?,
        assignedTechName: String?,
        assignedEtaMin: Long?
    ): Result<Unit> {
        val updated = sosFlow.value.map { item ->
            if (item.id == requestId) {
                item.copy(
                    status = newStatus.name,
                    repairTotalEgp = repairTotalEgp ?: item.repairTotalEgp,
                    escrowHeld = escrowHeld ?: item.escrowHeld,
                    warrantyActive = warrantyActive ?: item.warrantyActive,
                    delayedFlag = delayedFlag ?: item.delayedFlag,
                    assignedTechName = assignedTechName ?: item.assignedTechName,
                    assignedTechEtaMin = assignedEtaMin ?: item.assignedTechEtaMin,
                    updatedAt = Timestamp.now()
                )
            } else item
        }
        saveSosRequests(updated)
        return Result.success(Unit)
    }

    override suspend fun rateSosRequest(requestId: String, rating: Int, comment: String): Result<Unit> {
        val updated = sosFlow.value.map { item ->
            if (item.id == requestId) {
                item.copy(
                    customerRating = rating.coerceIn(1, 5).toLong(),
                    ratingComment = comment.trim().take(400),
                    updatedAt = Timestamp.now()
                )
            } else item
        }
        saveSosRequests(updated)
        return Result.success(Unit)
    }

    override fun observeChatMessages(): Flow<List<ChatMessage>> = chatFlow.asStateFlow()

    override suspend fun sendChatMessage(requestId: String, senderRole: String, rawText: String): Result<Boolean> {
        val filtered = AntiFraudUtils.filterChatMessage(rawText)
        if (filtered.sanitized.isBlank()) return Result.success(false)
        val msg = ChatMessage(
            id = newId("msg"),
            requestId = requestId,
            senderRole = senderRole,
            text = filtered.sanitized,
            flaggedFraud = filtered.flagged,
            createdAt = Timestamp.now()
        )
        saveChatMessages(chatFlow.value + msg)
        return Result.success(filtered.flagged)
    }

    override fun observeCampaigns(): Flow<List<MarketingCampaign>> = campaignsFlow.asStateFlow()

    override suspend fun saveCampaign(
        topic: String,
        platform: String,
        targetDistrict: String,
        draft: AiMarketingDraft
    ): Result<Unit> {
        val camp = MarketingCampaign(
            id = newId("camp"),
            topic = topic.trim().take(200),
            platform = platform.trim().take(60),
            campaignType = draft.campaignType.name,
            targetDistrict = targetDistrict.trim().take(80),
            copyText = draft.copyText.trim().take(2000),
            reelScript = draft.reelScript.trim().take(2500),
            ctaText = draft.ctaText.trim().take(200),
            estimatedRoiTag = draft.estimatedRoiTag.trim().take(120),
            publishSlot = draft.publishSlot.trim().take(120),
            status = CampaignStatus.DRAFT.name,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        saveCampaigns(listOf(camp) + campaignsFlow.value)
        return Result.success(Unit)
    }

    override suspend fun updateCampaignStatus(campaignId: String, status: CampaignStatus): Result<Unit> {
        val updated = campaignsFlow.value.map { item ->
            if (item.id == campaignId) item.copy(status = status.name, updatedAt = Timestamp.now()) else item
        }
        saveCampaigns(updated)
        return Result.success(Unit)
    }

    override fun observeTransactions(): Flow<List<WalletTransaction>> = txFlow.asStateFlow()

    override suspend fun addWalletTransaction(
        title: String,
        amountEgp: Long,
        txType: String,
        referenceId: String
    ): Result<Unit> {
        val tx = WalletTransaction(
            id = newId("tx"),
            title = title.trim().take(140),
            amountEgp = amountEgp,
            txType = txType,
            referenceId = referenceId,
            createdAt = Timestamp.now()
        )
        saveTransactions(listOf(tx) + txFlow.value)
        return Result.success(Unit)
    }

    // --- SharedPreferences JSON Persistence ---
    private fun saveProfile(profile: UserProfile) {
        profileFlow.value = profile
        val json = JSONObject().apply {
            put("id", profile.id)
            put("userId", profile.userId)
            put("displayName", profile.displayName)
            profile.phone?.let { put("phone", it) }
            put("district", profile.district)
            put("preferredRole", profile.preferredRole)
            put("rating", profile.rating)
            put("cancellationCount", profile.cancellationCount)
            put("kycStatus", profile.kycStatus)
            put("subscriptionTier", profile.subscriptionTier)
            put("walletBalanceEgp", profile.walletBalanceEgp)
        }
        prefs.edit().putString(KEY_PROFILE, json.toString()).apply()
    }

    private fun loadProfile(): UserProfile? {
        val raw = prefs.getString(KEY_PROFILE, null) ?: return null
        return try {
            val j = JSONObject(raw)
            UserProfile(
                id = j.optString("id", "guest_local"),
                userId = j.optString("userId", "guest_local"),
                displayName = j.optString("displayName", "مستخدم ضيف"),
                phone = j.optString("phone").takeIf { it.isNotBlank() },
                district = j.optString("district", "مدينة نصر"),
                preferredRole = j.optString("preferredRole", "CUSTOMER"),
                rating = j.optDouble("rating", 0.0),
                cancellationCount = j.optLong("cancellationCount", 0L),
                kycStatus = j.optString("kycStatus", "PENDING"),
                subscriptionTier = j.optString("subscriptionTier", "NONE"),
                walletBalanceEgp = j.optLong("walletBalanceEgp", 0L)
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun saveVehicles(items: List<Vehicle>) {
        vehiclesFlow.value = items
        val arr = JSONArray()
        items.forEach { v ->
            arr.put(JSONObject().apply {
                put("id", v.id)
                put("brand", v.brand)
                put("model", v.model)
                put("year", v.year)
                put("fuelType", v.fuelType)
                put("plateNumber", v.plateNumber)
                v.color?.let { put("color", it) }
            })
        }
        prefs.edit().putString(KEY_VEHICLES, arr.toString()).apply()
    }

    private fun loadVehicles(): List<Vehicle> {
        val raw = prefs.getString(KEY_VEHICLES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val j = arr.getJSONObject(i)
                Vehicle(
                    id = j.optString("id"),
                    brand = j.optString("brand"),
                    model = j.optString("model"),
                    year = j.optLong("year", 2022L),
                    fuelType = j.optString("fuelType", "PETROL"),
                    plateNumber = j.optString("plateNumber"),
                    color = j.optString("color").takeIf { it.isNotBlank() }
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveSosRequests(items: List<SosRequest>) {
        sosFlow.value = items
        val arr = JSONArray()
        items.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("vehicleLabel", s.vehicleLabel)
                put("district", s.district)
                put("landmark", s.landmark)
                put("faultCategory", s.faultCategory)
                put("descriptionText", s.descriptionText)
                s.aiDiagnosis?.let { put("aiDiagnosis", it) }
                s.aiEstimatedEgp?.let { put("aiEstimatedEgp", it) }
                s.aiUrgency?.let { put("aiUrgency", it) }
                s.aiRecommendedRole?.let { put("aiRecommendedRole", it) }
                s.aiSafetyTip?.let { put("aiSafetyTip", it) }
                put("arrivalOtp", s.arrivalOtp)
                put("status", s.status)
                s.assignedTechName?.let { put("assignedTechName", it) }
                s.assignedTechPhoneMasked?.let { put("assignedTechPhoneMasked", it) }
                s.assignedTechEtaMin?.let { put("assignedTechEtaMin", it) }
                put("slaDeadlineMinutes", s.slaDeadlineMinutes)
                put("dispatchFeeEgp", s.dispatchFeeEgp)
                put("scooterFeeEgp", s.scooterFeeEgp)
                put("repairTotalEgp", s.repairTotalEgp)
                put("escrowHeld", s.escrowHeld)
                put("warrantyActive", s.warrantyActive)
                put("delayedFlag", s.delayedFlag)
                s.customerRating?.let { put("customerRating", it) }
                s.ratingComment?.let { put("ratingComment", it) }
                s.latitude?.let { put("latitude", it) }
                s.longitude?.let { put("longitude", it) }
                s.locationLink?.let { put("locationLink", it) }
                s.mediaSummary?.let { put("mediaSummary", it) }
                s.obdCodes?.let { put("obdCodes", it) }
            })
        }
        prefs.edit().putString(KEY_SOS, arr.toString()).apply()
    }

    private fun loadSosRequests(): List<SosRequest> {
        val raw = prefs.getString(KEY_SOS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val j = arr.getJSONObject(i)
                SosRequest(
                    id = j.optString("id"),
                    vehicleLabel = j.optString("vehicleLabel"),
                    district = j.optString("district", "مدينة نصر"),
                    landmark = j.optString("landmark"),
                    faultCategory = j.optString("faultCategory", "بطارية"),
                    descriptionText = j.optString("descriptionText"),
                    aiDiagnosis = j.optString("aiDiagnosis").takeIf { it.isNotBlank() },
                    aiEstimatedEgp = j.optString("aiEstimatedEgp").takeIf { it.isNotBlank() },
                    aiUrgency = j.optString("aiUrgency").takeIf { it.isNotBlank() },
                    aiRecommendedRole = j.optString("aiRecommendedRole").takeIf { it.isNotBlank() },
                    aiSafetyTip = j.optString("aiSafetyTip").takeIf { it.isNotBlank() },
                    arrivalOtp = j.optString("arrivalOtp", "0000"),
                    status = j.optString("status", "ASSIGNED"),
                    assignedTechName = j.optString("assignedTechName").takeIf { it.isNotBlank() },
                    assignedTechPhoneMasked = j.optString("assignedTechPhoneMasked").takeIf { it.isNotBlank() },
                    assignedTechEtaMin = if (j.has("assignedTechEtaMin")) j.optLong("assignedTechEtaMin") else null,
                    slaDeadlineMinutes = j.optLong("slaDeadlineMinutes", 20L),
                    dispatchFeeEgp = j.optLong("dispatchFeeEgp", 150L),
                    scooterFeeEgp = j.optLong("scooterFeeEgp", 45L),
                    repairTotalEgp = j.optLong("repairTotalEgp", 0L),
                    escrowHeld = j.optBoolean("escrowHeld", true),
                    warrantyActive = j.optBoolean("warrantyActive", false),
                    delayedFlag = j.optBoolean("delayedFlag", false),
                    customerRating = if (j.has("customerRating")) j.optLong("customerRating") else null,
                    ratingComment = j.optString("ratingComment").takeIf { it.isNotBlank() },
                    latitude = if (j.has("latitude")) j.optDouble("latitude") else null,
                    longitude = if (j.has("longitude")) j.optDouble("longitude") else null,
                    locationLink = j.optString("locationLink").takeIf { it.isNotBlank() },
                    mediaSummary = j.optString("mediaSummary").takeIf { it.isNotBlank() },
                    obdCodes = j.optString("obdCodes").takeIf { it.isNotBlank() }
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveChatMessages(items: List<ChatMessage>) {
        chatFlow.value = items
        val arr = JSONArray()
        items.forEach { m ->
            arr.put(JSONObject().apply {
                put("id", m.id)
                put("requestId", m.requestId)
                put("senderRole", m.senderRole)
                put("text", m.text)
                put("flaggedFraud", m.flaggedFraud)
            })
        }
        prefs.edit().putString(KEY_CHAT, arr.toString()).apply()
    }

    private fun loadChatMessages(): List<ChatMessage> {
        val raw = prefs.getString(KEY_CHAT, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val j = arr.getJSONObject(i)
                ChatMessage(
                    id = j.optString("id"),
                    requestId = j.optString("requestId"),
                    senderRole = j.optString("senderRole", "CUSTOMER"),
                    text = j.optString("text"),
                    flaggedFraud = j.optBoolean("flaggedFraud", false)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveCampaigns(items: List<MarketingCampaign>) {
        campaignsFlow.value = items
        val arr = JSONArray()
        items.forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("topic", c.topic)
                put("platform", c.platform)
                put("campaignType", c.campaignType)
                put("targetDistrict", c.targetDistrict)
                put("copyText", c.copyText)
                put("reelScript", c.reelScript)
                put("ctaText", c.ctaText)
                put("estimatedRoiTag", c.estimatedRoiTag)
                put("publishSlot", c.publishSlot)
                put("status", c.status)
            })
        }
        prefs.edit().putString(KEY_CAMPAIGNS, arr.toString()).apply()
    }

    private fun loadCampaigns(): List<MarketingCampaign> {
        val raw = prefs.getString(KEY_CAMPAIGNS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val j = arr.getJSONObject(i)
                MarketingCampaign(
                    id = j.optString("id"),
                    topic = j.optString("topic"),
                    platform = j.optString("platform"),
                    campaignType = j.optString("campaignType", "ORGANIC"),
                    targetDistrict = j.optString("targetDistrict"),
                    copyText = j.optString("copyText"),
                    reelScript = j.optString("reelScript"),
                    ctaText = j.optString("ctaText"),
                    estimatedRoiTag = j.optString("estimatedRoiTag"),
                    publishSlot = j.optString("publishSlot"),
                    status = j.optString("status", "DRAFT")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveTransactions(items: List<WalletTransaction>) {
        txFlow.value = items
        val arr = JSONArray()
        items.forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("title", t.title)
                put("amountEgp", t.amountEgp)
                put("txType", t.txType)
                put("referenceId", t.referenceId)
            })
        }
        prefs.edit().putString(KEY_TXS, arr.toString()).apply()
    }

    private fun loadTransactions(): List<WalletTransaction> {
        val raw = prefs.getString(KEY_TXS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val j = arr.getJSONObject(i)
                WalletTransaction(
                    id = j.optString("id"),
                    title = j.optString("title"),
                    amountEgp = j.optLong("amountEgp", 0L),
                    txType = j.optString("txType", "ESCROW_HOLD"),
                    referenceId = j.optString("referenceId")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
