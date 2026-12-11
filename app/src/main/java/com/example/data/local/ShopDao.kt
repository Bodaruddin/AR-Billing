package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ShopDao {

    // --- Shop Settings ---
    @Query("SELECT * FROM shop_settings WHERE userId = :userId LIMIT 1")
    fun observeShopSettings(userId: String): Flow<ShopSettingsEntity?>

    @Query("SELECT * FROM shop_settings WHERE userId = :userId LIMIT 1")
    suspend fun getShopSettings(userId: String): ShopSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShopSettings(settings: ShopSettingsEntity)

    // --- Products ---
    @Query("SELECT * FROM products WHERE userId = :userId ORDER BY updatedAtEpochMs DESC")
    fun observeProducts(userId: String): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE userId = :userId AND id = :productId LIMIT 1")
    suspend fun getProductById(userId: String, productId: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProduct(product: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProducts(products: List<ProductEntity>)

    @Query("DELETE FROM products WHERE userId = :userId AND id = :productId")
    suspend fun deleteProduct(userId: String, productId: String)

    // --- IMEI Units ---
    @Query("SELECT * FROM imei_units WHERE userId = :userId ORDER BY updatedAtEpochMs DESC")
    fun observeImeiUnits(userId: String): Flow<List<ImeiUnitEntity>>

    @Query("SELECT * FROM imei_units WHERE userId = :userId AND id = :unitId LIMIT 1")
    suspend fun getImeiUnitById(userId: String, unitId: String): ImeiUnitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertImeiUnit(unit: ImeiUnitEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertImeiUnits(units: List<ImeiUnitEntity>)

    @Query("DELETE FROM imei_units WHERE userId = :userId AND id = :unitId")
    suspend fun deleteImeiUnit(userId: String, unitId: String)

    // --- Stock Movements ---
    @Query("SELECT * FROM stock_movements WHERE userId = :userId ORDER BY timestampEpochMs DESC")
    fun observeStockMovements(userId: String): Flow<List<StockMovementEntity>>

    @Query("SELECT * FROM stock_movements WHERE userId = :userId AND id = :id LIMIT 1")
    suspend fun getStockMovementById(userId: String, id: String): StockMovementEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStockMovement(movement: StockMovementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStockMovements(movements: List<StockMovementEntity>)

    // --- Customers ---
    @Query("SELECT * FROM customers WHERE userId = :userId ORDER BY updatedAtEpochMs DESC")
    fun observeCustomers(userId: String): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE userId = :userId AND id = :customerId LIMIT 1")
    suspend fun getCustomerById(userId: String, customerId: String): CustomerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomer(customer: CustomerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomers(customers: List<CustomerEntity>)

    @Query("DELETE FROM customers WHERE userId = :userId AND id = :customerId")
    suspend fun deleteCustomer(userId: String, customerId: String)

    // --- Customer Payments ---
    @Query("SELECT * FROM customer_payments WHERE userId = :userId ORDER BY paidAtEpochMs DESC")
    fun observeCustomerPayments(userId: String): Flow<List<CustomerPaymentEntity>>

    @Query("SELECT * FROM customer_payments WHERE userId = :userId AND id = :id LIMIT 1")
    suspend fun getCustomerPaymentById(userId: String, id: String): CustomerPaymentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomerPayment(payment: CustomerPaymentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomerPayments(payments: List<CustomerPaymentEntity>)

    // --- Suppliers ---
    @Query("SELECT * FROM suppliers WHERE userId = :userId ORDER BY updatedAtEpochMs DESC")
    fun observeSuppliers(userId: String): Flow<List<SupplierEntity>>

    @Query("SELECT * FROM suppliers WHERE userId = :userId AND id = :supplierId LIMIT 1")
    suspend fun getSupplierById(userId: String, supplierId: String): SupplierEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSupplier(supplier: SupplierEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSuppliers(suppliers: List<SupplierEntity>)

    @Query("DELETE FROM suppliers WHERE userId = :userId AND id = :supplierId")
    suspend fun deleteSupplier(userId: String, supplierId: String)

    // --- Purchases ---
    @Query("SELECT * FROM purchases WHERE userId = :userId ORDER BY purchaseDateEpochMs DESC")
    fun observePurchases(userId: String): Flow<List<PurchaseEntity>>

    @Query("SELECT * FROM purchases WHERE userId = :userId AND id = :purchaseId LIMIT 1")
    suspend fun getPurchaseById(userId: String, purchaseId: String): PurchaseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPurchase(purchase: PurchaseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPurchases(purchases: List<PurchaseEntity>)

    @Query("DELETE FROM purchases WHERE userId = :userId AND id = :purchaseId")
    suspend fun deletePurchase(userId: String, purchaseId: String)

    @Query("SELECT * FROM imei_units WHERE userId = :userId AND purchaseId = :purchaseId")
    suspend fun getImeiUnitsByPurchaseId(userId: String, purchaseId: String): List<ImeiUnitEntity>

    @Query("DELETE FROM imei_units WHERE userId = :userId AND purchaseId = :purchaseId")
    suspend fun deleteImeiUnitsByPurchaseId(userId: String, purchaseId: String)

    // --- Invoices ---
    @Query("SELECT * FROM invoices WHERE userId = :userId ORDER BY invoiceDateEpochMs DESC")
    fun observeInvoices(userId: String): Flow<List<InvoiceEntity>>

    @Query("SELECT * FROM invoices WHERE userId = :userId AND id = :invoiceId LIMIT 1")
    suspend fun getInvoiceById(userId: String, invoiceId: String): InvoiceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInvoice(invoice: InvoiceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInvoices(invoices: List<InvoiceEntity>)

    @Query("DELETE FROM invoices WHERE userId = :userId AND id = :invoiceId")
    suspend fun deleteInvoice(userId: String, invoiceId: String)

    @Query("SELECT * FROM imei_units WHERE userId = :userId AND invoiceId = :invoiceId")
    suspend fun getImeiUnitsByInvoiceId(userId: String, invoiceId: String): List<ImeiUnitEntity>

    @Query("SELECT * FROM stock_movements WHERE userId = :userId AND referenceId = :referenceId")
    suspend fun getStockMovementsByReference(userId: String, referenceId: String): List<StockMovementEntity>

    @Query("DELETE FROM stock_movements WHERE userId = :userId AND referenceId = :referenceId")
    suspend fun deleteStockMovementsByReference(userId: String, referenceId: String)

    @Query("SELECT * FROM customer_payments WHERE userId = :userId AND invoiceId = :invoiceId")
    suspend fun getCustomerPaymentsByInvoiceId(userId: String, invoiceId: String): List<CustomerPaymentEntity>

    @Query("DELETE FROM customer_payments WHERE userId = :userId AND invoiceId = :invoiceId")
    suspend fun deleteCustomerPaymentsByInvoiceId(userId: String, invoiceId: String)

    // --- Expenses ---
    @Query("SELECT * FROM expenses WHERE userId = :userId ORDER BY expenseDateEpochMs DESC")
    fun observeExpenses(userId: String): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE userId = :userId AND id = :expenseId LIMIT 1")
    suspend fun getExpenseById(userId: String, expenseId: String): ExpenseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpense(expense: ExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpenses(expenses: List<ExpenseEntity>)

    @Query("DELETE FROM expenses WHERE userId = :userId AND id = :expenseId")
    suspend fun deleteExpense(userId: String, expenseId: String)

    // --- Staff Accounts ---
    @Query("SELECT * FROM staff_accounts WHERE userId = :userId ORDER BY name ASC")
    fun observeStaffAccounts(userId: String): Flow<List<StaffAccountEntity>>

    @Query("SELECT * FROM staff_accounts WHERE userId = :userId AND id = :staffId LIMIT 1")
    suspend fun getStaffAccountById(userId: String, staffId: String): StaffAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStaffAccount(staff: StaffAccountEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStaffAccounts(staffList: List<StaffAccountEntity>)

    @Query("DELETE FROM staff_accounts WHERE userId = :userId AND id = :staffId")
    suspend fun deleteStaffAccount(userId: String, staffId: String)

    // --- Sync Queue ---
    @Query("SELECT * FROM sync_queue WHERE userId = :userId ORDER BY createdAtEpochMs ASC")
    fun observeSyncQueue(userId: String): Flow<List<SyncQueueEntity>>

    @Query("SELECT * FROM sync_queue WHERE userId = :userId AND status = 'PENDING' ORDER BY createdAtEpochMs ASC")
    suspend fun getPendingSyncItems(userId: String): List<SyncQueueEntity>

    @Query("SELECT * FROM sync_queue WHERE userId = :userId ORDER BY createdAtEpochMs ASC")
    suspend fun getAllSyncItems(userId: String): List<SyncQueueEntity>

    @Query("SELECT COUNT(*) FROM sync_queue WHERE userId = :userId AND key = :key")
    suspend fun hasQueuedSyncForKey(userId: String, key: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueSyncItem(item: SyncQueueEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueSyncItems(items: List<SyncQueueEntity>)

    @Query("DELETE FROM sync_queue WHERE key = :key")
    suspend fun removeSyncItem(key: String)

    @Query("UPDATE sync_queue SET status = 'PENDING', lastError = NULL, updatedAtEpochMs = :now WHERE userId = :userId AND status = 'FAILED'")
    suspend fun retryFailedSyncItems(userId: String, now: Long)

    // --- Atomic Business Transactions ---

    @Transaction
    suspend fun createInvoiceAtomic(
        invoice: InvoiceEntity,
        items: List<InvoiceLineItem>,
        updatedSettings: ShopSettingsEntity?
    ) {
        val userId = invoice.userId
        val now = invoice.updatedAtEpochMs
        val syncBatch = mutableListOf<SyncQueueEntity>()

        upsertInvoice(invoice)
        syncBatch += SyncQueueEntity(
            key = "invoices:${invoice.id}",
            userId = userId,
            collectionName = "invoices",
            documentId = invoice.id,
            operation = "UPSERT",
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )

        if (updatedSettings != null) {
            upsertShopSettings(updatedSettings)
            syncBatch += SyncQueueEntity(
                key = "shop_settings:${updatedSettings.id}",
                userId = userId,
                collectionName = "shop_settings",
                documentId = updatedSettings.id,
                operation = "UPSERT",
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
        }

        for (item in items) {
            val product = getProductById(userId, item.productId)
            if (product != null) {
                val newQty = (product.stockQty - item.qty).coerceAtLeast(0)
                upsertProduct(product.copy(stockQty = newQty, updatedAtEpochMs = now))
                syncBatch += SyncQueueEntity(
                    key = "products:${product.id}",
                    userId = userId,
                    collectionName = "products",
                    documentId = product.id,
                    operation = "UPSERT",
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )
            }

            for (unitId in item.selectedImeiUnitIds) {
                val unit = getImeiUnitById(userId, unitId)
                if (unit != null) {
                    upsertImeiUnit(
                        unit.copy(
                            status = "SOLD",
                            invoiceId = invoice.id,
                            soldAtEpochMs = now,
                            updatedAtEpochMs = now
                        )
                    )
                    syncBatch += SyncQueueEntity(
                        key = "imei_units:${unit.id}",
                        userId = userId,
                        collectionName = "imei_units",
                        documentId = unit.id,
                        operation = "UPSERT",
                        createdAtEpochMs = now,
                        updatedAtEpochMs = now
                    )
                }
            }

            val mov = StockMovementEntity(
                id = newRecordId("mov"),
                userId = userId,
                productId = item.productId,
                productName = item.productName,
                movementType = "SALE_OUT",
                quantityDelta = -item.qty,
                unitPrice = item.unitPrice,
                referenceId = invoice.id,
                note = "Sold on Invoice ${invoice.invoiceNumber}",
                timestampEpochMs = now
            )
            upsertStockMovement(mov)
            syncBatch += SyncQueueEntity(
                key = "stock_movements:${mov.id}",
                userId = userId,
                collectionName = "stock_movements",
                documentId = mov.id,
                operation = "UPSERT",
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
        }

        if (invoice.customerId.isNotBlank()) {
            val cust = getCustomerById(userId, invoice.customerId)
            if (cust != null) {
                val newPurchases = cust.totalPurchases + invoice.grandTotal
                val newPaid = cust.totalPaid + invoice.paidAmount
                val newDues = (cust.pendingDues + invoice.dueAmount).coerceAtLeast(0.0)
                upsertCustomer(
                    cust.copy(
                        totalPurchases = newPurchases,
                        totalPaid = newPaid,
                        pendingDues = newDues,
                        updatedAtEpochMs = now
                    )
                )
                syncBatch += SyncQueueEntity(
                    key = "customers:${cust.id}",
                    userId = userId,
                    collectionName = "customers",
                    documentId = cust.id,
                    operation = "UPSERT",
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )
            }

            if (invoice.paidAmount > 0.0) {
                val payment = CustomerPaymentEntity(
                    id = newRecordId("pay"),
                    userId = userId,
                    customerId = invoice.customerId,
                    customerName = invoice.customerName,
                    invoiceId = invoice.id,
                    amount = invoice.paidAmount,
                    paymentMethod = invoice.paymentMethod,
                    note = "Payment for Invoice ${invoice.invoiceNumber}",
                    paidAtEpochMs = now
                )
                upsertCustomerPayment(payment)
                syncBatch += SyncQueueEntity(
                    key = "customer_payments:${payment.id}",
                    userId = userId,
                    collectionName = "customer_payments",
                    documentId = payment.id,
                    operation = "UPSERT",
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )
            }
        }

        enqueueSyncItems(syncBatch)
    }

    @Transaction
    suspend fun deleteInvoiceAtomic(userId: String, invoiceId: String) {
        val oldInvoice = getInvoiceById(userId, invoiceId) ?: return
        val now = System.currentTimeMillis()
        val syncBatch = mutableListOf<SyncQueueEntity>()

        revertInvoiceEffects(oldInvoice, now, syncBatch)

        deleteInvoice(userId, invoiceId)
        syncBatch += SyncQueueEntity(
            key = "invoices:$invoiceId",
            userId = userId,
            collectionName = "invoices",
            documentId = invoiceId,
            operation = "DELETE",
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )

        enqueueSyncItems(syncBatch)
    }

    @Transaction
    suspend fun updateInvoiceAtomic(
        updatedInvoice: InvoiceEntity,
        newItems: List<InvoiceLineItem>
    ) {
        val userId = updatedInvoice.userId
        val now = updatedInvoice.updatedAtEpochMs
        val syncBatch = mutableListOf<SyncQueueEntity>()

        val oldInvoice = getInvoiceById(userId, updatedInvoice.id)
        if (oldInvoice != null) {
            revertInvoiceEffects(oldInvoice, now, syncBatch)
        }

        upsertInvoice(updatedInvoice)
        syncBatch += SyncQueueEntity(
            key = "invoices:${updatedInvoice.id}",
            userId = userId,
            collectionName = "invoices",
            documentId = updatedInvoice.id,
            operation = "UPSERT",
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )

        applyInvoiceEffects(updatedInvoice, newItems, now, syncBatch)
        enqueueSyncItems(syncBatch)
    }

    private suspend fun revertInvoiceEffects(
        oldInvoice: InvoiceEntity,
        now: Long,
        syncBatch: MutableList<SyncQueueEntity>
    ) {
        val userId = oldInvoice.userId
        val oldItems = LineItemJsonCodec.decodeInvoiceItems(oldInvoice.itemsJson)
        val restoredUnitIds = mutableSetOf<String>()

        for (item in oldItems) {
            val product = getProductById(userId, item.productId)
            if (product != null) {
                val restoredQty = (product.stockQty + item.qty).coerceAtLeast(0)
                upsertProduct(product.copy(stockQty = restoredQty, updatedAtEpochMs = now))
                syncBatch += SyncQueueEntity(
                    key = "products:${product.id}",
                    userId = userId,
                    collectionName = "products",
                    documentId = product.id,
                    operation = "UPSERT",
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )
            }
            for (unitId in item.selectedImeiUnitIds) {
                if (restoredUnitIds.add(unitId)) {
                    val unit = getImeiUnitById(userId, unitId)
                    if (unit != null) {
                        upsertImeiUnit(
                            unit.copy(
                                status = "IN_STOCK",
                                invoiceId = null,
                                soldAtEpochMs = null,
                                updatedAtEpochMs = now
                            )
                        )
                        syncBatch += SyncQueueEntity(
                            key = "imei_units:${unit.id}",
                            userId = userId,
                            collectionName = "imei_units",
                            documentId = unit.id,
                            operation = "UPSERT",
                            createdAtEpochMs = now,
                            updatedAtEpochMs = now
                        )
                    }
                }
            }
        }

        val linkedUnits = getImeiUnitsByInvoiceId(userId, oldInvoice.id)
        for (unit in linkedUnits) {
            if (restoredUnitIds.add(unit.id)) {
                upsertImeiUnit(
                    unit.copy(
                        status = "IN_STOCK",
                        invoiceId = null,
                        soldAtEpochMs = null,
                        updatedAtEpochMs = now
                    )
                )
                syncBatch += SyncQueueEntity(
                    key = "imei_units:${unit.id}",
                    userId = userId,
                    collectionName = "imei_units",
                    documentId = unit.id,
                    operation = "UPSERT",
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )
            }
        }

        val oldMovements = getStockMovementsByReference(userId, oldInvoice.id)
        if (oldMovements.isNotEmpty()) {
            deleteStockMovementsByReference(userId, oldInvoice.id)
            for (mov in oldMovements) {
                syncBatch += SyncQueueEntity(
                    key = "stock_movements:${mov.id}",
                    userId = userId,
                    collectionName = "stock_movements",
                    documentId = mov.id,
                    operation = "DELETE",
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )
            }
        }

        val oldPayments = getCustomerPaymentsByInvoiceId(userId, oldInvoice.id)
        if (oldPayments.isNotEmpty()) {
            deleteCustomerPaymentsByInvoiceId(userId, oldInvoice.id)
            for (pay in oldPayments) {
                syncBatch += SyncQueueEntity(
                    key = "customer_payments:${pay.id}",
                    userId = userId,
                    collectionName = "customer_payments",
                    documentId = pay.id,
                    operation = "DELETE",
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )
            }
        }

        if (oldInvoice.customerId.isNotBlank()) {
            val cust = getCustomerById(userId, oldInvoice.customerId)
            if (cust != null) {
                upsertCustomer(
                    cust.copy(
                        totalPurchases = (cust.totalPurchases - oldInvoice.grandTotal).coerceAtLeast(0.0),
                        totalPaid = (cust.totalPaid - oldInvoice.paidAmount).coerceAtLeast(0.0),
                        pendingDues = (cust.pendingDues - oldInvoice.dueAmount).coerceAtLeast(0.0),
                        updatedAtEpochMs = now
                    )
                )
                syncBatch += SyncQueueEntity(
                    key = "customers:${cust.id}",
                    userId = userId,
                    collectionName = "customers",
                    documentId = cust.id,
                    operation = "UPSERT",
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )
            }
        }
    }

    private suspend fun applyInvoiceEffects(
        invoice: InvoiceEntity,
        items: List<InvoiceLineItem>,
        now: Long,
        syncBatch: MutableList<SyncQueueEntity>
    ) {
        val userId = invoice.userId
        for (item in items) {
            val product = getProductById(userId, item.productId)
            if (product != null) {
                val newQty = (product.stockQty - item.qty).coerceAtLeast(0)
                upsertProduct(product.copy(stockQty = newQty, updatedAtEpochMs = now))
                syncBatch += SyncQueueEntity(
                    key = "products:${product.id}",
                    userId = userId,
                    collectionName = "products",
                    documentId = product.id,
                    operation = "UPSERT",
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )
            }

            for (unitId in item.selectedImeiUnitIds) {
                val unit = getImeiUnitById(userId, unitId)
                if (unit != null) {
                    upsertImeiUnit(
                        unit.copy(
                            status = "SOLD",
                            invoiceId = invoice.id,
                            soldAtEpochMs = now,
                            updatedAtEpochMs = now
                        )
                    )
                    syncBatch += SyncQueueEntity(
                        key = "imei_units:${unit.id}",
                        userId = userId,
                        collectionName = "imei_units",
                        documentId = unit.id,
                        operation = "UPSERT",
                        createdAtEpochMs = now,
                        updatedAtEpochMs = now
                    )
                }
            }

            val mov = StockMovementEntity(
                id = newRecordId("mov"),
                userId = userId,
                productId = item.productId,
                productName = item.productName,
                movementType = "SALE_OUT",
                quantityDelta = -item.qty,
                unitPrice = item.unitPrice,
                referenceId = invoice.id,
                note = "Sold on Invoice ${invoice.invoiceNumber}",
                timestampEpochMs = invoice.invoiceDateEpochMs
            )
            upsertStockMovement(mov)
            syncBatch += SyncQueueEntity(
                key = "stock_movements:${mov.id}",
                userId = userId,
                collectionName = "stock_movements",
                documentId = mov.id,
                operation = "UPSERT",
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
        }

        if (invoice.customerId.isNotBlank()) {
            val cust = getCustomerById(userId, invoice.customerId)
            if (cust != null) {
                upsertCustomer(
                    cust.copy(
                        totalPurchases = cust.totalPurchases + invoice.grandTotal,
                        totalPaid = cust.totalPaid + invoice.paidAmount,
                        pendingDues = (cust.pendingDues + invoice.dueAmount).coerceAtLeast(0.0),
                        updatedAtEpochMs = now
                    )
                )
                syncBatch += SyncQueueEntity(
                    key = "customers:${cust.id}",
                    userId = userId,
                    collectionName = "customers",
                    documentId = cust.id,
                    operation = "UPSERT",
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )
            }

            if (invoice.paidAmount > 0.0) {
                val payment = CustomerPaymentEntity(
                    id = newRecordId("pay"),
                    userId = userId,
                    customerId = invoice.customerId,
                    customerName = invoice.customerName,
                    invoiceId = invoice.id,
                    amount = invoice.paidAmount,
                    paymentMethod = invoice.paymentMethod,
                    note = "Payment for Invoice ${invoice.invoiceNumber}",
                    paidAtEpochMs = invoice.invoiceDateEpochMs
                )
                upsertCustomerPayment(payment)
                syncBatch += SyncQueueEntity(
                    key = "customer_payments:${payment.id}",
                    userId = userId,
                    collectionName = "customer_payments",
                    documentId = payment.id,
                    operation = "UPSERT",
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )
            }
        }
    }

    @Transaction
    suspend fun recordCustomerPaymentAtomic(payment: CustomerPaymentEntity) {
        val userId = payment.userId
        val now = payment.paidAtEpochMs
        val syncBatch = mutableListOf<SyncQueueEntity>()

        upsertCustomerPayment(payment)
        syncBatch += SyncQueueEntity(
            key = "customer_payments:${payment.id}",
            userId = userId,
            collectionName = "customer_payments",
            documentId = payment.id,
            operation = "UPSERT",
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )

        val cust = getCustomerById(userId, payment.customerId)
        if (cust != null) {
            val newPaid = cust.totalPaid + payment.amount
            val newDues = (cust.pendingDues - payment.amount).coerceAtLeast(0.0)
            upsertCustomer(
                cust.copy(
                    totalPaid = newPaid,
                    pendingDues = newDues,
                    updatedAtEpochMs = now
                )
            )
            syncBatch += SyncQueueEntity(
                key = "customers:${cust.id}",
                userId = userId,
                collectionName = "customers",
                documentId = cust.id,
                operation = "UPSERT",
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
        }

        if (!payment.invoiceId.isNullOrBlank()) {
            val inv = getInvoiceById(userId, payment.invoiceId)
            if (inv != null) {
                val updatedPaid = (inv.paidAmount + payment.amount).coerceAtMost(inv.grandTotal)
                val updatedDue = (inv.grandTotal - updatedPaid).coerceAtLeast(0.0)
                val status = when {
                    updatedDue <= 0.01 -> "PAID"
                    updatedPaid > 0.0 -> "PARTIAL"
                    else -> "DUE"
                }
                upsertInvoice(
                    inv.copy(
                        paidAmount = updatedPaid,
                        dueAmount = updatedDue,
                        paymentStatus = status,
                        updatedAtEpochMs = now
                    )
                )
                syncBatch += SyncQueueEntity(
                    key = "invoices:${inv.id}",
                    userId = userId,
                    collectionName = "invoices",
                    documentId = inv.id,
                    operation = "UPSERT",
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )
            }
        }

        enqueueSyncItems(syncBatch)
    }

    @Transaction
    suspend fun createPurchaseAtomic(
        purchase: PurchaseEntity,
        items: List<PurchaseLineItem>
    ) {
        val userId = purchase.userId
        val now = purchase.updatedAtEpochMs
        val syncBatch = mutableListOf<SyncQueueEntity>()

        upsertPurchase(purchase)
        syncBatch += SyncQueueEntity(
            key = "purchases:${purchase.id}",
            userId = userId,
            collectionName = "purchases",
            documentId = purchase.id,
            operation = "UPSERT",
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )

        applyPurchaseEffects(purchase, items, now, syncBatch)
        enqueueSyncItems(syncBatch)
    }

    @Transaction
    suspend fun updatePurchaseAtomic(
        purchase: PurchaseEntity,
        items: List<PurchaseLineItem>
    ) {
        val userId = purchase.userId
        val now = purchase.updatedAtEpochMs
        val syncBatch = mutableListOf<SyncQueueEntity>()
        val oldPurchase = getPurchaseById(userId, purchase.id)

        if (oldPurchase != null) {
            revertPurchaseEffects(oldPurchase, now, syncBatch)
        }

        upsertPurchase(purchase)
        syncBatch += SyncQueueEntity(
            key = "purchases:${purchase.id}",
            userId = userId,
            collectionName = "purchases",
            documentId = purchase.id,
            operation = "UPSERT",
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )

        applyPurchaseEffects(purchase, items, now, syncBatch)
        enqueueSyncItems(syncBatch)
    }

    @Transaction
    suspend fun deletePurchaseAtomic(
        userId: String,
        purchaseId: String
    ) {
        val oldPurchase = getPurchaseById(userId, purchaseId) ?: return
        val now = System.currentTimeMillis()
        val syncBatch = mutableListOf<SyncQueueEntity>()

        revertPurchaseEffects(oldPurchase, now, syncBatch)
        deletePurchase(userId, purchaseId)
        syncBatch += SyncQueueEntity(
            key = "purchases:$purchaseId",
            userId = userId,
            collectionName = "purchases",
            documentId = purchaseId,
            operation = "DELETE",
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
        enqueueSyncItems(syncBatch)
    }

    private suspend fun revertPurchaseEffects(
        oldPurchase: PurchaseEntity,
        now: Long,
        syncBatch: MutableList<SyncQueueEntity>
    ) {
        val userId = oldPurchase.userId
        val wasReturn = oldPurchase.purchaseType == "RETURN"
        val oldItems = LineItemJsonCodec.decodePurchaseItems(oldPurchase.itemsJson)

        for (item in oldItems) {
            val product = getProductById(userId, item.productId)
            if (product != null) {
                val reverseDelta = if (wasReturn) item.qty else -item.qty
                val restoredQty = (product.stockQty + reverseDelta).coerceAtLeast(0)
                upsertProduct(product.copy(stockQty = restoredQty, updatedAtEpochMs = now))
                syncBatch += SyncQueueEntity(
                    key = "products:${product.id}",
                    userId = userId,
                    collectionName = "products",
                    documentId = product.id,
                    operation = "UPSERT",
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )
            }
        }

        val oldImeis = getImeiUnitsByPurchaseId(userId, oldPurchase.id)
        if (oldImeis.isNotEmpty()) {
            deleteImeiUnitsByPurchaseId(userId, oldPurchase.id)
            for (unit in oldImeis) {
                syncBatch += SyncQueueEntity(
                    key = "imei_units:${unit.id}",
                    userId = userId,
                    collectionName = "imei_units",
                    documentId = unit.id,
                    operation = "DELETE",
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )
            }
        }

        val oldMovements = getStockMovementsByReference(userId, oldPurchase.id)
        if (oldMovements.isNotEmpty()) {
            deleteStockMovementsByReference(userId, oldPurchase.id)
            for (mov in oldMovements) {
                syncBatch += SyncQueueEntity(
                    key = "stock_movements:${mov.id}",
                    userId = userId,
                    collectionName = "stock_movements",
                    documentId = mov.id,
                    operation = "DELETE",
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )
            }
        }

        if (oldPurchase.supplierId.isNotBlank()) {
            val supplier = getSupplierById(userId, oldPurchase.supplierId)
            if (supplier != null) {
                val restoredPurchased = if (wasReturn) {
                    supplier.totalPurchased + oldPurchase.totalAmount
                } else {
                    (supplier.totalPurchased - oldPurchase.totalAmount).coerceAtLeast(0.0)
                }
                val restoredPaid = if (wasReturn) {
                    supplier.totalPaid
                } else {
                    (supplier.totalPaid - oldPurchase.paidAmount).coerceAtLeast(0.0)
                }
                val restoredOutstanding = if (wasReturn) {
                    supplier.outstandingBalance + oldPurchase.totalAmount
                } else {
                    (supplier.outstandingBalance - oldPurchase.dueAmount).coerceAtLeast(0.0)
                }
                upsertSupplier(
                    supplier.copy(
                        totalPurchased = restoredPurchased,
                        totalPaid = restoredPaid,
                        outstandingBalance = restoredOutstanding,
                        updatedAtEpochMs = now
                    )
                )
                syncBatch += SyncQueueEntity(
                    key = "suppliers:${supplier.id}",
                    userId = userId,
                    collectionName = "suppliers",
                    documentId = supplier.id,
                    operation = "UPSERT",
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )
            }
        }
    }

    private suspend fun applyPurchaseEffects(
        purchase: PurchaseEntity,
        items: List<PurchaseLineItem>,
        now: Long,
        syncBatch: MutableList<SyncQueueEntity>
    ) {
        val userId = purchase.userId
        val isReturn = purchase.purchaseType == "RETURN"

        for (item in items) {
            val product = getProductById(userId, item.productId)
            if (product != null) {
                val delta = if (isReturn) -item.qty else item.qty
                val newQty = (product.stockQty + delta).coerceAtLeast(0)
                upsertProduct(
                    product.copy(
                        stockQty = newQty,
                        purchasePrice = if (!isReturn && item.unitCost > 0) item.unitCost else product.purchasePrice,
                        supplierId = purchase.supplierId,
                        supplierName = purchase.supplierName,
                        updatedAtEpochMs = now
                    )
                )
                syncBatch += SyncQueueEntity(
                    key = "products:${product.id}",
                    userId = userId,
                    collectionName = "products",
                    documentId = product.id,
                    operation = "UPSERT",
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )

                if (!isReturn) {
                    for (imei in item.imeiList) {
                        val trimmed = imei.trim()
                        if (trimmed.isNotEmpty()) {
                            val unit = ImeiUnitEntity(
                                id = newRecordId("imei"),
                                userId = userId,
                                productId = product.id,
                                productName = product.name,
                                imei1 = trimmed,
                                status = "IN_STOCK",
                                purchaseId = purchase.id,
                                warrantyMonths = product.warrantyMonths,
                                updatedAtEpochMs = now
                            )
                            upsertImeiUnit(unit)
                            syncBatch += SyncQueueEntity(
                                key = "imei_units:${unit.id}",
                                userId = userId,
                                collectionName = "imei_units",
                                documentId = unit.id,
                                operation = "UPSERT",
                                createdAtEpochMs = now,
                                updatedAtEpochMs = now
                            )
                        }
                    }
                }

                val mov = StockMovementEntity(
                    id = newRecordId("mov"),
                    userId = userId,
                    productId = product.id,
                    productName = product.name,
                    movementType = if (isReturn) "PURCHASE_RETURN" else "STOCK_IN",
                    quantityDelta = delta,
                    unitPrice = item.unitCost,
                    referenceId = purchase.id,
                    note = "${purchase.purchaseType} ${purchase.purchaseNumber} (${purchase.supplierName})",
                    timestampEpochMs = purchase.purchaseDateEpochMs
                )
                upsertStockMovement(mov)
                syncBatch += SyncQueueEntity(
                    key = "stock_movements:${mov.id}",
                    userId = userId,
                    collectionName = "stock_movements",
                    documentId = mov.id,
                    operation = "UPSERT",
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )
            }
        }

        val supplier = getSupplierById(userId, purchase.supplierId)
        if (supplier != null) {
            val updatedTotalPurchased = if (isReturn) {
                (supplier.totalPurchased - purchase.totalAmount).coerceAtLeast(0.0)
            } else {
                supplier.totalPurchased + purchase.totalAmount
            }
            val updatedTotalPaid = if (isReturn) {
                supplier.totalPaid
            } else {
                supplier.totalPaid + purchase.paidAmount
            }
            val updatedOutstanding = if (isReturn) {
                (supplier.outstandingBalance - purchase.totalAmount).coerceAtLeast(0.0)
            } else {
                (supplier.outstandingBalance + purchase.dueAmount).coerceAtLeast(0.0)
            }
            upsertSupplier(
                supplier.copy(
                    totalPurchased = updatedTotalPurchased,
                    totalPaid = updatedTotalPaid,
                    outstandingBalance = updatedOutstanding,
                    updatedAtEpochMs = now
                )
            )
            syncBatch += SyncQueueEntity(
                key = "suppliers:${supplier.id}",
                userId = userId,
                collectionName = "suppliers",
                documentId = supplier.id,
                operation = "UPSERT",
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
        }
    }

    @Query("UPDATE shop_settings SET userId = :toUserId WHERE userId = :fromUserId")
    suspend fun migrateShopSettingsUser(fromUserId: String, toUserId: String)

    @Query("UPDATE products SET userId = :toUserId WHERE userId = :fromUserId")
    suspend fun migrateProductsUser(fromUserId: String, toUserId: String)

    @Query("UPDATE imei_units SET userId = :toUserId WHERE userId = :fromUserId")
    suspend fun migrateImeiUnitsUser(fromUserId: String, toUserId: String)

    @Query("UPDATE stock_movements SET userId = :toUserId WHERE userId = :fromUserId")
    suspend fun migrateStockMovementsUser(fromUserId: String, toUserId: String)

    @Query("UPDATE customers SET userId = :toUserId WHERE userId = :fromUserId")
    suspend fun migrateCustomersUser(fromUserId: String, toUserId: String)

    @Query("UPDATE customer_payments SET userId = :toUserId WHERE userId = :fromUserId")
    suspend fun migrateCustomerPaymentsUser(fromUserId: String, toUserId: String)

    @Query("UPDATE suppliers SET userId = :toUserId WHERE userId = :fromUserId")
    suspend fun migrateSuppliersUser(fromUserId: String, toUserId: String)

    @Query("UPDATE purchases SET userId = :toUserId WHERE userId = :fromUserId")
    suspend fun migratePurchasesUser(fromUserId: String, toUserId: String)

    @Query("UPDATE invoices SET userId = :toUserId WHERE userId = :fromUserId")
    suspend fun migrateInvoicesUser(fromUserId: String, toUserId: String)

    @Query("UPDATE expenses SET userId = :toUserId WHERE userId = :fromUserId")
    suspend fun migrateExpensesUser(fromUserId: String, toUserId: String)

    @Query("UPDATE staff_accounts SET userId = :toUserId WHERE userId = :fromUserId")
    suspend fun migrateStaffAccountsUser(fromUserId: String, toUserId: String)

    @Query("UPDATE sync_queue SET userId = :toUserId, status = 'PENDING', lastError = NULL WHERE userId = :fromUserId")
    suspend fun migrateSyncQueueUser(fromUserId: String, toUserId: String)

    @Transaction
    suspend fun migrateLocalUserData(fromUserId: String, toUserId: String) {
        if (fromUserId == toUserId || fromUserId.isBlank() || toUserId.isBlank()) return
        migrateShopSettingsUser(fromUserId, toUserId)
        migrateProductsUser(fromUserId, toUserId)
        migrateImeiUnitsUser(fromUserId, toUserId)
        migrateStockMovementsUser(fromUserId, toUserId)
        migrateCustomersUser(fromUserId, toUserId)
        migrateCustomerPaymentsUser(fromUserId, toUserId)
        migrateSuppliersUser(fromUserId, toUserId)
        migratePurchasesUser(fromUserId, toUserId)
        migrateInvoicesUser(fromUserId, toUserId)
        migrateExpensesUser(fromUserId, toUserId)
        migrateStaffAccountsUser(fromUserId, toUserId)
        migrateSyncQueueUser(fromUserId, toUserId)
    }
}
