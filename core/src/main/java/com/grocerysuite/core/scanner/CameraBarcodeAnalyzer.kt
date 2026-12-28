package com.grocerysuite.core.scanner

import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.atomic.AtomicInteger

/**
 * CameraX analyzer with bundled ML Kit barcode scanning. Tuned for the
 * Snapdragon 652 / 3 GB tablet: 720p target, every 3rd frame, 1.5 s cooldown,
 * close every ImageProxy on all paths.
 */
class CameraBarcodeAnalyzer(
    private val onCode: (String) -> Unit
) : ImageAnalysis.Analyzer {
    private val scanner = BarcodeScanning.getClient(
        BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_UPC_A,
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_EAN_8,
                Barcode.FORMAT_CODE_128,
                Barcode.FORMAT_CODE_39,
                Barcode.FORMAT_ITF
            )
            .build()
    )
    private val frameCounter = AtomicInteger(0)

    @Volatile
    private var lastDetectionMs = 0L

    @Volatile
    private var lastCode = ""

    @ExperimentalGetImage
    override fun analyze(imageProxy: ImageProxy) {
        val count = frameCounter.incrementAndGet()
        if (count % 3 != 0) {
            imageProxy.close()
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastDetectionMs < COOLDOWN_MS) {
            imageProxy.close()
            return
        }
        val media = imageProxy.image
        if (media == null) {
            imageProxy.close()
            return
        }
        val input = InputImage.fromMediaImage(media, imageProxy.imageInfo.rotationDegrees)
        scanner.process(input)
            .addOnSuccessListener { barcodes ->
                val barcode = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() } ?: return@addOnSuccessListener
                val normalized = BarcodeNormalizer.normalize(
                    barcode.rawValue,
                    isEan13 = barcode.format == Barcode.FORMAT_EAN_13
                ) ?: return@addOnSuccessListener
                val t = System.currentTimeMillis()
                if (normalized != lastCode || t - lastDetectionMs > COOLDOWN_MS * 2) {
                    lastCode = normalized
                    lastDetectionMs = t
                    onCode(normalized)
                }
            }
            .addOnFailureListener {
                // Ignore transient decode failures; continue analyzing frames.
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    }

    companion object {
        private const val COOLDOWN_MS = 1500L
    }
}
