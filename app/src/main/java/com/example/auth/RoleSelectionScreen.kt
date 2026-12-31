package com.example.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.AppEdition
import com.example.ui.components.NagdaLogo
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoBorderLight
import com.example.ui.theme.MonoCharcoal
import com.example.ui.theme.MonoNeutralGray
import com.example.ui.theme.MonoOffWhite
import com.example.ui.theme.MonoWhite
import com.example.ui.theme.NagdaGradients
import com.example.ui.theme.PremiumGold

private data class RoleCardSpec(
    val edition: AppEdition,
    val title: String,
    val icon: ImageVector,
    val isPrimaryHighlighted: Boolean,
    val testTag: String
)

private val ROLE_CARDS = listOf(
    RoleCardSpec(
        edition = AppEdition.CUSTOMER,
        title = "تطبيق العميل",
        icon = Icons.Rounded.DirectionsCar,
        isPrimaryHighlighted = true,
        testTag = "role_card_customer"
    ),
    RoleCardSpec(
        edition = AppEdition.TECHNICIAN,
        title = "تطبيق الفني والصنايعي",
        icon = Icons.Rounded.Build,
        isPrimaryHighlighted = false,
        testTag = "role_card_technician"
    ),
    RoleCardSpec(
        edition = AppEdition.MERCHANT,
        title = "تطبيق التاجر وقطع الغيار",
        icon = Icons.Rounded.Storefront,
        isPrimaryHighlighted = false,
        testTag = "role_card_merchant"
    )
)

/**
 * Screen 1 — RoleSelectionScreen (بوابة اختيار نوع التطبيق)
 * Exact visual match to approved Nagda Egypt RTL mockup.
 * Strictly excludes the Admin Control Panel from the role list.
 */
@Composable
fun RoleSelectionScreen(
    onSelectRole: (AppEdition) -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MonoOffWhite)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 24.dp, vertical = 20.dp)
                    .widthIn(max = 480.dp)
                    .align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Spacer(modifier = Modifier.height(12.dp))

                // Top Brand Header
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NagdaLogo(
                        size = 92.dp,
                        isDarkSurface = false
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "نجدة مصر",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MonoBlack,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "المنظومة الذكية للصيانة السريعة\nوخدمات السيارات",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MonoNeutralGray,
                        textAlign = TextAlign.Center
                    )
                }

                // Middle Role Picker (3 Compact Cards Only)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "اختر التطبيق المناسب لك:",
                        style = MaterialTheme.typography.titleMedium,
                        color = MonoBlack,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )

                    ROLE_CARDS.forEach { card ->
                        RoleSelectionCard(
                            spec = card,
                            onClick = { onSelectRole(card.edition) }
                        )
                    }
                }

                // Calm Footer
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    HorizontalDivider(color = MonoBorderLight, thickness = 1.dp)
                    Text(
                        text = "القاهرة الكبرى • خدمة طوارئ ذكية على مدار 24 ساعة",
                        style = MaterialTheme.typography.bodySmall,
                        color = MonoNeutralGray,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun RoleSelectionCard(
    spec: RoleCardSpec,
    onClick: () -> Unit
) {
    val contentColor = if (spec.isPrimaryHighlighted) MonoWhite else MonoBlack
    val badgeBg = if (spec.isPrimaryHighlighted) PremiumGold.copy(alpha = 0.22f) else MonoBlack
    val badgeIconTint = if (spec.isPrimaryHighlighted) PremiumGold else MonoWhite
    val border = if (spec.isPrimaryHighlighted) {
        BorderStroke(1.2.dp, PremiumGold.copy(alpha = 0.72f))
    } else {
        BorderStroke(1.dp, MonoBorderLight)
    }

    Surface(
        color = if (spec.isPrimaryHighlighted) MonoBlack else MonoWhite,
        shape = RoundedCornerShape(18.dp),
        border = border,
        shadowElevation = if (spec.isPrimaryHighlighted) 5.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(74.dp)
            .clickable(onClick = onClick)
            .testTag(spec.testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (spec.isPrimaryHighlighted) Modifier.background(NagdaGradients.ObsidianGoldCard) else Modifier
                )
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Leading role icon circle
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = spec.icon,
                    contentDescription = null,
                    tint = badgeIconTint,
                    modifier = Modifier.size(22.dp)
                )
            }

            // Compact role label (no long descriptions)
            Text(
                text = spec.title,
                style = MaterialTheme.typography.titleMedium,
                color = contentColor,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )

            // Trailing chevron pointing left in RTL
            Icon(
                imageVector = Icons.Rounded.ChevronLeft,
                contentDescription = null,
                tint = contentColor.copy(alpha = 0.78f),
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
