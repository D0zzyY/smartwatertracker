package com.smartwater.tracker

import android.app.Application
import com.jakewharton.threetenabp.AndroidThreeTen

class SmartWaterApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Initialize ThreeTenABP for modern date/time handling on older devices
        AndroidThreeTen.init(this)
    }
}
