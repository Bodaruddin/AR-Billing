package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.templates.TemplateConfig
import java.util.UUID

fun newRecordId(prefix: String = "rec"): String {
    return "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(20)}"
}

@Entity(tableName = "shop_settings")
data class ShopSettingsEntity(
    @PrimaryKey val id: String = "default",
    val userId: String = "",
    val shopName: String = "AR Mobile Shop",
    val tagline: String = "Smart Billing • Smart Business",
    val address: String = "MG Road, Bengaluru, Karnataka 560001",
    val phone: String = "9876543210",
    val email: String = "",
    val businessType: String = "Mobile & Electronics Retail",
    val gstin: String = "",
    val upiId: String = "",
    val bankDetails: String = "",
    val invoicePrefix: String = "AR",
    val nextInvoiceNumber: Int = 1001,
    val currencySymbol: String = "₹",
    val defaultPaymentMethod: String = "Cash",
    val gstEnabledByDefault: Boolean = true,
    val defaultGstRate: Double = 18.0,
    val defaultTemplateId: String = "classic_professional",
    val gstTemplateId: String = "gst_professional",
    val nonGstTemplateId: String = "modern_minimal",
    val thermalTemplateId: String = "compact_thermal",
    val paperFormat: String = "A4",
    val logoPlacement: String = "LEFT",
    val accentColorHex: String = "#1565C0",
    val fontKey: String = "SANS",
    val showGstin: Boolean = true,
    val showPhone: Boolean = true,
    val showAddress: Boolean = true,
    val showImei: Boolean = true,
    val showHsn: Boolean = true,
    val showWarranty: Boolean = true,
    val showDiscount: Boolean = true,
    val showPaymentDetails: Boolean = true,
    val showQrCode: Boolean = true,
    val showSignature: Boolean = true,
    val showStamp: Boolean = true,
    val showTerms: Boolean = true,
    val showFooter: Boolean = true,
    val invoiceFooter: String = "Thank you for shopping with us!",
    val termsAndConditions: String = "1. Goods once sold will not be taken back.\n2. Brand warranty applies as per manufacturer policy.\n3. Subject to local jurisdiction.",
    val darkThemeMode: String = "SYSTEM",
    val logoUri: String? = null,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    fun toTemplateConfig(): TemplateConfig = TemplateConfig(
        paperFormat = paperFormat,
        logoPlacement = logoPlacement,
        accentColorHex = accentColorHex,
        fontKey = fontKey,
        showGstin = showGstin,
        showPhone = showPhone,
        showAddress = showAddress,
        showImei = showImei,
        showHsn = showHsn,
        showWarranty = showWarranty,
        showDiscount = showDiscount,
        showPaymentDetails = showPaymentDetails,
        showQrCode = showQrCode,
        showSignature = showSignature,
        showStamp = showStamp,
        showTerms = showTerms,
        showFooter = showFooter
    )
}

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey val id: String = newRecordId("prod"),
    val userId: String = "",
    val name: String = "",
    val brand: String = "",
    val model: String = "",
    val category: String = "Smartphones",
    val sku: String = "",
    val barcode: String = "",
    val hsnCode: String = "8517",
    val purchasePrice: Double = 0.0,
    val sellingPrice: Double = 0.0,
    val gstRate: Double = 18.0,
    val stockQty: Int = 0,
    val minStockAlert: Int = 5,
    val warrantyMonths: Int = 12,
    val supplierId: String = "",
    val supplierName: String = "",
    val imageUri: String? = null,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "imei_units")
data class ImeiUnitEntity(
    @PrimaryKey val id: String = newRecordId("imei"),
    val userId: String = "",
    val productId: String = "",
    val productName: String = "",
    val imei1: String = "",
    val imei2: String = "",
    val serialNumber: String = "",
    val status: String = "IN_STOCK",
    val invoiceId: String? = null,
    val purchaseId: String? = null,
    val warrantyMonths: Int = 12,
    val soldAtEpochMs: Long? = null,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "stock_movements")
