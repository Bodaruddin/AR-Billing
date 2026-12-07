package com.example.templates

import android.content.Context
import android.graphics.*
import android.graphics.pdf.PdfDocument
import com.example.data.local.ProductEntity
import com.example.data.local.ShopSettingsEntity
import com.example.util.Formatters
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.random.Random

object BarcodeLabelGenerator {

    fun generateEan13Code(): String {
        // 890 = India GS1 prefix + 9 pseudo-unique digits + 1 EAN-13 check digit
        val bodySuffix = ((System.currentTimeMillis() % 1_000_000L) * 1000L + Random.nextInt(100, 999))
            .toString()
            .padStart(9, '0')
            .takeLast(9)
        val first12 = "890$bodySuffix"
        val checkDigit = computeEan13CheckDigit(first12)
        return "$first12$checkDigit"
    }

    private fun computeEan13CheckDigit(first12: String): Int {
        var sum = 0
        for (i in 0 until 12) {
            val digit = first12[i] - '0'
            sum += if (i % 2 == 0) digit else digit * 3
        }
        return (10 - (sum % 10)) % 10
    }

    private fun isValidEan13(code: String): Boolean {
        if (code.length != 13 || !code.all { it.isDigit() }) return false
        return (code[12] - '0') == computeEan13CheckDigit(code.substring(0, 12))
    }

