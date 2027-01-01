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
    val functionsClient = NagdaFunctionsClient()

    override val isCloudBacked: Boolean get() = true
    override val currentAuthUid: String? get() = auth.currentUser?.uid

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول أولاً.")
    }

    suspend fun fetchVerifiedRoleClaim(): String? {
        return try {
            val user = auth.currentUser ?: return null
            val token = user.getIdToken(false).await()
            val claims = token.claims
            val role = claims["role"] as? String
            when {
                role == "SUPER_ADMIN" -> "SUPER_ADMIN"
                claims["admin"] == true || role == "ADMIN" -> "ADMIN"
                role in setOf("SUPPORT", "OPERATIONS", "FINANCE", "REVIEWER", "TECHNICIAN", "MERCHANT", "CUSTOMER") -> role
                else -> null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun isCurrentUserVerifiedAdmin(): Boolean =
        fetchVerifiedRoleClaim() in setOf("ADMIN", "SUPER_ADMIN")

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
                    "rating" to 0.0,
                    "cancellationCount" to 0L,
                    "kycStatus" to "PENDING",
                    "subscriptionTier" to "NONE",
                    "walletBalanceEgp" to 0L,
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

            val requestedServerControlled = preferredRole != null ||
                kycStatus != null ||
                subscriptionTier != null ||
                walletDeltaEgp != null
            if (requestedServerControlled && updates.size == 1) {
                return Result.failure(
                    IllegalStateException("هذا الإجراء يتم عبر الخادم المعتمد فقط ولا يمكن تعديله مباشرة من الجهاز.")
                )
            }
            if (updates.size > 1) {
                docRef.update(updates).await()
            }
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
            val ongoingStatusNames = listOf(
                SosStatus.WAITING.name,
                SosStatus.SEARCHING.name,
                SosStatus.ASSIGNED.name,
                SosStatus.ACCEPTED.name,
                SosStatus.ARRIVED.name,
                SosStatus.IN_PROGRESS.name
            )
            val existingOngoing = db.collection("users").document(uid)
                .collection("sosRequests")
                .whereIn("status", ongoingStatusNames)
                .limit(1)
                .get()
                .await()
            if (!existingOngoing.isEmpty) {
                val activeStatus = existingOngoing.documents.firstOrNull()?.getString("status").orEmpty()
                return Result.failure(
                    IllegalStateException("لديك طلب إغاثة جارٍ بالفعل ($activeStatus). لا يمكنك إنشاء طلب جديد قبل انتهاء أو إلغاء الطلب الحالي.")
                )
            }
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
                "slaDeadlineMinutes" to district.defaultSlaMinutes.toLong(),
                "dispatchFeeEgp" to district.baseDispatchFeeEgp.toLong(),
                "scooterFeeEgp" to district.baseScooterFeeEgp.toLong(),
                "repairTotalEgp" to 0L,
                "escrowHeld" to false,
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
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val isAdmin = isCurrentUserVerifiedAdmin()
            if (isAdmin) {
                updates["status"] = newStatus.name
                repairTotalEgp?.let { updates["repairTotalEgp"] = it.coerceIn(0L, 500_000L) }
                escrowHeld?.let { updates["escrowHeld"] = it }
                warrantyActive?.let { updates["warrantyActive"] = it }
                delayedFlag?.let { updates["delayedFlag"] = it }
                assignedTechName?.let { updates["assignedTechName"] = it.take(80) }
                assignedEtaMin?.let { updates["assignedTechEtaMin"] = it.coerceIn(0L, 180L) }
            } else {
                when {
                    newStatus == SosStatus.CANCELLED && repairTotalEgp == null && assignedTechName == null -> {
                        updates["status"] = SosStatus.CANCELLED.name
                    }
                    delayedFlag == true -> {
                        updates["delayedFlag"] = true
                    }
                    else -> {
                        return Result.failure(
                            IllegalStateException("تحديث حالة التشغيل أو العربون أو الضمان يتم عبر الخادم المعتمد فقط.")
                        )
                    }
                }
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
        return Result.failure(
            IllegalStateException("تسجيل المعاملات المالية يتم حصرياً عبر الخادم المعتمد بعد تأكيد بوابة الدفع.")
        )
    }

    // --- Shared Real-Time Collections (Blueprint & Web Dashboard Sync) ---

    // 1. الإطلاق الفوري لزر الإنذار (SOS) مع عزل رمز OTP داخل secrets/arrival لحمايته من التسرب للفنيين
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
            val safeOwnerUid = uid // Enforce authenticated caller as ownerUid
            val docRef = db.collection("sos_tickets").document()
            val secretRef = docRef.collection("secrets").document("arrival")
            docPath = docRef.path
            val otp = AntiFraudUtils.generateArrivalOtp()

            val payload = hashMapOf<String, Any>(
                "ticketId" to docRef.id,
                "ownerUid" to safeOwnerUid,
                "status" to SosStatus.NEW.name,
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
                    "depositStatus" to "LOCKED"
                ),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val secretPayload = hashMapOf<String, Any>(
                "ownerUid" to safeOwnerUid,
                "arrivalOtp" to otp,
                "createdAt" to FieldValue.serverTimestamp()
            )
            val batch = db.batch()
            batch.set(docRef, payload)
            batch.set(secretRef, secretPayload)
            batch.commit().await()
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
                    "status" to SosStatus.SEARCHING.name,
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

    // 2b. الاستماع للإشعارات السحابية للمستخدم الحالي
    fun observeNotifications(): Flow<List<NotificationRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(NotificationRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun markNotificationRead(notifId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notifications/$notifId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("notifications").document(notifId)
            docPath = docRef.path
            docRef.update(mapOf("read" to true, "readAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // 2c. مزامنة منتجات التاجر السحابية (merchants/{uid}/products/{productId})
    override suspend fun syncMerchantProduct(item: MerchantCatalogItem): Result<Unit> {
        var docPath = "merchants/${auth.currentUser?.uid ?: "unauthenticated"}/products/${item.id}"
        return try {
            val uid = requireUserId()
            val safeId = item.id.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(100)
            val docRef = db.collection("merchants").document(uid).collection("products").document(safeId)
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "name" to item.name.trim().take(120),
                    "category" to item.category.trim().take(60),
                    "oemCode" to item.oemCode.trim().take(60),
                    "compatibleCars" to item.compatibleCars.trim().take(200),
                    "condition" to item.condition.trim().take(40),
                    "priceEgp" to item.priceEgp.toLong().coerceIn(1L, 1_000_000L),
                    "stockQty" to item.stockQty.toLong().coerceIn(0L, 100_000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override fun observeMerchantProducts(merchantId: String): Flow<List<MerchantProductDoc>> = flow {
        val uid = requireUserId()
        val safeMerchant = merchantId.ifBlank { uid }
        val path = "merchants/$safeMerchant/products"
        emitAll(
            db.collection("merchants").document(safeMerchant).collection("products")
                .snapshots()
                .map { snap -> snap.toObjects(MerchantProductDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    override fun observeMerchantOrders(merchantId: String): Flow<List<MerchantOrderDoc>> = flow {
        val uid = requireUserId()
        val safeMerchant = merchantId.ifBlank { uid }
        val path = "merchants/$safeMerchant/orders"
        emitAll(
            db.collection("merchants").document(safeMerchant).collection("orders")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(MerchantOrderDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    override suspend fun updateMerchantOrderStatus(
        merchantId: String,
        orderId: String,
        nextStatus: String
    ): Result<Unit> {
        val allowed = setOf("PENDING", "ACCEPTED", "PREPARING", "READY", "DISPATCHED", "COMPLETED", "UNAVAILABLE", "CANCELLED")
        val safeStatus = nextStatus.uppercase().takeIf { it in allowed }
            ?: return Result.failure(IllegalArgumentException("حالة طلب غير صالحة."))
        var docPath = "merchants/$merchantId/orders/$orderId"
        return try {
            val uid = requireUserId()
            val safeMerchant = merchantId.ifBlank { uid }
            val docRef = db.collection("merchants").document(safeMerchant).collection("orders").document(orderId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to safeStatus,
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

    // 4. تأكيد وصول الفني عبر مسح QR أو إدخال OTP -> عبر دالة الخادم verifyArrivalAndReleaseDeposit
    override suspend fun verifyArrivalAndReleaseDeposit(
        ticketId: String,
        enteredOtp: String
    ): Result<Boolean> {
        return try {
            requireUserId()
            if (ticketId.isBlank() || enteredOtp.trim().length != 4) {
                return Result.success(false)
            }
            functionsClient.verifyArrivalAndReleaseDeposit(ticketId, enteredOtp)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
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

    // 6. الاستماع لإعدادات Remote Config و Feature Flags من مركز القيادة (app_remote_config/global)
    fun observeAppRemoteConfig(): Flow<AppRemoteConfigDoc> = flow {
        val uid = requireUserId()
        val path = "app_remote_config/global"
        emitAll(
            db.document(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(AppRemoteConfigDoc::class.java) ?: AppRemoteConfigDoc()
                }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    // 7. الاستماع للأوامر التشغيلية الآمنة الموجهة لجهاز المستخدم الحالي فقط
    fun observeMyDeviceCommands(): Flow<List<DeviceCommandDoc>> = flow {
        val uid = requireUserId()
        val path = "device_commands"
        emitAll(
            db.collection(path)
                .whereEqualTo("targetUid", uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(20)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DeviceCommandDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    // 8. تأكيد تنفيذ الأمر الآمن (الحقول المسموح تحديثها في قواعد Firestore: status/executedAt/resultMessage فقط)
    suspend fun acknowledgeDeviceCommand(
        commandId: String,
        status: String,
        resultMessage: String
    ): Result<Unit> {
        val safeStatus = status.uppercase().takeIf { it in setOf("EXECUTED", "FAILED") }
            ?: "EXECUTED"
        var docPath = "device_commands/$commandId"
        return try {
            requireUserId()
            val docRef = db.collection("device_commands").document(commandId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to safeStatus,
                    "resultMessage" to resultMessage.trim().take(240),
                    "executedAt" to FieldValue.serverTimestamp()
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

    /**
     * 9. الاستماع للمصدر الموحد لبلاغات الاستغاثة (sos_tickets).
     * ملاحظة معمارية: تبقى دالة observeSosRequests على users/{uid}/sosRequests مؤقتاً للتوافق
     * مع الشاشات السابقة أثناء الترحيل التدريجي نحو sos_tickets.
     */
    override fun observeUnifiedSosTickets(): Flow<List<UnifiedSosTicket>> = flow {
        val uid = requireUserId()
        val path = "sos_tickets"
        emitAll(
            db.collection(path)
                .whereEqualTo("ownerUid", uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UnifiedSosTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    /** 10. الاستماع للبلاغات المفتوحة للفني الموثّق (تُحكم بقواعد Firestore عبر claim verified=true). */
    override fun observeAvailableSosTicketsForTech(): Flow<List<UnifiedSosTicket>> = flow {
        val uid = requireUserId()
        val path = "sos_tickets"
        emitAll(
            db.collection(path)
                .whereIn("status", listOf("NEW", "SEARCHING", "SEARCHING_TECH", "WAITING"))
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UnifiedSosTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    /** 11. الاستماع للبلاغات المسندة للفني الحالي. */
    override fun observeAssignedSosTicketsForTech(): Flow<List<UnifiedSosTicket>> = flow {
        val uid = requireUserId()
        val path = "sos_tickets"
        emitAll(
            db.collection(path)
                .whereEqualTo("assignedTechUid", uid)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UnifiedSosTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    /** 11b. الاستماع لجميع البلاغات الموحدة لموظفي العمليات والإدارة فقط (محكوم بـ firestore.rules). */
    override fun observeAllSosTicketsForOps(): Flow<List<UnifiedSosTicket>> = flow {
        val uid = requireUserId()
        val path = "sos_tickets"
        emitAll(
            db.collection(path)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UnifiedSosTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    /** 11c. الاستماع لرمز الوصول السري للعميل المالك فقط أو الإدارة (secrets/arrival). */
    override fun observeArrivalSecretOtp(ticketId: String): Flow<String?> = flow {
        val uid = requireUserId()
        if (ticketId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "sos_tickets/$ticketId/secrets/arrival"
        emitAll(
            db.document(path)
                .snapshots()
                .map { snap -> snap.getString("arrivalOtp") }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    /** 12. الاستماع للمحادثة المشتركة الخاصة بالبلاغ (sos_tickets/{ticketId}/messages). */
    override fun observeTicketMessages(ticketId: String): Flow<List<SharedTicketMessage>> = flow {
        val uid = requireUserId()
        if (ticketId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "sos_tickets/$ticketId/messages"
        emitAll(
            db.collection("sos_tickets").document(ticketId).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SharedTicketMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    /** 13. الاستماع لفواتير العميل الصادرة من الخادم (invoices). */
    override fun observeMyInvoices(): Flow<List<InvoiceDoc>> = flow {
        val uid = requireUserId()
        val path = "invoices"
        emitAll(
            db.collection(path)
                .whereEqualTo("customerUid", uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(InvoiceDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    override suspend fun callCreateUnifiedSosTicket(
        customerName: String,
        customerPhone: String,
        brandModel: String,
        plateNumber: String,
        lat: Double,
        lng: Double,
        address: String,
        category: String,
        aiSummary: String,
        idempotencyKey: String?
    ): Result<String> = functionsClient.createSosTicket(
        customerName = customerName,
        customerPhone = customerPhone,
        brandModel = brandModel,
        plateNumber = plateNumber,
        lat = lat,
        lng = lng,
        address = address,
        category = category,
        aiSummary = aiSummary,
        idempotencyKey = idempotencyKey
    )

    override suspend fun callTransitionUnifiedTicket(
        ticketId: String,
        nextStatus: SosStatus,
        note: String
    ): Result<Unit> = functionsClient.transitionSosTicket(ticketId, nextStatus, note)

    override suspend fun callSendUnifiedTicketMessage(
        ticketId: String,
        rawText: String
    ): Result<Boolean> {
        val filtered = AntiFraudUtils.filterChatMessage(rawText)
        return functionsClient.sendTicketMessage(ticketId, filtered.sanitized)
    }

    override suspend fun callIssueInvoice(
        ticketId: String,
        repairAmountEgp: Int,
        partsAmountEgp: Int,
        note: String
    ): Result<String> = functionsClient.issueInvoice(ticketId, repairAmountEgp, partsAmountEgp, note)

    override suspend fun callSubmitKycSubmission(
        displayName: String,
        professionalId: String,
        specialties: List<String>,
        districts: List<String>
    ): Result<String> = functionsClient.submitKycSubmission(displayName, professionalId, specialties, districts)

    /** 14. الاستماع لإعدادات مدد الانتظار ورسالة عدم التوافر من لوحة التحكم. */
    fun observeDispatchConfig(): Flow<DispatchConfigDoc> = flow {
        val uid = requireUserId()
        val path = "system_settings/dispatch_config"
        emitAll(
            db.document(path)
                .snapshots()
                .map { snap -> snap.toObject(DispatchConfigDoc::class.java) ?: DispatchConfigDoc() }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    /** 15. الاستماع لإعدادات التسعير المركزية (المصدر الرسمي للأسعار). */
    fun observePricingConfig(): Flow<PricingConfigDoc> = flow {
        val uid = requireUserId()
        val path = "system_settings/pricing_config"
        emitAll(
            db.document(path)
                .snapshots()
                .map { snap -> snap.toObject(PricingConfigDoc::class.java) ?: PricingConfigDoc() }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    /** 16. الاستماع لإعدادات الهوية البصرية الديناميكية. */
    fun observeBrandConfig(): Flow<BrandConfigDoc> = flow {
        val uid = requireUserId()
        val path = "system_settings/brand_config"
        emitAll(
            db.document(path)
                .snapshots()
                .map { snap -> snap.toObject(BrandConfigDoc::class.java) ?: BrandConfigDoc() }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    suspend fun callReservePhoneIdentity(rawPhone: String, accountRole: String = "CUSTOMER"): Result<String> =
        functionsClient.reservePhoneIdentity(rawPhone, accountRole)

    override suspend fun callUpdateTechnicianAvailability(
        availabilityState: String,
        districts: List<String>,
        specialties: List<String>,
        vehicleMode: String
    ): Result<String> =
        functionsClient.updateTechnicianAvailability(availabilityState, districts, specialties, vehicleMode)

    override suspend fun callCreateMerchantOrderAtomic(
        merchantId: String,
        productId: String,
        qty: Int,
        relatedTicketId: String?,
        idempotencyKey: String?
    ): Result<String> =
        functionsClient.createMerchantOrderAtomic(merchantId, productId, qty, relatedTicketId, idempotencyKey)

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
