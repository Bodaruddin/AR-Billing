package com.example.templates

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceLineItem
import com.example.data.local.LineItemJsonCodec
import com.example.data.local.ShopSettingsEntity
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlayfairFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.util.Formatters

@Composable
fun InvoiceLivePreview(
    invoice: InvoiceEntity,
    settings: ShopSettingsEntity,
    templateId: String = invoice.templateId,
    config: TemplateConfig = settings.toTemplateConfig(),
    modifier: Modifier = Modifier,
    compactThumbnail: Boolean = false
) {
    val template = remember(templateId) { InvoiceTemplateType.fromId(templateId) }
    val items = remember(invoice.itemsJson) { LineItemJsonCodec.decodeInvoiceItems(invoice.itemsJson) }
    val accent = remember(config.accentColorHex, template) {
        if (config.accentColorHex.isNotBlank()) config.accentColor()
        else Color(android.graphics.Color.parseColor(template.defaultAccentHex))
    }
    val fontFamily = remember(config.fontKey, template) {
        when {
            template == InvoiceTemplateType.COMPACT_THERMAL -> JetBrainsMonoFontFamily
            config.fontKey == TemplateFontKey.SERIF.key -> PlayfairFontFamily
            config.fontKey == TemplateFontKey.OUTFIT.key -> OutfitFontFamily
            config.fontKey == TemplateFontKey.MONO.key -> JetBrainsMonoFontFamily
            template == InvoiceTemplateType.CLASSIC_PROFESSIONAL -> PlayfairFontFamily
            else -> PlusJakartaFontFamily
        }
    }
    val qrBitmap: Bitmap? = remember(invoice.invoiceNumber, invoice.grandTotal, settings.upiId, config.showQrCode) {
        if (config.showQrCode) {
            QrAndShareHelper.generateUpiQrBitmap(
                upiId = settings.upiId,
                shopName = settings.shopName,
                amount = if (invoice.dueAmount > 0.01) invoice.dueAmount else invoice.grandTotal,
                invoiceNumber = invoice.invoiceNumber,
                sizePx = 180
            )
        } else null
    }

    val paper = remember(config.paperFormat) { PaperFormat.fromKey(config.paperFormat) }
    val sizeScale = when {
        compactThumbnail -> 0.72f
        paper == PaperFormat.THERMAL_58MM -> 0.84f
        paper == PaperFormat.MINI_4X6 -> 0.90f
        paper == PaperFormat.A5 -> 0.95f
        else -> 1f
    }
    val paperWidthModifier = when {
        compactThumbnail -> Modifier.fillMaxWidth()
        paper == PaperFormat.THERMAL_58MM -> Modifier.widthIn(max = 248.dp).fillMaxWidth()
        paper == PaperFormat.THERMAL_80MM || template == InvoiceTemplateType.COMPACT_THERMAL ->
            Modifier.widthIn(max = 310.dp).fillMaxWidth()
        paper == PaperFormat.MINI_4X6 -> Modifier.widthIn(max = 335.dp).fillMaxWidth()
        paper == PaperFormat.A5 -> Modifier.widthIn(max = 390.dp).fillMaxWidth()
        else -> Modifier.fillMaxWidth()
    }

    Surface(
        modifier = modifier.then(paperWidthModifier),
        color = Color.White,
        shape = RoundedCornerShape(if (compactThumbnail) 10.dp else 14.dp),
        shadowElevation = if (compactThumbnail) 2.dp else 6.dp,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        when {
            template == InvoiceTemplateType.COMPACT_THERMAL || paper.isThermalRoll ->
                CompactThermalPreview(invoice, items, settings, config, qrBitmap, sizeScale)
            template == InvoiceTemplateType.PREMIUM_BLACK ->
                PremiumBlackPreview(invoice, items, settings, config, fontFamily, qrBitmap, sizeScale)
            template == InvoiceTemplateType.ELEGANT_BLUE ->
                ElegantBluePreview(invoice, items, settings, config, accent, fontFamily, qrBitmap, sizeScale)
            template == InvoiceTemplateType.COLORFUL_RETAIL ->
                ColorfulRetailPreview(invoice, items, settings, config, accent, fontFamily, qrBitmap, sizeScale)
            template == InvoiceTemplateType.GST_PROFESSIONAL ->
                GstProfessionalPreview(invoice, items, settings, config, accent, fontFamily, qrBitmap, sizeScale)
            template == InvoiceTemplateType.PREMIUM_ELECTRONICS ->
                PremiumElectronicsPreview(invoice, items, settings, config, accent, fontFamily, qrBitmap, sizeScale)
            template == InvoiceTemplateType.MODERN_MINIMAL ->
                ModernMinimalPreview(invoice, items, settings, config, accent, fontFamily, qrBitmap, sizeScale)
            else ->
                ClassicProfessionalPreview(invoice, items, settings, config, accent, fontFamily, qrBitmap, sizeScale)
        }
    }
}

