package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.InvoiceEntity
import com.example.data.local.ShopSettingsEntity
import com.example.templates.*
import com.example.ui.components.PrintOptionsDialog
import com.example.ui.components.card3DBorder
import com.example.ui.components.card3DShadow
import com.example.ui.components.isThemeDark
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoicesScreen(
    invoices: List<InvoiceEntity>,
    settings: ShopSettingsEntity,
    onBack: () -> Unit,
    onCreateBill: () -> Unit,
    onUpdateTemplate: (InvoiceEntity, String) -> Unit,
    onRecordPayment: (InvoiceEntity, Double, String) -> Unit,
    onEditInvoice: (InvoiceEntity) -> Unit = {},
    onDeleteInvoice: (InvoiceEntity) -> Unit = {}
) {
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var selectedInvoice by remember { mutableStateOf<InvoiceEntity?>(null) }
    var invoicePendingDelete by remember { mutableStateOf<InvoiceEntity?>(null) }

    val filtered = remember(invoices, searchQuery, statusFilter) {
        invoices.filter { inv ->
            val matchesStatus = when (statusFilter) {
                "PAID" -> inv.paymentStatus == "PAID"
                "DUE" -> inv.paymentStatus == "DUE" || inv.paymentStatus == "PARTIAL"
                "GST" -> inv.gstBill
                else -> true
            }
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                inv.invoiceNumber.lowercase().contains(q) ||
                inv.customerName.lowercase().contains(q) ||
                inv.customerPhone.contains(q)
            matchesStatus && matchesQuery
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Invoices (${filtered.size})", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    FilledTonalButton(onClick = onCreateBill, modifier = Modifier.padding(end = 12.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Bill")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search invoice #, customer name, phone") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("ALL" to "All", "PAID" to "Paid", "DUE" to "Pending Dues", "GST" to "GST Bills").forEach { (key, label) ->
                    FilterChip(
                        selected = statusFilter == key,
                        onClick = { statusFilter = key },
                        label = { Text(label) }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                        Spacer(Modifier.height(8.dp))
                        Text("No invoices found", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Button(onClick = onCreateBill) { Text("Create First Invoice") }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(filtered, key = { it.id }) { inv ->
                        val statusColor = when (inv.paymentStatus) {
                            "PAID" -> SuccessGreen
                            "PARTIAL" -> WarningAmber
                            else -> DangerRed
                        }
                        val isDark = isThemeDark()
                        Surface(
                            onClick = { selectedInvoice = inv },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp,
                            border = card3DBorder(isDark = isDark),
                            modifier = Modifier
                                .fillMaxWidth()
                                .card3DShadow(cornerRadius = 16.dp, isDark = isDark, elevation = 10.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = inv.invoiceNumber,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(inv.customerName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${Formatters.formatDate(inv.invoiceDateEpochMs)} • ${inv.paymentMethod} • ${if (inv.gstBill) "GST" else "Non-GST"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            Formatters.formatCurrency(inv.grandTotal, settings.currencySymbol),
                                            fontWeight = FontWeight.ExtraBold,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Surface(
                                            color = statusColor.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = if (inv.dueAmount > 0.01) "${inv.paymentStatus} (Due ${Formatters.formatCurrency(inv.dueAmount, settings.currencySymbol)})" else inv.paymentStatus,
                                                color = statusColor,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = { selectedInvoice = inv },
                                        modifier = Modifier.weight(1f).testTag("view_invoice_${inv.id}"),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("View / Print", fontSize = 12.sp, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { onEditInvoice(inv) },
                                        modifier = Modifier.weight(1f).testTag("edit_invoice_${inv.id}"),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Edit", fontSize = 12.sp, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { invoicePendingDelete = inv },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                                        border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.4f)),
                                        modifier = Modifier.weight(1f).testTag("delete_invoice_${inv.id}"),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Delete", fontSize = 12.sp, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedInvoice?.let { inv ->
        val freshInv = invoices.firstOrNull { it.id == inv.id } ?: inv
        InvoiceDetailDialog(
            invoice = freshInv,
            settings = settings,
            onDismiss = { selectedInvoice = null },
            onSwitchTemplate = { newTpl -> onUpdateTemplate(freshInv, newTpl) },
            onRecordPayment = { amt, method -> onRecordPayment(freshInv, amt, method) },
            onEditInvoice = {
                selectedInvoice = null
                onEditInvoice(freshInv)
            },
            onDeleteInvoice = {
                selectedInvoice = null
                onDeleteInvoice(freshInv)
            }
        )
    }

    invoicePendingDelete?.let { inv ->
        AlertDialog(
            onDismissRequest = { invoicePendingDelete = null },
            icon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = DangerRed) },
            title = { Text("Delete Invoice ${inv.invoiceNumber}?") },
            text = {
                Text(
                    "Delete bill for ${inv.customerName} (${Formatters.formatCurrency(inv.grandTotal, settings.currencySymbol)})? Product stock, IMEI units, and customer balances will be restored."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteInvoice(inv)
                        invoicePendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_delete_invoice_button")
                ) {
                    Text("Delete Bill")
                }
            },
            dismissButton = {
                TextButton(onClick = { invoicePendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun InvoiceDetailDialog(
    invoice: InvoiceEntity,
    settings: ShopSettingsEntity,
    initialPaperFormat: String = settings.paperFormat,
    onDismiss: () -> Unit,
    onSwitchTemplate: (String) -> Unit,
    onRecordPayment: (Double, String) -> Unit,
    onEditInvoice: (() -> Unit)? = null,
    onDeleteInvoice: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var activeTemplateId by remember(invoice.id, invoice.templateId) { mutableStateOf(invoice.templateId) }
    var activePaperFormat by remember(invoice.id, initialPaperFormat) {
        mutableStateOf(
            if (invoice.templateId == InvoiceTemplateType.COMPACT_THERMAL.id && !PaperFormat.fromKey(initialPaperFormat).isThermalRoll) {
                PaperFormat.THERMAL_80MM.key
            } else {
                initialPaperFormat
            }
        )
    }
    val activeConfig = remember(settings, activePaperFormat) {
        settings.toTemplateConfig().copy(paperFormat = activePaperFormat)
    }
    var showPayDialog by remember { mutableStateOf(false) }
    var showPrintDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 20.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Invoice ${invoice.invoiceNumber}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "${InvoiceTemplateType.fromId(activeTemplateId).title} • Size: ${PaperFormat.fromKey(activePaperFormat).shortLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onEditInvoice != null) {
                            IconButton(
                                onClick = onEditInvoice,
                                modifier = Modifier.testTag("detail_edit_invoice_button")
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit bill")
                            }
                        }
                        if (onDeleteInvoice != null) {
                            IconButton(
                                onClick = { showDeleteConfirm = true },
                                modifier = Modifier.testTag("detail_delete_invoice_button")
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete bill", tint = DangerRed)
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close invoice preview")
                        }
                    }
                }

                // Switch template on the fly
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InvoiceTemplateType.entries.forEach { tpl ->
                        FilterChip(
                            selected = activeTemplateId == tpl.id,
                            onClick = {
                                activeTemplateId = tpl.id
                                onSwitchTemplate(tpl.id)
                            },
                            label = { Text(tpl.title, fontSize = 11.5.sp) }
                        )
                    }
                }

                // Switch receipt / paper size on the fly
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Size:", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    PaperFormat.entries.forEach { pf ->
                        FilterChip(
                            selected = activePaperFormat == pf.key,
                            onClick = { activePaperFormat = pf.key },
                            label = { Text(pf.shortLabel, fontSize = 11.sp) },
                            modifier = Modifier.testTag("invoice_size_${pf.key}")
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    InvoiceLivePreview(
                        invoice = invoice.copy(templateId = activeTemplateId),
                        settings = settings,
                        templateId = activeTemplateId,
                        config = activeConfig
                    )
                }

                Surface(
                    tonalElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (invoice.dueAmount > 0.01) {
                            OutlinedButton(
                                onClick = { showPayDialog = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Collect Due (${Formatters.formatCurrency(invoice.dueAmount, settings.currencySymbol)})")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showPrintDialog = true },
                                modifier = Modifier.weight(1f).testTag("print_invoice_button")
                            ) {
                                Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Print", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    val pdf = PdfInvoiceGenerator.generateInvoicePdf(
                                        context,
                                        invoice.copy(templateId = activeTemplateId),
                                        settings,
                                        activeTemplateId,
                                        activeConfig
                                    )
                                    QrAndShareHelper.shareFile(
                                        context,
                                        pdf,
                                        "application/pdf",
                                        "Share Invoice PDF"
                                    )
                                },
                                modifier = Modifier.weight(1f).testTag("pdf_invoice_button")
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("PDF", maxLines = 1)
                            }
                            Button(
                                onClick = {
                                    val pdf = PdfInvoiceGenerator.generateInvoicePdf(
                                        context,
                                        invoice.copy(templateId = activeTemplateId),
                                        settings,
                                        activeTemplateId,
                                        activeConfig
                                    )
                                    QrAndShareHelper.shareFile(
                                        context,
                                        pdf,
                                        "application/pdf",
                                        "Share on WhatsApp",
                                        extraText = "Invoice ${invoice.invoiceNumber} from ${settings.shopName} - Total ${Formatters.formatCurrency(invoice.grandTotal, settings.currencySymbol)}",
                                        preferWhatsApp = true
                                    )
                                },
                                modifier = Modifier.weight(1.2f).testTag("whatsapp_invoice_button")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("WhatsApp", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPrintDialog) {
        val selectedPaper = PaperFormat.fromKey(activePaperFormat)
        PrintOptionsDialog(
            title = "Print Invoice ${invoice.invoiceNumber}",
            preferredFormat = selectedPaper,
            shopName = settings.shopName,
            onDismiss = { showPrintDialog = false },
            onBuildEscPosBytes = { widthMm, useImageMode ->
                if (useImageMode) {
                    val thermalPaper = if (widthMm <= 60) PaperFormat.THERMAL_58MM else PaperFormat.THERMAL_80MM
                    val pdf = PdfInvoiceGenerator.generateInvoicePdf(
                        context = context,
                        invoice = invoice.copy(templateId = InvoiceTemplateType.COMPACT_THERMAL.id),
                        settings = settings,
                        templateId = InvoiceTemplateType.COMPACT_THERMAL.id,
                        config = activeConfig.copy(paperFormat = thermalPaper.key)
                    )
                    ThermalBluetoothPrinter.buildPdfRasterEscPosBytes(pdf, widthMm)
                } else {
                    val qrBmp = if (activeConfig.showQrCode) {
                        QrAndShareHelper.generateUpiQrBitmap(
                            upiId = settings.upiId,
                            shopName = settings.shopName,
                            amount = if (invoice.dueAmount > 0.01) invoice.dueAmount else invoice.grandTotal,
                            invoiceNumber = invoice.invoiceNumber,
                            sizePx = 180
                        )
                    } else null
                    ThermalBluetoothPrinter.buildInvoiceEscPosBytes(
                        invoice = invoice,
                        settings = settings,
                        config = activeConfig,
                        widthMm = widthMm,
                        qrBitmap = qrBmp
                    )
                }
            },
            onSystemPrint = {
                QrAndShareHelper.printAdaptivePdf(
                    context = context,
                    jobName = "Invoice_${invoice.invoiceNumber}",
                    preferredFormat = selectedPaper
                ) { targetFormat ->
                    val tplForPrint = if (targetFormat.isThermalRoll) {
                        InvoiceTemplateType.COMPACT_THERMAL.id
                    } else {
                        activeTemplateId
                    }
                    PdfInvoiceGenerator.generateInvoicePdf(
                        context = context,
                        invoice = invoice.copy(templateId = tplForPrint),
                        settings = settings,
                        templateId = tplForPrint,
                        config = activeConfig.copy(paperFormat = targetFormat.key)
                    )
                }
            },
            onOpenPdfInApp = {
                val pdf = PdfInvoiceGenerator.generateInvoicePdf(
                    context = context,
                    invoice = invoice.copy(templateId = activeTemplateId),
                    settings = settings,
                    templateId = activeTemplateId,
                    config = activeConfig
                )
                QrAndShareHelper.openPdfInViewer(context, pdf)
            }
        )
    }

    if (showPayDialog) {
        var amountStr by remember { mutableStateOf(invoice.dueAmount.toInt().toString()) }
        var method by remember { mutableStateOf(settings.defaultPaymentMethod) }
        AlertDialog(
            onDismissRequest = { showPayDialog = false },
            title = { Text("Record Invoice Payment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = it },
                        label = { Text("Amount (${settings.currencySymbol})") },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("Cash", "UPI", "Card", "Bank Transfer").forEach { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: 0.0
                    if (amt > 0.0) {
                        onRecordPayment(amt, method)
                        showPayDialog = false
                    }
                }) { Text("Save Payment") }
            },
            dismissButton = { TextButton(onClick = { showPayDialog = false }) { Text("Cancel") } }
        )
    }

    if (showDeleteConfirm && onDeleteInvoice != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            icon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = DangerRed) },
            title = { Text("Delete Invoice ${invoice.invoiceNumber}?") },
            text = {
                Text(
                    "Delete bill for ${invoice.customerName} (${Formatters.formatCurrency(invoice.grandTotal, settings.currencySymbol)})? Product stock, IMEI units, and customer balances will be restored."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteInvoice()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed, contentColor = Color.White),
                    modifier = Modifier.testTag("detail_confirm_delete_invoice_button")
                ) {
                    Text("Delete Bill")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
