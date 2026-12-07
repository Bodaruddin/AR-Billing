package com.example.data.remote

import android.util.Log
import com.example.data.local.*
import com.example.templates.TemplateConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

enum class SyncVisualStatus {
    ONLINE_SYNCED,
    LOCAL_ONLY,
    OFFLINE,
    SYNCING,
    SYNC_ERROR
}

data class SyncSummaryState(
    val status: SyncVisualStatus = SyncVisualStatus.LOCAL_ONLY,
    val lastSyncedEpochMs: Long? = null,
    val lastErrorMessage: String? = null,
    val backendName: String = "Local"
)

class FirestoreSyncEngine(
    private val db: FirebaseFirestore?,
    private val dao: ShopDao,
    private val networkMonitor: NetworkMonitor,
    private val auth: FirebaseAuth?,
    private val supabaseClient: SupabaseSyncClient? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()

    private val _syncState = MutableStateFlow(
        SyncSummaryState(
            backendName = if (supabaseClient != null && SupabaseConfig.isConfigured) "Supabase" else "Local"
        )
    )
    val syncState: StateFlow<SyncSummaryState> = _syncState.asStateFlow()

    private var activeUserId: String? = null
    private var observeJob: Job? = null

    private val useSupabase: Boolean
        get() = supabaseClient != null && SupabaseConfig.isConfigured

    private fun canUseFirebase(userId: String): Boolean {
        val currentAuthUid = auth?.currentUser?.uid
        return db != null && auth != null && !currentAuthUid.isNullOrBlank() && currentAuthUid == userId
    }

    private fun activeBackendLabel(userId: String): String = when {
        useSupabase -> "Supabase"
        canUseFirebase(userId) -> "Firebase"
        else -> "Local"
    }

    fun startObservingForUser(userId: String) {
        if (userId.isBlank()) return
        activeUserId = userId
        observeJob?.cancel()
        observeJob = scope.launch {
            combine(networkMonitor.isOnline, SupabaseConfig.isConfiguredFlow) { online, _ ->
                online
            }.collect { online ->
                val backend = activeBackendLabel(userId)
                if (!online) {
                    _syncState.value = _syncState.value.copy(
                        status = SyncVisualStatus.OFFLINE,
                        backendName = backend
                    )
                } else if (!useSupabase && !canUseFirebase(userId)) {
                    _syncState.value = _syncState.value.copy(
                        status = SyncVisualStatus.LOCAL_ONLY,
                        backendName = "Local",
                        lastErrorMessage = null
                    )
                } else {
                    // Re-queue any previously failed items automatically when connection returns
                    dao.retryFailedSyncItems(userId, System.currentTimeMillis())
                    syncAll(userId)
                }
            }
        }
    }

    suspend fun testAndConnectSupabase(userId: String, url: String, anonKey: String): Result<String> {
        val supa = supabaseClient
            ?: return Result.failure(IllegalStateException("Supabase client unavailable"))
        val testRes = supa.testConnection(url, anonKey)
        if (testRes.isSuccess) {
            supa.saveConnection(url, anonKey)
            if (userId.isNotBlank() && networkMonitor.isOnline.value) {
                dao.retryFailedSyncItems(userId, System.currentTimeMillis())
                syncAll(userId)
            }
        }
        return testRes
    }

    fun disconnectSupabase(userId: String) {
        supabaseClient?.disconnect()
        if (!canUseFirebase(userId)) {
            _syncState.value = SyncSummaryState(
                status = if (networkMonitor.isOnline.value) SyncVisualStatus.LOCAL_ONLY else SyncVisualStatus.OFFLINE,
                backendName = "Local"
            )
        }
    }

    fun hasSavedSupabaseCredentials(): Boolean = supabaseClient?.hasSavedCredentials() == true

    fun currentSupabaseUrl(): String = supabaseClient?.currentUrl().orEmpty()

    fun triggerBackgroundSync(userId: String) {
        if (userId.isBlank()) return
        val backend = activeBackendLabel(userId)
        if (!networkMonitor.isOnline.value) {
            _syncState.value = _syncState.value.copy(
                status = SyncVisualStatus.OFFLINE,
                backendName = backend
            )
            return
        }
        if (!useSupabase && !canUseFirebase(userId)) {
            _syncState.value = _syncState.value.copy(
                status = SyncVisualStatus.LOCAL_ONLY,
                backendName = "Local",
                lastErrorMessage = null
            )
            return
        }
        scope.launch {
            syncAll(userId)
        }
    }

    suspend fun retryFailedAndSync(userId: String): Result<Unit> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Shop ID missing"))
        dao.retryFailedSyncItems(userId, System.currentTimeMillis())
        return syncAll(userId)
    }

    suspend fun syncAll(userId: String): Result<Unit> = syncMutex.withLock {
        if (userId.isBlank()) return@withLock Result.failure(IllegalStateException("User ID blank"))

        val supa = supabaseClient?.takeIf { SupabaseConfig.isConfigured }
        if (supa != null) {
            return@withLock syncWithSupabase(supa, userId)
        }

        val firestore = db
        val currentAuthUid = auth?.currentUser?.uid
        if (firestore == null || auth == null || currentAuthUid.isNullOrBlank() || currentAuthUid != userId) {
            _syncState.value = _syncState.value.copy(
                status = if (networkMonitor.isOnline.value) SyncVisualStatus.LOCAL_ONLY else SyncVisualStatus.OFFLINE,
                backendName = "Local",
                lastErrorMessage = null
            )
            return@withLock Result.success(Unit)
        }
        if (!networkMonitor.isOnline.value) {
            _syncState.value = _syncState.value.copy(
                status = SyncVisualStatus.OFFLINE,
                backendName = "Firebase"
            )
            return@withLock Result.success(Unit)
        }

        _syncState.value = _syncState.value.copy(
            status = SyncVisualStatus.SYNCING,
            backendName = "Firebase",
            lastErrorMessage = null
        )

        return try {
            val pendingItems = dao.getPendingSyncItems(userId)
            var firstError: String? = null

            for (item in pendingItems) {
                try {
                    if (item.operation == "DELETE") {
                        val path = "users/$userId/${item.collectionName}/${item.documentId}"
                        try {
                            firestore.collection("users").document(userId)
                                .collection(item.collectionName)
                                .document(item.documentId)
                                .delete()
                                .await()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            handleFirestoreError(e, OperationType.DELETE, path)
                            throw e
                        }
                    } else {
                        pushUpsert(firestore, userId, item.collectionName, item.documentId)
                    }
                    dao.removeSyncItem(item.key)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val msg = e.localizedMessage ?: "Sync failed"
                    if (firstError == null) firstError = msg
                    dao.enqueueSyncItem(
                        item.copy(
                            status = "FAILED",
                            retryCount = item.retryCount + 1,
                            lastError = msg,
                            updatedAtEpochMs = System.currentTimeMillis()
                        )
                    )
                }
            }

            // Pull latest cloud state for cross-device sync (without overwriting pending local edits)
            pullCloudCollections(firestore, userId)

            val remaining = dao.getAllSyncItems(userId)
            if (remaining.any { it.status == "FAILED" } || firstError != null) {
                _syncState.value = SyncSummaryState(
                    status = SyncVisualStatus.SYNC_ERROR,
                    lastSyncedEpochMs = _syncState.value.lastSyncedEpochMs,
                    lastErrorMessage = firstError ?: remaining.firstOrNull { it.status == "FAILED" }?.lastError,
                    backendName = "Firebase"
                )
                Result.failure(IllegalStateException(firstError ?: "Some items failed to sync"))
            } else {
                _syncState.value = SyncSummaryState(
                    status = if (networkMonitor.isOnline.value) SyncVisualStatus.ONLINE_SYNCED else SyncVisualStatus.OFFLINE,
                    lastSyncedEpochMs = System.currentTimeMillis(),
                    lastErrorMessage = null,
                    backendName = "Firebase"
                )
                Result.success(Unit)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Sync failed: ${e.message}", e)
            _syncState.value = _syncState.value.copy(
                status = if (networkMonitor.isOnline.value) SyncVisualStatus.SYNC_ERROR else SyncVisualStatus.OFFLINE,
                backendName = "Firebase",
                lastErrorMessage = e.localizedMessage ?: "Sync error"
            )
            Result.failure(e)
        }
    }

    private suspend fun syncWithSupabase(supa: SupabaseSyncClient, userId: String): Result<Unit> {
        if (!networkMonitor.isOnline.value) {
            _syncState.value = _syncState.value.copy(
                status = SyncVisualStatus.OFFLINE,
                backendName = "Supabase"
            )
            return Result.success(Unit)
        }

        _syncState.value = _syncState.value.copy(
            status = SyncVisualStatus.SYNCING,
            backendName = "Supabase",
            lastErrorMessage = null
        )

        return try {
            supa.ensureInitialBackfillQueued(userId)
            val pendingItems = dao.getPendingSyncItems(userId)
            var firstError: String? = null

            for (item in pendingItems) {
                try {
                    if (item.operation == "DELETE") {
                        supa.deleteRecord(userId, item.collectionName, item.documentId)
                    } else {
                        supa.upsertRecord(userId, item.collectionName, item.documentId)
                    }
                    dao.removeSyncItem(item.key)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val msg = e.localizedMessage ?: "Supabase sync failed"
                    if (firstError == null) firstError = msg
                    dao.enqueueSyncItem(
                        item.copy(
                            status = "FAILED",
                            retryCount = item.retryCount + 1,
                            lastError = msg,
                            updatedAtEpochMs = System.currentTimeMillis()
                        )
                    )
                }
            }

            if (firstError == null) {
                supa.pullAll(userId)
            }

            val remaining = dao.getAllSyncItems(userId)
            if (remaining.any { it.status == "FAILED" } || firstError != null) {
                _syncState.value = SyncSummaryState(
                    status = if (networkMonitor.isOnline.value) SyncVisualStatus.SYNC_ERROR else SyncVisualStatus.OFFLINE,
                    lastSyncedEpochMs = _syncState.value.lastSyncedEpochMs,
                    lastErrorMessage = firstError ?: remaining.firstOrNull { it.status == "FAILED" }?.lastError,
                    backendName = "Supabase"
                )
                Result.failure(IllegalStateException(firstError ?: "Some items failed to sync to Supabase"))
            } else {
                supa.markInitialBackfillComplete(userId)
                _syncState.value = SyncSummaryState(
                    status = if (networkMonitor.isOnline.value) SyncVisualStatus.ONLINE_SYNCED else SyncVisualStatus.OFFLINE,
                    lastSyncedEpochMs = System.currentTimeMillis(),
                    lastErrorMessage = null,
                    backendName = "Supabase"
                )
                Result.success(Unit)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Supabase sync failed: ${e.message}", e)
            _syncState.value = _syncState.value.copy(
                status = if (networkMonitor.isOnline.value) SyncVisualStatus.SYNC_ERROR else SyncVisualStatus.OFFLINE,
                backendName = "Supabase",
                lastErrorMessage = e.localizedMessage ?: "Supabase sync error"
            )
            Result.failure(e)
        }
    }

    private suspend fun pushUpsert(firestore: FirebaseFirestore, userId: String, collectionName: String, documentId: String) {
        val docRef = firestore.collection("users").document(userId).collection(collectionName).document(documentId)
        val path = docRef.path
        val existingDoc = try {
            docRef.get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            throw e
        }

        val exists = existingDoc.exists()

        val payload: Map<String, Any>? = when (collectionName) {
            "shop_settings" -> dao.getShopSettings(userId)?.let { s ->
                val base = mutableMapOf<String, Any?>(
                    "shopName" to s.shopName.take(80).ifBlank { "AR Mobile Shop" },
                    "tagline" to s.tagline.take(100),
                    "address" to s.address.take(250),
                    "phone" to s.phone.take(30),
                    "email" to s.email.take(100),
                    "businessType" to s.businessType.take(60),
                    "gstin" to s.gstin.take(20),
                    "upiId" to s.upiId.take(80),
                    "bankDetails" to s.bankDetails.take(200),
                    "invoicePrefix" to s.invoicePrefix.take(12).ifBlank { "AR" },
                    "nextInvoiceNumber" to s.nextInvoiceNumber.coerceAtLeast(1),
                    "currencySymbol" to s.currencySymbol.take(6).ifBlank { "₹" },
                    "defaultPaymentMethod" to s.defaultPaymentMethod.take(30),
                    "gstEnabledByDefault" to s.gstEnabledByDefault,
                    "defaultGstRate" to s.defaultGstRate.coerceIn(0.0, 28.0),
                    "defaultTemplateId" to s.defaultTemplateId.take(40),
                    "gstTemplateId" to s.gstTemplateId.take(40),
                    "nonGstTemplateId" to s.nonGstTemplateId.take(40),
                    "thermalTemplateId" to s.thermalTemplateId.take(40),
                    "templateConfig" to s.toTemplateConfig().toFirestoreMap(),
                    "invoiceFooter" to s.invoiceFooter.take(300),
                    "termsAndConditions" to s.termsAndConditions.take(600),
                    "darkThemeMode" to s.darkThemeMode,
                    "logoUri" to s.logoUri?.take(300),
                    "updatedAtEpochMs" to s.updatedAtEpochMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!exists) {
                    base["userId"] = userId
                    base["createdAt"] = FieldValue.serverTimestamp()
                }
                base.filterValues { it != null }.mapValues { it.value!! }
            }

            "products" -> dao.getProductById(userId, documentId)?.let { p ->
                val base = mutableMapOf<String, Any?>(
                    "name" to p.name.take(120),
                    "brand" to p.brand.take(60),
                    "model" to p.model.take(80),
                    "category" to p.category.take(60).ifBlank { "Smartphones" },
                    "sku" to p.sku.take(60),
                    "barcode" to p.barcode.take(80),
                    "hsnCode" to p.hsnCode.take(20),
                    "purchasePrice" to p.purchasePrice.coerceAtLeast(0.0),
                    "sellingPrice" to p.sellingPrice.coerceAtLeast(0.0),
                    "gstRate" to p.gstRate.coerceIn(0.0, 28.0),
                    "stockQty" to p.stockQty.coerceAtLeast(0),
                    "minStockAlert" to p.minStockAlert.coerceAtLeast(0),
                    "warrantyMonths" to p.warrantyMonths.coerceIn(0, 120),
                    "supplierId" to p.supplierId.take(128),
                    "supplierName" to p.supplierName.take(100),
                    "imageUri" to p.imageUri?.take(300),
                    "updatedAtEpochMs" to p.updatedAtEpochMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!exists) {
                    base["userId"] = userId
                    base["createdAt"] = FieldValue.serverTimestamp()
                }
                base.filterValues { it != null }.mapValues { it.value!! }
            }

            "imei_units" -> dao.getImeiUnitById(userId, documentId)?.let { u ->
                val base = mutableMapOf<String, Any?>(
                    "productId" to u.productId.take(128),
                    "productName" to u.productName.take(120),
                    "imei1" to u.imei1.take(40),
                    "imei2" to u.imei2.take(40),
                    "serialNumber" to u.serialNumber.take(60),
                    "status" to u.status,
                    "invoiceId" to u.invoiceId?.take(128),
                    "purchaseId" to u.purchaseId?.take(128),
                    "warrantyMonths" to u.warrantyMonths.coerceIn(0, 120),
                    "soldAtEpochMs" to u.soldAtEpochMs,
                    "updatedAtEpochMs" to u.updatedAtEpochMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!exists) {
                    base["userId"] = userId
                    base["createdAt"] = FieldValue.serverTimestamp()
                }
                base.filterValues { it != null }.mapValues { it.value!! }
            }

            "stock_movements" -> dao.getStockMovementById(userId, documentId)?.let { m ->
                if (exists) {
                    mapOf("note" to m.note.take(250), "updatedAt" to FieldValue.serverTimestamp())
                } else {
                    mapOf(
                        "userId" to userId,
                        "productId" to m.productId.take(128),
                        "productName" to m.productName.take(120),
                        "movementType" to m.movementType,
                        "quantityDelta" to m.quantityDelta,
                        "unitPrice" to m.unitPrice.coerceAtLeast(0.0),
                        "referenceId" to m.referenceId.take(128),
                        "note" to m.note.take(250),
                        "timestampEpochMs" to m.timestampEpochMs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                }
            }

            "customers" -> dao.getCustomerById(userId, documentId)?.let { c ->
                val base = mutableMapOf<String, Any?>(
                    "name" to c.name.take(100),
                    "phone" to c.phone.take(30),
                    "address" to c.address.take(250),
                    "gstin" to c.gstin.take(20),
                    "totalPurchases" to c.totalPurchases.coerceAtLeast(0.0),
                    "totalPaid" to c.totalPaid.coerceAtLeast(0.0),
                    "pendingDues" to c.pendingDues.coerceAtLeast(0.0),
                    "updatedAtEpochMs" to c.updatedAtEpochMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!exists) {
                    base["userId"] = userId
                    base["createdAt"] = FieldValue.serverTimestamp()
                }
                base.filterValues { it != null }.mapValues { it.value!! }
            }

            "customer_payments" -> dao.getCustomerPaymentById(userId, documentId)?.let { p ->
                if (exists) {
                    mapOf("note" to p.note.take(250), "updatedAt" to FieldValue.serverTimestamp())
                } else {
                    val base = mutableMapOf<String, Any?>(
                        "userId" to userId,
                        "customerId" to p.customerId.take(128),
                        "customerName" to p.customerName.take(100),
                        "invoiceId" to p.invoiceId?.take(128),
                        "amount" to p.amount.coerceAtLeast(0.01),
                        "paymentMethod" to p.paymentMethod.take(30),
                        "note" to p.note.take(250),
                        "paidAtEpochMs" to p.paidAtEpochMs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    base.filterValues { it != null }.mapValues { it.value!! }
                }
            }

            "suppliers" -> dao.getSupplierById(userId, documentId)?.let { s ->
                val base = mutableMapOf<String, Any?>(
                    "name" to s.name.take(100),
                    "phone" to s.phone.take(30),
                    "address" to s.address.take(250),
                    "gstin" to s.gstin.take(20),
                    "totalPurchased" to s.totalPurchased.coerceAtLeast(0.0),
                    "totalPaid" to s.totalPaid.coerceAtLeast(0.0),
                    "outstandingBalance" to s.outstandingBalance.coerceAtLeast(0.0),
                    "updatedAtEpochMs" to s.updatedAtEpochMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!exists) {
                    base["userId"] = userId
                    base["createdAt"] = FieldValue.serverTimestamp()
                }
                base.filterValues { it != null }.mapValues { it.value!! }
            }

            "purchases" -> dao.getPurchaseById(userId, documentId)?.let { p ->
                if (exists) {
                    mapOf(
                        "paidAmount" to p.paidAmount.coerceAtLeast(0.0),
                        "dueAmount" to p.dueAmount.coerceAtLeast(0.0),
                        "paymentMethod" to p.paymentMethod.take(30),
                        "note" to p.note.take(300),
                        "updatedAtEpochMs" to p.updatedAtEpochMs,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                } else {
                    val itemsList = LineItemJsonCodec.decodePurchaseItems(p.itemsJson).take(50).map { it ->
                        mapOf(
                            "productId" to it.productId,
                            "productName" to it.productName,
                            "qty" to it.qty,
                            "unitCost" to it.unitCost,
                            "lineTotal" to it.lineTotal,
                            "imeiList" to it.imeiList
                        )
                    }
                    mapOf(
                        "userId" to userId,
                        "purchaseNumber" to p.purchaseNumber.take(40),
                        "supplierId" to p.supplierId.take(128),
                        "supplierName" to p.supplierName.take(100),
                        "totalAmount" to p.totalAmount.coerceAtLeast(0.0),
                        "paidAmount" to p.paidAmount.coerceAtLeast(0.0),
                        "dueAmount" to p.dueAmount.coerceAtLeast(0.0),
                        "paymentMethod" to p.paymentMethod.take(30),
                        "purchaseType" to p.purchaseType,
                        "note" to p.note.take(300),
                        "items" to itemsList,
                        "purchaseDateEpochMs" to p.purchaseDateEpochMs,
                        "updatedAtEpochMs" to p.updatedAtEpochMs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                }
            }

            "invoices" -> dao.getInvoiceById(userId, documentId)?.let { inv ->
                if (exists) {
                    mapOf(
                        "paidAmount" to inv.paidAmount.coerceAtLeast(0.0),
                        "dueAmount" to inv.dueAmount.coerceAtLeast(0.0),
                        "paymentStatus" to inv.paymentStatus,
                        "paymentMethod" to inv.paymentMethod.take(30),
                        "templateId" to inv.templateId.take(40),
                        "notes" to inv.notes.take(400),
                        "terms" to inv.terms.take(600),
                        "updatedAtEpochMs" to inv.updatedAtEpochMs,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                } else {
                    val itemsList = LineItemJsonCodec.decodeInvoiceItems(inv.itemsJson).take(50).map { item ->
                        mapOf(
                            "productId" to item.productId,
                            "productName" to item.productName,
                            "brand" to item.brand,
                            "model" to item.model,
                            "sku" to item.sku,
                            "hsnCode" to item.hsnCode,
                            "qty" to item.qty,
                            "unitPrice" to item.unitPrice,
                            "purchasePrice" to item.purchasePrice,
                            "discountAmount" to item.discountAmount,
                            "discountPercent" to item.discountPercent,
                            "gstRate" to item.gstRate,
                            "gstAmount" to item.gstAmount,
                            "lineTotal" to item.lineTotal,
                            "warrantyMonths" to item.warrantyMonths,
                            "imeiNumbers" to item.imeiNumbers,
                            "serialNumber" to item.serialNumber
                        )
                    }
                    mapOf(
                        "userId" to userId,
                        "invoiceNumber" to inv.invoiceNumber.take(40),
                        "customerId" to inv.customerId.take(128),
                        "customerName" to inv.customerName.take(100),
                        "customerPhone" to inv.customerPhone.take(30),
                        "customerAddress" to inv.customerAddress.take(250),
                        "customerGstin" to inv.customerGstin.take(20),
                        "gstBill" to inv.gstBill,
                        "subtotal" to inv.subtotal.coerceAtLeast(0.0),
                        "itemDiscountTotal" to inv.itemDiscountTotal.coerceAtLeast(0.0),
                        "billDiscountAmount" to inv.billDiscountAmount.coerceAtLeast(0.0),
                        "billDiscountPercent" to inv.billDiscountPercent.coerceIn(0.0, 100.0),
                        "gstTotal" to inv.gstTotal.coerceAtLeast(0.0),
                        "grandTotal" to inv.grandTotal.coerceAtLeast(0.0),
                        "paidAmount" to inv.paidAmount.coerceAtLeast(0.0),
                        "dueAmount" to inv.dueAmount.coerceAtLeast(0.0),
                        "paymentStatus" to inv.paymentStatus,
                        "paymentMethod" to inv.paymentMethod.take(30),
                        "templateId" to inv.templateId.take(40),
                        "notes" to inv.notes.take(400),
                        "terms" to inv.terms.take(600),
                        "items" to itemsList,
                        "invoiceDateEpochMs" to inv.invoiceDateEpochMs,
                        "updatedAtEpochMs" to inv.updatedAtEpochMs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                }
            }

            "expenses" -> dao.getExpenseById(userId, documentId)?.let { e ->
                val base = mutableMapOf<String, Any?>(
                    "title" to e.title.take(120),
                    "category" to e.category.take(60),
                    "amount" to e.amount.coerceAtLeast(0.01),
                    "paymentMethod" to e.paymentMethod.take(30),
                    "note" to e.note.take(300),
                    "expenseDateEpochMs" to e.expenseDateEpochMs,
                    "updatedAtEpochMs" to e.updatedAtEpochMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!exists) {
                    base["userId"] = userId
                    base["createdAt"] = FieldValue.serverTimestamp()
                }
                base.filterValues { it != null }.mapValues { it.value!! }
            }

            "staff_accounts" -> dao.getStaffAccountById(userId, documentId)?.let { st ->
                val base = mutableMapOf<String, Any?>(
                    "name" to st.name.take(80),
                    "role" to st.role,
                    "pinHash" to st.pinHash.take(128).ifBlank { "0000" },
                    "active" to st.active,
                    "canCreateBill" to st.canCreateBill,
                    "canManageInventory" to st.canManageInventory,
                    "canManageCustomers" to st.canManageCustomers,
                    "canViewReports" to st.canViewReports,
                    "canManageSettings" to st.canManageSettings,
                    "updatedAtEpochMs" to st.updatedAtEpochMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!exists) {
                    base["userId"] = userId
                    base["createdAt"] = FieldValue.serverTimestamp()
                }
                base.filterValues { it != null }.mapValues { it.value!! }
            }

            else -> null
        }

        if (payload == null) return

        try {
            if (exists) {
                docRef.update(payload).await()
            } else {
                docRef.set(payload).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (exists) OperationType.UPDATE else OperationType.CREATE, path)
            throw e
        }
    }

    @Suppress("UNCHECKED_CAST")
    private suspend fun pullCloudCollections(firestore: FirebaseFirestore, userId: String) {
        val userRef = firestore.collection("users").document(userId)

        suspend fun fetchCollection(name: String): List<DocumentSnapshot> {
            val path = "users/$userId/$name"
            return try {
                userRef.collection(name).get().await().documents
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.LIST, path)
                emptyList()
            }
        }

        // Settings
        fetchCollection("shop_settings").forEach { doc ->
            if (dao.hasQueuedSyncForKey(userId, "shop_settings:${doc.id}") == 0) {
                val data = doc.data ?: return@forEach
                val remoteTs = (data["updatedAtEpochMs"] as? Number)?.toLong() ?: 0L
                val local = dao.getShopSettings(userId)
                if (local == null || remoteTs > local.updatedAtEpochMs) {
                    val tc = TemplateConfig.fromFirestoreMap(data["templateConfig"] as? Map<String, Any?>)
                    dao.upsertShopSettings(
                        ShopSettingsEntity(
                            id = doc.id,
                            userId = userId,
                            shopName = (data["shopName"] as? String) ?: "AR Mobile Shop",
                            tagline = (data["tagline"] as? String) ?: "Smart Billing • Smart Business",
                            address = (data["address"] as? String) ?: "",
                            phone = (data["phone"] as? String) ?: "",
                            email = (data["email"] as? String) ?: "",
                            businessType = (data["businessType"] as? String) ?: "Mobile & Electronics Retail",
                            gstin = (data["gstin"] as? String) ?: "",
                            upiId = (data["upiId"] as? String) ?: "",
                            bankDetails = (data["bankDetails"] as? String) ?: "",
                            invoicePrefix = (data["invoicePrefix"] as? String) ?: "AR",
                            nextInvoiceNumber = (data["nextInvoiceNumber"] as? Number)?.toInt() ?: 1001,
                            currencySymbol = (data["currencySymbol"] as? String) ?: "₹",
                            defaultPaymentMethod = (data["defaultPaymentMethod"] as? String) ?: "Cash",
                            gstEnabledByDefault = (data["gstEnabledByDefault"] as? Boolean) ?: true,
                            defaultGstRate = (data["defaultGstRate"] as? Number)?.toDouble() ?: 18.0,
                            defaultTemplateId = (data["defaultTemplateId"] as? String) ?: "classic_professional",
                            gstTemplateId = (data["gstTemplateId"] as? String) ?: "gst_professional",
                            nonGstTemplateId = (data["nonGstTemplateId"] as? String) ?: "modern_minimal",
                            thermalTemplateId = (data["thermalTemplateId"] as? String) ?: "compact_thermal",
                            paperFormat = tc.paperFormat,
                            logoPlacement = tc.logoPlacement,
                            accentColorHex = tc.accentColorHex,
                            fontKey = tc.fontKey,
                            showGstin = tc.showGstin,
                            showPhone = tc.showPhone,
                            showAddress = tc.showAddress,
                            showImei = tc.showImei,
                            showHsn = tc.showHsn,
                            showWarranty = tc.showWarranty,
                            showDiscount = tc.showDiscount,
                            showPaymentDetails = tc.showPaymentDetails,
                            showQrCode = tc.showQrCode,
                            showSignature = tc.showSignature,
                            showStamp = tc.showStamp,
                            showTerms = tc.showTerms,
                            showFooter = tc.showFooter,
                            invoiceFooter = (data["invoiceFooter"] as? String) ?: "",
                            termsAndConditions = (data["termsAndConditions"] as? String) ?: "",
                            darkThemeMode = (data["darkThemeMode"] as? String) ?: "SYSTEM",
                            logoUri = data["logoUri"] as? String,
                            updatedAtEpochMs = remoteTs
                        )
                    )
                }
            }
        }

        // Products
        fetchCollection("products").forEach { doc ->
            if (dao.hasQueuedSyncForKey(userId, "products:${doc.id}") == 0) {
                val data = doc.data ?: return@forEach
                val remoteTs = (data["updatedAtEpochMs"] as? Number)?.toLong() ?: 0L
                val local = dao.getProductById(userId, doc.id)
                if (local == null || remoteTs > local.updatedAtEpochMs) {
                    dao.upsertProduct(
                        ProductEntity(
                            id = doc.id,
                            userId = userId,
                            name = (data["name"] as? String) ?: "",
                            brand = (data["brand"] as? String) ?: "",
                            model = (data["model"] as? String) ?: "",
                            category = (data["category"] as? String) ?: "Smartphones",
                            sku = (data["sku"] as? String) ?: "",
                            barcode = (data["barcode"] as? String) ?: "",
                            hsnCode = (data["hsnCode"] as? String) ?: "8517",
                            purchasePrice = (data["purchasePrice"] as? Number)?.toDouble() ?: 0.0,
                            sellingPrice = (data["sellingPrice"] as? Number)?.toDouble() ?: 0.0,
                            gstRate = (data["gstRate"] as? Number)?.toDouble() ?: 18.0,
                            stockQty = (data["stockQty"] as? Number)?.toInt() ?: 0,
                            minStockAlert = (data["minStockAlert"] as? Number)?.toInt() ?: 5,
                            warrantyMonths = (data["warrantyMonths"] as? Number)?.toInt() ?: 12,
                            supplierId = (data["supplierId"] as? String) ?: "",
                            supplierName = (data["supplierName"] as? String) ?: "",
                            imageUri = data["imageUri"] as? String,
                            updatedAtEpochMs = remoteTs
                        )
                    )
                }
            }
        }

        // IMEI Units
        fetchCollection("imei_units").forEach { doc ->
            if (dao.hasQueuedSyncForKey(userId, "imei_units:${doc.id}") == 0) {
                val data = doc.data ?: return@forEach
                val remoteTs = (data["updatedAtEpochMs"] as? Number)?.toLong() ?: 0L
                val local = dao.getImeiUnitById(userId, doc.id)
                if (local == null || remoteTs > local.updatedAtEpochMs) {
                    dao.upsertImeiUnit(
                        ImeiUnitEntity(
                            id = doc.id,
                            userId = userId,
                            productId = (data["productId"] as? String) ?: "",
                            productName = (data["productName"] as? String) ?: "",
                            imei1 = (data["imei1"] as? String) ?: "",
                            imei2 = (data["imei2"] as? String) ?: "",
                            serialNumber = (data["serialNumber"] as? String) ?: "",
                            status = (data["status"] as? String) ?: "IN_STOCK",
                            invoiceId = data["invoiceId"] as? String,
                            purchaseId = data["purchaseId"] as? String,
                            warrantyMonths = (data["warrantyMonths"] as? Number)?.toInt() ?: 12,
                            soldAtEpochMs = (data["soldAtEpochMs"] as? Number)?.toLong(),
                            updatedAtEpochMs = remoteTs
                        )
                    )
                }
            }
        }

        // Customers
        fetchCollection("customers").forEach { doc ->
            if (dao.hasQueuedSyncForKey(userId, "customers:${doc.id}") == 0) {
                val data = doc.data ?: return@forEach
                val remoteTs = (data["updatedAtEpochMs"] as? Number)?.toLong() ?: 0L
                val local = dao.getCustomerById(userId, doc.id)
                if (local == null || remoteTs > local.updatedAtEpochMs) {
                    dao.upsertCustomer(
                        CustomerEntity(
                            id = doc.id,
                            userId = userId,
                            name = (data["name"] as? String) ?: "",
                            phone = (data["phone"] as? String) ?: "",
                            address = (data["address"] as? String) ?: "",
                            gstin = (data["gstin"] as? String) ?: "",
                            totalPurchases = (data["totalPurchases"] as? Number)?.toDouble() ?: 0.0,
                            totalPaid = (data["totalPaid"] as? Number)?.toDouble() ?: 0.0,
                            pendingDues = (data["pendingDues"] as? Number)?.toDouble() ?: 0.0,
                            updatedAtEpochMs = remoteTs
                        )
                    )
                }
            }
        }

        // Suppliers
        fetchCollection("suppliers").forEach { doc ->
            if (dao.hasQueuedSyncForKey(userId, "suppliers:${doc.id}") == 0) {
                val data = doc.data ?: return@forEach
                val remoteTs = (data["updatedAtEpochMs"] as? Number)?.toLong() ?: 0L
                val local = dao.getSupplierById(userId, doc.id)
                if (local == null || remoteTs > local.updatedAtEpochMs) {
                    dao.upsertSupplier(
                        SupplierEntity(
                            id = doc.id,
                            userId = userId,
                            name = (data["name"] as? String) ?: "",
                            phone = (data["phone"] as? String) ?: "",
                            address = (data["address"] as? String) ?: "",
                            gstin = (data["gstin"] as? String) ?: "",
                            totalPurchased = (data["totalPurchased"] as? Number)?.toDouble() ?: 0.0,
                            totalPaid = (data["totalPaid"] as? Number)?.toDouble() ?: 0.0,
                            outstandingBalance = (data["outstandingBalance"] as? Number)?.toDouble() ?: 0.0,
                            updatedAtEpochMs = remoteTs
                        )
                    )
                }
            }
        }

        // Invoices
        fetchCollection("invoices").forEach { doc ->
            if (dao.hasQueuedSyncForKey(userId, "invoices:${doc.id}") == 0) {
                val data = doc.data ?: return@forEach
                val remoteTs = (data["updatedAtEpochMs"] as? Number)?.toLong() ?: 0L
                val local = dao.getInvoiceById(userId, doc.id)
                if (local == null || remoteTs > local.updatedAtEpochMs) {
                    val rawItems = (data["items"] as? List<Map<String, Any?>>).orEmpty()
                    val decodedItems = rawItems.map { m ->
                        InvoiceLineItem(
                            productId = (m["productId"] as? String) ?: "",
                            productName = (m["productName"] as? String) ?: "",
                            brand = (m["brand"] as? String) ?: "",
                            model = (m["model"] as? String) ?: "",
                            sku = (m["sku"] as? String) ?: "",
                            hsnCode = (m["hsnCode"] as? String) ?: "",
                            qty = (m["qty"] as? Number)?.toInt() ?: 1,
                            unitPrice = (m["unitPrice"] as? Number)?.toDouble() ?: 0.0,
                            purchasePrice = (m["purchasePrice"] as? Number)?.toDouble() ?: 0.0,
                            discountAmount = (m["discountAmount"] as? Number)?.toDouble() ?: 0.0,
                            discountPercent = (m["discountPercent"] as? Number)?.toDouble() ?: 0.0,
                            gstRate = (m["gstRate"] as? Number)?.toDouble() ?: 18.0,
                            gstAmount = (m["gstAmount"] as? Number)?.toDouble() ?: 0.0,
                            lineTotal = (m["lineTotal"] as? Number)?.toDouble() ?: 0.0,
                            warrantyMonths = (m["warrantyMonths"] as? Number)?.toInt() ?: 12,
                            imeiNumbers = (m["imeiNumbers"] as? List<String>).orEmpty(),
                            serialNumber = (m["serialNumber"] as? String) ?: ""
                        )
                    }
                    dao.upsertInvoice(
                        InvoiceEntity(
                            id = doc.id,
                            userId = userId,
                            invoiceNumber = (data["invoiceNumber"] as? String) ?: "",
                            customerId = (data["customerId"] as? String) ?: "",
                            customerName = (data["customerName"] as? String) ?: "Walk-in Customer",
                            customerPhone = (data["customerPhone"] as? String) ?: "",
                            customerAddress = (data["customerAddress"] as? String) ?: "",
                            customerGstin = (data["customerGstin"] as? String) ?: "",
                            gstBill = (data["gstBill"] as? Boolean) ?: true,
                            subtotal = (data["subtotal"] as? Number)?.toDouble() ?: 0.0,
                            itemDiscountTotal = (data["itemDiscountTotal"] as? Number)?.toDouble() ?: 0.0,
                            billDiscountAmount = (data["billDiscountAmount"] as? Number)?.toDouble() ?: 0.0,
                            billDiscountPercent = (data["billDiscountPercent"] as? Number)?.toDouble() ?: 0.0,
                            gstTotal = (data["gstTotal"] as? Number)?.toDouble() ?: 0.0,
                            grandTotal = (data["grandTotal"] as? Number)?.toDouble() ?: 0.0,
                            paidAmount = (data["paidAmount"] as? Number)?.toDouble() ?: 0.0,
                            dueAmount = (data["dueAmount"] as? Number)?.toDouble() ?: 0.0,
                            paymentStatus = (data["paymentStatus"] as? String) ?: "PAID",
                            paymentMethod = (data["paymentMethod"] as? String) ?: "Cash",
                            templateId = (data["templateId"] as? String) ?: "classic_professional",
                            notes = (data["notes"] as? String) ?: "",
                            terms = (data["terms"] as? String) ?: "",
                            itemsJson = LineItemJsonCodec.encodeInvoiceItems(decodedItems),
                            invoiceDateEpochMs = (data["invoiceDateEpochMs"] as? Number)?.toLong() ?: remoteTs,
                            updatedAtEpochMs = remoteTs
                        )
                    )
                }
            }
        }

        // Expenses
        fetchCollection("expenses").forEach { doc ->
            if (dao.hasQueuedSyncForKey(userId, "expenses:${doc.id}") == 0) {
                val data = doc.data ?: return@forEach
                val remoteTs = (data["updatedAtEpochMs"] as? Number)?.toLong() ?: 0L
                val local = dao.getExpenseById(userId, doc.id)
                if (local == null || remoteTs > local.updatedAtEpochMs) {
                    dao.upsertExpense(
                        ExpenseEntity(
                            id = doc.id,
                            userId = userId,
                            title = (data["title"] as? String) ?: "",
                            category = (data["category"] as? String) ?: "Other",
                            amount = (data["amount"] as? Number)?.toDouble() ?: 0.0,
                            paymentMethod = (data["paymentMethod"] as? String) ?: "Cash",
                            note = (data["note"] as? String) ?: "",
                            expenseDateEpochMs = (data["expenseDateEpochMs"] as? Number)?.toLong() ?: remoteTs,
                            updatedAtEpochMs = remoteTs
                        )
                    )
                }
            }
        }

        // Staff Accounts
        fetchCollection("staff_accounts").forEach { doc ->
            if (dao.hasQueuedSyncForKey(userId, "staff_accounts:${doc.id}") == 0) {
                val data = doc.data ?: return@forEach
                val remoteTs = (data["updatedAtEpochMs"] as? Number)?.toLong() ?: 0L
                val local = dao.getStaffAccountById(userId, doc.id)
                if (local == null || remoteTs > local.updatedAtEpochMs) {
                    dao.upsertStaffAccount(
                        StaffAccountEntity(
                            id = doc.id,
                            userId = userId,
                            name = (data["name"] as? String) ?: "Staff",
                            role = (data["role"] as? String) ?: "CASHIER",
                            pinHash = (data["pinHash"] as? String) ?: "",
                            active = (data["active"] as? Boolean) ?: true,
                            canCreateBill = (data["canCreateBill"] as? Boolean) ?: true,
                            canManageInventory = (data["canManageInventory"] as? Boolean) ?: false,
                            canManageCustomers = (data["canManageCustomers"] as? Boolean) ?: true,
                            canViewReports = (data["canViewReports"] as? Boolean) ?: false,
                            canManageSettings = (data["canManageSettings"] as? Boolean) ?: false,
                            updatedAtEpochMs = remoteTs
                        )
                    )
                }
            }
        }
    }

    private companion object {
        const val TAG = "FirestoreSyncEngine"
    }
}
