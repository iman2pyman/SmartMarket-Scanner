package com.smartmarket.scanner

import android.Manifest
import android.app.AlertDialog
import android.app.ProgressDialog
import android.graphics.BitmapFactory
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.*
import android.webkit.WebView
import android.webkit.WebViewClient
import android.os.Handler
import android.os.Looper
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

 private val ink=Color.rgb(24,39,52)
 private val muted=Color.rgb(111,126,137)
 private val teal=Color.rgb(0,150,136)
 private val tealDark=Color.rgb(0,105,98)
 private val canvas=Color.rgb(245,248,249)
 private val lineColor=Color.rgb(228,235,238)
 private fun shape(color:Int,radius:Int=18,stroke:Int=Color.TRANSPARENT)=GradientDrawable().apply{setColor(color);cornerRadius=dp(radius).toFloat();if(stroke!=Color.TRANSPARENT)setStroke(dp(1),stroke)}
 private fun shell(){
  root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(10),dp(16),dp(10));setBackgroundColor(canvas);layoutDirection=View.LAYOUT_DIRECTION_RTL}
  val header=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(18),dp(17),dp(18),dp(17));background=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(Color.rgb(13,42,55),Color.rgb(0,112,105))).apply{cornerRadius=dp(24).toFloat()}}
  val brandRow=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
  brandRow.addView(TextView(this).apply{text="SMARTMARKET";textSize=11f;letterSpacing=.18f;setTextColor(Color.rgb(170,239,229));typeface=Typeface.DEFAULT_BOLD},LinearLayout.LayoutParams(0,-2,1f))
  brandRow.addView(TextView(this).apply{text="●  مدیریت هوشمند";textSize=10f;setTextColor(Color.WHITE);setPadding(dp(10),dp(6),dp(10),dp(6));background=shape(Color.argb(45,255,255,255),30)})
  header.addView(brandRow)
  header.addView(TextView(this).apply{text="فروشگاه، همیشه\nتحت کنترل شما";textSize=23f;setTextColor(Color.WHITE);typeface=Typeface.create("sans-serif",Typeface.BOLD);setLineSpacing(dp(2).toFloat(),1f);setPadding(0,dp(12),0,dp(3))})
  header.addView(TextView(this).apply{text="انبارداری دقیق‌تر • صندوق سریع‌تر • دورریز کمتر";textSize=11f;setTextColor(Color.rgb(210,235,232))})
  root.addView(header,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(12)})
  val scroll=ScrollView(this).apply{clipToPadding=false}
  body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(0,dp(2),0,dp(18));layoutDirection=View.LAYOUT_DIRECTION_RTL}
  scroll.addView(body);root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
  val nav=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER;setPadding(dp(5),dp(6),dp(5),dp(6));background=shape(Color.WHITE,20,lineColor);elevation=dp(5).toFloat()}
  inventoryTab=Button(this).apply{text="▦  انبارداری";isAllCaps=false;textSize=13f;setOnClickListener{showInventory()}}
  checkoutTab=Button(this).apply{text="▣  صندوق فروش";isAllCaps=false;textSize=13f;setOnClickListener{showCheckout()}}
  nav.addView(inventoryTab,LinearLayout.LayoutParams(0,dp(48),1f));nav.addView(checkoutTab,LinearLayout.LayoutParams(0,dp(48),1f))
  root.addView(nav,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(10)});setContentView(root)
 }

 private fun showInventory(){
  page=0;tabs();body.removeAllViews()
  val rows=db.allProducts();val totalUnits=rows.sumOf{it.quantity}
  heading("داشبورد انبار","نمای کلی موجودی و عملیات روزانه")
  val stats=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;layoutDirection=View.LAYOUT_DIRECTION_RTL}
  stats.addView(statCard("تعداد کالا",money.format(rows.size.toLong()),"محصول ثبت‌شده",teal),LinearLayout.LayoutParams(0,-2,1f).apply{marginEnd=dp(6)})
  stats.addView(statCard("موجودی کل",money.format(totalUnits.toLong()),"عدد در انبار",Color.rgb(66,120,190)),LinearLayout.LayoutParams(0,-2,1f).apply{marginStart=dp(6)})
  body.addView(stats,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(12)})
  sectionTitle("عملیات سریع","کارهای پرتکرار با یک لمس")
  val scanCard=panel().apply{background=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(Color.rgb(0,133,125),Color.rgb(0,91,99))).apply{cornerRadius=dp(22).toFloat()};setPadding(dp(17),dp(16),dp(17),dp(16))}
  addLabel(scanCard,"⌗  اسکن و ثبت سریع کالا",19,Color.WHITE,true)
  addLabel(scanCard,"بارکد را بخوانید و مشخصات محصول را تکمیل کنید.",12,Color.rgb(218,245,241))
  scanCard.addView(Button(this).apply{text="شروع اسکن  ←";isAllCaps=false;setTextColor(tealDark);background=shape(Color.WHITE,14);setOnClickListener{scan()}},LinearLayout.LayoutParams(-1,dp(46)).apply{topMargin=dp(12)})
  body.addView(scanCard,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(9)})
  val quick=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
  quick.addView(secondaryAction("＋  ثبت دستی کالا"){productDialog(null)},LinearLayout.LayoutParams(0,dp(48),1f).apply{marginEnd=dp(5)})
  quick.addView(secondaryAction("⌁  شبیه‌ساز اسکن"){showScannerSimulator()},LinearLayout.LayoutParams(0,dp(48),1f).apply{marginStart=dp(5)})
  body.addView(quick,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(8)})
  action(if(OcrModelInstaller(this).isInstalled())"✓  موتور تشخیص تاریخ آماده است" else "◉  نصب موتور تشخیص تاریخ"){installOcrModels()}
  sectionTitle("فهرست کالاها","برای مشاهده جزئیات یا افزودن محموله، کالا را انتخاب کنید")
  if(rows.isEmpty())empty("هنوز کالایی ثبت نشده است.\nاولین محصول فروشگاه را اضافه کنید.")
  rows.forEach{p->
   val c=panel();val top=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
   val info=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
   addLabel(info,p.name,16,ink,true);addLabel(info,"بارکد  "+p.barcode,11,muted)
   top.addView(info,LinearLayout.LayoutParams(0,-2,1f))
   top.addView(TextView(this).apply{text=money.format(p.quantity)+" عدد";textSize=11f;setTextColor(tealDark);typeface=Typeface.DEFAULT_BOLD;setPadding(dp(10),dp(7),dp(10),dp(7));background=shape(Color.rgb(226,245,241),30)})
   c.addView(top);c.addView(View(this).apply{setBackgroundColor(lineColor)},LinearLayout.LayoutParams(-1,dp(1)).apply{topMargin=dp(10);bottomMargin=dp(8)})
   addLabel(c,"قیمت واحد  "+money.format(p.price)+" تومان",12,ink)
   p.nearestExpiry?.let{addLabel(c,"◷  نزدیک‌ترین انقضا: "+it,11,Color.rgb(176,104,35))}
   c.setOnClickListener{productDialog(p.barcode)};body.addView(c)
  }
 }

 private fun showCheckout(){
  page=1;tabs();body.removeAllViews()
  heading("صندوق فروش","اسکن کنید، جمع بزنید و سریع تسویه کنید")
  val total=basket.values.sumOf{it.total}
  val summary=panel().apply{background=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(Color.rgb(20,48,62),Color.rgb(0,105,98))).apply{cornerRadius=dp(22).toFloat()};setPadding(dp(18),dp(17),dp(18),dp(17))}
  addLabel(summary,"مبلغ قابل پرداخت",12,Color.rgb(204,231,228))
  addLabel(summary,money.format(total)+" تومان",27,Color.WHITE,true)
  addLabel(summary,basket.values.sumOf{it.quantity}.toString()+" قلم کالا در سبد خرید",11,Color.rgb(204,231,228))
  body.addView(summary,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(12)})
  action("⌗  اسکن بارکد کالا"){scan()}
  val quick=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
  quick.addView(secondaryAction("＋  ورود دستی بارکد"){manualAdd()},LinearLayout.LayoutParams(0,dp(48),1f).apply{marginEnd=dp(5)})
  quick.addView(secondaryAction("⌁  شبیه‌ساز اسکن"){showScannerSimulator()},LinearLayout.LayoutParams(0,dp(48),1f).apply{marginStart=dp(5)})
  body.addView(quick,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(13)})
  sectionTitle("سبد خرید","تعداد هر کالا را می‌توانید تغییر دهید")
  if(basket.isEmpty())empty("سبد خرید هنوز خالی است.\nبرای شروع، بارکد یک کالای ثبت‌شده را اسکن کنید.")
  basket.values.toList().forEach{line->
   val c=panel();addLabel(c,line.name,15,ink,true)
   addLabel(c,money.format(line.price)+" × "+line.quantity+"  =  "+money.format(line.total)+" تومان",13,tealDark,true)
   val controls=LinearLayout(this).apply{gravity=Gravity.START;layoutDirection=View.LAYOUT_DIRECTION_LTR}
   controls.addView(mini("−"){if(line.quantity>1)line.quantity-- else basket.remove(line.barcode);showCheckout()})
   controls.addView(mini("+"){line.quantity++;showCheckout()})
   controls.addView(mini("حذف"){basket.remove(line.barcode);showCheckout()})
   c.addView(controls);body.addView(c)
  }
  if(basket.isNotEmpty())action("تأیید فروش و کسر از موجودی  ✓"){
   val insufficient=basket.values.firstOrNull{line->(db.findProduct(line.barcode)?.quantity?:0)<line.quantity}
   if(insufficient!=null)Toast.makeText(this,"موجودی "+insufficient.name+" کافی نیست.",Toast.LENGTH_LONG).show()
   else{basket.values.forEach{db.reduceStock(it.barcode,it.quantity)};basket.clear();Toast.makeText(this,"فروش با موفقیت ثبت شد.",Toast.LENGTH_SHORT).show();showCheckout()}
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

 private data class GoogleProductResult(val title:String,val snippet:String,val url:String)

 private fun lookupProduct(code:String,nameField:EditText,brandField:EditText){
  val variants=lookupVariants(code)
  if(variants.isEmpty()){
   Toast.makeText(this,"بارکد معتبر پیدا نشد؛ فقط اعداد بارکد را وارد کنید.",Toast.LENGTH_LONG).show()
   return
  }
  val query=variants.first()+" barcode product"
  val progress=ProgressDialog(this).apply{setMessage("جست‌وجوی مخفی در گوگل برای بارکد کالا…");setCancelable(true);show()}
  val web=WebView(this)
  web.settings.javaScriptEnabled=true
  web.settings.domStorageEnabled=true
  web.settings.loadsImagesAutomatically=false
  web.settings.blockNetworkImage=true
  web.settings.userAgentString="Mozilla/5.0 (Linux; Android 11; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
  web.alpha=0f
  root.addView(web,LinearLayout.LayoutParams(1,1))
  val handler=Handler(Looper.getMainLooper())
  var completed=false
  fun finish(results:List<GoogleProductResult>,error:String?=null){
   if(completed)return
   completed=true
   handler.removeCallbacksAndMessages(web)
   if(progress.isShowing)progress.dismiss()
   root.removeView(web)
   web.stopLoading()
   web.destroy()
   if(results.isEmpty()){
    val message=when(error){
     "timeout"->"گوگل در زمان مجاز پاسخ نداد. می‌توانید نام کالا را دستی وارد کنید."
     "blocked"->"گوگل صفحه جست‌وجو را در دسترس WebView قرار نداد؛ ممکن است تأیید امنیتی لازم باشد."
     else->"نتیجه قابل استفاده‌ای برای این بارکد پیدا نشد. نام کالا را می‌توانید دستی وارد کنید."
    }
    Toast.makeText(this,message,Toast.LENGTH_LONG).show()
    return
   }
   val options=results.map{it.title}.toTypedArray()
   AlertDialog.Builder(this)
    .setTitle("نتایج جست‌وجوی گوگل — کالای موردنظر را انتخاب کنید")
    .setItems(options){_,index->
     val selected=results[index]
     nameField.setText(selected.title)
     val brand=selected.title.substringAfter(" | ", "").substringBefore(" - ").trim()
     if(brand.isNotBlank()&&brand.length<60)brandField.setText(brand)
     Toast.makeText(this,"عنوان از نتیجه گوگل دریافت شد؛ لطفاً مشخصات را بررسی و تأیید کنید.",Toast.LENGTH_LONG).show()
    }
    .setNegativeButton("ورود دستی",null)
    .show()
  }
  progress.setOnCancelListener{finish(emptyList(),"cancelled")}
  web.webViewClient=object:WebViewClient(){
   override fun onPageFinished(view:WebView?,url:String?){
    super.onPageFinished(view,url)
    val script="""
     (function(){
      var text=(document.body&&document.body.innerText||'').toLowerCase();
      if(text.indexOf('unusual traffic')>=0||text.indexOf('our systems have detected')>=0||text.indexOf('before you continue')>=0){
       return JSON.stringify({blocked:true,items:[]});
      }
      var headings=Array.from(document.querySelectorAll('#search h3, #rso h3, h3'));
      var items=headings.map(function(h){
       var el=h.closest('.MjjYud')||h.closest('.g')||h.closest('[data-sokoban-container]')||h.parentElement?.parentElement?.parentElement||h.parentElement;
       var a=h.closest('a')||(el&&el.querySelector('a[href]'));
       var title=(h.innerText||h.textContent||'').trim();
       var snippet=(el&&(el.innerText||el.textContent)||title).trim();
       return {title:title,snippet:snippet,url:a?a.href:''};
      }).filter(function(x){
       return x.title.length>3&&x.snippet.length>0&&/^https?:/.test(x.url)&&!x.url.includes('google.com/search');
      });
      var seen={};
      items=items.filter(function(x){if(seen[x.title])return false;seen[x.title]=true;return true;});
      return JSON.stringify({blocked:false,items:items.slice(0,8)});
     })();
    """.trimIndent()
    view?.evaluateJavascript(script){raw->
     if(completed)return@evaluateJavascript
     try{
      val decoded=org.json.JSONTokener(raw?: "null").nextValue() as? String
      val payload=JSONObject(decoded?: "{}")
      if(payload.optBoolean("blocked")){finish(emptyList(),"blocked");return@evaluateJavascript}
      val array=payload.optJSONArray("items")?:org.json.JSONArray()
      val results=mutableListOf<GoogleProductResult>()
      for(i in 0 until array.length()){
       val item=array.optJSONObject(i)?:continue
       val title=item.optString("title").trim()
       val snippet=item.optString("snippet").trim()
       val url=item.optString("url")
       if(title.isNotBlank()&&!title.contains("Google Search",true)&&!title.contains("Google",true)){
        results.add(GoogleProductResult(title,snippet,url))
       }
      }
      val sorted=results.distinctBy{it.title}.sortedByDescending{
       (if(it.snippet.contains(variants.first()))8 else 0)+
       (if(it.title.contains(variants.first()))12 else 0)+
       (if(it.snippet.contains("barcode",true)||it.snippet.contains("بارکد"))2 else 0)
      }.take(5)
      finish(sorted,if(sorted.isEmpty())"noresults" else null)
     }catch(_:Exception){finish(emptyList(),"blocked")}
    }
   }
  }
  handler.postAtTime({if(!completed)finish(emptyList(),"timeout")},web,android.os.SystemClock.uptimeMillis()+20000)
  val encoded=java.net.URLEncoder.encode(query,"UTF-8")
  web.loadUrl("https://www.google.com/search?gbv=1&num=10&q="+encoded)
 }

 private fun manualAdd(){val field=EditText(this).apply{hint="بارکد کالا"};AlertDialog.Builder(this).setTitle("افزودن به صندوق").setView(field).setNegativeButton("انصراف",null).setPositiveButton("افزودن"){_,_->val code=field.text.toString().trim();val p=db.findProduct(code);if(p==null)Toast.makeText(this,"کالا پیدا نشد",Toast.LENGTH_SHORT).show()else{val l=basket[code];if(l==null)basket[code]=Line(code,p.name,p.price)else l.quantity++;showCheckout()}}.show()}

 private fun tabs(){
  val active=if(page==0)inventoryTab else checkoutTab
  val inactive=if(page==0)checkoutTab else inventoryTab
  active.background=shape(Color.rgb(221,244,240),15);active.setTextColor(tealDark);active.typeface=Typeface.DEFAULT_BOLD
  inactive.background=shape(Color.WHITE,15);inactive.setTextColor(muted);inactive.typeface=Typeface.DEFAULT
 }

 private fun heading(title:String,sub:String){
  body.addView(TextView(this).apply{text=title;textSize=23f;setTextColor(ink);typeface=Typeface.create("sans-serif",Typeface.BOLD);setPadding(dp(2),dp(8),dp(2),dp(2))})
  body.addView(TextView(this).apply{text=sub;textSize=12f;setTextColor(muted);setPadding(dp(2),dp(1),dp(2),dp(13))})
 }
 private fun sectionTitle(title:String,sub:String){
  val wrap=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(2),dp(11),dp(2),dp(7))}
  wrap.addView(TextView(this).apply{text=title;textSize=16f;setTextColor(ink);typeface=Typeface.DEFAULT_BOLD})
  wrap.addView(TextView(this).apply{text=sub;textSize=10f;setTextColor(muted);setPadding(0,dp(2),0,0)})
  body.addView(wrap)
 }
 private fun statCard(title:String,value:String,sub:String,accent:Int):LinearLayout{
  val c=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(13),dp(13),dp(13),dp(13));background=shape(Color.WHITE,18,lineColor)}
  c.addView(TextView(this).apply{text=title;textSize=11f;setTextColor(muted)})
  c.addView(TextView(this).apply{text=value;textSize=23f;setTextColor(accent);typeface=Typeface.DEFAULT_BOLD;setPadding(0,dp(3),0,dp(1))})
  c.addView(TextView(this).apply{text=sub;textSize=10f;setTextColor(muted)})
  return c
 }
 private fun secondaryAction(label:String,click:()->Unit)=Button(this).apply{text=label;isAllCaps=false;textSize=11f;setTextColor(tealDark);background=shape(Color.WHITE,14,lineColor);setOnClickListener{click()}}

 private fun card(title:String,sub:String){val c=panel();addLabel(c,title,13,tealDark,true);addLabel(c,sub,18,ink,true);body.addView(c)}

 private fun panel()=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;layoutDirection=View.LAYOUT_DIRECTION_RTL;setPadding(dp(15),dp(13),dp(15),dp(13));background=shape(Color.WHITE,18,lineColor);elevation=dp(1).toFloat();layoutParams=LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(9)}}

 private fun addLabel(parent:LinearLayout,textValue:String,size:Int,color:Int,bold:Boolean=false){
  parent.addView(TextView(this).apply{text=textValue;textSize=size.toFloat();setTextColor(color);if(bold)typeface=Typeface.DEFAULT_BOLD;gravity=Gravity.RIGHT;setPadding(0,dp(3),0,dp(3))})
 }

 private fun empty(message:String){
  val c=panel().apply{gravity=Gravity.CENTER;background=shape(Color.rgb(239,246,247),18)}
  addLabel(c,"▤",25,teal,true)
  c.addView(TextView(this).apply{text=message;textSize=13f;setTextColor(muted);gravity=Gravity.CENTER;setLineSpacing(dp(4).toFloat(),1f);setPadding(dp(8),dp(5),dp(8),dp(5))})
  body.addView(c)
 }

 private fun action(textValue:String,click:()->Unit){
  body.addView(Button(this).apply{text=textValue;isAllCaps=false;textSize=13f;typeface=Typeface.DEFAULT_BOLD;setTextColor(Color.WHITE);background=shape(tealDark,15);setOnClickListener{click()}},LinearLayout.LayoutParams(-1,dp(51)).apply{bottomMargin=dp(9)})
 }

 private fun mini(textValue:String,click:()->Unit)=Button(this).apply{text=textValue;isAllCaps=false;textSize=11f;setTextColor(tealDark);background=shape(Color.rgb(231,244,242),12);setOnClickListener{click()}}
 private fun dp(value:Int)=(value*resources.displayMetrics.density).toInt()
 override fun onDestroy(){backgroundExecutor.shutdown();super.onDestroy()}
}
