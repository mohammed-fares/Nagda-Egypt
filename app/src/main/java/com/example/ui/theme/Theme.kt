package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val MonoLightScheme = lightColorScheme(
    primary = MonoBlack,
    onPrimary = MonoWhite,
    primaryContainer = MonoSoftGray,
    onPrimaryContainer = MonoBlack,
    secondary = MonoDarkSlate,
    onSecondary = MonoWhite,
    secondaryContainer = ColorTokens.LightPillBg,
    onSecondaryContainer = MonoBlack,
    tertiary = MonoMidGray,
    onTertiary = MonoWhite,
    tertiaryContainer = MonoSoftGray,
    onTertiaryContainer = MonoCharcoal,
    error = MonoBlack,
    onError = MonoWhite,
    errorContainer = ColorTokens.LightAlertBg,
    onErrorContainer = MonoBlack,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = MonoMist,
    outlineVariant = LightOutline
)

private val MonoDarkScheme = darkColorScheme(
    primary = MonoWhite,
    onPrimary = MonoBlack,
    primaryContainer = MonoGraphite,
    onPrimaryContainer = MonoWhite,
    secondary = MonoSilver,
    onSecondary = MonoBlack,
    secondaryContainer = MonoCharcoal,
    onSecondaryContainer = MonoWhite,
    tertiary = MonoMist,
    onTertiary = MonoBlack,
    tertiaryContainer = MonoGraphite,
    onTertiaryContainer = MonoWhite,
    error = MonoWhite,
    onError = MonoBlack,
    errorContainer = ColorTokens.DarkAlertBg,
    onErrorContainer = MonoWhite,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = MonoDarkSlate,
    outlineVariant = DarkOutline
)

private object ColorTokens {
    val LightPillBg = androidx.compose.ui.graphics.Color(0xFFEAEAEF)
    val LightAlertBg = androidx.compose.ui.graphics.Color(0xFFE4E4E8)
    val DarkAlertBg = androidx.compose.ui.graphics.Color(0xFF2B2B30)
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
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) MonoDarkScheme else MonoLightScheme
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
