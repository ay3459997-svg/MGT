package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "users",
    indices = [Index(value = ["email"], unique = true)]
)
data class BusinessAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val fullName: String,
    val email: String,
    val phone: String,
    val role: String = "OWNER",
    val passwordHash: String,
    val passwordSalt: String,
    val isActive: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "business_profiles")
data class BusinessProfileEntity(
    @PrimaryKey val id: Long = 1L,
    val businessName: String = "MG TRAVELS",
    val ownerName: String = "",
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val logoUri: String? = null,
    val gstNumber: String = "",
    val currencySymbol: String = "₹",
    val dateFormat: String = "DD/MM/YYYY",
    val whatsAppFooterNote: String = "Thank you for riding with us!",
    val autoSendBookingConfirmEmail: Boolean = false,
    val autoSendPaymentReceiptEmail: Boolean = false,
    val autoSendDailySummaryEmail: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "customers",
    indices = [
        Index(value = ["customerCode"], unique = true),
        Index(value = ["mobile"])
    ]
)
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val customerCode: String,
    val fullName: String,
    val mobile: String,
    val altMobile: String = "",
    val email: String = "",
    val address: String = "",
    val city: String = "",
    val state: String = "",
    val pinCode: String = "",
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "vehicles",
    indices = [
        Index(value = ["vehicleCode"], unique = true),
        Index(value = ["registrationNumber"], unique = true)
    ]
)
data class VehicleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val vehicleCode: String,
    val carName: String,
    val model: String,
    val registrationNumber: String,
    val category: String = "SEDAN",
    val fuelType: String = "DIESEL",
    val seatingCapacity: Int = 4,
    val ownershipType: String = "OWNED",
    val perDayPrice: Double = 0.0,
    val perKmRate: Double = 0.0,
    val fixedTripRate: Double = 0.0,
    val insuranceExpiryMillis: Long? = null,
    val fitnessExpiryMillis: Long? = null,
    val permitExpiryMillis: Long? = null,
    val status: String = "AVAILABLE",
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "drivers",
    foreignKeys = [
        ForeignKey(
            entity = VehicleEntity::class,
            parentColumns = ["id"],
            childColumns = ["assignedVehicleId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["driverCode"], unique = true),
        Index(value = ["assignedVehicleId"])
    ]
)
data class DriverEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val driverCode: String,
    val fullName: String,
    val mobile: String,
    val altMobile: String = "",
    val licenseNumber: String,
    val licenseExpiryMillis: Long? = null,
    val address: String = "",
    val joiningDateMillis: Long = System.currentTimeMillis(),
    val salaryType: String = "PER_TRIP",
    val salaryOrCommissionRate: Double = 0.0,
    val assignedVehicleId: Long? = null,
    val availability: String = "AVAILABLE",
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "vehicle_documents",
    foreignKeys = [
        ForeignKey(
            entity = VehicleEntity::class,
            parentColumns = ["id"],
            childColumns = ["vehicleId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["vehicleId"])]
)
data class VehicleDocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val vehicleId: Long,
    val docType: String,
    val title: String,
    val fileUri: String,
    val expiryDateMillis: Long? = null,
    val notes: String = "",
    val uploadedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "driver_documents",
    foreignKeys = [
        ForeignKey(
            entity = DriverEntity::class,
            parentColumns = ["id"],
            childColumns = ["driverId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["driverId"])]
)
data class DriverDocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val driverId: Long,
    val docType: String,
    val title: String,
    val fileUri: String,
    val expiryDateMillis: Long? = null,
    val notes: String = "",
    val uploadedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "vehicle_maintenance",
    foreignKeys = [
        ForeignKey(
            entity = VehicleEntity::class,
            parentColumns = ["id"],
            childColumns = ["vehicleId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["vehicleId"])]
)
data class VehicleMaintenanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val vehicleId: Long,
    val serviceDateMillis: Long,
    val description: String,
    val cost: Double,
    val odometerKm: Int = 0,
    val workshopName: String = "",
    val nextServiceDateMillis: Long? = null,
    val notes: String = ""
)

@Entity(tableName = "saved_locations")
data class SavedLocationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val label: String,
    val locationName: String,
    val houseNo: String = "",
    val street: String = "",
    val area: String = "",
    val city: String = "",
    val state: String = "",
    val pinCode: String = "",
    val fullAddress: String,
    val mapsLink: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "bookings",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = DriverEntity::class,
            parentColumns = ["id"],
            childColumns = ["driverId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = VehicleEntity::class,
            parentColumns = ["id"],
            childColumns = ["vehicleId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["bookingCode"], unique = true),
        Index(value = ["customerId"]),
        Index(value = ["driverId"]),
        Index(value = ["vehicleId"]),
        Index(value = ["status"]),
        Index(value = ["pickupDateMillis"])
    ]
)
data class BookingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bookingCode: String,
    val customerId: Long,
    val driverId: Long? = null,
    val vehicleId: Long,
    val bookingDateMillis: Long = System.currentTimeMillis(),
    val pickupDateMillis: Long,
    val pickupTime: String = "09:00",
    val dropDateMillis: Long,
    val dropTime: String = "18:00",
    val tripType: String = "OUTSTATION",
    val totalKm: Double = 0.0,
    val estimatedTravelTime: String = "",
    val numDays: Int = 1,
    val specialInstructions: String = "",
    val status: String = "UPCOMING",
    val totalAmount: Double = 0.0,
    val discountAmount: Double = 0.0,
    val refundAmount: Double = 0.0,
    val driverCharges: Double = 0.0,
    val commissionAmount: Double = 0.0,
    val driverPaymentStatus: String = "PENDING",
    val cancellationReason: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "trip_locations",
    foreignKeys = [
        ForeignKey(
            entity = BookingEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookingId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["bookingId"])]
)
data class TripLocationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bookingId: Long,
    val pointType: String, // PICKUP or DROP
    val sequenceOrder: Int = 0,
    val locationName: String,
    val houseNo: String = "",
    val street: String = "",
    val area: String = "",
    val city: String = "",
    val state: String = "",
    val pinCode: String = "",
    val fullAddress: String,
    val mapsLink: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null
)

@Entity(
    tableName = "intermediate_stops",
    foreignKeys = [
        ForeignKey(
            entity = BookingEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookingId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["bookingId"])]
)
data class IntermediateStopEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bookingId: Long,
    val sequenceOrder: Int,
    val stopName: String,
    val fullAddress: String,
    val mapsLink: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null
)

@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(
            entity = BookingEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookingId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = DriverEntity::class,
            parentColumns = ["id"],
            childColumns = ["driverId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["paymentCode"], unique = true),
        Index(value = ["bookingId"]),
        Index(value = ["customerId"]),
        Index(value = ["driverId"])
    ]
)
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val paymentCode: String,
    val bookingId: Long? = null,
    val customerId: Long? = null,
    val driverId: Long? = null,
    val direction: String, // CUSTOMER_IN, DRIVER_OUT, REFUND
    val paymentType: String, // ADVANCE, PARTIAL, REMAINING, FULL, DRIVER_PAYOUT, REFUND
    val amount: Double,
    val paymentMethod: String = "UPI",
    val paymentDateMillis: Long = System.currentTimeMillis(),
    val referenceNumber: String = "",
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = BookingEntity::class,
            parentColumns = ["id"],
            childColumns = ["relatedBookingId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = VehicleEntity::class,
            parentColumns = ["id"],
            childColumns = ["relatedVehicleId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = DriverEntity::class,
            parentColumns = ["id"],
            childColumns = ["relatedDriverId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["transactionCode"], unique = true),
        Index(value = ["relatedBookingId"]),
        Index(value = ["relatedVehicleId"]),
        Index(value = ["relatedDriverId"]),
        Index(value = ["linkedPaymentId"])
    ]
)
data class AccountTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val transactionCode: String,
    val type: String, // INCOME or EXPENSE
    val category: String,
    val description: String,
    val amount: Double,
    val paymentMethod: String = "CASH",
    val dateMillis: Long = System.currentTimeMillis(),
    val relatedBookingId: Long? = null,
    val relatedVehicleId: Long? = null,
    val relatedDriverId: Long? = null,
    val linkedPaymentId: Long? = null,
    val isSharedBusinessExpense: Boolean = false,
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "financial_audit_logs")
data class FinancialAuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val entityType: String,
    val entityId: Long,
    val action: String,
    val summary: String,
    val amountImpact: Double = 0.0,
    val timestampMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "notifications")
data class NotificationItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: String,
    val title: String,
    val message: String,
    val relatedEntityType: String = "",
    val relatedEntityId: Long = 0L,
    val isRead: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "email_logs")
data class EmailLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val recipient: String,
    val subject: String,
    val bodyPreview: String,
    val attachmentName: String = "",
    val channel: String = "GMAIL_INTENT",
    val status: String = "OPENED_COMPOSER",
    val sentAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "backup_history")
data class BackupHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val backupName: String,
    val destination: String,
    val status: String,
    val recordCount: Int = 0,
    val sizeBytes: Long = 0L,
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)
