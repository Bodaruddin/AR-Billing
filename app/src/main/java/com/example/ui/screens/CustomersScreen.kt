package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.CustomerEntity
import com.example.data.local.CustomerPaymentEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.ShopSettingsEntity
import com.example.templates.PaperFormat
import com.example.templates.PdfInvoiceGenerator
import com.example.templates.QrAndShareHelper
import com.example.templates.ReportExportGenerator
import com.example.templates.ThermalBluetoothPrinter
import com.example.ui.components.PrintOptionsDialog
import com.example.ui.components.card3DBorder
import com.example.ui.components.card3DShadow
import com.example.ui.components.isThemeDark
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SuccessGreen
import com.example.util.Formatters

@Composable
fun CustomersScreen(
    customers: List<CustomerEntity>,
    invoices: List<InvoiceEntity>,
    payments: List<CustomerPaymentEntity>,
    settings: ShopSettingsEntity,
    onSaveCustomer: (CustomerEntity) -> Unit,
    onDeleteCustomer: (String) -> Unit,
    onRecordPayment: (CustomerEntity, Double, String, String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var onlyDues by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var selectedCustomer by remember { mutableStateOf<CustomerEntity?>(null) }

    val filtered = remember(customers, searchQuery, onlyDues) {
        customers.filter { c ->
            val matchesDues = !onlyDues || c.pendingDues > 0.01
            val q = searchQuery.trim().lowercase()
            val matchesQ = q.isEmpty() || c.name.lowercase().contains(q) || c.phone.contains(q)
            matchesDues && matchesQ
        }
    }
    val totalDues = remember(customers) { customers.sumOf { it.pendingDues } }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Customers & Dues", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Total Pending Dues: ${Formatters.formatCurrency(totalDues, settings.currencySymbol)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (totalDues > 0) DangerRed else SuccessGreen,
                    fontWeight = FontWeight.SemiBold
                )
            }
            FilledTonalButton(
                onClick = {
                    editingCustomer = null
                    showAddDialog = true
                },
                modifier = Modifier.testTag("add_customer_fab")
            ) {
                Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add")
            }
        }

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search customer name or phone...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !onlyDues, onClick = { onlyDues = false }, label = { Text("All (${customers.size})") })
            FilterChip(
                selected = onlyDues,
                onClick = { onlyDues = true },
                label = { Text("Pending Dues (${customers.count { it.pendingDues > 0.01 }})") }
            )
        }

        Spacer(Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No customers found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                items(filtered, key = { it.id }) { cust ->
                    val isDark = isThemeDark()
                    Surface(
                        onClick = { selectedCustomer = cust },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        border = card3DBorder(isDark = isDark),
                        modifier = Modifier
                            .fillMaxWidth()
                            .card3DShadow(cornerRadius = 16.dp, isDark = isDark, elevation = 10.dp)
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cust.name, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                                if (cust.phone.isNotBlank()) Text(cust.phone, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "Total Bought: ${Formatters.formatCurrency(cust.totalPurchases, settings.currencySymbol)} • Paid: ${Formatters.formatCurrency(cust.totalPaid, settings.currencySymbol)}",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    if (cust.pendingDues > 0.01) "Due ${Formatters.formatCurrency(cust.pendingDues, settings.currencySymbol)}" else "Settled",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (cust.pendingDues > 0.01) DangerRed else SuccessGreen,
                                    fontSize = 13.5.sp
                                )
                                Row {
                                    IconButton(onClick = {
                                        editingCustomer = cust
                                        showAddDialog = true
                                    }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit customer", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onDeleteCustomer(cust.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete customer", tint = DangerRed, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf(editingCustomer?.name ?: "") }
        var phone by remember { mutableStateOf(editingCustomer?.phone ?: "") }
        var address by remember { mutableStateOf(editingCustomer?.address ?: "") }
        var gstin by remember { mutableStateOf(editingCustomer?.gstin ?: "") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(if (editingCustomer == null) "Add Customer" else "Edit Customer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Customer Name *") }, modifier = Modifier.testTag("customer_name_input"))
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") })
                    OutlinedTextField(value = gstin, onValueChange = { gstin = it }, label = { Text("GSTIN (Optional)") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val entity = (editingCustomer ?: CustomerEntity()).copy(
                            name = name.trim(),
                            phone = phone.trim(),
                            address = address.trim(),
                            gstin = gstin.trim()
                        )
                        onSaveCustomer(entity)
                        showAddDialog = false
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.testTag("save_customer_button")
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }

    selectedCustomer?.let { c ->
        val freshCust = customers.firstOrNull { it.id == c.id } ?: c
        val custInvoices = invoices.filter { it.customerId == freshCust.id }
        val custPayments = payments.filter { it.customerId == freshCust.id }
        CustomerLedgerDialog(
            customer = freshCust,
            invoices = custInvoices,
            payments = custPayments,
            settings = settings,
            onDismiss = { selectedCustomer = null },
            onRecordPayment = { amt, method, note -> onRecordPayment(freshCust, amt, method, note) }
        )
    }
}

@Composable
private fun CustomerLedgerDialog(
    customer: CustomerEntity,
    invoices: List<InvoiceEntity>,
    payments: List<CustomerPaymentEntity>,
    settings: ShopSettingsEntity,
    onDismiss: () -> Unit,
    onRecordPayment: (Double, String, String) -> Unit
) {
    val context = LocalContext.current
    var showPayDialog by remember { mutableStateOf(false) }
    var receiptPayment by remember { mutableStateOf<CustomerPaymentEntity?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(customer.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(customer.phone.ifBlank { "No phone" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Close ledger") }
                }

                Spacer(Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Purchases", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Formatters.formatCurrency(customer.totalPurchases, settings.currencySymbol), fontWeight = FontWeight.Bold)
                        }
                        Column {
                            Text("Paid", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Formatters.formatCurrency(customer.totalPaid, settings.currencySymbol), fontWeight = FontWeight.Bold, color = SuccessGreen)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Pending Dues", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Formatters.formatCurrency(customer.pendingDues, settings.currencySymbol), fontWeight = FontWeight.Bold, color = DangerRed)
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { showPayDialog = true },
                        enabled = customer.pendingDues > 0.01,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Receive Pay", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            val msg = "Namaste ${customer.name}, gentle reminder from ${settings.shopName}. Your pending balance is ${Formatters.formatCurrency(customer.pendingDues, settings.currencySymbol)}. Please pay via UPI${if (settings.upiId.isNotBlank()) " (${settings.upiId})" else ""}. Thank you!"
                            QrAndShareHelper.sendWhatsAppPaymentReminder(context, customer.phone, msg)
                        },
                        enabled = customer.pendingDues > 0.01,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("WhatsApp", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            val rows = invoices.map { inv ->
                                listOf(
                                    inv.invoiceNumber,
                                    Formatters.formatDate(inv.invoiceDateEpochMs),
                                    Formatters.formatCurrency(inv.grandTotal, settings.currencySymbol),
                                    Formatters.formatCurrency(inv.paidAmount, settings.currencySymbol),
                                    Formatters.formatCurrency(inv.dueAmount, settings.currencySymbol)
                                )
                            }
                            val pdf = ReportExportGenerator.exportTableToPdf(
                                context = context,
                                title = "Customer Statement - ${customer.name}",
                                subtitle = "${settings.shopName} | Phone: ${customer.phone}",
                                headers = listOf("Invoice #", "Date", "Total", "Paid", "Due"),
                                rows = rows,
                                summaryLines = listOf(
                                    "Total Purchased: ${Formatters.formatCurrency(customer.totalPurchases, settings.currencySymbol)}",
                                    "Total Paid: ${Formatters.formatCurrency(customer.totalPaid, settings.currencySymbol)}",
                                    "Pending Dues: ${Formatters.formatCurrency(customer.pendingDues, settings.currencySymbol)}"
                                )
                            )
                            QrAndShareHelper.shareFile(context, pdf, "application/pdf", "Share Customer Statement")
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Statement", fontSize = 12.sp)
                    }
                }

                Spacer(Modifier.height(12.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    item {
                        Text("Invoices (${invoices.size})", fontWeight = FontWeight.Bold)
                    }
                    items(invoices, key = { it.id }) { inv ->
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text(inv.invoiceNumber, fontWeight = FontWeight.SemiBold)
                                    Text(Formatters.formatDate(inv.invoiceDateEpochMs), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(Formatters.formatCurrency(inv.grandTotal, settings.currencySymbol), fontWeight = FontWeight.Bold)
                                    Text("${inv.paymentStatus} • Due ${Formatters.formatCurrency(inv.dueAmount, settings.currencySymbol)}", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                    item {
                        Text("Payments (${payments.size})", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                    }
                    items(payments, key = { it.id }) { pay ->
                        Surface(
                            onClick = { receiptPayment = pay },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${pay.paymentMethod} • ${pay.note}", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                    Text(Formatters.formatDateTime(pay.paidAtEpochMs), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(Formatters.formatCurrency(pay.amount, settings.currencySymbol), fontWeight = FontWeight.Bold, color = SuccessGreen)
                                    Text("Receipt >", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    receiptPayment?.let { pay ->
        PaymentReceiptDialog(
            payment = pay,
            customer = customer,
            settings = settings,
            onDismiss = { receiptPayment = null }
        )
    }

    if (showPayDialog) {
        var amountStr by remember { mutableStateOf(customer.pendingDues.toInt().toString()) }
        var method by remember { mutableStateOf("Cash") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPayDialog = false },
            title = { Text("Record Customer Payment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amountStr, onValueChange = { amountStr = it }, label = { Text("Amount (${settings.currencySymbol})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Cash", "UPI", "Bank Transfer", "Card").forEach { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) })
                        }
                    }
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note (Optional)") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: 0.0
                    if (amt > 0.0) {
                        onRecordPayment(amt, method, note)
                        showPayDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showPayDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun PaymentReceiptDialog(
    payment: CustomerPaymentEntity,
    customer: CustomerEntity,
    settings: ShopSettingsEntity,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedSize by remember(settings.paperFormat) { mutableStateOf(settings.paperFormat) }
    val paper = remember(selectedSize) { PaperFormat.fromKey(selectedSize) }
    var showPrintDialog by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 24.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Payment Receipt", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Size: ${paper.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close payment receipt")
                    }
                }

                // Multiple Size Selector
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PaperFormat.entries.forEach { pf ->
                        FilterChip(
                            selected = selectedSize == pf.key,
                            onClick = { selectedSize = pf.key },
                            label = { Text(pf.shortLabel, fontSize = 11.sp) },
                            modifier = Modifier.testTag("payment_receipt_size_${pf.key}")
                        )
                    }
                }

                // Live Preview sized proportionally to chosen PaperFormat
                val previewWidthModifier = when (paper) {
                    PaperFormat.THERMAL_58MM -> Modifier.widthIn(max = 235.dp).fillMaxWidth()
                    PaperFormat.THERMAL_80MM -> Modifier.widthIn(max = 290.dp).fillMaxWidth()
                    PaperFormat.MINI_4X6 -> Modifier.widthIn(max = 320.dp).fillMaxWidth()
                    PaperFormat.A5 -> Modifier.widthIn(max = 370.dp).fillMaxWidth()
                    else -> Modifier.fillMaxWidth()
                }

                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = androidx.compose.ui.graphics.Color.White,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        shadowElevation = 4.dp,
                        modifier = previewWidthModifier
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                settings.shopName.uppercase(),
                                fontWeight = FontWeight.Bold,
                                fontSize = if (paper == PaperFormat.THERMAL_58MM) 13.sp else 15.sp,
                                color = androidx.compose.ui.graphics.Color(0xFF0F172A),
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            )
                            Text(
                                "PAYMENT RECEIPT (${paper.shortLabel})",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            )
                            HorizontalDivider()
                            ReceiptRow("Receipt #", payment.id.takeLast(8).uppercase())
                            ReceiptRow("Date", Formatters.formatDateTime(payment.paidAtEpochMs))
                            ReceiptRow("Customer", customer.name)
                            if (customer.phone.isNotBlank()) ReceiptRow("Phone", customer.phone)
                            ReceiptRow("Method", payment.paymentMethod)
                            if (payment.note.isNotBlank()) ReceiptRow("Note", payment.note)
                            HorizontalDivider()
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Amount Paid", fontWeight = FontWeight.Bold, color = androidx.compose.ui.graphics.Color(0xFF0F172A))
                                Text(Formatters.formatCurrency(payment.amount, settings.currencySymbol, true), fontWeight = FontWeight.Bold, color = SuccessGreen)
                            }
                            ReceiptRow("Remaining Due", Formatters.formatCurrency(customer.pendingDues, settings.currencySymbol, true))
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showPrintDialog = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Print", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            val pdf = PdfInvoiceGenerator.generatePaymentReceiptPdf(context, payment, customer, settings, selectedSize)
                            QrAndShareHelper.shareFile(context, pdf, "application/pdf", "Share Payment Receipt PDF")
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF", fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            val pdf = PdfInvoiceGenerator.generatePaymentReceiptPdf(context, payment, customer, settings, selectedSize)
                            QrAndShareHelper.shareFile(
                                context,
                                pdf,
                                "application/pdf",
                                "Share Payment Receipt",
                                extraText = "Payment Receipt from ${settings.shopName}: Received ${Formatters.formatCurrency(payment.amount, settings.currencySymbol)} via ${payment.paymentMethod}.",
                                preferWhatsApp = true
                            )
                        },
                        modifier = Modifier.weight(1.2f)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("WhatsApp", fontSize = 12.sp)
                    }
                }
            }
        }
    }

    if (showPrintDialog) {
        PrintOptionsDialog(
            title = "Print Payment Receipt",
            preferredFormat = paper,
            shopName = settings.shopName,
            onDismiss = { showPrintDialog = false },
            onBuildEscPosBytes = { widthMm, useImageMode ->
                if (useImageMode) {
                    val thermalPaper = if (widthMm <= 60) PaperFormat.THERMAL_58MM else PaperFormat.THERMAL_80MM
                    val pdf = PdfInvoiceGenerator.generatePaymentReceiptPdf(
                        context,
                        payment,
                        customer,
                        settings,
                        thermalPaper.key
                    )
                    ThermalBluetoothPrinter.buildPdfRasterEscPosBytes(pdf, widthMm)
                } else {
                    ThermalBluetoothPrinter.buildPaymentReceiptEscPosBytes(
                        payment = payment,
                        customer = customer,
                        settings = settings,
                        widthMm = widthMm
                    )
                }
            },
            onSystemPrint = {
                QrAndShareHelper.printAdaptivePdf(
                    context = context,
                    jobName = "PaymentReceipt_${payment.id}",
                    preferredFormat = paper
                ) { targetFormat ->
                    PdfInvoiceGenerator.generatePaymentReceiptPdf(
                        context,
                        payment,
                        customer,
                        settings,
                        targetFormat.key
                    )
                }
            },
            onOpenPdfInApp = {
                val pdf = PdfInvoiceGenerator.generatePaymentReceiptPdf(context, payment, customer, settings, selectedSize)
                QrAndShareHelper.openPdfInViewer(context, pdf)
            }
        )
    }
}

@Composable
private fun ReceiptRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 11.5.sp, color = androidx.compose.ui.graphics.Color(0xFF64748B))
        Text(value, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = androidx.compose.ui.graphics.Color(0xFF0F172A))
    }
}
