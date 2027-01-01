package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppEdition
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoWhite
import com.example.ui.theme.NagdaGradients
import com.example.ui.theme.PremiumGold
import com.example.ui.theme.PremiumGoldBorder
import com.example.ui.theme.PremiumGoldDark
import com.example.ui.theme.PremiumGoldSoft
import com.example.ui.theme.RoleAdminRed
import com.example.ui.theme.RoleMerchantGray
import com.example.ui.theme.RoleTechBlue
import com.example.ui.theme.RouteEmerald
import com.example.ui.theme.RouteEmeraldDark
import com.example.ui.theme.RouteEmeraldSoft
import com.example.ui.theme.roleHeroGradient
import com.example.ui.theme.rolePrimaryColor

fun AppEdition.icon(): ImageVector = when (this) {
    AppEdition.CUSTOMER -> Icons.Rounded.DirectionsCar
    AppEdition.TECHNICIAN -> Icons.Rounded.Build
    AppEdition.MERCHANT -> Icons.Rounded.Inventory2
    AppEdition.ADMIN -> Icons.Rounded.Radar
}

@Composable
fun EditionOptionCard(
    edition: AppEdition,
    selected: Boolean,
    isEnglish: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor = rolePrimaryColor(edition)
    val contentColor = if (selected) MonoWhite else MaterialTheme.colorScheme.onSurface
    val secondaryColor = if (selected) MonoWhite.copy(alpha = 0.82f) else MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = if (selected) accentColor else MaterialTheme.colorScheme.outlineVariant
    val badgeBg = if (selected) MonoWhite.copy(alpha = 0.2f) else accentColor.copy(alpha = 0.12f)
    val badgeTint = if (selected) MonoWhite else accentColor

    Surface(
        color = if (selected) accentColor else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        shadowElevation = if (selected) 4.dp else 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("edition_card_${edition.roleKey}")
    ) {
        Column(
            modifier = Modifier
                .then(
                    if (selected) Modifier.background(roleHeroGradient(edition)) else Modifier
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(badgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = edition.icon(),
                        contentDescription = null,
                        tint = badgeTint,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isEnglish) edition.titleEn else edition.titleAr,
                            style = MaterialTheme.typography.titleMedium,
                            color = contentColor,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            color = badgeBg,
                            shape = RoundedCornerShape(50.dp)
                        ) {
                            Text(
                                text = if (isEnglish) edition.audienceEn else edition.audienceAr,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeTint,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = if (isEnglish) edition.subtitleEn else edition.subtitleAr,
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryColor
                    )
                }

                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = if (isEnglish) "Selected" else "النسخة المختارة",
                        tint = PremiumGold,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            AnimatedVisibility(visible = selected) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    HorizontalDivider(
                        color = PremiumGold.copy(alpha = 0.25f),
                        thickness = 1.dp
                    )
                    Spacer(Modifier.height(2.dp))
                    edition.featuresAr.forEach { feature ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(RouteEmerald)
                            )
                            Text(
                                text = feature,
                                style = MaterialTheme.typography.bodySmall,
                                color = secondaryColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ActiveEditionTopBar(
    edition: AppEdition,
    isGuestMode: Boolean,
    isDarkMono: Boolean,
    isEnglish: Boolean,
    currencyCode: String,
    onToggleDarkMono: () -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleCurrency: () -> Unit,
    modifier: Modifier = Modifier
) {
    val badgeColors = when (edition) {
        AppEdition.CUSTOMER -> Triple(MonoBlack, MonoWhite, MonoBlack)
        AppEdition.TECHNICIAN -> Triple(RoleTechBlue, MonoWhite, RoleTechBlue)
        AppEdition.MERCHANT -> Triple(RoleMerchantGray, MonoWhite, RoleMerchantGray)
        AppEdition.ADMIN -> Triple(RoleAdminRed, MonoWhite, RoleAdminRed)
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NagdaLogo(
                        size = 34.dp,
                        isDarkSurface = isDarkMono,
                        goldRim = edition == AppEdition.ADMIN,
                        badgeBorderColor = MaterialTheme.colorScheme.surface
                    )
                    Column {
                        Text(
                            text = if (isEnglish) "Nagda Egypt" else "نجدة مصر",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isEnglish) "Smart Roadside Help" else "مساعدة الطريق الذكية",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    // Currency toggle pill
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier
                            .clickable(onClick = onToggleCurrency)
                            .testTag("toggle_currency_button")
                    ) {
                        Text(
                            text = currencyCode,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                        )
                    }

                    // Bilingual toggle pill
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier
                            .clickable(onClick = onToggleLanguage)
                            .testTag("toggle_language_button")
                    ) {
                        Text(
                            text = if (isEnglish) "عربي" else "EN",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                        )
                    }

                    // Light / Dark Obsidian toggle (full 48dp touch target)
                    IconButton(
                        onClick = onToggleDarkMono,
                        modifier = Modifier.testTag("toggle_monochrome_theme_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Contrast,
                            contentDescription = if (isDarkMono) "التبديل للوضع الفاتح" else "التبديل للوضع الداكن",
                            tint = if (isDarkMono) PremiumGold else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Role-accented edition badge
                    Surface(
                        color = badgeColors.first,
                        shape = RoundedCornerShape(50.dp),
                        border = BorderStroke(1.dp, badgeColors.third),
                        modifier = Modifier.testTag("active_edition_badge")
                    ) {
                        Text(
                            text = if (isEnglish) edition.shortTitleEn else edition.shortTitleAr,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = badgeColors.second,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
        }
    }
}
