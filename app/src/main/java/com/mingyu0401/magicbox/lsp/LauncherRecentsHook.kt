package com.mingyu0401.magicbox.lsp

import android.app.ActivityOptions
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.View
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule
import java.lang.reflect.Field
import java.lang.reflect.Method

/**
 * Launcher-side companion for "keep current app on clear all".
 *
 * - Detects whether recents was opened from an app or from the desktop (writes the origin for
 *   the system_server hook; desktop clears keep native behaviour).
 * - Makes the task being kept report itself as locked to HnRecentsClearBox' dismiss animation,
 *   so its card stays put without the clear animation.
 * - Optionally reopens the kept task once the clear finished and the dismiss animation ended.
 */
internal object LauncherRecentsHook {
    private const val TAG = "MagicBOX-Launcher"
    private const val LAUNCHER_PACKAGE = "com.hihonor.android.launcher"
    private const val MAX_RECENT_TASKS = 21

    private var classLoader: ClassLoader? = null
    private var recentsViewField: Field? = null
    private var fromAppField: Field? = null
    private var fromAppStartField: Field? = null
    private var taskField: Field? = null
    private var taskPackageMethod: Method? = null

    @Volatile private var keptPackage: String? = null
    @Volatile private var lastGestureFromApp: Boolean? = null
    private var pendingTaskId = -1
    private var cleanupDone = false
    private var animationDone = false

    private val lock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun install(module: XposedModule, classLoader: ClassLoader) {
        if (!FeatureFlags.keepRecentCurrentApp) {
            Log.i(TAG, "feature disabled; hook not installed")
            return
        }
        this.classLoader = classLoader
        val clearBox = loadClass("com.hihonor.android.launcher.quickstep.views.HnRecentsClearBox", classLoader)
        val thread = loadClass(
            "com.hihonor.android.launcher.quickstep.views.HnRecentsClearBox\$RemoveTaskThread", classLoader,
        )
        val taskView = loadClass("com.hihonor.android.launcher.quickstep.views.HnTaskView", classLoader)
        val recentsView = loadClass(
            "com.hihonor.android.launcher.extension.quickstep.views.HnRecentsView", classLoader,
        )
        val taskModel = runCatching {
            loadClass(
                "com.hihonor.android.systemuisharedlib.systemui.shared.recents.model.Task", classLoader,
            )
        }.getOrNull()

        recentsViewField = findField(clearBox, "mRecentsView")?.apply { isAccessible = true }
        fromAppField = findField(recentsView, "mIsFromApp")?.apply { isAccessible = true }
        fromAppStartField = findField(recentsView, "mIsStartFromApp")?.apply { isAccessible = true }
        taskField = findField(taskView, "mTask")?.apply { isAccessible = true }
        taskPackageMethod = runCatching { taskModel?.getMethod("getPackageName") }.getOrNull()

        val startRemove = clearBox.getDeclaredMethod("startRemoveTask")
        module.hook(startRemove).intercept(XposedInterface.Hooker { chain ->
            if (FeatureFlags.keepRecentCurrentApp) {
                runCatching { prepareClear(chain.thisObject) }
                    .onFailure { Log.w(TAG, "prepare clear failed", it) }
            }
            chain.proceed()
        })

        val animationFinished = clearBox.getDeclaredMethod("onAnimationFinished")
        module.hook(animationFinished).intercept(XposedInterface.Hooker { chain ->
            val result = chain.proceed()
            if (FeatureFlags.keepRecentCurrentApp) {
                runCatching { markAnimationFinished() }
                    .onFailure { Log.w(TAG, "animation finish hook failed", it) }
            }
            result
        })

        val afterClear = thread.getDeclaredMethod("afterClear")
        module.hook(afterClear).intercept(XposedInterface.Hooker { chain ->
            val result = chain.proceed()
            if (FeatureFlags.keepRecentCurrentApp) {
                runCatching { markCleanupFinished() }
                    .onFailure { Log.w(TAG, "cleanup finish hook failed", it) }
            }
            result
        })

        val isLocked = taskView.getDeclaredMethod("isLocked")
        module.hook(isLocked).intercept(XposedInterface.Hooker { chain ->
            val pkg = keptPackage
            if (pkg != null && FeatureFlags.keepRecentCurrentApp &&
                runCatching { taskViewPackage(chain.thisObject) }.getOrNull() == pkg
            ) {
                return@Hooker true
            }
            chain.proceed()
        })

        runCatching {
            val gestureState = loadClass("com.android.quickstep.GestureState", classLoader)
            val manager = loadClass(
                "com.hihonor.android.launcher.quickstep.TouchInterationManager", classLoader,
            )
            val newConsumer = manager.getDeclaredMethod(
                "newConsumer",
                java.lang.Boolean.TYPE,
                gestureState,
                gestureState,
                android.view.MotionEvent::class.java,
                java.lang.Boolean.TYPE,
                Int::class.javaPrimitiveType,
            )
            module.hook(newConsumer).intercept(XposedInterface.Hooker { chain ->
                if (FeatureFlags.keepRecentCurrentApp) {
                    runCatching { recordGestureSource(chain.getArg(2) ?: chain.getArg(1)) }
                        .onFailure { Log.w(TAG, "gesture source hook failed", it) }
                }
                chain.proceed()
            })
        }.onFailure { Log.w(TAG, "gesture source hook unavailable", it) }

        // Keep the feature enabled check above in sync with live flag changes while loaded.
        Log.i(TAG, "hooked launcher recents clear box")
    }

