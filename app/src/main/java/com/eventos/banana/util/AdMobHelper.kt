package com.eventos.banana.util

import android.app.Activity
import android.content.Context
import com.eventos.banana.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.eventos.banana.core.logging.AppLogger

object AdMobHelper {
    private const val TAG = "AdMobHelper"
    private val AD_UNIT_ID = BuildConfig.ADMOB_REWARDED_ID

    private var rewardedAd: RewardedAd? = null
    private var isAdLoading = false

    /**
     * Acción pendiente de ver un rewarded ad.
     * Se pueden acumular varias (p. ej. doble clic en "ver más"), el ad se
     * muestra una vez cargado y cada acción se resuelve al dismiss/fail.
     */
    private class PendingAdAction(
        val activity: Activity,
        val onUserEarnedReward: () -> Unit,
        val onAdDismissed: () -> Unit,
        val onAdLoadFailed: (() -> Unit)?
    )

    private val pendingActions = mutableListOf<PendingAdAction>()

    fun initialize(context: Context) {
        MobileAds.initialize(context) {
            AppLogger.d("AdMob initialized")
            loadRewardedAd(context)
        }
    }

    fun loadRewardedAd(context: Context) {
        if (rewardedAd != null || isAdLoading) return

        isAdLoading = true
        val adRequest = AdRequest.Builder().build()
        RewardedAd.load(
            context,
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
            loadRewardedAd(activity)
        }
    }

    private fun showInternal(action: PendingAdAction) {
        showInternal(action.activity, action.onUserEarnedReward, action.onAdDismissed)
    }

    private fun showInternal(
        activity: Activity,
        onUserEarnedReward: () -> Unit,
        onAdDismissed: () -> Unit
    ) {
        val ad = rewardedAd ?: return
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdClicked() {
                AppLogger.d("Ad was clicked.")
            }

            override fun onAdDismissedFullScreenContent() {
                AppLogger.d("Ad dismissed fullscreen content.")
                rewardedAd = null
                onAdDismissed()
                loadRewardedAd(activity)
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                AppLogger.e("Ad failed to show fullscreen content.")
                rewardedAd = null
                onAdDismissed()
                loadRewardedAd(activity)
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
