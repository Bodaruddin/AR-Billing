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
        val pageWidth = paper.widthPt
        val pageHeight = if (paper.isThermalRoll) {
            val baseH = if (paper == PaperFormat.THERMAL_58MM) 380 else 420
            val perItem = if (paper == PaperFormat.THERMAL_58MM) 44 else 52
            (baseH + items.size * perItem).coerceAtLeast(460)
        } else {
            paper.heightPt
        }

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val logoBitmap = loadLogoBitmap(context, settings.logoUri)
        val qrBitmap = if (config.showQrCode) {
            QrAndShareHelper.generateUpiQrBitmap(
                upiId = settings.upiId,
                shopName = settings.shopName,
                amount = if (invoice.dueAmount > 0.01) invoice.dueAmount else invoice.grandTotal,
                invoiceNumber = invoice.invoiceNumber,
                sizePx = 180
            )
        } else null

        if (template == InvoiceTemplateType.COMPACT_THERMAL || paper.isThermalRoll) {
            drawThermalReceipt(canvas, pageWidth, pageHeight, invoice, items, settings, config, qrBitmap)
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

        // Bottom Footer: QR, Terms, Stamp & Signature
        val footerY = (h - 118f * scale).coerceAtLeast(sy + 18f * scale)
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
            canvas.drawText(settings.invoiceFooter, w / 2f, h - 18f * scale, ftPaint)
        }
    }

    private fun drawThermalReceipt(
        canvas: Canvas,
        w: Int,
        h: Int,
        invoice: InvoiceEntity,
        items: List<InvoiceLineItem>,
        settings: ShopSettingsEntity,
        config: TemplateConfig,
        qrBitmap: Bitmap?
    ) {
        val tScale = (w / 226f).coerceIn(0.68f, 1.4f)
        val dashCount = if (w < 190) 26 else 36
        val dashes = "-".repeat(dashCount)

        canvas.drawColor(Color.WHITE)
        val monoBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = 10f * tScale
            color = Color.BLACK
        }
        val mono = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textSize = 7.8f * tScale
            color = Color.BLACK
        }
        val centerBold = Paint(monoBold).apply { textAlign = Paint.Align.CENTER }
        val center = Paint(mono).apply { textAlign = Paint.Align.CENTER }
        val rightBold = Paint(monoBold).apply { textSize = 8.5f * tScale; textAlign = Paint.Align.RIGHT }

        var y = 20f * tScale
        val pad = 8f * tScale
        canvas.drawText(settings.shopName.uppercase(), w / 2f, y, centerBold)
        y += 12f * tScale
        if (config.showAddress && settings.address.isNotBlank()) {
            canvas.drawText(settings.address.take(if (w < 190) 26 else 34), w / 2f, y, center)
            y += 10f * tScale
        }
        if (config.showPhone && settings.phone.isNotBlank()) {
            canvas.drawText("Ph: ${settings.phone}", w / 2f, y, center)
            y += 10f * tScale
        }
        if (config.showGstin && settings.gstin.isNotBlank()) {
            canvas.drawText("GSTIN: ${settings.gstin}", w / 2f, y, center)
            y += 10f * tScale
        }
        canvas.drawText(dashes, w / 2f, y, center)
        y += 11f * tScale
        canvas.drawText("${invoice.invoiceNumber}  ${Formatters.formatDate(invoice.invoiceDateEpochMs)}", pad, y, mono)
        y += 10f * tScale
        canvas.drawText("Cust: ${invoice.customerName.take(if (w < 190) 18 else 24)}", pad, y, mono)
        y += 10f * tScale
        canvas.drawText(dashes, w / 2f, y, center)
        y += 11f * tScale

        items.forEach { item ->
            canvas.drawText(item.productName.take(if (w < 190) 20 else 26), pad, y, monoBold.apply { textSize = 8f * tScale })
            y += 10f * tScale
            canvas.drawText("${item.qty} x ${Formatters.formatCurrency(item.unitPrice, settings.currencySymbol)}", pad, y, mono)
            canvas.drawText(Formatters.formatCurrency(item.lineTotal, settings.currencySymbol), w - pad, y, rightBold)
            y += 10f * tScale
            if (config.showImei && item.imeiNumbers.isNotEmpty()) {
                canvas.drawText("IMEI:${item.imeiNumbers.first().take(if (w < 190) 18 else 24)}", pad, y, mono)
                y += 9f * tScale
            }
        }

        canvas.drawText(dashes, w / 2f, y, center)
        y += 12f * tScale
        canvas.drawText("Subtotal", pad, y, mono)
        canvas.drawText(Formatters.formatCurrency(invoice.subtotal, settings.currencySymbol, true), w - pad, y, rightBold)
        y += 11f * tScale
        if (invoice.gstBill) {
            canvas.drawText("GST", pad, y, mono)
            canvas.drawText(Formatters.formatCurrency(invoice.gstTotal, settings.currencySymbol, true), w - pad, y, rightBold)
            y += 11f * tScale
        }
        canvas.drawText("TOTAL", pad, y, monoBold.apply { textSize = 9.5f * tScale })
        canvas.drawText(Formatters.formatCurrency(invoice.grandTotal, settings.currencySymbol, true), w - pad, y, rightBold.apply { textSize = 9.5f * tScale })
        y += 12f * tScale
        canvas.drawText("Paid (${invoice.paymentMethod})", pad, y, mono)
        canvas.drawText(Formatters.formatCurrency(invoice.paidAmount, settings.currencySymbol, true), w - pad, y, rightBold)
        y += 11f * tScale
        if (invoice.dueAmount > 0.01) {
            canvas.drawText("Balance Due", pad, y, mono)
            canvas.drawText(Formatters.formatCurrency(invoice.dueAmount, settings.currencySymbol, true), w - pad, y, rightBold)
            y += 11f * tScale
        }

        if (qrBitmap != null && config.showQrCode) {
            y += 8f * tScale
            val qSize = 86f * tScale
            canvas.drawBitmap(qrBitmap, null, RectF((w - qSize) / 2f, y, (w + qSize) / 2f, y + qSize), null)
            y += qSize + 10f * tScale
        }

        y += 6f * tScale
        canvas.drawText("*** THANK YOU VISIT AGAIN ***", w / 2f, y, center)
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
        val h = if (paper.isThermalRoll) 390 else paper.heightPt
        val s = (w / 420f).coerceIn(0.45f, 1.45f)

        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, 1).create())
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val accent = android.graphics.Color.parseColor(settings.accentColorHex.ifBlank { "#1565C0" })
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (paper.isThermalRoll) Color.BLACK else accent
            typeface = Typeface.create(if (paper.isThermalRoll) Typeface.MONOSPACE else Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 15f * s
            textAlign = Paint.Align.CENTER
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            typeface = Typeface.create(if (paper.isThermalRoll) Typeface.MONOSPACE else Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 10f * s
        }
        val boldPaint = Paint(bodyPaint).apply {
            typeface = Typeface.create(if (paper.isThermalRoll) Typeface.MONOSPACE else Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val mutedCenter = Paint(bodyPaint).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.5f * s
            textAlign = Paint.Align.CENTER
        }

        val pad = 20f * s
        var y = 32f * s
        c.drawText(settings.shopName.uppercase(), w / 2f, y, headerPaint)
        y += 14f * s
        if (settings.phone.isNotBlank()) {
            c.drawText("Ph: ${settings.phone}", w / 2f, y, mutedCenter)
            y += 12f * s
        }
        c.drawText("PAYMENT RECEIPT (${paper.shortLabel})", w / 2f, y + 6f * s, boldPaint.apply { textAlign = Paint.Align.CENTER })
        boldPaint.textAlign = Paint.Align.LEFT
        y += 22f * s

        val linePaint = Paint().apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 1f * s }
        c.drawLine(pad, y, w - pad, y, linePaint)
        y += 18f * s

        fun drawRow(label: String, value: String) {
            c.drawText(label, pad, y, bodyPaint)
            val rightP = Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT }
            c.drawText(value, w - pad, y, rightP)
            y += 18f * s
        }

        drawRow("Receipt ID", payment.id.takeLast(8).uppercase())
        drawRow("Date", Formatters.formatDateTime(payment.paidAtEpochMs))
        drawRow("Received From", customer.name.take(24))
        if (customer.phone.isNotBlank()) drawRow("Phone", customer.phone)
        drawRow("Payment Mode", payment.paymentMethod)
        if (payment.note.isNotBlank()) drawRow("Note", payment.note.take(24))

        y += 6f * s
        val boxPaint = Paint().apply { color = Color.argb(24, Color.red(accent), Color.green(accent), Color.blue(accent)) }
        c.drawRoundRect(pad, y, w - pad, y + 34f * s, 6f * s, 6f * s, boxPaint)
        val amtPaint = Paint(headerPaint).apply { textAlign = Paint.Align.CENTER; textSize = 15f * s }
        c.drawText("PAID: ${Formatters.formatCurrency(payment.amount, settings.currencySymbol, true)}", w / 2f, y + 22f * s, amtPaint)
        y += 48f * s

        drawRow("Remaining Customer Balance", Formatters.formatCurrency(customer.pendingDues, settings.currencySymbol, true))

        y += 18f * s
        c.drawText("Thank you for your payment!", w / 2f, y, mutedCenter)

        doc.finishPage(page)
        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val file = File(dir, "PaymentReceipt_${payment.id}_${paper.key}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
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
