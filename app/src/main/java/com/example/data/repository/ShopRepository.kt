package com.example.data.repository

import com.example.data.local.*
import com.example.data.remote.FirestoreSyncEngine
import com.example.util.Formatters
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

class ShopRepository(
    private val dao: ShopDao,
    private val syncEngine: FirestoreSyncEngine
) {
    fun observeSettings(userId: String): Flow<ShopSettingsEntity?> = dao.observeShopSettings(userId)
    fun observeProducts(userId: String): Flow<List<ProductEntity>> = dao.observeProducts(userId)
    fun observeImeiUnits(userId: String): Flow<List<ImeiUnitEntity>> = dao.observeImeiUnits(userId)
    fun observeStockMovements(userId: String): Flow<List<StockMovementEntity>> = dao.observeStockMovements(userId)
    fun observeCustomers(userId: String): Flow<List<CustomerEntity>> = dao.observeCustomers(userId)
    fun observeCustomerPayments(userId: String): Flow<List<CustomerPaymentEntity>> = dao.observeCustomerPayments(userId)
    fun observeSuppliers(userId: String): Flow<List<SupplierEntity>> = dao.observeSuppliers(userId)
    fun observePurchases(userId: String): Flow<List<PurchaseEntity>> = dao.observePurchases(userId)
    fun observeInvoices(userId: String): Flow<List<InvoiceEntity>> = dao.observeInvoices(userId)
    fun observeExpenses(userId: String): Flow<List<ExpenseEntity>> = dao.observeExpenses(userId)
    fun observeStaffAccounts(userId: String): Flow<List<StaffAccountEntity>> = dao.observeStaffAccounts(userId)
    fun observeSyncQueue(userId: String): Flow<List<SyncQueueEntity>> = dao.observeSyncQueue(userId)

    companion object {
        const val LOCAL_DEFAULT_USER_ID = "local_shop_default"
    }

    suspend fun ensureInitialized(userId: String, ownerName: String?) {
        if (userId.isBlank()) return
        if (userId != LOCAL_DEFAULT_USER_ID) {
            dao.migrateLocalUserData(LOCAL_DEFAULT_USER_ID, userId)
        }
        val existingSettings = dao.getShopSettings(userId)
        if (existingSettings == null) {
            val now = System.currentTimeMillis()
            val settings = ShopSettingsEntity(
                id = "default",
                userId = userId,
                updatedAtEpochMs = now
            )
            dao.upsertShopSettings(settings)
            enqueueAndSync(userId, "shop_settings", settings.id, "UPSERT", now)
        } else if (existingSettings.shopName == "AR Mobile Shop") {
            val now = System.currentTimeMillis()
            val migrated = existingSettings.copy(shopName = "AR Billing", updatedAtEpochMs = now)
            dao.upsertShopSettings(migrated)
            enqueueAndSync(userId, "shop_settings", migrated.id, "UPSERT", now)
        }
        val staff = dao.observeStaffAccounts(userId).first()
        if (staff.isEmpty()) {
            val now = System.currentTimeMillis()
            val owner = StaffAccountEntity(
                id = "staff_owner",
                userId = userId,
                name = ownerName?.takeIf { it.isNotBlank() } ?: "Shop Owner",
                role = "OWNER",
                pinHash = Formatters.hashPin("1234"),
                active = true,
                canCreateBill = true,
                canManageInventory = true,
                canManageCustomers = true,
                canViewReports = true,
                canManageSettings = true,
                updatedAtEpochMs = now
            )
            dao.upsertStaffAccount(owner)
            enqueueAndSync(userId, "staff_accounts", owner.id, "UPSERT", now)
        }
        syncEngine.startObservingForUser(userId)
    }

    suspend fun saveSettings(settings: ShopSettingsEntity) {
        val now = System.currentTimeMillis()
        val updated = settings.copy(updatedAtEpochMs = now)
        dao.upsertShopSettings(updated)
        enqueueAndSync(updated.userId, "shop_settings", updated.id, "UPSERT", now)
    }

    suspend fun saveProduct(product: ProductEntity, imeiList: List<String> = emptyList(), serialNumber: String = "") {
        val now = System.currentTimeMillis()
        val isNew = dao.getProductById(product.userId, product.id) == null
        val updated = product.copy(updatedAtEpochMs = now)
        dao.upsertProduct(updated)
        enqueueAndSync(updated.userId, "products", updated.id, "UPSERT", now)

        if (isNew && updated.stockQty > 0) {
            val mov = StockMovementEntity(
                id = newRecordId("mov"),
                userId = updated.userId,
                productId = updated.id,
                productName = updated.name,
                movementType = "STOCK_IN",
                quantityDelta = updated.stockQty,
                unitPrice = updated.purchasePrice,
                referenceId = updated.id,
                note = "Opening Stock",
                timestampEpochMs = now
            )
            dao.upsertStockMovement(mov)
            enqueueAndSync(updated.userId, "stock_movements", mov.id, "UPSERT", now)
        }

        imeiList.map { it.trim() }.filter { it.isNotEmpty() }.forEach { imei ->
            val unit = ImeiUnitEntity(
                id = newRecordId("imei"),
                userId = updated.userId,
                productId = updated.id,
                productName = updated.name,
                imei1 = imei,
                serialNumber = serialNumber.trim(),
                status = "IN_STOCK",
                warrantyMonths = updated.warrantyMonths,
                updatedAtEpochMs = now
            )
            dao.upsertImeiUnit(unit)
            enqueueAndSync(updated.userId, "imei_units", unit.id, "UPSERT", now)
        }
    }

    suspend fun addImeiUnit(unit: ImeiUnitEntity) {
        val now = System.currentTimeMillis()
        val updated = unit.copy(updatedAtEpochMs = now)
        dao.upsertImeiUnit(updated)
        enqueueAndSync(updated.userId, "imei_units", updated.id, "UPSERT", now)
    }

    suspend fun adjustStock(userId: String, product: ProductEntity, delta: Int, note: String) {
        if (delta == 0) return
        val now = System.currentTimeMillis()
        val newQty = (product.stockQty + delta).coerceAtLeast(0)
        val updated = product.copy(stockQty = newQty, updatedAtEpochMs = now)
        dao.upsertProduct(updated)
        enqueueAndSync(userId, "products", updated.id, "UPSERT", now)

        val mov = StockMovementEntity(
            id = newRecordId("mov"),
            userId = userId,
            productId = updated.id,
            productName = updated.name,
            movementType = if (delta > 0) "STOCK_IN" else "ADJUSTMENT",
            quantityDelta = delta,
            unitPrice = updated.purchasePrice,
            referenceId = updated.id,
            note = note.ifBlank { if (delta > 0) "Quick Stock Refill" else "Stock Adjustment" },
            timestampEpochMs = now
        )
        dao.upsertStockMovement(mov)
        enqueueAndSync(userId, "stock_movements", mov.id, "UPSERT", now)
    }

    suspend fun deleteProduct(userId: String, productId: String) {
        val now = System.currentTimeMillis()
        dao.deleteProduct(userId, productId)
        enqueueAndSync(userId, "products", productId, "DELETE", now)
    }

    suspend fun saveCustomer(customer: CustomerEntity) {
        val now = System.currentTimeMillis()
        val updated = customer.copy(updatedAtEpochMs = now)
        dao.upsertCustomer(updated)
        enqueueAndSync(updated.userId, "customers", updated.id, "UPSERT", now)
    }

    suspend fun deleteCustomer(userId: String, customerId: String) {
        val now = System.currentTimeMillis()
        dao.deleteCustomer(userId, customerId)
        enqueueAndSync(userId, "customers", customerId, "DELETE", now)
    }

    suspend fun recordCustomerPayment(payment: CustomerPaymentEntity) {
        dao.recordCustomerPaymentAtomic(payment)
        syncEngine.triggerBackgroundSync(payment.userId)
    }

    suspend fun saveSupplier(supplier: SupplierEntity) {
        val now = System.currentTimeMillis()
        val updated = supplier.copy(updatedAtEpochMs = now)
        dao.upsertSupplier(updated)
        enqueueAndSync(updated.userId, "suppliers", updated.id, "UPSERT", now)
    }

    suspend fun deleteSupplier(userId: String, supplierId: String) {
        val now = System.currentTimeMillis()
        dao.deleteSupplier(userId, supplierId)
        enqueueAndSync(userId, "suppliers", supplierId, "DELETE", now)
    }

    suspend fun recordPurchase(purchase: PurchaseEntity, items: List<PurchaseLineItem>) {
        dao.createPurchaseAtomic(purchase, items)
        syncEngine.triggerBackgroundSync(purchase.userId)
    }

    suspend fun updatePurchase(purchase: PurchaseEntity, items: List<PurchaseLineItem>) {
        dao.updatePurchaseAtomic(purchase, items)
        syncEngine.triggerBackgroundSync(purchase.userId)
    }

    suspend fun deletePurchase(userId: String, purchaseId: String) {
        dao.deletePurchaseAtomic(userId, purchaseId)
        syncEngine.triggerBackgroundSync(userId)
    }

    suspend fun createInvoice(
        invoice: InvoiceEntity,
        items: List<InvoiceLineItem>,
        updatedSettings: ShopSettingsEntity?
    ) {
        dao.createInvoiceAtomic(invoice, items, updatedSettings)
        syncEngine.triggerBackgroundSync(invoice.userId)
    }

    suspend fun updateInvoiceTemplateOrNotes(invoice: InvoiceEntity) {
        val now = System.currentTimeMillis()
        val updated = invoice.copy(updatedAtEpochMs = now)
        dao.upsertInvoice(updated)
        enqueueAndSync(updated.userId, "invoices", updated.id, "UPSERT", now)
    }

    suspend fun updateInvoice(
        invoice: InvoiceEntity,
        items: List<InvoiceLineItem>
    ) {
        dao.updateInvoiceAtomic(invoice, items)
        syncEngine.triggerBackgroundSync(invoice.userId)
    }

    suspend fun deleteInvoice(userId: String, invoiceId: String) {
        dao.deleteInvoiceAtomic(userId, invoiceId)
        syncEngine.triggerBackgroundSync(userId)
    }

    suspend fun saveExpense(expense: ExpenseEntity) {
        val now = System.currentTimeMillis()
        val updated = expense.copy(updatedAtEpochMs = now)
        dao.upsertExpense(updated)
        enqueueAndSync(updated.userId, "expenses", updated.id, "UPSERT", now)
    }

    suspend fun deleteExpense(userId: String, expenseId: String) {
        val now = System.currentTimeMillis()
        dao.deleteExpense(userId, expenseId)
        enqueueAndSync(userId, "expenses", expenseId, "DELETE", now)
    }

    suspend fun saveStaffAccount(staff: StaffAccountEntity) {
        val now = System.currentTimeMillis()
        val updated = staff.copy(updatedAtEpochMs = now)
        dao.upsertStaffAccount(updated)
        enqueueAndSync(updated.userId, "staff_accounts", updated.id, "UPSERT", now)
    }

    suspend fun deleteStaffAccount(userId: String, staffId: String) {
        val now = System.currentTimeMillis()
        dao.deleteStaffAccount(userId, staffId)
        enqueueAndSync(userId, "staff_accounts", staffId, "DELETE", now)
    }

    suspend fun syncNow(userId: String): Result<Unit> = syncEngine.syncAll(userId)
    suspend fun retryFailedSync(userId: String): Result<Unit> = syncEngine.retryFailedAndSync(userId)
    suspend fun connectSupabase(userId: String, url: String, anonKey: String): Result<String> =
        syncEngine.testAndConnectSupabase(userId, url, anonKey)
    fun disconnectSupabase(userId: String) = syncEngine.disconnectSupabase(userId)
    fun hasSavedSupabaseCredentials(): Boolean = syncEngine.hasSavedSupabaseCredentials()
    fun currentSupabaseUrl(): String = syncEngine.currentSupabaseUrl()

    suspend fun exportBackupJson(userId: String): String {
        val settings = dao.getShopSettings(userId)
        val products = dao.observeProducts(userId).first()
        val customers = dao.observeCustomers(userId).first()
        val suppliers = dao.observeSuppliers(userId).first()
        val invoices = dao.observeInvoices(userId).first()
        val expenses = dao.observeExpenses(userId).first()

        return JSONObject().apply {
            put("app", "AR Billing")
            put("exportedAt", System.currentTimeMillis())
            put("shopName", settings?.shopName ?: "AR Billing")
            put("productsCount", products.size)
            put("customersCount", customers.size)
            put("suppliersCount", suppliers.size)
            put("invoicesCount", invoices.size)
            put("expensesCount", expenses.size)
            put("products", JSONArray().apply {
                products.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id); put("name", p.name); put("brand", p.brand); put("model", p.model)
                        put("category", p.category); put("sku", p.sku); put("barcode", p.barcode)
                        put("purchasePrice", p.purchasePrice); put("sellingPrice", p.sellingPrice)
                        put("gstRate", p.gstRate); put("stockQty", p.stockQty); put("warrantyMonths", p.warrantyMonths)
                    })
                }
            })
            put("customers", JSONArray().apply {
                customers.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id); put("name", c.name); put("phone", c.phone)
                        put("address", c.address); put("totalPurchases", c.totalPurchases)
                        put("totalPaid", c.totalPaid); put("pendingDues", c.pendingDues)
                    })
                }
            })
            put("invoices", JSONArray().apply {
                invoices.forEach { inv ->
                    put(JSONObject().apply {
                        put("id", inv.id); put("invoiceNumber", inv.invoiceNumber)
                        put("customerName", inv.customerName); put("grandTotal", inv.grandTotal)
                        put("paidAmount", inv.paidAmount); put("dueAmount", inv.dueAmount)
                        put("paymentStatus", inv.paymentStatus); put("invoiceDateEpochMs", inv.invoiceDateEpochMs)
                    })
                }
            })
        }.toString(2)
    }

    private suspend fun enqueueAndSync(
        userId: String,
        collectionName: String,
        documentId: String,
        operation: String,
        now: Long
    ) {
        dao.enqueueSyncItem(
            SyncQueueEntity(
                key = "$collectionName:$documentId",
                userId = userId,
                collectionName = collectionName,
                documentId = documentId,
                operation = operation,
                status = "PENDING",
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
        )
        syncEngine.triggerBackgroundSync(userId)
    }
}
