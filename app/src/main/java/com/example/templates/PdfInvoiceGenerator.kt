package com.example.templates

import android.content.Context
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceLineItem
import com.example.data.local.LineItemJsonCodec
import com.example.data.local.ShopSettingsEntity
import com.example.util.Formatters
import java.io.File
import java.io.FileOutputStream

object PdfInvoiceGenerator {

    fun generateInvoicePdf(
        context: Context,
        invoice: InvoiceEntity,
        settings: ShopSettingsEntity,
        templateId: String = invoice.templateId,
        config: TemplateConfig = settings.toTemplateConfig()
    ): File {
        val template = InvoiceTemplateType.fromId(templateId)
        val paper = PaperFormat.fromKey(config.paperFormat)
        val items = LineItemJsonCodec.decodeInvoiceItems(invoice.itemsJson)
        val isThermalLayout = template == InvoiceTemplateType.COMPACT_THERMAL || paper.isThermalRoll
        val effectivePaper = if (template == InvoiceTemplateType.COMPACT_THERMAL && !paper.isThermalRoll) {
            PaperFormat.THERMAL_80MM
        } else {
            paper
        }
        val pageWidth = effectivePaper.widthPt

        val logoBitmap = if (isThermalLayout) null else loadLogoBitmap(context, settings.logoUri)
        val qrBitmap = if (config.showQrCode) {
            QrAndShareHelper.generateUpiQrBitmap(
                upiId = settings.upiId,
                shopName = settings.shopName,
                amount = if (invoice.dueAmount > 0.01) invoice.dueAmount else invoice.grandTotal,
                invoiceNumber = invoice.invoiceNumber,
                sizePx = 180
            )
        } else null

        val pageHeight = if (isThermalLayout) {
            val measuredEnd = drawThermalReceipt(null, pageWidth, invoice, items, settings, config, qrBitmap)
            (measuredEnd + 14f).toInt().coerceAtLeast(140)
        } else {
            effectivePaper.heightPt
        }

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        if (isThermalLayout) {
            drawThermalReceipt(canvas, pageWidth, invoice, items, settings, config, qrBitmap)
        } else {
            drawStandardSheet(canvas, pageWidth, pageHeight, template, invoice, items, settings, config, logoBitmap, qrBitmap)
        }

        doc.finishPage(page)

        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val safeNum = invoice.invoiceNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(dir, "Invoice_${safeNum}_${template.id}_${paper.key}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    private fun resolveTypeface(fontKey: String, bold: Boolean = false, italic: Boolean = false): Typeface {
        val style = when {
            bold && italic -> Typeface.BOLD_ITALIC
            bold -> Typeface.BOLD
            italic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        val family = when (TemplateFontKey.fromKey(fontKey)) {
            TemplateFontKey.SERIF -> Typeface.SERIF
            TemplateFontKey.MONO -> Typeface.MONOSPACE
            else -> Typeface.SANS_SERIF
        }
        return Typeface.create(family, style)
    }

    private fun drawStandardSheet(
        canvas: Canvas,
        w: Int,
        h: Int,
        template: InvoiceTemplateType,
        invoice: InvoiceEntity,
        items: List<InvoiceLineItem>,
        settings: ShopSettingsEntity,
        config: TemplateConfig,
        logoBitmap: Bitmap?,
        qrBitmap: Bitmap?
    ) {
        val accent = if (config.accentColorHex.isNotBlank()) config.accentInt() else android.graphics.Color.parseColor(template.defaultAccentHex)
        val scale = w / 595f
        val margin = 28f * scale
        val contentW = w - margin * 2f

        val bgPaint = Paint().apply { color = Color.WHITE }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Classic double outer border
        if (template == InvoiceTemplateType.CLASSIC_PROFESSIONAL || template == InvoiceTemplateType.GST_PROFESSIONAL) {
            val borderPaint = Paint().apply {
                color = accent
                style = Paint.Style.STROKE
                strokeWidth = 1.6f * scale
            }
            canvas.drawRect(margin * 0.55f, margin * 0.55f, w - margin * 0.55f, h - margin * 0.55f, borderPaint)
            if (template == InvoiceTemplateType.CLASSIC_PROFESSIONAL) {
                borderPaint.strokeWidth = 0.7f * scale
                canvas.drawRect(margin * 0.68f, margin * 0.68f, w - margin * 0.68f, h - margin * 0.68f, borderPaint)
            }
        }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 18f * scale
            typeface = resolveTypeface(config.fontKey, bold = true)
            color = accent
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 9.5f * scale
            typeface = resolveTypeface(config.fontKey)
            color = Color.parseColor("#1E293B")
        }
        val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 9.5f * scale
            typeface = resolveTypeface(config.fontKey, bold = true)
            color = Color.parseColor("#0F172A")
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 8.5f * scale
            typeface = resolveTypeface(config.fontKey)
            color = Color.parseColor("#64748B")
        }

        var y = margin + 8f * scale

        // Distinct Header Geometry per Template
        when (template) {
            InvoiceTemplateType.PREMIUM_BLACK -> {
                val hdrH = 92f * scale
                val hdrPaint = Paint().apply { color = Color.parseColor("#111827") }
                canvas.drawRect(0f, 0f, w.toFloat(), hdrH, hdrPaint)
                val goldPaint = Paint().apply { color = Color.parseColor("#F59E0B") }
                canvas.drawRect(0f, hdrH - 3f * scale, w.toFloat(), hdrH, goldPaint)

                titlePaint.color = Color.WHITE
                canvas.drawText(settings.shopName.uppercase(), margin, 36f * scale, titlePaint)
                mutedPaint.color = Color.parseColor("#CBD5E1")
                if (config.showAddress && settings.address.isNotBlank()) {
                    canvas.drawText(settings.address.take(65), margin, 52f * scale, mutedPaint)
                }
                val infoLine = buildList {
                    if (config.showPhone && settings.phone.isNotBlank()) add("Ph: ${settings.phone}")
                    if (config.showGstin && settings.gstin.isNotBlank()) add("GSTIN: ${settings.gstin}")
                }.joinToString("  |  ")
                if (infoLine.isNotBlank()) canvas.drawText(infoLine, margin, 67f * scale, mutedPaint)

                val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = 14f * scale
                    typeface = resolveTypeface(config.fontKey, bold = true)
                    color = Color.parseColor("#FBBF24")
                    textAlign = Paint.Align.RIGHT
                }
                canvas.drawText(if (invoice.gstBill) "TAX INVOICE" else "INVOICE", w - margin, 38f * scale, badgePaint)
                mutedPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText("No: ${invoice.invoiceNumber}", w - margin, 56f * scale, mutedPaint)
                canvas.drawText("Date: ${Formatters.formatDate(invoice.invoiceDateEpochMs)}", w - margin, 70f * scale, mutedPaint)
                mutedPaint.textAlign = Paint.Align.LEFT
                mutedPaint.color = Color.parseColor("#64748B")
                y = hdrH + 16f * scale
            }

            InvoiceTemplateType.ELEGANT_BLUE, InvoiceTemplateType.COLORFUL_RETAIL -> {
                val hdrH = 88f * scale
                val hdrColor = if (template == InvoiceTemplateType.COLORFUL_RETAIL) {
                    Color.parseColor("#6D28D9")
                } else accent
                val hdrPaint = Paint().apply { color = hdrColor }
                canvas.drawRoundRect(margin, y - 6f * scale, w - margin, y + hdrH, 10f * scale, 10f * scale, hdrPaint)

                var textX = margin + 14f * scale
                if (logoBitmap != null && config.logoPlacement == "LEFT") {
                    val logoSize = 46f * scale
                    canvas.drawBitmap(logoBitmap, null, RectF(textX, y + 12f * scale, textX + logoSize, y + 12f * scale + logoSize), null)
                    textX += logoSize + 10f * scale
                }
                titlePaint.color = Color.WHITE
                canvas.drawText(settings.shopName, textX, y + 26f * scale, titlePaint)
                mutedPaint.color = Color.parseColor("#E0E7FF")
                if (config.showAddress && settings.address.isNotBlank()) {
                    canvas.drawText(settings.address.take(55), textX, y + 43f * scale, mutedPaint)
                }
                val contact = buildList {
                    if (config.showPhone && settings.phone.isNotBlank()) add(settings.phone)
                    if (config.showGstin && settings.gstin.isNotBlank()) add("GSTIN: ${settings.gstin}")
                }.joinToString(" • ")
                if (contact.isNotBlank()) canvas.drawText(contact, textX, y + 58f * scale, mutedPaint)

                val invTagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = 13f * scale
                    typeface = resolveTypeface(config.fontKey, bold = true)
                    color = Color.WHITE
                    textAlign = Paint.Align.RIGHT
                }
                canvas.drawText(invoice.invoiceNumber, w - margin - 14f * scale, y + 28f * scale, invTagPaint)
                mutedPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText(Formatters.formatDate(invoice.invoiceDateEpochMs), w - margin - 14f * scale, y + 46f * scale, mutedPaint)
                canvas.drawText(if (invoice.gstBill) "GST TAX INVOICE" else "RETAIL BILL", w - margin - 14f * scale, y + 62f * scale, mutedPaint)
                mutedPaint.textAlign = Paint.Align.LEFT
                mutedPaint.color = Color.parseColor("#64748B")
                y += hdrH + 14f * scale
            }

