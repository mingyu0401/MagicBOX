package com.mingyu0401.magicbox.lsp

import android.util.Log
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface

/** Modern API 102 entry for MagicBOX. */
class MagicBoxModule : XposedModule() {
    override fun onModuleLoaded(param: XposedModuleInterface.ModuleLoadedParam) {
        Log.i(TAG, "attached: ${param.processName} system=${param.isSystemServer} api=$apiVersion")
    }

    override fun onSystemServerStarting(param: XposedModuleInterface.SystemServerStartingParam) {
        FeatureFlags.install(this)
        runCatching { AdbKeepHook.install(this, param.classLoader) }
            .onFailure { Log.e(TAG, "usb debugging hooks failed", it) }
        runCatching { AdbWirelessHook.install(this, param.classLoader) }
            .onFailure { Log.e(TAG, "wireless debugging hooks failed", it) }
        runCatching { RecentKeepHook.install(this, param.classLoader) }
            .onFailure { Log.e(TAG, "recents hooks failed", it) }
    }

    override fun onPackageReady(param: XposedModuleInterface.PackageReadyParam) {
        if (param.packageName != SYSTEMUI_PACKAGE) return
        FeatureFlags.install(this)
        runCatching { StatusBarDoubleTapLockHook.install(this, param.classLoader) }
            .onFailure { Log.e(TAG, "status bar hooks failed", it) }
    }

    private companion object {
        const val TAG = "MagicBOX"
        const val SYSTEMUI_PACKAGE = "com.android.systemui"
    }
}
