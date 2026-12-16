package com.mingyu0401.magicbox.lsp

import android.content.Context
import android.database.ContentObserver
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkRequest
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule
import java.io.File
import java.lang.reflect.Field

/**
 * Keeps wireless debugging on and heals the "switch says on but the TLS port is gone" state.
 *
 * One hook only: [AdbService.systemReady]. Everything else is event driven — a settings observer
 * for the user-facing switch, and a default-network callback because the TLS port lives on the
 * Wi-Fi interface. Both are registered only while the feature is enabled, and every delayed step
 * is a single cancellable task, never a polling loop.
 *
 * "Is the port there" is answered by AdbDebuggingManager.getAdbWirelessPort(), the same value the
 * framework publishes to the debugging UI. The service.adb.tls.port property is not usable here:
 * ROMs that run wireless debugging over their own adbdauth path never set it.
 *
 * Recovery reuses the framework's own path first: toggling adb_wifi_enabled makes AdbService
 * drive adbd's W0/W1 command, which re-allocates the port without touching USB debugging.
 * Restarting adbd through init is only the last resort, because it drops live wireless sessions.
 */
internal object AdbWirelessHook {
    private const val TAG = "MagicBOX-AdbWifi"
    private const val ADB_WIFI_ENABLED = "adb_wifi_enabled"
    private const val TLS_ENABLE_PROP = "persist.adb.tls_server.enable"
    private const val TLS_PORT_PROP = "service.adb.tls.port"
    private const val PORT_SETTING_KEY = "magicbox_adb_wifi_port"
    private const val MAX_PORT = 65535

    /** Cached once per boot; the class layout does not change at runtime. */
    private var portGetter: java.lang.reflect.Method? = null
    private var debuggingManagerField: Field? = null
    private var debuggingSetEnabled: java.lang.reflect.Method? = null
    private var debuggingWifiEnabledField: Field? = null
    private var serviceWifiEnabledField: Field? = null

    private const val BOOT_SETTLE_MS = 15_000L
    private const val PUBLISH_DELAY_MS = 4_000L
    private const val SETTLE_MS = 6_000L
    private const val NETWORK_SETTLE_MS = 4_000L
    private const val TOGGLE_GAP_MS = 1_000L
    private const val HEAL_WINDOW_MS = 8_000L
    private const val MAX_HEALS = 3
    private const val SELF_WRITE_GRACE_MS = 3_000L

    private val TCP_TABLES = arrayOf("/proc/net/tcp", "/proc/net/tcp6")
    private val WHITESPACE = Regex("\\s+")

    private val handler = Handler(Looper.getMainLooper())

    @Volatile private var appContext: Context? = null
    @Volatile private var serviceRef: Any? = null
    @Volatile private var registered = false

    /**
     * ContentObserver callbacks arrive after putInt returns, so a boolean flag cannot tell our own
     * writes apart. A short time window does: every write we make opens it, and the observer
     * ignores anything that lands inside.
     */
    @Volatile private var ignoreUntil = 0L

    /** Only one verification/recovery chain may be in flight. */
    private var pending: Runnable? = null

    /** Guards against a heal loop when something is broken beyond our control. */
    private var healCount = 0

