package com.example.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.AppEdition
import com.example.ui.components.EditionOptionCard
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoWhite

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AuthScreen(
    initialEdition: AppEdition,
    isDarkMono: Boolean,
    isEnglish: Boolean,
    onToggleDarkMono: () -> Unit,
    onToggleLanguage: () -> Unit,
    onSelectEdition: (AppEdition) -> Unit,
    onAuthSuccess: (AppEdition) -> Unit,
    onContinueAsGuest: (AppEdition) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var selectedEdition by remember(initialEdition) { mutableStateOf(initialEdition) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showAdminGate by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { onAuthSuccess(selectedEdition) },
            onUnauthenticated = {},
            scope = scope
        )
    }

    // Crisp flat monochrome canvas — renders instantaneously with zero overdraw jank
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Utility Row: Language toggle + Monochrome Light/Dark toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(50.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .clickable(onClick = onToggleLanguage)
                        .testTag("auth_language_toggle")
                ) {
                    Text(
                        text = if (isEnglish) "عربي | EN" else "EN | عربي",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }

                IconButton(
                    onClick = onToggleDarkMono,
                    modifier = Modifier.testTag("auth_theme_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Contrast,
                        contentDescription = if (isDarkMono) "وضع أبيض" else "وضع أسود",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Minimal Monochrome Brand Header (Matches Blueprint v5.0 Page 2)
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DirectionsCar,
                        contentDescription = "شعار نجدة إيجيبت",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Text(
                    text = if (isEnglish) "Nagda Egypt" else "نجدة إيجيبت",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = if (isEnglish) {
                        "Unified Gateway • Auto Parts, SOS & Maintenance"
                    } else {
                        "بوابة موحدة • قطع الغيار، الصيانة، والاستغاثة الذكية"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                // Monochrome pill tags
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(
                        if (isEnglish) "White / Black" else "أبيض / أسود / رمادي",
                        if (isEnglish) "3 Isolated Apps" else "3 تطبيقات مستقلة",
                        if (isEnglish) "Smart QR" else "استيكر QR"
                    ).forEach { tag ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(50.dp)
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 3 Primary Visible Gateway Cards (Customer / Mechanic / Merchant)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isEnglish) "Choose your app module:" else "اختر التطبيق المناسب لك:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                listOf(AppEdition.CUSTOMER, AppEdition.TECHNICIAN, AppEdition.MERCHANT).forEach { edition ->
                    EditionOptionCard(
                        edition = edition,
                        selected = selectedEdition == edition,
                        isEnglish = isEnglish,
                        onClick = {
                            selectedEdition = edition
                            onSelectEdition(edition)
                        }
                    )
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(12.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Primary Entry Buttons
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        errorMessage = null
                        isLoading = true
                        onSelectEdition(selectedEdition)
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isLoading = false
                                onAuthSuccess(selectedEdition)
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                errorMessage = msg
                            },
                            scope = scope,
                            onAuthCancelled = { isLoading = false }
                        )
                    },
                    enabled = !isLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("google_sign_in_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        val label = if (isEnglish) {
                            "Sign in with Google • ${selectedEdition.shortTitleEn}"
                        } else {
                            "ابدأ بحساب Google • تطبيق ${selectedEdition.shortTitleAr}"
                        }
                        Text(text = label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = {
                        onSelectEdition(selectedEdition)
                        onContinueAsGuest(selectedEdition)
                    },
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("continue_as_guest_button")
                ) {
                    val label = if (isEnglish) {
                        "Continue as Guest • ${selectedEdition.shortTitleEn}"
                    } else {
                        "الدخول السريع بدون حساب • ${selectedEdition.shortTitleAr}"
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(Modifier.height(4.dp))

                // Version footer — long-press opens the discreet Admin Gate modal (Blueprint v5.0 Page 2)
                Text(
                    text = if (isEnglish) "v1.0.0 • Hold for Admin Gate" else "v1.0.0 • اضغط مطولاً لبوابة الإدارة",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50.dp))
                        .combinedClickable(
                            onClick = {},
                            onLongClick = { showAdminGate = true }
                        )
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("version_admin_gate_trigger")
                )
            }
        }
    }

    if (showAdminGate) {
        AlertDialog(
            onDismissRequest = { showAdminGate = false },
            containerColor = MonoBlack,
            titleContentColor = MonoWhite,
            textContentColor = MonoWhite.copy(alpha = 0.85f),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.AdminPanelSettings,
                    contentDescription = null,
                    tint = MonoWhite,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = if (isEnglish) "Central Admin Gate" else "بوابة الإدارة المركزية",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (isEnglish) {
                        "Enter the operations control panel to monitor live Cairo dispatches, manage currencies (EGP/USD), notifications, and smart QR batches."
                    } else {
                        "الدخول إلى لوحة التحكم المركزية لمراقبة البث اللحظي، إدارة العملات (EGP/USD)، إعدادات الإشعارات، والاستيكر الذكي."
                    },
                    textAlign = TextAlign.Center
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAdminGate = false
                        onSelectEdition(AppEdition.ADMIN)
                        onContinueAsGuest(AppEdition.ADMIN)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MonoWhite, contentColor = MonoBlack)
                ) {
                    Text(if (isEnglish) "Open Admin Panel" else "فتح لوحة التحكم", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAdminGate = false }) {
                    Text(if (isEnglish) "Close" else "إغلاق", color = MonoWhite.copy(alpha = 0.72f))
                }
            }
        )
    }
}
