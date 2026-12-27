package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class FuelType(val labelAr: String) {
    PETROL("بنزين"),
    DIESEL("سولار"),
    HYBRID("هايبرد"),
    ELECTRIC("كهرباء"),
    GAS("غاز طبيعي")
}

enum class SosStatus(val labelAr: String, val labelEn: String) {
    NEW("طلب جديد", "New Request"),
    SEARCHING("جارٍ البحث عن فني", "Searching for Tech"),
    WAITING("في قائمة الانتظار", "Waiting for Technician"),
    ASSIGNED("تم تعيين فني", "Assigned"),
    ACCEPTED("تم قبول الطلب والفني في الطريق", "Accepted / En Route"),
    ARRIVED("تم الوصول بالتحقق", "Arrived & Verified"),
    IN_PROGRESS("جارٍ الإصلاح", "Repair In Progress"),
    COMPLETED("تم الإصلاح والضمان", "Completed"),
    REJECTED("مرفوض", "Rejected"),
    CANCELLED("ملغى", "Cancelled"),
    EXPIRED("منتهي الصلاحية", "Expired");

    fun canTransitionTo(next: SosStatus): Boolean = when (this) {
        NEW -> next in setOf(SEARCHING, WAITING, CANCELLED, EXPIRED)
        SEARCHING -> next in setOf(WAITING, ASSIGNED, CANCELLED, EXPIRED, REJECTED)
        WAITING -> next in setOf(SEARCHING, ASSIGNED, CANCELLED, EXPIRED)
        ASSIGNED -> next in setOf(ACCEPTED, REJECTED, CANCELLED, SEARCHING, WAITING)
        ACCEPTED -> next in setOf(ARRIVED, CANCELLED, SEARCHING)
        ARRIVED -> next in setOf(IN_PROGRESS, COMPLETED, CANCELLED)
        IN_PROGRESS -> next in setOf(COMPLETED, CANCELLED)
        COMPLETED, REJECTED, CANCELLED, EXPIRED -> false
    }

    val isTerminal: Boolean
        get() = this in setOf(COMPLETED, REJECTED, CANCELLED, EXPIRED)

    companion object {
        fun fromRaw(raw: String?): SosStatus = when (raw?.uppercase()) {
            "EMERGENCY_TRIGGERED", "NEW" -> NEW
            "SEARCHING_TECH", "SEARCHING" -> SEARCHING
            "WAITING" -> WAITING
            "ASSIGNED" -> ASSIGNED
            "ACCEPTED" -> ACCEPTED
            "ARRIVED" -> ARRIVED
            "IN_PROGRESS" -> IN_PROGRESS
            "COMPLETED" -> COMPLETED
            "REJECTED" -> REJECTED
            "CANCELLED" -> CANCELLED
            "EXPIRED" -> EXPIRED
            else -> SEARCHING
        }
    }
}

enum class CampaignType(val labelAr: String) {
    ORGANIC("محتوى مجاني توعوي"),
    PAID("إعلان ممول جغرافي")
}

enum class CampaignStatus(val labelAr: String) {
    DRAFT("مسودة"),
    SCHEDULED("مجدولة للنشر"),
    PUBLISHED("منشورة")
}

enum class KycStatus(val labelAr: String) {
    PENDING("بانتظار المستندات"),
    UNDER_REVIEW("قيد المراجعة الأمنية"),
    VERIFIED("موثّق ومفعّل")
}

enum class SubscriptionTier(val labelAr: String, val monthlyEgp: Int) {
    NONE("بدون باقة", 0),
    SILVER("الفضية", 350),
    GOLD("الذهبية", 650)
}

