package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.QrCodeUtils
import com.example.data.AiDiagnosisResult
import com.example.data.AiMarketingDraft
import com.example.data.CampaignStatus
import com.example.data.CampaignType
import com.example.data.ChatMessage
import com.example.data.MarketingCampaign
import com.example.data.MarketingOptimizationAdvice
import com.example.data.NagdaAiService
import com.example.data.NagdaDataSource
import com.example.data.SosRequest
import com.example.data.SosStatus
import com.example.data.SubscriptionTier
import com.example.data.TechCandidate
import com.example.data.InvoiceDoc
import com.example.data.NagdaRepository
import com.example.data.SharedTicketMessage
import com.example.data.UiState
import com.example.data.UnifiedSosTicket
import com.example.data.UserProfile
import com.example.data.Vehicle
import com.example.data.WalletTransaction
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "NagdaViewModel"

class NagdaViewModel(
    private val repository: NagdaDataSource,
    private val aiService: NagdaAiService,
    private val currentDisplayName: String
) : ViewModel() {

    private fun <T> Flow<T>.asUiStateFlow(): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(UiState.Error(rootError.localizedMessage ?: "تعذر مزامنة البيانات حالياً"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeProfile().asUiStateFlow()
    val vehiclesState: StateFlow<UiState<List<Vehicle>>> = repository.observeVehicles().asUiStateFlow()
    val sosRequestsState: StateFlow<UiState<List<SosRequest>>> = repository.observeSosRequests().asUiStateFlow()
    val chatMessagesState: StateFlow<UiState<List<ChatMessage>>> = repository.observeChatMessages().asUiStateFlow()
    val campaignsState: StateFlow<UiState<List<MarketingCampaign>>> = repository.observeCampaigns().asUiStateFlow()
    val transactionsState: StateFlow<UiState<List<WalletTransaction>>> = repository.observeTransactions().asUiStateFlow()

    val unifiedSosTicketsState: StateFlow<UiState<List<UnifiedSosTicket>>> =
        (repository as? NagdaRepository)?.observeUnifiedSosTickets()?.asUiStateFlow()
            ?: MutableStateFlow<UiState<List<UnifiedSosTicket>>>(UiState.Success(emptyList())).asStateFlow()

    val invoicesState: StateFlow<UiState<List<InvoiceDoc>>> =
        (repository as? NagdaRepository)?.observeMyInvoices()?.asUiStateFlow()
            ?: MutableStateFlow<UiState<List<InvoiceDoc>>>(UiState.Success(emptyList())).asStateFlow()

    private val _selectedDistrict = MutableStateFlow("مدينة نصر")
    val selectedDistrict: StateFlow<String> = _selectedDistrict.asStateFlow()

    private val _diagnosisState = MutableStateFlow<UiState<AiDiagnosisResult>>(UiState.Idle)
    val diagnosisState: StateFlow<UiState<AiDiagnosisResult>> = _diagnosisState.asStateFlow()

    private val _marketingDraftState = MutableStateFlow<UiState<AiMarketingDraft>>(UiState.Idle)
    val marketingDraftState: StateFlow<UiState<AiMarketingDraft>> = _marketingDraftState.asStateFlow()

    private val _optimizationState = MutableStateFlow<UiState<MarketingOptimizationAdvice>>(UiState.Idle)
    val optimizationState: StateFlow<UiState<MarketingOptimizationAdvice>> = _optimizationState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentDisplayName)
                .onFailure { _snackbarEvents.tryEmit("تعذر تهيئة الملف الشخصي: ${it.localizedMessage}") }
        }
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

    // --- SOS Requests ---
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
        val currentBalance = (profileState.value as? UiState.Success)?.data?.walletBalanceEgp ?: 0L
        val diagnosis = (_diagnosisState.value as? UiState.Success)?.data
        val profile = (profileState.value as? UiState.Success)?.data
        val nagdaRepo = repository as? NagdaRepository
        viewModelScope.launch {
            // Primary path: unified central sos_tickets via Cloud Function (with isolated OTP secret)
            if (nagdaRepo != null) {
                nagdaRepo.callCreateUnifiedSosTicket(
                    customerName = profile?.displayName ?: currentDisplayName,
                    customerPhone = profile?.phone.orEmpty(),
                    brandModel = vehicleLabel,
                    plateNumber = "غير محدد",
                    lat = latitude ?: 30.05,
                    lng = longitude ?: 31.34,
                    address = landmark.ifBlank { _selectedDistrict.value },
                    category = faultCategory,
                    aiSummary = diagnosis?.diagnosisSummary ?: descriptionText
                ).onSuccess { ticketId ->
                    _snackbarEvents.tryEmit("تم إنشاء البلاغ الموحد #$ticketId في الخادم المركزي ✅")
                    _diagnosisState.value = UiState.Idle
                }.onFailure { err ->
                    _snackbarEvents.tryEmit("تعذر إنشاء البلاغ عبر الخادم: ${err.localizedMessage}")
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
        }
    }

    /** Server-verified technician claim/transition on central sos_tickets (prevents double assignment). */
    fun transitionUnifiedTicketAsServer(ticketId: String, nextStatus: SosStatus, note: String = "") {
        val nagdaRepo = repository as? NagdaRepository ?: return
        viewModelScope.launch {
            nagdaRepo.callTransitionUnifiedTicket(ticketId, nextStatus, note)
                .onSuccess { _snackbarEvents.tryEmit("تم تحديث حالة البلاغ إلى ${nextStatus.labelAr} ✅") }
                .onFailure { _snackbarEvents.tryEmit("تعذر تحديث البلاغ: ${it.localizedMessage}") }
        }
    }

    /** Send message to shared sos_tickets/{ticketId}/messages via server anti-fraud endpoint. */
    fun sendUnifiedTicketMessage(ticketId: String, text: String) {
        val nagdaRepo = repository as? NagdaRepository ?: return
        if (text.isBlank()) return
        viewModelScope.launch {
            nagdaRepo.callSendUnifiedTicketMessage(ticketId, text)
                .onSuccess { flagged ->
                    if (flagged) {
                        _snackbarEvents.tryEmit("🛡️ تم حجب رقم هاتف أو رابط لحمايتك.")
                    }
                }
                .onFailure { _snackbarEvents.tryEmit("تعذر إرسال الرسالة: ${it.localizedMessage}") }
        }
    }

    fun observeUnifiedMessages(ticketId: String): Flow<List<SharedTicketMessage>>? =
        (repository as? NagdaRepository)?.observeTicketMessages(ticketId)

    /** Server-verified arrival OTP check & idempotent escrow release. */
    fun verifyUnifiedArrivalOtp(ticketId: String, enteredOtp: String) {
        val nagdaRepo = repository as? NagdaRepository ?: return
        viewModelScope.launch {
            nagdaRepo.verifyArrivalAndReleaseDeposit(ticketId, enteredOtp)
                .onSuccess { verified ->
                    if (verified) {
                        _snackbarEvents.tryEmit("تم التحقق من رمز الوصول وصرف العربون عبر الخادم ✅")
                    } else {
                        _snackbarEvents.tryEmit("رمز الوصول غير صحيح.")
                    }
                }
                .onFailure { _snackbarEvents.tryEmit("تعذر التحقق: ${it.localizedMessage}") }
        }
    }

    fun assignMatchedTechnician(request: SosRequest, candidate: TechCandidate) {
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
        return if (ticketMatches && parsed.otp == request.arrivalOtp) {
            verifyArrivalOtp(request, parsed.otp, viaQr = true)
        } else {
            _snackbarEvents.tryEmit("رمز QR لا يطابق طلب الاستغاثة الحالي! تأكد من مسح الرمز الظاهر على شاشة العميل.")
            false
        }
    }

    fun verifyArrivalOtp(request: SosRequest, enteredOtp: String, viaQr: Boolean = false): Boolean {
        return if (enteredOtp.trim() == request.arrivalOtp) {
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
        viewModelScope.launch {
            repository.rateSosRequest(requestId, rating, comment)
                .onSuccess { _snackbarEvents.tryEmit("شكراً لتقييمك! تم حفظ التقييم بنجاح.") }
                .onFailure { _snackbarEvents.tryEmit("تعذر حفظ التقييم: ${it.localizedMessage}") }
        }
    }

    fun sendProtectedChat(requestId: String, senderRole: String, text: String) {
        if (text.isBlank()) return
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
        viewModelScope.launch {
            repository.updateProfileFields(kycStatus = "UNDER_REVIEW")
                .onSuccess { _snackbarEvents.tryEmit("تم تسجيل طلب مراجعة المستندات.") }
                .onFailure { _snackbarEvents.tryEmit("يتم تحديث حالة التوثيق (KYC) عبر مراجعة الإدارة على الخادم.") }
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
