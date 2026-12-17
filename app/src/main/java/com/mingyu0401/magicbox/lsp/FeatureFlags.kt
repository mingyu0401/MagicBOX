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
    const val KEY_KEEP_USB_ON = "keep_adb_on"
    const val KEY_KEEP_WIRELESS = "keep_wireless_adb"
    const val KEY_KEEP_RECENT = "keep_recent_current_app"
    const val KEY_RETURN_TO_CURRENT = "return_to_current_app"
    const val KEY_DOUBLE_TAP_LOCK = "double_tap_status_bar_lock"
    const val KEY_USB_DEFAULT_MODE = "usb_default_mode"
    const val KEY_RESTART_LAUNCHER = "restart_launcher_request"
    const val KEY_RESTART_SYSTEMUI = "restart_systemui_request"

    @Volatile var keepUsbDebugging: Boolean = false
        private set
    @Volatile var keepUsbOn: Boolean = false
        private set
    @Volatile var keepWirelessDebugging: Boolean = false
        private set
    @Volatile var keepRecentCurrentApp: Boolean = false
        private set
    @Volatile var returnToCurrentApp: Boolean = false
        private set
    @Volatile var doubleTapStatusBarLock: Boolean = false
        private set
    @Volatile var usbDefaultMode: Int = 0
        private set

    /** Invoked when the USB keep flags change at runtime; may arrive on a binder thread. */
    @Volatile var usbFlagListener: (() -> Unit)? = null

    /** Invoked when the companion app requests a system component restart. */
    @Volatile var commandListener: ((String) -> Unit)? = null

    /** SharedPreferences keeps listeners weakly; hold the instance so it survives. */
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    fun install(module: XposedModule) {
        runCatching {
            val prefs = module.getRemotePreferences(GROUP)
            read(prefs)
            val onChange = SharedPreferences.OnSharedPreferenceChangeListener { changed, key ->
                read(changed)
                if (key == KEY_RESTART_LAUNCHER || key == KEY_RESTART_SYSTEMUI) {
                    commandListener?.invoke(key)
                }
            }
            listener = onChange
            prefs.registerOnSharedPreferenceChangeListener(onChange)
            Log.i(TAG, "flags loaded: usb=$keepUsbDebugging usbOn=$keepUsbOn wireless=$keepWirelessDebugging recent=$keepRecentCurrentApp returnToApp=$returnToCurrentApp doubleTap=$doubleTapStatusBarLock usbMode=$usbDefaultMode")
        }.onFailure { Log.w(TAG, "remote preferences unavailable, using defaults", it) }
    }

    private fun read(prefs: SharedPreferences) {
        val oldUsb = keepUsbDebugging
        val oldUsbOn = keepUsbOn
        keepUsbDebugging = prefs.getBoolean(KEY_KEEP_USB, false)
        keepUsbOn = prefs.getBoolean(KEY_KEEP_USB_ON, false)
        keepWirelessDebugging = prefs.getBoolean(KEY_KEEP_WIRELESS, false)
        keepRecentCurrentApp = prefs.getBoolean(KEY_KEEP_RECENT, false)
        returnToCurrentApp = prefs.getBoolean(KEY_RETURN_TO_CURRENT, false)
        doubleTapStatusBarLock = prefs.getBoolean(KEY_DOUBLE_TAP_LOCK, false)
        usbDefaultMode = prefs.getInt(KEY_USB_DEFAULT_MODE, 0)
        if (keepUsbDebugging != oldUsb || keepUsbOn != oldUsbOn) {
            usbFlagListener?.invoke()
        }
    }
}
