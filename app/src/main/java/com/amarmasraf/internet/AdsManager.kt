package com.amarmasraf.internet

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.widget.FrameLayout
import android.widget.Toast
import com.adivery.sdk.Adivery
import com.adivery.sdk.AdiveryAdListener
import com.adivery.sdk.AdiveryBannerAdView
import com.adivery.sdk.AdiveryListener
import com.adivery.sdk.BannerSize
import ir.tapsell.plus.AdRequestCallback
import ir.tapsell.plus.AdShowListener
import ir.tapsell.plus.TapsellPlus
import ir.tapsell.plus.TapsellPlusBannerType
import ir.tapsell.plus.TapsellPlusInitListener
import ir.tapsell.plus.model.AdNetworkError
import ir.tapsell.plus.model.AdNetworks
import ir.tapsell.plus.model.TapsellPlusAdModel
import ir.tapsell.plus.model.TapsellPlusErrorModel
import java.lang.ref.WeakReference
import java.util.Calendar
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Standing ad rule (Ali): Adivery FIRST always —
 * Adivery banner + interstitial + app-open + rewarded;
 * Tapsell banner + interstitial + rewarded only as fallback.
 * No native / preview-video ads. Ads never block app functionality.
 * Rewarded only after an explicit user tap; reward only after a full watch.
 */
object AdsManager {
    private const val TAG = "AmarMasrafAds"

    // Adivery (first)
    private const val ADIVERY_BANNER = "0d1e991c-c67a-40ee-8ffa-ea1bddbdf425"
    private const val ADIVERY_INTERSTITIAL = "278a1ffe-0547-4e8f-9dea-0f15bc015b89"
    private const val ADIVERY_APP_OPEN = "48920df4-8e72-4542-b4ce-dba3f0a47406"
    private const val ADIVERY_REWARDED = "1df93e2b-e555-4800-bf2f-ba8347f4f081"

    // Tapsell (fallback only)
    private const val TAPSELL_BANNER = "6adb20c3fc418616211cb77c"
    private const val TAPSELL_INTERSTITIAL = "6adb20409252922579632a98"
    private const val TAPSELL_REWARDED = "6adb201bbe0ef33af833007d"

    @Volatile private var tapsellReady = false
    @Volatile private var adiveryPrepared = false
    @Volatile private var lastFullScreenShownAt = 0L
    @Volatile private var tapsellInterstitialResponseId: String? = null
    @Volatile private var tapsellInterstitialAt = 0L
    private var currentActivity: WeakReference<Activity>? = null
    private val handler = Handler(Looper.getMainLooper())
    @Volatile private var interstitialInFlight = false
    private var rewardedCallback: (() -> Unit)? = null
    private val initializing = AtomicBoolean(false)

    private const val FULL_SCREEN_COOLDOWN_MS = 3 * 60 * 1000L
    // App-open (Ali): show 10 seconds after a genuine return to the app.
    private const val APP_OPEN_DELAY_MS = 10 * 1000L
    // A real leave, not a rotation / permission-dialog flicker.
    private const val APP_OPEN_MIN_AWAY_MS = 3 * 1000L
    private const val APP_OPEN_COOLDOWN_MS = 30 * 60 * 1000L
    private const val INTERSTITIAL_DAILY_CAP = 6
    // Interstitial (Ali): only after several tab switches, not on every tap.
    private const val TAB_SWITCHES_PER_INTERSTITIAL = 4
    @Volatile private var tabSwitchCount = 0
    private var pendingAppOpen: Runnable? = null
    // True when MainActivity pauses for an internal screen or a full-screen
    // ad, so returning from those is not mistaken for returning to the app.
    @Volatile private var internalPause = false

