package com.example.data

import kotlinx.coroutines.flow.Flow

interface NagdaDataSource {
    fun observeProfile(): Flow<UserProfile?>
    suspend fun ensureUserProfile(displayName: String, district: String = "مدينة نصر"): Result<Unit>
    suspend fun updateProfileFields(
        displayName: String? = null,
        phone: String? = null,
        district: String? = null,
        preferredRole: String? = null,
        kycStatus: String? = null,
        subscriptionTier: String? = null,
        walletDeltaEgp: Long? = null,
        currentWalletBalance: Long = 1250L
    ): Result<Unit>

    fun observeVehicles(): Flow<List<Vehicle>>
    suspend fun addVehicle(
        brand: String,
        model: String,
        year: Long,
        fuelType: String,
        plateNumber: String,
        color: String?
    ): Result<Unit>
    suspend fun updateVehicle(
        vehicleId: String,
        brand: String,
        model: String,
        year: Long,
        fuelType: String,
        plateNumber: String,
        color: String?
    ): Result<Unit>
    suspend fun deleteVehicle(vehicleId: String): Result<Unit>

    fun observeSosRequests(): Flow<List<SosRequest>>
    suspend fun createSosRequest(
        vehicleLabel: String,
        districtName: String,
        landmark: String,
        faultCategory: String,
        descriptionText: String,
        diagnosis: AiDiagnosisResult?,
        currentWalletBalance: Long,
        latitude: Double? = null,
        longitude: Double? = null,
        locationLink: String? = null,
        mediaSummary: String? = null,
        obdCodes: String? = null
    ): Result<String>
    suspend fun updateSosStatus(
        requestId: String,
        newStatus: SosStatus,
        repairTotalEgp: Long? = null,
        escrowHeld: Boolean? = null,
        warrantyActive: Boolean? = null,
        delayedFlag: Boolean? = null,
        assignedTechName: String? = null,
        assignedEtaMin: Long? = null
    ): Result<Unit>
    suspend fun rateSosRequest(requestId: String, rating: Int, comment: String): Result<Unit>

    fun observeChatMessages(): Flow<List<ChatMessage>>
    suspend fun sendChatMessage(requestId: String, senderRole: String, rawText: String): Result<Boolean>

    fun observeCampaigns(): Flow<List<MarketingCampaign>>
    suspend fun saveCampaign(
        topic: String,
        platform: String,
        targetDistrict: String,
        draft: AiMarketingDraft
    ): Result<Unit>
    suspend fun updateCampaignStatus(campaignId: String, status: CampaignStatus): Result<Unit>

    fun observeTransactions(): Flow<List<WalletTransaction>>
    suspend fun addWalletTransaction(
        title: String,
        amountEgp: Long,
        txType: String,
        referenceId: String
    ): Result<Unit>

    // --- Unified Cloud SOS, Shared Chat, Invoices & Merchant Contracts ---
    val isCloudBacked: Boolean get() = false
    val currentAuthUid: String? get() = null

    fun observeUnifiedSosTickets(): Flow<List<UnifiedSosTicket>> = kotlinx.coroutines.flow.flowOf(emptyList())
    fun observeAvailableSosTicketsForTech(): Flow<List<UnifiedSosTicket>> = kotlinx.coroutines.flow.flowOf(emptyList())
    fun observeAssignedSosTicketsForTech(): Flow<List<UnifiedSosTicket>> = kotlinx.coroutines.flow.flowOf(emptyList())
    fun observeAllSosTicketsForOps(): Flow<List<UnifiedSosTicket>> = kotlinx.coroutines.flow.flowOf(emptyList())
    fun observeTicketMessages(ticketId: String): Flow<List<SharedTicketMessage>> = kotlinx.coroutines.flow.flowOf(emptyList())
    fun observeArrivalSecretOtp(ticketId: String): Flow<String?> = kotlinx.coroutines.flow.flowOf(null)
    fun observeMyInvoices(): Flow<List<InvoiceDoc>> = kotlinx.coroutines.flow.flowOf(emptyList())
    fun observeMerchantProducts(merchantId: String): Flow<List<MerchantProductDoc>> = kotlinx.coroutines.flow.flowOf(emptyList())
    fun observeMerchantOrders(merchantId: String): Flow<List<MerchantOrderDoc>> = kotlinx.coroutines.flow.flowOf(emptyList())

    suspend fun callCreateUnifiedSosTicket(
        customerName: String,
        customerPhone: String,
        brandModel: String,
        plateNumber: String,
        lat: Double,
        lng: Double,
        address: String,
        category: String,
        aiSummary: String,
        idempotencyKey: String? = null
    ): Result<String> = Result.failure(UnsupportedOperationException("Unified SOS requires signed-in cloud mode."))

    suspend fun callTransitionUnifiedTicket(
        ticketId: String,
        nextStatus: SosStatus,
        note: String = ""
    ): Result<Unit> = Result.failure(UnsupportedOperationException("Unified SOS requires signed-in cloud mode."))

    suspend fun callSendUnifiedTicketMessage(
        ticketId: String,
        rawText: String
    ): Result<Boolean> = Result.failure(UnsupportedOperationException("Unified chat requires signed-in cloud mode."))

    suspend fun verifyArrivalAndReleaseDeposit(
        ticketId: String,
        enteredOtp: String
    ): Result<Boolean> = Result.failure(UnsupportedOperationException("Server OTP check requires signed-in cloud mode."))

    suspend fun callIssueInvoice(
        ticketId: String,
        repairAmountEgp: Int,
        partsAmountEgp: Int = 0,
        note: String = ""
    ): Result<String> = Result.failure(UnsupportedOperationException("Invoicing requires signed-in cloud mode."))

    suspend fun callSubmitKycSubmission(
        displayName: String,
        professionalId: String,
        specialties: List<String> = emptyList(),
        districts: List<String> = emptyList()
    ): Result<String> = Result.failure(UnsupportedOperationException("KYC submission requires signed-in cloud mode."))

    suspend fun callUpdateTechnicianAvailability(
        availabilityState: String,
        districts: List<String> = emptyList(),
        specialties: List<String> = emptyList(),
        vehicleMode: String = ""
    ): Result<String> = Result.failure(UnsupportedOperationException("Availability sync requires signed-in cloud mode."))

    suspend fun callCreateMerchantOrderAtomic(
        merchantId: String,
        productId: String,
        qty: Int,
        relatedTicketId: String? = null,
        idempotencyKey: String? = null
    ): Result<String> = Result.failure(UnsupportedOperationException("Merchant orders require signed-in cloud mode."))

    suspend fun syncMerchantProduct(item: MerchantCatalogItem): Result<Unit> =
        Result.failure(UnsupportedOperationException("Merchant sync requires signed-in cloud mode."))

    suspend fun updateMerchantOrderStatus(
        merchantId: String,
        orderId: String,
        nextStatus: String
    ): Result<Unit> = Result.failure(UnsupportedOperationException("Merchant orders require signed-in cloud mode."))
}
