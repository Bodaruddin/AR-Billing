package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.*
import com.example.data.remote.FirestoreSyncEngine
import com.example.data.remote.NetworkMonitor
import com.example.data.remote.SupabaseConfig
import com.example.data.remote.SyncSummaryState
import com.example.data.repository.ShopRepository
import com.example.templates.InvoiceTemplateType
import com.example.util.Formatters
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar

enum class SalesChartRange(val label: String) {
    WEEK("Week"),
    MONTH("Month"),
    YEAR("Year")
}

data class ChartPoint(val label: String, val value: Double)

data class DashboardMetrics(
    val todaySales: Double = 0.0,
    val todayPurchases: Double = 0.0,
    val monthSales: Double = 0.0,
    val totalProfit: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val customerDues: Double = 0.0,
    val totalCustomersCount: Int = 0,
    val dueCustomersCount: Int = 0,
    val todaySalesGrowthPct: Int = 0,
    val todayPurchaseGrowthPct: Int = 0,
    val monthSalesGrowthPct: Int = 0,
    val profitMarginPct: Int = 0,
    val expensesGrowthPct: Int = 0,
    val inStockCount: Int = 0,
    val lowStockCount: Int = 0,
    val outOfStockCount: Int = 0,
    val totalStockUnits: Int = 0,
    val inStockPercent: Int = 0,
    val recentInvoices: List<InvoiceEntity> = emptyList(),
    val lowStockProducts: List<ProductEntity> = emptyList(),
    val notificationCount: Int = 0
)

