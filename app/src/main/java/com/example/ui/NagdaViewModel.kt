package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.QrCodeUtils
import com.example.data.AiDiagnosisResult
import com.example.data.AiMarketingDraft
import com.example.data.AppEdition
import com.example.data.CampaignStatus
import com.example.data.CampaignType
import com.example.data.ChatMessage
import com.example.data.InvoiceDoc
import com.example.data.MarketingCampaign
import com.example.data.MarketingOptimizationAdvice
import com.example.data.MerchantCatalogItem
import com.example.data.MerchantOrderDoc
import com.example.data.MerchantProductDoc
import com.example.data.NagdaAiService
import com.example.data.NagdaDataSource
import com.example.data.SharedTicketMessage
import com.example.data.SosRequest
import com.example.data.SosStatus
import com.example.data.SubscriptionTier
import com.example.data.TechCandidate
import com.example.data.UiState
import com.example.data.UnifiedSosTicket
import com.example.data.UserProfile
import com.example.data.Vehicle
import com.example.data.WalletTransaction
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "NagdaViewModel"

@OptIn(ExperimentalCoroutinesApi::class)
class NagdaViewModel(
    private val repository: NagdaDataSource,
    private val aiService: NagdaAiService,
    private val currentDisplayName: String,
    initialEdition: AppEdition = AppEdition.CUSTOMER,
    initialVerifiedRole: String = "CUSTOMER"
) : ViewModel() {

    private val _activeEdition = MutableStateFlow(initialEdition)
    val activeEdition: StateFlow<AppEdition> = _activeEdition.asStateFlow()

    private val _verifiedRole = MutableStateFlow(initialVerifiedRole)
    val verifiedRole: StateFlow<String> = _verifiedRole.asStateFlow()

    private val _syncTrigger = MutableStateFlow(0)
    private val _selectedChatTicketId = MutableStateFlow<String?>(null)

    private val _inFlightKeys = MutableStateFlow<Set<String>>(emptySet())
    val inFlightKeys: StateFlow<Set<String>> = _inFlightKeys.asStateFlow()

    private val _syncErrorMessage = MutableStateFlow<String?>(null)
    val syncErrorMessage: StateFlow<String?> = _syncErrorMessage.asStateFlow()

    private var pendingSosIdempotencyKey: String? = null
    private val _ownerOtpCache = MutableStateFlow<Map<String, String>>(emptyMap())

    private fun <T> Flow<T>.asUiStateFlow(): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                val msg = rootError.localizedMessage ?: "تعذر مزامنة البيانات حالياً"
                _syncErrorMessage.value = msg
                emit(UiState.Error(msg))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val profileState: StateFlow<UiState<UserProfile?>> = _syncTrigger
        .flatMapLatest { repository.observeProfile() }
        .asUiStateFlow()

    val vehiclesState: StateFlow<UiState<List<Vehicle>>> = _syncTrigger
        .flatMapLatest { repository.observeVehicles() }
        .asUiStateFlow()

    // Legacy local/compat streams — retained until full migration confirmation on all environments.
    val sosRequestsState: StateFlow<UiState<List<SosRequest>>> = _syncTrigger
        .flatMapLatest { repository.observeSosRequests() }
        .asUiStateFlow()

    val chatMessagesState: StateFlow<UiState<List<ChatMessage>>> = _syncTrigger
        .flatMapLatest { repository.observeChatMessages() }
        .asUiStateFlow()

    val campaignsState: StateFlow<UiState<List<MarketingCampaign>>> = _syncTrigger
        .flatMapLatest { repository.observeCampaigns() }
        .asUiStateFlow()

    val transactionsState: StateFlow<UiState<List<WalletTransaction>>> = _syncTrigger
        .flatMapLatest { repository.observeTransactions() }
        .asUiStateFlow()

    val invoicesState: StateFlow<UiState<List<InvoiceDoc>>> = _syncTrigger
        .flatMapLatest { repository.observeMyInvoices() }
        .asUiStateFlow()

    val merchantProductsState: StateFlow<UiState<List<MerchantProductDoc>>> = _syncTrigger
        .flatMapLatest {
            if (repository.isCloudBacked && !repository.currentAuthUid.isNullOrBlank()) {
                repository.observeMerchantProducts(repository.currentAuthUid.orEmpty())
            } else {
                flowOf(emptyList())
            }
        }
        .asUiStateFlow()

    val merchantOrdersState: StateFlow<UiState<List<MerchantOrderDoc>>> = _syncTrigger
        .flatMapLatest {
            if (repository.isCloudBacked && !repository.currentAuthUid.isNullOrBlank()) {
                repository.observeMerchantOrders(repository.currentAuthUid.orEmpty())
            } else {
                flowOf(emptyList())
            }
        }
        .asUiStateFlow()

    /** Role-aware unified SOS stream reading exclusively from central sos_tickets. */
    val unifiedSosTicketsState: StateFlow<UiState<List<UnifiedSosTicket>>> =
        combine(_activeEdition, _verifiedRole, _syncTrigger) { edition, role, _ -> edition to role }
            .flatMapLatest { (edition, role) ->
                if (!repository.isCloudBacked) {
                    flowOf(emptyList())
                } else {
                    when (edition) {
                        AppEdition.TECHNICIAN -> {
                            val assigned = repository.observeAssignedSosTicketsForTech()
                                .catch { err ->
                                    if (err is CancellationException) throw err
                                    _syncErrorMessage.value = "تعذر تحميل المهام المسندة: ${err.localizedMessage}"
                                    emit(emptyList())
                                }
                            val available = repository.observeAvailableSosTicketsForTech()
                                .catch { err ->
                                    if (err is CancellationException) throw err
                                    _syncErrorMessage.value = "عرض البلاغات المتاحة يتطلب حساب فني موثّق (KYC)."
                                    emit(emptyList())
                                }
                            combine(assigned, available) { a, b ->
                                (a + b)
                                    .distinctBy { it.ticketId.ifBlank { it.id } }
                                    .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                            }
                        }
                        AppEdition.ADMIN -> {
                            val isOpsRole = role in setOf(
                                "ADMIN", "SUPER_ADMIN", "OWNER", "OPERATIONS",
                                "EXECUTIVE_MANAGER", "DEPARTMENT_MANAGER", "SUPPORT"
                            )
                            if (isOpsRole) {
                                repository.observeAllSosTicketsForOps()
                            } else {
                                repository.observeUnifiedSosTickets()
                            }
                        }
                        AppEdition.CUSTOMER, AppEdition.MERCHANT -> repository.observeUnifiedSosTickets()
                    }
                }
            }
            .asUiStateFlow()

    private val unifiedMessagesMap = MutableStateFlow<Map<String, List<SharedTicketMessage>>>(emptyMap())

    /**
     * Primary SOS stream used by ALL Compose screens.
     * - Cloud signed-in sessions: ALWAYS uses central sos_tickets (unifiedSosTicketsState).
     * - Guest local preview sessions: uses SharedPreferences-backed LocalGuestRepository.
     */
    val displaySosRequestsState: StateFlow<UiState<List<SosRequest>>> =
        if (repository.isCloudBacked) {
            combine(unifiedSosTicketsState, _ownerOtpCache) { state, otpCache ->
                val myUid = repository.currentAuthUid
                when (state) {
                    is UiState.Success -> {
                        val mapped = state.data.map { doc ->
                            val id = doc.ticketId.ifBlank { doc.id }
                            val ownerOtp = if (!myUid.isNullOrBlank() && doc.ownerUid == myUid) otpCache[id] else null
                            doc.toDisplaySosRequest(ownerArrivalOtp = ownerOtp)
                        }
                        UiState.Success(mapped)
                    }
                    is UiState.Error -> state
                    UiState.Loading -> UiState.Loading
                    UiState.Idle -> UiState.Idle
                }
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Success(emptyList())
            )
        } else {
            sosRequestsState
        }

    /**
     * Primary shared chat stream used by ALL Compose screens.
     * - Cloud signed-in sessions: merges sos_tickets/{id}/messages threads.
     * - Guest local preview sessions: uses LocalGuestRepository local chat.
     */
    val displayChatMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        if (repository.isCloudBacked) {
            unifiedMessagesMap
                .map<Map<String, List<SharedTicketMessage>>, UiState<List<ChatMessage>>> { byTicket ->
                    val merged = byTicket.values.flatten()
                        .sortedBy { it.createdAt?.seconds ?: 0L }
                        .map { m ->
                            ChatMessage(
                                id = m.messageId.ifBlank { m.id },
                                requestId = m.ticketId,
                                senderRole = m.senderRole,
                                text = m.text,
                                flaggedFraud = m.flaggedFraud,
                                createdAt = m.createdAt
                            )
                        }
                    UiState.Success(merged)
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(5000L),
                    initialValue = UiState.Success(emptyList())
                )
        } else {
            chatMessagesState
        }

    private val _selectedDistrict = MutableStateFlow("مدينة نصر")
    val selectedDistrict: StateFlow<String> = _selectedDistrict.asStateFlow()

    private val _diagnosisState = MutableStateFlow<UiState<AiDiagnosisResult>>(UiState.Idle)
    val diagnosisState: StateFlow<UiState<AiDiagnosisResult>> = _diagnosisState.asStateFlow()

    private val _marketingDraftState = MutableStateFlow<UiState<AiMarketingDraft>>(UiState.Idle)
    val marketingDraftState: StateFlow<UiState<AiMarketingDraft>> = _marketingDraftState.asStateFlow()

    private val _optimizationState = MutableStateFlow<UiState<MarketingOptimizationAdvice>>(UiState.Idle)
    val optimizationState: StateFlow<UiState<MarketingOptimizationAdvice>> = _optimizationState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentDisplayName)
                .onFailure { _snackbarEvents.tryEmit("تعذر تهيئة الملف الشخصي: ${it.localizedMessage}") }
        }
        if (repository.isCloudBacked) {
            startOwnerOtpWatcher()
            startUnifiedChatWatcher()
        }
    }

    private fun startOwnerOtpWatcher() {
        viewModelScope.launch {
            unifiedSosTicketsState
                .map { state ->
                    val myUid = repository.currentAuthUid
                    if (state is UiState.Success && !myUid.isNullOrBlank()) {
                        state.data.firstOrNull { it.ownerUid == myUid && !it.statusEnum.isTerminal }
                            ?.let { it.ticketId.ifBlank { it.id } }
                    } else null
                }
                .flatMapLatest { activeOwnedTicketId ->
                    if (activeOwnedTicketId.isNullOrBlank()) {
                        flowOf(null to null)
                    } else {
                        repository.observeArrivalSecretOtp(activeOwnedTicketId)
                            .map { otp -> activeOwnedTicketId to otp }
                            .catch { err ->
                                if (err is CancellationException) throw err
                                emit(activeOwnedTicketId to null)
                            }
                    }
                }
                .collect { (ticketId, otp) ->
                    if (!ticketId.isNullOrBlank() && !otp.isNullOrBlank()) {
                        _ownerOtpCache.value = _ownerOtpCache.value + (ticketId to otp)
                    }
                }
        }
    }

    private fun startUnifiedChatWatcher() {
        viewModelScope.launch {
            combine(_selectedChatTicketId, unifiedSosTicketsState, _syncTrigger) { selected, state, _ ->
                val list = (state as? UiState.Success)?.data.orEmpty()
                selected ?: list.firstOrNull { !it.statusEnum.isTerminal }?.let { it.ticketId.ifBlank { it.id } }
                    ?: list.firstOrNull()?.let { it.ticketId.ifBlank { it.id } }
            }.flatMapLatest { ticketId ->
                if (ticketId.isNullOrBlank()) {
                    flowOf(null to emptyList())
                } else {
                    repository.observeTicketMessages(ticketId)
                        .map { msgs -> ticketId to msgs }
                        .catch { err ->
                            if (err is CancellationException) throw err
                            _syncErrorMessage.value = "تعذر مزامنة المحادثة المشتركة: ${err.localizedMessage}"
                            emit(ticketId to emptyList())
                        }
                }
            }.collect { (ticketId, msgs) ->
                if (!ticketId.isNullOrBlank()) {
                    unifiedMessagesMap.value = unifiedMessagesMap.value + (ticketId to msgs)
                }
            }
        }
    }

    fun setActiveSessionContext(edition: AppEdition, verifiedRole: String) {
        _activeEdition.value = edition
        _verifiedRole.value = verifiedRole
    }

    fun selectActiveChatTicket(ticketId: String?) {
        _selectedChatTicketId.value = ticketId
    }

    fun retrySync() {
        _syncErrorMessage.value = null
        _syncTrigger.value = _syncTrigger.value + 1
        _snackbarEvents.tryEmit("جاري إعادة الاتصال ومزامنة البيانات من الخادم...")
    }

    fun dismissSyncError() {
        _syncErrorMessage.value = null
    }

    private fun tryAcquireActionLock(key: String): Boolean {
        if (key in _inFlightKeys.value) return false
        _inFlightKeys.value = _inFlightKeys.value + key
        return true
    }

    private fun releaseActionLock(key: String) {
        _inFlightKeys.value = _inFlightKeys.value - key
    }

    fun selectDistrict(district: String) {
        _selectedDistrict.value = district
        viewModelScope.launch {
            repository.updateProfileFields(district = district)
        }
    }

    fun updatePreferredRole(roleKey: String) {
        viewModelScope.launch {
            repository.updateProfileFields(preferredRole = roleKey)
        }
    }

    fun updateProfileIdentity(displayName: String, phone: String, district: String) {
        val cleanDistrict = district.ifBlank { _selectedDistrict.value }
        _selectedDistrict.value = cleanDistrict
        viewModelScope.launch {
            repository.updateProfileFields(
                displayName = displayName.trim().takeIf { it.isNotEmpty() },
                phone = phone.trim().takeIf { it.isNotEmpty() },
                district = cleanDistrict
            ).onSuccess {
                _snackbarEvents.tryEmit("تم حفظ بيانات الملف الشخصي بنجاح ✅")
            }.onFailure {
                _snackbarEvents.tryEmit("تم الحفظ محلياً — تعذر التزامن السحابي: ${it.localizedMessage}")
            }
        }
    }

    fun notifyMessage(msg: String) {
        _snackbarEvents.tryEmit(msg)
    }

    fun clearDiagnosis() {
        _diagnosisState.value = UiState.Idle
    }

    fun clearMarketingDraft() {
        _marketingDraftState.value = UiState.Idle
    }

    // --- AI Diagnosis ---
    fun runAiDiagnosis(
        description: String,
        faultCategory: String,
        vehicleLabel: String,
        photoBitmap: Bitmap?
    ) {
        val cleanDesc = description.trim().ifBlank { "المشكلة المحددة: $faultCategory في السيارة" }
        _diagnosisState.value = UiState.Loading
        viewModelScope.launch {
            try {
                val result = aiService.diagnoseBreakdown(
                    description = cleanDesc,
                    faultCategory = faultCategory,
                    vehicleLabel = vehicleLabel.ifBlank { "سيارة خاصة" },
                    district = _selectedDistrict.value,
                    photoBitmap = photoBitmap
                )
                _diagnosisState.value = UiState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Diagnosis timed out", e)
                _diagnosisState.value = UiState.Error("انتهت مهلة تحليل الذكاء الاصطناعي. حاول مرة أخرى.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Diagnosis failed", e)
                _diagnosisState.value = UiState.Error(e.localizedMessage ?: "تعذر تحليل العطل بالذكاء الاصطناعي.")
            }
        }
    }

    // --- AI Marketing Studio ---
    fun generateMarketingContent(
        topic: String,
        platform: String,
        targetDistrict: String,
        preferredMode: CampaignType? = null,
        targetAudience: String = "أصحاب السيارات الخاصة",
        budgetEgp: Int = 500
    ) {
        if (topic.isBlank()) {
            _snackbarEvents.tryEmit("اكتب فكرة الحملة أو العرض أولاً.")
            return
        }
        _marketingDraftState.value = UiState.Loading
        viewModelScope.launch {
            try {
                val draft = aiService.generateMarketingCampaign(
                    topic = topic.trim(),
                    platform = platform,
                    targetDistrict = targetDistrict,
                    preferredMode = preferredMode,
                    targetAudience = targetAudience,
                    budgetEgp = budgetEgp
                )
                _marketingDraftState.value = UiState.Success(draft)
                repository.saveCampaign(topic, platform, targetDistrict, draft)
                    .onSuccess { _snackbarEvents.tryEmit("تم توليد الحملة وحفظها في السجل ✅") }
                    .onFailure { _snackbarEvents.tryEmit("تم التوليد ولكن تعذر الحفظ: ${it.localizedMessage}") }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Marketing generation timed out", e)
                _marketingDraftState.value = UiState.Error("انتهت مهلة توليد المحتوى. يرجى المحاولة مجدداً.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Marketing generation failed", e)
                _marketingDraftState.value = UiState.Error(e.localizedMessage ?: "تعذر توليد المحتوى التسويقي.")
            }
        }
    }

    fun optimizeCampaign(campaign: MarketingCampaign, performanceNotes: String) {
        _optimizationState.value = UiState.Loading
        viewModelScope.launch {
            try {
                val advice = aiService.optimizeCampaignStrategy(campaign, performanceNotes)
                _optimizationState.value = UiState.Success(advice)
                _snackbarEvents.tryEmit("تم تحليل الحملة وإعداد توصيات التحسين الذكي ✅")
            } catch (e: TimeoutCancellationException) {
                _optimizationState.value = UiState.Error("انتهت مهلة تحليل الحملة. حاول مرة أخرى.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _optimizationState.value = UiState.Error(e.localizedMessage ?: "تعذر تحسين الحملة حالياً.")
            }
        }
    }

    fun updateCampaignStatus(campaignId: String, status: CampaignStatus) {
        viewModelScope.launch {
            repository.updateCampaignStatus(campaignId, status)
                .onSuccess { _snackbarEvents.tryEmit("تم تحديث حالة الحملة إلى: ${status.labelAr}") }
                .onFailure { _snackbarEvents.tryEmit("فشل تحديث الحملة: ${it.localizedMessage}") }
        }
    }

    // --- Vehicles ---
    fun addVehicle(brand: String, model: String, year: Long, fuelType: String, plateNumber: String, color: String?) {
        if (brand.isBlank() || model.isBlank() || plateNumber.isBlank()) {
            _snackbarEvents.tryEmit("يرجى استكمال الماركة والموديل ورقم اللوحة.")
            return
        }
        viewModelScope.launch {
            repository.addVehicle(brand, model, year, fuelType, plateNumber, color)
                .onSuccess { _snackbarEvents.tryEmit("تمت إضافة السيارة بنجاح") }
                .onFailure { _snackbarEvents.tryEmit("تعذر إضافة السيارة: ${it.localizedMessage}") }
        }
    }

    fun updateVehicle(
        vehicleId: String,
        brand: String,
        model: String,
        year: Long,
        fuelType: String,
        plateNumber: String,
        color: String?
    ) {
        if (brand.isBlank() || model.isBlank() || plateNumber.isBlank()) {
            _snackbarEvents.tryEmit("يرجى استكمال الماركة والموديل ورقم اللوحة.")
            return
        }
        viewModelScope.launch {
            repository.updateVehicle(vehicleId, brand, model, year, fuelType, plateNumber, color)
                .onSuccess { _snackbarEvents.tryEmit("تم تحديث بيانات السيارة بنجاح ✅") }
                .onFailure { _snackbarEvents.tryEmit("تعذر تحديث السيارة: ${it.localizedMessage}") }
        }
    }

    fun deleteVehicle(vehicleId: String) {
        viewModelScope.launch {
            repository.deleteVehicle(vehicleId)
                .onSuccess { _snackbarEvents.tryEmit("تم حذف السيارة") }
                .onFailure { _snackbarEvents.tryEmit("فشل الحذف: ${it.localizedMessage}") }
        }
    }

    // --- Unified SOS Requests (Idempotent & Server-Verified in Cloud Mode) ---
    fun createSosTicket(
        vehicleLabel: String,
        landmark: String,
        faultCategory: String,
        descriptionText: String,
        latitude: Double? = null,
        longitude: Double? = null,
        locationLink: String? = null,
        mediaSummary: String? = null,
        obdCodes: String? = null
    ) {
        val ongoingStatuses = setOf(
            SosStatus.WAITING,
            SosStatus.SEARCHING,
            SosStatus.ASSIGNED,
            SosStatus.ACCEPTED,
            SosStatus.ARRIVED,
            SosStatus.IN_PROGRESS
        )
        val existingOngoing = ((displaySosRequestsState.value as? UiState.Success)?.data
            ?: (sosRequestsState.value as? UiState.Success)?.data)
            ?.firstOrNull { it.statusEnum in ongoingStatuses }
        if (existingOngoing != null) {
            _snackbarEvents.tryEmit("لديك طلب إغاثة قائم بالفعل (${existingOngoing.statusEnum.labelAr}). لا يمكنك إنشاء طلب جديد حتى انتهاء أو إلغاء الطلب الحالي.")
            return
        }

        val lockKey = "create_sos"
        if (!tryAcquireActionLock(lockKey)) {
            _snackbarEvents.tryEmit("جاري إرسال بلاغ الاستغاثة بالفعل، يرجى الانتظار.")
            return
        }
        val currentBalance = (profileState.value as? UiState.Success)?.data?.walletBalanceEgp ?: 0L
        val diagnosis = (_diagnosisState.value as? UiState.Success)?.data
        val profile = (profileState.value as? UiState.Success)?.data
        val vehicles = (vehiclesState.value as? UiState.Success)?.data.orEmpty()
        val plate = vehicles.firstOrNull()?.plateNumber?.ifBlank { "غير محدد" } ?: "غير محدد"

        viewModelScope.launch {
            try {
                if (repository.isCloudBacked) {
                    val idemKey = pendingSosIdempotencyKey
                        ?: "t_${UUID.randomUUID().toString().replace("-", "").take(20)}".also {
                            pendingSosIdempotencyKey = it
                        }
                    repository.callCreateUnifiedSosTicket(
                        customerName = profile?.displayName ?: currentDisplayName,
                        customerPhone = profile?.phone.orEmpty(),
                        brandModel = vehicleLabel,
                        plateNumber = plate,
                        lat = latitude ?: 30.05,
                        lng = longitude ?: 31.34,
                        address = landmark.ifBlank { _selectedDistrict.value },
                        category = faultCategory,
                        aiSummary = diagnosis?.diagnosisSummary ?: descriptionText,
                        idempotencyKey = idemKey
                    ).onSuccess { ticketId ->
                        pendingSosIdempotencyKey = null
                        _selectedChatTicketId.value = ticketId
                        _syncErrorMessage.value = null
                        _snackbarEvents.tryEmit("تم إنشاء البلاغ الموحد #$ticketId في الخادم المركزي ✅")
                        _diagnosisState.value = UiState.Idle
                    }.onFailure { err ->
                        _syncErrorMessage.value = err.localizedMessage ?: "تعذر الاتصال بالخادم عند إنشاء البلاغ."
                        _snackbarEvents.tryEmit("تعذر إنشاء البلاغ عبر الخادم (يمكنك إعادة المحاولة دون تكرار): ${err.localizedMessage}")
                    }
                } else {
                    repository.createSosRequest(
                        vehicleLabel = vehicleLabel,
                        districtName = _selectedDistrict.value,
                        landmark = landmark,
                        faultCategory = faultCategory,
                        descriptionText = descriptionText,
                        diagnosis = diagnosis,
                        currentWalletBalance = currentBalance,
                        latitude = latitude,
                        longitude = longitude,
                        locationLink = locationLink,
                        mediaSummary = mediaSummary,
                        obdCodes = obdCodes
                    ).onSuccess {
                        _snackbarEvents.tryEmit("بدأ البحث عن أقرب فني متخصص في ${_selectedDistrict.value}…")
                        _diagnosisState.value = UiState.Idle
                    }.onFailure {
                        _snackbarEvents.tryEmit("تعذر إرسال نداء الاستغاثة: ${it.localizedMessage}")
                    }
                }
            } finally {
                releaseActionLock(lockKey)
            }
        }
    }

    /** Server-verified technician claim/transition on central sos_tickets (prevents double assignment). */
    fun transitionUnifiedTicketAsServer(ticketId: String, nextStatus: SosStatus, note: String = "") {
        if (!repository.isCloudBacked) return
        val lockKey = "tr_${ticketId}_${nextStatus.name}"
        if (!tryAcquireActionLock(lockKey)) return
        viewModelScope.launch {
            try {
                repository.callTransitionUnifiedTicket(ticketId, nextStatus, note)
                    .onSuccess { _snackbarEvents.tryEmit("تم تحديث حالة البلاغ إلى ${nextStatus.labelAr} ✅") }
                    .onFailure {
                        _syncErrorMessage.value = it.localizedMessage
                        _snackbarEvents.tryEmit("تعذر تحديث البلاغ: ${it.localizedMessage}")
                    }
            } finally {
                releaseActionLock(lockKey)
            }
        }
    }

    /** Send message to shared sos_tickets/{ticketId}/messages via server anti-fraud endpoint. */
    fun sendUnifiedTicketMessage(ticketId: String, text: String) {
        if (!repository.isCloudBacked || text.isBlank()) return
        val lockKey = "chat_${ticketId}"
        if (!tryAcquireActionLock(lockKey)) return
        viewModelScope.launch {
            try {
                repository.callSendUnifiedTicketMessage(ticketId, text)
                    .onSuccess { flagged ->
                        _selectedChatTicketId.value = ticketId
                        if (flagged) {
                            _snackbarEvents.tryEmit("🛡️ تم حجب رقم هاتف أو رابط لحمايتك.")
                        }
                    }
                    .onFailure { _snackbarEvents.tryEmit("تعذر إرسال الرسالة: ${it.localizedMessage}") }
            } finally {
                releaseActionLock(lockKey)
            }
        }
    }

    fun observeUnifiedMessages(ticketId: String): Flow<List<SharedTicketMessage>>? =
        if (repository.isCloudBacked) repository.observeTicketMessages(ticketId) else null

    /** Server-verified arrival OTP check & idempotent escrow release. */
    fun verifyUnifiedArrivalOtp(ticketId: String, enteredOtp: String) {
        if (!repository.isCloudBacked) return
        val lockKey = "otp_${ticketId}"
        if (!tryAcquireActionLock(lockKey)) return
        viewModelScope.launch {
            try {
                repository.verifyArrivalAndReleaseDeposit(ticketId, enteredOtp)
                    .onSuccess { verified ->
                        if (verified) {
                            _snackbarEvents.tryEmit("تم التحقق من رمز الوصول وصرف العربون عبر الخادم ✅")
                        } else {
                            _snackbarEvents.tryEmit("رمز الوصول غير صحيح.")
                        }
                    }
                    .onFailure { _snackbarEvents.tryEmit("تعذر التحقق: ${it.localizedMessage}") }
            } finally {
                releaseActionLock(lockKey)
            }
        }
    }

    fun assignMatchedTechnician(request: SosRequest, candidate: TechCandidate) {
        if (repository.isCloudBacked) {
            // In production cloud mode, assignment is server-enforced via transitionSosTicket.
            transitionUnifiedTicketAsServer(
                ticketId = request.id,
                nextStatus = SosStatus.ASSIGNED,
                note = "Requested match: ${candidate.name}"
            )
            return
        }
        viewModelScope.launch {
            repository.updateSosStatus(
                requestId = request.id,
                newStatus = SosStatus.ASSIGNED,
                assignedTechName = "${candidate.name} - ${candidate.specialty}",
                assignedEtaMin = candidate.etaMinutes.toLong(),
                delayedFlag = false
            ).onSuccess {
                repository.sendChatMessage(
                    requestId = request.id,
                    senderRole = "SYSTEM",
                    rawText = "تم تأكيد المطابقة مع ${candidate.name} (${candidate.vehicleMode} - وصول خلال ${candidate.etaMinutes} دقيقة)."
                )
                _snackbarEvents.tryEmit("تم اختيار ${candidate.name} بنجاح! الوصول المتوقع خلال ${candidate.etaMinutes} دقيقة ✅")
            }
        }
    }

    fun acceptSosRequestAsTechnician(request: SosRequest, techDisplayName: String) {
        val cleanName = techDisplayName.ifBlank { "فني نجدة مصر المعتمد" }
        if (repository.isCloudBacked) {
            val lockKey = "accept_${request.id}"
            if (!tryAcquireActionLock(lockKey)) return
            viewModelScope.launch {
                try {
                    repository.callTransitionUnifiedTicket(
                        ticketId = request.id,
                        nextStatus = SosStatus.ASSIGNED,
                        note = "Accepted by technician $cleanName"
                    ).onSuccess {
                        _selectedChatTicketId.value = request.id
                        _snackbarEvents.tryEmit("تم قبول وإسناد البلاغ لك عبر الخادم المركزي ✅")
                    }.onFailure {
                        _syncErrorMessage.value = it.localizedMessage
                        _snackbarEvents.tryEmit("تعذر قبول البلاغ: ${it.localizedMessage}")
                    }
                } finally {
                    releaseActionLock(lockKey)
                }
            }
            return
        }

        val eta = request.slaDeadlineMinutes.coerceIn(8L, 25L)
        viewModelScope.launch {
            repository.updateSosStatus(
                requestId = request.id,
                newStatus = SosStatus.ASSIGNED,
                assignedTechName = "$cleanName - متخصص ${request.faultCategory}",
                assignedEtaMin = eta,
                delayedFlag = false
            ).onSuccess {
                repository.sendChatMessage(
                    requestId = request.id,
                    senderRole = "SYSTEM",
                    rawText = "وافق الفني $cleanName على الطلب بعد مراجعة التشخيص الكامل وتجهيز الأدوات المطلوبة (${request.faultCategory}). الوصول المتوقع خلال $eta دقيقة."
                )
                _snackbarEvents.tryEmit("تمت الموافقة على طلب الاستغاثة وتجهيز المسار للعميل ✅")
            }.onFailure {
                _snackbarEvents.tryEmit("تعذر قبول الطلب: ${it.localizedMessage}")
            }
        }
    }

    fun cancelSearchingRequest(request: SosRequest) {
        if (repository.isCloudBacked) {
            transitionUnifiedTicketAsServer(
                ticketId = request.id,
                nextStatus = SosStatus.CANCELLED,
                note = "Cancelled by customer"
            )
            return
        }
        val currentBalance = (profileState.value as? UiState.Success)?.data?.walletBalanceEgp ?: 0L
        val refund = request.dispatchFeeEgp + request.scooterFeeEgp
        viewModelScope.launch {
            repository.updateSosStatus(
                requestId = request.id,
                newStatus = SosStatus.CANCELLED
            ).onSuccess {
                if (request.escrowHeld) {
                    repository.updateProfileFields(
                        walletDeltaEgp = refund,
                        currentWalletBalance = currentBalance
                    )
                    repository.addWalletTransaction(
                        title = "استرجاع عربون البحث بعد الإلغاء",
                        amountEgp = refund,
                        txType = "ESCROW_RELEASE",
                        referenceId = request.id
                    )
                    _snackbarEvents.tryEmit("تم إلغاء البحث. أي عربون محجوز يُراجع ويُسترد عبر الخادم المعتمد.")
                } else {
                    _snackbarEvents.tryEmit("تم إلغاء طلب الاستغاثة بنجاح.")
                }
            }.onFailure {
                _snackbarEvents.tryEmit("تعذر إلغاء الطلب: ${it.localizedMessage}")
            }
        }
    }

    fun verifyArrivalQr(request: SosRequest, rawPayload: String): Boolean {
        val parsed = QrCodeUtils.parseArrivalQrPayload(rawPayload)
        if (parsed == null) {
            _snackbarEvents.tryEmit("رمز QR غير صالح أو لا يخص تطبيق نجدة مصر.")
            return false
        }
        val ticketMatches = parsed.ticketId == null || parsed.ticketId == request.id
        if (!ticketMatches) {
            _snackbarEvents.tryEmit("رمز QR لا يطابق طلب الاستغاثة الحالي!")
            return false
        }
        return verifyArrivalOtp(request, parsed.otp, viaQr = true)
    }

    fun verifyArrivalOtp(request: SosRequest, enteredOtp: String, viaQr: Boolean = false): Boolean {
        val cleanOtp = enteredOtp.trim()
        if (repository.isCloudBacked) {
            if (cleanOtp.length != 4 || !cleanOtp.all(Char::isDigit)) {
                _snackbarEvents.tryEmit("أدخل كود وصول صحيح مكون من 4 أرقام.")
                return false
            }
            verifyUnifiedArrivalOtp(request.id, cleanOtp)
            return true
        }
        return if (cleanOtp == request.arrivalOtp) {
            viewModelScope.launch {
                repository.updateSosStatus(
                    requestId = request.id,
                    newStatus = SosStatus.ARRIVED,
                    escrowHeld = false,
                    delayedFlag = false
                ).onSuccess {
                    repository.addWalletTransaction(
                        title = if (viaQr) "تحرير عربون الانتقال بعد مسح QR العميل"
                        else "تحرير عربون الانتقال بعد كود OTP",
                        amountEgp = request.dispatchFeeEgp,
                        txType = "ESCROW_RELEASE",
                        referenceId = request.id
                    )
                    repository.sendChatMessage(
                        requestId = request.id,
                        senderRole = "SYSTEM",
                        rawText = if (viaQr) "تم مسح QR كود العميل بنجاح وتأكيد وصول الفني الفعلي بجانب السيارة."
                        else "تم التحقق من كود الوصول (OTP) وتأكيد وصول الفني الفعلي."
                    )
                    _snackbarEvents.tryEmit(
                        if (viaQr) "تم مسح QR العميل بنجاح! تم تأكيد الوصول وصرف عربون الانتقال ✅"
                        else "تم التحقق من الكود! تم تأكيد الوصول وصرف عربون الانتقال."
                    )
                }.onFailure {
                    _snackbarEvents.tryEmit("خطأ في تحديث الحالة: ${it.localizedMessage}")
                }
            }
            true
        } else {
            _snackbarEvents.tryEmit("كود التحقق غير صحيح! امسح QR العميل أو اطلب الكود المكون من 4 أرقام.")
            false
        }
    }

    fun completeSosJob(request: SosRequest, repairAmountEgp: Long) {
        val safeAmount = repairAmountEgp.coerceAtLeast(100L)
        if (repository.isCloudBacked) {
            val lockKey = "complete_${request.id}"
            if (!tryAcquireActionLock(lockKey)) return
            viewModelScope.launch {
                try {
                    repository.callTransitionUnifiedTicket(
                        ticketId = request.id,
                        nextStatus = SosStatus.COMPLETED,
                        note = "Completed with repair amount $safeAmount EGP"
                    ).onSuccess {
                        repository.callIssueInvoice(
                            ticketId = request.id,
                            repairAmountEgp = safeAmount.toInt(),
                            partsAmountEgp = 0,
                            note = "إغلاق بلاغ ${request.faultCategory}"
                        ).onSuccess { invId ->
                            _snackbarEvents.tryEmit("تم إنهاء البلاغ وإصدار الفاتورة #$invId وتفعيل ضمان 7 أيام ✅")
                        }.onFailure { invErr ->
                            _snackbarEvents.tryEmit("تم إنهاء البلاغ ولكن تعذر إصدار الفاتورة: ${invErr.localizedMessage}")
                        }
                    }.onFailure {
                        _snackbarEvents.tryEmit("تعذر إنهاء البلاغ: ${it.localizedMessage}")
                    }
                } finally {
                    releaseActionLock(lockKey)
                }
            }
            return
        }

        val commission = (safeAmount * 15) / 100
        val netTechPayout = (safeAmount + request.dispatchFeeEgp) - commission
        val currentBalance = (profileState.value as? UiState.Success)?.data?.walletBalanceEgp ?: 0L
        viewModelScope.launch {
            repository.updateSosStatus(
                requestId = request.id,
                newStatus = SosStatus.COMPLETED,
                repairTotalEgp = safeAmount,
                escrowHeld = false,
                warrantyActive = true,
                delayedFlag = false
            ).onSuccess {
                repository.addWalletTransaction(
                    title = "صافي أرباح عملية #${request.id.takeLast(4)}",
                    amountEgp = netTechPayout,
                    txType = "PAYOUT",
                    referenceId = request.id
                )
                repository.addWalletTransaction(
                    title = "عمولة تشغيل المنصة (15%)",
                    amountEgp = -commission,
                    txType = "COMMISSION",
                    referenceId = request.id
                )
                repository.updateProfileFields(
                    walletDeltaEgp = netTechPayout,
                    currentWalletBalance = currentBalance
                )
                _snackbarEvents.tryEmit("تم إغلاق الفاتورة الإلكترونية وتفعيل ضمان 7 أيام للعميل 🛡️")
            }.onFailure {
                _snackbarEvents.tryEmit("تعذر إغلاق الفاتورة: ${it.localizedMessage}")
            }
        }
    }

    fun flagDelayedIncident(request: SosRequest) {
        if (repository.isCloudBacked) {
            sendUnifiedTicketMessage(request.id, "⚠️ تنبيه تأخير: تم تصعيد البلاغ لغرفة عمليات نجدة مصر للمتابعة الفورية.")
            return
        }
        viewModelScope.launch {
            repository.updateSosStatus(
                requestId = request.id,
                newStatus = request.statusEnum,
                delayedFlag = true
            ).onSuccess {
                _snackbarEvents.tryEmit("تم تصعيد الطلب لغرفة العمليات وتفعيل إنذار المتابعة باللون الأحمر.")
            }
        }
    }

    fun reassignTicket(request: SosRequest, newTechName: String) {
        if (repository.isCloudBacked) {
            transitionUnifiedTicketAsServer(
                ticketId = request.id,
                nextStatus = SosStatus.ASSIGNED,
                note = "Ops reassignment to $newTechName"
            )
            return
        }
        viewModelScope.launch {
            repository.updateSosStatus(
                requestId = request.id,
                newStatus = SosStatus.ASSIGNED,
                delayedFlag = false,
                assignedTechName = newTechName,
                assignedEtaMin = 12L
            ).onSuccess {
                repository.sendChatMessage(
                    requestId = request.id,
                    senderRole = "SYSTEM",
                    rawText = "قامت غرفة العمليات بإعادة توجيه الطلب إلى $newTechName (الوصول خلال 12 دقيقة)."
                )
                _snackbarEvents.tryEmit("تمت إعادة توجيه الطلب فوراً إلى $newTechName ✅")
            }
        }
    }

    fun rateTicket(requestId: String, rating: Int, comment: String) {
        if (repository.isCloudBacked) {
            sendUnifiedTicketMessage(requestId, "تقييم العميل: ${rating.coerceIn(1, 5)}/5 ${comment.trim().take(200)}")
            return
        }
        viewModelScope.launch {
            repository.rateSosRequest(requestId, rating, comment)
                .onSuccess { _snackbarEvents.tryEmit("شكراً لتقييمك! تم حفظ التقييم بنجاح.") }
                .onFailure { _snackbarEvents.tryEmit("تعذر حفظ التقييم: ${it.localizedMessage}") }
        }
    }

    fun sendProtectedChat(requestId: String, senderRole: String, text: String) {
        if (text.isBlank()) return
        if (repository.isCloudBacked) {
            sendUnifiedTicketMessage(requestId, text)
            return
        }
        viewModelScope.launch {
            repository.sendChatMessage(requestId, senderRole, text)
                .onSuccess { flagged ->
                    if (flagged) {
                        _snackbarEvents.tryEmit("🛡️ تم حجب رقم هاتف أو رابط تلقائياً لحماية حقك وضمان الـ 7 أيام.")
                    }
                }
                .onFailure { _snackbarEvents.tryEmit("فشل إرسال الرسالة: ${it.localizedMessage}") }
        }
    }

    fun updateKycSubmitted() {
        val profile = (profileState.value as? UiState.Success)?.data
        if (repository.isCloudBacked) {
            val lockKey = "kyc_submit"
            if (!tryAcquireActionLock(lockKey)) return
            viewModelScope.launch {
                try {
                    repository.callSubmitKycSubmission(
                        displayName = profile?.displayName ?: currentDisplayName,
                        professionalId = "ID-${repository.currentAuthUid?.takeLast(6) ?: "PENDING"}",
                        specialties = listOf("ميكانيكا", "بطارية"),
                        districts = listOf(profile?.district ?: _selectedDistrict.value)
                    ).onSuccess {
                        _snackbarEvents.tryEmit("تم رفع طلب التوثيق (KYC) للمراجعة الأمنية على الخادم ✅")
                    }.onFailure {
                        _snackbarEvents.tryEmit("تعذر إرسال طلب التوثيق: ${it.localizedMessage}")
                    }
                } finally {
                    releaseActionLock(lockKey)
                }
            }
            return
        }
        viewModelScope.launch {
            repository.updateProfileFields(kycStatus = "UNDER_REVIEW")
                .onSuccess { _snackbarEvents.tryEmit("تم تسجيل طلب مراجعة المستندات.") }
                .onFailure { _snackbarEvents.tryEmit("يتم تحديث حالة التوثيق (KYC) عبر مراجعة الإدارة على الخادم.") }
        }
    }

    fun updateTechnicianAvailability(availabilityState: String) {
        if (!repository.isCloudBacked) return
        val lockKey = "tech_avail"
        if (!tryAcquireActionLock(lockKey)) return
        viewModelScope.launch {
            try {
                repository.callUpdateTechnicianAvailability(
                    availabilityState = availabilityState,
                    districts = listOf(_selectedDistrict.value)
                ).onSuccess { state ->
                    _snackbarEvents.tryEmit("تم تحديث حالة التوافر على الخادم: $state ✅")
                }.onFailure {
                    _snackbarEvents.tryEmit("تعذر تحديث التوافر (يتطلب حساب فني موثّق): ${it.localizedMessage}")
                }
            } finally {
                releaseActionLock(lockKey)
            }
        }
    }

    // --- Merchant Unified Cloud Sync & Atomic Orders ---
    fun syncMerchantProduct(item: MerchantCatalogItem) {
        if (!repository.isCloudBacked) return
        viewModelScope.launch {
            repository.syncMerchantProduct(item)
                .onFailure { _snackbarEvents.tryEmit("تعذر مزامنة الصنف سحابياً: ${it.localizedMessage}") }
        }
    }

    fun updateMerchantOrderStatus(merchantId: String, orderId: String, nextStatus: String) {
        if (!repository.isCloudBacked) return
        val lockKey = "m_ord_${orderId}_$nextStatus"
        if (!tryAcquireActionLock(lockKey)) return
        viewModelScope.launch {
            try {
                repository.updateMerchantOrderStatus(merchantId, orderId, nextStatus)
                    .onSuccess { _snackbarEvents.tryEmit("تم تحديث حالة طلب التاجر إلى $nextStatus ✅") }
                    .onFailure { _snackbarEvents.tryEmit("تعذر تحديث الطلب: ${it.localizedMessage}") }
            } finally {
                releaseActionLock(lockKey)
            }
        }
    }

    fun createMerchantOrderAtomic(
        merchantId: String,
        productId: String,
        qty: Int,
        relatedTicketId: String? = null,
        onResult: (Result<String>) -> Unit = {}
    ) {
        val lockKey = "m_buy_${merchantId}_${productId}_${relatedTicketId.orEmpty()}"
        if (!tryAcquireActionLock(lockKey)) {
            onResult(Result.failure(IllegalStateException("الطلب قيد الإرسال بالفعل.")))
            return
        }
        val idemKey = "ord_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        viewModelScope.launch {
            try {
                val res = repository.callCreateMerchantOrderAtomic(
                    merchantId = merchantId,
                    productId = productId,
                    qty = qty,
                    relatedTicketId = relatedTicketId,
                    idempotencyKey = idemKey
                )
                res.onSuccess { orderId ->
                    _snackbarEvents.tryEmit("تم إنشاء طلب الشراء #$orderId وربطه بالبلاغ وخصم المخزون ذرياً ✅")
                }.onFailure { err ->
                    _snackbarEvents.tryEmit("تعذر إتمام طلب القطعة: ${err.localizedMessage}")
                }
                onResult(res)
            } finally {
                releaseActionLock(lockKey)
            }
        }
    }

    fun selectSubscriptionTier(tier: SubscriptionTier) {
        val currentBalance = (profileState.value as? UiState.Success)?.data?.walletBalanceEgp ?: 0L
        viewModelScope.launch {
            repository.updateProfileFields(
                subscriptionTier = tier.name,
                walletDeltaEgp = -tier.monthlyEgp.toLong(),
                currentWalletBalance = currentBalance
            ).onSuccess {
                if (tier.monthlyEgp > 0) {
                    repository.addWalletTransaction(
                        title = "تفعيل باقة ${tier.labelAr}",
                        amountEgp = -tier.monthlyEgp.toLong(),
                        txType = "SUBSCRIPTION",
                        referenceId = tier.name
                    )
                }
                _snackbarEvents.tryEmit("تم تحديث معاينة باقة ${tier.labelAr} محلياً.")
            }.onFailure {
                _snackbarEvents.tryEmit("تفعيل الاشتراكات المدفوعة يتطلب تأكيد بوابة الدفع عبر الخادم.")
            }
        }
    }

    fun topUpWallet(amountEgp: Long) {
        val currentBalance = (profileState.value as? UiState.Success)?.data?.walletBalanceEgp ?: 0L
        viewModelScope.launch {
            repository.updateProfileFields(
                walletDeltaEgp = amountEgp,
                currentWalletBalance = currentBalance
            ).onSuccess {
                repository.addWalletTransaction(
                    title = "شحن رصيد (معاينة محلية)",
                    amountEgp = amountEgp,
                    txType = "TOPUP",
                    referenceId = "topup_${System.currentTimeMillis() / 1000}"
                )
                _snackbarEvents.tryEmit("تم تسجيل معاينة شحن $amountEgp ج.م محلياً فقط (لا توجد عملية دفع فعلية).")
            }.onFailure {
                _snackbarEvents.tryEmit("شحن الرصيد الفعلي يتم فقط بعد تأكيد بوابة الدفع على الخادم.")
            }
        }
    }

    fun withdrawWallet(amountEgp: Long, methodLabel: String) {
        val currentBalance = (profileState.value as? UiState.Success)?.data?.walletBalanceEgp ?: 0L
        val safeWithdraw = amountEgp.coerceAtLeast(50L).coerceAtMost(currentBalance.coerceAtLeast(50L))
        if (currentBalance < 50L) {
            _snackbarEvents.tryEmit("الرصيد المتاح أقل من الحد الأدنى للسحب (50 ج.م).")
            return
        }
        viewModelScope.launch {
            repository.updateProfileFields(
                walletDeltaEgp = -safeWithdraw,
                currentWalletBalance = currentBalance
            ).onSuccess {
                repository.addWalletTransaction(
                    title = "طلب سحب أرباح إلى $methodLabel (معاينة محلية)",
                    amountEgp = -safeWithdraw,
                    txType = "WITHDRAW",
                    referenceId = "wd_${System.currentTimeMillis() / 1000}"
                )
                _snackbarEvents.tryEmit("تم تسجيل طلب سحب محلي بقيمة $safeWithdraw ج.م إلى $methodLabel (قيد ربط بوابة الصرف).")
            }.onFailure {
                _snackbarEvents.tryEmit("طلبات السحب تُنفذ عبر الخادم المعتمد بعد ربط بوابة التحويل.")
            }
        }
    }
}
