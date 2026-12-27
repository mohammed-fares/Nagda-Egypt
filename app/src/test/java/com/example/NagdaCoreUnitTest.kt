package com.example

import com.example.core.AntiFraudUtils
import com.example.core.BilingualInput
import com.example.core.NagdaMessagingService
import com.example.data.SosStatus
import com.example.data.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NagdaCoreUnitTest {

    @Test
    fun sosStatus_lifecycleTransitions_areStrictlyEnforced() {
        assertTrue(SosStatus.NEW.canTransitionTo(SosStatus.SEARCHING))
        assertTrue(SosStatus.SEARCHING.canTransitionTo(SosStatus.ASSIGNED))
        assertTrue(SosStatus.ASSIGNED.canTransitionTo(SosStatus.ACCEPTED))
        assertTrue(SosStatus.ACCEPTED.canTransitionTo(SosStatus.ARRIVED))
        assertTrue(SosStatus.ARRIVED.canTransitionTo(SosStatus.IN_PROGRESS))
        assertTrue(SosStatus.IN_PROGRESS.canTransitionTo(SosStatus.COMPLETED))

        // Invalid jumps & terminal states
        assertFalse(SosStatus.NEW.canTransitionTo(SosStatus.COMPLETED))
        assertFalse(SosStatus.SEARCHING.canTransitionTo(SosStatus.ARRIVED))
        assertFalse(SosStatus.COMPLETED.canTransitionTo(SosStatus.SEARCHING))
        assertTrue(SosStatus.CANCELLED.isTerminal)
        assertTrue(SosStatus.EXPIRED.isTerminal)
        assertTrue(SosStatus.REJECTED.isTerminal)

        // Legacy aliases map cleanly
        assertEquals(SosStatus.NEW, SosStatus.fromRaw("EMERGENCY_TRIGGERED"))
        assertEquals(SosStatus.SEARCHING, SosStatus.fromRaw("SEARCHING_TECH"))
    }

    @Test
    fun antiFraud_masksPhonesAndLinks_whilePreservingSafeMapsPin() {
        val phoneResult = AntiFraudUtils.filterChatMessage("كلمني على 01012345678 بره التطبيق")
        assertTrue(phoneResult.flagged)
        assertFalse(phoneResult.sanitized.contains("01012345678"))

        val mapUrl = "https://maps.google.com/?q=30.0511,31.3656"
        val mapResult = AntiFraudUtils.filterChatMessage("موقعي هنا $mapUrl")
        assertFalse(mapResult.flagged)
        assertTrue(mapResult.sanitized.contains(mapUrl))
    }

    @Test
    fun pushSanitizer_redactsOtpDigits() {
        val sanitized = NagdaMessagingService.sanitizePushText("رمز التحقق هو 4829 لا تشاركه")
        assertFalse(sanitized.contains("4829"))
        assertTrue(sanitized.contains("••••"))
    }

    @Test
    fun bilingualInput_normalizesArabicAndPersianDigits() {
        assertEquals("01012345678", BilingualInput.filterDigits("٠١٠١٢٣٤٥٦٧٨", maxLength = 11))
        assertEquals("4829", BilingualInput.filterDigits("۴۸۲۹", maxLength = 4))
    }

    @Test
    fun userProfile_defaultsAreNeutralAndZeroPrivilege() {
        val profile = UserProfile()
        assertEquals("CUSTOMER", profile.preferredRole)
        assertEquals("PENDING", profile.kycStatus)
        assertEquals("NONE", profile.subscriptionTier)
        assertEquals(0L, profile.walletBalanceEgp)
        assertEquals(0.0, profile.rating, 0.0001)
    }
}
