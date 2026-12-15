package com.mingyu0401.magicbox.lsp

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule
import java.lang.reflect.Field

/**
 * Keeps the USB debugging switch across reboots.
 *
 * The pre-reboot value is captured on ACTION_SHUTDOWN (and on later user toggles), then re-applied
 * once system_server reports AdbService.systemReady(). The feature only acts while it is enabled in
 * the companion app; the app publishes that flag through the framework's remote preferences.
 */
internal object AdbKeepHook {
    private const val TAG = "MagicBOX-Adb"
    private const val STATE_PREFS = "magicbox_system"
    private const val STATE_KEY = "adb_last_enabled"
    private const val ADB_ENABLED = "adb_enabled"
    private const val ALLOW_CHARGING_ADB = "allow_charging_adb"

    private val mainHandler = Handler(Looper.getMainLooper())

    /** AdbService's own boot write must not be mistaken for a user toggle. */
    @Volatile private var allowRecordAt = Long.MAX_VALUE

    /** One cancellable re-apply after boot; cancelled when the feature is switched off. */
    private var reapply: Runnable? = null

    fun install(module: XposedModule, classLoader: ClassLoader) {
        val adbService = Class.forName("com.android.server.adb.AdbService", false, classLoader)
        val systemReady = adbService.getDeclaredMethod("systemReady")
        module.hook(systemReady).intercept(XposedInterface.Hooker { chain ->
            val result = chain.proceed()
            runCatching { onSystemReady(chain.thisObject) }
                .onFailure { Log.e(TAG, "restore failed", it) }
            result
        })
        Log.i(TAG, "hooked AdbService.systemReady")
    }

    private fun onSystemReady(service: Any?) {
        if (service == null) return
        val context = readField(service, "mContext") as? Context ?: return
        if (!featureEnabled()) {
            Log.i(TAG, "feature disabled; system behaviour untouched")
            return
        }
        val state = context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
        registerShutdownCapture(context, state)
        registerAdbObserver(context, state)
        if (!state.contains(STATE_KEY)) {
            Log.i(TAG, "no captured state yet; system behaviour untouched")
            return
        }
        val lastEnabled = state.getBoolean(STATE_KEY, false)
        restore(context, lastEnabled)
        allowRecordAt = SystemClock.elapsedRealtime() + 120_000L
        // OEM services may re-apply their own policy after boot; enforce once more, cancellable.
        reapply?.let { mainHandler.removeCallbacks(it) }
        val task = Runnable {
            reapply = null
            runCatching { if (FeatureFlags.keepUsbDebugging) restore(context, lastEnabled) }
        }
        reapply = task
        mainHandler.postDelayed(task, 20_000L)
    }

    private fun restore(context: Context, adbEnabled: Boolean) {
        val resolver = context.contentResolver
        if (adbEnabled) {
            Settings.Global.putInt(resolver, ALLOW_CHARGING_ADB, 0)
            addUsbFunction("adb")
            Settings.Global.putInt(resolver, ADB_ENABLED, 1)
        } else {
            Settings.Global.putInt(resolver, ADB_ENABLED, 0)
            removeUsbFunction("adb")
        }
        Log.i(TAG, "restored adb_enabled=$adbEnabled")
    }

    private fun registerShutdownCapture(context: Context, state: SharedPreferences) {
        runCatching {
            context.registerReceiver(object : BroadcastReceiver() {
                override fun onReceive(receiverContext: Context?, intent: Intent?) {
                    runCatching {
                        val value = Settings.Global.getInt(context.contentResolver, ADB_ENABLED, 0) == 1
                        state.edit().putBoolean(STATE_KEY, value).commit()
                        Log.i(TAG, "captured pre-reboot adb_enabled=$value")
                    }
                }
            }, IntentFilter(Intent.ACTION_SHUTDOWN), null, mainHandler)
        }.onFailure { Log.w(TAG, "shutdown receiver unavailable", it) }
    }

    private fun registerAdbObserver(context: Context, state: SharedPreferences) {
        runCatching {
            val observer = object : ContentObserver(mainHandler) {
                override fun onChange(selfChange: Boolean) {
                    if (SystemClock.elapsedRealtime() < allowRecordAt) return
                    runCatching {
                        val value = Settings.Global.getInt(context.contentResolver, ADB_ENABLED, 0) == 1
                        state.edit().putBoolean(STATE_KEY, value).apply()
                    }
                }
            }
            context.contentResolver.registerContentObserver(
                Settings.Global.getUriFor(ADB_ENABLED), false, observer,
            )
        }.onFailure { Log.w(TAG, "adb observer unavailable", it) }
    }

    private fun featureEnabled(): Boolean = FeatureFlags.keepUsbDebugging

    private fun addUsbFunction(function: String) {
        val current = systemProperty(USB_CONFIG, "")
        if (current.split(",").any { it == function }) return
        setSystemProperty(USB_CONFIG, if (current.isEmpty()) function else "$current,$function")
    }

    private fun removeUsbFunction(function: String) {
        val current = systemProperty(USB_CONFIG, "")
        val parts = current.split(",").filter { it.isNotEmpty() }
        val kept = parts.filter { it != function }
        if (kept.size != parts.size) setSystemProperty(USB_CONFIG, kept.joinToString(","))
    }

    private fun systemProperty(key: String, fallback: String): String =
        runCatching {
            val type = Class.forName("android.os.SystemProperties")
            type.getMethod("get", String::class.java, String::class.java).invoke(null, key, fallback) as String
        }.getOrDefault(fallback)

    private fun setSystemProperty(key: String, value: String) {
        runCatching {
            val type = Class.forName("android.os.SystemProperties")
            type.getMethod("set", String::class.java, String::class.java).invoke(null, key, value)
        }.onFailure { Log.w(TAG, "unable to set $key", it) }
    }

    private fun readField(target: Any, name: String): Any? {
        var type: Class<*>? = target.javaClass
        while (type != null) {
            runCatching {
                val field: Field = type.getDeclaredField(name)
                field.isAccessible = true
                return field.get(target)
            }
            type = type.superclass
        }
        return null
    }

    private const val USB_CONFIG = "persist.sys.usb.config"
}