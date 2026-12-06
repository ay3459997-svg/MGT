package com.example.integrations

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.data.local.*
import com.example.domain.Formatters
import com.example.domain.TripProfitBreakdown
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object PdfAndExportManager {

    private fun getProviderUri(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun generateBookingReceiptPdf(
        context: Context,
        profile: BusinessProfileEntity,
        booking: BookingEntity,
        customer: CustomerEntity?,
        vehicle: VehicleEntity?,
        driver: DriverEntity?,
        pickups: List<TripLocationEntity>,
        drops: List<TripLocationEntity>,
        stops: List<IntermediateStopEntity>,
        breakdown: TripProfitBreakdown
    ): Pair<File, Uri> {
        val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val file = File(dir, "Receipt_${booking.bookingCode}.pdf")

        val lines = mutableListOf<PdfLine>()
        lines += PdfLine(profile.businessName.ifBlank { "MG TRAVELS" }, isHeader = true)
        if (profile.phone.isNotBlank() || profile.email.isNotBlank()) {
            lines += PdfLine("Phone: ${profile.phone}  |  Email: ${profile.email}", isMuted = true)
        }
        if (profile.address.isNotBlank()) {
            lines += PdfLine(profile.address, isMuted = true)
        }
        if (profile.gstNumber.isNotBlank()) {
            lines += PdfLine("GSTIN: ${profile.gstNumber}", isMuted = true)
        }
        lines += PdfLine("", isDivider = true)
        lines += PdfLine("BOOKING RECEIPT - ${booking.bookingCode}", isSectionTitle = true)
        lines += PdfLine("Booking Date: ${Formatters.formatDate(booking.bookingDateMillis)}   |   Status: ${breakdown.bookingStatus.label}")
        lines += PdfLine("Trip Type: ${booking.tripType.replace("_", " ")}   |   Days: ${booking.numDays}   |   Distance: ${booking.totalKm} km")
        lines += PdfLine("", isDivider = true)

        lines += PdfLine("CUSTOMER DETAILS", isSectionTitle = true)
        lines += PdfLine("Name: ${customer?.fullName ?: "Walk-in"} (${customer?.customerCode ?: "-"})")
        lines += PdfLine("Mobile: ${customer?.mobile ?: "-"}")
        if (!customer?.address.isNullOrBlank()) {
            lines += PdfLine("Address: ${customer?.address}")
        }
        lines += PdfLine("", isDivider = true)

        lines += PdfLine("VEHICLE & DRIVER", isSectionTitle = true)
        lines += PdfLine("Vehicle: ${vehicle?.carName ?: "-"} ${vehicle?.model ?: ""} (${vehicle?.registrationNumber ?: "-"})")
        lines += PdfLine("Driver: ${driver?.fullName ?: "Not Assigned"}   |   Mobile: ${driver?.mobile ?: "-"}")
        lines += PdfLine("", isDivider = true)

        lines += PdfLine("TRIP ROUTE & SCHEDULE", isSectionTitle = true)
        lines += PdfLine("Pickup: ${Formatters.formatDate(booking.pickupDateMillis)} at ${booking.pickupTime}")
        pickups.forEachIndexed { idx, p ->
            lines += PdfLine("  Pickup ${idx + 1}: ${p.locationName} - ${p.fullAddress}")
        }
        if (stops.isNotEmpty()) {
            lines += PdfLine("Intermediate Stops:")
            stops.forEachIndexed { idx, s ->
                lines += PdfLine("  Stop ${idx + 1}: ${s.stopName} - ${s.fullAddress}")
            }
        }
        lines += PdfLine("Drop: ${Formatters.formatDate(booking.dropDateMillis)} at ${booking.dropTime}")
        drops.forEachIndexed { idx, d ->
            lines += PdfLine("  Drop ${idx + 1}: ${d.locationName} - ${d.fullAddress}")
        }
        lines += PdfLine("", isDivider = true)

        lines += PdfLine("PAYMENT SUMMARY (INR)", isSectionTitle = true)
        lines += PdfLine("Gross Booking Amount: ${Formatters.formatInr(breakdown.grossBookingAmount, true)}")
        if (breakdown.discountAmount > 0) {
            lines += PdfLine("Discount: -${Formatters.formatInr(breakdown.discountAmount, true)}")
        }
        lines += PdfLine("Net Trip Amount: ${Formatters.formatInr(breakdown.netBookingRevenue, true)}", isBold = true)
        lines += PdfLine("Advance Paid: ${Formatters.formatInr(breakdown.advancePaid, true)}")
        lines += PdfLine("Total Received: ${Formatters.formatInr(breakdown.totalCustomerReceived, true)}")
        if (breakdown.refundAmount > 0) {
            lines += PdfLine("Refund Issued: ${Formatters.formatInr(breakdown.refundAmount, true)}")
        }
        lines += PdfLine("Remaining Balance: ${Formatters.formatInr(breakdown.remainingCustomerBalance, true)}", isBold = true)
        lines += PdfLine("", isDivider = true)
        lines += PdfLine(profile.whatsAppFooterNote.ifBlank { "Thank you for choosing ${profile.businessName}!" }, isMuted = true)

        writeLinesToPdf(file, lines)
        return file to getProviderUri(context, file)
    }

    fun generatePaymentReceiptPdf(
        context: Context,
        profile: BusinessProfileEntity,
        payment: PaymentEntity,
        bookingCode: String?,
        partyName: String,
        remainingBalance: Double
    ): Pair<File, Uri> {
        val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val file = File(dir, "Payment_${payment.paymentCode}.pdf")
        val lines = listOf(
            PdfLine(profile.businessName.ifBlank { "MG TRAVELS" }, isHeader = true),
            PdfLine("Phone: ${profile.phone}  |  Email: ${profile.email}", isMuted = true),
            PdfLine("", isDivider = true),
            PdfLine("PAYMENT RECEIPT - ${payment.paymentCode}", isSectionTitle = true),
            PdfLine("Date: ${Formatters.formatDate(payment.paymentDateMillis)}"),
            PdfLine("Party: $partyName"),
            PdfLine("Booking Ref: ${bookingCode ?: "General Account"}"),
            PdfLine("Payment Type: ${payment.paymentType}"),
            PdfLine("Payment Method: ${payment.paymentMethod}"),
            PdfLine("Amount: ${Formatters.formatInr(payment.amount, true)}", isBold = true),
            PdfLine("Remaining Balance: ${Formatters.formatInr(remainingBalance, true)}", isBold = true),
            PdfLine("Notes: ${payment.notes.ifBlank { "-" }}"),
            PdfLine("", isDivider = true),
            PdfLine(profile.whatsAppFooterNote, isMuted = true)
        )
        writeLinesToPdf(file, lines)
        return file to getProviderUri(context, file)
    }

    fun generateReportPdf(
        context: Context,
        profile: BusinessProfileEntity,
        reportTitle: String,
        subtitle: String,
        headers: List<String>,
        rows: List<List<String>>,
        summaryLines: List<String>
    ): Pair<File, Uri> {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safeTitle = reportTitle.replace(Regex("[^A-Za-z0-9_]+"), "_")
        val file = File(dir, "MG_TRAVELS_${safeTitle}.pdf")

        val lines = mutableListOf<PdfLine>()
        lines += PdfLine(profile.businessName.ifBlank { "MG TRAVELS" }, isHeader = true)
        lines += PdfLine(reportTitle, isSectionTitle = true)
        lines += PdfLine("Generated: ${Formatters.formatDateTime(System.currentTimeMillis())}  |  $subtitle", isMuted = true)
        lines += PdfLine("", isDivider = true)
        if (summaryLines.isNotEmpty()) {
            lines += PdfLine("SUMMARY", isSectionTitle = true)
            summaryLines.forEach { lines += PdfLine(it, isBold = true) }
            lines += PdfLine("", isDivider = true)
        }
        lines += PdfLine(headers.joinToString(" | "), isBold = true)
        lines += PdfLine("", isDivider = true)
        rows.forEach { row ->
            lines += PdfLine(row.joinToString(" | "))
        }
        if (rows.isEmpty()) {
            lines += PdfLine("No records found for this report period.", isMuted = true)
        }

        writeLinesToPdf(file, lines)
        return file to getProviderUri(context, file)
    }

    fun exportCsvReport(
        context: Context,
        fileNamePrefix: String,
        headers: List<String>,
        rows: List<List<String>>
    ): Pair<File, Uri> {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safe = fileNamePrefix.replace(Regex("[^A-Za-z0-9_]+"), "_")
        val file = File(dir, "${safe}.csv")
        val sb = StringBuilder()
        fun escapeCsv(cell: String): String {
            val cleaned = cell.replace("\"", "\"\"")
            return "\"$cleaned\""
        }
        sb.appendLine(headers.joinToString(",") { escapeCsv(it) })
        rows.forEach { row ->
            sb.appendLine(row.joinToString(",") { escapeCsv(it) })
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file to getProviderUri(context, file)
    }

    fun exportExcelXmlReport(
        context: Context,
        fileNamePrefix: String,
        sheetTitle: String,
        headers: List<String>,
        rows: List<List<String>>
    ): Pair<File, Uri> {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safe = fileNamePrefix.replace(Regex("[^A-Za-z0-9_]+"), "_")
        val file = File(dir, "${safe}.xls")
        fun escapeXml(s: String): String = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0"?>""")
        sb.appendLine("""<?mso-application progid="Excel.Sheet"?>""")
        sb.appendLine("""<Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet" xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet">""")
        sb.appendLine("""  <Worksheet ss:Name="${escapeXml(sheetTitle.take(30))}">""")
        sb.appendLine("""    <Table>""")
        sb.appendLine("      <Row>")
        headers.forEach { h ->
            sb.appendLine("""        <Cell><Data ss:Type="String">${escapeXml(h)}</Data></Cell>""")
        }
        sb.appendLine("      </Row>")
        rows.forEach { r ->
            sb.appendLine("      <Row>")
            r.forEach { cell ->
                sb.appendLine("""        <Cell><Data ss:Type="String">${escapeXml(cell)}</Data></Cell>""")
            }
            sb.appendLine("      </Row>")
        }
        sb.appendLine("    </Table>")
        sb.appendLine("  </Worksheet>")
        sb.appendLine("</Workbook>")
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file to getProviderUri(context, file)
    }

    fun printPdfFile(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, null)
    }

    private data class PdfLine(
        val text: String,
        val isHeader: Boolean = false,
        val isSectionTitle: Boolean = false,
        val isBold: Boolean = false,
        val isMuted: Boolean = false,
        val isDivider: Boolean = false
    )

    private fun writeLinesToPdf(file: File, lines: List<PdfLine>) {
        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val marginX = 36f
        val maxLineWidth = pageWidth - 2 * marginX

        val headerPaint = Paint().apply {
            color = Color.parseColor("#1D4ED8")
            textSize = 18f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 12f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val boldPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 10.5f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 10f
            isAntiAlias = true
        }
        val mutedPaint = Paint().apply {
            color = Color.parseColor("#64748B")
            textSize = 9.5f
            isAntiAlias = true
        }
        val dividerPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas: Canvas = page.canvas
        var y = 48f

        fun newPage() {
            pdf.finishPage(page)
            pageNumber++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = page.canvas
            y = 44f
        }

        for (line in lines) {
            if (line.isDivider) {
                if (y > pageHeight - 40f) newPage()
                canvas.drawLine(marginX, y, pageWidth - marginX, y, dividerPaint)
                y += 14f
                continue
            }

            val paint = when {
                line.isHeader -> headerPaint
                line.isSectionTitle -> sectionPaint
                line.isBold -> boldPaint
                line.isMuted -> mutedPaint
                else -> bodyPaint
            }

            val wrapped = wrapText(line.text, paint, maxLineWidth)
            val step = when {
                line.isHeader -> 22f
                line.isSectionTitle -> 17f
                else -> 14f
            }

            for (segment in wrapped) {
                if (y > pageHeight - 40f) newPage()
                canvas.drawText(segment, marginX, y, paint)
                y += step
            }
            if (line.isHeader || line.isSectionTitle) y += 3f
        }

        pdf.finishPage(page)
        FileOutputStream(file).use { out ->
            pdf.writeTo(out)
        }
        pdf.close()
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (text.isEmpty()) return listOf("")
        val words = text.split(" ")
        val result = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) result.add(current.toString())
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) result.add(current.toString())
        return result
    }
}