            else -> {
                // Classic, Modern Minimal, GST Professional, Premium Electronics
                val centered = config.logoPlacement == "CENTER" || template == InvoiceTemplateType.CLASSIC_PROFESSIONAL
                if (logoBitmap != null && config.logoPlacement != "NONE") {
                    val logoSize = 42f * scale
                    val lx = when (config.logoPlacement) {
                        "RIGHT" -> w - margin - logoSize
                        "CENTER" -> (w - logoSize) / 2f
                        else -> margin
                    }
                    canvas.drawBitmap(logoBitmap, null, RectF(lx, y, lx + logoSize, y + logoSize), null)
                    if (centered) y += logoSize + 8f * scale
                }

                titlePaint.textAlign = if (centered) Paint.Align.CENTER else Paint.Align.LEFT
                val tx = if (centered) w / 2f else if (logoBitmap != null && config.logoPlacement == "LEFT") margin + 52f * scale else margin
                canvas.drawText(settings.shopName, tx, y + 16f * scale, titlePaint)
                y += 28f * scale

                val subPaint = Paint(mutedPaint).apply {
                    textAlign = if (centered) Paint.Align.CENTER else Paint.Align.LEFT
                }
                if (config.showAddress && settings.address.isNotBlank()) {
                    canvas.drawText(settings.address.take(75), tx, y, subPaint)
                    y += 12f * scale
                }
                val meta = buildList {
                    if (config.showPhone && settings.phone.isNotBlank()) add("Ph: ${settings.phone}")
                    if (config.showGstin && settings.gstin.isNotBlank()) add("GSTIN: ${settings.gstin}")
                }.joinToString("  |  ")
                if (meta.isNotBlank()) {
                    canvas.drawText(meta, tx, y, subPaint)
                    y += 14f * scale
                }

                // Title Bar
                val barPaint = Paint().apply { color = Color.argb(26, Color.red(accent), Color.green(accent), Color.blue(accent)) }
                canvas.drawRect(margin, y, w - margin, y + 22f * scale, barPaint)
                val barTextPaint = Paint(boldBodyPaint).apply {
                    color = accent
                    textSize = 10.5f * scale
                    textAlign = Paint.Align.CENTER
                }
                val label = when (template) {
                    InvoiceTemplateType.GST_PROFESSIONAL -> "TAX INVOICE (ORIGINAL FOR RECIPIENT)"
                    InvoiceTemplateType.PREMIUM_ELECTRONICS -> "ELECTRONICS INVOICE & WARRANTY CERTIFICATE"
                    else -> if (invoice.gstBill) "TAX INVOICE" else "RETAIL INVOICE"
                }
                canvas.drawText(label, w / 2f, y + 15f * scale, barTextPaint)
                y += 30f * scale
            }
        }

        // Customer & Invoice Metadata Box
        val boxTop = y
        val boxH = 60f * scale
        val boxPaint = Paint().apply {
            color = Color.parseColor("#F8FAFC")
            style = Paint.Style.FILL
        }
        val boxStroke = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f * scale
        }
        canvas.drawRoundRect(margin, boxTop, w - margin, boxTop + boxH, 6f * scale, 6f * scale, boxPaint)
        if (template != InvoiceTemplateType.MODERN_MINIMAL) {
            canvas.drawRoundRect(margin, boxTop, w - margin, boxTop + boxH, 6f * scale, 6f * scale, boxStroke)
        }

        canvas.drawText("BILL TO:", margin + 10f * scale, boxTop + 14f * scale, mutedPaint)
        canvas.drawText(invoice.customerName, margin + 10f * scale, boxTop + 28f * scale, boldBodyPaint)
        if (config.showPhone && invoice.customerPhone.isNotBlank()) {
            canvas.drawText("Phone: ${invoice.customerPhone}", margin + 10f * scale, boxTop + 40f * scale, bodyPaint)
        }
        if (config.showAddress && invoice.customerAddress.isNotBlank()) {
            canvas.drawText(invoice.customerAddress.take(45), margin + 10f * scale, boxTop + 52f * scale, mutedPaint)
        }

        val rightColX = w - margin - 10f * scale
        val rightBold = Paint(boldBodyPaint).apply { textAlign = Paint.Align.RIGHT }
        val rightMuted = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("Invoice #: ${invoice.invoiceNumber}", rightColX, boxTop + 16f * scale, rightBold)
        canvas.drawText("Date: ${Formatters.formatDate(invoice.invoiceDateEpochMs)}", rightColX, boxTop + 30f * scale, rightMuted)
        canvas.drawText("Status: ${invoice.paymentStatus} (${invoice.paymentMethod})", rightColX, boxTop + 44f * scale, rightBold)
        if (invoice.customerGstin.isNotBlank() && config.showGstin) {
            canvas.drawText("Buyer GSTIN: ${invoice.customerGstin}", rightColX, boxTop + 55f * scale, rightMuted)
        }

        y = boxTop + boxH + 14f * scale

        // Table Header
        val tblHdrPaint = Paint().apply { color = accent }
        val tblHdrH = 22f * scale
        canvas.drawRect(margin, y, w - margin, y + tblHdrH, tblHdrPaint)
        val hdrTxt = Paint(boldBodyPaint).apply {
            color = Color.WHITE
            textSize = 8.5f * scale
        }
        val colSl = margin + 6f * scale
        val colItem = margin + 26f * scale
        val colQty = margin + contentW * 0.54f
        val colRate = margin + contentW * 0.64f
        val colGst = margin + contentW * 0.78f
        val colTotal = w - margin - 6f * scale

        canvas.drawText("#", colSl, y + 14f * scale, hdrTxt)
        canvas.drawText("Item / IMEI / Warranty", colItem, y + 14f * scale, hdrTxt)
        canvas.drawText("Qty", colQty, y + 14f * scale, hdrTxt)
        canvas.drawText("Rate", colRate, y + 14f * scale, hdrTxt)
        if (invoice.gstBill) canvas.drawText("GST", colGst, y + 14f * scale, hdrTxt)
        hdrTxt.textAlign = Paint.Align.RIGHT
        canvas.drawText("Total", colTotal, y + 14f * scale, hdrTxt)
        y += tblHdrH

        // Line items
        val rowStroke = Paint().apply {
            color = Color.parseColor("#E2E8F0")
            strokeWidth = 0.7f * scale
        }
        val altFill = Paint().apply { color = Color.parseColor("#F8FAFC") }

        items.forEachIndexed { idx, item ->
            val hasMeta = (config.showImei && (item.imeiNumbers.isNotEmpty() || item.serialNumber.isNotBlank())) ||
                (config.showWarranty && item.warrantyMonths > 0) ||
                (config.showHsn && item.hsnCode.isNotBlank())
            val rowH = if (hasMeta) 34f * scale else 22f * scale
            if (idx % 2 == 1) {
                canvas.drawRect(margin, y, w - margin, y + rowH, altFill)
            }

            canvas.drawText("${idx + 1}", colSl, y + 14f * scale, bodyPaint)
            canvas.drawText(item.productName.take(36), colItem, y + 14f * scale, boldBodyPaint)
            canvas.drawText("${item.qty}", colQty, y + 14f * scale, bodyPaint)
            canvas.drawText(Formatters.formatCurrency(item.unitPrice, settings.currencySymbol), colRate, y + 14f * scale, bodyPaint)
            if (invoice.gstBill) {
                canvas.drawText("${item.gstRate.toInt()}%", colGst, y + 14f * scale, bodyPaint)
            }
            val rightItem = Paint(boldBodyPaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText(Formatters.formatCurrency(item.lineTotal, settings.currencySymbol), colTotal, y + 14f * scale, rightItem)

            if (hasMeta) {
                val subParts = buildList {
                    if (config.showHsn && item.hsnCode.isNotBlank()) add("HSN:${item.hsnCode}")
                    if (config.showImei && item.imeiNumbers.isNotEmpty()) add("IMEI:${item.imeiNumbers.joinToString(",")}")
                    if (config.showImei && item.serialNumber.isNotBlank()) add("S/N:${item.serialNumber}")
                    if (config.showWarranty && item.warrantyMonths > 0) add("Warranty:${item.warrantyMonths}m")
                }.joinToString(" | ")
                canvas.drawText(subParts.take(62), colItem, y + 26f * scale, mutedPaint)
            }
            canvas.drawLine(margin, y + rowH, w - margin, y + rowH, rowStroke)
            y += rowH
        }

        y += 14f * scale

        // Summary Block (Right) & Amount in Words / GST Summary (Left)
        val leftSumX = margin
        if (template == InvoiceTemplateType.GST_PROFESSIONAL && invoice.gstBill) {
            canvas.drawText("GST Breakup (CGST + SGST):", leftSumX, y + 10f * scale, boldBodyPaint)
            val halfGst = invoice.gstTotal / 2.0
            canvas.drawText("CGST: ${Formatters.formatCurrency(halfGst, settings.currencySymbol, true)}  |  SGST: ${Formatters.formatCurrency(halfGst, settings.currencySymbol, true)}", leftSumX, y + 24f * scale, bodyPaint)
            canvas.drawText("In Words: ${Formatters.amountInWords(invoice.grandTotal)}", leftSumX, y + 38f * scale, mutedPaint)
        } else {
            canvas.drawText("Amount in Words:", leftSumX, y + 10f * scale, mutedPaint)
            canvas.drawText(Formatters.amountInWords(invoice.grandTotal).take(52), leftSumX, y + 24f * scale, boldBodyPaint)
            if (config.showPaymentDetails) {
                canvas.drawText("Payment Mode: ${invoice.paymentMethod}", leftSumX, y + 40f * scale, bodyPaint)
                if (settings.bankDetails.isNotBlank()) {
                    canvas.drawText("Bank: ${settings.bankDetails.take(45)}", leftSumX, y + 52f * scale, mutedPaint)
                }
            }
        }

        val sumLabelX = w - margin - 175f * scale
        val sumValX = w - margin - 6f * scale
        val sumValPaint = Paint(boldBodyPaint).apply { textAlign = Paint.Align.RIGHT }
        var sy = y + 10f * scale

        fun drawSumLine(lbl: String, value: String, highlight: Boolean = false) {
            if (highlight) {
                val hlPaint = Paint().apply { color = accent }
                canvas.drawRoundRect(sumLabelX - 8f * scale, sy - 11f * scale, w - margin, sy + 7f * scale, 4f * scale, 4f * scale, hlPaint)
                val wLabel = Paint(boldBodyPaint).apply { color = Color.WHITE; textSize = 10.5f * scale }
                val wVal = Paint(boldBodyPaint).apply { color = Color.WHITE; textSize = 10.5f * scale; textAlign = Paint.Align.RIGHT }
                canvas.drawText(lbl, sumLabelX, sy + 1f * scale, wLabel)
                canvas.drawText(value, sumValX, sy + 1f * scale, wVal)
                sy += 20f * scale
            } else {
                canvas.drawText(lbl, sumLabelX, sy, bodyPaint)
                canvas.drawText(value, sumValX, sy, sumValPaint)
                sy += 14f * scale
            }
        }

        drawSumLine("Subtotal", Formatters.formatCurrency(invoice.subtotal, settings.currencySymbol, true))
        val totalDisc = invoice.itemDiscountTotal + invoice.billDiscountAmount
        if (config.showDiscount && totalDisc > 0.0) {
            drawSumLine("Discount", "-${Formatters.formatCurrency(totalDisc, settings.currencySymbol, true)}")
        }
        if (invoice.gstBill) {
            drawSumLine("GST Total", Formatters.formatCurrency(invoice.gstTotal, settings.currencySymbol, true))
        }
        drawSumLine("GRAND TOTAL", Formatters.formatCurrency(invoice.grandTotal, settings.currencySymbol, true), highlight = true)
        drawSumLine("Paid", Formatters.formatCurrency(invoice.paidAmount, settings.currencySymbol, true))
        if (invoice.dueAmount > 0.01) {
            drawSumLine("Balance Due", Formatters.formatCurrency(invoice.dueAmount, settings.currencySymbol, true))
        }

        // Bottom Footer: QR, Terms, Stamp & Signature (placed cleanly after summary without huge white gaps)
        val maxFooterY = (h - 106f * scale).coerceAtLeast(sy + 18f * scale)
        val footerY = (sy + 24f * scale).coerceAtMost(maxFooterY)
        if (qrBitmap != null && config.showQrCode) {
            val qrSize = 68f * scale
            canvas.drawBitmap(qrBitmap, null, RectF(margin, footerY, margin + qrSize, footerY + qrSize), null)
            canvas.drawText("Scan to Pay (UPI)", margin, footerY + qrSize + 10f * scale, mutedPaint)
        }

        val termsX = if (qrBitmap != null && config.showQrCode) margin + 82f * scale else margin
        if (config.showTerms) {
            val termsText = invoice.terms.ifBlank { settings.termsAndConditions }
            canvas.drawText("Terms & Conditions:", termsX, footerY + 10f * scale, boldBodyPaint)
            termsText.lines().take(3).forEachIndexed { idx, line ->
                canvas.drawText(line.take(46), termsX, footerY + (22f + idx * 11f) * scale, mutedPaint)
            }
        }

        if (config.showStamp) {
            val stampPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accent
                style = Paint.Style.STROKE
                strokeWidth = 1.2f * scale
            }
            val cx = w - margin - 115f * scale
            val cy = footerY + 34f * scale
            canvas.drawCircle(cx, cy, 22f * scale, stampPaint)
            val stText = Paint(mutedPaint).apply {
                color = accent
                textSize = 7f * scale
                textAlign = Paint.Align.CENTER
                typeface = resolveTypeface(config.fontKey, bold = true)
            }
            canvas.drawText("VERIFIED", cx, cy + 2f * scale, stText)
        }

        if (config.showSignature) {
            val sigX = w - margin - 72f * scale
            canvas.drawLine(sigX, footerY + 52f * scale, w - margin, footerY + 52f * scale, rowStroke)
            val sigPaint = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("Authorized Signatory", w - margin, footerY + 64f * scale, sigPaint)
        }

        if (config.showFooter && settings.invoiceFooter.isNotBlank()) {
            val ftPaint = Paint(mutedPaint).apply { textAlign = Paint.Align.CENTER }
            val footerTextY = (footerY + 94f * scale).coerceAtMost(h - 14f * scale)
            canvas.drawText(settings.invoiceFooter, w / 2f, footerTextY, ftPaint)
        }
    }

    private fun wrapTextToLines(text: String, paint: Paint, maxWidth: Float): List<String> {
        val clean = text.trim()
        if (clean.isEmpty()) return emptyList()
        val lines = mutableListOf<String>()
        var remaining = clean
        while (remaining.isNotEmpty()) {
            val count = paint.breakText(remaining, true, maxWidth, null).coerceAtLeast(1)
            if (count >= remaining.length) {
                lines.add(remaining)
                break
            }
            val slice = remaining.substring(0, count)
            val spaceIdx = slice.lastIndexOf(' ')
            val cut = if (spaceIdx > 2) spaceIdx else count
            lines.add(remaining.substring(0, cut).trimEnd())
            remaining = remaining.substring(cut).trimStart()
        }
        return lines
    }

    private fun drawThermalReceipt(
        canvas: Canvas?,
        w: Int,
        invoice: InvoiceEntity,
        items: List<InvoiceLineItem>,
        settings: ShopSettingsEntity,
        config: TemplateConfig,
        qrBitmap: Bitmap?
    ): Float {
        val isNarrow58 = w < 190
        val pad = if (isNarrow58) 5f else 8f
        val contentW = (w - pad * 2f).coerceAtLeast(100f)

        canvas?.drawColor(Color.WHITE)

        val shopTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = if (isNarrow58) 10.5f else 12.2f
            color = Color.BLACK
            textAlign = Paint.Align.CENTER
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = if (isNarrow58) 7.8f else 8.8f
            color = Color.BLACK
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = if (isNarrow58) 7.4f else 8.4f
            color = Color.BLACK
        }
        val smallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = if (isNarrow58) 6.9f else 7.8f
            color = Color.BLACK
        }
        val centerSmall = Paint(smallPaint).apply { textAlign = Paint.Align.CENTER }
        val centerBold = Paint(boldPaint).apply { textAlign = Paint.Align.CENTER }
        val rightBody = Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
        val rightBold = Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT }
        val totalLeftPaint = Paint(boldPaint).apply { textSize = if (isNarrow58) 9.4f else 10.6f }
        val totalRightPaint = Paint(totalLeftPaint).apply { textAlign = Paint.Align.RIGHT }
        val dividerPaint = Paint().apply {
            color = Color.BLACK
            strokeWidth = 0.8f
            pathEffect = DashPathEffect(floatArrayOf(3f, 2f), 0f)
        }

        var y = 14f

        wrapTextToLines(settings.shopName.uppercase(), shopTitlePaint, contentW).forEach { line ->
            canvas?.drawText(line, w / 2f, y, shopTitlePaint)
            y += if (isNarrow58) 11.5f else 13.5f
        }
        if (config.showAddress && settings.address.isNotBlank()) {
            wrapTextToLines(settings.address, centerSmall, contentW).take(2).forEach { line ->
                canvas?.drawText(line, w / 2f, y, centerSmall)
                y += 9f
            }
        }
        if (config.showPhone && settings.phone.isNotBlank()) {
            canvas?.drawText("Ph: ${settings.phone}", w / 2f, y, centerSmall)
            y += 9f
        }
        if (config.showGstin && settings.gstin.isNotBlank()) {
            canvas?.drawText("GSTIN: ${settings.gstin}", w / 2f, y, centerSmall)
            y += 9f
        }

        y += 1f
        canvas?.drawLine(pad, y, w - pad, y, dividerPaint)
        y += 10f

        canvas?.drawText(if (invoice.gstBill) "TAX INVOICE" else "CASH / RETAIL BILL", w / 2f, y, centerBold)
        y += 10f
        canvas?.drawText("No: ${invoice.invoiceNumber}", pad, y, boldPaint)
        canvas?.drawText(Formatters.formatDate(invoice.invoiceDateEpochMs), w - pad, y, rightBody)
        y += 10f
        canvas?.drawText("Cust: ${invoice.customerName}", pad, y, bodyPaint)
        y += 9.5f
        if (config.showPhone && invoice.customerPhone.isNotBlank()) {
            canvas?.drawText("Ph: ${invoice.customerPhone}", pad, y, smallPaint)
            y += 9f
        }

        canvas?.drawLine(pad, y, w - pad, y, dividerPaint)
        y += 10f

        items.forEach { item ->
            wrapTextToLines(item.productName, boldPaint, contentW).take(2).forEach { line ->
                canvas?.drawText(line, pad, y, boldPaint)
                y += 9.5f
            }
            val qtyLine = "${item.qty} x ${Formatters.formatCurrency(item.unitPrice, settings.currencySymbol)}"
            canvas?.drawText(qtyLine, pad, y, smallPaint)
            canvas?.drawText(Formatters.formatCurrency(item.lineTotal, settings.currencySymbol), w - pad, y, rightBold)
            y += 9.5f
            if (config.showImei && item.imeiNumbers.isNotEmpty()) {
                wrapTextToLines("IMEI: ${item.imeiNumbers.joinToString(",")}", smallPaint, contentW).take(2).forEach { imeiLine ->
                    canvas?.drawText(imeiLine, pad, y, smallPaint)
                    y += 8.5f
                }
            }
            if (config.showWarranty && item.warrantyMonths > 0) {
                canvas?.drawText("Warranty: ${item.warrantyMonths}m", pad, y, smallPaint)
                y += 8.5f
            }
            y += 1.5f
        }

        canvas?.drawLine(pad, y, w - pad, y, dividerPaint)
        y += 10f

        canvas?.drawText("Subtotal", pad, y, bodyPaint)
        canvas?.drawText(Formatters.formatCurrency(invoice.subtotal, settings.currencySymbol, true), w - pad, y, rightBody)
        y += 10f

        val totalDisc = invoice.itemDiscountTotal + invoice.billDiscountAmount
        if (config.showDiscount && totalDisc > 0.0) {
            canvas?.drawText("Discount", pad, y, bodyPaint)
            canvas?.drawText("-${Formatters.formatCurrency(totalDisc, settings.currencySymbol, true)}", w - pad, y, rightBody)
            y += 10f
        }
        if (invoice.gstBill && invoice.gstTotal > 0.0) {
            canvas?.drawText("GST (CGST+SGST)", pad, y, bodyPaint)
            canvas?.drawText(Formatters.formatCurrency(invoice.gstTotal, settings.currencySymbol, true), w - pad, y, rightBody)
            y += 10f
        }

        y += 1f
        canvas?.drawLine(pad, y, w - pad, y, dividerPaint)
        y += 12f
        canvas?.drawText("TOTAL", pad, y, totalLeftPaint)
        canvas?.drawText(Formatters.formatCurrency(invoice.grandTotal, settings.currencySymbol, true), w - pad, y, totalRightPaint)
        y += 11f
        canvas?.drawText("Paid (${invoice.paymentMethod})", pad, y, bodyPaint)
        canvas?.drawText(Formatters.formatCurrency(invoice.paidAmount, settings.currencySymbol, true), w - pad, y, rightBold)
        y += 10f
        if (invoice.dueAmount > 0.01) {
            canvas?.drawText("Balance Due", pad, y, boldPaint)
            canvas?.drawText(Formatters.formatCurrency(invoice.dueAmount, settings.currencySymbol, true), w - pad, y, rightBold)
            y += 10f
        }

        if (qrBitmap != null && config.showQrCode) {
            y += 4f
            val qSize = if (isNarrow58) 68f else 84f
            canvas?.drawBitmap(qrBitmap, null, RectF((w - qSize) / 2f, y, (w + qSize) / 2f, y + qSize), null)
            y += qSize + 9f
            canvas?.drawText("Scan to Pay (UPI)", w / 2f, y, centerSmall)
            y += 9f
        }

        y += 4f
        canvas?.drawText("*** THANK YOU VISIT AGAIN ***", w / 2f, y, centerBold)
        return y
    }

    fun generatePaymentReceiptPdf(
        context: Context,
        payment: com.example.data.local.CustomerPaymentEntity,
        customer: com.example.data.local.CustomerEntity,
        settings: ShopSettingsEntity,
        paperFormatKey: String = settings.paperFormat
    ): File {
        val paper = PaperFormat.fromKey(paperFormatKey)
        val w = paper.widthPt
        val h = if (paper.isThermalRoll) {
            val measured = renderPaymentReceipt(null, w, paper, payment, customer, settings)
            (measured + 14f).toInt().coerceAtLeast(130)
        } else {
            paper.heightPt
        }

        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, 1).create())
        renderPaymentReceipt(page.canvas, w, paper, payment, customer, settings)
        doc.finishPage(page)

        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val file = File(dir, "PaymentReceipt_${payment.id}_${paper.key}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    private fun renderPaymentReceipt(
        c: Canvas?,
        w: Int,
        paper: PaperFormat,
        payment: com.example.data.local.CustomerPaymentEntity,
        customer: com.example.data.local.CustomerEntity,
        settings: ShopSettingsEntity
    ): Float {
        val isThermal = paper.isThermalRoll
        val isNarrow58 = w < 190
        val s = if (isThermal) {
            if (isNarrow58) 0.78f else 0.92f
        } else {
            (w / 420f).coerceIn(0.68f, 1.45f)
        }

        c?.drawColor(Color.WHITE)

        val accent = android.graphics.Color.parseColor(settings.accentColorHex.ifBlank { "#1565C0" })
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isThermal) Color.BLACK else accent
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = if (isNarrow58) 10.5f else 14.5f * s
            textAlign = Paint.Align.CENTER
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isThermal) Color.BLACK else Color.parseColor("#1E293B")
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = if (isNarrow58) 7.6f else 10f * s
        }
        val boldPaint = Paint(bodyPaint).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val mutedCenter = Paint(bodyPaint).apply {
            color = if (isThermal) Color.BLACK else Color.parseColor("#64748B")
            textSize = if (isNarrow58) 7.0f else 8.5f * s
            textAlign = Paint.Align.CENTER
        }

        val pad = if (isNarrow58) 6f else 20f * s
        var y = if (isThermal) 14f else 32f * s
        c?.drawText(settings.shopName.uppercase(), w / 2f, y, headerPaint)
        y += 12f * s
        if (settings.phone.isNotBlank()) {
            c?.drawText("Ph: ${settings.phone}", w / 2f, y, mutedCenter)
            y += 11f * s
        }
        val subCenter = Paint(boldPaint).apply { textAlign = Paint.Align.CENTER }
        c?.drawText("PAYMENT RECEIPT (${paper.shortLabel})", w / 2f, y + 4f * s, subCenter)
        y += 16f * s

        val linePaint = Paint().apply {
            color = if (isThermal) Color.BLACK else Color.parseColor("#CBD5E1")
            strokeWidth = 0.8f
        }
        c?.drawLine(pad, y, w - pad, y, linePaint)
        y += 13f * s

        val rightP = Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT }
        fun drawRow(label: String, value: String) {
            c?.drawText(label, pad, y, bodyPaint)
            c?.drawText(value, w - pad, y, rightP)
            y += if (isThermal) 12f else 18f * s
        }

        drawRow("Receipt ID", payment.id.takeLast(8).uppercase())
        drawRow("Date", Formatters.formatDateTime(payment.paidAtEpochMs))
        drawRow("Customer", customer.name.take(if (isNarrow58) 18 else 24))
        if (customer.phone.isNotBlank()) drawRow("Phone", customer.phone)
        drawRow("Method", payment.paymentMethod)
        if (payment.note.isNotBlank()) drawRow("Note", payment.note.take(if (isNarrow58) 18 else 24))

        y += 4f * s
        val boxH = if (isNarrow58) 22f else 32f * s
        if (isThermal) {
            val strokeBox = Paint().apply {
                color = Color.BLACK
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            c?.drawRect(pad, y, w - pad, y + boxH, strokeBox)
        } else {
            val boxPaint = Paint().apply { color = Color.argb(24, Color.red(accent), Color.green(accent), Color.blue(accent)) }
            c?.drawRoundRect(pad, y, w - pad, y + boxH, 6f * s, 6f * s, boxPaint)
        }
        val amtPaint = Paint(headerPaint).apply {
            textAlign = Paint.Align.CENTER
            textSize = if (isNarrow58) 10f else 14f * s
        }
        c?.drawText("PAID: ${Formatters.formatCurrency(payment.amount, settings.currencySymbol, true)}", w / 2f, y + boxH * 0.68f, amtPaint)
        y += boxH + 14f * s

        drawRow("Balance Due", Formatters.formatCurrency(customer.pendingDues, settings.currencySymbol, true))

        y += 6f * s
        c?.drawText("Thank you for your payment!", w / 2f, y, mutedCenter)
        return y
    }

    private fun loadLogoBitmap(context: Context, logoUri: String?): Bitmap? {
        if (logoUri.isNullOrBlank()) return null
        return runCatching {
            context.contentResolver.openInputStream(Uri.parse(logoUri))?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }.getOrNull()
    }
}
