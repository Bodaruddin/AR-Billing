package com.example.templates

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.content.ContextCompat
import com.example.data.local.CustomerEntity
import com.example.data.local.CustomerPaymentEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.LineItemJsonCodec
import com.example.data.local.ShopSettingsEntity
import com.example.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

data class PairedPrinterDevice(
    val name: String,
    val address: String
)

data class SavedPrinterPrefs(
    val address: String? = null,
    val name: String? = null,
    val widthMm: Int = 58,
    val useImageMode: Boolean = false
)

object ThermalBluetoothPrinter {

    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private const val PREFS_NAME = "ar_thermal_printer_prefs"
    private const val KEY_ADDRESS = "printer_address"
    private const val KEY_NAME = "printer_name"
    private const val KEY_WIDTH_MM = "printer_width_mm"
    private const val KEY_IMAGE_MODE = "printer_image_mode"

    fun hasBluetoothPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun getSavedPrinter(context: Context): SavedPrinterPrefs {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return SavedPrinterPrefs(
            address = prefs.getString(KEY_ADDRESS, null),
            name = prefs.getString(KEY_NAME, null),
            widthMm = prefs.getInt(KEY_WIDTH_MM, 58),
            useImageMode = prefs.getBoolean(KEY_IMAGE_MODE, false)
        )
    }

