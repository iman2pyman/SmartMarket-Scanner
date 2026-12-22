package com.smartmarket.scanner.engine

import android.content.Context
import android.graphics.Bitmap
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File

/**
 * Offline OCR adapter. Copy traineddata files (fas.traineddata and eng.traineddata)
 * into app-private files/tesseract/tessdata before initialization.
 * Model files are intentionally not bundled in this prototype.
 */
class TesseractOcrEngine(context: Context, languages: String = "fas+eng") : AutoCloseable {
    private val base = File(context.filesDir, "tesseract").apply { mkdirs() }
    private val api = TessBaseAPI()
    init {
        val dataDir = File(base, "tessdata")
        require(dataDir.resolve("fas.traineddata").exists() || !languages.contains("fas")) {
            "Missing Persian model: tessdata/fas.traineddata"
        }
        require(dataDir.resolve("eng.traineddata").exists() || !languages.contains("eng")) {
            "Missing English model: tessdata/eng.traineddata"
        }
        check(api.init(base.absolutePath, languages)) { "Tesseract initialization failed" }
    }
    fun recognize(bitmap: Bitmap): String {
        api.setImage(bitmap)
        return api.utF8Text.orEmpty()
    }
    override fun close() { api.end() }
}