package com.smartmarket.scanner

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.MotionEvent
import android.view.Gravity
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import android.util.Size
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.activity.result.contract.ActivityResultContracts
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.smartmarket.scanner.engine.CameraBarcodeAnalyzer
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class ScannerActivity:AppCompatActivity(){
 private val executor=Executors.newSingleThreadExecutor()
 private val handled=AtomicBoolean(false)
 private lateinit var previewView:PreviewView
 private var torchOn=false
 private var camera:androidx.camera.core.Camera?=null
 private lateinit var torchButton:Button
 private val permission=registerForActivityResult(ActivityResultContracts.RequestPermission()){granted->if(granted)startCamera()else{setResult(RESULT_CANCELED);finish()}}
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState)
  val root=FrameLayout(this)
  previewView=PreviewView(this).apply{implementationMode=PreviewView.ImplementationMode.PERFORMANCE;scaleType=PreviewView.ScaleType.FILL_CENTER}
  root.addView(previewView,FrameLayout.LayoutParams(-1,-1))
  val hint=TextView(this).apply{text="بارکد را داخل کادر بگیرید\nبرای فوکوس دقیق‌تر روی بارکد ضربه بزنید";textSize=16f;setTextColor(0xffffffff.toInt());setPadding(24,28,24,28);setBackgroundColor(0xaa10231f.toInt());gravity=Gravity.CENTER}
  root.addView(hint,FrameLayout.LayoutParams(-1,-2,Gravity.TOP))
  val frame=TextView(this).apply{text="┌──────────────────────┐\n│                                      │\n└──────────────────────┘";textSize=25f;gravity=Gravity.CENTER;setTextColor(0xff35e0a4.toInt());isClickable=false}
  root.addView(frame,FrameLayout.LayoutParams(-1,180,Gravity.CENTER))
  torchButton=Button(this).apply{text="چراغ‌قوه";isAllCaps=false;setOnClickListener{camera?.let{cam->torchOn=!torchOn;cam.cameraControl.enableTorch(torchOn);text=if(torchOn)"خاموش کردن چراغ" else "چراغ‌قوه"}}}
  root.addView(torchButton,FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM).apply{setMargins(32,12,32,28)})
  setContentView(root)
  previewView.setOnTouchListener{_,event->
   if(event.action==MotionEvent.ACTION_UP){
    val point=previewView.meteringPointFactory.createPoint(event.x,event.y)
    val action=FocusMeteringAction.Builder(point,FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE).setAutoCancelDuration(3,TimeUnit.SECONDS).build()
    camera?.cameraControl?.startFocusAndMetering(action)
   }
   true
  }
  if(ContextCompat.checkSelfPermission(this,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)startCamera()else permission.launch(Manifest.permission.CAMERA)
 }
 private fun startCamera(){
  val future=ProcessCameraProvider.getInstance(this)
  future.addListener({
   try{
    val provider=future.get()
    val preview=Preview.Builder().build().also{it.setSurfaceProvider(previewView.surfaceProvider)}
    val resolution=ResolutionSelector.Builder().setResolutionStrategy(ResolutionStrategy(Size(1280,720),ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)).build()
    val analysis=ImageAnalysis.Builder().setResolutionSelector(resolution).setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
    val scanner=BarcodeScanning.getClient()
    analysis.setAnalyzer(executor,CameraBarcodeAnalyzer(scanner,{codes->
     val code=codes.firstOrNull()?.rawValue
     if(code!=null&&handled.compareAndSet(false,true))runOnUiThread{setResult(RESULT_OK,intent.putExtra(EXTRA_BARCODE,code));provider.unbindAll();finish()}
    },{runOnUiThread{Toast.makeText(this,"خطا در خواندن بارکد",Toast.LENGTH_SHORT).show()}}))
    camera=provider.bindToLifecycle(this,CameraSelector.DEFAULT_BACK_CAMERA,preview,analysis)
    camera?.cameraControl?.setLinearZoom(0.12f)
    torchButton.isEnabled=camera?.cameraInfo?.hasFlashUnit()==true
   }catch(e:Exception){Toast.makeText(this,"راه‌اندازی دوربین ناموفق بود: ${e.message}",Toast.LENGTH_LONG).show();setResult(RESULT_CANCELED);finish()}
  },ContextCompat.getMainExecutor(this))
 }
 override fun onDestroy(){camera?.cameraControl?.enableTorch(false);super.onDestroy();executor.shutdown()}
 companion object{const val EXTRA_BARCODE="scanned_barcode"}
}
