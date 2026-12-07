package com.example.data.remote

import android.content.Context
import com.example.BuildConfig
import com.example.data.local.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object SupabaseConfig {
    private const val PREFS_NAME = "supabase_sync_prefs"
    private const val KEY_URL = "runtime_supabase_url"
    private const val KEY_ANON = "runtime_supabase_anon_key"

    @Volatile
    private var appContext: Context? = null

    private val _isConfiguredFlow = MutableStateFlow(computeConfigured())
    val isConfiguredFlow: StateFlow<Boolean> = _isConfiguredFlow.asStateFlow()

    fun init(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
            _isConfiguredFlow.value = computeConfigured()
        }
    }

    val url: String
        get() {
            val saved = appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                ?.getString(KEY_URL, null)
                ?.trim()
                ?.trimEnd('/')
            return if (!saved.isNullOrBlank()) saved else BuildConfig.SUPABASE_URL.trim().trimEnd('/')
        }

    val anonKey: String
        get() {
            val saved = appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                ?.getString(KEY_ANON, null)
                ?.trim()
            return if (!saved.isNullOrBlank()) saved else BuildConfig.SUPABASE_ANON_KEY.trim()
        }

    val isConfigured: Boolean
        get() = computeConfigured()

    fun hasSavedRuntimeCredentials(): Boolean {
        val prefs = appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) ?: return false
        return !prefs.getString(KEY_URL, null).isNullOrBlank() &&
            !prefs.getString(KEY_ANON, null).isNullOrBlank()
    }

    fun saveRuntimeCredentials(context: Context, projectUrl: String, key: String) {
        init(context)
        val cleanUrl = sanitizeInput(projectUrl).trimEnd('/')
        val cleanKey = sanitizeInput(key)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_URL, cleanUrl)
            .putString(KEY_ANON, cleanKey)
            .apply()
        _isConfiguredFlow.value = computeConfigured()
    }

    fun sanitizeInput(value: String): String {
        return value
            .replace("\u200B", "")
            .replace("\u200C", "")
            .replace("\u200D", "")
            .replace("\uFEFF", "")
            .replace("\\s+".toRegex(), "")
            .trim()
    }

    fun clearRuntimeCredentials(context: Context) {
        init(context)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_URL)
            .remove(KEY_ANON)
            .apply()
        _isConfiguredFlow.value = computeConfigured()
    }

    fun displayHost(): String {
        val raw = url
        if (!isConfigured) return ""
        return raw.removePrefix("https://").removePrefix("http://").substringBefore("/")
    }

    private fun computeConfigured(): Boolean {
        val u = url
        val k = anonKey
        return (u.startsWith("https://") || u.startsWith("http://")) &&
            !u.contains("YOUR_SUPABASE_URL", ignoreCase = true) &&
            k.isNotBlank() &&
            !k.contains("YOUR_SUPABASE_ANON_KEY", ignoreCase = true)
    }
}

