package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.BookingEntity
import com.example.domain.BookingStatus
import com.example.domain.Formatters
import com.example.domain.UserRole
import com.example.ui.FleetPulseUiState
import com.example.ui.components.*
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFleetSemanticColors

@Composable
fun AuthOnboardingScreen(
    hasExistingAccount: Boolean,
    onLogin: (email: String, password: String) -> Unit,
    onCreateAccount: (
        businessName: String,
        ownerName: String,
        email: String,
        phone: String,
        password: String,
        role: UserRole
    ) -> Unit
) {
    var isRegisterMode by remember(hasExistingAccount) { mutableStateOf(!hasExistingAccount) }
    var businessName by remember { mutableStateOf("") }
    var ownerName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_fleet_hero),
                        contentDescription = "MG TRAVELS fleet management illustration",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(165.dp)
                    )
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Icon(
                                    Icons.Default.DirectionsCar,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("MG TRAVELS", style = MaterialTheme.typography.headlineMedium)
                                Text(
                                    "Car Rental, Taxi & Fleet Accounting",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(Modifier.height(18.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(4.dp)
                        ) {
                            val tabModifier = Modifier.weight(1f)
                            FilterChip(
                                selected = !isRegisterMode,
                                onClick = { isRegisterMode = false },
                                label = { Text("Sign In", modifier = Modifier.fillMaxWidth()) },
                                modifier = tabModifier.testTag("auth_login_tab")
                            )
                            Spacer(Modifier.width(6.dp))
                            FilterChip(
                                selected = isRegisterMode,
                                onClick = { isRegisterMode = true },
                                label = { Text("Create Business", modifier = Modifier.fillMaxWidth()) },
                                modifier = tabModifier.testTag("auth_register_tab")
                            )
                        }

                        Spacer(Modifier.height(14.dp))

                        if (isRegisterMode) {
                            OutlinedTextField(
                                value = businessName,
                                onValueChange = { businessName = it },
                                label = { Text("Business / Agency Name *") },
                                placeholder = { Text("e.g., MG TRAVELS") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("auth_business_name")
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = ownerName,
                                onValueChange = { ownerName = it },
                                label = { Text("Owner Full Name *") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("auth_owner_name")
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it },
                                label = { Text("Business Mobile Number") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("auth_phone")
                            )
                            Spacer(Modifier.height(10.dp))
                        }

                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Email Address *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("auth_email")
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Password *") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("auth_password")
                        )

                        Spacer(Modifier.height(18.dp))

                        Button(
                            onClick = {
                                if (isRegisterMode) {
                                    onCreateAccount(businessName, ownerName, email, phone, password, UserRole.OWNER)
                                } else {
                                    onLogin(email, password)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("auth_submit_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                if (isRegisterMode) "Create Business Account" else "Sign In to MG TRAVELS",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DashboardScreen(
    state: FleetPulseUiState,
    onQuickNewBooking: () -> Unit,
    onQuickAddCustomer: () -> Unit,
    onQuickAddDriver: () -> Unit,
    onQuickAddVehicle: () -> Unit,
    onQuickAddExpense: () -> Unit,
    onQuickRecordPayment: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenBookings: () -> Unit,
    onOpenBookingDetail: (BookingEntity) -> Unit,
    onToggleTheme: () -> Unit
) {
    val sem = LocalFleetSemanticColors.current
    val m = state.dashboardMetrics
    val unreadAlerts = state.notifications.count { !it.isRead }
    val customerMap = remember(state.customers) { state.customers.associateBy { it.id } }
    val vehicleMap = remember(state.vehicles) { state.vehicles.associateBy { it.id } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.profile.businessName.ifBlank { "MG TRAVELS" },
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Welcome, ${state.currentAccount?.fullName ?: state.profile.ownerName.ifBlank { "Owner" }} • INR (₹)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            if (sem.isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = "Toggle Light/Dark Mode"
                        )
                    }
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.testTag("dashboard_notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadAlerts > 0) {
                                    Badge { Text(unreadAlerts.coerceAtMost(99).toString()) }
                                }
                            }
                        ) {
                            Icon(Icons.Outlined.Notifications, contentDescription = "Notifications")
                        }
                    }
                }
            }
        }

        // Quick Actions Strip
        item {
            SectionHeader("Quick Actions")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionChip("New Booking", Icons.Default.AddRoad, MaterialTheme.colorScheme.primary, onQuickNewBooking)
                QuickActionChip("Add Customer", Icons.Default.PersonAdd, sem.infoIndigo, onQuickAddCustomer)
                QuickActionChip("Add Driver", Icons.Default.Badge, sem.success, onQuickAddDriver)
                QuickActionChip("Add Vehicle", Icons.Default.DirectionsCar, MaterialTheme.colorScheme.secondary, onQuickAddVehicle)
                QuickActionChip("Add Expense", Icons.Default.ReceiptLong, sem.danger, onQuickAddExpense)
                QuickActionChip("Record Payment", Icons.Default.Payments, sem.warning, onQuickRecordPayment)
            }
        }

        // Booking Summary Grid (6 cards)
        item {
            SectionHeader("Bookings Summary", "View All", onOpenBookings)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiMetricCard(
                        "Total Bookings", "${m.totalBookings}", Icons.Default.EventNote,
                        MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer,
                        Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        "Today's", "${m.todaysBookings}", Icons.Default.Today,
                        sem.infoIndigo, sem.infoIndigoContainer,
                        Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        "Upcoming", "${m.upcomingBookings}", Icons.Default.Schedule,
                        sem.warning, sem.warningContainer,
                        Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiMetricCard(
                        "Active", "${m.activeBookings}", Icons.Default.PlayCircle,
                        sem.success, sem.successContainer,
                        Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        "Completed", "${m.completedBookings}", Icons.Default.CheckCircle,
                        sem.infoIndigo, sem.infoIndigoContainer,
                        Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        "Cancelled", "${m.cancelledBookings}", Icons.Default.Cancel,
                        sem.danger, sem.dangerContainer,
                        Modifier.weight(1f)
                    )
                }
            }
        }

        // Financial Summary Grid (6 cards)
        item {
            SectionHeader("Business Accounting (INR)")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiMetricCard(
                        "Total Revenue", Formatters.formatInr(m.totalRevenue), Icons.Default.TrendingUp,
                        MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer,
                        Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        "Total Expenses", Formatters.formatInr(m.totalExpenses), Icons.Default.TrendingDown,
                        sem.danger, sem.dangerContainer,
                        Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiMetricCard(
                        "Total Profit", Formatters.formatInr(m.totalProfit), Icons.Default.AccountBalanceWallet,
                        if (m.totalProfit >= 0) sem.success else sem.danger,
                        if (m.totalProfit >= 0) sem.successContainer else sem.dangerContainer,
                        Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        "Commission Earned", Formatters.formatInr(m.totalCommissionEarned), Icons.Default.Percent,
                        sem.infoIndigo, sem.infoIndigoContainer,
                        Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiMetricCard(
                        "Customer Pending", Formatters.formatInr(m.customerPendingPayments), Icons.Default.HourglassTop,
                        sem.warning, sem.warningContainer,
                        Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        "Driver Pending", Formatters.formatInr(m.driverPendingPayments), Icons.Default.Engineering,
                        sem.danger, sem.dangerContainer,
                        Modifier.weight(1f)
                    )
                }
            }
        }

        // Fleet Summary Row (3 cards)
        item {
            SectionHeader("Fleet Status")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiMetricCard(
                    "Total Vehicles", "${m.totalVehicles}", Icons.Default.DirectionsCar,
                    MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer,
                    Modifier.weight(1f)
                )
                KpiMetricCard(
                    "Available", "${m.availableVehicles}", Icons.Default.CheckCircleOutline,
                    sem.success, sem.successContainer,
                    Modifier.weight(1f)
                )
                KpiMetricCard(
                    "On Trips", "${m.vehiclesOnTrips}", Icons.Default.Route,
                    sem.warning, sem.warningContainer,
                    Modifier.weight(1f)
                )
            }
        }

        // Financial Overview
        item {
            FleetCard {
                Text("Financial Overview", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                OverviewRow("Daily Income", Formatters.formatInr(m.dailyIncome), MaterialTheme.colorScheme.primary)
                HorizontalDivider(Modifier.padding(vertical = 6.dp), color = sem.cardBorder)
                OverviewRow("Monthly Income", Formatters.formatInr(m.monthlyIncome), sem.success)
                HorizontalDivider(Modifier.padding(vertical = 6.dp), color = sem.cardBorder)
                OverviewRow("Monthly Expenses", Formatters.formatInr(m.monthlyExpenses), sem.danger)
                HorizontalDivider(Modifier.padding(vertical = 6.dp), color = sem.cardBorder)
                OverviewRow("Monthly Profit", Formatters.formatInr(m.monthlyProfit), if (m.monthlyProfit >= 0) sem.success else sem.danger)
                HorizontalDivider(Modifier.padding(vertical = 6.dp), color = sem.cardBorder)
                OverviewRow("Yearly Revenue", Formatters.formatInr(m.yearlyRevenue), MaterialTheme.colorScheme.primary)
            }
        }

        // Charts (5 requested charts)
        item {
            val labels = m.monthlySeries.map { it.monthLabel }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BarChartCard(
                    title = "Monthly Income Chart (6 Months)",
                    labels = labels,
                    values = m.monthlySeries.map { it.income },
                    barColor = MaterialTheme.colorScheme.primary
                )
                BarChartCard(
                    title = "Monthly Expense Chart (6 Months)",
                    labels = labels,
                    values = m.monthlySeries.map { it.expense },
                    barColor = sem.danger
                )
                BarChartCard(
                    title = "Monthly Profit Chart (6 Months)",
                    labels = labels,
                    values = m.monthlySeries.map { it.profit },
                    barColor = sem.success
                )
                BookingStatusDonutCard(
                    upcoming = m.upcomingBookings,
                    active = m.activeBookings,
                    completed = m.completedBookings,
                    cancelled = m.cancelledBookings
                )
                FleetCard {
                    Text("Vehicle-Wise Revenue Chart", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    if (m.vehicleRevenueSeries.isEmpty()) {
                        Text(
                            "Add vehicles and bookings to see vehicle-wise revenue.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val maxVehRev = (m.vehicleRevenueSeries.maxOfOrNull { it.revenue } ?: 1.0).coerceAtLeast(1.0)
                        m.vehicleRevenueSeries.forEach { item ->
                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "${item.vehicleLabel} (${item.registrationNumber})",
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        Formatters.formatInr(item.revenue),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily)
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { (item.revenue / maxVehRev).toFloat().coerceIn(0.05f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Bookings
        item {
            SectionHeader("Recent Bookings", "All Bookings", onOpenBookings)
        }
        val recent = state.bookings.take(5)
        if (recent.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Outlined.DirectionsCar,
                    title = "No Bookings Yet",
                    subtitle = "Add a vehicle and customer, then create your first booking.",
                    actionLabel = "New Booking",
                    onAction = onQuickNewBooking
                )
            }
        } else {
            items(recent, key = { it.id }) { booking ->
                val customer = customerMap[booking.customerId]
                val vehicle = vehicleMap[booking.vehicleId]
                val statusEnum = BookingStatus.entries.firstOrNull { it.name == booking.status } ?: BookingStatus.UPCOMING
                val tone = when (statusEnum) {
                    BookingStatus.UPCOMING -> BadgeTone.PRIMARY
                    BookingStatus.ACTIVE -> BadgeTone.SUCCESS
                    BookingStatus.COMPLETED -> BadgeTone.INDIGO
                    BookingStatus.CANCELLED -> BadgeTone.DANGER
                }
                FleetCard(onClick = { onOpenBookingDetail(booking) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                customer?.fullName ?: "Customer #${booking.customerId}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                "${vehicle?.carName ?: "Vehicle"} • ${vehicle?.registrationNumber ?: "-"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "${booking.bookingCode} • Pickup: ${Formatters.formatDate(booking.pickupDateMillis)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                Formatters.formatInr(booking.totalAmount),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily)
                            )
                            Spacer(Modifier.height(4.dp))
                            StatusBadge(statusEnum.label, tone)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun QuickActionChip(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, LocalFleetSemanticColors.current.cardBorder),
        modifier = Modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun OverviewRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
            color = valueColor
        )
    }
}
