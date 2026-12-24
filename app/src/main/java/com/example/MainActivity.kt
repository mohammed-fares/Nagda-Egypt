package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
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
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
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
import com.example.auth.AuthScreen
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutUser
import com.example.core.configureAppCheck
import com.example.data.AppEdition
import com.example.data.LocalGuestRepository
import com.example.data.NagdaAiService
import com.example.data.NagdaRepository
import com.example.data.UiState
import com.example.ui.NagdaViewModel
import com.example.ui.components.ActiveEditionTopBar
import com.example.ui.components.EditionSwitcherSheet
import com.example.ui.screens.ChatInboxScreen
import com.example.ui.screens.ControlPanelScreen
import com.example.ui.screens.CustomerSosScreen
import com.example.ui.screens.GarageHubScreen
import com.example.ui.screens.MerchantPosScreen
import com.example.ui.screens.TechnicianProScreen
import com.example.ui.theme.NagdaEgyptTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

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
        NagdaTab("garage", "سياراتي", "Garage", Icons.Rounded.DirectionsCar, Icons.Outlined.DirectionsCar, "nav_garage")
    )
    AppEdition.TECHNICIAN -> listOf(
        NagdaTab("tech", "الطلبات", "Jobs", Icons.Rounded.Build, Icons.Outlined.Build, "nav_technician"),
        NagdaTab("chat", "المحادثات", "Chat", Icons.Rounded.Chat, Icons.Outlined.Chat, "nav_chat"),
        NagdaTab("garage", "حسابي", "Account", Icons.Rounded.Storefront, Icons.Outlined.Storefront, "nav_garage")
    )
    AppEdition.MERCHANT -> listOf(
        NagdaTab("merchant", "الطلبات", "POS", Icons.Rounded.Inventory2, Icons.Outlined.Inventory2, "nav_merchant"),
        NagdaTab("chat", "المحادثات", "Chat", Icons.Rounded.Chat, Icons.Outlined.Chat, "nav_chat"),
        NagdaTab("garage", "المتجر", "Shop", Icons.Rounded.Storefront, Icons.Outlined.Storefront, "nav_garage")
    )
    AppEdition.ADMIN -> listOf(
        NagdaTab("ops", "العمليات", "Ops", Icons.Rounded.Radar, Icons.Outlined.Radar, "nav_control"),
        NagdaTab("chat", "المحادثات", "Chat", Icons.Rounded.Chat, Icons.Outlined.Chat, "nav_chat"),
        NagdaTab("garage", "الشركاء", "Partners", Icons.Rounded.Storefront, Icons.Outlined.Storefront, "nav_garage")
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase operations.
        configureAppCheck(this, intent)

        // STEP 2: Enable Edge-to-Edge layout and render Compose UI.
        enableEdgeToEdge()
        setContent {
            NagdaAppRoot()
        }
    }
}

