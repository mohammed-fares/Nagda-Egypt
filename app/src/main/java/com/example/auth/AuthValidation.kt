package com.example.auth

/**
 * Pure Kotlin validation, country-code catalog, and localized error mapping
 * for Nagda Egypt's 4 independent authentication methods:
 * 1) Phone / WhatsApp OTP (Custom Token)
 * 2) Email / Password (Firebase Auth)
 * 3) Google (Credential Manager)
 * 4) Apple (OAuthProvider)
 */
enum class AuthMode {
    REGISTER,
    SIGN_IN
}

enum class AuthPrimaryMethod {
    PHONE_WHATSAPP,
    EMAIL_PASSWORD
}

data class CountryCodeOption(
    val dialCode: String,
    val iso: String,
    val labelAr: String,
    val labelEn: String,
    val minDigits: Int,
    val maxDigits: Int
)

object AuthValidation {
    val supportedCountries: List<CountryCodeOption> = listOf(
        CountryCodeOption("+20", "EG", "مصر", "Egypt", 10, 11),
        CountryCodeOption("+966", "SA", "السعودية", "Saudi Arabia", 9, 10),
        CountryCodeOption("+971", "AE", "الإمارات", "UAE", 9, 10),
        CountryCodeOption("+965", "KW", "الكويت", "Kuwait", 8, 8),
        CountryCodeOption("+974", "QA", "قطر", "Qatar", 8, 8),
        CountryCodeOption("+962", "JO", "الأردن", "Jordan", 9, 10)
    )

