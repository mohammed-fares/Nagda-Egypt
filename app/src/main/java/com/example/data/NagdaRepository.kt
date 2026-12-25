package com.example.data

import android.content.Context
import com.example.R
import com.example.core.AntiFraudUtils
import com.example.core.CAIRO_DISTRICTS
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class NagdaRepository(private val db: FirebaseFirestore) : NagdaDataSource {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً.")
    }

    private fun <T> Flow<T>.logFirestoreErrors(op: OperationType, path: String, uid: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- Profile ---
    override fun observeProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    override suspend fun ensureUserProfile(displayName: String, district: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val safeName = displayName.trim().ifBlank { "عميل نجدة إيجيبت" }.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "district" to district.take(80),
                    "preferredRole" to "CUSTOMER",
                    "rating" to 4.9,
                    "cancellationCount" to 0L,
                    "kycStatus" to "VERIFIED",
                    "subscriptionTier" to "GOLD",
                    "walletBalanceEgp" to 1250L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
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
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            displayName?.trim()?.takeIf { it.isNotEmpty() }?.let { updates["displayName"] = it.take(80) }
            phone?.trim()?.let { updates["phone"] = it.take(30) }
            district?.let { updates["district"] = it.take(80) }
            preferredRole?.let { updates["preferredRole"] = it }
            kycStatus?.let { updates["kycStatus"] = it }
            subscriptionTier?.let { updates["subscriptionTier"] = it }
            walletDeltaEgp?.let { delta ->
                val newBalance = (currentWalletBalance + delta).coerceIn(0L, 1_000_000L)
                updates["walletBalanceEgp"] = newBalance
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Vehicles ---
    override fun observeVehicles(): Flow<List<Vehicle>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/vehicles"
        emitAll(
            db.collection("users").document(uid).collection("vehicles")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(Vehicle::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    override suspend fun addVehicle(
        brand: String,
        model: String,
        year: Long,
        fuelType: String,
        plateNumber: String,
        color: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/vehicles"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("vehicles").document()
            docPath = docRef.path
            val payload = mapOf(
                "brand" to brand.trim().take(50),
                "model" to model.trim().take(60),
                "year" to year.coerceIn(1970L, 2030L),
                "fuelType" to fuelType,
                "plateNumber" to plateNumber.trim().take(30),
                "color" to color?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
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
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/vehicles/$vehicleId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("vehicles").document(vehicleId)
            docPath = docRef.path
            val updates = mutableMapOf<String, Any>(
                "brand" to brand.trim().take(50),
                "model" to model.trim().take(60),
                "year" to year.coerceIn(1970L, 2030L),
                "fuelType" to fuelType,
                "plateNumber" to plateNumber.trim().take(30),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            color?.trim()?.takeIf { it.isNotEmpty() }?.let { updates["color"] = it.take(40) }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteVehicle(vehicleId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/vehicles/$vehicleId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("vehicles").document(vehicleId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- SOS Requests ---
    override fun observeSosRequests(): Flow<List<SosRequest>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/sosRequests"
        emitAll(
            db.collection("users").document(uid).collection("sosRequests")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(SosRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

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
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sosRequests"
        return try {
            val uid = requireUserId()
            val district = CAIRO_DISTRICTS.firstOrNull { it.nameAr == districtName } ?: CAIRO_DISTRICTS.first()
            val docRef = db.collection("users").document(uid).collection("sosRequests").document()
            docPath = docRef.path
            val otp = AntiFraudUtils.generateArrivalOtp()
            val payload = mapOf(
                "vehicleLabel" to vehicleLabel.trim().ifBlank { "سيارة خاصة" }.take(120),
                "district" to district.nameAr,
                "landmark" to landmark.trim().ifBlank { "أقرب محور رئيسي في ${district.nameAr}" }.take(160),
                "faultCategory" to faultCategory.trim().take(60),
                "descriptionText" to descriptionText.trim().ifBlank { "طلب مساعدة سريعة: $faultCategory" }.take(1000),
                "aiDiagnosis" to diagnosis?.diagnosisSummary?.take(1500),
                "aiEstimatedEgp" to diagnosis?.estimatedCostRangeEgp?.take(100),
                "aiUrgency" to diagnosis?.urgencyLabel?.take(40),
                "aiRecommendedRole" to diagnosis?.recommendedSpecialist?.take(80),
                "aiSafetyTip" to diagnosis?.safetyTip?.take(500),
                "arrivalOtp" to otp,
                "status" to SosStatus.SEARCHING.name,
                "assignedTechEtaMin" to district.defaultSlaMinutes.toLong(),
                "slaDeadlineMinutes" to district.defaultSlaMinutes.toLong(),
                "dispatchFeeEgp" to district.baseDispatchFeeEgp.toLong(),
                "scooterFeeEgp" to district.baseScooterFeeEgp.toLong(),
                "repairTotalEgp" to 0L,
                "escrowHeld" to true,
                "warrantyActive" to false,
                "delayedFlag" to false,
                "latitude" to latitude,
                "longitude" to longitude,
                "locationLink" to locationLink?.take(300),
                "mediaSummary" to mediaSummary?.take(200),
                "obdCodes" to obdCodes?.take(200),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()

            // Log escrow hold transaction
            addWalletTransaction(
                title = "حجز عربون جدية (Escrow) - ${district.nameAr}",
                amountEgp = -(district.baseDispatchFeeEgp + district.baseScooterFeeEgp).toLong(),
                txType = "ESCROW_HOLD",
                referenceId = docRef.id
            )
            // Also seed welcome masked message
            sendChatMessage(
                requestId = docRef.id,
                senderRole = "SYSTEM",
                rawText = "تم تأمين الطلب بكود الوصول السري. يُمنع تبادل أرقام الهواتف للحفاظ على الضمان."
            )
            updateProfileFields(
                walletDeltaEgp = -(district.baseDispatchFeeEgp + district.baseScooterFeeEgp).toLong(),
                currentWalletBalance = currentWalletBalance
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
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
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sosRequests/$requestId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("sosRequests").document(requestId)
            docPath = docRef.path
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            repairTotalEgp?.let { updates["repairTotalEgp"] = it.coerceIn(0L, 500_000L) }
            escrowHeld?.let { updates["escrowHeld"] = it }
            warrantyActive?.let { updates["warrantyActive"] = it }
            delayedFlag?.let { updates["delayedFlag"] = it }
            assignedTechName?.let { updates["assignedTechName"] = it.take(80) }
            assignedEtaMin?.let { updates["assignedTechEtaMin"] = it.coerceIn(0L, 180L) }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun rateSosRequest(requestId: String, rating: Int, comment: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sosRequests/$requestId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("sosRequests").document(requestId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "customerRating" to rating.coerceIn(1, 5).toLong(),
                    "ratingComment" to comment.trim().take(400),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Anti-Fraud Chat ---
    override fun observeChatMessages(): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/chatMessages"
        emitAll(
            db.collection("users").document(uid).collection("chatMessages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    override suspend fun sendChatMessage(requestId: String, senderRole: String, rawText: String): Result<Boolean> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/chatMessages"
        return try {
            val uid = requireUserId()
            val filtered = AntiFraudUtils.filterChatMessage(rawText)
            if (filtered.sanitized.isBlank()) return Result.success(false)
            val docRef = db.collection("users").document(uid).collection("chatMessages").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "requestId" to requestId.take(128),
                    "senderRole" to senderRole,
                    "text" to filtered.sanitized.take(600),
                    "flaggedFraud" to filtered.flagged,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(filtered.flagged)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- Marketing Campaigns ---
    override fun observeCampaigns(): Flow<List<MarketingCampaign>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/marketingCampaigns"
        emitAll(
            db.collection("users").document(uid).collection("marketingCampaigns")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(MarketingCampaign::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    override suspend fun saveCampaign(
        topic: String,
        platform: String,
        targetDistrict: String,
        draft: AiMarketingDraft
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/marketingCampaigns"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("marketingCampaigns").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "topic" to topic.trim().take(200),
                    "platform" to platform.trim().take(60),
                    "campaignType" to draft.campaignType.name,
                    "targetDistrict" to targetDistrict.trim().take(80),
                    "copyText" to draft.copyText.trim().take(2000),
                    "reelScript" to draft.reelScript.trim().take(2500),
                    "ctaText" to draft.ctaText.trim().take(200),
                    "estimatedRoiTag" to draft.estimatedRoiTag.trim().take(120),
                    "publishSlot" to draft.publishSlot.trim().take(120),
                    "status" to CampaignStatus.DRAFT.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateCampaignStatus(campaignId: String, status: CampaignStatus): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/marketingCampaigns/$campaignId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("marketingCampaigns").document(campaignId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Wallet Ledger ---
    override fun observeTransactions(): Flow<List<WalletTransaction>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/walletTransactions"
        emitAll(
            db.collection("users").document(uid).collection("walletTransactions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(WalletTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    override suspend fun addWalletTransaction(
        title: String,
        amountEgp: Long,
        txType: String,
        referenceId: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/walletTransactions"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("walletTransactions").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "title" to title.trim().take(140),
                    "amountEgp" to amountEgp.coerceIn(-100_000L, 100_000L),
                    "txType" to txType,
                    "referenceId" to referenceId.take(128),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- Shared Real-Time Collections (Blueprint & Web Dashboard Sync) ---

    // 1. الإطلاق الفوري لزر الإنذار (SOS) فور اكتمال الـ 3 ثوانٍ -> يظهر لحظياً في لوحة التحكم
    suspend fun triggerImmediateSosAlarm(
        customerUid: String,
        customerName: String,
        customerPhone: String,
        brandModel: String,
        plateNumber: String,
        lat: Double,
        lng: Double,
        address: String
    ): Result<String> {
        var docPath = "sos_tickets"
        return try {
            val uid = requireUserId()
            val safeOwnerUid = customerUid.ifBlank { uid }
            val docRef = db.collection("sos_tickets").document()
            docPath = docRef.path
            val otp = AntiFraudUtils.generateArrivalOtp()

            val payload = hashMapOf<String, Any>(
                "ticketId" to docRef.id,
                "ownerUid" to safeOwnerUid,
                "status" to "EMERGENCY_TRIGGERED",
                "customer" to mapOf(
                    "uid" to safeOwnerUid,
                    "name" to customerName.trim().ifBlank { "عميل نجدة مصر" }.take(80),
                    "phone" to customerPhone.trim().take(30)
                ),
                "vehicle" to mapOf(
                    "brandModel" to brandModel.trim().ifBlank { "سيارة خاصة" }.take(120),
                    "plateNumber" to plateNumber.trim().ifBlank { "غير محدد" }.take(30)
                ),
                "location" to mapOf(
                    "lat" to lat.coerceIn(-90.0, 90.0),
                    "lng" to lng.coerceIn(-180.0, 180.0),
                    "address" to address.trim().ifBlank { "القاهرة الكبرى" }.take(200)
                ),
                "finance" to mapOf(
                    "depositAmount" to 150L,
                    "depositStatus" to "LOCKED",
                    "arrivalOtp" to otp
                ),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // 2. إرسال التشخيص الكامل وبدء البحث عن فني
    suspend fun submitDiagnosisAndDispatch(
        ticketId: String,
        category: String,
        quickTags: List<String>,
        audioUrl: String?,
        photoUrl: String?,
        aiSummary: String
    ): Result<Unit> {
        var docPath = "sos_tickets/$ticketId"
        return try {
            requireUserId()
            val docRef = db.collection("sos_tickets").document(ticketId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to "SEARCHING_TECH",
                    "diagnosis" to mapOf(
                        "category" to category.trim().take(60),
                        "quickTags" to quickTags.take(15).map { it.take(40) },
                        "audioUrl" to (audioUrl ?: "").take(500),
                        "photoUrl" to (photoUrl ?: "").take(500),
                        "aiSummary" to aiSummary.trim().take(1500)
                    ),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // 3. الاستماع اللحظي للإعدادات الديناميكية من لوحة التحكم
    fun observeGlobalSettings(): Flow<Map<String, Any>> = flow {
        val uid = requireUserId()
        val path = "system_settings/global_config"
        emitAll(
            db.document(path)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) snapshot.data ?: emptyMap() else emptyMap()
                }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    // 4. تأكيد وصول الفني عبر مسح QR أو إدخال OTP -> يفك العربون بأمان عبر Cloud Function
    suspend fun verifyArrivalAndReleaseDeposit(
        ticketId: String,
        enteredOtp: String
    ): Result<Boolean> {
        var docPath = "sos_tickets/$ticketId"
        return try {
            requireUserId()
            val docRef = db.collection("sos_tickets").document(ticketId)
            docPath = docRef.path
            val snap = docRef.get().await()
            val finance = snap.get("finance") as? Map<*, *>
            val correctOtp = finance?.get("arrivalOtp") as? String

            if (correctOtp != null && correctOtp == enteredOtp.trim()) {
                docRef.update(
                    mapOf(
                        "status" to "ARRIVED",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(true)
            } else {
                Result.success(false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // 5. رفع ملف قائمة أسعار التاجر لتحليله بالذكاء الاصطناعي
    suspend fun uploadMerchantCatalogForAi(
        merchantId: String,
        rawTextContent: String,
        fileType: String
    ): Result<Unit> {
        var docPath = "merchant_uploads"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("merchant_uploads").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "merchantId" to merchantId.ifBlank { uid },
                    "rawTextContent" to rawTextContent.trim().take(50_000),
                    "fileType" to fileType.trim().ifBlank { "text/plain" }.take(40),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        val partnerWorkshops = listOf(
            PartnerWorkshop("مركز النصر الحديث للصيانة", "مدينة نصر", "فحص كمبيوتر • كهرباء • تكييف • عفشة", "4.9", "9 ص - 11 م"),
            PartnerWorkshop("أوتو كير المعادي بلس", "المعادي", "غيار زيوت • بطاريات • فرامل • غسيل بخار", "4.8", "24 ساعة"),
            PartnerWorkshop("التجمع إكسبرس سيرفيس", "التجمع الخامس", "ميكانيكا شاملة • كاوتش • ترصيص ليزر", "4.9", "10 ص - 12 ص"),
            PartnerWorkshop("المهندسين أوتو تيك", "المهندسين", "جير أوتوماتيك • سمكرة • فحص شامل", "4.7", "9 ص - 10 م")
        )

        val faultAcademy = listOf(
            FaultGuideItem(
                title = "ارتفاع حرارة المحرك (السخونة)",
                symptom = "مؤشر الحرارة يقترب من الأحمر أو خروج بخار من الكبوت.",
                action = "اركن فوراً في مكان آمن وأطفئ المحرك. لا تفتح غطاء الريداتير وهو ساخن أبداً واطلب فني تبريد.",
                badge = "خطر مرتفع"
            ),
            FaultGuideItem(
                title = "توقف البطارية المفاجئ",
                symptom = "صوت تكة عند تشغيل المارش وضعف أنوار التابلوه.",
                action = "تجنب محاولات التدوير المتكررة للحفاظ على المارش، واطلب وصلة شحن أو بطارية متنقلة بالضمان.",
                badge = "الأكثر شيوعاً"
            ),
            FaultGuideItem(
                title = "ثقب أو انفجار الإطار على المحور",
                symptom = "انحراف عجلة القيادة أو اهتزاز قوي مع صوت احتكاك.",
                action = "أمسك المقود بثبات وخفف السرعة تدريجياً دون فرملة مفاجئة. شغّل الانتظار وضع مثلث التحذير.",
                badge = "سلامة الطريق"
            ),
            FaultGuideItem(
                title = "لمبة التشيك إنجن (Check Engine)",
                symptom = "ظهور لمبة المحرك باللون الأصفر أو البرتقالي الثابت أو المتقطع.",
                action = "إذا كانت متقطعة توقف فوراً لحماية الكاتالايزر. اطلب فني فحص OBD2 لتحديد الكود بدقة.",
                badge = "تشخيص AI"
            )
        )

        val antiFraudRules = listOf(
            AntiFraudRuleInfo(1, "عربون الجدية المعلق (Escrow)", "حجز رسوم الانتقال إلكترونياً ولا تُصرف إلا بعد الوصول الفعلي.", "مفعّل"),
            AntiFraudRuleInfo(2, "كود التحقق عند الوصول (Arrival OTP)", "4 أرقام على شاشة العميل فقط لتأكيد وصول الصنايعي.", "مفعّل"),
            AntiFraudRuleInfo(3, "السحب التلقائي خلال 5 دقائق", "تحويل الطلب آلياً لأقرب فني عند عدم تحرك GPS.", "مراقب"),
            AntiFraudRuleInfo(4, "إخفاء الأرقام وحظر الشات", "قناع لأرقام الهواتف وفلتر تلقائي للروابط والواتساب.", "محمي"),
            AntiFraudRuleInfo(5, "الضمان المرتبط بالفاتورة (7 أيام)", "لا يُمنح الضمان إلا بإغلاق الفاتورة داخل التطبيق.", "ملزم"),
            AntiFraudRuleInfo(6, "التقييم المزدوج والحظر الآلي", "تعليق تلقائي عند الهبوط دون 3.5 نجوم أو 3 إلغاءات.", "نشط")
        )

        val defaultRadarPins = listOf(
            RadarPin("t1", "أحمد حسن - كهرباء", "مدينة نصر", RadarPinKind.AVAILABLE_TECH, 0.72f, 0.34f, "متاح • بونص SLA 98%"),
            RadarPin("t2", "محمد علي - بطاريات", "مصر الجديدة", RadarPinKind.AVAILABLE_TECH, 0.66f, 0.22f, "متاح • على بعد 4 دقائق"),
            RadarPin("t3", "عمرو سعيد - ميكانيكا", "المهندسين", RadarPinKind.ACTIVE_JOB, 0.30f, 0.36f, "في الطريق على Uber Scooter"),
            RadarPin("t4", "يوسف فتحي - كاوتش", "المعادي", RadarPinKind.AVAILABLE_TECH, 0.44f, 0.76f, "متاح • تقييم 4.9★"),
            RadarPin("t5", "إسلام طارق - ونش", "الطريق الدائري", RadarPinKind.DELAYED_ALERT, 0.78f, 0.66f, "تأخر +7 دق • مكالمة فائتة"),
            RadarPin("w1", "مركز النصر الحديث", "مدينة نصر", RadarPinKind.PARTNER_WORKSHOP, 0.79f, 0.40f, "ورشة شريكة • 4 رافعات"),
            RadarPin("w2", "أوتو كير المعادي", "المعادي", RadarPinKind.PARTNER_WORKSHOP, 0.39f, 0.70f, "غيار زيوت • مفتوح 24 ساعة")
        )

        fun matchTechniciansFor(district: String, faultCategory: String): List<TechCandidate> {
            val isTow = faultCategory.contains("ونش")
            val mode = if (isTow) "ونش إنقاذ مجهز" else "سكوتر سريع"
            return listOf(
                TechCandidate(
                    id = "cand_1",
                    name = "كريم عبد الله",
                    specialty = "متخصص $faultCategory",
                    district = district,
                    etaMinutes = 12,
                    distanceKm = "1.8 كم",
                    rating = "4.9",
                    vehicleMode = mode,
                    phoneMasked = "010••••4821",
                    matchReason = "الأقرب إليك وتخصص مطابق"
                ),
                TechCandidate(
                    id = "cand_2",
                    name = "أحمد حسنين",
                    specialty = "صيانة $faultCategory وكهرباء",
                    district = district,
                    etaMinutes = 16,
                    distanceKm = "2.9 كم",
                    rating = "4.8",
                    vehicleMode = mode,
                    phoneMasked = "011••••7392",
                    matchReason = "أعلى التزام بالموعد SLA"
                ),
                TechCandidate(
                    id = "cand_3",
                    name = "محمود سمير",
                    specialty = "طوارئ سيارات شاملة ($faultCategory)",
                    district = district,
                    etaMinutes = 20,
                    distanceKm = "4.1 كم",
                    rating = "4.7",
                    vehicleMode = "سيارة صيانة متنقلة",
                    phoneMasked = "012••••5610",
                    matchReason = "مجهز بقطع غيار أصلية"
                )
            )
        }
    }
}
