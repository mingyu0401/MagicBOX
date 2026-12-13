package com.mingyu0401.magicbox

import android.app.Application
import com.mingyu0401.magicbox.data.ModulePrefs

class MagicBoxApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        ModulePrefs.initialize(this)
    }
}