    private val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun normalizeDigits(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                in '٠'..'٩' -> sb.append((ch - '٠').digitToChar())
                in '۰'..'۹' -> sb.append((ch - '۰').digitToChar())
                in '0'..'9' -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun validateFullName(name: String, isEnglish: Boolean): String? {
        return if (name.trim().length < 2) {
            if (isEnglish) "Please enter your full name (at least 2 characters)."
            else "يرجى إدخال الاسم الكامل (حرفين على الأقل)."
        } else null
    }

    fun validatePhone(rawDigits: String, country: CountryCodeOption, isEnglish: Boolean): String? {
        val digits = normalizeDigits(rawDigits)
        if (digits.length !in country.minDigits..country.maxDigits) {
            return if (isEnglish) {
                "Enter a valid ${country.labelEn} mobile number (${country.minDigits}-${country.maxDigits} digits)."
            } else {
                "أدخل رقم موبايل صحيح لـ ${country.labelAr} (${country.minDigits}-${country.maxDigits} رقم)."
            }
        }
        if (country.dialCode == "+20") {
            val local = when {
                digits.startsWith("01") && digits.length == 11 -> digits
                digits.length == 10 && digits.startsWith("1") -> "0$digits"
                else -> ""
            }
            if (!Regex("^01[0125]\\d{8}$").matches(local)) {
                return if (isEnglish) {
                    "Egyptian mobile numbers must start with 010, 011, 012, or 015."
                } else {
                    "يجب أن يبدأ رقم الموبايل المصري بـ 010 أو 011 أو 012 أو 015."
                }
            }
        }
        return null
    }

    fun validateEmail(rawEmail: String, isEnglish: Boolean): String? {
        val trimmed = rawEmail.trim()
        return if (!emailRegex.matches(trimmed)) {
            if (isEnglish) "Please enter a valid email address."
            else "يرجى إدخال بريد إلكتروني صحيح."
        } else null
    }

    fun validatePassword(password: String, isEnglish: Boolean): String? {
        return when {
            password.length < 8 ->
                if (isEnglish) "Password must be at least 8 characters."
                else "يجب أن تتكون كلمة المرور من 8 أحرف على الأقل."
            !password.any(Char::isUpperCase) ->
                if (isEnglish) "Password must include at least one uppercase letter."
                else "يجب أن تحتوي كلمة المرور على حرف كبير واحد على الأقل (A-Z)."
            !password.any(Char::isLowerCase) ->
                if (isEnglish) "Password must include at least one lowercase letter."
                else "يجب أن تحتوي كلمة المرور على حرف صغير واحد على الأقل (a-z)."
            !password.any(Char::isDigit) ->
                if (isEnglish) "Password must include at least one number."
                else "يجب أن تحتوي كلمة المرور على رقم واحد على الأقل (0-9)."
            else -> null
        }
    }

    fun validatePasswordConfirmation(password: String, confirmPassword: String, isEnglish: Boolean): String? {
        return if (password != confirmPassword) {
            if (isEnglish) "Passwords do not match."
            else "كلمتا المرور غير متطابقتين."
        } else null
    }

    fun mapAuthError(errorCode: String?, rawMessage: String?, isEnglish: Boolean): String {
        val code = errorCode.orEmpty().uppercase()
        return when {
            code.contains("EMAIL_ALREADY_IN_USE") || code.contains("CREDENTIAL_ALREADY_IN_USE") ->
                if (isEnglish) "This account is already registered. Please sign in instead to avoid duplicate accounts."
                else "هذا الحساب مسجّل بالفعل. يرجى تسجيل الدخول بدلاً من إنشاء حساب جديد لمنع التكرار."
            code.contains("USER_NOT_FOUND") ->
                if (isEnglish) "No account found with these credentials. Please register first."
                else "لا يوجد حساب مسجّل بهذه البيانات. يرجى إنشاء حساب جديد."
            code.contains("WRONG_PASSWORD") || code.contains("INVALID_CREDENTIAL") || code.contains("INVALID_LOGIN_CREDENTIALS") ->
                if (isEnglish) "Incorrect email or password. You can also reset your password."
                else "البريد الإلكتروني أو كلمة المرور غير صحيحة. يمكنك استخدام استعادة كلمة المرور."
            code.contains("WEAK_PASSWORD") ->
                if (isEnglish) "Password is too weak. Use at least 8 characters with uppercase, lowercase, and numbers."
                else "كلمة المرور ضعيفة. استخدم 8 أحرف على الأقل تشمل حروفاً كبيرة وصغيرة وأرقاماً."
            code.contains("INVALID_EMAIL") ->
                if (isEnglish) "Please enter a valid email address."
                else "صيغة البريد الإلكتروني غير صحيحة."
            code.contains("OPERATION_NOT_ALLOWED") ||
                rawMessage.orEmpty().contains("operation is not allowed", ignoreCase = true) ||
                rawMessage.orEmpty().contains("provider is disabled", ignoreCase = true) ->
                if (isEnglish) "Email/Password sign-in is disabled in Firebase Console. Enable it under Authentication > Sign-in method, or use Google Sign-In."
                else "تسجيل الدخول بالبريد الإلكتروني وكلمة المرور معطّل حالياً في Firebase Console. فعّله من Authentication > Sign-in method أو استخدم حساب Google."
            code.contains("TOO_MANY_REQUESTS") ->
                if (isEnglish) "Too many attempts. Please wait a moment and try again."
                else "تم تنفيذ محاولات كثيرة. يرجى الانتظار قليلاً والمحاولة مجدداً."
            code.contains("REQUIRES_RECENT_LOGIN") ->
                if (isEnglish) "Please re-authenticate before linking a new sign-in method."
                else "يرجى إعادة تسجيل الدخول لتأكيد هويتك قبل ربط وسيلة دخول جديدة."
            code.contains("NETWORK_REQUEST_FAILED") ->
                if (isEnglish) "Network error. Check your internet connection and retry."
                else "تعذر الاتصال بالإنترنت. يرجى التحقق من الشبكة والمحاولة مرة أخرى."
            !rawMessage.isNullOrBlank() -> rawMessage
            else ->
                if (isEnglish) "Authentication failed. Please try again."
                else "تعذر إتمام عملية الدخول. يرجى المحاولة مرة أخرى."
        }
    }
}
