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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import com.example.data.local.ExpenseEntity
import com.example.data.local.ShopSettingsEntity
import com.example.templates.QrAndShareHelper
import com.example.templates.ReportExportGenerator
import com.example.ui.components.card3DBorder
import com.example.ui.components.card3DShadow
import com.example.ui.components.isThemeDark
import com.example.ui.theme.CardTealEnd
import com.example.ui.theme.DangerRed
import com.example.util.Formatters

private val EXPENSE_CATEGORIES = listOf(
    "Rent", "Electricity", "Salaries", "Marketing", "Transport", "Maintenance", "Other"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesScreen(
    expenses: List<ExpenseEntity>,
    settings: ShopSettingsEntity,
    onBack: () -> Unit,
    onSaveExpense: (ExpenseEntity) -> Unit,
    onDeleteExpense: (String) -> Unit
) {
    val context = LocalContext.current
    var periodFilter by remember { mutableStateOf("MONTH") } // TODAY, MONTH, YEAR, ALL
    var categoryFilter by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }

    val filteredExpenses = remember(expenses, periodFilter, categoryFilter, searchQuery) {
        val startEpoch = when (periodFilter) {
            "TODAY" -> Formatters.startOfTodayEpochMs()
            "MONTH" -> Formatters.startOfMonthEpochMs()
            "YEAR" -> Formatters.startOfYearEpochMs()
            else -> 0L
        }
        val q = searchQuery.trim().lowercase()
        expenses.filter { exp ->
            val matchesTime = exp.expenseDateEpochMs >= startEpoch
            val matchesCat = categoryFilter == "ALL" || exp.category.equals(categoryFilter, ignoreCase = true)
            val matchesQ = q.isEmpty() || exp.title.lowercase().contains(q) || exp.note.lowercase().contains(q) || exp.category.lowercase().contains(q)
            matchesTime && matchesCat && matchesQ
        }
    }

    val totalFiltered = remember(filteredExpenses) { filteredExpenses.sumOf { it.amount } }
    val todayTotal = remember(expenses) {
        val startToday = Formatters.startOfTodayEpochMs()
        expenses.filter { it.expenseDateEpochMs >= startToday }.sumOf { it.amount }
    }
    val monthTotal = remember(expenses) {
        val startMonth = Formatters.startOfMonthEpochMs()
        expenses.filter { it.expenseDateEpochMs >= startMonth }.sumOf { it.amount }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Expense Management", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    FilledTonalButton(
                        onClick = {
                            val headers = listOf("Date", "Title", "Category", "Method", "Amount")
                            val rows = filteredExpenses.map { e ->
                                listOf(
                                    Formatters.formatDate(e.expenseDateEpochMs),
                                    e.title,
                                    e.category,
                                    e.paymentMethod,
                                    Formatters.formatCurrency(e.amount, settings.currencySymbol, true)
                                )
                            }
                            val pdf = ReportExportGenerator.exportTableToPdf(
                                context = context,
                                title = "${settings.shopName} - Expense Report",
                                subtitle = "Period: $periodFilter • Category: $categoryFilter • Entries: ${filteredExpenses.size}",
                                headers = headers,
                                rows = rows,
                                summaryLines = listOf(
                                    "Filtered Total: ${Formatters.formatCurrency(totalFiltered, settings.currencySymbol, true)}",
                                    "Today's Total: ${Formatters.formatCurrency(todayTotal, settings.currencySymbol, true)}",
                                    "This Month Total: ${Formatters.formatCurrency(monthTotal, settings.currencySymbol, true)}"
                                )
                            )
                            QrAndShareHelper.shareFile(context, pdf, "application/pdf", "Share Expense Report PDF")
                        },
                        modifier = Modifier.padding(end = 12.dp).testTag("export_expense_pdf_button")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF", fontSize = 12.sp)
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingExpense = null
                    showAddDialog = true
                },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Add Expense") },
                modifier = Modifier.testTag("add_expense_fab")
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            val isDark = isThemeDark()
            // Summary Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                border = card3DBorder(isDark = isDark, accent = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .card3DShadow(cornerRadius = 18.dp, isDark = isDark, elevation = 10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Filtered Total (${filteredExpenses.size} items)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text(
                            Formatters.formatCurrency(totalFiltered, settings.currencySymbol),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Today: ${Formatters.formatCurrency(todayTotal, settings.currencySymbol)}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Month: ${Formatters.formatCurrency(monthTotal, settings.currencySymbol)}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search expenses by title or note...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))

            // Period chips
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("TODAY" to "Daily", "MONTH" to "Monthly", "YEAR" to "Yearly", "ALL" to "All Time").forEach { (key, label) ->
                    FilterChip(
                        selected = periodFilter == key,
                        onClick = { periodFilter = key },
                        label = { Text(label) }
                    )
                }
            }

            // Category chips
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = categoryFilter == "ALL",
                    onClick = { categoryFilter = "ALL" },
                    label = { Text("All Categories") }
                )
                EXPENSE_CATEGORIES.forEach { cat ->
                    FilterChip(
                        selected = categoryFilter == cat,
                        onClick = { categoryFilter = cat },
                        label = { Text(cat) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            if (filteredExpenses.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Rounded.AccountBalanceWallet,
                            contentDescription = null,
                            modifier = Modifier.size(56.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("No expenses recorded for this period", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Button(onClick = {
                            editingExpense = null
                            showAddDialog = true
                        }) { Text("Record First Expense") }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 84.dp)
                ) {
                    items(filteredExpenses, key = { it.id }) { exp ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp,
                            border = card3DBorder(isDark = isDark),
                            modifier = Modifier
                                .fillMaxWidth()
                                .card3DShadow(cornerRadius = 16.dp, isDark = isDark, elevation = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = CardTealEnd.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            when (exp.category) {
                                                "Rent" -> Icons.Rounded.Storefront
                                                "Electricity" -> Icons.Rounded.Bolt
                                                "Salaries" -> Icons.Rounded.Badge
                                                "Marketing" -> Icons.Rounded.Campaign
                                                "Transport" -> Icons.Rounded.LocalShipping
                                                "Maintenance" -> Icons.Rounded.Build
                                                else -> Icons.Rounded.Receipt
                                            },
                                            contentDescription = null,
                                            tint = CardTealEnd
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(exp.title, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${exp.category} • ${exp.paymentMethod} • ${Formatters.formatDate(exp.expenseDateEpochMs)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (exp.note.isNotBlank()) {
                                        Text(exp.note, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        Formatters.formatCurrency(exp.amount, settings.currencySymbol),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = DangerRed,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Row {
                                        IconButton(
                                            onClick = {
                                                editingExpense = exp
                                                showAddDialog = true
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit expense", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { onDeleteExpense(exp.id) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete expense", tint = DangerRed, modifier = Modifier.size(18.dp))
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

    if (showAddDialog) {
        ExpenseFormDialog(
            initial = editingExpense,
            currencySymbol = settings.currencySymbol,
            onDismiss = { showAddDialog = false },
            onSave = { saved ->
                onSaveExpense(saved)
                showAddDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpenseFormDialog(
    initial: ExpenseEntity?,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (ExpenseEntity) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "Rent") }
    var amountStr by remember { mutableStateOf(initial?.amount?.let { if (it > 0) it.toInt().toString() else "" } ?: "") }
    var paymentMethod by remember { mutableStateOf(initial?.paymentMethod ?: "Cash") }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var dateEpochMs by remember { mutableStateOf(initial?.expenseDateEpochMs ?: System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Record Expense" else "Edit Expense") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Expense Title *") },
                    placeholder = { Text("e.g., Shop Rent, Electricity Bill") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expense_title_input")
                )
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Amount ($currencySymbol) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expense_amount_input")
                )
                Text("Category", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EXPENSE_CATEGORIES.forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c, fontSize = 11.5.sp) })
                    }
                }
                Text("Payment Method", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Cash", "UPI", "Bank Transfer", "Card").forEach { m ->
                        FilterChip(selected = paymentMethod == m, onClick = { paymentMethod = m }, label = { Text(m, fontSize = 11.5.sp) })
                    }
                }
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Date: ${Formatters.formatDate(dateEpochMs)}")
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Notes (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: 0.0
                    if (title.isNotBlank() && amt > 0.0) {
                        onSave(
                            (initial ?: ExpenseEntity()).copy(
                                title = title.trim(),
                                category = category,
                                amount = amt,
                                paymentMethod = paymentMethod,
                                note = note.trim(),
                                expenseDateEpochMs = dateEpochMs
                            )
                        )
                    }
                },
                enabled = title.isNotBlank() && (amountStr.toDoubleOrNull() ?: 0.0) > 0.0,
                modifier = Modifier.testTag("save_expense_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = dateEpochMs)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { dateEpochMs = it }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
