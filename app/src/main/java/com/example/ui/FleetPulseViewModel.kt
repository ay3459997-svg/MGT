package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.*
import com.example.domain.*
import com.example.integrations.BackupCrypto
import com.example.integrations.PdfAndExportManager
import com.example.integrations.SharingAndMapsHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class FleetPulseUiState(
    val isLoading: Boolean = true,
    val settings: AppSettingsState = AppSettingsState(),
    val accounts: List<BusinessAccountEntity> = emptyList(),
    val currentAccount: BusinessAccountEntity? = null,
    val profile: BusinessProfileEntity = BusinessProfileEntity(),
    val customers: List<CustomerEntity> = emptyList(),
    val vehicles: List<VehicleEntity> = emptyList(),
    val drivers: List<DriverEntity> = emptyList(),
    val vehicleDocuments: List<VehicleDocumentEntity> = emptyList(),
    val driverDocuments: List<DriverDocumentEntity> = emptyList(),
    val maintenanceRecords: List<VehicleMaintenanceEntity> = emptyList(),
    val savedLocations: List<SavedLocationEntity> = emptyList(),
    val bookings: List<BookingEntity> = emptyList(),
    val tripLocations: List<TripLocationEntity> = emptyList(),
    val intermediateStops: List<IntermediateStopEntity> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val transactions: List<AccountTransactionEntity> = emptyList(),
    val auditLogs: List<FinancialAuditLogEntity> = emptyList(),
    val notifications: List<NotificationItemEntity> = emptyList(),
    val emailLogs: List<EmailLogEntity> = emptyList(),
    val backupHistory: List<BackupHistoryEntity> = emptyList(),
    val tripBreakdowns: Map<Long, TripProfitBreakdown> = emptyMap(),
    val dashboardMetrics: DashboardMetrics = ProfitCalculator.computeDashboardMetrics(
        emptyList(), emptyList(), emptyList(), emptyList(), emptyList()
    )
)

