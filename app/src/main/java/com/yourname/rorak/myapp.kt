package com.yourname.rorak

import android.app.Application
import com.yourname.rorak.utils.DebugConfig

class MyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        DebugConfig.init(this)   // Correct initialization
    }
}
