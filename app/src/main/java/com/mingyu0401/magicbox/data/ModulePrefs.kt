package com.mingyu0401.magicbox.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.util.Log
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
    const val KEY_KEEP_WIRELESS = "keep_wireless_adb"
    const val KEY_KEEP_RECENT = "keep_recent_current_app"
    const val KEY_DOUBLE_TAP_LOCK = "double_tap_status_bar_lock"
    const val SYSTEM_SCOPE = "system"
    const val SYSTEMUI_SCOPE = "com.android.systemui"

    data class FrameworkState(
        val connected: Boolean = false,
        val frameworkName: String? = null,
        val apiVersion: Int = 0,
        val scopes: Set<String> = emptySet(),
    ) {
        val hasSystemScope: Boolean get() = SYSTEM_SCOPE in scopes
        val hasSystemUiScope: Boolean get() = SYSTEMUI_SCOPE in scopes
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

    fun keepAdbEnabled(context: Context): Boolean = preferences(context).getBoolean(KEY_KEEP_ADB, true)

    fun setKeepAdbEnabled(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY_KEEP_ADB, enabled).apply()
        sync()
    }

    fun keepWirelessEnabled(context: Context): Boolean =
        preferences(context).getBoolean(KEY_KEEP_WIRELESS, true)

    fun setKeepWirelessEnabled(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY_KEEP_WIRELESS, enabled).apply()
        sync()
    }

    fun keepRecentCurrentApp(context: Context): Boolean =
        preferences(context).getBoolean(KEY_KEEP_RECENT, true)

    fun setKeepRecentCurrentApp(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY_KEEP_RECENT, enabled).apply()
        sync()
    }

    fun doubleTapLockEnabled(context: Context): Boolean =
        preferences(context).getBoolean(KEY_DOUBLE_TAP_LOCK, true)

    fun setDoubleTapLockEnabled(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY_DOUBLE_TAP_LOCK, enabled).apply()
        sync()
    }

    fun sync() {
        val target = remote ?: return
        val context = appContext ?: return
        val local = preferences(context)
        runCatching {
            target.edit()
                .putBoolean(KEY_KEEP_ADB, local.getBoolean(KEY_KEEP_ADB, true))
                .putBoolean(KEY_KEEP_WIRELESS, local.getBoolean(KEY_KEEP_WIRELESS, true))
                .putBoolean(KEY_KEEP_RECENT, local.getBoolean(KEY_KEEP_RECENT, true))
                .putBoolean(KEY_DOUBLE_TAP_LOCK, local.getBoolean(KEY_DOUBLE_TAP_LOCK, true))
                .commit()
            Log.i(TAG, "remote preferences published")
        }.onFailure { Log.w(TAG, "publish failed", it) }
    }

    /** Asks LSPosed to add the system_server scope; the user confirms in the manager. */
    fun requestSystemScope(): Boolean = requestScope(SYSTEM_SCOPE)

    /** Asks LSPosed to add the SystemUI scope; the user confirms in the manager. */
    fun requestSystemUiScope(): Boolean = requestScope(SYSTEMUI_SCOPE)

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
        _state.value = FrameworkState()
        Log.w(TAG, "framework service died")
    }

    private fun refresh(bound: XposedService) {
        runCatching {
            _state.value = FrameworkState(
                connected = true,
                frameworkName = bound.frameworkName,
                apiVersion = bound.apiVersion,
                scopes = bound.scope.toSet(),
            )
        }.onFailure { Log.w(TAG, "framework query failed", it) }
    }
}