const val SUPABASE_SCHEMA_SQL = """
-- AR Mobile Shop: Supabase PostgreSQL Schema
-- Run this script once in your Supabase Dashboard -> SQL Editor

CREATE TABLE IF NOT EXISTS public.shop_settings (
    user_id TEXT NOT NULL,
    id TEXT NOT NULL,
    shop_name TEXT NOT NULL DEFAULT 'AR Mobile Shop',
    tagline TEXT NOT NULL DEFAULT 'Smart Billing • Smart Business',
    address TEXT NOT NULL DEFAULT '',
    phone TEXT NOT NULL DEFAULT '',
    email TEXT NOT NULL DEFAULT '',
    business_type TEXT NOT NULL DEFAULT 'Mobile & Electronics Retail',
    gstin TEXT NOT NULL DEFAULT '',
    upi_id TEXT NOT NULL DEFAULT '',
    bank_details TEXT NOT NULL DEFAULT '',
    invoice_prefix TEXT NOT NULL DEFAULT 'AR',
    next_invoice_number INTEGER NOT NULL DEFAULT 1001,
    currency_symbol TEXT NOT NULL DEFAULT '₹',
    default_payment_method TEXT NOT NULL DEFAULT 'Cash',
    gst_enabled_by_default BOOLEAN NOT NULL DEFAULT TRUE,
    default_gst_rate DOUBLE PRECISION NOT NULL DEFAULT 18.0,
    default_template_id TEXT NOT NULL DEFAULT 'classic_professional',
    gst_template_id TEXT NOT NULL DEFAULT 'gst_professional',
    non_gst_template_id TEXT NOT NULL DEFAULT 'modern_minimal',
    thermal_template_id TEXT NOT NULL DEFAULT 'compact_thermal',
    paper_format TEXT NOT NULL DEFAULT 'A4',
    logo_placement TEXT NOT NULL DEFAULT 'LEFT',
    accent_color_hex TEXT NOT NULL DEFAULT '#1565C0',
    font_key TEXT NOT NULL DEFAULT 'SANS',
    show_gstin BOOLEAN NOT NULL DEFAULT TRUE,
    show_phone BOOLEAN NOT NULL DEFAULT TRUE,
    show_address BOOLEAN NOT NULL DEFAULT TRUE,
    show_imei BOOLEAN NOT NULL DEFAULT TRUE,
    show_hsn BOOLEAN NOT NULL DEFAULT TRUE,
    show_warranty BOOLEAN NOT NULL DEFAULT TRUE,
    show_discount BOOLEAN NOT NULL DEFAULT TRUE,
    show_payment_details BOOLEAN NOT NULL DEFAULT TRUE,
    show_qr_code BOOLEAN NOT NULL DEFAULT TRUE,
    show_signature BOOLEAN NOT NULL DEFAULT TRUE,
    show_stamp BOOLEAN NOT NULL DEFAULT TRUE,
    show_terms BOOLEAN NOT NULL DEFAULT TRUE,
    show_footer BOOLEAN NOT NULL DEFAULT TRUE,
    invoice_footer TEXT NOT NULL DEFAULT '',
    terms_and_conditions TEXT NOT NULL DEFAULT '',
    dark_theme_mode TEXT NOT NULL DEFAULT 'SYSTEM',
    logo_uri TEXT,
    updated_at_epoch_ms BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (user_id, id)
);

CREATE TABLE IF NOT EXISTS public.suppliers (
    user_id TEXT NOT NULL,
    id TEXT NOT NULL,
    name TEXT NOT NULL DEFAULT '',
    phone TEXT NOT NULL DEFAULT '',
    address TEXT NOT NULL DEFAULT '',
    gstin TEXT NOT NULL DEFAULT '',
    total_purchased DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    total_paid DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    outstanding_balance DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    updated_at_epoch_ms BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (user_id, id)
);

CREATE TABLE IF NOT EXISTS public.products (
    user_id TEXT NOT NULL,
    id TEXT NOT NULL,
    name TEXT NOT NULL DEFAULT '',
    brand TEXT NOT NULL DEFAULT '',
    model TEXT NOT NULL DEFAULT '',
    category TEXT NOT NULL DEFAULT 'Smartphones',
    sku TEXT NOT NULL DEFAULT '',
    barcode TEXT NOT NULL DEFAULT '',
    hsn_code TEXT NOT NULL DEFAULT '8517',
    purchase_price DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    selling_price DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    gst_rate DOUBLE PRECISION NOT NULL DEFAULT 18.0,
    stock_qty INTEGER NOT NULL DEFAULT 0,
    min_stock_alert INTEGER NOT NULL DEFAULT 5,
    warranty_months INTEGER NOT NULL DEFAULT 12,
    supplier_id TEXT NOT NULL DEFAULT '',
    supplier_name TEXT NOT NULL DEFAULT '',
    image_uri TEXT,
    updated_at_epoch_ms BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (user_id, id)
);

CREATE TABLE IF NOT EXISTS public.imei_units (
    user_id TEXT NOT NULL,
    id TEXT NOT NULL,
    product_id TEXT NOT NULL DEFAULT '',
    product_name TEXT NOT NULL DEFAULT '',
    imei1 TEXT NOT NULL DEFAULT '',
    imei2 TEXT NOT NULL DEFAULT '',
    serial_number TEXT NOT NULL DEFAULT '',
    status TEXT NOT NULL DEFAULT 'IN_STOCK',
    invoice_id TEXT,
    purchase_id TEXT,
    warranty_months INTEGER NOT NULL DEFAULT 12,
    sold_at_epoch_ms BIGINT,
    updated_at_epoch_ms BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (user_id, id)
);

CREATE TABLE IF NOT EXISTS public.stock_movements (
    user_id TEXT NOT NULL,
    id TEXT NOT NULL,
    product_id TEXT NOT NULL DEFAULT '',
    product_name TEXT NOT NULL DEFAULT '',
    movement_type TEXT NOT NULL DEFAULT 'STOCK_IN',
    quantity_delta INTEGER NOT NULL DEFAULT 0,
    unit_price DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    reference_id TEXT NOT NULL DEFAULT '',
    note TEXT NOT NULL DEFAULT '',
    timestamp_epoch_ms BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (user_id, id)
);

CREATE TABLE IF NOT EXISTS public.customers (
    user_id TEXT NOT NULL,
    id TEXT NOT NULL,
    name TEXT NOT NULL DEFAULT '',
    phone TEXT NOT NULL DEFAULT '',
    address TEXT NOT NULL DEFAULT '',
    gstin TEXT NOT NULL DEFAULT '',
    total_purchases DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    total_paid DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    pending_dues DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    updated_at_epoch_ms BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (user_id, id)
);

CREATE TABLE IF NOT EXISTS public.customer_payments (
    user_id TEXT NOT NULL,
    id TEXT NOT NULL,
    customer_id TEXT NOT NULL DEFAULT '',
    customer_name TEXT NOT NULL DEFAULT '',
    invoice_id TEXT,
    amount DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    payment_method TEXT NOT NULL DEFAULT 'Cash',
    note TEXT NOT NULL DEFAULT '',
    paid_at_epoch_ms BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (user_id, id)
);

CREATE TABLE IF NOT EXISTS public.purchases (
    user_id TEXT NOT NULL,
    id TEXT NOT NULL,
    purchase_number TEXT NOT NULL DEFAULT '',
    supplier_id TEXT NOT NULL DEFAULT '',
    supplier_name TEXT NOT NULL DEFAULT '',
    total_amount DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    paid_amount DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    due_amount DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    payment_method TEXT NOT NULL DEFAULT 'Bank Transfer',
    purchase_type TEXT NOT NULL DEFAULT 'PURCHASE',
    note TEXT NOT NULL DEFAULT '',
    items_json TEXT NOT NULL DEFAULT '[]',
    purchase_date_epoch_ms BIGINT NOT NULL DEFAULT 0,
    updated_at_epoch_ms BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (user_id, id)
);

CREATE TABLE IF NOT EXISTS public.invoices (
    user_id TEXT NOT NULL,
    id TEXT NOT NULL,
    invoice_number TEXT NOT NULL DEFAULT '',
    customer_id TEXT NOT NULL DEFAULT '',
    customer_name TEXT NOT NULL DEFAULT '',
    customer_phone TEXT NOT NULL DEFAULT '',
    customer_address TEXT NOT NULL DEFAULT '',
    customer_gstin TEXT NOT NULL DEFAULT '',
    gst_bill BOOLEAN NOT NULL DEFAULT TRUE,
    subtotal DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    item_discount_total DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    bill_discount_amount DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    bill_discount_percent DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    gst_total DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    grand_total DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    paid_amount DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    due_amount DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    payment_status TEXT NOT NULL DEFAULT 'PAID',
    payment_method TEXT NOT NULL DEFAULT 'Cash',
    template_id TEXT NOT NULL DEFAULT 'classic_professional',
    notes TEXT NOT NULL DEFAULT '',
    terms TEXT NOT NULL DEFAULT '',
    items_json TEXT NOT NULL DEFAULT '[]',
    invoice_date_epoch_ms BIGINT NOT NULL DEFAULT 0,
    updated_at_epoch_ms BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (user_id, id)
);

CREATE TABLE IF NOT EXISTS public.expenses (
    user_id TEXT NOT NULL,
    id TEXT NOT NULL,
    title TEXT NOT NULL DEFAULT '',
    category TEXT NOT NULL DEFAULT 'Rent',
    amount DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    payment_method TEXT NOT NULL DEFAULT 'Cash',
    note TEXT NOT NULL DEFAULT '',
    expense_date_epoch_ms BIGINT NOT NULL DEFAULT 0,
    updated_at_epoch_ms BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (user_id, id)
);

CREATE TABLE IF NOT EXISTS public.staff_accounts (
    user_id TEXT NOT NULL,
    id TEXT NOT NULL,
    name TEXT NOT NULL DEFAULT 'Owner',
    role TEXT NOT NULL DEFAULT 'OWNER',
    pin_hash TEXT NOT NULL DEFAULT '',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    can_create_bill BOOLEAN NOT NULL DEFAULT TRUE,
    can_manage_inventory BOOLEAN NOT NULL DEFAULT TRUE,
    can_manage_customers BOOLEAN NOT NULL DEFAULT TRUE,
    can_view_reports BOOLEAN NOT NULL DEFAULT TRUE,
    can_manage_settings BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at_epoch_ms BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (user_id, id)
);

ALTER TABLE public.shop_settings ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.suppliers ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.products ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.imei_units ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.stock_movements ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.customers ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.customer_payments ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.purchases ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.invoices ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.expenses ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.staff_accounts ENABLE ROW LEVEL SECURITY;

GRANT USAGE ON SCHEMA public TO anon, authenticated;

DO ${'$'}${'$'}
DECLARE
    tbl TEXT;
BEGIN
    FOREACH tbl IN ARRAY ARRAY[
        'shop_settings','suppliers','products','imei_units','stock_movements',
        'customers','customer_payments','purchases','invoices','expenses','staff_accounts'
    ] LOOP
        EXECUTE format('GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE public.%I TO anon, authenticated;', tbl);
        EXECUTE format('DROP POLICY IF EXISTS "allow_anon_rw_%s" ON public.%I;', tbl, tbl);
        EXECUTE format('CREATE POLICY "allow_anon_rw_%s" ON public.%I FOR ALL TO anon, authenticated USING (true) WITH CHECK (true);', tbl, tbl);
    END LOOP;
END ${'$'}${'$'};
"""

