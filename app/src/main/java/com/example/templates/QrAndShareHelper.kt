package com.example.templates

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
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

    fun printPdfFile(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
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
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                if (destination == null) {
                    callback?.onWriteFailed("Missing destination descriptor")
                    return
                }
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.localizedMessage ?: "Print write error")
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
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
