package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.remote.CloudSyncRepository
import com.example.ui.AppUiState
import com.example.ui.CloudViewModel
import com.example.ui.MainViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOut
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private object Routes {
    const val HOME = "home"
    const val HIERARCHY = "hierarchy"
    const val CONTACTS = "contacts"
    const val FINANCE = "finance"
    const val ANNOUNCEMENTS = "announcements"
    const val CHAT = "chat"
    const val SETTINGS = "settings"
}

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            val isAr = state.prefs.language == "ar"
            val strings = if (isAr) ArabicStrings else EnglishStrings
            val layoutDir = if (isAr) LayoutDirection.Rtl else LayoutDirection.Ltr
            val darkTheme = when (state.prefs.themeMode) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }
            val accent = when (state.prefs.accentPreset) {
                "navy" -> AccentPreset.NAVY
                "red" -> AccentPreset.RED
                else -> AccentPreset.BLUE
            }

            CompositionLocalProvider(
                LocalLayoutDirection provides layoutDir,
                LocalStrings provides strings
            ) {
                ResidentialManagerTheme(darkTheme = darkTheme, accentPreset = accent) {
                    val currentUser by remember { Firebase.auth.authStateFlow() }
                        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

                    val user = currentUser
                    if (user == null) {
                        AuthScreen()
                    } else {
                        key(user.uid) {
                            val cloudViewModel: CloudViewModel = viewModel(
                                key = user.uid,
                                factory = viewModelFactory {
                                    initializer {
                                        val app = checkNotNull(this[APPLICATION_KEY]) {
                                            "APPLICATION_KEY missing from CreationExtras"
                                        }
                                        val db = FirebaseFirestore.getInstance(
                                            app.getString(R.string.firestore_database_id)
                                        )
                                        CloudViewModel(CloudSyncRepository(db), user.uid)
                                    }
                                }
                            )
                            ResidentialManagerApp(
                                state = state,
                                viewModel = viewModel,
                                cloudViewModel = cloudViewModel,
                                userDisplayName = user.displayName ?: user.email ?: "Resident",
                                userEmail = user.email ?: ""
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ResidentialManagerApp(
    state: AppUiState,
    viewModel: MainViewModel,
    cloudViewModel: CloudViewModel,
    userDisplayName: String,
    userEmail: String
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.HOME
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val cloudNotice by cloudViewModel.cloudMessage.collectAsStateWithLifecycle()
    val isCloudAdmin by cloudViewModel.isCloudAdmin.collectAsStateWithLifecycle()

    LaunchedEffect(cloudNotice) {
        val msg = cloudNotice
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            cloudViewModel.clearCloudMessage()
        }
    }

    // Automatic cloud backup sync when online and pending offline mutations exist
    LaunchedEffect(state.isOnline, state.syncQueue.size, cloudViewModel.currentUserId) {
        if (state.isOnline && state.syncQueue.isNotEmpty()) {
            val json = viewModel.exportBackupJson()
            cloudViewModel.syncSnapshotToCloud(
                buildingsCount = state.metrics.buildingsCount,
                residentsCount = state.metrics.residentsCount,
                contributionsCount = state.contributions.size,
                payloadJson = json
            ) { synced ->
                if (synced) viewModel.markSyncedLocally()
            }
        }
    }

    var showAdminCodeDialog by remember { mutableStateOf(false) }
    var showRequestAdminDialog by remember { mutableStateOf(false) }
    var adminCodeError by remember { mutableStateOf<String?>(null) }

    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val useRail = screenWidthDp >= 600

    val tabs = listOf(
        NavTab(Routes.HOME, strings.home, Icons.Filled.Home, Icons.Outlined.Home),
        NavTab(Routes.HIERARCHY, strings.hierarchy, Icons.Filled.Apartment, Icons.Outlined.Apartment),
        NavTab(Routes.CONTACTS, strings.contacts, Icons.Filled.Contacts, Icons.Outlined.Contacts),
        NavTab(Routes.FINANCE, strings.finance, Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
        NavTab(Routes.CHAT, strings.chat, Icons.Filled.Forum, Icons.Outlined.Forum),
        NavTab(Routes.SETTINGS, strings.settings, Icons.Filled.Settings, Icons.Outlined.Settings)
    )

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(Routes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            if (currentRoute != Routes.HOME) {
                TopAppBar(
                    title = {
                        Text(
                            text = when (currentRoute) {
                                Routes.HIERARCHY -> strings.hierarchy
                                Routes.CONTACTS -> strings.contacts
                                Routes.FINANCE -> strings.finance
                                Routes.ANNOUNCEMENTS -> strings.announcements
                                Routes.CHAT -> strings.chat
                                Routes.SETTINGS -> strings.settings
                                else -> strings.appTitle
                            },
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    actions = {
                        IconButton(onClick = { navigateTo(Routes.ANNOUNCEMENTS) }) {
                            Icon(Icons.Default.Campaign, contentDescription = strings.announcements)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = NavyDark,
                        titleContentColor = PureWhite,
                        actionIconContentColor = PureWhite
                    )
                )
            }
        },
        bottomBar = {
            if (!useRail) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    tabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateTo(tab.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label, maxLines = 1) },
                            modifier = Modifier.testTag("nav_${tab.route}")
                        )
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
            if (useRail) {
                NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                    tabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTo(tab.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }

            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier.weight(1f)
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        state = state,
                        onOpenGroup = { groupId ->
                            viewModel.selectGroup(groupId)
                            navigateTo(Routes.HIERARCHY)
                        },
                        onNavigateRoute = { route -> navigateTo(route) },
                        onOpenAdminCodeDialog = {
                            adminCodeError = null
                            showAdminCodeDialog = true
                        },
                        onOpenRequestAdminDialog = { showRequestAdminDialog = true },
                        onLockAdmin = { viewModel.lockAdminMode() }
                    )
                }
                composable(Routes.HIERARCHY) {
                    HierarchyScreen(
                        state = state,
                        viewModel = viewModel,
                        onNavigateFinanceForResident = { navigateTo(Routes.FINANCE) }
                    )
                }
                composable(Routes.CONTACTS) {
                    ContactsScreen(
                        state = state,
                        viewModel = viewModel,
                        onOpenResidentCard = { resId ->
                            viewModel.openResidentCard(resId)
                            navigateTo(Routes.HIERARCHY)
                        }
                    )
                }
                composable(Routes.FINANCE) {
                    FinanceScreen(state = state, viewModel = viewModel)
                }
                composable(Routes.ANNOUNCEMENTS) {
                    AnnouncementsScreen(
                        state = state,
                        viewModel = viewModel,
                        cloudViewModel = cloudViewModel
                    )
                }
                composable(Routes.CHAT) {
                    ChatScreen(
                        state = state,
                        viewModel = viewModel,
                        cloudViewModel = cloudViewModel
                    )
                }
                composable(Routes.SETTINGS) {
                    SettingsAndAdminScreen(
                        state = state,
                        viewModel = viewModel,
                        cloudViewModel = cloudViewModel,
                        userDisplayName = userDisplayName,
                        userEmail = userEmail,
                        isCloudAdmin = isCloudAdmin,
                        onOpenAdminCodeDialog = {
                            adminCodeError = null
                            showAdminCodeDialog = true
                        },
                        onOpenRequestAdminDialog = { showRequestAdminDialog = true },
                        onSignOut = {
                            signOut(credentialManager, scope)
                        }
                    )
                }
            }
        }
    }

    // Separate Secret Admin Code Dialog (Never exposes default code in UI)
    if (showAdminCodeDialog) {
        var enteredCode by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdminCodeDialog = false },
            title = { Text(strings.enterAdminCodeTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = enteredCode,
                        onValueChange = { enteredCode = it; adminCodeError = null },
                        label = { Text(strings.adminCodeHint) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.testTag("admin_code_input")
                    )
                    if (adminCodeError != null) {
                        Text(adminCodeError ?: "", color = CrimsonRed, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.unlockAdminWithCode(enteredCode) { ok ->
                            if (ok) {
                                showAdminCodeDialog = false
                                scope.launch { snackbarHostState.showSnackbar(strings.adminModeActive) }
                            } else {
                                adminCodeError = strings.wrongAdminCode
                            }
                        }
                    },
                    modifier = Modifier.testTag("submit_admin_code_button")
                ) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { showAdminCodeDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    // Separate Resident Upgrade Request Dialog
    if (showRequestAdminDialog) {
        val activeRes = state.residents.firstOrNull { it.id == state.prefs.activeResidentId }
        var name by remember { mutableStateOf(activeRes?.fullName ?: userDisplayName) }
        var phone by remember { mutableStateOf(activeRes?.phone ?: "") }
        var reason by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showRequestAdminDialog = false },
            title = { Text(strings.requestAdminTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "يتطلب الحصول على صلاحية المسؤول موافقة مسؤول حالي.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("الاسم الكامل") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("رقم الهاتف") }, singleLine = true)
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text(strings.requestReasonHint) })
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank() && reason.trim().length >= 3,
                    onClick = {
                        val trimmedName = name.trim()
                        val trimmedPhone = phone.trim()
                        val trimmedReason = reason.trim()
                        viewModel.submitUpgradeRequest(trimmedName, trimmedPhone, trimmedReason)
                        cloudViewModel.submitCloudUpgradeRequest(trimmedName, trimmedPhone, trimmedReason)
                        showRequestAdminDialog = false
                        scope.launch { snackbarHostState.showSnackbar("تم إرسال طلبك للمراجعة") }
                    },
                    modifier = Modifier.testTag("submit_upgrade_request_button")
                ) { Text(strings.submitRequest) }
            },
            dismissButton = {
                TextButton(onClick = { showRequestAdminDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}
