package com.mingyu0401.magicbox.lsp

import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.util.Log
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule
import java.lang.reflect.Field
import java.lang.reflect.Method

/**
 * Keeps the app at the head of recents from being swept away by MagicOS' "clear all".
 *
 * The launcher's clear-all does not call IActivityTaskManager.removeAllVisibleRecentTasks(): it
 * broadcasts com.hihonor.systemmanager.action.REQUEST_TRIM_ALL, which SystemManager turns into a
 * MultiTaskManagerService.requestAppCleanWithCallback() call. The framework then runs
 * HsmClean.clean() on the MTM handler thread, and the packages in its AppCleanParam are
 * force-stopped / have their tasks removed.
 *
 * One hook: [HsmClean.clean]. Before the framework's clean runs, the AppCleanInfo entry for the
 * first recent task (which is the app the user came from) is dropped from the param, so the
 * framework's own clean loop never sees it and leaves its process and task untouched.
 */
internal object RecentKeepHook {
    private const val TAG = "MagicBOX-Recents"
    private const val ACTION_CLEAN_ALL = 0
    private const val MAX_RECENT_TASKS = 21
    private const val LAUNCHER_PACKAGE = "com.hihonor.android.launcher"
    const val FROM_HOME_KEY = "magicbox_recents_from_home"

    private var paramField: Field? = null
    private var contextField: Field? = null
    private var getAction: Method? = null
    private var getInfoList: Method? = null
    private var infoPkgName: Method? = null

    fun install(module: XposedModule, classLoader: ClassLoader) {
        if (!FeatureFlags.keepRecentCurrentApp) {
            Log.i(TAG, "feature disabled; hook not installed")
            return
        }
        val hsmClean = loadClass("com.android.server.mtm.iaware.appmng.appclean.HsmClean", classLoader)
        val cleanParam = loadClass("android.app.mtm.iaware.appmng.AppCleanParam", classLoader)
        val cleanInfo = loadClass("android.app.mtm.iaware.appmng.AppCleanParam\$AppCleanInfo", classLoader)

        paramField = hsmClean.getDeclaredField("mParam").apply { isAccessible = true }
        contextField = findField(hsmClean, "mContext")?.apply { isAccessible = true }
        getAction = cleanParam.getMethod("getAction")
        getInfoList = cleanParam.getMethod("getAppCleanInfoList")
        infoPkgName = cleanInfo.getMethod("getPkgName")

        val clean = hsmClean.getDeclaredMethod("clean")
        module.hook(clean).intercept(XposedInterface.Hooker { chain ->
            if (!FeatureFlags.keepRecentCurrentApp) return@Hooker chain.proceed()
            val self = chain.thisObject
            if (self != null) {
                runCatching { filterKeptApp(self) }
                    .onFailure { Log.w(TAG, "keep current app failed", it) }
            }
            chain.proceed()
        })
        Log.i(TAG, "hooked HsmClean.clean")
    }

    private fun filterKeptApp(hsmClean: Any) {
        val param = paramField?.get(hsmClean) ?: return
        val action = getAction?.invoke(param) as? Int
        if (action != ACTION_CLEAN_ALL) return
        val infos = getInfoList?.invoke(param) as? List<*> ?: return
        if (infos.isEmpty()) return

        val packages = HashSet<String>()
        for (info in infos) {
            val pkg = info?.let { infoPkgName?.invoke(it) as? String }
            if (!pkg.isNullOrEmpty()) packages.add(pkg)
        }
        if (packages.isEmpty()) return

        val context = contextField?.get(hsmClean) as? Context ?: return
        val fromHome = runCatching {
            Settings.Secure.getInt(context.contentResolver, FROM_HOME_KEY, 0) == 1
        }.getOrDefault(false)
        if (fromHome) {
            if (Log.isLoggable(TAG, Log.DEBUG)) Log.d(TAG, "clear-all from home: native clean")
            return
        }
        val keptPackage = pickCurrentPackage(context) ?: return
        if (keptPackage !in packages) {
            // Current app is protected/locked natively; leave the clean list untouched so the
            // next app in recents is not accidentally kept instead.
            if (Log.isLoggable(TAG, Log.DEBUG)) Log.d(TAG, "keep skipped: $keptPackage not in clean list")
            return
        }
        val removed = removePackage(param, infos, keptPackage)
        if (Log.isLoggable(TAG, Log.DEBUG)) {
            Log.d(TAG, "clear-all: keep=$keptPackage removed=$removed")
        }
    }

    /** Package of the first visible recent task (the app the user came from). */
    private fun pickCurrentPackage(context: Context): String? {
        val am = context.getSystemService(ActivityManager::class.java) ?: return null
        val tasks = runCatching {
            am.getRecentTasks(MAX_RECENT_TASKS, ActivityManager.RECENT_IGNORE_UNAVAILABLE)
        }.getOrNull() ?: return null
        for (task in tasks) {
            val pkg = taskPackage(task) ?: continue
            if (pkg == LAUNCHER_PACKAGE) continue
            return pkg
        }
        return null
    }

    private fun taskPackage(task: ActivityManager.RecentTaskInfo): String? {
        val component = task.baseIntent?.component ?: runCatching {
            task.javaClass.getField("baseActivity").get(task) as? ComponentName
        }.getOrNull()
        return component?.packageName ?: runCatching {
            task.topActivity?.packageName
        }.getOrNull()
    }

    private fun removePackage(param: Any, infos: List<*>, pkg: String): Boolean {
        val mutable = infos as? MutableList<Any?>
        if (mutable != null) {
            val removed = runCatching {
                mutable.removeAll { infoPkgName?.invoke(it) == pkg }
            }.getOrDefault(false)
            if (removed) return true
        }
        val filtered = infos.filter { infoPkgName?.invoke(it) != pkg }
        if (filtered.size == infos.size) return false
        return replaceList(param, infos, ArrayList(filtered))
    }

    /** Fallback for an unmodifiable list: swap the field holding it for a mutable copy. */
    private fun replaceList(param: Any, original: Any, replacement: Any): Boolean {
        var type: Class<*>? = param.javaClass
        while (type != null) {
            for (field in type.declaredFields) {
                val replaced = runCatching {
                    field.isAccessible = true
                    if (field.get(param) === original) {
                        field.set(param, replacement)
                        true
                    } else {
                        false
                    }
                }.getOrDefault(false)
                if (replaced) return true
            }
            type = type.superclass
        }
        return false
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
