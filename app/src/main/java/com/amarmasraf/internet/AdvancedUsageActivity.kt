package com.amarmasraf.internet

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.NetworkInterface
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import java.util.Collections

class AdvancedUsageActivity : AppCompatActivity() {
    private val prefs by lazy { getSharedPreferences("settings", Context.MODE_PRIVATE) }
    private lateinit var root: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); build() }

    private fun build() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20,25,20,30)
            background = Design3D.screenBackground(this@AdvancedUsageActivity)
        }
        root.addView(TextView(this).apply {
            text=LanguageCalendar.text(this, "⚙️ امکانات پیشرفته مصرف", "⚙️ Advanced usage options"); textSize=22f; setTextColor(ThemeManager.color(this@AdvancedUsageActivity, "text")); setPadding(0,0,0,15)
        })

        if (!UsageFeatureUtils.hasUsageAccess(this)) {
            root.addView(card("دسترسی لازم است", "برای محاسبه درست گزارش‌ها، دسترسی آمار مصرف را در تنظیمات اندروید فعال کنید.").apply {
                setOnClickListener { startActivity(Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
            })
        }

        // Moved from Home at Ali's request: package status/forecast lives in Settings.
        root.addView(card("📦 وضعیت بسته و پیش‌بینی مصرف", packageForecastStatus()))
        root.addView(card("📅 بودجه امروز", todayBudget()))
        root.addView(TextView(this).apply {
            text=LanguageCalendar.text(this, "⚙️ تنظیمات بسته اینترنت", "⚙️ Data plan settings"); textSize=17f; typeface=Design3D.bold; setTextColor(ThemeManager.color(this@AdvancedUsageActivity, "text")); setPadding(0,14,0,4)
        })

        root.addView(Button(this).apply {
            text = LanguageCalendar.text(this, "🎨 انتخاب تم و رنگ کارت‌ها", "🎨 Choose theme and card colors")
            setTextColor(android.graphics.Color.WHITE)
            background=Design3D.accentGradient(this@AdvancedUsageActivity,16); elevation=Design3D.dp(this@AdvancedUsageActivity,8).toFloat()
            setOnClickListener { showThemePicker() }
        })

        root.addView(Button(this).apply {
            text = LanguageCalendar.text(this@AdvancedUsageActivity, "🌐 زبان برنامه: " + if (LanguageCalendar.isEnglish(this@AdvancedUsageActivity)) "English" else "فارسی", "🌐 App language: " + if (LanguageCalendar.isEnglish(this@AdvancedUsageActivity)) "English" else "Persian")
            setTextColor(android.graphics.Color.WHITE)
            background=Design3D.accentGradient(this@AdvancedUsageActivity,16); elevation=Design3D.dp(this@AdvancedUsageActivity,8).toFloat()
            setOnClickListener { showLanguagePicker() }
        })
        root.addView(Button(this).apply {
            val solar = LanguageCalendar.isSolar(this@AdvancedUsageActivity)
            text = LanguageCalendar.text(this@AdvancedUsageActivity, "📅 تقویم: " + if (solar) "خورشیدی" else "میلادی", "📅 Calendar: " + if (solar) "Solar Hijri" else "Gregorian")
            setTextColor(android.graphics.Color.WHITE)
            background=Design3D.accentGradient(this@AdvancedUsageActivity,16); elevation=Design3D.dp(this@AdvancedUsageActivity,8).toFloat()
            setOnClickListener { showCalendarPicker() }
        })

        root.addView(settingInfo("حجم بسته اینترنت در هر چرخه قبض (گیگابایت)\nمثال: 10 یعنی بسته ۱۰ گیگابایتی.", "Data allowance per billing cycle (GB)\nExample: 10 means a 10 GB plan."))
        val monthlyLimit=EditText(this).apply { hint=LanguageCalendar.text(this@AdvancedUsageActivity, "حجم بسته به گیگابایت", "Data allowance in GB"); setText(prefs.getFloat("monthly_limit_gb",10f).toString()); inputType=8194; setTextColor(ThemeManager.color(this@AdvancedUsageActivity, "text")); setHintTextColor(ThemeManager.color(this@AdvancedUsageActivity, "muted")); background=Design3D.glass(this@AdvancedUsageActivity,14); elevation=Design3D.dp(this@AdvancedUsageActivity,6).toFloat(); setPadding(Design3D.dp(this@AdvancedUsageActivity,14),Design3D.dp(this@AdvancedUsageActivity,12),Design3D.dp(this@AdvancedUsageActivity,14),Design3D.dp(this@AdvancedUsageActivity,12)) }
        root.addView(monthlyLimit)
        root.addView(settingInfo("درصد هشدار بسته (۱ تا ۱۰۰)\nمثال: 80 یعنی هشدار هنگام رسیدن مصرف به ۸۰٪ حجم بسته؛ فقط وقتی هشدارها را روشن کنید.", "Data-limit alert percentage (1–100)\nExample: 80 means alert at 80% of the plan; alerts must be enabled."))
        val warning=EditText(this).apply { hint=LanguageCalendar.text(this@AdvancedUsageActivity, "درصد هشدار، ۱ تا ۱۰۰", "Alert percentage, 1–100"); setText(prefs.getInt("warning_percent",80).toString()); inputType=2; setTextColor(ThemeManager.color(this@AdvancedUsageActivity, "text")); setHintTextColor(ThemeManager.color(this@AdvancedUsageActivity, "muted")); background=Design3D.glass(this@AdvancedUsageActivity,14); elevation=Design3D.dp(this@AdvancedUsageActivity,6).toFloat(); setPadding(Design3D.dp(this@AdvancedUsageActivity,14),Design3D.dp(this@AdvancedUsageActivity,12),Design3D.dp(this@AdvancedUsageActivity,14),Design3D.dp(this@AdvancedUsageActivity,12)) }
        root.addView(warning)
        root.addView(settingInfo("هشدارها به‌صورت پیش‌فرض خاموش‌اند. برای دریافت هشدار رسیدن به درصد بالا، این گزینه را روشن کنید.", "Alerts are off by default. Turn this on to receive data-limit notifications."))
        val notifications=Switch(this).apply { text=LanguageCalendar.text(this, "فعال بودن هشدارهای مصرف", "Enable usage alerts"); setTextColor(ThemeManager.color(this@AdvancedUsageActivity, "text")); isChecked=prefs.getBoolean("notifications_configured", false) && prefs.getBoolean("notifications", false) }
        root.addView(notifications)

        root.addView(settingInfo("بودجه مصرف روزانه (مگابایت)\nمثال: 500 یعنی هدف روزانه ۵۰۰ مگابایت؛ برای نمایش مقایسه مصرف امروز استفاده می‌شود.", "Daily usage budget (MB)\nExample: 500 MB is your daily target, used to compare today's usage."))
        val daily=EditText(this).apply { hint=LanguageCalendar.text(this@AdvancedUsageActivity, "بودجه روزانه به مگابایت", "Daily budget in MB"); setText(prefs.getInt("daily_budget_mb",500).toString()); inputType=2; setTextColor(ThemeManager.color(this@AdvancedUsageActivity, "text")); setHintTextColor(ThemeManager.color(this@AdvancedUsageActivity, "muted")); background=Design3D.glass(this@AdvancedUsageActivity,14); elevation=Design3D.dp(this@AdvancedUsageActivity,6).toFloat(); setPadding(Design3D.dp(this@AdvancedUsageActivity,14),Design3D.dp(this@AdvancedUsageActivity,12),Design3D.dp(this@AdvancedUsageActivity,14),Design3D.dp(this@AdvancedUsageActivity,12)) }
        root.addView(daily)
        root.addView(settingInfo("روز شروع چرخه قبض (۱ تا ۲۸)\nاگر بسته‌تان هر ماه روز اول تمدید می‌شود، مقدار 1 درست است.", "Billing-cycle start day (1–28)\nUse 1 if your data plan renews on the first day of each month."))
        val billing=EditText(this).apply { hint=LanguageCalendar.text(this@AdvancedUsageActivity, "روز شروع، ۱ تا ۲۸", "Start day, 1–28"); setText(prefs.getInt("billing_start_day",1).toString()); inputType=2; setTextColor(ThemeManager.color(this@AdvancedUsageActivity, "text")); setHintTextColor(ThemeManager.color(this@AdvancedUsageActivity, "muted")); background=Design3D.glass(this@AdvancedUsageActivity,14); elevation=Design3D.dp(this@AdvancedUsageActivity,6).toFloat(); setPadding(Design3D.dp(this@AdvancedUsageActivity,14),Design3D.dp(this@AdvancedUsageActivity,12),Design3D.dp(this@AdvancedUsageActivity,14),Design3D.dp(this@AdvancedUsageActivity,12)) }
        root.addView(billing)
        root.addView(settingInfo("ضریب تشخیص مصرف غیرعادی\nمقدار 2.0 یعنی اگر مصرف امروز از دو برابر میانگین ۷ روز گذشته بیشتر شود، هشدار غیرعادی نمایش داده می‌شود.", "Unusual-usage multiplier\n2.0 means today's usage is flagged if it exceeds twice the average of the previous 7 days."))
        val anomaly=EditText(this).apply { hint=LanguageCalendar.text(this@AdvancedUsageActivity, "ضریب؛ حداقل 1.2", "Multiplier; minimum 1.2"); setText(prefs.getFloat("anomaly_multiplier",2f).toString()); inputType=8194; setTextColor(ThemeManager.color(this@AdvancedUsageActivity, "text")); setHintTextColor(ThemeManager.color(this@AdvancedUsageActivity, "muted")); background=Design3D.glass(this@AdvancedUsageActivity,14); elevation=Design3D.dp(this@AdvancedUsageActivity,6).toFloat(); setPadding(Design3D.dp(this@AdvancedUsageActivity,14),Design3D.dp(this@AdvancedUsageActivity,12),Design3D.dp(this@AdvancedUsageActivity,14),Design3D.dp(this@AdvancedUsageActivity,12)) }
        root.addView(anomaly)

        root.addView(Button(this).apply {
            text=LanguageCalendar.text(this, "ذخیره تنظیمات", "Save settings")
            setTextColor(android.graphics.Color.WHITE)
            background=Design3D.accentGradient(this@AdvancedUsageActivity,16); elevation=Design3D.dp(this@AdvancedUsageActivity,8).toFloat()
            setOnClickListener {
                prefs.edit()
                    .putFloat("monthly_limit_gb", monthlyLimit.text.toString().toFloatOrNull()?.coerceAtLeast(0.1f) ?: 10f)
                    .putInt("warning_percent", warning.text.toString().toIntOrNull()?.coerceIn(1,100) ?: 80)
                    .putBoolean("notifications", notifications.isChecked)
                    .putBoolean("notifications_configured", true)
                    .putInt("daily_budget_mb",daily.text.toString().toIntOrNull()?.coerceAtLeast(1) ?: 500)
                    .putInt("billing_start_day",billing.text.toString().toIntOrNull()?.coerceIn(1,28) ?: 1)
                    .putFloat("anomaly_multiplier",anomaly.text.toString().toFloatOrNull()?.coerceAtLeast(1.2f) ?: 2f).apply()
                Toast.makeText(this@AdvancedUsageActivity,LanguageCalendar.text(this@AdvancedUsageActivity,"تنظیمات ذخیره شد","Settings saved"),Toast.LENGTH_SHORT).show()
                if (notifications.isChecked) scheduleUsageAlerts() else cancelUsageAlerts()
                build()
            }
        })

        root.addView(card("📊 چرخه قبض", billingStatus()))
        root.addView(card("⚠️ مصرف غیرعادی", anomalyStatus()))
        root.addView(card("📶 اطلاعات شبکه", networkStatus()))
        root.addView(card("⚖️ سهم سیم‌کارت و وای‌فای در چرخه", networkShareStatus()))
        root.addView(card("🏆 رکورد و میانگین ۷ روز اخیر", sevenDayRecordStatus()))
        root.addView(card("📡 Hotspot / Tethering", hotspotStatus()))

        root.addView(Button(this).apply {
            text=LanguageCalendar.text(this, "🔎 جستجو و مرتب‌سازی برنامه‌ها", "🔎 Search and sort apps")
            setTextColor(android.graphics.Color.WHITE)
            background=Design3D.accentGradient(this@AdvancedUsageActivity,16); elevation=Design3D.dp(this@AdvancedUsageActivity,8).toFloat()
            setOnClickListener { startActivity(Intent(this@AdvancedUsageActivity,AppUsageActivity::class.java)) }
        })
        root.addView(Button(this).apply {
            text=LanguageCalendar.text(this, "📄 خروجی CSV", "📄 Export CSV")
            setTextColor(android.graphics.Color.WHITE)
            background=Design3D.accentGradient(this@AdvancedUsageActivity,16); elevation=Design3D.dp(this@AdvancedUsageActivity,8).toFloat()
            setOnClickListener { startActivity(Intent(this@AdvancedUsageActivity,CsvExportActivity::class.java)) }
        })
        root.addView(Button(this).apply {
            text=LanguageCalendar.text(this, "🔔 فعال‌سازی نمایش مصرف در نوار اعلان", "🔔 Show usage in notification")
            setTextColor(android.graphics.Color.WHITE)
            background=Design3D.accentGradient(this@AdvancedUsageActivity,16); elevation=Design3D.dp(this@AdvancedUsageActivity,8).toFloat()
            setOnClickListener {
                if (!UsageFeatureUtils.hasUsageAccess(this@AdvancedUsageActivity)) {
                    Toast.makeText(this@AdvancedUsageActivity, LanguageCalendar.text(this@AdvancedUsageActivity,"ابتدا دسترسی آمار مصرف را فعال کنید","Enable Usage Access first"), Toast.LENGTH_LONG).show()
                    startActivity(Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    return@setOnClickListener
                }
                prefs.edit().putBoolean("live_usage_enabled", true).apply()
                if(android.os.Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
                    requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),8001)
                androidx.core.content.ContextCompat.startForegroundService(this@AdvancedUsageActivity,Intent(this@AdvancedUsageActivity,UsageMonitorService::class.java))
                Toast.makeText(this@AdvancedUsageActivity,LanguageCalendar.text(this@AdvancedUsageActivity,"نمایش مصرف در نوار اعلان فعال شد","Usage notification enabled"),Toast.LENGTH_SHORT).show()
            }
        })
        root.addView(Button(this).apply {
            text=LanguageCalendar.text(this, "⏹ خاموش‌کردن نمایش مصرف در نوار اعلان", "⏹ Hide usage notification")
            setTextColor(android.graphics.Color.WHITE)
            background=Design3D.accentGradient(this@AdvancedUsageActivity,16); elevation=Design3D.dp(this@AdvancedUsageActivity,8).toFloat()
            setOnClickListener {
                prefs.edit().putBoolean("live_usage_enabled", false).apply()
                stopService(Intent(this@AdvancedUsageActivity, UsageMonitorService::class.java))
                Toast.makeText(this@AdvancedUsageActivity,LanguageCalendar.text(this@AdvancedUsageActivity,"نمایش مصرف در نوار اعلان خاموش شد","Usage notification disabled"),Toast.LENGTH_SHORT).show()
            }
        })
        root.addView(Button(this).apply {
            text=LanguageCalendar.text(this, "📤 اشتراک‌گذاری گزارش چرخه بسته", "📤 Share billing-cycle report")
            setTextColor(android.graphics.Color.WHITE)
            background=Design3D.accentGradient(this@AdvancedUsageActivity,16); elevation=Design3D.dp(this@AdvancedUsageActivity,8).toFloat()
            setOnClickListener { shareCycleReport() }
        })
        root.addView(Button(this).apply {
            text=LanguageCalendar.text(this, "🛡️ تنظیمات مصرف داده و صرفه‌جویی اندروید", "🛡️ Android data usage & saver settings")
            setTextColor(android.graphics.Color.WHITE)
            background=Design3D.accentGradient(this@AdvancedUsageActivity,16); elevation=Design3D.dp(this@AdvancedUsageActivity,8).toFloat()
            setOnClickListener { openSystemDataSettings() }
        })
        root.addView(Button(this).apply {
            text=LanguageCalendar.text(this, "🚫 محدودیت داده پس‌زمینه برنامه‌ها", "🚫 Background data restrictions")
            setTextColor(android.graphics.Color.WHITE)
            background=Design3D.accentGradient(this@AdvancedUsageActivity,16); elevation=Design3D.dp(this@AdvancedUsageActivity,8).toFloat()
            setOnClickListener {
                try { startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS)) }
                catch (_: Exception) { openSystemDataSettings() }
            }
        })
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun networkShareStatus(): String {
        val p = UsageFeatureUtils.billingPeriod(this)
        val now = System.currentTimeMillis()
        val mobile = UsageFeatureUtils.queryTotal(this, ConnectivityManager.TYPE_MOBILE, p.start, now)
        val wifi = UsageFeatureUtils.queryTotal(this, ConnectivityManager.TYPE_WIFI, p.start, now)
        val total = mobile + wifi
        val mobileShare = if (total > 0L) mobile.toDouble() * 100.0 / total else 0.0
        val wifiShare = if (total > 0L) 100.0 - mobileShare else 0.0
        return LanguageCalendar.text(this,
            "سیم‌کارت: ${UsageFeatureUtils.formatBytes(mobile)} (${String.format(java.util.Locale.US, "%.0f", mobileShare)}٪)\nوای‌فای: ${UsageFeatureUtils.formatBytes(wifi)} (${String.format(java.util.Locale.US, "%.0f", wifiShare)}٪)\nمجموع چرخه: ${UsageFeatureUtils.formatBytes(total)}",
            "Mobile: ${UsageFeatureUtils.formatBytes(mobile)} (${String.format(java.util.Locale.US, "%.0f", mobileShare)}%)\nWi-Fi: ${UsageFeatureUtils.formatBytes(wifi)} (${String.format(java.util.Locale.US, "%.0f", wifiShare)}%)\nCycle total: ${UsageFeatureUtils.formatBytes(total)}")
    }

    private fun sevenDayRecordStatus(): String {
        var total = 0L
        var busiest = 0L
        var busiestLabel = ""
        for (i in 0..6) {
            val c = java.util.Calendar.getInstance().apply {
                add(java.util.Calendar.DAY_OF_YEAR, -i)
                set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
            }
            val start = c.timeInMillis
            val end = minOf(start + 86_400_000L, System.currentTimeMillis())
            val used = UsageFeatureUtils.totalMobileWifi(this, UsageFeatureUtils.Period(start, end))
            total += used
            if (used > busiest) {
                busiest = used
                busiestLabel = if (i == 0) LanguageCalendar.text(this, "امروز", "Today") else LanguageCalendar.date(this, start)
            }
        }
        val average = total / 7L
        return LanguageCalendar.text(this,
            "مجموع ۷ روز اخیر: ${UsageFeatureUtils.formatBytes(total)}\nمیانگین روزانه: ${UsageFeatureUtils.formatBytes(average)}\nپرمصرف‌ترین روز: $busiestLabel • ${UsageFeatureUtils.formatBytes(busiest)}",
            "Last 7 days total: ${UsageFeatureUtils.formatBytes(total)}\nDaily average: ${UsageFeatureUtils.formatBytes(average)}\nBusiest day: $busiestLabel • ${UsageFeatureUtils.formatBytes(busiest)}")
    }

    private fun shareCycleReport() {
        val p = UsageFeatureUtils.billingPeriod(this)
        val now = System.currentTimeMillis()
        val mobile = UsageFeatureUtils.queryTotal(this, ConnectivityManager.TYPE_MOBILE, p.start, now)
        val wifi = UsageFeatureUtils.queryTotal(this, ConnectivityManager.TYPE_WIFI, p.start, now)
        val limit = (prefs.getFloat("monthly_limit_gb", 10f).coerceAtLeast(0.1f) * 1024.0 * 1024.0 * 1024.0).toLong()
        val remaining = (limit - mobile).coerceAtLeast(0L)
        val report = LanguageCalendar.text(this,
            "📶 گزارش چرخه بسته اینترنت\nسیم‌کارت: ${UsageFeatureUtils.formatBytes(mobile)} از ${UsageFeatureUtils.formatBytes(limit)}\nباقی‌مانده بسته: ${UsageFeatureUtils.formatBytes(remaining)}\nوای‌فای: ${UsageFeatureUtils.formatBytes(wifi)}",
            "📶 Billing-cycle data report\nMobile: ${UsageFeatureUtils.formatBytes(mobile)} of ${UsageFeatureUtils.formatBytes(limit)}\nRemaining: ${UsageFeatureUtils.formatBytes(remaining)}\nWi-Fi: ${UsageFeatureUtils.formatBytes(wifi)}")
        try {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, report)
            }
            startActivity(Intent.createChooser(send, LanguageCalendar.text(this, "اشتراک‌گذاری گزارش", "Share report")))
        } catch (_: Exception) {
            Toast.makeText(this, LanguageCalendar.text(this, "برنامه‌ای برای اشتراک‌گذاری پیدا نشد", "No app found for sharing"), Toast.LENGTH_SHORT).show()
        }
    }

    private fun openSystemDataSettings() {
        val actions = listOf(
            "android.settings.DATA_USAGE_SETTINGS",
            android.provider.Settings.ACTION_DATA_ROAMING_SETTINGS,
            android.provider.Settings.ACTION_WIRELESS_SETTINGS
        )
        for (action in actions) {
            try { startActivity(Intent(action)); return } catch (_: Exception) { }
        }
        Toast.makeText(this, LanguageCalendar.text(this, "تنظیمات مصرف داده در این دستگاه باز نشد", "Data settings could not be opened on this device"), Toast.LENGTH_SHORT).show()
    }

    private fun packageForecastStatus(): String {
        val now = System.currentTimeMillis()
        val period = UsageFeatureUtils.billingPeriod(this)
        val used = UsageFeatureUtils.queryTotal(this, ConnectivityManager.TYPE_MOBILE, period.start, now)
        val limitBytes = (prefs.getFloat("monthly_limit_gb", 10f).coerceAtLeast(0.1f) * 1024.0 * 1024.0 * 1024.0).toLong()
        val remaining = (limitBytes - used).coerceAtLeast(0L)
        val percent = if (limitBytes > 0L) (used.toDouble() * 100.0 / limitBytes).toInt().coerceAtLeast(0) else 0
        val elapsedDays = ((now - period.start).coerceAtLeast(1L) / 86_400_000.0).coerceAtLeast(0.25)
        val dailyAverage = used / elapsedDays
        val estimateDays = if (dailyAverage > 0.0) remaining / dailyAverage else null
        val forecast = when {
            estimateDays == null -> LanguageCalendar.text(this, "برای پیش‌بینی، ابتدا مقداری مصرف ثبت شود.", "More usage data is needed for a forecast.")
            estimateDays <= 0.0 -> LanguageCalendar.text(this, "با روند فعلی، سقف بسته امروز پر شده یا می‌شود.", "At the current rate, the data limit is reached today.")
            else -> LanguageCalendar.text(this, "زمان تقریبی باقی‌مانده: ${estimateDays.coerceAtMost(3650.0).toInt()} روز", "Estimated time remaining: ${estimateDays.coerceAtMost(3650.0).toInt()} days")
        }
        val savedAt = prefs.getLong("usage_snapshot_saved_at", 0L)
        val lastRefresh = if (savedAt > 0L) LanguageCalendar.text(this, "آخرین بروزرسانی: ثبت شده", "Last refresh: saved") else LanguageCalendar.text(this, "برای ثبت آخرین آمار از دکمه بروزرسانی در خانه استفاده کنید.", "Use Refresh on Home to save the latest snapshot.")
        return LanguageCalendar.text(this, "مصرف چرخه: ${UsageFeatureUtils.formatBytes(used)} از ${UsageFeatureUtils.formatBytes(limitBytes)} ($percent%)", "Cycle usage: ${UsageFeatureUtils.formatBytes(used)} of ${UsageFeatureUtils.formatBytes(limitBytes)} ($percent%)") +
            "\n" + LanguageCalendar.text(this, "باقی‌مانده: ${UsageFeatureUtils.formatBytes(remaining)}", "Remaining: ${UsageFeatureUtils.formatBytes(remaining)}") +
            "\n" + forecast + "\n" + lastRefresh
    }

    private fun scheduleUsageAlerts() {
        val alarm = getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
        val intent = Intent(this, UsageAlertReceiver::class.java)
        val pending = android.app.PendingIntent.getBroadcast(this, 7001, intent, android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
        val next = java.util.Calendar.getInstance().apply {
            add(java.util.Calendar.MINUTE, 5)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        alarm.setInexactRepeating(android.app.AlarmManager.RTC_WAKEUP, next.timeInMillis, android.app.AlarmManager.INTERVAL_HOUR, pending)
    }

    private fun cancelUsageAlerts() {
        val alarm = getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
        val intent = Intent(this, UsageAlertReceiver::class.java)
        val pending = android.app.PendingIntent.getBroadcast(this, 7001, intent, android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
        alarm.cancel(pending)
    }

    private fun showLanguagePicker() {
        val english = LanguageCalendar.isEnglish(this)
        val options = arrayOf("فارسی", "English")
        android.app.AlertDialog.Builder(this)
            .setTitle(LanguageCalendar.text(this, "انتخاب زبان برنامه", "Choose app language"))
            .setSingleChoiceItems(options, if (english) 1 else 0) { dialog, which ->
                prefs.edit().putString("language", if (which == 1) "en" else "fa").apply()
                dialog.dismiss()
                recreate()
            }
            .setNegativeButton(LanguageCalendar.text(this, "انصراف", "Cancel"), null)
            .show()
    }

    private fun showCalendarPicker() {
        val solar = LanguageCalendar.isSolar(this)
        val options = if (LanguageCalendar.isEnglish(this)) arrayOf("Solar Hijri calendar", "Gregorian calendar") else arrayOf("تقویم خورشیدی", "تقویم میلادی")
        android.app.AlertDialog.Builder(this)
            .setTitle(LanguageCalendar.text(this, "انتخاب نوع تقویم", "Choose calendar"))
            .setSingleChoiceItems(options, if (solar) 0 else 1) { dialog, which ->
                prefs.edit().putString("calendar", if (which == 0) "solar" else "gregorian").apply()
                dialog.dismiss()
                recreate()
            }
            .setNegativeButton(LanguageCalendar.text(this, "انصراف", "Cancel"), null)
            .show()
    }

    private fun showThemePicker() {
        val ids = ThemeManager.ids()
        val labels = ids.map { "●  " + ThemeManager.name(it) }.toTypedArray()
        val selected = ids.indexOf(ThemeManager.current(this)).coerceAtLeast(0)
        android.app.AlertDialog.Builder(this)
            .setTitle(LanguageCalendar.text(this, "انتخاب تم رنگی", "Choose color theme"))
            .setSingleChoiceItems(labels, selected) { dialog, which ->
                prefs.edit().putString("theme", ids[which]).apply()
                dialog.dismiss()
                recreate()
            }
            .setNegativeButton("انصراف", null)
            .show()
    }

    private fun card(title:String,body:String)=CardView(this).apply{
        radius=Design3D.dp(context,24).toFloat();cardElevation=Design3D.dp(context,16).toFloat();maxCardElevation=Design3D.dp(context,24).toFloat(); setCardBackgroundColor(Color.TRANSPARENT); background = Design3D.glass(context, 24)
        layoutParams=LinearLayout.LayoutParams(-1,-2).apply{setMargins(0,8,0,4)}
        val l=LinearLayout(context).apply{orientation=LinearLayout.VERTICAL;setPadding(18,15,18,15)}
        l.addView(TextView(context).apply{text=title;textSize=15f;setTextColor(ThemeManager.color(this@AdvancedUsageActivity, "text"));typeface=android.graphics.Typeface.DEFAULT_BOLD})
        l.addView(TextView(context).apply{text=body;textSize=13f;setTextColor(ThemeManager.color(this@AdvancedUsageActivity, "muted"));setPadding(0,7,0,0)})
        addView(l)
    }

    private fun settingInfo(textFa: String, textEn: String): TextView = TextView(this).apply {
        text = LanguageCalendar.text(this@AdvancedUsageActivity, textFa, textEn)
        textSize = 13f
        setTextColor(ThemeManager.color(this@AdvancedUsageActivity, "muted"))
        setPadding(2, 12, 2, 3)
    }

    private fun todayBudget():String{
        val budget=prefs.getInt("daily_budget_mb",500).toLong()*1024*1024
        val used=UsageFeatureUtils.totalMobileWifi(this,UsageFeatureUtils.today())
        return UsageFeatureUtils.formatBytes(used)+" از "+UsageFeatureUtils.formatBytes(budget)+"\nباقی‌مانده: "+UsageFeatureUtils.formatBytes((budget-used).coerceAtLeast(0))
    }
    private fun billingStatus():String{
        val p=UsageFeatureUtils.billingPeriod(this)
        val used=UsageFeatureUtils.queryTotal(this,ConnectivityManager.TYPE_MOBILE,p.start,p.end)
        val limit=(prefs.getFloat("monthly_limit_gb",10f)*1024*1024*1024).toLong()
        return "شروع چرخه: "+LanguageCalendar.date(this, p.start)+"\nمصرف سیم‌کارت: "+UsageFeatureUtils.formatBytes(used)+" از "+UsageFeatureUtils.formatBytes(limit)
    }
    private fun anomalyStatus():String{
        val today=UsageFeatureUtils.totalMobileWifi(this,UsageFeatureUtils.today())
        var sum=0L
        for(i in 1..7){
            val c=java.util.Calendar.getInstance().apply{add(java.util.Calendar.DAY_OF_YEAR,-i);set(java.util.Calendar.HOUR_OF_DAY,0);set(java.util.Calendar.MINUTE,0);set(java.util.Calendar.SECOND,0);set(java.util.Calendar.MILLISECOND,0)}
            val e=(c.clone() as java.util.Calendar).apply{add(java.util.Calendar.DAY_OF_YEAR,1)}
            sum+=UsageFeatureUtils.totalMobileWifi(this,UsageFeatureUtils.Period(c.timeInMillis,e.timeInMillis))
        }
        val avg=sum/7.0; val mult=prefs.getFloat("anomaly_multiplier",2f)
        return if (LanguageCalendar.isEnglish(this)) { if(avg>0 && today>avg*mult) "Warning: today’s usage is over "+mult+" times the 7-day average." else "Today’s usage is within the usual range." } else { if(avg>0 && today>avg*mult) "هشدار: مصرف امروز بیش از "+mult+" برابر میانگین ۷ روز اخیر است." else "مصرف امروز در محدوده معمول قرار دارد." }
    }
    private fun networkStatus():String{
        val cm=getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val n=cm.activeNetwork ?: return LanguageCalendar.text(this, "اتصال فعال یافت نشد.", "No active connection found.")
        val c=cm.getNetworkCapabilities(n) ?: return LanguageCalendar.text(this, "وضعیت شبکه نامشخص است.", "Network status is unknown.")
        val type=when{c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)->"Wi‑Fi";c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)->"سیم‌کارت";c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)->"Ethernet";else->"سایر"}
        return "نوع اتصال: "+type+"\nاینترنت: "+if(c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))"در دسترس" else "در دسترس نیست"
    }
    private fun hotspotStatus():String{
        var rx=0L;var tx=0L;var found=false
        try{
            for(n in Collections.list(NetworkInterface.getNetworkInterfaces())){
                val name=n.name.lowercase()
                if(name.startsWith("ap")||name.contains("rndis")||name.contains("tether")||name.contains("usb")){
                    val r=android.net.TrafficStats.getRxBytes(name);val t=android.net.TrafficStats.getTxBytes(name)
                    if(r!=android.net.TrafficStats.UNSUPPORTED.toLong()&&t!=android.net.TrafficStats.UNSUPPORTED.toLong()){rx+=r;tx+=t;found=true}
                }
            }
        }catch(_:Exception){}
        return if(found)"ترافیک رابط‌های Hotspot/Tethering از زمان روشن شدن دستگاه: دریافت "+UsageFeatureUtils.formatBytes(rx)+"، ارسال "+UsageFeatureUtils.formatBytes(tx)
        else LanguageCalendar.text(
            this,
            "اندروید در این دستگاه آمار جداگانه و قابل‌اعتمادِ مصرف اینترنتِ دستگاه‌های متصل به هات‌اسپات را از طریق API عمومی در اختیار برنامه نمی‌گذارد. بنابراین این بخش نمی‌تواند حجم مصرف مهمان‌ها را دقیق گزارش کند و عدد تخمینی یا ساختگی نشان نمی‌دهد. این پیام به معنی خرابی هات‌اسپات نیست.",
            "Android does not expose reliable, separate hotspot-client data usage through the public API on this device. This section therefore cannot accurately report guests' data usage and will not show an estimated or fabricated number. This does not mean the hotspot is broken."
        )
    }
}
