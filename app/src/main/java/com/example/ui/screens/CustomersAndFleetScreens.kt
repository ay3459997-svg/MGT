package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.domain.*
import com.example.ui.FleetPulseUiState
import com.example.ui.components.*
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFleetSemanticColors

@Composable
fun CustomersScreen(
    state: FleetPulseUiState,
    onAddCustomer: () -> Unit,
    onSaveCustomer: (CustomerEntity) -> Unit,
    onDeleteCustomer: (CustomerEntity) -> Unit
) {
    val sem = LocalFleetSemanticColors.current
    var search by remember { mutableStateOf("") }
    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var viewingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var deletingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }

    val filtered = remember(state.customers, search) {
        val q = search.trim().lowercase()
        state.customers.filter {
            q.isBlank() || it.fullName.lowercase().contains(q) ||
                it.mobile.contains(q) || it.customerCode.lowercase().contains(q)
        }
    }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddCustomer,
                icon = { Icon(Icons.Default.PersonAdd, contentDescription = null) },
                text = { Text("Add Customer") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_add_customer")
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
            Text("Customers", style = MaterialTheme.typography.headlineMedium)
            Text(
                "${state.customers.size} registered customers",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search by name, mobile, or ID...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Outlined.People,
                    title = "No Customers Yet",
                    subtitle = "Add customers to track bookings, receipts, and pending balances.",
                    actionLabel = "Add Customer",
                    onAction = onAddCustomer
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(filtered, key = { it.id }) { cust ->
                        val custBookings = state.bookings.filter { it.customerId == cust.id }
                        val custBreakdowns = custBookings.mapNotNull { state.tripBreakdowns[it.id] }
                        val totalPaid = custBreakdowns.sumOf { it.totalCustomerReceived }
                        val pending = custBreakdowns.sumOf { it.remainingCustomerBalance }

                        FleetCard(onClick = { viewingCustomer = cust }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        cust.customerCode,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(cust.fullName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${cust.mobile}${if (cust.city.isNotBlank()) " • ${cust.city}" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusBadge("${custBookings.size} trips", BadgeTone.PRIMARY)
                            }
                            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = sem.cardBorder)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Paid", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(Formatters.formatInr(totalPaid), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily), color = sem.success)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Pending Balance", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        Formatters.formatInr(pending),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = if (pending > 0) sem.warning else sem.success
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    viewingCustomer?.let { cust ->
        val fresh = state.customers.firstOrNull { it.id == cust.id } ?: cust
        val custBookings = state.bookings.filter { it.customerId == fresh.id }
        val custPayments = state.payments.filter { it.customerId == fresh.id }
        val revenue = custBookings.filter { it.status != BookingStatus.CANCELLED.name }
            .sumOf { state.tripBreakdowns[it.id]?.netBookingRevenue ?: 0.0 }
        val paid = custBookings.sumOf { state.tripBreakdowns[it.id]?.totalCustomerReceived ?: 0.0 }
        val pending = custBookings.sumOf { state.tripBreakdowns[it.id]?.remainingCustomerBalance ?: 0.0 }

        AlertDialog(
            onDismissRequest = { viewingCustomer = null },
            title = { Text("${fresh.fullName} (${fresh.customerCode})") },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 460.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FleetCard(contentPadding = PaddingValues(10.dp)) {
                            Text("Mobile: ${fresh.mobile}", style = MaterialTheme.typography.bodySmall)
                            if (fresh.altMobile.isNotBlank()) Text("Alt Mobile: ${fresh.altMobile}", style = MaterialTheme.typography.bodySmall)
                            if (fresh.email.isNotBlank()) Text("Email: ${fresh.email}", style = MaterialTheme.typography.bodySmall)
                            if (fresh.address.isNotBlank()) Text("Address: ${fresh.address}, ${fresh.city} ${fresh.pinCode}", style = MaterialTheme.typography.bodySmall)
                            if (fresh.notes.isNotBlank()) Text("Notes: ${fresh.notes}", style = MaterialTheme.typography.bodySmall)
                            HorizontalDivider(Modifier.padding(vertical = 6.dp))
                            Text("Customer Revenue: ${Formatters.formatInr(revenue)}", style = MaterialTheme.typography.titleSmall)
                            Text("Total Paid: ${Formatters.formatInr(paid)}  |  Pending: ${Formatters.formatInr(pending)}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    item { Text("Booking History (${custBookings.size})", style = MaterialTheme.typography.titleSmall) }
                    items(custBookings) { b ->
                        FleetCard(contentPadding = PaddingValues(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${b.bookingCode} (${Formatters.formatDate(b.pickupDateMillis)})", style = MaterialTheme.typography.labelMedium)
                                Text(Formatters.formatInr(b.totalAmount), style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily))
                            }
                            Text("Status: ${b.status}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    item { Text("Payment History (${custPayments.size})", style = MaterialTheme.typography.titleSmall) }
                    items(custPayments) { p ->
                        FleetCard(contentPadding = PaddingValues(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${p.paymentCode} (${p.paymentMethod})", style = MaterialTheme.typography.labelMedium)
                                Text(Formatters.formatInr(p.amount), style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily))
                            }
                            Text("Date: ${Formatters.formatDate(p.paymentDateMillis)}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { viewingCustomer = null; editingCustomer = fresh },
                                modifier = Modifier.weight(1f)
                            ) { Text("Edit") }
                            OutlinedButton(
                                onClick = { viewingCustomer = null; deletingCustomer = fresh },
                                modifier = Modifier.weight(1f)
                            ) { Text("Delete", color = sem.danger) }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { viewingCustomer = null }) { Text("Close") } }
        )
    }

    editingCustomer?.let { cust ->
        QuickCustomerDialog(
            editing = cust,
            onSave = { onSaveCustomer(it); editingCustomer = null },
            onDismiss = { editingCustomer = null }
        )
    }

    deletingCustomer?.let { cust ->
        ConfirmDeleteDialog(
            title = "Delete ${cust.fullName}?",
            message = "Delete customer ${cust.customerCode}? Customers with existing bookings cannot be deleted.",
            onConfirm = { onDeleteCustomer(cust); deletingCustomer = null },
            onDismiss = { deletingCustomer = null }
        )
    }
}

@Composable
fun FleetScreen(
    state: FleetPulseUiState,
    onAddVehicle: () -> Unit,
    onSaveVehicle: (VehicleEntity) -> Unit,
    onDeleteVehicle: (VehicleEntity) -> Unit,
    onAddVehicleDoc: (VehicleDocumentEntity) -> Unit,
    onDeleteVehicleDoc: (VehicleDocumentEntity) -> Unit,
    onAddMaintenance: (VehicleMaintenanceEntity, Boolean) -> Unit
) {
    val sem = LocalFleetSemanticColors.current
    var search by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf<VehicleCategory?>(null) }
    var statusFilter by remember { mutableStateOf<VehicleStatus?>(null) }
    var viewingVehicle by remember { mutableStateOf<VehicleEntity?>(null) }
    var editingVehicle by remember { mutableStateOf<VehicleEntity?>(null) }
    var deletingVehicle by remember { mutableStateOf<VehicleEntity?>(null) }

    val filtered = remember(state.vehicles, search, categoryFilter, statusFilter) {
        val q = search.trim().lowercase()
        state.vehicles.filter { v ->
            val matchQ = q.isBlank() || v.registrationNumber.lowercase().contains(q) ||
                v.carName.lowercase().contains(q) || v.model.lowercase().contains(q) ||
                v.vehicleCode.lowercase().contains(q)
            val matchCat = categoryFilter == null || v.category == categoryFilter?.name
            val matchStatus = statusFilter == null || v.status == statusFilter?.name
            matchQ && matchCat && matchStatus
        }
    }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddVehicle,
                icon = { Icon(Icons.Default.DirectionsCar, contentDescription = null) },
                text = { Text("Add Vehicle") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_add_vehicle")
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
            Text("Fleet Management", style = MaterialTheme.typography.headlineMedium)
            Text(
                "${state.vehicles.size} vehicles • ${state.vehicles.count { it.status == VehicleStatus.AVAILABLE.name }} available",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search registration no., car name, model...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(selected = statusFilter == null, onClick = { statusFilter = null }, label = { Text("All Status") })
                VehicleStatus.entries.forEach { st ->
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = if (statusFilter == st) null else st },
                        label = { Text(st.label) }
                    )
                }
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(selected = categoryFilter == null, onClick = { categoryFilter = null }, label = { Text("All Categories") })
                VehicleCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = categoryFilter == cat,
                        onClick = { categoryFilter = if (categoryFilter == cat) null else cat },
                        label = { Text(cat.label) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Outlined.DirectionsCar,
                    title = "No Vehicles Found",
                    subtitle = "Add cars, SUVs, travellers, or luxury sedans to your fleet (supports 1 to 100+ vehicles).",
                    actionLabel = "Add Vehicle",
                    onAction = onAddVehicle
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(filtered, key = { it.id }) { vehicle ->
                        val st = VehicleStatus.entries.firstOrNull { it.name == vehicle.status } ?: VehicleStatus.AVAILABLE
                        val tone = when (st) {
                            VehicleStatus.AVAILABLE -> BadgeTone.SUCCESS
                            VehicleStatus.BOOKED -> BadgeTone.PRIMARY
                            VehicleStatus.ON_TRIP -> BadgeTone.INDIGO
                            VehicleStatus.MAINTENANCE -> BadgeTone.WARNING
                            VehicleStatus.INACTIVE -> BadgeTone.DANGER
                        }
                        val vBookings = state.bookings.filter { it.vehicleId == vehicle.id }
                        val vIncome = vBookings.filter { it.status != BookingStatus.CANCELLED.name }
                            .sumOf { state.tripBreakdowns[it.id]?.netBookingRevenue ?: 0.0 }
                        val vProfit = vBookings.sumOf { state.tripBreakdowns[it.id]?.netTripProfit ?: 0.0 }

                        FleetCard(onClick = { viewingVehicle = vehicle }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        vehicle.registrationNumber,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text("${vehicle.carName} ${vehicle.model}", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${vehicle.category} • ${vehicle.fuelType} • ${vehicle.seatingCapacity} Seats",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusBadge(st.label, tone)
                            }
                            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = sem.cardBorder)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("Per Day / KM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        "${Formatters.formatInr(vehicle.perDayPrice)} • ${Formatters.formatInr(vehicle.perKmRate)}/km",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily)
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Rev / Profit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        "${Formatters.formatInr(vIncome)} / ${Formatters.formatInr(vProfit)}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = if (vProfit >= 0) sem.success else sem.danger
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    viewingVehicle?.let { veh ->
        val fresh = state.vehicles.firstOrNull { it.id == veh.id } ?: veh
        VehicleDetailDialog(
            state = state,
            vehicle = fresh,
            onDismiss = { viewingVehicle = null },
            onEdit = { viewingVehicle = null; editingVehicle = fresh },
            onDelete = { viewingVehicle = null; deletingVehicle = fresh },
            onAddDoc = onAddVehicleDoc,
            onDeleteDoc = onDeleteVehicleDoc,
            onAddMaintenance = onAddMaintenance
        )
    }

    editingVehicle?.let { veh ->
        VehicleFormDialog(
            editing = veh,
            onSave = { onSaveVehicle(it); editingVehicle = null },
            onDismiss = { editingVehicle = null }
        )
    }

    deletingVehicle?.let { veh ->
        ConfirmDeleteDialog(
            title = "Delete ${veh.registrationNumber}?",
            message = "Delete ${veh.carName} (${veh.registrationNumber})? Vehicles with booking history cannot be deleted.",
            onConfirm = { onDeleteVehicle(veh); deletingVehicle = null },
            onDismiss = { deletingVehicle = null }
        )
    }
}

@Composable
private fun VehicleDetailDialog(
    state: FleetPulseUiState,
    vehicle: VehicleEntity,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAddDoc: (VehicleDocumentEntity) -> Unit,
    onDeleteDoc: (VehicleDocumentEntity) -> Unit,
    onAddMaintenance: (VehicleMaintenanceEntity, Boolean) -> Unit
) {
    val sem = LocalFleetSemanticColors.current
    val vBookings = state.bookings.filter { it.vehicleId == vehicle.id }
    val vDocs = state.vehicleDocuments.filter { it.vehicleId == vehicle.id }
    val vMaint = state.maintenanceRecords.filter { it.vehicleId == vehicle.id }
    val vIncome = vBookings.filter { it.status != BookingStatus.CANCELLED.name }
        .sumOf { state.tripBreakdowns[it.id]?.netBookingRevenue ?: 0.0 }
    val vMaintCost = vMaint.sumOf { it.cost }
    val vTripProfit = vBookings.sumOf { state.tripBreakdowns[it.id]?.netTripProfit ?: 0.0 }

    var showMaintDialog by remember { mutableStateOf(false) }
    var docTitle by remember { mutableStateOf("RC / Insurance Copy") }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            onAddDoc(
                VehicleDocumentEntity(
                    vehicleId = vehicle.id,
                    docType = "IMAGE",
                    title = docTitle.ifBlank { "Vehicle Photo/Doc" },
                    fileUri = it.toString()
                )
            )
        }
    }
    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            onAddDoc(
                VehicleDocumentEntity(
                    vehicleId = vehicle.id,
                    docType = "DOCUMENT",
                    title = docTitle.ifBlank { "Vehicle PDF/Doc" },
                    fileUri = it.toString()
                )
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${vehicle.carName} (${vehicle.registrationNumber})") },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FleetCard(contentPadding = PaddingValues(10.dp)) {
                        Text("ID: ${vehicle.vehicleCode} • ${vehicle.model} (${vehicle.category})", style = MaterialTheme.typography.bodySmall)
                        Text("Fuel: ${vehicle.fuelType} • Seats: ${vehicle.seatingCapacity} • ${vehicle.ownershipType}", style = MaterialTheme.typography.bodySmall)
                        Text("Insurance Expiry: ${Formatters.formatDate(vehicle.insuranceExpiryMillis)}", style = MaterialTheme.typography.bodySmall)
                        Text("Fitness Expiry: ${Formatters.formatDate(vehicle.fitnessExpiryMillis)}", style = MaterialTheme.typography.bodySmall)
                        Text("Permit Expiry: ${Formatters.formatDate(vehicle.permitExpiryMillis)}", style = MaterialTheme.typography.bodySmall)
                        HorizontalDivider(Modifier.padding(vertical = 6.dp))
                        Text("Total Revenue: ${Formatters.formatInr(vIncome)} | Trip Profit: ${Formatters.formatInr(vTripProfit)}", style = MaterialTheme.typography.titleSmall)
                        Text("Maintenance Spend: ${Formatters.formatInr(vMaintCost)}", style = MaterialTheme.typography.bodySmall, color = sem.danger)
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Maintenance History (${vMaint.size})", style = MaterialTheme.typography.titleSmall)
                        TextButton(onClick = { showMaintDialog = true }) { Text("+ Log Service") }
                    }
                }
                items(vMaint) { m ->
                    FleetCard(contentPadding = PaddingValues(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(m.description, style = MaterialTheme.typography.labelMedium)
                            Text(Formatters.formatInr(m.cost), style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily))
                        }
                        Text("${Formatters.formatDate(m.serviceDateMillis)} • ${m.odometerKm} km", style = MaterialTheme.typography.labelSmall)
                    }
                }
                item {
                    Text("Documents (${vDocs.size})", style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(value = docTitle, onValueChange = { docTitle = it }, label = { Text("Document Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Pick Photo") }
                        OutlinedButton(
                            onClick = { docPicker.launch(arrayOf("application/pdf", "image/*")) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Pick PDF/File") }
                    }
                }
                items(vDocs) { d ->
                    FleetCard(contentPadding = PaddingValues(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(d.title, style = MaterialTheme.typography.labelMedium)
                                Text(d.docType, style = MaterialTheme.typography.labelSmall)
                            }
                            IconButton(onClick = { onDeleteDoc(d) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete document", tint = sem.danger)
                            }
                        }
                    }
                }
                item { Text("Booking History (${vBookings.size})", style = MaterialTheme.typography.titleSmall) }
                items(vBookings.take(5)) { b ->
                    FleetCard(contentPadding = PaddingValues(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${b.bookingCode} • ${Formatters.formatDate(b.pickupDateMillis)}", style = MaterialTheme.typography.labelMedium)
                            Text(b.status, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f)) { Text("Edit Vehicle") }
                        OutlinedButton(onClick = onDelete, modifier = Modifier.weight(1f)) { Text("Delete", color = sem.danger) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )

    if (showMaintDialog) {
        var desc by remember { mutableStateOf("") }
        var costStr by remember { mutableStateOf("") }
        var odoStr by remember { mutableStateOf("") }
        var workshop by remember { mutableStateOf("") }
        var logExpense by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showMaintDialog = false },
            title = { Text("Log Vehicle Maintenance") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Service Description *") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = costStr, onValueChange = { costStr = it }, label = { Text("Cost ₹ *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = odoStr, onValueChange = { odoStr = it }, label = { Text("Odometer KM") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = workshop, onValueChange = { workshop = it }, label = { Text("Workshop Name") }, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = logExpense, onCheckedChange = { logExpense = it })
                        Text("Also record in Accounts Expenses", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddMaintenance(
                            VehicleMaintenanceEntity(
                                vehicleId = vehicle.id,
                                serviceDateMillis = System.currentTimeMillis(),
                                description = desc,
                                cost = costStr.toDoubleOrNull() ?: 0.0,
                                odometerKm = odoStr.toIntOrNull() ?: 0,
                                workshopName = workshop
                            ),
                            logExpense
                        )
                        showMaintDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = { OutlinedButton(onClick = { showMaintDialog = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VehicleFormDialog(
    editing: VehicleEntity? = null,
    onSave: (VehicleEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var carName by remember { mutableStateOf(editing?.carName ?: "") }
    var model by remember { mutableStateOf(editing?.model ?: "") }
    var regNo by remember { mutableStateOf(editing?.registrationNumber ?: "") }
    var category by remember { mutableStateOf(VehicleCategory.entries.firstOrNull { it.name == editing?.category } ?: VehicleCategory.SEDAN) }
    var fuelType by remember { mutableStateOf(FuelType.entries.firstOrNull { it.name == editing?.fuelType } ?: FuelType.DIESEL) }
    var seatsStr by remember { mutableStateOf((editing?.seatingCapacity ?: 4).toString()) }
    var ownership by remember { mutableStateOf(OwnershipType.entries.firstOrNull { it.name == editing?.ownershipType } ?: OwnershipType.OWNED) }
    var status by remember { mutableStateOf(VehicleStatus.entries.firstOrNull { it.name == editing?.status } ?: VehicleStatus.AVAILABLE) }
    var perDayStr by remember { mutableStateOf(editing?.perDayPrice?.takeIf { it > 0 }?.toString() ?: "") }
    var perKmStr by remember { mutableStateOf(editing?.perKmRate?.takeIf { it > 0 }?.toString() ?: "") }
    var fixedRateStr by remember { mutableStateOf(editing?.fixedTripRate?.takeIf { it > 0 }?.toString() ?: "") }
    var insExpiry by remember { mutableStateOf(editing?.insuranceExpiryMillis) }
    var fitExpiry by remember { mutableStateOf(editing?.fitnessExpiryMillis) }
    var permExpiry by remember { mutableStateOf(editing?.permitExpiryMillis) }
    var notes by remember { mutableStateOf(editing?.notes ?: "") }

    var expCat by remember { mutableStateOf(false) }
    var expFuel by remember { mutableStateOf(false) }
    var expStatus by remember { mutableStateOf(false) }
    var expOwner by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing == null) "Add Vehicle" else "Edit ${editing.registrationNumber}") },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 490.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    OutlinedTextField(value = carName, onValueChange = { carName = it }, label = { Text("Car Name * (e.g. Innova Crysta)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Model / Year") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = regNo, onValueChange = { regNo = it }, label = { Text("Reg. No. *") }, placeholder = { Text("MH01AB1234") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExposedDropdownMenuBox(expanded = expCat, onExpandedChange = { expCat = !expCat }, modifier = Modifier.weight(1f)) {
                            OutlinedTextField(value = category.label, onValueChange = {}, readOnly = true, label = { Text("Category") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expCat) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                            ExposedDropdownMenu(expanded = expCat, onDismissRequest = { expCat = false }) {
                                VehicleCategory.entries.forEach { c -> DropdownMenuItem(text = { Text(c.label) }, onClick = { category = c; expCat = false }) }
                            }
                        }
                        ExposedDropdownMenuBox(expanded = expFuel, onExpandedChange = { expFuel = !expFuel }, modifier = Modifier.weight(1f)) {
                            OutlinedTextField(value = fuelType.label, onValueChange = {}, readOnly = true, label = { Text("Fuel") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expFuel) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                            ExposedDropdownMenu(expanded = expFuel, onDismissRequest = { expFuel = false }) {
                                FuelType.entries.forEach { f -> DropdownMenuItem(text = { Text(f.label) }, onClick = { fuelType = f; expFuel = false }) }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = seatsStr, onValueChange = { seatsStr = it }, label = { Text("Seats") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.6f))
                        ExposedDropdownMenuBox(expanded = expOwner, onExpandedChange = { expOwner = !expOwner }, modifier = Modifier.weight(1f)) {
                            OutlinedTextField(value = ownership.label, onValueChange = {}, readOnly = true, label = { Text("Ownership") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expOwner) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                            ExposedDropdownMenu(expanded = expOwner, onDismissRequest = { expOwner = false }) {
                                OwnershipType.entries.forEach { o -> DropdownMenuItem(text = { Text(o.label) }, onClick = { ownership = o; expOwner = false }) }
                            }
                        }
                        ExposedDropdownMenuBox(expanded = expStatus, onExpandedChange = { expStatus = !expStatus }, modifier = Modifier.weight(1f)) {
                            OutlinedTextField(value = status.label, onValueChange = {}, readOnly = true, label = { Text("Status") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expStatus) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                            ExposedDropdownMenu(expanded = expStatus, onDismissRequest = { expStatus = false }) {
                                VehicleStatus.entries.forEach { s -> DropdownMenuItem(text = { Text(s.label) }, onClick = { status = s; expStatus = false }) }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = perDayStr, onValueChange = { perDayStr = it }, label = { Text("Per-Day ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = perKmStr, onValueChange = { perKmStr = it }, label = { Text("Per-KM ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = fixedRateStr, onValueChange = { fixedRateStr = it }, label = { Text("Fixed ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    DatePickerField("Insurance Expiry", insExpiry, onDateSelected = { insExpiry = it })
                    Spacer(Modifier.height(6.dp))
                    DatePickerField("Fitness Certificate Expiry", fitExpiry, onDateSelected = { fitExpiry = it })
                    Spacer(Modifier.height(6.dp))
                    DatePickerField("Permit Expiry", permExpiry, onDateSelected = { permExpiry = it })
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (editing ?: VehicleEntity(vehicleCode = "", carName = "", model = "", registrationNumber = "")).copy(
                            carName = carName, model = model, registrationNumber = regNo,
                            category = category.name, fuelType = fuelType.name,
                            seatingCapacity = seatsStr.toIntOrNull() ?: 4,
                            ownershipType = ownership.name, status = status.name,
                            perDayPrice = perDayStr.toDoubleOrNull() ?: 0.0,
                            perKmRate = perKmStr.toDoubleOrNull() ?: 0.0,
                            fixedTripRate = fixedRateStr.toDoubleOrNull() ?: 0.0,
                            insuranceExpiryMillis = insExpiry,
                            fitnessExpiryMillis = fitExpiry,
                            permitExpiryMillis = permExpiry,
                            notes = notes
                        )
                    )
                }
            ) { Text("Save Vehicle") }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
