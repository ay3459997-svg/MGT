package com.example.integrations

import android.content.Context
import android.content.Intent
import android.location.Geocoder
import android.net.Uri
import android.os.Build
import com.example.BuildConfig
import com.example.data.local.*
import com.example.domain.Formatters
import com.example.domain.TripProfitBreakdown
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.security.SecureRandom
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlin.coroutines.resume

data class GeocodedPlace(
    val title: String,
    val fullAddress: String,
    val city: String,
    val state: String,
    val pinCode: String,
    val latitude: Double?,
    val longitude: Double?
)

interface GooglePlacesApi {
    @GET("maps/api/place/autocomplete/json")
    suspend fun autocomplete(
        @Query("input") input: String,
        @Query("key") apiKey: String,
        @Query("components") components: String = "country:in"
    ): Map<String, Any>
}

object SharingAndMapsHelper {

    fun hasGoogleMapsApiKey(): Boolean {
        val key = try { BuildConfig.MAPS_API_KEY } catch (_: Exception) { "" }
        return key.isNotBlank() && !key.startsWith("YOUR_")
    }

    private val placesApi: GooglePlacesApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://maps.googleapis.com/")
            .client(OkHttpClient.Builder().build())
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
            .create(GooglePlacesApi::class.java)
    }

    suspend fun searchAddressSuggestions(context: Context, query: String): List<GeocodedPlace> =
        withContext(Dispatchers.IO) {
            if (query.trim().length < 3) return@withContext emptyList()
            val results = mutableListOf<GeocodedPlace>()

            // 1. If MAPS_API_KEY is provided via AI Studio Secrets, query Google Places Autocomplete first
            if (hasGoogleMapsApiKey()) {
                try {
                    val response = placesApi.autocomplete(query.trim(), BuildConfig.MAPS_API_KEY)
                    @Suppress("UNCHECKED_CAST")
                    val predictions = response["predictions"] as? List<Map<String, Any>> ?: emptyList()
                    predictions.take(5).forEach { p ->
                        val desc = p["description"] as? String ?: return@forEach
                        val structured = p["structured_formatting"] as? Map<*, *>
                        val mainText = structured?.get("main_text") as? String ?: desc.substringBefore(",")
                        results += GeocodedPlace(
                            title = mainText,
                            fullAddress = desc,
                            city = "",
                            state = "",
                            pinCode = "",
                            latitude = null,
                            longitude = null
                        )
                    }
                } catch (_: Exception) {
                    // Fall back cleanly to Android Geocoder
                }
            }

            // 2. Built-in Android Geocoder (zero API key required, returns coordinates + city/state/PIN)
            try {
                val geocoder = Geocoder(context, Locale("en", "IN"))
                val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocationName(query.trim(), 5) { list ->
                            if (cont.isActive) cont.resume(list)
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocationName(query.trim(), 5) ?: emptyList()
                }
                addresses.forEach { addr ->
                    val fullLine = (0..addr.maxAddressLineIndex)
                        .mapNotNull { idx -> addr.getAddressLine(idx) }
                        .joinToString(", ")
                    results += GeocodedPlace(
                        title = addr.featureName ?: addr.subLocality ?: addr.locality ?: query,
                        fullAddress = fullLine.ifBlank { query },
                        city = addr.locality ?: addr.subAdminArea ?: "",
                        state = addr.adminArea ?: "",
                        pinCode = addr.postalCode ?: "",
                        latitude = addr.latitude,
                        longitude = addr.longitude
                    )
                }
            } catch (_: Exception) {
                // Geocoder unavailable on devices without Google Play services geocoding backend
            }
            results.distinctBy { it.fullAddress }
        }

    suspend fun reverseGeocode(context: Context, lat: Double, lng: Double): GeocodedPlace? =
        withContext(Dispatchers.IO) {
            try {
                val geocoder = Geocoder(context, Locale("en", "IN"))
                val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocation(lat, lng, 1) { res ->
                            if (cont.isActive) cont.resume(res)
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(lat, lng, 1) ?: emptyList()
                }
                val addr = list.firstOrNull() ?: return@withContext null
                val fullLine = (0..addr.maxAddressLineIndex)
                    .mapNotNull { addr.getAddressLine(it) }
                    .joinToString(", ")
                GeocodedPlace(
                    title = addr.featureName ?: addr.subLocality ?: "Pinned Location",
                    fullAddress = fullLine.ifBlank { "$lat, $lng" },
                    city = addr.locality ?: "",
                    state = addr.adminArea ?: "",
                    pinCode = addr.postalCode ?: "",
                    latitude = lat,
                    longitude = lng
                )
            } catch (_: Exception) {
                null
            }
        }

    fun buildMapsPinLink(fullAddress: String, lat: Double?, lng: Double?): String {
        return if (lat != null && lng != null) {
            "https://maps.google.com/?q=$lat,$lng"
        } else {
            "https://maps.google.com/?q=${Uri.encode(fullAddress)}"
        }
    }

    fun openRouteInGoogleMaps(
        context: Context,
        pickup: String,
        stops: List<String>,
        drop: String
    ): Boolean {
        val base = StringBuilder("https://www.google.com/maps/dir/?api=1")
        base.append("&origin=").append(Uri.encode(pickup))
        base.append("&destination=").append(Uri.encode(drop))
        if (stops.isNotEmpty()) {
            base.append("&waypoints=").append(Uri.encode(stops.joinToString("|")))
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(base.toString())).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(intent); true }.getOrDefault(false)
    }

    fun openLocationInGoogleMaps(context: Context, queryOrCoords: String): Boolean {
        val uri = Uri.parse("geo:0,0?q=${Uri.encode(queryOrCoords)}")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(intent); true }.getOrDefault(false)
    }

    fun formatBookingConfirmationMessage(
        profile: BusinessProfileEntity,
        booking: BookingEntity,
        customer: CustomerEntity?,
        vehicle: VehicleEntity?,
        driver: DriverEntity?,
        pickupAddress: String,
        stops: List<String>,
        dropAddress: String,
        breakdown: TripProfitBreakdown
    ): String {
        val routeText = buildString {
            append("Pickup: $pickupAddress")
            if (stops.isNotEmpty()) {
                append("\nStops: ${stops.joinToString(" -> ")}")
            }
            append("\nDrop: $dropAddress")
        }
        return """
            |*${profile.businessName.ifBlank { "MG TRAVELS" }}*
            |Booking Confirmation: *${booking.bookingCode}*
            |Status: ${breakdown.bookingStatus.label}
            |
            |Customer: ${customer?.fullName ?: "Guest"} (${customer?.mobile ?: "-"})
            |Vehicle: ${vehicle?.carName ?: ""} ${vehicle?.model ?: ""} (${vehicle?.registrationNumber ?: "-"})
            |Driver: ${driver?.fullName ?: "To be assigned"} ${if (!driver?.mobile.isNullOrBlank()) "(${driver?.mobile})" else ""}
            |
            |Pickup Date: ${Formatters.formatDate(booking.pickupDateMillis)} at ${booking.pickupTime}
            |Drop Date: ${Formatters.formatDate(booking.dropDateMillis)} at ${booking.dropTime}
            |$routeText
            |
            |Trip Amount: ${Formatters.formatInr(breakdown.netBookingRevenue)}
            |Advance Paid: ${Formatters.formatInr(breakdown.advancePaid)}
            |Remaining Balance: ${Formatters.formatInr(breakdown.remainingCustomerBalance)}
            |
            |Contact: ${profile.phone} | ${profile.email}
            |${profile.whatsAppFooterNote}
        """.trimMargin()
    }

    fun formatPaymentReceiptMessage(
        profile: BusinessProfileEntity,
        payment: PaymentEntity,
        bookingCode: String?,
        partyName: String,
        remainingBalance: Double
    ): String {
        return """
            |*${profile.businessName.ifBlank { "MG TRAVELS" }}* - Payment Receipt
            |Receipt ID: ${payment.paymentCode}
            |Booking ID: ${bookingCode ?: "General"}
            |Party: $partyName
            |Amount Received: ${Formatters.formatInr(payment.amount)}
            |Payment Method: ${payment.paymentMethod}
            |Payment Date: ${Formatters.formatDate(payment.paymentDateMillis)}
            |Remaining Balance: ${Formatters.formatInr(remainingBalance)}
            |
            |${profile.whatsAppFooterNote}
        """.trimMargin()
    }

    fun formatTripCompletionMessage(
        profile: BusinessProfileEntity,
        booking: BookingEntity,
        breakdown: TripProfitBreakdown
    ): String {
        return """
            |*${profile.businessName.ifBlank { "MG TRAVELS" }}* - Trip Completed
            |Booking ID: ${booking.bookingCode}
            |Status: Completed
            |Final Trip Amount: ${Formatters.formatInr(breakdown.netBookingRevenue)}
            |Total Payments Received: ${Formatters.formatInr(breakdown.totalCustomerReceived)}
            |Pending Balance: ${Formatters.formatInr(breakdown.remainingCustomerBalance)}
            |
            |Thank you for travelling with us!
        """.trimMargin()
    }

    fun shareTextToWhatsApp(context: Context, phone: String?, message: String): Boolean {
        val cleanPhone = phone?.filter { it.isDigit() }?.let { digits ->
            when {
                digits.length == 10 -> "91$digits"
                digits.length > 10 -> digits
                else -> ""
            }
        } ?: ""

        // Prefer wa.me direct chat if phone is known, else standard WhatsApp share sheet
        if (cleanPhone.isNotBlank()) {
            val waUri = Uri.parse("https://wa.me/$cleanPhone?text=${Uri.encode(message)}")
            val waIntent = Intent(Intent.ACTION_VIEW, waUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(waIntent); true }.getOrDefault(false)) {
                return true
            }
        }

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            setPackage("com.whatsapp")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(sendIntent)
            true
        } catch (_: Exception) {
            val chooser = Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, message)
                },
                "Share via WhatsApp or Messaging"
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            runCatching { context.startActivity(chooser); true }.getOrDefault(false)
        }
    }

    fun shareFile(context: Context, uri: Uri, mimeType: String, title: String, preferWhatsApp: Boolean = false): Boolean {
        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (preferWhatsApp) setPackage("com.whatsapp")
        }
        return try {
            val target = if (preferWhatsApp) baseIntent else Intent.createChooser(baseIntent, title)
            target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(target)
            true
        } catch (_: Exception) {
            val fallback = Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, title)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                },
                title
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            runCatching { context.startActivity(fallback); true }.getOrDefault(false)
        }
    }

    fun openEmailComposer(
        context: Context,
        recipient: String,
        subject: String,
        body: String,
        attachmentUri: Uri? = null,
        attachmentMimeType: String = "application/pdf"
    ): Boolean {
        val intent = if (attachmentUri != null) {
            Intent(Intent.ACTION_SEND).apply {
                type = attachmentMimeType
                if (recipient.isNotBlank()) putExtra(Intent.EXTRA_EMAIL, arrayOf(recipient))
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                putExtra(Intent.EXTRA_STREAM, attachmentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${Uri.encode(recipient)}")).apply {
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
            }
        }
        val chooser = Intent.createChooser(intent, "Send via Gmail / Email").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(chooser); true }.getOrDefault(false)
    }
}

