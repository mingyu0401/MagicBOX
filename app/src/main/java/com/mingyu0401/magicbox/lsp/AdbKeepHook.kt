package com.mingyu0401.magicbox.lsp

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule
import java.lang.reflect.Field
import java.lang.reflect.Method

/**
 * Keeps USB debugging in a fixed state: always on or always off, as chosen in the companion app.
 *
 * One hook: [AdbService.systemReady]. After the service has read the persisted USB config, the
 * target state is applied once and a settings observer keeps re-applying it whenever something
 * (the user, an OEM service) changes adb_enabled away from the target. Both the observer and the
 * single post-boot recheck are registered only while the feature is enabled, and the observer is
 * removed again if the feature is turned off at runtime.
 */
internal object AdbKeepHook {
    private const val TAG = "MagicBOX-Adb"
    private const val ADB_ENABLED = "adb_enabled"
    private const val ALLOW_CHARGING_ADB = "allow_charging_adb"
    private const val USB_CONFIG = "persist.sys.usb.config"

    private val mainHandler = Handler(Looper.getMainLooper())

    private var appContext: Context? = null
    private var serviceRef: Any? = null
    private var adbObserver: ContentObserver? = null
    private var serviceUsbField: Field? = null
    private var debuggingManagerField: Field? = null
    private var managerUsbField: Field? = null
    private var managerSetEnabled: Method? = null
    private var setEnabledInternal: Method? = null
    private var startAdbd: Method? = null
    private var stopAdbd: Method? = null

    /** One cancellable re-apply after boot; cancelled when the feature is switched off. */
    private var reapply: Runnable? = null

    fun install(module: XposedModule, classLoader: ClassLoader) {
        if (!FeatureFlags.keepUsbDebugging) {
            Log.i(TAG, "feature disabled; hook not installed")
            return
        }
        val adbService = Class.forName("com.android.server.adb.AdbService", false, classLoader)
        val systemReady = adbService.getDeclaredMethod("systemReady")
        module.hook(systemReady).intercept(XposedInterface.Hooker { chain ->
            val result = chain.proceed()
            runCatching { onSystemReady(chain.thisObject) }
                .onFailure { Log.e(TAG, "apply failed", it) }
            result
        })
        Log.i(TAG, "hooked AdbService.systemReady")
    }

    private fun onSystemReady(service: Any?) {
        if (service == null) return
        val context = readField(service, "mContext") as? Context ?: return
        appContext = context
        serviceRef = service
        cacheAccessors(service)
        if (!FeatureFlags.keepUsbDebugging) {
            Log.i(TAG, "feature disabled; system behaviour untouched")
            return
        }
        FeatureFlags.usbFlagListener = {
            mainHandler.post {
                runCatching { onFlagsChanged() }
                    .onFailure { Log.w(TAG, "flag apply failed", it) }
            }
        }
        registerAdbObserver(context)
        applyTarget(context, "boot")
        ensureFrameworkState("boot")
        // OEM services may re-apply their own policy after boot; enforce once more, cancellable.
        reapply?.let { mainHandler.removeCallbacks(it) }
        val task = Runnable {
            reapply = null
            runCatching {
                if (FeatureFlags.keepUsbDebugging) {
                    applyTarget(context, "boot-recheck")
                    ensureFrameworkState("boot-recheck")
                }
            }
        }
        reapply = task
        mainHandler.postDelayed(task, 20_000L)
    }

    private fun onFlagsChanged() {
        val context = appContext ?: return
        if (!FeatureFlags.keepUsbDebugging) {
            unregisterAdbObserver()
            reapply?.let { mainHandler.removeCallbacks(it) }
            reapply = null
            Log.i(TAG, "feature disabled at runtime")
            return
        }
        registerAdbObserver(context)
        applyTarget(context, "flag")
        ensureFrameworkState("flag")
    }

    private fun cacheAccessors(service: Any) {
        // The live service is HwAdbService (services-magic.jar), a subclass of AdbService, so
        // every field/method has to be resolved through the superclass chain.
        val serviceClass = service.javaClass
        serviceUsbField = findField(serviceClass, "mIsAdbUsbEnabled")?.apply { isAccessible = true }
        debuggingManagerField = findField(serviceClass, "mDebuggingManager")?.apply { isAccessible = true }
        setEnabledInternal = findMethod(
            serviceClass, "setAdbEnabledDoNotCallDirectly",
            java.lang.Boolean.TYPE, java.lang.Byte.TYPE,
        )
        startAdbd = findMethod(serviceClass, "startAdbd")
        stopAdbd = findMethod(serviceClass, "stopAdbd")
        val manager = runCatching { debuggingManagerField?.get(service) }.getOrNull()
        if (manager != null) {
            val managerClass = manager.javaClass
            managerUsbField = findField(managerClass, "mAdbUsbEnabled")?.apply { isAccessible = true }
            managerSetEnabled = findMethod(
                managerClass, "setAdbEnabled",
                java.lang.Boolean.TYPE, java.lang.Byte.TYPE,
            )
        }
        if (serviceUsbField == null || debuggingManagerField == null || managerSetEnabled == null) {
            Log.w(TAG, "adb framework accessors unavailable")
        }
    }

