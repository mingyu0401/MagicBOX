package com.mingyu0401.magicbox.ui

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.mingyu0401.magicbox.R
import com.mingyu0401.magicbox.data.ModulePrefs
import com.mingyu0401.magicbox.ui.common.AppIcons
import com.mingyu0401.magicbox.ui.common.ColorOs17AppTheme
import com.mingyu0401.magicbox.ui.common.ColorOs17CardShape
import com.mingyu0401.magicbox.ui.common.rememberMagicBoxThemeController
import com.mingyu0401.magicbox.ui.layout.BottomBarHostHeight
import com.mingyu0401.magicbox.ui.layout.ColorOs17BottomNavigationBar
import com.mingyu0401.magicbox.ui.pages.AboutPage
import com.mingyu0401.magicbox.ui.pages.FeaturesPage
import com.mingyu0401.magicbox.ui.pages.HomePage
import io.github.suqi8.coui.kmp.basic.LocalCouiCardShape
import io.github.suqi8.coui.kmp.basic.NavigationItem
import io.github.suqi8.coui.kmp.theme.COUITheme

private enum class Tab { Home, Features, About }

@Composable
fun MagicBoxApp() {
    val context = LocalContext.current
    val controller = rememberMagicBoxThemeController()
    COUITheme(controller = controller) {
        val darkIcons = COUITheme.colorScheme.surface.luminance() > 0.5f
        val activity = context as? android.app.Activity
        DisposableEffect(activity, darkIcons) {
            activity?.window?.let { window ->
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = darkIcons
                    isAppearanceLightNavigationBars = darkIcons
                }
            }
            onDispose { }
        }
        ColorOs17AppTheme(nativeAccent = true) {
            CompositionLocalProvider(LocalCouiCardShape provides ::ColorOs17CardShape) {
                MagicBoxRoot()
            }
        }
    }
}