@Composable
private fun ClassicProfessionalPreview(
    invoice: InvoiceEntity,
    items: List<InvoiceLineItem>,
    settings: ShopSettingsEntity,
    config: TemplateConfig,
    accent: Color,
    font: FontFamily,
    qrBitmap: Bitmap?,
    scale: Float
) {
    Box(
        modifier = Modifier
            .padding((8 * scale).dp)
            .border(1.5.dp, accent)
            .padding((3 * scale).dp)
            .border(0.7.dp, accent.copy(alpha = 0.6f))
            .padding((10 * scale).dp)
    ) {
        Column {
            ShopHeaderBlock(settings, config, accent, font, centered = true, onDark = false, scale = scale)
            Spacer(Modifier.height((6 * scale).dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(accent.copy(alpha = 0.12f))
                    .border(0.8.dp, accent)
                    .padding(vertical = (4 * scale).dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (invoice.gstBill) "TAX INVOICE" else "CASH / CREDIT BILL",
                    color = accent,
                    fontFamily = font,
                    fontWeight = FontWeight.Bold,
                    fontSize = (11 * scale).sp
                )
            }
            Spacer(Modifier.height((8 * scale).dp))
            CustomerMetaGrid(invoice, config, font, bordered = true, accent = accent, scale = scale)
            Spacer(Modifier.height((8 * scale).dp))
            InvoiceItemTable(invoice, items, settings.currencySymbol, config, accent, font, bordered = true, scale = scale)
            Spacer(Modifier.height((8 * scale).dp))
            TotalsAndQrFooter(invoice, settings, config, accent, font, qrBitmap, scale)
        }
    }
}

@Composable
private fun ModernMinimalPreview(
    invoice: InvoiceEntity,
    items: List<InvoiceLineItem>,
    settings: ShopSettingsEntity,
    config: TemplateConfig,
    accent: Color,
    font: FontFamily,
    qrBitmap: Bitmap?,
    scale: Float
) {
    Column(modifier = Modifier.padding((14 * scale).dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                ShopHeaderBlock(settings, config, accent, font, centered = false, onDark = false, scale = scale)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "INVOICE",
                    fontFamily = font,
                    fontWeight = FontWeight.Bold,
                    fontSize = (18 * scale).sp,
                    color = accent
                )
                Text(
                    text = invoice.invoiceNumber,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = (10 * scale).sp,
                    color = Color(0xFF475569)
                )
                Text(
                    text = Formatters.formatDate(invoice.invoiceDateEpochMs),
                    fontFamily = font,
                    fontSize = (9 * scale).sp,
                    color = Color(0xFF64748B)
                )
            }
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = (8 * scale).dp), thickness = 1.dp, color = accent)
        CustomerMetaGrid(invoice, config, font, bordered = false, accent = accent, scale = scale)
        Spacer(Modifier.height((8 * scale).dp))
        InvoiceItemTable(invoice, items, settings.currencySymbol, config, accent, font, bordered = false, scale = scale)
        Spacer(Modifier.height((10 * scale).dp))
        TotalsAndQrFooter(invoice, settings, config, accent, font, qrBitmap, scale)
    }
}

