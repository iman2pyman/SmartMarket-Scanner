package com.smartmarket.scanner
import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.smartmarket.scanner.engine.CameraBarcodeAnalyzer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class ScannerActivity:AppCompatActivity(){
 private val executor=Executors.newSingleThreadExecutor()
 private val handled=AtomicBoolean(false)
 private lateinit var previewView:PreviewView
 private val permission=registerForActivityResult(ActivityResultContracts.RequestPermission()){granted->if(granted)startCamera()else{setResult(RESULT_CANCELED);finish()}}
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState)
  val root=FrameLayout(this);previewView=PreviewView(this);root.addView(previewView,FrameLayout.LayoutParams(-1,-1))
  root.addView(TextView(this).apply{text="بارکد را مقابل دوربین قرار دهید";textSize=18f;setTextColor(0xffffffff.toInt());setPadding(24,48,24,24);setBackgroundColor(0x99000000.toInt())},FrameLayout.LayoutParams(-1,-2))
  setContentView(root)
  if(ContextCompat.checkSelfPermission(this,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)startCamera()else permission.launch(Manifest.permission.CAMERA)
 }
 private fun startCamera(){
  val future=ProcessCameraProvider.getInstance(this)
  future.addListener({
   val provider=future.get()
   val preview=Preview.Builder().build().also{it.setSurfaceProvider(previewView.surfaceProvider)}
   val analysis=ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
   val scanner=BarcodeScanning.getClient()
   analysis.setAnalyzer(executor,CameraBarcodeAnalyzer(scanner,{codes->
    val code=codes.firstOrNull()?.rawValue?:return@CameraBarcodeAnalyzer
    if(handled.compareAndSet(false,true))runOnUiThread{setResult(RESULT_OK,intent.putExtra(EXTRA_BARCODE,code));provider.unbindAll();finish()}
   },{handled.set(false)}))
   try{provider.unbindAll();provider.bindToLifecycle(this,CameraSelector.DEFAULT_BACK_CAMERA,preview,analysis)}catch(_:Exception){setResult(RESULT_CANCELED);finish()}
  },ContextCompat.getMainExecutor(this))
 }
 override fun onDestroy(){super.onDestroy();executor.shutdown()}
 companion object{const val EXTRA_BARCODE="scanned_barcode"}
}