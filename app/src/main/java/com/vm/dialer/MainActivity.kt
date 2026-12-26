package com.vm.dialer

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.vm.dialer.core.model.CallLogEntry
import com.vm.dialer.core.util.CsvExporter
import com.vm.dialer.core.util.LocaleHelper
import com.vm.dialer.core.update.AppUpdater
import com.vm.dialer.core.update.UpdateInfo
import com.vm.dialer.core.util.PermissionHelper
import com.vm.dialer.ui.components.UpdatePromptDialog
import com.vm.dialer.ui.navigation.NavRoutes
import com.vm.dialer.ui.screens.BackupImportScreen
import com.vm.dialer.ui.screens.ContactDetailScreen
import com.vm.dialer.ui.screens.ContactEditorScreen
import com.vm.dialer.ui.screens.ContactsScreen
import com.vm.dialer.ui.screens.DialPadScreen
import com.vm.dialer.ui.screens.FavouritesScreen
import com.vm.dialer.ui.screens.OnboardingScreen
import com.vm.dialer.ui.screens.RecentsScreen
import com.vm.dialer.ui.screens.SettingsScreen
import com.vm.dialer.ui.screens.SpeedDialScreen
import com.vm.dialer.ui.theme.VmDialerTheme
import com.vm.dialer.viewmodel.DialerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private val viewModel: DialerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val settings by viewModel.settings.collectAsState()
            val permissionStatus by viewModel.permissionStatus.collectAsState()
            val activeSims by viewModel.activeSims.collectAsState()
            val pendingCall by viewModel.pendingCallRequest.collectAsState()
            val unreadMissed by viewModel.unreadMissedCount.collectAsState()

            val contacts by viewModel.filteredContacts.collectAsState()
            val allContacts by viewModel.contacts.collectAsState()
            val frequentContacts by viewModel.frequentContacts.collectAsState()
            val favourites by viewModel.favouriteContacts.collectAsState()
            val contactsLoading by viewModel.contactsLoading.collectAsState()
            val contactsQuery by viewModel.contactsSearchQuery.collectAsState()

            val dialQuery by viewModel.dialQuery.collectAsState()
            val t9Suggestions by viewModel.t9Suggestions.collectAsState()
            val speedDials by viewModel.speedDials.collectAsState()
            val simPrefs by viewModel.simPreferences.collectAsState()

            val recentsLoading by viewModel.recentsLoading.collectAsState()
            val groupedLogs by viewModel.groupedCallLogs.collectAsState()
            val flatFilteredLogs by viewModel.filteredCallLogs.collectAsState()
            val callFilter by viewModel.callFilter.collectAsState()
            val recentsQuery by viewModel.recentsSearchQuery.collectAsState()
            val dateFrom by viewModel.dateFrom.collectAsState()
            val dateTo by viewModel.dateTo.collectAsState()

            val scope = rememberCoroutineScope()
            val snackbarHostState = remember { SnackbarHostState() }
            val navController = rememberNavController()
            val navBackStack by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStack?.destination?.route

            fun showMsg(text: String) {
                scope.launch { snackbarHostState.showSnackbar(text) }
            }

            val permissionsLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) {
                viewModel.refreshAll()
            }

            val defaultDialerLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.StartActivityForResult()
            ) {
                viewModel.refreshAll()
            }

            var pendingCsvEntries by remember { mutableStateOf<List<CallLogEntry>>(emptyList()) }
            var availableUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
            val exportCsvLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("text/csv")
            ) { uri: Uri? ->
                if (uri != null) {
                    val snapshot = pendingCsvEntries
                    scope.launch(Dispatchers.IO) {
                        val csv = CsvExporter.buildCallLogCsv(snapshot)
                        val ok = runCatching {
                            contentResolver.openOutputStream(uri)?.use { out ->
                                out.write(csv.toByteArray(Charsets.UTF_8))
                            }
                            true
                        }.getOrDefault(false)
                        withContext(Dispatchers.Main) {
                            showMsg(
                                if (ok) getString(R.string.recents_export_success, snapshot.size)
                                else getString(R.string.recents_export_failed)
                            )
                        }
                    }
                }
            }

            LaunchedEffect(Unit) {
                AppUpdater.checkForUpdate().getOrNull()?.let { availableUpdate = it }
                if (intent?.getStringExtra(EXTRA_OPEN_TAB) == "recents") {
                    navController.navigate(NavRoutes.RECENTS) {
                        popUpTo(NavRoutes.DIALPAD) { saveState = true }
                        launchSingleTop = true
                    }
                }
            }

            VmDialerTheme(
                themeMode = settings.themeMode,
                amoledBlack = settings.amoledBlack,
                accentColor = settings.accentColor
            ) {
                val showBottomBar = currentRoute in setOf(
                    NavRoutes.DIALPAD,
                    NavRoutes.RECENTS,
                    NavRoutes.CONTACTS,
                    NavRoutes.FAVOURITES,
                    NavRoutes.SETTINGS
                )

                val startDest = if (settings.onboardingCompleted) NavRoutes.DIALPAD else NavRoutes.ONBOARDING

                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (showBottomBar) {
                            NavigationBar(modifier = Modifier.navigationBarsPadding()) {
                                val navItems = listOf(
                                    Triple(NavRoutes.DIALPAD, R.string.nav_dialpad, Icons.Rounded.Dialpad),
                                    Triple(NavRoutes.RECENTS, R.string.nav_recents, Icons.Rounded.History),
                                    Triple(NavRoutes.CONTACTS, R.string.nav_contacts, Icons.Rounded.Contacts),
                                    Triple(NavRoutes.FAVOURITES, R.string.nav_favourites, Icons.Rounded.Star),
                                    Triple(NavRoutes.SETTINGS, R.string.nav_settings, Icons.Rounded.Settings)
                                )
                                navItems.forEach { (route, labelRes, icon) ->
                                    NavigationBarItem(
                                        selected = currentRoute == route,
                                        onClick = {
                                            navController.navigate(route) {
                                                popUpTo(NavRoutes.DIALPAD) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = {
                                            if (route == NavRoutes.RECENTS && unreadMissed > 0) {
                                                BadgedBox(badge = { Badge { Text(unreadMissed.toString()) } }) {
                                                    Icon(icon, contentDescription = null)
                                                }
                                            } else {
                                                Icon(icon, contentDescription = null)
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(labelRes),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                ) { padding ->
                    NavHost(
                        navController = navController,
                        startDestination = startDest,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                    ) {
                        composable(NavRoutes.ONBOARDING) {
                            OnboardingScreen(
                                permissionStatus = permissionStatus,
                                onRequestDefaultDialer = {
                                    PermissionHelper.createDefaultDialerIntent(this@MainActivity)?.let {
                                        runCatching { defaultDialerLauncher.launch(it) }
                                    }
                                },
                                onRequestPermissions = {
                                    permissionsLauncher.launch(PermissionHelper.requiredRuntimePermissions())
                                },
                                onOpenFullScreenSettings = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                                        runCatching {
                                            startActivity(
                                                Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                                                    data = Uri.parse("package:$packageName")
                                                }
                                            )
                                        }
                                    }
                                },
                                onContinue = {
                                    scope.launch {
                                        viewModel.repository.settingsStore.setOnboardingCompleted(true)
                                    }
                                    navController.navigate(NavRoutes.DIALPAD) {
                                        popUpTo(NavRoutes.ONBOARDING) { inclusive = true }
                                    }
                                }
                            )
                        }

                        composable(NavRoutes.DIALPAD) {
                            DialPadScreen(
                                dialQuery = dialQuery,
                                suggestions = t9Suggestions,
                                speedDials = speedDials,
                                settings = settings,
                                onQueryChange = viewModel::setDialQuery,
                                onCall = { num, lk ->
                                    viewModel.requestCall(num, lk) {
                                        showMsg(getString(R.string.dialpad_call_failed))
                                    }
                                },
                                onAddContact = { num ->
                                    navController.navigate(NavRoutes.contactEditor(phone = num))
                                },
                                onOpenContact = { lk ->
                                    navController.navigate(NavRoutes.contactDetail(lk))
                                },
                                onGetLastOutgoing = viewModel::getLastOutgoingNumber,
                                onGetVoicemail = { viewModel.repository.getVoicemailNumber() },
                                onShowMessage = ::showMsg
                            )
                        }

                        composable(NavRoutes.RECENTS) {
                            RecentsScreen(
                                isLoading = recentsLoading,
                                hasPermission = permissionStatus.hasReadCallLog,
                                groupedLogs = groupedLogs,
                                flatFilteredLogs = flatFilteredLogs,
                                activeFilter = callFilter,
                                searchQuery = recentsQuery,
                                dateFrom = dateFrom,
                                dateTo = dateTo,
                                onRequestPermission = {
                                    permissionsLauncher.launch(PermissionHelper.requiredRuntimePermissions())
                                },
                                onFilterChange = viewModel::setCallFilter,
                                onSearchChange = viewModel::setRecentsSearchQuery,
                                onDateRangeChange = viewModel::setDateRange,
                                onCall = { num, lk ->
                                    viewModel.requestCall(num, lk) {
                                        showMsg(getString(R.string.dialpad_call_failed))
                                    }
                                },
                                onOpenContact = { lk -> navController.navigate(NavRoutes.contactDetail(lk)) },
                                onAddContact = { num -> navController.navigate(NavRoutes.contactEditor(phone = num)) },
                                onDeleteIds = { ids ->
                                    viewModel.deleteCallLogIds(ids) { ok ->
                                        showMsg(getString(if (ok) R.string.state_deleted else R.string.state_error))
                                    }
                                },
                                onDeleteAll = {
                                    viewModel.deleteAllCallLogs { ok ->
                                        showMsg(getString(if (ok) R.string.state_deleted else R.string.state_error))
                                    }
                                },
                                onExportCsv = { entries ->
                                    pendingCsvEntries = entries
                                    exportCsvLauncher.launch("vm_dialer_call_history.csv")
                                },
                                onMarkMissedRead = viewModel::markMissedCallsRead,
                                onShowMessage = ::showMsg
                            )
                        }

                        composable(NavRoutes.CONTACTS) {
                            ContactsScreen(
                                isLoading = contactsLoading,
                                hasPermission = permissionStatus.hasReadContacts,
                                contacts = contacts,
                                frequentContacts = frequentContacts,
                                searchQuery = contactsQuery,
                                onRequestPermission = {
                                    permissionsLauncher.launch(PermissionHelper.requiredRuntimePermissions())
                                },
                                onSearchChange = viewModel::setContactsSearchQuery,
                                onOpenContact = { lk -> navController.navigate(NavRoutes.contactDetail(lk)) },
                                onCall = { num, lk ->
                                    viewModel.requestCall(num, lk) {
                                        showMsg(getString(R.string.dialpad_call_failed))
                                    }
                                },
                                onNewContact = { navController.navigate(NavRoutes.contactEditor()) }
                            )
                        }

                        composable(NavRoutes.FAVOURITES) {
                            FavouritesScreen(
                                hasPermission = permissionStatus.hasReadContacts,
                                favourites = favourites,
                                onRequestPermission = {
                                    permissionsLauncher.launch(PermissionHelper.requiredRuntimePermissions())
                                },
                                onCall = { num, lk ->
                                    viewModel.requestCall(num, lk) {
                                        showMsg(getString(R.string.dialpad_call_failed))
                                    }
                                },
                                onOpenContact = { lk -> navController.navigate(NavRoutes.contactDetail(lk)) }
                            )
                        }

                        composable(NavRoutes.SETTINGS) {
                            SettingsScreen(
                                settings = settings,
                                permissionStatus = permissionStatus,
                                activeSims = activeSims,
                                onLanguageChange = { lang ->
                                    scope.launch {
                                        viewModel.repository.settingsStore.setLanguage(lang)
                                        LocaleHelper.applyLanguage(lang)
                                    }
                                },
                                onThemeChange = { mode ->
                                    scope.launch { viewModel.repository.settingsStore.setThemeMode(mode) }
                                },
                                onAmoledChange = { enabled ->
                                    scope.launch { viewModel.repository.settingsStore.setAmoledBlack(enabled) }
                                },
                                onAccentChange = { accent ->
                                    scope.launch { viewModel.repository.settingsStore.setAccentColor(accent) }
                                },
                                onDialTonesChange = { enabled ->
                                    scope.launch { viewModel.repository.settingsStore.setDialTonesEnabled(enabled) }
                                },
                                onDialVibrationChange = { enabled ->
                                    scope.launch { viewModel.repository.settingsStore.setDialVibrationEnabled(enabled) }
                                },
                                onDefaultSimChange = { simId ->
                                    scope.launch { viewModel.repository.settingsStore.setDefaultSimId(simId) }
                                },
                                onOpenSpeedDial = { navController.navigate(NavRoutes.SPEED_DIAL) },
                                onOpenBackupImport = { navController.navigate(NavRoutes.BACKUP_IMPORT) },
                                onCheckForUpdates = {
                                    scope.launch {
                                        showMsg(getString(R.string.update_checking))
                                        val res = AppUpdater.checkForUpdate()
                                        if (res.isFailure) {
                                            showMsg(getString(R.string.update_check_failed))
                                        } else {
                                            val info = res.getOrNull()
                                            if (info != null) {
                                                availableUpdate = info
                                            } else {
                                                showMsg(getString(R.string.update_up_to_date, BuildConfig.VERSION_NAME))
                                            }
                                        }
                                    }
                                },
                                onOpenOnboarding = { navController.navigate(NavRoutes.ONBOARDING) },
                                onRequestDefaultDialer = {
                                    PermissionHelper.createDefaultDialerIntent(this@MainActivity)?.let {
                                        runCatching { defaultDialerLauncher.launch(it) }
                                    }
                                },
                                onEraseAppData = {
                                    scope.launch {
                                        viewModel.repository.eraseAppDataOnly()
                                        showMsg(getString(R.string.settings_erased))
                                    }
                                }
                            )
                        }

                        composable(
                            route = NavRoutes.CONTACT_DETAIL,
                            arguments = listOf(navArgument("lookupKey") { type = NavType.StringType })
                        ) { entry ->
                            val lk = entry.arguments?.getString("lookupKey").orEmpty()
                            ContactDetailScreen(
                                lookupKey = lk,
                                viewModel = viewModel,
                                activeSims = activeSims,
                                simPreferences = simPrefs,
                                onBack = { navController.popBackStack() },
                                onEdit = { key -> navController.navigate(NavRoutes.contactEditor(lookupKey = key)) },
                                onCall = { num, key ->
                                    viewModel.requestCall(num, key) {
                                        showMsg(getString(R.string.dialpad_call_failed))
                                    }
                                },
                                onSms = { num -> viewModel.repository.openSmsApp(num) },
                                onShare = { text -> viewModel.repository.shareText(text) }
                            )
                        }

                        composable(
                            route = NavRoutes.CONTACT_EDITOR,
                            arguments = listOf(
                                navArgument("lookupKey") { type = NavType.StringType; defaultValue = "" },
                                navArgument("phone") { type = NavType.StringType; defaultValue = "" }
                            )
                        ) { entry ->
                            val lk = entry.arguments?.getString("lookupKey")?.takeIf { it.isNotBlank() }
                            val ph = entry.arguments?.getString("phone")?.takeIf { it.isNotBlank() }
                            ContactEditorScreen(
                                lookupKey = lk,
                                prefillPhone = ph,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onSaved = {
                                    viewModel.refreshAll()
                                    showMsg(getString(R.string.state_saved))
                                    navController.popBackStack()
                                }
                            )
                        }

                        composable(NavRoutes.SPEED_DIAL) {
                            SpeedDialScreen(
                                slots = speedDials,
                                contacts = allContacts,
                                onAssign = viewModel::saveSpeedDial,
                                onRemove = viewModel::removeSpeedDial,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(NavRoutes.BACKUP_IMPORT) {
                            BackupImportScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onShowMessage = ::showMsg
                            )
                        }
                    }
                }

                // In-App Auto-Updater Dialog
                availableUpdate?.let { info ->
                    UpdatePromptDialog(
                        updateInfo = info,
                        onRequestUnknownAppsPermission = {
                            runCatching {
                                startActivity(AppUpdater.createUnknownSourcesIntent(this@MainActivity))
                            }
                        },
                        onDismiss = { availableUpdate = null }
                    )
                }

                // Dual SIM chooser dialog (shown only when 2+ SIMs and no default/remembered SIM)
                pendingCall?.let { req ->
                    var rememberSim by remember { mutableStateOf(false) }
                    AlertDialog(
                        onDismissRequest = viewModel::dismissSimDialog,
                        title = { Text(stringResource(R.string.sim_choose_title)) },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                activeSims.forEach { sim ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                viewModel.confirmSimAndCall(sim.id, rememberSim) {
                                                    showMsg(getString(R.string.dialpad_call_failed))
                                                }
                                            }
                                            .padding(vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.SimCard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Column {
                                            Text(sim.displayName, style = MaterialTheme.typography.bodyLarge)
                                            if (sim.carrierName != sim.displayName) {
                                                Text(sim.carrierName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                                if (!req.contactLookupKey.isNullOrBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.clickable { rememberSim = !rememberSim }
                                    ) {
                                        Checkbox(checked = rememberSim, onCheckedChange = { rememberSim = it })
                                        Text(stringResource(R.string.sim_remember_contact))
                                    }
                                }
                            }
                        },
                        confirmButton = {},
                        dismissButton = {
                            TextButton(onClick = viewModel::dismissSimDialog) {
                                Text(stringResource(R.string.action_cancel))
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshAll()
        AppUpdater.tryResumePendingInstall(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme.equals("tel", ignoreCase = true)) {
            val number = data.schemeSpecificPart.orEmpty()
            if (number.isNotBlank()) {
                viewModel.setDialQuery(number)
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_TAB = "extra_open_tab"
    }
}
