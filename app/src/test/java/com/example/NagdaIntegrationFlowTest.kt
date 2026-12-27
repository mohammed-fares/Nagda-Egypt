package com.example

import com.example.data.AiDiagnosisResult
import com.example.data.AiMarketingDraft
import com.example.data.AppEdition
import com.example.data.CampaignStatus
import com.example.data.ChatMessage
import com.example.data.InvoiceDoc
import com.example.data.MarketingCampaign
import com.example.data.MerchantOrderDoc
import com.example.data.MerchantProductDoc
import com.example.data.NagdaAiService
import com.example.data.NagdaDataSource
import com.example.data.SharedTicketMessage
import com.example.data.SosRequest
import com.example.data.SosStatus
import com.example.data.UiState
import com.example.data.UnifiedSosTicket
import com.example.data.UserProfile
import com.example.data.Vehicle
import com.example.data.WalletTransaction
import com.example.ui.NagdaViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * End-to-end ViewModel integration tests covering the unified cloud path across
 * Customer, Technician, Merchant, and Admin/Ops roles — including idempotency,
 * owner-only OTP isolation, anti-fraud chat, atomic merchant orders, offline
 * error/retry recovery, and permission-denied handling.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NagdaIntegrationFlowTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeCloudNagdaDataSource(
        override val currentAuthUid: String = "cust_1"
    ) : NagdaDataSource {
        override val isCloudBacked: Boolean = true

        val ticketsFlow = MutableStateFlow<List<UnifiedSosTicket>>(emptyList())
        val opsTicketsFlow = MutableStateFlow<List<UnifiedSosTicket>>(emptyList())
        val otpMapFlow = MutableStateFlow<Map<String, String>>(emptyMap())
        val messagesFlow = MutableStateFlow<Map<String, List<SharedTicketMessage>>>(emptyMap())
        val ordersFlow = MutableStateFlow<List<MerchantOrderDoc>>(emptyList())
        val invoicesFlow = MutableStateFlow<List<InvoiceDoc>>(emptyList())

        var failNextCreate = false
        var failAvailableTicketsPermission = false
        var serverOtpExpected = "4829"
        val receivedIdempotencyKeys = mutableListOf<String>()
        var issuedInvoicesCount = 0
        var lastAtomicOrderTicketId: String? = null
        var lastMerchantOrderStatus: String? = null
        var transitionCallCount = 0
        var antiFraudTriggeredOnLastMessage = false

        override fun observeProfile(): Flow<UserProfile?> =
            flowOf(UserProfile(id = currentAuthUid, userId = currentAuthUid, displayName = "اختبار موحد"))

        override suspend fun ensureUserProfile(displayName: String, district: String): Result<Unit> =
            Result.success(Unit)

        override suspend fun updateProfileFields(
            displayName: String?,
            phone: String?,
            district: String?,
            preferredRole: String?,
            kycStatus: String?,
            subscriptionTier: String?,
            walletDeltaEgp: Long?,
            currentWalletBalance: Long
        ): Result<Unit> = Result.success(Unit)

        override fun observeVehicles(): Flow<List<Vehicle>> =
            flowOf(listOf(Vehicle(id = "v1", brand = "Toyota", model = "Corolla", year = 2022, plateNumber = "أ ب ج 1234")))

        override fun observeSosRequests(): Flow<List<SosRequest>> = flowOf(emptyList())
        override fun observeChatMessages(): Flow<List<ChatMessage>> = flowOf(emptyList())
        override fun observeCampaigns(): Flow<List<MarketingCampaign>> = flowOf(emptyList())
        override fun observeTransactions(): Flow<List<WalletTransaction>> = flowOf(emptyList())
        override fun observeMyInvoices(): Flow<List<InvoiceDoc>> = invoicesFlow

        override fun observeUnifiedSosTickets(): Flow<List<UnifiedSosTicket>> =
            ticketsFlow.map { list -> list.filter { it.ownerUid == currentAuthUid } }

        override fun observeAssignedSosTicketsForTech(): Flow<List<UnifiedSosTicket>> =
            ticketsFlow.map { list -> list.filter { it.assignedTechUid == currentAuthUid } }

        override fun observeAvailableSosTicketsForTech(): Flow<List<UnifiedSosTicket>> =
            if (failAvailableTicketsPermission) {
                flow { throw SecurityException("PERMISSION_DENIED: unverified technician") }
            } else {
                ticketsFlow.map { list -> list.filter { it.status == "SEARCHING" || it.status == "WAITING" } }
            }

        override fun observeAllSosTicketsForOps(): Flow<List<UnifiedSosTicket>> = opsTicketsFlow

        override fun observeTicketMessages(ticketId: String): Flow<List<SharedTicketMessage>> =
            messagesFlow.map { it[ticketId].orEmpty() }

        override fun observeArrivalSecretOtp(ticketId: String): Flow<String?> =
            otpMapFlow.map { it[ticketId] }

        override fun observeMerchantProducts(merchantId: String): Flow<List<MerchantProductDoc>> =
            flowOf(listOf(MerchantProductDoc(id = "prod_bat_1", name = "بطارية 70 أمبير", priceEgp = 2400L, stockQty = 5L)))

        override fun observeMerchantOrders(merchantId: String): Flow<List<MerchantOrderDoc>> =
            ordersFlow.map { list -> list.filter { it.merchantId == merchantId } }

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
        ): Result<String> {
            val key = idempotencyKey.orEmpty()
            receivedIdempotencyKeys.add(key)
            if (failNextCreate) {
                failNextCreate = false
                return Result.failure(IllegalStateException("offline network failure"))
            }
            val newId = "ticket_${key.take(10)}"
            if (ticketsFlow.value.none { it.ticketId == newId }) {
                val created = UnifiedSosTicket(
                    id = newId,
                    ticketId = newId,
                    ownerUid = currentAuthUid,
                    status = "WAITING",
                    vehicle = mapOf("brandModel" to brandModel),
                    location = mapOf("address" to address, "lat" to lat, "lng" to lng),
                    diagnosis = mapOf("category" to category, "aiSummary" to aiSummary),
                    finance = mapOf("depositAmount" to 150L, "depositStatus" to "LOCKED"),
                    waitlist = mapOf("busyMessageAr" to "جميع الفنيين مشغولون حالياً، طلبك محفوظ.")
                )
                ticketsFlow.value = ticketsFlow.value + created
                otpMapFlow.value = otpMapFlow.value + (newId to serverOtpExpected)
            }
            return Result.success(newId)
        }

        override suspend fun callTransitionUnifiedTicket(
            ticketId: String,
            nextStatus: SosStatus,
            note: String
        ): Result<Unit> {
            transitionCallCount++
            ticketsFlow.value = ticketsFlow.value.map {
                if (it.ticketId == ticketId || it.id == ticketId) {
                    it.copy(
                        status = nextStatus.name,
                        assignedTechUid = if (nextStatus == SosStatus.ASSIGNED) currentAuthUid else it.assignedTechUid
                    )
                } else it
            }
            return Result.success(Unit)
        }

        override suspend fun callSendUnifiedTicketMessage(ticketId: String, rawText: String): Result<Boolean> {
            val hasPhone = Regex("01[0-9]{9}").containsMatchIn(rawText)
            antiFraudTriggeredOnLastMessage = hasPhone
            val safeText = if (hasPhone) rawText.replace(Regex("01[0-9]{9}"), "[محجوب للحماية]") else rawText
            val msg = SharedTicketMessage(
                id = "m_${messagesFlow.value[ticketId]?.size ?: 0}",
                messageId = "m_${messagesFlow.value[ticketId]?.size ?: 0}",
                ticketId = ticketId,
                senderUid = currentAuthUid,
                senderRole = "CUSTOMER",
                text = safeText,
                flaggedFraud = hasPhone
            )
            messagesFlow.value = messagesFlow.value + (ticketId to (messagesFlow.value[ticketId].orEmpty() + msg))
            return Result.success(hasPhone)
        }

        override suspend fun verifyArrivalAndReleaseDeposit(ticketId: String, enteredOtp: String): Result<Boolean> {
            val ok = enteredOtp == serverOtpExpected
            if (ok) {
                ticketsFlow.value = ticketsFlow.value.map {
                    if (it.ticketId == ticketId || it.id == ticketId) it.copy(status = "ARRIVED") else it
                }
            }
            return Result.success(ok)
        }

        override suspend fun callIssueInvoice(
            ticketId: String,
            repairAmountEgp: Int,
            partsAmountEgp: Int,
            note: String
        ): Result<String> {
            issuedInvoicesCount++
            val inv = InvoiceDoc(
                id = "inv_1",
                invoiceId = "inv_1",
                ticketId = ticketId,
                customerUid = "cust_1",
                technicianUid = currentAuthUid,
                depositAmountEgp = 150L,
                repairAmountEgp = repairAmountEgp.toLong(),
                partsAmountEgp = partsAmountEgp.toLong(),
                vatEgp = 63L,
                totalEgp = (repairAmountEgp + partsAmountEgp + 150 + 63).toLong(),
                note = note
            )
            invoicesFlow.value = invoicesFlow.value + inv
            return Result.success(inv.invoiceId)
        }

        override suspend fun callCreateMerchantOrderAtomic(
            merchantId: String,
            productId: String,
            qty: Int,
            relatedTicketId: String?,
            idempotencyKey: String?
        ): Result<String> {
            lastAtomicOrderTicketId = relatedTicketId
            val order = MerchantOrderDoc(
                id = "ord_100",
                merchantId = merchantId,
                buyerUid = currentAuthUid,
                partName = "بطارية 70 أمبير",
                qty = qty.toLong(),
                totalEgp = 2400L * qty,
                status = "PENDING",
                relatedTicketId = relatedTicketId
            )
            ordersFlow.value = ordersFlow.value + order
            return Result.success(order.id)
        }

        override suspend fun updateMerchantOrderStatus(
            merchantId: String,
            orderId: String,
            nextStatus: String
        ): Result<Unit> {
            lastMerchantOrderStatus = nextStatus
            ordersFlow.value = ordersFlow.value.map {
                if (it.id == orderId) it.copy(status = nextStatus) else it
            }
            return Result.success(Unit)
        }

        // Unused legacy write stubs
        override suspend fun addVehicle(brand: String, model: String, year: Long, fuelType: String, plateNumber: String, color: String?) = Result.success(Unit)
        override suspend fun updateVehicle(vehicleId: String, brand: String, model: String, year: Long, fuelType: String, plateNumber: String, color: String?) = Result.success(Unit)
        override suspend fun deleteVehicle(vehicleId: String) = Result.success(Unit)
        override suspend fun createSosRequest(vehicleLabel: String, districtName: String, landmark: String, faultCategory: String, descriptionText: String, diagnosis: AiDiagnosisResult?, currentWalletBalance: Long, latitude: Double?, longitude: Double?, locationLink: String?, mediaSummary: String?, obdCodes: String?) = Result.success("legacy")
        override suspend fun updateSosStatus(requestId: String, newStatus: SosStatus, repairTotalEgp: Long?, escrowHeld: Boolean?, warrantyActive: Boolean?, delayedFlag: Boolean?, assignedTechName: String?, assignedEtaMin: Long?) = Result.success(Unit)
        override suspend fun rateSosRequest(requestId: String, rating: Int, comment: String) = Result.success(Unit)
        override suspend fun sendChatMessage(requestId: String, senderRole: String, rawText: String) = Result.success(false)
        override suspend fun saveCampaign(topic: String, platform: String, targetDistrict: String, draft: AiMarketingDraft) = Result.success(Unit)
        override suspend fun updateCampaignStatus(campaignId: String, status: CampaignStatus) = Result.success(Unit)
        override suspend fun addWalletTransaction(title: String, amountEgp: Long, txType: String, referenceId: String) = Result.success(Unit)
    }

    @Test
    fun customerCreateSos_reusesIdempotencyKeyAfterOfflineFailure_andShowsOwnerOtpOnly() = runTest {
        val repo = FakeCloudNagdaDataSource(currentAuthUid = "cust_1")
        val vm = NagdaViewModel(repo, NagdaAiService(), "أحمد", AppEdition.CUSTOMER, "CUSTOMER")
        val collectJob = launch { vm.displaySosRequestsState.collect {} }

        // First attempt fails offline -> sets syncErrorMessage and retains idempotency key
        repo.failNextCreate = true
        vm.createSosTicket("Toyota Corolla", "مدينة نصر", "بطارية", "العربية لا تدور")
        advanceUntilIdle()
        assertNotNull(vm.syncErrorMessage.value)
        assertEquals(1, repo.receivedIdempotencyKeys.size)

        // Retry succeeds reusing the EXACT same idempotency key -> no duplicate ticket
        vm.retrySync()
        vm.createSosTicket("Toyota Corolla", "مدينة نصر", "بطارية", "العربية لا تدور")
        advanceUntilIdle()

        assertEquals(2, repo.receivedIdempotencyKeys.size)
        assertEquals(repo.receivedIdempotencyKeys[0], repo.receivedIdempotencyKeys[1])
        val state = vm.displaySosRequestsState.value as UiState.Success
        assertEquals(1, state.data.size)
        val ticket = state.data.first()
        assertEquals(SosStatus.WAITING, ticket.statusEnum)
        assertEquals("4829", ticket.arrivalOtp) // Owner sees 4-digit OTP from secrets/arrival
        assertEquals("جميع الفنيين مشغولون حالياً، طلبك محفوظ.", ticket.aiSafetyTip)
        collectJob.cancel()
    }

    @Test
    fun technician_neverSeesOwnerOtp_acceptsTicket_verifiesServerOtp_andIssuesInvoice() = runTest {
        val repo = FakeCloudNagdaDataSource(currentAuthUid = "tech_99")
        repo.ticketsFlow.value = listOf(
            UnifiedSosTicket(
                id = "t_100",
                ticketId = "t_100",
                ownerUid = "cust_1",
                status = "WAITING",
                vehicle = mapOf("brandModel" to "Hyundai Elantra"),
                location = mapOf("address" to "المعادي"),
                diagnosis = mapOf("category" to "ميكانيكا", "aiSummary" to "صوت بالموتور")
            )
        )
        repo.otpMapFlow.value = mapOf("t_100" to "4829")

        val vm = NagdaViewModel(repo, NagdaAiService(), "أسطى كريم", AppEdition.TECHNICIAN, "TECHNICIAN")
        val collectJob = launch { vm.displaySosRequestsState.collect {} }
        val invJob = launch { vm.invoicesState.collect {} }
        advanceUntilIdle()

        val initial = (vm.displaySosRequestsState.value as UiState.Success).data.single()
        assertEquals("••••", initial.arrivalOtp) // Tech MUST NOT see secret OTP

        // Accept ticket via server
        vm.acceptSosRequestAsTechnician(initial, "أسطى كريم")
        advanceUntilIdle()
        assertEquals(1, repo.transitionCallCount)

        // Reject malformed masked OTP client-side without calling server
        assertFalse(vm.verifyArrivalOtp(initial, "••••"))

        // Correct 4-digit OTP verifies server-side
        assertTrue(vm.verifyArrivalOtp(initial, "4829"))
        advanceUntilIdle()
        val arrived = (vm.displaySosRequestsState.value as UiState.Success).data.single()
        assertEquals(SosStatus.ARRIVED, arrived.statusEnum)

        // Completing job transitions to COMPLETED and triggers callIssueInvoice
        vm.completeSosJob(arrived, 450L)
        advanceUntilIdle()
        assertEquals(1, repo.issuedInvoicesCount)
        assertEquals(1, (vm.invoicesState.value as UiState.Success).data.size)

        collectJob.cancel()
        invJob.cancel()
    }

    @Test
    fun unverifiedTechnicianPermissionError_setsSyncErrorMessageGracefully() = runTest {
        val repo = FakeCloudNagdaDataSource(currentAuthUid = "tech_unverified").apply {
            failAvailableTicketsPermission = true
        }
        val vm = NagdaViewModel(repo, NagdaAiService(), "فني جديد", AppEdition.TECHNICIAN, "TECHNICIAN")
        val collectJob = launch { vm.displaySosRequestsState.collect {} }
        advanceUntilIdle()

        assertNotNull(vm.syncErrorMessage.value)
        assertTrue(vm.syncErrorMessage.value!!.contains("KYC"))
        collectJob.cancel()
    }

    @Test
    fun sharedChat_antiFraudMasksPhone_andMerchantAtomicOrderLinksToTicket() = runTest {
        val repo = FakeCloudNagdaDataSource(currentAuthUid = "cust_1")
        repo.ticketsFlow.value = listOf(
            UnifiedSosTicket(id = "t_chat", ticketId = "t_chat", ownerUid = "cust_1", status = "ASSIGNED")
        )
        val vm = NagdaViewModel(repo, NagdaAiService(), "عميل", AppEdition.CUSTOMER, "CUSTOMER")
        val chatJob = launch { vm.displayChatMessagesState.collect {} }
        advanceUntilIdle()

        vm.selectActiveChatTicket("t_chat")
        vm.sendProtectedChat("t_chat", "CUSTOMER", "كلمني على 01012345678")
        advanceUntilIdle()

        assertTrue(repo.antiFraudTriggeredOnLastMessage)
        val msgs = (vm.displayChatMessagesState.value as UiState.Success).data
        assertEquals(1, msgs.size)
        assertTrue(msgs.first().flaggedFraud)
        assertTrue(msgs.first().text.contains("[محجوب للحماية]"))

        // Atomic merchant order linked to ticket
        var orderResult: Result<String>? = null
        vm.createMerchantOrderAtomic("merch_1", "prod_bat_1", 1, "t_chat") { orderResult = it }
        advanceUntilIdle()
        assertTrue(orderResult?.isSuccess == true)
        assertEquals("t_chat", repo.lastAtomicOrderTicketId)

        vm.updateMerchantOrderStatus("merch_1", "ord_100", "ACCEPTED")
        advanceUntilIdle()
        assertEquals("ACCEPTED", repo.lastMerchantOrderStatus)

        chatJob.cancel()
    }

    @Test
    fun adminOpsRole_readsAllTicketsFromOpsStream() = runTest {
        val repo = FakeCloudNagdaDataSource(currentAuthUid = "admin_1")
        repo.opsTicketsFlow.value = listOf(
            UnifiedSosTicket(id = "ops_t1", ticketId = "ops_t1", ownerUid = "cust_A", status = "WAITING"),
            UnifiedSosTicket(id = "ops_t2", ticketId = "ops_t2", ownerUid = "cust_B", status = "ASSIGNED")
        )
        val vm = NagdaViewModel(repo, NagdaAiService(), "مدير العمليات", AppEdition.ADMIN, "ADMIN")
        val collectJob = launch { vm.displaySosRequestsState.collect {} }
        advanceUntilIdle()

        val all = (vm.displaySosRequestsState.value as UiState.Success).data
        assertEquals(2, all.size)
        collectJob.cancel()
    }
}
