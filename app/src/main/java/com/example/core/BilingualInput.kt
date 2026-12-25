package com.example.core

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.intl.LocaleList

/**
 * Shared bilingual (Arabic + English) input configuration and digit normalization
 * so every text field across the app seamlessly accepts, hints, and displays both
 * Arabic and English text as well as Arabic-Indic (٠-٩) and Western (0-9) digits.
 */
object BilingualInput {

    /** Arabic first, English second — advertises both languages to Android IMEs (Gboard, Samsung, etc.). */
    val AR_EN_LOCALES = LocaleList(
        Locale("ar"),
        Locale("en")
    )

    /** English first, Arabic second — ideal for emails, OEM codes, and account references while keeping Arabic available. */
    val EN_AR_LOCALES = LocaleList(
        Locale("en"),
        Locale("ar")
    )

    /** Standard bilingual text field options allowing free Arabic & English typing. */
    fun textOptions(
        imeAction: ImeAction = ImeAction.Default,
        capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
        preferEnglish: Boolean = false
    ): KeyboardOptions = KeyboardOptions(
        keyboardType = KeyboardType.Text,
        imeAction = imeAction,
        capitalization = capitalization,
        hintLocales = if (preferEnglish) EN_AR_LOCALES else AR_EN_LOCALES
    )

    /** Email field options keeping both English and Arabic IME hints available. */
    fun emailOptions(
        imeAction: ImeAction = ImeAction.Next
    ): KeyboardOptions = KeyboardOptions(
        keyboardType = KeyboardType.Email,
        imeAction = imeAction,
        hintLocales = EN_AR_LOCALES
    )

    /** Phone field options with bilingual hints (normalize Arabic-Indic digits via [filterDigits]). */
    fun phoneOptions(
        imeAction: ImeAction = ImeAction.Next
    ): KeyboardOptions = KeyboardOptions(
        keyboardType = KeyboardType.Phone,
        imeAction = imeAction,
        hintLocales = EN_AR_LOCALES
    )

    /** Numeric field options with bilingual hints (normalize Arabic-Indic digits via [filterDigits]). */
    fun numberOptions(
        imeAction: ImeAction = ImeAction.Done
    ): KeyboardOptions = KeyboardOptions(
        keyboardType = KeyboardType.Number,
        imeAction = imeAction,
        hintLocales = EN_AR_LOCALES
    )

    /**
     * Converts Arabic-Indic (٠١٢٣٤٥٦٧٨٩) and Eastern Arabic/Persian (۰۱۲۳۴۵۶۷۸۹)
     * digits to standard Western ASCII digits (0123456789) so validation, OTP checks,
     * prices, and phone numbers always work regardless of the active keyboard language.
     */
    fun normalizeDigits(input: String): String = buildString(input.length) {
        for (ch in input) {
            when (ch) {
                in '٠'..'٩' -> append('0' + (ch - '٠'))
                in '۰'..'۹' -> append('0' + (ch - '۰'))
                else -> append(ch)
            }
        }
    }

    /** Normalizes Arabic-Indic digits first, then keeps only ASCII digits up to [maxLength]. */
    fun filterDigits(input: String, maxLength: Int = Int.MAX_VALUE): String =
        normalizeDigits(input)
            .filter { it in '0'..'9' }
            .take(maxLength)

    /** Normalizes Arabic-Indic digits inside phone/WhatsApp fields while preserving +, spaces, and dashes. */
    fun sanitizePhoneText(input: String, maxLength: Int = 20): String =
        normalizeDigits(input)
            .filter { it in '0'..'9' || it == '+' || it == ' ' || it == '-' }
            .take(maxLength)
}
