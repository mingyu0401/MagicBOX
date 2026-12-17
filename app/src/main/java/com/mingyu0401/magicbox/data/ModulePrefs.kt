package com.mingyu0401.magicbox.data

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.util.Log
import com.mingyu0401.magicbox.lsp.LspDetectionPolicy
import com.mingyu0401.magicbox.lsp.LspFrameworkSnapshot
import com.mingyu0401.magicbox.lsp.LspLoadedTarget
import com.mingyu0401.magicbox.lsp.LspModuleState
import com.mingyu0401.magicbox.lsp.LspScopeRequirements
import com.mingyu0401.magicbox.lsp.LspStatus
import com.mingyu0401.magicbox.lsp.formatLspFrameworkVersion
import io.github.libxposed.service.HookedTarget
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Local feature switches, their mirror into the framework's remote preferences, and the
 * LSPosed service state used by the UI.
 */
object ModulePrefs : XposedServiceHelper.OnServiceListener {
    private const val TAG = "MagicBOX-Prefs"
    private const val PREFS_NAME = "magicbox"
    private const val GROUP = "magicbox"
    const val KEY_KEEP_ADB = "keep_adb_after_reboot"
    const val KEY_KEEP_ADB_ON = "keep_adb_on"
    const val KEY_KEEP_WIRELESS = "keep_wireless_adb"
    const val KEY_KEEP_RECENT = "keep_recent_current_app"
    const val KEY_RETURN_TO_CURRENT = "return_to_current_app"
    const val KEY_DOUBLE_TAP_LOCK = "double_tap_status_bar_lock"
    const val KEY_USB_DEFAULT_MODE = "usb_default_mode"
    const val KEY_RESTART_LAUNCHER = "restart_launcher_request"
    const val KEY_RESTART_SYSTEMUI = "restart_systemui_request"
    const val SYSTEM_SCOPE = "system"
    const val SYSTEMUI_SCOPE = "com.android.systemui"
    const val LAUNCHER_SCOPE = "com.hihonor.android.launcher"

    data class FrameworkState(
        val connected: Boolean = false,
        val frameworkName: String? = null,
        val apiVersion: Int = 0,
        val scopes: Set<String> = emptySet(),
        val lspStatus: LspStatus = LspStatus.CHECKING,
        val missingScopes: Set<String> = emptySet(),
        val frameworkVersionText: String? = null,
    ) {
        val hasSystemScope: Boolean get() = SYSTEM_SCOPE in scopes
        val hasSystemUiScope: Boolean get() = SYSTEMUI_SCOPE in scopes
        val hasLauncherScope: Boolean get() = LAUNCHER_SCOPE in scopes
        val isReady: Boolean get() = lspStatus == LspStatus.READY
    }

    private val mainHandler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(FrameworkState())
    val state: StateFlow<FrameworkState> = _state.asStateFlow()

    @Volatile private var appContext: Context? = null
    @Volatile private var service: XposedService? = null
    @Volatile private var remote: SharedPreferences? = null
    @Volatile private var started = false

    fun initialize(context: Context) {
        if (started) return
        started = true
        appContext = context.applicationContext
        mainHandler.post { XposedServiceHelper.registerListener(this) }
    }

    fun preferences(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun keepAdbEnabled(context: Context): Boolean = preferences(context).getBoolean(KEY_KEEP_ADB, false)

    fun setKeepAdbEnabled(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY_KEEP_ADB, enabled).apply()
        sync()
    }

    fun keepAdbOn(context: Context): Boolean = preferences(context).getBoolean(KEY_KEEP_ADB_ON, false)

