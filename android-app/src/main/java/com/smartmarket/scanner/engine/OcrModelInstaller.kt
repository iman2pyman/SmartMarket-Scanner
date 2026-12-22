package com.smartmarket.scanner.engine

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Installs compact official Tesseract LSTM models into private app storage. */
class OcrModelInstaller(context: Context) {
    private val dir = File(File(context.filesDir, "tesseract"), "tessdata")
    data class InstallResult(val downloadedBytes: Long, val alreadyInstalled: Boolean)

    fun isInstalled() = File(dir, "fas.traineddata").length() > MIN_BYTES &&
        File(dir, "eng.traineddata").length() > MIN_BYTES

    fun install(onProgress: (String) -> Unit = {}): InstallResult {
        dir.mkdirs()
        if (isInstalled()) return InstallResult(0, true)
        var downloaded = 0L
        MODELS.forEach { (lang, source) ->
            val target = File(dir, "$lang.traineddata")
            if (target.length() > MIN_BYTES) return@forEach
            val temp = File(dir, "$lang.traineddata.part")
            var connection: HttpURLConnection? = null
            try {
                onProgress("دریافت مدل $lang …")
                connection = (URL(source).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20000; readTimeout = 45000
                    setRequestProperty("User-Agent", "SmartMarketScanner")
                }
                check(connection.responseCode in 200..299) { "HTTP ${connection.responseCode}" }
                connection.inputStream.use { input -> temp.outputStream().use { output ->
                    val buffer = ByteArray(16384)
                    while (true) { val n=input.read(buffer); if(n<0) break; output.write(buffer,0,n) }
                } }
                check(temp.length() > MIN_BYTES) { "فایل مدل $lang ناقص است." }
                if (target.exists()) target.delete()
                check(temp.renameTo(target)) { "ذخیره مدل $lang ناموفق بود." }
                downloaded += target.length()
            } catch (e: Exception) { temp.delete(); throw e }
            finally { connection?.disconnect() }
        }
        check(isInstalled()) { "نصب مدل‌های OCR کامل نشد." }
        return InstallResult(downloaded, false)
    }

    companion object {
        private const val MIN_BYTES = 100_000L
        private val MODELS = listOf(
            "fas" to "https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/main/fas.traineddata",
            "eng" to "https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/main/eng.traineddata"
        )
    }
}