package com.example.auth

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.data.AppEdition

data class OnboardingIdentity(
    val edition: AppEdition,
    val contactLabel: String,
    val displayName: String,
    val storeName: String = "",
    val commercialReg: String = "",
    val taxNumber: String = "",
    val commercialRegFileName: String = "",
    val commercialRegUri: String = "",
    val vatEnabled: Boolean = true,
    val authMethod: String = ""
)

private enum class OnboardingStep {
    ROLE_SELECTION,
    AUTH_OTP,
    PERMISSIONS
}

/**
 * Coordinates the 3-screen Nagda Egypt Onboarding & Auth Flow:
 * 1. RoleSelectionScreen (Customer / Technician / Merchant)
 * 2. AuthOtpScreen (4 independent auth methods: Phone/WhatsApp OTP, Email/Password, Google, Apple)
 * 3. PermissionsScreen (Real Android GPS, Notifications & Camera runtime switches)
 */
@Composable
fun OnboardingFlow(
    initialEdition: AppEdition,
    isEnglish: Boolean = false,
    onToggleLanguage: () -> Unit = {},
    onSocialAuthSuccess: (identity: OnboardingIdentity) -> Unit = {},
    onCompleted: (identity: OnboardingIdentity) -> Unit
) {
    var step by remember { mutableStateOf(OnboardingStep.ROLE_SELECTION) }
    var chosenEdition by remember(initialEdition) { mutableStateOf(initialEdition) }
    var pendingIdentity by remember {
        mutableStateOf(
            OnboardingIdentity(
                edition = initialEdition,
                contactLabel = "",
                displayName = ""
            )
        )
    }

    when (step) {
        OnboardingStep.ROLE_SELECTION -> RoleSelectionScreen(
            onSelectRole = { edition ->
                chosenEdition = edition
                step = OnboardingStep.AUTH_OTP
            }
        )
        OnboardingStep.AUTH_OTP -> AuthOtpScreen(
            selectedEdition = chosenEdition,
            isEnglish = isEnglish,
            onToggleLanguage = onToggleLanguage,
            onBack = { step = OnboardingStep.ROLE_SELECTION },
            onFirebaseAuthSuccess = onSocialAuthSuccess,
            onOtpVerified = { identity ->
                pendingIdentity = identity
                step = OnboardingStep.PERMISSIONS
            }
        )
        OnboardingStep.PERMISSIONS -> PermissionsScreen(
            onBack = { step = OnboardingStep.AUTH_OTP },
            onFinishOnboarding = {
                onCompleted(pendingIdentity.copy(edition = chosenEdition))
            }
        )
    }
}
