package com.example.domain

import com.example.data.local.AccountTransactionEntity
import com.example.data.local.BookingEntity
import com.example.data.local.DriverEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.VehicleEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max

data class TripProfitBreakdown(
    val bookingId: Long,
    val bookingCode: String,
    val bookingStatus: BookingStatus,
    val grossBookingAmount: Double,
    val discountAmount: Double,
    val netBookingRevenue: Double,
    val advancePaid: Double,
    val totalCustomerReceived: Double,
    val refundAmount: Double,
    val remainingCustomerBalance: Double,
    val driverCharges: Double,
    val driverPaid: Double,
    val driverPending: Double,
    val fuelExpenses: Double,
    val tollExpenses: Double,
    val parkingExpenses: Double,
    val foodAllowanceExpenses: Double,
    val maintenanceExpenses: Double,
    val otherTripExpenses: Double,
    val commissionEarned: Double,
    val totalTripExpenses: Double,
    val netTripProfit: Double
)

data class MonthlyChartPoint(
    val monthLabel: String,
    val income: Double,
    val expense: Double,
    val profit: Double
)

data class VehicleRevenuePoint(
    val vehicleLabel: String,
    val registrationNumber: String,
    val revenue: Double,
    val profit: Double
)

data class DashboardMetrics(
    val totalBookings: Int,
    val todaysBookings: Int,
    val upcomingBookings: Int,
    val activeBookings: Int,
    val completedBookings: Int,
    val cancelledBookings: Int,
    val totalRevenue: Double,
    val totalCashReceived: Double,
    val totalExpenses: Double,
    val totalProfit: Double,
    val totalCommissionEarned: Double,
    val customerPendingPayments: Double,
    val driverPendingPayments: Double,
    val totalVehicles: Int,
    val availableVehicles: Int,
    val vehiclesOnTrips: Int,
    val dailyIncome: Double,
    val monthlyIncome: Double,
    val monthlyExpenses: Double,
    val monthlyProfit: Double,
    val yearlyRevenue: Double,
    val monthlySeries: List<MonthlyChartPoint>,
    val vehicleRevenueSeries: List<VehicleRevenuePoint>
)

object ProfitCalculator {

