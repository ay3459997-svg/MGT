package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.*
import com.example.integrations.PdfAndExportManager
import com.example.integrations.SharingAndMapsHelper
import com.example.ui.FleetPulseUiState
import com.example.ui.components.*
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFleetSemanticColors

enum class ReportKind(val title: String) {
    DAILY_BOOKING("Daily Booking"),
    WEEKLY_BOOKING("Weekly Booking"),
    MONTHLY_BOOKING("Monthly Booking"),
    YEARLY_BOOKING("Yearly Booking"),
    CUSTOMER_WISE("Customer-Wise"),
    DRIVER_WISE("Driver-Wise"),
    VEHICLE_WISE("Vehicle-Wise"),
    INCOME("Income Report"),
    EXPENSE("Expense Report"),
    PROFIT_LOSS("Profit & Loss"),
    PENDING_PAYMENTS("Pending Payments"),
    CANCELLATIONS("Cancellations"),
    TRIP_WISE_PROFIT("Trip-Wise Profit")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreHubScreen(
    state: FleetPulseUiState,
    onNavigateDrivers: () -> Unit,
    onNavigateAccounts: () -> Unit,
    onNavigatePayments: () -> Unit,
    onNavigateReports: () -> Unit,
    onNavigateNotifications: () -> Unit,
    onNavigateGmail: () -> Unit,
    onNavigateBackup: () -> Unit,
    onNavigateSettings: () -> Unit
) {
    val sem = LocalFleetSemanticColors.current
    val unread = state.notifications.count { !it.isRead }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("More & Business Tools", style = MaterialTheme.typography.headlineMedium)
            Text(
                "${state.profile.businessName} • ${state.currentAccount?.role ?: "OWNER"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
        }

        item { SectionHeader("Operations & Accounting") }
        item {
            MoreMenuRow("Drivers", "${state.drivers.size} drivers • Licences & payouts", Icons.Default.Badge, sem.success, onNavigateDrivers, "more_drivers")
        }
        item {
            MoreMenuRow("Income & Expenses", "Ledger, shared expenses & audit log", Icons.Default.ReceiptLong, MaterialTheme.colorScheme.primary, onNavigateAccounts, "more_accounts")
        }
        item {
            MoreMenuRow("Payments", "Customer receipts & driver payouts", Icons.Default.Payments, sem.warning, onNavigatePayments, "more_payments")
        }
        item {
            MoreMenuRow("Reports & Analytics", "13 business reports • PDF, Excel, CSV", Icons.Default.Assessment, sem.infoIndigo, onNavigateReports, "more_reports")
        }
        item {
            MoreMenuRow(
                "Notifications & Reminders",
                if (unread > 0) "$unread unread alerts (expiries, pending dues)" else "All caught up",
                Icons.Default.NotificationsActive,
                if (unread > 0) sem.danger else MaterialTheme.colorScheme.primary,
                onNavigateNotifications,
                "more_notifications"
            )
        }

        item { Spacer(Modifier.height(4.dp)); SectionHeader("Cloud, Email & Settings") }
        item {
            MoreMenuRow("Gmail Integration", "Send receipts, summaries & reports", Icons.Default.Email, MaterialTheme.colorScheme.primary, onNavigateGmail, "more_gmail")
        }
        item {
            MoreMenuRow("Google Drive Backup", "Last backup: ${state.settings.lastBackupLabel}", Icons.Default.CloudUpload, sem.success, onNavigateBackup, "more_backup")
        }
        item {
            MoreMenuRow("Business Profile & Settings", "Logo, theme, currency, passwords & staff", Icons.Default.Settings, MaterialTheme.colorScheme.onSurfaceVariant, onNavigateSettings, "more_settings")
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun MoreMenuRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    tag: String
) {
    FleetCard(onClick = onClick, modifier = Modifier.testTag(tag), contentPadding = PaddingValues(14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp), color = tint.copy(alpha = 0.12f)) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.padding(10.dp).size(22.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    state: FleetPulseUiState,
    onBack: () -> Unit,
    onLogEmail: (String, String, String, String) -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedKind by remember { mutableStateOf(ReportKind.PROFIT_LOSS) }

    val customerMap = remember(state.customers) { state.customers.associateBy { it.id } }
    val vehicleMap = remember(state.vehicles) { state.vehicles.associateBy { it.id } }
    val driverMap = remember(state.drivers) { state.drivers.associateBy { it.id } }

    val reportData = remember(selectedKind, state) {
        buildReportData(selectedKind, state, customerMap, vehicleMap, driverMap)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Reports & Analytics") },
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
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReportKind.entries.forEach { kind ->
                        FilterChip(
                            selected = selectedKind == kind,
                            onClick = { selectedKind = kind },
                            label = { Text(kind.title) }
                        )
                    }
                }
            }

            item {
                FleetCard {
                    Text(reportData.title, style = MaterialTheme.typography.titleLarge)
                    Text(reportData.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (reportData.summary.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        reportData.summary.forEach { line ->
                            Text(line, style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily))
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Export & Share", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                val (_, uri) = PdfAndExportManager.generateReportPdf(
                                    context, state.profile, reportData.title, reportData.subtitle,
                                    reportData.headers, reportData.rows, reportData.summary
                                )
                                SharingAndMapsHelper.shareFile(context, uri, "application/pdf", reportData.title)
                                onFeedback("PDF exported")
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("PDF") }
                        OutlinedButton(
                            onClick = {
                                val (_, uri) = PdfAndExportManager.exportExcelXmlReport(
                                    context, reportData.title, reportData.title, reportData.headers, reportData.rows
                                )
                                SharingAndMapsHelper.shareFile(context, uri, "application/vnd.ms-excel", reportData.title)
                                onFeedback("Excel (.xls) exported")
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Excel") }
                        OutlinedButton(
                            onClick = {
                                val (_, uri) = PdfAndExportManager.exportCsvReport(
                                    context, reportData.title, reportData.headers, reportData.rows
                                )
                                SharingAndMapsHelper.shareFile(context, uri, "text/csv", reportData.title)
                                onFeedback("CSV exported")
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("CSV") }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                val (_, uri) = PdfAndExportManager.generateReportPdf(
                                    context, state.profile, reportData.title, reportData.subtitle,
                                    reportData.headers, reportData.rows, reportData.summary
                                )
                                SharingAndMapsHelper.shareFile(context, uri, "application/pdf", reportData.title, preferWhatsApp = true)
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Share WhatsApp") }
                        OutlinedButton(
                            onClick = {
                                val (file, uri) = PdfAndExportManager.generateReportPdf(
                                    context, state.profile, reportData.title, reportData.subtitle,
                                    reportData.headers, reportData.rows, reportData.summary
                                )
                                val body = buildString {
                                    appendLine("${state.profile.businessName} - ${reportData.title}")
                                    appendLine(reportData.subtitle)
                                    reportData.summary.forEach { appendLine(it) }
                                }
                                if (SharingAndMapsHelper.openEmailComposer(
                                        context, state.profile.email, reportData.title, body, uri
                                    )
                                ) {
                                    onLogEmail(state.profile.email, reportData.title, body, file.name)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Send Gmail") }
                    }
                }
            }

            if (reportData.rows.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Outlined.Assessment,
                        title = "No Records in Report",
                        subtitle = "Records matching this report will appear here automatically."
                    )
                }
            } else {
                items(reportData.rows) { row ->
                    FleetCard(contentPadding = PaddingValues(12.dp)) {
                        reportData.headers.forEachIndexed { idx, header ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(header, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    row.getOrElse(idx) { "-" },
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = if (idx == 0) FontWeight.SemiBold else FontWeight.Normal)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class BuiltReport(
    val title: String,
    val subtitle: String,
    val headers: List<String>,
    val rows: List<List<String>>,
    val summary: List<String>
)

private fun buildReportData(
    kind: ReportKind,
    state: FleetPulseUiState,
    customerMap: Map<Long, com.example.data.local.CustomerEntity>,
    vehicleMap: Map<Long, com.example.data.local.VehicleEntity>,
    driverMap: Map<Long, com.example.data.local.DriverEntity>
): BuiltReport {
    val now = System.currentTimeMillis()
    val dayStart = Formatters.startOfDayMillis(now)
    val weekStart = now - 7L * 24 * 60 * 60 * 1000L
    val monthStart = Formatters.startOfMonthMillis(now)
    val yearStart = Formatters.startOfYearMillis(now)

    fun bookingRows(list: List<com.example.data.local.BookingEntity>): List<List<String>> = list.map { b ->
        val bd = state.tripBreakdowns[b.id]
        listOf(
            b.bookingCode,
            Formatters.formatDate(b.pickupDateMillis),
            customerMap[b.customerId]?.fullName ?: "-",
            vehicleMap[b.vehicleId]?.registrationNumber ?: "-",
            b.status,
            Formatters.formatInr(bd?.netBookingRevenue ?: b.totalAmount),
            Formatters.formatInr(bd?.netTripProfit ?: 0.0)
        )
    }

    return when (kind) {
        ReportKind.DAILY_BOOKING, ReportKind.WEEKLY_BOOKING, ReportKind.MONTHLY_BOOKING, ReportKind.YEARLY_BOOKING -> {
            val cutoff = when (kind) {
                ReportKind.DAILY_BOOKING -> dayStart
                ReportKind.WEEKLY_BOOKING -> weekStart
                ReportKind.MONTHLY_BOOKING -> monthStart
                else -> yearStart
            }
            val list = state.bookings.filter { it.pickupDateMillis >= cutoff }
            val rev = list.filter { it.status != BookingStatus.CANCELLED.name }.sumOf { state.tripBreakdowns[it.id]?.netBookingRevenue ?: 0.0 }
            val prof = list.sumOf { state.tripBreakdowns[it.id]?.netTripProfit ?: 0.0 }
            BuiltReport(
                title = "${kind.title} Report",
                subtitle = "From ${Formatters.formatDate(cutoff)} to ${Formatters.formatDate(now)}",
                headers = listOf("Booking ID", "Pickup", "Customer", "Vehicle", "Status", "Revenue", "Profit"),
                rows = bookingRows(list),
                summary = listOf("Bookings: ${list.size}", "Revenue: ${Formatters.formatInr(rev)}", "Net Profit: ${Formatters.formatInr(prof)}")
            )
        }
        ReportKind.CUSTOMER_WISE -> {
            val rows = state.customers.map { c ->
                val bs = state.bookings.filter { it.customerId == c.id }
                val rev = bs.filter { it.status != BookingStatus.CANCELLED.name }.sumOf { state.tripBreakdowns[it.id]?.netBookingRevenue ?: 0.0 }
                val paid = bs.sumOf { state.tripBreakdowns[it.id]?.totalCustomerReceived ?: 0.0 }
                val pend = bs.sumOf { state.tripBreakdowns[it.id]?.remainingCustomerBalance ?: 0.0 }
                listOf(c.customerCode, c.fullName, c.mobile, "${bs.size}", Formatters.formatInr(rev), Formatters.formatInr(paid), Formatters.formatInr(pend))
            }
            BuiltReport("Customer-Wise Report", "${rows.size} customers", listOf("ID", "Customer", "Mobile", "Trips", "Revenue", "Paid", "Pending"), rows, listOf("Total Pending: ${Formatters.formatInr(state.dashboardMetrics.customerPendingPayments)}"))
        }
        ReportKind.DRIVER_WISE -> {
            val rows = state.drivers.map { d ->
                val bs = state.bookings.filter { it.driverId == d.id }
                val earn = bs.sumOf { state.tripBreakdowns[it.id]?.driverCharges ?: 0.0 }
                val paid = bs.sumOf { state.tripBreakdowns[it.id]?.driverPaid ?: 0.0 }
                val pend = bs.sumOf { state.tripBreakdowns[it.id]?.driverPending ?: 0.0 }
                listOf(d.driverCode, d.fullName, d.mobile, "${bs.size}", Formatters.formatInr(earn), Formatters.formatInr(paid), Formatters.formatInr(pend))
            }
            BuiltReport("Driver-Wise Report", "${rows.size} drivers", listOf("ID", "Driver", "Mobile", "Trips", "Charges", "Paid", "Pending"), rows, listOf("Driver Pending: ${Formatters.formatInr(state.dashboardMetrics.driverPendingPayments)}"))
        }
        ReportKind.VEHICLE_WISE -> {
            val rows = state.vehicles.map { v ->
                val bs = state.bookings.filter { it.vehicleId == v.id }
                val rev = bs.filter { it.status != BookingStatus.CANCELLED.name }.sumOf { state.tripBreakdowns[it.id]?.netBookingRevenue ?: 0.0 }
                val exp = bs.sumOf { state.tripBreakdowns[it.id]?.totalTripExpenses ?: 0.0 }
                val prof = bs.sumOf { state.tripBreakdowns[it.id]?.netTripProfit ?: 0.0 }
                listOf(v.registrationNumber, "${v.carName} ${v.model}", "${bs.size}", Formatters.formatInr(rev), Formatters.formatInr(exp), Formatters.formatInr(prof))
            }
            BuiltReport("Vehicle-Wise Report", "${rows.size} vehicles", listOf("Reg No.", "Vehicle", "Trips", "Revenue", "Expenses", "Profit"), rows, emptyList())
        }
        ReportKind.INCOME -> {
            val inc = state.transactions.filter { it.type == TransactionType.INCOME.name }
            val rows = inc.map { listOf(it.transactionCode, Formatters.formatDate(it.dateMillis), it.category, it.description, it.paymentMethod, Formatters.formatInr(it.amount)) }
            BuiltReport("Income Report", "${inc.size} entries", listOf("ID", "Date", "Category", "Description", "Method", "Amount"), rows, listOf("Logged Income: ${Formatters.formatInr(inc.sumOf { it.amount })}"))
        }
        ReportKind.EXPENSE -> {
            val exp = state.transactions.filter { it.type == TransactionType.EXPENSE.name }
            val rows = exp.map { listOf(it.transactionCode, Formatters.formatDate(it.dateMillis), it.category, it.description, it.paymentMethod, Formatters.formatInr(it.amount)) }
            BuiltReport("Expense Report", "${exp.size} entries", listOf("ID", "Date", "Category", "Description", "Method", "Amount"), rows, listOf("Logged Expenses: ${Formatters.formatInr(exp.sumOf { it.amount })}"))
        }
        ReportKind.PROFIT_LOSS -> {
            val m = state.dashboardMetrics
            val rows = listOf(
                listOf("Total Revenue", Formatters.formatInr(m.totalRevenue, true)),
                listOf("Total Cash Collected", Formatters.formatInr(m.totalCashReceived, true)),
                listOf("Total Expenses", Formatters.formatInr(m.totalExpenses, true)),
                listOf("Commission Earned", Formatters.formatInr(m.totalCommissionEarned, true)),
                listOf("Customer Pending Dues", Formatters.formatInr(m.customerPendingPayments, true)),
                listOf("Driver Pending Dues", Formatters.formatInr(m.driverPendingPayments, true)),
                listOf("Net Business Profit", Formatters.formatInr(m.totalProfit, true))
            )
            BuiltReport(
                "Profit & Loss Report",
                "Generated ${Formatters.formatDate(now)}",
                listOf("Metric", "Amount (INR)"),
                rows,
                listOf("Revenue: ${Formatters.formatInr(m.totalRevenue)}", "Expenses: ${Formatters.formatInr(m.totalExpenses)}", "Net Profit: ${Formatters.formatInr(m.totalProfit)}")
            )
        }
        ReportKind.PENDING_PAYMENTS -> {
            val pendingList = state.bookings.filter { (state.tripBreakdowns[it.id]?.remainingCustomerBalance ?: 0.0) > 0.0 }
            val rows = pendingList.map { b ->
                val bd = state.tripBreakdowns[b.id]!!
                listOf(b.bookingCode, customerMap[b.customerId]?.fullName ?: "-", customerMap[b.customerId]?.mobile ?: "-", Formatters.formatInr(bd.netBookingRevenue), Formatters.formatInr(bd.totalCustomerReceived), Formatters.formatInr(bd.remainingCustomerBalance))
            }
            BuiltReport("Pending Payment Report", "${rows.size} bookings with dues", listOf("Booking ID", "Customer", "Mobile", "Total", "Paid", "Balance"), rows, listOf("Total Customer Pending: ${Formatters.formatInr(state.dashboardMetrics.customerPendingPayments)}"))
        }
        ReportKind.CANCELLATIONS -> {
            val cancelled = state.bookings.filter { it.status == BookingStatus.CANCELLED.name }
            val rows = cancelled.map { b ->
                listOf(b.bookingCode, Formatters.formatDate(b.pickupDateMillis), customerMap[b.customerId]?.fullName ?: "-", b.cancellationReason.ifBlank { "-" }, Formatters.formatInr(b.refundAmount))
            }
            BuiltReport("Cancellation Report", "${cancelled.size} cancelled trips", listOf("Booking ID", "Date", "Customer", "Reason", "Refund"), rows, emptyList())
        }
        ReportKind.TRIP_WISE_PROFIT -> {
            val rows = state.bookings.map { b ->
                val bd = state.tripBreakdowns[b.id]!!
                listOf(
                    b.bookingCode,
                    customerMap[b.customerId]?.fullName ?: "-",
                    vehicleMap[b.vehicleId]?.registrationNumber ?: "-",
                    driverMap[b.driverId ?: -1L]?.fullName ?: "-",
                    Formatters.formatInr(bd.netBookingRevenue),
                    Formatters.formatInr(bd.totalTripExpenses),
                    Formatters.formatInr(bd.netTripProfit)
                )
            }
            BuiltReport(
                "Trip-Wise Profit Report",
                "${rows.size} trips",
                listOf("Booking ID", "Customer", "Vehicle", "Driver", "Revenue", "Expenses", "Net Profit"),
                rows,
                listOf("Total Trip Profit: ${Formatters.formatInr(state.bookings.sumOf { state.tripBreakdowns[it.id]?.netTripProfit ?: 0.0 })}")
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    state: FleetPulseUiState,
    onBack: () -> Unit,
    onMarkRead: (Long) -> Unit,
    onMarkAllRead: () -> Unit,
    onClearRead: () -> Unit
) {
    val sem = LocalFleetSemanticColors.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Notifications & Reminders") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                actions = {
                    TextButton(onClick = onMarkAllRead) { Text("Mark All Read") }
                    TextButton(onClick = onClearRead) { Text("Clear Read") }
                }
            )
        }
    ) { padding ->
        if (state.notifications.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                EmptyStateView(
                    icon = Icons.Outlined.NotificationsNone,
                    title = "No Alerts Right Now",
                    subtitle = "Expiry reminders, booking updates, pending payment alerts, and backup logs appear here."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.notifications, key = { it.id }) { item ->
                    FleetCard(onClick = { onMarkRead(item.id) }) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            StatusBadge(item.type, if (item.type == NotificationType.EXPIRY.name) BadgeTone.DANGER else BadgeTone.PRIMARY)
                            if (!item.isRead) {
                                StatusBadge("Unread", BadgeTone.WARNING)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(item.title, style = MaterialTheme.typography.titleSmall)
                        Text(item.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Formatters.formatDateTime(item.createdAtMillis), style = MaterialTheme.typography.labelSmall, color = sem.mutedText)
                    }
                }
            }
        }
    }
}
