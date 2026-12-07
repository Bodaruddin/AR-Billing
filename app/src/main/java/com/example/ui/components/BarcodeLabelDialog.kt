package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.ProductEntity
import com.example.data.local.ShopSettingsEntity
import com.example.templates.*
import com.example.util.Formatters

@Composable
fun BarcodeLabelDialog(
    product: ProductEntity,
    settings: ShopSettingsEntity,
    onSaveBarcode: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var barcodeValue by remember(product.id) {
        mutableStateOf(
            product.barcode.ifBlank {
                product.sku.ifBlank { BarcodeLabelGenerator.generateEan13Code() }
            }
        )
    }
    var selectedPaper by remember(settings.paperFormat) {
        val savedPrinter = ThermalBluetoothPrinter.getSavedPrinter(context)
        mutableStateOf(
            if (savedPrinter.address != null) {
                if (savedPrinter.widthMm <= 60) PaperFormat.THERMAL_58MM else PaperFormat.THERMAL_80MM
            } else {
                PaperFormat.fromKey(settings.paperFormat)
            }
        )
    }
    var copies by remember { mutableStateOf(1) }
    var showPrintDialog by remember { mutableStateOf(false) }

    val previewBitmap: Bitmap? = remember(barcodeValue) {
        if (barcodeValue.isBlank()) null else BarcodeLabelGenerator.generateBarcodeBitmap(barcodeValue, 520, 140)
    }

    fun persistIfChanged() {
        val clean = barcodeValue.trim()
        if (clean.isNotEmpty() && clean != product.barcode) {
            onSaveBarcode(clean)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 20.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Barcode Generator & Print",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close barcode generator")
                    }
                }

                Spacer(Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Barcode input + Auto-Generate button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = barcodeValue,
                            onValueChange = { barcodeValue = it },
                            label = { Text("Barcode Value (EAN-13 / Code128)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("barcode_label_value_input")
                        )
                        FilledTonalButton(
                            onClick = { barcodeValue = BarcodeLabelGenerator.generateEan13Code() },
                            modifier = Modifier.height(54.dp).testTag("generate_new_barcode_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Generate", fontSize = 12.sp)
                        }
                    }

                    // Clean Barcode-Only Sticker Preview
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                            shadowElevation = 4.dp,
                            modifier = Modifier.widthIn(max = 310.dp).fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (previewBitmap != null) {
                                    Image(
                                        bitmap = previewBitmap.asImageBitmap(),
                                        contentDescription = "Generated barcode preview",
                                        contentScale = ContentScale.FillWidth,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(82.dp)
                                    )
                                }
                                Text(
                                    barcodeValue.ifBlank { "Enter or generate code" },
                                    fontSize = 13.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F172A)
                                )
                            }
                        }
                    }

                    // Paper / Label Format
                    Text("Label / Paper Size", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PaperFormat.entries.forEach { pf ->
                            FilterChip(
                                selected = selectedPaper == pf,
                                onClick = { selectedPaper = pf },
                                label = { Text(pf.shortLabel, fontSize = 11.5.sp) },
                                modifier = Modifier.testTag("barcode_paper_${pf.key}")
                            )
                        }
                    }

                    // Copies
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Copies: $copies", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalIconButton(
                                onClick = { if (copies > 1) copies-- },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Decrease copies", modifier = Modifier.size(16.dp))
                            }
                            listOf(1, 2, 5, 10).forEach { preset ->
                                FilterChip(
                                    selected = copies == preset,
                                    onClick = { copies = preset },
                                    label = { Text("$preset", fontSize = 11.sp) }
                                )
                            }
                            FilledTonalIconButton(
                                onClick = { if (copies < 60) copies++ },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Increase copies", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (barcodeValue.isNotBlank() && barcodeValue.trim() != product.barcode) {
                        OutlinedButton(
                            onClick = { persistIfChanged() },
                            modifier = Modifier.weight(0.9f).testTag("save_barcode_only_button")
                        ) {
                            Text("Save Code", fontSize = 12.sp, maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            persistIfChanged()
                            val pdf = BarcodeLabelGenerator.generateBarcodeLabelsPdf(
                                context = context,
                                barcodeValue = barcodeValue.trim(),
                                paperFormat = selectedPaper,
                                copies = copies
                            )
                            QrAndShareHelper.shareFile(context, pdf, "application/pdf", "Share Barcode Labels PDF")
                        },
                        enabled = barcodeValue.isNotBlank(),
                        modifier = Modifier.weight(1f).testTag("share_barcode_pdf_button")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF", fontSize = 12.sp, maxLines = 1)
                    }
                    Button(
                        onClick = {
                            persistIfChanged()
                            showPrintDialog = true
                        },
                        enabled = barcodeValue.isNotBlank(),
                        modifier = Modifier.weight(1.25f).testTag("print_barcode_label_button")
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Print Label", fontSize = 12.5.sp, maxLines = 1)
                    }
                }
            }
        }
    }

    if (showPrintDialog) {
        PrintOptionsDialog(
            title = "Print Barcode (${copies}x)",
            preferredFormat = selectedPaper,
            shopName = settings.shopName,
            onDismiss = { showPrintDialog = false },
            onBuildEscPosBytes = { widthMm, _ ->
                BarcodeLabelGenerator.buildNativeThermalBarcodeLabelsEscPos(
                    barcodeValue = barcodeValue.trim(),
                    widthMm = widthMm,
                    copies = copies
                )
            },
            onSystemPrint = {
                QrAndShareHelper.printAdaptivePdf(
                    context = context,
                    jobName = "Barcode_${barcodeValue.trim()}",
                    preferredFormat = selectedPaper
                ) { targetFormat ->
                    BarcodeLabelGenerator.generateBarcodeLabelsPdf(
                        context = context,
                        barcodeValue = barcodeValue.trim(),
                        paperFormat = targetFormat,
                        copies = copies
                    )
                }
            },
            onOpenPdfInApp = {
                val pdf = BarcodeLabelGenerator.generateBarcodeLabelsPdf(
                    context = context,
                    barcodeValue = barcodeValue.trim(),
                    paperFormat = selectedPaper,
                    copies = copies
                )
                QrAndShareHelper.openPdfInViewer(context, pdf)
            }
        )
    }
}
