package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Nagda Egypt Unified Signature Palette (Extracted from Approved Visual References)
// Core Obsidian & Neutral Surfaces
val MonoBlack = Color(0xFF111111)           // Matte Obsidian primary surface, logo & primary CTAs
val MonoObsidianDeep = Color(0xFF0D0E11)    // Deep Obsidian dark-mode background
val MonoObsidianWarm = Color(0xFF242016)    // Warm Obsidian-Gold card highlight end
val MonoCharcoal = Color(0xFF1B1C20)        // Elevated Charcoal for luxury dark cards
val MonoGraphite = Color(0xFF2A2E37)        // Graphite dark-mode hairline border
val MonoDarkSlate = Color(0xFF3F3F46)       // Dark Slate Gray
val MonoMidGray = Color(0xFF52525B)         // Mid-Dark Gray
val MonoNeutralGray = Color(0xFF6B7280)     // Neutral Gray for calm subtitles & captions
val MonoSilver = Color(0xFFA1A1AA)          // Silver Gray
val MonoMist = Color(0xFFD4D4D8)            // Light Mist Gray
val MonoBorderLight = Color(0xFFE5E7EB)     // Crisp hairline card border (#E5E7EB)
val MonoSoftGray = Color(0xFFF1F3F6)        // Soft cool-neutral input / chip fill
val MonoOffWhite = Color(0xFFF6F7F9)        // Calm off-white floating-card canvas (#F6F7F9)
val MonoWhite = Color(0xFFFFFFFF)           // Pure White card surface

// Signature Accent Colors from Reference Attachments
val EmergencyRed = Color(0xFFE53935)        // SOS Emergency Crimson
val EmergencyRedDeep = Color(0xFFDC2626)    // Deep SOS button core
val EmergencyRedSoft = Color(0xFFFEF2F2)    // Soft crimson tint container
val EmergencyRedDark = Color(0xFFB91C1C)    // High-contrast crimson text

val RouteEmerald = Color(0xFF10B981)        // Active route, online toggle, accept CTA & escrow
val RouteEmeraldDeep = Color(0xFF059669)    // Deeper emerald for gradients
val RouteEmeraldDark = Color(0xFF047857)    // High-contrast emerald text
val RouteEmeraldSoft = Color(0xFFECFDF5)    // Soft emerald tint container

val PremiumGold = Color(0xFFC9A24A)         // Signature Brushed Metallic Gold
val PremiumGoldBright = Color(0xFFD4AF37)   // Luminous Gold for balances, stars & borders
val PremiumGoldSheen = Color(0xFFE6C87A)    // Light specular highlight for gold buttons
val PremiumGoldSoft = Color(0xFFFBF5E6)     // Warm champagne-gold tint container
val PremiumGoldBorder = Color(0xFFE6CFA0)   // Subtle gold border on light cards
val PremiumGoldDark = Color(0xFF8A6A1E)     // High-contrast gold ink on light backgrounds

val AccentBlue = Color(0xFF2563EB)          // Clean telemetry / maps accent blue
val AccentBlueSoft = Color(0xFFEFF6FF)      // Soft blue info container
val WhatsAppGreen = Color(0xFF25D366)       // WhatsApp channel brand icon

// Stylized Cairo Map Surface Tokens
val MapBgLight = Color(0xFFEEF1F4)
val MapWaterLight = Color(0xFFC6DFF6)
val MapParkLight = Color(0xFFD8EFE1)
val MapRoadLight = Color(0xFFFFFFFF)
val MapBgDark = Color(0xFF121418)
val MapWaterDark = Color(0xFF19293A)
val MapParkDark = Color(0xFF16271D)
val MapRoadDark = Color(0xFF242832)

// Semantic Aliases (Upgraded to Full Reference Palette)
val NagdaNavy = MonoBlack
val NagdaNavyLight = MonoCharcoal
val NagdaNavyDark = MonoObsidianDeep
val NagdaNavyContainer = MonoSoftGray

