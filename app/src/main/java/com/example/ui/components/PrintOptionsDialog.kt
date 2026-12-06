package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.templates.PairedPrinterDevice
import com.example.templates.PaperFormat
import com.example.templates.ThermalBluetoothPrinter
import kotlinx.coroutines.launch

@Composable
fun PrintOptionsDialog(
    title: String,
    preferredFormat: PaperFormat,
    shopName: String,
    onDismiss: () -> Unit,
    onBuildEscPosBytes: (widthMm: Int, useImageMode: Boolean) -> ByteArray,
    onSystemPrint: () -> Unit,
    onOpenPdfInApp: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val savedPrefs = remember { ThermalBluetoothPrinter.getSavedPrinter(context) }
    var hasBtPermission by remember { mutableStateOf(ThermalBluetoothPrinter.hasBluetoothPermission(context)) }
    var pairedPrinters by remember { mutableStateOf<List<PairedPrinterDevice>>(emptyList()) }
    var btStatusError by remember { mutableStateOf<String?>(null) }
    var selectedAddress by remember { mutableStateOf(savedPrefs.address) }
    var selectedName by remember { mutableStateOf(savedPrefs.name) }
    var widthMm by remember(preferredFormat) {
        mutableStateOf(
            when (preferredFormat) {
                PaperFormat.THERMAL_80MM -> 80
                PaperFormat.THERMAL_58MM -> 58
                else -> savedPrefs.widthMm
            }
        )
    }
    var useImageMode by remember { mutableStateOf(savedPrefs.useImageMode) }
    var isPrinting by remember { mutableStateOf(false) }

    fun refreshPairedList() {
        val result = ThermalBluetoothPrinter.getPairedPrinters(context)
        result.onSuccess { list ->
            pairedPrinters = list
            btStatusError = null
            if (selectedAddress == null && list.isNotEmpty()) {
                selectedAddress = list.first().address
                selectedName = list.first().name
            }
        }.onFailure { err ->
            pairedPrinters = emptyList()
            btStatusError = err.localizedMessage
        }
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasBtPermission = granted || ThermalBluetoothPrinter.hasBluetoothPermission(context)
        if (hasBtPermission) {
            refreshPairedList()
        } else {
            btStatusError = "Bluetooth permission denied. Allow Nearby Devices in App Settings."
        }
    }

    LaunchedEffect(hasBtPermission) {
        if (hasBtPermission) {
            refreshPairedList()
        }
    }

    fun sendToSelectedPrinter(isTestPrint: Boolean) {
        val addr = selectedAddress
        val name = selectedName ?: "Thermal Printer"
        if (addr.isNullOrBlank()) {
            btStatusError = "Please select your paired Bluetooth printer (e.g. EX58P) below."
            return
        }
        ThermalBluetoothPrinter.savePrinter(context, addr, name, widthMm, useImageMode)
        isPrinting = true
        btStatusError = null
        scope.launch {
            val bytesResult = runCatching {
                if (isTestPrint) {
                    ThermalBluetoothPrinter.buildTestPrintBytes(shopName, widthMm)
                } else {
                    onBuildEscPosBytes(widthMm, useImageMode)
                }
            }
            val sendResult = bytesResult.fold(
                onSuccess = { bytes -> ThermalBluetoothPrinter.sendBytesToPrinter(context, addr, bytes) },
                onFailure = { Result.failure(it) }
            )
            isPrinting = false
            sendResult.onSuccess {
                Toast.makeText(context, "Printed on $name", Toast.LENGTH_SHORT).show()
                if (!isTestPrint) onDismiss()
            }.onFailure { err ->
                btStatusError = err.localizedMessage ?: "Failed to print"
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "Direct Bluetooth POS & Standard Print",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close print options")
                    }
                }

                // Direct Bluetooth Thermal Printer Section
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Bluetooth, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text("Bluetooth Thermal Printer", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                IconButton(
                                    onClick = {
                                        if (!hasBtPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                            btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                                        } else {
                                            refreshPairedList()
                                        }
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh paired Bluetooth printers", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Rounded.SettingsBluetooth, contentDescription = "Open phone Bluetooth settings", modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        // Roll Width + HD Mode
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = widthMm == 58,
                                onClick = { widthMm = 58 },
                                label = { Text("58mm (2\")", fontSize = 11.5.sp) },
                                modifier = Modifier.testTag("bt_width_58mm")
                            )
                            FilterChip(
                                selected = widthMm == 80,
                                onClick = { widthMm = 80 },
                                label = { Text("80mm (3\")", fontSize = 11.5.sp) },
                                modifier = Modifier.testTag("bt_width_80mm")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("HD Graphics Print Mode", fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    if (useImageMode) "Prints exact receipt image & ₹ symbol" else "Fast hardware POS font + UPI QR (Recommended)",
                                    fontSize = 10.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = useImageMode, onCheckedChange = { useImageMode = it })
                        }

                        if (!hasBtPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Button(
                                onClick = { btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT) },
                                modifier = Modifier.fillMaxWidth().testTag("grant_bluetooth_button")
                            ) {
                                Icon(Icons.Rounded.BluetoothSearching, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Allow Bluetooth Printer Access")
                            }
                        } else if (pairedPrinters.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                pairedPrinters.forEach { dev ->
                                    val selected = selectedAddress == dev.address
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                selectedAddress = dev.address
                                                selectedName = dev.name
                                                ThermalBluetoothPrinter.savePrinter(context, dev.address, dev.name, widthMm, useImageMode)
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Icon(
                                                    Icons.Rounded.Print,
                                                    contentDescription = null,
                                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Column {
                                                    Text(dev.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                                    Text(dev.address, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                            if (selected) {
                                                Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected printer", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (btStatusError == null) {
                            Text(
                                "No paired printers found. Tap Bluetooth icon above to pair your printer (e.g. EX58P).",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (!btStatusError.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f)
                            ) {
                                Text(
                                    text = btStatusError!!,
                                    color = MaterialTheme.colorScheme.error,
                                    fontSize = 11.5.sp,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { sendToSelectedPrinter(isTestPrint = true) },
                                enabled = !isPrinting && !selectedAddress.isNullOrBlank(),
                                modifier = Modifier.weight(0.9f).testTag("bt_test_print_button")
                            ) {
                                Text("Test", fontSize = 12.sp)
                            }
                            Button(
                                onClick = { sendToSelectedPrinter(isTestPrint = false) },
                                enabled = !isPrinting && !selectedAddress.isNullOrBlank(),
                                modifier = Modifier.weight(1.8f).testTag("bt_direct_print_button")
                            ) {
                                if (isPrinting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Printing...", fontSize = 12.5.sp)
                                } else {
                                    Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (!selectedName.isNullOrBlank()) "Print on ${selectedName!!.take(12)}" else "Print Bluetooth",
                                        fontSize = 12.5.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Alternative Print Methods (System Print + Open PDF)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onSystemPrint()
                        },
                        modifier = Modifier.weight(1f).testTag("system_print_button")
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("System Print", fontSize = 12.sp, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenPdfInApp()
                        },
                        modifier = Modifier.weight(1f).testTag("open_pdf_print_app_button")
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("PDF App", fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}
