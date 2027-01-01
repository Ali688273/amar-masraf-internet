package com.amarmasraf.internet

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.NetworkInterface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import java.util.Collections

class AdvancedUsageActivity : AppCompatActivity() {
    private val prefs by lazy { getSharedPreferences("settings", Context.MODE_PRIVATE) }
    private lateinit var root: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); build() }

    private fun dp(v: Int): Int = Design3D.dp(this, v)
    private fun t(fa: String, en: String): String = LanguageCalendar.text(this, fa, en)

    private fun build() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(36))
            background = Design3D.screenBackground(this@AdvancedUsageActivity)
        }

        // ---- Header: one calm title, nothing piled on it ----
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(22)) }
        }
        header.addView(TextView(this).apply {
            text = "⚙️"; textSize = 26f; gravity = Gravity.CENTER
            background = Design3D.accentGradient(this@AdvancedUsageActivity, 18)
            elevation = dp(10).toFloat()
            layoutParams = LinearLayout.LayoutParams(dp(58), dp(58)).apply { marginEnd = dp(14) }
        })
        val headerText = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        headerText.addView(TextView(this).apply {
            text = t("تنظیمات", "Settings"); textSize = 25f; typeface = Design3D.bold
            setTextColor(ThemeManager.color(this@AdvancedUsageActivity, "text"))
        })
        headerText.addView(TextView(this).apply {
            text = t("مرتب و خلوت؛ هر بخش سر جای خودش", "Tidy and uncluttered; everything in its place")
            textSize = 12.5f; setTextColor(ThemeManager.color(this@AdvancedUsageActivity, "muted"))
            setPadding(0, dp(4), 0, 0)
        })
        header.addView(headerText)
        root.addView(header)

        if (!UsageFeatureUtils.hasUsageAccess(this)) {
            val warn = sectionCard(7, "🔐",
                t("دسترسی لازم است", "Permission needed"),
                t("برای محاسبه درست گزارش‌ها، دسترسی آمار مصرف را فعال کنید؛ برای باز کردن تنظیمات اندروید بزنید.",
                    "Enable Usage Access for accurate reports; tap to open Android settings."))
            actionRow(warn, 7, "🔐", t("فعال‌کردن دسترسی آمار مصرف", "Enable Usage Access"),
                t("تنظیمات اندروید باز می‌شود", "Opens Android settings"), last = true) {
                startActivity(Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
        }

        // ---- 1) Package status hero: forecast + today's budget in one colourful 3D card ----
        val heroBody = sectionCard(0, "📦",
            t("وضعیت بسته و پیش‌بینی مصرف", "Package status & forecast"),
            t("خلاصه چرخه فعلی در یک نگاه", "Your current cycle at a glance"), colourful = true)
        heroBody.addView(heroText(packageForecastStatus()))
        heroBody.addView(divider(white = true))
        heroBody.addView(TextView(this).apply {
            text = t("📅 بودجه امروز", "📅 Today's budget")
            textSize = 14.5f; typeface = Design3D.bold; setTextColor(Color.WHITE)
        })
        heroBody.addView(heroText(todayBudget()))

        // ---- 2) Appearance & language: three calm rows, current value on each ----
        val lookBody = sectionCard(1, "🎨",
            t("ظاهر و زبان", "Appearance & language"),
            t("تم، زبان و تقویم برنامه", "Theme, language and calendar"))
        actionRow(lookBody, 1, "🎨", t("تم و رنگ کارت‌ها", "Theme & card colors"),
            ThemeManager.name(ThemeManager.current(this))) { showThemePicker() }
        actionRow(lookBody, 4, "🌐", t("زبان برنامه", "App language"),
            if (LanguageCalendar.isEnglish(this)) "English" else "فارسی") { showLanguagePicker() }
        actionRow(lookBody, 5, "📅", t("تقویم", "Calendar"),
            if (LanguageCalendar.isSolar(this)) t("خورشیدی", "Solar Hijri") else t("میلادی", "Gregorian"),
            last = true) { showCalendarPicker() }

        // ---- 3) Data-plan settings: grouped fields with air between them ----
        val planBody = sectionCard(4, "📶",
            t("تنظیمات بسته اینترنت", "Data plan settings"),
            t("حجم، هشدار و بودجه مصرف", "Allowance, alerts and budget"))

        subHead(planBody, t("حجم و هشدار", "Allowance & alerts"), first = true)
        val monthlyLimit = makeEdit(prefs.getFloat("monthly_limit_gb", 10f).toString(),
            t("حجم بسته به گیگابایت", "Data allowance in GB"), 8194)
        field(planBody, t("حجم بسته در هر چرخه (گیگابایت)", "Data allowance per cycle (GB)"),
            t("مثال: 10 یعنی بسته ۱۰ گیگابایتی.", "Example: 10 means a 10 GB plan."), monthlyLimit)

        val warning = makeEdit(prefs.getInt("warning_percent", 80).toString(),
            t("درصد هشدار، ۱ تا ۱۰۰", "Alert percentage, 1–100"), 2)
        field(planBody, t("درصد هشدار بسته", "Data-limit alert percentage"),
            t("مثال: 80 یعنی هشدار هنگام رسیدن مصرف به ۸۰٪ حجم بسته.", "Example: 80 means alert at 80% of the plan."), warning)

        val notifications = Switch(this).apply {
            isChecked = prefs.getBoolean("notifications_configured", false) && prefs.getBoolean("notifications", false)
        }
        switchRow(planBody, t("هشدارهای مصرف", "Usage alerts"),
            t("به‌صورت پیش‌فرض خاموش است؛ برای دریافت هشدار روشنش کنید.",
                "Off by default; turn on to receive data-limit notifications."), notifications)

        subHead(planBody, t("بودجه و چرخه", "Budget & cycle"))
        val daily = makeEdit(prefs.getInt("daily_budget_mb", 500).toString(),
            t("بودجه روزانه به مگابایت", "Daily budget in MB"), 2)
        field(planBody, t("بودجه مصرف روزانه (مگابایت)", "Daily usage budget (MB)"),
            t("مثال: 500 یعنی هدف روزانه ۵۰۰ مگابایت.", "Example: 500 MB is your daily target."), daily)

        val billing = makeEdit(prefs.getInt("billing_start_day", 1).toString(),
            t("روز شروع، ۱ تا ۲۸", "Start day, 1–28"), 2)
        field(planBody, t("روز شروع چرخه قبض", "Billing-cycle start day"),
            t("اگر بسته‌تان هر ماه روز اول تمدید می‌شود، مقدار 1 درست است.",
                "Use 1 if your plan renews on the first day of each month."), billing)

        subHead(planBody, t("هشدار هوشمند", "Smart alert"))
        val anomaly = makeEdit(prefs.getFloat("anomaly_multiplier", 2f).toString(),
            t("ضریب؛ حداقل 1.2", "Multiplier; minimum 1.2"), 8194)
        field(planBody, t("ضریب تشخیص مصرف غیرعادی", "Unusual-usage multiplier"),
            t("مقدار 2.0 یعنی اگر مصرف امروز از دو برابر میانگین ۷ روز گذشته بیشتر شود، هشدار داده می‌شود.",
                "2.0 flags today if it exceeds twice the previous 7-day average."), anomaly, last = true)

        planBody.addView(Button(this).apply {
            text = t("💾 ذخیره تنظیمات", "💾 Save settings")
            textSize = 16f; typeface = Design3D.bold; setTextColor(Color.WHITE)
            background = Design3D.accentGradient(this@AdvancedUsageActivity, 18)
            elevation = dp(12).toFloat()
            layoutParams = LinearLayout.LayoutParams(-1, dp(58)).apply { setMargins(0, dp(10), 0, 0) }
            setOnClickListener {
                prefs.edit()
                    .putFloat("monthly_limit_gb", monthlyLimit.text.toString().toFloatOrNull()?.coerceAtLeast(0.1f) ?: 10f)
                    .putInt("warning_percent", warning.text.toString().toIntOrNull()?.coerceIn(1, 100) ?: 80)
                    .putBoolean("notifications", notifications.isChecked)
                    .putBoolean("notifications_configured", true)
                    .putInt("daily_budget_mb", daily.text.toString().toIntOrNull()?.coerceAtLeast(1) ?: 500)
                    .putInt("billing_start_day", billing.text.toString().toIntOrNull()?.coerceIn(1, 28) ?: 1)
                    .putFloat("anomaly_multiplier", anomaly.text.toString().toFloatOrNull()?.coerceAtLeast(1.2f) ?: 2f).apply()
                Toast.makeText(this@AdvancedUsageActivity, t("تنظیمات ذخیره شد", "Settings saved"), Toast.LENGTH_SHORT).show()
                if (notifications.isChecked) scheduleUsageAlerts() else cancelUsageAlerts()
                build()
            }
        })

        // ---- 4) Reports: closed until tapped, so the page stays uncluttered ----
        val reportBody = sectionCard(2, "📊",
            t("گزارش‌ها و وضعیت", "Reports & status"),
            t("هر گزارش فقط وقتی باز می‌شود که رویش بزنید", "Each report opens only when you tap it"))
        expandableRow(reportBody, 2, "📊", t("چرخه قبض", "Billing cycle")) { billingStatus() }
        expandableRow(reportBody, 7, "⚠️", t("مصرف غیرعادی", "Unusual usage")) { anomalyStatus() }
        expandableRow(reportBody, 8, "📶", t("اطلاعات شبکه", "Network info")) { networkStatus() }
        expandableRow(reportBody, 3, "⚖️", t("سهم سیم‌کارت و وای‌فای در چرخه", "Mobile vs Wi-Fi share")) { networkShareStatus() }
        expandableRow(reportBody, 6, "🏆", t("رکورد و میانگین ۷ روز اخیر", "Last 7 days record & average")) { sevenDayRecordStatus() }
        expandableRow(reportBody, 9, "📡", "Hotspot / Tethering", last = true) { hotspotStatus() }

        // ---- 5) Tools: one tidy list of actions ----
        val toolsBody = sectionCard(5, "🛠️",
            t("ابزارها", "Tools"),
            t("خروجی، اعلان و تنظیمات سیستم", "Export, notification and system settings"))
        actionRow(toolsBody, 4, "🔎", t("جستجو و مرتب‌سازی برنامه‌ها", "Search and sort apps"),
            t("مصرف هر برنامه را جدا ببینید", "See each app's usage")) {
            startActivity(Intent(this@AdvancedUsageActivity, AppUsageActivity::class.java))
        }
        actionRow(toolsBody, 5, "📄", t("خروجی CSV", "Export CSV"),
            t("گزارش مصرف در فایل جدولی", "Usage report as a spreadsheet file")) {
            startActivity(Intent(this@AdvancedUsageActivity, CsvExportActivity::class.java))
        }
        val liveOn = prefs.getBoolean("live_usage_enabled", false)
        actionRow(toolsBody, 6, "🔔", t("نمایش مصرف در نوار اعلان", "Usage in notification bar"),
            if (liveOn) t("روشن است؛ برای خاموش‌کردن بزنید", "On; tap to turn off")
            else t("خاموش است؛ برای روشن‌کردن بزنید", "Off; tap to turn on")) {
            toggleLiveUsage(liveOn)
        }
        actionRow(toolsBody, 0, "📤", t("اشتراک‌گذاری گزارش چرخه بسته", "Share billing-cycle report"),
            t("ارسال خلاصه مصرف این چرخه", "Send this cycle's summary")) { shareCycleReport() }
        actionRow(toolsBody, 1, "🛡️", t("تنظیمات مصرف داده اندروید", "Android data usage settings"),
            t("صرفه‌جویی داده و تنظیمات سیستم", "Data saver and system settings")) { openSystemDataSettings() }
        actionRow(toolsBody, 7, "🚫", t("محدودیت داده پس‌زمینه", "Background data restrictions"),
            t("برنامه‌هایی که در پس‌زمینه محدود شده‌اند", "Apps restricted in the background"),
            last = true) {
            try { startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS)) }
            catch (_: Exception) { openSystemDataSettings() }
        }

        setContentView(ScrollView(this).apply {
            isFillViewport = true
            addView(root)
        })
        animateSections()
    }

    private fun toggleLiveUsage(currentlyOn: Boolean) {
        if (currentlyOn) {
            prefs.edit().putBoolean("live_usage_enabled", false).apply()
            stopService(Intent(this, UsageMonitorService::class.java))
            Toast.makeText(this, t("نمایش مصرف در نوار اعلان خاموش شد", "Usage notification disabled"), Toast.LENGTH_SHORT).show()
            build()
            return
        }
        if (!UsageFeatureUtils.hasUsageAccess(this)) {
            Toast.makeText(this, t("ابتدا دسترسی آمار مصرف را فعال کنید", "Enable Usage Access first"), Toast.LENGTH_LONG).show()
            startActivity(Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS))
            return
        }
        prefs.edit().putBoolean("live_usage_enabled", true).apply()
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 8001)
        androidx.core.content.ContextCompat.startForegroundService(this, Intent(this, UsageMonitorService::class.java))
        Toast.makeText(this, t("نمایش مصرف در نوار اعلان فعال شد", "Usage notification enabled"), Toast.LENGTH_SHORT).show()
        build()
    }

    /** One spacious 3D section card; returns its body to fill. */
    private fun sectionCard(colourIndex: Int, icon: String, title: String, subtitle: String,
                            colourful: Boolean = false): LinearLayout {
        val card = CardView(this).apply {
            radius = dp(28).toFloat()
            cardElevation = dp(16).toFloat()
            maxCardElevation = dp(26).toFloat()
            translationZ = dp(2).toFloat()
            setCardBackgroundColor(Color.TRANSPARENT)
            background = if (colourful) Design3D.colourful(context, colourIndex, 28)
                         else Design3D.glass(context, 28)
            clipToOutline = true
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(22)) }
        }
        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(TextView(this).apply {
            text = icon; textSize = 20f; gravity = Gravity.CENTER
            background = if (colourful) Design3D.pill(this@AdvancedUsageActivity, 16)
                         else Design3D.colourful(this@AdvancedUsageActivity, colourIndex, 16)
            elevation = dp(7).toFloat()
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(13) }
        })
        val headText = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        headText.addView(TextView(this).apply {
            text = title; textSize = 17f; typeface = Design3D.bold
            setTextColor(if (colourful) Color.WHITE else ThemeManager.color(this@AdvancedUsageActivity, "text"))
        })
        headText.addView(TextView(this).apply {
            text = subtitle; textSize = 12f
            setTextColor(if (colourful) Color.argb(225, 255, 255, 255)
                         else ThemeManager.color(this@AdvancedUsageActivity, "muted"))
            setPadding(0, dp(3), 0, 0)
        })
        head.addView(headText)
        inner.addView(head)
        inner.addView(divider(white = colourful))
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        inner.addView(body)
        card.addView(inner)
        root.addView(card)
        return body
    }

    private fun divider(white: Boolean = false): View = View(this).apply {
        setBackgroundColor(if (white) Color.argb(70, 255, 255, 255)
                           else Color.argb(45, 255, 255, 255))
        layoutParams = LinearLayout.LayoutParams(-1, dp(1)).apply { setMargins(0, dp(16), 0, dp(16)) }
    }

    private fun heroText(body: String): TextView = TextView(this).apply {
        text = body; textSize = 13.5f; setTextColor(Color.argb(238, 255, 255, 255))
        setLineSpacing(0f, 1.35f)
        setPadding(0, dp(2), 0, 0)
    }

    private fun subHead(body: LinearLayout, title: String, first: Boolean = false) {
        body.addView(TextView(this).apply {
            text = title; textSize = 13f; typeface = Design3D.bold
            setTextColor(ThemeManager.color(this@AdvancedUsageActivity, "accent"))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                setMargins(0, if (first) 0 else dp(8), 0, dp(14))
            }
        })
    }

    private fun makeEdit(value: String, hintText: String, type: Int): EditText = EditText(this).apply {
        hint = hintText
        setText(value)
        inputType = type
        textSize = 16f; typeface = Design3D.bold
        gravity = Gravity.CENTER
        setTextColor(ThemeManager.color(this@AdvancedUsageActivity, "text"))
        setHintTextColor(ThemeManager.color(this@AdvancedUsageActivity, "muted"))
        background = Design3D.softBox(this@AdvancedUsageActivity, 16)
        elevation = dp(6).toFloat()
        minHeight = dp(56)
        setPadding(dp(16), dp(13), dp(16), dp(13))
        layoutParams = LinearLayout.LayoutParams(-1, -2)
    }

    /** Label + short hint + input, with real air around it. */
    private fun field(body: LinearLayout, label: String, hint: String, edit: EditText, last: Boolean = false) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                setMargins(0, 0, 0, if (last) dp(18) else dp(20))
            }
        }
        box.addView(TextView(this).apply {
            text = label; textSize = 14.5f; typeface = Design3D.bold
            setTextColor(ThemeManager.color(this@AdvancedUsageActivity, "text"))
        })
        box.addView(TextView(this).apply {
            text = hint; textSize = 11.5f
            setTextColor(ThemeManager.color(this@AdvancedUsageActivity, "muted"))
            setLineSpacing(0f, 1.3f)
            setPadding(0, dp(4), 0, dp(10))
        })
        box.addView(edit)
        body.addView(box)
    }

    private fun switchRow(body: LinearLayout, label: String, hint: String, switch: Switch) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = Design3D.softBox(this@AdvancedUsageActivity, 18)
            elevation = dp(6).toFloat()
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(22)) }
            setOnClickListener { switch.isChecked = !switch.isChecked }
        }
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        texts.addView(TextView(this).apply {
            text = label; textSize = 14.5f; typeface = Design3D.bold
            setTextColor(ThemeManager.color(this@AdvancedUsageActivity, "text"))
        })
        texts.addView(TextView(this).apply {
            text = hint; textSize = 11.5f
            setTextColor(ThemeManager.color(this@AdvancedUsageActivity, "muted"))
            setLineSpacing(0f, 1.3f)
            setPadding(0, dp(4), dp(10), 0)
        })
        row.addView(texts)
        row.addView(switch)
        body.addView(row)
    }

    /** Tidy tappable row: colourful icon chip, title, current value, chevron. */
    private fun actionRow(body: LinearLayout, colourIndex: Int, icon: String, title: String,
                          value: String, last: Boolean = false, action: () -> Unit) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true; isFocusable = true
            background = Design3D.softBox(this@AdvancedUsageActivity, 18)
            elevation = dp(6).toFloat()
            setPadding(dp(14), dp(13), dp(14), dp(13))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                setMargins(0, 0, 0, if (last) 0 else dp(12))
            }
            setOnClickListener { action() }
        }
        row.addView(TextView(this).apply {
            text = icon; textSize = 18f; gravity = Gravity.CENTER
            background = Design3D.colourful(this@AdvancedUsageActivity, colourIndex, 14)
            elevation = dp(6).toFloat()
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(12) }
        })
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        texts.addView(TextView(this).apply {
            text = title; textSize = 14.5f; typeface = Design3D.bold
            setTextColor(ThemeManager.color(this@AdvancedUsageActivity, "text"))
        })
        texts.addView(TextView(this).apply {
            text = value; textSize = 12f
            setTextColor(ThemeManager.color(this@AdvancedUsageActivity, "muted"))
            setPadding(0, dp(3), 0, 0)
        })
        row.addView(texts)
        row.addView(TextView(this).apply {
            text = "‹"; textSize = 24f; typeface = Design3D.bold
            setTextColor(ThemeManager.color(this@AdvancedUsageActivity, "muted"))
            setPadding(dp(6), 0, dp(2), 0)
        })
        body.addView(row)
    }

    /** Report row that stays closed until tapped; its text is computed on first open. */
    private fun expandableRow(body: LinearLayout, colourIndex: Int, icon: String, title: String,
                              last: Boolean = false, provider: () -> String) {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                setMargins(0, 0, 0, if (last) 0 else dp(12))
            }
        }
        val detail = TextView(this).apply {
            textSize = 13f
            setTextColor(ThemeManager.color(this@AdvancedUsageActivity, "muted"))
            setLineSpacing(0f, 1.4f)
            background = Design3D.glass(this@AdvancedUsageActivity, 16)
            elevation = dp(4).toFloat()
            setPadding(dp(16), dp(14), dp(16), dp(14))
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(8), 0, 0) }
        }
        var loaded = false
        val chevron = TextView(this).apply {
            text = t("⌄ باز کن", "⌄ Open"); textSize = 11.5f; typeface = Design3D.bold
            setTextColor(Color.WHITE); gravity = Gravity.CENTER
            background = Design3D.colourful(this@AdvancedUsageActivity, colourIndex, 999)
            elevation = dp(5).toFloat()
            setPadding(dp(14), dp(8), dp(14), dp(8))
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true; isFocusable = true
            background = Design3D.softBox(this@AdvancedUsageActivity, 18)
            elevation = dp(6).toFloat()
            setPadding(dp(14), dp(13), dp(14), dp(13))
            setOnClickListener {
                val opening = detail.visibility != View.VISIBLE
                if (opening && !loaded) { detail.text = provider(); loaded = true }
                detail.visibility = if (opening) View.VISIBLE else View.GONE
                chevron.text = if (opening) t("⌃ ببند", "⌃ Close") else t("⌄ باز کن", "⌄ Open")
                if (opening) {
                    detail.alpha = 0f
                    detail.translationY = dp(12).toFloat()
                    detail.animate().alpha(1f).translationY(0f).setDuration(280).start()
                }
            }
        }
        row.addView(TextView(this).apply {
            text = icon; textSize = 18f; gravity = Gravity.CENTER
            background = Design3D.colourful(this@AdvancedUsageActivity, colourIndex, 14)
            elevation = dp(6).toFloat()
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(12) }
        })
        row.addView(TextView(this).apply {
            text = title; textSize = 14.5f; typeface = Design3D.bold
            setTextColor(ThemeManager.color(this@AdvancedUsageActivity, "text"))
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        row.addView(chevron)
        container.addView(row)
        container.addView(detail)
        body.addView(container)
    }

    private fun animateSections() {
        for (i in 0 until root.childCount) {
            val child = root.getChildAt(i)
            child.alpha = 0f
            child.translationY = dp(26).toFloat()
            child.animate().alpha(1f).translationY(0f)
                .setStartDelay((i * 70).toLong()).setDuration(360).start()
        }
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
