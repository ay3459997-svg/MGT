package com.example.domain

import java.security.MessageDigest
import java.security.SecureRandom
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class UserRole(val label: String) {
    OWNER("Owner"),
    MANAGER("Manager"),
    ACCOUNTANT("Accountant")
}

enum class VehicleCategory(val label: String) {
    HATCHBACK("Hatchback"),
    SEDAN("Sedan"),
    SUV("SUV"),
    MUV("MUV"),
    LUXURY("Luxury"),
    TRAVELLER("Traveller"),
    OTHER("Other")
}

enum class FuelType(val label: String) {
    PETROL("Petrol"),
    DIESEL("Diesel"),
    CNG("CNG"),
    ELECTRIC("Electric"),
    HYBRID("Hybrid")
}

enum class VehicleStatus(val label: String) {
    AVAILABLE("Available"),
    BOOKED("Booked"),
    ON_TRIP("On Trip"),
    MAINTENANCE("Maintenance"),
    INACTIVE("Inactive")
}

enum class OwnershipType(val label: String) {
    OWNED("Owned"),
    LEASED("Leased"),
    PARTNER("Partner / Attached")
}

enum class TripType(val label: String) {
    ONE_WAY("One Way"),
    ROUND_TRIP("Round Trip"),
    LOCAL("Local"),
    OUTSTATION("Outstation"),
    AIRPORT_TRANSFER("Airport Transfer"),
    CUSTOM("Custom Trip")
}

enum class BookingStatus(val label: String) {
    UPCOMING("Upcoming"),
    ACTIVE("Active"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled")
}

enum class DriverPaymentStatus(val label: String) {
    PENDING("Pending"),
    PARTIAL("Partial"),
    PAID("Paid")
}

enum class DriverAvailability(val label: String) {
    AVAILABLE("Available"),
    ON_TRIP("On Trip"),
    ON_LEAVE("On Leave"),
    INACTIVE("Inactive")
}

enum class SalaryType(val label: String) {
    FIXED_MONTHLY("Fixed Monthly"),
    PER_TRIP("Per Trip"),
    COMMISSION("Commission %"),
    DAILY_WAGE("Daily Wage")
}

enum class PaymentDirection(val label: String) {
    CUSTOMER_IN("Customer Receipt"),
    DRIVER_OUT("Driver Payout"),
    REFUND("Customer Refund")
}

enum class PaymentType(val label: String) {
    ADVANCE("Advance"),
    PARTIAL("Partial"),
    REMAINING("Remaining"),
    FULL("Full"),
    DRIVER_PAYOUT("Driver Payment"),
    REFUND("Refund")
}

enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    UPI("UPI"),
    GOOGLE_PAY("Google Pay"),
    PHONEPE("PhonePe"),
    BANK_TRANSFER("Bank Transfer"),
    OTHER("Other")
}

enum class TransactionType(val label: String) {
    INCOME("Income"),
    EXPENSE("Expense")
}

enum class IncomeCategory(val label: String) {
    BOOKING_INCOME("Booking Income"),
    ADVANCE_PAYMENT("Advance Payments"),
    REMAINING_PAYMENT("Remaining Payments"),
    ADDITIONAL_INCOME("Additional Income"),
    COMMISSION_EARNED("Commission Earned"),
    OTHER_INCOME("Other Income")
}

enum class ExpenseCategory(val label: String) {
    DRIVER_PAYMENTS("Driver Payments"),
    FUEL("Fuel"),
    MAINTENANCE("Maintenance"),
    REPAIRS("Repairs"),
    TOLL("Toll"),
    PARKING("Parking"),
    FOOD_ALLOWANCE("Food & Allowance"),
    INSURANCE("Insurance"),
    PERMIT_TAXES("Permit & Taxes"),
    VEHICLE_CLEANING("Vehicle Cleaning"),
    OFFICE_EXPENSES("Office Expenses"),
    OTHER_EXPENSES("Other Expenses")
}

enum class LocationPointType(val label: String) {
    PICKUP("Pickup"),
    DROP("Drop")
}

enum class ThemePreference(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Light Mode"),
    DARK("Dark Mode")
}

enum class BackupSchedule(val label: String) {
    MANUAL("Manual Only"),
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly")
}

enum class NotificationType(val label: String) {
    BOOKING("Booking"),
    PAYMENT("Payment"),
    EXPIRY("Document Expiry"),
    MAINTENANCE("Maintenance"),
    BACKUP("Backup")
}

object Formatters {
    private val inrLocale = Locale("en", "IN")

    fun formatInr(amount: Double, showDecimals: Boolean = false): String {
        val nf = NumberFormat.getCurrencyInstance(inrLocale).apply {
            minimumFractionDigits = if (showDecimals) 2 else 0
            maximumFractionDigits = if (showDecimals) 2 else 0
        }
        return nf.format(amount)
    }

    fun formatDate(millis: Long?): String {
        if (millis == null || millis <= 0L) return "Not Set"
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.ENGLISH)
        return sdf.format(Date(millis))
    }

    fun formatDateTime(millis: Long?): String {
        if (millis == null || millis <= 0L) return "Not Set"
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ENGLISH)
        return sdf.format(Date(millis))
    }

    fun parseDateDdMmYyyy(text: String): Long? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        return try {
            val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.ENGLISH).apply {
                isLenient = false
            }
            sdf.parse(trimmed)?.time
        } catch (_: Exception) {
            null
        }
    }

    fun startOfDayMillis(millis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun endOfDayMillis(millis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    fun startOfMonthMillis(millis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun startOfYearMillis(millis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.MONTH, Calendar.JANUARY)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun haversineRoadDistanceKm(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        // Apply 1.22 urban/highway road curvature factor over straight-line distance
        return ((r * c) * 1.22 * 10.0).roundToInt() / 10.0
    }

    fun estimateTravelTime(distanceKm: Double, avgSpeedKmh: Double = 45.0): String {
        if (distanceKm <= 0.0) return "—"
        val totalMinutes = ((distanceKm / avgSpeedKmh) * 60.0).roundToInt()
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours == 0 -> "${minutes} min"
            minutes == 0 -> "${hours} hr"
            else -> "${hours} hr ${minutes} min"
        }
    }
}

object SecurityUtils {
    fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPassword(password: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest("$salt:$password".toByteArray(Charsets.UTF_8))
        return hash.joinToString("") { "%02x".format(it) }
    }
}
