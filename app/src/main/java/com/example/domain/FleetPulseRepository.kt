package com.example.domain

import androidx.room.withTransaction
import com.example.data.local.*
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs

class FleetPulseRepository(
    private val db: FleetPulseDatabase
) {
    private val accountDao = db.businessAccountDao()
    private val profileDao = db.businessProfileDao()
    private val customerDao = db.customerDao()
    private val vehicleDao = db.vehicleDao()
    private val driverDao = db.driverDao()
    private val vehicleDocDao = db.vehicleDocumentDao()
    private val driverDocDao = db.driverDocumentDao()
    private val maintenanceDao = db.vehicleMaintenanceDao()
    private val savedLocationDao = db.savedLocationDao()
    private val bookingDao = db.bookingDao()
    private val tripLocationDao = db.tripLocationDao()
    private val stopDao = db.intermediateStopDao()
    private val paymentDao = db.paymentDao()
    private val transactionDao = db.accountTransactionDao()
    private val auditDao = db.financialAuditLogDao()
    private val notificationDao = db.notificationDao()
    private val emailLogDao = db.emailLogDao()
    private val backupDao = db.backupHistoryDao()

    // Reactive streams
    fun observeAccounts(): Flow<List<BusinessAccountEntity>> = accountDao.observeAll()
    fun observeBusinessProfile(): Flow<BusinessProfileEntity?> = profileDao.observeProfile()
    fun observeCustomers(): Flow<List<CustomerEntity>> = customerDao.observeAll()
    fun observeVehicles(): Flow<List<VehicleEntity>> = vehicleDao.observeAll()
    fun observeDrivers(): Flow<List<DriverEntity>> = driverDao.observeAll()
    fun observeVehicleDocuments(): Flow<List<VehicleDocumentEntity>> = vehicleDocDao.observeAll()
    fun observeDriverDocuments(): Flow<List<DriverDocumentEntity>> = driverDocDao.observeAll()
    fun observeMaintenance(): Flow<List<VehicleMaintenanceEntity>> = maintenanceDao.observeAll()
    fun observeSavedLocations(): Flow<List<SavedLocationEntity>> = savedLocationDao.observeAll()
    fun observeBookings(): Flow<List<BookingEntity>> = bookingDao.observeAll()
    fun observeTripLocations(): Flow<List<TripLocationEntity>> = tripLocationDao.observeAll()
    fun observeIntermediateStops(): Flow<List<IntermediateStopEntity>> = stopDao.observeAll()
    fun observePayments(): Flow<List<PaymentEntity>> = paymentDao.observeAll()
    fun observeTransactions(): Flow<List<AccountTransactionEntity>> = transactionDao.observeAll()
    fun observeAuditLogs(): Flow<List<FinancialAuditLogEntity>> = auditDao.observeAll()
    fun observeNotifications(): Flow<List<NotificationItemEntity>> = notificationDao.observeAll()
    fun observeEmailLogs(): Flow<List<EmailLogEntity>> = emailLogDao.observeAll()
    fun observeBackupHistory(): Flow<List<BackupHistoryEntity>> = backupDao.observeAll()

    // Code Generators
    private fun generateUniqueCode(prefix: String, existingCodes: Set<String>): String {
        var counter = existingCodes.size + 1
        var candidate: String
        do {
            candidate = String.format(Locale.ENGLISH, "%s-%04d", prefix, counter)
            counter++
        } while (candidate in existingCodes)
        return candidate
    }

    // Auth & Accounts
    suspend fun hasAnyAccount(): Boolean = accountDao.countUsers() > 0

    suspend fun createBusinessAccount(
        businessName: String,
        ownerName: String,
        email: String,
        phone: String,
        password: String,
        role: UserRole = UserRole.OWNER
    ): Result<BusinessAccountEntity> = runCatching {
        val cleanEmail = email.trim().lowercase(Locale.ENGLISH)
        require(ownerName.isNotBlank()) { "Full name is required." }
        require(cleanEmail.contains("@")) { "Enter a valid email address." }
        require(password.length >= 4) { "Password must be at least 4 characters." }
        if (accountDao.getByEmail(cleanEmail) != null) {
            error("An account with this email already exists.")
        }
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashPassword(password, salt)
        db.withTransaction {
            val userId = accountDao.insert(
                BusinessAccountEntity(
                    fullName = ownerName.trim(),
                    email = cleanEmail,
                    phone = phone.trim(),
                    role = role.name,
                    passwordHash = hash,
                    passwordSalt = salt
                )
            )
            val existingProfile = profileDao.getProfile()
            if (existingProfile == null) {
                profileDao.upsert(
                    BusinessProfileEntity(
                        id = 1L,
                        businessName = businessName.ifBlank { "MG TRAVELS" }.trim(),
                        ownerName = ownerName.trim(),
                        phone = phone.trim(),
                        email = cleanEmail
                    )
                )
            }
            accountDao.getById(userId)!!
        }
    }

    suspend fun loginAccount(email: String, password: String): Result<BusinessAccountEntity> = runCatching {
        val cleanEmail = email.trim().lowercase(Locale.ENGLISH)
        val account = accountDao.getByEmail(cleanEmail)
            ?: error("No account found for $cleanEmail")
        if (!account.isActive) error("This staff account is deactivated.")
        val computedHash = SecurityUtils.hashPassword(password, account.passwordSalt)
        if (computedHash != account.passwordHash) {
            error("Incorrect password. Please try again.")
        }
        account
    }

    suspend fun changePassword(userId: Long, oldPassword: String, newPassword: String): Result<Unit> = runCatching {
        require(newPassword.length >= 4) { "New password must be at least 4 characters." }
        val user = accountDao.getById(userId) ?: error("Account not found.")
        val oldHash = SecurityUtils.hashPassword(oldPassword, user.passwordSalt)
        require(oldHash == user.passwordHash) { "Current password is incorrect." }
        val newSalt = SecurityUtils.generateSalt()
        val newHash = SecurityUtils.hashPassword(newPassword, newSalt)
        accountDao.update(user.copy(passwordHash = newHash, passwordSalt = newSalt))
    }

    suspend fun saveBusinessProfile(profile: BusinessProfileEntity): Result<Unit> = runCatching {
        require(profile.businessName.isNotBlank()) { "Business name is required." }
        profileDao.upsert(profile.copy(id = 1L, updatedAtMillis = System.currentTimeMillis()))
    }

    // Customers
    suspend fun saveCustomer(customer: CustomerEntity): Result<Long> = runCatching {
        require(customer.fullName.isNotBlank()) { "Customer name is required." }
        require(customer.mobile.trim().length >= 8) { "Enter a valid mobile number." }
        val now = System.currentTimeMillis()
        if (customer.id == 0L) {
            val codes = customerDao.getAllOnce().map { it.customerCode }.toSet()
            val code = generateUniqueCode("FP-CU", codes)
            customerDao.insert(
                customer.copy(
                    customerCode = code,
                    fullName = customer.fullName.trim(),
                    mobile = customer.mobile.trim(),
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
        } else {
            customerDao.update(
                customer.copy(
                    fullName = customer.fullName.trim(),
                    mobile = customer.mobile.trim(),
                    updatedAtMillis = now
                )
            )
            customer.id
        }
    }

    suspend fun deleteCustomer(customer: CustomerEntity): Result<Unit> = runCatching {
        val bookingCount = bookingDao.countForCustomer(customer.id)
        if (bookingCount > 0) {
            error("Customer has $bookingCount booking(s) on record. Delete or reassign those bookings first.")
        }
        customerDao.delete(customer)
    }

    // Vehicles
    suspend fun saveVehicle(vehicle: VehicleEntity): Result<Long> = runCatching {
        require(vehicle.carName.isNotBlank()) { "Car name is required." }
        val cleanReg = vehicle.registrationNumber.trim().uppercase(Locale.ENGLISH)
        require(cleanReg.isNotBlank()) { "Registration number is required." }
        val duplicate = vehicleDao.findByRegNo(cleanReg, vehicle.id)
        if (duplicate != null) {
            error("Registration number $cleanReg already exists on ${duplicate.carName}.")
        }
        val now = System.currentTimeMillis()
        if (vehicle.id == 0L) {
            val codes = vehicleDao.getAllOnce().map { it.vehicleCode }.toSet()
            val code = generateUniqueCode("FP-VH", codes)
            vehicleDao.insert(
                vehicle.copy(
                    vehicleCode = code,
                    registrationNumber = cleanReg,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
        } else {
            vehicleDao.update(
                vehicle.copy(
                    registrationNumber = cleanReg,
                    updatedAtMillis = now
                )
            )
            vehicle.id
        }
    }

    suspend fun deleteVehicle(vehicle: VehicleEntity): Result<Unit> = runCatching {
        val bookingCount = bookingDao.countForVehicle(vehicle.id)
        if (bookingCount > 0) {
            error("Vehicle ${vehicle.registrationNumber} is linked to $bookingCount booking(s). Mark it Inactive instead to preserve accounting history.")
        }
        vehicleDao.delete(vehicle)
    }

    suspend fun addVehicleDocument(doc: VehicleDocumentEntity): Result<Long> = runCatching {
        require(doc.title.isNotBlank()) { "Document title is required." }
        vehicleDocDao.insert(doc)
    }

    suspend fun deleteVehicleDocument(doc: VehicleDocumentEntity) = vehicleDocDao.delete(doc)

    suspend fun addMaintenanceRecord(
        record: VehicleMaintenanceEntity,
        alsoLogExpense: Boolean = true
    ): Result<Long> = runCatching {
        require(record.description.isNotBlank()) { "Maintenance description is required." }
        require(record.cost >= 0.0) { "Cost cannot be negative." }
        db.withTransaction {
            val id = maintenanceDao.insert(record)
            if (alsoLogExpense && record.cost > 0.0) {
                val txCodes = transactionDao.getAllOnce().map { it.transactionCode }.toSet()
                transactionDao.insert(
                    AccountTransactionEntity(
                        transactionCode = generateUniqueCode("FP-TX", txCodes),
                        type = TransactionType.EXPENSE.name,
                        category = ExpenseCategory.MAINTENANCE.name,
                        description = "Vehicle Service: ${record.description}",
                        amount = record.cost,
                        paymentMethod = PaymentMethod.CASH.name,
                        dateMillis = record.serviceDateMillis,
                        relatedVehicleId = record.vehicleId,
                        isSharedBusinessExpense = false,
                        notes = record.notes
                    )
                )
            }
            id
        }
    }

    suspend fun deleteMaintenanceRecord(record: VehicleMaintenanceEntity) = maintenanceDao.delete(record)

    // Drivers
    suspend fun saveDriver(driver: DriverEntity): Result<Long> = runCatching {
        require(driver.fullName.isNotBlank()) { "Driver name is required." }
        require(driver.mobile.trim().length >= 8) { "Enter a valid driver mobile number." }
        require(driver.licenseNumber.isNotBlank()) { "Driving licence number is required." }
        val now = System.currentTimeMillis()
        if (driver.id == 0L) {
            val codes = driverDao.getAllOnce().map { it.driverCode }.toSet()
            val code = generateUniqueCode("FP-DR", codes)
            driverDao.insert(
                driver.copy(
                    driverCode = code,
                    fullName = driver.fullName.trim(),
                    mobile = driver.mobile.trim(),
                    licenseNumber = driver.licenseNumber.trim().uppercase(Locale.ENGLISH),
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
        } else {
            driverDao.update(
                driver.copy(
                    fullName = driver.fullName.trim(),
                    mobile = driver.mobile.trim(),
                    licenseNumber = driver.licenseNumber.trim().uppercase(Locale.ENGLISH),
                    updatedAtMillis = now
                )
            )
            driver.id
        }
    }

    suspend fun deleteDriver(driver: DriverEntity): Result<Unit> = runCatching {
        driverDao.delete(driver)
    }

    suspend fun addDriverDocument(doc: DriverDocumentEntity): Result<Long> = runCatching {
        require(doc.title.isNotBlank()) { "Document title is required." }
        driverDocDao.insert(doc)
    }

    suspend fun deleteDriverDocument(doc: DriverDocumentEntity) = driverDocDao.delete(doc)

    // Saved Locations
    suspend fun saveLocation(location: SavedLocationEntity): Result<Long> = runCatching {
        require(location.locationName.isNotBlank() && location.fullAddress.isNotBlank()) {
            "Location name and address are required."
        }
        savedLocationDao.insert(location)
    }

    suspend fun deleteSavedLocation(location: SavedLocationEntity) = savedLocationDao.delete(location)

    // Bookings with overlap check, location saving, advance payment, and auto vehicle availability
    suspend fun saveBooking(
        booking: BookingEntity,
        pickupLocations: List<TripLocationEntity>,
        dropLocations: List<TripLocationEntity>,
        intermediateStops: List<IntermediateStopEntity>,
        initialAdvanceAmount: Double = 0.0,
        initialAdvanceMethod: PaymentMethod = PaymentMethod.UPI
    ): Result<Long> = runCatching {
        require(booking.customerId > 0L) { "Please select a customer." }
        require(booking.vehicleId > 0L) { "Please select a vehicle." }
        require(pickupLocations.isNotEmpty() && pickupLocations.first().fullAddress.isNotBlank()) {
            "Pickup address is required."
        }
        require(dropLocations.isNotEmpty() && dropLocations.first().fullAddress.isNotBlank()) {
            "Drop address is required."
        }
        require(booking.dropDateMillis >= booking.pickupDateMillis) {
            "Drop date cannot be earlier than pickup date."
        }
        require(booking.totalAmount >= 0.0) { "Total booking amount cannot be negative." }

        val statusEnum = BookingStatus.entries.firstOrNull { it.name == booking.status }
            ?: BookingStatus.UPCOMING

        // Rule 4: Prevent overlapping bookings for the same vehicle (if UPCOMING or ACTIVE)
        if (statusEnum == BookingStatus.UPCOMING || statusEnum == BookingStatus.ACTIVE) {
            val overlaps = bookingDao.findOverlappingForVehicle(
                vehicleId = booking.vehicleId,
                newPickupMillis = Formatters.startOfDayMillis(booking.pickupDateMillis),
                newDropMillis = Formatters.endOfDayMillis(booking.dropDateMillis),
                excludeBookingId = booking.id
            )
            if (overlaps.isNotEmpty()) {
                val conflict = overlaps.first()
                error(
                    "Vehicle is already booked (${conflict.bookingCode}) from " +
                        "${Formatters.formatDate(conflict.pickupDateMillis)} to " +
                        "${Formatters.formatDate(conflict.dropDateMillis)}."
                )
            }
        }

        val now = System.currentTimeMillis()
        db.withTransaction {
            val isNew = booking.id == 0L
            val previousBooking = if (!isNew) bookingDao.getById(booking.id) else null
            val bookingId = if (isNew) {
                val codes = bookingDao.getAllOnce().map { it.bookingCode }.toSet()
                val code = generateUniqueCode("FP-BK", codes)
                val insertedId = bookingDao.insert(
                    booking.copy(
                        bookingCode = code,
                        createdAtMillis = now,
                        updatedAtMillis = now
                    )
                )
                auditDao.insert(
                    FinancialAuditLogEntity(
                        entityType = "BOOKING",
                        entityId = insertedId,
                        action = "CREATED",
                        summary = "Created booking $code (${Formatters.formatInr(booking.totalAmount)})",
                        amountImpact = booking.totalAmount
                    )
                )
                notificationDao.insert(
                    NotificationItemEntity(
                        type = NotificationType.BOOKING.name,
                        title = "New Booking $code",
                        message = "Trip scheduled for ${Formatters.formatDate(booking.pickupDateMillis)} (${Formatters.formatInr(booking.totalAmount)})",
                        relatedEntityType = "BOOKING",
                        relatedEntityId = insertedId
                    )
                )
                insertedId
            } else {
                bookingDao.update(booking.copy(updatedAtMillis = now))
                if (previousBooking != null &&
                    (previousBooking.totalAmount != booking.totalAmount ||
                        previousBooking.status != booking.status ||
                        previousBooking.driverCharges != booking.driverCharges)
                ) {
                    auditDao.insert(
                        FinancialAuditLogEntity(
                            entityType = "BOOKING",
                            entityId = booking.id,
                            action = "UPDATED",
                            summary = "Updated ${booking.bookingCode}: Status ${previousBooking.status}->${booking.status}, Amount ${Formatters.formatInr(previousBooking.totalAmount)}->${Formatters.formatInr(booking.totalAmount)}",
                            amountImpact = booking.totalAmount - previousBooking.totalAmount
                        )
                    )
                }
                booking.id
            }

            // Replace route locations & intermediate stops
            tripLocationDao.deleteForBooking(bookingId)
            val allLocs = pickupLocations.mapIndexed { idx, loc ->
                loc.copy(id = 0L, bookingId = bookingId, pointType = LocationPointType.PICKUP.name, sequenceOrder = idx)
            } + dropLocations.mapIndexed { idx, loc ->
                loc.copy(id = 0L, bookingId = bookingId, pointType = LocationPointType.DROP.name, sequenceOrder = idx)
            }
            tripLocationDao.insertAll(allLocs)

            stopDao.deleteForBooking(bookingId)
            if (intermediateStops.isNotEmpty()) {
                stopDao.insertAll(
                    intermediateStops.mapIndexed { idx, stop ->
                        stop.copy(id = 0L, bookingId = bookingId, sequenceOrder = idx)
                    }
                )
            }

            // Record optional initial advance payment ONLY on new booking (Rule: avoid duplicate advance payments)
            if (isNew && initialAdvanceAmount > 0.0) {
                val pCodes = paymentDao.getAllOnce().map { it.paymentCode }.toSet()
                val pCode = generateUniqueCode("FP-PY", pCodes)
                val savedBooking = bookingDao.getById(bookingId)!!
                val paymentId = paymentDao.insert(
                    PaymentEntity(
                        paymentCode = pCode,
                        bookingId = bookingId,
                        customerId = booking.customerId,
                        direction = PaymentDirection.CUSTOMER_IN.name,
                        paymentType = PaymentType.ADVANCE.name,
                        amount = initialAdvanceAmount,
                        paymentMethod = initialAdvanceMethod.name,
                        paymentDateMillis = booking.bookingDateMillis,
                        notes = "Advance payment on ${savedBooking.bookingCode}"
                    )
                )
                val txCodes = transactionDao.getAllOnce().map { it.transactionCode }.toSet()
                transactionDao.insert(
                    AccountTransactionEntity(
                        transactionCode = generateUniqueCode("FP-TX", txCodes),
                        type = TransactionType.INCOME.name,
                        category = IncomeCategory.ADVANCE_PAYMENT.name,
                        description = "Advance for ${savedBooking.bookingCode}",
                        amount = initialAdvanceAmount,
                        paymentMethod = initialAdvanceMethod.name,
                        dateMillis = booking.bookingDateMillis,
                        relatedBookingId = bookingId,
                        relatedVehicleId = booking.vehicleId,
                        linkedPaymentId = paymentId
                    )
                )
            }

            syncVehicleAvailabilityInternal(booking.vehicleId)
            previousBooking?.vehicleId?.takeIf { it != booking.vehicleId }?.let {
                syncVehicleAvailabilityInternal(it)
            }
            booking.driverId?.let { syncDriverAvailabilityInternal(it) }
            previousBooking?.driverId?.takeIf { it != booking.driverId }?.let {
                syncDriverAvailabilityInternal(it)
            }
            bookingId
        }
    }

    suspend fun updateBookingStatus(
        bookingId: Long,
        newStatus: BookingStatus,
        cancellationReason: String = "",
        refundAmount: Double = 0.0
    ): Result<Unit> = runCatching {
        val booking = bookingDao.getById(bookingId) ?: error("Booking not found.")
        if (newStatus == BookingStatus.ACTIVE || newStatus == BookingStatus.UPCOMING) {
            val overlaps = bookingDao.findOverlappingForVehicle(
                vehicleId = booking.vehicleId,
                newPickupMillis = Formatters.startOfDayMillis(booking.pickupDateMillis),
                newDropMillis = Formatters.endOfDayMillis(booking.dropDateMillis),
                excludeBookingId = booking.id
            )
            if (overlaps.isNotEmpty()) {
                error("Cannot activate: vehicle has overlapping booking ${overlaps.first().bookingCode}.")
            }
        }
        db.withTransaction {
            val updated = booking.copy(
                status = newStatus.name,
                cancellationReason = if (newStatus == BookingStatus.CANCELLED) cancellationReason else booking.cancellationReason,
                refundAmount = if (newStatus == BookingStatus.CANCELLED) refundAmount else booking.refundAmount,
                updatedAtMillis = System.currentTimeMillis()
            )
            bookingDao.update(updated)
            if (newStatus == BookingStatus.CANCELLED && refundAmount > 0.0) {
                val pCodes = paymentDao.getAllOnce().map { it.paymentCode }.toSet()
                paymentDao.insert(
                    PaymentEntity(
                        paymentCode = generateUniqueCode("FP-PY", pCodes),
                        bookingId = booking.id,
                        customerId = booking.customerId,
                        direction = PaymentDirection.REFUND.name,
                        paymentType = PaymentType.REFUND.name,
                        amount = refundAmount,
                        paymentMethod = PaymentMethod.UPI.name,
                        paymentDateMillis = System.currentTimeMillis(),
                        notes = "Refund on cancelled booking ${booking.bookingCode}"
                    )
                )
            }
            auditDao.insert(
                FinancialAuditLogEntity(
                    entityType = "BOOKING",
                    entityId = booking.id,
                    action = "STATUS_${newStatus.name}",
                    summary = "${booking.bookingCode} marked ${newStatus.label}",
                    amountImpact = if (newStatus == BookingStatus.CANCELLED) -booking.totalAmount else 0.0
                )
            )
            notificationDao.insert(
                NotificationItemEntity(
                    type = NotificationType.BOOKING.name,
                    title = "Booking ${booking.bookingCode} ${newStatus.label}",
                    message = "Trip status updated to ${newStatus.label}",
                    relatedEntityType = "BOOKING",
                    relatedEntityId = booking.id
                )
            )
            syncVehicleAvailabilityInternal(booking.vehicleId)
            booking.driverId?.let { syncDriverAvailabilityInternal(it) }
        }
    }

    suspend fun deleteBooking(booking: BookingEntity): Result<Unit> = runCatching {
        db.withTransaction {
            auditDao.insert(
                FinancialAuditLogEntity(
                    entityType = "BOOKING",
                    entityId = booking.id,
                    action = "DELETED",
                    summary = "Deleted booking ${booking.bookingCode} (${Formatters.formatInr(booking.totalAmount)})",
                    amountImpact = -booking.totalAmount
                )
            )
            bookingDao.delete(booking)
            syncVehicleAvailabilityInternal(booking.vehicleId)
            booking.driverId?.let { syncDriverAvailabilityInternal(it) }
        }
    }

    private suspend fun syncVehicleAvailabilityInternal(vehicleId: Long) {
        val vehicle = vehicleDao.getById(vehicleId) ?: return
        if (vehicle.status == VehicleStatus.MAINTENANCE.name || vehicle.status == VehicleStatus.INACTIVE.name) {
            return
        }
        val openBookings = bookingDao.getOpenBookingsForVehicle(vehicleId)
        val newStatus = when {
            openBookings.any { it.status == BookingStatus.ACTIVE.name } -> VehicleStatus.ON_TRIP.name
            openBookings.any { it.status == BookingStatus.UPCOMING.name } -> VehicleStatus.BOOKED.name
            else -> VehicleStatus.AVAILABLE.name
        }
        if (vehicle.status != newStatus) {
            vehicleDao.update(vehicle.copy(status = newStatus, updatedAtMillis = System.currentTimeMillis()))
        }
    }

    private suspend fun syncDriverAvailabilityInternal(driverId: Long) {
        val driver = driverDao.getById(driverId) ?: return
        if (driver.availability == DriverAvailability.ON_LEAVE.name || driver.availability == DriverAvailability.INACTIVE.name) {
            return
        }
        val active = bookingDao.getActiveBookingsForDriver(driverId)
        val newStatus = if (active.isNotEmpty()) DriverAvailability.ON_TRIP.name else DriverAvailability.AVAILABLE.name
        if (driver.availability != newStatus) {
            driverDao.update(driver.copy(availability = newStatus, updatedAtMillis = System.currentTimeMillis()))
        }
    }

    // Payments
    suspend fun recordPayment(payment: PaymentEntity): Result<Long> = runCatching {
        require(payment.amount > 0.0) { "Payment amount must be greater than zero." }
        db.withTransaction {
            val codes = paymentDao.getAllOnce().map { it.paymentCode }.toSet()
            val pCode = generateUniqueCode("FP-PY", codes)
            val paymentId = paymentDao.insert(payment.copy(paymentCode = pCode))

            val txCodes = transactionDao.getAllOnce().map { it.transactionCode }.toSet()
            val txCode = generateUniqueCode("FP-TX", txCodes)

            when (payment.direction) {
                PaymentDirection.CUSTOMER_IN.name -> {
                    val cat = when (payment.paymentType) {
                        PaymentType.ADVANCE.name -> IncomeCategory.ADVANCE_PAYMENT.name
                        PaymentType.REMAINING.name -> IncomeCategory.REMAINING_PAYMENT.name
                        else -> IncomeCategory.BOOKING_INCOME.name
                    }
                    transactionDao.insert(
                        AccountTransactionEntity(
                            transactionCode = txCode,
                            type = TransactionType.INCOME.name,
                            category = cat,
                            description = "${payment.paymentType} payment ($pCode)",
                            amount = payment.amount,
                            paymentMethod = payment.paymentMethod,
                            dateMillis = payment.paymentDateMillis,
                            relatedBookingId = payment.bookingId,
                            linkedPaymentId = paymentId,
                            notes = payment.notes
                        )
                    )
                }
                PaymentDirection.DRIVER_OUT.name -> {
                    transactionDao.insert(
                        AccountTransactionEntity(
                            transactionCode = txCode,
                            type = TransactionType.EXPENSE.name,
                            category = ExpenseCategory.DRIVER_PAYMENTS.name,
                            description = "Driver payout ($pCode)",
                            amount = payment.amount,
                            paymentMethod = payment.paymentMethod,
                            dateMillis = payment.paymentDateMillis,
                            relatedBookingId = payment.bookingId,
                            relatedDriverId = payment.driverId,
                            linkedPaymentId = paymentId,
                            notes = payment.notes
                        )
                    )
                    // Update booking driverPaymentStatus if linked
                    payment.bookingId?.let { bId ->
                        val booking = bookingDao.getById(bId)
                        if (booking != null) {
                            val totalPaid = paymentDao.getForBooking(bId)
                                .filter { it.direction == PaymentDirection.DRIVER_OUT.name }
                                .sumOf { it.amount }
                            val newDriverStatus = when {
                                booking.driverCharges <= 0.0 || totalPaid >= booking.driverCharges -> DriverPaymentStatus.PAID.name
                                totalPaid > 0.0 -> DriverPaymentStatus.PARTIAL.name
                                else -> DriverPaymentStatus.PENDING.name
                            }
                            bookingDao.update(booking.copy(driverPaymentStatus = newDriverStatus))
                        }
                    }
                }
                PaymentDirection.REFUND.name -> {
                    // Refund logged in payments; audit tracks it without double-counting
                }
            }

            auditDao.insert(
                FinancialAuditLogEntity(
                    entityType = "PAYMENT",
                    entityId = paymentId,
                    action = "RECORDED_${payment.direction}",
                    summary = "Recorded ${payment.paymentType} $pCode of ${Formatters.formatInr(payment.amount)} via ${payment.paymentMethod}",
                    amountImpact = if (payment.direction == PaymentDirection.CUSTOMER_IN.name) payment.amount else -payment.amount
                )
            )
            paymentId
        }
    }

    suspend fun deletePayment(payment: PaymentEntity): Result<Unit> = runCatching {
        db.withTransaction {
            transactionDao.deleteByLinkedPaymentId(payment.id)
            paymentDao.delete(payment)
            auditDao.insert(
                FinancialAuditLogEntity(
                    entityType = "PAYMENT",
                    entityId = payment.id,
                    action = "DELETED",
                    summary = "Deleted payment ${payment.paymentCode} (${Formatters.formatInr(payment.amount)})",
                    amountImpact = -payment.amount
                )
            )
        }
    }

    // Accounts (Income & Expenses)
    suspend fun saveTransaction(tx: AccountTransactionEntity): Result<Long> = runCatching {
        require(tx.description.isNotBlank()) { "Description is required." }
        require(tx.amount > 0.0) { "Amount must be greater than zero." }
        val now = System.currentTimeMillis()
        db.withTransaction {
            if (tx.id == 0L) {
                val codes = transactionDao.getAllOnce().map { it.transactionCode }.toSet()
                val code = generateUniqueCode("FP-TX", codes)
                val id = transactionDao.insert(tx.copy(transactionCode = code, createdAtMillis = now, updatedAtMillis = now))
                auditDao.insert(
                    FinancialAuditLogEntity(
                        entityType = "TRANSACTION",
                        entityId = id,
                        action = "CREATED_${tx.type}",
                        summary = "${tx.type} $code: ${tx.description} (${Formatters.formatInr(tx.amount)})",
                        amountImpact = if (tx.type == TransactionType.INCOME.name) tx.amount else -tx.amount
                    )
                )
                id
            } else {
                transactionDao.update(tx.copy(updatedAtMillis = now))
                auditDao.insert(
                    FinancialAuditLogEntity(
                        entityType = "TRANSACTION",
                        entityId = tx.id,
                        action = "UPDATED_${tx.type}",
                        summary = "Updated ${tx.transactionCode}: ${tx.description} (${Formatters.formatInr(tx.amount)})",
                        amountImpact = tx.amount
                    )
                )
                tx.id
            }
        }
    }

    suspend fun deleteTransaction(tx: AccountTransactionEntity): Result<Unit> = runCatching {
        db.withTransaction {
            transactionDao.delete(tx)
            auditDao.insert(
                FinancialAuditLogEntity(
                    entityType = "TRANSACTION",
                    entityId = tx.id,
                    action = "DELETED_${tx.type}",
                    summary = "Deleted ${tx.transactionCode}: ${tx.description} (${Formatters.formatInr(tx.amount)})",
                    amountImpact = -tx.amount
                )
            )
        }
    }

    // Notifications & Expiry Reminders
    suspend fun refreshSystemAlerts() {
        val now = System.currentTimeMillis()
        val thirtyDays = 30L * 24 * 60 * 60 * 1000L
        val existing = notificationDao.getAllOnce()
        val existingKeys = existing.map { "${it.type}:${it.relatedEntityType}:${it.relatedEntityId}:${it.title}" }.toSet()

        val vehicles = vehicleDao.getAllOnce()
        for (v in vehicles) {
            listOf(
                "Insurance" to v.insuranceExpiryMillis,
                "Fitness Certificate" to v.fitnessExpiryMillis,
                "Permit" to v.permitExpiryMillis
            ).forEach { (docName, expiry) ->
                if (expiry != null && expiry - now <= thirtyDays) {
                    val isExpired = expiry < now
                    val title = if (isExpired) "${v.registrationNumber} $docName Expired" else "${v.registrationNumber} $docName Expiring Soon"
                    val key = "${NotificationType.EXPIRY.name}:VEHICLE:${v.id}:$title"
                    if (key !in existingKeys) {
                        notificationDao.insert(
                            NotificationItemEntity(
                                type = NotificationType.EXPIRY.name,
                                title = title,
                                message = "${v.carName} (${v.registrationNumber}) $docName date: ${Formatters.formatDate(expiry)}",
                                relatedEntityType = "VEHICLE",
                                relatedEntityId = v.id
                            )
                        )
                    }
                }
            }
        }

        val drivers = driverDao.getAllOnce()
        for (d in drivers) {
            val expiry = d.licenseExpiryMillis
            if (expiry != null && expiry - now <= thirtyDays) {
                val isExpired = expiry < now
                val title = if (isExpired) "Licence Expired: ${d.fullName}" else "Licence Expiring: ${d.fullName}"
                val key = "${NotificationType.EXPIRY.name}:DRIVER:${d.id}:$title"
                if (key !in existingKeys) {
                    notificationDao.insert(
                        NotificationItemEntity(
                            type = NotificationType.EXPIRY.name,
                            title = title,
                            message = "DL ${d.licenseNumber} expiry: ${Formatters.formatDate(expiry)}",
                            relatedEntityType = "DRIVER",
                            relatedEntityId = d.id
                        )
                    )
                }
            }
        }
    }

    suspend fun markNotificationRead(id: Long) = notificationDao.markRead(id)
    suspend fun markAllNotificationsRead() = notificationDao.markAllRead()
    suspend fun clearReadNotifications() = notificationDao.clearRead()

    suspend fun logEmailAction(log: EmailLogEntity) {
        emailLogDao.insert(log)
    }

    suspend fun logBackupHistory(history: BackupHistoryEntity) {
        backupDao.insert(history)
    }

    suspend fun addNotification(item: NotificationItemEntity) {
        notificationDao.insert(item)
    }

    // Full JSON Backup & Restore (Rule: never delete original records automatically after backup)
    suspend fun exportFullBackupJson(): Pair<String, Int> {
        val profile = profileDao.getProfile()
        val customers = customerDao.getAllOnce()
        val vehicles = vehicleDao.getAllOnce()
        val drivers = driverDao.getAllOnce()
        val vehicleDocs = vehicleDocDao.getAllOnce()
        val driverDocs = driverDocDao.getAllOnce()
        val maintenance = maintenanceDao.getAllOnce()
        val savedLocations = savedLocationDao.getAllOnce()
        val bookings = bookingDao.getAllOnce()
        val tripLocations = tripLocationDao.getAllOnce()
        val stops = stopDao.getAllOnce()
        val payments = paymentDao.getAllOnce()
        val transactions = transactionDao.getAllOnce()

        val root = JSONObject().apply {
            put("app", "FleetPulse")
            put("schemaVersion", 1)
            put("exportedAtMillis", System.currentTimeMillis())

            profile?.let { p ->
                put("businessProfile", JSONObject().apply {
                    put("businessName", p.businessName)
                    put("ownerName", p.ownerName)
                    put("phone", p.phone)
                    put("email", p.email)
                    put("address", p.address)
                    put("gstNumber", p.gstNumber)
                    put("currencySymbol", p.currencySymbol)
                    put("dateFormat", p.dateFormat)
                    put("whatsAppFooterNote", p.whatsAppFooterNote)
                })
            }

            put("customers", JSONArray().apply {
                customers.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("customerCode", c.customerCode)
                        put("fullName", c.fullName)
                        put("mobile", c.mobile)
                        put("altMobile", c.altMobile)
                        put("email", c.email)
                        put("address", c.address)
                        put("city", c.city)
                        put("state", c.state)
                        put("pinCode", c.pinCode)
                        put("notes", c.notes)
                        put("createdAtMillis", c.createdAtMillis)
                    })
                }
            })

            put("vehicles", JSONArray().apply {
                vehicles.forEach { v ->
                    put(JSONObject().apply {
                        put("id", v.id)
                        put("vehicleCode", v.vehicleCode)
                        put("carName", v.carName)
                        put("model", v.model)
                        put("registrationNumber", v.registrationNumber)
                        put("category", v.category)
                        put("fuelType", v.fuelType)
                        put("seatingCapacity", v.seatingCapacity)
                        put("ownershipType", v.ownershipType)
                        put("perDayPrice", v.perDayPrice)
                        put("perKmRate", v.perKmRate)
                        put("fixedTripRate", v.fixedTripRate)
                        put("insuranceExpiryMillis", v.insuranceExpiryMillis ?: JSONObject.NULL)
                        put("fitnessExpiryMillis", v.fitnessExpiryMillis ?: JSONObject.NULL)
                        put("permitExpiryMillis", v.permitExpiryMillis ?: JSONObject.NULL)
                        put("status", v.status)
                        put("notes", v.notes)
                        put("createdAtMillis", v.createdAtMillis)
                    })
                }
            })

            put("drivers", JSONArray().apply {
                drivers.forEach { d ->
                    put(JSONObject().apply {
                        put("id", d.id)
                        put("driverCode", d.driverCode)
                        put("fullName", d.fullName)
                        put("mobile", d.mobile)
                        put("altMobile", d.altMobile)
                        put("licenseNumber", d.licenseNumber)
                        put("licenseExpiryMillis", d.licenseExpiryMillis ?: JSONObject.NULL)
                        put("address", d.address)
                        put("joiningDateMillis", d.joiningDateMillis)
                        put("salaryType", d.salaryType)
                        put("salaryOrCommissionRate", d.salaryOrCommissionRate)
                        put("assignedVehicleId", d.assignedVehicleId ?: JSONObject.NULL)
                        put("availability", d.availability)
                        put("notes", d.notes)
                    })
                }
            })

            put("maintenance", JSONArray().apply {
                maintenance.forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id)
                        put("vehicleId", m.vehicleId)
                        put("serviceDateMillis", m.serviceDateMillis)
                        put("description", m.description)
                        put("cost", m.cost)
                        put("odometerKm", m.odometerKm)
                        put("workshopName", m.workshopName)
                        put("notes", m.notes)
                    })
                }
            })

            put("savedLocations", JSONArray().apply {
                savedLocations.forEach { l ->
                    put(JSONObject().apply {
                        put("id", l.id)
                        put("label", l.label)
                        put("locationName", l.locationName)
                        put("houseNo", l.houseNo)
                        put("street", l.street)
                        put("area", l.area)
                        put("city", l.city)
                        put("state", l.state)
                        put("pinCode", l.pinCode)
                        put("fullAddress", l.fullAddress)
                        put("mapsLink", l.mapsLink)
                        put("latitude", l.latitude ?: JSONObject.NULL)
                        put("longitude", l.longitude ?: JSONObject.NULL)
                    })
                }
            })

            put("bookings", JSONArray().apply {
                bookings.forEach { b ->
                    put(JSONObject().apply {
                        put("id", b.id)
                        put("bookingCode", b.bookingCode)
                        put("customerId", b.customerId)
                        put("driverId", b.driverId ?: JSONObject.NULL)
                        put("vehicleId", b.vehicleId)
                        put("bookingDateMillis", b.bookingDateMillis)
                        put("pickupDateMillis", b.pickupDateMillis)
                        put("pickupTime", b.pickupTime)
                        put("dropDateMillis", b.dropDateMillis)
                        put("dropTime", b.dropTime)
                        put("tripType", b.tripType)
                        put("totalKm", b.totalKm)
                        put("estimatedTravelTime", b.estimatedTravelTime)
                        put("numDays", b.numDays)
                        put("specialInstructions", b.specialInstructions)
                        put("status", b.status)
                        put("totalAmount", b.totalAmount)
                        put("discountAmount", b.discountAmount)
                        put("refundAmount", b.refundAmount)
                        put("driverCharges", b.driverCharges)
                        put("commissionAmount", b.commissionAmount)
                        put("driverPaymentStatus", b.driverPaymentStatus)
                        put("cancellationReason", b.cancellationReason)
                    })
                }
            })

            put("tripLocations", JSONArray().apply {
                tripLocations.forEach { tl ->
                    put(JSONObject().apply {
                        put("id", tl.id)
                        put("bookingId", tl.bookingId)
                        put("pointType", tl.pointType)
                        put("sequenceOrder", tl.sequenceOrder)
                        put("locationName", tl.locationName)
                        put("houseNo", tl.houseNo)
                        put("street", tl.street)
                        put("area", tl.area)
                        put("city", tl.city)
                        put("state", tl.state)
                        put("pinCode", tl.pinCode)
                        put("fullAddress", tl.fullAddress)
                        put("mapsLink", tl.mapsLink)
                        put("latitude", tl.latitude ?: JSONObject.NULL)
                        put("longitude", tl.longitude ?: JSONObject.NULL)
                    })
                }
            })

            put("intermediateStops", JSONArray().apply {
                stops.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("bookingId", s.bookingId)
                        put("sequenceOrder", s.sequenceOrder)
                        put("stopName", s.stopName)
                        put("fullAddress", s.fullAddress)
                        put("mapsLink", s.mapsLink)
                        put("latitude", s.latitude ?: JSONObject.NULL)
                        put("longitude", s.longitude ?: JSONObject.NULL)
                    })
                }
            })

            put("payments", JSONArray().apply {
                payments.forEach { py ->
                    put(JSONObject().apply {
                        put("id", py.id)
                        put("paymentCode", py.paymentCode)
                        put("bookingId", py.bookingId ?: JSONObject.NULL)
                        put("customerId", py.customerId ?: JSONObject.NULL)
                        put("driverId", py.driverId ?: JSONObject.NULL)
                        put("direction", py.direction)
                        put("paymentType", py.paymentType)
                        put("amount", py.amount)
                        put("paymentMethod", py.paymentMethod)
                        put("paymentDateMillis", py.paymentDateMillis)
                        put("referenceNumber", py.referenceNumber)
                        put("notes", py.notes)
                    })
                }
            })

            put("transactions", JSONArray().apply {
                transactions.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("transactionCode", t.transactionCode)
                        put("type", t.type)
                        put("category", t.category)
                        put("description", t.description)
                        put("amount", t.amount)
                        put("paymentMethod", t.paymentMethod)
                        put("dateMillis", t.dateMillis)
                        put("relatedBookingId", t.relatedBookingId ?: JSONObject.NULL)
                        put("relatedVehicleId", t.relatedVehicleId ?: JSONObject.NULL)
                        put("relatedDriverId", t.relatedDriverId ?: JSONObject.NULL)
                        put("linkedPaymentId", t.linkedPaymentId ?: JSONObject.NULL)
                        put("isSharedBusinessExpense", t.isSharedBusinessExpense)
                        put("notes", t.notes)
                    })
                }
            })
        }

        val count = customers.size + vehicles.size + drivers.size + bookings.size +
            payments.size + transactions.size + vehicleDocs.size + driverDocs.size
        return root.toString(2) to count
    }

    suspend fun restoreFullBackupJson(jsonText: String): Result<Int> = runCatching {
        val root = JSONObject(jsonText)
        require(root.optString("app") == "FleetPulse") {
            "Invalid backup file: not a FleetPulse backup."
        }
        var restoredCount = 0
        db.withTransaction {
            root.optJSONObject("businessProfile")?.let { p ->
                val existing = profileDao.getProfile() ?: BusinessProfileEntity()
                profileDao.upsert(
                    existing.copy(
                        businessName = p.optString("businessName", existing.businessName),
                        ownerName = p.optString("ownerName", existing.ownerName),
                        phone = p.optString("phone", existing.phone),
                        email = p.optString("email", existing.email),
                        address = p.optString("address", existing.address),
                        gstNumber = p.optString("gstNumber", existing.gstNumber),
                        whatsAppFooterNote = p.optString("whatsAppFooterNote", existing.whatsAppFooterNote)
                    )
                )
            }

            fun JSONObject.optNullableLong(key: String): Long? =
                if (has(key) && !isNull(key)) optLong(key) else null

            fun JSONObject.optNullableDouble(key: String): Double? =
                if (has(key) && !isNull(key)) optDouble(key) else null

            val customersArr = root.optJSONArray("customers") ?: JSONArray()
            for (i in 0 until customersArr.length()) {
                val o = customersArr.getJSONObject(i)
                customerDao.insertReplace(
                    CustomerEntity(
                        id = o.getLong("id"),
                        customerCode = o.getString("customerCode"),
                        fullName = o.getString("fullName"),
                        mobile = o.getString("mobile"),
                        altMobile = o.optString("altMobile"),
                        email = o.optString("email"),
                        address = o.optString("address"),
                        city = o.optString("city"),
                        state = o.optString("state"),
                        pinCode = o.optString("pinCode"),
                        notes = o.optString("notes"),
                        createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis())
                    )
                )
                restoredCount++
            }

            val vehiclesArr = root.optJSONArray("vehicles") ?: JSONArray()
            for (i in 0 until vehiclesArr.length()) {
                val o = vehiclesArr.getJSONObject(i)
                vehicleDao.insertReplace(
                    VehicleEntity(
                        id = o.getLong("id"),
                        vehicleCode = o.getString("vehicleCode"),
                        carName = o.getString("carName"),
                        model = o.getString("model"),
                        registrationNumber = o.getString("registrationNumber"),
                        category = o.optString("category", "SEDAN"),
                        fuelType = o.optString("fuelType", "DIESEL"),
                        seatingCapacity = o.optInt("seatingCapacity", 4),
                        ownershipType = o.optString("ownershipType", "OWNED"),
                        perDayPrice = o.optDouble("perDayPrice", 0.0),
                        perKmRate = o.optDouble("perKmRate", 0.0),
                        fixedTripRate = o.optDouble("fixedTripRate", 0.0),
                        insuranceExpiryMillis = o.optNullableLong("insuranceExpiryMillis"),
                        fitnessExpiryMillis = o.optNullableLong("fitnessExpiryMillis"),
                        permitExpiryMillis = o.optNullableLong("permitExpiryMillis"),
                        status = o.optString("status", "AVAILABLE"),
                        notes = o.optString("notes"),
                        createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis())
                    )
                )
                restoredCount++
            }

            val driversArr = root.optJSONArray("drivers") ?: JSONArray()
            for (i in 0 until driversArr.length()) {
                val o = driversArr.getJSONObject(i)
                driverDao.insertReplace(
                    DriverEntity(
                        id = o.getLong("id"),
                        driverCode = o.getString("driverCode"),
                        fullName = o.getString("fullName"),
                        mobile = o.getString("mobile"),
                        altMobile = o.optString("altMobile"),
                        licenseNumber = o.getString("licenseNumber"),
                        licenseExpiryMillis = o.optNullableLong("licenseExpiryMillis"),
                        address = o.optString("address"),
                        joiningDateMillis = o.optLong("joiningDateMillis", System.currentTimeMillis()),
                        salaryType = o.optString("salaryType", "PER_TRIP"),
                        salaryOrCommissionRate = o.optDouble("salaryOrCommissionRate", 0.0),
                        assignedVehicleId = o.optNullableLong("assignedVehicleId"),
                        availability = o.optString("availability", "AVAILABLE"),
                        notes = o.optString("notes")
                    )
                )
                restoredCount++
            }

            val maintArr = root.optJSONArray("maintenance") ?: JSONArray()
            for (i in 0 until maintArr.length()) {
                val o = maintArr.getJSONObject(i)
                maintenanceDao.insert(
                    VehicleMaintenanceEntity(
                        id = o.getLong("id"),
                        vehicleId = o.getLong("vehicleId"),
                        serviceDateMillis = o.getLong("serviceDateMillis"),
                        description = o.getString("description"),
                        cost = o.getDouble("cost"),
                        odometerKm = o.optInt("odometerKm", 0),
                        workshopName = o.optString("workshopName"),
                        notes = o.optString("notes")
                    )
                )
            }

            val savedLocArr = root.optJSONArray("savedLocations") ?: JSONArray()
            for (i in 0 until savedLocArr.length()) {
                val o = savedLocArr.getJSONObject(i)
                savedLocationDao.insert(
                    SavedLocationEntity(
                        id = o.getLong("id"),
                        label = o.getString("label"),
                        locationName = o.getString("locationName"),
                        houseNo = o.optString("houseNo"),
                        street = o.optString("street"),
                        area = o.optString("area"),
                        city = o.optString("city"),
                        state = o.optString("state"),
                        pinCode = o.optString("pinCode"),
                        fullAddress = o.getString("fullAddress"),
                        mapsLink = o.optString("mapsLink"),
                        latitude = o.optNullableDouble("latitude"),
                        longitude = o.optNullableDouble("longitude")
                    )
                )
            }

            val bookingsArr = root.optJSONArray("bookings") ?: JSONArray()
            for (i in 0 until bookingsArr.length()) {
                val o = bookingsArr.getJSONObject(i)
                bookingDao.insertReplace(
                    BookingEntity(
                        id = o.getLong("id"),
                        bookingCode = o.getString("bookingCode"),
                        customerId = o.getLong("customerId"),
                        driverId = o.optNullableLong("driverId"),
                        vehicleId = o.getLong("vehicleId"),
                        bookingDateMillis = o.getLong("bookingDateMillis"),
                        pickupDateMillis = o.getLong("pickupDateMillis"),
                        pickupTime = o.optString("pickupTime", "09:00"),
                        dropDateMillis = o.getLong("dropDateMillis"),
                        dropTime = o.optString("dropTime", "18:00"),
                        tripType = o.optString("tripType", "OUTSTATION"),
                        totalKm = o.optDouble("totalKm", 0.0),
                        estimatedTravelTime = o.optString("estimatedTravelTime"),
                        numDays = o.optInt("numDays", 1),
                        specialInstructions = o.optString("specialInstructions"),
                        status = o.optString("status", "UPCOMING"),
                        totalAmount = o.optDouble("totalAmount", 0.0),
                        discountAmount = o.optDouble("discountAmount", 0.0),
                        refundAmount = o.optDouble("refundAmount", 0.0),
                        driverCharges = o.optDouble("driverCharges", 0.0),
                        commissionAmount = o.optDouble("commissionAmount", 0.0),
                        driverPaymentStatus = o.optString("driverPaymentStatus", "PENDING"),
                        cancellationReason = o.optString("cancellationReason")
                    )
                )
                restoredCount++
            }

            val tripLocArr = root.optJSONArray("tripLocations") ?: JSONArray()
            val tripLocs = (0 until tripLocArr.length()).map { i ->
                val o = tripLocArr.getJSONObject(i)
                TripLocationEntity(
                    id = o.getLong("id"),
                    bookingId = o.getLong("bookingId"),
                    pointType = o.getString("pointType"),
                    sequenceOrder = o.optInt("sequenceOrder", 0),
                    locationName = o.getString("locationName"),
                    houseNo = o.optString("houseNo"),
                    street = o.optString("street"),
                    area = o.optString("area"),
                    city = o.optString("city"),
                    state = o.optString("state"),
                    pinCode = o.optString("pinCode"),
                    fullAddress = o.getString("fullAddress"),
                    mapsLink = o.optString("mapsLink"),
                    latitude = o.optNullableDouble("latitude"),
                    longitude = o.optNullableDouble("longitude")
                )
            }
            if (tripLocs.isNotEmpty()) tripLocationDao.insertAll(tripLocs)

            val stopArr = root.optJSONArray("intermediateStops") ?: JSONArray()
            val stops = (0 until stopArr.length()).map { i ->
                val o = stopArr.getJSONObject(i)
                IntermediateStopEntity(
                    id = o.getLong("id"),
                    bookingId = o.getLong("bookingId"),
                    sequenceOrder = o.optInt("sequenceOrder", 0),
                    stopName = o.getString("stopName"),
                    fullAddress = o.getString("fullAddress"),
                    mapsLink = o.optString("mapsLink"),
                    latitude = o.optNullableDouble("latitude"),
                    longitude = o.optNullableDouble("longitude")
                )
            }
            if (stops.isNotEmpty()) stopDao.insertAll(stops)

            val paymentsArr = root.optJSONArray("payments") ?: JSONArray()
            for (i in 0 until paymentsArr.length()) {
                val o = paymentsArr.getJSONObject(i)
                paymentDao.insert(
                    PaymentEntity(
                        id = o.getLong("id"),
                        paymentCode = o.getString("paymentCode"),
                        bookingId = o.optNullableLong("bookingId"),
                        customerId = o.optNullableLong("customerId"),
                        driverId = o.optNullableLong("driverId"),
                        direction = o.getString("direction"),
                        paymentType = o.getString("paymentType"),
                        amount = o.getDouble("amount"),
                        paymentMethod = o.optString("paymentMethod", "UPI"),
                        paymentDateMillis = o.getLong("paymentDateMillis"),
                        referenceNumber = o.optString("referenceNumber"),
                        notes = o.optString("notes")
                    )
                )
                restoredCount++
            }

            val txArr = root.optJSONArray("transactions") ?: JSONArray()
            for (i in 0 until txArr.length()) {
                val o = txArr.getJSONObject(i)
                transactionDao.insert(
                    AccountTransactionEntity(
                        id = o.getLong("id"),
                        transactionCode = o.getString("transactionCode"),
                        type = o.getString("type"),
                        category = o.getString("category"),
                        description = o.getString("description"),
                        amount = o.getDouble("amount"),
                        paymentMethod = o.optString("paymentMethod", "CASH"),
                        dateMillis = o.getLong("dateMillis"),
                        relatedBookingId = o.optNullableLong("relatedBookingId"),
                        relatedVehicleId = o.optNullableLong("relatedVehicleId"),
                        relatedDriverId = o.optNullableLong("relatedDriverId"),
                        linkedPaymentId = o.optNullableLong("linkedPaymentId"),
                        isSharedBusinessExpense = o.optBoolean("isSharedBusinessExpense", false),
                        notes = o.optString("notes")
                    )
                )
                restoredCount++
            }
        }
        restoredCount
    }
}
