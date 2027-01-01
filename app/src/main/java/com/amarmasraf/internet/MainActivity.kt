package com.amarmasraf.internet

import android.app.AlertDialog
import android.app.AlarmManager
import android.app.AppOpsManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.Manifest
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.res.ColorStateList
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.TrafficStats
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Button
import android.widget.EditText
import android.widget.Switch
import android.widget.Toast
import android.widget.ProgressBar
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale

class MainActivity : AppCompatActivity() {


    private lateinit var downloadSpeedTv: TextView
    private lateinit var uploadSpeedTv: TextView
    private var peakSpeedTv: TextView? = null
    private var sessionTrafficTv: TextView? = null
    private var peakDownloadMbps = 0.0
    private var peakUploadMbps = 0.0
    private var sessionStartRx = -1L
    private var sessionStartTx = -1L
    private lateinit var contentLayout: LinearLayout
    private lateinit var bannerContainer: FrameLayout

    private var currentTab = 0 // 0: Mobile, 1: WiFi
    private var currentPeriod = 0 // 0: Today, 1: Week, 2: Month, 3: Last 30 days, 4: Billing cycle

    private var lastRx: Long = 0
    private var lastTx: Long = 0
    private var lastTime: Long = 0
    private val speedHandler = Handler(Looper.getMainLooper())
    private var speedRunnable: Runnable? = null
    private var appliedTheme: String? = null
    private var appliedLanguage: String? = null
    private var appliedCalendar: String? = null
    private val prefs by lazy { getSharedPreferences("settings", Context.MODE_PRIVATE) }
    private val warningPercent get() = prefs.getInt("warning_percent", 80)
    private val monthlyLimitGb get() = prefs.getFloat("monthly_limit_gb", 10f)

    override fun onResume() {
        super.onResume()
        AdsManager.onMainResume(this)
        val selectedLanguage = prefs.getString("language", "system")
        val selectedCalendar = prefs.getString("calendar", "solar")
        if (::contentLayout.isInitialized && (appliedLanguage != selectedLanguage || appliedCalendar != selectedCalendar)) {
            appliedLanguage = selectedLanguage
            appliedCalendar = selectedCalendar
            recreate()
            return
        }
        if (::contentLayout.isInitialized && appliedTheme != ThemeManager.current(this)) {
            recreate()
            return
        }
        if (::contentLayout.isInitialized && !checkUsageStatsPermission()) {
            recreate()
            return
        }
        if (!::contentLayout.isInitialized && checkUsageStatsPermission()) {
            recreate()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appliedTheme = ThemeManager.current(this)
        appliedLanguage = prefs.getString("language", "system")
        appliedCalendar = prefs.getString("calendar", "solar")

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = Design3D.screenBackground(this@MainActivity)
        }

        val scrollContainer = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        val mainLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(30, 40, 30, 40)
        }

