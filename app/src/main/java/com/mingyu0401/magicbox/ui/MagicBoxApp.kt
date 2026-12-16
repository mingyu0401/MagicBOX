package com.mingyu0401.magicbox.ui

import android.content.Context
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.mingyu0401.magicbox.ui.pages.FeatureApp
import com.mingyu0401.magicbox.ui.pages.FeatureAppPage
import com.mingyu0401.magicbox.ui.pages.FeaturesPage
import com.mingyu0401.magicbox.ui.pages.HomePage
import io.github.suqi8.coui.kmp.basic.LocalCouiCardShape
import io.github.suqi8.coui.kmp.basic.NavigationItem
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class MainTab { Features, Home, About }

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
    var featureApp by remember { mutableStateOf<FeatureApp?>(null) }
    var keepAdb by remember { mutableStateOf(ModulePrefs.keepAdbEnabled(context)) }
    var keepAdbOn by remember { mutableStateOf(ModulePrefs.keepAdbOn(context)) }
    var keepWireless by remember { mutableStateOf(ModulePrefs.keepWirelessEnabled(context)) }
    var keepRecent by remember { mutableStateOf(ModulePrefs.keepRecentCurrentApp(context)) }
    var returnToCurrentApp by remember { mutableStateOf(ModulePrefs.returnToCurrentAppEnabled(context)) }
    var doubleTapLock by remember { mutableStateOf(ModulePrefs.doubleTapLockEnabled(context)) }
    var usbDefaultMode by remember { mutableIntStateOf(ModulePrefs.usbDefaultMode(context)) }
    var refreshKey by remember { mutableIntStateOf(0) }

    val lifecycleOwner = context as? LifecycleOwner
    DisposableEffect(lifecycleOwner) {
        if (lifecycleOwner == null) return@DisposableEffect onDispose { }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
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
        keepAdb = ModulePrefs.keepAdbEnabled(context)
        keepAdbOn = ModulePrefs.keepAdbOn(context)
        keepWireless = ModulePrefs.keepWirelessEnabled(context)
        keepRecent = ModulePrefs.keepRecentCurrentApp(context)
        returnToCurrentApp = ModulePrefs.returnToCurrentAppEnabled(context)
        doubleTapLock = ModulePrefs.doubleTapLockEnabled(context)
        usbDefaultMode = ModulePrefs.usbDefaultMode(context)
    }

    val bottomPadding = BottomBarHostHeight

    AnimatedContent(
        targetState = featureApp,
        transitionSpec = {
            if (targetState != null) {
                (fadeIn(tween(220)) + scaleIn(tween(260), initialScale = 0.92f)) togetherWith
                    (fadeOut(tween(150)))
            } else {
                (fadeIn(tween(200)) + scaleIn(tween(240), initialScale = 0.98f)) togetherWith
                    (fadeOut(tween(180)) + scaleOut(tween(220), targetScale = 0.92f))
            }
        },
        label = "magicbox_feature_page",
    ) { app ->
        if (app != null) {
            BackHandler { featureApp = null }
            FeatureAppPage(
                app = app,
                bottomPadding = bottomPadding,
                onBack = { featureApp = null },
                keepAdb = keepAdb,
                keepAdbOn = keepAdbOn,
                keepWireless = keepWireless,
                keepRecent = keepRecent,
                returnToCurrentApp = returnToCurrentApp,
                doubleTapLock = doubleTapLock,
                usbDefaultMode = usbDefaultMode,
                onKeepAdbChange = { keepAdb = it; ModulePrefs.setKeepAdbEnabled(context, it) },
                onKeepAdbOnChange = { keepAdbOn = it; ModulePrefs.setKeepAdbOn(context, it) },
                onKeepWirelessChange = { keepWireless = it; ModulePrefs.setKeepWirelessEnabled(context, it) },
                onKeepRecentChange = { keepRecent = it; ModulePrefs.setKeepRecentCurrentApp(context, it) },
                onReturnToCurrentAppChange = { returnToCurrentApp = it; ModulePrefs.setReturnToCurrentAppEnabled(context, it) },
                onDoubleTapLockChange = { doubleTapLock = it; ModulePrefs.setDoubleTapLockEnabled(context, it) },
                onUsbDefaultModeChange = { usbDefaultMode = it; ModulePrefs.setUsbDefaultMode(context, it) },
            )
        } else {
            MainTabsContent(
                background = background,
                bottomPadding = bottomPadding,
                refreshKey = refreshKey,
                onRefreshKeyChange = { refreshKey = it },
                onOpenFeatureApp = { featureApp = it },
            )
        }
    }
}

@Composable
private fun MainTabsContent(
    background: androidx.compose.ui.graphics.Color,
    bottomPadding: androidx.compose.ui.unit.Dp,
    refreshKey: Int,
    onRefreshKeyChange: (Int) -> Unit,
    onOpenFeatureApp: (FeatureApp) -> Unit,
) {
    val pagerState = rememberPagerState(initialPage = MainTab.Home.ordinal) { MainTab.entries.size }
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(MainTab.Home.ordinal) }

    LaunchedEffect(pagerState.currentPage) {
        selectedTab = pagerState.currentPage
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(background),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            when (MainTab.entries[page]) {
                MainTab.Home -> HomePage(bottomPadding = bottomPadding)
                MainTab.Features -> FeaturesPage(
                    bottomPadding = bottomPadding,
                    onOpen = onOpenFeatureApp,
                )
                MainTab.About -> AboutPage(bottomPadding = bottomPadding)
            }
        }

        val labels = listOf(
            stringResource(R.string.tab_features),
            stringResource(R.string.tab_home),
            stringResource(R.string.tab_about),
        )
        val selectedIcons = listOf(AppIcons.Widgets, AppIcons.HomeFilled, AppIcons.InfoFilled)
        val unselectedIcons = listOf(AppIcons.WidgetsOutline, AppIcons.HomeOutline, AppIcons.InfoOutline)
        val items = labels.mapIndexed { index, label ->
            NavigationItem(label = label, icon = selectedIcons[index])
        }
        ColorOs17BottomNavigationBar(
            items = items,
            selectedIndex = selectedTab,
            onItemSelected = { index ->
                if (index != selectedTab) {
                    selectedTab = index
                    onRefreshKeyChange(refreshKey + 1)
                    scope.launch {
                        val layoutInfo = pagerState.layoutInfo
                        val pageSize = layoutInfo.pageSize + layoutInfo.pageSpacing
                        val currentDistance =
                            index - pagerState.currentPage - pagerState.currentPageOffsetFraction
                        if (pageSize == 0) {
                            pagerState.scrollToPage(index)
                        } else {
                            val distance = abs(index - pagerState.currentPage).coerceAtLeast(2)
                            pagerState.animateScrollBy(
                                value = currentDistance * pageSize,
                                animationSpec = tween(
                                    durationMillis = 100 * distance + 100,
                                    easing = EaseInOut,
                                ),
                            )
                        }
                    }
                }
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
