package com.smartmarket.scanner

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import android.view.Gravity
import android.graphics.Color
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class DateCaptureActivity:AppCompatActivity(){
 private lateinit var previewView:PreviewView
 private var imageCapture:ImageCapture?=null
 private val cameraExecutor:ExecutorService=Executors.newSingleThreadExecutor()
 private val permission=registerForActivityResult(ActivityResultContracts.RequestPermission()){granted->
  if(granted)startCamera() else {setResult(RESULT_CANCELED);finish()}
 }
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState)
  val root=FrameLayout(this)
  previewView=PreviewView(this)
  root.addView(previewView,FrameLayout.LayoutParams(-1,-1))
  val hint=TextView(this).apply{
   text="تاریخ تولید و انقضا را نزدیک و واضح داخل کادر بگیرید"
   textSize=16f;setTextColor(Color.WHITE);setPadding(24,36,24,36)
   setBackgroundColor(0x99000000.toInt());gravity=Gravity.CENTER
  }
  root.addView(hint,FrameLayout.LayoutParams(-1,-2,Gravity.TOP))
  val capture=Button(this).apply{
   text="عکس‌برداری از تاریخ";isAllCaps=false
   setOnClickListener{takePhoto(this)}
  }
  root.addView(capture,FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM).apply{setMargins(32,16,32,32)})
  setContentView(root)
  if(ContextCompat.checkSelfPermission(this,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)startCamera()
  else permission.launch(Manifest.permission.CAMERA)
 }
 private fun startCamera(){
  val future=ProcessCameraProvider.getInstance(this)
  future.addListener({
   try{
    val provider=future.get()
    val preview=Preview.Builder().build().also{it.setSurfaceProvider(previewView.surfaceProvider)}
    imageCapture=ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build()
    provider.unbindAll()
    provider.bindToLifecycle(this,CameraSelector.DEFAULT_BACK_CAMERA,preview,imageCapture)
   }catch(_:Exception){setResult(RESULT_CANCELED);finish()}
  },ContextCompat.getMainExecutor(this))
 }
 private fun takePhoto(button:Button){
  val capture=imageCapture?:return
  button.isEnabled=false
  val file=File(cacheDir,"expiry-date-${System.currentTimeMillis()}.jpg")
  val options=ImageCapture.OutputFileOptions.Builder(file).build()
  capture.takePicture(options,ContextCompat.getMainExecutor(this),object:ImageCapture.OnImageSavedCallback{
   override fun onImageSaved(output:ImageCapture.OutputFileResults){
    setResult(RESULT_OK,intent.putExtra(EXTRA_IMAGE_PATH,file.absolutePath));finish()
   }
   override fun onError(exception:ImageCaptureException){
    button.isEnabled=true
    android.widget.Toast.makeText(this@DateCaptureActivity,"عکس‌برداری ناموفق بود: ${exception.message.orEmpty()}",android.widget.Toast.LENGTH_LONG).show()
   }
  })
 }
 override fun onDestroy(){super.onDestroy();cameraExecutor.shutdown()}
 companion object{const val EXTRA_IMAGE_PATH="date_capture_image_path"}
}
