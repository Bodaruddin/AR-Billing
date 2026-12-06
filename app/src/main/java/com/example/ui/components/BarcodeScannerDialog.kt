package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.util.Size
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun BarcodeScannerDialog(
    title: String = "Scan Barcode / IMEI",
    onDismiss: () -> Unit,
    onScanned: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var manualCode by remember { mutableStateOf("") }
    var torchEnabled by remember { mutableStateOf(false) }
    var hasFlash by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var boundProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    val deliveredFlag = remember { AtomicBoolean(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            launcher.launch(Manifest.permission.CAMERA)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { boundCamera?.cameraControl?.enableTorch(false) }
            runCatching { boundProvider?.unbindAll() }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close scanner")
                    }
                }

                Spacer(Modifier.height(12.dp))

                if (hasCameraPermission) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black),
                        contentAlignment = Alignment.Center
                    ) {
                        val reader = remember {
                            MultiFormatReader().apply {
                                setHints(
                                    mapOf(
                                        DecodeHintType.TRY_HARDER to true,
                                        DecodeHintType.POSSIBLE_FORMATS to listOf(
                                            BarcodeFormat.CODE_128,
                                            BarcodeFormat.CODE_39,
                                            BarcodeFormat.CODE_93,
                                            BarcodeFormat.EAN_13,
                                            BarcodeFormat.EAN_8,
                                            BarcodeFormat.UPC_A,
                                            BarcodeFormat.UPC_E,
                                            BarcodeFormat.ITF,
                                            BarcodeFormat.CODABAR,
                                            BarcodeFormat.QR_CODE,
                                            BarcodeFormat.DATA_MATRIX
                                        )
                                    )
                                )
                            }
                        }
                        val executor = remember { Executors.newSingleThreadExecutor() }

                        DisposableEffect(Unit) {
                            onDispose { executor.shutdown() }
                        }

                        AndroidView(
                            factory = { ctx ->
                                val previewView = PreviewView(ctx).apply {
                                    // COMPATIBLE (TextureView) avoids black/clipped frames inside Compose Dialogs
                                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                    scaleType = PreviewView.ScaleType.FILL_CENTER
                                }

                                previewView.setOnTouchListener { view, event ->
                                    if (event.action == MotionEvent.ACTION_UP) {
                                        view.performClick()
                                        val point = previewView.meteringPointFactory.createPoint(event.x, event.y)
                                        val action = FocusMeteringAction.Builder(point).build()
                                        boundCamera?.cameraControl?.startFocusAndMetering(action)
                                    }
                                    true
                                }

                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                cameraProviderFuture.addListener({
                                    try {
                                        val cameraProvider = cameraProviderFuture.get()
                                        boundProvider = cameraProvider

                                        val resolutionSelector = ResolutionSelector.Builder()
                                            .setResolutionStrategy(
                                                ResolutionStrategy(
                                                    Size(1280, 720),
                                                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                                )
                                            )
                                            .build()

                                        val preview = Preview.Builder()
                                            .setResolutionSelector(resolutionSelector)
                                            .build()
                                            .also { it.surfaceProvider = previewView.surfaceProvider }

                                        val analysis = ImageAnalysis.Builder()
                                            .setResolutionSelector(resolutionSelector)
                                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                            .build()

                                        analysis.setAnalyzer(executor) { imageProxy ->
                                            try {
                                                if (!deliveredFlag.get()) {
                                                    val code = decodeImageProxy(imageProxy, reader)
                                                    if (!code.isNullOrBlank() && deliveredFlag.compareAndSet(false, true)) {
                                                        ContextCompat.getMainExecutor(ctx).execute {
                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            onScanned(code.trim())
                                                        }
                                                    }
                                                }
                                            } finally {
                                                imageProxy.close()
                                            }
                                        }

                                        val selector = if (cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                                            CameraSelector.DEFAULT_BACK_CAMERA
                                        } else {
                                            CameraSelector.DEFAULT_FRONT_CAMERA
                                        }

                                        cameraProvider.unbindAll()
                                        val camera = cameraProvider.bindToLifecycle(
                                            lifecycleOwner,
                                            selector,
                                            preview,
                                            analysis
                                        )
                                        boundCamera = camera
                                        hasFlash = camera.cameraInfo.hasFlashUnit()
                                        cameraError = null
                                        previewView.post {
                                            val cx = previewView.width / 2f
                                            val cy = previewView.height / 2f
                                            if (cx > 0f && cy > 0f) {
                                                val pt = previewView.meteringPointFactory.createPoint(cx, cy)
                                                camera.cameraControl.startFocusAndMetering(
                                                    FocusMeteringAction.Builder(pt).build()
                                                )
                                            }
                                        }
                                    } catch (e: Exception) {
                                        cameraError = e.localizedMessage ?: "Unable to start camera preview"
                                    }
                                }, ContextCompat.getMainExecutor(ctx))

                                previewView
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        // Target viewfinder box
                        Box(
                            modifier = Modifier
                                .size(width = 236.dp, height = 112.dp)
                                .border(2.dp, Color(0xFF38BDF8), RoundedCornerShape(12.dp))
                        )

                        if (hasFlash) {
                            IconButton(
                                onClick = {
                                    val next = !torchEnabled
                                    torchEnabled = next
                                    boundCamera?.cameraControl?.enableTorch(next)
                                },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.5f))
                            ) {
                                Icon(
                                    imageVector = if (torchEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                                    contentDescription = "Toggle flashlight",
                                    tint = if (torchEnabled) Color(0xFFFACC15) else Color.White
                                )
                            }
                        }

                        Text(
                            text = "Align barcode inside box • Tap to focus",
                            color = Color.White,
                            fontSize = 11.sp,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }

                    if (!cameraError.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = cameraError!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "Camera permission is needed for live barcode & IMEI scanning.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = { launcher.launch(Manifest.permission.CAMERA) }) {
                                Text("Grant Camera Permission")
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                OutlinedTextField(
                    value = manualCode,
                    onValueChange = { manualCode = it },
                    label = { Text("Or enter Barcode / IMEI manually") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("manual_barcode_input")
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { if (manualCode.isNotBlank()) onScanned(manualCode.trim()) },
                        enabled = manualCode.isNotBlank(),
                        modifier = Modifier.testTag("confirm_barcode_button")
                    ) {
                        Text("Use Code")
                    }
                }
            }
        }
    }
}

