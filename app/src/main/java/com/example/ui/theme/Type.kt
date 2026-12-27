package com.example.ui.theme

import android.os.Build
import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.sp
import com.example.R

/**
 * Loads true optical weight axes from the bundled Cairo variable font
 * (full Arabic + Latin + Eastern/Western numerals, wght axis 200..1000)
 * on API 26+, with safe fallback to the resource default weight on API 24-25.
 */
@OptIn(ExperimentalTextApi::class)
private fun cairoFont(fontWeight: FontWeight, axisWeight: Int): Font {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Font(
            resId = R.font.cairo,
            weight = fontWeight,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(axisWeight)
            )
        )
    } else {
        Font(
            resId = R.font.cairo,
            weight = fontWeight
        )
    }
}

val CairoFontFamily = FontFamily(
    cairoFont(FontWeight.Thin, 200),
    cairoFont(FontWeight.ExtraLight, 200),
    cairoFont(FontWeight.Light, 300),
    cairoFont(FontWeight.Normal, 400),
    cairoFont(FontWeight.Medium, 500),
    cairoFont(FontWeight.SemiBold, 600),
    cairoFont(FontWeight.Bold, 700),
    cairoFont(FontWeight.ExtraBold, 800),
    cairoFont(FontWeight.Black, 900)
)

/**
 * Every style uses [TextDirection.Content] so Arabic and English text both render
 * naturally in their proper direction inside every label, dialog, and input field.
 */
val NagdaTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 44.sp,
        lineHeight = 56.sp,
        textDirection = TextDirection.Content
    ),
    displayMedium = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 36.sp,
        lineHeight = 46.sp,
        textDirection = TextDirection.Content
    ),
    displaySmall = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 40.sp,
        textDirection = TextDirection.Content
    ),
    headlineLarge = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 28.sp,
        lineHeight = 38.sp,
        textDirection = TextDirection.Content
    ),
    headlineMedium = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 34.sp,
        textDirection = TextDirection.Content
    ),
    headlineSmall = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 30.sp,
        textDirection = TextDirection.Content
    ),
    titleLarge = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 27.sp,
        textDirection = TextDirection.Content
    ),
    titleMedium = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 23.sp,
        textDirection = TextDirection.Content
    ),
    titleSmall = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 20.sp,
        textDirection = TextDirection.Content
    ),
    bodyLarge = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 24.sp,
        textDirection = TextDirection.Content
    ),
    bodyMedium = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 21.sp,
        textDirection = TextDirection.Content
    ),
    bodySmall = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.5.sp,
        lineHeight = 18.sp,
        textDirection = TextDirection.Content
    ),
    labelLarge = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        textDirection = TextDirection.Content
    ),
    labelMedium = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        textDirection = TextDirection.Content
    ),
    labelSmall = TextStyle(
        fontFamily = CairoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        textDirection = TextDirection.Content
    )
)
