package com.smartmarket.scanner.engine
import android.graphics.Bitmap
import com.smartmarket.core.DateTextParser
import com.smartmarket.core.DetectedDate
/** OCR suggestions only; seller confirmation is required before persistence. */
class ExpiryDateOcr(private val engine:TesseractOcrEngine){
 data class Candidate(val date:DetectedDate,val ocrConfidence:Int,val requiresConfirmation:Boolean=true)
 fun read(bitmap:Bitmap):List<Candidate>{val text=engine.recognize(bitmap);val confidence=engine.confidence().coerceIn(0,100);return DateTextParser.detect(text).map{Candidate(it,confidence)}}
}