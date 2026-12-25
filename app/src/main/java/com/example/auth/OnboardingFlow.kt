package com.example.auth

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.data.AppEdition

private enum class OnboardingStep {
    ROLE_SELECTION,
    AUTH_OTP,
    PERMISSIONS
}

/**
 * Coordinates the approved 3-screen Nagda Egypt Onboarding & Auth Flow:
 * 1. RoleSelectionScreen (Customer / Technician / Merchant)
 * 2. AuthOtpScreen (Mobile/Email + OTP delivery channel + 6-digit OTP verification)
 * 3. PermissionsScreen (Real Android GPS, Notifications & Camera runtime switches)
 */
@Composable
fun OnboardingFlow(
    initialEdition: AppEdition,
    onCompleted: (edition: AppEdition, contactLabel: String) -> Unit
) {
    var step by remember { mutableStateOf(OnboardingStep.ROLE_SELECTION) }
    var chosenEdition by remember(initialEdition) { mutableStateOf(initialEdition) }
    var verifiedContact by remember { mutableStateOf("") }

    when (step) {
        OnboardingStep.ROLE_SELECTION -> RoleSelectionScreen(
            onSelectRole = { edition ->
                chosenEdition = edition
                step = OnboardingStep.AUTH_OTP
            }
        )
        OnboardingStep.AUTH_OTP -> AuthOtpScreen(
            selectedEdition = chosenEdition,
            onBack = { step = OnboardingStep.ROLE_SELECTION },
            onOtpVerified = { contact ->
                verifiedContact = contact
                step = OnboardingStep.PERMISSIONS
            }
        )
        OnboardingStep.PERMISSIONS -> PermissionsScreen(
            onBack = { step = OnboardingStep.AUTH_OTP },
            onFinishOnboarding = {
                onCompleted(chosenEdition, verifiedContact)
            }
        )
    }
}