@Composable
private fun MagicBoxRoot() {
    val context = LocalContext.current
    val background = COUITheme.colorScheme.background
    var tab by remember { mutableStateOf(Tab.Home) }
    var keepAdb by remember { mutableStateOf(ModulePrefs.keepAdbEnabled(context)) }
    var keepAdbOn by remember { mutableStateOf(ModulePrefs.keepAdbOn(context)) }
    var keepWireless by remember { mutableStateOf(ModulePrefs.keepWirelessEnabled(context)) }
    var keepRecent by remember { mutableStateOf(ModulePrefs.keepRecentCurrentApp(context)) }
    var returnToCurrentApp by remember { mutableStateOf(ModulePrefs.returnToCurrentAppEnabled(context)) }
    var doubleTapLock by remember { mutableStateOf(ModulePrefs.doubleTapLockEnabled(context)) }
    var usbDefaultMode by remember { mutableIntStateOf(ModulePrefs.usbDefaultMode(context)) }
    var adbEnabled by remember { mutableStateOf(readAdbEnabled(context)) }
    var wirelessEnabled by remember { mutableStateOf(readWirelessEnabled(context)) }
    var wirelessPort by remember { mutableStateOf(readWirelessPort(context)) }
    var refreshKey by remember { mutableIntStateOf(0) }

    val lifecycleOwner = context as? LifecycleOwner
    DisposableEffect(lifecycleOwner) {
        if (lifecycleOwner == null) return@DisposableEffect onDispose { }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                adbEnabled = readAdbEnabled(context)
                wirelessEnabled = readWirelessEnabled(context)
                wirelessPort = readWirelessPort(context)
                keepAdb = ModulePrefs.keepAdbEnabled(context)
                keepAdbOn = ModulePrefs.keepAdbOn(context)
                keepWireless = ModulePrefs.keepWirelessEnabled(context)
                keepRecent = ModulePrefs.keepRecentCurrentApp(context)
                returnToCurrentApp = ModulePrefs.returnToCurrentAppEnabled(context)
                doubleTapLock = ModulePrefs.doubleTapLockEnabled(context)
                usbDefaultMode = ModulePrefs.usbDefaultMode(context)
                ModulePrefs.sync()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(refreshKey) {
        adbEnabled = readAdbEnabled(context)
        wirelessEnabled = readWirelessEnabled(context)
        wirelessPort = readWirelessPort(context)
    }

    val onKeepAdbChange: (Boolean) -> Unit = {
        keepAdb = it
        ModulePrefs.setKeepAdbEnabled(context, it)
    }
    val onKeepAdbOnChange: (Boolean) -> Unit = {
        keepAdbOn = it
        ModulePrefs.setKeepAdbOn(context, it)
    }
    val onKeepWirelessChange: (Boolean) -> Unit = {
        keepWireless = it
        ModulePrefs.setKeepWirelessEnabled(context, it)
    }
    val onKeepRecentChange: (Boolean) -> Unit = {
        keepRecent = it
        ModulePrefs.setKeepRecentCurrentApp(context, it)
    }
    val onReturnToCurrentAppChange: (Boolean) -> Unit = {
        returnToCurrentApp = it
        ModulePrefs.setReturnToCurrentAppEnabled(context, it)
    }
    val onDoubleTapLockChange: (Boolean) -> Unit = {
        doubleTapLock = it
        ModulePrefs.setDoubleTapLockEnabled(context, it)
    }
    val onUsbDefaultModeChange: (Int) -> Unit = {
        usbDefaultMode = it
        ModulePrefs.setUsbDefaultMode(context, it)
    }
    val bottomPadding = BottomBarHostHeight

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(background),
    ) {
        when (tab) {
            Tab.Home -> HomePage(
                keepAdb = keepAdb,
                keepAdbOn = keepAdbOn,
                keepWireless = keepWireless,
                keepRecent = keepRecent,
                doubleTapLock = doubleTapLock,
                adbEnabled = adbEnabled,
                wirelessEnabled = wirelessEnabled,
                wirelessPort = wirelessPort,
                onKeepAdbChange = onKeepAdbChange,
                onKeepAdbOnChange = onKeepAdbOnChange,
                bottomPadding = bottomPadding,
            )
            Tab.Features -> FeaturesPage(
                keepAdb = keepAdb,
                keepAdbOn = keepAdbOn,
                keepWireless = keepWireless,
                keepRecent = keepRecent,
                returnToCurrentApp = returnToCurrentApp,
                doubleTapLock = doubleTapLock,
                usbDefaultMode = usbDefaultMode,
                onKeepAdbChange = onKeepAdbChange,
                onKeepAdbOnChange = onKeepAdbOnChange,
                onKeepWirelessChange = onKeepWirelessChange,
                onKeepRecentChange = onKeepRecentChange,
                onReturnToCurrentAppChange = onReturnToCurrentAppChange,
                onDoubleTapLockChange = onDoubleTapLockChange,
                onUsbDefaultModeChange = onUsbDefaultModeChange,
                onRequestScope = { ModulePrefs.requestSystemScope() },
                onRequestSystemUiScope = { ModulePrefs.requestSystemUiScope() },
                onRequestLauncherScope = { ModulePrefs.requestLauncherScope() },
                bottomPadding = bottomPadding,
            )
            Tab.About -> AboutPage(bottomPadding = bottomPadding)
        }

        val labels = listOf(
            stringResource(R.string.tab_home),
            stringResource(R.string.tab_features),
            stringResource(R.string.tab_about),
        )
        val selectedIcons = listOf(AppIcons.HomeFilled, AppIcons.Widgets, AppIcons.InfoFilled)
        val unselectedIcons = listOf(AppIcons.HomeOutline, AppIcons.WidgetsOutline, AppIcons.InfoOutline)
        val items = labels.mapIndexed { index, label ->
            NavigationItem(label = label, icon = selectedIcons[index])
        }
        ColorOs17BottomNavigationBar(
            items = items,
            selectedIndex = tab.ordinal,
            onItemSelected = { index ->
                tab = Tab.entries[index]
                refreshKey += 1
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars),
            selectedIcons = selectedIcons,
            unselectedIcons = unselectedIcons,
        )
    }
}

private fun readAdbEnabled(context: Context): Boolean = runCatching {
    Settings.Global.getInt(context.contentResolver, "adb_enabled", 0) == 1
}.getOrDefault(false)

private fun readWirelessEnabled(context: Context): Boolean = runCatching {
    Settings.Global.getInt(context.contentResolver, "adb_wifi_enabled", 0) == 1
}.getOrDefault(false)

/** Reads the wireless debugging port shared by the system hook, or -1 when unavailable. */
private fun readWirelessPort(context: Context): Int {
    if (!readWirelessEnabled(context)) return -1
    val shared = runCatching {
        Settings.Secure.getInt(context.contentResolver, "magicbox_adb_wifi_port", -1)
    }.getOrDefault(-1)
    if (shared > 0) return shared
    return runCatching {
        val type = Class.forName("android.os.SystemProperties")
        val value = type.getMethod("get", String::class.java, String::class.java)
            .invoke(null, "service.adb.tls.port", "-1") as String
        value.toIntOrNull() ?: -1
    }.getOrDefault(-1)
}