    private fun recordGestureSource(gestureState: Any?) {
        if (gestureState == null) return
        val runningTask = invokeNoArg(gestureState, "getRunningTask") ?: return
        val isHome = invokeNoArg(runningTask, "isHomeTask") as? Boolean ?: return
        lastGestureFromApp = !isHome
        if (Log.isLoggable(TAG, Log.DEBUG)) {
            Log.d(TAG, "gesture source: isHomeTask=$isHome fromApp=${!isHome}")
        }
    }

    private fun prepareClear(clearBox: Any?) {
        val view = clearBox as? View ?: return
        val context = view.context
        val recentsView = recentsViewField?.get(clearBox)
        val fromAppFieldValue = runCatching { fromAppField?.getBoolean(recentsView) == true }.getOrDefault(false)
        val fromAppStart = runCatching { fromAppStartField?.getBoolean(recentsView) == true }.getOrDefault(false)
        val runningTaskId = runCatching {
            findField(recentsView?.javaClass ?: return@runCatching null, "mRunningTaskId")
                ?.apply { isAccessible = true }?.getInt(recentsView)
        }.getOrNull()
        val gestureFromApp = gestureStateFromApp()
        val fromApp = lastGestureFromApp ?: gestureFromApp ?: fromAppFieldValue
        val task = currentRecentTask(context)
        val pkg = task?.let { taskPackage(it) }
        val taskId = task?.taskId ?: -1
        runCatching {
            Settings.Secure.putInt(
                context.contentResolver,
                RecentKeepHook.FROM_HOME_KEY,
                if (fromApp) 0 else 1,
            )
        }.onFailure { Log.w(TAG, "write recents origin failed", it) }
        synchronized(lock) {
            cleanupDone = false
            animationDone = false
            if (fromApp && pkg != null) {
                keptPackage = pkg
                pendingTaskId = taskId
            } else {
                keptPackage = null
                pendingTaskId = -1
            }
        }
        if (Log.isLoggable(TAG, Log.DEBUG)) {
            Log.d(
                TAG,
                "clear: fromApp=$fromApp lastGesture=$lastGestureFromApp gestureFromApp=$gestureFromApp " +
                    "field=$fromAppFieldValue startFromApp=$fromAppStart runningTaskId=$runningTaskId " +
                    "pkg=$pkg taskId=$taskId",
            )
        }
    }