    fun initialize(context: Context) {
        val app = context.applicationContext as android.app.Application
        if (!initializing.compareAndSet(false, true)) return
        try {
            Adivery.setLoggingEnabled(false)
            Adivery.configure(app, BuildConfig.ADIVERY_APP_KEY)
        } catch (e: Exception) {
            Log.w(TAG, "Adivery initialization failed", e)
        }
        try {
            TapsellPlus.initialize(app, BuildConfig.TAPSELL_APP_KEY, object : TapsellPlusInitListener {
                override fun onInitializeSuccess(adNetworks: AdNetworks) {
                    tapsellReady = true
                    Log.d(TAG, "Tapsell initialized: ${adNetworks.name}")
                }
                override fun onInitializeFailed(adNetworks: AdNetworks, error: AdNetworkError) {
                    tapsellReady = false
                    Log.w(TAG, "Tapsell initialization failed: ${error.errorMessage}")
                }
            })
        } catch (e: Exception) {
            tapsellReady = false
            Log.w(TAG, "Tapsell initialization call failed", e)
        }
    }

    /** True while a rewarded-ad reward (banner hidden) is active. */
    fun isAdFree(context: Context): Boolean =
        System.currentTimeMillis() < context.getSharedPreferences("ad_settings", Context.MODE_PRIVATE)
            .getLong("ad_free_until", 0L)

    fun grantAdFree(context: Context, minutes: Long = 30) {
        context.getSharedPreferences("ad_settings", Context.MODE_PRIVATE).edit()
            .putLong("ad_free_until", System.currentTimeMillis() + minutes * 60_000L).apply()
    }

    // ---------- Banner: Adivery first, Tapsell fallback ----------
    fun attachPersistentBanner(activity: Activity, container: FrameLayout) {
        container.removeAllViews()
        if (isAdFree(activity)) {
            container.visibility = View.GONE
            return
        }
        container.minimumHeight = (50 * activity.resources.displayMetrics.density).toInt()
        container.visibility = View.VISIBLE
        showAdiveryBanner(activity, container)
    }