    fun install(module: XposedModule, classLoader: ClassLoader) {
        if (!FeatureFlags.keepWirelessDebugging) {
            Log.i(TAG, "feature disabled; hook not installed")
            return
        }
        val adbService = Class.forName("com.android.server.adb.AdbService", false, classLoader)
        val systemReady = adbService.getDeclaredMethod("systemReady")
        module.hook(systemReady).intercept(XposedInterface.Hooker { chain ->
            val result = chain.proceed()
            runCatching { onSystemReady(chain.thisObject) }
                .onFailure { Log.w(TAG, "boot hook failed", it) }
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
        if (!FeatureFlags.keepWirelessDebugging) {
            Log.i(TAG, "feature off; wireless debugging untouched")
            return
        }
        ensureEnabled(context)
        ensureFrameworkWirelessEnabled(context, service)
        registerWatchers(context)
        // adbd needs a moment after boot; healing that early would fight the normal startup.
        schedule(PUBLISH_DELAY_MS) {
            publishReportedPort()
            schedule(BOOT_SETTLE_MS - PUBLISH_DELAY_MS) { verify(context) }
        }
    }

    /** Turns the switch on through the framework's own path so the port gets allocated. */
    private fun ensureEnabled(context: Context) {
        if (Settings.Global.getInt(context.contentResolver, ADB_WIFI_ENABLED, 0) == 1) return
        setProperty(TLS_ENABLE_PROP, "1")
        writeSwitch(context, 1)
        Log.i(TAG, "wireless debugging was off; turned it on")
    }

    /**
     * After a framework-only restart AdbService has mIsAdbWifiEnabled=true again, but its
     * bootCompleted() phase may never run, so AdbDebuggingManager never starts the TLS service and
     * its port stays 0 (the switch is on while the UI shows no port). Drive the same call
     * AdbService.bootCompleted() makes for the Wi-Fi transport.
     */
    private fun ensureFrameworkWirelessEnabled(context: Context, service: Any) {
        if (Settings.Global.getInt(context.contentResolver, ADB_WIFI_ENABLED, 0) != 1) return
        val manager = debuggingManagerField?.get(service) ?: return
        val serviceWifi = runCatching { serviceWifiEnabledField?.getBoolean(service) }.getOrNull() ?: return
        if (!serviceWifi) return
        val managerWifi = runCatching {
            debuggingWifiEnabledField?.getBoolean(manager) == true
        }.getOrDefault(false)
        if (managerWifi) return
        val setEnabled = debuggingSetEnabled ?: return
        runCatching {
            setEnabled.invoke(manager, true, 1.toByte())
            Log.i(TAG, "framework wireless debugging manager enabled after systemReady")
        }.onFailure { Log.w(TAG, "unable to start framework wireless debugging", it) }
    }

    private fun registerWatchers(context: Context) {
        if (registered) return
        registered = true
        runCatching {
            context.contentResolver.registerContentObserver(
                Settings.Global.getUriFor(ADB_WIFI_ENABLED),
                false,
                object : ContentObserver(handler) {
                    override fun onChange(selfChange: Boolean) {
                        if (SystemClock.elapsedRealtime() < ignoreUntil) return
                        runCatching { onSwitchChanged(context) }
                            .onFailure { Log.w(TAG, "switch observer failed", it) }
                    }
                },
            )
        }.onFailure { Log.w(TAG, "switch observer unavailable", it) }

        runCatching {
            val manager = context.getSystemService(ConnectivityManager::class.java) ?: return@runCatching
            manager.registerNetworkCallback(
                NetworkRequest.Builder().build(),
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) =
                        schedule(NETWORK_SETTLE_MS) { verify(context) }

                    override fun onLost(network: Network) =
                        schedule(NETWORK_SETTLE_MS) { verify(context) }
                },
            )
        }.onFailure { Log.w(TAG, "network callback unavailable", it) }
    }

    private fun onSwitchChanged(context: Context) {
        if (!FeatureFlags.keepWirelessDebugging) return
        val enabled = Settings.Global.getInt(context.contentResolver, ADB_WIFI_ENABLED, 0) == 1
        if (!enabled) {
            // The feature promises wireless debugging stays on.
            setProperty(TLS_ENABLE_PROP, "1")
            writeSwitch(context, 1)
            return
        }
        schedule(SETTLE_MS) { verify(context) }
    }

    /** Replaces any in-flight chain, so repeated events never stack up. */
    private fun schedule(delayMs: Long, block: () -> Unit) {
        pending?.let { handler.removeCallbacks(it) }
        val runnable = Runnable {
            pending = null
            runCatching(block).onFailure { Log.w(TAG, "check failed", it) }
        }
        pending = runnable
        handler.postDelayed(runnable, delayMs)
    }

    private fun verify(context: Context) {
        if (!FeatureFlags.keepWirelessDebugging) return
        if (Settings.Global.getInt(context.contentResolver, ADB_WIFI_ENABLED, 0) != 1) {
            ensureEnabled(context)
            return
        }
        if (portAlive()) {
            healCount = 0
            publishReportedPort()
            return
        }
        if (healCount >= MAX_HEALS) {
            Log.w(TAG, "port still missing after $healCount heals; leaving adbd alone")
            return
        }
        healCount++
        Log.i(TAG, "switch is on but the port is not listening; healing ($healCount/$MAX_HEALS)")
        heal(context)
    }

    /**
     * Step 1 flips the switch off and back on; AdbService forwards that to adbd as W0/W1, which
     * re-allocates the port and republishes the property without disturbing USB debugging.
     * Step 2 restarts adbd only if step 1 left the port missing, because that drops live sessions.
     */
    private fun heal(context: Context) {
        val startedAt = SystemClock.elapsedRealtime()
        writeSwitch(context, 0)
        setProperty(TLS_ENABLE_PROP, "0")
        schedule(TOGGLE_GAP_MS) {
            if (!FeatureFlags.keepWirelessDebugging) return@schedule
            setProperty(TLS_ENABLE_PROP, "1")
            writeSwitch(context, 1)
            schedule(HEAL_WINDOW_MS) {
                if (!FeatureFlags.keepWirelessDebugging) return@schedule
                if (portAlive()) {
                    publishReportedPort()
                    Log.i(TAG, "port restored after ${SystemClock.elapsedRealtime() - startedAt}ms")
                    return@schedule
                }
                Log.w(TAG, "switch toggle did not restore the port; restarting adbd")
                setProperty("ctl.stop", "adbd")
                schedule(TOGGLE_GAP_MS) {
                    setProperty("ctl.start", "adbd")
                    schedule(SETTLE_MS) {
                        if (portAlive()) {
                            healCount = 0
                            publishReportedPort()
                            Log.i(TAG, "adbd restarted and the port is back")
                        } else {
                            Log.w(TAG, "adbd restarted but no port is listening yet")
                        }
                    }
                }
            }
        }
    }