@Composable
private fun NagdaAppRoot() {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.applicationContext.getSharedPreferences("nagda_session_prefs", Context.MODE_PRIVATE)
    }
    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf(auth.currentUser) }
    var isGuestMode by remember {
        mutableStateOf(prefs.getBoolean("guest_mode_enabled", false))
    }
    var selectedEdition by remember {
        mutableStateOf(AppEdition.fromKey(prefs.getString("selected_app_edition", AppEdition.CUSTOMER.roleKey)))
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

    NagdaEgyptTheme(darkTheme = isDarkMono, isEnglish = isEnglish) {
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
                            edition = selectedEdition,
                            isDarkMono = isDarkMono,
                            isEnglish = isEnglish,
                            currencyCode = currencyCode,
                            onToggleDarkMono = ::toggleDarkMono,
                            onToggleLanguage = ::toggleLanguage,
                            onToggleCurrency = ::toggleCurrency,
                            onEditionChanged = ::persistEdition,
                            userDisplayName = user.displayName ?: "عضو نجدة إيجيبت",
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
                            edition = selectedEdition,
                            isDarkMono = isDarkMono,
                            isEnglish = isEnglish,
                            currencyCode = currencyCode,
                            onToggleDarkMono = ::toggleDarkMono,
                            onToggleLanguage = ::toggleLanguage,
                            onToggleCurrency = ::toggleCurrency,
                            onEditionChanged = ::persistEdition,
                            userDisplayName = when (selectedEdition) {
                                AppEdition.TECHNICIAN -> "فني ورشة (ضيف)"
                                AppEdition.MERCHANT -> "تاجر قطع غيار (ضيف)"
                                AppEdition.ADMIN -> "مشرف عمليات (ضيف)"
                                AppEdition.CUSTOMER -> "عميل ضيف"
                            },
                            userEmail = "",
                            onExitGuest = {
                                isGuestMode = false
                                prefs.edit().putBoolean("guest_mode_enabled", false).apply()
                            }
                        )
                    }
                }
                else -> {
                    AuthScreen(
                        initialEdition = selectedEdition,
                        isDarkMono = isDarkMono,
                        isEnglish = isEnglish,
                        onToggleDarkMono = ::toggleDarkMono,
                        onToggleLanguage = ::toggleLanguage,
                        onSelectEdition = ::persistEdition,
                        onAuthSuccess = { edition ->
                            persistEdition(edition)
                            currentUser = auth.currentUser
                            isGuestMode = false
                            prefs.edit().putBoolean("guest_mode_enabled", false).apply()
                        },
                        onContinueAsGuest = { edition ->
                            persistEdition(edition)
                            isGuestMode = true
                            prefs.edit().putBoolean("guest_mode_enabled", true).apply()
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
    edition: AppEdition,
    isDarkMono: Boolean,
    isEnglish: Boolean,
    currencyCode: String,
    onToggleDarkMono: () -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleCurrency: () -> Unit,
    onEditionChanged: (AppEdition) -> Unit,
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
                    currentDisplayName = userDisplayName
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val vehiclesState by viewModel.vehiclesState.collectAsStateWithLifecycle()
    val sosState by viewModel.sosRequestsState.collectAsStateWithLifecycle()
    val chatState by viewModel.chatMessagesState.collectAsStateWithLifecycle()
    val campaignsState by viewModel.campaignsState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val selectedDistrict by viewModel.selectedDistrict.collectAsStateWithLifecycle()
    val diagnosisState by viewModel.diagnosisState.collectAsStateWithLifecycle()
    val marketingDraftState by viewModel.marketingDraftState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var currentTab by rememberSaveable { mutableIntStateOf(0) }
    var showEditionSwitcher by remember { mutableStateOf(false) }

    val tabs = remember(edition) { tabsForEdition(edition) }
    val safeTabIndex = currentTab.coerceIn(0, tabs.lastIndex)
    val activeTab = tabs[safeTabIndex]

    val profile = (profileState as? UiState.Success)?.data
    val vehicles = (vehiclesState as? UiState.Success)?.data.orEmpty()
    val sosRequests = (sosState as? UiState.Success)?.data.orEmpty()
    val chatMessages = (chatState as? UiState.Success)?.data.orEmpty()
    val campaigns = (campaignsState as? UiState.Success)?.data.orEmpty()
    val transactions = (transactionsState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(edition) {
        val allowedFirestoreRole = if (edition == AppEdition.MERCHANT) "TECHNICIAN" else edition.roleKey
        viewModel.updatePreferredRole(allowedFirestoreRole)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!isExpanded) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            tabs.forEachIndexed { index, tab ->
                                val selected = safeTabIndex == index
                                val label = if (isEnglish) tab.labelEn else tab.labelAr
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = index },
                                    icon = {
                                        if (tab.id == "chat" && chatMessages.isNotEmpty()) {
                                            BadgedBox(
                                                badge = {
                                                    Badge { Text(chatMessages.size.coerceAtMost(99).toString()) }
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
                                    label = { Text(label) },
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
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        tabs.forEachIndexed { index, tab ->
                            val selected = safeTabIndex == index
                            val label = if (isEnglish) tab.labelEn else tab.labelAr
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = index },
                                icon = {
                                    if (tab.id == "chat" && chatMessages.isNotEmpty()) {
                                        BadgedBox(
                                            badge = {
                                                Badge { Text(chatMessages.size.coerceAtMost(99).toString()) }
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
                                label = { Text(label) },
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
                        onToggleCurrency = onToggleCurrency,
                        onSwitchEdition = { showEditionSwitcher = true }
                    )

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
                                onNotify = viewModel::notifyMessage
                            )
                            "tech" -> TechnicianProScreen(
                                profile = profile,
                                sosRequests = sosRequests,
                                chatMessages = chatMessages,
                                transactions = transactions,
                                onVerifyOtp = viewModel::verifyArrivalOtp,
                                onCompleteJob = viewModel::completeSosJob,
                                onSendChat = { reqId, text -> viewModel.sendProtectedChat(reqId, "TECHNICIAN", text) },
                                onUploadKyc = viewModel::updateKycSubmitted,
                                onSelectTier = viewModel::selectSubscriptionTier,
                                onTopUpWallet = viewModel::topUpWallet,
                                onNotify = viewModel::notifyMessage
                            )
                            "merchant" -> MerchantPosScreen(
                                currencyCode = currencyCode,
                                isEnglish = isEnglish,
                                onToggleCurrency = onToggleCurrency,
                                onNotify = viewModel::notifyMessage
                            )
                            "ops" -> ControlPanelScreen(
                                sosRequests = sosRequests,
                                chatMessages = chatMessages,
                                campaigns = campaigns,
                                marketingDraftState = marketingDraftState,
                                onGenerateMarketing = viewModel::generateMarketingContent,
                                onUpdateCampaignStatus = viewModel::updateCampaignStatus,
                                onReassignTicket = viewModel::reassignTicket,
                                onFlagIncident = viewModel::flagDelayedIncident
                            )
                            "chat" -> ChatInboxScreen(
                                edition = edition,
                                sosRequests = sosRequests,
                                chatMessages = chatMessages,
                                onSendChat = { reqId, role, text -> viewModel.sendProtectedChat(reqId, role, text) }
                            )
                            "garage" -> GarageHubScreen(
                                userDisplayName = profile?.displayName ?: userDisplayName,
                                userEmail = userEmail,
                                isGuestMode = isGuestMode,
                                vehicles = vehicles,
                                sosRequests = sosRequests,
                                onAddVehicle = viewModel::addVehicle,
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
                                onNotify = viewModel::notifyMessage
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditionSwitcher) {
        EditionSwitcherSheet(
            currentEdition = edition,
            isEnglish = isEnglish,
            onSelectEdition = { next ->
                onEditionChanged(next)
                val allowedFirestoreRole = if (next == AppEdition.MERCHANT) "TECHNICIAN" else next.roleKey
                viewModel.updatePreferredRole(allowedFirestoreRole)
                currentTab = 0
                viewModel.notifyMessage(
                    if (isEnglish) "Switched to ${next.titleEn}" else "تم التحويل إلى ${next.titleAr}"
                )
            },
            onDismiss = { showEditionSwitcher = false }
        )
    }
}