@Composable
private fun PremiumBlackPreview(
    invoice: InvoiceEntity,
    items: List<InvoiceLineItem>,
    settings: ShopSettingsEntity,
    config: TemplateConfig,
    font: FontFamily,
    qrBitmap: Bitmap?,
    scale: Float
) {
    val obsidian = Color(0xFF111827)
    val gold = Color(0xFFF59E0B)
    Column {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(obsidian)
                .padding((14 * scale).dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    ShopHeaderBlock(settings, config, gold, font, centered = false, onDark = true, scale = scale)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (invoice.gstBill) "TAX INVOICE" else "INVOICE",
                        color = gold,
                        fontFamily = font,
                        fontWeight = FontWeight.Bold,
                        fontSize = (12 * scale).sp
                    )
                    Text(
                        text = invoice.invoiceNumber,
                        color = Color.White,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = (11 * scale).sp
                    )
                    Text(
                        text = Formatters.formatDate(invoice.invoiceDateEpochMs),
                        color = Color(0xFFCBD5E1),
                        fontSize = (8.5 * scale).sp
                    )
                }
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height((3 * scale).dp).background(gold))
        Column(modifier = Modifier.padding((12 * scale).dp)) {
            CustomerMetaGrid(invoice, config, font, bordered = true, accent = obsidian, scale = scale)
            Spacer(Modifier.height((8 * scale).dp))
            InvoiceItemTable(invoice, items, settings.currencySymbol, config, obsidian, font, bordered = false, scale = scale)
            Spacer(Modifier.height((8 * scale).dp))
            TotalsAndQrFooter(invoice, settings, config, obsidian, font, qrBitmap, scale)
        }
    }
}

@Composable
private fun ElegantBluePreview(
    invoice: InvoiceEntity,
    items: List<InvoiceLineItem>,
    settings: ShopSettingsEntity,
    config: TemplateConfig,
    accent: Color,
    font: FontFamily,
    qrBitmap: Bitmap?,
    scale: Float
) {
    Column(modifier = Modifier.padding((10 * scale).dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape((10 * scale).dp))
                .background(Brush.horizontalGradient(listOf(accent, Color(0xFF1E40AF))))
                .padding((12 * scale).dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    ShopHeaderBlock(settings, config, Color.White, font, centered = false, onDark = true, scale = scale)
                }
                Surface(
                    color = Color.White.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(modifier = Modifier.padding((8 * scale).dp), horizontalAlignment = Alignment.End) {
                        Text(invoice.invoiceNumber, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (11 * scale).sp)
                        Text(Formatters.formatDate(invoice.invoiceDateEpochMs), color = Color(0xFFE0E7FF), fontSize = (8.5 * scale).sp)
                    }
                }
            }
        }
        Spacer(Modifier.height((8 * scale).dp))
        CustomerMetaGrid(invoice, config, font, bordered = true, accent = accent, scale = scale)
        Spacer(Modifier.height((8 * scale).dp))
        InvoiceItemTable(invoice, items, settings.currencySymbol, config, accent, font, bordered = false, scale = scale)
        Spacer(Modifier.height((8 * scale).dp))
        TotalsAndQrFooter(invoice, settings, config, accent, font, qrBitmap, scale)
    }
}

