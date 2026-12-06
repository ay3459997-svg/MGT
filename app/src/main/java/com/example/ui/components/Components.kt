package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.SavedLocationEntity
import com.example.domain.Formatters
import com.example.integrations.GeocodedPlace
import com.example.integrations.SharingAndMapsHelper
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFleetSemanticColors
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.launch
import java.util.Calendar

@Composable
fun FleetCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val sem = LocalFleetSemanticColors.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (sem.isDark) 0.dp else 1.dp),
        border = BorderStroke(1.dp, sem.cardBorder)
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun StatusBadge(
    text: String,
    tone: BadgeTone,
    modifier: Modifier = Modifier
) {
    val sem = LocalFleetSemanticColors.current
    val (bg, fg) = when (tone) {
        BadgeTone.SUCCESS -> sem.successContainer to sem.success
        BadgeTone.DANGER -> sem.dangerContainer to sem.danger
        BadgeTone.WARNING -> sem.warningContainer to sem.warning
        BadgeTone.PRIMARY -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        BadgeTone.INDIGO -> sem.infoIndigoContainer to sem.infoIndigo
        BadgeTone.NEUTRAL -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bg
    ) {
        Text(
            text = text,
            color = fg,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

enum class BadgeTone { SUCCESS, DANGER, WARNING, PRIMARY, INDIGO, NEUTRAL }

@Composable
fun KpiMetricCard(
    title: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    containerTint: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null
) {
    FleetCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(containerTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionText: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionText != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionText, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    FleetCard(modifier = Modifier.padding(vertical = 8.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(14.dp))
                Button(onClick = onAction, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val sem = LocalFleetSemanticColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.DeleteForever, contentDescription = null, tint = sem.danger) },
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = sem.danger, contentColor = Color.White),
                modifier = Modifier.testTag("confirm_delete_button")
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun BarChartCard(
    title: String,
    labels: List<String>,
    values: List<Double>,
    barColor: Color,
    valueFormatter: (Double) -> String = { Formatters.formatInr(it) }
) {
    FleetCard {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))
        if (values.all { it == 0.0 }) {
            Text(
                "No financial activity recorded in this period yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val maxVal = (values.maxOfOrNull { kotlin.math.abs(it) } ?: 1.0).coerceAtLeast(1.0)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .padding(horizontal = 4.dp)
            ) {
                val count = values.size.coerceAtLeast(1)
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.52f).coerceAtMost(36.dp.toPx())
                val baseline = size.height - 8.dp.toPx()
                val usableHeight = size.height - 16.dp.toPx()

                values.forEachIndexed { idx, v ->
                    val ratio = (kotlin.math.abs(v) / maxVal).toFloat().coerceIn(0.04f, 1f)
                    val h = usableHeight * ratio
                    val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                    val y = baseline - h
                    drawRoundRect(
                        color = if (v < 0) Color(0xFFDC2626) else barColor,
                        topLeft = Offset(x, y),
                        size = Size(barWidth, h),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                labels.forEachIndexed { idx, lbl ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Text(
                            lbl,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            valueFormatter(values.getOrElse(idx) { 0.0 }),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BookingStatusDonutCard(
    upcoming: Int,
    active: Int,
    completed: Int,
    cancelled: Int
) {
    val sem = LocalFleetSemanticColors.current
    val total = upcoming + active + completed + cancelled
    val slices = listOf(
        Triple("Upcoming", upcoming, MaterialTheme.colorScheme.primary),
        Triple("Active", active, sem.success),
        Triple("Completed", completed, sem.infoIndigo),
        Triple("Cancelled", cancelled, sem.danger)
    )
    FleetCard {
        Text("Booking Status Breakdown", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))
        if (total == 0) {
            Text(
                "Create your first booking to see status analytics.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.size(108.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 16.dp.toPx()
                        var startAngle = -90f
                        slices.forEach { (_, count, color) ->
                            if (count > 0) {
                                val sweep = (count.toFloat() / total.toFloat()) * 360f
                                drawArc(
                                    color = color,
                                    startAngle = startAngle,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    style = Stroke(width = stroke, cap = StrokeCap.Butt)
                                )
                                startAngle += sweep
                            }
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$total", style = MaterialTheme.typography.titleLarge)
                        Text("Trips", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.width(18.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    slices.forEach { (label, count, color) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(label, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                "$count",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily)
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
fun DatePickerField(
    label: String,
    dateMillis: Long?,
    onDateSelected: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDialog by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = if (dateMillis != null && dateMillis > 0) Formatters.formatDate(dateMillis) else "",
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        placeholder = { Text("DD/MM/YYYY") },
        trailingIcon = {
            IconButton(onClick = { showDialog = true }) {
                Icon(Icons.Outlined.CalendarMonth, contentDescription = "Pick $label")
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .clickable { showDialog = true },
        singleLine = true
    )

    if (showDialog) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = dateMillis ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { onDateSelected(it) }
                        showDialog = false
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationPickerDialog(
    title: String,
    initialName: String,
    initialHouseNo: String,
    initialStreet: String,
    initialArea: String,
    initialCity: String,
    initialState: String,
    initialPin: String,
    initialAddress: String,
    initialLat: Double?,
    initialLng: Double?,
    savedLocations: List<SavedLocationEntity>,
    onSaveToFavorites: (SavedLocationEntity) -> Unit,
    onConfirm: (
        name: String,
        houseNo: String,
        street: String,
        area: String,
        city: String,
        state: String,
        pin: String,
        fullAddress: String,
        mapsLink: String,
        lat: Double?,
        lng: Double?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var suggestions by remember { mutableStateOf<List<GeocodedPlace>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }

    var locName by remember { mutableStateOf(initialName) }
    var houseNo by remember { mutableStateOf(initialHouseNo) }
    var street by remember { mutableStateOf(initialStreet) }
    var area by remember { mutableStateOf(initialArea) }
    var city by remember { mutableStateOf(initialCity) }
    var stateName by remember { mutableStateOf(initialState) }
    var pinCode by remember { mutableStateOf(initialPin) }
    var fullAddress by remember { mutableStateOf(initialAddress) }
    var lat by remember { mutableStateOf(initialLat) }
    var lng by remember { mutableStateOf(initialLng) }
    var gpsStatus by remember { mutableStateOf("") }

    @SuppressLint("MissingPermission")
    fun fetchCurrentGps() {
        val fused = LocationServices.getFusedLocationProviderClient(context)
        gpsStatus = "Fetching GPS coordinates..."
        fused.lastLocation.addOnSuccessListener { loc ->
            if (loc != null) {
                lat = loc.latitude
                lng = loc.longitude
                scope.launch {
                    val rev = SharingAndMapsHelper.reverseGeocode(context, loc.latitude, loc.longitude)
                    if (rev != null) {
                        if (locName.isBlank()) locName = rev.title
                        fullAddress = rev.fullAddress
                        city = rev.city
                        stateName = rev.state
                        pinCode = rev.pinCode
                        gpsStatus = "GPS pinned: ${"%.4f".format(loc.latitude)}, ${"%.4f".format(loc.longitude)}"
                    } else {
                        fullAddress = "${loc.latitude}, ${loc.longitude}"
                        gpsStatus = "GPS coordinates captured"
                    }
                }
            } else {
                gpsStatus = "GPS unavailable right now; enter address manually or pick on Maps."
            }
        }.addOnFailureListener {
            gpsStatus = "Location unavailable: ${it.localizedMessage}"
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) fetchCurrentGps()
        else gpsStatus = "Location permission denied; enter address manually."
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Search Places / Address") },
                            placeholder = { Text("e.g., Mumbai Airport T2") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(6.dp))
                        FilledTonalIconButton(
                            onClick = {
                                scope.launch {
                                    isSearching = true
                                    suggestions = SharingAndMapsHelper.searchAddressSuggestions(context, searchQuery)
                                    isSearching = false
                                }
                            }
                        ) {
                            Icon(Icons.Default.Search, contentDescription = "Search Place")
                        }
                    }
                    if (!SharingAndMapsHelper.hasGoogleMapsApiKey()) {
                        Text(
                            "Using Android Geocoder & Maps Links (add MAPS_API_KEY in Secrets for Google Places Autocomplete).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (isSearching) {
                    item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
                }

                if (suggestions.isNotEmpty()) {
                    items(suggestions) { place ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    locName = place.title
                                    fullAddress = place.fullAddress
                                    if (place.city.isNotBlank()) city = place.city
                                    if (place.state.isNotBlank()) stateName = place.state
                                    if (place.pinCode.isNotBlank()) pinCode = place.pinCode
                                    lat = place.latitude
                                    lng = place.longitude
                                    suggestions = emptyList()
                                },
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(place.title, style = MaterialTheme.typography.titleSmall)
                                Text(place.fullAddress, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                if (savedLocations.isNotEmpty()) {
                    item {
                        Text("Saved Frequent Locations", style = MaterialTheme.typography.labelMedium)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            savedLocations.take(4).forEach { saved ->
                                AssistChip(
                                    onClick = {
                                        locName = saved.locationName
                                        houseNo = saved.houseNo
                                        street = saved.street
                                        area = saved.area
                                        city = saved.city
                                        stateName = saved.state
                                        pinCode = saved.pinCode
                                        fullAddress = saved.fullAddress
                                        lat = saved.latitude
                                        lng = saved.longitude
                                    },
                                    label = { Text("${saved.label}: ${saved.locationName}", maxLines = 1) },
                                    leadingIcon = { Icon(Icons.Default.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                )
                            }
                        }
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Use GPS", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val query = fullAddress.ifBlank { locName.ifBlank { "India" } }
                                SharingAndMapsHelper.openLocationInGoogleMaps(context, query)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Open Maps", maxLines = 1)
                        }
                    }
                    if (gpsStatus.isNotBlank()) {
                        Text(gpsStatus, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }

                item {
                    OutlinedTextField(
                        value = locName,
                        onValueChange = { locName = it },
                        label = { Text("Location Name *") },
                        placeholder = { Text("e.g., Home / Airport / Hotel") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = houseNo,
                            onValueChange = { houseNo = it },
                            label = { Text("House / Flat No.") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = street,
                            onValueChange = { street = it },
                            label = { Text("Street") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = area,
                        onValueChange = { area = it },
                        label = { Text("Area / Locality") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = city,
                            onValueChange = { city = it },
                            label = { Text("City") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = stateName,
                            onValueChange = { stateName = it },
                            label = { Text("State") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = pinCode,
                            onValueChange = { pinCode = it },
                            label = { Text("PIN") },
                            singleLine = true,
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    val builtAddress = listOf(houseNo, street, area, city, stateName, pinCode)
                        .filter { it.isNotBlank() }
                        .joinToString(", ")
                    OutlinedTextField(
                        value = fullAddress.ifBlank { builtAddress },
                        onValueChange = { fullAddress = it },
                        label = { Text("Complete Address *") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    TextButton(
                        onClick = {
                            val composed = fullAddress.ifBlank {
                                listOf(houseNo, street, area, city, stateName, pinCode)
                                    .filter { it.isNotBlank() }
                                    .joinToString(", ")
                            }
                            if (locName.isNotBlank() && composed.isNotBlank()) {
                                onSaveToFavorites(
                                    SavedLocationEntity(
                                        label = locName.take(18),
                                        locationName = locName.trim(),
                                        houseNo = houseNo.trim(),
                                        street = street.trim(),
                                        area = area.trim(),
                                        city = city.trim(),
                                        state = stateName.trim(),
                                        pinCode = pinCode.trim(),
                                        fullAddress = composed,
                                        mapsLink = SharingAndMapsHelper.buildMapsPinLink(composed, lat, lng),
                                        latitude = lat,
                                        longitude = lng
                                    )
                                )
                            }
                        }
                    ) {
                        Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save to Frequently Used Locations")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val composed = fullAddress.ifBlank {
                        listOf(houseNo, street, area, city, stateName, pinCode)
                            .filter { it.isNotBlank() }
                            .joinToString(", ")
                    }
                    val finalName = locName.ifBlank { composed.substringBefore(",").ifBlank { "Location" } }
                    val finalAddr = composed.ifBlank { finalName }
                    val link = SharingAndMapsHelper.buildMapsPinLink(finalAddr, lat, lng)
                    onConfirm(
                        finalName, houseNo, street, area, city, stateName, pinCode,
                        finalAddr, link, lat, lng
                    )
                }
            ) {
                Text("Use Location")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
