package com.hetkalariya.service.ads

import android.app.Activity
import android.content.Context

/**
 * Central configuration flag for future monetization.
 * Kept strictly false during the ad-free release.
 */
object AdConfig {
    const val ADS_ENABLED: Boolean = false
    const val BANNER_ENABLED: Boolean = false
    const val INTERSTITIAL_ENABLED: Boolean = false
    const val REWARDED_ENABLED: Boolean = false
}

/**
 * Clean interface allowing Google AdMob (or any other ad provider)
 * to be plugged in later without touching UI or business logic.
 */
interface AdManager {
    val isAdsEnabled: Boolean
    fun initialize(context: Context)
    fun preloadInterstitial(context: Context)
    fun showInterstitialIfEligible(activity: Activity, onDismissed: () -> Unit)
    fun canShowBanner(): Boolean
}

/**
 * Default ad-free implementation. Performs zero network requests
 * and never delays or interrupts user workflows.
 */
class NoOpAdManager : AdManager {
    override val isAdsEnabled: Boolean = false

    override fun initialize(context: Context) = Unit

    override fun preloadInterstitial(context: Context) = Unit

    override fun showInterstitialIfEligible(activity: Activity, onDismissed: () -> Unit) {
        onDismissed()
    }

    override fun canShowBanner(): Boolean = false
}
