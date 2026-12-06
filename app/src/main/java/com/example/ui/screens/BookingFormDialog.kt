package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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
import com.example.ui.components.DatePickerField
import com.example.ui.components.FleetCard
import com.example.ui.components.LocationPickerDialog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFleetSemanticColors
import kotlin.math.max

data class DraftLocation(
    val name: String = "",
    val houseNo: String = "",
    val street: String = "",
    val area: String = "",
    val city: String = "",
    val state: String = "",
    val pinCode: String = "",
    val fullAddress: String = "",
    val mapsLink: String = "",
    val lat: Double? = null,
    val lng: Double? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookingFormDialog(
    state: FleetPulseUiState,
    editingBooking: BookingEntity? = null,
    onQuickAddCustomer: (CustomerEntity, (Long) -> Unit) -> Unit,
    onQuickAddDriver: (DriverEntity, (Long) -> Unit) -> Unit,
    onSaveFavoriteLocation: (SavedLocationEntity) -> Unit,
    onSaveBooking: (
        booking: BookingEntity,
        pickups: List<TripLocationEntity>,
        drops: List<TripLocationEntity>,
        stops: List<IntermediateStopEntity>,
        initialAdvance: Double,
        initialAdvanceMethod: PaymentMethod
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sem = LocalFleetSemanticColors.current

    var selectedCustomerId by remember { mutableStateOf(editingBooking?.customerId ?: state.customers.firstOrNull()?.id ?: 0L) }
    var selectedVehicleId by remember { mutableStateOf(editingBooking?.vehicleId ?: state.vehicles.firstOrNull()?.id ?: 0L) }
    var selectedDriverId by remember { mutableStateOf<Long?>(editingBooking?.driverId) }

    var pickupDateMillis by remember { mutableStateOf(editingBooking?.pickupDateMillis ?: System.currentTimeMillis()) }
    var pickupTime by remember { mutableStateOf(editingBooking?.pickupTime ?: "09:00") }
    var dropDateMillis by remember { mutableStateOf(editingBooking?.dropDateMillis ?: System.currentTimeMillis()) }
    var dropTime by remember { mutableStateOf(editingBooking?.dropTime ?: "18:00") }

    var tripType by remember {
        mutableStateOf(TripType.entries.firstOrNull { it.name == editingBooking?.tripType } ?: TripType.OUTSTATION)
    }
    var status by remember {
        mutableStateOf(BookingStatus.entries.firstOrNull { it.name == editingBooking?.status } ?: BookingStatus.UPCOMING)
    }

    var totalKmStr by remember { mutableStateOf(editingBooking?.totalKm?.takeIf { it > 0 }?.toString() ?: "") }
    var numDaysStr by remember { mutableStateOf(editingBooking?.numDays?.toString() ?: "1") }
    var totalAmountStr by remember { mutableStateOf(editingBooking?.totalAmount?.takeIf { it > 0 }?.toString() ?: "") }
    var discountStr by remember { mutableStateOf(editingBooking?.discountAmount?.takeIf { it > 0 }?.toString() ?: "0") }
    var advanceStr by remember { mutableStateOf("0") }
    var advanceMethod by remember { mutableStateOf(PaymentMethod.UPI) }
    var driverChargesStr by remember { mutableStateOf(editingBooking?.driverCharges?.takeIf { it > 0 }?.toString() ?: "0") }
    var commissionStr by remember { mutableStateOf(editingBooking?.commissionAmount?.takeIf { it > 0 }?.toString() ?: "0") }
    var specialInstructions by remember { mutableStateOf(editingBooking?.specialInstructions ?: "") }

    // Route points
    val initialPickups = remember(editingBooking) {
        if (editingBooking != null) {
            state.tripLocations.filter { it.bookingId == editingBooking.id && it.pointType == LocationPointType.PICKUP.name }
                .map {
                    DraftLocation(
                        it.locationName, it.houseNo, it.street, it.area, it.city, it.state,
                        it.pinCode, it.fullAddress, it.mapsLink, it.latitude, it.longitude
                    )
                }.ifEmpty { listOf(DraftLocation()) }
        } else listOf(DraftLocation())
    }
    val initialDrops = remember(editingBooking) {
        if (editingBooking != null) {
            state.tripLocations.filter { it.bookingId == editingBooking.id && it.pointType == LocationPointType.DROP.name }
                .map {
                    DraftLocation(
                        it.locationName, it.houseNo, it.street, it.area, it.city, it.state,
                        it.pinCode, it.fullAddress, it.mapsLink, it.latitude, it.longitude
                    )
                }.ifEmpty { listOf(DraftLocation()) }
        } else listOf(DraftLocation())
    }
    val initialStops = remember(editingBooking) {
        if (editingBooking != null) {
            state.intermediateStops.filter { it.bookingId == editingBooking.id }
                .map { DraftLocation(name = it.stopName, fullAddress = it.fullAddress, mapsLink = it.mapsLink, lat = it.latitude, lng = it.longitude) }
        } else emptyList()
    }

    var pickups by remember { mutableStateOf(initialPickups) }
    var drops by remember { mutableStateOf(initialDrops) }
    var stops by remember { mutableStateOf(initialStops) }

    // Location picker modal target: Triple(kind: "PICKUP"|"DROP"|"STOP", index: Int, draft: DraftLocation)
    var pickingTarget by remember { mutableStateOf<Triple<String, Int, DraftLocation>?>(null) }

    // Inline quick-add Customer / Driver
    var showQuickCustomer by remember { mutableStateOf(false) }
    var showQuickDriver by remember { mutableStateOf(false) }

    // Dropdown expansion states
    var expandCustomer by remember { mutableStateOf(false) }
    var expandVehicle by remember { mutableStateOf(false) }
    var expandDriver by remember { mutableStateOf(false) }
    var expandTripType by remember { mutableStateOf(false) }
    var expandStatus by remember { mutableStateOf(false) }

    val selectedCustomer = state.customers.firstOrNull { it.id == selectedCustomerId }
    val selectedVehicle = state.vehicles.firstOrNull { it.id == selectedVehicleId }
    val selectedDriver = state.drivers.firstOrNull { it.id == selectedDriverId }

    val totalAmount = totalAmountStr.toDoubleOrNull() ?: 0.0
    val discount = discountStr.toDoubleOrNull() ?: 0.0
    val advance = if (editingBooking == null) (advanceStr.toDoubleOrNull() ?: 0.0) else 0.0
    val driverCharges = driverChargesStr.toDoubleOrNull() ?: 0.0
    val commission = commissionStr.toDoubleOrNull() ?: 0.0
    val netAmount = max(0.0, totalAmount - discount)
    val estimatedProfit = netAmount - driverCharges

    // Auto compute KM if pickup & drop both have coordinates
    fun recalculateDistance() {
        val pts = (pickups + stops + drops).filter { it.lat != null && it.lng != null }
        if (pts.size >= 2) {
            var sum = 0.0
            for (i in 0 until pts.size - 1) {
                sum += Formatters.haversineRoadDistanceKm(
                    pts[i].lat!!, pts[i].lng!!, pts[i + 1].lat!!, pts[i + 1].lng!!
                )
            }
            totalKmStr = ((sum * 10).toInt() / 10.0).toString()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (editingBooking == null) "New Booking" else "Edit ${editingBooking.bookingCode}",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Customer Picker + Inline Add
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ExposedDropdownMenuBox(
                            expanded = expandCustomer,
                            onExpandedChange = { expandCustomer = !expandCustomer },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = selectedCustomer?.let { "${it.fullName} (${it.mobile})" } ?: "Select Customer *",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Customer *") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expandCustomer) },
                                modifier = Modifier.menuAnchor().fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = expandCustomer,
                                onDismissRequest = { expandCustomer = false }
                            ) {
                                state.customers.forEach { c ->
                                    DropdownMenuItem(
                                        text = { Text("${c.fullName} • ${c.mobile}") },
                                        onClick = {
                                            selectedCustomerId = c.id
                                            expandCustomer = false
                                        }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        FilledTonalIconButton(
                            onClick = { showQuickCustomer = true },
                            modifier = Modifier.testTag("booking_quick_add_customer")
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = "Quick Add Customer")
                        }
                    }
                }

                // Vehicle Picker
                item {
                    ExposedDropdownMenuBox(
                        expanded = expandVehicle,
                        onExpandedChange = { expandVehicle = !expandVehicle }
                    ) {
                        OutlinedTextField(
                            value = selectedVehicle?.let { "${it.carName} (${it.registrationNumber}) - ${it.status}" } ?: "Select Vehicle *",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Vehicle *") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expandVehicle) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = expandVehicle,
                            onDismissRequest = { expandVehicle = false }
                        ) {
                            state.vehicles.forEach { v ->
                                DropdownMenuItem(
                                    text = { Text("${v.carName} ${v.model} (${v.registrationNumber}) • ${v.status}") },
                                    onClick = {
                                        selectedVehicleId = v.id
                                        expandVehicle = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Driver Picker + Inline Add
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ExposedDropdownMenuBox(
                            expanded = expandDriver,
                            onExpandedChange = { expandDriver = !expandDriver },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = selectedDriver?.let { "${it.fullName} (${it.mobile})" } ?: "Unassigned Driver",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Driver") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expandDriver) },
                                modifier = Modifier.menuAnchor().fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = expandDriver,
                                onDismissRequest = { expandDriver = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Unassigned") },
                                    onClick = { selectedDriverId = null; expandDriver = false }
                                )
                                state.drivers.forEach { d ->
                                    DropdownMenuItem(
                                        text = { Text("${d.fullName} • ${d.availability}") },
                                        onClick = {
                                            selectedDriverId = d.id
                                            expandDriver = false
                                        }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        FilledTonalIconButton(onClick = { showQuickDriver = true }) {
                            Icon(Icons.Default.Badge, contentDescription = "Quick Add Driver")
                        }
                    }
                }

                // Trip Schedule & Type
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DatePickerField(
                            label = "Pickup Date *",
                            dateMillis = pickupDateMillis,
                            onDateSelected = {
                                pickupDateMillis = it
                                if (dropDateMillis < it) dropDateMillis = it
                            },
                            modifier = Modifier.weight(1.3f)
                        )
                        OutlinedTextField(
                            value = pickupTime,
                            onValueChange = { pickupTime = it },
                            label = { Text("Time") },
                            singleLine = true,
                            modifier = Modifier.weight(0.7f)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DatePickerField(
                            label = "Drop Date *",
                            dateMillis = dropDateMillis,
                            onDateSelected = { dropDateMillis = it },
                            modifier = Modifier.weight(1.3f)
                        )
                        OutlinedTextField(
                            value = dropTime,
                            onValueChange = { dropTime = it },
                            label = { Text("Time") },
                            singleLine = true,
                            modifier = Modifier.weight(0.7f)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExposedDropdownMenuBox(
                            expanded = expandTripType,
                            onExpandedChange = { expandTripType = !expandTripType },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = tripType.label,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Trip Type") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expandTripType) },
                                modifier = Modifier.menuAnchor().fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = expandTripType,
                                onDismissRequest = { expandTripType = false }
                            ) {
                                TripType.entries.forEach { tt ->
                                    DropdownMenuItem(
                                        text = { Text(tt.label) },
                                        onClick = { tripType = tt; expandTripType = false }
                                    )
                                }
                            }
                        }
                        ExposedDropdownMenuBox(
                            expanded = expandStatus,
                            onExpandedChange = { expandStatus = !expandStatus },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = status.label,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Status") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expandStatus) },
                                modifier = Modifier.menuAnchor().fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = expandStatus,
                                onDismissRequest = { expandStatus = false }
                            ) {
                                BookingStatus.entries.forEach { bs ->
                                    DropdownMenuItem(
                                        text = { Text(bs.label) },
                                        onClick = { status = bs; expandStatus = false }
                                    )
                                }
                            }
                        }
                    }
                }

                // Pickup, Intermediate Stops, Drop Points
                item {
                    Text("Trip Route (Pickup -> Stops -> Drop)", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    pickups.forEachIndexed { idx, p ->
                        OutlinedButton(
                            onClick = { pickingTarget = Triple("PICKUP", idx, p) },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.TripOrigin, contentDescription = null, tint = sem.success, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                p.fullAddress.ifBlank { "Set Pickup Point ${idx + 1} *" },
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                            if (pickups.size > 1) {
                                IconButton(
                                    onClick = { pickups = pickups.toMutableList().apply { removeAt(idx) } },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    stops.forEachIndexed { idx, s ->
                        OutlinedButton(
                            onClick = { pickingTarget = Triple("STOP", idx, s) },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.AddLocationAlt, contentDescription = null, tint = sem.warning, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                s.fullAddress.ifBlank { "Set Intermediate Stop ${idx + 1}" },
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { stops = stops.toMutableList().apply { removeAt(idx) } },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    drops.forEachIndexed { idx, d ->
                        OutlinedButton(
                            onClick = { pickingTarget = Triple("DROP", idx, d) },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Place, contentDescription = null, tint = sem.danger, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                d.fullAddress.ifBlank { "Set Drop Point ${idx + 1} *" },
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                            if (drops.size > 1) {
                                IconButton(
                                    onClick = { drops = drops.toMutableList().apply { removeAt(idx) } },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { pickups = pickups + DraftLocation() }) { Text("+ Pickup") }
                        TextButton(onClick = { stops = stops + DraftLocation() }) { Text("+ Stop") }
                        TextButton(onClick = { drops = drops + DraftLocation() }) { Text("+ Drop") }
                    }
                }

                // Distance & Days
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = totalKmStr,
                            onValueChange = { totalKmStr = it },
                            label = { Text("Total KM") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = numDaysStr,
                            onValueChange = { numDaysStr = it },
                            label = { Text("Days") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(0.7f)
                        )
                        FilledTonalButton(
                            onClick = {
                                val km = totalKmStr.toDoubleOrNull() ?: 0.0
                                val days = numDaysStr.toIntOrNull()?.coerceAtLeast(1) ?: 1
                                selectedVehicle?.let { v ->
                                    val est = max(v.fixedTripRate, max(v.perDayPrice * days, v.perKmRate * km))
                                    if (est > 0) totalAmountStr = est.toLong().toString()
                                }
                            }
                        ) {
                            Text("Calc Fare")
                        }
                    }
                    val kmVal = totalKmStr.toDoubleOrNull() ?: 0.0
                    if (kmVal > 0) {
                        Text(
                            "Est. Travel Time: ${Formatters.estimateTravelTime(kmVal)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Billing & Profit Inputs
                item {
                    Text("Pricing, Advance & Driver Charges (₹)", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = totalAmountStr,
                            onValueChange = { totalAmountStr = it },
                            label = { Text("Booking Amount ₹ *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("booking_amount_input")
                        )
                        OutlinedTextField(
                            value = discountStr,
                            onValueChange = { discountStr = it },
                            label = { Text("Discount ₹") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = driverChargesStr,
                            onValueChange = { driverChargesStr = it },
                            label = { Text("Driver Charges ₹") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = commissionStr,
                            onValueChange = { commissionStr = it },
                            label = { Text("Commission ₹") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (editingBooking == null) {
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = advanceStr,
                                onValueChange = { advanceStr = it },
                                label = { Text("Advance Received ₹") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            var expandPayMethod by remember { mutableStateOf(false) }
                            ExposedDropdownMenuBox(
                                expanded = expandPayMethod,
                                onExpandedChange = { expandPayMethod = !expandPayMethod },
                                modifier = Modifier.weight(1f)
                            ) {
                                OutlinedTextField(
                                    value = advanceMethod.label,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Method") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expandPayMethod) },
                                    modifier = Modifier.menuAnchor().fillMaxWidth()
                                )
                                ExposedDropdownMenu(
                                    expanded = expandPayMethod,
                                    onDismissRequest = { expandPayMethod = false }
                                ) {
                                    PaymentMethod.entries.forEach { pm ->
                                        DropdownMenuItem(
                                            text = { Text(pm.label) },
                                            onClick = { advanceMethod = pm; expandPayMethod = false }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = specialInstructions,
                        onValueChange = { specialInstructions = it },
                        label = { Text("Special Instructions / Notes") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Live Profit Preview Card
                item {
                    FleetCard(contentPadding = PaddingValues(12.dp)) {
                        Text("Live Trip-Wise Profit Preview", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Net Fare:", style = MaterialTheme.typography.bodySmall)
                            Text(Formatters.formatInr(netAmount), style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily))
                        }
                        if (editingBooking == null) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Remaining Balance:", style = MaterialTheme.typography.bodySmall)
                                Text(Formatters.formatInr(max(0.0, netAmount - advance)), style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily))
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Est. Net Profit (after Driver):", style = MaterialTheme.typography.bodySmall)
                            Text(
                                Formatters.formatInr(estimatedProfit),
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                                color = if (estimatedProfit >= 0) sem.success else sem.danger
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val km = totalKmStr.toDoubleOrNull() ?: 0.0
                    val days = numDaysStr.toIntOrNull()?.coerceAtLeast(1) ?: 1
                    val entity = (editingBooking ?: BookingEntity(
                        bookingCode = "",
                        customerId = selectedCustomerId,
                        vehicleId = selectedVehicleId,
                        pickupDateMillis = pickupDateMillis,
                        dropDateMillis = dropDateMillis
                    )).copy(
                        customerId = selectedCustomerId,
                        driverId = selectedDriverId,
                        vehicleId = selectedVehicleId,
                        pickupDateMillis = pickupDateMillis,
                        pickupTime = pickupTime,
                        dropDateMillis = dropDateMillis,
                        dropTime = dropTime,
                        tripType = tripType.name,
                        totalKm = km,
                        estimatedTravelTime = Formatters.estimateTravelTime(km),
                        numDays = days,
                        specialInstructions = specialInstructions,
                        status = status.name,
                        totalAmount = totalAmount,
                        discountAmount = discount,
                        driverCharges = driverCharges,
                        commissionAmount = commission
                    )
                    val pLocs = pickups.mapIndexed { idx, p ->
                        TripLocationEntity(
                            bookingId = entity.id,
                            pointType = LocationPointType.PICKUP.name,
                            sequenceOrder = idx,
                            locationName = p.name.ifBlank { "Pickup ${idx + 1}" },
                            houseNo = p.houseNo,
                            street = p.street,
                            area = p.area,
                            city = p.city,
                            state = p.state,
                            pinCode = p.pinCode,
                            fullAddress = p.fullAddress,
                            mapsLink = p.mapsLink,
                            latitude = p.lat,
                            longitude = p.lng
                        )
                    }
                    val dLocs = drops.mapIndexed { idx, d ->
                        TripLocationEntity(
                            bookingId = entity.id,
                            pointType = LocationPointType.DROP.name,
                            sequenceOrder = idx,
                            locationName = d.name.ifBlank { "Drop ${idx + 1}" },
                            houseNo = d.houseNo,
                            street = d.street,
                            area = d.area,
                            city = d.city,
                            state = d.state,
                            pinCode = d.pinCode,
                            fullAddress = d.fullAddress,
                            mapsLink = d.mapsLink,
                            latitude = d.lat,
                            longitude = d.lng
                        )
                    }
                    val stopEntities = stops.filter { it.fullAddress.isNotBlank() }.mapIndexed { idx, s ->
                        IntermediateStopEntity(
                            bookingId = entity.id,
                            sequenceOrder = idx,
                            stopName = s.name.ifBlank { "Stop ${idx + 1}" },
                            fullAddress = s.fullAddress,
                            mapsLink = s.mapsLink,
                            latitude = s.lat,
                            longitude = s.lng
                        )
                    }
                    onSaveBooking(entity, pLocs, dLocs, stopEntities, advance, advanceMethod)
                },
                modifier = Modifier.testTag("save_booking_button")
            ) {
                Text(if (editingBooking == null) "Create Booking" else "Update Booking")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    // Nested Location Picker
    pickingTarget?.let { (kind, idx, draft) ->
        LocationPickerDialog(
            title = when (kind) {
                "PICKUP" -> "Select Pickup Address"
                "DROP" -> "Select Drop Address"
                else -> "Select Intermediate Stop"
            },
            initialName = draft.name,
            initialHouseNo = draft.houseNo,
            initialStreet = draft.street,
            initialArea = draft.area,
            initialCity = draft.city,
            initialState = draft.state,
            initialPin = draft.pinCode,
            initialAddress = draft.fullAddress,
            initialLat = draft.lat,
            initialLng = draft.lng,
            savedLocations = state.savedLocations,
            onSaveToFavorites = onSaveFavoriteLocation,
            onConfirm = { name, house, street, area, city, st, pin, addr, link, la, ln ->
                val updated = DraftLocation(name, house, street, area, city, st, pin, addr, link, la, ln)
                when (kind) {
                    "PICKUP" -> pickups = pickups.toMutableList().apply { set(idx, updated) }
                    "DROP" -> drops = drops.toMutableList().apply { set(idx, updated) }
                    else -> stops = stops.toMutableList().apply { set(idx, updated) }
                }
                recalculateDistance()
                pickingTarget = null
            },
            onDismiss = { pickingTarget = null }
        )
    }

    if (showQuickCustomer) {
        QuickCustomerDialog(
            onSave = { cust ->
                onQuickAddCustomer(cust) { newId ->
                    selectedCustomerId = newId
                    showQuickCustomer = false
                }
            },
            onDismiss = { showQuickCustomer = false }
        )
    }

    if (showQuickDriver) {
        QuickDriverDialog(
            vehicles = state.vehicles,
            onSave = { drv ->
                onQuickAddDriver(drv) { newId ->
                    selectedDriverId = newId
                    showQuickDriver = false
                }
            },
            onDismiss = { showQuickDriver = false }
        )
    }
}

@Composable
fun QuickCustomerDialog(
    editing: CustomerEntity? = null,
    onSave: (CustomerEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(editing?.fullName ?: "") }
    var mobile by remember { mutableStateOf(editing?.mobile ?: "") }
    var altMobile by remember { mutableStateOf(editing?.altMobile ?: "") }
    var email by remember { mutableStateOf(editing?.email ?: "") }
    var address by remember { mutableStateOf(editing?.address ?: "") }
    var city by remember { mutableStateOf(editing?.city ?: "") }
    var stateName by remember { mutableStateOf(editing?.state ?: "") }
    var pinCode by remember { mutableStateOf(editing?.pinCode ?: "") }
    var notes by remember { mutableStateOf(editing?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing == null) "Add Customer" else "Edit ${editing.customerCode}") },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("Mobile *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = altMobile, onValueChange = { altMobile = it }, label = { Text("Alt Mobile") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Complete Address") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = stateName, onValueChange = { stateName = it }, label = { Text("State") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = pinCode, onValueChange = { pinCode = it }, label = { Text("PIN") }, singleLine = true, modifier = Modifier.weight(0.8f))
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (editing ?: CustomerEntity(customerCode = "", fullName = "", mobile = "")).copy(
                            fullName = name, mobile = mobile, altMobile = altMobile,
                            email = email, address = address, city = city,
                            state = stateName, pinCode = pinCode, notes = notes
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickDriverDialog(
    vehicles: List<VehicleEntity>,
    editing: DriverEntity? = null,
    onSave: (DriverEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(editing?.fullName ?: "") }
    var mobile by remember { mutableStateOf(editing?.mobile ?: "") }
    var altMobile by remember { mutableStateOf(editing?.altMobile ?: "") }
    var licenseNo by remember { mutableStateOf(editing?.licenseNumber ?: "") }
    var licenseExpiry by remember { mutableStateOf(editing?.licenseExpiryMillis) }
    var address by remember { mutableStateOf(editing?.address ?: "") }
    var salaryType by remember { mutableStateOf(SalaryType.entries.firstOrNull { it.name == editing?.salaryType } ?: SalaryType.PER_TRIP) }
    var rateStr by remember { mutableStateOf(editing?.salaryOrCommissionRate?.takeIf { it > 0 }?.toString() ?: "") }
    var assignedVehicleId by remember { mutableStateOf(editing?.assignedVehicleId) }
    var availability by remember { mutableStateOf(DriverAvailability.entries.firstOrNull { it.name == editing?.availability } ?: DriverAvailability.AVAILABLE) }
    var notes by remember { mutableStateOf(editing?.notes ?: "") }
    var expSalary by remember { mutableStateOf(false) }
    var expVeh by remember { mutableStateOf(false) }
    var expAvail by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing == null) "Add Driver" else "Edit ${editing.driverCode}") },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("Mobile *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = altMobile, onValueChange = { altMobile = it }, label = { Text("Alt Mobile") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = licenseNo, onValueChange = { licenseNo = it }, label = { Text("Driving Licence Number *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    DatePickerField("Licence Expiry Date", licenseExpiry, onDateSelected = { licenseExpiry = it })
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExposedDropdownMenuBox(expanded = expSalary, onExpandedChange = { expSalary = !expSalary }, modifier = Modifier.weight(1f)) {
                            OutlinedTextField(value = salaryType.label, onValueChange = {}, readOnly = true, label = { Text("Pay Type") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expSalary) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                            ExposedDropdownMenu(expanded = expSalary, onDismissRequest = { expSalary = false }) {
                                SalaryType.entries.forEach { st -> DropdownMenuItem(text = { Text(st.label) }, onClick = { salaryType = st; expSalary = false }) }
                            }
                        }
                        OutlinedTextField(value = rateStr, onValueChange = { rateStr = it }, label = { Text("Rate / Salary ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExposedDropdownMenuBox(expanded = expVeh, onExpandedChange = { expVeh = !expVeh }, modifier = Modifier.weight(1f)) {
                            val vLabel = vehicles.firstOrNull { it.id == assignedVehicleId }?.registrationNumber ?: "None"
                            OutlinedTextField(value = vLabel, onValueChange = {}, readOnly = true, label = { Text("Assigned Car") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expVeh) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                            ExposedDropdownMenu(expanded = expVeh, onDismissRequest = { expVeh = false }) {
                                DropdownMenuItem(text = { Text("None") }, onClick = { assignedVehicleId = null; expVeh = false })
                                vehicles.forEach { v -> DropdownMenuItem(text = { Text("${v.carName} (${v.registrationNumber})") }, onClick = { assignedVehicleId = v.id; expVeh = false }) }
                            }
                        }
                        ExposedDropdownMenuBox(expanded = expAvail, onExpandedChange = { expAvail = !expAvail }, modifier = Modifier.weight(1f)) {
                            OutlinedTextField(value = availability.label, onValueChange = {}, readOnly = true, label = { Text("Availability") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expAvail) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                            ExposedDropdownMenu(expanded = expAvail, onDismissRequest = { expAvail = false }) {
                                DriverAvailability.entries.forEach { da -> DropdownMenuItem(text = { Text(da.label) }, onClick = { availability = da; expAvail = false }) }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (editing ?: DriverEntity(driverCode = "", fullName = "", mobile = "", licenseNumber = "")).copy(
                            fullName = name, mobile = mobile, altMobile = altMobile,
                            licenseNumber = licenseNo, licenseExpiryMillis = licenseExpiry,
                            address = address, salaryType = salaryType.name,
                            salaryOrCommissionRate = rateStr.toDoubleOrNull() ?: 0.0,
                            assignedVehicleId = assignedVehicleId, availability = availability.name,
                            notes = notes
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
