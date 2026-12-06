package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceLineItem
import com.example.data.local.LineItemJsonCodec
import com.example.data.local.ShopSettingsEntity
import com.example.templates.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplatesStudioScreen(
    settings: ShopSettingsEntity,
    onBack: () -> Unit,
    onSaveSettings: (ShopSettingsEntity) -> Unit
) {
    var selectedTemplate by remember(settings.defaultTemplateId) {
        mutableStateOf(InvoiceTemplateType.fromId(settings.defaultTemplateId))
    }
    var config by remember(settings) { mutableStateOf(settings.toTemplateConfig()) }
    var gstTemplateId by remember(settings.gstTemplateId) { mutableStateOf(settings.gstTemplateId) }
    var nonGstTemplateId by remember(settings.nonGstTemplateId) { mutableStateOf(settings.nonGstTemplateId) }
    var thermalTemplateId by remember(settings.thermalTemplateId) { mutableStateOf(settings.thermalTemplateId) }
    var footerNote by remember(settings.invoiceFooter) { mutableStateOf(settings.invoiceFooter) }
    var termsText by remember(settings.termsAndConditions) { mutableStateOf(settings.termsAndConditions) }

    // Sample preview bill used ONLY inside the template studio preview canvas
    val previewInvoice = remember(settings, selectedTemplate) {
        val sampleItems = listOf(
            InvoiceLineItem(
                productId = "preview_1",
                productName = "Samsung Galaxy A16 5G (128GB)",
                brand = "Samsung",
                model = "SM-A166B",
                hsnCode = "8517",
                qty = 1,
                unitPrice = 15678.0,
                gstRate = 18.0,
                gstAmount = 2822.0,
                lineTotal = 18500.0,
                warrantyMonths = 12,
                imeiNumbers = listOf("356938035643809")
            )
        )
        InvoiceEntity(
            invoiceNumber = "${settings.invoicePrefix}-${settings.nextInvoiceNumber}",
            customerName = "Rahul Das",
            customerPhone = "9876543210",
            customerAddress = "Indiranagar, Bengaluru",
            gstBill = true,
            subtotal = 15678.0,
            gstTotal = 2822.0,
            grandTotal = 18500.0,
            paidAmount = 18500.0,
            dueAmount = 0.0,
            paymentStatus = "PAID",
            paymentMethod = "UPI",
            templateId = selectedTemplate.id,
            terms = termsText,
            itemsJson = LineItemJsonCodec.encodeInvoiceItems(sampleItems)
        )
    }

    fun buildUpdatedSettings(makeDefault: Boolean = false): ShopSettingsEntity {
        return settings.copy(
            defaultTemplateId = if (makeDefault) selectedTemplate.id else settings.defaultTemplateId,
            gstTemplateId = gstTemplateId,
            nonGstTemplateId = nonGstTemplateId,
            thermalTemplateId = thermalTemplateId,
            paperFormat = config.paperFormat,
            logoPlacement = config.logoPlacement,
            accentColorHex = config.accentColorHex,
            fontKey = config.fontKey,
            showGstin = config.showGstin,
            showPhone = config.showPhone,
            showAddress = config.showAddress,
            showImei = config.showImei,
            showHsn = config.showHsn,
            showWarranty = config.showWarranty,
            showDiscount = config.showDiscount,
            showPaymentDetails = config.showPaymentDetails,
            showQrCode = config.showQrCode,
            showSignature = config.showSignature,
            showStamp = config.showStamp,
            showTerms = config.showTerms,
            showFooter = config.showFooter,
            invoiceFooter = footerNote,
            termsAndConditions = termsText
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Invoice Templates Studio (8)", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Button(
                        onClick = { onSaveSettings(buildUpdatedSettings(makeDefault = true)) },
                        modifier = Modifier.padding(end = 10.dp).testTag("save_default_template_button")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save Default")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp)
        ) {
            // 1. Visual Gallery of all 8 templates
            item {
                Text("Select Template Design", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    InvoiceTemplateType.entries.forEach { tpl ->
                        val isSelected = selectedTemplate == tpl
                        Surface(
                            onClick = {
                                selectedTemplate = tpl
                                config = config.copy(accentColorHex = tpl.defaultAccentHex)
                            },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(if (isSelected) 2.5.dp else 1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.width(210.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Box(modifier = Modifier.height(175.dp).fillMaxWidth()) {
                                    InvoiceLivePreview(
                                        invoice = previewInvoice.copy(templateId = tpl.id),
                                        settings = settings,
                                        templateId = tpl.id,
                                        config = config.copy(accentColorHex = tpl.defaultAccentHex),
                                        compactThumbnail = true
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(tpl.title, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, maxLines = 1)
                                Text(tpl.recommendedFor, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            // 2. Full Live Preview
            item {
                Text("Live Invoice Preview — ${selectedTemplate.title}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    InvoiceLivePreview(
                        invoice = previewInvoice,
                        settings = settings.copy(invoiceFooter = footerNote, termsAndConditions = termsText),
                        templateId = selectedTemplate.id,
                        config = config
                    )
                }
            }

            // 3. Format, Colors, Fonts & Logo Placement
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Layout, Colors & Fonts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }

                        Text("Paper / Receipt Size", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PaperFormat.entries.forEach { pf ->
                                FilterChip(
                                    selected = config.paperFormat == pf.key,
                                    onClick = { config = config.copy(paperFormat = pf.key) },
                                    label = { Text(pf.label, fontSize = 11.5.sp) },
                                    modifier = Modifier.testTag("studio_paper_${pf.key}")
                                )
                            }
                        }

                        Text("Logo Placement", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LogoPlacement.entries.forEach { lp ->
                                FilterChip(
                                    selected = config.logoPlacement == lp.key,
                                    onClick = { config = config.copy(logoPlacement = lp.key) },
                                    label = { Text(lp.label) }
                                )
                            }
                        }

                        Text("Typography Font", style = MaterialTheme.typography.labelLarge)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TemplateFontKey.entries.forEach { fk ->
                                FilterChip(
                                    selected = config.fontKey == fk.key,
                                    onClick = { config = config.copy(fontKey = fk.key) },
                                    label = { Text(fk.label) }
                                )
                            }
                        }

                        Text("Accent Color", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TemplateAccentPalette.forEach { hex ->
                                val c = Color(android.graphics.Color.parseColor(hex))
                                val selected = config.accentColorHex.equals(hex, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(c)
                                        .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.onSurface else Color.White, CircleShape)
                                        .clickable { config = config.copy(accentColorHex = hex) }
                                )
                            }
                        }
                    }
                }
            }

            // 4. Field Visibility & Per-Invoice-Type Mapping
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Show / Hide Invoice Fields", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        FieldToggleRow("Shop & Buyer GSTIN", config.showGstin) { config = config.copy(showGstin = it) }
                        FieldToggleRow("Phone Numbers", config.showPhone) { config = config.copy(showPhone = it) }
                        FieldToggleRow("Addresses", config.showAddress) { config = config.copy(showAddress = it) }
                        FieldToggleRow("IMEI & Serial Numbers", config.showImei) { config = config.copy(showImei = it) }
                        FieldToggleRow("HSN Codes", config.showHsn) { config = config.copy(showHsn = it) }
                        FieldToggleRow("Warranty Duration", config.showWarranty) { config = config.copy(showWarranty = it) }
                        FieldToggleRow("Item & Bill Discounts", config.showDiscount) { config = config.copy(showDiscount = it) }
                        FieldToggleRow("Payment & Bank Details", config.showPaymentDetails) { config = config.copy(showPaymentDetails = it) }
                        FieldToggleRow("UPI Payment QR Code", config.showQrCode) { config = config.copy(showQrCode = it) }
                        FieldToggleRow("Authorized Signature", config.showSignature) { config = config.copy(showSignature = it) }
                        FieldToggleRow("Shop Stamp / Seal", config.showStamp) { config = config.copy(showStamp = it) }
                        FieldToggleRow("Terms & Conditions", config.showTerms) { config = config.copy(showTerms = it) }
                        FieldToggleRow("Footer Message", config.showFooter) { config = config.copy(showFooter = it) }

                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = footerNote, onValueChange = { footerNote = it }, label = { Text("Footer Message") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = termsText, onValueChange = { termsText = it }, label = { Text("Terms & Conditions") }, maxLines = 3, modifier = Modifier.fillMaxWidth())

                        Spacer(Modifier.height(6.dp))
                        Text("Assign Templates by Invoice Type", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { gstTemplateId = selectedTemplate.id }, modifier = Modifier.weight(1f)) {
                                Text("Set GST (${InvoiceTemplateType.fromId(gstTemplateId).title.take(10)})", fontSize = 11.sp)
                            }
                            OutlinedButton(onClick = { nonGstTemplateId = selectedTemplate.id }, modifier = Modifier.weight(1f)) {
                                Text("Set Non-GST (${InvoiceTemplateType.fromId(nonGstTemplateId).title.take(10)})", fontSize = 11.sp)
                            }
                        }

                        Button(
                            onClick = { onSaveSettings(buildUpdatedSettings(makeDefault = true)) },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        ) {
                            Text("Save All Template Settings")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FieldToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