    fun generateBarcodeBitmap(
        code: String,
        widthPx: Int = 480,
        heightPx: Int = 130
    ): Bitmap? {
        val clean = code.trim()
        if (clean.isEmpty()) return null
        val format = if (isValidEan13(clean)) BarcodeFormat.EAN_13 else BarcodeFormat.CODE_128
        return runCatching {
            val hints = mapOf(EncodeHintType.MARGIN to 2)
            val matrix = MultiFormatWriter().encode(clean, format, widthPx, heightPx, hints)
            val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
            val pixels = IntArray(widthPx * heightPx)
            for (y in 0 until heightPx) {
                val offset = y * widthPx
                for (x in 0 until widthPx) {
                    pixels[offset + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
                }
            }
            bmp.setPixels(pixels, 0, widthPx, 0, 0, widthPx, heightPx)
            bmp
        }.getOrElse {
            // Fallback to CODE_128 if any character fails specific format constraints
            runCatching {
                val hints = mapOf(EncodeHintType.MARGIN to 2)
                val matrix = MultiFormatWriter().encode(clean, BarcodeFormat.CODE_128, widthPx, heightPx, hints)
                val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
                val pixels = IntArray(widthPx * heightPx)
                for (y in 0 until heightPx) {
                    val offset = y * widthPx
                    for (x in 0 until widthPx) {
                        pixels[offset + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
                    }
                }
                bmp.setPixels(pixels, 0, widthPx, 0, 0, widthPx, heightPx)
                bmp
            }.getOrNull()
        }
    }

    fun generateBarcodeLabelsPdf(
        context: Context,
        barcodeValue: String,
        paperFormat: PaperFormat,
        copies: Int = 1
    ): File {
        val count = copies.coerceIn(1, 60)
        val barcodeBmp = generateBarcodeBitmap(barcodeValue, widthPx = 560, heightPx = 160)

        val doc = PdfDocument()
        if (paperFormat.isThermalRoll) {
            val w = paperFormat.widthPt
            val isNarrow58 = w < 190
            val singleLabelH = if (isNarrow58) 76f else 88f
            val gap = 8f
            val totalH = (10f + count * singleLabelH + (count - 1) * gap).toInt().coerceAtLeast(86)
            val page = doc.startPage(PdfDocument.PageInfo.Builder(w, totalH, 1).create())
            val c = page.canvas
            c.drawColor(Color.WHITE)

            var y = 5f
            for (idx in 0 until count) {
                drawLabelCell(
                    canvas = c,
                    left = 4f,
                    top = y,
                    cellW = w - 8f,
                    cellH = singleLabelH,
                    barcodeValue = barcodeValue,
                    barcodeBmp = barcodeBmp,
                    isThermal = true
                )
                y += singleLabelH + gap
            }
            doc.finishPage(page)
        } else {
            val w = paperFormat.widthPt
            val h = paperFormat.heightPt
            val margin = if (paperFormat == PaperFormat.MINI_4X6) 14f else 22f
            val cols = when (paperFormat) {
                PaperFormat.MINI_4X6, PaperFormat.A5 -> 2
                else -> 3
            }
            val colGap = 10f
            val rowGap = 10f
            val cellW = (w - margin * 2f - colGap * (cols - 1)) / cols
            val cellH = (cellW * 0.48f).coerceIn(70f, 98f)
            val rowsPerPage = ((h - margin * 2f + rowGap) / (cellH + rowGap)).toInt().coerceAtLeast(1)
            val perPage = cols * rowsPerPage

            var rendered = 0
            var pageNum = 1
            while (rendered < count) {
                val page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, pageNum).create())
                val c = page.canvas
                c.drawColor(Color.WHITE)

                for (slot in 0 until perPage) {
                    if (rendered >= count) break
                    val r = slot / cols
                    val col = slot % cols
                    val lx = margin + col * (cellW + colGap)
                    val ty = margin + r * (cellH + rowGap)
                    drawLabelCell(
                        canvas = c,
                        left = lx,
                        top = ty,
                        cellW = cellW,
                        cellH = cellH,
                        barcodeValue = barcodeValue,
                        barcodeBmp = barcodeBmp,
                        isThermal = false
                    )
                    rendered++
                }
                doc.finishPage(page)
                pageNum++
            }
        }

        barcodeBmp?.recycle()
        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val safeCode = barcodeValue.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(dir, "BarcodeLabel_${safeCode}_${paperFormat.key}_${count}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    private fun drawLabelCell(
        canvas: Canvas,
        left: Float,
        top: Float,
        cellW: Float,
        cellH: Float,
        barcodeValue: String,
        barcodeBmp: Bitmap?,
        isThermal: Boolean
    ) {
        val borderPaint = Paint().apply {
            color = if (isThermal) Color.BLACK else Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
            pathEffect = DashPathEffect(floatArrayOf(3f, 2f), 0f)
        }
        canvas.drawRect(left, top, left + cellW, top + cellH, borderPaint)

        val scale = (cellW / 160f).coerceIn(0.76f, 1.25f)
        val pad = 6f * scale
        val cx = left + cellW / 2f
        val codeLabelH = 14f * scale
        val barTop = top + 5f * scale
        val barBottom = (top + cellH - codeLabelH - 3f * scale).coerceAtLeast(barTop + 30f * scale)
        if (barcodeBmp != null) {
            val barRect = RectF(left + pad, barTop, left + cellW - pad, barBottom)
            canvas.drawBitmap(barcodeBmp, null, barRect, Paint().apply { isFilterBitmap = false })
        }

        val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.4f * scale
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(barcodeValue, cx, top + cellH - 4.5f * scale, codePaint)
    }

    fun buildNativeThermalBarcodeLabelsEscPos(
        barcodeValue: String,
        widthMm: Int,
        copies: Int
    ): ByteArray {
        val targetWidthPx = if (widthMm <= 60) 384 else 576
        val barcodeW = (targetWidthPx - 24).coerceAtLeast(240)
        val barcodeH = if (widthMm <= 60) 118 else 144
        val barcodeBmp = generateBarcodeBitmap(barcodeValue, widthPx = barcodeW, heightPx = barcodeH)
        val count = copies.coerceIn(1, 30)

        val scale = targetWidthPx / 384f
        val singleLabelH = (164 * scale).toInt()
        val labelBmp = Bitmap.createBitmap(targetWidthPx, singleLabelH, Bitmap.Config.ARGB_8888)
        val c = Canvas(labelBmp)
        c.drawColor(Color.WHITE)

        val cx = targetWidthPx / 2f
        var y = 10f * scale

        if (barcodeBmp != null) {
            val left = (targetWidthPx - barcodeW) / 2f
            c.drawBitmap(barcodeBmp, left, y, null)
            y += barcodeH + 22f * scale
        } else {
            y += 28f * scale
        }

        val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 21f * scale
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        c.drawText(barcodeValue, cx, y, codePaint)

        val dashPaint = Paint().apply {
            color = Color.BLACK
            strokeWidth = 2f
            pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
        }
        val bottomY = (y + 12f * scale).coerceAtMost(singleLabelH - 2f)
        c.drawLine(12f, bottomY, targetWidthPx - 12f, bottomY, dashPaint)

        val trimmed = Bitmap.createBitmap(labelBmp, 0, 0, targetWidthPx, (bottomY + 8f).toInt().coerceIn(72, singleLabelH))
        val rasterBytes = ThermalBluetoothPrinter.encodeBitmapAsEscPosRaster(trimmed, targetWidthPx)

        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0x1B, 0x40)) // Reset
        out.write(byteArrayOf(0x1B, 0x61, 0x01)) // Center
        for (i in 0 until count) {
            out.write(rasterBytes)
            out.write("\n".toByteArray(Charsets.US_ASCII))
        }
        out.write("\n\n".toByteArray(Charsets.US_ASCII))

        barcodeBmp?.recycle()
        trimmed.recycle()
        if (labelBmp !== trimmed) labelBmp.recycle()
        return out.toByteArray()
    }
}
