package com.example.templates

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.widget.Toast
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.URLEncoder

object QrAndShareHelper {

    fun generateUpiQrBitmap(
        upiId: String,
        shopName: String,
        amount: Double,
        invoiceNumber: String,
        sizePx: Int = 260
    ): Bitmap? {
        val payload = if (upiId.isNotBlank()) {
            val pn = URLEncoder.encode(shopName.ifBlank { "AR Mobile Shop" }, "UTF-8")
            val tn = URLEncoder.encode("Invoice $invoiceNumber", "UTF-8")
            val am = String.format(java.util.Locale.US, "%.2f", amount.coerceAtLeast(0.0))
            "upi://pay?pa=${upiId.trim()}&pn=$pn&tn=$tn&am=$am&cu=INR"
        } else {
            "INVOICE:$invoiceNumber|SHOP:${shopName.ifBlank { "AR Mobile Shop" }}|AMT:${String.format(java.util.Locale.US, "%.2f", amount)}"
        }
        return runCatching {
            val hints = mapOf(EncodeHintType.MARGIN to 1)
            val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
                }
            }
            bmp
        }.getOrNull()
    }

    private tailrec fun findActivity(context: Context): Activity? = when (context) {
        is Activity -> context
        is ContextWrapper -> findActivity(context.baseContext)
        else -> null
    }

    private fun countPdfPages(pdfFile: File): Int = runCatching {
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer -> renderer.pageCount.coerceAtLeast(1) }
        }
    }.getOrDefault(1)

    private fun resolveEffectiveFormat(
        newAttributes: PrintAttributes?,
        preferredFormat: PaperFormat
    ): PaperFormat {
        val widthMils = newAttributes?.mediaSize?.widthMils ?: return preferredFormat
        return when {
            widthMils in 900..2650 -> PaperFormat.THERMAL_58MM
            widthMils in 2651..3550 -> PaperFormat.THERMAL_80MM
            else -> preferredFormat
        }
    }

    private fun buildDefaultPrintAttributes(format: PaperFormat): PrintAttributes {
        val builder = PrintAttributes.Builder()
        when (format) {
            PaperFormat.MINI_4X6 -> builder.setMediaSize(PrintAttributes.MediaSize.NA_INDEX_4X6)
            PaperFormat.A5 -> builder.setMediaSize(PrintAttributes.MediaSize.ISO_A5)
            PaperFormat.LETTER -> builder.setMediaSize(PrintAttributes.MediaSize.NA_LETTER)
            PaperFormat.A4 -> builder.setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            PaperFormat.THERMAL_58MM, PaperFormat.THERMAL_80MM -> {
                // Leave MediaSize & ColorMode unset so thermal PrintServices use their own roll preset
            }
        }
        return builder.build()
    }

    fun printAdaptivePdf(
        context: Context,
        jobName: String,
        preferredFormat: PaperFormat,
        generatePdfForFormat: (PaperFormat) -> File
    ) {
        val hostContext = findActivity(context) ?: context
        val printManager = hostContext.getSystemService(Context.PRINT_SERVICE) as? PrintManager
        if (printManager == null) {
            Toast.makeText(context, "Print service unavailable on this device", Toast.LENGTH_SHORT).show()
            return
        }

        val adapter = object : PrintDocumentAdapter() {
            private var currentFormat: PaperFormat? = null
            private var currentPdfFile: File? = null
            private var currentPageCount: Int = 1

            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val effectiveFormat = resolveEffectiveFormat(newAttributes, preferredFormat)
                val changed = currentPdfFile == null || currentFormat != effectiveFormat || oldAttributes != newAttributes
                try {
                    val file = if (currentPdfFile != null && currentFormat == effectiveFormat && currentPdfFile!!.exists()) {
                        currentPdfFile!!
                    } else {
                        generatePdfForFormat(effectiveFormat)
                    }
                    val pageCount = countPdfPages(file)
                    currentFormat = effectiveFormat
                    currentPdfFile = file
                    currentPageCount = pageCount

                    val info = PrintDocumentInfo.Builder(file.name)
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(pageCount)
                        .build()
                    callback?.onLayoutFinished(info, changed)
                } catch (e: Exception) {
                    callback?.onLayoutFailed(e.localizedMessage ?: "Failed to prepare receipt for printing")
                }
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onWriteCancelled()
                    return
                }
                val pdfFile = currentPdfFile
                if (destination == null || pdfFile == null || !pdfFile.exists()) {
                    callback?.onWriteFailed("Missing print file or destination")
                    return
                }
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                            output.flush()
                        }
                    }
                    val maxPage = (currentPageCount - 1).coerceAtLeast(0)
                    callback?.onWriteFinished(arrayOf(PageRange(0, maxPage)))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.localizedMessage ?: "Print write error")
                }
            }
        }

        try {
            printManager.print(jobName, adapter, buildDefaultPrintAttributes(preferredFormat))
        } catch (e: Exception) {
            Toast.makeText(context, e.localizedMessage ?: "Unable to start print job", Toast.LENGTH_SHORT).show()
        }
    }

    fun printPdfFile(
        context: Context,
        pdfFile: File,
        jobName: String,
        preferredFormat: PaperFormat = PaperFormat.A4
    ) {
        printAdaptivePdf(context, jobName, preferredFormat) { pdfFile }
    }

    fun openPdfInViewer(context: Context, pdfFile: File) {
        try {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Open PDF with Print App"))
        } catch (e: Exception) {
            Toast.makeText(context, e.localizedMessage ?: "No PDF print app found", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareFile(
        context: Context,
        file: File,
        mimeType: String,
        chooserTitle: String,
        extraText: String? = null,
        preferWhatsApp: Boolean = false
    ) {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            if (!extraText.isNullOrBlank()) {
                putExtra(Intent.EXTRA_TEXT, extraText)
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (preferWhatsApp) {
                setPackage("com.whatsapp")
            }
        }
        try {
            if (preferWhatsApp && intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
            } else {
                val fallback = Intent(intent).apply { setPackage(null) }
                context.startActivity(Intent.createChooser(fallback, chooserTitle))
            }
        } catch (_: Exception) {
            val fallback = Intent(intent).apply { setPackage(null) }
            context.startActivity(Intent.createChooser(fallback, chooserTitle))
        }
    }

    fun sendWhatsAppPaymentReminder(context: Context, phone: String, message: String) {
        val cleanDigits = phone.filter { it.isDigit() }
        val normalized = when {
            cleanDigits.length == 10 -> "91$cleanDigits"
            cleanDigits.length > 10 -> cleanDigits
            else -> ""
        }
        val encoded = URLEncoder.encode(message, "UTF-8")
        val uri = if (normalized.isNotEmpty()) {
            Uri.parse("https://wa.me/$normalized?text=$encoded")
        } else {
            Uri.parse("https://wa.me/?text=$encoded")
        }
        val viewIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(viewIntent)
        } catch (_: Exception) {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Send Payment Reminder"))
        }
    }
}
