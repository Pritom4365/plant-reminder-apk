package com.example.util

import android.app.Activity
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

object AdManager {
    // AdMob production unit IDs
    private const val ADMOB_REWARDED_UNIT_ID = "ca-app-pub-5202238150271718/6636674034"
    private const val ADMOB_INTERSTITIAL_UNIT_ID = "ca-app-pub-5202238150271718/1952037573"

    // AdMob standard test unit IDs (used as a fallback when the production account is pending approval)
    private const val TEST_REWARDED_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"
    private const val TEST_INTERSTITIAL_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"

    fun showRewardedAd(activity: Activity, onRewarded: () -> Unit, onFailed: () -> Unit) {
        showAdMobRewardedAd(activity, ADMOB_REWARDED_UNIT_ID, isFallback = false, onRewarded, onFailed)
    }

    private fun showAdMobRewardedAd(
        activity: Activity,
        adUnitId: String,
        isFallback: Boolean,
        onRewarded: () -> Unit,
        onFailed: () -> Unit
    ) {
        val adRequest = AdRequest.Builder().build()
        RewardedAd.load(activity, adUnitId, adRequest, object : RewardedAdLoadCallback() {
            override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                Log.e("AdManager", "Rewarded Ad failed to load (unit: $adUnitId): ${loadAdError.message}")
                if (!isFallback) {
                    Log.i("AdManager", "Attempting fallback to AdMob Test Rewarded Ad...")
                    showAdMobRewardedAd(activity, TEST_REWARDED_UNIT_ID, isFallback = true, onRewarded, onFailed)
                } else {
                    onFailed()
                }
            }

            override fun onAdLoaded(rewardedAd: RewardedAd) {
                var userEarnedReward = false
                rewardedAd.fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdDismissedFullScreenContent() {
                        if (userEarnedReward) {
                            onRewarded()
                        } else {
                            onFailed()
                        }
                    }

                    override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                        Log.e("AdManager", "Rewarded Ad failed to show: ${adError.message}")
                        if (!isFallback) {
                            Log.i("AdManager", "Attempting fallback to AdMob Test Rewarded Ad after show failure...")
                            showAdMobRewardedAd(activity, TEST_REWARDED_UNIT_ID, isFallback = true, onRewarded, onFailed)
                        } else {
                            onFailed()
                        }
                    }
                }
                
                rewardedAd.show(activity) { rewardItem ->
                    userEarnedReward = true
                }
            }
        })
    }

    fun showInterstitialAd(activity: Activity, onAdDismissed: () -> Unit) {
        showAdMobInterstitialAd(activity, ADMOB_INTERSTITIAL_UNIT_ID, isFallback = false, onAdDismissed)
    }

    private fun showAdMobInterstitialAd(
        activity: Activity,
        adUnitId: String,
        isFallback: Boolean,
        onAdDismissed: () -> Unit
    ) {
        val adRequest = AdRequest.Builder().build()
        InterstitialAd.load(activity, adUnitId, adRequest, object : InterstitialAdLoadCallback() {
            override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                Log.e("AdManager", "Interstitial Ad failed to load (unit: $adUnitId): ${loadAdError.message}")
                if (!isFallback) {
                    Log.i("AdManager", "Attempting fallback to AdMob Test Interstitial Ad...")
                    showAdMobInterstitialAd(activity, TEST_INTERSTITIAL_UNIT_ID, isFallback = true, onAdDismissed)
                } else {
                    onAdDismissed()
                }
            }

            override fun onAdLoaded(interstitialAd: InterstitialAd) {
                interstitialAd.fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdDismissedFullScreenContent() {
                        onAdDismissed()
                    }

                    override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                        Log.e("AdManager", "Interstitial Ad failed to show: ${adError.message}")
                        if (!isFallback) {
                            Log.i("AdManager", "Attempting fallback to AdMob Test Interstitial Ad after show failure...")
                            showAdMobInterstitialAd(activity, TEST_INTERSTITIAL_UNIT_ID, isFallback = true, onAdDismissed)
                        } else {
                            onAdDismissed()
                        }
                    }
                }
                interstitialAd.show(activity)
            }
        })
    }
}