    private fun findField(type: Class<*>, name: String): Field? {
        var current: Class<*>? = type
        while (current != null) {
            runCatching {
                val field = current.getDeclaredField(name)
                return field
            }
            current = current.superclass
        }
        return null
    }

    private fun findMethod(type: Class<*>, name: String, vararg params: Class<*>): Method? {
        var current: Class<*>? = type
        while (current != null) {
            runCatching {
                val method = current.getDeclaredMethod(name, *params)
                method.isAccessible = true
                return method
            }
            current = current.superclass
        }
        return null
    }

    /**
     * After a framework-only restart AdbService.bootCompleted() may not have brought the USB
     * transport up even though the persisted config and settings already match the target.
     * Make sure adbd and AdbDebuggingManager are actually in the target state.
     */
    private fun ensureFrameworkState(reason: String) {
        if (!FeatureFlags.keepUsbDebugging) return
        val service = serviceRef ?: return
        val target = FeatureFlags.keepUsbOn
        val current = runCatching { serviceUsbField?.getBoolean(service) }.getOrNull()
        if (current != null && current != target) {
            runCatching { setEnabledInternal?.invoke(service, target, 0.toByte()) }
                .onFailure { Log.w(TAG, "framework usb toggle failed", it) }
            Log.i(TAG, "framework usb debugging toggled to $target ($reason)")
            return
        }
        if (target) runCatching { startAdbd?.invoke(service) }
        else runCatching { stopAdbd?.invoke(service) }
        val manager = runCatching { debuggingManagerField?.get(service) }.getOrNull() ?: return
        val managerUsb = runCatching { managerUsbField?.getBoolean(manager) }.getOrNull()
        if (managerUsb != null && managerUsb != target) {
            runCatching { managerSetEnabled?.invoke(manager, target, 0.toByte()) }
                .onFailure { Log.w(TAG, "framework usb manager toggle failed", it) }
            Log.i(TAG, "framework usb debugging manager set to $target ($reason)")
        }
    }

    private fun applyTarget(context: Context, reason: String) {
        if (!FeatureFlags.keepUsbDebugging) return
        val target = FeatureFlags.keepUsbOn
        val resolver = context.contentResolver
        val currentEnabled = Settings.Global.getInt(resolver, ADB_ENABLED, 0) == 1
        val hasAdbFunction = systemProperty(USB_CONFIG, "").split(",").any { it == "adb" }
        if (target) {
            if (currentEnabled && hasAdbFunction) return
            Settings.Global.putInt(resolver, ALLOW_CHARGING_ADB, 0)
            addUsbFunction("adb")
            if (!currentEnabled) Settings.Global.putInt(resolver, ADB_ENABLED, 1)
        } else {
            if (!currentEnabled && !hasAdbFunction) return
            removeUsbFunction("adb")
            if (currentEnabled) Settings.Global.putInt(resolver, ADB_ENABLED, 0)
        }
        Log.i(TAG, "applied adb_enabled=$target ($reason)")
    }

    private fun registerAdbObserver(context: Context) {
        if (adbObserver != null) return
        runCatching {
            val observer = object : ContentObserver(mainHandler) {
                override fun onChange(selfChange: Boolean) {
                    if (!FeatureFlags.keepUsbDebugging) return
                    runCatching {
                        applyTarget(context, "observer")
                        ensureFrameworkState("observer")
                    }.onFailure { Log.w(TAG, "observer apply failed", it) }
                }
            }
            context.contentResolver.registerContentObserver(
                Settings.Global.getUriFor(ADB_ENABLED), false, observer,
            )
            adbObserver = observer
        }.onFailure { Log.w(TAG, "adb observer unavailable", it) }
    }

    private fun unregisterAdbObserver() {
        val observer = adbObserver ?: return
        adbObserver = null
        runCatching { appContext?.contentResolver?.unregisterContentObserver(observer) }
    }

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
}