private fun decodeImageProxy(imageProxy: ImageProxy, reader: MultiFormatReader): String? {
    val plane = imageProxy.planes.firstOrNull() ?: return null
    val srcW = imageProxy.width
    val srcH = imageProxy.height
    if (srcW <= 0 || srcH <= 0) return null

    // Extract contiguous Y-luminance bytes respecting rowStride and pixelStride
    val packedY = extractPackedLuminance(plane, srcW, srcH)
    val rotation = ((imageProxy.imageInfo.rotationDegrees % 360) + 360) % 360

    val (uprightBytes, uW, uH) = rotateLuminance(packedY, srcW, srcH, rotation)

    // Pass 1: Center crop of upright frame (targets the viewfinder strip and cuts background glare)
    val cropW = (uW * 0.84f).toInt().coerceAtLeast(1)
    val cropH = (uH * 0.52f).toInt().coerceAtLeast(1)
    val cropLeft = ((uW - cropW) / 2).coerceAtLeast(0)
    val cropTop = ((uH - cropH) / 2).coerceAtLeast(0)
    tryDecodeRegion(reader, uprightBytes, uW, uH, cropLeft, cropTop, cropW, cropH)?.let { return it }

    // Pass 2: Full upright frame
    tryDecodeRegion(reader, uprightBytes, uW, uH, 0, 0, uW, uH)?.let { return it }

    // Pass 3: 90-degree rotated frame for vertical barcodes
    val (rot90Bytes, rW, rH) = rotateLuminance(uprightBytes, uW, uH, 90)
    return tryDecodeRegion(reader, rot90Bytes, rW, rH, 0, 0, rW, rH)
}

private fun tryDecodeRegion(
    reader: MultiFormatReader,
    bytes: ByteArray,
    dataW: Int,
    dataH: Int,
    left: Int,
    top: Int,
    width: Int,
    height: Int
): String? {
    val source = PlanarYUVLuminanceSource(bytes, dataW, dataH, left, top, width, height, false)
    return try {
        val hybrid = BinaryBitmap(HybridBinarizer(source))
        reader.decodeWithState(hybrid).text?.takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        try {
            reader.reset()
            val hist = BinaryBitmap(GlobalHistogramBinarizer(source))
            reader.decodeWithState(hist).text?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    } finally {
        reader.reset()
    }
}

private fun extractPackedLuminance(
    plane: ImageProxy.PlaneProxy,
    width: Int,
    height: Int
): ByteArray {
    val buffer = plane.buffer
    buffer.rewind()
    val rowStride = plane.rowStride
    val pixelStride = plane.pixelStride
    val out = ByteArray(width * height)

    if (pixelStride == 1 && rowStride == width && buffer.remaining() >= width * height) {
        buffer.get(out)
        return out
    }

    val rowBuffer = ByteArray(rowStride)
    val limit = buffer.limit()
    for (row in 0 until height) {
        val rowStart = row * rowStride
        if (rowStart >= limit) break
        val available = (limit - rowStart).coerceAtMost(rowStride)
        buffer.position(rowStart)
        buffer.get(rowBuffer, 0, available)
        val outOffset = row * width
        if (pixelStride == 1) {
            System.arraycopy(rowBuffer, 0, out, outOffset, width.coerceAtMost(available))
        } else {
            for (col in 0 until width) {
                val idx = col * pixelStride
                if (idx < available) {
                    out[outOffset + col] = rowBuffer[idx]
                }
            }
        }
    }
    return out
}

private fun rotateLuminance(
    data: ByteArray,
    width: Int,
    height: Int,
    rotationDegrees: Int
): Triple<ByteArray, Int, Int> {
    return when (rotationDegrees) {
        90 -> {
            val rotated = ByteArray(data.size)
            for (y in 0 until height) {
                val srcRow = y * width
                val dstX = height - 1 - y
                for (x in 0 until width) {
                    rotated[x * height + dstX] = data[srcRow + x]
                }
            }
            Triple(rotated, height, width)
        }
        180 -> {
            val rotated = ByteArray(data.size)
            val total = width * height
            for (i in 0 until total) {
                rotated[total - 1 - i] = data[i]
            }
            Triple(rotated, width, height)
        }
        270 -> {
            val rotated = ByteArray(data.size)
            for (y in 0 until height) {
                val srcRow = y * width
                for (x in 0 until width) {
                    val dstY = width - 1 - x
                    rotated[dstY * height + y] = data[srcRow + x]
                }
            }
            Triple(rotated, height, width)
        }
        else -> Triple(data, width, height)
    }
}
