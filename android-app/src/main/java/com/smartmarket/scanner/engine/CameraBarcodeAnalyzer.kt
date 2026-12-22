package com.smartmarket.scanner.engine
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.atomic.AtomicBoolean
class CameraBarcodeAnalyzer(private val scanner:BarcodeScanner,private val onCodes:(List<ScanCode>)->Unit,private val onFailure:(Exception)->Unit={}):ImageAnalysis.Analyzer{
 private val processing=AtomicBoolean(false)
 override fun analyze(imageProxy:ImageProxy){
  if(!processing.compareAndSet(false,true)){imageProxy.close();return}
  val mediaImage=imageProxy.image
  if(mediaImage==null){processing.set(false);imageProxy.close();return}
  scanner.process(InputImage.fromMediaImage(mediaImage,imageProxy.imageInfo.rotationDegrees))
   .addOnSuccessListener{results->onCodes(results.mapNotNull{item->item.rawValue?.let{ScanCode(it,item.format.toString())}})}
   .addOnFailureListener(onFailure)
   .addOnCompleteListener{processing.set(false);imageProxy.close()}
 }
}
data class ScanCode(val rawValue:String,val format:String)