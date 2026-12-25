package com.eventos.banana.util

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.eventos.banana.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.eventos.banana.core.logging.AppLogger
import java.lang.ref.WeakReference

object AdMobHelper {
    private const val TAG = "AdMobHelper"
    private val AD_UNIT_ID = BuildConfig.ADMOB_REWARDED_ID
    private val mainHandler = Handler(Looper.getMainLooper())

    private var rewardedAd: RewardedAd? = null
    private var isAdLoading = false

    /**
     * Acción pendiente de ver un rewarded ad.
     * Se pueden acumular varias (p. ej. doble clic en "ver más"), el ad se
     * muestra una vez cargado y cada acción se resuelve al dismiss/fail.
     * La Activity se guarda en WeakReference para evitar fugas de memoria.
     */
    private class PendingAdAction(
        activity: Activity,
        val onUserEarnedReward: () -> Unit,
        val onAdDismissed: () -> Unit,
        val onAdLoadFailed: (() -> Unit)?
    ) {
        private val activityRef = WeakReference(activity)
        val activity: Activity? get() = activityRef.get()
    }

    private val pendingActions = mutableListOf<PendingAdAction>()

    fun initialize(context: Context) {
        val appContext = context.applicationContext
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { initialize(appContext) }
            return
        }
        MobileAds.initialize(appContext) {
            AppLogger.d("AdMob initialized")
            loadRewardedAd(appContext)
        }
    }

    fun loadRewardedAd(context: Context) {
        val appContext = context.applicationContext
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { loadRewardedAd(appContext) }
            return
        }
        if (rewardedAd != null || isAdLoading) return

        isAdLoading = true
        val adRequest = AdRequest.Builder().build()
        RewardedAd.load(
            appContext,
            AD_UNIT_ID, // Use constant
            adRequest,
            object : RewardedAdLoadCallback() {
                override fun onAdFailedToLoad(adError: LoadAdError) {
                    AppLogger.d("onAdFailedToLoad: %s", adError.message)
                    rewardedAd = null
                    isAdLoading = false
                    // Notificar a las acciones pendientes que el anuncio no cargó.
                    val failed = pendingActions.toList()
                    pendingActions.clear()
                    for (action in failed) {
                        val onFail = action.onAdLoadFailed
                        if (onFail != null) {
                            onFail()
                        } else {
                            action.onAdDismissed()
                        }
                    }
                }

                override fun onAdLoaded(ad: RewardedAd) {
                    AppLogger.d("Ad was loaded.")
                    rewardedAd = ad
                    isAdLoading = false

                    val action = pendingActions.firstOrNull()
                    if (action != null) {
                        pendingActions.remove(action)
                        showInternal(action)
                    }
                }
            }
        )
    }

    fun showRewardedAd(
        activity: Activity,
        onUserEarnedReward: () -> Unit,
        onAdDismissed: () -> Unit
    ) {
        showRewardedAd(activity, onUserEarnedReward, onAdDismissed, null)
    }

    fun showRewardedAd(
        activity: Activity,
        onUserEarnedReward: () -> Unit,
        onAdDismissed: () -> Unit,
        onAdLoadFailed: (() -> Unit)?
    ) {
        if (rewardedAd != null) {
            showInternal(activity, onUserEarnedReward, onAdDismissed)
        } else {
            pendingActions.add(PendingAdAction(activity, onUserEarnedReward, onAdDismissed, onAdLoadFailed))
            loadRewardedAd(activity.applicationContext)
        }
    }

    private fun showInternal(action: PendingAdAction) {
        val activity = action.activity
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            AppLogger.w(TAG, "Skipping ad show: activity is no longer available")
            action.onAdDismissed()
            return
        }
        showInternal(activity, action.onUserEarnedReward, action.onAdDismissed)
    }

    private fun showInternal(
        activity: Activity,
        onUserEarnedReward: () -> Unit,
        onAdDismissed: () -> Unit
    ) {
        if (activity.isFinishing || activity.isDestroyed) {
            AppLogger.w(TAG, "Skipping ad show: activity is finishing or destroyed")
            onAdDismissed()
            return
        }
        val ad = rewardedAd ?: return
        val appContext = activity.applicationContext
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdClicked() {
                AppLogger.d("Ad was clicked.")
            }

            override fun onAdDismissedFullScreenContent() {
                AppLogger.d("Ad dismissed fullscreen content.")
                rewardedAd = null
                onAdDismissed()
                loadRewardedAd(appContext)
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                AppLogger.e("Ad failed to show fullscreen content.")
                rewardedAd = null
                onAdDismissed()
                loadRewardedAd(appContext)
            }

            override fun onAdImpression() {
                AppLogger.d("Ad recorded an impression.")
            }

            override fun onAdShowedFullScreenContent() {
                AppLogger.d("Ad showed fullscreen content.")
            }
        }
        ad.show(activity) { rewardItem ->
            AppLogger.d("User earned the reward: %s %s", rewardItem.amount, rewardItem.type)
            onUserEarnedReward()
        }
    }
}
