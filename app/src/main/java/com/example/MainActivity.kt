package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Emergency
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.OnboardingFlow
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutUser
import com.example.core.NagdaMessagingService
import com.example.core.configureAppCheck
import com.example.data.AppEdition
import com.example.data.ExtendedProfileStore
import com.example.data.LocalGuestRepository
import com.example.data.NagdaAiService
import com.example.data.NagdaFunctionsClient
import com.example.data.NagdaRepository
import com.example.data.UiState
import kotlinx.coroutines.launch
import com.example.ui.NagdaViewModel
import com.example.ui.components.ActiveEditionTopBar
import com.example.ui.components.RegisteredMerchantListing
import com.example.ui.screens.ChatInboxScreen
import com.example.ui.screens.ControlPanelScreen
import com.example.ui.screens.CustomerSosScreen
import com.example.ui.screens.MerchantPosScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.TechnicianProScreen
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.theme.EmergencyRed
import com.example.ui.theme.MonoBlack
import com.example.ui.theme.MonoWhite
import com.example.ui.theme.NagdaEgyptTheme
import com.example.ui.theme.PremiumGold
import com.example.ui.theme.PremiumGoldSoft
import com.example.ui.theme.RouteEmerald
import com.example.ui.theme.RouteEmeraldSoft
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.tasks.await