    private fun showAdiveryBanner(activity: Activity, container: FrameLayout) {
        if (activity.isFinishing || activity.isDestroyed) return
        if (BuildConfig.ADIVERY_APP_KEY.isBlank()) {
            requestTapsellBanner(activity, container)
            return
        }
        try {
            val banner = AdiveryBannerAdView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT
                )
                setPlacementId(ADIVERY_BANNER)
                setBannerSize(BannerSize.BANNER)
                setBannerAdListener(object : AdiveryAdListener() {
                    override fun onAdLoaded() { Log.d(TAG, "Adivery banner loaded") }
                    override fun onAdShown() = Unit
                    override fun onAdClicked() = Unit
                    override fun onError(reason: String) {
                        Log.w(TAG, "Adivery banner failed: $reason; Tapsell fallback")
                        if (!activity.isFinishing && !activity.isDestroyed) requestTapsellBanner(activity, container)
                    }
                })
            }
            container.removeAllViews()
            container.addView(banner)
            banner.post { if (!activity.isFinishing && !activity.isDestroyed) banner.loadAd() }
        } catch (e: Exception) {
            Log.w(TAG, "Adivery banner setup failed; Tapsell fallback", e)
            requestTapsellBanner(activity, container)
        }
    }

    private fun requestTapsellBanner(activity: Activity, container: FrameLayout, attempt: Int = 0) {
        if (activity.isFinishing || activity.isDestroyed || isAdFree(activity)) return
        if (!tapsellReady) {
            // Tapsell may still be initializing when the Adivery banner fails;
            // retry a few times instead of leaving an empty banner slot forever.
            if (attempt < 5) {
                handler.postDelayed({ requestTapsellBanner(activity, container, attempt + 1) }, 3000L)
            } else if (container.childCount == 0) {
                container.visibility = View.GONE
            }
            return
        }
        try {
            TapsellPlus.requestStandardBannerAd(
                activity, TAPSELL_BANNER, TapsellPlusBannerType.BANNER_320x50,
                object : AdRequestCallback() {
                    override fun response(model: TapsellPlusAdModel) {
                        if (activity.isFinishing || activity.isDestroyed) return
                        try {
                            container.removeAllViews()
                            TapsellPlus.showStandardBannerAd(
                                activity, model.responseId, container,
                                object : AdShowListener() {
                                    override fun onOpened(model: TapsellPlusAdModel) = Unit
                                    override fun onError(error: TapsellPlusErrorModel) {
                                        Log.w(TAG, "Tapsell fallback banner display failed")
                                        if (container.childCount == 0) container.visibility = View.GONE
                                    }
                                }
                            )
                        } catch (e: Exception) {
                            Log.w(TAG, "Tapsell fallback banner display threw", e)
                        }
                    }
                    override fun error(message: String) {
                        Log.w(TAG, "Tapsell fallback banner request failed: $message")
                        if (container.childCount == 0) container.visibility = View.GONE
                    }
                }
            )
        } catch (e: Exception) {
            Log.w(TAG, "Tapsell fallback banner request threw", e)
        }
    }

    /** Native ads are not in the standing ad set: keep the slot hidden. */
    fun attachNativeAd(activity: Activity, container: FrameLayout) {
        container.removeAllViews()
        container.visibility = View.GONE
    }

    // ---------- Preload ----------
    fun prepareAdivery(activity: Activity) {
        if (activity.isFinishing || activity.isDestroyed) return
        currentActivity = WeakReference(activity)
        try {
            Adivery.prepareInterstitialAd(activity, ADIVERY_INTERSTITIAL)
            Adivery.prepareRewardedAd(activity, ADIVERY_REWARDED)
            Adivery.prepareAppOpenAd(activity, ADIVERY_APP_OPEN)
            if (!adiveryPrepared) {
                Adivery.addPlacementListener(ADIVERY_REWARDED, object : AdiveryListener() {
                    override fun onRewardedAdClosed(placementId: String, isRewarded: Boolean) {
                        if (placementId == ADIVERY_REWARDED && isRewarded) rewardedCallback?.invoke()
                        rewardedCallback = null
                        val current = currentActivity?.get()
                        if (current != null && !current.isFinishing && !current.isDestroyed) {
                            try { Adivery.prepareRewardedAd(current, ADIVERY_REWARDED) } catch (_: Exception) {}
                        }
                    }
                    override fun log(placementId: String, message: String) {
                        Log.d(TAG, "$placementId: $message")
                    }
                })
                adiveryPrepared = true
            }
        } catch (e: Exception) {
            Log.w(TAG, "Adivery preload failed", e)
        }
    }

    fun preloadTapsellInterstitial(activity: Activity) {
        if (!tapsellReady || activity.isFinishing || activity.isDestroyed) return
        if (!tapsellInterstitialResponseId.isNullOrBlank()) return
        try {
            TapsellPlus.requestInterstitialAd(activity, TAPSELL_INTERSTITIAL, object : AdRequestCallback() {
                override fun response(model: TapsellPlusAdModel) {
                    tapsellInterstitialResponseId = model.responseId
                    tapsellInterstitialAt = System.currentTimeMillis()
                }
                override fun error(message: String) {
                    Log.w(TAG, "Tapsell interstitial preload failed: $message")
                    tapsellInterstitialResponseId = null
                }
            })
        } catch (e: Exception) {
            Log.w(TAG, "Tapsell interstitial preload threw", e)
        }
    }

    // ---------- Interstitial: Adivery first, Tapsell fallback, natural breaks only ----------
    fun maybeShowInterstitial(activity: Activity, internalNavigation: Boolean = false, continueNavigation: () -> Unit) {
        if (internalNavigation) internalPause = true
        continueNavigation()
        if (activity.isFinishing || activity.isDestroyed || interstitialInFlight) return
        if (isAdFree(activity)) return
        // Count tab switches; only every 4th switch may show an interstitial.
        tabSwitchCount++
        if (tabSwitchCount < TAB_SWITCHES_PER_INTERSTITIAL) {
            prepareAdivery(activity)
            preloadTapsellInterstitial(activity)
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastFullScreenShownAt < FULL_SCREEN_COOLDOWN_MS) return
        val prefs = activity.getSharedPreferences("ad_settings", Context.MODE_PRIVATE)
        val cal = Calendar.getInstance()
        val today = cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
        val shownToday = if (prefs.getInt("interstitial_day", -1) == today) prefs.getInt("interstitial_count", 0) else 0
        if (shownToday >= INTERSTITIAL_DAILY_CAP) return

        fun recordShown() {
            internalPause = true
            tabSwitchCount = 0
            lastFullScreenShownAt = System.currentTimeMillis()
            prefs.edit().putInt("interstitial_day", today)
                .putInt("interstitial_count", shownToday + 1).apply()
        }

        // 1) Adivery first
        try {
            if (Adivery.isLoaded(ADIVERY_INTERSTITIAL)) {
                interstitialInFlight = true
                Adivery.showAd(ADIVERY_INTERSTITIAL)
                recordShown()
                interstitialInFlight = false
                prepareAdivery(activity)
                return
            }
        } catch (e: Exception) {
            interstitialInFlight = false
            Log.w(TAG, "Adivery interstitial failed; Tapsell fallback", e)
        }
        prepareAdivery(activity)

        // 2) Tapsell fallback (preloaded ads expire; never show a stale one)
        if (System.currentTimeMillis() - tapsellInterstitialAt > 30 * 60 * 1000L) {
            tapsellInterstitialResponseId = null
        }
        val responseId = tapsellInterstitialResponseId
        if (tapsellReady && !responseId.isNullOrBlank()) {
            tapsellInterstitialResponseId = null
            interstitialInFlight = true
            try {
                internalPause = true
                TapsellPlus.showInterstitialAd(activity, responseId, object : AdShowListener() {
                    override fun onOpened(model: TapsellPlusAdModel) {
                        recordShown()
                        interstitialInFlight = false
                    }
                    override fun onClosed(model: TapsellPlusAdModel) {
                        interstitialInFlight = false
                        preloadTapsellInterstitial(activity)
                    }
                    override fun onError(error: TapsellPlusErrorModel) {
                        interstitialInFlight = false
                        preloadTapsellInterstitial(activity)
                    }
                })
                return
            } catch (e: Exception) {
                interstitialInFlight = false
                Log.w(TAG, "Tapsell interstitial show threw", e)
            }
        }
        preloadTapsellInterstitial(activity)
    }

    // ---------- Rewarded: Adivery first, Tapsell fallback, explicit tap only ----------
    fun showRewardedAfterUserAction(activity: Activity, onReward: () -> Unit) {
        if (activity.isFinishing || activity.isDestroyed) return
        prepareAdivery(activity)
        try {
            if (Adivery.isLoaded(ADIVERY_REWARDED)) {
                rewardedCallback = onReward
                internalPause = true
                Adivery.showAd(ADIVERY_REWARDED)
                return
            }
        } catch (e: Exception) {
            rewardedCallback = null
            Log.w(TAG, "Adivery rewarded failed; Tapsell fallback", e)
        }
        // Tapsell fallback
        if (!tapsellReady) {
            Toast.makeText(activity, "تبلیغ جایزه‌ای فعلاً آماده نیست، کمی بعد دوباره تلاش کن", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            TapsellPlus.requestRewardedVideoAd(activity, TAPSELL_REWARDED, object : AdRequestCallback() {
                override fun response(model: TapsellPlusAdModel) {
                    if (activity.isFinishing || activity.isDestroyed) return
                    try {
                        var earned = false
                        internalPause = true
                        TapsellPlus.showRewardedVideoAd(activity, model.responseId, object : AdShowListener() {
                            override fun onOpened(model: TapsellPlusAdModel) = Unit
                            override fun onClosed(model: TapsellPlusAdModel) {
                                if (earned && !activity.isFinishing && !activity.isDestroyed) onReward()
                            }
                            override fun onRewarded(model: TapsellPlusAdModel) { earned = true }
                            override fun onError(error: TapsellPlusErrorModel) {
                                Log.w(TAG, "Tapsell rewarded show failed")
                                Toast.makeText(activity, "تبلیغ جایزه‌ای فعلاً آماده نیست، کمی بعد دوباره تلاش کن", Toast.LENGTH_SHORT).show()
                            }
                        })
                    } catch (e: Exception) {
                        Log.w(TAG, "Tapsell rewarded show threw", e)
                    }
                }
                override fun error(message: String) {
                    Log.w(TAG, "Tapsell rewarded request failed: $message")
                    Toast.makeText(activity, "تبلیغ جایزه‌ای فعلاً آماده نیست، کمی بعد دوباره تلاش کن", Toast.LENGTH_SHORT).show()
                }
            })
        } catch (e: Exception) {
            Log.w(TAG, "Tapsell rewarded request threw", e)
        }
    }

    // ---------- App-open: Adivery, genuine return only, 10s after returning ----------
    fun onMainResume(activity: Activity) {
        prepareAdivery(activity)
        preloadTapsellInterstitial(activity)
        val prefs = activity.getSharedPreferences("ad_settings", Context.MODE_PRIVATE)
        val lastPause = prefs.getLong("last_main_pause", 0L)
        val now = System.currentTimeMillis()
        prefs.edit().remove("last_main_pause").apply()
        if (lastPause <= 0L) return // first launch: never an app-open ad
        if (now - lastPause < APP_OPEN_MIN_AWAY_MS) return
        if (now - prefs.getLong("last_app_open_shown", 0L) < APP_OPEN_COOLDOWN_MS) return
        if (isAdFree(activity)) return
        // Show exactly 10 seconds after the return, if still in the app then.
        cancelPendingAppOpen()
        val task = object : Runnable {
            var retries = 0
            override fun run() {
                if (pendingAppOpen !== this) return
                if (activity.isFinishing || activity.isDestroyed || isAdFree(activity)) {
                    pendingAppOpen = null
                    return
                }
                val fireNow = System.currentTimeMillis()
                if (fireNow - prefs.getLong("last_app_open_shown", 0L) < APP_OPEN_COOLDOWN_MS) {
                    pendingAppOpen = null
                    return
                }
                try {
                    if (Adivery.isLoaded(ADIVERY_APP_OPEN)) {
                        pendingAppOpen = null
                        internalPause = true
                        Adivery.showAppOpenAd(activity, ADIVERY_APP_OPEN)
                        prefs.edit().putLong("last_app_open_shown", fireNow).apply()
                        lastFullScreenShownAt = fireNow
                        prepareAdivery(activity)
                        return
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Adivery app-open failed", e)
                }
                // Not loaded yet at the 10s mark: give it a few short retries.
                if (retries < 3) {
                    retries++
                    prepareAdivery(activity)
                    handler.postDelayed(this, 2000L)
                } else {
                    pendingAppOpen = null
                    Log.w(TAG, "Adivery app-open not loaded after return delay")
                }
            }
        }
        pendingAppOpen = task
        handler.postDelayed(task, APP_OPEN_DELAY_MS)
    }

    private fun cancelPendingAppOpen() {
        pendingAppOpen?.let { handler.removeCallbacks(it) }
        pendingAppOpen = null
    }

    fun onMainPause(context: Context) {
        // Leaving again before the 10s mark cancels the pending app-open ad.
        cancelPendingAppOpen()
        if (internalPause) {
            // Internal screen / full-screen ad: not a leave from the app.
            internalPause = false
            return
        }
        context.getSharedPreferences("ad_settings", Context.MODE_PRIVATE)
            .edit().putLong("last_main_pause", System.currentTimeMillis()).apply()
    }
}