class SupabaseSyncClient(
    private val context: Context,
    private val dao: ShopDao
) {
    init {
        SupabaseConfig.init(context)
    }

    private val prefs = context.getSharedPreferences("supabase_sync_prefs", Context.MODE_PRIVATE)
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private fun Request.Builder.addSupabaseAuth(key: String): Request.Builder {
        addHeader("apikey", key)
        if (!key.startsWith("sb_publishable_") && key.count { it == '.' } == 2) {
            addHeader("Authorization", "Bearer $key")
        }
        return this
    }

    suspend fun testConnection(projectUrl: String, publishableOrAnonKey: String): Result<String> {
        val cleanUrl = SupabaseConfig.sanitizeInput(projectUrl).trimEnd('/')
        val cleanKey = SupabaseConfig.sanitizeInput(publishableOrAnonKey)
        if (!cleanUrl.startsWith("https://") && !cleanUrl.startsWith("http://")) {
            return Result.failure(IllegalArgumentException("Project URL must start with https://"))
        }
        if (cleanKey.isBlank()) {
            return Result.failure(IllegalArgumentException("Supabase Publishable Key is required"))
        }
        if (cleanKey.startsWith("sb_secret_")) {
            return Result.failure(
                IllegalArgumentException("Secret keys (sb_secret_...) cannot be used in the mobile app. Use your Publishable Key (sb_publishable_...).")
            )
        }
        return withContext(Dispatchers.IO) {
            try {
                // Step 1: Verify project URL & API key via /auth/v1/settings (independent of SQL table creation or grants)
                val authReq = Request.Builder()
                    .url("$cleanUrl/auth/v1/settings")
                    .get()
                    .addSupabaseAuth(cleanKey)
                    .addHeader("Accept", "application/json")
                    .build()

                client.newCall(authReq).execute().use { authResp ->
                    val authBody = authResp.body?.string().orEmpty()
                    if (authResp.code == 401 || authResp.code == 403) {
                        val detail = extractErrorDetail(authBody)
                        return@withContext Result.failure(
                            IOException(
                                "Authentication failed (${authResp.code})" +
                                    (if (detail.isNotBlank()) ": $detail" else "") +
                                    ". Copy the full Publishable Key (sb_publishable_...) from Supabase Settings -> API Keys."
                            )
                        )
                    }
                    if (!authResp.isSuccessful) {
                        val detail = extractErrorDetail(authBody)
                        return@withContext Result.failure(
                            IOException("Supabase URL/Key check failed (${authResp.code}): $detail")
                        )
                    }
                }

                // Step 2: Check PostgREST table accessibility
                val restReq = Request.Builder()
                    .url("$cleanUrl/rest/v1/shop_settings?select=id&limit=1")
                    .get()
                    .addSupabaseAuth(cleanKey)
                    .addHeader("Accept", "application/json")
                    .build()

                client.newCall(restReq).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    when {
                        resp.isSuccessful -> Result.success("Connected to Supabase! Database ready.")
                        resp.code == 404 ||
                            body.contains("PGRST205") ||
                            body.contains("does not exist", ignoreCase = true) ||
                            body.contains("Could not find the table", ignoreCase = true) ->
                            Result.success("Project & Key verified! Now run the SQL Setup script in Supabase SQL Editor.")
                        resp.code == 401 || resp.code == 403 -> {
                            val detail = extractErrorDetail(body)
                            Result.failure(
                                IOException(
                                    "Key verified, but database table permission denied (${resp.code})" +
                                        (if (detail.isNotBlank()) ": $detail" else "") +
                                        ". Tap 'View SQL Script' and run the updated SQL in Supabase SQL Editor."
                                )
                            )
                        }
                        else ->
                            Result.failure(IOException("Database error (${resp.code}): ${extractErrorDetail(body)}"))
                    }
                }
            } catch (e: Exception) {
                Result.failure(IOException(e.localizedMessage ?: "Could not reach Supabase server"))
            }
        }
    }

    private fun extractErrorDetail(rawBody: String): String {
        if (rawBody.isBlank()) return ""
        return runCatching {
            val obj = JSONObject(rawBody)
            obj.optString("message").ifBlank {
                obj.optString("error_description").ifBlank {
                    obj.optString("msg").ifBlank {
                        obj.optString("hint").ifBlank { rawBody.take(140) }
                    }
                }
            }
        }.getOrDefault(rawBody.take(140))
    }

    fun saveConnection(projectUrl: String, anonKey: String) {
        SupabaseConfig.saveRuntimeCredentials(context, projectUrl, anonKey)
    }

    fun disconnect() {
        SupabaseConfig.clearRuntimeCredentials(context)
    }

    fun hasSavedCredentials(): Boolean = SupabaseConfig.hasSavedRuntimeCredentials()

    fun currentUrl(): String = if (SupabaseConfig.url.contains("YOUR_SUPABASE_URL", ignoreCase = true)) "" else SupabaseConfig.url

    suspend fun ensureInitialBackfillQueued(userId: String) {
        if (!SupabaseConfig.isConfigured || userId.isBlank()) return
        if (prefs.getBoolean("backfill_$userId", false)) return

        val now = System.currentTimeMillis()
        val batch = mutableListOf<SyncQueueEntity>()

        suspend fun queueIfMissing(table: String, docId: String) {
            val key = "$table:$docId"
            if (dao.hasQueuedSyncForKey(userId, key) == 0) {
                batch += SyncQueueEntity(
                    key = key,
                    userId = userId,
                    collectionName = table,
                    documentId = docId,
                    operation = "UPSERT",
                    status = "PENDING",
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )
            }
        }

        dao.getShopSettings(userId)?.let { queueIfMissing("shop_settings", it.id) }
        dao.observeSuppliers(userId).first().forEach { queueIfMissing("suppliers", it.id) }
        dao.observeProducts(userId).first().forEach { queueIfMissing("products", it.id) }
        dao.observeImeiUnits(userId).first().forEach { queueIfMissing("imei_units", it.id) }
        dao.observeStockMovements(userId).first().forEach { queueIfMissing("stock_movements", it.id) }
        dao.observeCustomers(userId).first().forEach { queueIfMissing("customers", it.id) }
        dao.observeCustomerPayments(userId).first().forEach { queueIfMissing("customer_payments", it.id) }
        dao.observePurchases(userId).first().forEach { queueIfMissing("purchases", it.id) }
        dao.observeInvoices(userId).first().forEach { queueIfMissing("invoices", it.id) }
        dao.observeExpenses(userId).first().forEach { queueIfMissing("expenses", it.id) }
        dao.observeStaffAccounts(userId).first().forEach { queueIfMissing("staff_accounts", it.id) }

        if (batch.isNotEmpty()) {
            dao.enqueueSyncItems(batch)
        }
    }

    fun markInitialBackfillComplete(userId: String) {
        if (userId.isNotBlank()) {
            prefs.edit().putBoolean("backfill_$userId", true).apply()
        }
    }

    suspend fun upsertRecord(userId: String, tableName: String, documentId: String) {
        val payload = buildJsonPayload(userId, tableName, documentId)
        if (payload == null) {
            // Local row no longer exists; treat as no-op
            return
        }
        val endpoint = "${SupabaseConfig.url}/rest/v1/$tableName?on_conflict=user_id,id"
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url(endpoint)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .addSupabaseAuth(SupabaseConfig.anonKey)
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "resolution=merge-duplicates,return=minimal")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val errBody = resp.body?.string().orEmpty().take(220)
                    throw IOException("Supabase upsert ($tableName) failed ${resp.code}: $errBody")
                }
            }
        }
    }

    suspend fun deleteRecord(userId: String, tableName: String, documentId: String) {
        val endpoint = "${SupabaseConfig.url}/rest/v1/$tableName" +
            "?user_id=eq.${enc(userId)}&id=eq.${enc(documentId)}"
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url(endpoint)
                .delete()
                .addSupabaseAuth(SupabaseConfig.anonKey)
                .addHeader("Prefer", "return=minimal")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val errBody = resp.body?.string().orEmpty().take(220)
                    throw IOException("Supabase delete ($tableName) failed ${resp.code}: $errBody")
                }
            }
        }
    }

    suspend fun pullAll(userId: String) {
        pullSettings(userId)
        pullSuppliers(userId)
        pullProducts(userId)
        pullImeiUnits(userId)
        pullCustomers(userId)
        pullPurchases(userId)
        pullInvoices(userId)
        pullCustomerPayments(userId)
        pullStockMovements(userId)
        pullExpenses(userId)
        pullStaffAccounts(userId)
    }

    private suspend fun fetchRows(userId: String, tableName: String): List<JSONObject> =
        withContext(Dispatchers.IO) {
            val endpoint = "${SupabaseConfig.url}/rest/v1/$tableName?user_id=eq.${enc(userId)}&select=*"
            val req = Request.Builder()
                .url(endpoint)
                .get()
                .addSupabaseAuth(SupabaseConfig.anonKey)
                .addHeader("Accept", "application/json")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val errBody = resp.body?.string().orEmpty().take(220)
                    throw IOException("Supabase fetch ($tableName) failed ${resp.code}: $errBody")
                }
                val raw = resp.body?.string().orEmpty().ifBlank { "[]" }
                val arr = JSONArray(raw)
                buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        add(arr.getJSONObject(i))
                    }
                }
            }
        }

    private suspend fun pullSettings(userId: String) {
        fetchRows(userId, "shop_settings").forEach { row ->
            val id = row.optString("id").ifBlank { return@forEach }
            if (dao.hasQueuedSyncForKey(userId, "shop_settings:$id") > 0) return@forEach
            val remoteTs = row.optLong("updated_at_epoch_ms", 0L)
            val local = dao.getShopSettings(userId)
            if (local == null || remoteTs > local.updatedAtEpochMs) {
                dao.upsertShopSettings(
                    ShopSettingsEntity(
                        id = id,
                        userId = userId,
                        shopName = row.optString("shop_name", "AR Mobile Shop"),
                        tagline = row.optString("tagline", "Smart Billing • Smart Business"),
                        address = row.optString("address", ""),
                        phone = row.optString("phone", ""),
                        email = row.optString("email", ""),
                        businessType = row.optString("business_type", "Mobile & Electronics Retail"),
                        gstin = row.optString("gstin", ""),
                        upiId = row.optString("upi_id", ""),
                        bankDetails = row.optString("bank_details", ""),
                        invoicePrefix = row.optString("invoice_prefix", "AR"),
                        nextInvoiceNumber = row.optInt("next_invoice_number", 1001),
                        currencySymbol = row.optString("currency_symbol", "₹"),
                        defaultPaymentMethod = row.optString("default_payment_method", "Cash"),
                        gstEnabledByDefault = row.optBoolean("gst_enabled_by_default", true),
                        defaultGstRate = row.optDouble("default_gst_rate", 18.0),
                        defaultTemplateId = row.optString("default_template_id", "classic_professional"),
                        gstTemplateId = row.optString("gst_template_id", "gst_professional"),
                        nonGstTemplateId = row.optString("non_gst_template_id", "modern_minimal"),
                        thermalTemplateId = row.optString("thermal_template_id", "compact_thermal"),
                        paperFormat = row.optString("paper_format", "A4"),
                        logoPlacement = row.optString("logo_placement", "LEFT"),
                        accentColorHex = row.optString("accent_color_hex", "#1565C0"),
                        fontKey = row.optString("font_key", "SANS"),
                        showGstin = row.optBoolean("show_gstin", true),
                        showPhone = row.optBoolean("show_phone", true),
                        showAddress = row.optBoolean("show_address", true),
                        showImei = row.optBoolean("show_imei", true),
                        showHsn = row.optBoolean("show_hsn", true),
                        showWarranty = row.optBoolean("show_warranty", true),
                        showDiscount = row.optBoolean("show_discount", true),
                        showPaymentDetails = row.optBoolean("show_payment_details", true),
                        showQrCode = row.optBoolean("show_qr_code", true),
                        showSignature = row.optBoolean("show_signature", true),
                        showStamp = row.optBoolean("show_stamp", true),
                        showTerms = row.optBoolean("show_terms", true),
                        showFooter = row.optBoolean("show_footer", true),
                        invoiceFooter = row.optString("invoice_footer", ""),
                        termsAndConditions = row.optString("terms_and_conditions", ""),
                        darkThemeMode = row.optString("dark_theme_mode", "SYSTEM"),
                        logoUri = row.optNullableString("logo_uri"),
                        updatedAtEpochMs = remoteTs
                    )
                )
            }
        }
    }

    private suspend fun pullSuppliers(userId: String) {
        fetchRows(userId, "suppliers").forEach { row ->
            val id = row.optString("id").ifBlank { return@forEach }
            if (dao.hasQueuedSyncForKey(userId, "suppliers:$id") > 0) return@forEach
            val remoteTs = row.optLong("updated_at_epoch_ms", 0L)
            val local = dao.getSupplierById(userId, id)
            if (local == null || remoteTs > local.updatedAtEpochMs) {
                dao.upsertSupplier(
                    SupplierEntity(
                        id = id,
                        userId = userId,
                        name = row.optString("name", ""),
                        phone = row.optString("phone", ""),
                        address = row.optString("address", ""),
                        gstin = row.optString("gstin", ""),
                        totalPurchased = row.optDouble("total_purchased", 0.0),
                        totalPaid = row.optDouble("total_paid", 0.0),
                        outstandingBalance = row.optDouble("outstanding_balance", 0.0),
                        updatedAtEpochMs = remoteTs
                    )
                )
            }
        }
    }

    private suspend fun pullProducts(userId: String) {
        fetchRows(userId, "products").forEach { row ->
            val id = row.optString("id").ifBlank { return@forEach }
            if (dao.hasQueuedSyncForKey(userId, "products:$id") > 0) return@forEach
            val remoteTs = row.optLong("updated_at_epoch_ms", 0L)
            val local = dao.getProductById(userId, id)
            if (local == null || remoteTs > local.updatedAtEpochMs) {
                dao.upsertProduct(
                    ProductEntity(
                        id = id,
                        userId = userId,
                        name = row.optString("name", ""),
                        brand = row.optString("brand", ""),
                        model = row.optString("model", ""),
                        category = row.optString("category", "Smartphones"),
                        sku = row.optString("sku", ""),
                        barcode = row.optString("barcode", ""),
                        hsnCode = row.optString("hsn_code", "8517"),
                        purchasePrice = row.optDouble("purchase_price", 0.0),
                        sellingPrice = row.optDouble("selling_price", 0.0),
                        gstRate = row.optDouble("gst_rate", 18.0),
                        stockQty = row.optInt("stock_qty", 0),
                        minStockAlert = row.optInt("min_stock_alert", 5),
                        warrantyMonths = row.optInt("warranty_months", 12),
                        supplierId = row.optString("supplier_id", ""),
                        supplierName = row.optString("supplier_name", ""),
                        imageUri = row.optNullableString("image_uri"),
                        updatedAtEpochMs = remoteTs
                    )
                )
            }
        }
    }

    private suspend fun pullImeiUnits(userId: String) {
        fetchRows(userId, "imei_units").forEach { row ->
            val id = row.optString("id").ifBlank { return@forEach }
            if (dao.hasQueuedSyncForKey(userId, "imei_units:$id") > 0) return@forEach
            val remoteTs = row.optLong("updated_at_epoch_ms", 0L)
            val local = dao.getImeiUnitById(userId, id)
            if (local == null || remoteTs > local.updatedAtEpochMs) {
                dao.upsertImeiUnit(
                    ImeiUnitEntity(
                        id = id,
                        userId = userId,
                        productId = row.optString("product_id", ""),
                        productName = row.optString("product_name", ""),
                        imei1 = row.optString("imei1", ""),
                        imei2 = row.optString("imei2", ""),
                        serialNumber = row.optString("serial_number", ""),
                        status = row.optString("status", "IN_STOCK"),
                        invoiceId = row.optNullableString("invoice_id"),
                        purchaseId = row.optNullableString("purchase_id"),
                        warrantyMonths = row.optInt("warranty_months", 12),
                        soldAtEpochMs = if (row.isNull("sold_at_epoch_ms")) null else row.optLong("sold_at_epoch_ms"),
                        updatedAtEpochMs = remoteTs
                    )
                )
            }
        }
    }

    private suspend fun pullCustomers(userId: String) {
        fetchRows(userId, "customers").forEach { row ->
            val id = row.optString("id").ifBlank { return@forEach }
            if (dao.hasQueuedSyncForKey(userId, "customers:$id") > 0) return@forEach
            val remoteTs = row.optLong("updated_at_epoch_ms", 0L)
            val local = dao.getCustomerById(userId, id)
            if (local == null || remoteTs > local.updatedAtEpochMs) {
                dao.upsertCustomer(
                    CustomerEntity(
                        id = id,
                        userId = userId,
                        name = row.optString("name", ""),
                        phone = row.optString("phone", ""),
                        address = row.optString("address", ""),
                        gstin = row.optString("gstin", ""),
                        totalPurchases = row.optDouble("total_purchases", 0.0),
                        totalPaid = row.optDouble("total_paid", 0.0),
                        pendingDues = row.optDouble("pending_dues", 0.0),
                        updatedAtEpochMs = remoteTs
                    )
                )
            }
        }
    }

    private suspend fun pullPurchases(userId: String) {
        fetchRows(userId, "purchases").forEach { row ->
            val id = row.optString("id").ifBlank { return@forEach }
            if (dao.hasQueuedSyncForKey(userId, "purchases:$id") > 0) return@forEach
            val remoteTs = row.optLong("updated_at_epoch_ms", 0L)
            val local = dao.getPurchaseById(userId, id)
            if (local == null || remoteTs > local.updatedAtEpochMs) {
                dao.upsertPurchase(
                    PurchaseEntity(
                        id = id,
                        userId = userId,
                        purchaseNumber = row.optString("purchase_number", ""),
                        supplierId = row.optString("supplier_id", ""),
                        supplierName = row.optString("supplier_name", ""),
                        totalAmount = row.optDouble("total_amount", 0.0),
                        paidAmount = row.optDouble("paid_amount", 0.0),
                        dueAmount = row.optDouble("due_amount", 0.0),
                        paymentMethod = row.optString("payment_method", "Bank Transfer"),
                        purchaseType = row.optString("purchase_type", "PURCHASE"),
                        note = row.optString("note", ""),
                        itemsJson = row.optString("items_json", "[]"),
                        purchaseDateEpochMs = row.optLong("purchase_date_epoch_ms", remoteTs),
                        updatedAtEpochMs = remoteTs
                    )
                )
            }
        }
    }

    private suspend fun pullInvoices(userId: String) {
        fetchRows(userId, "invoices").forEach { row ->
            val id = row.optString("id").ifBlank { return@forEach }
            if (dao.hasQueuedSyncForKey(userId, "invoices:$id") > 0) return@forEach
            val remoteTs = row.optLong("updated_at_epoch_ms", 0L)
            val local = dao.getInvoiceById(userId, id)
            if (local == null || remoteTs > local.updatedAtEpochMs) {
                dao.upsertInvoice(
                    InvoiceEntity(
                        id = id,
                        userId = userId,
                        invoiceNumber = row.optString("invoice_number", ""),
                        customerId = row.optString("customer_id", ""),
                        customerName = row.optString("customer_name", "Walk-in Customer"),
                        customerPhone = row.optString("customer_phone", ""),
                        customerAddress = row.optString("customer_address", ""),
                        customerGstin = row.optString("customer_gstin", ""),
                        gstBill = row.optBoolean("gst_bill", true),
                        subtotal = row.optDouble("subtotal", 0.0),
                        itemDiscountTotal = row.optDouble("item_discount_total", 0.0),
                        billDiscountAmount = row.optDouble("bill_discount_amount", 0.0),
                        billDiscountPercent = row.optDouble("bill_discount_percent", 0.0),
                        gstTotal = row.optDouble("gst_total", 0.0),
                        grandTotal = row.optDouble("grand_total", 0.0),
                        paidAmount = row.optDouble("paid_amount", 0.0),
                        dueAmount = row.optDouble("due_amount", 0.0),
                        paymentStatus = row.optString("payment_status", "PAID"),
                        paymentMethod = row.optString("payment_method", "Cash"),
                        templateId = row.optString("template_id", "classic_professional"),
                        notes = row.optString("notes", ""),
                        terms = row.optString("terms", ""),
                        itemsJson = row.optString("items_json", "[]"),
                        invoiceDateEpochMs = row.optLong("invoice_date_epoch_ms", remoteTs),
                        updatedAtEpochMs = remoteTs
                    )
                )
            }
        }
    }

    private suspend fun pullCustomerPayments(userId: String) {
        fetchRows(userId, "customer_payments").forEach { row ->
            val id = row.optString("id").ifBlank { return@forEach }
            if (dao.hasQueuedSyncForKey(userId, "customer_payments:$id") > 0) return@forEach
            val remoteTs = row.optLong("paid_at_epoch_ms", 0L)
            val local = dao.getCustomerPaymentById(userId, id)
            if (local == null || remoteTs > local.paidAtEpochMs) {
                dao.upsertCustomerPayment(
                    CustomerPaymentEntity(
                        id = id,
                        userId = userId,
                        customerId = row.optString("customer_id", ""),
                        customerName = row.optString("customer_name", ""),
                        invoiceId = row.optNullableString("invoice_id"),
                        amount = row.optDouble("amount", 0.0),
                        paymentMethod = row.optString("payment_method", "Cash"),
                        note = row.optString("note", ""),
                        paidAtEpochMs = remoteTs
                    )
                )
            }
        }
    }

    private suspend fun pullStockMovements(userId: String) {
        fetchRows(userId, "stock_movements").forEach { row ->
            val id = row.optString("id").ifBlank { return@forEach }
            if (dao.hasQueuedSyncForKey(userId, "stock_movements:$id") > 0) return@forEach
            val remoteTs = row.optLong("timestamp_epoch_ms", 0L)
            val local = dao.getStockMovementById(userId, id)
            if (local == null || remoteTs > local.timestampEpochMs) {
                dao.upsertStockMovement(
                    StockMovementEntity(
                        id = id,
                        userId = userId,
                        productId = row.optString("product_id", ""),
                        productName = row.optString("product_name", ""),
                        movementType = row.optString("movement_type", "STOCK_IN"),
                        quantityDelta = row.optInt("quantity_delta", 0),
                        unitPrice = row.optDouble("unit_price", 0.0),
                        referenceId = row.optString("reference_id", ""),
                        note = row.optString("note", ""),
                        timestampEpochMs = remoteTs
                    )
                )
            }
        }
    }

    private suspend fun pullExpenses(userId: String) {
        fetchRows(userId, "expenses").forEach { row ->
            val id = row.optString("id").ifBlank { return@forEach }
            if (dao.hasQueuedSyncForKey(userId, "expenses:$id") > 0) return@forEach
            val remoteTs = row.optLong("updated_at_epoch_ms", 0L)
            val local = dao.getExpenseById(userId, id)
            if (local == null || remoteTs > local.updatedAtEpochMs) {
                dao.upsertExpense(
                    ExpenseEntity(
                        id = id,
                        userId = userId,
                        title = row.optString("title", ""),
                        category = row.optString("category", "Other"),
                        amount = row.optDouble("amount", 0.0),
                        paymentMethod = row.optString("payment_method", "Cash"),
                        note = row.optString("note", ""),
                        expenseDateEpochMs = row.optLong("expense_date_epoch_ms", remoteTs),
                        updatedAtEpochMs = remoteTs
                    )
                )
            }
        }
    }

    private suspend fun pullStaffAccounts(userId: String) {
        fetchRows(userId, "staff_accounts").forEach { row ->
            val id = row.optString("id").ifBlank { return@forEach }
            if (dao.hasQueuedSyncForKey(userId, "staff_accounts:$id") > 0) return@forEach
            val remoteTs = row.optLong("updated_at_epoch_ms", 0L)
            val local = dao.getStaffAccountById(userId, id)
            if (local == null || remoteTs > local.updatedAtEpochMs) {
                dao.upsertStaffAccount(
                    StaffAccountEntity(
                        id = id,
                        userId = userId,
                        name = row.optString("name", "Owner"),
                        role = row.optString("role", "OWNER"),
                        pinHash = row.optString("pin_hash", ""),
                        active = row.optBoolean("active", true),
                        canCreateBill = row.optBoolean("can_create_bill", true),
                        canManageInventory = row.optBoolean("can_manage_inventory", true),
                        canManageCustomers = row.optBoolean("can_manage_customers", true),
                        canViewReports = row.optBoolean("can_view_reports", true),
                        canManageSettings = row.optBoolean("can_manage_settings", true),
                        updatedAtEpochMs = remoteTs
                    )
                )
            }
        }
    }

    private suspend fun buildJsonPayload(
        userId: String,
        tableName: String,
        documentId: String
    ): JSONObject? = when (tableName) {
        "shop_settings" -> dao.getShopSettings(userId)?.let { s ->
            JSONObject().apply {
                put("user_id", userId)
                put("id", s.id)
                put("shop_name", s.shopName.take(80).ifBlank { "AR Mobile Shop" })
                put("tagline", s.tagline.take(100))
                put("address", s.address.take(250))
                put("phone", s.phone.take(30))
                put("email", s.email.take(100))
                put("business_type", s.businessType.take(60))
                put("gstin", s.gstin.take(20))
                put("upi_id", s.upiId.take(80))
                put("bank_details", s.bankDetails.take(200))
                put("invoice_prefix", s.invoicePrefix.take(12).ifBlank { "AR" })
                put("next_invoice_number", s.nextInvoiceNumber.coerceAtLeast(1))
                put("currency_symbol", s.currencySymbol.take(6).ifBlank { "₹" })
                put("default_payment_method", s.defaultPaymentMethod.take(30))
                put("gst_enabled_by_default", s.gstEnabledByDefault)
                put("default_gst_rate", s.defaultGstRate.coerceIn(0.0, 28.0))
                put("default_template_id", s.defaultTemplateId.take(40))
                put("gst_template_id", s.gstTemplateId.take(40))
                put("non_gst_template_id", s.nonGstTemplateId.take(40))
                put("thermal_template_id", s.thermalTemplateId.take(40))
                put("paper_format", s.paperFormat)
                put("logo_placement", s.logoPlacement)
                put("accent_color_hex", s.accentColorHex)
                put("font_key", s.fontKey)
                put("show_gstin", s.showGstin)
                put("show_phone", s.showPhone)
                put("show_address", s.showAddress)
                put("show_imei", s.showImei)
                put("show_hsn", s.showHsn)
                put("show_warranty", s.showWarranty)
                put("show_discount", s.showDiscount)
                put("show_payment_details", s.showPaymentDetails)
                put("show_qr_code", s.showQrCode)
                put("show_signature", s.showSignature)
                put("show_stamp", s.showStamp)
                put("show_terms", s.showTerms)
                put("show_footer", s.showFooter)
                put("invoice_footer", s.invoiceFooter.take(300))
                put("terms_and_conditions", s.termsAndConditions.take(600))
                put("dark_theme_mode", s.darkThemeMode)
                put("logo_uri", s.logoUri ?: JSONObject.NULL)
                put("updated_at_epoch_ms", s.updatedAtEpochMs)
            }
        }

        "suppliers" -> dao.getSupplierById(userId, documentId)?.let { s ->
            JSONObject().apply {
                put("user_id", userId)
                put("id", s.id)
                put("name", s.name.take(100))
                put("phone", s.phone.take(30))
                put("address", s.address.take(250))
                put("gstin", s.gstin.take(20))
                put("total_purchased", s.totalPurchased.coerceAtLeast(0.0))
                put("total_paid", s.totalPaid.coerceAtLeast(0.0))
                put("outstanding_balance", s.outstandingBalance.coerceAtLeast(0.0))
                put("updated_at_epoch_ms", s.updatedAtEpochMs)
            }
        }

        "products" -> dao.getProductById(userId, documentId)?.let { p ->
            JSONObject().apply {
                put("user_id", userId)
                put("id", p.id)
                put("name", p.name.take(120))
                put("brand", p.brand.take(60))
                put("model", p.model.take(80))
                put("category", p.category.take(60).ifBlank { "Smartphones" })
                put("sku", p.sku.take(60))
                put("barcode", p.barcode.take(80))
                put("hsn_code", p.hsnCode.take(20))
                put("purchase_price", p.purchasePrice.coerceAtLeast(0.0))
                put("selling_price", p.sellingPrice.coerceAtLeast(0.0))
                put("gst_rate", p.gstRate.coerceIn(0.0, 28.0))
                put("stock_qty", p.stockQty.coerceAtLeast(0))
                put("min_stock_alert", p.minStockAlert.coerceAtLeast(0))
                put("warranty_months", p.warrantyMonths.coerceIn(0, 120))
                put("supplier_id", p.supplierId.take(128))
                put("supplier_name", p.supplierName.take(100))
                put("image_uri", p.imageUri ?: JSONObject.NULL)
                put("updated_at_epoch_ms", p.updatedAtEpochMs)
            }
        }

        "imei_units" -> dao.getImeiUnitById(userId, documentId)?.let { u ->
            JSONObject().apply {
                put("user_id", userId)
                put("id", u.id)
                put("product_id", u.productId.take(128))
                put("product_name", u.productName.take(120))
                put("imei1", u.imei1.take(40))
                put("imei2", u.imei2.take(40))
                put("serial_number", u.serialNumber.take(60))
                put("status", u.status)
                put("invoice_id", u.invoiceId ?: JSONObject.NULL)
                put("purchase_id", u.purchaseId ?: JSONObject.NULL)
                put("warranty_months", u.warrantyMonths.coerceIn(0, 120))
                put("sold_at_epoch_ms", u.soldAtEpochMs ?: JSONObject.NULL)
                put("updated_at_epoch_ms", u.updatedAtEpochMs)
            }
        }

        "stock_movements" -> dao.getStockMovementById(userId, documentId)?.let { m ->
            JSONObject().apply {
                put("user_id", userId)
                put("id", m.id)
                put("product_id", m.productId.take(128))
                put("product_name", m.productName.take(120))
                put("movement_type", m.movementType)
                put("quantity_delta", m.quantityDelta)
                put("unit_price", m.unitPrice.coerceAtLeast(0.0))
                put("reference_id", m.referenceId.take(128))
                put("note", m.note.take(250))
                put("timestamp_epoch_ms", m.timestampEpochMs)
            }
        }

        "customers" -> dao.getCustomerById(userId, documentId)?.let { c ->
            JSONObject().apply {
                put("user_id", userId)
                put("id", c.id)
                put("name", c.name.take(100))
                put("phone", c.phone.take(30))
                put("address", c.address.take(250))
                put("gstin", c.gstin.take(20))
                put("total_purchases", c.totalPurchases.coerceAtLeast(0.0))
                put("total_paid", c.totalPaid.coerceAtLeast(0.0))
                put("pending_dues", c.pendingDues.coerceAtLeast(0.0))
                put("updated_at_epoch_ms", c.updatedAtEpochMs)
            }
        }

        "customer_payments" -> dao.getCustomerPaymentById(userId, documentId)?.let { p ->
            JSONObject().apply {
                put("user_id", userId)
                put("id", p.id)
                put("customer_id", p.customerId.take(128))
                put("customer_name", p.customerName.take(100))
                put("invoice_id", p.invoiceId ?: JSONObject.NULL)
                put("amount", p.amount.coerceAtLeast(0.01))
                put("payment_method", p.paymentMethod.take(30))
                put("note", p.note.take(250))
                put("paid_at_epoch_ms", p.paidAtEpochMs)
            }
        }

        "purchases" -> dao.getPurchaseById(userId, documentId)?.let { p ->
            JSONObject().apply {
                put("user_id", userId)
                put("id", p.id)
                put("purchase_number", p.purchaseNumber.take(40))
                put("supplier_id", p.supplierId.take(128))
                put("supplier_name", p.supplierName.take(100))
                put("total_amount", p.totalAmount.coerceAtLeast(0.0))
                put("paid_amount", p.paidAmount.coerceAtLeast(0.0))
                put("due_amount", p.dueAmount.coerceAtLeast(0.0))
                put("payment_method", p.paymentMethod.take(30))
                put("purchase_type", p.purchaseType)
                put("note", p.note.take(300))
                put("items_json", p.itemsJson)
                put("purchase_date_epoch_ms", p.purchaseDateEpochMs)
                put("updated_at_epoch_ms", p.updatedAtEpochMs)
            }
        }

        "invoices" -> dao.getInvoiceById(userId, documentId)?.let { inv ->
            JSONObject().apply {
                put("user_id", userId)
                put("id", inv.id)
                put("invoice_number", inv.invoiceNumber.take(40))
                put("customer_id", inv.customerId.take(128))
                put("customer_name", inv.customerName.take(100))
                put("customer_phone", inv.customerPhone.take(30))
                put("customer_address", inv.customerAddress.take(250))
                put("customer_gstin", inv.customerGstin.take(20))
                put("gst_bill", inv.gstBill)
                put("subtotal", inv.subtotal.coerceAtLeast(0.0))
                put("item_discount_total", inv.itemDiscountTotal.coerceAtLeast(0.0))
                put("bill_discount_amount", inv.billDiscountAmount.coerceAtLeast(0.0))
                put("bill_discount_percent", inv.billDiscountPercent.coerceIn(0.0, 100.0))
                put("gst_total", inv.gstTotal.coerceAtLeast(0.0))
                put("grand_total", inv.grandTotal.coerceAtLeast(0.0))
                put("paid_amount", inv.paidAmount.coerceAtLeast(0.0))
                put("due_amount", inv.dueAmount.coerceAtLeast(0.0))
                put("payment_status", inv.paymentStatus)
                put("payment_method", inv.paymentMethod.take(30))
                put("template_id", inv.templateId.take(40))
                put("notes", inv.notes.take(400))
                put("terms", inv.terms.take(600))
                put("items_json", inv.itemsJson)
                put("invoice_date_epoch_ms", inv.invoiceDateEpochMs)
                put("updated_at_epoch_ms", inv.updatedAtEpochMs)
            }
        }

        "expenses" -> dao.getExpenseById(userId, documentId)?.let { e ->
            JSONObject().apply {
                put("user_id", userId)
                put("id", e.id)
                put("title", e.title.take(120))
                put("category", e.category.take(60))
                put("amount", e.amount.coerceAtLeast(0.01))
                put("payment_method", e.paymentMethod.take(30))
                put("note", e.note.take(300))
                put("expense_date_epoch_ms", e.expenseDateEpochMs)
                put("updated_at_epoch_ms", e.updatedAtEpochMs)
            }
        }

        "staff_accounts" -> dao.getStaffAccountById(userId, documentId)?.let { st ->
            JSONObject().apply {
                put("user_id", userId)
                put("id", st.id)
                put("name", st.name.take(80))
                put("role", st.role)
                put("pin_hash", st.pinHash.take(128).ifBlank { "0000" })
                put("active", st.active)
                put("can_create_bill", st.canCreateBill)
                put("can_manage_inventory", st.canManageInventory)
                put("can_manage_customers", st.canManageCustomers)
                put("can_view_reports", st.canViewReports)
                put("can_manage_settings", st.canManageSettings)
                put("updated_at_epoch_ms", st.updatedAtEpochMs)
            }
        }

        else -> null
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (isNull(key)) return null
        val v = optString(key, "")
        return v.ifBlank { null }
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
}
