package com.smartmarket.scanner.alerts
import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit
object ExpiryAlertScheduler{
 fun schedule(context:Context){val request=PeriodicWorkRequestBuilder<ExpiryAlertWorker>(24,TimeUnit.HOURS).build();WorkManager.getInstance(context).enqueueUniquePeriodicWork("smartmarket-expiry-alerts",ExistingPeriodicWorkPolicy.KEEP,request)}
}