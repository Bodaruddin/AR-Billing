package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.R
import com.example.data.local.*
import com.example.templates.BarcodeLabelGenerator
import com.example.ui.components.BarcodeLabelDialog
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.card3DBorder
import com.example.ui.components.card3DShadow
import com.example.ui.components.isThemeDark
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.util.Formatters

@Composable
fun ProductsScreen(
    products: List<ProductEntity>,
    imeiUnits: List<ImeiUnitEntity>,
    stockMovements: List<StockMovementEntity>,
    suppliers: List<SupplierEntity>,
    purchases: List<PurchaseEntity>,
    settings: ShopSettingsEntity,
    onSaveProduct: (ProductEntity, List<String>, String) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onQuickRefill: (ProductEntity, Int) -> Unit,
    onAddImei: (ProductEntity, String, String, String) -> Unit,
    onSaveSupplier: (SupplierEntity) -> Unit,
    onDeleteSupplier: (String) -> Unit,
    onRecordPurchase: (SupplierEntity, List<PurchaseLineItem>, Double, String, Boolean, String) -> Unit,
    onUpdatePurchase: (PurchaseEntity, SupplierEntity, List<PurchaseLineItem>, Double, String, Boolean, String) -> Unit,
    onDeletePurchase: (String) -> Unit
) {
    var activeTab by remember { mutableStateOf(0) } // 0=Products, 1=IMEI, 2=Movements, 3=Suppliers & Purchases
    var searchQuery by remember { mutableStateOf("") }
    var showScanner by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showProductDialog by remember { mutableStateOf(false) }
    var refillTarget by remember { mutableStateOf<ProductEntity?>(null) }
    var addImeiTarget by remember { mutableStateOf<ProductEntity?>(null) }
    var barcodeTarget by remember { mutableStateOf<ProductEntity?>(null) }
    var editingSupplier by remember { mutableStateOf<SupplierEntity?>(null) }
    var showSupplierDialog by remember { mutableStateOf(false) }
    var supplierPendingDelete by remember { mutableStateOf<SupplierEntity?>(null) }
    var editingPurchase by remember { mutableStateOf<PurchaseEntity?>(null) }
    var showPurchaseDialog by remember { mutableStateOf(false) }
    var purchasePendingDelete by remember { mutableStateOf<PurchaseEntity?>(null) }
    var purchaseIsReturn by remember { mutableStateOf(false) }

    val totalValuation = remember(products) { products.sumOf { it.purchasePrice * it.stockQty } }
    val totalRetailValue = remember(products) { products.sumOf { it.sellingPrice * it.stockQty } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Inventory & Purchases", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Stock Value: ${Formatters.formatCurrency(totalValuation, settings.currencySymbol)} • Retail: ${Formatters.formatCurrency(totalRetailValue, settings.currencySymbol)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(
                onClick = {
                    when (activeTab) {
                        3 -> {
                            editingPurchase = null
                            purchaseIsReturn = false
                            showPurchaseDialog = true
                        }
                        else -> {
                            editingProduct = null
                            showProductDialog = true
                        }
                    }
                },
                modifier = Modifier.testTag("add_product_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (activeTab == 3) "Purchase" else "Product")
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Products (${products.size})", "IMEI / Serial (${imeiUnits.size})", "Stock Log", "Suppliers & Purchases").forEachIndexed { idx, label ->
                FilterChip(
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    label = { Text(label) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search name, brand, barcode, IMEI...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            )
            FilledIconButton(onClick = { showScanner = true }, modifier = Modifier.size(50.dp)) {
                Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Scan barcode")
            }
        }

        Spacer(Modifier.height(10.dp))

        when (activeTab) {
            0 -> {
                val filtered = products.filter { p ->
                    val q = searchQuery.trim().lowercase()
                    q.isEmpty() || p.name.lowercase().contains(q) || p.brand.lowercase().contains(q) ||
                        p.model.lowercase().contains(q) || p.barcode.lowercase().contains(q) || p.sku.lowercase().contains(q)
                }
                if (filtered.isEmpty()) {
                    EmptyTabMessage("No products yet. Add smartphones, accessories, or electronics.")
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 96.dp)
                    ) {
                        items(filtered, key = { it.id }) { prod ->
                            val profitPerUnit = prod.sellingPrice - prod.purchasePrice
                            val isLow = prod.stockQty in 1..prod.minStockAlert
                            val isOut = prod.stockQty <= 0
                            val isDark = isThemeDark()
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 2.dp,
                                border = card3DBorder(isDark = isDark),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .card3DShadow(cornerRadius = 16.dp, isDark = isDark, elevation = 10.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (!prod.imageUri.isNullOrBlank()) {
                                            Image(
                                                painter = rememberAsyncImagePainter(prod.imageUri),
                                                contentDescription = prod.name,
                                                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else {
                                            Image(
                                                painter = painterResource(id = R.drawable.img_phone_sample_1796554420614),
                                                contentDescription = prod.name,
                                                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)),
                                                contentScale = ContentScale.Crop
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(prod.name, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                listOf(prod.brand, prod.model, prod.category).filter { it.isNotBlank() }.joinToString(" • "),
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                "Sell: ${Formatters.formatCurrency(prod.sellingPrice, settings.currencySymbol)}  |  Cost: ${Formatters.formatCurrency(prod.purchasePrice, settings.currencySymbol)}  |  Margin: ${Formatters.formatCurrency(profitPerUnit, settings.currencySymbol)}",
                                                fontSize = 11.5.sp,
                                                color = SuccessGreen,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (prod.barcode.isNotBlank()) {
                                                Text(
                                                    "Barcode: ${prod.barcode}",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        Surface(
                                            color = when {
                                                isOut -> DangerRed.copy(alpha = 0.14f)
                                                isLow -> WarningAmber.copy(alpha = 0.18f)
                                                else -> SuccessGreen.copy(alpha = 0.14f)
                                            },
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text(
                                                text = if (isOut) "Out" else "${prod.stockQty} left",
                                                color = when {
                                                    isOut -> DangerRed
                                                    isLow -> Color(0xFFB45309)
                                                    else -> SuccessGreen
                                                },
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.5.sp,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedButton(onClick = { refillTarget = prod }, modifier = Modifier.weight(1f)) {
                                            Text("+ Stock", fontSize = 11.5.sp, maxLines = 1)
                                        }
                                        OutlinedButton(onClick = { addImeiTarget = prod }, modifier = Modifier.weight(1f)) {
                                            Text("+ IMEI", fontSize = 11.5.sp, maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                editingProduct = prod
                                                showProductDialog = true
                                            },
                                            modifier = Modifier.weight(0.9f)
                                        ) { Text("Edit", fontSize = 11.5.sp, maxLines = 1) }
                                        FilledTonalIconButton(
                                            onClick = { barcodeTarget = prod },
                                            modifier = Modifier.testTag("product_barcode_label_${prod.id}")
                                        ) {
                                            Icon(Icons.Rounded.QrCode2, contentDescription = "Generate and print barcode")
                                        }
                                        IconButton(onClick = { onDeleteProduct(prod.id) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete product", tint = DangerRed)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                val filteredImeis = imeiUnits.filter { u ->
                    val q = searchQuery.trim().lowercase()
                    q.isEmpty() || u.imei1.lowercase().contains(q) || u.imei2.lowercase().contains(q) ||
                        u.serialNumber.lowercase().contains(q) || u.productName.lowercase().contains(q)
                }
                if (filteredImeis.isEmpty()) {
                    EmptyTabMessage("No IMEI or serial numbers tracked yet.")
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 96.dp)
                    ) {
                        items(filteredImeis, key = { it.id }) { u ->
                            val isDark = isThemeDark()
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 2.dp,
                                border = card3DBorder(isDark = isDark),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .card3DShadow(cornerRadius = 14.dp, isDark = isDark, elevation = 8.dp)
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(u.productName, fontWeight = FontWeight.ExtraBold)
                                        if (u.imei1.isNotBlank()) Text("IMEI 1: ${u.imei1}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        if (u.imei2.isNotBlank()) Text("IMEI 2: ${u.imei2}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        if (u.serialNumber.isNotBlank()) Text("S/N: ${u.serialNumber}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        Text("Warranty: ${u.warrantyMonths} Months", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Surface(
                                        color = if (u.status == "IN_STOCK") SuccessGreen.copy(alpha = 0.14f) else MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            u.status,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (u.status == "IN_STOCK") SuccessGreen else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                if (stockMovements.isEmpty()) {
                    EmptyTabMessage("No stock movements recorded yet.")
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 96.dp)
                    ) {
                        items(stockMovements, key = { it.id }) { m ->
                            val isDark = isThemeDark()
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 2.dp,
                                border = card3DBorder(isDark = isDark),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .card3DShadow(cornerRadius = 14.dp, isDark = isDark, elevation = 8.dp)
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(m.productName, fontWeight = FontWeight.ExtraBold)
                                        Text("${m.movementType} • ${m.note}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        Text(Formatters.formatDateTime(m.timestampEpochMs), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        text = if (m.quantityDelta >= 0) "+${m.quantityDelta}" else "${m.quantityDelta}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = if (m.quantityDelta >= 0) SuccessGreen else DangerRed
                                    )
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 96.dp)
                ) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    editingSupplier = null
                                    showSupplierDialog = true
                                },
                                modifier = Modifier.weight(1f).testTag("add_supplier_button")
                            ) {
                                Icon(Icons.Rounded.AddBusiness, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add Supplier", fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = {
                                    editingPurchase = null
                                    purchaseIsReturn = false
                                    showPurchaseDialog = true
                                },
                                enabled = suppliers.isNotEmpty() && products.isNotEmpty(),
                                modifier = Modifier.weight(1f).testTag("record_purchase_button")
                            ) {
                                Text("Record Purchase", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    editingPurchase = null
                                    purchaseIsReturn = true
                                    showPurchaseDialog = true
                                },
                                enabled = suppliers.isNotEmpty() && products.isNotEmpty(),
                                modifier = Modifier.weight(0.9f).testTag("record_return_button")
                            ) {
                                Text("Return", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    val q = searchQuery.trim().lowercase()
                    val filteredSuppliers = suppliers.filter { sup ->
                        q.isEmpty() || sup.name.lowercase().contains(q) ||
                            sup.phone.lowercase().contains(q) || sup.gstin.lowercase().contains(q)
                    }
                    val filteredPurchases = purchases.filter { pur ->
                        q.isEmpty() || pur.purchaseNumber.lowercase().contains(q) ||
                            pur.supplierName.lowercase().contains(q) ||
                            pur.note.lowercase().contains(q) ||
                            pur.purchaseType.lowercase().contains(q)
                    }

                    item {
                        Text("Suppliers (${filteredSuppliers.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    }
                    if (filteredSuppliers.isEmpty()) {
                        item {
                            Text(
                                "No suppliers added yet.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    } else {
                        items(filteredSuppliers, key = { it.id }) { sup ->
                            val isDark = isThemeDark()
                            Surface(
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
                                        modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(sup.name, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "${sup.phone.ifBlank { "No phone" }} • GSTIN: ${sup.gstin.ifBlank { "N/A" }}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (sup.address.isNotBlank()) {
                                                Text(
                                                    sup.address,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                "Purchased: ${Formatters.formatCurrency(sup.totalPurchased, settings.currencySymbol)}",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                "Balance: ${Formatters.formatCurrency(sup.outstandingBalance, settings.currencySymbol)}",
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (sup.outstandingBalance > 0.01) DangerRed else SuccessGreen,
                                                fontSize = 12.5.sp
                                            )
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
                                        OutlinedButton(
                                            onClick = {
                                                editingSupplier = sup
                                                showSupplierDialog = true
                                            },
                                            modifier = Modifier.weight(1f).testTag("edit_supplier_${sup.id}"),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Edit", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = { supplierPendingDelete = sup },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                                            border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.4f)),
                                            modifier = Modifier.weight(1f).testTag("delete_supplier_${sup.id}"),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Delete", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text("Purchase History (${filteredPurchases.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    }
                    if (filteredPurchases.isEmpty()) {
                        item {
                            Text(
                                "No purchases recorded yet.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    } else {
                        items(filteredPurchases, key = { it.id }) { pur ->
                            val isDark = isThemeDark()
                            val parsedItems = remember(pur.itemsJson) { LineItemJsonCodec.decodePurchaseItems(pur.itemsJson) }
                            val itemsSummary = remember(parsedItems) {
                                parsedItems.joinToString(", ") { "${it.productName} × ${it.qty}" }
                            }
                            Surface(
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
                                        modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                "${pur.purchaseNumber} (${pur.purchaseType})",
                                                fontWeight = FontWeight.ExtraBold,
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            Text(
                                                "${pur.supplierName} • ${Formatters.formatDate(pur.purchaseDateEpochMs)} • ${pur.paymentMethod}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (itemsSummary.isNotBlank()) {
                                                Text(
                                                    itemsSummary,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            if (pur.note.isNotBlank()) {
                                                Text(
                                                    "Note: ${pur.note}",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                Formatters.formatCurrency(pur.totalAmount, settings.currencySymbol),
                                                fontWeight = FontWeight.ExtraBold,
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            Text(
                                                "Paid: ${Formatters.formatCurrency(pur.paidAmount, settings.currencySymbol)}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = SuccessGreen
                                            )
                                            Text(
                                                "Due: ${Formatters.formatCurrency(pur.dueAmount, settings.currencySymbol)}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (pur.dueAmount > 0.01) DangerRed else SuccessGreen
                                            )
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
                                        OutlinedButton(
                                            onClick = {
                                                editingPurchase = pur
                                                purchaseIsReturn = pur.purchaseType == "RETURN"
                                                showPurchaseDialog = true
                                            },
                                            enabled = products.isNotEmpty(),
                                            modifier = Modifier.weight(1f).testTag("edit_purchase_${pur.id}"),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Edit", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = { purchasePendingDelete = pur },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                                            border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.4f)),
                                            modifier = Modifier.weight(1f).testTag("delete_purchase_${pur.id}"),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Delete", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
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

    if (showScanner) {
        BarcodeScannerDialog(
            onDismiss = { showScanner = false },
            onScanned = { code ->
                showScanner = false
                searchQuery = code
            }
        )
    }

    if (showProductDialog) {
        val knownCategories = remember(products) {
            (listOf("Smartphones", "Accessories", "Audio", "Chargers", "Smartwatches", "Tablets") +
                products.map { it.category.trim() }.filter { it.isNotBlank() })
                .distinct()
        }
        ProductEditorDialog(
            existing = editingProduct,
            knownCategories = knownCategories,
            suppliers = suppliers,
            settings = settings,
            onDismiss = { showProductDialog = false },
            onSave = { prod, imeis, serial ->
                onSaveProduct(prod, imeis, serial)
                showProductDialog = false
            }
        )
    }

    barcodeTarget?.let { target ->
        BarcodeLabelDialog(
            product = target,
            settings = settings,
            onSaveBarcode = { newCode ->
                val updated = target.copy(barcode = newCode)
                onSaveProduct(updated, emptyList(), "")
                barcodeTarget = updated
            },
            onDismiss = { barcodeTarget = null }
        )
    }

    refillTarget?.let { target ->
        var qtyStr by remember { mutableStateOf("5") }
        AlertDialog(
            onDismissRequest = { refillTarget = null },
            title = { Text("Refill Stock: ${target.name}") },
            text = {
                OutlinedTextField(
                    value = qtyStr,
                    onValueChange = { qtyStr = it },
                    label = { Text("Quantity to add") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val qty = qtyStr.toIntOrNull() ?: 0
                    if (qty > 0) onQuickRefill(target, qty)
                    refillTarget = null
                }) { Text("Add Stock") }
            },
            dismissButton = { TextButton(onClick = { refillTarget = null }) { Text("Cancel") } }
        )
    }

    addImeiTarget?.let { target ->
        var imei1 by remember { mutableStateOf("") }
        var imei2 by remember { mutableStateOf("") }
        var serial by remember { mutableStateOf("") }
        var scanForImei by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { addImeiTarget = null },
            title = { Text("Add IMEI / Serial to ${target.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = imei1, onValueChange = { imei1 = it }, label = { Text("IMEI 1") }, modifier = Modifier.weight(1f))
                        IconButton(onClick = { scanForImei = true }) {
                            Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Scan IMEI")
                        }
                    }
                    OutlinedTextField(value = imei2, onValueChange = { imei2 = it }, label = { Text("IMEI 2 (Optional)") })
                    OutlinedTextField(value = serial, onValueChange = { serial = it }, label = { Text("Serial Number") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (imei1.isNotBlank() || serial.isNotBlank()) {
                            onAddImei(target, imei1, imei2, serial)
                            addImeiTarget = null
                        }
                    }
                ) { Text("Save Unit") }
            },
            dismissButton = { TextButton(onClick = { addImeiTarget = null }) { Text("Cancel") } }
        )
        if (scanForImei) {
            BarcodeScannerDialog(
                title = "Scan Device IMEI",
                onDismiss = { scanForImei = false },
                onScanned = {
                    imei1 = it
                    scanForImei = false
                }
            )
        }
    }

    if (showSupplierDialog) {
        val target = editingSupplier
        var name by remember(target?.id) { mutableStateOf(target?.name ?: "") }
        var phone by remember(target?.id) { mutableStateOf(target?.phone ?: "") }
        var address by remember(target?.id) { mutableStateOf(target?.address ?: "") }
        var gstin by remember(target?.id) { mutableStateOf(target?.gstin ?: "") }
        AlertDialog(
            onDismissRequest = {
                showSupplierDialog = false
                editingSupplier = null
            },
            title = { Text(if (target == null) "Add Supplier" else "Edit Supplier", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Supplier Name *") }, modifier = Modifier.testTag("supplier_name_input"))
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.testTag("supplier_phone_input"))
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") })
                    OutlinedTextField(value = gstin, onValueChange = { gstin = it }, label = { Text("GSTIN (Optional)") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            val updated = (target ?: SupplierEntity()).copy(
                                name = name.trim(),
                                phone = phone.trim(),
                                address = address.trim(),
                                gstin = gstin.trim()
                            )
                            onSaveSupplier(updated)
                            showSupplierDialog = false
                            editingSupplier = null
                        }
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.testTag("save_supplier_button")
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showSupplierDialog = false
                    editingSupplier = null
                }) { Text("Cancel") }
            }
        )
    }

    supplierPendingDelete?.let { sup ->
        AlertDialog(
            onDismissRequest = { supplierPendingDelete = null },
            title = { Text("Delete Supplier?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Delete supplier \"${sup.name}\"? Existing purchase history records will keep the supplier name.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSupplier(sup.id)
                        supplierPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_delete_supplier_button")
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { supplierPendingDelete = null }) { Text("Cancel") }
            }
        )
    }

    if (showPurchaseDialog && products.isNotEmpty() && (suppliers.isNotEmpty() || editingPurchase != null)) {
        val targetPurchase = editingPurchase
        val existingItems = remember(targetPurchase?.id, targetPurchase?.itemsJson) {
            if (targetPurchase != null) LineItemJsonCodec.decodePurchaseItems(targetPurchase.itemsJson) else emptyList()
        }
        val firstExistingItem = existingItems.firstOrNull()
        val supplierOptions = remember(suppliers, targetPurchase?.id) {
            if (targetPurchase != null && suppliers.none { it.id == targetPurchase.supplierId } && targetPurchase.supplierId.isNotBlank()) {
                suppliers + SupplierEntity(id = targetPurchase.supplierId, name = targetPurchase.supplierName.ifBlank { "Supplier" })
            } else {
                suppliers
            }
        }
        var selectedSup by remember(targetPurchase?.id) {
            mutableStateOf(
                supplierOptions.firstOrNull { it.id == targetPurchase?.supplierId }
                    ?: supplierOptions.first()
            )
        }
        var selectedProd by remember(targetPurchase?.id) {
            mutableStateOf(
                products.firstOrNull { it.id == firstExistingItem?.productId }
                    ?: products.first()
            )
        }
        var qtyStr by remember(targetPurchase?.id) { mutableStateOf((firstExistingItem?.qty ?: 1).toString()) }
        var costStr by remember(targetPurchase?.id) {
            val initCost = firstExistingItem?.unitCost ?: selectedProd.purchasePrice
            mutableStateOf(if (initCost % 1.0 == 0.0) initCost.toInt().toString() else initCost.toString())
        }
        var paidStr by remember(targetPurchase?.id) {
            val initPaid = targetPurchase?.paidAmount
            mutableStateOf(
                if (initPaid == null) ""
                else if (initPaid % 1.0 == 0.0) initPaid.toInt().toString()
                else initPaid.toString()
            )
        }
        var imeisStr by remember(targetPurchase?.id) {
            mutableStateOf(firstExistingItem?.imeiList?.joinToString(", ") ?: "")
        }
        var payMethod by remember(targetPurchase?.id) {
            mutableStateOf(targetPurchase?.paymentMethod?.ifBlank { "Bank Transfer" } ?: "Bank Transfer")
        }
        var isReturn by remember(targetPurchase?.id, purchaseIsReturn) {
            mutableStateOf(if (targetPurchase != null) targetPurchase.purchaseType == "RETURN" else purchaseIsReturn)
        }
        var note by remember(targetPurchase?.id) { mutableStateOf(targetPurchase?.note ?: "") }

        AlertDialog(
            onDismissRequest = {
                showPurchaseDialog = false
                editingPurchase = null
            },
            title = {
                Text(
                    when {
                        targetPurchase != null -> "Edit ${targetPurchase.purchaseNumber}"
                        isReturn -> "Record Purchase Return"
                        else -> "Record Product Purchase"
                    },
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (targetPurchase != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !isReturn,
                                onClick = { isReturn = false },
                                label = { Text("Purchase") }
                            )
                            FilterChip(
                                selected = isReturn,
                                onClick = { isReturn = true },
                                label = { Text("Return") }
                            )
                        }
                    }
                    Text("Supplier:", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        supplierOptions.forEach { s ->
                            FilterChip(selected = selectedSup.id == s.id, onClick = { selectedSup = s }, label = { Text(s.name) })
                        }
                    }
                    Text("Product:", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        products.forEach { p ->
                            FilterChip(selected = selectedProd.id == p.id, onClick = {
                                selectedProd = p
                                costStr = if (p.purchasePrice % 1.0 == 0.0) p.purchasePrice.toInt().toString() else p.purchasePrice.toString()
                            }, label = { Text(p.name) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = qtyStr, onValueChange = { qtyStr = it }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = costStr, onValueChange = { costStr = it }, label = { Text("Unit Cost") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1.2f))
                    }
                    OutlinedTextField(value = paidStr, onValueChange = { paidStr = it }, label = { Text("Paid Amount (leave blank for full)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    Text("Payment Method:", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Cash", "UPI", "Bank Transfer", "Credit").forEach { m ->
                            FilterChip(selected = payMethod == m, onClick = { payMethod = m }, label = { Text(m) })
                        }
                    }
                    if (!isReturn) {
                        OutlinedTextField(value = imeisStr, onValueChange = { imeisStr = it }, label = { Text("IMEIs (comma separated, optional)") })
                    }
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note / Bill No.") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val qty = (qtyStr.toIntOrNull() ?: 1).coerceAtLeast(1)
                        val cost = (costStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                        val total = qty * cost
                        val paid = (paidStr.toDoubleOrNull() ?: total).coerceIn(0.0, total)
                        val imeis = if (isReturn) emptyList() else imeisStr.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        val items = listOf(PurchaseLineItem(selectedProd.id, selectedProd.name, qty, cost, total, imeis))
                        if (targetPurchase != null) {
                            onUpdatePurchase(targetPurchase, selectedSup, items, paid, payMethod, isReturn, note.trim())
                        } else {
                            onRecordPurchase(selectedSup, items, paid, payMethod, isReturn, note.trim())
                        }
                        showPurchaseDialog = false
                        editingPurchase = null
                    },
                    modifier = Modifier.testTag("save_purchase_button")
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showPurchaseDialog = false
                    editingPurchase = null
                }) { Text("Cancel") }
            }
        )
    }

    purchasePendingDelete?.let { pur ->
        AlertDialog(
            onDismissRequest = { purchasePendingDelete = null },
            title = { Text("Delete Purchase?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Delete ${pur.purchaseNumber} (${pur.supplierName})? Product stock, linked IMEIs, and supplier balance will be adjusted automatically.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePurchase(pur.id)
                        purchasePendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_delete_purchase_button")
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { purchasePendingDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ProductEditorDialog(
    existing: ProductEntity?,
    knownCategories: List<String>,
    suppliers: List<SupplierEntity>,
    settings: ShopSettingsEntity,
    onDismiss: () -> Unit,
    onSave: (ProductEntity, List<String>, String) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var brand by remember { mutableStateOf(existing?.brand ?: "") }
    var model by remember { mutableStateOf(existing?.model ?: "") }
    var category by remember { mutableStateOf(existing?.category?.ifBlank { "Smartphones" } ?: "Smartphones") }
    var categoryList by remember(knownCategories, existing?.category) {
        mutableStateOf((knownCategories + listOfNotNull(existing?.category?.takeIf { it.isNotBlank() })).distinct())
    }
    var categorySearch by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf(existing?.barcode ?: "") }
    var purchasePrice by remember { mutableStateOf(existing?.purchasePrice?.toString() ?: "") }
    var sellingPrice by remember { mutableStateOf(existing?.sellingPrice?.toString() ?: "") }
    var gstRate by remember { mutableStateOf(existing?.gstRate?.toString() ?: "18") }
    var stockQty by remember { mutableStateOf(existing?.stockQty?.toString() ?: "1") }
    var minStockAlert by remember { mutableStateOf(existing?.minStockAlert?.toString() ?: "5") }
    var warrantyMonths by remember { mutableStateOf(existing?.warrantyMonths?.toString() ?: "12") }
    var imageUri by remember { mutableStateOf(existing?.imageUri) }
    var imeiRaw by remember { mutableStateOf("") }
    var serialNum by remember { mutableStateOf("") }
    var showBarcodeScan by remember { mutableStateOf(false) }
    var showBarcodePrintDialog by remember { mutableStateOf(false) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) imageUri = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Product" else "Edit Product") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (imageUri == null) "Pick Product Photo" else "Photo Selected (Change)")
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Product Name *") }, modifier = Modifier.testTag("product_name_input"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text("Brand") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Model") }, modifier = Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Category", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    TextButton(
                        onClick = { showAddCategoryDialog = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.testTag("add_category_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Category", fontSize = 12.sp)
                    }
                }
                OutlinedTextField(
                    value = categorySearch,
                    onValueChange = { categorySearch = it },
                    placeholder = { Text("Search category...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search category", modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (categorySearch.isNotEmpty()) {
                            IconButton(onClick = { categorySearch = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear category search", modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("category_search_input")
                )
                val filteredCategories = remember(categoryList, categorySearch) {
                    val q = categorySearch.trim()
                    if (q.isEmpty()) categoryList
                    else categoryList.filter { it.contains(q, ignoreCase = true) }
                }
                val searchTrimmed = categorySearch.trim()
                val hasExactSearchMatch = searchTrimmed.isNotEmpty() &&
                    categoryList.any { it.equals(searchTrimmed, ignoreCase = true) }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    filteredCategories.forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                    }
                    if (searchTrimmed.isNotEmpty() && !hasExactSearchMatch) {
                        AssistChip(
                            onClick = {
                                categoryList = categoryList + searchTrimmed
                                category = searchTrimmed
                                categorySearch = ""
                            },
                            label = { Text("+ Add \"$searchTrimmed\"") },
                            modifier = Modifier.testTag("quick_add_searched_category_chip")
                        )
                    }
                    AssistChip(
                        onClick = { showAddCategoryDialog = true },
                        label = { Text("+ New") },
                        modifier = Modifier.testTag("add_category_chip")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = barcode, onValueChange = { barcode = it }, label = { Text("Barcode") }, singleLine = true, modifier = Modifier.weight(1f))
                    IconButton(onClick = { showBarcodeScan = true }) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Scan product barcode")
                    }
                    FilledTonalIconButton(
                        onClick = { barcode = BarcodeLabelGenerator.generateEan13Code() },
                        modifier = Modifier.testTag("editor_generate_barcode_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = "Generate barcode")
                    }
                }
                if (barcode.isNotBlank()) {
                    val barPreview = remember(barcode) {
                        BarcodeLabelGenerator.generateBarcodeBitmap(barcode.trim(), 420, 84)
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                if (barPreview != null) {
                                    Image(
                                        bitmap = barPreview.asImageBitmap(),
                                        contentDescription = "Barcode preview",
                                        modifier = Modifier.fillMaxWidth().height(42.dp),
                                        contentScale = ContentScale.FillWidth
                                    )
                                }
                                Text(barcode, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.Black)
                            }
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { showBarcodePrintDialog = true },
                                modifier = Modifier.testTag("editor_print_barcode_button")
                            ) {
                                Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Print", fontSize = 11.5.sp)
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = purchasePrice, onValueChange = { purchasePrice = it }, label = { Text("Purchase ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = sellingPrice, onValueChange = { sellingPrice = it }, label = { Text("Selling ₹ *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = stockQty, onValueChange = { stockQty = it }, label = { Text("Stock Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = minStockAlert, onValueChange = { minStockAlert = it }, label = { Text("Min Alert") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = gstRate, onValueChange = { gstRate = it }, label = { Text("GST %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = warrantyMonths, onValueChange = { warrantyMonths = it }, label = { Text("Warranty (m)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                if (existing == null) {
                    OutlinedTextField(value = imeiRaw, onValueChange = { imeiRaw = it }, label = { Text("IMEIs (comma separated, optional)") })
                    OutlinedTextField(value = serialNum, onValueChange = { serialNum = it }, label = { Text("Serial No. (optional)") })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val prod = (existing ?: ProductEntity()).copy(
                        name = name.trim(),
                        brand = brand.trim(),
                        model = model.trim(),
                        category = category.trim().ifBlank { "Smartphones" },
                        sku = existing?.sku ?: "",
                        barcode = barcode.trim(),
                        hsnCode = existing?.hsnCode ?: "8517",
                        purchasePrice = (purchasePrice.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                        sellingPrice = (sellingPrice.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                        gstRate = (gstRate.toDoubleOrNull() ?: 18.0).coerceIn(0.0, 28.0),
                        stockQty = (stockQty.toIntOrNull() ?: 0).coerceAtLeast(0),
                        minStockAlert = (minStockAlert.toIntOrNull() ?: 5).coerceAtLeast(0),
                        warrantyMonths = (warrantyMonths.toIntOrNull() ?: 12).coerceIn(0, 120),
                        supplierId = suppliers.firstOrNull()?.id ?: existing?.supplierId.orEmpty(),
                        supplierName = suppliers.firstOrNull()?.name ?: existing?.supplierName.orEmpty(),
                        imageUri = imageUri
                    )
                    val imeis = imeiRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    onSave(prod, imeis, serialNum)
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_product_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (showBarcodeScan) {
        BarcodeScannerDialog(
            title = "Scan Product Barcode",
            onDismiss = { showBarcodeScan = false },
            onScanned = {
                barcode = it
                showBarcodeScan = false
            }
        )
    }

    if (showBarcodePrintDialog) {
        val draftProduct = (existing ?: ProductEntity()).copy(
            name = name.trim().ifBlank { "New Product" },
            brand = brand.trim(),
            model = model.trim(),
            barcode = barcode.trim(),
            sellingPrice = (sellingPrice.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
        )
        BarcodeLabelDialog(
            product = draftProduct,
            settings = settings,
            onSaveBarcode = { updatedCode -> barcode = updatedCode },
            onDismiss = { showBarcodePrintDialog = false }
        )
    }

    if (showAddCategoryDialog) {
        var newCatInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddCategoryDialog = false },
            title = { Text("Add Category") },
            text = {
                OutlinedTextField(
                    value = newCatInput,
                    onValueChange = { newCatInput = it },
                    label = { Text("Category Name") },
                    placeholder = { Text("e.g., Covers, Cables, Power Banks") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_category_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newCatInput.trim()
                        if (trimmed.isNotEmpty()) {
                            val existingMatch = categoryList.firstOrNull { it.equals(trimmed, ignoreCase = true) }
                            if (existingMatch != null) {
                                category = existingMatch
                            } else {
                                categoryList = categoryList + trimmed
                                category = trimmed
                            }
                            showAddCategoryDialog = false
                        }
                    },
                    enabled = newCatInput.isNotBlank(),
                    modifier = Modifier.testTag("confirm_add_category_button")
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddCategoryDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun EmptyTabMessage(message: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