@Composable
private fun ColorfulRetailPreview(
    invoice: InvoiceEntity,
    items: List<InvoiceLineItem>,
    settings: ShopSettingsEntity,
    config: TemplateConfig,
    accent: Color,
    font: FontFamily,
    qrBitmap: Bitmap?,
    scale: Float
) {
    Column(modifier = Modifier.padding((10 * scale).dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape((12 * scale).dp))
                .background(Brush.linearGradient(listOf(Color(0xFF7C3AED), Color(0xFFEC4899), Color(0xFFF59E0B))))
                .padding((12 * scale).dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    ShopHeaderBlock(settings, config, Color.White, font, centered = false, onDark = true, scale = scale)
                }
                Surface(color = Color.White, shape = RoundedCornerShape(20.dp)) {
                    Text(
                        text = invoice.invoiceNumber,
                        color = Color(0xFF7C3AED),
                        fontWeight = FontWeight.Bold,
                        fontSize = (10 * scale).sp,
                        modifier = Modifier.padding(horizontal = (8 * scale).dp, vertical = (4 * scale).dp)
                    )
                }
            }
        }
        Spacer(Modifier.height((8 * scale).dp))
        CustomerMetaGrid(invoice, config, font, bordered = false, accent = Color(0xFF7C3AED), scale = scale)
        Spacer(Modifier.height((8 * scale).dp))
        items.forEachIndexed { index, item ->
            Surface(
                color = if (index % 2 == 0) Color(0xFFF5F3FF) else Color(0xFFFDF2F8),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = (2.5 * scale).dp)
            ) {
                Row(
                    modifier = Modifier.padding((7 * scale).dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.productName, fontWeight = FontWeight.SemiBold, fontSize = (9.5 * scale).sp, color = Color(0xFF0F172A))
                        val meta = buildList {
                            add("Qty: ${item.qty}")
                            if (config.showImei && item.imeiNumbers.isNotEmpty()) add("IMEI: ${item.imeiNumbers.first()}")
                            if (config.showWarranty && item.warrantyMonths > 0) add("${item.warrantyMonths}m War.")
                        }.joinToString(" • ")
                        Text(meta, fontSize = (8 * scale).sp, color = Color(0xFF64748B))
                    }
                    Text(
                        Formatters.formatCurrency(item.lineTotal, settings.currencySymbol),
                        fontWeight = FontWeight.Bold,
                        fontSize = (10 * scale).sp,
                        color = Color(0xFF7C3AED)
                    )
                }
            }
        }
        Spacer(Modifier.height((8 * scale).dp))
        TotalsAndQrFooter(invoice, settings, config, Color(0xFF7C3AED), font, qrBitmap, scale)
    }
}

@Composable
private fun CompactThermalPreview(
    invoice: InvoiceEntity,
    items: List<InvoiceLineItem>,
    settings: ShopSettingsEntity,
    config: TemplateConfig,
    qrBitmap: Bitmap?,
    scale: Float
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFFFCFDFD))
            .padding((10 * scale).dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = settings.shopName.uppercase(),
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (11.5 * scale).sp,
            color = Color.Black,
            textAlign = TextAlign.Center
        )
        if (config.showAddress && settings.address.isNotBlank()) {
            Text(settings.address, fontFamily = JetBrainsMonoFontFamily, fontSize = (8 * scale).sp, color = Color(0xFF334155), textAlign = TextAlign.Center)
        }
        if (config.showPhone && settings.phone.isNotBlank()) {
            Text("Ph: ${settings.phone}", fontFamily = JetBrainsMonoFontFamily, fontSize = (8 * scale).sp, color = Color(0xFF334155))
        }
        if (config.showGstin && settings.gstin.isNotBlank()) {
            Text("GSTIN: ${settings.gstin}", fontFamily = JetBrainsMonoFontFamily, fontSize = (8 * scale).sp, color = Color(0xFF334155))
        }
        Text("--------------------------------", fontFamily = JetBrainsMonoFontFamily, fontSize = (8.5 * scale).sp, color = Color(0xFF64748B))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Bill: ${invoice.invoiceNumber}", fontFamily = JetBrainsMonoFontFamily, fontSize = (8.5 * scale).sp, color = Color.Black)
            Text(Formatters.formatDate(invoice.invoiceDateEpochMs), fontFamily = JetBrainsMonoFontFamily, fontSize = (8.5 * scale).sp, color = Color.Black)
        }
        Text("Cust: ${invoice.customerName}", fontFamily = JetBrainsMonoFontFamily, fontSize = (8.5 * scale).sp, color = Color.Black, modifier = Modifier.fillMaxWidth())
        Text("--------------------------------", fontFamily = JetBrainsMonoFontFamily, fontSize = (8.5 * scale).sp, color = Color(0xFF64748B))
        items.forEach { item ->
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = (2 * scale).dp)) {
                Text(item.productName, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = (8.5 * scale).sp, color = Color.Black)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${item.qty} x ${Formatters.formatCurrency(item.unitPrice, settings.currencySymbol)}", fontFamily = JetBrainsMonoFontFamily, fontSize = (8 * scale).sp, color = Color(0xFF334155))
                    Text(Formatters.formatCurrency(item.lineTotal, settings.currencySymbol), fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = (8.5 * scale).sp, color = Color.Black)
                }
                if (config.showImei && item.imeiNumbers.isNotEmpty()) {
                    Text("IMEI:${item.imeiNumbers.joinToString(",")}", fontFamily = JetBrainsMonoFontFamily, fontSize = (7.5 * scale).sp, color = Color(0xFF475569))
                }
            }
        }
        Text("--------------------------------", fontFamily = JetBrainsMonoFontFamily, fontSize = (8.5 * scale).sp, color = Color(0xFF64748B))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("TOTAL", fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = (10 * scale).sp, color = Color.Black)
            Text(Formatters.formatCurrency(invoice.grandTotal, settings.currencySymbol, true), fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = (10 * scale).sp, color = Color.Black)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Paid (${invoice.paymentMethod})", fontFamily = JetBrainsMonoFontFamily, fontSize = (8 * scale).sp, color = Color(0xFF334155))
            Text(Formatters.formatCurrency(invoice.paidAmount, settings.currencySymbol), fontFamily = JetBrainsMonoFontFamily, fontSize = (8 * scale).sp, color = Color(0xFF334155))
        }
        if (qrBitmap != null && config.showQrCode) {
            Spacer(Modifier.height((6 * scale).dp))
            Image(bitmap = qrBitmap.asImageBitmap(), contentDescription = "UPI QR", modifier = Modifier.size((52 * scale).dp))
        }
        Text("*** THANK YOU VISIT AGAIN ***", fontFamily = JetBrainsMonoFontFamily, fontSize = (8 * scale).sp, color = Color(0xFF475569), modifier = Modifier.padding(top = (4 * scale).dp))
    }
}

