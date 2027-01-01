package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.AppEdition

fun rolePrimaryColor(edition: AppEdition): Color = when (edition) {
    AppEdition.CUSTOMER -> RoleCustomerPrimary
    AppEdition.TECHNICIAN -> RoleTechBlue
    AppEdition.MERCHANT -> RoleMerchantGray
    AppEdition.ADMIN -> RoleAdminRed
}

fun roleHeroGradient(edition: AppEdition): Brush = when (edition) {
    AppEdition.CUSTOMER -> NagdaGradients.ObsidianGoldCard
    AppEdition.TECHNICIAN -> NagdaGradients.TechnicianBlueCard
    AppEdition.MERCHANT -> NagdaGradients.MerchantGrayCard
    AppEdition.ADMIN -> NagdaGradients.AdminRedCard
}

private fun lightSchemeFor(edition: AppEdition) = when (edition) {
    AppEdition.CUSTOMER -> lightColorScheme(
        primary = RoleCustomerPrimary,
        onPrimary = MonoWhite,
        primaryContainer = RoleCustomerContainer,
        onPrimaryContainer = RoleCustomerPrimary,
        secondary = RouteEmerald,
        onSecondary = MonoWhite,
        secondaryContainer = RouteEmeraldSoft,
        onSecondaryContainer = RouteEmeraldDark,
        tertiary = PremiumGold,
        onTertiary = MonoBlack,
        tertiaryContainer = PremiumGoldSoft,
        onTertiaryContainer = PremiumGoldDark,
        error = EmergencyRed,
        onError = MonoWhite,
        errorContainer = EmergencyRedSoft,
        onErrorContainer = EmergencyRedDark,
        background = LightBackground,
        onBackground = LightTextPrimary,
        surface = LightSurface,
        onSurface = LightTextPrimary,
        surfaceVariant = LightSurfaceVariant,
        onSurfaceVariant = LightTextSecondary,
        outline = MonoMist,
        outlineVariant = LightOutline
    )
    AppEdition.TECHNICIAN -> lightColorScheme(
        primary = RoleTechBlue,
        onPrimary = MonoWhite,
        primaryContainer = RoleTechBlueSoft,
        onPrimaryContainer = RoleTechBlueDeep,
        secondary = RouteEmerald,
        onSecondary = MonoWhite,
        secondaryContainer = RouteEmeraldSoft,
        onSecondaryContainer = RouteEmeraldDark,
        tertiary = PremiumGold,
        onTertiary = MonoBlack,
        tertiaryContainer = PremiumGoldSoft,
        onTertiaryContainer = PremiumGoldDark,
        error = EmergencyRed,
        onError = MonoWhite,
        errorContainer = EmergencyRedSoft,
        onErrorContainer = EmergencyRedDark,
        background = Color(0xFFF3F6FC),
        onBackground = Color(0xFF0F172A),
        surface = MonoWhite,
        onSurface = Color(0xFF0F172A),
        surfaceVariant = Color(0xFFE7EFFC),
        onSurfaceVariant = Color(0xFF475569),
        outline = Color(0xFFBFDBFE),
        outlineVariant = Color(0xFFD6E4F7)
    )
    AppEdition.MERCHANT -> lightColorScheme(
        primary = RoleMerchantGray,
        onPrimary = MonoWhite,
        primaryContainer = RoleMerchantGraySoft,
        onPrimaryContainer = RoleMerchantGrayDeep,
        secondary = RouteEmerald,
        onSecondary = MonoWhite,
        secondaryContainer = RouteEmeraldSoft,
        onSecondaryContainer = RouteEmeraldDark,
        tertiary = PremiumGold,
        onTertiary = MonoBlack,
        tertiaryContainer = PremiumGoldSoft,
        onTertiaryContainer = PremiumGoldDark,
        error = EmergencyRed,
        onError = MonoWhite,
        errorContainer = EmergencyRedSoft,
        onErrorContainer = EmergencyRedDark,
        background = Color(0xFFF4F5F6),
        onBackground = RoleMerchantGrayDeep,
        surface = MonoWhite,
        onSurface = RoleMerchantGrayDeep,
        surfaceVariant = Color(0xFFE8EAED),
        onSurfaceVariant = Color(0xFF525866),
        outline = Color(0xFFD1D5DB),
        outlineVariant = Color(0xFFE1E4E8)
    )
    AppEdition.ADMIN -> lightColorScheme(
        primary = RoleAdminRed,
        onPrimary = MonoWhite,
        primaryContainer = RoleAdminRedSoft,
        onPrimaryContainer = RoleAdminRedDeep,
        secondary = RouteEmerald,
        onSecondary = MonoWhite,
        secondaryContainer = RouteEmeraldSoft,
        onSecondaryContainer = RouteEmeraldDark,
        tertiary = PremiumGold,
        onTertiary = MonoBlack,
        tertiaryContainer = PremiumGoldSoft,
        onTertiaryContainer = PremiumGoldDark,
        error = EmergencyRedDark,
        onError = MonoWhite,
        errorContainer = RoleAdminRedSoft,
        onErrorContainer = RoleAdminRedDeep,
        background = Color(0xFFFAF5F5),
        onBackground = Color(0xFF1F1111),
        surface = MonoWhite,
        onSurface = Color(0xFF1F1111),
        surfaceVariant = Color(0xFFF5E6E6),
        onSurfaceVariant = Color(0xFF6B4C4C),
        outline = Color(0xFFFCA5A5),
        outlineVariant = Color(0xFFEDDADA)
    )
}