    fun calculateTripProfit(
        booking: BookingEntity,
        allPayments: List<PaymentEntity>,
        allTransactions: List<AccountTransactionEntity>
    ): TripProfitBreakdown {
        val status = BookingStatus.entries.firstOrNull { it.name == booking.status }
            ?: BookingStatus.UPCOMING

        val bookingPayments = allPayments.filter { it.bookingId == booking.id }
        val bookingExpenses = allTransactions.filter {
            it.relatedBookingId == booking.id &&
                it.type == TransactionType.EXPENSE.name &&
                !it.isSharedBusinessExpense
        }

        val customerIn = bookingPayments
            .filter { it.direction == PaymentDirection.CUSTOMER_IN.name }
            .sumOf { it.amount }
        val advancePaid = bookingPayments
            .filter {
                it.direction == PaymentDirection.CUSTOMER_IN.name &&
                    it.paymentType == PaymentType.ADVANCE.name
            }
            .sumOf { it.amount }
        val refundsFromPayments = bookingPayments
            .filter { it.direction == PaymentDirection.REFUND.name }
            .sumOf { it.amount }
        val effectiveRefund = max(booking.refundAmount, refundsFromPayments)
        val netCashReceived = max(0.0, customerIn - effectiveRefund)

        val driverPaid = bookingPayments
            .filter { it.direction == PaymentDirection.DRIVER_OUT.name }
            .sumOf { it.amount }

        val fuel = bookingExpenses
            .filter { it.category == ExpenseCategory.FUEL.name }
            .sumOf { it.amount }
        val toll = bookingExpenses
            .filter { it.category == ExpenseCategory.TOLL.name }
            .sumOf { it.amount }
        val parking = bookingExpenses
            .filter { it.category == ExpenseCategory.PARKING.name }
            .sumOf { it.amount }
        val foodAllowance = bookingExpenses
            .filter { it.category == ExpenseCategory.FOOD_ALLOWANCE.name }
            .sumOf { it.amount }
        val maintenance = bookingExpenses
            .filter {
                it.category == ExpenseCategory.MAINTENANCE.name ||
                    it.category == ExpenseCategory.REPAIRS.name ||
                    it.category == ExpenseCategory.VEHICLE_CLEANING.name
            }
            .sumOf { it.amount }
        val loggedDriverExpense = bookingExpenses
            .filter { it.category == ExpenseCategory.DRIVER_PAYMENTS.name }
            .sumOf { it.amount }
        val otherTripExpenses = bookingExpenses
            .filter {
                it.category !in setOf(
                    ExpenseCategory.FUEL.name,
                    ExpenseCategory.TOLL.name,
                    ExpenseCategory.PARKING.name,
                    ExpenseCategory.FOOD_ALLOWANCE.name,
                    ExpenseCategory.MAINTENANCE.name,
                    ExpenseCategory.REPAIRS.name,
                    ExpenseCategory.VEHICLE_CLEANING.name,
                    ExpenseCategory.DRIVER_PAYMENTS.name
                )
            }
            .sumOf { it.amount }

        // Prevent double counting driver payments: use accrued booking.driverCharges if set,
        // or logged driver expense if higher (e.g., extra payout logged manually).
        val effectiveDriverCost = max(booking.driverCharges, loggedDriverExpense)
        val driverPending = max(0.0, effectiveDriverCost - driverPaid)

        // Rule 8: Cancelled bookings must not be counted as completed revenue.
        val netBookingRevenue = if (status == BookingStatus.CANCELLED) {
            0.0
        } else {
            max(0.0, booking.totalAmount - booking.discountAmount)
        }

        val remainingCustomerBalance = if (status == BookingStatus.CANCELLED) {
            0.0
        } else {
            max(0.0, netBookingRevenue - netCashReceived)
        }

        // If cancelled, any non-refunded retained cancellation fee offsets trip costs incurred
        val revenueForProfit = if (status == BookingStatus.CANCELLED) {
            netCashReceived
        } else {
            netBookingRevenue
        }

        val totalTripExpenses = effectiveDriverCost + fuel + toll + parking +
            foodAllowance + maintenance + otherTripExpenses

        val netTripProfit = revenueForProfit - totalTripExpenses

        return TripProfitBreakdown(
            bookingId = booking.id,
            bookingCode = booking.bookingCode,
            bookingStatus = status,
            grossBookingAmount = booking.totalAmount,
            discountAmount = booking.discountAmount,
            netBookingRevenue = netBookingRevenue,
            advancePaid = advancePaid,
            totalCustomerReceived = netCashReceived,
            refundAmount = effectiveRefund,
            remainingCustomerBalance = remainingCustomerBalance,
            driverCharges = effectiveDriverCost,
            driverPaid = driverPaid,
            driverPending = driverPending,
            fuelExpenses = fuel,
            tollExpenses = toll,
            parkingExpenses = parking,
            foodAllowanceExpenses = foodAllowance,
            maintenanceExpenses = maintenance,
            otherTripExpenses = otherTripExpenses,
            commissionEarned = if (status == BookingStatus.CANCELLED) 0.0 else booking.commissionAmount,
            totalTripExpenses = totalTripExpenses,
            netTripProfit = netTripProfit
        )
    }