@Composable
private fun GstProfessionalPreview(
    invoice: InvoiceEntity,
    items: List<InvoiceLineItem>,
    settings: ShopSettingsEntity,
    config: TemplateConfig,
    accent: Color,
    font: FontFamily,
    qrBitmap: Bitmap?,
    scale: Float
) {
    Column(
        modifier = Modifier
            .padding((8 * scale).dp)
            .border(1.2.dp, accent)
            .padding((8 * scale).dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().background(accent).padding((8 * scale).dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("TAX INVOICE (ORIGINAL FOR RECIPIENT)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = (9.5 * scale).sp)
            if (config.showGstin && settings.gstin.isNotBlank()) {
                Text("GSTIN: ${settings.gstin}", color = Color.White, fontFamily = JetBrainsMonoFontFamily, fontSize = (8.5 * scale).sp)
            }
        }
        Spacer(Modifier.height((6 * scale).dp))
        ShopHeaderBlock(settings, config, accent, font, centered = false, onDark = false, scale = scale)
        Spacer(Modifier.height((6 * scale).dp))
        CustomerMetaGrid(invoice, config, font, bordered = true, accent = accent, scale = scale)
        Spacer(Modifier.height((6 * scale).dp))
        InvoiceItemTable(invoice, items, settings.currencySymbol, config, accent, font, bordered = true, scale = scale)
        if (invoice.gstBill) {
            Spacer(Modifier.height((6 * scale).dp))
            Surface(color = accent.copy(alpha = 0.08f), shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding((6 * scale).dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val halfGst = invoice.gstTotal / 2.0
                    Text("CGST: ${Formatters.formatCurrency(halfGst, settings.currencySymbol, true)}", fontSize = (8.5 * scale).sp, fontWeight = FontWeight.Medium, color = accent)
                    Text("SGST: ${Formatters.formatCurrency(halfGst, settings.currencySymbol, true)}", fontSize = (8.5 * scale).sp, fontWeight = FontWeight.Medium, color = accent)
                    Text("IGST: ₹0.00", fontSize = (8.5 * scale).sp, color = Color(0xFF64748B))
                }
            }
        }
        Spacer(Modifier.height((6 * scale).dp))
        TotalsAndQrFooter(invoice, settings, config, accent, font, qrBitmap, scale)
    }
}

@Composable
private fun PremiumElectronicsPreview(
    invoice: InvoiceEntity,
    items: List<InvoiceLineItem>,
    settings: ShopSettingsEntity,
    config: TemplateConfig,
    accent: Color,
    font: FontFamily,
    qrBitmap: Bitmap?,
    scale: Float
) {
    Column(modifier = Modifier.padding((10 * scale).dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0F172A), RoundedCornerShape((8 * scale).dp))
                .padding((10 * scale).dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                ShopHeaderBlock(settings, config, Color(0xFF38BDF8), font, centered = false, onDark = true, scale = scale)
            }
            Column(horizontalAlignment = Alignment.End) {
                Surface(color = Color(0xFF0284C7), shape = RoundedCornerShape(6.dp)) {
                    Text(
                        "IMEI & WARRANTY BILL",
                        color = Color.White,
                        fontSize = (7.5 * scale).sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = (6 * scale).dp, vertical = (3 * scale).dp)
                    )
                }
                Spacer(Modifier.height((4 * scale).dp))
                Text(invoice.invoiceNumber, color = Color.White, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = (10.5 * scale).sp)
            }
        }
        Spacer(Modifier.height((8 * scale).dp))
        CustomerMetaGrid(invoice, config, font, bordered = true, accent = accent, scale = scale)
        Spacer(Modifier.height((8 * scale).dp))
        items.forEach { item ->
            Surface(
                color = Color(0xFFF8FAFC),
                border = BorderStroke(0.8.dp, Color(0xFFCBD5E1)),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = (3 * scale).dp)
            ) {
                Column(modifier = Modifier.padding((8 * scale).dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(item.productName, fontWeight = FontWeight.Bold, fontSize = (9.5 * scale).sp, color = Color(0xFF0F172A))
                        Text(Formatters.formatCurrency(item.lineTotal, settings.currencySymbol), fontWeight = FontWeight.Bold, fontSize = (9.5 * scale).sp, color = accent)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = buildList {
                                if (item.brand.isNotBlank()) add(item.brand)
                                if (item.model.isNotBlank()) add(item.model)
                                add("Qty ${item.qty}")
                            }.joinToString(" • "),
                            fontSize = (8 * scale).sp,
                            color = Color(0xFF64748B)
                        )
                        if (config.showWarranty && item.warrantyMonths > 0) {
                            Text("${item.warrantyMonths}M Brand Warranty", fontSize = (8 * scale).sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF0284C7))
                        }
                    }
                    if (config.showImei && (item.imeiNumbers.isNotEmpty() || item.serialNumber.isNotBlank())) {
                        Text(
                            text = buildList {
                                if (item.imeiNumbers.isNotEmpty()) add("IMEI: ${item.imeiNumbers.joinToString(", ")}")
                                if (item.serialNumber.isNotBlank()) add("S/N: ${item.serialNumber}")
                            }.joinToString(" | "),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = (7.8 * scale).sp,
                            color = Color(0xFF0F172A),
                            modifier = Modifier.padding(top = (2 * scale).dp)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height((8 * scale).dp))
        TotalsAndQrFooter(invoice, settings, config, accent, font, qrBitmap, scale)
    }
}