class ShopViewModel(
    private val repository: ShopRepository,
    private val syncEngine: FirestoreSyncEngine,
    private val networkMonitor: NetworkMonitor,
    val currentUserId: String,
    ownerDisplayName: String? = null
) : ViewModel() {

    init {
        viewModelScope.launch {
            repository.ensureInitialized(currentUserId, ownerDisplayName)
        }
    }

    val settings: StateFlow<ShopSettingsEntity> = repository.observeSettings(currentUserId)
        .map { it ?: ShopSettingsEntity(userId = currentUserId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ShopSettingsEntity(userId = currentUserId))

    val products: StateFlow<List<ProductEntity>> = repository.observeProducts(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val imeiUnits: StateFlow<List<ImeiUnitEntity>> = repository.observeImeiUnits(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val stockMovements: StateFlow<List<StockMovementEntity>> = repository.observeStockMovements(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val customers: StateFlow<List<CustomerEntity>> = repository.observeCustomers(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val customerPayments: StateFlow<List<CustomerPaymentEntity>> = repository.observeCustomerPayments(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val suppliers: StateFlow<List<SupplierEntity>> = repository.observeSuppliers(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val purchases: StateFlow<List<PurchaseEntity>> = repository.observePurchases(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val invoices: StateFlow<List<InvoiceEntity>> = repository.observeInvoices(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val expenses: StateFlow<List<ExpenseEntity>> = repository.observeExpenses(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val staffAccounts: StateFlow<List<StaffAccountEntity>> = repository.observeStaffAccounts(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val syncQueue: StateFlow<List<SyncQueueEntity>> = repository.observeSyncQueue(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
    val supabaseConfigured: StateFlow<Boolean> = SupabaseConfig.isConfiguredFlow
    val syncState: StateFlow<SyncSummaryState> = syncEngine.syncState

    private val _chartRange = MutableStateFlow(SalesChartRange.WEEK)
    val chartRange: StateFlow<SalesChartRange> = _chartRange.asStateFlow()

    private val _activeStaff = MutableStateFlow<StaffAccountEntity?>(null)
    val activeStaff: StateFlow<StaffAccountEntity?> = combine(staffAccounts, _activeStaff) { list, selected ->
        selected?.let { sel -> list.firstOrNull { it.id == sel.id } }
            ?: list.firstOrNull { it.role == "OWNER" }
            ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    fun setChartRange(range: SalesChartRange) {
        _chartRange.value = range
    }

    fun selectActiveStaff(staff: StaffAccountEntity) {
        _activeStaff.value = staff
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        invoices,
        purchases,
        expenses,
        customers,
        products
    ) { invList, purList, expList, custList, prodList ->
        val startToday = Formatters.startOfTodayEpochMs()
        val startYesterday = Formatters.startOfYesterdayEpochMs()
        val startMonth = Formatters.startOfMonthEpochMs()
        val startLastMonth = Formatters.startOfLastMonthEpochMs()

        val todaySales = invList.filter { it.invoiceDateEpochMs >= startToday }.sumOf { it.grandTotal }
        val yesterdaySales = invList.filter { it.invoiceDateEpochMs in startYesterday until startToday }.sumOf { it.grandTotal }
        val monthSales = invList.filter { it.invoiceDateEpochMs >= startMonth }.sumOf { it.grandTotal }
        val lastMonthSales = invList.filter { it.invoiceDateEpochMs in startLastMonth until startMonth }.sumOf { it.grandTotal }

        val todayPurchases = purList
            .filter { it.purchaseDateEpochMs >= startToday && it.purchaseType == "PURCHASE" }
            .sumOf { it.totalAmount }
        val yesterdayPurchases = purList
            .filter { it.purchaseDateEpochMs in startYesterday until startToday && it.purchaseType == "PURCHASE" }
            .sumOf { it.totalAmount }

        val totalSalesAll = invList.sumOf { it.grandTotal }
        val grossProductProfit = invList.sumOf { inv ->
            val items = LineItemJsonCodec.decodeInvoiceItems(inv.itemsJson)
            val itemsProfit = items.sumOf { item ->
                val netSell = (item.unitPrice * item.qty) - item.discountAmount
                val cost = item.purchasePrice * item.qty
                netSell - cost
            }
            itemsProfit - inv.billDiscountAmount
        }
        val totalExpenses = expList.sumOf { it.amount }
        val thisMonthExpenses = expList.filter { it.expenseDateEpochMs >= startMonth }.sumOf { it.amount }
        val lastMonthExpenses = expList.filter { it.expenseDateEpochMs in startLastMonth until startMonth }.sumOf { it.amount }
        val netProfit = grossProductProfit - totalExpenses
        val customerDues = custList.sumOf { it.pendingDues }

        fun pctDelta(current: Double, previous: Double): Int {
            return when {
                previous > 0.01 -> kotlin.math.round(((current - previous) / previous) * 100.0).toInt()
                current > 0.01 -> 100
                else -> 0
            }
        }

        val profitMarginPct = if (totalSalesAll > 0.01) {
            kotlin.math.round((netProfit / totalSalesAll) * 100.0).toInt()
        } else 0

        val inStockProds = prodList.count { it.stockQty > it.minStockAlert }
        val lowStockProds = prodList.filter { it.stockQty in 1..it.minStockAlert }
        val outOfStockProds = prodList.count { it.stockQty <= 0 }
        val totalProdCount = prodList.size.coerceAtLeast(1)
        val healthyCount = prodList.count { it.stockQty > 0 }
        val inStockPct = if (prodList.isEmpty()) 0 else ((healthyCount * 100.0) / totalProdCount).toInt()

        val dueCustomersCount = custList.count { it.pendingDues > 0.01 }

        DashboardMetrics(
            todaySales = todaySales,
            todayPurchases = todayPurchases,
            monthSales = monthSales,
            totalProfit = netProfit,
            totalExpenses = totalExpenses,
            customerDues = customerDues,
            totalCustomersCount = custList.size,
            dueCustomersCount = dueCustomersCount,
            todaySalesGrowthPct = pctDelta(todaySales, yesterdaySales),
            todayPurchaseGrowthPct = pctDelta(todayPurchases, yesterdayPurchases),
            monthSalesGrowthPct = pctDelta(monthSales, lastMonthSales),
            profitMarginPct = profitMarginPct,
            expensesGrowthPct = pctDelta(thisMonthExpenses, lastMonthExpenses),
            inStockCount = inStockProds,
            lowStockCount = lowStockProds.size,
            outOfStockCount = outOfStockProds,
            totalStockUnits = prodList.sumOf { it.stockQty },
            inStockPercent = inStockPct,
            recentInvoices = invList.take(5),
            lowStockProducts = lowStockProds + prodList.filter { it.stockQty <= 0 },
            notificationCount = lowStockProds.size + outOfStockProds + dueCustomersCount
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DashboardMetrics())

    val salesChartPoints: StateFlow<List<ChartPoint>> = combine(invoices, _chartRange) { invList, range ->
        val cal = Calendar.getInstance()
        when (range) {
            SalesChartRange.WEEK -> {
                val labels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                val buckets = DoubleArray(7)
                // Map last 7 days ending today or Mon..Sun of current week
                cal.firstDayOfWeek = Calendar.MONDAY
                cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
                val weekStart = cal.timeInMillis
                invList.filter { it.invoiceDateEpochMs >= weekStart }.forEach { inv ->
                    val c = Calendar.getInstance().apply { timeInMillis = inv.invoiceDateEpochMs }
                    val dow = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Mon=0..Sun=6
                    buckets[dow] += inv.grandTotal
                }
                labels.mapIndexed { i, lbl -> ChartPoint(lbl, buckets[i]) }
            }
            SalesChartRange.MONTH -> {
                val buckets = DoubleArray(4)
                val labels = listOf("W1", "W2", "W3", "W4")
                val monthStart = Formatters.startOfMonthEpochMs()
                invList.filter { it.invoiceDateEpochMs >= monthStart }.forEach { inv ->
                    val c = Calendar.getInstance().apply { timeInMillis = inv.invoiceDateEpochMs }
                    val weekIdx = ((c.get(Calendar.DAY_OF_MONTH) - 1) / 7).coerceIn(0, 3)
                    buckets[weekIdx] += inv.grandTotal
                }
                labels.mapIndexed { i, lbl -> ChartPoint(lbl, buckets[i]) }
            }
            SalesChartRange.YEAR -> {
                val labels = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
                val buckets = DoubleArray(12)
                val yearStart = Formatters.startOfYearEpochMs()
                invList.filter { it.invoiceDateEpochMs >= yearStart }.forEach { inv ->
                    val c = Calendar.getInstance().apply { timeInMillis = inv.invoiceDateEpochMs }
                    val m = c.get(Calendar.MONTH).coerceIn(0, 11)
                    buckets[m] += inv.grandTotal
                }
                labels.mapIndexed { i, lbl -> ChartPoint(lbl, buckets[i]) }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // --- Actions ---

    fun saveSettings(updated: ShopSettingsEntity) {
        viewModelScope.launch {
            repository.saveSettings(updated.copy(userId = currentUserId))
            _toastMessage.value = "Shop settings saved"
        }
    }

    fun hasSavedSupabaseCredentials(): Boolean = repository.hasSavedSupabaseCredentials()

    fun currentSupabaseUrl(): String = repository.currentSupabaseUrl()

    fun connectSupabaseDatabase(
        url: String,
        anonKey: String,
        onComplete: (Result<String>) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.connectSupabase(currentUserId, url, anonKey)
            res.onSuccess { msg ->
                _toastMessage.value = msg
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to connect Supabase"
            }
            onComplete(res)
        }
    }

    fun disconnectSupabaseDatabase() {
        repository.disconnectSupabase(currentUserId)
        _toastMessage.value = "Disconnected custom Supabase database"
    }

    fun syncNow() {
        viewModelScope.launch {
            if (!SupabaseConfig.isConfigured && currentUserId == ShopRepository.LOCAL_DEFAULT_USER_ID) {
                _toastMessage.value = "All data is saved locally. Add Supabase secrets in AI Studio or connect Google in Settings."
                return@launch
            }
            val res = repository.syncNow(currentUserId)
            val backend = syncEngine.syncState.value.backendName
            _toastMessage.value = if (res.isSuccess) {
                if (!networkMonitor.isOnline.value) {
                    "Offline — changes queued locally and will auto-sync to $backend"
                } else {
                    "All records synced with $backend"
                }
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Sync error"
            }
        }
    }

    fun retryFailedSync() {
        viewModelScope.launch {
            val res = repository.retryFailedSync(currentUserId)
            _toastMessage.value = if (res.isSuccess) "Failed queue items synced" else res.exceptionOrNull()?.localizedMessage ?: "Retry failed"
        }
    }

    fun saveProduct(product: ProductEntity, imeiList: List<String> = emptyList(), serial: String = "") {
        viewModelScope.launch {
            repository.saveProduct(product.copy(userId = currentUserId), imeiList, serial)
            _toastMessage.value = "${product.name} saved"
        }
    }

    fun addImeiToProduct(product: ProductEntity, imei1: String, imei2: String, serial: String) {
        viewModelScope.launch {
            val unit = ImeiUnitEntity(
                userId = currentUserId,
                productId = product.id,
                productName = product.name,
                imei1 = imei1.trim(),
                imei2 = imei2.trim(),
                serialNumber = serial.trim(),
                status = "IN_STOCK",
                warrantyMonths = product.warrantyMonths
            )
            repository.addImeiUnit(unit)
            _toastMessage.value = "IMEI added to ${product.name}"
        }
    }

    fun quickRefillStock(product: ProductEntity, qtyToAdd: Int, note: String = "Refill Stock") {
        viewModelScope.launch {
            repository.adjustStock(currentUserId, product, qtyToAdd, note)
            _toastMessage.value = "Added $qtyToAdd units to ${product.name}"
        }
    }

    fun deleteProduct(productId: String) {
        viewModelScope.launch {
            repository.deleteProduct(currentUserId, productId)
            _toastMessage.value = "Product deleted"
        }
    }

    fun saveCustomer(customer: CustomerEntity, onSaved: (CustomerEntity) -> Unit = {}) {
        viewModelScope.launch {
            val entity = customer.copy(userId = currentUserId)
            repository.saveCustomer(entity)
            _toastMessage.value = "${entity.name} saved"
            onSaved(entity)
        }
    }

    fun deleteCustomer(customerId: String) {
        viewModelScope.launch {
            repository.deleteCustomer(currentUserId, customerId)
            _toastMessage.value = "Customer deleted"
        }
    }

    fun recordCustomerPayment(
        customer: CustomerEntity,
        amount: Double,
        method: String,
        invoiceId: String? = null,
        note: String = ""
    ) {
        if (amount <= 0.0) return
        viewModelScope.launch {
            val payment = CustomerPaymentEntity(
                userId = currentUserId,
                customerId = customer.id,
                customerName = customer.name,
                invoiceId = invoiceId,
                amount = amount,
                paymentMethod = method,
                note = note.ifBlank { "Due Payment Received" }
            )
            repository.recordCustomerPayment(payment)
            _toastMessage.value = "Recorded ${Formatters.formatCurrency(amount)} from ${customer.name}"
        }
    }

    fun recordInvoicePayment(
        invoice: InvoiceEntity,
        amount: Double,
        method: String
    ) {
        if (amount <= 0.0) return
        viewModelScope.launch {
            val payment = CustomerPaymentEntity(
                userId = currentUserId,
                customerId = invoice.customerId,
                customerName = invoice.customerName,
                invoiceId = invoice.id,
                amount = amount,
                paymentMethod = method,
                note = "Payment for Invoice ${invoice.invoiceNumber}"
            )
            repository.recordCustomerPayment(payment)
            _toastMessage.value = "Recorded ${Formatters.formatCurrency(amount)} for ${invoice.invoiceNumber}"
        }
    }

    fun saveSupplier(supplier: SupplierEntity) {
        viewModelScope.launch {
            repository.saveSupplier(supplier.copy(userId = currentUserId))
            _toastMessage.value = "${supplier.name} saved"
        }
    }

    fun deleteSupplier(supplierId: String) {
        viewModelScope.launch {
            repository.deleteSupplier(currentUserId, supplierId)
            _toastMessage.value = "Supplier deleted"
        }
    }

    fun recordPurchase(
        supplier: SupplierEntity,
        items: List<PurchaseLineItem>,
        paidAmount: Double,
        paymentMethod: String,
        isReturn: Boolean,
        note: String
    ) {
        viewModelScope.launch {
            val total = items.sumOf { it.lineTotal }
            val due = (total - paidAmount).coerceAtLeast(0.0)
            val prefix = if (isReturn) "RET" else "PUR"
            val purNumber = "$prefix-${System.currentTimeMillis().toString().takeLast(5)}"
            val purchase = PurchaseEntity(
                userId = currentUserId,
                purchaseNumber = purNumber,
                supplierId = supplier.id,
                supplierName = supplier.name,
                totalAmount = total,
                paidAmount = paidAmount,
                dueAmount = due,
                paymentMethod = paymentMethod,
                purchaseType = if (isReturn) "RETURN" else "PURCHASE",
                note = note,
                itemsJson = LineItemJsonCodec.encodePurchaseItems(items)
            )
            repository.recordPurchase(purchase, items)
            _toastMessage.value = "${if (isReturn) "Purchase Return" else "Purchase"} $purNumber recorded"
        }
    }

    fun updatePurchase(
        existing: PurchaseEntity,
        supplier: SupplierEntity,
        items: List<PurchaseLineItem>,
        paidAmount: Double,
        paymentMethod: String,
        isReturn: Boolean,
        note: String
    ) {
        viewModelScope.launch {
            val total = items.sumOf { it.lineTotal }
            val due = (total - paidAmount).coerceAtLeast(0.0)
            val updated = existing.copy(
                userId = currentUserId,
                supplierId = supplier.id,
                supplierName = supplier.name,
                totalAmount = total,
                paidAmount = paidAmount,
                dueAmount = due,
                paymentMethod = paymentMethod,
                purchaseType = if (isReturn) "RETURN" else "PURCHASE",
                note = note,
                itemsJson = LineItemJsonCodec.encodePurchaseItems(items),
                updatedAtEpochMs = System.currentTimeMillis()
            )
            repository.updatePurchase(updated, items)
            _toastMessage.value = "${if (isReturn) "Purchase Return" else "Purchase"} ${existing.purchaseNumber} updated"
        }
    }

    fun deletePurchase(purchaseId: String) {
        viewModelScope.launch {
            repository.deletePurchase(currentUserId, purchaseId)
            _toastMessage.value = "Purchase deleted"
        }
    }

    fun createInvoice(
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
    ) {
        viewModelScope.launch {
            val currSettings = settings.value
            val invNum = "${currSettings.invoicePrefix}-${currSettings.nextInvoiceNumber}"

            val subtotal = items.sumOf { it.unitPrice * it.qty }
            val itemDisc = items.sumOf { it.discountAmount }
            val afterItemDisc = (subtotal - itemDisc).coerceAtLeast(0.0)
            val totalBillDisc = if (billDiscountPercent > 0.0) {
                (afterItemDisc * (billDiscountPercent.coerceIn(0.0, 100.0) / 100.0)).coerceAtMost(afterItemDisc)
            } else {
                billDiscountAmount.coerceIn(0.0, afterItemDisc)
            }
            val taxableBase = (afterItemDisc - totalBillDisc).coerceAtLeast(0.0)

            val rawGst = if (gstBill) items.sumOf { it.gstAmount } else 0.0
            val discountRatio = if (afterItemDisc > 0.0) taxableBase / afterItemDisc else 1.0
            val finalGst = if (gstBill) rawGst * discountRatio else 0.0
            val grandTotal = (taxableBase + finalGst).coerceAtLeast(0.0)

            val clampedPaid = paidAmount.coerceIn(0.0, grandTotal)
            val due = (grandTotal - clampedPaid).coerceAtLeast(0.0)
            val status = when {
                due <= 0.01 -> "PAID"
                clampedPaid > 0.0 -> "PARTIAL"
                else -> "DUE"
            }

            val invoice = InvoiceEntity(
                userId = currentUserId,
                invoiceNumber = invNum,
                customerId = customer?.id ?: "",
                customerName = customer?.name ?: walkInName.ifBlank { "Walk-in Customer" },
                customerPhone = customer?.phone ?: walkInPhone,
                customerAddress = customer?.address ?: "",
                customerGstin = customer?.gstin ?: "",
                gstBill = gstBill,
                subtotal = subtotal,
                itemDiscountTotal = itemDisc,
                billDiscountAmount = totalBillDisc,
                billDiscountPercent = billDiscountPercent,
                gstTotal = finalGst,
                grandTotal = grandTotal,
                paidAmount = clampedPaid,
                dueAmount = due,
                paymentStatus = status,
                paymentMethod = paymentMethod,
                templateId = templateId.ifBlank {
                    if (gstBill) currSettings.gstTemplateId else currSettings.nonGstTemplateId
                },
                notes = notes,
                terms = terms.ifBlank { currSettings.termsAndConditions },
                itemsJson = LineItemJsonCodec.encodeInvoiceItems(items)
            )

            val updatedSettings = currSettings.copy(
                nextInvoiceNumber = currSettings.nextInvoiceNumber + 1,
                updatedAtEpochMs = System.currentTimeMillis()
            )
            repository.createInvoice(invoice, items, updatedSettings)
            _toastMessage.value = "Invoice $invNum saved (Stock updated)"
            onCreated(invoice)
        }
    }

    fun updateInvoice(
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
    ) {
        viewModelScope.launch {
            val currSettings = settings.value
            val subtotal = items.sumOf { it.unitPrice * it.qty }
            val itemDisc = items.sumOf { it.discountAmount }
            val afterItemDisc = (subtotal - itemDisc).coerceAtLeast(0.0)
            val totalBillDisc = if (billDiscountPercent > 0.0) {
                (afterItemDisc * (billDiscountPercent.coerceIn(0.0, 100.0) / 100.0)).coerceAtMost(afterItemDisc)
            } else {
                billDiscountAmount.coerceIn(0.0, afterItemDisc)
            }
            val taxableBase = (afterItemDisc - totalBillDisc).coerceAtLeast(0.0)

            val rawGst = if (gstBill) items.sumOf { it.gstAmount } else 0.0
            val discountRatio = if (afterItemDisc > 0.0) taxableBase / afterItemDisc else 1.0
            val finalGst = if (gstBill) rawGst * discountRatio else 0.0
            val grandTotal = (taxableBase + finalGst).coerceAtLeast(0.0)

            val clampedPaid = paidAmount.coerceIn(0.0, grandTotal)
            val due = (grandTotal - clampedPaid).coerceAtLeast(0.0)
            val status = when {
                due <= 0.01 -> "PAID"
                clampedPaid > 0.0 -> "PARTIAL"
                else -> "DUE"
            }

            val updatedInvoice = existingInvoice.copy(
                userId = currentUserId,
                customerId = customer?.id ?: "",
                customerName = customer?.name ?: walkInName.ifBlank { "Walk-in Customer" },
                customerPhone = customer?.phone ?: walkInPhone,
                customerAddress = customer?.address ?: "",
                customerGstin = customer?.gstin ?: "",
                gstBill = gstBill,
                subtotal = subtotal,
                itemDiscountTotal = itemDisc,
                billDiscountAmount = totalBillDisc,
                billDiscountPercent = billDiscountPercent,
                gstTotal = finalGst,
                grandTotal = grandTotal,
                paidAmount = clampedPaid,
                dueAmount = due,
                paymentStatus = status,
                paymentMethod = paymentMethod,
                templateId = templateId.ifBlank {
                    if (gstBill) currSettings.gstTemplateId else currSettings.nonGstTemplateId
                },
                notes = notes,
                terms = terms.ifBlank { currSettings.termsAndConditions },
                itemsJson = LineItemJsonCodec.encodeInvoiceItems(items),
                updatedAtEpochMs = System.currentTimeMillis()
            )
            repository.updateInvoice(updatedInvoice, items)
            _toastMessage.value = "Invoice ${updatedInvoice.invoiceNumber} updated"
            onUpdated(updatedInvoice)
        }
    }

    fun deleteInvoice(invoice: InvoiceEntity) {
        viewModelScope.launch {
            repository.deleteInvoice(currentUserId, invoice.id)
            _toastMessage.value = "Invoice ${invoice.invoiceNumber} deleted & stock restored"
        }
    }

    fun updateInvoiceTemplate(invoice: InvoiceEntity, templateId: String) {
        viewModelScope.launch {
            repository.updateInvoiceTemplateOrNotes(invoice.copy(templateId = templateId))
            _toastMessage.value = "Template updated to ${InvoiceTemplateType.fromId(templateId).title}"
        }
    }

    fun saveExpense(expense: ExpenseEntity) {
        viewModelScope.launch {
            repository.saveExpense(expense.copy(userId = currentUserId))
            _toastMessage.value = "Expense saved"
        }
    }

    fun deleteExpense(expenseId: String) {
        viewModelScope.launch {
            repository.deleteExpense(currentUserId, expenseId)
            _toastMessage.value = "Expense deleted"
        }
    }

    fun saveStaffAccount(staff: StaffAccountEntity) {
        viewModelScope.launch {
            repository.saveStaffAccount(staff.copy(userId = currentUserId))
            _toastMessage.value = "Staff profile ${staff.name} saved"
        }
    }

    fun deleteStaffAccount(staffId: String) {
        viewModelScope.launch {
            repository.deleteStaffAccount(currentUserId, staffId)
            _toastMessage.value = "Staff account removed"
        }
    }

    suspend fun exportBackupJson(): String = repository.exportBackupJson(currentUserId)
}
