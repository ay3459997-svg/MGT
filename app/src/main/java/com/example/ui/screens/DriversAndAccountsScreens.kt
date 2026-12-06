package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.domain.*
import com.example.integrations.PdfAndExportManager
import com.example.integrations.SharingAndMapsHelper
import com.example.ui.FleetPulseUiState
import com.example.ui.components.*
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFleetSemanticColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriversScreen(
    state: FleetPulseUiState,
    onBack: () -> Unit,
    onSaveDriver: (DriverEntity) -> Unit,
    onDeleteDriver: (DriverEntity) -> Unit
) {
    val sem = LocalFleetSemanticColors.current
    var search by remember { mutableStateOf("") }
    var editingDriver by remember { mutableStateOf<DriverEntity?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var viewingDriver by remember { mutableStateOf<DriverEntity?>(null) }
    var deletingDriver by remember { mutableStateOf<DriverEntity?>(null) }

    val vehicleMap = remember(state.vehicles) { state.vehicles.associateBy { it.id } }
    val filtered = remember(state.drivers, search) {
        val q = search.trim().lowercase()
        state.drivers.filter {
            q.isBlank() || it.fullName.lowercase().contains(q) ||
                it.mobile.contains(q) || it.licenseNumber.lowercase().contains(q)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Drivers Management") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Default.Badge, contentDescription = null) },
                text = { Text("Add Driver") }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search driver name, mobile, licence...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Outlined.Badge,
                    title = "No Drivers Added",
                    subtitle = "Add drivers to assign trips, track licence expiry, and manage driver payouts.",
                    actionLabel = "Add Driver",
                    onAction = { showAdd = true }
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(filtered, key = { it.id }) { drv ->
                        val drvBookings = state.bookings.filter { it.driverId == drv.id }
                        val totalEarnings = drvBookings.sumOf { state.tripBreakdowns[it.id]?.driverCharges ?: 0.0 }
                        val pending = drvBookings.sumOf { state.tripBreakdowns[it.id]?.driverPending ?: 0.0 }
                        val avail = DriverAvailability.entries.firstOrNull { it.name == drv.availability } ?: DriverAvailability.AVAILABLE
                        val tone = when (avail) {
                            DriverAvailability.AVAILABLE -> BadgeTone.SUCCESS
                            DriverAvailability.ON_TRIP -> BadgeTone.PRIMARY
                            DriverAvailability.ON_LEAVE -> BadgeTone.WARNING
                            DriverAvailability.INACTIVE -> BadgeTone.DANGER
                        }
                        val assignedCar = drv.assignedVehicleId?.let { vehicleMap[it]?.registrationNumber }

                        FleetCard(onClick = { viewingDriver = drv }) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(drv.driverCode, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily), color = MaterialTheme.colorScheme.primary)
                                    Text(drv.fullName, style = MaterialTheme.typography.titleMedium)
                                    Text("${drv.mobile} • DL: ${drv.licenseNumber}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (assignedCar != null) {
                                        Text("Assigned: $assignedCar", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                StatusBadge(avail.label, tone)
                            }
                            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = sem.cardBorder)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Trips: ${drvBookings.size} • Earnings: ${Formatters.formatInr(totalEarnings)}", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "Pending: ${Formatters.formatInr(pending)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = if (pending > 0) sem.warning else sem.success
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    viewingDriver?.let { drv ->
        val fresh = state.drivers.firstOrNull { it.id == drv.id } ?: drv
        val drvBookings = state.bookings.filter { it.driverId == fresh.id }
        AlertDialog(
            onDismissRequest = { viewingDriver = null },
            title = { Text("${fresh.fullName} (${fresh.driverCode})") },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FleetCard(contentPadding = PaddingValues(10.dp)) {
                            Text("Mobile: ${fresh.mobile}", style = MaterialTheme.typography.bodySmall)
                            Text("DL: ${fresh.licenseNumber} (Exp: ${Formatters.formatDate(fresh.licenseExpiryMillis)})", style = MaterialTheme.typography.bodySmall)
                            Text("Pay Type: ${fresh.salaryType} (${Formatters.formatInr(fresh.salaryOrCommissionRate)})", style = MaterialTheme.typography.bodySmall)
                            Text("Joined: ${Formatters.formatDate(fresh.joiningDateMillis)}", style = MaterialTheme.typography.bodySmall)
                            if (fresh.address.isNotBlank()) Text("Address: ${fresh.address}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    item { Text("Trip History (${drvBookings.size})", style = MaterialTheme.typography.titleSmall) }
                    items(drvBookings.take(6)) { b ->
                        FleetCard(contentPadding = PaddingValues(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${b.bookingCode} • ${Formatters.formatDate(b.pickupDateMillis)}", style = MaterialTheme.typography.labelMedium)
                                Text("Charge: ${Formatters.formatInr(b.driverCharges)}", style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily))
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { viewingDriver = null; editingDriver = fresh }, modifier = Modifier.weight(1f)) { Text("Edit") }
                            OutlinedButton(onClick = { viewingDriver = null; deletingDriver = fresh }, modifier = Modifier.weight(1f)) { Text("Delete", color = sem.danger) }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { viewingDriver = null }) { Text("Close") } }
        )
    }

    if (showAdd || editingDriver != null) {
        QuickDriverDialog(
            vehicles = state.vehicles,
            editing = editingDriver,
            onSave = { onSaveDriver(it); showAdd = false; editingDriver = null },
            onDismiss = { showAdd = false; editingDriver = null }
        )
    }

    deletingDriver?.let { d ->
        ConfirmDeleteDialog(
            title = "Delete ${d.fullName}?",
            message = "Remove driver ${d.driverCode}?",
            onConfirm = { onDeleteDriver(d); deletingDriver = null },
            onDismiss = { deletingDriver = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(
    state: FleetPulseUiState,
    initialAddExpense: Boolean = false,
    onBack: () -> Unit,
    onSaveTransaction: (AccountTransactionEntity) -> Unit,
    onDeleteTransaction: (AccountTransactionEntity) -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val sem = LocalFleetSemanticColors.current
    var selectedTab by remember { mutableStateOf(0) } // 0 = Ledger, 1 = Audit Log
    var typeFilter by remember { mutableStateOf<TransactionType?>(null) }
    var search by remember { mutableStateOf("") }
    var showForm by remember { mutableStateOf(initialAddExpense) }
    var formInitialType by remember { mutableStateOf(if (initialAddExpense) TransactionType.EXPENSE else TransactionType.INCOME) }
    var editingTx by remember { mutableStateOf<AccountTransactionEntity?>(null) }
    var deletingTx by remember { mutableStateOf<AccountTransactionEntity?>(null) }

    val filtered = remember(state.transactions, typeFilter, search) {
        val q = search.trim().lowercase()
        state.transactions.filter { tx ->
            val matchType = typeFilter == null || tx.type == typeFilter?.name
            val matchQ = q.isBlank() || tx.description.lowercase().contains(q) ||
                tx.category.lowercase().contains(q) || tx.transactionCode.lowercase().contains(q)
            matchType && matchQ
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Income & Expenses") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                actions = {
                    IconButton(onClick = {
                        val headers = listOf("ID", "Date", "Type", "Category", "Description", "Method", "Amount (INR)")
                        val rows = filtered.map {
                            listOf(
                                it.transactionCode, Formatters.formatDate(it.dateMillis), it.type,
                                it.category, it.description, it.paymentMethod, it.amount.toString()
                            )
                        }
                        val (_, uri) = PdfAndExportManager.exportCsvReport(context, "Transactions", headers, rows)
                        SharingAndMapsHelper.shareFile(context, uri, "text/csv", "Export Transactions CSV")
                        onFeedback("Exported ${rows.size} transactions to CSV")
                    }) {
                        Icon(Icons.Default.FileDownload, contentDescription = "Export CSV")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { formInitialType = TransactionType.EXPENSE; editingTx = null; showForm = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Add Entry") }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Ledger (${state.transactions.size})") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Audit Log (${state.auditLogs.size})") })
            }
            Spacer(Modifier.height(10.dp))

            if (selectedTab == 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiMetricCard(
                        "Total Revenue", Formatters.formatInr(state.dashboardMetrics.totalRevenue),
                        Icons.Default.ArrowUpward, sem.success, sem.successContainer, Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        "Total Expenses", Formatters.formatInr(state.dashboardMetrics.totalExpenses),
                        Icons.Default.ArrowDownward, sem.danger, sem.dangerContainer, Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = search, onValueChange = { search = it },
                    placeholder = { Text("Search description, category, ID...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = typeFilter == null, onClick = { typeFilter = null }, label = { Text("All") })
                    FilterChip(selected = typeFilter == TransactionType.INCOME, onClick = { typeFilter = TransactionType.INCOME }, label = { Text("Income") })
                    FilterChip(selected = typeFilter == TransactionType.EXPENSE, onClick = { typeFilter = TransactionType.EXPENSE }, label = { Text("Expenses") })
                }
                Spacer(Modifier.height(8.dp))

                if (filtered.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Outlined.ReceiptLong,
                        title = "No Ledger Entries",
                        subtitle = "Log fuel, toll, office, insurance, or additional income entries here.",
                        actionLabel = "Add Transaction",
                        onAction = { showForm = true }
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 88.dp)
                    ) {
                        items(filtered, key = { it.id }) { tx ->
                            val isIncome = tx.type == TransactionType.INCOME.name
                            FleetCard(onClick = { editingTx = tx; showForm = true }) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("${tx.transactionCode} • ${tx.category.replace("_", " ")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        Text(tx.description, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${Formatters.formatDate(tx.dateMillis)} • ${tx.paymentMethod}${if (tx.isSharedBusinessExpense) " • Shared Expense" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            "${if (isIncome) "+" else "-"}${Formatters.formatInr(tx.amount)}",
                                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                                            color = if (isIncome) sem.success else sem.danger
                                        )
                                        IconButton(onClick = { deletingTx = tx }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = sem.danger, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 88.dp)) {
                    items(state.auditLogs, key = { it.id }) { log ->
                        FleetCard(contentPadding = PaddingValues(10.dp)) {
                            Text("${log.entityType} • ${log.action}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(log.summary, style = MaterialTheme.typography.bodySmall)
                            Text(Formatters.formatDateTime(log.timestampMillis), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        TransactionFormDialog(
            state = state,
            editing = editingTx,
            defaultType = formInitialType,
            onSave = { onSaveTransaction(it); showForm = false; editingTx = null },
            onDismiss = { showForm = false; editingTx = null }
        )
    }

    deletingTx?.let { tx ->
        ConfirmDeleteDialog(
            title = "Delete ${tx.transactionCode}?",
            message = "Delete '${tx.description}' (${Formatters.formatInr(tx.amount)})? A financial audit entry will be preserved.",
            onConfirm = { onDeleteTransaction(tx); deletingTx = null },
            onDismiss = { deletingTx = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionFormDialog(
    state: FleetPulseUiState,
    editing: AccountTransactionEntity? = null,
    defaultType: TransactionType = TransactionType.EXPENSE,
    onSave: (AccountTransactionEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var type by remember { mutableStateOf(editing?.let { TransactionType.valueOf(it.type) } ?: defaultType) }
    var category by remember { mutableStateOf(editing?.category ?: if (type == TransactionType.INCOME) IncomeCategory.ADDITIONAL_INCOME.name else ExpenseCategory.FUEL.name) }
    var description by remember { mutableStateOf(editing?.description ?: "") }
    var amountStr by remember { mutableStateOf(editing?.amount?.toString() ?: "") }
    var method by remember { mutableStateOf(PaymentMethod.entries.firstOrNull { it.name == editing?.paymentMethod } ?: PaymentMethod.UPI) }
    var dateMillis by remember { mutableStateOf(editing?.dateMillis ?: System.currentTimeMillis()) }
    var bookingId by remember { mutableStateOf(editing?.relatedBookingId) }
    var vehicleId by remember { mutableStateOf(editing?.relatedVehicleId) }
    var isShared by remember { mutableStateOf(editing?.isSharedBusinessExpense ?: false) }
    var notes by remember { mutableStateOf(editing?.notes ?: "") }
    var expCat by remember { mutableStateOf(false) }
    var expMethod by remember { mutableStateOf(false) }
    var expBook by remember { mutableStateOf(false) }
    var expVeh by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing == null) "Record Transaction" else "Edit ${editing.transactionCode}") },
        text = {
            LazyColumn(Modifier.heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = type == TransactionType.INCOME,
                            onClick = { type = TransactionType.INCOME; category = IncomeCategory.ADDITIONAL_INCOME.name },
                            label = { Text("Income") }
                        )
                        FilterChip(
                            selected = type == TransactionType.EXPENSE,
                            onClick = { type = TransactionType.EXPENSE; category = ExpenseCategory.FUEL.name },
                            label = { Text("Expense") }
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    ExposedDropdownMenuBox(expanded = expCat, onExpandedChange = { expCat = !expCat }) {
                        OutlinedTextField(value = category.replace("_", " "), onValueChange = {}, readOnly = true, label = { Text("Category") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expCat) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                        ExposedDropdownMenu(expanded = expCat, onDismissRequest = { expCat = false }) {
                            if (type == TransactionType.INCOME) {
                                IncomeCategory.entries.forEach { c -> DropdownMenuItem(text = { Text(c.label) }, onClick = { category = c.name; expCat = false }) }
                            } else {
                                ExpenseCategory.entries.forEach { c -> DropdownMenuItem(text = { Text(c.label) }, onClick = { category = c.name; expCat = false }) }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = amountStr, onValueChange = { amountStr = it }, label = { Text("Amount ₹ *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        ExposedDropdownMenuBox(expanded = expMethod, onExpandedChange = { expMethod = !expMethod }, modifier = Modifier.weight(1f)) {
                            OutlinedTextField(value = method.label, onValueChange = {}, readOnly = true, label = { Text("Method") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expMethod) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                            ExposedDropdownMenu(expanded = expMethod, onDismissRequest = { expMethod = false }) {
                                PaymentMethod.entries.forEach { m -> DropdownMenuItem(text = { Text(m.label) }, onClick = { method = m; expMethod = false }) }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    DatePickerField("Transaction Date", dateMillis, onDateSelected = { dateMillis = it })
                    Spacer(Modifier.height(6.dp))
                    ExposedDropdownMenuBox(expanded = expBook, onExpandedChange = { expBook = !expBook }) {
                        val bLabel = state.bookings.firstOrNull { it.id == bookingId }?.bookingCode ?: "None (General)"
                        OutlinedTextField(value = bLabel, onValueChange = {}, readOnly = true, label = { Text("Related Booking (Optional)") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expBook) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                        ExposedDropdownMenu(expanded = expBook, onDismissRequest = { expBook = false }) {
                            DropdownMenuItem(text = { Text("None") }, onClick = { bookingId = null; expBook = false })
                            state.bookings.forEach { b -> DropdownMenuItem(text = { Text(b.bookingCode) }, onClick = { bookingId = b.id; vehicleId = b.vehicleId; expBook = false }) }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    ExposedDropdownMenuBox(expanded = expVeh, onExpandedChange = { expVeh = !expVeh }) {
                        val vLabel = state.vehicles.firstOrNull { it.id == vehicleId }?.registrationNumber ?: "None"
                        OutlinedTextField(value = vLabel, onValueChange = {}, readOnly = true, label = { Text("Related Vehicle (Optional)") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expVeh) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                        ExposedDropdownMenu(expanded = expVeh, onDismissRequest = { expVeh = false }) {
                            DropdownMenuItem(text = { Text("None") }, onClick = { vehicleId = null; expVeh = false })
                            state.vehicles.forEach { v -> DropdownMenuItem(text = { Text("${v.carName} (${v.registrationNumber})") }, onClick = { vehicleId = v.id; expVeh = false }) }
                        }
                    }
                    if (type == TransactionType.EXPENSE) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = isShared, onCheckedChange = { isShared = it })
                            Text("Shared Business Expense (separate from trip profit)", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    (editing ?: AccountTransactionEntity(transactionCode = "", type = type.name, category = category, description = description, amount = 0.0)).copy(
                        type = type.name, category = category, description = description,
                        amount = amountStr.toDoubleOrNull() ?: 0.0, paymentMethod = method.name,
                        dateMillis = dateMillis, relatedBookingId = bookingId, relatedVehicleId = vehicleId,
                        isSharedBusinessExpense = isShared, notes = notes
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentsScreen(
    state: FleetPulseUiState,
    initialOpenForm: Boolean = false,
    onBack: () -> Unit,
    onRecordPayment: (PaymentEntity) -> Unit,
    onDeletePayment: (PaymentEntity) -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val sem = LocalFleetSemanticColors.current
    var showForm by remember { mutableStateOf(initialOpenForm) }
    var deletingPay by remember { mutableStateOf<PaymentEntity?>(null) }

    val customerMap = remember(state.customers) { state.customers.associateBy { it.id } }
    val driverMap = remember(state.drivers) { state.drivers.associateBy { it.id } }
    val bookingMap = remember(state.bookings) { state.bookings.associateBy { it.id } }

    val totalReceived = state.payments.filter { it.direction == PaymentDirection.CUSTOMER_IN.name }.sumOf { it.amount }
    val totalDriverPaid = state.payments.filter { it.direction == PaymentDirection.DRIVER_OUT.name }.sumOf { it.amount }
    val totalPending = state.dashboardMetrics.customerPendingPayments
    val totalOutstanding = totalPending + state.dashboardMetrics.driverPendingPayments

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Payments & Receipts") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showForm = true },
                icon = { Icon(Icons.Default.Payments, contentDescription = null) },
                text = { Text("Record Payment") }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiMetricCard("Received", Formatters.formatInr(totalReceived), Icons.Default.CallReceived, sem.success, sem.successContainer, Modifier.weight(1f))
                KpiMetricCard("Cust. Pending", Formatters.formatInr(totalPending), Icons.Default.HourglassTop, sem.warning, sem.warningContainer, Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiMetricCard("Driver Paid", Formatters.formatInr(totalDriverPaid), Icons.Default.Engineering, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer, Modifier.weight(1f))
                KpiMetricCard("Total Outstanding", Formatters.formatInr(totalOutstanding), Icons.Default.AccountBalance, sem.danger, sem.dangerContainer, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))

            if (state.payments.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Outlined.Payments,
                    title = "No Payments Recorded",
                    subtitle = "Record customer advance, partial, remaining payments or driver payouts.",
                    actionLabel = "Record Payment",
                    onAction = { showForm = true }
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(state.payments, key = { it.id }) { pay ->
                        val booking = pay.bookingId?.let { bookingMap[it] }
                        val party = pay.customerId?.let { customerMap[it]?.fullName }
                            ?: pay.driverId?.let { driverMap[it]?.fullName }
                            ?: "General Party"
                        val isOut = pay.direction != PaymentDirection.CUSTOMER_IN.name
                        val remaining = pay.bookingId?.let { state.tripBreakdowns[it]?.remainingCustomerBalance } ?: 0.0

                        FleetCard {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("${pay.paymentCode} • ${pay.paymentType} (${pay.paymentMethod})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    Text(party, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${booking?.bookingCode ?: "General"} • ${Formatters.formatDate(pay.paymentDateMillis)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    "${if (isOut) "-" else "+"}${Formatters.formatInr(pay.amount)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                                    color = if (isOut) sem.danger else sem.success
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = {
                                    val msg = SharingAndMapsHelper.formatPaymentReceiptMessage(state.profile, pay, booking?.bookingCode, party, remaining)
                                    val phone = pay.customerId?.let { customerMap[it]?.mobile } ?: pay.driverId?.let { driverMap[it]?.mobile }
                                    SharingAndMapsHelper.shareTextToWhatsApp(context, phone, msg)
                                    onFeedback("Opened WhatsApp receipt")
                                }) { Text("WhatsApp Receipt") }
                                TextButton(onClick = {
                                    val (_, uri) = PdfAndExportManager.generatePaymentReceiptPdf(context, state.profile, pay, booking?.bookingCode, party, remaining)
                                    SharingAndMapsHelper.shareFile(context, uri, "application/pdf", "Payment Receipt ${pay.paymentCode}")
                                }) { Text("PDF Receipt") }
                                TextButton(onClick = { deletingPay = pay }) { Text("Delete", color = sem.danger) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        var direction by remember { mutableStateOf(PaymentDirection.CUSTOMER_IN) }
        var paymentType by remember { mutableStateOf(PaymentType.ADVANCE) }
        var method by remember { mutableStateOf(PaymentMethod.UPI) }
        var bookingId by remember { mutableStateOf(state.bookings.firstOrNull()?.id) }
        var customerId by remember { mutableStateOf(state.bookings.firstOrNull()?.customerId ?: state.customers.firstOrNull()?.id) }
        var driverId by remember { mutableStateOf(state.drivers.firstOrNull()?.id) }
        var amountStr by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var expBook by remember { mutableStateOf(false) }
        var expType by remember { mutableStateOf(false) }
        var expMethod by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showForm = false },
            title = { Text("Record Payment") },
            text = {
                LazyColumn(Modifier.heightIn(max = 440.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PaymentDirection.entries.forEach { d ->
                                FilterChip(
                                    selected = direction == d,
                                    onClick = {
                                        direction = d
                                        paymentType = when (d) {
                                            PaymentDirection.CUSTOMER_IN -> PaymentType.REMAINING
                                            PaymentDirection.DRIVER_OUT -> PaymentType.DRIVER_PAYOUT
                                            PaymentDirection.REFUND -> PaymentType.REFUND
                                        }
                                    },
                                    label = { Text(d.label) }
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        ExposedDropdownMenuBox(expanded = expBook, onExpandedChange = { expBook = !expBook }) {
                            val bLabel = state.bookings.firstOrNull { it.id == bookingId }?.bookingCode ?: "General (No Booking)"
                            OutlinedTextField(value = bLabel, onValueChange = {}, readOnly = true, label = { Text("Booking") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expBook) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                            ExposedDropdownMenu(expanded = expBook, onDismissRequest = { expBook = false }) {
                                DropdownMenuItem(text = { Text("General") }, onClick = { bookingId = null; expBook = false })
                                state.bookings.forEach { b ->
                                    DropdownMenuItem(text = { Text("${b.bookingCode} (${Formatters.formatInr(b.totalAmount)})") }, onClick = {
                                        bookingId = b.id
                                        customerId = b.customerId
                                        b.driverId?.let { driverId = it }
                                        expBook = false
                                    })
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = amountStr, onValueChange = { amountStr = it }, label = { Text("Amount ₹ *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        ExposedDropdownMenuBox(expanded = expType, onExpandedChange = { expType = !expType }) {
                            OutlinedTextField(value = paymentType.label, onValueChange = {}, readOnly = true, label = { Text("Payment Type") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expType) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                            ExposedDropdownMenu(expanded = expType, onDismissRequest = { expType = false }) {
                                PaymentType.entries.forEach { t -> DropdownMenuItem(text = { Text(t.label) }, onClick = { paymentType = t; expType = false }) }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        ExposedDropdownMenuBox(expanded = expMethod, onExpandedChange = { expMethod = !expMethod }) {
                            OutlinedTextField(value = method.label, onValueChange = {}, readOnly = true, label = { Text("Method") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expMethod) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                            ExposedDropdownMenu(expanded = expMethod, onDismissRequest = { expMethod = false }) {
                                PaymentMethod.entries.forEach { m -> DropdownMenuItem(text = { Text(m.label) }, onClick = { method = m; expMethod = false }) }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Reference / Notes") }, modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onRecordPayment(
                        PaymentEntity(
                            paymentCode = "",
                            bookingId = bookingId,
                            customerId = if (direction != PaymentDirection.DRIVER_OUT) customerId else null,
                            driverId = if (direction == PaymentDirection.DRIVER_OUT) driverId else null,
                            direction = direction.name,
                            paymentType = paymentType.name,
                            amount = amountStr.toDoubleOrNull() ?: 0.0,
                            paymentMethod = method.name,
                            paymentDateMillis = System.currentTimeMillis(),
                            notes = notes
                        )
                    )
                    showForm = false
                }) { Text("Save Payment") }
            },
            dismissButton = { OutlinedButton(onClick = { showForm = false }) { Text("Cancel") } }
        )
    }

    deletingPay?.let { p ->
        ConfirmDeleteDialog(
            title = "Delete ${p.paymentCode}?",
            message = "Delete payment of ${Formatters.formatInr(p.amount)}? This updates pending balances automatically.",
            onConfirm = { onDeletePayment(p); deletingPay = null },
            onDismiss = { deletingPay = null }
        )
    }
}