val RescueAmber = PremiumGold
val RescueAmberLight = PremiumGoldBright
val RescueAmberDark = PremiumGoldDark
val RescueAmberContainer = PremiumGoldSoft

val OasisEmerald = RouteEmerald
val OasisEmeraldContainer = RouteEmeraldSoft

val IncidentCrimson = EmergencyRed
val IncidentCrimsonContainer = EmergencyRedSoft

val TransitBlue = AccentBlue
val TransitBlueContainer = AccentBlueSoft

// Light Mode Surfaces (Default — Floating Cards Aesthetic)
val LightBackground = MonoOffWhite
val LightSurface = MonoWhite
val LightSurfaceVariant = MonoSoftGray
val LightOutline = MonoBorderLight
val LightTextPrimary = MonoBlack
val LightTextSecondary = MonoNeutralGray

// Dark Mode Surfaces (True Obsidian Aesthetic)
val DarkBackground = MonoObsidianDeep
val DarkSurface = Color(0xFF15171C)
val DarkSurfaceVariant = Color(0xFF1D2027)
val DarkOutline = MonoGraphite
val DarkTextPrimary = Color(0xFFF5F6F8)
val DarkTextSecondary = MonoSilver

// Role-Specific Edition Palettes
val RoleCustomerPrimary = MonoBlack               // Customer: Black (#111111)
val RoleCustomerDeep = Color(0xFF0A0B0D)
val RoleCustomerContainer = MonoSoftGray

val RoleTechBlue = Color(0xFF1D4ED8)              // Technician / Mechanic: Blue
val RoleTechBlueBright = Color(0xFF3B82F6)
val RoleTechBlueDeep = Color(0xFF1E3A8A)
val RoleTechBlueSoft = Color(0xFFDBEAFE)
val RoleTechBlueLightDarkMode = Color(0xFF60A5FA)

val RoleMerchantGray = Color(0xFF374151)          // Merchant: Dark Gray
val RoleMerchantGrayDeep = Color(0xFF1F2937)
val RoleMerchantGraySoft = Color(0xFFE5E7EB)
val RoleMerchantGrayLightDarkMode = Color(0xFFD1D5DB)

val RoleAdminRed = Color(0xFFDC2626)              // Admin: Red
val RoleAdminRedDeep = Color(0xFF991B1B)
val RoleAdminRedSoft = Color(0xFFFEE2E2)
val RoleAdminRedLightDarkMode = Color(0xFFF87171)

// Reusable Signature Gradient Brushes (Matches Reference Attachments)
object NagdaGradients {
    val ObsidianGoldCard: Brush = Brush.linearGradient(
        colors = listOf(Color(0xFF101114), Color(0xFF1B1B1D), MonoObsidianWarm)
    )

    val TechnicianBlueCard: Brush = Brush.linearGradient(
        colors = listOf(Color(0xFF0F1E4A), RoleTechBlueDeep, RoleTechBlue)
    )

    val MerchantGrayCard: Brush = Brush.linearGradient(
        colors = listOf(Color(0xFF181C22), RoleMerchantGrayDeep, RoleMerchantGray)
    )

    val AdminRedCard: Brush = Brush.linearGradient(
        colors = listOf(Color(0xFF450A0A), RoleAdminRedDeep, RoleAdminRed)
    )

    val ObsidianSurface: Brush = Brush.verticalGradient(
        colors = listOf(Color(0xFF16171A), MonoBlack)
    )

    val MetallicGoldButton: Brush = Brush.horizontalGradient(
        colors = listOf(PremiumGold, PremiumGoldSheen, PremiumGoldBright)
    )

    val EmeraldAction: Brush = Brush.horizontalGradient(
        colors = listOf(RouteEmeraldDeep, RouteEmerald)
    )

    val CrimsonSos: Brush = Brush.radialGradient(
        colors = listOf(Color(0xFFEF5350), EmergencyRed, EmergencyRedDark)
    )

    val HeroOverlay: Brush = Brush.horizontalGradient(
        colors = listOf(
            Color(0xEB0E1014),
            Color(0xAD111114),
            Color(0x33111114)
        )
    )
}
