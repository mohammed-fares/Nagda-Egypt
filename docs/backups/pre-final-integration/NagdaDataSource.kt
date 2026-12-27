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
}
