package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.example.data.local.BusinessProfileEntity
import com.example.domain.*
import com.example.integrations.PdfAndExportManager
import com.example.integrations.SharingAndMapsHelper
import com.example.ui.FleetPulseUiState
import com.example.ui.components.*
import com.example.ui.theme.LocalFleetSemanticColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GmailIntegrationScreen(
    state: FleetPulseUiState,
    onBack: () -> Unit,
    onSaveProfile: (BusinessProfileEntity) -> Unit,
    onSaveGmailNote: (String) -> Unit,
    onLogEmail: (String, String, String, String) -> Unit,
    onSendBackupEmail: (String, String) -> Unit
) {
    val context = LocalContext.current
    val sem = LocalFleetSemanticColors.current
    var gmailInput by remember(state.settings.gmailConnectedAddress) {
        mutableStateOf(state.settings.gmailConnectedAddress.ifBlank { state.profile.email })
    }
    var autoConfirm by remember(state.profile) { mutableStateOf(state.profile.autoSendBookingConfirmEmail) }
    var autoReceipt by remember(state.profile) { mutableStateOf(state.profile.autoSendPaymentReceiptEmail) }
    var autoDaily by remember(state.profile) { mutableStateOf(state.profile.autoSendDailySummaryEmail) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Gmail Integration") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                FleetCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Google OAuth 2.0 & Gmail", style = MaterialTheme.typography.titleMedium)
                        StatusBadge("OAuth Pending Setup", BadgeTone.WARNING)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Direct background Gmail API OAuth requires accepting Google OAuth consent during setup. Until enabled, MG TRAVELS prepares formatted booking confirmations, payment receipts, PDF/Excel reports, and backup attachments directly in your Gmail app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = gmailInput,
                        onValueChange = { gmailInput = it },
                        label = { Text("Business / Default Recipient Gmail") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onSaveGmailNote(gmailInput) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Save Address") }
                        if (state.settings.gmailConnectedAddress.isNotBlank()) {
                            OutlinedButton(onClick = { onSaveGmailNote("") }) { Text("Disconnect") }
                        }
                    }
                    if (state.settings.gmailLastSyncAtMillis > 0) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Last Email Action: ${Formatters.formatDateTime(state.settings.gmailLastSyncAtMillis)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = sem.mutedText
                        )
                    }
                }
            }

            item {
                FleetCard {
                    Text("Quick Email Dispatch (via Gmail)", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            val m = state.dashboardMetrics
                            val body = """
                                ${state.profile.businessName} - Daily Business Summary (${Formatters.formatDate(System.currentTimeMillis())})
                                Today's Bookings: ${m.todaysBookings} | Active: ${m.activeBookings}
                                Daily Income: ${Formatters.formatInr(m.dailyIncome)}
                                Monthly Profit: ${Formatters.formatInr(m.monthlyProfit)}
                                Customer Pending: ${Formatters.formatInr(m.customerPendingPayments)}
                            """.trimIndent()
                            if (SharingAndMapsHelper.openEmailComposer(context, gmailInput, "${state.profile.businessName} Daily Summary", body)) {
                                onLogEmail(gmailInput, "Daily Summary", body, "")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Send Daily Booking Summary") }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            val m = state.dashboardMetrics
                            val rows = listOf(
                                listOf("Monthly Income", Formatters.formatInr(m.monthlyIncome)),
                                listOf("Monthly Expenses", Formatters.formatInr(m.monthlyExpenses)),
                                listOf("Monthly Profit", Formatters.formatInr(m.monthlyProfit)),
                                listOf("Yearly Revenue", Formatters.formatInr(m.yearlyRevenue))
                            )
                            val (file, uri) = PdfAndExportManager.generateReportPdf(
                                context, state.profile, "Monthly Profit & Loss", Formatters.formatDate(System.currentTimeMillis()),
                                listOf("Metric", "Amount"), rows, emptyList()
                            )
                            if (SharingAndMapsHelper.openEmailComposer(context, gmailInput, "${state.profile.businessName} Monthly P&L PDF", "Please find attached the monthly P&L report.", uri)) {
                                onLogEmail(gmailInput, "Monthly P&L PDF", "Attached PDF report", file.name)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Send Monthly P&L PDF Report") }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { onSendBackupEmail(gmailInput, "") },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Email Full Business Backup File") }
                }
            }

            item {
                FleetCard {
                    Text("Email Notification Preferences", style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Prompt Booking Confirmation Email", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = autoConfirm, onCheckedChange = {
                            autoConfirm = it
                            onSaveProfile(state.profile.copy(autoSendBookingConfirmEmail = it))
                        })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Prompt Payment Receipt Email", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = autoReceipt, onCheckedChange = {
                            autoReceipt = it
                            onSaveProfile(state.profile.copy(autoSendPaymentReceiptEmail = it))
                        })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Daily Summary Reminder", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = autoDaily, onCheckedChange = {
                            autoDaily = it
                            onSaveProfile(state.profile.copy(autoSendDailySummaryEmail = it))
                        })
                    }
                }
            }

            item { SectionHeader("Email Activity Log (${state.emailLogs.size})") }
            items(state.emailLogs.take(15), key = { it.id }) { log ->
                FleetCard(contentPadding = PaddingValues(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(log.subject, style = MaterialTheme.typography.titleSmall)
                        StatusBadge(log.status, BadgeTone.PRIMARY)
                    }
                    Text("To: ${log.recipient} • ${Formatters.formatDateTime(log.sentAtMillis)}", style = MaterialTheme.typography.labelSmall)
                    if (log.attachmentName.isNotBlank()) Text("Attachment: ${log.attachmentName}", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudBackupScreen(
    state: FleetPulseUiState,
    onBack: () -> Unit,
    onWriteBackupToUri: (Uri, String, String) -> Unit,
    onRestoreBackupFromUri: (Uri, String) -> Unit,
    onSetSchedule: (BackupSchedule) -> Unit,
    onSendBackupEmail: (String, String) -> Unit
) {
    val sem = LocalFleetSemanticColors.current
    var passphrase by remember { mutableStateOf("") }
    var pendingFileName by remember { mutableStateOf("MG_TRAVELS_Backup.fpbackup") }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        uri?.let { onWriteBackupToUri(it, passphrase, pendingFileName) }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { onRestoreBackupFromUri(it, passphrase) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Google Drive & Cloud Backup") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                FleetCard {
                    Text("Encrypted Backup & Restore", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Exports all customers, drivers, vehicles, bookings, locations, stops, payments, income, expenses, and settings. Choose Google Drive or Device Storage in Android's file picker. Original records are never deleted after backup.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text("Optional AES-256 Encryption Passphrase") },
                        placeholder = { Text("Leave blank for plain JSON") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val name = "MG_TRAVELS_${Formatters.formatDate(System.currentTimeMillis()).replace("/", "-")}.${if (passphrase.isNotBlank()) "fpbackup" else "json"}"
                            pendingFileName = name
                            createBackupLauncher.launch(name)
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Save Backup to Google Drive / Storage")
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { restoreBackupLauncher.launch(arrayOf("*/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Restore Backup")
                        }
                        OutlinedButton(
                            onClick = { onSendBackupEmail(state.profile.email, passphrase) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Email Backup")
                        }
                    }
                }
            }

            item {
                FleetCard {
                    Text("Automatic Backup Schedule", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text("Last Backup: ${state.settings.lastBackupLabel}", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BackupSchedule.entries.forEach { sched ->
                            FilterChip(
                                selected = state.settings.backupSchedule == sched,
                                onClick = { onSetSchedule(sched) },
                                label = { Text(sched.label) }
                            )
                        }
                    }
                }
            }

            item { SectionHeader("Backup History (${state.backupHistory.size})") }
            items(state.backupHistory, key = { it.id }) { hist ->
                FleetCard(contentPadding = PaddingValues(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(hist.backupName, style = MaterialTheme.typography.titleSmall)
                        StatusBadge(hist.status, if (hist.status == "SUCCESS") BadgeTone.SUCCESS else BadgeTone.DANGER)
                    }
                    Text("${hist.recordCount} records • ${hist.sizeBytes / 1024} KB • ${hist.notes}", style = MaterialTheme.typography.bodySmall)
                    Text(Formatters.formatDateTime(hist.createdAtMillis), style = MaterialTheme.typography.labelSmall, color = sem.mutedText)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: FleetPulseUiState,
    onBack: () -> Unit,
    onSaveProfile: (BusinessProfileEntity) -> Unit,
    onSetTheme: (ThemePreference) -> Unit,
    onChangePassword: (String, String, () -> Unit) -> Unit,
    onAddStaffAccount: (String, String, String, String, String, UserRole) -> Unit,
    onOpenGmail: () -> Unit,
    onOpenBackup: () -> Unit,
    onLogout: () -> Unit
) {
    val sem = LocalFleetSemanticColors.current
    var businessName by remember(state.profile) { mutableStateOf(state.profile.businessName) }
    var ownerName by remember(state.profile) { mutableStateOf(state.profile.ownerName) }
    var phone by remember(state.profile) { mutableStateOf(state.profile.phone) }
    var email by remember(state.profile) { mutableStateOf(state.profile.email) }
    var address by remember(state.profile) { mutableStateOf(state.profile.address) }
    var gstNumber by remember(state.profile) { mutableStateOf(state.profile.gstNumber) }
    var footerNote by remember(state.profile) { mutableStateOf(state.profile.whatsAppFooterNote) }
    var logoUri by remember(state.profile) { mutableStateOf(state.profile.logoUri) }

    var showChangePwd by remember { mutableStateOf(false) }
    var showAddStaff by remember { mutableStateOf(false) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            logoUri = it.toString()
            onSaveProfile(state.profile.copy(logoUri = it.toString()))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Business Profile & Settings") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                FleetCard {
                    Text("Business Profile", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!logoUri.isNullOrBlank()) {
                            Image(
                                painter = rememberAsyncImagePainter(Uri.parse(logoUri)),
                                contentDescription = "Business Logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(56.dp).clip(CircleShape)
                            )
                        } else {
                            Surface(Modifier.size(56.dp), shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                                Icon(Icons.Default.Business, contentDescription = null, modifier = Modifier.padding(14.dp), tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        OutlinedButton(onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                            Text("Upload Business Logo")
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(value = businessName, onValueChange = { businessName = it }, label = { Text("Business Name *") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = ownerName, onValueChange = { ownerName = it }, label = { Text("Owner Name") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Business Address") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = gstNumber, onValueChange = { gstNumber = it }, label = { Text("GST Number") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = "${state.profile.currencySymbol} (${state.profile.dateFormat})", onValueChange = {}, readOnly = true, label = { Text("Locale") }, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = footerNote, onValueChange = { footerNote = it }, label = { Text("WhatsApp & Receipt Footer Note") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            onSaveProfile(
                                state.profile.copy(
                                    businessName = businessName,
                                    ownerName = ownerName,
                                    phone = phone,
                                    email = email,
                                    address = address,
                                    gstNumber = gstNumber,
                                    whatsAppFooterNote = footerNote,
                                    logoUri = logoUri
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save Business Profile") }
                }
            }

            item {
                FleetCard {
                    Text("Appearance (Light / Dark Mode)", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemePreference.entries.forEach { pref ->
                            FilterChip(
                                selected = state.settings.themePreference == pref,
                                onClick = { onSetTheme(pref) },
                                label = { Text(pref.label) }
                            )
                        }
                    }
                }
            }

            item {
                FleetCard {
                    Text("Integrations & Backups", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onOpenGmail, modifier = Modifier.weight(1f)) { Text("Gmail Settings") }
                        OutlinedButton(onClick = onOpenBackup, modifier = Modifier.weight(1f)) { Text("Drive Backup") }
                    }
                }
            }

            item {
                FleetCard {
                    Text("Account & Security (${state.currentAccount?.email ?: "-"})", style = MaterialTheme.typography.titleMedium)
                    Text("Role: ${state.currentAccount?.role ?: "OWNER"} • Staff accounts: ${state.accounts.size}", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showChangePwd = true }, modifier = Modifier.weight(1f)) { Text("Change Password") }
                        OutlinedButton(onClick = { showAddStaff = true }, modifier = Modifier.weight(1f)) { Text("+ Staff Account") }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = onLogout,
                        colors = ButtonDefaults.buttonColors(containerColor = sem.danger),
                        modifier = Modifier.fillMaxWidth().testTag("logout_button")
                    ) {
                        Icon(Icons.Default.Logout, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Sign Out")
                    }
                }
            }
        }
    }

    if (showChangePwd) {
        var oldPwd by remember { mutableStateOf("") }
        var newPwd by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showChangePwd = false },
            title = { Text("Change Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = oldPwd, onValueChange = { oldPwd = it }, label = { Text("Current Password") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newPwd, onValueChange = { newPwd = it }, label = { Text("New Password") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = { onChangePassword(oldPwd, newPwd) { showChangePwd = false } }) { Text("Update") }
            },
            dismissButton = { OutlinedButton(onClick = { showChangePwd = false }) { Text("Cancel") } }
        )
    }

    if (showAddStaff) {
        var name by remember { mutableStateOf("") }
        var sEmail by remember { mutableStateOf("") }
        var sPhone by remember { mutableStateOf("") }
        var sPwd by remember { mutableStateOf("") }
        var role by remember { mutableStateOf(UserRole.MANAGER) }
        AlertDialog(
            onDismissRequest = { showAddStaff = false },
            title = { Text("Add Staff Account") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = sEmail, onValueChange = { sEmail = it }, label = { Text("Email *") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = sPhone, onValueChange = { sPhone = it }, label = { Text("Phone") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = sPwd, onValueChange = { sPwd = it }, label = { Text("Password *") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        UserRole.entries.forEach { r ->
                            FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.label) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onAddStaffAccount(state.profile.businessName, name, sEmail, sPhone, sPwd, role)
                    showAddStaff = false
                }) { Text("Create Staff") }
            },
            dismissButton = { OutlinedButton(onClick = { showAddStaff = false }) { Text("Cancel") } }
        )
    }
}
