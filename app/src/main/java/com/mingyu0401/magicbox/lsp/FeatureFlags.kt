package com.mingyu0401.magicbox.lsp

import android.content.SharedPreferences
import android.util.Log
import io.github.libxposed.api.XposedModule

/**
 * Cached feature switches.
 *
 * Every hook callback only reads a volatile boolean, so a disabled feature costs one field read
 * and nothing else. The real values live in the framework's remote preferences and are mirrored
 * into these fields by a single change listener.
 */
internal object FeatureFlags {
    private const val TAG = "MagicBOX-Flags"
    const val GROUP = "magicbox"
    const val KEY_KEEP_USB = "keep_adb_after_reboot"
    const val KEY_KEEP_WIRELESS = "keep_wireless_adb"
    const val KEY_KEEP_RECENT = "keep_recent_current_app"
    const val KEY_DOUBLE_TAP_LOCK = "double_tap_status_bar_lock"

    @Volatile var keepUsbDebugging: Boolean = true
        private set
    @Volatile var keepWirelessDebugging: Boolean = true
        private set
    @Volatile var keepRecentCurrentApp: Boolean = true
        private set
    @Volatile var doubleTapStatusBarLock: Boolean = true
        private set

    /** SharedPreferences keeps listeners weakly; hold the instance so it survives. */
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    fun install(module: XposedModule) {
        runCatching {
            val prefs = module.getRemotePreferences(GROUP)
            read(prefs)
            val onChange = SharedPreferences.OnSharedPreferenceChangeListener { changed, _ ->
                read(changed)
            }
            listener = onChange
            prefs.registerOnSharedPreferenceChangeListener(onChange)
            Log.i(TAG, "flags loaded: usb=$keepUsbDebugging wireless=$keepWirelessDebugging recent=$keepRecentCurrentApp doubleTap=$doubleTapStatusBarLock")
        }.onFailure { Log.w(TAG, "remote preferences unavailable, using defaults", it) }
    }

    private fun read(prefs: SharedPreferences) {
        keepUsbDebugging = prefs.getBoolean(KEY_KEEP_USB, true)
        keepWirelessDebugging = prefs.getBoolean(KEY_KEEP_WIRELESS, true)
        keepRecentCurrentApp = prefs.getBoolean(KEY_KEEP_RECENT, true)
        doubleTapStatusBarLock = prefs.getBoolean(KEY_DOUBLE_TAP_LOCK, true)
    }
}
