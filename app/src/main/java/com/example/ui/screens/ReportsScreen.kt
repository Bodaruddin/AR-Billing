package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import com.example.data.local.*
import com.example.templates.QrAndShareHelper
import com.example.templates.ReportExportGenerator
import com.example.ui.components.card3DBorder
import com.example.ui.components.card3DShadow
import com.example.ui.components.isThemeDark
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.util.Formatters
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class ReportType(val title: String) {
    DAILY_SALES("Daily Sales"),
    MONTHLY_SALES("Monthly Sales"),
    YEARLY_SALES("Yearly Sales"),
    PROFIT_LOSS("Profit & Loss"),
    PRODUCT_SALES("Product Sales"),
    PRODUCT_PROFIT("Product Profit"),
    PURCHASE("Purchases"),
    STOCK("Stock Valuation"),
    CUSTOMER_DUES("Customer Dues"),
    SUPPLIER_DUES("Supplier Dues"),
    EXPENSES("Expense Report"),
    PAYMENT_METHODS("Payment Methods")
}

private enum class DateFilterPreset(val label: String) {
    TODAY("Today"),
    WEEK("This Week"),
    MONTH("This Month"),
    YEAR("This Year"),
    ALL("All Time"),
    CUSTOM("Custom Range")
}

private data class ReportComputedData(
    val kpis: List<Pair<String, String>>,
    val headers: List<String>,
    val rows: List<List<String>>,
    val summaryLines: List<String>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    invoices: List<InvoiceEntity>,
    purchases: List<PurchaseEntity>,
    products: List<ProductEntity>,
    customers: List<CustomerEntity>,
    suppliers: List<SupplierEntity>,
    expenses: List<ExpenseEntity>,
    settings: ShopSettingsEntity
) {
    val context = LocalContext.current
    val cur = settings.currencySymbol
    var selectedReport by remember { mutableStateOf(ReportType.DAILY_SALES) }
    var datePreset by remember { mutableStateOf(DateFilterPreset.MONTH) }
    var customStartMs by remember { mutableStateOf(Formatters.startOfMonthEpochMs()) }
    var customEndMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var pickingStart by remember { mutableStateOf<Boolean?>(null) } // true=start, false=end, null=closed

    val (rangeStart, rangeEnd) = remember(datePreset, customStartMs, customEndMs) {
        val now = System.currentTimeMillis()
        when (datePreset) {
            DateFilterPreset.TODAY -> Formatters.startOfTodayEpochMs() to now
            DateFilterPreset.WEEK -> {
                val cal = Calendar.getInstance().apply {
                    firstDayOfWeek = Calendar.MONDAY
                    set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                cal.timeInMillis to now
            }
            DateFilterPreset.MONTH -> Formatters.startOfMonthEpochMs() to now
            DateFilterPreset.YEAR -> Formatters.startOfYearEpochMs() to now
            DateFilterPreset.ALL -> 0L to Long.MAX_VALUE
            DateFilterPreset.CUSTOM -> minOf(customStartMs, customEndMs) to (maxOf(customStartMs, customEndMs) + 86_399_999L)
        }
    }

    val reportData = remember(
        selectedReport, rangeStart, rangeEnd, invoices, purchases, products, customers, suppliers, expenses, cur
    ) {
        buildReportData(
            type = selectedReport,
            startMs = rangeStart,
            endMs = rangeEnd,
            invoices = invoices,
            purchases = purchases,
            products = products,
            customers = customers,
            suppliers = suppliers,
            expenses = expenses,
            cur = cur
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Reports & Analytics", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("12 live reports • Export PDF & Excel CSV", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilledTonalButton(
                    onClick = {
                        val file = ReportExportGenerator.exportTableToPdf(
                            context = context,
                            title = "${settings.shopName} - ${selectedReport.title}",
                            subtitle = "Filter: ${datePreset.label} • Generated ${Formatters.formatDateTime(System.currentTimeMillis())}",
                            headers = reportData.headers,
                            rows = reportData.rows,
                            summaryLines = reportData.summaryLines
                        )
                        QrAndShareHelper.shareFile(context, file, "application/pdf", "Share Report PDF")
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("export_report_pdf_button")
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PDF", fontSize = 12.sp)
                }
                Button(
                    onClick = {
                        val file = ReportExportGenerator.exportTableToCsv(
                            context = context,
                            title = "${settings.shopName}_${selectedReport.title}",
                            headers = reportData.headers,
                            rows = reportData.rows
                        )
                        QrAndShareHelper.shareFile(context, file, "text/csv", "Export Excel CSV")
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("export_report_csv_button")
                ) {
                    Icon(Icons.Rounded.TableView, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Excel", fontSize = 12.sp)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // 12 Report Type Chips
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ReportType.entries.forEach { rt ->
                FilterChip(
                    selected = selectedReport == rt,
                    onClick = { selectedReport = rt },
                    label = { Text(rt.title, fontSize = 12.sp) }
                )
            }
        }

        // Date Range Filter
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DateFilterPreset.entries.forEach { preset ->
                FilterChip(
                    selected = datePreset == preset,
                    onClick = { datePreset = preset },
                    label = { Text(preset.label, fontSize = 11.5.sp) }
                )
            }
        }

        if (datePreset == DateFilterPreset.CUSTOM) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                OutlinedButton(onClick = { pickingStart = true }, modifier = Modifier.weight(1f)) {
                    Text("From: ${Formatters.formatDate(customStartMs)}", fontSize = 11.5.sp)
                }
                OutlinedButton(onClick = { pickingStart = false }, modifier = Modifier.weight(1f)) {
                    Text("To: ${Formatters.formatDate(customEndMs)}", fontSize = 11.5.sp)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // KPI Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            reportData.kpis.forEach { (label, value) ->
                val isDark = isThemeDark()
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    border = card3DBorder(isDark = isDark, accent = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .weight(1f)
                        .card3DShadow(cornerRadius = 14.dp, isDark = isDark, elevation = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(label, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        Text(value, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Table Header
        Surface(
            shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                reportData.headers.forEachIndexed { idx, header ->
                    Text(
                        text = header,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        modifier = Modifier.weight(if (idx == 0) 1.3f else 1f)
                    )
                }
            }
        }

        if (reportData.rows.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.Assessment, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
                        Spacer(Modifier.height(8.dp))
                        Text("No records for ${selectedReport.title}", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp)),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(reportData.rows) { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        row.forEachIndexed { idx, cell ->
                            val cellColor = when {
                                selectedReport == ReportType.PROFIT_LOSS && cell.startsWith("-") -> DangerRed
                                selectedReport == ReportType.CUSTOMER_DUES && idx == row.lastIndex -> DangerRed
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                            Text(
                                text = cell,
                                fontSize = 12.sp,
                                fontWeight = if (idx == 0 || idx == row.lastIndex) FontWeight.Bold else FontWeight.SemiBold,
                                color = cellColor,
                                modifier = Modifier.weight(if (idx == 0) 1.3f else 1f),
                                maxLines = 2
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                }
            }
        }
    }

    pickingStart?.let { isStart ->
        val initial = if (isStart) customStartMs else customEndMs
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(
            onDismissRequest = { pickingStart = null },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        if (isStart) customStartMs = it else customEndMs = it
                    }
                    pickingStart = null
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingStart = null }) { Text("Cancel") } }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

private fun buildReportData(
    type: ReportType,
    startMs: Long,
    endMs: Long,
    invoices: List<InvoiceEntity>,
    purchases: List<PurchaseEntity>,
    products: List<ProductEntity>,
    customers: List<CustomerEntity>,
    suppliers: List<SupplierEntity>,
    expenses: List<ExpenseEntity>,
    cur: String
): ReportComputedData {
    val invInRange = invoices.filter { it.invoiceDateEpochMs in startMs..endMs }
    val purInRange = purchases.filter { it.purchaseDateEpochMs in startMs..endMs }
    val expInRange = expenses.filter { it.expenseDateEpochMs in startMs..endMs }

    return when (type) {
        ReportType.DAILY_SALES -> {
            val fmt = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
            val grouped = invInRange.groupBy { fmt.format(Date(it.invoiceDateEpochMs)) }
            val rows = grouped.entries.map { (day, list) ->
                listOf(day, "${list.size}", Formatters.formatCurrency(list.sumOf { it.paidAmount }, cur), Formatters.formatCurrency(list.sumOf { it.grandTotal }, cur))
            }
            val total = invInRange.sumOf { it.grandTotal }
            val paid = invInRange.sumOf { it.paidAmount }
            ReportComputedData(
                kpis = listOf("Bills" to "${invInRange.size}", "Collected" to Formatters.formatCurrency(paid, cur), "Total Sales" to Formatters.formatCurrency(total, cur)),
                headers = listOf("Date", "Bills", "Paid", "Sales"),
                rows = rows,
                summaryLines = listOf("Total Sales: ${Formatters.formatCurrency(total, cur, true)}")
            )
        }
        ReportType.MONTHLY_SALES -> {
            val fmt = SimpleDateFormat("MMM yyyy", Locale.ENGLISH)
            val grouped = invInRange.groupBy { fmt.format(Date(it.invoiceDateEpochMs)) }
            val rows = grouped.entries.map { (m, list) ->
                listOf(m, "${list.size}", Formatters.formatCurrency(list.sumOf { it.gstTotal }, cur), Formatters.formatCurrency(list.sumOf { it.grandTotal }, cur))
            }
            val total = invInRange.sumOf { it.grandTotal }
            ReportComputedData(
                kpis = listOf("Months" to "${grouped.size}", "GST" to Formatters.formatCurrency(invInRange.sumOf { it.gstTotal }, cur), "Total" to Formatters.formatCurrency(total, cur)),
                headers = listOf("Month", "Bills", "GST", "Sales"),
                rows = rows,
                summaryLines = listOf("Total Monthly Sales: ${Formatters.formatCurrency(total, cur, true)}")
            )
        }
        ReportType.YEARLY_SALES -> {
            val fmt = SimpleDateFormat("yyyy", Locale.ENGLISH)
            val grouped = invInRange.groupBy { fmt.format(Date(it.invoiceDateEpochMs)) }
            val rows = grouped.entries.map { (y, list) ->
                listOf(y, "${list.size}", Formatters.formatCurrency(list.sumOf { it.dueAmount }, cur), Formatters.formatCurrency(list.sumOf { it.grandTotal }, cur))
            }
            val total = invInRange.sumOf { it.grandTotal }
            ReportComputedData(
                kpis = listOf("Years" to "${grouped.size}", "Bills" to "${invInRange.size}", "Total" to Formatters.formatCurrency(total, cur)),
                headers = listOf("Year", "Bills", "Pending", "Sales"),
                rows = rows,
                summaryLines = listOf("Total Yearly Sales: ${Formatters.formatCurrency(total, cur, true)}")
            )
        }
        ReportType.PROFIT_LOSS -> {
            val revenue = invInRange.sumOf { it.grandTotal }
            val gstCollected = invInRange.sumOf { it.gstTotal }
            val cogs = invInRange.sumOf { inv ->
                LineItemJsonCodec.decodeInvoiceItems(inv.itemsJson).sumOf { it.purchasePrice * it.qty }
            }
            val grossProfit = invInRange.sumOf { inv ->
                val items = LineItemJsonCodec.decodeInvoiceItems(inv.itemsJson)
                items.sumOf { ((it.unitPrice * it.qty) - it.discountAmount) - (it.purchasePrice * it.qty) } - inv.billDiscountAmount
            }
            val totalExp = expInRange.sumOf { it.amount }
            val netProfit = grossProfit - totalExp
            val rows = listOf(
                listOf("Gross Sales Revenue", Formatters.formatCurrency(revenue, cur, true)),
                listOf("Less: GST Collected", Formatters.formatCurrency(gstCollected, cur, true)),
                listOf("Less: Cost of Goods Sold (COGS)", Formatters.formatCurrency(cogs, cur, true)),
                listOf("Gross Product Margin", Formatters.formatCurrency(grossProfit, cur, true)),
                listOf("Less: Operating Expenses", Formatters.formatCurrency(totalExp, cur, true)),
                listOf("Net Profit / Loss", Formatters.formatCurrency(netProfit, cur, true))
            )
            ReportComputedData(
                kpis = listOf("Revenue" to Formatters.formatCurrency(revenue, cur), "Expenses" to Formatters.formatCurrency(totalExp, cur), "Net Profit" to Formatters.formatCurrency(netProfit, cur)),
                headers = listOf("Metric", "Amount"),
                rows = rows,
                summaryLines = listOf("Net Profit: ${Formatters.formatCurrency(netProfit, cur, true)}")
            )
        }
        ReportType.PRODUCT_SALES -> {
            val map = linkedMapOf<String, Pair<Int, Double>>()
            invInRange.forEach { inv ->
                LineItemJsonCodec.decodeInvoiceItems(inv.itemsJson).forEach { item ->
                    val prev = map[item.productName] ?: (0 to 0.0)
                    map[item.productName] = (prev.first + item.qty) to (prev.second + item.lineTotal)
                }
            }
            val sorted = map.entries.sortedByDescending { it.value.second }
            val rows = sorted.map { (name, pair) ->
                listOf(name, "${pair.first}", Formatters.formatCurrency(pair.second, cur))
            }
            ReportComputedData(
                kpis = listOf("SKUs Sold" to "${sorted.size}", "Units Sold" to "${sorted.sumOf { it.value.first }}", "Value" to Formatters.formatCurrency(sorted.sumOf { it.value.second }, cur)),
                headers = listOf("Product", "Qty", "Revenue"),
                rows = rows,
                summaryLines = listOf("Total Units Sold: ${sorted.sumOf { it.value.first }}")
            )
        }
        ReportType.PRODUCT_PROFIT -> {
            val map = linkedMapOf<String, Triple<Int, Double, Double>>() // qty, revenue, profit
            invInRange.forEach { inv ->
                LineItemJsonCodec.decodeInvoiceItems(inv.itemsJson).forEach { item ->
                    val netSell = (item.unitPrice * item.qty) - item.discountAmount
                    val profit = netSell - (item.purchasePrice * item.qty)
                    val prev = map[item.productName] ?: Triple(0, 0.0, 0.0)
                    map[item.productName] = Triple(prev.first + item.qty, prev.second + netSell, prev.third + profit)
                }
            }
            val sorted = map.entries.sortedByDescending { it.value.third }
            val rows = sorted.map { (name, t) ->
                listOf(name, "${t.first}", Formatters.formatCurrency(t.second, cur), Formatters.formatCurrency(t.third, cur))
            }
            ReportComputedData(
                kpis = listOf("Products" to "${sorted.size}", "Net Sales" to Formatters.formatCurrency(sorted.sumOf { it.value.second }, cur), "Margin" to Formatters.formatCurrency(sorted.sumOf { it.value.third }, cur)),
                headers = listOf("Product", "Qty", "Net Sale", "Profit"),
                rows = rows,
                summaryLines = listOf("Total Product Margin: ${Formatters.formatCurrency(sorted.sumOf { it.value.third }, cur, true)}")
            )
        }
        ReportType.PURCHASE -> {
            val rows = purInRange.map { p ->
                listOf(p.purchaseNumber, p.supplierName, p.purchaseType, Formatters.formatCurrency(p.totalAmount, cur))
            }
            val totalPur = purInRange.filter { it.purchaseType == "PURCHASE" }.sumOf { it.totalAmount }
            val totalRet = purInRange.filter { it.purchaseType == "RETURN" }.sumOf { it.totalAmount }
            ReportComputedData(
                kpis = listOf("Entries" to "${purInRange.size}", "Purchased" to Formatters.formatCurrency(totalPur, cur), "Returns" to Formatters.formatCurrency(totalRet, cur)),
                headers = listOf("Ref #", "Supplier", "Type", "Total"),
                rows = rows,
                summaryLines = listOf("Net Purchase Value: ${Formatters.formatCurrency(totalPur - totalRet, cur, true)}")
            )
        }
        ReportType.STOCK -> {
            val rows = products.map { p ->
                val valAmt = p.purchasePrice * p.stockQty
                listOf(p.name, "${p.stockQty}", Formatters.formatCurrency(p.sellingPrice, cur), Formatters.formatCurrency(valAmt, cur))
            }
            val costVal = products.sumOf { it.purchasePrice * it.stockQty }
            val retailVal = products.sumOf { it.sellingPrice * it.stockQty }
            ReportComputedData(
                kpis = listOf("Total Units" to "${products.sumOf { it.stockQty }}", "Cost Value" to Formatters.formatCurrency(costVal, cur), "Retail Value" to Formatters.formatCurrency(retailVal, cur)),
                headers = listOf("Product", "Qty", "Sell Rate", "Stock Cost"),
                rows = rows,
                summaryLines = listOf("Inventory Cost: ${Formatters.formatCurrency(costVal, cur, true)}", "Retail Potential: ${Formatters.formatCurrency(retailVal, cur, true)}")
            )
        }
        ReportType.CUSTOMER_DUES -> {
            val dueList = customers.filter { it.pendingDues > 0.01 }.sortedByDescending { it.pendingDues }
            val rows = dueList.map { c ->
                listOf(c.name, c.phone.ifBlank { "-" }, Formatters.formatCurrency(c.totalPurchases, cur), Formatters.formatCurrency(c.pendingDues, cur))
            }
            val totalDue = dueList.sumOf { it.pendingDues }
            ReportComputedData(
                kpis = listOf("Customers" to "${dueList.size}", "Total Customers" to "${customers.size}", "Pending Dues" to Formatters.formatCurrency(totalDue, cur)),
                headers = listOf("Customer", "Phone", "Purchased", "Due"),
                rows = rows,
                summaryLines = listOf("Total Customer Dues: ${Formatters.formatCurrency(totalDue, cur, true)}")
            )
        }
        ReportType.SUPPLIER_DUES -> {
            val dueList = suppliers.filter { it.outstandingBalance > 0.01 }.sortedByDescending { it.outstandingBalance }
            val rows = dueList.map { s ->
                listOf(s.name, s.phone.ifBlank { "-" }, Formatters.formatCurrency(s.totalPurchased, cur), Formatters.formatCurrency(s.outstandingBalance, cur))
            }
            val totalDue = dueList.sumOf { it.outstandingBalance }
            ReportComputedData(
                kpis = listOf("Suppliers" to "${dueList.size}", "All Suppliers" to "${suppliers.size}", "Payable" to Formatters.formatCurrency(totalDue, cur)),
                headers = listOf("Supplier", "Phone", "Purchased", "Balance"),
                rows = rows,
                summaryLines = listOf("Total Supplier Balance: ${Formatters.formatCurrency(totalDue, cur, true)}")
            )
        }
        ReportType.EXPENSES -> {
            val rows = expInRange.map { e ->
                listOf(e.title, e.category, Formatters.formatDate(e.expenseDateEpochMs), Formatters.formatCurrency(e.amount, cur))
            }
            val totalExp = expInRange.sumOf { it.amount }
            val topCat = expInRange.groupBy { it.category }.maxByOrNull { it.value.sumOf { x -> x.amount } }?.key ?: "-"
            ReportComputedData(
                kpis = listOf("Entries" to "${expInRange.size}", "Top Category" to topCat, "Total" to Formatters.formatCurrency(totalExp, cur)),
                headers = listOf("Expense", "Category", "Date", "Amount"),
                rows = rows,
                summaryLines = listOf("Total Expenses: ${Formatters.formatCurrency(totalExp, cur, true)}")
            )
        }
        ReportType.PAYMENT_METHODS -> {
            val grouped = invInRange.groupBy { it.paymentMethod }
            val rows = grouped.entries.map { (method, list) ->
                listOf(method, "${list.size}", Formatters.formatCurrency(list.sumOf { it.paidAmount }, cur), Formatters.formatCurrency(list.sumOf { it.grandTotal }, cur))
            }
            val collected = invInRange.sumOf { it.paidAmount }
            ReportComputedData(
                kpis = listOf("Modes" to "${grouped.size}", "Collected" to Formatters.formatCurrency(collected, cur), "Billed" to Formatters.formatCurrency(invInRange.sumOf { it.grandTotal }, cur)),
                headers = listOf("Method", "Bills", "Collected", "Billed"),
                rows = rows,
                summaryLines = listOf("Total Collected: ${Formatters.formatCurrency(collected, cur, true)}")
            )
        }
    }
}
