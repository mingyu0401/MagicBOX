package com.mingyu0401.magicbox.lsp

import android.os.Handler
import android.os.Looper
import android.util.Log
import io.github.libxposed.api.XposedModule
import java.io.File

/**
 * Handles the companion app's "restart launcher / SystemUI" buttons inside system_server, where
 * force-stopping system components is allowed without asking the app for root.
 */
internal object RestartCommand {
    private const val TAG = "MagicBOX-Restart"
    private const val LAUNCHER_PACKAGE = "com.hihonor.android.launcher"
    private const val SYSTEMUI_PACKAGE = "com.android.systemui"

    private val handler = Handler(Looper.getMainLooper())

    fun install(module: XposedModule) {
        FeatureFlags.commandListener = { key ->
            handler.post {
                runCatching { restart(key) }
                    .onFailure {
                        Log.w(TAG, "restart failed", it)
                        runCatching { module.log(Log.ERROR, TAG, "restart failed: $key", it) }
                    }
            }
        }
    }

    private fun restart(key: String) {
        val pkg = when (key) {
            FeatureFlags.KEY_RESTART_LAUNCHER -> LAUNCHER_PACKAGE
            FeatureFlags.KEY_RESTART_SYSTEMUI -> SYSTEMUI_PACKAGE
            else -> return
        }
        if (pkg == SYSTEMUI_PACKAGE) {
            // Honor ignores force-stop for SystemUI; kill the process directly instead.
            val pid = findPidByCmdline(pkg)
            if (pid != null && pid != android.os.Process.myPid()) {
                android.os.Process.killProcess(pid)
                Log.i(TAG, "killed $pkg pid=$pid")
                return
            }
        }
        val service = Class.forName("android.app.ActivityManager")
            .getDeclaredMethod("getService")
            .apply { isAccessible = true }
            .invoke(null)
        val forceStop = Class.forName("android.app.IActivityManager")
            .getMethod("forceStopPackage", String::class.java, Int::class.javaPrimitiveType)
        forceStop.invoke(service, pkg, 0)
        Log.i(TAG, "force-stopped $pkg")
    }

    private fun findPidByCmdline(pkg: String): Int? {
        val dirs = runCatching { File("/proc").listFiles() }.getOrNull() ?: return null
        for (dir in dirs) {
            if (dir == null || !dir.name.all { it.isDigit() }) continue
            val cmd = runCatching { File(dir, "cmdline").readText().trim('\u0000') }.getOrNull()
            if (cmd == pkg) return dir.name.toIntOrNull()
        }
        return null
    }
}
