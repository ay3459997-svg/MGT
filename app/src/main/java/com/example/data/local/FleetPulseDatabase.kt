package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BusinessAccountEntity::class,
        BusinessProfileEntity::class,
        CustomerEntity::class,
        VehicleEntity::class,
        DriverEntity::class,
        VehicleDocumentEntity::class,
        DriverDocumentEntity::class,
        VehicleMaintenanceEntity::class,
        SavedLocationEntity::class,
        BookingEntity::class,
        TripLocationEntity::class,
        IntermediateStopEntity::class,
        PaymentEntity::class,
        AccountTransactionEntity::class,
        FinancialAuditLogEntity::class,
        NotificationItemEntity::class,
        EmailLogEntity::class,
        BackupHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class FleetPulseDatabase : RoomDatabase() {
    abstract fun businessAccountDao(): BusinessAccountDao
    abstract fun businessProfileDao(): BusinessProfileDao
    abstract fun customerDao(): CustomerDao
    abstract fun vehicleDao(): VehicleDao
    abstract fun driverDao(): DriverDao
    abstract fun vehicleDocumentDao(): VehicleDocumentDao
    abstract fun driverDocumentDao(): DriverDocumentDao
    abstract fun vehicleMaintenanceDao(): VehicleMaintenanceDao
    abstract fun savedLocationDao(): SavedLocationDao
    abstract fun bookingDao(): BookingDao
    abstract fun tripLocationDao(): TripLocationDao
    abstract fun intermediateStopDao(): IntermediateStopDao
    abstract fun paymentDao(): PaymentDao
    abstract fun accountTransactionDao(): AccountTransactionDao
    abstract fun financialAuditLogDao(): FinancialAuditLogDao
    abstract fun notificationDao(): NotificationDao
    abstract fun emailLogDao(): EmailLogDao
    abstract fun backupHistoryDao(): BackupHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: FleetPulseDatabase? = null

        fun getInstance(context: Context): FleetPulseDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FleetPulseDatabase::class.java,
                    "fleetpulse_database.db"
                )
                    .fallbackToDestructiveMigration(false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