enum class AppEdition(
    val roleKey: String,
    val titleAr: String,
    val titleEn: String,
    val shortTitleAr: String,
    val shortTitleEn: String,
    val subtitleAr: String,
    val subtitleEn: String,
    val audienceAr: String,
    val audienceEn: String,
    val featuresAr: List<String>
) {
    CUSTOMER(
        roleKey = "CUSTOMER",
        titleAr = "تطبيق العميل",
        titleEn = "Customer App",
        shortTitleAr = "العميل",
        shortTitleEn = "Customer",
        subtitleAr = "استغاثة سريعة، استيكر QR الذكي، وفاتورة شفافة",
        subtitleEn = "Instant SOS, Smart QR Sticker & transparent checkout",
        audienceAr = "أصحاب السيارات",
        audienceEn = "Car Owners",
        featuresAr = listOf(
            "طلب صيانة أو ونش إنقاذ عبر GPS بضغطة واحدة",
            "تفعيل الاستيكر الذكي ومتابعة مراحل الإصلاح",
            "فاتورة إلكترونية منفصلة للقطع والمصنعية (EGP / USD)"
        )
    ),
    TECHNICIAN(
        roleKey = "TECHNICIAN",
        titleAr = "تطبيق الصنايعي",
        titleEn = "Mechanic App",
        shortTitleAr = "الصنايعي",
        shortTitleEn = "Mechanic",
        subtitleAr = "مسح استيكر الوصول وبث طلبات القطع لأقرب 5 محلات",
        subtitleEn = "Arrival sticker scan & broadcast parts to 5 shops",
        audienceAr = "الورش والفنيون",
        audienceEn = "Workshops & Techs",
        featuresAr = listOf(
            "مسح استيكر الوصول الذكي لفتح سجل السيارة",
            "البث اللحظي لقطع الغيار (الاسم / رقم OEM / صورة)",
            "مقارنة عروض التجار واختيار السعر الأنسب"
        )
    ),
    MERCHANT(
        roleKey = "MERCHANT",
        titleAr = "تطبيق التاجر",
        titleEn = "Merchant App",
        shortTitleAr = "التاجر",
        shortTitleEn = "Merchant",
        subtitleAr = "جهاز POS لحظي وتنبيهات حرجة للرد في أقل من 3 ثوانٍ",
        subtitleEn = "Instant POS with critical alerts & 3-sec response",
        audienceAr = "محلات قطع الغيار",
        audienceEn = "Parts Merchants",
        featuresAr = listOf(
            "تنبيهات حرجة فوق شاشة القفل بالصوت والاهتزاز",
            "رد سريع بزرّين: متوفر + السعر أو غير متوفر",
            "إدارة المبيعات اليومية والشهرية (EGP / USD)"
        )
    ),
    ADMIN(
        roleKey = "ADMIN",
        titleAr = "لوحة التحكم المركزية",
        titleEn = "Admin Control Panel",
        shortTitleAr = "الإدارة",
        shortTitleEn = "Admin",
        subtitleAr = "رادار القاهرة المباشر، العملات، الإشعارات، والاستيكر الذكي",
        subtitleEn = "Live radar, currencies, alerts & batch QR control",
        audienceAr = "المدير العام",
        audienceEn = "Operations Admin",
        featuresAr = listOf(
            "مراقبة البث اللحظي للطلبات والورش والتجار",
            "إدارة العملة النشطة (EGP / USD) وإعدادات التنبيهات",
            "استوديو التسويق ومراقبة المحادثات المحمية"
        )
    );

    companion object {
        fun fromKey(key: String?): AppEdition =
            entries.firstOrNull { it.roleKey == key } ?: CUSTOMER
    }
}

