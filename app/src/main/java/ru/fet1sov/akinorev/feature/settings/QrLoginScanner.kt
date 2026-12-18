package ru.fet1sov.akinorev.feature.settings

import android.annotation.SuppressLint
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun QrLoginScanner(
    onTokenDetected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scanner = rememberScanner()
    val scanning = remember { AtomicBoolean(false) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose { analysisExecutor.shutdownNow() }
    }

    AndroidView(
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply {
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            }
            val providerFuture = ProcessCameraProvider.getInstance(ctx)
            val mainExecutor = ContextCompat.getMainExecutor(ctx)
            providerFuture.addListener({
                val provider = runCatching { providerFuture.get() }.getOrNull() ?: return@addListener
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(analysisExecutor) { proxy ->
                    processFrame(proxy, scanner, scanning) { value -> onTokenDetected(value) }
                }
                provider.unbindAll()
                runCatching {
                    provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis,
                    )
                }
            }, mainExecutor)
            previewView
        },
        modifier = modifier.fillMaxSize(),
    )
}

@SuppressLint("UnsafeOptInUsageError")
private fun processFrame(
    proxy: ImageProxy,
    scanner: BarcodeScanner,
    scanning: AtomicBoolean,
    onToken: (String) -> Unit,
) {
    if (scanning.get()) {
        proxy.close()
        return
    }
    val media = proxy.image
    if (media == null) {
        proxy.close()
        return
    }
    val input = InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees)
    scanner.process(input)
        .addOnSuccessListener { barcodes ->
            barcodes.forEach { barcode ->
                val token = parseQrToken(barcode.rawValue)
                if (token != null) {
                    scanning.set(true)
                    onToken(token)
                }
            }
        }
        .addOnCompleteListener {
            proxy.close()
        }
}

private fun parseQrToken(raw: String?): String? {
    val value = raw?.trim().orEmpty()
    if (value.isEmpty()) return null
    val tokenRegex = Regex("[A-Za-z0-9_-]{20,128}")
    if (tokenRegex.matches(value)) return value
    val embedded = Regex("[?&#]token=([A-Za-z0-9_-]{20,128})").find(value)
    return embedded?.groupValues?.getOrNull(1)
}

@Composable
private fun rememberScanner(): BarcodeScanner {
    val holder = remember { ScannerHolder(BarcodeScanning.getClient()) }
    DisposableEffect(Unit) {
        onDispose { holder.close() }
    }
    return holder.scanner
}

private class ScannerHolder(val scanner: BarcodeScanner) {
    fun close() {
        scanner.close()
    }
}