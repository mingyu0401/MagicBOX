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
        runCatching { AdbKeepHook.install(this, param.classLoader) }
            .onFailure { Log.e(TAG, "system_server hooks failed", it) }
    }

    private companion object {
        const val TAG = "MagicBOX"
    }
}
