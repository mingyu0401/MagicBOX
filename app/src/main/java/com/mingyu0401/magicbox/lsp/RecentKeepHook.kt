package com.mingyu0401.magicbox.lsp

import android.util.Log
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule
import java.lang.reflect.Method

/**
 * Keeps the app you opened recents from being swept away by the "clear all" button.
 *
 * Two narrow hooks, and no list surgery:
 *  - [RecentTasks.removeAllVisibleTasks] only marks the clear as in flight and remembers which
 *    task must survive.
 *  - [RecentTasks.isVisibleRecentTask] answers "not visible" for that one task while the clear is
 *    running, so the framework's own removal loop skips it.
 *
 * Because the task is never removed and never re-inserted, recents ordering, persistence,
 * trimming and the per-task bookkeeping all keep running through untouched framework code.
 *
 * Which task survives: recents keeps its list in most-recent-first order and opening the panel
 * does not reorder it, so the head of the list is the app you came from. Walking from the head,
 * hitting the home task means recents was opened from the launcher and nothing is kept.
 */
internal object RecentKeepHook {
    private const val TAG = "MagicBOX-Recents"
    private const val ACTIVITY_TYPE_HOME = 2
    private const val ACTIVITY_TYPE_RECENTS = 3

    /** Task that must survive the clear currently in flight; null when nothing is kept. */
    @Volatile private var keptTask: Any? = null

    /**
     * Only the thread that is running the clear may see [keptTask]. Without this, a concurrent
     * getRecentTasks() between "mark" and "clear" would briefly hide the kept task from the UI.
     */
    @Volatile private var keptBy: Thread? = null

    private val activityTypeCache = HashMap<Class<*>, Method?>()

    fun install(module: XposedModule, classLoader: ClassLoader) {
        val recentTasks = Class.forName("com.android.server.wm.RecentTasks", false, classLoader)
        val taskClass = Class.forName("com.android.server.wm.Task", false, classLoader)

        val clearAll = recentTasks.getDeclaredMethod(
            "removeAllVisibleTasks", Int::class.javaPrimitiveType,
        )
        module.hook(clearAll).intercept(XposedInterface.Hooker { chain ->
            if (!FeatureFlags.keepRecentCurrentApp) return@Hooker chain.proceed()
            val self = chain.thisObject ?: return@Hooker chain.proceed()
            keptTask = runCatching { pickTaskToKeep(self) }.getOrNull()
            keptBy = Thread.currentThread()
            try {
                chain.proceed()
            } finally {
                keptTask = null
                keptBy = null
            }
        })

        val isVisible = recentTasks.getDeclaredMethod("isVisibleRecentTask", taskClass)
        module.hook(isVisible).intercept(XposedInterface.Hooker { chain ->
            val kept = keptTask
            if (kept != null && keptBy === Thread.currentThread() && kept === chain.getArg(0)) {
                return@Hooker false
            }
            chain.proceed()
        })

        Log.i(TAG, "hooked RecentTasks.removeAllVisibleTasks + isVisibleRecentTask")
    }

    private fun pickTaskToKeep(recentTasks: Any): Any? {
        val tasks = readField(recentTasks, "mTasks") as? List<*> ?: return null
        for (task in tasks) {
            if (task == null) continue
            when (activityType(task)) {
                ACTIVITY_TYPE_HOME -> return null // came from the launcher; nothing to keep
                ACTIVITY_TYPE_RECENTS -> continue // the panel itself is never a candidate
                else -> return task
            }
        }
        return null
    }

    private fun activityType(task: Any): Int {
        val method = activityTypeCache.getOrPut(task.javaClass) {
            runCatching { task.javaClass.getMethod("getActivityType") }.getOrNull()
        } ?: return -1
        return runCatching { method.invoke(task) as Int }.getOrDefault(-1)
    }

    private fun readField(target: Any, name: String): Any? {
        var type: Class<*>? = target.javaClass
        while (type != null) {
            runCatching {
                val field = type.getDeclaredField(name)
                field.isAccessible = true
                return field.get(target)
            }
            type = type.superclass
        }
        return null
    }
}