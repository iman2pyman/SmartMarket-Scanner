package com.smartmarket.scanner.engine
import android.content.Context
import android.graphics.Bitmap
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File
/** Offline OCR adapter. Model files must be copied into app-private files/tesseract/tessdata/. */
class TesseractOcrEngine(context:Context,languages:String="fas+eng"):AutoCloseable{
 private val base=File(context.filesDir,"tesseract").apply{mkdirs()}
 private val api=TessBaseAPI()
 init{
  val dir=File(base,"tessdata")
  require(dir.resolve("fas.traineddata").exists()||!languages.contains("fas")){"Missing fas.traineddata"}
  require(dir.resolve("eng.traineddata").exists()||!languages.contains("eng")){"Missing eng.traineddata"}
  check(api.init(base.absolutePath,languages)){"Tesseract initialization failed"}
 }
 fun recognize(bitmap:Bitmap):String{api.setImage(bitmap);return api.utF8Text.orEmpty()}
 fun confidence():Int=api.meanConfidence()
 override fun close(){api.end()}
}