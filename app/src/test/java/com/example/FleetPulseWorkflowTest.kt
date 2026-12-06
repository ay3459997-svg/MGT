package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.*
import com.example.domain.*
import com.example.integrations.BackupCrypto
import com.example.integrations.PdfAndExportManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FleetPulseWorkflowTest {

    private lateinit var context: Context
    private lateinit var db: FleetPulseDatabase
    private lateinit var repo: FleetPulseRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, FleetPulseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = FleetPulseRepository(db)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun fullBusinessAccountingAndBackupRestoreWorkflow() = runTest {
        // 1. Create business account & verify login
        val accRes = repo.createBusinessAccount(
            businessName = "Apex Travels",
            ownerName = "Rajesh Kumar",
            email = "rajesh@apextravels.in",
            phone = "9876543210",
            password = "pass1234"
        )
        assertTrue(accRes.isSuccess)
        assertTrue(repo.loginAccount("rajesh@apextravels.in", "pass1234").isSuccess)
        assertTrue(repo.loginAccount("rajesh@apextravels.in", "wrong").isFailure)

        // 2. Add multiple vehicles & verify unique registration check
        val v1Id = repo.saveVehicle(
            VehicleEntity(
                vehicleCode = "", carName = "Innova Crysta", model = "2024",
                registrationNumber = "MH01AB1234", perDayPrice = 3500.0, perKmRate = 18.0
            )
        ).getOrThrow()
        val v2Id = repo.saveVehicle(
            VehicleEntity(
                vehicleCode = "", carName = "Swift Dzire", model = "2023",
                registrationNumber = "MH02CD5678", perDayPrice = 1800.0, perKmRate = 12.0
            )
        ).getOrThrow()
        assertTrue(
            repo.saveVehicle(
                VehicleEntity(vehicleCode = "", carName = "Dup", model = "2024", registrationNumber = "mh01ab1234")
            ).isFailure
        )

        // 3. Add customer & 4. Add driver
        val cId = repo.saveCustomer(
            CustomerEntity(customerCode = "", fullName = "Anil Mehta", mobile = "9811223344", email = "anil@example.com")
        ).getOrThrow()
        val dId = repo.saveDriver(
            DriverEntity(driverCode = "", fullName = "Suresh Yadav", mobile = "9988776655", licenseNumber = "MH01-2020001122")
        ).getOrThrow()

        // 5. Distance calculation & 6. Create booking with ₹5,000 fare, ₹1,000 driver charge, ₹1,500 advance
        val distKm = Formatters.haversineRoadDistanceKm(19.0760, 72.8777, 18.5204, 73.8567)
        assertTrue(distKm > 100.0)

        val today = Formatters.startOfDayMillis()
        val bookingId = repo.saveBooking(
            booking = BookingEntity(
                bookingCode = "",
                customerId = cId,
                driverId = dId,
                vehicleId = v1Id,
                pickupDateMillis = today,
                dropDateMillis = today,
                totalKm = distKm,
                totalAmount = 5000.0,
                driverCharges = 1000.0,
                commissionAmount = 250.0,
                status = BookingStatus.UPCOMING.name
            ),
            pickupLocations = listOf(TripLocationEntity(bookingId = 0, pointType = "PICKUP", locationName = "Mumbai Airport", fullAddress = "Terminal 2, Mumbai")),
            dropLocations = listOf(TripLocationEntity(bookingId = 0, pointType = "DROP", locationName = "Pune Station", fullAddress = "Pune Railway Station")),
            intermediateStops = listOf(IntermediateStopEntity(bookingId = 0, sequenceOrder = 0, stopName = "Lonavala", fullAddress = "Lonavala Exit")),
            initialAdvanceAmount = 1500.0,
            initialAdvanceMethod = PaymentMethod.UPI
        ).getOrThrow()

        // Vehicle should now be BOOKED automatically
        assertEquals(VehicleStatus.BOOKED.name, db.vehicleDao().getById(v1Id)?.status)

        // Overlapping booking on v1Id must be rejected!
        val overlapAttempt = repo.saveBooking(
            booking = BookingEntity(
                bookingCode = "", customerId = cId, vehicleId = v1Id,
                pickupDateMillis = today, dropDateMillis = today, totalAmount = 2000.0
            ),
            pickupLocations = listOf(TripLocationEntity(bookingId = 0, pointType = "PICKUP", locationName = "A", fullAddress = "Addr A")),
            dropLocations = listOf(TripLocationEntity(bookingId = 0, pointType = "DROP", locationName = "B", fullAddress = "Addr B")),
            intermediateStops = emptyList()
        )
        assertTrue(overlapAttempt.isFailure)

        // 7. Start trip -> vehicle becomes ON_TRIP
        assertTrue(repo.updateBookingStatus(bookingId, BookingStatus.ACTIVE).isSuccess)
        assertEquals(VehicleStatus.ON_TRIP.name, db.vehicleDao().getById(v1Id)?.status)

        // 8. Add fuel (₹800), toll (₹200), parking (₹100), other (₹200)
        repo.saveTransaction(AccountTransactionEntity(transactionCode = "", type = TransactionType.EXPENSE.name, category = ExpenseCategory.FUEL.name, description = "Diesel", amount = 800.0, relatedBookingId = bookingId)).getOrThrow()
        repo.saveTransaction(AccountTransactionEntity(transactionCode = "", type = TransactionType.EXPENSE.name, category = ExpenseCategory.TOLL.name, description = "Expressway Toll", amount = 200.0, relatedBookingId = bookingId)).getOrThrow()
        repo.saveTransaction(AccountTransactionEntity(transactionCode = "", type = TransactionType.EXPENSE.name, category = ExpenseCategory.PARKING.name, description = "Parking", amount = 100.0, relatedBookingId = bookingId)).getOrThrow()
        repo.saveTransaction(AccountTransactionEntity(transactionCode = "", type = TransactionType.EXPENSE.name, category = ExpenseCategory.OTHER_EXPENSES.name, description = "Water & Misc", amount = 200.0, relatedBookingId = bookingId)).getOrThrow()

        // 9. Complete booking -> vehicle returns to AVAILABLE
        assertTrue(repo.updateBookingStatus(bookingId, BookingStatus.COMPLETED).isSuccess)
        assertEquals(VehicleStatus.AVAILABLE.name, db.vehicleDao().getById(v1Id)?.status)

        // 10. Verify Trip Profit Calculator matches example: 5000 - (1000 + 800 + 300 + 200) = 2700
        val booking = db.bookingDao().getById(bookingId)!!
        val payments = db.paymentDao().getAllOnce()
        val transactions = db.accountTransactionDao().getAllOnce()
        val breakdown = ProfitCalculator.calculateTripProfit(booking, payments, transactions)
        assertEquals(5000.0, breakdown.netBookingRevenue, 0.01)
        assertEquals(1500.0, breakdown.totalCustomerReceived, 0.01)
        assertEquals(3500.0, breakdown.remainingCustomerBalance, 0.01)
        assertEquals(2300.0, breakdown.totalTripExpenses, 0.01)
        assertEquals(2700.0, breakdown.netTripProfit, 0.01)

        // 11. Record remaining ₹3,500 payment & verify balance becomes ₹0
        repo.recordPayment(
            PaymentEntity(
                paymentCode = "", bookingId = bookingId, customerId = cId,
                direction = PaymentDirection.CUSTOMER_IN.name, paymentType = PaymentType.REMAINING.name,
                amount = 3500.0, paymentMethod = PaymentMethod.GOOGLE_PAY.name
            )
        ).getOrThrow()
        val afterPayBreakdown = ProfitCalculator.calculateTripProfit(
            booking, db.paymentDao().getAllOnce(), db.accountTransactionDao().getAllOnce()
        )
        assertEquals(5000.0, afterPayBreakdown.totalCustomerReceived, 0.01)
        assertEquals(0.0, afterPayBreakdown.remainingCustomerBalance, 0.01)

        // 12. Generate PDF, CSV & Excel files
        val profile = db.businessProfileDao().getProfile()!!
        val (pdfFile, _) = PdfAndExportManager.generateBookingReceiptPdf(
            context, profile, booking, db.customerDao().getById(cId), db.vehicleDao().getById(v1Id),
            db.driverDao().getById(dId), db.tripLocationDao().getForBooking(bookingId),
            emptyList(), db.intermediateStopDao().getForBooking(bookingId), afterPayBreakdown
        )
        assertTrue(pdfFile.exists() && pdfFile.length() > 100L)

        // 13. Export encrypted backup, wipe DB, restore & verify exact state
        val (json, count) = repo.exportFullBackupJson()
        assertTrue(count >= 6)
        val encrypted = BackupCrypto.encrypt(json, "MySecret123")
        val decrypted = BackupCrypto.decryptIfNeeded(encrypted, "MySecret123")

        val db2 = Room.inMemoryDatabaseBuilder(context, FleetPulseDatabase::class.java).allowMainThreadQueries().build()
        val repo2 = FleetPulseRepository(db2)
        val restored = repo2.restoreFullBackupJson(decrypted).getOrThrow()
        assertTrue(restored >= 6)
        assertEquals(2, db2.vehicleDao().observeAll().first().size)
        assertEquals(1, db2.bookingDao().observeAll().first().size)
        val m2 = ProfitCalculator.computeDashboardMetrics(
            db2.bookingDao().getAllOnce(), db2.vehicleDao().getAllOnce(), db2.driverDao().getAllOnce(),
            db2.paymentDao().getAllOnce(), db2.accountTransactionDao().getAllOnce()
        )
        assertEquals(5000.0, m2.totalRevenue, 0.01)
        assertEquals(2700.0, m2.totalProfit, 0.01)
        assertEquals(0.0, m2.customerPendingPayments, 0.01)
        db2.close()
    }
}
