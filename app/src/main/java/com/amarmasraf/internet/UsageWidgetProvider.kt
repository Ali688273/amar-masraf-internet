package com.amarmasraf.internet
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.net.ConnectivityManager
class UsageWidgetProvider:AppWidgetProvider(){
 override fun onUpdate(c:Context,m:AppWidgetManager,ids:IntArray){ids.forEach{update(c,m,it)}}
 private fun update(c:Context,m:AppWidgetManager,id:Int){
  val p=UsageFeatureUtils.billingPeriod(c)
  val now=System.currentTimeMillis()
  val mobile=UsageFeatureUtils.queryTotal(c,ConnectivityManager.TYPE_MOBILE,p.start,now)
  val wifi=UsageFeatureUtils.queryTotal(c,ConnectivityManager.TYPE_WIFI,p.start,now)
  val today=UsageFeatureUtils.totalMobileWifi(c,UsageFeatureUtils.today())
  val prefs=c.getSharedPreferences("settings",Context.MODE_PRIVATE)
  val limit=(prefs.getFloat("monthly_limit_gb",10f).coerceAtLeast(0.1f)*1024.0*1024.0*1024.0).toLong()
  val remaining=(limit-mobile).coerceAtLeast(0L)
  val percent=if(limit>0L)(mobile.toDouble()*100.0/limit).toInt().coerceIn(0,100) else 0
  val v=RemoteViews(c.packageName,R.layout.widget_usage)
  v.setTextViewText(R.id.widget_title,"📶 آمار مصرف اینترنت • $percent٪ بسته")
  v.setTextViewText(R.id.widget_value,
   "سیم‌کارت "+UsageFeatureUtils.formatBytes(mobile)+" از "+UsageFeatureUtils.formatBytes(limit)+
   "\nباقی‌مانده بسته "+UsageFeatureUtils.formatBytes(remaining)+
   "\nWi‑Fi "+UsageFeatureUtils.formatBytes(wifi)+" • امروز "+UsageFeatureUtils.formatBytes(today))
  val open=PendingIntent.getActivity(c,7201,Intent(c,MainActivity::class.java),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  v.setOnClickPendingIntent(R.id.widget_title,open)
  v.setOnClickPendingIntent(R.id.widget_value,open)
  m.updateAppWidget(id,v)
 }
}