private data class NagdaTab(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private fun tabsForEdition(edition: AppEdition): List<NagdaTab> = when (edition) {
    AppEdition.CUSTOMER -> listOf(
        NagdaTab("sos", "الاستغاثة", "SOS", Icons.Rounded.Emergency, Icons.Outlined.Emergency, "nav_customer"),
        NagdaTab("chat", "المحادثات", "Chat", Icons.Rounded.Chat, Icons.Outlined.Chat, "nav_chat"),
        NagdaTab("garage", "ملفي وسياراتي", "Profile", Icons.Rounded.DirectionsCar, Icons.Outlined.DirectionsCar, "nav_garage")
    )
    AppEdition.TECHNICIAN -> listOf(
        NagdaTab("tech", "الطلبات", "Jobs", Icons.Rounded.Build, Icons.Outlined.Build, "nav_technician"),
        NagdaTab("chat", "المحادثات", "Chat", Icons.Rounded.Chat, Icons.Outlined.Chat, "nav_chat"),
        NagdaTab("garage", "الملف الشخصي", "Profile", Icons.Rounded.Storefront, Icons.Outlined.Storefront, "nav_garage")
    )
    AppEdition.MERCHANT -> listOf(
        NagdaTab("merchant", "الطلبات", "POS", Icons.Rounded.Inventory2, Icons.Outlined.Inventory2, "nav_merchant"),
        NagdaTab("chat", "المحادثات", "Chat", Icons.Rounded.Chat, Icons.Outlined.Chat, "nav_chat"),
        NagdaTab("garage", "ملف المتجر", "Profile", Icons.Rounded.Storefront, Icons.Outlined.Storefront, "nav_garage")
    )
    AppEdition.ADMIN -> listOf(
        NagdaTab("ops", "العمليات", "Ops", Icons.Rounded.Radar, Icons.Outlined.Radar, "nav_control"),
        NagdaTab("chat", "المحادثات", "Chat", Icons.Rounded.Chat, Icons.Outlined.Chat, "nav_chat"),
        NagdaTab("garage", "الملف الشخصي", "Profile", Icons.Rounded.Storefront, Icons.Outlined.Storefront, "nav_garage")
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 0: Ensure FirebaseApp is safely initialized before App Check, Auth, or UI.
        ensureFirebaseInitialized(this)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase operations.
        configureAppCheck(this, intent)
        NagdaMessagingService.ensureChannels(this)

        // STEP 2: Enable Edge-to-Edge layout and render Compose UI.
        val openAdminFromDeepLink = intent?.data?.let { uri ->
            uri.scheme == "https" && uri.host == "admin.nagda-egypt.com"
        } ?: false
        enableEdgeToEdge()
        setContent {
            NagdaAppRoot(openAdminFromDeepLink = openAdminFromDeepLink)
        }
    }

    private fun ensureFirebaseInitialized(context: Context) {
        if (FirebaseApp.getApps(context).isNotEmpty()) return
        try {
            val initialized = FirebaseApp.initializeApp(context)
            if (initialized != null || FirebaseApp.getApps(context).isNotEmpty()) {
                return
            }
        } catch (e: Exception) {
            Log.w("MainActivity", "Default FirebaseApp.initializeApp failed, trying resource-backed fallback", e)
        }

        // Resource-backed fallback using google-services generated string resources (no hardcoded keys in source).
        try {
            fun getStringRes(name: String): String {
                val resId = context.resources.getIdentifier(name, "string", context.packageName)
                return if (resId != 0) context.getString(resId).trim() else ""
            }
            val appId = getStringRes("google_app_id")
            val apiKey = getStringRes("google_api_key")
            val projectId = getStringRes("project_id")
            val storageBucket = getStringRes("google_storage_bucket")
            val senderId = getStringRes("gcm_defaultSenderId")

            if (appId.isNotEmpty() && apiKey.isNotEmpty() && projectId.isNotEmpty()) {
                val builder = FirebaseOptions.Builder()
                    .setApplicationId(appId)
                    .setApiKey(apiKey)
                    .setProjectId(projectId)
                if (storageBucket.isNotEmpty()) builder.setStorageBucket(storageBucket)
                if (senderId.isNotEmpty()) builder.setGcmSenderId(senderId)
                FirebaseApp.initializeApp(context, builder.build())
                Log.i("MainActivity", "FirebaseApp initialized via resource-backed FirebaseOptions fallback")
            } else {
                Log.e(
                    "MainActivity",
                    "Firebase string resources missing for package ${context.packageName}; verify google-services.json"
                )
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "Fallback FirebaseApp initialization failed", e)
        }
    }
}

@Composable
private fun NagdaAppRoot(openAdminFromDeepLink: Boolean = false) {
    val context = LocalContext.current
    val authSyncScope = rememberCoroutineScope()
    val prefs = remember(context) {
        context.applicationContext.getSharedPreferences("nagda_session_prefs", Context.MODE_PRIVATE)
    }
    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf(auth.currentUser) }
    var isGuestMode by remember {
        mutableStateOf(
            openAdminFromDeepLink || prefs.getBoolean("guest_mode_enabled", false)
        )
    }
    var verifiedContact by remember {
        mutableStateOf(prefs.getString("verified_contact", "") ?: "")
    }
    var verifiedDisplayName by remember {
        mutableStateOf(prefs.getString("verified_display_name", "") ?: "")
    }
    var selectedEdition by remember {
        mutableStateOf(
            if (openAdminFromDeepLink) AppEdition.ADMIN
            else AppEdition.fromKey(prefs.getString("selected_app_edition", AppEdition.CUSTOMER.roleKey))
        )
    }
    var verifiedIsAdmin by remember { mutableStateOf(false) }
    var verifiedRoleState by remember { mutableStateOf("CUSTOMER") }

    LaunchedEffect(currentUser?.uid, selectedEdition) {
        val u = currentUser
        if (u == null) {
            verifiedIsAdmin = false
            verifiedRoleState = "CUSTOMER"
        } else {
            val verifiedRole = try {
                val token = u.getIdToken(false).await()
                val role = token.claims["role"] as? String
                when {
                    role == "SUPER_ADMIN" -> "SUPER_ADMIN"
                    token.claims["admin"] == true || role == "ADMIN" -> "ADMIN"
                    else -> role ?: "CUSTOMER"
                }
            } catch (_: Exception) {
                "CUSTOMER"
            }
            verifiedRoleState = verifiedRole
            verifiedIsAdmin = verifiedRole == "ADMIN" || verifiedRole == "SUPER_ADMIN"
        }
    }

    LaunchedEffect(currentUser?.uid) {
        if (currentUser != null) {
            NagdaMessagingService.syncCurrentFcmToken(context, role = verifiedRoleState)
        }
    }
    var isDarkMono by remember {
        mutableStateOf(prefs.getBoolean("mono_dark_enabled", false))
    }
    var isEnglish by remember {
        mutableStateOf(prefs.getBoolean("english_enabled", false))
    }
    var currencyCode by remember {
        mutableStateOf(prefs.getString("currency_code", "EGP") ?: "EGP")
    }

    fun persistEdition(edition: AppEdition) {
        selectedEdition = edition
        prefs.edit().putString("selected_app_edition", edition.roleKey).apply()
    }

    fun toggleDarkMono() {
        isDarkMono = !isDarkMono
        prefs.edit().putBoolean("mono_dark_enabled", isDarkMono).apply()
    }

    fun toggleLanguage() {
        isEnglish = !isEnglish
        prefs.edit().putBoolean("english_enabled", isEnglish).apply()
    }

    fun toggleCurrency() {
        currencyCode = if (currencyCode == "EGP") "USD" else "EGP"
        prefs.edit().putString("currency_code", currencyCode).apply()
    }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
            if (firebaseAuth.currentUser != null) {
                isGuestMode = false
                prefs.edit().putBoolean("guest_mode_enabled", false).apply()
            }
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    NagdaEgyptTheme(darkTheme = isDarkMono, isEnglish = isEnglish, edition = selectedEdition) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            val user = currentUser
            when {
                user != null -> {
                    val uid = user.uid
                    key(uid) {
                        NagdaMainShell(
                            sessionKey = uid,
                            isGuestMode = false,
                            verifiedIsAdmin = verifiedIsAdmin,
                            verifiedRole = verifiedRoleState,
                            edition = if (selectedEdition == AppEdition.ADMIN && !verifiedIsAdmin) AppEdition.CUSTOMER else selectedEdition,
                            isDarkMono = isDarkMono,
                            isEnglish = isEnglish,
                            currencyCode = currencyCode,
                            onToggleDarkMono = ::toggleDarkMono,
                            onToggleLanguage = ::toggleLanguage,
                            onToggleCurrency = ::toggleCurrency,
                            onSwitchEdition = ::persistEdition,
                            userDisplayName = user.displayName ?: "عضو نجدة مصر",
                            userEmail = user.email ?: "",
                            onExitGuest = {}
                        )
                    }
                }
                isGuestMode -> {
                    key("guest_local") {
                        NagdaMainShell(
                            sessionKey = "guest_local",
                            isGuestMode = true,
                            verifiedIsAdmin = false,
                            verifiedRole = "GUEST",
                            edition = selectedEdition,
                            isDarkMono = isDarkMono,
                            isEnglish = isEnglish,
                            currencyCode = currencyCode,
                            onToggleDarkMono = ::toggleDarkMono,
                            onToggleLanguage = ::toggleLanguage,
                            onToggleCurrency = ::toggleCurrency,
                            onSwitchEdition = ::persistEdition,
                            userDisplayName = verifiedDisplayName.ifBlank {
                                when (selectedEdition) {
                                    AppEdition.TECHNICIAN -> "أحمد"
                                    AppEdition.MERCHANT -> "تاجر قطع غيار"
                                    AppEdition.ADMIN -> "م. محمد فارس"
                                    AppEdition.CUSTOMER -> "عميل نجدة مصر"
                                }
                            },
                            userEmail = verifiedContact,
                            onExitGuest = {
                                isGuestMode = false
                                verifiedContact = ""
                                verifiedDisplayName = ""
                                prefs.edit()
                                    .putBoolean("guest_mode_enabled", false)
                                    .putBoolean("onboarding_completed", false)
                                    .remove("verified_contact")
                                    .remove("verified_display_name")
                                    .apply()
                            }
                        )
                    }
                }
                else -> {
                    OnboardingFlow(
                        initialEdition = selectedEdition,
                        isEnglish = isEnglish,
                        onToggleLanguage = ::toggleLanguage,
                        onSocialAuthSuccess = { identity ->
                            persistEdition(identity.edition)
                            verifiedContact = identity.contactLabel
                            verifiedDisplayName = identity.displayName
                            val extStore = ExtendedProfileStore(context)
                            val existing = extStore.load(
                                edition = identity.edition,
                                fallbackName = identity.displayName,
                                fallbackContact = identity.contactLabel,
                                fallbackDistrict = "مدينة نصر"
                            )
                            val isEmail = identity.contactLabel.contains("@")
                            val isPhone = identity.contactLabel.any(Char::isDigit) && !isEmail
                            extStore.save(
                                edition = identity.edition,
                                profile = existing.copy(
                                    fullName = identity.displayName.ifBlank { existing.fullName },
                                    email = if (isEmail) identity.contactLabel else existing.email,
                                    phone = if (isPhone) identity.contactLabel else existing.phone,
                                    whatsapp = if (isPhone) identity.contactLabel else existing.whatsapp,
                                    storeName = identity.storeName.ifBlank { existing.storeName },
                                    commercialReg = identity.commercialReg.ifBlank { existing.commercialReg },
                                    taxNumber = identity.taxNumber.ifBlank { existing.taxNumber },
                                    commercialRegFileName = identity.commercialRegFileName.ifBlank { existing.commercialRegFileName },
                                    commercialRegUri = identity.commercialRegUri.ifBlank { existing.commercialRegUri },
                                    vatEnabled = identity.vatEnabled
                                )
                            )
                            // Sync non-privileged profile fields safely to Firestore via Cloud Function
                            // (never overwrites existing roles, ratings, KYC status, wallet, or history)
                            authSyncScope.launch {
                                NagdaFunctionsClient().completeAccountProfileAfterAuth(
                                    displayName = identity.displayName,
                                    requestedRole = identity.edition.roleKey,
                                    storeName = identity.storeName,
                                    commercialReg = identity.commercialReg,
                                    taxNumber = identity.taxNumber,
                                    providerLabel = identity.authMethod
                                )
                            }
                            prefs.edit()
                                .putBoolean("onboarding_completed", true)
                                .putBoolean("guest_mode_enabled", false)
                                .putString("verified_contact", identity.contactLabel)
                                .putString("verified_display_name", identity.displayName)
                                .apply()
                        },
                        onCompleted = { identity ->
                            persistEdition(identity.edition)
                            verifiedContact = identity.contactLabel
                            verifiedDisplayName = identity.displayName
                            val extStore = ExtendedProfileStore(context)
                            val existing = extStore.load(
                                edition = identity.edition,
                                fallbackName = identity.displayName,
                                fallbackContact = identity.contactLabel,
                                fallbackDistrict = "مدينة نصر"
                            )
                            val isPhone = identity.contactLabel.any(Char::isDigit) && !identity.contactLabel.contains("@")
                            extStore.save(
                                edition = identity.edition,
                                profile = existing.copy(
                                    fullName = identity.displayName.ifBlank { existing.fullName },
                                    phone = if (isPhone) identity.contactLabel else existing.phone,
                                    whatsapp = if (isPhone) identity.contactLabel else existing.whatsapp,
                                    email = if (!isPhone) identity.contactLabel else existing.email,
                                    storeName = identity.storeName.ifBlank { existing.storeName },
                                    commercialReg = identity.commercialReg.ifBlank { existing.commercialReg },
                                    taxNumber = identity.taxNumber.ifBlank { existing.taxNumber },
                                    commercialRegFileName = identity.commercialRegFileName.ifBlank { existing.commercialRegFileName },
                                    commercialRegUri = identity.commercialRegUri.ifBlank { existing.commercialRegUri },
                                    vatEnabled = identity.vatEnabled
                                )
                            )
                            isGuestMode = true
                            prefs.edit()
                                .putBoolean("onboarding_completed", true)
                                .putBoolean("guest_mode_enabled", true)
                                .putString("verified_contact", identity.contactLabel)
                                .putString("verified_display_name", identity.displayName)
                                .apply()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun NagdaMainShell(
    sessionKey: String,
    isGuestMode: Boolean,
    verifiedIsAdmin: Boolean,
    verifiedRole: String,
    edition: AppEdition,
    isDarkMono: Boolean,
    isEnglish: Boolean,
    currencyCode: String,
    onToggleDarkMono: () -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleCurrency: () -> Unit,
    onSwitchEdition: (AppEdition) -> Unit,
    userDisplayName: String,
    userEmail: String,
    onExitGuest: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: NagdaViewModel = viewModel(
        key = sessionKey,
        factory = viewModelFactory {
            initializer {
                val repo = if (isGuestMode) {
                    LocalGuestRepository(context.applicationContext)
                } else {
                    NagdaRepository(context.applicationContext)
                }
                NagdaViewModel(
                    repository = repo,
                    aiService = NagdaAiService(),
                    currentDisplayName = userDisplayName,
                    initialEdition = edition,
                    initialVerifiedRole = verifiedRole
                )
            }
        }
    )

    LaunchedEffect(edition, verifiedRole) {
        viewModel.setActiveSessionContext(edition, verifiedRole)
    }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val vehiclesState by viewModel.vehiclesState.collectAsStateWithLifecycle()
    val sosState by viewModel.displaySosRequestsState.collectAsStateWithLifecycle()
    val chatState by viewModel.displayChatMessagesState.collectAsStateWithLifecycle()
    val invoicesState by viewModel.invoicesState.collectAsStateWithLifecycle()
    val merchantProductsState by viewModel.merchantProductsState.collectAsStateWithLifecycle()
    val merchantOrdersState by viewModel.merchantOrdersState.collectAsStateWithLifecycle()
    val syncErrorMessage by viewModel.syncErrorMessage.collectAsStateWithLifecycle()
    val campaignsState by viewModel.campaignsState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val selectedDistrict by viewModel.selectedDistrict.collectAsStateWithLifecycle()
    val diagnosisState by viewModel.diagnosisState.collectAsStateWithLifecycle()
    val marketingDraftState by viewModel.marketingDraftState.collectAsStateWithLifecycle()
    val optimizationState by viewModel.optimizationState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var currentTab by rememberSaveable { mutableIntStateOf(0) }

    val tabs = remember(edition) { tabsForEdition(edition) }
    val safeTabIndex = currentTab.coerceIn(0, tabs.lastIndex)
    val activeTab = tabs[safeTabIndex]

    val profile = (profileState as? UiState.Success)?.data
    val vehicles = (vehiclesState as? UiState.Success)?.data.orEmpty()
    val sosRequests = (sosState as? UiState.Success)?.data.orEmpty()
    val chatMessages = (chatState as? UiState.Success)?.data.orEmpty()
    val invoices = (invoicesState as? UiState.Success)?.data.orEmpty()
    val merchantProducts = (merchantProductsState as? UiState.Success)?.data.orEmpty()
    val merchantOrders = (merchantOrdersState as? UiState.Success)?.data.orEmpty()
    val cloudMerchantListings = remember(merchantProducts, sessionKey, isGuestMode) {
        if (isGuestMode) {
            emptyList()
        } else {
            merchantProducts.filter { it.stockQty > 0L }.map { p ->
                RegisteredMerchantListing(
                    id = "cloud_${sessionKey}_${p.id}",
                    storeName = "متجر معتمد",
                    ownerName = "تاجر نجدة مصر",
                    district = "القاهرة الكبرى",
                    distanceLabel = "متاح سحابياً",
                    rating = 4.9,
                    hasVatInvoice = true,
                    partName = p.name,
                    oemCode = p.oemCode,
                    compatibleCars = p.compatibleCars,
                    condition = p.condition,
                    priceEgp = p.priceEgp.toInt(),
                    stockQty = p.stockQty.toInt(),
                    merchantId = sessionKey,
                    productId = p.id
                )
            }
        }
    }
    val campaigns = (campaignsState as? UiState.Success)?.data.orEmpty()
    val transactions = (transactionsState as? UiState.Success)?.data.orEmpty()

    // Role elevation is strictly server-controlled via Firebase custom claims (assignUserRole).
    // Do not attempt to mutate Firestore preferredRole from the client on edition switch.

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!isExpanded) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
                        val navItemColors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primary,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            tabs.forEachIndexed { index, tab ->
                                val selected = safeTabIndex == index
                                val label = if (isEnglish) tab.labelEn else tab.labelAr
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = index },
                                    colors = navItemColors,
                                    icon = {
                                        if (tab.id == "chat" && chatMessages.isNotEmpty()) {
                                            BadgedBox(
                                                badge = {
                                                    Badge(containerColor = EmergencyRed, contentColor = MonoWhite) {
                                                        Text(chatMessages.size.coerceAtMost(99).toString())
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = label
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = label
                                            )
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = label,
                                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                                        )
                                    },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isExpanded) {
                    val railColors = NavigationRailItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primary,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        tabs.forEachIndexed { index, tab ->
                            val selected = safeTabIndex == index
                            val label = if (isEnglish) tab.labelEn else tab.labelAr
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = index },
                                colors = railColors,
                                icon = {
                                    if (tab.id == "chat" && chatMessages.isNotEmpty()) {
                                        BadgedBox(
                                            badge = {
                                                Badge(containerColor = EmergencyRed, contentColor = MonoWhite) {
                                                    Text(chatMessages.size.coerceAtMost(99).toString())
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = label
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = label
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = label,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                    ActiveEditionTopBar(
                        edition = edition,
                        isGuestMode = isGuestMode,
                        isDarkMono = isDarkMono,
                        isEnglish = isEnglish,
                        currencyCode = currencyCode,
                        onToggleDarkMono = onToggleDarkMono,
                        onToggleLanguage = onToggleLanguage,
                        onToggleCurrency = onToggleCurrency
                    )

                    if (syncErrorMessage != null && !isGuestMode) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth().testTag("sync_error_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                            ) {
                                Text(
                                    text = syncErrorMessage.orEmpty(),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = viewModel::retrySync,
                                    modifier = Modifier.testTag("sync_retry_button")
                                ) {
                                    Text("إعادة المحاولة", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (activeTab.id) {
                            "sos" -> CustomerSosScreen(
                                selectedDistrict = selectedDistrict,
                                vehicles = vehicles,
                                sosRequests = sosRequests,
                                chatMessages = chatMessages,
                                diagnosisState = diagnosisState,
                                onSelectDistrict = viewModel::selectDistrict,
                                onRunAiDiagnosis = viewModel::runAiDiagnosis,
                                onCreateSos = viewModel::createSosTicket,
                                onAssignMatchedTech = viewModel::assignMatchedTechnician,
                                onCancelSearch = viewModel::cancelSearchingRequest,
                                onEscalateDelay = viewModel::flagDelayedIncident,
                                onSendChat = { reqId, text -> viewModel.sendProtectedChat(reqId, "CUSTOMER", text) },
                                onRateTicket = viewModel::rateTicket,
                                onNotify = viewModel::notifyMessage,
                                invoices = invoices,
                                onOpenChatTicket = viewModel::selectActiveChatTicket
                            )
                            "tech" -> TechnicianProScreen(
                                profile = profile,
                                sosRequests = sosRequests,
                                chatMessages = chatMessages,
                                transactions = transactions,
                                onAcceptSos = { req ->
                                    viewModel.acceptSosRequestAsTechnician(req, profile?.displayName ?: userDisplayName)
                                },
                                onVerifyQr = viewModel::verifyArrivalQr,
                                onVerifyOtp = viewModel::verifyArrivalOtp,
                                onCompleteJob = viewModel::completeSosJob,
                                onSendChat = { reqId, text -> viewModel.sendProtectedChat(reqId, "TECHNICIAN", text) },
                                onUploadKyc = viewModel::updateKycSubmitted,
                                onSelectTier = viewModel::selectSubscriptionTier,
                                onTopUpWallet = viewModel::topUpWallet,
                                onWithdrawWallet = viewModel::withdrawWallet,
                                onNotify = viewModel::notifyMessage,
                                onOpenChatTicket = viewModel::selectActiveChatTicket,
                                onToggleAvailability = viewModel::updateTechnicianAvailability,
                                cloudMerchantListings = cloudMerchantListings,
                                onCreateAtomicMerchantOrder = { mId, pId, qty, tId, cb ->
                                    viewModel.createMerchantOrderAtomic(mId, pId, qty, tId, cb)
                                }
                            )
                            "merchant" -> MerchantPosScreen(
                                currencyCode = currencyCode,
                                isEnglish = isEnglish,
                                onToggleCurrency = onToggleCurrency,
                                onNotify = viewModel::notifyMessage,
                                isGuestMode = isGuestMode,
                                merchantUid = if (isGuestMode) null else sessionKey,
                                cloudProducts = merchantProducts,
                                cloudOrders = merchantOrders,
                                onSyncProduct = viewModel::syncMerchantProduct,
                                onUpdateOrderStatus = viewModel::updateMerchantOrderStatus
                            )
                            "ops" -> ControlPanelScreen(
                                sosRequests = sosRequests,
                                chatMessages = chatMessages,
                                campaigns = campaigns,
                                marketingDraftState = marketingDraftState,
                                optimizationState = optimizationState,
                                onGenerateMarketing = { topic, platform, district, mode, audience, budget ->
                                    viewModel.generateMarketingContent(topic, platform, district, mode, audience, budget)
                                },
                                onOptimizeCampaign = viewModel::optimizeCampaign,
                                onUpdateCampaignStatus = viewModel::updateCampaignStatus,
                                onReassignTicket = viewModel::reassignTicket,
                                onFlagIncident = viewModel::flagDelayedIncident,
                                onNotify = viewModel::notifyMessage
                            )
                            "chat" -> ChatInboxScreen(
                                edition = edition,
                                sosRequests = sosRequests,
                                chatMessages = chatMessages,
                                onSendChat = { reqId, role, text -> viewModel.sendProtectedChat(reqId, role, text) },
                                onOpenThread = viewModel::selectActiveChatTicket
                            )
                            "garage" -> ProfileScreen(
                                edition = edition,
                                userDisplayName = profile?.displayName ?: userDisplayName,
                                userContact = profile?.phone?.takeIf { it.isNotBlank() } ?: userEmail,
                                isGuestMode = isGuestMode,
                                vehicles = vehicles,
                                sosRequests = sosRequests,
                                onSaveProfileIdentity = viewModel::updateProfileIdentity,
                                onAddVehicle = viewModel::addVehicle,
                                onUpdateVehicle = viewModel::updateVehicle,
                                onDeleteVehicle = viewModel::deleteVehicle,
                                onLinkGoogle = {
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = {
                                            viewModel.notifyMessage("تم ربط حساب Google وتفعيل المزامنة السحابية")
                                        },
                                        onAuthError = { msg -> viewModel.notifyMessage(msg) },
                                        scope = scope
                                    )
                                },
                                onSignOut = {
                                    if (isGuestMode) onExitGuest()
                                    else signOutUser(credentialManager, scope)
                                },
                                onNotify = viewModel::notifyMessage,
                                onOpenControlPanel = {
                                    if (!isGuestMode && !verifiedIsAdmin) {
                                        viewModel.notifyMessage("صلاحيات لوحة التحكم السحابية مخصصة للمسؤولين المعتمدين فقط عبر الخادم.")
                                    } else {
                                        onSwitchEdition(AppEdition.ADMIN)
                                        currentTab = 0
                                        viewModel.notifyMessage(
                                            if (isGuestMode) "تم فتح وضع المعاينة المحلية للوحة التحكم."
                                            else "تم فتح لوحة التحكم المركزية."
                                        )
                                    }
                                },
                                onQuickWalletAction = { isWithdraw, methodLabel ->
                                    if (isWithdraw) {
                                        viewModel.withdrawWallet(500L, methodLabel)
                                    } else {
                                        viewModel.topUpWallet(500L)
                                    }
                                },
                                invoices = invoices
                            )
                        }
                    }
                }
            }
        }
    }
}
