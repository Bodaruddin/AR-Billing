package com.example.templates

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.File
import java.io.FileOutputStream

object ReportExportGenerator {

    fun exportTableToPdf(
        context: Context,
        title: String,
        subtitle: String,
        headers: List<String>,
        rows: List<List<String>>,
        summaryLines: List<String> = emptyList()
    ): File {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 32f
        val contentWidth = pageWidth - margin * 2f

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 17f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            color = Color.parseColor("#0F172A")
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 9.5f
            color = Color.parseColor("#475569")
        }
        val hdrBg = Paint().apply { color = Color.parseColor("#1565C0") }
        val hdrTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            color = Color.WHITE
        }
        val rowTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 8.5f
            color = Color.parseColor("#1E293B")
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#E2E8F0")
            strokeWidth = 0.8f
        }

        val colW = contentWidth / headers.size.coerceAtLeast(1)
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas

        fun drawHeader(): Float {
            var y = margin + 12f
            canvas.drawText(title, margin, y, titlePaint)
            y += 16f
            canvas.drawText(subtitle, margin, y, subPaint)
            y += 14f
            canvas.drawRect(margin, y, pageWidth - margin, y + 22f, hdrBg)
            headers.forEachIndexed { idx, h ->
                canvas.drawText(h.take(18), margin + idx * colW + 4f, y + 14f, hdrTxt)
            }
            return y + 26f
        }

        var y = drawHeader()

        rows.forEachIndexed { idx, row ->
            if (y > pageHeight - 60f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = drawHeader()
            }
            if (idx % 2 == 1) {
                val alt = Paint().apply { color = Color.parseColor("#F8FAFC") }
                canvas.drawRect(margin, y - 4f, pageWidth - margin, y + 14f, alt)
            }
            row.forEachIndexed { colIdx, cell ->
                canvas.drawText(cell.take(20), margin + colIdx * colW + 4f, y + 8f, rowTxt)
            }
            canvas.drawLine(margin, y + 14f, pageWidth - margin, y + 14f, linePaint)
            y += 18f
        }

        if (summaryLines.isNotEmpty()) {
            y += 12f
            val sumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 10f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                color = Color.parseColor("#0F172A")
            }
            summaryLines.forEach { line ->
                if (y < pageHeight - 30f) {
                    canvas.drawText(line, margin, y, sumPaint)
                    y += 15f
                }
            }
        }

        doc.finishPage(page)
        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val safeTitle = title.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(dir, "${safeTitle}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun exportTableToCsv(
        context: Context,
        title: String,
        headers: List<String>,
        rows: List<List<String>>
    ): File {
        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val safeTitle = title.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(dir, "${safeTitle}_${System.currentTimeMillis()}.csv")
        val sb = StringBuilder()
        // UTF-8 BOM so Excel renders ₹ cleanly
        sb.append('\uFEFF')
        sb.append(headers.joinToString(",") { escapeCsv(it) }).append('\n')
        rows.forEach { row ->
            sb.append(row.joinToString(",") { escapeCsv(it) }).append('\n')
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(",") || value.contains("\"") || value.contains("\n")
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }
}
