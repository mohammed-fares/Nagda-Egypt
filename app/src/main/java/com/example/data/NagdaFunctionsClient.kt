package com.example.data

import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Typed client wrapper for Nagda Egypt Firebase Cloud Functions (us-central1).
 * Centralizes Customer, Technician, Shared Chat, KYC, and Invoicing server calls.
 */
class NagdaFunctionsClient(
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance("us-central1")
) {
    suspend fun createSosTicket(
        customerName: String,
        customerPhone: String,
        brandModel: String,
        plateNumber: String,
        lat: Double,
        lng: Double,
        address: String,
        category: String,
        aiSummary: String,
        depositAmount: Int = 150,
        idempotencyKey: String? = null
    ): Result<String> = callMap(
        name = "createSosTicket",
        payload = buildMap {
            put("customerName", customerName)
            put("customerPhone", customerPhone)
            put("brandModel", brandModel)
            put("plateNumber", plateNumber)
            put("lat", lat)
            put("lng", lng)
            put("address", address)
            put("category", category)
            put("aiSummary", aiSummary)
            put("depositAmount", depositAmount)
            if (!idempotencyKey.isNullOrBlank()) put("idempotencyKey", idempotencyKey)
        }
    ).mapCatching { data ->
        (data["ticketId"] as? String)?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("لم يُرجع الخادم رقم بلاغ صالحاً.")
    }

    suspend fun transitionSosTicket(
        ticketId: String,
        nextStatus: SosStatus,
        note: String = ""
    ): Result<Unit> = callMap(
        name = "transitionSosTicket",
        payload = mapOf(
            "ticketId" to ticketId,
            "nextStatus" to nextStatus.name,
            "note" to note.take(200)
        )
    ).map { }

    suspend fun verifyArrivalAndReleaseDeposit(
        ticketId: String,
        enteredOtp: String
    ): Result<Boolean> = callMap(
        name = "verifyArrivalAndReleaseDeposit",
        payload = mapOf(
            "ticketId" to ticketId,
            "enteredOtp" to enteredOtp.trim()
        )
    ).map { data ->
        data["verified"] as? Boolean ?: false
    }

    suspend fun sendTicketMessage(
        ticketId: String,
        text: String,
        messageType: String = "TEXT"
    ): Result<Boolean> = callMap(
        name = "sendTicketMessage",
        payload = mapOf(
            "ticketId" to ticketId,
            "text" to text.trim(),
            "messageType" to messageType
        )
    ).map { data ->
        data["flaggedFraud"] as? Boolean ?: false
    }

    suspend fun submitKycSubmission(
        displayName: String,
        professionalId: String,
        specialties: List<String>,
        districts: List<String>
    ): Result<String> = callMap(
        name = "submitKycSubmission",
        payload = mapOf(
            "displayName" to displayName,
            "professionalId" to professionalId,
            "specialties" to specialties,
            "districts" to districts
        )
    ).map { data ->
        data["status"] as? String ?: "UNDER_REVIEW"
    }

    suspend fun issueInvoice(
        ticketId: String,
        repairAmountEgp: Int,
        partsAmountEgp: Int = 0,
        note: String = ""
    ): Result<String> = callMap(
        name = "issueInvoice",
        payload = mapOf(
            "ticketId" to ticketId,
            "repairAmountEgp" to repairAmountEgp,
            "partsAmountEgp" to partsAmountEgp,
            "note" to note
        )
    ).mapCatching { data ->
        (data["invoiceId"] as? String)?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("تعذر إصدار رقم الفاتورة.")
    }

    suspend fun reservePhoneIdentity(
        rawPhone: String,
        accountRole: String = "CUSTOMER"
    ): Result<String> = callMap(
        name = "reservePhoneIdentity",
        payload = mapOf(
            "rawPhone" to rawPhone.trim(),
            "accountRole" to accountRole.uppercase()
        )
    ).mapCatching { data ->
        (data["e164"] as? String)?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("تعذر توحيد رقم الهاتف على الخادم.")
    }

    suspend fun updateTechnicianAvailability(
        availabilityState: String,
        districts: List<String> = emptyList(),
        specialties: List<String> = emptyList(),
        vehicleMode: String = ""
    ): Result<String> = callMap(
        name = "updateTechnicianAvailability",
        payload = mapOf(
            "availabilityState" to availabilityState.uppercase(),
            "districts" to districts,
            "specialties" to specialties,
            "vehicleMode" to vehicleMode
        )
    ).map { data ->
        data["availabilityState"] as? String ?: availabilityState.uppercase()
    }

    suspend fun createMerchantOrderAtomic(
        merchantId: String,
        productId: String,
        qty: Int,
        relatedTicketId: String? = null,
        idempotencyKey: String? = null
    ): Result<String> = callMap(
        name = "createMerchantOrderAtomic",
        payload = buildMap {
            put("merchantId", merchantId)
            put("productId", productId)
            put("qty", qty)
            if (!relatedTicketId.isNullOrBlank()) put("relatedTicketId", relatedTicketId)
            if (!idempotencyKey.isNullOrBlank()) put("idempotencyKey", idempotencyKey)
        }
    ).mapCatching { data ->
        (data["orderId"] as? String)?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("تعذر إنشاء طلب الشراء على الخادم.")
    }

    suspend fun checkActiveSosGuard(): Result<Map<*, *>> = callMap(
        name = "checkActiveSosGuard",
        payload = emptyMap()
    )

    suspend fun reportTechnicianDelay(
        ticketId: String,
        problemDescription: String
    ): Result<Map<*, *>> = callMap(
        name = "reportTechnicianDelay",
        payload = mapOf(
            "ticketId" to ticketId,
            "problemDescription" to problemDescription.take(1000)
        )
    )

    suspend fun customerExtendArrivalBy5Min(
        ticketId: String,
        reason: String = "منح العميل 5 دقائق إضافية بناءً على تواصل الفني"
    ): Result<Map<*, *>> = callMap(
        name = "customerExtendArrivalBy5Min",
        payload = mapOf(
            "ticketId" to ticketId,
            "reason" to reason.take(200)
        )
    )

    suspend fun cancelSosAfterDeadline(
        ticketId: String,
        reason: String = "TECHNICIAN_DEADLINE_EXPIRED"
    ): Result<Map<*, *>> = callMap(
        name = "cancelSosAfterDeadline",
        payload = mapOf(
            "ticketId" to ticketId,
            "reason" to reason.take(120)
        )
    )

    suspend fun submitLateArrivalExcuse(
        ticketId: String,
        reasonCode: String,
        description: String,
        evidenceRef: String = "",
        lat: Double? = null,
        lng: Double? = null
    ): Result<Map<*, *>> = callMap(
        name = "submitLateArrivalExcuse",
        payload = buildMap {
            put("ticketId", ticketId)
            put("reasonCode", reasonCode.uppercase())
            put("description", description.take(1000))
            if (evidenceRef.isNotBlank()) put("evidenceRef", evidenceRef.take(300))
            if (lat != null) put("lat", lat)
            if (lng != null) put("lng", lng)
        }
    )

    suspend fun requestWhatsAppOtp(
        rawPhone: String,
        purpose: String = "PHONE_VERIFICATION"
    ): Result<Map<*, *>> = callMap(
        name = "requestWhatsAppOtp",
        payload = mapOf(
            "rawPhone" to rawPhone.trim(),
            "purpose" to purpose.uppercase(),
            "channel" to "WHATSAPP"
        )
    )

    suspend fun verifyWhatsAppOtp(
        code: String,
        purpose: String = "PHONE_VERIFICATION"
    ): Result<Map<*, *>> = callMap(
        name = "verifyWhatsAppOtp",
        payload = mapOf(
            "code" to code.trim(),
            "purpose" to purpose.uppercase()
        )
    )

    suspend fun createPaymentIntent(
        ticketId: String,
        idempotencyKey: String? = null
    ): Result<Map<*, *>> = callMap(
        name = "createPaymentIntent",
        payload = buildMap {
            put("ticketId", ticketId)
            if (!idempotencyKey.isNullOrBlank()) put("idempotencyKey", idempotencyKey)
        }
    )

    suspend fun getAvailableSosTickets(): Result<Map<*, *>> = callMap(
        name = "getAvailableSosTickets",
        payload = emptyMap()
    )

    suspend fun requestWalletWithdrawal(
        amountEgp: Int,
        method: String = "INSTAPAY",
        destinationHint: String = "",
        idempotencyKey: String
    ): Result<Map<*, *>> = callMap(
        name = "requestWalletWithdrawal",
        payload = mapOf(
            "amountEgp" to amountEgp,
            "method" to method.uppercase(),
            "destinationHint" to destinationHint.take(80),
            "idempotencyKey" to idempotencyKey
        )
    )

    suspend fun registerDeviceToken(
        token: String,
        deviceId: String,
        role: String
    ): Result<Map<*, *>> = callMap(
        name = "registerDeviceToken",
        payload = mapOf(
            "token" to token,
            "deviceId" to deviceId,
            "platform" to "ANDROID",
            "role" to role.uppercase()
        )
    )

    suspend fun requestWhatsAppAuthOtp(
        rawPhone: String,
        countryCode: String = "+20",
        mode: String = "REGISTER",
        fullName: String = "",
        requestedRole: String = "CUSTOMER"
    ): Result<Map<*, *>> = callMap(
        name = "requestWhatsAppAuthOtp",
        payload = mapOf(
            "rawPhone" to rawPhone.trim(),
            "countryCode" to countryCode.trim(),
            "mode" to mode.uppercase(),
            "fullName" to fullName.trim(),
            "requestedRole" to requestedRole.uppercase(),
            "channel" to "WHATSAPP"
        )
    )

    suspend fun verifyWhatsAppAuthOtp(
        challengeId: String,
        code: String,
        storeName: String = "",
        commercialReg: String = "",
        taxNumber: String = ""
    ): Result<Map<*, *>> = callMap(
        name = "verifyWhatsAppAuthOtp",
        payload = buildMap {
            put("challengeId", challengeId.trim())
            put("code", code.trim())
            if (storeName.isNotBlank()) put("storeName", storeName.trim())
            if (commercialReg.isNotBlank()) put("commercialReg", commercialReg.trim())
            if (taxNumber.isNotBlank()) put("taxNumber", taxNumber.trim())
        }
    )

    suspend fun completeAccountProfileAfterAuth(
        displayName: String = "",
        district: String = "مدينة نصر",
        requestedRole: String = "CUSTOMER",
        storeName: String = "",
        commercialReg: String = "",
        taxNumber: String = "",
        providerLabel: String = ""
    ): Result<Map<*, *>> = callMap(
        name = "completeAccountProfileAfterAuth",
        payload = buildMap {
            if (displayName.isNotBlank()) put("displayName", displayName.trim())
            put("district", district.trim().ifBlank { "مدينة نصر" })
            put("requestedRole", requestedRole.uppercase())
            if (storeName.isNotBlank()) put("storeName", storeName.trim())
            if (commercialReg.isNotBlank()) put("commercialReg", commercialReg.trim())
            if (taxNumber.isNotBlank()) put("taxNumber", taxNumber.trim())
            if (providerLabel.isNotBlank()) put("providerLabel", providerLabel.trim())
        }
    )

    private suspend fun callMap(
        name: String,
        payload: Map<String, Any>
    ): Result<Map<*, *>> {
        return try {
            val res = functions.getHttpsCallable(name).call(payload).await()
            val map = res.data as? Map<*, *> ?: emptyMap<String, Any>()
            Result.success(map)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
