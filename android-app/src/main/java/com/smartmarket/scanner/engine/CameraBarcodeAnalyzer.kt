package com.smartmarket.scanner.engine

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.common.InputImage

/** On-device ML Kit analyzer. Caller owns/closes the scanner and binds this to CameraX. */
class CameraBarcodeAnalyzer(
    private val scanner: BarcodeScanner,
    private val onCodes: (List<ScanCode>) -> Unit,
    private val onFailure: (Exception) -> Unit = {}
) : ImageAnalysis.Analyzer {
    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage == null) { imageProxy.close(); return }
        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        scanner.process(image)
            .addOnSuccessListener { results ->
                onCodes(results.mapNotNull { item ->
                    val raw = item.rawValue ?: return@mapNotNull null
                    ScanCode(raw, item.format.toString())
                })
            }
            .addOnFailureListener(onFailure)
            .addOnCompleteListener { imageProxy.close() }
    }
}

data class ScanCode(val rawValue: String, val format: String)