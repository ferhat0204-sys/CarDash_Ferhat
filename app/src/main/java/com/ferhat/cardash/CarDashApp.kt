package com.ferhat.cardash

import android.app.Application
import org.osmdroid.config.Configuration
import java.io.File
import java.net.CookieHandler
import java.net.CookieManager
import java.net.CookiePolicy

class CarDashApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // AIS / RadyoTVOnline HLS yayinlarinda oturum cerezlerini (ListenerInfo) korumak icin
        if (CookieHandler.getDefault() == null) {
            CookieHandler.setDefault(CookieManager(null, CookiePolicy.ACCEPT_ALL))
        }

        // OpenStreetMap tile sunucularinin istekleri kabul etmesi icin User-Agent zorunludur
        Configuration.getInstance().apply {
            userAgentValue = "$packageName/0.2 (Android CarDash)"
            osmdroidBasePath = File(cacheDir, "osmdroid")
            osmdroidTileCache = File(cacheDir, "osmdroid/tiles")
        }
    }
}