object BackupCrypto {
    private const val HEADER_PREFIX = "FLEETPULSE_ENC_V1:"

    fun encrypt(plainText: String, passphrase: String): String {
        if (passphrase.isBlank()) return plainText
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val keySpec = PBEKeySpec(passphrase.toCharArray(), salt, 10000, 256)
        val secretKey = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(keySpec)
        val aesKey = SecretKeySpec(secretKey.encoded, "AES")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, aesKey, GCMParameterSpec(128, iv))
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = salt + iv + cipherBytes
        val b64 = android.util.Base64.encodeToString(combined, android.util.Base64.NO_WRAP)
        return "$HEADER_PREFIX$b64"
    }

    fun decryptIfNeeded(rawContent: String, passphrase: String): String {
        if (!rawContent.startsWith(HEADER_PREFIX)) return rawContent
        require(passphrase.isNotBlank()) { "Passphrase required to decrypt this backup file." }
        val b64 = rawContent.removePrefix(HEADER_PREFIX)
        val combined = android.util.Base64.decode(b64, android.util.Base64.NO_WRAP)
        require(combined.size > 28) { "Corrupted encrypted backup file." }
        val salt = combined.copyOfRange(0, 16)
        val iv = combined.copyOfRange(16, 28)
        val cipherBytes = combined.copyOfRange(28, combined.size)
        val keySpec = PBEKeySpec(passphrase.toCharArray(), salt, 10000, 256)
        val secretKey = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(keySpec)
        val aesKey = SecretKeySpec(secretKey.encoded, "AES")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, aesKey, GCMParameterSpec(128, iv))
        return String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
    }
}