    fun savePrinter(
        context: Context,
        address: String,
        name: String,
        widthMm: Int,
        useImageMode: Boolean
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ADDRESS, address)
            .putString(KEY_NAME, name)
            .putInt(KEY_WIDTH_MM, widthMm)
            .putBoolean(KEY_IMAGE_MODE, useImageMode)
            .apply()
    }

    @SuppressLint("MissingPermission")
    fun getPairedPrinters(context: Context): Result<List<PairedPrinterDevice>> {
        if (!hasBluetoothPermission(context)) {
            return Result.failure(SecurityException("Bluetooth permission is required to find your thermal printer."))
        }
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter: BluetoothAdapter = manager?.adapter
            ?: return Result.failure(IllegalStateException("Bluetooth is not supported on this device."))
        if (!adapter.isEnabled) {
            return Result.failure(IllegalStateException("Please turn ON Bluetooth and pair your printer (e.g. EX58P)."))
        }
        val likelyPrinterKeywords = listOf("EX58", "POS", "PRINT", "MPT", "RPP", "TM-", "XP-", "ZJ", "PT-", "BT", "THERM")
        val devices = adapter.bondedDevices.orEmpty()
            .map { dev ->
                PairedPrinterDevice(
                    name = dev.name?.takeIf { it.isNotBlank() } ?: "Bluetooth Device",
                    address = dev.address
                )
            }
            .sortedWith(
                compareByDescending<PairedPrinterDevice> { d ->
                    likelyPrinterKeywords.any { kw -> d.name.uppercase().contains(kw) }
                }.thenBy { it.name.lowercase() }
            )
        return Result.success(devices)
    }

    @SuppressLint("MissingPermission")
    suspend fun sendBytesToPrinter(
        context: Context,
        deviceAddress: String,
        bytes: ByteArray
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!hasBluetoothPermission(context)) {
            return@withContext Result.failure(SecurityException("Bluetooth permission not granted."))
        }
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = manager?.adapter
            ?: return@withContext Result.failure(IllegalStateException("Bluetooth adapter unavailable."))
        if (!adapter.isEnabled) {
            return@withContext Result.failure(IllegalStateException("Please turn ON Bluetooth first."))
        }

        val device: BluetoothDevice = try {
            adapter.getRemoteDevice(deviceAddress)
        } catch (e: Exception) {
            return@withContext Result.failure(IllegalStateException("Invalid printer address: ${e.localizedMessage}"))
        }

        runCatching { adapter.cancelDiscovery() }

        var socket: BluetoothSocket? = null
        try {
            socket = connectWithFallback(device)
            val output = socket.outputStream
            val chunkSize = 256
            var offset = 0
            while (offset < bytes.size) {
                val len = minOf(chunkSize, bytes.size - offset)
                output.write(bytes, offset, len)
                output.flush()
                offset += len
                delay(18L)
            }
            output.flush()
            delay(400L)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    "Could not print to ${runCatching { device.name }.getOrNull() ?: deviceAddress}. " +
                        "Ensure the printer is powered ON and has paper. (${e.localizedMessage ?: "Connection failed"})"
                )
            )
        } finally {
            runCatching { socket?.close() }
        }
    }

    @SuppressLint("MissingPermission")
    private fun connectWithFallback(device: BluetoothDevice): BluetoothSocket {
        var primarySocket: BluetoothSocket? = null
        return try {
            primarySocket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            primarySocket.connect()
            primarySocket
        } catch (primaryErr: Exception) {
            runCatching { primarySocket?.close() }
            try {
                val method = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                val fallback = method.invoke(device, 1) as BluetoothSocket
                fallback.connect()
                fallback
            } catch (fallbackErr: Exception) {
                throw primaryErr
            }
        }
    }

    private fun ascii(input: String): String {
        val replaced = input
            .replace("₹", "Rs.")
            .replace("•", "-")
            .replace("×", "x")
            .replace("–", "-")
            .replace("—", "-")
        return buildString {
            for (ch in replaced) {
                val code = ch.code
                if (code in 32..126 || ch == '\n') append(ch)
            }
        }
    }

    private fun wrapAscii(text: String, maxCols: Int): List<String> {
        val clean = ascii(text).trim()
        if (clean.isEmpty()) return emptyList()
        val lines = mutableListOf<String>()
        for (rawLine in clean.lines()) {
            var remaining = rawLine.trim()
            if (remaining.isEmpty()) continue
            while (remaining.length > maxCols) {
                val idx = remaining.lastIndexOf(' ', maxCols)
                val cut = if (idx > 2) idx else maxCols
                lines.add(remaining.substring(0, cut).trimEnd())
                remaining = remaining.substring(cut).trimStart()
            }
            if (remaining.isNotEmpty()) lines.add(remaining)
        }
        return lines
    }

    private fun twoColumnLine(left: String, right: String, cols: Int): String {
        val l = ascii(left)
        val r = ascii(right)
        if (l.length + r.length + 1 <= cols) {
            val spaces = cols - l.length - r.length
            return l + " ".repeat(spaces) + r
        }
        val maxLeft = (cols - r.length - 1).coerceAtLeast(6)
        val trimmedLeft = l.take(maxLeft)
        val spaces = (cols - trimmedLeft.length - r.length).coerceAtLeast(1)
        return trimmedLeft + " ".repeat(spaces) + r
    }

    private fun moneyAscii(amount: Double, currencySymbol: String, decimals: Boolean = true): String {
        val sym = if (currencySymbol.contains("₹")) "Rs." else ascii(currencySymbol).ifBlank { "Rs." }
        return ascii(Formatters.formatCurrency(amount, sym, decimals))
    }

    fun buildTestPrintBytes(shopName: String, widthMm: Int): ByteArray {
        val cols = if (widthMm <= 60) 32 else 48
        val sep = "-".repeat(cols)
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0x1B, 0x40)) // ESC @ reset
        out.write(byteArrayOf(0x1B, 0x61, 0x01)) // center
        out.write(byteArrayOf(0x1B, 0x45, 0x01)) // bold on
        out.write(byteArrayOf(0x1D, 0x21, 0x11)) // double size
        out.write("${ascii(shopName.uppercase())}\n".toByteArray(Charsets.US_ASCII))
        out.write(byteArrayOf(0x1D, 0x21, 0x00)) // normal size
        out.write("BLUETOOTH TEST PRINT OK\n".toByteArray(Charsets.US_ASCII))
        out.write(byteArrayOf(0x1B, 0x45, 0x00)) // bold off
        out.write("$sep\n".toByteArray(Charsets.US_ASCII))
        out.write(byteArrayOf(0x1B, 0x61, 0x00)) // left
        out.write("Paper Width: ${widthMm}mm ($cols cols)\n".toByteArray(Charsets.US_ASCII))
        out.write("Printer Ready for AR Billing\n".toByteArray(Charsets.US_ASCII))
        out.write("$sep\n\n\n".toByteArray(Charsets.US_ASCII))
        return out.toByteArray()
    }

    fun buildInvoiceEscPosBytes(
        invoice: InvoiceEntity,
        settings: ShopSettingsEntity,
        config: TemplateConfig,
        widthMm: Int,
        qrBitmap: Bitmap?
    ): ByteArray {
        val cols = if (widthMm <= 60) 32 else 48
        val sep = "-".repeat(cols)
        val items = LineItemJsonCodec.decodeInvoiceItems(invoice.itemsJson)
        val out = ByteArrayOutputStream()

        fun writeAscii(line: String) {
            out.write(line.toByteArray(Charsets.US_ASCII))
        }
        fun alignCenter() = out.write(byteArrayOf(0x1B, 0x61, 0x01))
        fun alignLeft() = out.write(byteArrayOf(0x1B, 0x61, 0x00))
        fun bold(on: Boolean) = out.write(byteArrayOf(0x1B, 0x45, if (on) 0x01 else 0x00))
        fun sizeDouble(on: Boolean) = out.write(byteArrayOf(0x1D, 0x21, if (on) 0x11 else 0x00))

        out.write(byteArrayOf(0x1B, 0x40)) // Initialize

        alignCenter()
        bold(true)
        sizeDouble(true)
        wrapAscii(settings.shopName.uppercase(), (cols / 2).coerceAtLeast(12)).forEach {
            writeAscii("$it\n")
        }
        sizeDouble(false)
        bold(false)

        if (config.showAddress && settings.address.isNotBlank()) {
            wrapAscii(settings.address, cols).take(2).forEach { writeAscii("$it\n") }
        }
        if (config.showPhone && settings.phone.isNotBlank()) {
            writeAscii("Ph: ${ascii(settings.phone)}\n")
        }
        if (config.showGstin && settings.gstin.isNotBlank()) {
            writeAscii("GSTIN: ${ascii(settings.gstin)}\n")
        }
        writeAscii("$sep\n")

        bold(true)
        writeAscii(if (invoice.gstBill) "TAX INVOICE\n" else "CASH / RETAIL BILL\n")
        bold(false)

        alignLeft()
        writeAscii(twoColumnLine("No: ${invoice.invoiceNumber}", Formatters.formatDate(invoice.invoiceDateEpochMs), cols) + "\n")
        wrapAscii("Cust: ${invoice.customerName}", cols).take(2).forEach { writeAscii("$it\n") }
        if (config.showPhone && invoice.customerPhone.isNotBlank()) {
            writeAscii("Ph: ${ascii(invoice.customerPhone)}\n")
        }
        writeAscii("$sep\n")

        items.forEach { item ->
            bold(true)
            wrapAscii(item.productName, cols).take(2).forEach { writeAscii("$it\n") }
            bold(false)
            val qtyPrice = "${item.qty} x ${moneyAscii(item.unitPrice, settings.currencySymbol, decimals = false)}"
            val lineTotal = moneyAscii(item.lineTotal, settings.currencySymbol, decimals = false)
            writeAscii(twoColumnLine(qtyPrice, lineTotal, cols) + "\n")
            if (config.showImei && item.imeiNumbers.isNotEmpty()) {
                wrapAscii("IMEI: ${item.imeiNumbers.joinToString(",")}", cols).take(2).forEach {
                    writeAscii("$it\n")
                }
            }
            if (config.showWarranty && item.warrantyMonths > 0) {
                writeAscii("Warranty: ${item.warrantyMonths}m\n")
            }
        }

        writeAscii("$sep\n")
        writeAscii(twoColumnLine("Subtotal", moneyAscii(invoice.subtotal, settings.currencySymbol), cols) + "\n")
        val totalDisc = invoice.itemDiscountTotal + invoice.billDiscountAmount
        if (config.showDiscount && totalDisc > 0.0) {
            writeAscii(twoColumnLine("Discount", "-${moneyAscii(totalDisc, settings.currencySymbol)}", cols) + "\n")
        }
        if (invoice.gstBill && invoice.gstTotal > 0.0) {
            writeAscii(twoColumnLine("GST Total", moneyAscii(invoice.gstTotal, settings.currencySymbol), cols) + "\n")
        }
        writeAscii("$sep\n")

        bold(true)
        writeAscii(twoColumnLine("TOTAL", moneyAscii(invoice.grandTotal, settings.currencySymbol), cols) + "\n")
        bold(false)
        writeAscii(twoColumnLine("Paid (${invoice.paymentMethod})", moneyAscii(invoice.paidAmount, settings.currencySymbol), cols) + "\n")
        if (invoice.dueAmount > 0.01) {
            bold(true)
            writeAscii(twoColumnLine("Balance Due", moneyAscii(invoice.dueAmount, settings.currencySymbol), cols) + "\n")
            bold(false)
        }

        if (qrBitmap != null && config.showQrCode) {
            writeAscii("\n")
            alignCenter()
            val qrTargetWidth = if (widthMm <= 60) 168 else 208
            out.write(bitmapToEscPosRaster(qrBitmap, targetWidthPx = qrTargetWidth))
            writeAscii("Scan to Pay (UPI)\n")
        }

        alignCenter()
        bold(true)
        writeAscii("\n*** THANK YOU VISIT AGAIN ***\n\n\n")
        return out.toByteArray()
    }

    fun buildPaymentReceiptEscPosBytes(
        payment: CustomerPaymentEntity,
        customer: CustomerEntity,
        settings: ShopSettingsEntity,
        widthMm: Int
    ): ByteArray {
        val cols = if (widthMm <= 60) 32 else 48
        val sep = "-".repeat(cols)
        val out = ByteArrayOutputStream()

        fun writeAscii(line: String) = out.write(line.toByteArray(Charsets.US_ASCII))
        fun alignCenter() = out.write(byteArrayOf(0x1B, 0x61, 0x01))
        fun alignLeft() = out.write(byteArrayOf(0x1B, 0x61, 0x00))
        fun bold(on: Boolean) = out.write(byteArrayOf(0x1B, 0x45, if (on) 0x01 else 0x00))
        fun sizeDouble(on: Boolean) = out.write(byteArrayOf(0x1D, 0x21, if (on) 0x11 else 0x00))

        out.write(byteArrayOf(0x1B, 0x40))
        alignCenter()
        bold(true)
        sizeDouble(true)
        wrapAscii(settings.shopName.uppercase(), (cols / 2).coerceAtLeast(12)).forEach { writeAscii("$it\n") }
        sizeDouble(false)
        if (settings.phone.isNotBlank()) {
            bold(false)
            writeAscii("Ph: ${ascii(settings.phone)}\n")
        }
        bold(true)
        writeAscii("PAYMENT RECEIPT\n")
        bold(false)
        writeAscii("$sep\n")

        alignLeft()
        writeAscii(twoColumnLine("Receipt #", payment.id.takeLast(8).uppercase(), cols) + "\n")
        writeAscii(twoColumnLine("Date", Formatters.formatDate(payment.paidAtEpochMs), cols) + "\n")
        writeAscii(twoColumnLine("Customer", customer.name, cols) + "\n")
        if (customer.phone.isNotBlank()) {
            writeAscii(twoColumnLine("Phone", customer.phone, cols) + "\n")
        }
        writeAscii(twoColumnLine("Mode", payment.paymentMethod, cols) + "\n")
        if (payment.note.isNotBlank()) {
            wrapAscii("Note: ${payment.note}", cols).take(2).forEach { writeAscii("$it\n") }
        }
        writeAscii("$sep\n")
        bold(true)
        writeAscii(twoColumnLine("AMOUNT PAID", moneyAscii(payment.amount, settings.currencySymbol), cols) + "\n")
        bold(false)
        writeAscii(twoColumnLine("Balance Due", moneyAscii(customer.pendingDues, settings.currencySymbol), cols) + "\n")
        writeAscii("$sep\n")

        alignCenter()
        writeAscii("Thank you for your payment!\n\n\n")
        return out.toByteArray()
    }

    fun buildPdfRasterEscPosBytes(pdfFile: File, widthMm: Int): ByteArray {
        val targetWidthPx = if (widthMm <= 60) 384 else 576
        val rendered = renderFirstPdfPageForThermal(pdfFile, targetWidthPx)
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0x1B, 0x40)) // Reset
        out.write(byteArrayOf(0x1B, 0x61, 0x01)) // Center
        out.write(bitmapToEscPosRaster(rendered, targetWidthPx = targetWidthPx))
        rendered.recycle()
        out.write("\n\n\n".toByteArray(Charsets.US_ASCII))
        return out.toByteArray()
    }

    private fun renderFirstPdfPageForThermal(pdfFile: File, targetWidthPx: Int): Bitmap {
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                renderer.openPage(0).use { page ->
                    val ratio = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                    val targetHeightPx = (targetWidthPx * ratio).toInt().coerceIn(80, 2600)
                    val rawBitmap = Bitmap.createBitmap(targetWidthPx, targetHeightPx, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(rawBitmap)
                    canvas.drawColor(Color.WHITE)
                    page.render(rawBitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                    // Crop trailing blank white rows so printer never feeds extra empty paper
                    val pixels = IntArray(targetWidthPx * targetHeightPx)
                    rawBitmap.getPixels(pixels, 0, targetWidthPx, 0, 0, targetWidthPx, targetHeightPx)
                    var lastDarkRow = targetHeightPx - 1
                    rowLoop@ for (y in targetHeightPx - 1 downTo 0) {
                        val rowStart = y * targetWidthPx
                        for (x in 0 until targetWidthPx) {
                            val c = pixels[rowStart + x]
                            val lum = (Color.red(c) * 30 + Color.green(c) * 59 + Color.blue(c) * 11) / 100
                            if (lum < 230) {
                                lastDarkRow = y
                                break@rowLoop
                            }
                        }
                    }
                    val trimmedHeight = (lastDarkRow + 16).coerceIn(40, targetHeightPx)
                    val cropped = Bitmap.createBitmap(rawBitmap, 0, 0, targetWidthPx, trimmedHeight)
                    if (cropped !== rawBitmap) rawBitmap.recycle()
                    return cropped
                }
            }
        }
    }

    fun encodeBitmapAsEscPosRaster(source: Bitmap, targetWidthPx: Int): ByteArray =
        bitmapToEscPosRaster(source, targetWidthPx)

    private fun bitmapToEscPosRaster(source: Bitmap, targetWidthPx: Int): ByteArray {
        val scaledWidth = (targetWidthPx / 8) * 8
        val scaleRatio = scaledWidth.toFloat() / source.width.toFloat().coerceAtLeast(1f)
        val scaledHeight = (source.height * scaleRatio).toInt().coerceAtLeast(8)
        val bmp = if (source.width == scaledWidth && source.height == scaledHeight) {
            source
        } else {
            Bitmap.createScaledBitmap(source, scaledWidth, scaledHeight, true)
        }

        val widthBytes = scaledWidth / 8
        val bandMaxRows = 160
        val out = ByteArrayOutputStream()
        val pixels = IntArray(scaledWidth * scaledHeight)
        bmp.getPixels(pixels, 0, scaledWidth, 0, 0, scaledWidth, scaledHeight)

        var yStart = 0
        while (yStart < scaledHeight) {
            val bandRows = minOf(bandMaxRows, scaledHeight - yStart)
            out.write(
                byteArrayOf(
                    0x1D, 0x76, 0x30, 0x00,
                    (widthBytes and 0xFF).toByte(),
                    ((widthBytes shr 8) and 0xFF).toByte(),
                    (bandRows and 0xFF).toByte(),
                    ((bandRows shr 8) and 0xFF).toByte()
                )
            )
            for (y in yStart until (yStart + bandRows)) {
                val rowOffset = y * scaledWidth
                for (xb in 0 until widthBytes) {
                    var byteVal = 0
                    for (bit in 0 until 8) {
                        val px = pixels[rowOffset + xb * 8 + bit]
                        val alpha = Color.alpha(px)
                        val lum = if (alpha < 64) 255 else (Color.red(px) * 30 + Color.green(px) * 59 + Color.blue(px) * 11) / 100
                        if (lum < 165) {
                            byteVal = byteVal or (1 shl (7 - bit))
                        }
                    }
                    out.write(byteVal)
                }
            }
            yStart += bandRows
        }

        if (bmp !== source) bmp.recycle()
        return out.toByteArray()
    }
}
