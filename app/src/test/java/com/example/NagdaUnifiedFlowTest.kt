package com.example

import com.example.data.BrandConfigDoc
import com.example.data.DispatchConfigDoc
import com.example.data.InvoiceDoc
import com.example.data.KycSubmissionDoc
import com.example.data.PricingConfigDoc
import com.example.data.SharedTicketMessage
import com.example.data.SosStatus
import com.example.data.UnifiedSosTicket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NagdaUnifiedFlowTest {

    @Test
    fun unifiedSosTicketMapsSafelyWithoutExposingOtp() {
        val ticket = UnifiedSosTicket(
            id = "sos_42",
            ticketId = "sos_42",
            ownerUid = "cust_1",
            assignedTechUid = "tech_9981",
            status = "ASSIGNED",
            vehicle = mapOf("brandModel" to "Toyota Corolla 2023"),
            location = mapOf("address" to "مدينة نصر", "lat" to 30.05, "lng" to 31.34),
            finance = mapOf("depositAmount" to 150L, "depositStatus" to "LOCKED"),
            diagnosis = mapOf("category" to "بطارية", "aiSummary" to "البطارية فارغة")
        )
        val display = ticket.toDisplaySosRequest()
        assertEquals("sos_42", display.id)
        assertEquals(SosStatus.ASSIGNED, display.statusEnum)
        assertEquals("••••", display.arrivalOtp)
        assertTrue(display.escrowHeld)
        assertEquals(150L, display.dispatchFeeEgp)
    }

    @Test
    fun sharedModelsHaveSecureDefaults() {
        val kyc = KycSubmissionDoc()
        assertEquals("UNDER_REVIEW", kyc.status)
        val msg = SharedTicketMessage()
        assertEquals("TEXT", msg.messageType)
        assertFalse(msg.flaggedFraud)
        val inv = InvoiceDoc()
        assertEquals("ISSUED", inv.status)
    }

    @Test
    fun sosLifecycleTransitionsMatchSpecification() {
        assertTrue(SosStatus.NEW.canTransitionTo(SosStatus.SEARCHING))
        assertTrue(SosStatus.SEARCHING.canTransitionTo(SosStatus.ASSIGNED))
        assertTrue(SosStatus.ASSIGNED.canTransitionTo(SosStatus.ACCEPTED))
        assertTrue(SosStatus.ACCEPTED.canTransitionTo(SosStatus.ARRIVED))
        assertTrue(SosStatus.ARRIVED.canTransitionTo(SosStatus.IN_PROGRESS))
        assertTrue(SosStatus.IN_PROGRESS.canTransitionTo(SosStatus.COMPLETED))
        assertFalse(SosStatus.COMPLETED.canTransitionTo(SosStatus.SEARCHING))
        assertFalse(SosStatus.CANCELLED.canTransitionTo(SosStatus.ASSIGNED))
    }

    @Test
    fun waitingStatusAndDynamicConfigModelsMatchSpecification() {
        assertEquals(SosStatus.WAITING, SosStatus.fromRaw("WAITING"))
        assertTrue(SosStatus.NEW.canTransitionTo(SosStatus.WAITING))
        assertTrue(SosStatus.SEARCHING.canTransitionTo(SosStatus.WAITING))
        assertTrue(SosStatus.WAITING.canTransitionTo(SosStatus.ASSIGNED))
        assertTrue(SosStatus.WAITING.canTransitionTo(SosStatus.CANCELLED))
        assertFalse(SosStatus.WAITING.isTerminal)

        val dispatch = DispatchConfigDoc()
        assertTrue(dispatch.busyMessageAr.contains("مشغولون حاليًا"))
        assertTrue(dispatch.busyMessageEn.isNotBlank())
        assertTrue(dispatch.maxTotalWaitSec >= dispatch.customerWaitTimeoutSec)

        val pricing = PricingConfigDoc()
        assertEquals("EGP", pricing.currency)
        assertEquals(150L, pricing.baseDispatchFeeEgp)
        assertEquals(14.0, pricing.vatPct, 0.01)

        val brand = BrandConfigDoc()
        assertEquals(1L, brand.version)
    }
}
