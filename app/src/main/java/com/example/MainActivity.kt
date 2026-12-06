package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.*
import com.example.domain.*
import com.example.ui.FleetPulseViewModel
import com.example.ui.screens.*
import com.example.ui.theme.FleetPulseTheme

enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("Dashboard", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    BOOKINGS("Bookings", Icons.Filled.EventNote, Icons.Outlined.EventNote),
    CUSTOMERS("Customers", Icons.Filled.People, Icons.Outlined.People),
    FLEET("Fleet", Icons.Filled.DirectionsCar, Icons.Outlined.DirectionsCar),
    MORE("More", Icons.Filled.Menu, Icons.Outlined.Menu)
}

enum class SubRoute {
    NONE,
    DRIVERS,
    ACCOUNTS,
    PAYMENTS,
    REPORTS,
    NOTIFICATIONS,
    GMAIL,
    BACKUP,
    SETTINGS
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val db = FleetPulseDatabase.getInstance(applicationContext)
        val repository = FleetPulseRepository(db)
        val settingsStore = SettingsDataStore(applicationContext)
        val factory = FleetPulseViewModel.Factory(repository, settingsStore)

        setContent {
            val viewModel: FleetPulseViewModel = viewModel(factory = factory)
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val snackbarHostState = remember { SnackbarHostState() }

            LaunchedEffect(Unit) {
                viewModel.toastMessage.collect { msg ->
                    snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
                }
            }

            FleetPulseTheme(themePreference = state.settings.themePreference) {
                if (state.isLoading) {
                    Box(Modifier.fillMaxSize())
                } else if (state.currentAccount == null) {
                    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
                        Box(Modifier.fillMaxSize().padding(padding)) {
                            AuthOnboardingScreen(
                                hasExistingAccount = state.accounts.isNotEmpty(),
                                onLogin = { email, pwd -> viewModel.login(email, pwd) },
                                onCreateAccount = { bName, oName, email, phone, pwd, role ->
                                    viewModel.createAccount(bName, oName, email, phone, pwd, role)
                                }
                            )
                        }
                    }
                } else {
                    FleetPulseMainApp(
                        state = state,
                        viewModel = viewModel,
                        snackbarHostState = snackbarHostState
                    )
                }
            }
        }
    }
}

