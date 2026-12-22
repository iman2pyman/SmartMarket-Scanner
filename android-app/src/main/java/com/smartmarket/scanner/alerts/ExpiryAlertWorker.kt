package com.smartmarket.scanner.alerts
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.smartmarket.scanner.data.StoreDb
import java.time.LocalDate
class ExpiryAlertWorker(context:Context,params:WorkerParameters):CoroutineWorker(context,params){
 override suspend fun doWork():Result{
  val db=StoreDb(applicationContext);val today=LocalDate.now()
  val rows=db.allProducts().filter{row->val date=row.nearestExpiry?:return@filter false;runCatching{!LocalDate.parse(date).isAfter(today.plusDays(5))}.getOrDefault(false)}
  if(rows.isNotEmpty()){
   val expired=rows.count{runCatching{LocalDate.parse(it.nearestExpiry).isBefore(today)}.getOrDefault(false)}
   val soon=rows.size-expired
   val message=listOfNotNull(if(expired>0)"$expired کالای منقضی" else null,if(soon>0)"$soon کالا با انقضای حداکثر تا ۵ روز آینده" else null).joinToString("، ")
   val manager=applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
   if(Build.VERSION.SDK_INT>=26)manager.createNotificationChannel(NotificationChannel(CHANNEL,"هشدار انقضای کالا",NotificationManager.IMPORTANCE_DEFAULT))
   val n=NotificationCompat.Builder(applicationContext,CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("هشدار موجودی SmartMarket").setContentText(message).setStyle(NotificationCompat.BigTextStyle().bigText(message)).setAutoCancel(true).build()
   runCatching{NotificationManagerCompat.from(applicationContext).notify(5105,n)}
  }
  db.close();return Result.success()
 }
 companion object{const val CHANNEL="expiry_alerts"}
}