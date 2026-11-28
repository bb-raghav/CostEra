package com.costera.app.ui.screens

import android.Manifest
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.view.LifecycleCameraController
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
import androidx.camera.view.PreviewView
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

@Composable
fun ScannerScreen(onManualSearch: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var barcodeValue by remember { mutableStateOf<String?>(null) }
    var flashEnabled by remember { mutableStateOf(false) }
    val permissionRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasPermission = it
    }
    val flashTint by animateColorAsState(
        targetValue = if (flashEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(150),
        label = "scannerFlashTint"
    )
    val cameraController = remember(context) {
        LifecycleCameraController(context).apply { cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA }
    }

    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("Scan a product", style = MaterialTheme.typography.headlineSmall)
            Text("Center a barcode in the frame.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!hasPermission) {
            MessagePanel(
                "Camera access is off",
                "Allow camera access to scan a barcode, or search by name."
            )
            Button(onClick = { permissionRequest.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
            OutlinedButton(onClick = onManualSearch) { Text("Search by name") }
        } else {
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
                Surface(modifier = Modifier.size(250.dp, 170.dp), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.08f), border = androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary)) {}
                BarcodeFeedback(
                    barcodeValue,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp)
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = {
                    flashEnabled = !flashEnabled
                    cameraController.enableTorch(flashEnabled)
                }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.FlashlightOn, contentDescription = null, tint = flashTint)
                    Spacer(Modifier.width(8.dp))
                    Text(if (flashEnabled) "Flash on" else "Flash")
                }
                Button(onClick = onManualSearch, modifier = Modifier.weight(1f)) { Text("Search by name") }
            }
            Text(
                "Hold the barcode inside the frame. Detected codes appear here; catalog lookup isn’t connected yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    DisposableEffect(hasPermission, lifecycleOwner) {
        if (hasPermission) {
            val executor = Executors.newSingleThreadExecutor()
            val scanner = BarcodeScanning.getClient()
            cameraController.setImageAnalysisAnalyzer(executor) { imageProxy ->
                val mediaImage = imageProxy.image
                if (mediaImage == null) {
                    imageProxy.close()
                } else {
                    val input = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                    scanner.process(input)
                        .addOnSuccessListener { barcodes ->
                            val value = barcodes.firstOrNull()?.rawValue
                            if (!value.isNullOrBlank()) barcodeValue = value
                        }
                        .addOnCompleteListener { imageProxy.close() }
                }
            }
            cameraController.bindToLifecycle(lifecycleOwner)
            onDispose {
                cameraController.clearImageAnalysisAnalyzer()
                cameraController.unbind()
                scanner.close()
                executor.shutdown()
            }
        } else {
            onDispose { }
        }
    }
}

@Composable
private fun BarcodeFeedback(value: String?, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = value != null,
        modifier = modifier,
        enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 5 },
        exit = fadeOut(tween(120))
    ) {
        value?.let {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface) {
                Text("Barcode detected: $it", Modifier.padding(14.dp), color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}