    fun computeDashboardMetrics(
        bookings: List<BookingEntity>,
        vehicles: List<VehicleEntity>,
        drivers: List<DriverEntity>,
        payments: List<PaymentEntity>,
        transactions: List<AccountTransactionEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): DashboardMetrics {
        val dayStart = Formatters.startOfDayMillis(nowMillis)
        val dayEnd = Formatters.endOfDayMillis(nowMillis)
        val monthStart = Formatters.startOfMonthMillis(nowMillis)
        val yearStart = Formatters.startOfYearMillis(nowMillis)

        val breakdowns = bookings.associateBy({ it.id }) {
            calculateTripProfit(it, payments, transactions)
        }

        val nonCancelledBreakdowns = breakdowns.values.filter {
            it.bookingStatus != BookingStatus.CANCELLED
        }

        // Standalone non-booking incomes (Additional Income, Other Income, Commission etc. not tied to a booking)
        // Note: Payments linked to bookings are NOT duplicated in booking revenue; standalone INCOME transactions
        // with linkedPaymentId == null and relatedBookingId == null count as extra business income.
        val standaloneIncomes = transactions.filter {
            it.type == TransactionType.INCOME.name &&
                it.linkedPaymentId == null &&
                it.relatedBookingId == null
        }

        // Shared / standalone business expenses (exclude trip-linked expenses already counted in breakdown,
        // and exclude linkedPaymentId driver payouts that duplicate booking.driverCharges)
        val bookingIds = bookings.map { it.id }.toSet()
        val sharedOrStandaloneExpenses = transactions.filter { tx ->
            tx.type == TransactionType.EXPENSE.name &&
                (tx.isSharedBusinessExpense || tx.relatedBookingId == null || tx.relatedBookingId !in bookingIds) &&
                !(tx.category == ExpenseCategory.DRIVER_PAYMENTS.name && tx.relatedBookingId in bookingIds)
        }

        val bookingRevenue = nonCancelledBreakdowns.sumOf { it.netBookingRevenue } +
            breakdowns.values.filter { it.bookingStatus == BookingStatus.CANCELLED }.sumOf { it.totalCustomerReceived }
        val extraIncome = standaloneIncomes.sumOf { it.amount }
        val totalRevenue = bookingRevenue + extraIncome

        val totalCashReceived = payments
            .filter { it.direction == PaymentDirection.CUSTOMER_IN.name }
            .sumOf { it.amount } -
            payments
                .filter { it.direction == PaymentDirection.REFUND.name }
                .sumOf { it.amount } +
            extraIncome

        val tripExpensesTotal = breakdowns.values.sumOf { it.totalTripExpenses }
        val sharedExpensesTotal = sharedOrStandaloneExpenses.sumOf { it.amount }
        val totalExpenses = tripExpensesTotal + sharedExpensesTotal
        val totalProfit = totalRevenue - totalExpenses

        val totalCommissionEarned = nonCancelledBreakdowns.sumOf { it.commissionEarned } +
            standaloneIncomes.filter { it.category == IncomeCategory.COMMISSION_EARNED.name }.sumOf { it.amount }

        val customerPendingPayments = nonCancelledBreakdowns.sumOf { it.remainingCustomerBalance }
        val driverPendingPayments = breakdowns.values.sumOf { it.driverPending }

        // Time-bucketed income/expense/profit using cash + revenue dates
        fun bookingEventDate(b: BookingEntity): Long = b.pickupDateMillis

        val dailyBookingRev = bookings
            .filter { it.status != BookingStatus.CANCELLED.name && bookingEventDate(it) in dayStart..dayEnd }
            .sumOf { breakdowns[it.id]?.netBookingRevenue ?: 0.0 }
        val dailyExtraInc = standaloneIncomes
            .filter { it.dateMillis in dayStart..dayEnd }
            .sumOf { it.amount }
        val dailyIncome = dailyBookingRev + dailyExtraInc

        val monthlyBookingRev = bookings
            .filter { it.status != BookingStatus.CANCELLED.name && bookingEventDate(it) >= monthStart }
            .sumOf { breakdowns[it.id]?.netBookingRevenue ?: 0.0 }
        val monthlyExtraInc = standaloneIncomes
            .filter { it.dateMillis >= monthStart }
            .sumOf { it.amount }
        val monthlyIncome = monthlyBookingRev + monthlyExtraInc

        val monthlyTripExp = bookings
            .filter { bookingEventDate(it) >= monthStart }
            .sumOf { breakdowns[it.id]?.totalTripExpenses ?: 0.0 }
        val monthlySharedExp = sharedOrStandaloneExpenses
            .filter { it.dateMillis >= monthStart }
            .sumOf { it.amount }
        val monthlyExpenses = monthlyTripExp + monthlySharedExp
        val monthlyProfit = monthlyIncome - monthlyExpenses

        val yearlyRevenue = bookings
            .filter { it.status != BookingStatus.CANCELLED.name && bookingEventDate(it) >= yearStart }
            .sumOf { breakdowns[it.id]?.netBookingRevenue ?: 0.0 } +
            standaloneIncomes.filter { it.dateMillis >= yearStart }.sumOf { it.amount }

        // Last 6 months series
        val monthFormat = SimpleDateFormat("MMM", Locale.ENGLISH)
        val monthlySeries = (5 downTo 0).map { offset ->
            val calStart = Calendar.getInstance().apply {
                timeInMillis = monthStart
                add(Calendar.MONTH, -offset)
            }
            val start = calStart.timeInMillis
            val calEnd = Calendar.getInstance().apply {
                timeInMillis = start
                add(Calendar.MONTH, 1)
            }
            val end = calEnd.timeInMillis - 1L

            val inc = bookings
                .filter { it.status != BookingStatus.CANCELLED.name && bookingEventDate(it) in start..end }
                .sumOf { breakdowns[it.id]?.netBookingRevenue ?: 0.0 } +
                standaloneIncomes.filter { it.dateMillis in start..end }.sumOf { it.amount }

            val exp = bookings
                .filter { bookingEventDate(it) in start..end }
                .sumOf { breakdowns[it.id]?.totalTripExpenses ?: 0.0 } +
                sharedOrStandaloneExpenses.filter { it.dateMillis in start..end }.sumOf { it.amount }

            MonthlyChartPoint(
                monthLabel = monthFormat.format(Date(start)),
                income = inc,
                expense = exp,
                profit = inc - exp
            )
        }

        // Vehicle-wise revenue
        val vehicleMap = vehicles.associateBy { it.id }
        val vehicleRevenueSeries = bookings
            .groupBy { it.vehicleId }
            .mapNotNull { (vehicleId, vBookings) ->
                val v = vehicleMap[vehicleId] ?: return@mapNotNull null
                val rev = vBookings
                    .filter { it.status != BookingStatus.CANCELLED.name }
                    .sumOf { breakdowns[it.id]?.netBookingRevenue ?: 0.0 }
                val prof = vBookings.sumOf { breakdowns[it.id]?.netTripProfit ?: 0.0 }
                VehicleRevenuePoint(
                    vehicleLabel = "${v.carName} (${v.model})",
                    registrationNumber = v.registrationNumber,
                    revenue = rev,
                    profit = prof
                )
            }
            .sortedByDescending { it.revenue }
            .take(6)

        return DashboardMetrics(
            totalBookings = bookings.size,
            todaysBookings = bookings.count { it.pickupDateMillis in dayStart..dayEnd },
            upcomingBookings = bookings.count { it.status == BookingStatus.UPCOMING.name },
            activeBookings = bookings.count { it.status == BookingStatus.ACTIVE.name },
            completedBookings = bookings.count { it.status == BookingStatus.COMPLETED.name },
            cancelledBookings = bookings.count { it.status == BookingStatus.CANCELLED.name },
            totalRevenue = totalRevenue,
            totalCashReceived = max(0.0, totalCashReceived),
            totalExpenses = totalExpenses,
            totalProfit = totalProfit,
            totalCommissionEarned = totalCommissionEarned,
            customerPendingPayments = customerPendingPayments,
            driverPendingPayments = driverPendingPayments,
            totalVehicles = vehicles.size,
            availableVehicles = vehicles.count { it.status == VehicleStatus.AVAILABLE.name },
            vehiclesOnTrips = vehicles.count { it.status == VehicleStatus.ON_TRIP.name },
            dailyIncome = dailyIncome,
            monthlyIncome = monthlyIncome,
            monthlyExpenses = monthlyExpenses,
            monthlyProfit = monthlyProfit,
            yearlyRevenue = yearlyRevenue,
            monthlySeries = monthlySeries,
            vehicleRevenueSeries = vehicleRevenueSeries
        )
    }
}