    /** Uses the last swipe gesture's running task: home task => the gesture started from desktop. */
    private fun gestureStateFromApp(): Boolean? {
        val loader = classLoader ?: return null
        val serviceClass = runCatching {
            Class.forName("com.hihonor.android.launcher.quickstep.TouchInteractionService", false, loader)
        }.getOrNull() ?: return null
        val gestureState = runCatching {
            serviceClass.getMethod("getGestureState").invoke(null)
        }.getOrNull() ?: return null
        val runningTask = invokeNoArg(gestureState, "getRunningTask") ?: return null
        val isHome = invokeNoArg(runningTask, "isHomeTask") as? Boolean ?: return null
        return !isHome
    }

    private fun invokeNoArg(target: Any, name: String): Any? {
        var current: Class<*>? = target.javaClass
        while (current != null) {
            val result = runCatching {
                val method = current.getDeclaredMethod(name).apply { isAccessible = true }
                method.invoke(target)
            }
            if (result.isSuccess) return result.getOrNull()
            current = current.superclass
        }
        return null
    }

    private fun markAnimationFinished() {
        synchronized(lock) {
            keptPackage = null
            animationDone = true
        }
        maybeReturnToApp()
    }

    private fun markCleanupFinished() {
        synchronized(lock) {
            cleanupDone = true
        }
        maybeReturnToApp()
    }

    private fun maybeReturnToApp() {
        val taskId: Int
        synchronized(lock) {
            if (!cleanupDone || !animationDone) return
            if (!FeatureFlags.keepRecentCurrentApp || !FeatureFlags.returnToCurrentApp) {
                pendingTaskId = -1
                return
            }
            taskId = pendingTaskId
            pendingTaskId = -1
        }
        if (taskId <= 0) return
        mainHandler.postDelayed({ launchTask(taskId) }, 120L)
    }

    private fun launchTask(taskId: Int) {
        if (!FeatureFlags.keepRecentCurrentApp || !FeatureFlags.returnToCurrentApp) return
        runCatching {
            val loader = classLoader ?: ClassLoader.getSystemClassLoader()
            val wrapper = Class.forName(
                "com.android.systemui.shared.system.ActivityManagerWrapper", false, loader,
            )
            val instance = wrapper.getMethod("getInstance").invoke(null)
            wrapper.getMethod(
                "startActivityFromRecents", Int::class.javaPrimitiveType, ActivityOptions::class.java,
            ).invoke(instance, taskId, null)
            Log.i(TAG, "returned to kept task $taskId")
        }.onFailure { Log.w(TAG, "return to kept app failed", it) }
    }

    private fun currentRecentTask(context: Context): android.app.ActivityManager.RecentTaskInfo? {
        val am = context.getSystemService(android.app.ActivityManager::class.java) ?: return null
        val tasks = runCatching {
            am.getRecentTasks(MAX_RECENT_TASKS, android.app.ActivityManager.RECENT_IGNORE_UNAVAILABLE)
        }.getOrNull() ?: return null
        for (task in tasks) {
            val pkg = taskPackage(task) ?: continue
            if (pkg == LAUNCHER_PACKAGE) continue
            return task
        }
        return null
    }

    private fun taskPackage(task: Any): String? = when (task) {
        is android.app.ActivityManager.RecentTaskInfo -> {
            task.baseActivity?.packageName
                ?: task.baseIntent?.component?.packageName
                ?: task.topActivity?.packageName
        }
        else -> runCatching { taskPackageMethod?.invoke(task) as? String }.getOrNull()
    }

    private fun taskViewPackage(taskView: Any?): String? {
        val task = taskView?.let { runCatching { taskField?.get(it) }.getOrNull() } ?: return null
        return taskPackageMethod?.let { runCatching { it.invoke(task) as? String }.getOrNull() }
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