@Composable
private fun ShopHeaderBlock(
    settings: ShopSettingsEntity,
    config: TemplateConfig,
    accent: Color,
    font: FontFamily,
    centered: Boolean,
    onDark: Boolean,
    scale: Float
) {
    val titleColor = if (onDark) Color.White else accent
    val subColor = if (onDark) Color(0xFFE2E8F0) else Color(0xFF475569)
    val align = if (centered) Alignment.CenterHorizontally else Alignment.Start
    val textAlign = if (centered) TextAlign.Center else TextAlign.Start

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (centered) Arrangement.Center else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!settings.logoUri.isNullOrBlank() && config.logoPlacement == "LEFT") {
            Image(
                painter = rememberAsyncImagePainter(settings.logoUri),
                contentDescription = "Shop Logo",
                modifier = Modifier.size((34 * scale).dp).clip(CircleShape),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.width((8 * scale).dp))
        }
        Column(horizontalAlignment = align) {
            Text(
                text = settings.shopName,
                color = titleColor,
                fontFamily = font,
                fontWeight = FontWeight.Bold,
                fontSize = (13.5 * scale).sp,
                textAlign = textAlign,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (config.showAddress && settings.address.isNotBlank()) {
                Text(settings.address, color = subColor, fontSize = (8.2 * scale).sp, textAlign = textAlign, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val line = buildList {
                if (config.showPhone && settings.phone.isNotBlank()) add("Ph: ${settings.phone}")
                if (config.showGstin && settings.gstin.isNotBlank()) add("GSTIN: ${settings.gstin}")
            }.joinToString(" | ")
            if (line.isNotBlank()) {
                Text(line, color = subColor, fontSize = (8 * scale).sp, textAlign = textAlign, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun CustomerMetaGrid(
    invoice: InvoiceEntity,
    config: TemplateConfig,
    font: FontFamily,
    bordered: Boolean,
    accent: Color,
    scale: Float
) {
    Surface(
        color = Color(0xFFF8FAFC),
        border = if (bordered) BorderStroke(0.7.dp, accent.copy(alpha = 0.35f)) else null,
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding((8 * scale).dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("BILL TO", fontSize = (7.5 * scale).sp, color = Color(0xFF64748B), fontWeight = FontWeight.Bold)
                Text(invoice.customerName, fontFamily = font, fontWeight = FontWeight.Bold, fontSize = (10 * scale).sp, color = Color(0xFF0F172A))
                if (config.showPhone && invoice.customerPhone.isNotBlank()) {
                    Text(invoice.customerPhone, fontSize = (8.5 * scale).sp, color = Color(0xFF475569))
                }
                if (config.showAddress && invoice.customerAddress.isNotBlank()) {
                    Text(invoice.customerAddress, fontSize = (8 * scale).sp, color = Color(0xFF64748B), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Inv: ${invoice.invoiceNumber}", fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = (9 * scale).sp, color = Color(0xFF0F172A))
                Text(Formatters.formatDate(invoice.invoiceDateEpochMs), fontSize = (8.2 * scale).sp, color = Color(0xFF64748B))
                Text("${invoice.paymentStatus} • ${invoice.paymentMethod}", fontSize = (8.2 * scale).sp, fontWeight = FontWeight.SemiBold, color = accent)
            }
        }
    }
}

@Composable
private fun InvoiceItemTable(
    invoice: InvoiceEntity,
    items: List<InvoiceLineItem>,
    currencySymbol: String,
    config: TemplateConfig,
    accent: Color,
    font: FontFamily,
    bordered: Boolean,
    scale: Float
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(accent, RoundedCornerShape(4.dp))
                .padding(horizontal = (6 * scale).dp, vertical = (4 * scale).dp)
        ) {
            Text("Item", color = Color.White, fontWeight = FontWeight.Bold, fontSize = (8.5 * scale).sp, modifier = Modifier.weight(2.2f))
            Text("Qty", color = Color.White, fontWeight = FontWeight.Bold, fontSize = (8.5 * scale).sp, modifier = Modifier.weight(0.5f), textAlign = TextAlign.Center)
            Text("Rate", color = Color.White, fontWeight = FontWeight.Bold, fontSize = (8.5 * scale).sp, modifier = Modifier.weight(0.9f), textAlign = TextAlign.End)
            Text("Total", color = Color.White, fontWeight = FontWeight.Bold, fontSize = (8.5 * scale).sp, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        }
        items.forEachIndexed { idx, item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (idx % 2 == 1) Color(0xFFF8FAFC) else Color.White)
                    .then(if (bordered) Modifier.border(0.4.dp, Color(0xFFE2E8F0)) else Modifier)
                    .padding(horizontal = (6 * scale).dp, vertical = (5 * scale).dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(2.2f)) {
                    Text(item.productName, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = (9 * scale).sp, color = Color(0xFF0F172A))
                    val meta = buildList {
                        if (config.showHsn && item.hsnCode.isNotBlank()) add("HSN:${item.hsnCode}")
                        if (config.showImei && item.imeiNumbers.isNotEmpty()) add("IMEI:${item.imeiNumbers.first()}")
                        if (config.showWarranty && item.warrantyMonths > 0) add("${item.warrantyMonths}m")
                    }.joinToString(" • ")
                    if (meta.isNotBlank()) {
                        Text(meta, fontSize = (7.5 * scale).sp, color = Color(0xFF64748B), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Text("${item.qty}", fontSize = (8.5 * scale).sp, color = Color(0xFF0F172A), modifier = Modifier.weight(0.5f), textAlign = TextAlign.Center)
                Text(Formatters.formatCurrency(item.unitPrice, currencySymbol), fontSize = (8.5 * scale).sp, color = Color(0xFF334155), modifier = Modifier.weight(0.9f), textAlign = TextAlign.End)
                Text(Formatters.formatCurrency(item.lineTotal, currencySymbol), fontWeight = FontWeight.Bold, fontSize = (8.8 * scale).sp, color = Color(0xFF0F172A), modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            }
        }
    }
}

@Composable
private fun TotalsAndQrFooter(
    invoice: InvoiceEntity,
    settings: ShopSettingsEntity,
    config: TemplateConfig,
    accent: Color,
    font: FontFamily,
    qrBitmap: Bitmap?,
    scale: Float
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            if (qrBitmap != null && config.showQrCode) {
                Image(
                    bitmap = qrBitmap.asImageBitmap(),
                    contentDescription = "UPI QR Code",
                    modifier = Modifier.size((48 * scale).dp).border(0.6.dp, Color(0xFFE2E8F0))
                )
                Spacer(Modifier.width((6 * scale).dp))
            }
            Column {
                if (config.showTerms) {
                    Text("Terms:", fontWeight = FontWeight.Bold, fontSize = (8 * scale).sp, color = Color(0xFF334155))
                    Text(
                        text = invoice.terms.ifBlank { settings.termsAndConditions },
                        fontSize = (7 * scale).sp,
                        color = Color(0xFF64748B),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(Modifier.width((8 * scale).dp))
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.widthIn(min = (118 * scale).dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Subtotal", fontSize = (8.2 * scale).sp, color = Color(0xFF64748B))
                Text(Formatters.formatCurrency(invoice.subtotal, settings.currencySymbol), fontSize = (8.2 * scale).sp, color = Color(0xFF0F172A))
            }
            val disc = invoice.itemDiscountTotal + invoice.billDiscountAmount
            if (config.showDiscount && disc > 0.0) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Discount", fontSize = (8.2 * scale).sp, color = Color(0xFF64748B))
                    Text("-${Formatters.formatCurrency(disc, settings.currencySymbol)}", fontSize = (8.2 * scale).sp, color = Color(0xFFDC2626))
                }
            }
            if (invoice.gstBill) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("GST", fontSize = (8.2 * scale).sp, color = Color(0xFF64748B))
                    Text(Formatters.formatCurrency(invoice.gstTotal, settings.currencySymbol), fontSize = (8.2 * scale).sp, color = Color(0xFF0F172A))
                }
            }
            Spacer(Modifier.height((3 * scale).dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(accent, RoundedCornerShape(4.dp))
                    .padding(horizontal = (6 * scale).dp, vertical = (4 * scale).dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("TOTAL", color = Color.White, fontFamily = font, fontWeight = FontWeight.Bold, fontSize = (9 * scale).sp)
                    Text(Formatters.formatCurrency(invoice.grandTotal, settings.currencySymbol), color = Color.White, fontFamily = font, fontWeight = FontWeight.Bold, fontSize = (9.5 * scale).sp)
                }
            }
            if (invoice.dueAmount > 0.01) {
                Text("Due: ${Formatters.formatCurrency(invoice.dueAmount, settings.currencySymbol)}", fontSize = (8 * scale).sp, fontWeight = FontWeight.Bold, color = Color(0xFFDC2626))
            }
            if (config.showSignature || config.showStamp) {
                Spacer(Modifier.height((6 * scale).dp))
                Row(horizontalArrangement = Arrangement.spacedBy((6 * scale).dp), verticalAlignment = Alignment.CenterVertically) {
                    if (config.showStamp) {
                        Box(
                            modifier = Modifier
                                .size((24 * scale).dp)
                                .border(1.dp, accent, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("SEAL", fontSize = (6 * scale).sp, fontWeight = FontWeight.Bold, color = accent)
                        }
                    }
                    if (config.showSignature) {
                        Text("Auth. Signatory", fontSize = (7.2 * scale).sp, color = Color(0xFF475569))
                    }
                }
            }
        }
    }
    if (config.showFooter && settings.invoiceFooter.isNotBlank()) {
        Text(
            text = settings.invoiceFooter,
            fontSize = (7.5 * scale).sp,
            color = Color(0xFF64748B),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = (6 * scale).dp)
        )
    }
}