@Composable
private fun FleetPulseMainApp(
    state: com.example.ui.FleetPulseUiState,
    viewModel: FleetPulseViewModel,
    snackbarHostState: SnackbarHostState
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var currentTab by remember { mutableStateOf(MainTab.DASHBOARD) }
    var subRoute by remember { mutableStateOf(SubRoute.NONE) }

    // Global modal triggers (accessible from Dashboard Quick Actions & screens)
    var showBookingForm by remember { mutableStateOf(false) }
    var editingBooking by remember { mutableStateOf<BookingEntity?>(null) }
    var detailBooking by remember { mutableStateOf<BookingEntity?>(null) }
    var showCustomerDialog by remember { mutableStateOf(false) }
    var showVehicleDialog by remember { mutableStateOf(false) }
    var showDriverDialog by remember { mutableStateOf(false) }
    var accountsOpenExpenseForm by remember { mutableStateOf(false) }
    var paymentsOpenForm by remember { mutableStateOf(false) }

    BackHandler(enabled = subRoute != SubRoute.NONE) {
        subRoute = SubRoute.NONE
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (subRoute == SubRoute.NONE) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    MainTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { currentTab = tab },
                            icon = {
                                Icon(
                                    if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label, maxLines = 1) },
                            modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (subRoute) {
                SubRoute.DRIVERS -> DriversScreen(
                    state = state,
                    onBack = { subRoute = SubRoute.NONE },
                    onSaveDriver = { viewModel.saveDriver(it) },
                    onDeleteDriver = { viewModel.deleteDriver(it) }
                )
                SubRoute.ACCOUNTS -> AccountsScreen(
                    state = state,
                    initialAddExpense = accountsOpenExpenseForm,
                    onBack = { accountsOpenExpenseForm = false; subRoute = SubRoute.NONE },
                    onSaveTransaction = { viewModel.saveTransaction(it) },
                    onDeleteTransaction = { viewModel.deleteTransaction(it) },
                    onFeedback = { viewModel.emitMessage(it) }
                )
                SubRoute.PAYMENTS -> PaymentsScreen(
                    state = state,
                    initialOpenForm = paymentsOpenForm,
                    onBack = { paymentsOpenForm = false; subRoute = SubRoute.NONE },
                    onRecordPayment = { viewModel.recordPayment(it) },
                    onDeletePayment = { viewModel.deletePayment(it) },
                    onFeedback = { viewModel.emitMessage(it) }
                )
                SubRoute.REPORTS -> ReportsScreen(
                    state = state,
                    onBack = { subRoute = SubRoute.NONE },
                    onLogEmail = { rec, subj, body, att -> viewModel.logEmailSent(rec, subj, body, att) },
                    onFeedback = { viewModel.emitMessage(it) }
                )
                SubRoute.NOTIFICATIONS -> NotificationsScreen(
                    state = state,
                    onBack = { subRoute = SubRoute.NONE },
                    onMarkRead = { viewModel.markNotificationRead(it) },
                    onMarkAllRead = { viewModel.markAllNotificationsRead() },
                    onClearRead = { viewModel.clearReadNotifications() }
                )
                SubRoute.GMAIL -> GmailIntegrationScreen(
                    state = state,
                    onBack = { subRoute = SubRoute.NONE },
                    onSaveProfile = { viewModel.saveBusinessProfile(it) },
                    onSaveGmailNote = { viewModel.saveGmailAddressNote(it) },
                    onLogEmail = { r, s, b, a -> viewModel.logEmailSent(r, s, b, a) },
                    onSendBackupEmail = { rec, pass -> viewModel.sendBackupViaEmail(context, rec, pass) }
                )
                SubRoute.BACKUP -> CloudBackupScreen(
                    state = state,
                    onBack = { subRoute = SubRoute.NONE },
                    onWriteBackupToUri = { uri, pass, name -> viewModel.writeBackupToUri(context, uri, pass, name) },
                    onRestoreBackupFromUri = { uri, pass -> viewModel.restoreBackupFromUri(context, uri, pass) },
                    onSetSchedule = { viewModel.setBackupSchedule(it) },
                    onSendBackupEmail = { rec, pass -> viewModel.sendBackupViaEmail(context, rec, pass) }
                )
                SubRoute.SETTINGS -> SettingsScreen(
                    state = state,
                    onBack = { subRoute = SubRoute.NONE },
                    onSaveProfile = { viewModel.saveBusinessProfile(it) },
                    onSetTheme = { viewModel.setThemePreference(it) },
                    onChangePassword = { oldP, newP, done -> viewModel.changePassword(oldP, newP, done) },
                    onAddStaffAccount = { bName, oName, email, phone, pwd, role ->
                        viewModel.createAccount(bName, oName, email, phone, pwd, role)
                    },
                    onOpenGmail = { subRoute = SubRoute.GMAIL },
                    onOpenBackup = { subRoute = SubRoute.BACKUP },
                    onLogout = { viewModel.logout() }
                )
                SubRoute.NONE -> {
                    when (currentTab) {
                        MainTab.DASHBOARD -> DashboardScreen(
                            state = state,
                            onQuickNewBooking = { editingBooking = null; showBookingForm = true },
                            onQuickAddCustomer = { showCustomerDialog = true },
                            onQuickAddDriver = { showDriverDialog = true },
                            onQuickAddVehicle = { showVehicleDialog = true },
                            onQuickAddExpense = { accountsOpenExpenseForm = true; subRoute = SubRoute.ACCOUNTS },
                            onQuickRecordPayment = { paymentsOpenForm = true; subRoute = SubRoute.PAYMENTS },
                            onOpenNotifications = { subRoute = SubRoute.NOTIFICATIONS },
                            onOpenBookings = { currentTab = MainTab.BOOKINGS },
                            onOpenBookingDetail = { detailBooking = it; currentTab = MainTab.BOOKINGS },
                            onToggleTheme = {
                                val next = if (state.settings.themePreference == ThemePreference.DARK) {
                                    ThemePreference.LIGHT
                                } else {
                                    ThemePreference.DARK
                                }
                                viewModel.setThemePreference(next)
                            }
                        )
                        MainTab.BOOKINGS -> BookingsScreen(
                            state = state,
                            selectedBookingForDetail = detailBooking,
                            onSelectBookingForDetail = { detailBooking = it },
                            onCreateNewBooking = { editingBooking = null; showBookingForm = true },
                            onEditBooking = { editingBooking = it; showBookingForm = true },
                            onUpdateBookingStatus = { id, st, reason, ref ->
                                viewModel.updateBookingStatus(id, st, reason, ref)
                            },
                            onDeleteBooking = { viewModel.deleteBooking(it) },
                            onAddTripExpense = { viewModel.saveTransaction(it) },
                            onRecordPayment = { viewModel.recordPayment(it) },
                            onPrintOrShareReceipt = { b, mode -> viewModel.printOrShareBookingReceipt(context, b, mode) }
                        )
                        MainTab.CUSTOMERS -> CustomersScreen(
                            state = state,
                            onAddCustomer = { showCustomerDialog = true },
                            onSaveCustomer = { viewModel.saveCustomer(it) },
                            onDeleteCustomer = { viewModel.deleteCustomer(it) }
                        )
                        MainTab.FLEET -> FleetScreen(
                            state = state,
                            onAddVehicle = { showVehicleDialog = true },
                            onSaveVehicle = { viewModel.saveVehicle(it) },
                            onDeleteVehicle = { viewModel.deleteVehicle(it) },
                            onAddVehicleDoc = { viewModel.addVehicleDocument(it) },
                            onDeleteVehicleDoc = { viewModel.deleteVehicleDocument(it) },
                            onAddMaintenance = { rec, logExp -> viewModel.addMaintenance(rec, logExp) }
                        )
                        MainTab.MORE -> MoreHubScreen(
                            state = state,
                            onNavigateDrivers = { subRoute = SubRoute.DRIVERS },
                            onNavigateAccounts = { accountsOpenExpenseForm = false; subRoute = SubRoute.ACCOUNTS },
                            onNavigatePayments = { paymentsOpenForm = false; subRoute = SubRoute.PAYMENTS },
                            onNavigateReports = { subRoute = SubRoute.REPORTS },
                            onNavigateNotifications = { subRoute = SubRoute.NOTIFICATIONS },
                            onNavigateGmail = { subRoute = SubRoute.GMAIL },
                            onNavigateBackup = { subRoute = SubRoute.BACKUP },
                            onNavigateSettings = { subRoute = SubRoute.SETTINGS }
                        )
                    }
                }
            }
        }
    }

    if (showBookingForm) {
        BookingFormDialog(
            state = state,
            editingBooking = editingBooking,
            onQuickAddCustomer = { cust, cb -> viewModel.saveCustomer(cust, cb) },
            onQuickAddDriver = { drv, cb -> viewModel.saveDriver(drv, cb) },
            onSaveFavoriteLocation = { viewModel.saveFrequentLocation(it) },
            onSaveBooking = { booking, pickups, drops, stops, adv, method ->
                viewModel.saveBooking(booking, pickups, drops, stops, adv, method) {
                    showBookingForm = false
                    editingBooking = null
                }
            },
            onDismiss = { showBookingForm = false; editingBooking = null }
        )
    }

    if (showCustomerDialog) {
        QuickCustomerDialog(
            onSave = { viewModel.saveCustomer(it) { showCustomerDialog = false } },
            onDismiss = { showCustomerDialog = false }
        )
    }

    if (showVehicleDialog) {
        VehicleFormDialog(
            onSave = { viewModel.saveVehicle(it) { showVehicleDialog = false } },
            onDismiss = { showVehicleDialog = false }
        )
    }

    if (showDriverDialog) {
        QuickDriverDialog(
            vehicles = state.vehicles,
            onSave = { viewModel.saveDriver(it) { showDriverDialog = false } },
            onDismiss = { showDriverDialog = false }
        )
    }
}
