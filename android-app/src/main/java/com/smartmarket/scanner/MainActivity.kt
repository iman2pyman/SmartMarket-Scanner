package com.smartmarket.scanner

import android.Manifest
import android.app.AlertDialog
import android.app.ProgressDialog
import android.graphics.BitmapFactory
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.smartmarket.core.BarcodeParser
import com.smartmarket.core.DateTextParser
import com.smartmarket.scanner.alerts.ExpiryAlertScheduler
import com.smartmarket.scanner.data.StoreDb
import com.smartmarket.scanner.engine.ExpiryDateOcr
import com.smartmarket.scanner.engine.TesseractOcrEngine
import com.smartmarket.scanner.engine.OcrModelInstaller
import java.util.concurrent.Executors
import java.text.NumberFormat
import java.util.Locale
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

class MainActivity:AppCompatActivity(){
 private lateinit var db:StoreDb
 private lateinit var root:LinearLayout
 private lateinit var body:LinearLayout
 private lateinit var inventoryTab:Button
 private lateinit var checkoutTab:Button
 private var page=0
 private val basket=linkedMapOf<String,Line>()
 private val money=NumberFormat.getNumberInstance(Locale("fa","IR"))
 private data class Line(val barcode:String,val name:String,val price:Long,var quantity:Int=1){val total get()=price*quantity}
 private val notificationPermission=registerForActivityResult(ActivityResultContracts.RequestPermission()){}
 private val backgroundExecutor=Executors.newSingleThreadExecutor()
 private var expiryInput:EditText?=null
 private var productionInput:EditText?=null
 private val dateCameraLauncher=registerForActivityResult(ActivityResultContracts.StartActivityForResult()){result->
  if(result.resultCode!=RESULT_OK)return@registerForActivityResult
  val path=result.data?.getStringExtra(DateCaptureActivity.EXTRA_IMAGE_PATH)?:return@registerForActivityResult
  val progress=ProgressDialog(this).apply{setMessage("در حال تشخیص تاریخ از تصویر…");setCancelable(false);show()}
  backgroundExecutor.execute{
   try{
    val bitmap=BitmapFactory.decodeFile(path)?:error("خواندن عکس دوربین ممکن نیست")
    val engine=TesseractOcrEngine(this)
    val candidates=try{ExpiryDateOcr(engine).read(bitmap)}finally{engine.close();bitmap.recycle();java.io.File(path).delete()}
    runOnUiThread{
     progress.dismiss()
     if(candidates.isEmpty())Toast.makeText(this,"تاریخی تشخیص داده نشد؛ نور و وضوح عکس را بررسی کنید یا دستی وارد کنید.",Toast.LENGTH_LONG).show()
     else {
      val labels=candidates.map{"${it.date.isoDate} | اطمینان OCR: ${it.ocrConfidence}%"}.toTypedArray()
      AlertDialog.Builder(this).setTitle("این تاریخ مربوط به کدام بخش است؟")
       .setItems(arrayOf("تاریخ تولید","تاریخ انقضا")){_,target->
        AlertDialog.Builder(this).setTitle("تاریخ تشخیص‌داده‌شده").setItems(labels){_,i->
         val selected=candidates[i].date.isoDate
         AlertDialog.Builder(this).setTitle("تأیید فروشنده").setMessage("آیا $selected را ثبت کنیم؟")
          .setNegativeButton("خیر",null).setPositiveButton("تأیید"){_,_->if(target==0)productionInput?.setText(selected) else expiryInput?.setText(selected)}.show()
        }.setNegativeButton("بازگشت",null).show()
       }.setNegativeButton("لغو",null).show()
     }
    }
   }catch(e:Exception){runOnUiThread{progress.dismiss();Toast.makeText(this,"خطا در OCR: ${e.message.orEmpty()}",Toast.LENGTH_LONG).show()}}
  }
 }
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState);db=StoreDb(this);ExpiryAlertScheduler.schedule(this)
  if(android.os.Build.VERSION.SDK_INT>=33&&ContextCompat.checkSelfPermission(this,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
  shell();showInventory()
 }
 private fun shell(){
  root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(12),dp(16),dp(12));setBackgroundColor(Color.rgb(244,247,246))}
  root.addView(TextView(this).apply{text="SmartMarket";textSize=28f;setTextColor(Color.rgb(23,107,91));setTypeface(null,1)})
  root.addView(TextView(this).apply{text="مدیریت هوشمند فروشگاه";textSize=14f;setTextColor(Color.DKGRAY);setPadding(0,0,0,dp(14))})
  val tabs=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
  inventoryTab=Button(this).apply{text="انبار";isAllCaps=false;setOnClickListener{showInventory()}}
  checkoutTab=Button(this).apply{text="صندوق فروش";isAllCaps=false;setOnClickListener{showCheckout()}}
  tabs.addView(inventoryTab,LinearLayout.LayoutParams(0,dp(48),1f));tabs.addView(checkoutTab,LinearLayout.LayoutParams(0,dp(48),1f));root.addView(tabs)
  val scroll=ScrollView(this);body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(0,dp(10),0,dp(24))};scroll.addView(body);root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f));setContentView(root)
 }
 private fun showInventory(){
  page=0;tabs();body.removeAllViews();heading("انبار کالا","ثبت کالا، محموله و تاریخ انقضا")
  val rows=db.allProducts();card("${rows.size} کالا در فهرست","موجودی روی همین گوشی ذخیره می‌شود")
  action("＋ ثبت کالای جدید"){productDialog(null)}
  action("▦ اسکن بارکد برای ثبت کالا"){scan()};action("🧪 شبیه‌ساز اسکن (بدون دوربین)"){showScannerSimulator()}
  val ocrReady=OcrModelInstaller(this).isInstalled()
  action(if(ocrReady)"✓ مدل‌های OCR نصب شده‌اند" else "⬇ نصب مدل تشخیص تاریخ (نیازمند اینترنت)"){installOcrModels()}
  heading("فهرست کالاها","برای افزودن محموله یا ویرایش، روی کالا بزنید")
  if(rows.isEmpty())empty("هنوز کالایی ثبت نشده است.")
  rows.forEach{p->val c=panel();addLabel(c,p.name,18,Color.DKGRAY,true);addLabel(c,"بارکد: ${p.barcode}",12,Color.GRAY);addLabel(c,"قیمت: ${money.format(p.price)} تومان  |  موجودی: ${p.quantity}",14,Color.rgb(23,107,91));p.nearestExpiry?.let{addLabel(c,"نزدیک‌ترین انقضا: $it",12,Color.rgb(176,91,26))};c.setOnClickListener{productDialog(p.barcode)};body.addView(c)}
 }
 private fun showCheckout(){
  page=1;tabs();body.removeAllViews();heading("صندوق فروش","اسکن کالا و محاسبه خودکار مبلغ")
  action("▦ اسکن بارکد کالا"){scan()};action("🧪 شبیه‌ساز اسکن (بدون دوربین)"){showScannerSimulator()};action("＋ افزودن دستی با بارکد"){manualAdd()}
  if(basket.isEmpty())empty("سبد خرید خالی است. بارکد کالای ثبت‌شده را اسکن کنید.")
  basket.values.toList().forEach{line->val c=panel();addLabel(c,line.name,17,Color.DKGRAY,true);addLabel(c,"${money.format(line.price)} × ${line.quantity} = ${money.format(line.total)} تومان",14,Color.rgb(23,107,91));val controls=LinearLayout(this).apply{gravity=Gravity.END};controls.addView(mini("−"){if(line.quantity>1)line.quantity-- else basket.remove(line.barcode);showCheckout()});controls.addView(mini("＋"){line.quantity++;showCheckout()});controls.addView(mini("حذف"){basket.remove(line.barcode);showCheckout()});c.addView(controls);body.addView(c)}
  val total=basket.values.sumOf{it.total};card("مبلغ قابل پرداخت","${money.format(total)} تومان")
  if(basket.isNotEmpty())action("ثبت فروش و کسر از موجودی"){
   val insufficient=basket.values.firstOrNull{line->(db.findProduct(line.barcode)?.quantity?:0)<line.quantity}
   if(insufficient!=null)Toast.makeText(this,"موجودی ${insufficient.name} کافی نیست.",Toast.LENGTH_LONG).show()
   else{basket.values.forEach{db.reduceStock(it.barcode,it.quantity)};basket.clear();Toast.makeText(this,"فروش ثبت شد",Toast.LENGTH_SHORT).show();showCheckout()}
  }
 }
 private fun installOcrModels(){
  val installer=OcrModelInstaller(this)
  if(installer.isInstalled()){Toast.makeText(this,"مدل‌های OCR از قبل نصب هستند.",Toast.LENGTH_SHORT).show();return}
  val progress=ProgressDialog(this).apply{setTitle("نصب مدل‌های OCR");setMessage("دریافت مدل فارسی و انگلیسی…");setCancelable(false);show()}
  backgroundExecutor.execute{
   try{
    val result=installer.install{message->runOnUiThread{progress.setMessage(message)}}
    runOnUiThread{progress.dismiss();Toast.makeText(this,if(result.alreadyInstalled)"مدل‌ها از قبل نصب بودند." else "مدل‌های OCR نصب شدند.",Toast.LENGTH_LONG).show();showInventory()}
   }catch(e:Exception){runOnUiThread{progress.dismiss();AlertDialog.Builder(this).setTitle("نصب ناموفق").setMessage("اینترنت را بررسی و دوباره تلاش کنید.\n${e.message.orEmpty()}").setPositiveButton("باشه",null).show()}}
  }
 }
 private fun scan(){startActivityForResult(Intent(this,ScannerActivity::class.java),77)}
 @Deprecated("Compatibility callback")
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){super.onActivityResult(requestCode,resultCode,data);if(requestCode!=77||resultCode!=RESULT_OK)return
  val raw=data?.getStringExtra(ScannerActivity.EXTRA_BARCODE).orEmpty();if(raw.isNotBlank())handleScannedBarcode(raw)
 }
 private fun handleScannedBarcode(raw:String){
  val code=BarcodeParser.parse(raw).gtin?:raw
  if(page==1){val p=db.findProduct(code);if(p==null)Toast.makeText(this,"کالا در انبار ثبت نشده است.",Toast.LENGTH_LONG).show()else{val line=basket[code];if(line==null)basket[code]=Line(code,p.name,p.price)else line.quantity++;showCheckout()}}
  else productDialog(code)
 }
 private fun showScannerSimulator(){
  val options=arrayOf("نمونه بارکد کالا ۱ — 4006381333931","نمونه بارکد کالا ۲ — 3017620422003","ورود دستی بارکد آزمایشی")
  AlertDialog.Builder(this).setTitle("شبیه‌ساز اسکن بارکد")
   .setItems(options){_,which->
    if(which==0)handleScannedBarcode("4006381333931")
    else if(which==1)handleScannedBarcode("3017620422003")
    else{
     val field=EditText(this).apply{hint="شماره بارکد را وارد کنید";inputType=InputType.TYPE_CLASS_NUMBER}
     AlertDialog.Builder(this).setTitle("بارکد آزمایشی").setView(field)
      .setNegativeButton("لغو",null).setPositiveButton("اجرای شبیه‌سازی"){_,_->val code=field.text.toString().trim();if(code.isBlank())Toast.makeText(this,"بارکد را وارد کنید.",Toast.LENGTH_SHORT).show()else handleScannedBarcode(code)}.show()
    }
   }.setNegativeButton("بستن",null).show()
 }
 private fun productDialog(prefill:String?){
  val old=prefill?.let{db.findProduct(it)}
  val form=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(18),0,dp(18),0)}
  fun input(hint:String,value:String="",numeric:Boolean=false)=EditText(this).apply{this.hint=hint;setSingleLine(true);setText(value);if(numeric)inputType=InputType.TYPE_CLASS_NUMBER;form.addView(this)}
  val barcode=input("بارکد",old?.barcode?:prefill.orEmpty())
  val name=input("نام کالا",old?.name.orEmpty())
  val brand=input("برند / توضیحات (اختیاری)")
  val price=input("قیمت واحد فروشگاه (تومان)",old?.price?.toString().orEmpty(),true)
  val qty=input("تعداد محموله","1",true)
  val production=input("تاریخ تولید (اختیاری)")
  val expiry=input("تاریخ انقضا (اختیاری)")
  productionInput=production;expiryInput=expiry
  form.addView(Button(this).apply{text="🌐 دریافت مشخصات کالا از اینترنت با بارکد";isAllCaps=false;setOnClickListener{lookupProduct(barcode.text.toString().trim(),name,brand)}})
  form.addView(Button(this).apply{text="📷 اسکن تاریخ تولید و انقضا از روی بسته";isAllCaps=false;setOnClickListener{if(!OcrModelInstaller(this@MainActivity).isInstalled())Toast.makeText(this@MainActivity,"ابتدا از صفحه انبار مدل OCR را نصب کنید.",Toast.LENGTH_LONG).show()else dateCameraLauncher.launch(Intent(this@MainActivity,DateCaptureActivity::class.java))}})
  val dialog=AlertDialog.Builder(this).setTitle("ثبت کالا / محموله").setView(form).setNegativeButton("انصراف",null).setPositiveButton("ذخیره",null).create()
  dialog.setOnShowListener{dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
   val code=barcode.text.toString().trim();val title=name.text.toString().trim();val p=price.text.toString().toLongOrNull();val q=qty.text.toString().toIntOrNull()
   if(code.isBlank()||title.isBlank()||p==null||q==null||p<0||q<0){Toast.makeText(this,"اطلاعات کالا را کامل و صحیح وارد کنید.",Toast.LENGTH_SHORT).show();return@setOnClickListener}
   val rawDate=expiry.text.toString().trim();val date=if(rawDate.isBlank())null else DateTextParser.detect("انقضا $rawDate").firstOrNull()?.isoDate
   val rawProduction=production.text.toString().trim();val productionDate=if(rawProduction.isBlank())null else DateTextParser.detect("تولید $rawProduction").firstOrNull()?.isoDate
   if((rawDate.isNotBlank()&&date==null)||(rawProduction.isNotBlank()&&productionDate==null)){Toast.makeText(this,"یکی از تاریخ‌ها قابل تشخیص نیست؛ نمونه: ۱۴۰۵/۰۹/۱۰",Toast.LENGTH_LONG).show();return@setOnClickListener}
   db.saveProduct(code,title,p,q,date,productionDate);dialog.dismiss();showInventory()
  }}
  dialog.show()
  if(old==null&&!prefill.isNullOrBlank())lookupProduct(prefill,name,brand)
 }
 private data class OnlineProduct(val name:String,val brand:String,val category:String,val source:String)

 private fun lookupVariants(input:String):List<String>{
  val digits=input.filter{it in '0'..'9'}
  if(digits.isEmpty())return emptyList()
  val values=linkedSetOf(digits)
  if(digits.length==12)values.add("0"+digits)
  if(digits.length==13&&digits.startsWith("0"))values.add(digits.drop(1))
  if(digits.length==14&&digits.startsWith("0")){
   val shortened=digits.dropWhile{it=='0'}
   if(shortened.length in setOf(8,12,13))values.add(shortened)
   if(shortened.length==12)values.add("0"+shortened)
  }
  return values.filter{it.length in setOf(8,12,13,14)}
 }

 private fun requestProductJson(address:String):JSONObject{
  val connection=(URL(address).openConnection() as HttpURLConnection).apply{
   requestMethod="GET";connectTimeout=9000;readTimeout=12000
   setRequestProperty("User-Agent","SmartMarketScanner/0.4 (Android; product lookup)")
   setRequestProperty("Accept","application/json")
  }
  try{
   val status=connection.responseCode
   val stream=if(status in 200..299)connection.inputStream else connection.errorStream
   val payload=stream?.bufferedReader()?.use{it.readText()}.orEmpty()
   if(status !in 200..299)throw IllegalStateException("HTTP $status")
   return JSONObject(payload)
  }finally{connection.disconnect()}
 }

 private fun readProductGuru(code:String):OnlineProduct?{
  val json=requestProductJson("https://myproduct.guru/lookup/"+code+".json")
  if(!json.optBoolean("found",true))return null
  val product=json.optJSONObject("product")?:json
  val name=product.optString("name").ifBlank{product.optString("title")}.ifBlank{product.optString("product_name")}
  if(name.isBlank()||name=="null")return null
  val brand=product.optString("brand").ifBlank{product.optString("manufacturer")}
  val category=product.optString("category_name").ifBlank{product.optString("category")}
  return OnlineProduct(name,brand,category,"ProductGuru")
 }

 private fun readOpenFoodFacts(code:String):OnlineProduct?{
  val json=requestProductJson("https://world.openfoodfacts.org/api/v2/product/"+code+".json")
  if(json.optInt("status")!=1)return null
  val product=json.optJSONObject("product")?:return null
  val name=product.optString("product_name").ifBlank{product.optString("product_name_fa")}.ifBlank{product.optString("product_name_en")}
  if(name.isBlank()||name=="null")return null
  val brand=product.optString("brands")
  val category=product.optString("categories")
  return OnlineProduct(name,brand,category,"Open Food Facts")
 }

 private fun lookupProduct(code:String,nameField:EditText,brandField:EditText){
  val variants=lookupVariants(code)
  if(variants.isEmpty()){Toast.makeText(this,"بارکد معتبر پیدا نشد؛ فقط اعداد بارکد را وارد کنید.",Toast.LENGTH_LONG).show();return}
  val progress=ProgressDialog(this).apply{setMessage("جست‌وجو در چند پایگاه اطلاعات کالا…");setCancelable(true);show()}
  backgroundExecutor.execute{
   var found:OnlineProduct?=null
   val errors=mutableListOf<String>()
   for(candidate in variants){
    if(found!=null)break
    try{found=readProductGuru(candidate)}catch(e:Exception){errors.add("ProductGuru: ${e.message.orEmpty()}")}
    if(found==null)try{found=readOpenFoodFacts(candidate)}catch(e:Exception){errors.add("Open Food Facts: ${e.message.orEmpty()}")}
   }
   runOnUiThread{
    if(progress.isShowing)progress.dismiss()
    if(found!=null){
     val item=found!!
     nameField.setText(item.name)
     if(item.brand.isNotBlank())brandField.setText(item.brand)
     val details=if(item.category.isBlank())"" else " | دسته: ${item.category}"
     Toast.makeText(this,"نام کالا دریافت شد از ${item.source}$details. قیمت فروشگاه را وارد کنید.",Toast.LENGTH_LONG).show()
    }else{
     val suffix=if(errors.isEmpty())"این بارکد در منابع فعلی ثبت نشده است." else "اتصال به منابع ناموفق بود؛ اینترنت را بررسی کنید."
     Toast.makeText(this,"$suffix می‌توانید نام و برند را دستی وارد کنید.",Toast.LENGTH_LONG).show()
    }
   }
  }
 }
 private fun manualAdd(){val field=EditText(this).apply{hint="بارکد کالا"};AlertDialog.Builder(this).setTitle("افزودن به صندوق").setView(field).setNegativeButton("انصراف",null).setPositiveButton("افزودن"){_,_->val code=field.text.toString().trim();val p=db.findProduct(code);if(p==null)Toast.makeText(this,"کالا پیدا نشد",Toast.LENGTH_SHORT).show()else{val l=basket[code];if(l==null)basket[code]=Line(code,p.name,p.price)else l.quantity++;showCheckout()}}.show()}
 private fun tabs(){inventoryTab.alpha=if(page==0)1f else .65f;checkoutTab.alpha=if(page==1)1f else .65f}
 private fun heading(title:String,sub:String){addLabel(body,title,22,Color.rgb(35,55,50),true);addLabel(body,sub,12,Color.GRAY)}
 private fun card(title:String,sub:String){val c=panel();c.setBackgroundColor(Color.rgb(230,242,238));addLabel(c,title,14,Color.rgb(23,107,91));addLabel(c,sub,19,Color.rgb(30,60,52),true);body.addView(c)}
 private fun panel()=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(14),dp(12),dp(14),dp(12));setBackgroundColor(Color.WHITE);elevation=dp(1).toFloat();layoutParams=LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(9)}}
 private fun addLabel(parent:LinearLayout,textValue:String,size:Int,color:Int,bold:Boolean=false){parent.addView(TextView(this).apply{text=textValue;textSize=size.toFloat();setTextColor(color);if(bold)setTypeface(null,1);setPadding(0,dp(4),0,dp(4))})}
 private fun empty(message:String){body.addView(TextView(this).apply{text=message;textSize=14f;gravity=Gravity.CENTER;setTextColor(Color.GRAY);setPadding(dp(18),dp(28),dp(18),dp(28))})}
 private fun action(textValue:String,click:()->Unit){body.addView(Button(this).apply{text=textValue;isAllCaps=false;setTextColor(Color.WHITE);backgroundTintList=android.content.res.ColorStateList.valueOf(Color.rgb(23,107,91));setOnClickListener{click()}},LinearLayout.LayoutParams(-1,dp(50)).apply{bottomMargin=dp(8)})}
 private fun mini(textValue:String,click:()->Unit)=Button(this).apply{text=textValue;isAllCaps=false;textSize=12f;setOnClickListener{click()}}
 private fun dp(value:Int)=(value*resources.displayMetrics.density).toInt()
 override fun onDestroy(){backgroundExecutor.shutdown();super.onDestroy()}
}
