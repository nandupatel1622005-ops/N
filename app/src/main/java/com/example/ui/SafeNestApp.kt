package com.example.ui

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.signOut
import com.example.data.DeviceTelemetryHelper
import com.example.data.FamilyProfile
import com.example.data.SafeNestRepository
import com.example.data.UiState
import com.example.data.WebFilterSettings
import com.example.ui.screens.AppsAndRulesScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.SafetyScreen
import com.example.ui.screens.SettingsSheetContent
import com.example.ui.screens.VaultAndReportsScreen
import com.example.ui.screens.WebFilterScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class NanduTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME(R.string.tab_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    APPS(R.string.tab_apps, Icons.Rounded.Apps, Icons.Outlined.Apps, "nav_apps"),
    WEB(R.string.tab_web_filter, Icons.Rounded.Policy, Icons.Outlined.Policy, "nav_web"),
    SAFETY(R.string.tab_safety, Icons.Rounded.Shield, Icons.Outlined.Shield, "nav_safety"),
    REPORTS(R.string.tab_reports, Icons.Rounded.Assessment, Icons.Outlined.Assessment, "nav_reports"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafeNestApp(
    currentUserId: String,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: SafeNestViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                SafeNestViewModel(SafeNestRepository(db), currentUserId)
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val appRulesState by viewModel.appRulesState.collectAsStateWithLifecycle()
    val safeZonesState by viewModel.safeZonesState.collectAsStateWithLifecycle()
    val contactsState by viewModel.contactsState.collectAsStateWithLifecycle()
    val logsState by viewModel.logsState.collectAsStateWithLifecycle()
    val vaultState by viewModel.vaultState.collectAsStateWithLifecycle()
    val webSettingsState by viewModel.webSettingsState.collectAsStateWithLifecycle()
    val webRulesState by viewModel.webRulesState.collectAsStateWithLifecycle()
    val websiteCheckState by viewModel.websiteCheckState.collectAsStateWithLifecycle()
    val usageInsightState by viewModel.usageInsightState.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val hasUsageAccess by viewModel.hasUsageAccess.collectAsStateWithLifecycle()
    val hasLocationPermission by viewModel.hasLocationPermission.collectAsStateWithLifecycle()
    val busyAction by viewModel.busyAction.collectAsStateWithLifecycle()
    val latestPdf by viewModel.latestPdf.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(NanduTab.HOME) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var pendingCheckInAfterPermission by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    BackHandler(enabled = currentTab != NanduTab.HOME && !showSettingsSheet) {
        currentTab = NanduTab.HOME
    }

    LaunchedEffect(currentUserId) {
        viewModel.initializeForDevice(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionFlags(context)
                viewModel.refreshInstalledApps(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(message) {
        val msg = message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearMessage()
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.refreshPermissionFlags(context)
        if (granted && pendingCheckInAfterPermission) {
            viewModel.checkInLocation(context)
        }
        pendingCheckInAfterPermission = false
    }

    val triggerLocationCheckIn = {
        if (DeviceTelemetryHelper.hasLocationPermission(context)) {
            viewModel.checkInLocation(context)
        } else {
            pendingCheckInAfterPermission = true
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                )
            )
        }
    }

    val profile = (profileState as? UiState.Success)?.data
    val appRules = (appRulesState as? UiState.Success)?.data.orEmpty()
    val safeZones = (safeZonesState as? UiState.Success)?.data.orEmpty()
    val contacts = (contactsState as? UiState.Success)?.data.orEmpty()
    val logs = (logsState as? UiState.Success)?.data.orEmpty()
    val vaultItems = (vaultState as? UiState.Success)?.data.orEmpty()
    val webSettings = (webSettingsState as? UiState.Success)?.data ?: WebFilterSettings()
    val webRules = (webRulesState as? UiState.Success)?.data.orEmpty()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showSettingsSheet = true },
                            modifier = Modifier.testTag("settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.cd_settings),
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        NanduTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        NanduTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (val state = profileState) {
                        is UiState.Loading -> {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = "Setting up Nandu…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        is UiState.Error -> {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Could not load family profile",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }

                        is UiState.Success -> {
                            val activeProfile = state.data ?: FamilyProfile(userId = currentUserId)
                            when (currentTab) {
                                NanduTab.HOME -> OverviewScreen(
                                    profile = activeProfile,
                                    appRules = appRules,
                                    installedApps = installedApps,
                                    recentLogs = logs,
                                    busyAction = busyAction,
                                    onToggleStudyMode = viewModel::toggleStudyMode,
                                    onSyncStatus = { viewModel.syncDeviceNow(context) },
                                    onCheckIn = triggerLocationCheckIn,
                                    onExportPdf = {
                                        currentTab = NanduTab.REPORTS
                                        viewModel.generatePdfReport(context) {}
                                    },
                                    onOpenVault = { currentTab = NanduTab.REPORTS },
                                    onOpenApps = { currentTab = NanduTab.APPS },
                                    onOpenReports = { currentTab = NanduTab.REPORTS },
                                )

                                NanduTab.APPS -> AppsAndRulesScreen(
                                    profile = activeProfile,
                                    installedApps = installedApps,
                                    appRules = appRules,
                                    hasUsageAccess = hasUsageAccess,
                                    usageInsightState = usageInsightState,
                                    onRequestAiInsight = viewModel::generateUsageInsightWithAi,
                                    onOpenUsageSettings = { DeviceTelemetryHelper.openUsageAccessSettings(context) },
                                    onRefreshApps = { viewModel.refreshInstalledApps(context) },
                                    onUpdateDailyLimitAndBedtime = { limit, bedtime ->
                                        viewModel.saveProfileSettings(
                                            childName = activeProfile.childName,
                                            deviceName = activeProfile.deviceName,
                                            dailyLimitMinutes = limit,
                                            bedtimeEnabled = bedtime,
                                            bedtimeStart = activeProfile.bedtimeStart,
                                            bedtimeEnd = activeProfile.bedtimeEnd,
                                            studyModeActive = activeProfile.studyModeActive,
                                        )
                                    },
                                    onSaveAppRule = viewModel::saveAppRule,
                                    onDeleteAppRule = viewModel::deleteAppRule,
                                )

                                NanduTab.WEB -> WebFilterScreen(
                                    settings = webSettings,
                                    webRules = webRules,
                                    websiteCheckState = websiteCheckState,
                                    onSaveSettings = viewModel::saveWebFilterSettings,
                                    onSaveWebRule = viewModel::saveWebRule,
                                    onDeleteWebRule = viewModel::deleteWebRule,
                                    onAnalyzeUrl = viewModel::analyzeWebsiteWithAi,
                                    onClearAnalysis = viewModel::clearWebsiteCheck,
                                    onMessage = viewModel::postMessage,
                                )

                                NanduTab.SAFETY -> SafetyScreen(
                                    profile = activeProfile,
                                    safeZones = safeZones,
                                    contacts = contacts,
                                    busyAction = busyAction,
                                    onRequestLocationCheckIn = triggerLocationCheckIn,
                                    onAddSafeZone = viewModel::addSafeZone,
                                    onDeleteSafeZone = viewModel::deleteSafeZone,
                                    onAddContact = viewModel::addTrustedContact,
                                    onDeleteContact = viewModel::deleteTrustedContact,
                                )

                                NanduTab.REPORTS -> VaultAndReportsScreen(
                                    logs = logs,
                                    vaultItems = vaultItems,
                                    latestPdf = latestPdf,
                                    busyAction = busyAction,
                                    onGeneratePdf = { onReady ->
                                        viewModel.generatePdfReport(context, onReady)
                                    },
                                    onAddVaultUri = { uri, type ->
                                        viewModel.addVaultItemFromUri(context, uri, type)
                                    },
                                    onDeleteVaultItem = viewModel::deleteVaultItem,
                                    onMessage = viewModel::postMessage,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSettingsSheet && profile != null) {
        ModalBottomSheet(onDismissRequest = { showSettingsSheet = false }) {
            SettingsSheetContent(
                profile = profile,
                userEmail = Firebase.auth.currentUser?.email,
                hasUsageAccess = hasUsageAccess,
                hasLocationPermission = hasLocationPermission,
                onOpenUsageSettings = { DeviceTelemetryHelper.openUsageAccessSettings(context) },
                onRequestLocationPermission = {
                    locationPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                            Manifest.permission.ACCESS_FINE_LOCATION,
                        )
                    )
                },
                onSaveProfile = { child, device, start, end ->
                    viewModel.saveProfileSettings(
                        childName = child,
                        deviceName = device,
                        dailyLimitMinutes = profile.dailyLimitMinutes,
                        bedtimeEnabled = profile.bedtimeEnabled,
                        bedtimeStart = start,
                        bedtimeEnd = end,
                        studyModeActive = profile.studyModeActive,
                    )
                    showSettingsSheet = false
                },
                onSignOut = {
                    showSettingsSheet = false
                    signOut(credentialManager, scope, onSignedOut)
                },
            )
        }
    }
}