class FleetPulseViewModel(
    private val repository: FleetPulseRepository,
    private val settingsStore: SettingsDataStore
) : ViewModel() {

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val coreEntitiesFlow = combine(
        repository.observeAccounts(),
        repository.observeBusinessProfile(),
        repository.observeCustomers(),
        repository.observeVehicles(),
        repository.observeDrivers()
    ) { accounts, profile, customers, vehicles, drivers ->
        CoreEntities(accounts, profile ?: BusinessProfileEntity(), customers, vehicles, drivers)
    }

    private val bookingEntitiesFlow = combine(
        repository.observeBookings(),
        repository.observeTripLocations(),
        repository.observeIntermediateStops(),
        repository.observePayments(),
        repository.observeTransactions()
    ) { bookings, locs, stops, payments, txs ->
        BookingEntities(bookings, locs, stops, payments, txs)
    }

    private val extraEntitiesFlow = combine(
        repository.observeVehicleDocuments(),
        repository.observeDriverDocuments(),
        repository.observeMaintenance(),
        repository.observeSavedLocations(),
        repository.observeAuditLogs()
    ) { vDocs, dDocs, maint, savedLocs, audits ->
        ExtraEntities(vDocs, dDocs, maint, savedLocs, audits)
    }

    private val metaEntitiesFlow = combine(
        settingsStore.settingsFlow,
        repository.observeNotifications(),
        repository.observeEmailLogs(),
        repository.observeBackupHistory()
    ) { settings, notifications, emails, backups ->
        MetaEntities(settings, notifications, emails, backups)
    }

    val uiState: StateFlow<FleetPulseUiState> = combine(
        coreEntitiesFlow,
        bookingEntitiesFlow,
        extraEntitiesFlow,
        metaEntitiesFlow
    ) { core, book, extra, meta ->
        val breakdowns = book.bookings.associateBy({ it.id }) { b ->
            ProfitCalculator.calculateTripProfit(b, book.payments, book.transactions)
        }
        val metrics = ProfitCalculator.computeDashboardMetrics(
            bookings = book.bookings,
            vehicles = core.vehicles,
            drivers = core.drivers,
            payments = book.payments,
            transactions = book.transactions
        )
        val currentAcc = meta.settings.signedInUserId?.let { id ->
            core.accounts.firstOrNull { it.id == id }
        }
        FleetPulseUiState(
            isLoading = false,
            settings = meta.settings,
            accounts = core.accounts,
            currentAccount = currentAcc,
            profile = core.profile,
            customers = core.customers,
            vehicles = core.vehicles,
            drivers = core.drivers,
            vehicleDocuments = extra.vDocs,
            driverDocuments = extra.dDocs,
            maintenanceRecords = extra.maint,
            savedLocations = extra.savedLocs,
            bookings = book.bookings,
            tripLocations = book.locs,
            intermediateStops = book.stops,
            payments = book.payments,
            transactions = book.transactions,
            auditLogs = extra.audits,
            notifications = meta.notifications,
            emailLogs = meta.emails,
            backupHistory = meta.backups,
            tripBreakdowns = breakdowns,
            dashboardMetrics = metrics
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = FleetPulseUiState()
    )

    init {
        viewModelScope.launch {
            repository.refreshSystemAlerts()
        }
    }

    fun emitMessage(msg: String) {
        _toastMessage.tryEmit(msg)
    }

    // Auth
    fun createAccount(
        businessName: String,
        ownerName: String,
        email: String,
        phone: String,
        password: String,
        role: UserRole = UserRole.OWNER,
        onDone: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.createBusinessAccount(businessName, ownerName, email, phone, password, role)
                .onSuccess { acc ->
                    if (uiState.value.currentAccount == null) {
                        settingsStore.setSignedInUserId(acc.id)
                    }
                    emitMessage("Account ready: ${acc.fullName}")
                    onDone(true)
                }
                .onFailure {
                    emitMessage(it.message ?: "Failed to create account")
                    onDone(false)
                }
        }
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            repository.loginAccount(email, password)
                .onSuccess { acc ->
                    settingsStore.setSignedInUserId(acc.id)
                    repository.refreshSystemAlerts()
                    emitMessage("Welcome back, ${acc.fullName}")
                }
                .onFailure {
                    emitMessage(it.message ?: "Login failed")
                }
        }
    }

    fun logout() {
        viewModelScope.launch {
            settingsStore.setSignedInUserId(null)
        }
    }

    fun changePassword(oldPass: String, newPass: String, onSuccess: () -> Unit) {
        val uid = uiState.value.currentAccount?.id ?: return
        viewModelScope.launch {
            repository.changePassword(uid, oldPass, newPass)
                .onSuccess {
                    emitMessage("Password updated successfully")
                    onSuccess()
                }
                .onFailure {
                    emitMessage(it.message ?: "Password change failed")
                }
        }
    }

    // Settings & Profile
    fun saveBusinessProfile(profile: BusinessProfileEntity) {
        viewModelScope.launch {
            repository.saveBusinessProfile(profile)
                .onSuccess { emitMessage("Business profile saved") }
                .onFailure { emitMessage(it.message ?: "Failed to save profile") }
        }
    }

    fun setThemePreference(theme: ThemePreference) {
        viewModelScope.launch { settingsStore.setThemePreference(theme) }
    }

    fun setBackupSchedule(schedule: BackupSchedule) {
        viewModelScope.launch {
            settingsStore.setBackupSchedule(schedule)
            emitMessage("Backup schedule set to ${schedule.label}")
        }
    }

    // Customers
    fun saveCustomer(customer: CustomerEntity, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            repository.saveCustomer(customer)
                .onSuccess { id ->
                    emitMessage(if (customer.id == 0L) "Customer added" else "Customer updated")
                    onSaved(id)
                }
                .onFailure { emitMessage(it.message ?: "Failed to save customer") }
        }
    }

    fun deleteCustomer(customer: CustomerEntity) {
        viewModelScope.launch {
            repository.deleteCustomer(customer)
                .onSuccess { emitMessage("Customer deleted") }
                .onFailure { emitMessage(it.message ?: "Cannot delete customer") }
        }
    }

    // Vehicles
    fun saveVehicle(vehicle: VehicleEntity, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            repository.saveVehicle(vehicle)
                .onSuccess { id ->
                    repository.refreshSystemAlerts()
                    emitMessage(if (vehicle.id == 0L) "Vehicle added" else "Vehicle updated")
                    onSaved(id)
                }
                .onFailure { emitMessage(it.message ?: "Failed to save vehicle") }
        }
    }

    fun deleteVehicle(vehicle: VehicleEntity) {
        viewModelScope.launch {
            repository.deleteVehicle(vehicle)
                .onSuccess { emitMessage("Vehicle removed") }
                .onFailure { emitMessage(it.message ?: "Cannot delete vehicle") }
        }
    }

    fun addVehicleDocument(doc: VehicleDocumentEntity) {
        viewModelScope.launch {
            repository.addVehicleDocument(doc)
                .onSuccess { emitMessage("Vehicle document attached") }
                .onFailure { emitMessage(it.message ?: "Failed to attach document") }
        }
    }

    fun deleteVehicleDocument(doc: VehicleDocumentEntity) {
        viewModelScope.launch {
            repository.deleteVehicleDocument(doc)
            emitMessage("Document deleted")
        }
    }

    fun addMaintenance(record: VehicleMaintenanceEntity, alsoLogExpense: Boolean) {
        viewModelScope.launch {
            repository.addMaintenanceRecord(record, alsoLogExpense)
                .onSuccess { emitMessage("Maintenance record logged") }
                .onFailure { emitMessage(it.message ?: "Failed to save maintenance") }
        }
    }

    // Drivers
    fun saveDriver(driver: DriverEntity, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            repository.saveDriver(driver)
                .onSuccess { id ->
                    repository.refreshSystemAlerts()
                    emitMessage(if (driver.id == 0L) "Driver added" else "Driver updated")
                    onSaved(id)
                }
                .onFailure { emitMessage(it.message ?: "Failed to save driver") }
        }
    }

    fun deleteDriver(driver: DriverEntity) {
        viewModelScope.launch {
            repository.deleteDriver(driver)
                .onSuccess { emitMessage("Driver removed") }
                .onFailure { emitMessage(it.message ?: "Cannot delete driver") }
        }
    }

    fun addDriverDocument(doc: DriverDocumentEntity) {
        viewModelScope.launch {
            repository.addDriverDocument(doc)
                .onSuccess { emitMessage("Driver document attached") }
                .onFailure { emitMessage(it.message ?: "Failed to attach document") }
        }
    }

    // Locations
    fun saveFrequentLocation(location: SavedLocationEntity) {
        viewModelScope.launch {
            repository.saveLocation(location)
                .onSuccess { emitMessage("Location saved to favorites") }
                .onFailure { emitMessage(it.message ?: "Failed to save location") }
        }
    }

    fun deleteSavedLocation(location: SavedLocationEntity) {
        viewModelScope.launch {
            repository.deleteSavedLocation(location)
            emitMessage("Saved location removed")
        }
    }

    // Bookings
    fun saveBooking(
        booking: BookingEntity,
        pickups: List<TripLocationEntity>,
        drops: List<TripLocationEntity>,
        stops: List<IntermediateStopEntity>,
        initialAdvanceAmount: Double,
        initialAdvanceMethod: PaymentMethod,
        onSaved: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveBooking(
                booking = booking,
                pickupLocations = pickups,
                dropLocations = drops,
                intermediateStops = stops,
                initialAdvanceAmount = initialAdvanceAmount,
                initialAdvanceMethod = initialAdvanceMethod
            ).onSuccess { id ->
                emitMessage(if (booking.id == 0L) "Booking created" else "Booking updated")
                onSaved(id)
            }.onFailure {
                emitMessage(it.message ?: "Could not save booking")
            }
        }
    }

    fun updateBookingStatus(
        bookingId: Long,
        status: BookingStatus,
        cancellationReason: String = "",
        refundAmount: Double = 0.0
    ) {
        viewModelScope.launch {
            repository.updateBookingStatus(bookingId, status, cancellationReason, refundAmount)
                .onSuccess { emitMessage("Booking marked ${status.label}") }
                .onFailure { emitMessage(it.message ?: "Status update failed") }
        }
    }

    fun deleteBooking(booking: BookingEntity) {
        viewModelScope.launch {
            repository.deleteBooking(booking)
                .onSuccess { emitMessage("Booking deleted") }
                .onFailure { emitMessage(it.message ?: "Delete failed") }
        }
    }

    // Payments
    fun recordPayment(payment: PaymentEntity) {
        viewModelScope.launch {
            repository.recordPayment(payment)
                .onSuccess { emitMessage("Payment recorded (${Formatters.formatInr(payment.amount)})") }
                .onFailure { emitMessage(it.message ?: "Failed to record payment") }
        }
    }

    fun deletePayment(payment: PaymentEntity) {
        viewModelScope.launch {
            repository.deletePayment(payment)
                .onSuccess { emitMessage("Payment deleted") }
                .onFailure { emitMessage(it.message ?: "Delete failed") }
        }
    }

    // Accounts
    fun saveTransaction(tx: AccountTransactionEntity) {
        viewModelScope.launch {
            repository.saveTransaction(tx)
                .onSuccess { emitMessage(if (tx.id == 0L) "Transaction recorded" else "Transaction updated") }
                .onFailure { emitMessage(it.message ?: "Failed to save transaction") }
        }
    }

    fun deleteTransaction(tx: AccountTransactionEntity) {
        viewModelScope.launch {
            repository.deleteTransaction(tx)
                .onSuccess { emitMessage("Transaction deleted") }
                .onFailure { emitMessage(it.message ?: "Delete failed") }
        }
    }

    // Notifications
    fun markNotificationRead(id: Long) {
        viewModelScope.launch { repository.markNotificationRead(id) }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch { repository.markAllNotificationsRead() }
    }

    fun clearReadNotifications() {
        viewModelScope.launch { repository.clearReadNotifications() }
    }

    // Email & Sharing Logs
    fun logEmailSent(recipient: String, subject: String, bodyPreview: String, attachment: String) {
        viewModelScope.launch {
            repository.logEmailAction(
                EmailLogEntity(
                    recipient = recipient.ifBlank { "(Selected in Gmail)" },
                    subject = subject,
                    bodyPreview = bodyPreview.take(180),
                    attachmentName = attachment,
                    channel = "GMAIL_ANDROID_INTENT",
                    status = "COMPOSER_LAUNCHED"
                )
            )
            settingsStore.setGmailMetadata(
                address = uiState.value.settings.gmailConnectedAddress,
                syncMillis = System.currentTimeMillis()
            )
        }
    }

    fun saveGmailAddressNote(address: String) {
        viewModelScope.launch {
            settingsStore.setGmailMetadata(address.trim(), System.currentTimeMillis())
            emitMessage(if (address.isBlank()) "Gmail preference cleared" else "Default sender address saved")
        }
    }

    // Cloud Backup & Restore via SAF (supports Google Drive & local device storage)
    fun writeBackupToUri(context: Context, uri: Uri, passphrase: String, fileName: String) {
        viewModelScope.launch {
            runCatching {
                val (rawJson, count) = repository.exportFullBackupJson()
                val payload = BackupCrypto.encrypt(rawJson, passphrase)
                val bytes = payload.toByteArray(Charsets.UTF_8)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(bytes)
                        out.flush()
                    } ?: error("Unable to open destination file.")
                }
                val now = System.currentTimeMillis()
                repository.logBackupHistory(
                    BackupHistoryEntity(
                        backupName = fileName,
                        destination = "GOOGLE_DRIVE_OR_SAF",
                        status = "SUCCESS",
                        recordCount = count,
                        sizeBytes = bytes.size.toLong(),
                        notes = if (passphrase.isNotBlank()) "AES-256-GCM Encrypted" else "Plain JSON",
                        createdAtMillis = now
                    )
                )
                repository.addNotification(
                    NotificationItemEntity(
                        type = NotificationType.BACKUP.name,
                        title = "Backup Exported ($count records)",
                        message = "$fileName saved safely without modifying live records.",
                        createdAtMillis = now
                    )
                )
                settingsStore.recordBackupTimestamp(now, Formatters.formatDateTime(now))
                count
            }.onSuccess { count ->
                emitMessage("Backup saved ($count records)")
            }.onFailure { err ->
                repository.logBackupHistory(
                    BackupHistoryEntity(
                        backupName = fileName,
                        destination = "GOOGLE_DRIVE_OR_SAF",
                        status = "FAILED",
                        notes = err.message ?: "Export error"
                    )
                )
                emitMessage("Backup failed: ${err.message}")
            }
        }
    }

    fun restoreBackupFromUri(context: Context, uri: Uri, passphrase: String) {
        viewModelScope.launch {
            runCatching {
                val rawContent = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Unable to read selected backup file.")
                }
                val decrypted = BackupCrypto.decryptIfNeeded(rawContent, passphrase)
                repository.restoreFullBackupJson(decrypted).getOrThrow()
            }.onSuccess { count ->
                repository.refreshSystemAlerts()
                emitMessage("Restored $count records successfully")
            }.onFailure { err ->
                emitMessage("Restore failed: ${err.message}")
            }
        }
    }

    fun sendBackupViaEmail(context: Context, recipient: String, passphrase: String) {
        viewModelScope.launch {
            runCatching {
                val (rawJson, count) = repository.exportFullBackupJson()
                val payload = BackupCrypto.encrypt(rawJson, passphrase)
                val dir = java.io.File(context.cacheDir, "backups").apply { mkdirs() }
                val ext = if (passphrase.isNotBlank()) "fpbackup" else "json"
                val file = java.io.File(dir, "FleetPulse_Backup_${System.currentTimeMillis()}.$ext")
                withContext(Dispatchers.IO) { file.writeText(payload, Charsets.UTF_8) }
                val uri = androidx.core.content.FileProvider.getUriForFile(
                    context, "${context.packageName}.fileprovider", file
                )
                val launched = SharingAndMapsHelper.openEmailComposer(
                    context = context,
                    recipient = recipient,
                    subject = "FleetPulse Business Backup (${Formatters.formatDate(System.currentTimeMillis())})",
                    body = "Attached is your FleetPulse backup containing $count business records.",
                    attachmentUri = uri,
                    attachmentMimeType = "application/octet-stream"
                )
                if (launched) {
                    logEmailSent(recipient, "FleetPulse Backup", "$count records exported", file.name)
                }
                launched
            }.onFailure {
                emitMessage("Could not prepare backup email: ${it.message}")
            }
        }
    }

    fun printOrShareBookingReceipt(
        context: Context,
        booking: BookingEntity,
        mode: String // "PRINT", "WHATSAPP_TEXT", "WHATSAPP_PDF", "GMAIL_PDF"
    ) {
        val state = uiState.value
        val customer = state.customers.firstOrNull { it.id == booking.customerId }
        val vehicle = state.vehicles.firstOrNull { it.id == booking.vehicleId }
        val driver = booking.driverId?.let { dId -> state.drivers.firstOrNull { it.id == dId } }
        val pickups = state.tripLocations.filter { it.bookingId == booking.id && it.pointType == LocationPointType.PICKUP.name }
        val drops = state.tripLocations.filter { it.bookingId == booking.id && it.pointType == LocationPointType.DROP.name }
        val stops = state.intermediateStops.filter { it.bookingId == booking.id }
        val breakdown = state.tripBreakdowns[booking.id] ?: return

        val pickupAddr = pickups.joinToString(" | ") { "${it.locationName}: ${it.fullAddress}" }.ifBlank { "Not specified" }
        val dropAddr = drops.joinToString(" | ") { "${it.locationName}: ${it.fullAddress}" }.ifBlank { "Not specified" }
        val stopNames = stops.map { "${it.stopName} (${it.fullAddress})" }

        when (mode) {
            "WHATSAPP_TEXT" -> {
                val msg = SharingAndMapsHelper.formatBookingConfirmationMessage(
                    state.profile, booking, customer, vehicle, driver, pickupAddr, stopNames, dropAddr, breakdown
                )
                val opened = SharingAndMapsHelper.shareTextToWhatsApp(context, customer?.mobile, msg)
                emitMessage(if (opened) "Opened WhatsApp share sheet" else "No messaging app found")
            }
            "WHATSAPP_PDF" -> {
                val (_, uri) = PdfAndExportManager.generateBookingReceiptPdf(
                    context, state.profile, booking, customer, vehicle, driver, pickups, drops, stops, breakdown
                )
                val opened = SharingAndMapsHelper.shareFile(context, uri, "application/pdf", "Booking Receipt ${booking.bookingCode}", preferWhatsApp = true)
                emitMessage(if (opened) "Opened WhatsApp PDF share" else "Unable to share PDF")
            }
            "GMAIL_PDF" -> {
                val (file, uri) = PdfAndExportManager.generateBookingReceiptPdf(
                    context, state.profile, booking, customer, vehicle, driver, pickups, drops, stops, breakdown
                )
                val msg = SharingAndMapsHelper.formatBookingConfirmationMessage(
                    state.profile, booking, customer, vehicle, driver, pickupAddr, stopNames, dropAddr, breakdown
                )
                val opened = SharingAndMapsHelper.openEmailComposer(
                    context = context,
                    recipient = customer?.email.orEmpty(),
                    subject = "${state.profile.businessName} - Booking Receipt ${booking.bookingCode}",
                    body = msg.replace("*", ""),
                    attachmentUri = uri
                )
                if (opened) {
                    logEmailSent(customer?.email.orEmpty(), "Receipt ${booking.bookingCode}", msg, file.name)
                }
                emitMessage(if (opened) "Opened email composer with PDF" else "No email app found")
            }
            "PRINT" -> {
                val (file, _) = PdfAndExportManager.generateBookingReceiptPdf(
                    context, state.profile, booking, customer, vehicle, driver, pickups, drops, stops, breakdown
                )
                PdfAndExportManager.printPdfFile(context, file, "FleetPulse Receipt ${booking.bookingCode}")
            }
        }
    }

    private data class CoreEntities(
        val accounts: List<BusinessAccountEntity>,
        val profile: BusinessProfileEntity,
        val customers: List<CustomerEntity>,
        val vehicles: List<VehicleEntity>,
        val drivers: List<DriverEntity>
    )

    private data class BookingEntities(
        val bookings: List<BookingEntity>,
        val locs: List<TripLocationEntity>,
        val stops: List<IntermediateStopEntity>,
        val payments: List<PaymentEntity>,
        val transactions: List<AccountTransactionEntity>
    )

    private data class ExtraEntities(
        val vDocs: List<VehicleDocumentEntity>,
        val dDocs: List<DriverDocumentEntity>,
        val maint: List<VehicleMaintenanceEntity>,
        val savedLocs: List<SavedLocationEntity>,
        val audits: List<FinancialAuditLogEntity>
    )

    private data class MetaEntities(
        val settings: AppSettingsState,
        val notifications: List<NotificationItemEntity>,
        val emails: List<EmailLogEntity>,
        val backups: List<BackupHistoryEntity>
    )

    class Factory(
        private val repository: FleetPulseRepository,
        private val settingsStore: SettingsDataStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FleetPulseViewModel(repository, settingsStore) as T
        }
    }
}