        // App Header
        val headerLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 30)
        }

        val titleLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val titleTv = TextView(this).apply {
            text = LanguageCalendar.text(this@MainActivity, "آمار مصرف اینترنت", "Internet Usage Stats")
            textSize = 24f
            setTextColor(ThemeManager.color(this@MainActivity, "text"))
            typeface = Design3D.bold
        }

        val subTitleTv = TextView(this).apply {
            text = LanguageCalendar.text(this@MainActivity, "مدیریت و پایش مصرف داده", "Manage and monitor data usage")
            textSize = 13f
            setTextColor(ThemeManager.color(this@MainActivity, "muted"))
            setPadding(0, 4, 0, 0)
        }

        val headerIcon = TextView(this).apply {
            text = "📶"; textSize = 26f; gravity = Gravity.CENTER
            background = Design3D.accentGradient(this@MainActivity, 18)
            layoutParams = LinearLayout.LayoutParams(Design3D.dp(this@MainActivity, 58), Design3D.dp(this@MainActivity, 58)).apply { setMargins(0, 0, Design3D.dp(this@MainActivity, 14), 0) }
            elevation = Design3D.dp(this@MainActivity, 8).toFloat()
        }
        headerLayout.addView(headerIcon)
        titleLayout.addView(titleTv)
        titleLayout.addView(subTitleTv)
        headerLayout.addView(titleLayout)
        mainLayout.addView(headerLayout)
        mainLayout.addView(createConnectionChip())

        if (!checkUsageStatsPermission()) {
            val permissionNotice = TextView(this).apply {
                text = LanguageCalendar.text(this@MainActivity, "لطفاً دسترسی به آمار مصرف (Usage Access) را برای این برنامه فعال کنید.", "Please enable Usage Access for this app in Android settings.")
                textSize = 15f
                setTextColor(ThemeManager.color(this@MainActivity, "danger"))
                gravity = Gravity.CENTER
                setPadding(0, 50, 0, 50)
            }
            mainLayout.addView(permissionNotice)
            mainLayout.addView(Button(this).apply {
                text = LanguageCalendar.text(this@MainActivity, "باز کردن تنظیمات دسترسی مصرف", "Open usage access settings")
                setTextColor(Color.WHITE)
                setBackgroundColor(ThemeManager.color(this@MainActivity, "primary"))
                setOnClickListener { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
            })
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        } else {
            // Live Speed Card
            mainLayout.addView(createSpeedCard())

            // Dynamic Content Container
            contentLayout = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
            }
            mainLayout.addView(contentLayout)

            mainLayout.addView(createRewardedCard())

            refreshUI()
        }

        scrollContainer.addView(mainLayout)
        rootLayout.addView(scrollContainer)

        // Persistent bottom navigation for the app's main sections.
        val navigation = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(10, 10, 10, 10)
            background = Design3D.glass(this@MainActivity, 26)
            elevation = Design3D.dp(this@MainActivity, 14).toFloat()
        }
        navigation.addView(createNavigationButton("🏠\n" + LanguageCalendar.text(this, "خانه", "Home"), "primary") {
            scrollContainer.smoothScrollTo(0, 0)
        })
        navigation.addView(createNavigationButton("📱\n" + LanguageCalendar.text(this, "برنامه‌ها", "Apps"), "cardAlt") {
            AdsManager.maybeShowInterstitial(this@MainActivity) {
                startActivity(Intent(this@MainActivity, AppUsageActivity::class.java))
            }
        })
        navigation.addView(createNavigationButton("📊\n" + LanguageCalendar.text(this, "نمودار", "Charts"), "cardAlt") {
            AdsManager.maybeShowInterstitial(this@MainActivity) {
                startActivity(Intent(this@MainActivity, ChartsActivity::class.java))
            }
        })
        navigation.addView(createNavigationButton("⚙️\n" + LanguageCalendar.text(this, "تنظیمات", "Settings"), "primary") {
            AdsManager.maybeShowInterstitial(this@MainActivity) {
                startActivity(Intent(this@MainActivity, AdvancedUsageActivity::class.java))
            }
        })
        rootLayout.addView(navigation)

        // Tapsell Banner Container at bottom
        bannerContainer = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        rootLayout.addView(bannerContainer)

        setContentView(rootLayout)

        createNotificationChannel()
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 9001)
        scheduleDailyCheck()
        if (::downloadSpeedTv.isInitialized && ::uploadSpeedTv.isInitialized) startSpeedChecker()
        initTapsell()
    }

    private fun createNavigationButton(label: String, role: String, action: () -> Unit): CardView {
        return CardView(this).apply {
            radius = 14f
            cardElevation = Design3D.dp(this@MainActivity, 10).toFloat()
            maxCardElevation = Design3D.dp(this@MainActivity, 14).toFloat()
            setCardBackgroundColor(ThemeManager.color(this@MainActivity, role))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(3, 0, 3, 0) }
            setOnClickListener { action() }
            addView(TextView(context).apply {
                text = label
                textSize = 11f
                gravity = Gravity.CENTER
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(if (role == "cardAlt") ThemeManager.color(this@MainActivity, "text") else Color.WHITE)
                setPadding(4, 9, 4, 9)
            })
        }
    }

    private fun initTapsell() {
        AdsManager.prepareAdivery(this)
        AdsManager.attachPersistentBanner(this, bannerContainer)
        AdsManager.preloadTapsellInterstitial(this)
    }

    override fun onPause() {
        AdsManager.onMainPause(this)
        super.onPause()
    }

    private fun refreshUI() {
        contentLayout.removeAllViews()

        // Tabs for Mobile / WiFi
        val tabLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 10, 0, 20)
        }

        tabLayout.addView(createTabButton(LanguageCalendar.text(this, "سیم‌کارت", "Mobile"), currentTab == 0) {
            currentTab = 0
            refreshUI()
        })
        tabLayout.addView(createTabButton(LanguageCalendar.text(this, "وای‌فای", "Wi-Fi"), currentTab == 1) {
            currentTab = 1
            refreshUI()
        })
        contentLayout.addView(tabLayout)

        // Period Chips (Today, Week, Month)
        val periodLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, 25)
        }

        periodLayout.addView(createChipButton(LanguageCalendar.text(this, "امروز", "Today"), currentPeriod == 0) {
            currentPeriod = 0
            refreshUI()
        })
        periodLayout.addView(createChipButton(LanguageCalendar.text(this, "این هفته", "This week"), currentPeriod == 1) {
            currentPeriod = 1
            refreshUI()
        })
        periodLayout.addView(createChipButton(LanguageCalendar.text(this, "این ماه", "This month"), currentPeriod == 2) {
            currentPeriod = 2
            refreshUI()
        })
        contentLayout.addView(periodLayout)
        val periodLayout2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, 25)
        }
        periodLayout2.addView(createChipButton(LanguageCalendar.text(this, "۳۰ روز اخیر", "Last 30 days"), currentPeriod == 3) {
            currentPeriod = 3
            refreshUI()
        })
        periodLayout2.addView(createChipButton(LanguageCalendar.text(this, "چرخه بسته", "Billing cycle"), currentPeriod == 4) {
            currentPeriod = 4
            refreshUI()
        })
        contentLayout.addView(periodLayout2)

        val statsManager = getSystemService(Context.NETWORK_STATS_SERVICE) as NetworkStatsManager
        val netType = if (currentTab == 0) ConnectivityManager.TYPE_MOBILE else ConnectivityManager.TYPE_WIFI
        val (start, end) = getTimeRange(currentPeriod)

        // Total Usage Card
        val totalBytes = queryNetworkTotal(statsManager, netType, start, end)
        val rxBytes = queryNetworkDirection(statsManager, netType, start, end, true)
        val txBytes = queryNetworkDirection(statsManager, netType, start, end, false)
        val appList = queryAppUsageList(statsManager, netType, start, end)
        contentLayout.addView(createTotalUsageCard(totalBytes))
        // Package status + forecast + daily budget (was built but never shown)
        contentLayout.addView(createPackageOverviewCard())
        contentLayout.addView(createInsightsCard(totalBytes, rxBytes, txBytes, appList, start, end))
        contentLayout.addView(createComparisonCard(statsManager, netType))
        contentLayout.addView(createShareReportCard(totalBytes, rxBytes, txBytes, appList))
        contentLayout.addView(createSettingsCard())
        contentLayout.addView(createTrafficBreakdownCard(rxBytes, txBytes))
        if (currentPeriod == 1 || currentPeriod == 2) contentLayout.addView(createDailyHistoryCard(statsManager, netType, currentPeriod))

        val refreshButton = Button(this).apply {
            text = LanguageCalendar.text(this@MainActivity, "↻ بروزرسانی آمار", "↻ Refresh usage")
            setTextColor(Color.WHITE)
            background = Design3D.accentGradient(this@MainActivity, 18)
            elevation = Design3D.dp(this@MainActivity, 8).toFloat()
            setOnClickListener {
                if (!UsageFeatureUtils.hasUsageAccess(this@MainActivity)) {
                    Toast.makeText(this@MainActivity, LanguageCalendar.text(this@MainActivity, "ابتدا دسترسی آمار مصرف را فعال کنید", "Enable Usage Access first"), Toast.LENGTH_LONG).show()
                    startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                } else {
                    isEnabled = false
                    text = LanguageCalendar.text(this@MainActivity, "در حال بروزرسانی…", "Refreshing…")
                    refreshAndSaveUsage(this)
                }
            }
        }
        contentLayout.addView(refreshButton)

        // App List Title
        val listTitle = TextView(this).apply {
            text = LanguageCalendar.text(this@MainActivity, "مصرف اینترنت برنامه‌ها (دانلود / آپلود)", "App internet usage (download / upload)")
            textSize = 16f
            setTextColor(ThemeManager.color(this@MainActivity, "text"))
            typeface = Typeface.DEFAULT_BOLD
            setPadding(5, 20, 5, 10)
        }
        contentLayout.addView(listTitle)

        // Apps Usage List (already queried above, reused for insights/share)
        if (appList.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = LanguageCalendar.text(this@MainActivity, "داده‌ای برای این بازه زمانی یافت نشد.", "No data found for this time range.")
                setTextColor(ThemeManager.color(this@MainActivity, "muted"))
                gravity = Gravity.CENTER
                setPadding(0, 40, 0, 40)
            }
            contentLayout.addView(emptyTv)
        } else {
            for (app in appList) {
                contentLayout.addView(createAppItemRow(app, totalBytes))
            }
        }
        animateContentEntrance()
    }


    private fun refreshAndSaveUsage(button: Button) {
        lifecycleScope.launch {
            try {
                val snapshot = withContext(Dispatchers.IO) {
                    val manager = getSystemService(Context.NETWORK_STATS_SERVICE) as NetworkStatsManager
                    val (start, end) = getTimeRange(currentPeriod)
                    val mobile = queryNetworkTotal(manager, ConnectivityManager.TYPE_MOBILE, start, end)
                    val wifi = queryNetworkTotal(manager, ConnectivityManager.TYPE_WIFI, start, end)
                    val appCount = queryAppUsageList(manager, if (currentTab == 0) ConnectivityManager.TYPE_MOBILE else ConnectivityManager.TYPE_WIFI, start, end).size
                    Triple(mobile, wifi, appCount)
                }
                prefs.edit()
                    .putLong("usage_snapshot_mobile_bytes", snapshot.first)
                    .putLong("usage_snapshot_wifi_bytes", snapshot.second)
                    .putInt("usage_snapshot_app_count", snapshot.third)
                    .putLong("usage_snapshot_saved_at", System.currentTimeMillis())
                    .apply()
                refreshUI()
                Toast.makeText(
                    this@MainActivity,
                    LanguageCalendar.text(this@MainActivity, "آمار به‌روزرسانی و ذخیره شد", "Usage statistics refreshed and saved"),
                    Toast.LENGTH_SHORT
                ).show()
            } catch (e: Exception) {
                Log.e("NetworkStats", "Refresh and save failed", e)
                button.isEnabled = true
                button.text = LanguageCalendar.text(this@MainActivity, "↻ بروزرسانی آمار", "↻ Refresh usage")
                Toast.makeText(
                    this@MainActivity,
                    LanguageCalendar.text(this@MainActivity, "بروزرسانی ناموفق بود؛ دسترسی آمار مصرف را بررسی کنید", "Refresh failed; check Usage Access permission"),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun createPackageOverviewCard(): CardView {
        val period = UsageFeatureUtils.billingPeriod(this)
        val now = System.currentTimeMillis()
        val used = UsageFeatureUtils.queryTotal(this, ConnectivityManager.TYPE_MOBILE, period.start, now)
        val limitBytes = (monthlyLimitGb.coerceAtLeast(0.1f) * 1024.0 * 1024.0 * 1024.0).toLong()
        val percent = if (limitBytes > 0L) (used.toDouble() * 100.0 / limitBytes).toInt() else 0
        val remaining = (limitBytes - used).coerceAtLeast(0L)
        val elapsedDays = ((now - period.start).coerceAtLeast(1L) / 86_400_000.0).coerceAtLeast(0.25)
        val dailyAverage = used / elapsedDays
        val estimateDays = if (dailyAverage > 0.0) remaining / dailyAverage else null
        val dailyBudgetBytes = prefs.getInt("daily_budget_mb", 500).coerceAtLeast(1).toLong() * 1024L * 1024L
        val todayUsed = UsageFeatureUtils.totalMobileWifi(this, UsageFeatureUtils.Period(getDayStart(0), now))
        val dailyPercent = (todayUsed.toDouble() * 100.0 / dailyBudgetBytes).toInt().coerceIn(0, 100)

        return CardView(this).apply {
            radius = 20f
            cardElevation = Design3D.dp(this@MainActivity, 10).toFloat()
            maxCardElevation = Design3D.dp(this@MainActivity, 14).toFloat()
            setCardBackgroundColor(ThemeManager.color(this@MainActivity, "cardAlt"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 0, 0, 20) }
            val box = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(20, 18, 20, 18) }
            box.addView(TextView(context).apply {
                text = LanguageCalendar.text(this@MainActivity, "📦 وضعیت بسته و پیش‌بینی مصرف", "📦 Data plan status and usage forecast")
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(ThemeManager.color(this@MainActivity, "text"))
            })
            box.addView(TextView(context).apply {
                text = LanguageCalendar.text(this@MainActivity, "مصرف سیم‌کارت در چرخه: ${formatBytes(used)} از ${formatBytes(limitBytes)} • ${percent.coerceAtLeast(0)}٪", "Mobile usage this cycle: ${formatBytes(used)} of ${formatBytes(limitBytes)} • ${percent.coerceAtLeast(0)}%")
                textSize = 12f
                setTextColor(ThemeManager.color(this@MainActivity, "text"))
                setPadding(0, 10, 0, 5)
            })
            box.addView(ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                progress = percent.coerceIn(0, 100)
                progressTintList = ColorStateList.valueOf(ThemeManager.color(this@MainActivity, if (percent >= 90) "danger" else "primary"))
                progressBackgroundTintList = ColorStateList.valueOf(ThemeManager.color(this@MainActivity, "background"))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 12).apply { setMargins(0, 0, 0, 8) }
            })
            box.addView(TextView(context).apply {
                text = LanguageCalendar.text(this@MainActivity, "باقی‌مانده بسته: ${formatBytes(remaining)}", "Remaining data: ${formatBytes(remaining)}")
                textSize = 12f
                setTextColor(ThemeManager.color(this@MainActivity, "muted"))
            })
            box.addView(TextView(context).apply {
                text = if (estimateDays == null) LanguageCalendar.text(this@MainActivity, "پیش‌بینی پایان بسته: پس از ثبت مصرف بیشتر قابل محاسبه است", "Plan-end forecast will be available after more usage data is collected.")
                else if (estimateDays <= 0.0) LanguageCalendar.text(this@MainActivity, "پیش‌بینی: با روند فعلی سقف بسته امروز پر می‌شود", "Forecast: at the current rate, the data limit will be reached today.")
                else LanguageCalendar.text(this@MainActivity, "پیش‌بینی پایان بسته: حدود ${estimateDays.coerceAtMost(3650.0).toInt()} روز دیگر با میانگین مصرف فعلی", "Estimated time to data limit: about ${estimateDays.coerceAtMost(3650.0).toInt()} days at the current average.")
                textSize = 12f
                setTextColor(ThemeManager.color(this@MainActivity, "accent"))
                setPadding(0, 6, 0, 10)
            })
            box.addView(TextView(context).apply {
                text = LanguageCalendar.text(this@MainActivity, "بودجه امروز: ${formatBytes(todayUsed)} از ${formatBytes(dailyBudgetBytes)}", "Today’s budget: ${formatBytes(todayUsed)} of ${formatBytes(dailyBudgetBytes)}")
                textSize = 12f
                setTextColor(ThemeManager.color(this@MainActivity, "text"))
            })
            box.addView(ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                progress = dailyPercent
                progressTintList = ColorStateList.valueOf(ThemeManager.color(this@MainActivity, if (todayUsed >= dailyBudgetBytes) "danger" else "upload"))
                progressBackgroundTintList = ColorStateList.valueOf(ThemeManager.color(this@MainActivity, "background"))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 10).apply { setMargins(0, 4, 0, 0) }
            })
            addView(box)
        }
    }

    override fun onStart() {
        super.onStart()
        if (::downloadSpeedTv.isInitialized && ::uploadSpeedTv.isInitialized && speedRunnable == null) {
            startSpeedChecker()
        }
    }

    override fun onStop() {
        speedRunnable?.let { speedHandler.removeCallbacks(it) }
        speedRunnable = null
        super.onStop()
    }

    override fun onDestroy() {
        speedRunnable?.let { speedHandler.removeCallbacks(it) }
        speedRunnable = null
        super.onDestroy()
    }

    private fun createChartsButton(): CardView {
        return CardView(this).apply {
            radius = 20f
            cardElevation = Design3D.dp(this@MainActivity, 10).toFloat()
            maxCardElevation = Design3D.dp(this@MainActivity, 14).toFloat()
            setCardBackgroundColor(ThemeManager.color(this@MainActivity, "primary"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 0, 0, 20) }
            setOnClickListener { startActivity(Intent(this@MainActivity, ChartsActivity::class.java)) }
            addView(TextView(context).apply {
                text = LanguageCalendar.text(this@MainActivity, "📊 نمودار و مقایسه روزانه / ماهانه / سالانه", "📊 Daily / monthly / yearly charts")
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(18, 20, 18, 20)
            })
        }
    }

    private fun createSpeedCard(): CardView {
        val card = CardView(this).apply {
            radius = 24f
            cardElevation = Design3D.dp(this@MainActivity, 10).toFloat()
            maxCardElevation = Design3D.dp(this@MainActivity, 14).toFloat()
            setCardBackgroundColor(ThemeManager.color(this@MainActivity, "card"))
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            params.setMargins(0, 0, 0, 20)
            layoutParams = params
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(25, 25, 25, 25)
        }

        val title = TextView(this).apply {
            text = LanguageCalendar.text(this@MainActivity, "⚡ سرعت لحظه‌ای شبکه", "⚡ Live network speed")
            textSize = 14f
            setTextColor(ThemeManager.color(this@MainActivity, "text"))
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, 15)
        }

        val speedsLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val dlBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = Design3D.softBox(this@MainActivity, 18)
            elevation = Design3D.dp(this@MainActivity, 6).toFloat()
            setPadding(20, 15, 20, 15)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(0, 0, 8, 0)
            }
        }
        val dlLabel = TextView(this).apply { text = LanguageCalendar.text(this@MainActivity, "دانلود", "Download"); textSize = 11f; setTextColor(ThemeManager.color(this@MainActivity, "muted")) }
        downloadSpeedTv = TextView(this).apply { text = "0.0 Mb/s"; textSize = 14f; setTextColor(ThemeManager.color(this@MainActivity, "download")); typeface = Typeface.DEFAULT_BOLD }
        dlBox.addView(dlLabel)
        dlBox.addView(downloadSpeedTv)

        val ulBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = Design3D.softBox(this@MainActivity, 18)
            elevation = Design3D.dp(this@MainActivity, 6).toFloat()
            setPadding(20, 15, 20, 15)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(8, 0, 0, 0)
            }
        }
        val ulLabel = TextView(this).apply { text = LanguageCalendar.text(this@MainActivity, "آپلود", "Upload"); textSize = 11f; setTextColor(ThemeManager.color(this@MainActivity, "muted")) }
        uploadSpeedTv = TextView(this).apply { text = "0.0 Mb/s"; textSize = 14f; setTextColor(ThemeManager.color(this@MainActivity, "upload")); typeface = Typeface.DEFAULT_BOLD }
        ulBox.addView(ulLabel)
        ulBox.addView(uploadSpeedTv)

        speedsLayout.addView(dlBox)
        speedsLayout.addView(ulBox)
        peakSpeedTv = TextView(this).apply {
            text = LanguageCalendar.text(this@MainActivity, "🏆 بیشترین سرعت این نشست: دانلود 0.00 • آپلود 0.00 Mbps", "🏆 Session peak: download 0.00 • upload 0.00 Mbps")
            textSize = 11f; setTextColor(ThemeManager.color(this@MainActivity, "accent")); typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 12, 0, 0)
        }
        sessionTrafficTv = TextView(this).apply {
            text = LanguageCalendar.text(this@MainActivity, "ترافیک از زمان باز شدن برنامه: —", "Traffic since opening the app: —")
            textSize = 11f; setTextColor(ThemeManager.color(this@MainActivity, "muted")); setPadding(0, 4, 0, 0)
        }
        layout.addView(title)
        layout.addView(TextView(this).apply { text = LanguageCalendar.text(this@MainActivity, "برآورد بر اساس ترافیک دستگاه؛ آزمون مستقل سرعت اینترنت نیست", "Based on device traffic; this is not an independent speed test."); textSize = 10f; setTextColor(ThemeManager.color(this@MainActivity, "muted")); setPadding(0, 0, 0, 10) })
        layout.addView(speedsLayout)
        peakSpeedTv?.let { layout.addView(it) }
        sessionTrafficTv?.let { layout.addView(it) }
        card.addView(layout)
        return card
    }

    private fun createTotalUsageCard(bytes: Long): CardView {
        val card = CardView(this).apply {
            radius = 24f
            cardElevation = Design3D.dp(this@MainActivity, 10).toFloat()
            maxCardElevation = Design3D.dp(this@MainActivity, 14).toFloat()
            setCardBackgroundColor(ThemeManager.color(this@MainActivity, "card"))
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            params.setMargins(0, 0, 0, 20)
            layoutParams = params
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(30, 30, 30, 30)
            gravity = Gravity.CENTER
        }

        val title = TextView(this).apply {
            text = LanguageCalendar.text(this@MainActivity, "مجموع مصرف در این دوره", "Total usage for this period")
            textSize = 13f
            setTextColor(ThemeManager.color(this@MainActivity, "muted"))
        }

        val value = TextView(this).apply {
            text = formatBytes(bytes)
            textSize = 24f
            setTextColor(ThemeManager.color(this@MainActivity, "accent"))
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 10, 0, 0)
        }

        val limitBytes = (monthlyLimitGb * 1024.0 * 1024.0 * 1024.0).toLong().coerceAtLeast(1L)
        val ring = UsageRingView(this).apply {
            fraction = (bytes.toFloat() / limitBytes.toFloat()).coerceIn(0f, 1f)
            centreText = formatBytes(bytes)
            subText = LanguageCalendar.text(this@MainActivity, "از سقف ماهانه", "of monthly limit")
            layoutParams = LinearLayout.LayoutParams(Design3D.dp(this@MainActivity, 190), Design3D.dp(this@MainActivity, 190))
        }
        layout.addView(title)
        layout.addView(ring)
        layout.addView(value)
        Design3D.elevate(card, 28, 14)
        card.addView(layout)
        return card
    }

    private fun createRewardedCard(): CardView {
        val card = CardView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                setMargins(0, Design3D.dp(this@MainActivity, 6), 0, Design3D.dp(this@MainActivity, 16))
            }
            setOnClickListener {
                AdsManager.showRewardedAfterUserAction(this@MainActivity) {
                    AdsManager.grantAdFree(this@MainActivity, 30)
                    if (::bannerContainer.isInitialized) AdsManager.attachPersistentBanner(this@MainActivity, bannerContainer)
                    Toast.makeText(this@MainActivity, LanguageCalendar.text(this@MainActivity, "🎁 بنر تبلیغاتی ۳۰ دقیقه حذف شد", "🎁 Banner hidden for 30 minutes"), Toast.LENGTH_LONG).show()
                    recreate()
                }
            }
        }
        Design3D.elevateAccent(card, 24)
        card.addView(TextView(this).apply {
            text = if (AdsManager.isAdFree(this@MainActivity))
                LanguageCalendar.text(this@MainActivity, "🎁 بنر تبلیغاتی حذف شده است", "🎁 Banner ads are hidden")
            else
                LanguageCalendar.text(this@MainActivity, "🎁 تماشای تبلیغ جایزه‌ای و حذف بنر به مدت ۳۰ دقیقه", "🎁 Watch a rewarded ad to hide the banner for 30 minutes")
            textSize = 14f; typeface = Design3D.bold; setTextColor(Color.WHITE)
            gravity = Gravity.CENTER; setPadding(18, 20, 18, 20)
        })
        return card
    }

    private fun createTrafficBreakdownCard(rx: Long, tx: Long): CardView {
        val card = CardView(this).apply {
            radius = 20f
            cardElevation = Design3D.dp(this@MainActivity, 10).toFloat()
            maxCardElevation = Design3D.dp(this@MainActivity, 14).toFloat()
            setCardBackgroundColor(ThemeManager.color(this@MainActivity, "card"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                setMargins(0, 0, 0, 20)
            }
        }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(20, 20, 20, 20)
        }
        layout.addView(makeTrafficBox(LanguageCalendar.text(this, "دانلود", "Download"), formatBytes(rx), "download"))
        layout.addView(makeTrafficBox(LanguageCalendar.text(this, "آپلود", "Upload"), formatBytes(tx), "upload"))
        card.addView(layout)
        return card
    }

    private fun makeTrafficBox(title: String, value: String, color: String): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            val t = TextView(context).apply {
                text = title
                textSize = 12f
                setTextColor(ThemeManager.color(this@MainActivity, "muted"))
                gravity = Gravity.CENTER
            }
            val v = TextView(context).apply {
                text = value
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(ThemeManager.color(this@MainActivity, color))
                gravity = Gravity.CENTER
                setPadding(0, 8, 0, 0)
            }
            addView(t)
            addView(v)
        }
    }

    private fun createDailyHistoryCard(statsManager: NetworkStatsManager, netType: Int, period: Int): CardView {
        val card = CardView(this).apply {
            radius = 20f
            cardElevation = Design3D.dp(this@MainActivity, 10).toFloat()
            maxCardElevation = Design3D.dp(this@MainActivity, 14).toFloat()
            setCardBackgroundColor(ThemeManager.color(this@MainActivity, "card"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                setMargins(0, 0, 0, 20)
            }
        }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 20, 20, 20)
        }
        layout.addView(TextView(this).apply {
            text = if (period == 1) "گزارش روزانه ۷ روز اخیر" else "مصرف روزانه در ماه جاری"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(ThemeManager.color(this@MainActivity, "text"))
            setPadding(0, 0, 0, 12)
        })
        val days = if (period == 1) 7 else Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
        val pendingRows = mutableListOf<Triple<TextView, ProgressBar, Pair<Long, Long>>>()
        for (day in days downTo 1) {
            val (s, e) = if (period == 2) dayOfMonthRange(day) else dayRange(day)
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 5, 0, 5)
            }
            row.addView(TextView(this).apply {
                text = if (period == 2) "روز $day" else if (day == 1) "امروز" else "${day - 1} روز پیش"
                textSize = 11f
                setTextColor(ThemeManager.color(this@MainActivity, "soft"))
                layoutParams = LinearLayout.LayoutParams(75, LinearLayout.LayoutParams.WRAP_CONTENT)
            })
            val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 1000; progress = 0
                progressTintList = ColorStateList.valueOf(ThemeManager.color(this@MainActivity, "accent"))
                progressBackgroundTintList = ColorStateList.valueOf(ThemeManager.color(this@MainActivity, "background"))
                layoutParams = LinearLayout.LayoutParams(0, Design3D.dp(this@MainActivity, 14), 1f).apply { setMargins(8, 0, 8, 0) }
                elevation = Design3D.dp(this@MainActivity, 3).toFloat()
            }
            row.addView(bar)
            val valueView = TextView(this).apply {
                text = LanguageCalendar.text(this@MainActivity, "در حال محاسبه…", "Calculating…")
                textSize = 10f
                setTextColor(ThemeManager.color(this@MainActivity, "muted"))
            }
            row.addView(valueView)
            pendingRows.add(Triple(valueView, bar, Pair(s, e)))
            layout.addView(row)
        }
        card.addView(layout)
        lifecycleScope.launch {
            val values = withContext(Dispatchers.IO) {
                pendingRows.map { queryNetworkTotal(statsManager, netType, it.third.first, it.third.second) }
            }
            if (isFinishing || isDestroyed) return@launch
            val maxValue = values.maxOrNull()?.coerceAtLeast(1L) ?: 1L
            pendingRows.forEachIndexed { index, item -> item.first.text = formatBytes(values[index]); item.second.progress = ((values[index].toDouble() / maxValue) * 1000).toInt().coerceIn(0, 1000) }
        }
        return card
    }

    private fun dayRange(daysAgo: Int): Pair<Long, Long> {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -(daysAgo - 1))
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val start = cal.timeInMillis
        cal.add(Calendar.DAY_OF_YEAR, 1)
        return Pair(start, cal.timeInMillis)
    }

    private fun dayOfMonthRange(dayOfMonth: Int): Pair<Long, Long> {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, dayOfMonth)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val start = cal.timeInMillis
        cal.add(Calendar.DAY_OF_MONTH, 1)
        return Pair(start, minOf(cal.timeInMillis, System.currentTimeMillis()))
    }

    private fun queryNetworkDirection(statsManager: NetworkStatsManager, netType: Int, start: Long, end: Long, download: Boolean): Long {
        var total = 0L
        try {
            val stats = statsManager.querySummary(netType, null, start, end)
            val bucket = NetworkStats.Bucket()
            while (stats.hasNextBucket()) {
                stats.getNextBucket(bucket)
                total += if (download) bucket.rxBytes else bucket.txBytes
            }
            stats.close()
        } catch (e: Exception) {
            Log.e("NetworkStats", "Direction query failed", e)
        }
        return total
    }

    private fun createComparisonCard(statsManager: NetworkStatsManager, netType: Int): CardView {
        val card = CardView(this).apply {
            radius = 20f
            cardElevation = Design3D.dp(this@MainActivity, 10).toFloat()
            maxCardElevation = Design3D.dp(this@MainActivity, 14).toFloat()
            setCardBackgroundColor(ThemeManager.color(this@MainActivity, "card"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 0, 0, 20) }
        }
        val today = queryNetworkTotal(statsManager, netType, getDayStart(0), System.currentTimeMillis())
        val yesterday = queryNetworkTotal(statsManager, netType, getDayStart(1), getDayStart(0))
        val change = if (yesterday > 0) ((today - yesterday).toDouble() / yesterday * 100.0) else 0.0
        val text = if (yesterday == 0L) "برای دیروز داده کافی نیست" else String.format(Locale.US, "%.0f%% %s نسبت به دیروز", kotlin.math.abs(change), if (change >= 0) "بیشتر" else "کمتر")
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(20, 18, 20, 18) }
        layout.addView(TextView(this).apply { this.text = LanguageCalendar.text(this@MainActivity, "مقایسه با دیروز", "Compared with yesterday"); textSize = 13f; setTextColor(ThemeManager.color(this@MainActivity, "muted")) })
        layout.addView(TextView(this).apply { this.text = text; textSize = 16f; typeface = Typeface.DEFAULT_BOLD; setTextColor(ThemeManager.color(this@MainActivity, "text")); setPadding(0, 8, 0, 0) })
        layout.addView(TextView(this).apply { this.text = LanguageCalendar.text(this@MainActivity, "امروز: ${formatBytes(today)}   |   دیروز: ${formatBytes(yesterday)}", "Today: ${formatBytes(today)}   |   Yesterday: ${formatBytes(yesterday)}"); textSize = 11f; setTextColor(ThemeManager.color(this@MainActivity, "accent")); setPadding(0, 6, 0, 0) })
        card.addView(layout)
        return card
    }

    private fun createSettingsCard(): CardView {
        val card = CardView(this).apply {
            radius = 20f
            cardElevation = Design3D.dp(this@MainActivity, 10).toFloat()
            maxCardElevation = Design3D.dp(this@MainActivity, 14).toFloat()
            setCardBackgroundColor(ThemeManager.color(this@MainActivity, "cardAlt"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 0, 0, 20) }
        }
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(20, 18, 20, 18) }
        layout.addView(TextView(this).apply { text = LanguageCalendar.text(this@MainActivity, "⚙️ تنظیمات بسته اینترنت", "⚙️ Data plan settings"); textSize = 15f; typeface = Typeface.DEFAULT_BOLD; setTextColor(ThemeManager.color(this@MainActivity, "text")) })
        val limit = EditText(this).apply { hint = LanguageCalendar.text(this@MainActivity, "حجم ماهانه (گیگابایت)", "Monthly allowance (GB)"); inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL; setText(monthlyLimitGb.toString()); setTextColor(ThemeManager.color(this@MainActivity, "text")); setHintTextColor(ThemeManager.color(this@MainActivity, "muted")) }
        val percent = EditText(this).apply { hint = LanguageCalendar.text(this@MainActivity, "درصد هشدار (مثلاً 80)", "Alert threshold (e.g. 80)"); inputType = android.text.InputType.TYPE_CLASS_NUMBER; setText(warningPercent.toString()); setTextColor(ThemeManager.color(this@MainActivity, "text")); setHintTextColor(ThemeManager.color(this@MainActivity, "muted")) }
        layout.addView(limit); layout.addView(percent)
        val notify = Switch(this).apply { text = LanguageCalendar.text(this@MainActivity, "اعلان نزدیک‌شدن به سقف مصرف", "Notify when nearing the usage limit"); setTextColor(ThemeManager.color(this@MainActivity, "text")); isChecked = prefs.getBoolean("notifications", true) }
        layout.addView(notify)
        val save = Button(this).apply {
            text = LanguageCalendar.text(this@MainActivity, "ذخیره تنظیمات", "Save settings")
            setTextColor(Color.WHITE)
            setBackgroundColor(ThemeManager.color(this@MainActivity, "primary"))
            setOnClickListener {
                val l = limit.text.toString().toFloatOrNull()?.coerceAtLeast(0.1f) ?: 10f
                val p = percent.text.toString().toIntOrNull()?.coerceIn(1, 100) ?: 80
                prefs.edit().putFloat("monthly_limit_gb", l).putInt("warning_percent", p).putBoolean("notifications", notify.isChecked).apply()
                scheduleDailyCheck()
                refreshUI()
            }
        }
        layout.addView(save)
        card.addView(layout)
        return card
    }

    private fun showThemePicker() {
        val ids = ThemeManager.ids()
        val labels = ids.map { "●  " + ThemeManager.name(it) }.toTypedArray()
        val current = ids.indexOf(ThemeManager.current(this))
        AlertDialog.Builder(this)
            .setTitle("انتخاب تم")
            .setSingleChoiceItems(labels, current) { dialog, which ->
                prefs.edit().putString("theme", ids[which]).apply()
                dialog.dismiss()
                recreate()
            }
            .setNegativeButton("انصراف", null)
            .show()
    }

    private fun getDayStart(daysAgo: Int): Long {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun queryAppDirection(statsManager: NetworkStatsManager, netType: Int, start: Long, end: Long, uid: Int, download: Boolean): Long {
        var total = 0L
        try {
            val stats = statsManager.queryDetailsForUid(netType, null, start, end, uid)
            val bucket = NetworkStats.Bucket()
            while (stats.hasNextBucket()) { stats.getNextBucket(bucket); total += if (download) bucket.rxBytes else bucket.txBytes }
            stats.close()
        } catch (_: Exception) {}
        return total
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel("usage_alerts", "هشدار مصرف اینترنت", NotificationManager.IMPORTANCE_DEFAULT))
        }
    }

    private fun scheduleDailyCheck() {
        val alarm = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, UsageAlertReceiver::class.java)
        val pending = PendingIntent.getBroadcast(this, 7001, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if (!prefs.getBoolean("notifications_configured", false) || !prefs.getBoolean("notifications", false)) {
            alarm.cancel(pending)
            return
        }
        val cal = Calendar.getInstance().apply { add(Calendar.MINUTE, 5); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        alarm.setInexactRepeating(AlarmManager.RTC_WAKEUP, cal.timeInMillis, AlarmManager.INTERVAL_HOUR, pending)
    }

    private fun createAppItemRow(app: AppInfo, totalBytes: Long = 0L): CardView {
        val card = CardView(this).apply {
            radius = 16f
            cardElevation = Design3D.dp(this@MainActivity, 10).toFloat()
            maxCardElevation = Design3D.dp(this@MainActivity, 14).toFloat()
            setCardBackgroundColor(ThemeManager.color(this@MainActivity, "card"))
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            params.setMargins(0, 0, 0, 12)
            layoutParams = params
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(20, 16, 20, 16)
            gravity = Gravity.CENTER_VERTICAL
        }

        val iconView = ImageView(this).apply {
            setImageDrawable(app.icon ?: packageManager.defaultActivityIcon)
            layoutParams = LinearLayout.LayoutParams(64, 64)
        }

        val nameView = TextView(this).apply {
            text = app.name
            textSize = 14f
            setTextColor(ThemeManager.color(this@MainActivity, "text"))
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(16, 0, 16, 0)
            }
        }

        val usageView = TextView(this).apply {
            text = formatBytes(app.bytes)
            textSize = 12f
            setTextColor(ThemeManager.color(this@MainActivity, "accent"))
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.END
        }
        val detailView = TextView(this).apply {
            text = "↓ ${formatBytes(app.rxBytes)}   ↑ ${formatBytes(app.txBytes)}"
            textSize = 9f
            setTextColor(ThemeManager.color(this@MainActivity, "muted"))
            gravity = Gravity.END
        }
        val usageLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.END; addView(usageView); addView(detailView) }

        layout.addView(iconView)
        val nameColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        nameView.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        nameColumn.addView(nameView)
        val sharePercent = if (totalBytes > 0L) (app.bytes.toDouble() * 100.0 / totalBytes) else 0.0
        nameColumn.addView(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000
            progress = (sharePercent * 10).toInt().coerceIn(0, 1000)
            progressTintList = ColorStateList.valueOf(ThemeManager.color(this@MainActivity, "accent"))
            progressBackgroundTintList = ColorStateList.valueOf(ThemeManager.color(this@MainActivity, "background"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Design3D.dp(this@MainActivity, 8)).apply { setMargins(16, 6, 16, 2) }
        })
        nameColumn.addView(TextView(this).apply {
            text = LanguageCalendar.text(this@MainActivity,
                String.format(Locale.US, "%.1f٪ از مصرف این بازه • برای جزئیات بزنید", sharePercent),
                String.format(Locale.US, "%.1f%% of this period • tap for details", sharePercent))
            textSize = 9f; setTextColor(ThemeManager.color(this@MainActivity, "muted")); setPadding(16, 0, 16, 0)
        })
        layout.addView(nameColumn)
        layout.addView(usageLayout)
        card.addView(layout)
        card.setOnClickListener { showAppDetail(app, sharePercent) }
        return card
    }

    private fun showAppDetail(app: AppInfo, sharePercent: Double) {
        val message = LanguageCalendar.text(this,
            "مجموع: ${formatBytes(app.bytes)} (${String.format(Locale.US, "%.1f", sharePercent)}٪ از این بازه)\nدانلود: ${formatBytes(app.rxBytes)}\nآپلود: ${formatBytes(app.txBytes)}\n${app.pkg}",
            "Total: ${formatBytes(app.bytes)} (${String.format(Locale.US, "%.1f", sharePercent)}% of this period)\nDownload: ${formatBytes(app.rxBytes)}\nUpload: ${formatBytes(app.txBytes)}\n${app.pkg}")
        val builder = AlertDialog.Builder(this)
            .setTitle(app.name)
            .setMessage(message)
            .setNegativeButton(LanguageCalendar.text(this, "بستن", "Close"), null)
        if (app.pkg.isNotEmpty()) {
            builder.setPositiveButton(LanguageCalendar.text(this, "تنظیمات برنامه و داده", "App & data settings")) { _, _ ->
                try {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + app.pkg)))
                } catch (_: Exception) {
                    Toast.makeText(this, LanguageCalendar.text(this, "تنظیمات این برنامه باز نشد", "Could not open this app's settings"), Toast.LENGTH_SHORT).show()
                }
            }
            val launch = packageManager.getLaunchIntentForPackage(app.pkg)
            if (launch != null) {
                builder.setNeutralButton(LanguageCalendar.text(this, "باز کردن برنامه", "Open app")) { _, _ ->
                    try { startActivity(launch) } catch (_: Exception) { }
                }
            }
        }
        builder.show()
    }

    private fun createConnectionChip(): TextView {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = try { cm.getNetworkCapabilities(cm.activeNetwork) } catch (_: Exception) { null }
        val typeFa = when {
            caps == null -> "بدون اتصال فعال"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "وای‌فای"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "سیم‌کارت"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "اترنت"
            else -> "اتصال دیگر"
        }
        val typeEn = when {
            caps == null -> "No active connection"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Other connection"
        }
        val metered = try { cm.isActiveNetworkMetered } catch (_: Exception) { false }
        val today = LanguageCalendar.date(this, System.currentTimeMillis())
        return TextView(this).apply {
            text = LanguageCalendar.text(this@MainActivity,
                "📡 اتصال فعلی: $typeFa" + (if (metered) " • مصرف محدود (Metered)" else "") + "   •   📅 $today",
                "📡 Current connection: $typeEn" + (if (metered) " • Metered" else "") + "   •   📅 $today")
            textSize = 11f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(ThemeManager.color(this@MainActivity, "text"))
            background = Design3D.glass(this@MainActivity, 16)
            elevation = Design3D.dp(this@MainActivity, 6).toFloat()
            setPadding(18, 12, 18, 12)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                setMargins(0, 0, 0, Design3D.dp(this@MainActivity, 16))
            }
        }
    }

    private fun periodLabelFa(): String = when (currentPeriod) {
        0 -> "امروز"; 1 -> "این هفته"; 2 -> "این ماه"; 3 -> "۳۰ روز اخیر"; else -> "چرخه بسته"
    }

    private fun periodLabelEn(): String = when (currentPeriod) {
        0 -> "Today"; 1 -> "This week"; 2 -> "This month"; 3 -> "Last 30 days"; else -> "Billing cycle"
    }

    private fun createInsightsCard(total: Long, rx: Long, tx: Long, apps: List<AppInfo>, start: Long, end: Long): CardView {
        val days = ((end - start).coerceAtLeast(1L) / 86_400_000.0).coerceAtLeast(0.04)
        val dailyAvg = (total / days).toLong()
        val projected30 = (dailyAvg * 30.0).toLong()
        val downloadShare = if (total > 0L) rx.toDouble() * 100.0 / total else 0.0
        val top = apps.firstOrNull()
        val topShare = if (top != null && total > 0L) top.bytes.toDouble() * 100.0 / total else 0.0
        val top3Share = if (total > 0L) apps.take(3).sumOf { it.bytes }.toDouble() * 100.0 / total else 0.0
        val linesFa = mutableListOf<String>()
        val linesEn = mutableListOf<String>()
        if (top != null) {
            linesFa.add("👑 پرمصرف‌ترین برنامه: ${top.name} • ${formatBytes(top.bytes)} (${String.format(Locale.US, "%.1f", topShare)}٪)")
            linesEn.add("👑 Top app: ${top.name} • ${formatBytes(top.bytes)} (${String.format(Locale.US, "%.1f", topShare)}%)")
            linesFa.add("🥇 سه برنامه اول با هم ${String.format(Locale.US, "%.1f", top3Share)}٪ مصرف این بازه‌اند")
            linesEn.add("🥇 Top 3 apps together are ${String.format(Locale.US, "%.1f", top3Share)}% of this period")
        }
        linesFa.add("📅 میانگین روزانه این بازه: ${formatBytes(dailyAvg)}")
        linesEn.add("📅 Daily average for this period: ${formatBytes(dailyAvg)}")
        linesFa.add("🔮 پیش‌بینی ۳۰ روز با همین روند: حدود ${formatBytes(projected30)}")
        linesEn.add("🔮 30-day projection at this rate: about ${formatBytes(projected30)}")
        linesFa.add("⬇️ سهم دانلود ${String.format(Locale.US, "%.0f", downloadShare)}٪ • ⬆️ سهم آپلود ${String.format(Locale.US, "%.0f", 100.0 - downloadShare)}٪")
        linesEn.add("⬇️ Download share ${String.format(Locale.US, "%.0f", downloadShare)}% • ⬆️ Upload share ${String.format(Locale.US, "%.0f", 100.0 - downloadShare)}%")
        linesFa.add("📱 برنامه‌های دارای مصرف در این بازه: ${apps.size}")
        linesEn.add("📱 Apps with usage in this period: ${apps.size}")
        return CardView(this).apply {
            radius = 20f
            cardElevation = Design3D.dp(this@MainActivity, 10).toFloat()
            maxCardElevation = Design3D.dp(this@MainActivity, 14).toFloat()
            setCardBackgroundColor(ThemeManager.color(this@MainActivity, "cardAlt"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 0, 0, 20) }
            val box = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(20, 18, 20, 18) }
            box.addView(TextView(context).apply {
                text = LanguageCalendar.text(this@MainActivity, "💡 بینش هوشمند مصرف", "💡 Smart usage insights")
                textSize = 16f; typeface = Typeface.DEFAULT_BOLD
                setTextColor(ThemeManager.color(this@MainActivity, "text")); setPadding(0, 0, 0, 8)
            })
            val lines = if (LanguageCalendar.isEnglish(this@MainActivity)) linesEn else linesFa
            for (line in lines) {
                box.addView(TextView(context).apply {
                    text = line; textSize = 12f
                    setTextColor(ThemeManager.color(this@MainActivity, "text")); setPadding(0, 3, 0, 3)
                })
            }
            addView(box)
        }
    }

    private fun createShareReportCard(total: Long, rx: Long, tx: Long, apps: List<AppInfo>): CardView {
        return CardView(this).apply {
            radius = 20f
            cardElevation = Design3D.dp(this@MainActivity, 10).toFloat()
            maxCardElevation = Design3D.dp(this@MainActivity, 14).toFloat()
            setCardBackgroundColor(ThemeManager.color(this@MainActivity, "primary"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 0, 0, 20) }
            setOnClickListener { shareUsageReport(total, rx, tx, apps) }
            addView(TextView(context).apply {
                text = LanguageCalendar.text(this@MainActivity, "📤 اشتراک‌گذاری گزارش مصرف این بازه", "📤 Share this period's usage report")
                textSize = 14f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE)
                gravity = Gravity.CENTER; setPadding(18, 18, 18, 18)
            })
        }
    }

    private fun shareUsageReport(total: Long, rx: Long, tx: Long, apps: List<AppInfo>) {
        val networkFa = if (currentTab == 0) "سیم‌کارت" else "وای‌فای"
        val networkEn = if (currentTab == 0) "Mobile" else "Wi-Fi"
        val topFa = apps.take(5).mapIndexed { i, a -> "${i + 1}. ${a.name}: ${formatBytes(a.bytes)}" }.joinToString("\n")
        val report = LanguageCalendar.text(this,
            "📶 آمار مصرف اینترنت (${periodLabelFa()} • $networkFa)\nمجموع: ${formatBytes(total)}\nدانلود: ${formatBytes(rx)} • آپلود: ${formatBytes(tx)}" +
                (if (topFa.isNotEmpty()) "\n\nپرمصرف‌ترین برنامه‌ها:\n$topFa" else ""),
            "📶 Internet usage (${periodLabelEn()} • $networkEn)\nTotal: ${formatBytes(total)}\nDownload: ${formatBytes(rx)} • Upload: ${formatBytes(tx)}" +
                (if (topFa.isNotEmpty()) "\n\nTop apps:\n$topFa" else ""))
        try {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, LanguageCalendar.text(this@MainActivity, "آمار مصرف اینترنت", "Internet usage stats"))
                putExtra(Intent.EXTRA_TEXT, report)
            }
            startActivity(Intent.createChooser(send, LanguageCalendar.text(this, "اشتراک‌گذاری گزارش", "Share report")))
        } catch (_: Exception) {
            Toast.makeText(this, LanguageCalendar.text(this, "برنامه‌ای برای اشتراک‌گذاری پیدا نشد", "No app found for sharing"), Toast.LENGTH_SHORT).show()
        }
    }

    private fun animateContentEntrance() {
        // Smooth staggered entrance for the first cards only (keeps long app lists fast).
        for (i in 0 until minOf(contentLayout.childCount, 10)) {
            val child = contentLayout.getChildAt(i)
            child.alpha = 0f
            child.translationY = Design3D.dp(this, 18).toFloat()
            child.animate().alpha(1f).translationY(0f).setDuration(320L).setStartDelay(i * 45L).start()
        }
    }

    private fun createTabButton(title: String, isSelected: Boolean, onClick: () -> Unit): CardView {
        return CardView(this).apply {
            radius = 16f
            cardElevation = Design3D.dp(this@MainActivity, 10).toFloat()
            maxCardElevation = Design3D.dp(this@MainActivity, 14).toFloat()
            setCardBackgroundColor(if (isSelected) ThemeManager.color(this@MainActivity, "primary") else ThemeManager.color(this@MainActivity, "card"))
            val params = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            params.setMargins(4, 0, 4, 0)
            layoutParams = params
            setOnClickListener { onClick() }

            val tv = TextView(context).apply {
                text = title
                textSize = 13f
                setTextColor(if (isSelected) Color.WHITE else ThemeManager.color(this@MainActivity, "text"))
                gravity = Gravity.CENTER
                setPadding(15, 18, 15, 18)
                typeface = Typeface.DEFAULT_BOLD
            }
            addView(tv)
        }
    }

    private fun createChipButton(title: String, isSelected: Boolean, onClick: () -> Unit): CardView {
        return CardView(this).apply {
            radius = 20f
            cardElevation = Design3D.dp(this@MainActivity, 10).toFloat()
            maxCardElevation = Design3D.dp(this@MainActivity, 14).toFloat()
            setCardBackgroundColor(if (isSelected) ThemeManager.color(this@MainActivity, "primary") else ThemeManager.color(this@MainActivity, "background"))
            val params = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            params.setMargins(4, 0, 4, 0)
            layoutParams = params
            setOnClickListener { onClick() }

            val tv = TextView(context).apply {
                text = title
                textSize = 12f
                setTextColor(if (isSelected) Color.WHITE else ThemeManager.color(this@MainActivity, "muted"))
                gravity = Gravity.CENTER
                setPadding(10, 12, 10, 12)
            }
            addView(tv)
        }
    }

    private fun getTimeRange(period: Int): Pair<Long, Long> {
        val cal = Calendar.getInstance()
        val endTime = cal.timeInMillis
        when (period) {
            0 -> { // Today
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
            }
            1 -> { // Current calendar week, starting Monday
                cal.setFirstDayOfWeek(Calendar.MONDAY)
                val daysSinceMonday = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
                cal.add(Calendar.DAY_OF_YEAR, -daysSinceMonday)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
            }
            2 -> { // Current calendar month, from the first day until now
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
            }
            3 -> { // Last 30 days including today
                cal.add(Calendar.DAY_OF_YEAR, -29)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
            }
            4 -> { // Current billing cycle (user-configured start day)
                val cycle = UsageFeatureUtils.billingPeriod(this)
                return Pair(cycle.start, endTime)
            }
        }
        return Pair(cal.timeInMillis, endTime)
    }

    private fun queryNetworkTotal(statsManager: NetworkStatsManager, netType: Int, start: Long, end: Long): Long {
        var total = 0L
        try {
            val stats = statsManager.querySummary(netType, null, start, end)
            val bucket = NetworkStats.Bucket()
            while (stats.hasNextBucket()) {
                stats.getNextBucket(bucket)
                total += bucket.rxBytes + bucket.txBytes
            }
            stats.close()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return total
    }

    private fun queryAppUsageList(statsManager: NetworkStatsManager, netType: Int, start: Long, end: Long): List<AppInfo> {
        val totals = HashMap<String, Long>()
        val downloads = HashMap<String, Long>()
        val uploads = HashMap<String, Long>()
        val pm = packageManager
        try {
            val stats = statsManager.querySummary(netType, null, start, end)
            val bucket = NetworkStats.Bucket()
            while (stats.hasNextBucket()) {
                stats.getNextBucket(bucket)
                val bytes = bucket.rxBytes + bucket.txBytes
                if (bytes <= 0L) continue
                val packages = pm.getPackagesForUid(bucket.uid)
                if (!packages.isNullOrEmpty()) {
                    val pkg = packages[0]
                    totals[pkg] = (totals[pkg] ?: 0L) + bytes
                    downloads[pkg] = (downloads[pkg] ?: 0L) + bucket.rxBytes
                    uploads[pkg] = (uploads[pkg] ?: 0L) + bucket.txBytes
                }
            }
            stats.close()
        } catch (e: Exception) {
            Log.e("NetworkStats", "App summary query failed", e)
        }

        val list = mutableListOf<AppInfo>()
        for ((pkg, bytes) in totals) {
            try {
                val appInfo = pm.getApplicationInfo(pkg, 0)
                val name = pm.getApplicationLabel(appInfo).toString()
                val icon = pm.getApplicationIcon(appInfo)
                list.add(AppInfo(name, icon, bytes, downloads[pkg] ?: 0L, uploads[pkg] ?: 0L, pkg))
            } catch (_: Exception) {
                // Ignore packages removed while the usage list was being built.
            }
        }
        return list.sortedByDescending { it.bytes }
    }

    private fun startSpeedChecker() {
        lastRx = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
        lastTx = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
        lastTime = System.currentTimeMillis()
        speedRunnable = object : Runnable {
            override fun run() {
                if (isFinishing || isDestroyed) return
                val currentRx = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
                val currentTx = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
                val currentTime = System.currentTimeMillis()
                val timeDiff = (currentTime - lastTime) / 1000.0
                if (timeDiff > 0.0) {
                    val dlSpeed = ((currentRx - lastRx).coerceAtLeast(0L) * 8.0 / timeDiff) / (1024.0 * 1024.0)
                    val ulSpeed = ((currentTx - lastTx).coerceAtLeast(0L) * 8.0 / timeDiff) / (1024.0 * 1024.0)
                    downloadSpeedTv.text = String.format(Locale.US, "%.2f Mbps", dlSpeed)
                    uploadSpeedTv.text = String.format(Locale.US, "%.2f Mbps", ulSpeed)
                    if (dlSpeed > peakDownloadMbps) peakDownloadMbps = dlSpeed
                    if (ulSpeed > peakUploadMbps) peakUploadMbps = ulSpeed
                    peakSpeedTv?.text = LanguageCalendar.text(this@MainActivity,
                        String.format(Locale.US, "🏆 بیشترین سرعت این نشست: دانلود %.2f • آپلود %.2f Mbps", peakDownloadMbps, peakUploadMbps),
                        String.format(Locale.US, "🏆 Session peak: download %.2f • upload %.2f Mbps", peakDownloadMbps, peakUploadMbps))
                    if (sessionStartRx < 0L) { sessionStartRx = currentRx; sessionStartTx = currentTx }
                    val sessionRx = (currentRx - sessionStartRx).coerceAtLeast(0L)
                    val sessionTx = (currentTx - sessionStartTx).coerceAtLeast(0L)
                    sessionTrafficTv?.text = LanguageCalendar.text(this@MainActivity,
                        "ترافیک از زمان باز شدن برنامه: ↓ ${formatBytes(sessionRx)} • ↑ ${formatBytes(sessionTx)}",
                        "Traffic since opening the app: ↓ ${formatBytes(sessionRx)} • ↑ ${formatBytes(sessionTx)}")
                }
                lastRx = currentRx
                lastTx = currentTx
                lastTime = currentTime
                speedRunnable?.let { speedHandler.postDelayed(it, 2000) }
            }
        }
        speedRunnable?.let { speedHandler.postDelayed(it, 2000) }
    }

    private fun checkUsageStatsPermission(): Boolean {
        val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), packageName)
        } else {
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun formatBytes(bytes: Long): String {
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format("%.2f گیگابایت", gb)
            mb >= 1.0 -> String.format("%.1f مگابایت", mb)
            kb >= 1.0 -> String.format("%.0f کیلوبایت", kb)
            else -> "$bytes بایت"
        }
    }

    data class AppInfo(
        val name: String,
        val icon: Drawable?,
        val bytes: Long,
        val rxBytes: Long,
        val txBytes: Long,
        val pkg: String = ""
    )
}