    fun setKeepAdbOn(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY_KEEP_ADB_ON, enabled).apply()
        sync()
    }

    fun keepWirelessEnabled(context: Context): Boolean =
        preferences(context).getBoolean(KEY_KEEP_WIRELESS, false)

    fun setKeepWirelessEnabled(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY_KEEP_WIRELESS, enabled).apply()
        sync()
    }

    fun keepRecentCurrentApp(context: Context): Boolean =
        preferences(context).getBoolean(KEY_KEEP_RECENT, false)

    fun setKeepRecentCurrentApp(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY_KEEP_RECENT, enabled).apply()
        sync()
    }

    fun setReturnToCurrentAppEnabled(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY_RETURN_TO_CURRENT, enabled).apply()
        sync()
    }

    fun returnToCurrentAppEnabled(context: Context): Boolean =
        preferences(context).getBoolean(KEY_RETURN_TO_CURRENT, false)

    fun doubleTapLockEnabled(context: Context): Boolean =
        preferences(context).getBoolean(KEY_DOUBLE_TAP_LOCK, false)

    fun setDoubleTapLockEnabled(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY_DOUBLE_TAP_LOCK, enabled).apply()
        sync()
    }

    fun usbDefaultMode(context: Context): Int =
        preferences(context).getInt(KEY_USB_DEFAULT_MODE, 0)

    fun setUsbDefaultMode(context: Context, mode: Int) {
        preferences(context).edit().putInt(KEY_USB_DEFAULT_MODE, mode).apply()
        sync()
    }

    fun requestRestart(key: String): Boolean {
        val target = remote ?: return false
        return runCatching {
            target.edit().putLong(key, System.currentTimeMillis()).commit()
        }.getOrDefault(false)
    }

    fun sync() {
        val target = remote ?: return
        val context = appContext ?: return
        val local = preferences(context)
        runCatching {
            target.edit()
                .putBoolean(KEY_KEEP_ADB, local.getBoolean(KEY_KEEP_ADB, false))
                .putBoolean(KEY_KEEP_ADB_ON, local.getBoolean(KEY_KEEP_ADB_ON, false))
                .putBoolean(KEY_KEEP_WIRELESS, local.getBoolean(KEY_KEEP_WIRELESS, false))
                .putBoolean(KEY_KEEP_RECENT, local.getBoolean(KEY_KEEP_RECENT, false))
                .putBoolean(KEY_RETURN_TO_CURRENT, local.getBoolean(KEY_RETURN_TO_CURRENT, false))
                .putBoolean(KEY_DOUBLE_TAP_LOCK, local.getBoolean(KEY_DOUBLE_TAP_LOCK, false))
                .putInt(KEY_USB_DEFAULT_MODE, local.getInt(KEY_USB_DEFAULT_MODE, 0))
                .commit()
            Log.i(TAG, "remote preferences published")
        }.onFailure { Log.w(TAG, "publish failed", it) }
    }

    /** Asks LSPosed to add the system_server scope; the user confirms in the manager. */
    fun requestSystemScope(): Boolean = requestScope(SYSTEM_SCOPE)

    /** Asks LSPosed to add the SystemUI scope; the user confirms in the manager. */
    fun requestSystemUiScope(): Boolean = requestScope(SYSTEMUI_SCOPE)

    /** Asks LSPosed to add the launcher scope; the user confirms in the manager. */
    fun requestLauncherScope(): Boolean = requestScope(LAUNCHER_SCOPE)

    private fun requestScope(scope: String): Boolean {
        val bound = service ?: return false
        return runCatching {
            if (scope in bound.scope.toSet()) return true
            bound.requestScope(listOf(scope), object : XposedService.OnScopeEventListener {
                override fun onScopeRequestApproved(approved: List<String>) = refresh(bound)
                override fun onScopeRequestFailed(message: String) {
                    Log.w(TAG, "scope request failed: $message")
                }
            })
            true
        }.onFailure { Log.w(TAG, "scope request unavailable", it) }.getOrDefault(false)
    }

    /**
     * Asks LSPosed for every missing recommended scope. Falls back to opening the LSPosed
     * manager when the framework service is not bound.
     */
    fun requestRequiredScopes(): Boolean {
        val bound = service
        if (bound != null) {
            val missing = _state.value.missingScopes.sorted()
            if (missing.isNotEmpty()) {
                val sent = runCatching {
                    bound.requestScope(missing, object : XposedService.OnScopeEventListener {
                        override fun onScopeRequestApproved(approved: List<String>) = refresh(bound)
                        override fun onScopeRequestFailed(message: String) {
                            Log.w(TAG, "scope request failed: $message")
                        }
                    })
                    true
                }.getOrDefault(false)
                if (sent) return true
            }
        }
        val context = appContext ?: return false
        return openLsposedManager(context)
    }

    private fun openLsposedManager(context: Context): Boolean {
        val managerPackages = listOf(
            "org.lsposed.manager",
            "org.lsposed.manager.debug",
            "io.github.libxposed.manager",
        )
        for (packageName in managerPackages) {
            val launchIntent = runCatching {
                context.packageManager.getLaunchIntentForPackage(packageName)
            }.getOrNull()
            if (launchIntent != null) {
                launchIntent.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP,
                )
                if (runCatching { context.startActivity(launchIntent); true }.getOrDefault(false)) return true
            }
            val deepLink = Uri.Builder()
                .scheme("lsposed")
                .authority("module")
                .appendQueryParameter("modulePackageName", context.packageName)
                .appendQueryParameter("moduleUserId", (Process.myUid() / 100_000).toString())
                .build()
            val deepLinkIntent = Intent(Intent.ACTION_VIEW, deepLink)
                .setPackage(packageName)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP,
                )
            if (runCatching { context.startActivity(deepLinkIntent); true }.getOrDefault(false)) return true
        }
        return false
    }

    override fun onServiceBind(service: XposedService) {
        this.service = service
        runCatching {
            remote = service.getRemotePreferences(GROUP)
            Log.i(TAG, "bound to ${service.frameworkName} API ${service.apiVersion}")
            sync()
        }.onFailure { Log.w(TAG, "remote preferences unavailable", it) }
        refresh(service)
    }

    override fun onServiceDied(service: XposedService) {
        this.service = null
        remote = null
        _state.value = FrameworkState(lspStatus = LspStatus.UNKNOWN)
        Log.w(TAG, "framework service died")
    }

    private fun refresh(bound: XposedService) {
        runCatching {
            val snapshot = readFrameworkSnapshot(bound)
            val required = appContext?.let(::readRequiredScopes) ?: defaultRequiredScopes
            val result = LspDetectionPolicy.evaluate(
                moduleState = LspModuleState.ENABLED,
                framework = snapshot,
                userId = Process.myUid() / 100_000,
                configuredScopes = snapshot.scopes,
                requiredScopes = required,
            )
            _state.value = FrameworkState(
                connected = true,
                frameworkName = bound.frameworkName,
                apiVersion = snapshot.apiVersion,
                scopes = snapshot.scopes ?: emptySet(),
                lspStatus = result.status,
                missingScopes = result.missingScopes,
                frameworkVersionText = result.frameworkVersionText,
            )
        }.onFailure { Log.w(TAG, "framework query failed", it) }
    }

    private fun readFrameworkSnapshot(bound: XposedService): LspFrameworkSnapshot {
        val api = bound.apiVersion
        val versionText = runCatching {
            formatLspFrameworkVersion(
                bound.frameworkName,
                bound.frameworkVersion,
                runCatching { bound.frameworkVersionCode }.getOrNull(),
                api,
            )
        }.getOrNull()
        val scopes = runCatching { bound.scope.toSet() }.getOrNull()
        val targets = if (api >= XposedService.API_102) {
            runCatching {
                bound.runningTargets.map { target ->
                    LspLoadedTarget(
                        processName = target.processName,
                        uid = target.uid,
                        current = target.state == HookedTarget.State.UP_TO_DATE,
                        loadedVersionCode = target.loadedVersionCode,
                        reloadFailed = target.state == HookedTarget.State.FAILED,
                    )
                }
            }.getOrNull()
        } else null
        return LspFrameworkSnapshot(api, versionText, scopes, targets)
    }

    private fun readRequiredScopes(context: Context): Set<String>? = runCatching {
        val stream = context.classLoader.getResourceAsStream("META-INF/xposed/scope.list")
            ?: error("Missing scope metadata")
        val recommended = stream.bufferedReader(Charsets.UTF_8).use { reader ->
            LspScopeRequirements.parse(reader.readText())
        }
        LspScopeRequirements.installed(recommended) { packageName ->
            try {
                context.packageManager.getApplicationInfo(packageName, 0)
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
        }
    }.getOrNull()

    private val defaultRequiredScopes: Set<String>
        get() = setOf(SYSTEM_SCOPE, SYSTEMUI_SCOPE, LAUNCHER_SCOPE)
}