data class PartBroadcastRequest(
    val id: String,
    val partName: String,
    val oemCode: String,
    val carModel: String,
    val workshopName: String,
    val distanceMeters: Int,
    val requestedMinutesAgo: Int,
    val status: String = "PENDING", // PENDING, QUOTED, UNAVAILABLE
    val quotedPriceEgp: Int? = null,
    val quotedCondition: String? = null
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val phone: String? = null,
    val district: String = "مدينة نصر",
    val preferredRole: String = "CUSTOMER",
    val rating: Double = 0.0,
    val cancellationCount: Long = 0L,
    val kycStatus: String = "PENDING",
    val subscriptionTier: String = "NONE",
    val walletBalanceEgp: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Vehicle(
    @DocumentId val id: String = "",
    val brand: String = "",
    val model: String = "",
    val year: Long = 2022L,
    val fuelType: String = "PETROL",
    val plateNumber: String = "",
    val color: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val fullLabel: String get() = "$brand $model $year"
}

@Keep
@IgnoreExtraProperties
data class SosRequest(
    @DocumentId val id: String = "",
    val vehicleLabel: String = "",
    val district: String = "مدينة نصر",
    val landmark: String = "",
    val faultCategory: String = "بطارية",
    val descriptionText: String = "",
    val aiDiagnosis: String? = null,
    val aiEstimatedEgp: String? = null,
    val aiUrgency: String? = null,
    val aiRecommendedRole: String? = null,
    val aiSafetyTip: String? = null,
    val arrivalOtp: String = "0000",
    val status: String = "SEARCHING",
    val assignedTechName: String? = null,
    val assignedTechPhoneMasked: String? = null,
    val assignedTechEtaMin: Long? = null,
    val slaDeadlineMinutes: Long = 20L,
    val dispatchFeeEgp: Long = 150L,
    val scooterFeeEgp: Long = 45L,
    val repairTotalEgp: Long = 0L,
    val escrowHeld: Boolean = true,
    val warrantyActive: Boolean = false,
    val delayedFlag: Boolean = false,
    val customerRating: Long? = null,
    val ratingComment: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationLink: String? = null,
    val mediaSummary: String? = null,
    val obdCodes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: SosStatus
        get() = SosStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val requestId: String = "",
    val senderRole: String = "CUSTOMER",
    val text: String = "",
    val flaggedFraud: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MarketingCampaign(
    @DocumentId val id: String = "",
    val topic: String = "",
    val platform: String = "Instagram Reels",
    val campaignType: String = "ORGANIC",
    val targetDistrict: String = "مدينة نصر",
    val copyText: String = "",
    val reelScript: String = "",
    val ctaText: String = "",
    val estimatedRoiTag: String = "",
    val publishSlot: String = "",
    val status: String = "DRAFT",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: CampaignType
        get() = CampaignType.entries.firstOrNull { it.name == campaignType } ?: CampaignType.ORGANIC
    val statusEnum: CampaignStatus
        get() = CampaignStatus.entries.firstOrNull { it.name == status } ?: CampaignStatus.DRAFT
}

@Keep
@IgnoreExtraProperties
data class WalletTransaction(
    @DocumentId val id: String = "",
    val title: String = "",
    val amountEgp: Long = 0L,
    val txType: String = "ESCROW_HOLD",
    val referenceId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class AiDiagnosisResult(
    val diagnosisSummary: String,
    val urgencyLabel: String,
    val recommendedSpecialist: String,
    val estimatedCostRangeEgp: String,
    val safetyTip: String,
    val likelyParts: List<String>
)

data class AiMarketingDraft(
    val campaignType: CampaignType,
    val copyText: String,
    val reelScript: String,
    val ctaText: String,
    val estimatedRoiTag: String,
    val publishSlot: String,
    val classificationReason: String
)

data class RadarPin(
    val id: String,
    val label: String,
    val district: String,
    val kind: RadarPinKind,
    val x: Float,
    val y: Float,
    val detail: String
)

enum class RadarPinKind {
    AVAILABLE_TECH,
    ACTIVE_JOB,
    DELAYED_ALERT,
    PARTNER_WORKSHOP
}

data class PartnerWorkshop(
    val name: String,
    val district: String,
    val services: String,
    val rating: String,
    val openHours: String
)

data class FaultGuideItem(
    val title: String,
    val symptom: String,
    val action: String,
    val badge: String
)

data class AntiFraudRuleInfo(
    val index: Int,
    val title: String,
    val subtitle: String,
    val statusText: String
)

data class TechCandidate(
    val id: String,
    val name: String,
    val specialty: String,
    val district: String,
    val etaMinutes: Int,
    val distanceKm: String,
    val rating: String,
    val vehicleMode: String,
    val phoneMasked: String,
    val matchReason: String
)

@Keep
@IgnoreExtraProperties
data class NotificationRecord(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "ORDER",
    val ticketId: String? = null,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MerchantProductDoc(
    @DocumentId val id: String = "",
    val name: String = "",
    val category: String = "",
    val oemCode: String = "",
    val compatibleCars: String = "",
    val condition: String = "جديد",
    val priceEgp: Long = 0L,
    val stockQty: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MerchantOrderDoc(
    @DocumentId val id: String = "",
    val merchantId: String = "",
    val buyerUid: String = "",
    val partName: String = "",
    val qty: Long = 1L,
    val totalEgp: Long = 0L,
    val status: String = "PENDING",
    val relatedTicketId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppRemoteConfigDoc(
    val maintenanceMode: Boolean = false,
    val maintenanceMessageAr: String = "",
    val featureFlags: Map<String, Boolean> = emptyMap(),
    val minSupportedVersion: String = "1.0",
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DeviceCommandDoc(
    @DocumentId val id: String = "",
    val targetUid: String = "",
    val targetDeviceId: String = "",
    val commandType: String = "SYNC_DATA",
    val payload: Map<String, Any> = emptyMap(),
    val status: String = "QUEUED",
    val issuedBy: String = "",
    val resultMessage: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val executedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UnifiedSosTicket(
    @DocumentId val id: String = "",
    val ticketId: String = "",
    val ownerUid: String = "",
    val assignedTechUid: String? = null,
    val status: String = "NEW",
    val customer: Map<String, Any> = emptyMap(),
    val vehicle: Map<String, Any> = emptyMap(),
    val location: Map<String, Any> = emptyMap(),
    val finance: Map<String, Any> = emptyMap(),
    val diagnosis: Map<String, Any> = emptyMap(),
    val pricingSnapshot: Map<String, Any>? = null,
    val waitlist: Map<String, Any>? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: SosStatus
        get() = SosStatus.fromRaw(status)

    /** Converts a unified sos_tickets doc into the UI display model without exposing secret OTP to non-owners. */
    fun toDisplaySosRequest(ownerArrivalOtp: String? = null): SosRequest {
        val depositAmt = (finance["depositAmount"] as? Number)?.toLong()
            ?: (pricingSnapshot?.get("baseDispatchFeeEgp") as? Number)?.toLong()
            ?: 150L
        val depositStatus = finance["depositStatus"] as? String ?: "LOCKED"
        val resolvedStatus = SosStatus.fromRaw(status)
        val waitlistMsg = if (resolvedStatus == SosStatus.WAITING) {
            waitlist?.get("busyMessageAr") as? String
        } else null
        return SosRequest(
            id = ticketId.ifBlank { id },
            vehicleLabel = vehicle["brandModel"] as? String ?: "سيارة خاصة",
            district = location["address"] as? String ?: "القاهرة الكبرى",
            landmark = location["address"] as? String ?: "",
            faultCategory = diagnosis["category"] as? String ?: "عطل عام",
            descriptionText = diagnosis["aiSummary"] as? String ?: "",
            aiDiagnosis = diagnosis["aiSummary"] as? String,
            aiSafetyTip = waitlistMsg,
            arrivalOtp = ownerArrivalOtp?.takeIf { it.length == 4 } ?: "••••",
            status = status,
            assignedTechName = assignedTechUid?.let { "فني معين (#${it.takeLast(4)})" },
            dispatchFeeEgp = depositAmt,
            escrowHeld = depositStatus == "LOCKED",
            warrantyActive = resolvedStatus == SosStatus.COMPLETED,
            latitude = (location["lat"] as? Number)?.toDouble(),
            longitude = (location["lng"] as? Number)?.toDouble(),
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }
}

@Keep
@IgnoreExtraProperties
data class SharedTicketMessage(
    @DocumentId val id: String = "",
    val messageId: String = "",
    val ticketId: String = "",
    val senderUid: String = "",
    val senderRole: String = "CUSTOMER",
    val text: String = "",
    val attachmentUrl: String? = null,
    val messageType: String = "TEXT",
    val flaggedFraud: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val readAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class KycSubmissionDoc(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val professionalId: String = "",
    val specialties: List<String> = emptyList(),
    val districts: List<String> = emptyList(),
    val documentRefs: List<String> = emptyList(),
    val status: String = "UNDER_REVIEW",
    @ServerTimestamp val submittedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InvoiceDoc(
    @DocumentId val id: String = "",
    val invoiceId: String = "",
    val ticketId: String = "",
    val customerUid: String = "",
    val technicianUid: String = "",
    val depositAmountEgp: Long = 0L,
    val repairAmountEgp: Long = 0L,
    val partsAmountEgp: Long = 0L,
    val vatEgp: Long = 0L,
    val totalEgp: Long = 0L,
    val status: String = "ISSUED",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DispatchConfigDoc(
    val version: Long = 1L,
    val customerWaitTimeoutSec: Long = 300L,
    val technicianResponseTimeoutSec: Long = 60L,
    val acceptanceTimeoutSec: Long = 90L,
    val reassignTimeoutSec: Long = 180L,
    val primaryAreaSearchSec: Long = 120L,
    val nearbyAreaSearchSec: Long = 180L,
    val maxTotalWaitSec: Long = 900L,
    val merchantResponseTimeoutSec: Long = 120L,
    val merchantPrepTimeoutSec: Long = 900L,
    val adminEscalationSec: Long = 300L,
    val heartbeatMaxStaleSec: Long = 180L,
    val autoExpandToNearby: Boolean = true,
    val busyMessageAr: String = "نعتذر، جميع الفنيين والصنايعية المتاحين في منطقتك مشغولون حاليًا. إدارة نجدة مصر تتابع طلبك وتهتم بتوفير الخدمة لك، ونعمل على إيجاد فني مناسب من خلال الخيارات المتاحة. سنقوم بإشعارك فور توفر الخدمة.",
    val busyMessageEn: String = "We apologize, all available technicians in your area are currently busy. Nagda Egypt operations are actively tracking your request and working to assign a suitable technician. We will notify you as soon as service becomes available.",
    val correlationId: String? = null
)

@Keep
@IgnoreExtraProperties
data class PricingConfigDoc(
    val version: Long = 1L,
    val currency: String = "EGP",
    val baseDispatchFeeEgp: Long = 150L,
    val scooterFeeEgp: Long = 45L,
    val perKmRateEgp: Long = 12L,
    val platformCommissionPct: Double = 12.0,
    val vatPct: Double = 14.0,
    val minOrderFeeEgp: Long = 80L,
    val maxOrderFeeEgp: Long = 25000L,
    val cancellationFeeAfterAcceptEgp: Long = 50L,
    val activeDiscountPct: Double = 0.0,
    val correlationId: String? = null
)

@Keep
@IgnoreExtraProperties
data class BrandConfigDoc(
    val version: Long = 1L,
    val dynamic: Map<String, Any> = emptyMap(),
    val rebuildRequiredAssets: List<String> = emptyList(),
    val correlationId: String? = null
)
