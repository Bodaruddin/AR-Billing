package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.*
import com.example.templates.InvoiceTemplateType
import com.example.templates.PaperFormat
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SuccessGreen
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillingScreen(
    products: List<ProductEntity>,
    imeiUnits: List<ImeiUnitEntity>,
    customers: List<CustomerEntity>,
    settings: ShopSettingsEntity,
    onBack: () -> Unit,
    onQuickAddCustomer: (CustomerEntity, (CustomerEntity) -> Unit) -> Unit,
    onCreateInvoice: (
        customer: CustomerEntity?,
        walkInName: String,
        walkInPhone: String,
        items: List<InvoiceLineItem>,
        gstBill: Boolean,
        billDiscountAmount: Double,
        billDiscountPercent: Double,
        paidAmount: Double,
        paymentMethod: String,
        templateId: String,
        notes: String,
        terms: String,
        onCreated: (InvoiceEntity) -> Unit
    ) -> Unit,
    onUpdateInvoiceTemplate: (InvoiceEntity, String) -> Unit = { _, _ -> },
    onRecordInvoicePayment: (InvoiceEntity, Double, String) -> Unit = { _, _, _ -> },
    editingInvoice: InvoiceEntity? = null,
    onUpdateInvoice: (
        existingInvoice: InvoiceEntity,
        customer: CustomerEntity?,
        walkInName: String,
        walkInPhone: String,
        items: List<InvoiceLineItem>,
        gstBill: Boolean,
        billDiscountAmount: Double,
        billDiscountPercent: Double,
        paidAmount: Double,
        paymentMethod: String,
        templateId: String,
        notes: String,
        terms: String,
        onUpdated: (InvoiceEntity) -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> }
) {
    val editKey = editingInvoice?.id ?: "new_bill"
    var selectedCustomer by remember(editKey) {
        mutableStateOf(editingInvoice?.let { inv -> customers.firstOrNull { it.id == inv.customerId } })
    }
    var walkInName by remember(editKey) {
        mutableStateOf(
            if (editingInvoice != null && editingInvoice.customerId.isBlank() && editingInvoice.customerName != "Walk-in Customer") {
                editingInvoice.customerName
            } else ""
        )
    }
    var walkInPhone by remember(editKey) {
        mutableStateOf(if (editingInvoice != null && editingInvoice.customerId.isBlank()) editingInvoice.customerPhone else "")
    }
    var showCustomerPicker by remember { mutableStateOf(false) }
    var showQuickAddCustomer by remember { mutableStateOf(false) }

    var productQuery by remember { mutableStateOf("") }
    var showScanner by remember { mutableStateOf(false) }
    var cartItems by remember(editKey) {
        mutableStateOf(
            if (editingInvoice != null) LineItemJsonCodec.decodeInvoiceItems(editingInvoice.itemsJson) else emptyList()
        )
    }

    var gstBill by remember(editKey, settings.gstEnabledByDefault) {
        mutableStateOf(editingInvoice?.gstBill ?: settings.gstEnabledByDefault)
    }
    var billDiscountIsPercent by remember(editKey) {
        mutableStateOf((editingInvoice?.billDiscountPercent ?: 0.0) > 0.0)
    }
    var billDiscountInput by remember(editKey) {
        mutableStateOf(
            when {
                editingInvoice == null -> ""
                editingInvoice.billDiscountPercent > 0.0 -> formatEditableNumber(editingInvoice.billDiscountPercent)
                editingInvoice.billDiscountAmount > 0.0 -> formatEditableNumber(editingInvoice.billDiscountAmount)
                else -> ""
            }
        )
    }

    var paymentMethod by remember(editKey, settings.defaultPaymentMethod) {
        mutableStateOf(editingInvoice?.paymentMethod?.ifBlank { settings.defaultPaymentMethod } ?: settings.defaultPaymentMethod)
    }
    var paymentMode by remember(editKey) {
        mutableStateOf(
            when {
                editingInvoice == null -> "FULL"
                editingInvoice.paidAmount <= 0.01 && editingInvoice.grandTotal > 0.0 -> "CREDIT"
                editingInvoice.dueAmount > 0.01 -> "PARTIAL"
                else -> "FULL"
            }
        )
    }
    var partialPaidInput by remember(editKey) {
        mutableStateOf(
            if (editingInvoice != null && editingInvoice.dueAmount > 0.01 && editingInvoice.paidAmount > 0.0) {
                formatEditableNumber(editingInvoice.paidAmount)
            } else ""
        )
    }
    var selectedTemplateId by remember(editKey, settings.defaultTemplateId) {
        mutableStateOf(
            editingInvoice?.templateId ?: if (gstBill) settings.gstTemplateId else settings.nonGstTemplateId
        )
    }
    var selectedPaperFormat by remember(settings.paperFormat) { mutableStateOf(settings.paperFormat) }
    var notes by remember(editKey) { mutableStateOf(editingInvoice?.notes ?: "") }
    var terms by remember(editKey, settings.termsAndConditions) {
        mutableStateOf(editingInvoice?.terms?.ifBlank { settings.termsAndConditions } ?: settings.termsAndConditions)
    }

    var editingItemIndex by remember { mutableStateOf<Int?>(null) }
    var createdInvoice by remember { mutableStateOf<InvoiceEntity?>(null) }

    val matchingProducts = remember(productQuery, products, imeiUnits) {
        val q = productQuery.trim().lowercase()
        if (q.isEmpty()) products.take(6)
        else {
            val matchedByImeiIds = imeiUnits
                .filter {
                    (it.status == "IN_STOCK" || (editingInvoice != null && it.invoiceId == editingInvoice.id)) &&
                        (it.imei1.lowercase().contains(q) || it.imei2.lowercase().contains(q) || it.serialNumber.lowercase().contains(q))
                }
                .map { it.productId }
                .toSet()
            products.filter { p ->
                p.name.lowercase().contains(q) ||
                    p.brand.lowercase().contains(q) ||
                    p.model.lowercase().contains(q) ||
                    p.barcode.lowercase().contains(q) ||
                    p.sku.lowercase().contains(q) ||
                    p.id in matchedByImeiIds
            }
        }
    }

    fun addProductToCart(product: ProductEntity, preselectedUnit: ImeiUnitEntity? = null) {
        val existingIdx = cartItems.indexOfFirst { it.productId == product.id }
        if (existingIdx >= 0) {
            val current = cartItems[existingIdx]
            val newQty = current.qty + 1
            val updatedImeis = if (preselectedUnit != null && preselectedUnit.imei1.isNotBlank()) {
                (current.imeiNumbers + preselectedUnit.imei1).distinct()
            } else current.imeiNumbers
            val updatedUnitIds = if (preselectedUnit != null) {
                (current.selectedImeiUnitIds + preselectedUnit.id).distinct()
            } else current.selectedImeiUnitIds
            val updated = recalculateLineItem(
                current.copy(qty = newQty, imeiNumbers = updatedImeis, selectedImeiUnitIds = updatedUnitIds),
                gstBill
            )
            cartItems = cartItems.toMutableList().also { it[existingIdx] = updated }
        } else {
            val item = recalculateLineItem(
                InvoiceLineItem(
                    productId = product.id,
                    productName = product.name,
                    brand = product.brand,
                    model = product.model,
                    sku = product.sku,
                    hsnCode = product.hsnCode,
                    qty = 1,
                    unitPrice = product.sellingPrice,
                    purchasePrice = product.purchasePrice,
                    gstRate = product.gstRate,
                    warrantyMonths = product.warrantyMonths,
                    imeiNumbers = listOfNotNull(preselectedUnit?.imei1?.takeIf { it.isNotBlank() }),
                    serialNumber = preselectedUnit?.serialNumber ?: "",
                    selectedImeiUnitIds = listOfNotNull(preselectedUnit?.id)
                ),
                gstBill
            )
            cartItems = cartItems + item
        }
        productQuery = ""
    }

    // Recalculate totals live
    val recalculatedCart = remember(cartItems, gstBill) {
        cartItems.map { recalculateLineItem(it, gstBill) }
    }
    val subtotal = recalculatedCart.sumOf { it.unitPrice * it.qty }
    val itemDiscountTotal = recalculatedCart.sumOf { it.discountAmount }
    val afterItemDisc = (subtotal - itemDiscountTotal).coerceAtLeast(0.0)
    val billDiscVal = billDiscountInput.toDoubleOrNull() ?: 0.0
    val billDiscAmount = if (billDiscountIsPercent) afterItemDisc * (billDiscVal.coerceIn(0.0, 100.0) / 100.0) else billDiscVal
    val billDiscPercent = if (billDiscountIsPercent) billDiscVal.coerceIn(0.0, 100.0) else 0.0
    val clampedBillDisc = billDiscAmount.coerceIn(0.0, afterItemDisc)
    val taxableBase = (afterItemDisc - clampedBillDisc).coerceAtLeast(0.0)
    val rawGst = if (gstBill) recalculatedCart.sumOf { it.gstAmount } else 0.0
    val ratio = if (afterItemDisc > 0.0) taxableBase / afterItemDisc else 1.0
    val gstTotal = if (gstBill) rawGst * ratio else 0.0
    val grandTotal = (taxableBase + gstTotal).coerceAtLeast(0.0)

    val paidAmount = when (paymentMode) {
        "FULL" -> grandTotal
        "CREDIT" -> 0.0
        else -> (partialPaidInput.toDoubleOrNull() ?: 0.0).coerceIn(0.0, grandTotal)
    }
    val dueAmount = (grandTotal - paidAmount).coerceAtLeast(0.0)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(if (editingInvoice != null) "Edit Bill" else "Create New Bill", fontWeight = FontWeight.Bold)
                        Text(
                            if (editingInvoice != null) {
                                "Invoice #${editingInvoice.invoiceNumber}"
                            } else {
                                "Invoice #${settings.invoicePrefix}-${settings.nextInvoiceNumber}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 10.dp)) {
                        Text("GST", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.width(4.dp))
                        Switch(
                            checked = gstBill,
                            onCheckedChange = { newGst ->
                                gstBill = newGst
                                if (editingInvoice == null) {
                                    selectedTemplateId = if (newGst) settings.gstTemplateId else settings.nonGstTemplateId
                                }
                            }
                        )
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp)
        ) {
            // 1. Customer Selection Card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Customer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TextButton(onClick = { showCustomerPicker = true }) {
                                    Text(if (selectedCustomer == null) "Select Existing" else "Change")
                                }
                                FilledTonalButton(onClick = { showQuickAddCustomer = true }) {
                                    Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("New")
                                }
                            }
                        }
                        if (selectedCustomer != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(selectedCustomer!!.name, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${selectedCustomer!!.phone} • Prev Dues: ${Formatters.formatCurrency(selectedCustomer!!.pendingDues, settings.currencySymbol)}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    IconButton(onClick = { selectedCustomer = null }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear selected customer")
                                    }
                                }
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = walkInName,
                                    onValueChange = { walkInName = it },
                                    label = { Text("Walk-in Name") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = walkInPhone,
                                    onValueChange = { walkInPhone = it },
                                    label = { Text("Phone") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    modifier = Modifier.weight(0.9f)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Product & Barcode/IMEI Search
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Add Products (Name / Model / Barcode / IMEI)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = productQuery,
                                onValueChange = { productQuery = it },
                                placeholder = { Text("Search or scan...") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("billing_product_search")
                            )
                            FilledIconButton(
                                onClick = { showScanner = true },
                                modifier = Modifier.size(52.dp).testTag("billing_scan_button")
                            ) {
                                Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Scan barcode or IMEI")
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        if (matchingProducts.isEmpty()) {
                            Text("No matching products in inventory.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                matchingProducts.take(8).forEach { prod ->
                                    Surface(
                                        onClick = { addProductToCart(prod) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp).widthIn(min = 130.dp, max = 180.dp)) {
                                            Text(prod.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                                            Text(
                                                "${Formatters.formatCurrency(prod.sellingPrice, settings.currencySymbol)} • Stock: ${prod.stockQty}",
                                                fontSize = 11.5.sp,
                                                color = if (prod.stockQty <= prod.minStockAlert) DangerRed else MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Cart Line Items
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Bill Items (${recalculatedCart.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        if (recalculatedCart.isEmpty()) {
                            Text(
                                "Tap a product above or scan a barcode/IMEI to add to bill.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            recalculatedCart.forEachIndexed { idx, item ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(item.productName, fontWeight = FontWeight.Bold)
                                                Text(
                                                    "${Formatters.formatCurrency(item.unitPrice, settings.currencySymbol)} × ${item.qty}" +
                                                        (if (gstBill) " + ${item.gstRate.toInt()}% GST" else "") +
                                                        (if (item.discountAmount > 0) " - Disc ${Formatters.formatCurrency(item.discountAmount, settings.currencySymbol)}" else ""),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                if (item.imeiNumbers.isNotEmpty()) {
                                                    Text("IMEI: ${item.imeiNumbers.joinToString(", ")}", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                                }
                                            }
                                            Text(
                                                Formatters.formatCurrency(item.lineTotal, settings.currencySymbol),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                FilledTonalIconButton(
                                                    onClick = {
                                                        if (item.qty > 1) {
                                                            cartItems = cartItems.toMutableList().also {
                                                                it[idx] = recalculateLineItem(item.copy(qty = item.qty - 1), gstBill)
                                                            }
                                                        } else {
                                                            cartItems = cartItems.toMutableList().also { it.removeAt(idx) }
                                                        }
                                                    },
                                                    modifier = Modifier.size(34.dp)
                                                ) { Icon(Icons.Rounded.Remove, contentDescription = "Decrease qty", modifier = Modifier.size(16.dp)) }
                                                Text("${item.qty}", modifier = Modifier.padding(horizontal = 10.dp), fontWeight = FontWeight.Bold)
                                                FilledTonalIconButton(
                                                    onClick = {
                                                        cartItems = cartItems.toMutableList().also {
                                                            it[idx] = recalculateLineItem(item.copy(qty = item.qty + 1), gstBill)
                                                        }
                                                    },
                                                    modifier = Modifier.size(34.dp)
                                                ) { Icon(Icons.Rounded.Add, contentDescription = "Increase qty", modifier = Modifier.size(16.dp)) }
                                            }
                                            Row {
                                                TextButton(onClick = { editingItemIndex = idx }) {
                                                    Text("Discount / IMEI / GST")
                                                }
                                                IconButton(onClick = {
                                                    cartItems = cartItems.toMutableList().also { it.removeAt(idx) }
                                                }) {
                                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove item", tint = DangerRed)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Discounts, Payment, Template & Totals
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Discount, Payment & Template", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = billDiscountInput,
                                onValueChange = { billDiscountInput = it },
                                label = { Text(if (billDiscountIsPercent) "Bill Discount (%)" else "Bill Discount (${settings.currencySymbol})") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = !billDiscountIsPercent,
                                onClick = { billDiscountIsPercent = false },
                                label = { Text(settings.currencySymbol) }
                            )
                            FilterChip(
                                selected = billDiscountIsPercent,
                                onClick = { billDiscountIsPercent = true },
                                label = { Text("%") }
                            )
                        }

                        Text("Payment Method", style = MaterialTheme.typography.labelLarge)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Cash", "UPI", "Bank Transfer", "Card", "Other").forEach { m ->
                                FilterChip(selected = paymentMethod == m, onClick = { paymentMethod = m }, label = { Text(m) })
                            }
                        }

                        Text("Settlement Type", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("FULL" to "Full Paid", "PARTIAL" to "Partial", "CREDIT" to "Credit / Due").forEach { (key, label) ->
                                FilterChip(selected = paymentMode == key, onClick = { paymentMode = key }, label = { Text(label) })
                            }
                        }

                        if (paymentMode == "PARTIAL") {
                            OutlinedTextField(
                                value = partialPaidInput,
                                onValueChange = { partialPaidInput = it },
                                label = { Text("Paid Amount (${settings.currencySymbol})") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Text("Invoice Template", style = MaterialTheme.typography.labelLarge)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            InvoiceTemplateType.entries.forEach { tpl ->
                                FilterChip(
                                    selected = selectedTemplateId == tpl.id,
                                    onClick = { selectedTemplateId = tpl.id },
                                    label = { Text(tpl.title) }
                                )
                            }
                        }

                        Text("Receipt / Paper Size", style = MaterialTheme.typography.labelLarge)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PaperFormat.entries.forEach { pf ->
                                FilterChip(
                                    selected = selectedPaperFormat == pf.key,
                                    onClick = { selectedPaperFormat = pf.key },
                                    label = { Text(pf.label, fontSize = 11.5.sp) },
                                    modifier = Modifier.testTag("billing_paper_${pf.key}")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Invoice Notes (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = terms,
                            onValueChange = { terms = it },
                            label = { Text("Terms & Conditions") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )

                        HorizontalDivider()

                        SummaryRow("Subtotal", Formatters.formatCurrency(subtotal, settings.currencySymbol, true))
                        if (itemDiscountTotal + clampedBillDisc > 0.0) {
                            SummaryRow("Total Discount", "-${Formatters.formatCurrency(itemDiscountTotal + clampedBillDisc, settings.currencySymbol, true)}")
                        }
                        if (gstBill) {
                            SummaryRow("GST Total", Formatters.formatCurrency(gstTotal, settings.currencySymbol, true))
                        }
                        SummaryRow("Grand Total", Formatters.formatCurrency(grandTotal, settings.currencySymbol, true), bold = true)
                        SummaryRow("Paying Now", Formatters.formatCurrency(paidAmount, settings.currencySymbol, true))
                        if (dueAmount > 0.01) {
                            SummaryRow("Remaining Customer Due", Formatters.formatCurrency(dueAmount, settings.currencySymbol, true), color = DangerRed)
                        }

                        Button(
                            onClick = {
                                if (editingInvoice != null) {
                                    onUpdateInvoice(
                                        editingInvoice,
                                        selectedCustomer,
                                        walkInName,
                                        walkInPhone,
                                        recalculatedCart,
                                        gstBill,
                                        clampedBillDisc,
                                        billDiscPercent,
                                        paidAmount,
                                        paymentMethod,
                                        selectedTemplateId,
                                        notes,
                                        terms
                                    ) { updated ->
                                        createdInvoice = updated
                                    }
                                } else {
                                    onCreateInvoice(
                                        selectedCustomer,
                                        walkInName,
                                        walkInPhone,
                                        recalculatedCart,
                                        gstBill,
                                        clampedBillDisc,
                                        billDiscPercent,
                                        paidAmount,
                                        paymentMethod,
                                        selectedTemplateId,
                                        notes,
                                        terms
                                    ) { created ->
                                        createdInvoice = created
                                        cartItems = emptyList()
                                        billDiscountInput = ""
                                        partialPaidInput = ""
                                        notes = ""
                                    }
                                }
                            },
                            enabled = recalculatedCart.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("generate_invoice_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (editingInvoice != null) "Update Invoice & Stock" else "Generate Invoice & Update Stock",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    if (showScanner) {
        BarcodeScannerDialog(
            onDismiss = { showScanner = false },
            onScanned = { code ->
                showScanner = false
                val q = code.trim().lowercase()
                val unitMatch = imeiUnits.firstOrNull {
                    (it.status == "IN_STOCK" || (editingInvoice != null && it.invoiceId == editingInvoice.id)) &&
                        (it.imei1.lowercase() == q || it.imei2.lowercase() == q || it.serialNumber.lowercase() == q)
                }
                if (unitMatch != null) {
                    val prod = products.firstOrNull { it.id == unitMatch.productId }
                    if (prod != null) {
                        addProductToCart(prod, unitMatch)
                        return@BarcodeScannerDialog
                    }
                }
                val prodMatch = products.firstOrNull { it.barcode.lowercase() == q || it.sku.lowercase() == q }
                if (prodMatch != null) {
                    addProductToCart(prodMatch)
                } else {
                    productQuery = code
                }
            }
        )
    }

    if (showCustomerPicker) {
        var custSearch by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCustomerPicker = false },
            title = { Text("Select Customer") },
            text = {
                Column {
                    OutlinedTextField(
                        value = custSearch,
                        onValueChange = { custSearch = it },
                        placeholder = { Text("Search name or phone") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    val filteredCust = customers.filter {
                        custSearch.isBlank() || it.name.contains(custSearch, true) || it.phone.contains(custSearch)
                    }
                    Column(modifier = Modifier.heightIn(max = 260.dp)) {
                        filteredCust.take(10).forEach { c ->
                            TextButton(
                                onClick = {
                                    selectedCustomer = c
                                    showCustomerPicker = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("${c.name} (${c.phone})", modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCustomerPicker = false }) { Text("Close") } }
        )
    }

    if (showQuickAddCustomer) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var address by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showQuickAddCustomer = false },
            title = { Text("Quick Add Customer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Customer Name *") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            val newCust = CustomerEntity(name = name.trim(), phone = phone.trim(), address = address.trim())
                            onQuickAddCustomer(newCust) { saved ->
                                selectedCustomer = saved
                            }
                            showQuickAddCustomer = false
                        }
                    },
                    enabled = name.isNotBlank()
                ) { Text("Save & Select") }
            },
            dismissButton = { TextButton(onClick = { showQuickAddCustomer = false }) { Text("Cancel") } }
        )
    }

    editingItemIndex?.let { idx ->
        val item = cartItems.getOrNull(idx)
        if (item != null) {
            var priceStr by remember { mutableStateOf(formatEditableNumber(item.unitPrice)) }
            var discIsPct by remember { mutableStateOf(item.discountPercent > 0.0) }
            var discStr by remember {
                mutableStateOf(
                    when {
                        item.discountPercent > 0.0 -> formatEditableNumber(item.discountPercent)
                        item.discountAmount > 0.0 -> formatEditableNumber(item.discountAmount)
                        else -> ""
                    }
                )
            }
            var gstStr by remember { mutableStateOf(item.gstRate.toString()) }
            var manualImei by remember { mutableStateOf(item.imeiNumbers.joinToString(", ")) }
            val availableImeis = imeiUnits.filter {
                it.productId == item.productId &&
                    (it.status == "IN_STOCK" || (editingInvoice != null && it.invoiceId == editingInvoice.id))
            }
            var selectedUnitIds by remember { mutableStateOf(item.selectedImeiUnitIds) }

            AlertDialog(
                onDismissRequest = { editingItemIndex = null },
                title = { Text("Edit ${item.productName}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = priceStr, onValueChange = { priceStr = it }, label = { Text("Selling Rate") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = discStr,
                                onValueChange = { discStr = it },
                                label = { Text(if (discIsPct) "Item Discount %" else "Item Discount ₹") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(selected = !discIsPct, onClick = { discIsPct = false }, label = { Text("₹") })
                            FilterChip(selected = discIsPct, onClick = { discIsPct = true }, label = { Text("%") })
                        }
                        if (gstBill) {
                            OutlinedTextField(value = gstStr, onValueChange = { gstStr = it }, label = { Text("GST %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                        }
                        if (availableImeis.isNotEmpty()) {
                            Text("Select In-Stock IMEI Units:", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            availableImeis.take(6).forEach { unit ->
                                val checked = unit.id in selectedUnitIds
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { isChecked ->
                                            selectedUnitIds = if (isChecked) selectedUnitIds + unit.id else selectedUnitIds - unit.id
                                            val pickedImeis = availableImeis.filter { it.id in selectedUnitIds }.map { it.imei1 }
                                            manualImei = pickedImeis.joinToString(", ")
                                        }
                                    )
                                    Text(unit.imei1.ifBlank { unit.serialNumber }, fontSize = 12.sp)
                                }
                            }
                        }
                        OutlinedTextField(
                            value = manualImei,
                            onValueChange = { manualImei = it },
                            label = { Text("IMEI / Serials (comma separated)") }
                        )
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        val newPrice = priceStr.toDoubleOrNull() ?: item.unitPrice
                        val rawDisc = discStr.toDoubleOrNull() ?: 0.0
                        val itemDiscAmt = if (discIsPct) (newPrice * item.qty) * (rawDisc.coerceIn(0.0, 100.0) / 100.0) else rawDisc
                        val newGst = gstStr.toDoubleOrNull() ?: item.gstRate
                        val imeis = manualImei.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        val updated = recalculateLineItem(
                            item.copy(
                                unitPrice = newPrice,
                                discountAmount = itemDiscAmt,
                                discountPercent = if (discIsPct) rawDisc else 0.0,
                                gstRate = newGst,
                                imeiNumbers = imeis,
                                selectedImeiUnitIds = selectedUnitIds
                            ),
                            gstBill
                        )
                        cartItems = cartItems.toMutableList().also { it[idx] = updated }
                        editingItemIndex = null
                    }) { Text("Apply") }
                },
                dismissButton = { TextButton(onClick = { editingItemIndex = null }) { Text("Cancel") } }
            )
        }
    }

    createdInvoice?.let { inv ->
        InvoiceDetailDialog(
            invoice = inv,
            settings = settings,
            initialPaperFormat = selectedPaperFormat,
            onDismiss = {
                createdInvoice = null
                if (editingInvoice != null) {
                    onBack()
                }
            },
            onSwitchTemplate = { tpl ->
                createdInvoice = inv.copy(templateId = tpl)
                onUpdateInvoiceTemplate(inv, tpl)
            },
            onRecordPayment = { amt, method ->
                onRecordInvoicePayment(inv, amt, method)
                val newPaid = (inv.paidAmount + amt).coerceAtMost(inv.grandTotal)
                val newDue = (inv.grandTotal - newPaid).coerceAtLeast(0.0)
                val newStatus = if (newDue <= 0.01) "PAID" else "PARTIAL"
                createdInvoice = inv.copy(paidAmount = newPaid, dueAmount = newDue, paymentStatus = newStatus)
            }
        )
    }
}

private fun formatEditableNumber(value: Double): String {
    if (value <= 0.0) return ""
    return if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
}

private fun recalculateLineItem(item: InvoiceLineItem, gstBill: Boolean): InvoiceLineItem {
    val gross = item.unitPrice * item.qty
    val net = (gross - item.discountAmount).coerceAtLeast(0.0)
    val gstAmt = if (gstBill) net * (item.gstRate / 100.0) else 0.0
    return item.copy(gstAmount = gstAmt, lineTotal = net + gstAmt)
}

@Composable
private fun SummaryRow(
    label: String,
    value: String,
    bold: Boolean = false,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, fontSize = if (bold) 16.sp else 13.sp, color = color)
        Text(value, fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold, fontSize = if (bold) 16.sp else 13.sp, color = if (bold) SuccessGreen else color)
    }
}