private fun darkSchemeFor(edition: AppEdition) = when (edition) {
    AppEdition.CUSTOMER -> darkColorScheme(
        primary = PremiumGoldBright,
        onPrimary = MonoObsidianDeep,
        primaryContainer = Color(0xFF282317),
        onPrimaryContainer = PremiumGoldSheen,
        secondary = Color(0xFF34D399),
        onSecondary = Color(0xFF052E1E),
        secondaryContainer = Color(0xFF0B2A20),
        onSecondaryContainer = Color(0xFF6EE7B7),
        tertiary = PremiumGoldSheen,
        onTertiary = MonoObsidianDeep,
        tertiaryContainer = Color(0xFF2B2619),
        onTertiaryContainer = PremiumGoldSoft,
        error = Color(0xFFF87171),
        onError = Color(0xFF450A0A),
        errorContainer = Color(0xFF331414),
        onErrorContainer = Color(0xFFFECACA),
        background = DarkBackground,
        onBackground = DarkTextPrimary,
        surface = DarkSurface,
        onSurface = DarkTextPrimary,
        surfaceVariant = DarkSurfaceVariant,
        onSurfaceVariant = DarkTextSecondary,
        outline = Color(0xFF3A3F4A),
        outlineVariant = DarkOutline
    )
    AppEdition.TECHNICIAN -> darkColorScheme(
        primary = RoleTechBlueLightDarkMode,
        onPrimary = Color(0xFF082047),
        primaryContainer = Color(0xFF172554),
        onPrimaryContainer = Color(0xFFDBEAFE),
        secondary = Color(0xFF34D399),
        onSecondary = Color(0xFF052E1E),
        secondaryContainer = Color(0xFF0B2A20),
        onSecondaryContainer = Color(0xFF6EE7B7),
        tertiary = PremiumGoldSheen,
        onTertiary = MonoObsidianDeep,
        tertiaryContainer = Color(0xFF2B2619),
        onTertiaryContainer = PremiumGoldSoft,
        error = Color(0xFFF87171),
        onError = Color(0xFF450A0A),
        errorContainer = Color(0xFF331414),
        onErrorContainer = Color(0xFFFECACA),
        background = Color(0xFF0B1220),
        onBackground = Color(0xFFF1F5F9),
        surface = Color(0xFF111B2E),
        onSurface = Color(0xFFF1F5F9),
        surfaceVariant = Color(0xFF1B2A44),
        onSurfaceVariant = Color(0xFF94A3B8),
        outline = Color(0xFF334155),
        outlineVariant = Color(0xFF24334D)
    )
    AppEdition.MERCHANT -> darkColorScheme(
        primary = RoleMerchantGrayLightDarkMode,
        onPrimary = Color(0xFF111827),
        primaryContainer = Color(0xFF272E38),
        onPrimaryContainer = Color(0xFFF3F4F6),
        secondary = Color(0xFF34D399),
        onSecondary = Color(0xFF052E1E),
        secondaryContainer = Color(0xFF0B2A20),
        onSecondaryContainer = Color(0xFF6EE7B7),
        tertiary = PremiumGoldSheen,
        onTertiary = MonoObsidianDeep,
        tertiaryContainer = Color(0xFF2B2619),
        onTertiaryContainer = PremiumGoldSoft,
        error = Color(0xFFF87171),
        onError = Color(0xFF450A0A),
        errorContainer = Color(0xFF331414),
        onErrorContainer = Color(0xFFFECACA),
        background = Color(0xFF14171C),
        onBackground = Color(0xFFF3F4F6),
        surface = Color(0xFF1D2128),
        onSurface = Color(0xFFF3F4F6),
        surfaceVariant = Color(0xFF2A303A),
        onSurfaceVariant = Color(0xFF9CA3AF),
        outline = Color(0xFF4B5563),
        outlineVariant = Color(0xFF343B46)
    )
    AppEdition.ADMIN -> darkColorScheme(
        primary = RoleAdminRedLightDarkMode,
        onPrimary = Color(0xFF450A0A),
        primaryContainer = Color(0xFF4C1111),
        onPrimaryContainer = Color(0xFFFEE2E2),
        secondary = Color(0xFF34D399),
        onSecondary = Color(0xFF052E1E),
        secondaryContainer = Color(0xFF0B2A20),
        onSecondaryContainer = Color(0xFF6EE7B7),
        tertiary = PremiumGoldSheen,
        onTertiary = MonoObsidianDeep,
        tertiaryContainer = Color(0xFF2B2619),
        onTertiaryContainer = PremiumGoldSoft,
        error = Color(0xFFFCA5A5),
        onError = Color(0xFF450A0A),
        errorContainer = Color(0xFF3D1010),
        onErrorContainer = Color(0xFFFEE2E2),
        background = Color(0xFF140B0B),
        onBackground = Color(0xFFFEF2F2),
        surface = Color(0xFF1F1212),
        onSurface = Color(0xFFFEF2F2),
        surfaceVariant = Color(0xFF2E1A1A),
        onSurfaceVariant = Color(0xFFD6A8A8),
        outline = Color(0xFF5C2B2B),
        outlineVariant = Color(0xFF3F1F1F)
    )
}

val NagdaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun NagdaEgyptTheme(
    darkTheme: Boolean = false,
    isEnglish: Boolean = false,
    edition: AppEdition = AppEdition.CUSTOMER,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) darkSchemeFor(edition) else lightSchemeFor(edition)
    val layoutDirection = if (isEnglish) LayoutDirection.Ltr else LayoutDirection.Rtl
    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NagdaTypography,
            shapes = NagdaShapes
        ) {
            ProvideTextStyle(value = NagdaTypography.bodyLarge, content = content)
        }
    }
}
