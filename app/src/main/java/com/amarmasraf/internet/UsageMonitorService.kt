package com.amarmasraf.internet
import android.app.*
import android.content.Intent
import android.net.ConnectivityManager
import android.os.*
import androidx.core.app.NotificationCompat

class UsageMonitorService:Service(){
 private val handler=Handler(Looper.getMainLooper())
 private val updater=object:Runnable{override fun run(){getSystemService(NotificationManager::class.java).notify(7101,notification());handler.postDelayed(this,60000)}}
 override fun onCreate(){super.onCreate();createChannel();startForeground(7101,notification());handler.postDelayed(updater,60000)}
 override fun onDestroy(){handler.removeCallbacks(updater);super.onDestroy()}
 override fun onStartCommand(i:Intent?,flags:Int,id:Int):Int{return START_STICKY}
 private fun createChannel(){if(Build.VERSION.SDK_INT>=26)getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("live_usage","مصرف لحظه‌ای اینترنت",NotificationManager.IMPORTANCE_LOW))}
 private fun notification():Notification{
  val p=UsageFeatureUtils.billingPeriod(this)
  val m=UsageFeatureUtils.queryTotal(this,ConnectivityManager.TYPE_MOBILE,p.start,System.currentTimeMillis())
  val w=UsageFeatureUtils.queryTotal(this,ConnectivityManager.TYPE_WIFI,p.start,System.currentTimeMillis())
  val pi=PendingIntent.getActivity(this,7102,Intent(this,MainActivity::class.java),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  val prefs=getSharedPreferences("settings",android.content.Context.MODE_PRIVATE)
  val limit=(prefs.getFloat("monthly_limit_gb",10f).coerceAtLeast(0.1f)*1024.0*1024.0*1024.0).toLong()
  val remaining=(limit-m).coerceAtLeast(0L)
  val percent=if(limit>0L)(m.toDouble()*100.0/limit).toInt().coerceIn(0,100) else 0
  val today=UsageFeatureUtils.totalMobileWifi(this,UsageFeatureUtils.today())
  return NotificationCompat.Builder(this,"live_usage").setSmallIcon(android.R.drawable.stat_sys_download)
   .setContentTitle("آمار مصرف اینترنت • $percent٪ بسته")
   .setContentText("سیم‌کارت "+UsageFeatureUtils.formatBytes(m)+" • باقی‌مانده "+UsageFeatureUtils.formatBytes(remaining))
   .setStyle(NotificationCompat.BigTextStyle().bigText("سیم‌کارت "+UsageFeatureUtils.formatBytes(m)+" از "+UsageFeatureUtils.formatBytes(limit)+"\nباقی‌مانده بسته "+UsageFeatureUtils.formatBytes(remaining)+"\nWi‑Fi "+UsageFeatureUtils.formatBytes(w)+" • مصرف امروز "+UsageFeatureUtils.formatBytes(today)))
   .setProgress(100,percent,false)
   .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(pi).build()
 }
 override fun onBind(i:Intent?):IBinder?=null
}