    /** Resolves the reflective handles once, so checks never walk the class hierarchy. */
    private fun cacheAccessors(service: Any) {
        // The running service is HwAdbService (services-magic.jar), which inherits the fields and
        // methods defined on AdbService, so always walk the superclass chain.
        serviceWifiEnabledField = findField(service.javaClass, "mIsAdbWifiEnabled")?.apply { isAccessible = true }
        debuggingManagerField = findField(service.javaClass, "mDebuggingManager")?.apply { isAccessible = true }
        val manager = runCatching { debuggingManagerField?.get(service) }.getOrNull()
        if (manager != null) {
            val managerClass = manager.javaClass
            portGetter = findMethod(managerClass, "getAdbWirelessPort")
            debuggingSetEnabled = findMethod(
                managerClass, "setAdbEnabled",
                java.lang.Boolean.TYPE, java.lang.Byte.TYPE,
            )
            debuggingWifiEnabledField = findField(managerClass, "mAdbWifiEnabled")?.apply { isAccessible = true }
        }
        if (debuggingManagerField == null || portGetter == null || serviceWifiEnabledField == null) {
            Log.w(TAG, "wireless port accessor unavailable")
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

    private fun findMethod(type: Class<*>, name: String, vararg params: Class<*>): java.lang.reflect.Method? {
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
     * True only when a wireless port is known AND adbd is actually listening on it.
     *
     * The framework's cached port can survive an adbd crash, which is exactly the "switch says on
     * but the port is gone" state this feature has to heal, so the value alone is not enough.
     * Reading the socket tables happens only on boot and on network changes — never per callback.
     */
    private fun portAlive(): Boolean {
        val port = reportedPort()
        if (port !in 1..MAX_PORT) return false
        return isListening(port)
    }

    /** The port the framework publishes to the wireless debugging UI; -1 when not allocated. */
    private fun reportedPort(): Int {
        val service = serviceRef
        val managerField = debuggingManagerField
        val getter = portGetter
        if (service != null && managerField != null && getter != null) {
            val port = runCatching { getter.invoke(managerField.get(service)) as Int }.getOrDefault(-1)
            if (port in 1..MAX_PORT) return port
        }
        return -1
    }

    /** Shares the framework's port through a settings key the companion app can read. */
    private fun publishReportedPort() {
        if (!FeatureFlags.keepWirelessDebugging) return
        val port = reportedPort()
        if (port !in 1..MAX_PORT) return
        val context = appContext ?: return
        runCatching {
            val resolver = context.contentResolver
            if (Settings.Secure.getInt(resolver, PORT_SETTING_KEY, -1) == port) return
            Settings.Secure.putInt(resolver, PORT_SETTING_KEY, port)
        }.onFailure { Log.w(TAG, "publish wireless port failed", it) }
    }

    /** Looks for a LISTEN entry on [port] in the kernel's TCP tables. */
    private fun isListening(port: Int): Boolean {
        val hex = port.toString(16).padStart(4, '0').uppercase()
        return runCatching {
            TCP_TABLES.any { path ->
                File(path).useLines { lines ->
                    lines.any { line ->
                        line.contains(":$hex ") && WHITESPACE.split(line.trim()).getOrNull(3) == "0A"
                    }
                }
            }
        }.getOrDefault(true)
    }

    private fun writeSwitch(context: Context, value: Int) {
        ignoreUntil = SystemClock.elapsedRealtime() + SELF_WRITE_GRACE_MS
        Settings.Global.putInt(context.contentResolver, ADB_WIFI_ENABLED, value)
    }

    private fun getIntProperty(key: String, fallback: Int): Int = runCatching {
        val type = Class.forName("android.os.SystemProperties")
        type.getMethod("getInt", String::class.java, Int::class.javaPrimitiveType)
            .invoke(null, key, fallback) as Int
    }.getOrDefault(fallback)

    private fun setProperty(key: String, value: String) {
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