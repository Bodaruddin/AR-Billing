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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.R
import com.example.data.local.ShopSettingsEntity
import com.example.data.local.StaffAccountEntity
import com.example.data.local.SyncQueueEntity
import com.example.data.remote.SyncSummaryState
import com.example.data.remote.SyncVisualStatus
import com.example.templates.InvoiceTemplateType
import com.example.templates.QrAndShareHelper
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
    manualOffline: Boolean,
    staffAccounts: List<StaffAccountEntity>,
    activeStaff: StaffAccountEntity?,
    userEmail: String?,
    onSaveSettings: (ShopSettingsEntity) -> Unit,
    onOpenTemplatesStudio: () -> Unit,
    onSyncNow: () -> Unit,
    onRetryFailedSync: () -> Unit,
    onToggleOfflineSimulation: (Boolean) -> Unit,
    onSaveStaff: (StaffAccountEntity) -> Unit,
    onDeleteStaff: (String) -> Unit,
    onSelectActiveStaff: (StaffAccountEntity) -> Unit,
    onExportBackupJson: suspend () -> String,
    onConnectGoogleSync: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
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
                text = if (!userEmail.isNullOrBlank()) "Cloud Synced: $userEmail" else "Device Mode • No login required",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 1. Online / Offline Sync Center
        item {
            val (badgeColor, statusTitle) = when (syncState.status) {
                SyncVisualStatus.ONLINE_SYNCED -> SuccessGreen to "Online & Cloud Synced"
                SyncVisualStatus.LOCAL_ONLY -> Color(0xFF0D9488) to "Local Device Storage Active (Optional Cloud Backup)"
                SyncVisualStatus.OFFLINE -> WarningAmber to "Offline Mode (Local SQLite Active)"
                SyncVisualStatus.SYNCING -> MaterialTheme.colorScheme.primary to "Syncing with Cloud..."
                SyncVisualStatus.SYNC_ERROR -> DangerRed to "Sync Error (Retrying Automatically)"
            }
            val pendingCount = syncQueue.count { it.status == "PENDING" }
            val failedCount = syncQueue.count { it.status == "FAILED" }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Online & Offline Sync Center", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Offline Mode Simulation", fontWeight = FontWeight.Medium, fontSize = 13.5.sp)
                            Text("Test local-only billing & queued auto-sync", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = manualOffline,
                            onCheckedChange = onToggleOfflineSimulation,
                            modifier = Modifier.testTag("offline_simulation_switch")
                        )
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
                            Text("Sync Now")
                        }
                        if (failedCount > 0) {
                            OutlinedButton(
                                onClick = onRetryFailedSync,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Retry Failed ($failedCount)")
                            }
                        }
                    }
                }
            }
        }

        // 2. Invoice Templates Studio Banner
        item {
            Surface(
                onClick = onOpenTemplatesStudio,
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth().testTag("open_templates_studio_card")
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
                        Text("8 Invoice Templates Studio", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Default: ${InvoiceTemplateType.fromId(settings.defaultTemplateId).title} • Format: ${settings.paperFormat}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                }
            }
        }

        // 3. Appearance (Light / Dark / System Theme)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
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
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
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
                            painter = if (!logoUri.isNullOrBlank()) rememberAsyncImagePainter(logoUri) else painterResource(id = R.drawable.ic_launcher_art_1796554418545),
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
                                    shopName = shopName.ifBlank { "AR Mobile Shop" },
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
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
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
