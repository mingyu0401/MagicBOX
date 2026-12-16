package com.mingyu0401.magicbox.lsp

import android.util.Log
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule
import java.lang.reflect.Field
import java.lang.reflect.Method

/**
 * Applies the user's preferred "default USB connection mode" whenever a USB host connects.
 *
 * The system's own USB connection dialog ends up in UsbManager.setCurrentFunction("ptp" /
 * "hisuite,mtp,mass_storage" / none). Here the same function set is requested from the USB
 * service when UsbHandler.updateState() reports CONNECTED. 仅充电 (the default setting) leaves
 * the system untouched.
 */
internal object UsbDefaultModeHook {
    private const val TAG = "MagicBOX-UsbMode"
    private const val MODE_CHARGE = 0
    private const val MODE_PHOTO = 1
    private const val MODE_FILE = 2
    private const val FUNCTIONS_PHOTO = "ptp"
    private const val FUNCTIONS_FILE = "hisuite,mtp,mass_storage"

    private var parseFunctions: Method? = null
    private var setCurrentFunctions: Method? = null
    private var managerField: Field? = null

    fun install(module: XposedModule, classLoader: ClassLoader) {
        val handlerClass = loadClass("com.android.server.usb.UsbDeviceManager\$UsbHandler", classLoader)
        val managerClass = loadClass("com.android.server.usb.UsbDeviceManager", classLoader)
        val updateState = handlerClass.getDeclaredMethod("updateState", String::class.java)
        parseFunctions = runCatching {
            Class.forName("android.hardware.usb.UsbManager", false, classLoader)
                .getDeclaredMethod("usbFunctionsFromString", String::class.java)
                .apply { isAccessible = true }
        }.getOrNull()
        setCurrentFunctions = runCatching {
            managerClass.getDeclaredMethod(
                "setCurrentFunctions", Long::class.javaPrimitiveType, Int::class.javaPrimitiveType,
            ).apply { isAccessible = true }
        }.getOrNull()
        managerField = (findField(handlerClass, "this\$0") ?: findField(handlerClass, "mUsbDeviceManager"))
            ?.apply { isAccessible = true }

        module.hook(updateState).intercept(XposedInterface.Hooker { chain ->
            val result = chain.proceed()
            val mode = FeatureFlags.usbDefaultMode
            if (mode != MODE_CHARGE && (chain.getArg(0) as? String) == "CONNECTED") {
                runCatching { applyMode(chain.thisObject, mode) }
                    .onFailure { Log.w(TAG, "apply default USB mode failed", it) }
            }
            result
        })
        Log.i(TAG, "hooked UsbDeviceManager\$UsbHandler.updateState")
    }

    private fun applyMode(handler: Any?, mode: Int) {
        if (handler == null) return
        val functionsString = when (mode) {
            MODE_PHOTO -> FUNCTIONS_PHOTO
            MODE_FILE -> FUNCTIONS_FILE
            else -> return
        }
        val functions = parseFunctions?.invoke(null, functionsString) as? Long ?: return
        val manager = managerField?.get(handler) ?: return
        val setter = setCurrentFunctions ?: return
        setter.invoke(manager, functions, 0)
        if (Log.isLoggable(TAG, Log.DEBUG)) {
            Log.d(TAG, "applied default USB mode mode=$mode functions=$functionsString")
        }
    }

    private fun loadClass(name: String, preferred: ClassLoader): Class<*> {
        val loaders = listOfNotNull(
            preferred,
            Thread.currentThread().contextClassLoader,
            ClassLoader.getSystemClassLoader(),
        )
        var last: Throwable? = null
        for (loader in loaders) {
            runCatching { return Class.forName(name, false, loader) }
                .onFailure { last = it }
        }
        throw last ?: ClassNotFoundException(name)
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
}
