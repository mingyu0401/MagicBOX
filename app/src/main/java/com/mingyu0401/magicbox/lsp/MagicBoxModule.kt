package com.mingyu0401.magicbox.lsp

import android.util.Log
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface

/** Modern API 102 entry for MagicBOX. */
class MagicBoxModule : XposedModule() {
    override fun onModuleLoaded(param: XposedModuleInterface.ModuleLoadedParam) {
        Log.i(TAG, "attached: ${param.processName} system=${param.isSystemServer} api=$apiVersion")
        log(Log.INFO, TAG, "attached ${param.processName}")
    }

    override fun onSystemServerStarting(param: XposedModuleInterface.SystemServerStartingParam) {
        FeatureFlags.install(this)
        runCatching { RestartCommand.install(this) }
            .onFailure { Log.w(TAG, "restart command unavailable", it) }
        runCatching { AdbKeepHook.install(this, param.classLoader) }
            .onFailure {
                Log.e(TAG, "usb debugging hooks failed", it)
                log(Log.ERROR, TAG, "usb debugging hooks failed", it)
            }
        runCatching { AdbWirelessHook.install(this, param.classLoader) }
            .onFailure {
                Log.e(TAG, "wireless debugging hooks failed", it)
                log(Log.ERROR, TAG, "wireless debugging hooks failed", it)
            }
        runCatching { RecentKeepHook.install(this, param.classLoader) }
            .onFailure {
                Log.e(TAG, "recents hooks failed", it)
                log(Log.ERROR, TAG, "recents hooks failed", it)
            }
        runCatching { UsbDefaultModeHook.install(this, param.classLoader) }
            .onFailure {
                Log.e(TAG, "usb mode hooks failed", it)
                log(Log.ERROR, TAG, "usb mode hooks failed", it)
            }
        log(Log.INFO, TAG, "system_server hooks installed")
    }

    override fun onPackageReady(param: XposedModuleInterface.PackageReadyParam) {
        when (param.packageName) {
            SYSTEMUI_PACKAGE -> {
                FeatureFlags.install(this)
                runCatching { StatusBarDoubleTapLockHook.install(this, param.classLoader) }
                    .onFailure { Log.e(TAG, "status bar hooks failed", it) }
            }
            LAUNCHER_PACKAGE -> {
                FeatureFlags.install(this)
                runCatching { LauncherRecentsHook.install(this, param.classLoader) }
                    .onFailure {
                        Log.e(TAG, "launcher recents hooks failed", it)
                        log(Log.ERROR, TAG, "launcher recents hooks failed", it)
                    }
            }
        }
    }

    private companion object {
        const val TAG = "MagicBOX"
        const val SYSTEMUI_PACKAGE = "com.android.systemui"
        const val LAUNCHER_PACKAGE = "com.hihonor.android.launcher"
    }
}
