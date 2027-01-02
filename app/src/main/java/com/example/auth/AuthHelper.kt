package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

enum class SocialAuthProvider(
    val providerId: String,
    val labelAr: String,
    val labelEn: String,
    val testTag: String
) {
    GOOGLE("google.com", "Google / Gmail", "Google / Gmail", "social_signin_google"),
    APPLE("apple.com", "Apple", "Apple", "social_signin_apple"),
    FACEBOOK("facebook.com", "Facebook", "Facebook", "social_signin_facebook"),
    MICROSOFT("microsoft.com", "Microsoft", "Microsoft", "social_signin_microsoft"),
    TWITTER("twitter.com", "X (Twitter)", "X (Twitter)", "social_signin_twitter")
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Returns the Firebase-generated Google OAuth web client ID when google-services.json is present. */
private fun getGoogleWebClientId(context: Context): String? {
    val resourceId = context.resources.getIdentifier(
        "default_web_client_id",
        "string",
        context.packageName
    )
    if (resourceId == 0) return null
    return context.getString(resourceId).takeIf { it.isNotBlank() }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = getGoogleWebClientId(context) ?: run {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        onAuthError("تعذر فتح نافذة تسجيل الدخول بدون Activity.")
        return
    }
    val clientId = getGoogleWebClientId(context) ?: run {
        onAuthError("إعداد Google Sign-In غير مكتمل (default_web_client_id).")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("نوع بيانات الدخول غير متوقع.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "فشل تسجيل الدخول بحساب Google.")
        }
    }
}

/**
 * Triggers real Firebase Authentication sign-in for Google (via Jetpack CredentialManager)
 * and Apple / Facebook / Microsoft / X (via Firebase OAuthProvider web flow).
 */
fun onSocialProviderSignInClicked(
    provider: SocialAuthProvider,
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    if (provider == SocialAuthProvider.GOOGLE) {
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onAuthError = onAuthError,
            scope = scope,
            onAuthCancelled = onAuthCancelled
        )
        return
    }

    val activity = context.findActivity() ?: run {
        onAuthError("تعذر فتح نافذة تسجيل الدخول بـ ${provider.labelAr}.")
        return
    }

    val auth = Firebase.auth
    val oauthBuilder = OAuthProvider.newBuilder(provider.providerId).apply {
        when (provider) {
            SocialAuthProvider.APPLE -> {
                scopes = listOf("email", "name")
                addCustomParameter("locale", "ar")
            }
            SocialAuthProvider.FACEBOOK -> {
                scopes = listOf("email", "public_profile")
            }
            SocialAuthProvider.MICROSOFT -> {
                scopes = listOf("email", "profile")
            }
            else -> Unit
        }
    }

    val pendingTask = auth.pendingAuthResult
    val authTask = pendingTask ?: auth.startActivityForSignInWithProvider(activity, oauthBuilder.build())
    authTask
        .addOnSuccessListener { onAuthSuccess() }
        .addOnFailureListener { e ->
            val msg = when {
                e is FirebaseAuthException && (
                    e.errorCode.equals("ERROR_OPERATION_NOT_ALLOWED", true) ||
                        e.message?.contains("disabled", ignoreCase = true) == true
                    ) ->
                    "تسجيل الدخول عبر ${provider.labelAr} جاهز برمجياً ويحتاج تفعيله من لوحة Firebase Authentication."
                e.message?.contains("cancel", ignoreCase = true) == true -> {
                    onAuthCancelled()
                    return@addOnFailureListener
                }
                else ->
                    "تعذر تسجيل الدخول عبر ${provider.labelAr} حالياً. يمكنك المتابعة بـ Google/Gmail أو رقم الموبايل."
            }
            Log.w("Auth", "Social sign-in failed for ${provider.providerId}: ${e.message}", e)
            onAuthError(msg)
        }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

/**
 * Securely links an additional official OAuth provider (Apple / Facebook / Microsoft / X)
 * to the currently signed-in account, preventing duplicate accounts and handling
 * credential collision & reauthentication errors explicitly.
 */
fun linkSocialProviderToCurrentUser(
    provider: SocialAuthProvider,
    context: Context,
    onSuccess: (linkedProviderIds: List<String>) -> Unit,
    onError: (String) -> Unit
) {
    val currentUser = Firebase.auth.currentUser
    if (currentUser == null) {
        onError("يجب تسجيل الدخول أولاً قبل ربط مزوّد هوية إضافي.")
        return
    }
    if (provider == SocialAuthProvider.GOOGLE) {
        onError("لربط حساب Google، استخدم نافذة إعادة المصادقة الرسمية الخاصة بـ Google.")
        return
    }
    val activity = context.findActivity() ?: run {
        onError("تعذر فتح نافذة ربط الحساب بدون Activity.")
        return
    }
    if (currentUser.providerData.any { it.providerId == provider.providerId }) {
        onSuccess(currentUser.providerData.map { it.providerId })
        return
    }
    val oauthBuilder = OAuthProvider.newBuilder(provider.providerId).apply {
        if (provider == SocialAuthProvider.APPLE) {
            scopes = listOf("email", "name")
            addCustomParameter("locale", "ar")
        }
    }
    currentUser.startActivityForLinkWithProvider(activity, oauthBuilder.build())
        .addOnSuccessListener { result ->
            val linked = result.user?.providerData?.map { it.providerId }.orEmpty()
            onSuccess(linked)
        }
        .addOnFailureListener { e ->
            val msg = when {
                e is FirebaseAuthException && e.errorCode == "ERROR_CREDENTIAL_ALREADY_IN_USE" ->
                    "هذا الحساب مرتبط بالفعل بحساب آخر. يرجى تسجيل الدخول به أو التواصل مع الدعم لمنع تكرار الحسابات."
                e is FirebaseAuthException && e.errorCode == "ERROR_REQUIRES_RECENT_LOGIN" ->
                    "يرجى إعادة تسجيل الدخول لتأكيد هويتك قبل ربط مزوّد جديد."
                else -> e.localizedMessage ?: "تعذر ربط حساب ${provider.labelAr} حالياً."
            }
            onError(msg)
        }
}

/**
 * Independent Email & Password registration (OWNER-authorized).
 * Creates a real Firebase Authentication account without requiring Google or Apple.
 */
fun registerWithEmailPassword(
    displayName: String,
    email: String,
    password: String,
    isEnglish: Boolean,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    scope.launch {
        try {
            val result = Firebase.auth
                .createUserWithEmailAndPassword(email.trim(), password)
                .await()
            val user = result.user
            val cleanName = displayName.trim().take(80)
            if (user != null && cleanName.isNotEmpty()) {
                try {
                    val req = UserProfileChangeRequest.Builder()
                        .setDisplayName(cleanName)
                        .build()
                    user.updateProfile(req).await()
                } catch (_: Exception) {
                    // Non-fatal: Firestore profile completion will also persist displayName
                }
            }
            onSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val code = (e as? FirebaseAuthException)?.errorCode
            onError(AuthValidation.mapAuthError(code, e.localizedMessage, isEnglish))
        }
    }
}

/**
 * Independent Email & Password sign-in (OWNER-authorized).
 */
fun signInWithEmailPassword(
    email: String,
    password: String,
    isEnglish: Boolean,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    scope.launch {
        try {
            Firebase.auth
                .signInWithEmailAndPassword(email.trim(), password)
                .await()
            onSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val code = (e as? FirebaseAuthException)?.errorCode
            onError(AuthValidation.mapAuthError(code, e.localizedMessage, isEnglish))
        }
    }
}

/**
 * Sends a Firebase password reset link for account recovery (no custom Email OTP).
 */
fun sendPasswordResetEmail(
    email: String,
    isEnglish: Boolean,
    scope: CoroutineScope,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit
) {
    val validationErr = AuthValidation.validateEmail(email, isEnglish)
    if (validationErr != null) {
        onError(validationErr)
        return
    }
    scope.launch {
        try {
            Firebase.auth.sendPasswordResetEmail(email.trim()).await()
            onSuccess(
                if (isEnglish) "Password reset link sent to your email."
                else "تم إرسال رابط إعادة تعيين كلمة المرور إلى بريدك الإلكتروني."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val code = (e as? FirebaseAuthException)?.errorCode
            onError(AuthValidation.mapAuthError(code, e.localizedMessage, isEnglish))
        }
    }
}

/**
 * Signs into Firebase Authentication using the trusted backend Custom Token
 * issued after official Meta WhatsApp Business OTP verification.
 */
fun signInWithWhatsAppCustomToken(
    customToken: String,
    isEnglish: Boolean,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    if (customToken.isBlank()) {
        onError(
            if (isEnglish) "Server did not return a valid sign-in token."
            else "لم يُرجع الخادم رمز جلسة صالح."
        )
        return
    }
    scope.launch {
        try {
            Firebase.auth.signInWithCustomToken(customToken).await()
            onSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val code = (e as? FirebaseAuthException)?.errorCode
            onError(AuthValidation.mapAuthError(code, e.localizedMessage, isEnglish))
        }
    }
}

/**
 * Safely links an Email/Password credential to the currently authenticated user.
 * Never merges unverified accounts; reports collisions and reauth requirements explicitly.
 */
fun linkEmailPasswordToCurrentUser(
    email: String,
    password: String,
    isEnglish: Boolean,
    scope: CoroutineScope,
    onSuccess: (List<String>) -> Unit,
    onError: (String) -> Unit
) {
    val currentUser = Firebase.auth.currentUser
    if (currentUser == null) {
        onError(
            if (isEnglish) "Please sign in first before linking an email credential."
            else "يرجى تسجيل الدخول أولاً قبل ربط بريد إلكتروني."
        )
        return
    }
    scope.launch {
        try {
            val cred = EmailAuthProvider.getCredential(email.trim(), password)
            val result = currentUser.linkWithCredential(cred).await()
            onSuccess(result.user?.providerData?.map { it.providerId }.orEmpty())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val code = (e as? FirebaseAuthException)?.errorCode
            onError(AuthValidation.mapAuthError(code, e.localizedMessage, isEnglish))
        }
    }
}

/**
 * Safely links a Google credential to the currently authenticated user using Credential Manager.
 * Prevents duplicate account merges and surfaces collisions explicitly.
 */
fun linkGoogleAccountToCurrentUser(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    isEnglish: Boolean,
    onSuccess: (List<String>) -> Unit,
    onError: (String) -> Unit
) {
    val currentUser = Firebase.auth.currentUser
    if (currentUser == null) {
        onError(
            if (isEnglish) "Please sign in first before linking a Google account."
            else "يرجى تسجيل الدخول أولاً قبل ربط حساب Google."
        )
        return
    }
    val activity = context.findActivity() ?: run {
        onError(if (isEnglish) "Unable to open Google sign-in." else "تعذر فتح نافذة Google.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onError(if (isEnglish) "Google Sign-In configuration missing." else "إعداد Google Sign-In غير مكتمل.")
        return
    }
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(GetSignInWithGoogleOption.Builder(serverClientId = clientId).build())
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val res = currentUser.linkWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onSuccess(res.user?.providerData?.map { it.providerId }.orEmpty())
            } else {
                onError(if (isEnglish) "Unexpected Google credential type." else "نوع بيانات Google غير متوقع.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google account linking cancelled: ${e.message}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val code = (e as? FirebaseAuthException)?.errorCode
            onError(AuthValidation.mapAuthError(code, e.localizedMessage, isEnglish))
        }
    }
}


