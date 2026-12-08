package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.R
import com.example.data.local.ShopSettingsEntity
import com.example.data.local.StaffAccountEntity
import com.example.data.local.SyncQueueEntity
import com.example.data.remote.SUPABASE_SCHEMA_SQL
import com.example.data.remote.SupabaseConfig
import com.example.data.remote.SyncSummaryState
import com.example.data.remote.SyncVisualStatus
import com.example.templates.InvoiceTemplateType
import com.example.templates.QrAndShareHelper
import com.example.ui.components.card3DBorder
import com.example.ui.components.card3DShadow
import com.example.ui.components.isThemeDark
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.util.Formatters
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun SettingsScreen(
    settings: ShopSettingsEntity,
    syncState: SyncSummaryState,
    syncQueue: List<SyncQueueEntity>,
    isOnline: Boolean,
    supabaseConfigured: Boolean,
    currentSupabaseUrl: String,
    hasSavedSupabase: Boolean,
    staffAccounts: List<StaffAccountEntity>,
    activeStaff: StaffAccountEntity?,
    userEmail: String?,
    onSaveSettings: (ShopSettingsEntity) -> Unit,
    onOpenTemplatesStudio: () -> Unit,
    onSyncNow: () -> Unit,
    onRetryFailedSync: () -> Unit,
    onConnectSupabase: (url: String, anonKey: String, onComplete: (Result<String>) -> Unit) -> Unit,
    onDisconnectSupabase: () -> Unit,
    onSaveStaff: (StaffAccountEntity) -> Unit,
    onDeleteStaff: (String) -> Unit,
    onSelectActiveStaff: (StaffAccountEntity) -> Unit,
    onExportBackupJson: suspend () -> String,
    onConnectGoogleSync: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var shopName by remember(settings.shopName) { mutableStateOf(settings.shopName) }
    var tagline by remember(settings.tagline) { mutableStateOf(settings.tagline) }
    var phone by remember(settings.phone) { mutableStateOf(settings.phone) }
    var email by remember(settings.email) { mutableStateOf(settings.email) }
    var address by remember(settings.address) { mutableStateOf(settings.address) }
    var gstin by remember(settings.gstin) { mutableStateOf(settings.gstin) }
    var upiId by remember(settings.upiId) { mutableStateOf(settings.upiId) }
    var bankDetails by remember(settings.bankDetails) { mutableStateOf(settings.bankDetails) }
    var invoicePrefix by remember(settings.invoicePrefix) { mutableStateOf(settings.invoicePrefix) }
    var nextNumberStr by remember(settings.nextInvoiceNumber) { mutableStateOf(settings.nextInvoiceNumber.toString()) }
    var gstDefault by remember(settings.gstEnabledByDefault) { mutableStateOf(settings.gstEnabledByDefault) }
    var defaultGstRateStr by remember(settings.defaultGstRate) { mutableStateOf(settings.defaultGstRate.toInt().toString()) }
    var logoUri by remember(settings.logoUri) { mutableStateOf(settings.logoUri) }

    var showStaffDialog by remember { mutableStateOf(false) }
    var showSupabaseSqlDialog by remember { mutableStateOf(false) }
    var showConnectDbDialog by remember { mutableStateOf(false) }
    var editingStaff by remember { mutableStateOf<StaffAccountEntity?>(null) }
    var pinVerifyTarget by remember { mutableStateOf<StaffAccountEntity?>(null) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            logoUri = uri.toString()
            onSaveSettings(settings.copy(logoUri = uri.toString()))
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
    ) {
        item {
            Text("Shop Settings & Sync", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                text = when {
                    supabaseConfigured && !userEmail.isNullOrBlank() -> "Supabase Connected • $userEmail"
                    supabaseConfigured -> "Supabase Database Connected • Auto Offline-First Sync"
                    !userEmail.isNullOrBlank() -> "Cloud Synced: $userEmail"
                    else -> "Local SQLite Active • Connect Database to sync"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 1. Online / Offline Auto-Sync & Database Connection Center
        item {
            val activeBackend = if (supabaseConfigured) "Supabase" else syncState.backendName
            val (badgeColor, statusTitle) = when {
                !isOnline -> WarningAmber to "Auto Offline Mode — Saving Locally (Will sync when online)"
                syncState.status == SyncVisualStatus.ONLINE_SYNCED -> SuccessGreen to "Auto Online — $activeBackend Synced"
                syncState.status == SyncVisualStatus.SYNCING -> MaterialTheme.colorScheme.primary to "Syncing Offline Queue to $activeBackend..."
                syncState.status == SyncVisualStatus.SYNC_ERROR -> DangerRed to "$activeBackend Sync Error (Auto-Retrying)"
                supabaseConfigured -> SuccessGreen to "Auto Online — Supabase Connected"
                else -> Color(0xFF0D9488) to "Local Database Active (Connect Supabase to Sync)"
            }
            val pendingCount = syncQueue.count { it.status == "PENDING" }
            val failedCount = syncQueue.count { it.status == "FAILED" }

            val isDark = isThemeDark()
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                border = card3DBorder(isDark = isDark, accent = badgeColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .card3DShadow(cornerRadius = 18.dp, isDark = isDark, elevation = 10.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Database & Auto-Sync", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text(statusTitle, color = badgeColor, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                            syncState.lastSyncedEpochMs?.let { ts ->
                                Text("Last Synced: ${Formatters.formatDateTime(ts)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Surface(
                            color = badgeColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "${pendingCount}P / ${failedCount}F",
                                color = badgeColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Automatic Network Mode Status Banner (no manual toggle needed)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = (if (isOnline) SuccessGreen else WarningAmber).copy(alpha = 0.10f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                                contentDescription = null,
                                tint = if (isOnline) SuccessGreen else WarningAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isOnline) "Automatic Mode: Online" else "Automatic Mode: Offline",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    color = if (isOnline) SuccessGreen else WarningAmber
                                )
                                Text(
                                    text = if (isOnline) {
                                        "Saves locally and auto-syncs to Supabase in real time."
                                    } else {
                                        "Saves offline locally and auto-uploads when internet returns."
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Connect / Manage Supabase Database Option
                    Surface(
                        onClick = { showConnectDbDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(
                            1.dp,
                            if (supabaseConfigured) SuccessGreen.copy(alpha = 0.5f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("connect_database_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (supabaseConfigured) SuccessGreen else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (supabaseConfigured) Icons.Rounded.CloudDone else Icons.Rounded.AddLink,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (supabaseConfigured) "Supabase Database Connected" else "Connect Database",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.5.sp
                                )
                                Text(
                                    text = if (supabaseConfigured) {
                                        SupabaseConfig.displayHost().ifBlank { "Configured • Tap to update or disconnect" }
                                    } else {
                                        "Tap to enter Supabase Project URL & Publishable Key"
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = if (supabaseConfigured) "Manage" else "Connect",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }

                    if (!syncState.lastErrorMessage.isNullOrBlank()) {
                        Text(syncState.lastErrorMessage!!, color = DangerRed, fontSize = 11.5.sp)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onSyncNow,
                            modifier = Modifier.weight(1f).testTag("sync_now_button")
                        ) {
                            Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (supabaseConfigured) "Sync Now" else "Sync")
                        }
                        OutlinedButton(
                            onClick = { showSupabaseSqlDialog = true },
                            modifier = Modifier.weight(1f).testTag("supabase_sql_button")
                        ) {
                            Icon(Icons.Rounded.Storage, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("SQL Setup")
                        }
                    }
                    if (failedCount > 0) {
                        OutlinedButton(
                            onClick = onRetryFailedSync,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Retry Failed Items ($failedCount)")
                        }
                    }
                }
            }
        }

        // 2. Invoice Templates Studio Banner
        item {
            val isDark = isThemeDark()
            Surface(
                onClick = onOpenTemplatesStudio,
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                border = card3DBorder(isDark = isDark, accent = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .card3DShadow(cornerRadius = 18.dp, isDark = isDark, elevation = 10.dp)
                    .testTag("open_templates_studio_card")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Style, contentDescription = null, tint = Color.White)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("8 Invoice Templates Studio", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Default: ${InvoiceTemplateType.fromId(settings.defaultTemplateId).title} • Format: ${settings.paperFormat}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                }
            }
        }

        // 3. Appearance (Light / Dark / System Theme)
        item {
            val isDark = isThemeDark()
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                border = card3DBorder(isDark = isDark),
                modifier = Modifier
                    .fillMaxWidth()
                    .card3DShadow(cornerRadius = 18.dp, isDark = isDark, elevation = 10.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("App Theme", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("SYSTEM" to "System", "LIGHT" to "Light Mode", "DARK" to "Dark Mode").forEach { (mode, label) ->
                            FilterChip(
                                selected = settings.darkThemeMode == mode,
                                onClick = { onSaveSettings(settings.copy(darkThemeMode = mode)) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }

        // 4. Shop Profile & Billing Configuration
        item {
            val isDark = isThemeDark()
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                border = card3DBorder(isDark = isDark),
                modifier = Modifier
                    .fillMaxWidth()
                    .card3DShadow(cornerRadius = 18.dp, isDark = isDark, elevation = 10.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Shop Profile & Tax Details", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = {
                            logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) {
                            Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Pick Logo")
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = if (!logoUri.isNullOrBlank()) rememberAsyncImagePainter(logoUri) else painterResource(id = R.drawable.ic_app_logo),
                            contentDescription = "Shop Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(56.dp).clip(CircleShape).background(Color(0xFF0A3A8C))
                        )
                        Spacer(Modifier.width(12.dp))
                        OutlinedTextField(value = shopName, onValueChange = { shopName = it }, label = { Text("Shop Name") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = tagline, onValueChange = { tagline = it }, label = { Text("Tagline") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Shop Address") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = gstin, onValueChange = { gstin = it }, label = { Text("GSTIN (Optional)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = upiId, onValueChange = { upiId = it }, label = { Text("UPI ID (for QR)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = bankDetails, onValueChange = { bankDetails = it }, label = { Text("Bank Details (for Invoice)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = invoicePrefix, onValueChange = { invoicePrefix = it }, label = { Text("Invoice Prefix") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = nextNumberStr, onValueChange = { nextNumberStr = it }, label = { Text("Next #") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = defaultGstRateStr, onValueChange = { defaultGstRateStr = it }, label = { Text("GST %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.8f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Enable GST Billing by Default", fontSize = 13.5.sp)
                        Switch(checked = gstDefault, onCheckedChange = { gstDefault = it })
                    }
                    Button(
                        onClick = {
                            onSaveSettings(
                                settings.copy(
                                    shopName = shopName.ifBlank { "AR Billing" },
                                    tagline = tagline,
                                    phone = phone,
                                    email = email,
                                    address = address,
                                    gstin = gstin,
                                    upiId = upiId,
                                    bankDetails = bankDetails,
                                    invoicePrefix = invoicePrefix.ifBlank { "AR" },
                                    nextInvoiceNumber = nextNumberStr.toIntOrNull() ?: settings.nextInvoiceNumber,
                                    gstEnabledByDefault = gstDefault,
                                    defaultGstRate = defaultGstRateStr.toDoubleOrNull() ?: 18.0,
                                    logoUri = logoUri
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("save_shop_settings_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Shop Profile")
                    }
                }
            }
        }

        // 5. Staff Accounts & Role-Based Permissions
        item {
            val isDark = isThemeDark()
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                border = card3DBorder(isDark = isDark),
                modifier = Modifier
                    .fillMaxWidth()
                    .card3DShadow(cornerRadius = 18.dp, isDark = isDark, elevation = 10.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("Staff Accounts & Roles", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text("Active: ${activeStaff?.name ?: "Owner"} (${activeStaff?.role ?: "OWNER"})", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.primary)
                        }
                        FilledTonalButton(onClick = {
                            editingStaff = null
                            showStaffDialog = true
                        }) {
                            Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Staff")
                        }
                    }

                    staffAccounts.forEach { staff ->
                        val isCurrent = staff.id == activeStaff?.id
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${staff.name} (${staff.role})", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    val perms = buildList {
                                        if (staff.canCreateBill) add("Billing")
                                        if (staff.canManageInventory) add("Stock")
                                        if (staff.canManageCustomers) add("Customers")
                                        if (staff.canViewReports) add("Reports")
                                        if (staff.canManageSettings) add("Settings")
                                    }.joinToString(" • ")
                                    Text(perms, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (!isCurrent) {
                                    TextButton(onClick = {
                                        if (staff.pinHash.isNotBlank()) pinVerifyTarget = staff else onSelectActiveStaff(staff)
                                    }) { Text("Switch") }
                                }
                                IconButton(onClick = {
                                    editingStaff = staff
                                    showStaffDialog = true
                                }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit staff", modifier = Modifier.size(16.dp))
                                }
                                if (staff.role != "OWNER") {
                                    IconButton(onClick = { onDeleteStaff(staff.id) }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete staff", tint = DangerRed, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Backup & Optional Cloud Sync
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val json = onExportBackupJson()
                            val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
                            val file = File(dir, "AR_Mobile_Backup_${System.currentTimeMillis()}.json")
                            file.writeText(json)
                            QrAndShareHelper.shareFile(context, file, "application/json", "Export Shop JSON Backup")
                        }
                    },
                    modifier = Modifier.weight(1f).height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Backup JSON")
                }

                if (userEmail.isNullOrBlank()) {
                    Button(
                        onClick = onConnectGoogleSync,
                        modifier = Modifier.weight(1f).height(50.dp).testTag("connect_cloud_backup_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Cloud Backup")
                    }
                } else {
                    Button(
                        onClick = onSignOut,
                        colors = ButtonDefaults.buttonColors(containerColor = DangerRed, contentColor = Color.White),
                        modifier = Modifier.weight(1f).height(50.dp).testTag("sign_out_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Unlink Cloud")
                    }
                }
            }
        }
    }

    if (showStaffDialog) {
        StaffFormDialog(
            initial = editingStaff,
            onDismiss = { showStaffDialog = false },
            onSave = { staff ->
                onSaveStaff(staff)
                showStaffDialog = false
            }
        )
    }

    if (showConnectDbDialog) {
        var dbUrl by remember(currentSupabaseUrl) { mutableStateOf(currentSupabaseUrl) }
        var dbKey by remember { mutableStateOf("") }
        var showKey by remember { mutableStateOf(false) }
        var isTesting by remember { mutableStateOf(false) }
        var errorMsg by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { if (!isTesting) showConnectDbDialog = false },
            title = { Text("Connect Supabase Database") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter your Supabase Project URL and Publishable Key (sb_publishable_...) or Anon Key. Data saves locally offline and syncs automatically when online.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = dbUrl,
                        onValueChange = { dbUrl = it; errorMsg = null },
                        label = { Text("Supabase Project URL *") },
                        placeholder = { Text("https://xxxxx.supabase.co") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("supabase_url_input")
                    )
                    OutlinedTextField(
                        value = dbKey,
                        onValueChange = { dbKey = it; errorMsg = null },
                        label = { Text("Supabase Publishable / Anon Key *") },
                        placeholder = { Text("sb_publishable_... or eyJ...") },
                        singleLine = !showKey,
                        maxLines = if (showKey) 3 else 1,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showKey) "Hide key" else "Show key"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("supabase_key_input")
                    )
                    if (!errorMsg.isNullOrBlank()) {
                        Text(errorMsg!!, color = DangerRed, fontSize = 11.5.sp)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { showSupabaseSqlDialog = true },
                            enabled = !isTesting
                        ) {
                            Icon(Icons.Rounded.Storage, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("View SQL Script", fontSize = 12.sp)
                        }
                        if (hasSavedSupabase) {
                            TextButton(
                                onClick = {
                                    onDisconnectSupabase()
                                    showConnectDbDialog = false
                                },
                                enabled = !isTesting,
                                colors = ButtonDefaults.textButtonColors(contentColor = DangerRed)
                            ) {
                                Text("Disconnect", fontSize = 12.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        isTesting = true
                        errorMsg = null
                        onConnectSupabase(dbUrl, dbKey) { res ->
                            isTesting = false
                            if (res.isSuccess) {
                                showConnectDbDialog = false
                            } else {
                                errorMsg = res.exceptionOrNull()?.localizedMessage ?: "Connection failed"
                            }
                        }
                    },
                    enabled = !isTesting && dbUrl.isNotBlank() && dbKey.isNotBlank(),
                    modifier = Modifier.testTag("supabase_test_connect_button")
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Connecting...")
                    } else {
                        Text("Test & Connect")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showConnectDbDialog = false }, enabled = !isTesting) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showSupabaseSqlDialog) {
        AlertDialog(
            onDismissRequest = { showSupabaseSqlDialog = false },
            title = { Text("Supabase PostgreSQL Setup SQL") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Copy and run this SQL once in your Supabase Dashboard -> SQL Editor to create all 11 tables synced by AR Billing:",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                    ) {
                        Text(
                            text = SUPABASE_SCHEMA_SQL.trim(),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            modifier = Modifier
                                .padding(10.dp)
                                .verticalScroll(rememberScrollState())
                                .horizontalScroll(rememberScrollState())
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    clipboard.setText(AnnotatedString(SUPABASE_SCHEMA_SQL.trim()))
                    showSupabaseSqlDialog = false
                }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy SQL")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSupabaseSqlDialog = false }) { Text("Close") }
            }
        )
    }

    pinVerifyTarget?.let { target ->
        var pinInput by remember { mutableStateOf("") }
        var pinError by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { pinVerifyTarget = null },
            title = { Text("Enter PIN for ${target.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Default Owner PIN is 1234 unless changed.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it; pinError = false },
                        label = { Text("4-Digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        isError = pinError,
                        singleLine = true
                    )
                    if (pinError) Text("Incorrect PIN", color = DangerRed, fontSize = 12.sp)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (Formatters.hashPin(pinInput.trim()) == target.pinHash) {
                        onSelectActiveStaff(target)
                        pinVerifyTarget = null
                    } else {
                        pinError = true
                    }
                }) { Text("Unlock") }
            },
            dismissButton = { TextButton(onClick = { pinVerifyTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun StaffFormDialog(
    initial: StaffAccountEntity?,
    onDismiss: () -> Unit,
    onSave: (StaffAccountEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var role by remember { mutableStateOf(initial?.role ?: "STAFF") }
    var newPin by remember { mutableStateOf("") }
    var canBill by remember { mutableStateOf(initial?.canCreateBill ?: true) }
    var canInv by remember { mutableStateOf(initial?.canManageInventory ?: true) }
    var canCust by remember { mutableStateOf(initial?.canManageCustomers ?: true) }
    var canRep by remember { mutableStateOf(initial?.canViewReports ?: false) }
    var canSet by remember { mutableStateOf(initial?.canManageSettings ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Staff Account" else "Edit Staff Permissions") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Staff Name *") }, singleLine = true)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("OWNER", "MANAGER", "STAFF").forEach { r ->
                        FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r, fontSize = 11.sp) })
                    }
                }
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { newPin = it },
                    label = { Text(if (initial == null) "4-Digit PIN (Optional)" else "New PIN (leave blank to keep)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true
                )
                PermissionCheck("Create Bills & Invoices", canBill) { canBill = it }
                PermissionCheck("Manage Inventory & Purchases", canInv) { canInv = it }
                PermissionCheck("Manage Customers & Dues", canCust) { canCust = it }
                PermissionCheck("View Analytics & Reports", canRep) { canRep = it }
                PermissionCheck("Manage Shop Settings", canSet) { canSet = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        val pinHash = if (newPin.isNotBlank()) Formatters.hashPin(newPin.trim()) else (initial?.pinHash ?: "")
                        onSave(
                            (initial ?: StaffAccountEntity()).copy(
                                name = name.trim(),
                                role = role,
                                pinHash = pinHash,
                                canCreateBill = canBill,
                                canManageInventory = canInv,
                                canManageCustomers = canCust,
                                canViewReports = canRep,
                                canManageSettings = canSet
                            )
                        )
                    }
                },
                enabled = name.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun PermissionCheck(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label, fontSize = 12.5.sp)
    }
}
