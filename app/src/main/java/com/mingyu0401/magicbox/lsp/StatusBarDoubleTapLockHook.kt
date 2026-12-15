package com.mingyu0401.magicbox.lsp

import android.content.Context
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule
import java.lang.reflect.Method

/**
 * Double-tap on the status bar turns the screen off and locks the device.
 *
 * MagicOS 11 keeps its status bar in HwPhoneStatusBarView, a PhoneStatusBarView subclass that does
 * not override onInterceptTouchEvent. Every gesture that starts inside the status bar passes
 * through PhoneStatusBarView.onInterceptTouchEvent before its children see it, so observing the
 * events there covers the whole status bar. The hook is read-only: it never consumes the event
 * and always returns the original result.
 *
 * Screen off goes through PowerManager.goToSleep(), the same call MagicOS' own lock screen double
 * tap helper (com.hihonor.keyguard.util.DoubleTapUtils) makes; SystemUI holds DEVICE_POWER.
 */
internal object StatusBarDoubleTapLockHook {
    private const val TAG = "MagicBOX-StatusBarLock"
    private const val STATUS_BAR_VIEW = "com.android.systemui.statusbar.phone.PhoneStatusBarView"

    private val doubleTapTimeout = ViewConfiguration.getDoubleTapTimeout().toLong()

    private var goToSleep: Method? = null
    private var doubleTapSlop = 0f
    private var lastDownTime = 0L
    private var lastDownX = 0f
    private var lastDownY = 0f

    fun install(module: XposedModule, classLoader: ClassLoader) {
        if (!FeatureFlags.doubleTapStatusBarLock) {
            Log.i(TAG, "feature disabled; hook not installed")
            return
        }
        val statusBar = Class.forName(STATUS_BAR_VIEW, false, classLoader)
        val intercept = statusBar.getDeclaredMethod("onInterceptTouchEvent", MotionEvent::class.java)
        goToSleep = runCatching {
            PowerManager::class.java.getMethod("goToSleep", Long::class.javaPrimitiveType)
        }.getOrNull()
        module.hook(intercept).intercept(XposedInterface.Hooker { chain ->
            if (FeatureFlags.doubleTapStatusBarLock) {
                runCatching { observe(chain) }.onFailure { Log.w(TAG, "touch observe failed", it) }
            } else {
                lastDownTime = 0L
            }
            chain.proceed()
        })
        Log.i(TAG, "hooked PhoneStatusBarView.onInterceptTouchEvent")
    }

    private fun observe(chain: XposedInterface.Chain) {
        val view = chain.thisObject as? View ?: return
        val event = chain.getArg(0) as? MotionEvent ?: return
        if (doubleTapSlop == 0f) {
            doubleTapSlop = ViewConfiguration.get(view.context).scaledDoubleTapSlop.toFloat()
        }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> onDown(view.context, event)
            MotionEvent.ACTION_MOVE -> {
                if (lastDownTime != 0L && squaredDistance(event.rawX, event.rawY, lastDownX, lastDownY) >
                    doubleTapSlop * doubleTapSlop
                ) {
                    lastDownTime = 0L
                }
            }
            MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> lastDownTime = 0L
        }
    }

    private fun onDown(context: Context, event: MotionEvent) {
        val now = event.eventTime
        val x = event.rawX
        val y = event.rawY
        if (lastDownTime != 0L &&
            now - lastDownTime in 0L..doubleTapTimeout &&
            squaredDistance(x, y, lastDownX, lastDownY) <= doubleTapSlop * doubleTapSlop
        ) {
            lastDownTime = 0L
            lockScreen(context)
        } else {
            lastDownTime = now
            lastDownX = x
            lastDownY = y
        }
    }

    private fun lockScreen(context: Context) {
        val method = goToSleep ?: return
        runCatching {
            val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            method.invoke(power, SystemClock.uptimeMillis())
        }.onFailure { Log.w(TAG, "goToSleep failed", it) }
    }

    private fun squaredDistance(x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val dx = x1 - x2
        val dy = y1 - y2
        return dx * dx + dy * dy
    }
}
