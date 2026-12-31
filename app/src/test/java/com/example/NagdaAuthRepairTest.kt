package com.example

import com.example.auth.AuthValidation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * JVM unit tests verifying all validation rules, country codes, password policy,
 * and AR/EN error mapping for Nagda Egypt's 4 independent auth methods.
 */
class NagdaAuthRepairTest {

    @Test
    fun `egyptian and gcc phone validation accepts valid numbers and rejects invalid prefixes`() {
        val eg = AuthValidation.supportedCountries.first { it.iso == "EG" }
        val sa = AuthValidation.supportedCountries.first { it.iso == "SA" }
        val ae = AuthValidation.supportedCountries.first { it.iso == "AE" }

        assertNull(AuthValidation.validatePhone("01012345678", eg, isEnglish = false))
        assertNull(AuthValidation.validatePhone("1012345678", eg, isEnglish = true))
        assertNull(AuthValidation.validatePhone("٠١١٢٣٤٥٦٧٨٩", eg, isEnglish = false))
        assertNotNull(AuthValidation.validatePhone("01912345678", eg, isEnglish = true))
        assertNotNull(AuthValidation.validatePhone("12345", eg, isEnglish = false))

        assertNull(AuthValidation.validatePhone("0501234567", sa, isEnglish = true))
        assertNull(AuthValidation.validatePhone("0501234567", ae, isEnglish = true))
    }

    @Test
    fun `email password and confirmation validation enforce security policy`() {
        assertNull(AuthValidation.validateEmail("user@nagda-egypt.com", isEnglish = true))
        assertNotNull(AuthValidation.validateEmail("not-an-email", isEnglish = false))

        assertNotNull(AuthValidation.validatePassword("short1A", isEnglish = true))
        assertNotNull(AuthValidation.validatePassword("lowercase123", isEnglish = true))
        assertNotNull(AuthValidation.validatePassword("UPPERCASE123", isEnglish = true))
        assertNotNull(AuthValidation.validatePassword("NoNumberHere", isEnglish = true))
        assertNull(AuthValidation.validatePassword("Nagda2027!", isEnglish = false))

        assertNotNull(AuthValidation.validatePasswordConfirmation("Nagda2027!", "Mismatch1", isEnglish = true))
        assertNull(AuthValidation.validatePasswordConfirmation("Nagda2027!", "Nagda2027!", isEnglish = false))
    }

    @Test
    fun `full name validation rejects single character names`() {
        assertNotNull(AuthValidation.validateFullName("A", isEnglish = false))
        assertNull(AuthValidation.validateFullName("محمد فارس", isEnglish = false))
        assertNull(AuthValidation.validateFullName("Mohamed Fares", isEnglish = true))
    }

    @Test
    fun `auth error mapper produces clear bilingual messages without Google prerequisite`() {
        val dupAr = AuthValidation.mapAuthError("ERROR_EMAIL_ALREADY_IN_USE", null, isEnglish = false)
        assertTrue(dupAr.contains("مسجّل بالفعل"))

        val dupEn = AuthValidation.mapAuthError("ERROR_CREDENTIAL_ALREADY_IN_USE", null, isEnglish = true)
        assertTrue(dupEn.contains("already registered"))

        val reauthEn = AuthValidation.mapAuthError("ERROR_REQUIRES_RECENT_LOGIN", null, isEnglish = true)
        assertTrue(reauthEn.contains("re-authenticate"))

        val disabledAr = AuthValidation.mapAuthError("ERROR_OPERATION_NOT_ALLOWED", null, isEnglish = false)
        assertTrue(disabledAr.contains("Firebase Console"))

        val rawDisabledEn = AuthValidation.mapAuthError(
            null,
            "This operation is not allowed. Enable it in the Firebase console.",
            isEnglish = true
        )
        assertTrue(rawDisabledEn.contains("Firebase Console"))

        assertEquals(6, AuthValidation.supportedCountries.size)
    }
}
