package com.hetkalariya.service

import android.app.Application
import com.hetkalariya.service.ads.AdManager
import com.hetkalariya.service.ads.NoOpAdManager
import com.hetkalariya.service.data.HistoryDatabase
import com.hetkalariya.service.data.SettingsManager
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class HetkalariyaApp : Application() {

    lateinit var historyDb: HistoryDatabase
        private set

    lateinit var settings: SettingsManager
        private set

    /**
     * Future AdMob integration point. Currently uses [NoOpAdManager]
     * so the application remains 100% ad-free with zero ad network SDKs.
     */
    lateinit var adManager: AdManager
        private set

    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(applicationContext)
        historyDb = HistoryDatabase(this)
        settings = SettingsManager(this)
        adManager = NoOpAdManager()
    }
}
