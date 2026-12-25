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
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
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
