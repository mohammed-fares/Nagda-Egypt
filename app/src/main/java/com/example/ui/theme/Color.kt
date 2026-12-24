package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Pure Monochrome Design System — White, Black, and Every Refined Shade of Gray Between
val MonoBlack = Color(0xFF0A0A0A)         // Primary Jet Black (buttons, hero cards, Admin Gate)
val MonoCharcoal = Color(0xFF18181B)      // Elevated Charcoal (gradients, dark surfaces)
val MonoGraphite = Color(0xFF27272A)      // Graphite (dark borders, subtle containers)
val MonoDarkSlate = Color(0xFF3F3F46)     // Dark Slate Gray (secondary emphasis)
val MonoMidGray = Color(0xFF52525B)       // Mid-Dark Gray (subheadings, muted icons)
val MonoNeutralGray = Color(0xFF71717A)   // Neutral Gray (captions, secondary labels)
val MonoSilver = Color(0xFFA1A1AA)        // Silver Gray (subtle dividers, icons on dark)
val MonoMist = Color(0xFFD4D4D8)          // Light Mist Gray (strong borders on light)
val MonoBorderLight = Color(0xFFE4E4E7)   // Hairline Light Gray border
val MonoSoftGray = Color(0xFFF4F4F5)      // Soft Paper Gray (surfaceVariant, input fills)
val MonoOffWhite = Color(0xFFF8F8FA)      // Clean Alabaster background
val MonoWhite = Color(0xFFFFFFFF)         // Pure White

// Semantic Aliases Mapped Strictly to Monochrome Shades (Zero Hue)
val NagdaNavy = MonoBlack
val NagdaNavyLight = MonoGraphite
val NagdaNavyDark = Color(0xFF000000)
val NagdaNavyContainer = MonoSoftGray

val RescueAmber = MonoCharcoal            // High-contrast monochrome primary action
val RescueAmberLight = MonoMist
val RescueAmberDark = MonoBlack
val RescueAmberContainer = Color(0xFFECECEE)

val OasisEmerald = MonoDarkSlate          // Calm confirmed/success gray-black tone
val OasisEmeraldContainer = Color(0xFFEAEAEF)

val IncidentCrimson = MonoBlack           // Urgent alerts stand out via solid jet black + contrast
val IncidentCrimsonContainer = Color(0xFFE2E2E6)

val TransitBlue = MonoMidGray             // Secondary neutral slate for tracking/operations
val TransitBlueContainer = MonoSoftGray

// Light Monochrome Surfaces (Default — Matches Master Blueprint v5.0)
val LightBackground = MonoOffWhite
val LightSurface = MonoWhite
val LightSurfaceVariant = MonoSoftGray
val LightOutline = MonoBorderLight
val LightTextPrimary = MonoBlack
val LightTextSecondary = MonoMidGray

// Dark Monochrome Surfaces (Instant Toggle Option)
val DarkBackground = MonoBlack
val DarkSurface = Color(0xFF141416)
val DarkSurfaceVariant = Color(0xFF202024)
val DarkOutline = MonoGraphite
val DarkTextPrimary = MonoWhite
val DarkTextSecondary = MonoSilver
