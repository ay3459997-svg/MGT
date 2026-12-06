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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.domain.*
import com.example.integrations.SharingAndMapsHelper
import com.example.ui.FleetPulseUiState
import com.example.ui.components.*
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFleetSemanticColors

@Composable
fun BookingsScreen(
    state: FleetPulseUiState,
    selectedBookingForDetail: BookingEntity?,
    onSelectBookingForDetail: (BookingEntity?) -> Unit,
    onCreateNewBooking: () -> Unit,
    onEditBooking: (BookingEntity) -> Unit,
    onUpdateBookingStatus: (Long, BookingStatus, String, Double) -> Unit,
    onDeleteBooking: (BookingEntity) -> Unit,
    onAddTripExpense: (AccountTransactionEntity) -> Unit,
    onRecordPayment: (PaymentEntity) -> Unit,
    onPrintOrShareReceipt: (BookingEntity, String) -> Unit
) {
    val sem = LocalFleetSemanticColors.current
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<BookingStatus?>(null) }
    var vehicleFilterId by remember { mutableStateOf<Long?>(null) }

    val customerMap = remember(state.customers) { state.customers.associateBy { it.id } }
    val vehicleMap = remember(state.vehicles) { state.vehicles.associateBy { it.id } }
    val driverMap = remember(state.drivers) { state.drivers.associateBy { it.id } }

    val filtered = remember(state.bookings, searchQuery, statusFilter, vehicleFilterId, customerMap, vehicleMap, driverMap) {
        val q = searchQuery.trim().lowercase()
        state.bookings.filter { b ->
            val matchesStatus = statusFilter == null || b.status == statusFilter?.name
            val matchesVehicle = vehicleFilterId == null || b.vehicleId == vehicleFilterId
            val cust = customerMap[b.customerId]
            val veh = vehicleMap[b.vehicleId]
            val drv = b.driverId?.let { driverMap[it] }
            val matchesQuery = q.isBlank() ||
                b.bookingCode.lowercase().contains(q) ||
                (cust?.fullName?.lowercase()?.contains(q) == true) ||
                (cust?.mobile?.contains(q) == true) ||
                (veh?.carName?.lowercase()?.contains(q) == true) ||
                (veh?.registrationNumber?.lowercase()?.contains(q) == true) ||
                (drv?.fullName?.lowercase()?.contains(q) == true)
            matchesStatus && matchesVehicle && matchesQuery
        }
    }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateNewBooking,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("New Booking") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_new_booking")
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
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Bookings", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${filtered.size} of ${state.bookings.size} bookings",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search booking ID, customer, vehicle, driver...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("bookings_search")
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { statusFilter = null },
                    label = { Text("All (${state.bookings.size})") }
                )
                BookingStatus.entries.forEach { st ->
                    val count = state.bookings.count { it.status == st.name }
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = if (statusFilter == st) null else st },
                        label = { Text("${st.label} ($count)") }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Outlined.EventNote,
                    title = "No Bookings Found",
                    subtitle = if (state.vehicles.isEmpty() || state.customers.isEmpty())
                        "Add at least one vehicle and customer to create bookings."
                    else "Tap New Booking to schedule a trip and calculate profit.",
                    actionLabel = "New Booking",
                    onAction = onCreateNewBooking
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(filtered, key = { it.id }) { booking ->
                        val customer = customerMap[booking.customerId]
                        val vehicle = vehicleMap[booking.vehicleId]
                        val driver = booking.driverId?.let { driverMap[it] }
                        val breakdown = state.tripBreakdowns[booking.id]
                        val pickupLoc = state.tripLocations.firstOrNull {
                            it.bookingId == booking.id && it.pointType == LocationPointType.PICKUP.name
                        }
                        val dropLoc = state.tripLocations.lastOrNull {
                            it.bookingId == booking.id && it.pointType == LocationPointType.DROP.name
                        }
                        val statusEnum = BookingStatus.entries.firstOrNull { it.name == booking.status } ?: BookingStatus.UPCOMING
                        val tone = when (statusEnum) {
                            BookingStatus.UPCOMING -> BadgeTone.PRIMARY
                            BookingStatus.ACTIVE -> BadgeTone.SUCCESS
                            BookingStatus.COMPLETED -> BadgeTone.INDIGO
                            BookingStatus.CANCELLED -> BadgeTone.DANGER
                        }

                        FleetCard(onClick = { onSelectBookingForDetail(booking) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    booking.bookingCode,
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                StatusBadge(statusEnum.label, tone)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                customer?.fullName ?: "Customer #${booking.customerId}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                "${vehicle?.carName ?: ""} ${vehicle?.model ?: ""} (${vehicle?.registrationNumber ?: "-"}) • Driver: ${driver?.fullName ?: "Unassigned"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "${pickupLoc?.locationName ?: "Pickup"} -> ${dropLoc?.locationName ?: "Drop"}",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${Formatters.formatDate(booking.pickupDateMillis)} ${booking.pickupTime} to ${Formatters.formatDate(booking.dropDateMillis)} ${booking.dropTime}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = sem.cardBorder)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Fare", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        Formatters.formatInr(breakdown?.netBookingRevenue ?: booking.totalAmount),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily)
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Balance", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        Formatters.formatInr(breakdown?.remainingCustomerBalance ?: 0.0),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = if ((breakdown?.remainingCustomerBalance ?: 0.0) > 0) sem.warning else sem.success
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Net Profit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    val netP = breakdown?.netTripProfit ?: 0.0
                                    Text(
                                        Formatters.formatInr(netP),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (netP >= 0) sem.success else sem.danger
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedBookingForDetail?.let { booking ->
        val freshBooking = state.bookings.firstOrNull { it.id == booking.id } ?: booking
        BookingDetailDialog(
            state = state,
            booking = freshBooking,
            onDismiss = { onSelectBookingForDetail(null) },
            onEdit = {
                onSelectBookingForDetail(null)
                onEditBooking(freshBooking)
            },
            onStatusChange = { st, reason, refund ->
                onUpdateBookingStatus(freshBooking.id, st, reason, refund)
            },
            onDelete = {
                onDeleteBooking(freshBooking)
                onSelectBookingForDetail(null)
            },
            onAddExpense = onAddTripExpense,
            onRecordPayment = onRecordPayment,
            onPrintOrShare = { mode -> onPrintOrShareReceipt(freshBooking, mode) }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BookingDetailDialog(
    state: FleetPulseUiState,
    booking: BookingEntity,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onStatusChange: (BookingStatus, String, Double) -> Unit,
    onDelete: () -> Unit,
    onAddExpense: (AccountTransactionEntity) -> Unit,
    onRecordPayment: (PaymentEntity) -> Unit,
    onPrintOrShare: (String) -> Unit
) {
    val context = LocalContext.current
    val sem = LocalFleetSemanticColors.current
    val customer = state.customers.firstOrNull { it.id == booking.customerId }
    val vehicle = state.vehicles.firstOrNull { it.id == booking.vehicleId }
    val driver = booking.driverId?.let { dId -> state.drivers.firstOrNull { it.id == dId } }
    val pickups = state.tripLocations.filter { it.bookingId == booking.id && it.pointType == LocationPointType.PICKUP.name }
    val drops = state.tripLocations.filter { it.bookingId == booking.id && it.pointType == LocationPointType.DROP.name }
    val stops = state.intermediateStops.filter { it.bookingId == booking.id }
    val breakdown = state.tripBreakdowns[booking.id]

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showCancelDialog by remember { mutableStateOf(false) }
    var showAddExpenseDialog by remember { mutableStateOf(false) }
    var showPayDialog by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(booking.bookingCode, style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily))
                val st = BookingStatus.entries.firstOrNull { it.name == booking.status } ?: BookingStatus.UPCOMING
                StatusBadge(
                    st.label,
                    when (st) {
                        BookingStatus.UPCOMING -> BadgeTone.PRIMARY
                        BookingStatus.ACTIVE -> BadgeTone.SUCCESS
                        BookingStatus.COMPLETED -> BadgeTone.INDIGO
                        BookingStatus.CANCELLED -> BadgeTone.DANGER
                    }
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 500.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    FleetCard(contentPadding = PaddingValues(10.dp)) {
                        Text("Customer: ${customer?.fullName ?: "-"} (${customer?.mobile ?: "-"})", style = MaterialTheme.typography.titleSmall)
                        Text("Vehicle: ${vehicle?.carName ?: ""} ${vehicle?.model ?: ""} • ${vehicle?.registrationNumber ?: "-"}", style = MaterialTheme.typography.bodySmall)
                        Text("Driver: ${driver?.fullName ?: "Not Assigned"} (${driver?.mobile ?: "-"})", style = MaterialTheme.typography.bodySmall)
                        Text("Schedule: ${Formatters.formatDate(booking.pickupDateMillis)} ${booking.pickupTime} -> ${Formatters.formatDate(booking.dropDateMillis)} ${booking.dropTime} (${booking.numDays}d, ${booking.totalKm} km)", style = MaterialTheme.typography.bodySmall)
                    }
                }

                // Route Display + Open in Google Maps
                item {
                    FleetCard(contentPadding = PaddingValues(10.dp)) {
                        Text("Route: Pickup -> Intermediate Stops -> Drop", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        pickups.forEachIndexed { idx, p ->
                            Text("Pickup ${idx + 1}: ${p.locationName} (${p.fullAddress})", style = MaterialTheme.typography.bodySmall)
                        }
                        stops.forEachIndexed { idx, s ->
                            Text("Stop ${idx + 1}: ${s.stopName} (${s.fullAddress})", style = MaterialTheme.typography.bodySmall, color = sem.warning)
                        }
                        drops.forEachIndexed { idx, d ->
                            Text("Drop ${idx + 1}: ${d.locationName} (${d.fullAddress})", style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = {
                                val pAddr = pickups.firstOrNull()?.fullAddress ?: ""
                                val dAddr = drops.lastOrNull()?.fullAddress ?: ""
                                SharingAndMapsHelper.openRouteInGoogleMaps(context, pAddr, stops.map { it.fullAddress }, dAddr)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open Route in Google Maps")
                        }
                    }
                }

                // Automatic Trip-Wise Profit Calculator Card
                if (breakdown != null) {
                    item {
                        FleetCard(contentPadding = PaddingValues(12.dp)) {
                            Text("Automatic Trip-Wise Profit Calculator", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(6.dp))
                            ProfitLine("Booking Amount", breakdown.grossBookingAmount)
                            if (breakdown.discountAmount > 0) ProfitLine("Discount", -breakdown.discountAmount)
                            ProfitLine("Net Revenue", breakdown.netBookingRevenue, bold = true)
                            ProfitLine("Advance Paid", breakdown.advancePaid)
                            ProfitLine("Total Customer Received", breakdown.totalCustomerReceived)
                            ProfitLine("Remaining Customer Balance", breakdown.remainingCustomerBalance)
                            HorizontalDivider(Modifier.padding(vertical = 6.dp), color = sem.cardBorder)
                            ProfitLine("Driver Charges", breakdown.driverCharges)
                            ProfitLine("Fuel Expenses", breakdown.fuelExpenses)
                            ProfitLine("Toll Expenses", breakdown.tollExpenses)
                            ProfitLine("Parking Expenses", breakdown.parkingExpenses)
                            ProfitLine("Food / Allowance", breakdown.foodAllowanceExpenses)
                            ProfitLine("Maintenance", breakdown.maintenanceExpenses)
                            ProfitLine("Other Trip Expenses", breakdown.otherTripExpenses)
                            ProfitLine("Commission", breakdown.commissionEarned)
                            HorizontalDivider(Modifier.padding(vertical = 6.dp), color = sem.cardBorder)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Net Trip Profit", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    Formatters.formatInr(breakdown.netTripProfit, true),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (breakdown.netTripProfit >= 0) sem.success else sem.danger
                                )
                            }
                        }
                    }
                }

                // Workflow Actions (Start Trip, Complete Trip, Cancel, Add Expense, Record Payment)
                item {
                    Text("Trip Operations", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (booking.status == BookingStatus.UPCOMING.name) {
                            Button(
                                onClick = { onStatusChange(BookingStatus.ACTIVE, "", 0.0) },
                                modifier = Modifier.weight(1f)
                            ) { Text("Start Trip") }
                        }
                        if (booking.status == BookingStatus.ACTIVE.name || booking.status == BookingStatus.UPCOMING.name) {
                            Button(
                                onClick = { onStatusChange(BookingStatus.COMPLETED, "", 0.0) },
                                colors = ButtonDefaults.buttonColors(containerColor = sem.success),
                                modifier = Modifier.weight(1f)
                            ) { Text("Complete") }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { showAddExpenseDialog = true }, modifier = Modifier.weight(1f)) {
                            Text("+ Trip Expense")
                        }
                        OutlinedButton(onClick = { showPayDialog = true }, modifier = Modifier.weight(1f)) {
                            Text("+ Payment")
                        }
                    }
                }

                // Receipts & Sharing
                item {
                    Text("Receipt & Sharing", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { onPrintOrShare("WHATSAPP_TEXT") }, modifier = Modifier.weight(1f)) {
                            Text("WhatsApp Msg")
                        }
                        OutlinedButton(onClick = { onPrintOrShare("WHATSAPP_PDF") }, modifier = Modifier.weight(1f)) {
                            Text("WhatsApp PDF")
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { onPrintOrShare("GMAIL_PDF") }, modifier = Modifier.weight(1f)) {
                            Text("Send Gmail PDF")
                        }
                        OutlinedButton(onClick = { onPrintOrShare("PRINT") }, modifier = Modifier.weight(1f)) {
                            Text("Print Receipt")
                        }
                    }
                }

                // Edit / Cancel / Delete
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit")
                        }
                        if (booking.status != BookingStatus.CANCELLED.name) {
                            OutlinedButton(
                                onClick = { showCancelDialog = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Cancel Trip", color = sem.warning)
                            }
                        }
                        OutlinedButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = sem.danger, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete", color = sem.danger)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )

    if (showDeleteConfirm) {
        ConfirmDeleteDialog(
            title = "Delete Booking ${booking.bookingCode}?",
            message = "This will permanently remove the booking record and update vehicle availability. Audit history will be preserved.",
            onConfirm = { showDeleteConfirm = false; onDelete() },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    if (showCancelDialog) {
        var reason by remember { mutableStateOf("") }
        var refundStr by remember { mutableStateOf("0") }
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            title = { Text("Cancel ${booking.bookingCode}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Cancellation Reason") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = refundStr, onValueChange = { refundStr = it },
                        label = { Text("Refund Amount ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = sem.danger),
                    onClick = {
                        onStatusChange(BookingStatus.CANCELLED, reason, refundStr.toDoubleOrNull() ?: 0.0)
                        showCancelDialog = false
                    }
                ) { Text("Confirm Cancel") }
            },
            dismissButton = { OutlinedButton(onClick = { showCancelDialog = false }) { Text("Back") } }
        )
    }

    if (showAddExpenseDialog) {
        var cat by remember { mutableStateOf(ExpenseCategory.FUEL) }
        var desc by remember { mutableStateOf("") }
        var amtStr by remember { mutableStateOf("") }
        var method by remember { mutableStateOf(PaymentMethod.CASH) }
        var expCat by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddExpenseDialog = false },
            title = { Text("Add Trip Expense") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExposedDropdownMenuBox(expanded = expCat, onExpandedChange = { expCat = !expCat }) {
                        OutlinedTextField(value = cat.label, onValueChange = {}, readOnly = true, label = { Text("Category") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expCat) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                        ExposedDropdownMenu(expanded = expCat, onDismissRequest = { expCat = false }) {
                            listOf(
                                ExpenseCategory.FUEL, ExpenseCategory.TOLL, ExpenseCategory.PARKING,
                                ExpenseCategory.FOOD_ALLOWANCE, ExpenseCategory.MAINTENANCE,
                                ExpenseCategory.DRIVER_PAYMENTS, ExpenseCategory.OTHER_EXPENSES
                            ).forEach { c ->
                                DropdownMenuItem(text = { Text(c.label) }, onClick = { cat = c; expCat = false })
                            }
                        }
                    }
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description *") }, placeholder = { Text("e.g., Diesel refill / FASTag") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = amtStr, onValueChange = { amtStr = it }, label = { Text("Amount ₹ *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = amtStr.toDoubleOrNull() ?: 0.0
                        onAddExpense(
                            AccountTransactionEntity(
                                transactionCode = "",
                                type = TransactionType.EXPENSE.name,
                                category = cat.name,
                                description = desc.ifBlank { cat.label },
                                amount = amt,
                                paymentMethod = method.name,
                                dateMillis = System.currentTimeMillis(),
                                relatedBookingId = booking.id,
                                relatedVehicleId = booking.vehicleId,
                                relatedDriverId = booking.driverId,
                                isSharedBusinessExpense = false
                            )
                        )
                        showAddExpenseDialog = false
                    }
                ) { Text("Save Expense") }
            },
            dismissButton = { OutlinedButton(onClick = { showAddExpenseDialog = false }) { Text("Cancel") } }
        )
    }

    if (showPayDialog) {
        var amtStr by remember { mutableStateOf((breakdown?.remainingCustomerBalance ?: 0.0).takeIf { it > 0 }?.toString() ?: "") }
        var payType by remember { mutableStateOf(PaymentType.REMAINING) }
        var method by remember { mutableStateOf(PaymentMethod.UPI) }
        var direction by remember { mutableStateOf(PaymentDirection.CUSTOMER_IN) }
        var expType by remember { mutableStateOf(false) }
        var expMethod by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showPayDialog = false },
            title = { Text("Record Booking Payment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = direction == PaymentDirection.CUSTOMER_IN, onClick = { direction = PaymentDirection.CUSTOMER_IN; payType = PaymentType.REMAINING }, label = { Text("Customer In") })
                        if (booking.driverId != null) {
                            FilterChip(selected = direction == PaymentDirection.DRIVER_OUT, onClick = { direction = PaymentDirection.DRIVER_OUT; payType = PaymentType.DRIVER_PAYOUT }, label = { Text("Pay Driver") })
                        }
                    }
                    OutlinedTextField(value = amtStr, onValueChange = { amtStr = it }, label = { Text("Amount ₹ *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                    ExposedDropdownMenuBox(expanded = expType, onExpandedChange = { expType = !expType }) {
                        OutlinedTextField(value = payType.label, onValueChange = {}, readOnly = true, label = { Text("Payment Type") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expType) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                        ExposedDropdownMenu(expanded = expType, onDismissRequest = { expType = false }) {
                            PaymentType.entries.forEach { pt -> DropdownMenuItem(text = { Text(pt.label) }, onClick = { payType = pt; expType = false }) }
                        }
                    }
                    ExposedDropdownMenuBox(expanded = expMethod, onExpandedChange = { expMethod = !expMethod }) {
                        OutlinedTextField(value = method.label, onValueChange = {}, readOnly = true, label = { Text("Method") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expMethod) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                        ExposedDropdownMenu(expanded = expMethod, onDismissRequest = { expMethod = false }) {
                            PaymentMethod.entries.forEach { pm -> DropdownMenuItem(text = { Text(pm.label) }, onClick = { method = pm; expMethod = false }) }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRecordPayment(
                            PaymentEntity(
                                paymentCode = "",
                                bookingId = booking.id,
                                customerId = if (direction == PaymentDirection.CUSTOMER_IN) booking.customerId else null,
                                driverId = if (direction == PaymentDirection.DRIVER_OUT) booking.driverId else null,
                                direction = direction.name,
                                paymentType = payType.name,
                                amount = amtStr.toDoubleOrNull() ?: 0.0,
                                paymentMethod = method.name,
                                paymentDateMillis = System.currentTimeMillis()
                            )
                        )
                        showPayDialog = false
                    }
                ) { Text("Record") }
            },
            dismissButton = { OutlinedButton(onClick = { showPayDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ProfitLine(label: String, value: Double, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 1.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            Formatters.formatInr(value, true),
            style = (if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall)
                .copy(fontFamily = JetBrainsMonoFontFamily)
        )
    }
}
