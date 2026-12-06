package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BusinessAccountDao {
    @Query("SELECT * FROM users ORDER BY createdAtMillis ASC")
    fun observeAll(): Flow<List<BusinessAccountEntity>>

    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun getByEmail(email: String): BusinessAccountEntity?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): BusinessAccountEntity?

    @Query("SELECT COUNT(*) FROM users")
    suspend fun countUsers(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(user: BusinessAccountEntity): Long

    @Update
    suspend fun update(user: BusinessAccountEntity)

    @Delete
    suspend fun delete(user: BusinessAccountEntity)
}

@Dao
interface BusinessProfileDao {
    @Query("SELECT * FROM business_profiles WHERE id = 1 LIMIT 1")
    fun observeProfile(): Flow<BusinessProfileEntity?>

    @Query("SELECT * FROM business_profiles WHERE id = 1 LIMIT 1")
    suspend fun getProfile(): BusinessProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: BusinessProfileEntity)
}

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers")
    suspend fun getAllOnce(): List<CustomerEntity>

    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CustomerEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(customer: CustomerEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReplace(customer: CustomerEntity): Long

    @Update
    suspend fun update(customer: CustomerEntity)

    @Delete
    suspend fun delete(customer: CustomerEntity)
}

@Dao
interface VehicleDao {
    @Query("SELECT * FROM vehicles ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<VehicleEntity>>

    @Query("SELECT * FROM vehicles")
    suspend fun getAllOnce(): List<VehicleEntity>

    @Query("SELECT * FROM vehicles WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): VehicleEntity?

    @Query("SELECT * FROM vehicles WHERE UPPER(registrationNumber) = UPPER(:regNo) AND id != :excludeId LIMIT 1")
    suspend fun findByRegNo(regNo: String, excludeId: Long = 0L): VehicleEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(vehicle: VehicleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReplace(vehicle: VehicleEntity): Long

    @Update
    suspend fun update(vehicle: VehicleEntity)

    @Delete
    suspend fun delete(vehicle: VehicleEntity)
}

@Dao
interface DriverDao {
    @Query("SELECT * FROM drivers ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<DriverEntity>>

    @Query("SELECT * FROM drivers")
    suspend fun getAllOnce(): List<DriverEntity>

    @Query("SELECT * FROM drivers WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DriverEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(driver: DriverEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReplace(driver: DriverEntity): Long

    @Update
    suspend fun update(driver: DriverEntity)

    @Delete
    suspend fun delete(driver: DriverEntity)
}

@Dao
interface VehicleDocumentDao {
    @Query("SELECT * FROM vehicle_documents ORDER BY uploadedAtMillis DESC")
    fun observeAll(): Flow<List<VehicleDocumentEntity>>

    @Query("SELECT * FROM vehicle_documents WHERE vehicleId = :vehicleId ORDER BY uploadedAtMillis DESC")
    fun observeForVehicle(vehicleId: Long): Flow<List<VehicleDocumentEntity>>

    @Query("SELECT * FROM vehicle_documents")
    suspend fun getAllOnce(): List<VehicleDocumentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(doc: VehicleDocumentEntity): Long

    @Delete
    suspend fun delete(doc: VehicleDocumentEntity)
}

@Dao
interface DriverDocumentDao {
    @Query("SELECT * FROM driver_documents ORDER BY uploadedAtMillis DESC")
    fun observeAll(): Flow<List<DriverDocumentEntity>>

    @Query("SELECT * FROM driver_documents")
    suspend fun getAllOnce(): List<DriverDocumentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(doc: DriverDocumentEntity): Long

    @Delete
    suspend fun delete(doc: DriverDocumentEntity)
}

@Dao
interface VehicleMaintenanceDao {
    @Query("SELECT * FROM vehicle_maintenance ORDER BY serviceDateMillis DESC")
    fun observeAll(): Flow<List<VehicleMaintenanceEntity>>

    @Query("SELECT * FROM vehicle_maintenance")
    suspend fun getAllOnce(): List<VehicleMaintenanceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: VehicleMaintenanceEntity): Long

    @Delete
    suspend fun delete(record: VehicleMaintenanceEntity)
}

@Dao
interface SavedLocationDao {
    @Query("SELECT * FROM saved_locations ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<SavedLocationEntity>>

    @Query("SELECT * FROM saved_locations")
    suspend fun getAllOnce(): List<SavedLocationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(location: SavedLocationEntity): Long

    @Update
    suspend fun update(location: SavedLocationEntity)

    @Delete
    suspend fun delete(location: SavedLocationEntity)
}

@Dao
interface BookingDao {
    @Query("SELECT * FROM bookings ORDER BY pickupDateMillis DESC, createdAtMillis DESC")
    fun observeAll(): Flow<List<BookingEntity>>

    @Query("SELECT * FROM bookings")
    suspend fun getAllOnce(): List<BookingEntity>

    @Query("SELECT * FROM bookings WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): BookingEntity?

    @Query(
        """
        SELECT * FROM bookings
        WHERE vehicleId = :vehicleId
          AND id != :excludeBookingId
          AND status IN ('UPCOMING', 'ACTIVE')
          AND pickupDateMillis <= :newDropMillis
          AND dropDateMillis >= :newPickupMillis
        """
    )
    suspend fun findOverlappingForVehicle(
        vehicleId: Long,
        newPickupMillis: Long,
        newDropMillis: Long,
        excludeBookingId: Long = 0L
    ): List<BookingEntity>

    @Query("SELECT COUNT(*) FROM bookings WHERE customerId = :customerId")
    suspend fun countForCustomer(customerId: Long): Int

    @Query("SELECT COUNT(*) FROM bookings WHERE vehicleId = :vehicleId")
    suspend fun countForVehicle(vehicleId: Long): Int

    @Query("SELECT * FROM bookings WHERE vehicleId = :vehicleId AND status IN ('UPCOMING', 'ACTIVE')")
    suspend fun getOpenBookingsForVehicle(vehicleId: Long): List<BookingEntity>

    @Query("SELECT * FROM bookings WHERE driverId = :driverId AND status = 'ACTIVE'")
    suspend fun getActiveBookingsForDriver(driverId: Long): List<BookingEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(booking: BookingEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReplace(booking: BookingEntity): Long

    @Update
    suspend fun update(booking: BookingEntity)

    @Delete
    suspend fun delete(booking: BookingEntity)
}

@Dao
interface TripLocationDao {
    @Query("SELECT * FROM trip_locations ORDER BY sequenceOrder ASC")
    fun observeAll(): Flow<List<TripLocationEntity>>

    @Query("SELECT * FROM trip_locations WHERE bookingId = :bookingId ORDER BY sequenceOrder ASC")
    suspend fun getForBooking(bookingId: Long): List<TripLocationEntity>

    @Query("SELECT * FROM trip_locations")
    suspend fun getAllOnce(): List<TripLocationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(locations: List<TripLocationEntity>)

    @Query("DELETE FROM trip_locations WHERE bookingId = :bookingId")
    suspend fun deleteForBooking(bookingId: Long)
}

@Dao
interface IntermediateStopDao {
    @Query("SELECT * FROM intermediate_stops ORDER BY sequenceOrder ASC")
    fun observeAll(): Flow<List<IntermediateStopEntity>>

    @Query("SELECT * FROM intermediate_stops WHERE bookingId = :bookingId ORDER BY sequenceOrder ASC")
    suspend fun getForBooking(bookingId: Long): List<IntermediateStopEntity>

    @Query("SELECT * FROM intermediate_stops")
    suspend fun getAllOnce(): List<IntermediateStopEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(stops: List<IntermediateStopEntity>)

    @Query("DELETE FROM intermediate_stops WHERE bookingId = :bookingId")
    suspend fun deleteForBooking(bookingId: Long)
}

@Dao
interface PaymentDao {
    @Query("SELECT * FROM payments ORDER BY paymentDateMillis DESC, createdAtMillis DESC")
    fun observeAll(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments")
    suspend fun getAllOnce(): List<PaymentEntity>

    @Query("SELECT * FROM payments WHERE bookingId = :bookingId")
    suspend fun getForBooking(bookingId: Long): List<PaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(payment: PaymentEntity): Long

    @Update
    suspend fun update(payment: PaymentEntity)

    @Delete
    suspend fun delete(payment: PaymentEntity)
}

@Dao
interface AccountTransactionDao {
    @Query("SELECT * FROM transactions ORDER BY dateMillis DESC, createdAtMillis DESC")
    fun observeAll(): Flow<List<AccountTransactionEntity>>

    @Query("SELECT * FROM transactions")
    suspend fun getAllOnce(): List<AccountTransactionEntity>

    @Query("SELECT * FROM transactions WHERE linkedPaymentId = :paymentId LIMIT 1")
    suspend fun getByLinkedPaymentId(paymentId: Long): AccountTransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transaction: AccountTransactionEntity): Long

    @Update
    suspend fun update(transaction: AccountTransactionEntity)

    @Delete
    suspend fun delete(transaction: AccountTransactionEntity)

    @Query("DELETE FROM transactions WHERE linkedPaymentId = :paymentId")
    suspend fun deleteByLinkedPaymentId(paymentId: Long)
}

@Dao
interface FinancialAuditLogDao {
    @Query("SELECT * FROM financial_audit_logs ORDER BY timestampMillis DESC LIMIT 200")
    fun observeAll(): Flow<List<FinancialAuditLogEntity>>

    @Query("SELECT * FROM financial_audit_logs")
    suspend fun getAllOnce(): List<FinancialAuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: FinancialAuditLogEntity): Long
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<NotificationItemEntity>>

    @Query("SELECT * FROM notifications")
    suspend fun getAllOnce(): List<NotificationItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: NotificationItemEntity): Long

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :id")
    suspend fun markRead(id: Long)

    @Query("UPDATE notifications SET isRead = 1")
    suspend fun markAllRead()

    @Delete
    suspend fun delete(item: NotificationItemEntity)

    @Query("DELETE FROM notifications WHERE isRead = 1")
    suspend fun clearRead()
}

@Dao
interface EmailLogDao {
    @Query("SELECT * FROM email_logs ORDER BY sentAtMillis DESC")
    fun observeAll(): Flow<List<EmailLogEntity>>

    @Query("SELECT * FROM email_logs")
    suspend fun getAllOnce(): List<EmailLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: EmailLogEntity): Long
}

@Dao
interface BackupHistoryDao {
    @Query("SELECT * FROM backup_history ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<BackupHistoryEntity>>

    @Query("SELECT * FROM backup_history")
    suspend fun getAllOnce(): List<BackupHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(history: BackupHistoryEntity): Long
}
