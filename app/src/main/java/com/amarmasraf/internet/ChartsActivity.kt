package com.amarmasraf.internet

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.res.ColorStateList
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.ConnectivityManager
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

class ChartsActivity:AppCompatActivity(){
 private var mode=0
 private lateinit var root:LinearLayout
 private var permissionMissing=false
 private var appliedCalendar: String? = null
 private var appliedLanguage: String? = null
 override fun onCreate(b:Bundle?){super.onCreate(b);if(UsageFeatureUtils.hasUsageAccess(this))build()else showPermissionScreen()}
 override fun onResume(){super.onResume();val settings=getSharedPreferences("settings", Context.MODE_PRIVATE);val selectedCalendar=settings.getString("calendar", "solar");val selectedLanguage=settings.getString("language", "system");if(appliedCalendar!=null&&(appliedCalendar!=selectedCalendar||appliedLanguage!=selectedLanguage)){appliedCalendar=selectedCalendar;appliedLanguage=selectedLanguage;build();return};if(permissionMissing&&UsageFeatureUtils.hasUsageAccess(this)){permissionMissing=false;build()}}
 private fun showPermissionScreen(){
  permissionMissing=true
  root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;setPadding(24,30,24,30);background = Design3D.screenBackground(this@ChartsActivity)}
  root.addView(TextView(this).apply{text=LanguageCalendar.text(this, "برای محاسبه نمودارها، دسترسی «آمار مصرف» را در تنظیمات اندروید فعال کنید.", "Enable Usage Access in Android settings to calculate charts.");textSize=16f;gravity=Gravity.CENTER;setTextColor(ThemeManager.color(this@ChartsActivity,"text"))})
  root.addView(Button(this).apply{text=LanguageCalendar.text(this, "باز کردن تنظیمات دسترسی", "Open access settings");setOnClickListener{startActivity(Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS))}})
  setContentView(root)
 }
 private data class Snapshot(
  val hourly:List<Long>,
  val mobile:List<Long>,
  val wifi:List<Long>,
  val currentMobile:Long,
  val currentWifi:Long,
  val previousTotal:Long
 )
 private var loadJob:kotlinx.coroutines.Job?=null
 private fun build(){
  appliedCalendar = getSharedPreferences("settings", Context.MODE_PRIVATE).getString("calendar", "solar")
  appliedLanguage = getSharedPreferences("settings", Context.MODE_PRIVATE).getString("language", "system")
  root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(18,25,18,30);background = Design3D.screenBackground(this@ChartsActivity)}
  root.addView(TextView(this).apply{text=LanguageCalendar.text(this, "📊 نمودار و تاریخچه مصرف", "📊 Usage charts and history");textSize=22f;typeface=Typeface.DEFAULT_BOLD;setTextColor(ThemeManager.color(this@ChartsActivity, "text"));setPadding(0,0,0,15)})
  val actions=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
  actions.addView(Button(this).apply{text=LanguageCalendar.text(this, "⚙ امکانات", "⚙ Settings");setOnClickListener{startActivity(Intent(this@ChartsActivity,AdvancedUsageActivity::class.java))}})
  actions.addView(Button(this).apply{text="📄 CSV";setOnClickListener{startActivity(Intent(this@ChartsActivity,CsvExportActivity::class.java))}})
  root.addView(actions)
  val tabs=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
  listOf(LanguageCalendar.text(this, "روزانه", "Daily"),LanguageCalendar.text(this, "ماهانه", "Monthly"),LanguageCalendar.text(this, "سالانه", "Yearly")).forEachIndexed{i,t->tabs.addView(tab(t,i==mode){mode=i;build()})}
  root.addView(tabs)
  root.addView(TextView(this).apply{text=when(mode){0->LanguageCalendar.text(this@ChartsActivity, "۹۰ روز اخیر", "Last 90 days");1->LanguageCalendar.text(this@ChartsActivity, "۲۴ ماه اخیر", "Last 24 months");else->LanguageCalendar.text(this@ChartsActivity, "۱۰ سال اخیر", "Last 10 years")};textSize=15f;typeface=Typeface.DEFAULT_BOLD;setTextColor(ThemeManager.color(this@ChartsActivity, "text"));setPadding(0,20,0,10)})
  val loading=TextView(this).apply{text=LanguageCalendar.text(this, "در حال محاسبه آمار…", "Calculating usage…");textSize=14f;gravity=Gravity.CENTER;setTextColor(ThemeManager.color(this@ChartsActivity,"muted"));setPadding(0,35,0,35)}
  root.addView(loading)
  val targetRoot=root
  val selectedMode=mode
  setContentView(ScrollView(this).apply{addView(targetRoot)})
  loadJob?.cancel()
  loadJob=lifecycleScope.launch {
   val snapshot=withContext(Dispatchers.IO){loadSnapshot(selectedMode)}
   if(isFinishing || isDestroyed || mode!=selectedMode || root!==targetRoot)return@launch
   targetRoot.removeView(loading)
   if(selectedMode==0)targetRoot.addView(createHourly(snapshot.hourly))
   targetRoot.addView(createChart("سیم‌کارت",snapshot.mobile))
   targetRoot.addView(createChart("وای‌فای",snapshot.wifi))
   targetRoot.addView(insights(snapshot,selectedMode))
   targetRoot.addView(summary(snapshot))
  }
 }
 private fun loadSnapshot(selectedMode:Int):Snapshot{
  val manager=getSystemService(Context.NETWORK_STATS_SERVICE) as NetworkStatsManager
  val hourly=if(selectedMode==0)(0..23).map{h->hourRange(h).let{query(manager,ConnectivityManager.TYPE_MOBILE,it.first,it.second)+query(manager,ConnectivityManager.TYPE_WIFI,it.first,it.second)}}else emptyList()
  val ranges=when(selectedMode){
   0->(89 downTo 0).map{dayRange(-it)}
   1->(23 downTo 0).map{monthRange(-it)}
   else->(9 downTo 0).map{yearRange(-it)}
  }
  val mobile=ranges.map{query(manager,ConnectivityManager.TYPE_MOBILE,it.first,it.second)}
  val wifi=ranges.map{query(manager,ConnectivityManager.TYPE_WIFI,it.first,it.second)}
  val current=when(selectedMode){0->dayRange(0);1->monthRange(0);else->yearRange(0)}
  val previous=when(selectedMode){0->dayRange(-1);1->monthRange(-1);else->yearRange(-1)}
  val now=System.currentTimeMillis()
  val currentMobile=query(manager,ConnectivityManager.TYPE_MOBILE,current.first,minOf(current.second,now))
  val currentWifi=query(manager,ConnectivityManager.TYPE_WIFI,current.first,minOf(current.second,now))
  val previousTotal=query(manager,ConnectivityManager.TYPE_MOBILE,previous.first,previous.second)+query(manager,ConnectivityManager.TYPE_WIFI,previous.first,previous.second)
  return Snapshot(hourly,mobile,wifi,currentMobile,currentWifi,previousTotal)
 }
 private fun tab(title:String,selected:Boolean,action:()->Unit)=CardView(this).apply{
  radius=Design3D.dp(context,24).toFloat();cardElevation=Design3D.dp(context,16).toFloat();maxCardElevation=Design3D.dp(context,24).toFloat();setCardBackgroundColor(Color.TRANSPARENT);background=if(selected)Design3D.accentGradient(context,22)else Design3D.glass(context,22)
  layoutParams=LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(3,0,3,0)};setOnClickListener{action()}
  addView(TextView(context).apply{text=title;textSize=12f;setTextColor(if(selected) Color.WHITE else ThemeManager.color(this@ChartsActivity, "text"));gravity=Gravity.CENTER;setPadding(8,14,8,14)})
 }

 /** Collapsed colourful 3D card: body stays hidden until Ali taps the header. */
 private fun collapsibleCard(title:String,subtitle:String,colourIndex:Int,body:View):CardView{
  val card=CardView(this).apply{radius=Design3D.dp(context,24).toFloat();cardElevation=Design3D.dp(context,16).toFloat();maxCardElevation=Design3D.dp(context,24).toFloat();setCardBackgroundColor(Color.TRANSPARENT);background=Design3D.colourful(context,colourIndex,24);layoutParams=LinearLayout.LayoutParams(-1,-2).apply{setMargins(0,0,0,16)}}
  val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(18,16,18,16)}
  val header=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;isClickable=true;isFocusable=true}
  val titles=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;layoutParams=LinearLayout.LayoutParams(0,-2,1f)}
  titles.addView(TextView(this).apply{text=title;textSize=16f;typeface=Typeface.DEFAULT_BOLD;setTextColor(Color.WHITE)})
  titles.addView(TextView(this).apply{text=subtitle;textSize=11f;setTextColor(Color.argb(220,255,255,255));setPadding(0,3,0,0)})
  val chevron=TextView(this).apply{text=LanguageCalendar.text(this@ChartsActivity,"⌄ باز کن","⌄ Open");textSize=12f;typeface=Typeface.DEFAULT_BOLD;setTextColor(Color.WHITE);setPadding(14,8,14,8);background=Design3D.pill(this@ChartsActivity);elevation=Design3D.dp(this@ChartsActivity,5).toFloat()}
  header.addView(titles);header.addView(chevron)
  body.visibility=View.GONE
  header.setOnClickListener{
   val opening=body.visibility!=View.VISIBLE
   body.visibility=if(opening)View.VISIBLE else View.GONE
   chevron.text=if(opening)LanguageCalendar.text(this@ChartsActivity,"⌃ ببند","⌃ Close") else LanguageCalendar.text(this@ChartsActivity,"⌄ باز کن","⌄ Open")
   if(opening){body.alpha=0f;body.translationY=Design3D.dp(this@ChartsActivity,14).toFloat();body.animate().alpha(1f).translationY(0f).setDuration(300).start()}
  }
  box.addView(header);box.addView(body);card.addView(box);return card
 }
 private fun detailRow(label:String,value:Long,maxValue:Long):LinearLayout{
  val row=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;setPadding(0,3,0,3)}
  row.addView(TextView(this).apply{text=label;setTextColor(Color.argb(220,255,255,255));textSize=9f;layoutParams=LinearLayout.LayoutParams(Design3D.dp(this@ChartsActivity,64),-2)})
  row.addView(ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=1000;progress=((value.toDouble()/maxValue.coerceAtLeast(1L))*1000).toInt().coerceIn(0,1000);progressTintList=ColorStateList.valueOf(Color.WHITE);progressBackgroundTintList=ColorStateList.valueOf(Color.argb(70,255,255,255));layoutParams=LinearLayout.LayoutParams(0,Design3D.dp(this@ChartsActivity,9),1f).apply{setMargins(6,3,6,3)}})
  row.addView(TextView(this).apply{text=format(value);setTextColor(Color.argb(220,255,255,255));textSize=9f})
  return row
 }
 private fun createHourly(values:List<Long>):CardView{
  val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(0,10,0,0)}
  body.addView(SmoothChartView(this).apply{this.values=values;lineColor=Color.WHITE;formatValue={format(it)};layoutParams=LinearLayout.LayoutParams(-1,Design3D.dp(this@ChartsActivity,190))})
  val maxValue=values.maxOrNull()?.coerceAtLeast(1L)?:1L
  values.forEachIndexed{h,v->body.addView(detailRow(String.format(Locale.US,"%02d:00",h),v,maxValue))}
  return collapsibleCard(LanguageCalendar.text(this,"⏱ مصرف ساعتی امروز","⏱ Today's hourly usage"),LanguageCalendar.text(this,"مجموع امروز: ","Today total: ")+format(values.sum()),8,body)
 }
 private fun createChart(title:String,data:List<Long>):CardView{
  val isMobile=title=="سیم‌کارت"
  val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(0,10,0,0)}
  body.addView(SmoothChartView(this).apply{values=data;lineColor=Color.WHITE;formatValue={format(it)};layoutParams=LinearLayout.LayoutParams(-1,Design3D.dp(this@ChartsActivity,190))})
  val maxValue=data.maxOrNull()?.coerceAtLeast(1L)?:1L
  data.indices.forEach{i->
   val offset=i-(data.size-1)
   val label=when(mode){0->if(offset==0)LanguageCalendar.text(this@ChartsActivity,"امروز","Today") else if(LanguageCalendar.isEnglish(this@ChartsActivity)) (-offset).toString()+" days ago" else (-offset).toString()+" روز پیش";1->LanguageCalendar.monthYear(this@ChartsActivity,monthDate(offset).time);else->LanguageCalendar.year(this@ChartsActivity,yearDate(offset).time)}
   body.addView(detailRow(label,data[i],maxValue))
  }
  val shownTitle=if(isMobile)LanguageCalendar.text(this,"📶 سیم‌کارت","📶 Mobile") else LanguageCalendar.text(this,"📡 وای‌فای","📡 Wi-Fi")
  return collapsibleCard(shownTitle,LanguageCalendar.text(this,"مجموع بازه: ","Range total: ")+format(data.sum()),if(isMobile)0 else 4,body)
 }
 private fun insights(snapshot:Snapshot,selectedMode:Int):CardView{
  val combined=snapshot.mobile.indices.map{snapshot.mobile[it]+snapshot.wifi[it]}
  val total=combined.sum()
  val average=if(combined.isNotEmpty())total/combined.size else 0L
  val peak=combined.maxOrNull()?:0L
  val peakIndex=combined.indexOf(peak)
  val peakOffset=peakIndex-(combined.size-1)
  val peakLabel=when(selectedMode){
   0->if(peakOffset==0)LanguageCalendar.text(this@ChartsActivity, "امروز", "Today") else if(LanguageCalendar.isEnglish(this@ChartsActivity)) (-peakOffset).toString()+" days ago" else (-peakOffset).toString()+" روز پیش"
   1->LanguageCalendar.monthYear(this@ChartsActivity, monthDate(peakOffset).time)
   else->LanguageCalendar.year(this@ChartsActivity, yearDate(peakOffset).time)
  }
  val mobileTotal=snapshot.mobile.sum()
  val mobileShare=if(total>0)mobileTotal.toDouble()*100.0/total else 0.0
  val busiestHour=if(snapshot.hourly.isNotEmpty())snapshot.hourly.indices.maxByOrNull{snapshot.hourly[it]} else null
  val hourLine=if(busiestHour!=null)LanguageCalendar.text(this@ChartsActivity, "\n⏰ پرمصرف‌ترین ساعت امروز: "+String.format(Locale.US,"%02d:00",busiestHour)+" • "+format(snapshot.hourly[busiestHour]), "\n⏰ Busiest hour today: "+String.format(Locale.US,"%02d:00",busiestHour)+" • "+format(snapshot.hourly[busiestHour])) else ""
  val body=TextView(this).apply{
   text=LanguageCalendar.text(this@ChartsActivity,
    "بینش این نمودار\nمجموع بازه: "+format(total)+"\nمیانگین هر دوره: "+format(average)+"\n🏆 رکورد مصرف: "+peakLabel+" • "+format(peak)+"\n⚖️ سهم سیم‌کارت: "+String.format(Locale.US,"%.0f",mobileShare)+"٪ • سهم وای‌فای: "+String.format(Locale.US,"%.0f",100.0-mobileShare)+"٪"+hourLine,
    "Chart insights\nRange total: "+format(total)+"\nAverage per period: "+format(average)+"\n🏆 Peak usage: "+peakLabel+" • "+format(peak)+"\n⚖️ Mobile share: "+String.format(Locale.US,"%.0f",mobileShare)+"% • Wi-Fi share: "+String.format(Locale.US,"%.0f",100.0-mobileShare)+"%"+hourLine)
   textSize=14f;setTextColor(Color.WHITE);setPadding(0,12,0,4)
  }
  return collapsibleCard(LanguageCalendar.text(this,"💡 بینش این نمودار","💡 Chart insights"),LanguageCalendar.text(this,"مجموع بازه: ","Range total: ")+format(total),1,body)
 }
 private fun summary(snapshot:Snapshot):CardView{
  val current=snapshot.currentMobile+snapshot.currentWifi
  val prior=snapshot.previousTotal
  val change=if(prior>0)((current-prior).toDouble()/prior*100.0) else 0.0
  val comparison=if(prior<=0)LanguageCalendar.text(this, "برای بازه قبلی داده کافی نیست", "Not enough data for the previous period") else if(LanguageCalendar.isEnglish(this@ChartsActivity)) String.format(Locale.US,"Change from previous period: %.0f%% %s",kotlin.math.abs(change),if(change>=0)"higher" else "lower") else String.format(Locale.US,"تغییر نسبت به بازه قبل: %.0f%% %s",kotlin.math.abs(change),if(change>=0)"بیشتر" else "کمتر")
  val body=TextView(this).apply{text=if(LanguageCalendar.isEnglish(this@ChartsActivity)) "Current vs previous period\nMobile: "+format(snapshot.currentMobile)+"\nWi-Fi: "+format(snapshot.currentWifi)+"\nCurrent total: "+format(current)+"\nPrevious total: "+format(prior)+"\n"+comparison else "مقایسه بازه فعلی با بازه قبل\nسیم‌کارت: "+format(snapshot.currentMobile)+"\nWi‑Fi: "+format(snapshot.currentWifi)+"\nمجموع فعلی: "+format(current)+"\nمجموع بازه قبل: "+format(prior)+"\n"+comparison;textSize=14f;setTextColor(Color.WHITE);setPadding(0,12,0,4)}
  return collapsibleCard(LanguageCalendar.text(this,"⚖️ مقایسه با بازه قبل","⚖️ Compared with previous period"),LanguageCalendar.text(this,"مجموع فعلی: ","Current total: ")+format(current),2,body)
 }
 private fun query(m:NetworkStatsManager,t:Int,s:Long,e:Long):Long=try{val x=m.querySummary(t,null,s,e);val b=NetworkStats.Bucket();var z=0L;while(x.hasNextBucket()){x.getNextBucket(b);z+=b.rxBytes+b.txBytes};x.close();z}catch(_:Exception){0L}
 private fun dayRange(o:Int):Pair<Long,Long>{val c=Calendar.getInstance();c.add(Calendar.DAY_OF_YEAR,o);c.set(Calendar.HOUR_OF_DAY,0);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);val s=c.timeInMillis;c.add(Calendar.DAY_OF_YEAR,1);return Pair(s,c.timeInMillis)}
 private fun hourRange(h:Int):Pair<Long,Long>{val c=Calendar.getInstance();c.set(Calendar.HOUR_OF_DAY,h);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);val s=c.timeInMillis;return Pair(s,s+3600000L)}
 private fun monthRange(o:Int):Pair<Long,Long>{val c=Calendar.getInstance();c.add(Calendar.MONTH,o);c.set(Calendar.DAY_OF_MONTH,1);c.set(Calendar.HOUR_OF_DAY,0);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);val s=c.timeInMillis;c.add(Calendar.MONTH,1);return Pair(s,c.timeInMillis)}
 private fun yearRange(o:Int):Pair<Long,Long>{val c=Calendar.getInstance();c.add(Calendar.YEAR,o);c.set(Calendar.MONTH,0);c.set(Calendar.DAY_OF_MONTH,1);c.set(Calendar.HOUR_OF_DAY,0);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);val s=c.timeInMillis;c.add(Calendar.YEAR,1);return Pair(s,c.timeInMillis)}
 private fun monthDate(o:Int):Date{val c=Calendar.getInstance();c.add(Calendar.MONTH,o);return c.time}
 private fun yearDate(o:Int):Date{val c=Calendar.getInstance();c.add(Calendar.YEAR,o);return c.time}
 private fun format(b:Long):String{val gb=b/1024.0/1024.0/1024.0;return if(gb>=1)String.format(Locale.US,"%.2f GB",gb)else String.format(Locale.US,"%.0f MB",b/1024.0/1024.0)}
}