data class StockMovementEntity(
    @PrimaryKey val id: String = newRecordId("mov"),
    val userId: String = "",
    val productId: String = "",
    val productName: String = "",
    val movementType: String = "STOCK_IN",
    val quantityDelta: Int = 0,
    val unitPrice: Double = 0.0,
    val referenceId: String = "",
    val note: String = "",
    val timestampEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey val id: String = newRecordId("cust"),
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val gstin: String = "",
    val totalPurchases: Double = 0.0,
    val totalPaid: Double = 0.0,
    val pendingDues: Double = 0.0,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "customer_payments")
data class CustomerPaymentEntity(
    @PrimaryKey val id: String = newRecordId("pay"),
    val userId: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val invoiceId: String? = null,
    val amount: Double = 0.0,
    val paymentMethod: String = "Cash",
    val note: String = "",
    val paidAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "suppliers")
data class SupplierEntity(
    @PrimaryKey val id: String = newRecordId("sup"),
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val gstin: String = "",
    val totalPurchased: Double = 0.0,
    val totalPaid: Double = 0.0,
    val outstandingBalance: Double = 0.0,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "purchases")
data class PurchaseEntity(
    @PrimaryKey val id: String = newRecordId("pur"),
    val userId: String = "",
    val purchaseNumber: String = "",
    val supplierId: String = "",
    val supplierName: String = "",
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val dueAmount: Double = 0.0,
    val paymentMethod: String = "Bank Transfer",
    val purchaseType: String = "PURCHASE",
    val note: String = "",
    val itemsJson: String = "[]",
    val purchaseDateEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

data class PurchaseLineItem(
    val productId: String = "",
    val productName: String = "",
    val qty: Int = 1,
    val unitCost: Double = 0.0,
    val lineTotal: Double = 0.0,
    val imeiList: List<String> = emptyList()
)

@Entity(tableName = "invoices")
data class InvoiceEntity(
    @PrimaryKey val id: String = newRecordId("inv"),
    val userId: String = "",
    val invoiceNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val customerAddress: String = "",
    val customerGstin: String = "",
    val gstBill: Boolean = true,
    val subtotal: Double = 0.0,
    val itemDiscountTotal: Double = 0.0,
    val billDiscountAmount: Double = 0.0,
    val billDiscountPercent: Double = 0.0,
    val gstTotal: Double = 0.0,
    val grandTotal: Double = 0.0,
    val paidAmount: Double = 0.0,
    val dueAmount: Double = 0.0,
    val paymentStatus: String = "PAID",
    val paymentMethod: String = "Cash",
    val templateId: String = "classic_professional",
    val notes: String = "",
    val terms: String = "",
    val itemsJson: String = "[]",
    val invoiceDateEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

data class InvoiceLineItem(
    val productId: String = "",
    val productName: String = "",
    val brand: String = "",
    val model: String = "",
    val sku: String = "",
    val hsnCode: String = "",
    val qty: Int = 1,
    val unitPrice: Double = 0.0,
    val purchasePrice: Double = 0.0,
    val discountAmount: Double = 0.0,
    val discountPercent: Double = 0.0,
    val gstRate: Double = 18.0,
    val gstAmount: Double = 0.0,
    val lineTotal: Double = 0.0,
    val warrantyMonths: Int = 12,
    val imeiNumbers: List<String> = emptyList(),
    val serialNumber: String = "",
    val selectedImeiUnitIds: List<String> = emptyList()
)

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey val id: String = newRecordId("exp"),
    val userId: String = "",
    val title: String = "",
    val category: String = "Rent",
    val amount: Double = 0.0,
    val paymentMethod: String = "Cash",
    val note: String = "",
    val expenseDateEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "staff_accounts")
data class StaffAccountEntity(
    @PrimaryKey val id: String = newRecordId("staff"),
    val userId: String = "",
    val name: String = "Owner",
    val role: String = "OWNER",
    val pinHash: String = "",
    val active: Boolean = true,
    val canCreateBill: Boolean = true,
    val canManageInventory: Boolean = true,
    val canManageCustomers: Boolean = true,
    val canViewReports: Boolean = true,
    val canManageSettings: Boolean = true,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "sync_queue")
data class SyncQueueEntity(
    @PrimaryKey val key: String, // "$collectionName:$documentId"
    val userId: String,
    val collectionName: String,
    val documentId: String,
    val operation: String, // "UPSERT" or "DELETE"
    val status: String = "PENDING", // "PENDING" or "FAILED"
    val retryCount: Int = 0,
    val lastError: String? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

object LineItemJsonCodec {
    fun encodeInvoiceItems(items: List<InvoiceLineItem>): String {
        val arr = org.json.JSONArray()
        items.forEach { item ->
            arr.put(org.json.JSONObject().apply {
                put("productId", item.productId)
                put("productName", item.productName)
                put("brand", item.brand)
                put("model", item.model)
                put("sku", item.sku)
                put("hsnCode", item.hsnCode)
                put("qty", item.qty)
                put("unitPrice", item.unitPrice)
                put("purchasePrice", item.purchasePrice)
                put("discountAmount", item.discountAmount)
                put("discountPercent", item.discountPercent)
                put("gstRate", item.gstRate)
                put("gstAmount", item.gstAmount)
                put("lineTotal", item.lineTotal)
                put("warrantyMonths", item.warrantyMonths)
                put("serialNumber", item.serialNumber)
                put("imeiNumbers", org.json.JSONArray(item.imeiNumbers))
                put("selectedImeiUnitIds", org.json.JSONArray(item.selectedImeiUnitIds))
            })
        }
        return arr.toString()
    }

    fun decodeInvoiceItems(json: String): List<InvoiceLineItem> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val imeis = buildList {
                        val jArr = obj.optJSONArray("imeiNumbers")
                        if (jArr != null) for (k in 0 until jArr.length()) add(jArr.optString(k))
                    }
                    val unitIds = buildList {
                        val jArr = obj.optJSONArray("selectedImeiUnitIds")
                        if (jArr != null) for (k in 0 until jArr.length()) add(jArr.optString(k))
                    }
                    add(
                        InvoiceLineItem(
                            productId = obj.optString("productId"),
                            productName = obj.optString("productName"),
                            brand = obj.optString("brand"),
                            model = obj.optString("model"),
                            sku = obj.optString("sku"),
                            hsnCode = obj.optString("hsnCode"),
                            qty = obj.optInt("qty", 1),
                            unitPrice = obj.optDouble("unitPrice", 0.0),
                            purchasePrice = obj.optDouble("purchasePrice", 0.0),
                            discountAmount = obj.optDouble("discountAmount", 0.0),
                            discountPercent = obj.optDouble("discountPercent", 0.0),
                            gstRate = obj.optDouble("gstRate", 18.0),
                            gstAmount = obj.optDouble("gstAmount", 0.0),
                            lineTotal = obj.optDouble("lineTotal", 0.0),
                            warrantyMonths = obj.optInt("warrantyMonths", 12),
                            imeiNumbers = imeis,
                            serialNumber = obj.optString("serialNumber"),
                            selectedImeiUnitIds = unitIds
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encodePurchaseItems(items: List<PurchaseLineItem>): String {
        val arr = org.json.JSONArray()
        items.forEach { item ->
            arr.put(org.json.JSONObject().apply {
                put("productId", item.productId)
                put("productName", item.productName)
                put("qty", item.qty)
                put("unitCost", item.unitCost)
                put("lineTotal", item.lineTotal)
                put("imeiList", org.json.JSONArray(item.imeiList))
            })
        }
        return arr.toString()
    }

    fun decodePurchaseItems(json: String): List<PurchaseLineItem> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val imeis = buildList {
                        val jArr = obj.optJSONArray("imeiList")
                        if (jArr != null) for (k in 0 until jArr.length()) add(jArr.optString(k))
                    }
                    add(
                        PurchaseLineItem(
                            productId = obj.optString("productId"),
                            productName = obj.optString("productName"),
                            qty = obj.optInt("qty", 1),
                            unitCost = obj.optDouble("unitCost", 0.0),
                            lineTotal = obj.optDouble("lineTotal", 0.0),
                            imeiList = imeis
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
