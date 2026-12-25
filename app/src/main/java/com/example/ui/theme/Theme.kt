package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val NagdaLightScheme = lightColorScheme(
    primary = MonoBlack,
    onPrimary = MonoWhite,
    primaryContainer = MonoSoftGray,
    onPrimaryContainer = MonoBlack,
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

private val NagdaDarkScheme = darkColorScheme(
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
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) NagdaDarkScheme else NagdaLightScheme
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
