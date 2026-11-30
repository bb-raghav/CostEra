package com.costera.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.costera.app.domain.BarcodeFormatLabel
import com.costera.app.domain.BarcodeResultGate
import com.costera.app.domain.BarcodeScanResult
import com.costera.app.data.FoodProductLookup
import com.costera.app.ui.components.OpenFoodFactsProductContent
import com.costera.app.data.OpenFoodFactsRepository
import com.costera.app.data.ProductLookupResult
import com.costera.app.ui.theme.CosteraRecoveredVisuals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

@ExperimentalGetImage
@Composable
fun ScannerScreen(
    onManualSearch: () -> Unit,
    onBarcodeScanned: (BarcodeScanResult) -> Unit = {},
    onProductFound: (FoodProductLookup) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var scanResult by remember { mutableStateOf<BarcodeScanResult?>(null) }
    var lookupResult by remember { mutableStateOf<ProductLookupResult?>(null) }
    var lookupLoading by remember { mutableStateOf(false) }
    val lookupRepository = remember { OpenFoodFactsRepository() }
    var scanError by remember { mutableStateOf<String?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var flashEnabled by remember { mutableStateOf(false) }
    val resultGate = remember { BarcodeResultGate() }
    val permissionRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasPermission = it
        if (!it) scanError = "Camera permission was denied. You can allow it in Settings or search by name."
        else scanError = null
    }
    val flashTint by animateColorAsState(
        targetValue = if (flashEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(150),
        label = "scannerFlashTint"
    )
    LaunchedEffect(scanResult?.value) {
        val barcode = scanResult?.value ?: return@LaunchedEffect
        lookupLoading = true
        lookupResult = withContext(Dispatchers.IO) { lookupRepository.lookup(barcode) }
        lookupLoading = false
        (lookupResult as? ProductLookupResult.Found)?.let { onProductFound(it.product) }
    }
    val cameraController = remember(context) {
        LifecycleCameraController(context).apply { cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA }
    }

    CosteraRecoveredVisuals {
        Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("Scan a product", style = MaterialTheme.typography.headlineSmall)
            Text("Center a retail barcode in the frame.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!hasPermission) {
            MessagePanel("Camera access is off", scanError ?: "Allow camera access to scan a barcode, or search by name.")
            Button(onClick = { permissionRequest.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
            OutlinedButton(onClick = onManualSearch) { Text("Search by name") }
        } else {
            cameraError?.let { MessagePanel("Camera unavailable", it) }
            Box(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(min = 260.dp, max = 430.dp), contentAlignment = Alignment.Center) {
                AndroidView(
                    factory = { viewContext ->
                        PreviewView(viewContext).apply {
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            controller = cameraController
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    modifier = Modifier.size(250.dp, 170.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.08f),
                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                ) {}
                scanResult?.let { result ->
                    ScanSuccess(
                        result = result,
                        loading = lookupLoading,
                        lookup = lookupResult,
                        onScanAgain = {
                            resultGate.reset()
                            scanResult = null
                            lookupResult = null
                            scanError = null
                        },
                        modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp)
                    )
                }
            }
            if (scanResult == null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = {
                        if (cameraController.cameraInfo?.hasFlashUnit() == true) {
                            flashEnabled = !flashEnabled
                            cameraController.enableTorch(flashEnabled)
                        } else scanError = "This camera does not have a flashlight."
                    }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.FlashlightOn, contentDescription = null, tint = flashTint)
                        Spacer(Modifier.width(8.dp))
                        Text(if (flashEnabled) "Flash on" else "Flash")
                    }
                    Button(onClick = onManualSearch, modifier = Modifier.weight(1f)) { Text("Search by name") }
                }
                Text(scanError ?: "Supports EAN-13, EAN-8, UPC-A, UPC-E and QR codes.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        }
    }

    DisposableEffect(hasPermission, lifecycleOwner, scanResult) {
        if (hasPermission && scanResult == null) {
            val executor = Executors.newSingleThreadExecutor()
            val options = BarcodeScannerOptions.Builder().setBarcodeFormats(
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_EAN_8,
                Barcode.FORMAT_UPC_A,
                Barcode.FORMAT_UPC_E,
                Barcode.FORMAT_QR_CODE
            ).build()
            val scanner: BarcodeScanner = BarcodeScanning.getClient(options)
            try {
                cameraController.setImageAnalysisAnalyzer(executor) { imageProxy ->
                    val mediaImage = imageProxy.image
                    if (mediaImage == null || scanResult != null) {
                        imageProxy.close()
                    } else {
                        val input = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                        scanner.process(input)
                            .addOnSuccessListener(ContextCompat.getMainExecutor(context)) { barcodes ->
                                val detected = barcodes.firstNotNullOfOrNull { barcode ->
                                    val format = BarcodeFormatLabel.fromMlKit(barcode.format)
                                    resultGate.accept(barcode.rawValue, format)
                                }
                                if (detected != null) {
                                    scanResult = detected
                                    scanError = null
                                    onBarcodeScanned(detected)
                                }
                            }
                            .addOnFailureListener(ContextCompat.getMainExecutor(context)) {
                                scanError = "Could not read that frame. Keep the barcode in focus and try again."
                            }
                            .addOnCompleteListener { imageProxy.close() }
                    }
                }
                cameraController.bindToLifecycle(lifecycleOwner)
            } catch (_: Exception) {
                cameraError = "The camera could not be started on this device."
            }
            onDispose {
                cameraController.clearImageAnalysisAnalyzer()
                cameraController.unbind()
                scanner.close()
                executor.shutdown()
                flashEnabled = false
            }
        } else onDispose { }
    }
}

@Composable
private fun ScanSuccess(result: BarcodeScanResult, loading: Boolean, lookup: ProductLookupResult?, onScanAgain: () -> Unit, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = true,
        modifier = modifier,
        enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 5 },
        exit = fadeOut(tween(120))
    ) {
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Barcode captured", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                Text("${result.format.label}: ${result.value}", color = MaterialTheme.colorScheme.onSurface)
                when {
                    loading -> CircularProgressIndicator()
                    lookup is ProductLookupResult.Found -> OpenFoodFactsProductContent(lookup.product, lookup.incomplete)
                    lookup == ProductLookupResult.NotFound -> Text("No Open Facts database has a record for this barcode.", style = MaterialTheme.typography.bodySmall)
                    lookup == ProductLookupResult.InvalidBarcode -> Text("This barcode is not valid for product lookup.", style = MaterialTheme.typography.bodySmall)
                    lookup is ProductLookupResult.NetworkUnavailable -> Text("Could not reach Open Food Facts. Check your connection and try again.", style = MaterialTheme.typography.bodySmall)
                    lookup is ProductLookupResult.ApiError -> Text(lookup.message ?: "The product database is temporarily unavailable.", style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = onScanAgain) { Text("Scan another product") }
            }
        }
    }
}



