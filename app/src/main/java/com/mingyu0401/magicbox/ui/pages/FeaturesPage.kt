package com.mingyu0401.magicbox.ui.pages

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mingyu0401.magicbox.R
import com.mingyu0401.magicbox.ui.FeatureLaunchOrigin
import com.mingyu0401.magicbox.ui.common.ColorOs17ConfirmDialog
import com.mingyu0401.magicbox.ui.common.ColorOsRefreshIconButton
import com.mingyu0401.magicbox.ui.common.ColorOsSearchSurface
import com.mingyu0401.magicbox.ui.common.ColorOsSwitch
import com.mingyu0401.magicbox.ui.common.SystemRestart
import com.mingyu0401.magicbox.ui.common.colorOsScrollEntrance
import com.mingyu0401.magicbox.ui.settings.SettingsCardRow
import com.mingyu0401.magicbox.ui.settings.SettingsDivider
import com.mingyu0401.magicbox.ui.settings.SettingsGroup
import com.mingyu0401.magicbox.ui.settings.SettingsPageSurface
import com.mingyu0401.magicbox.ui.settings.SettingsSection
import com.mingyu0401.magicbox.ui.settings.SettingsToggleRow
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Search
import io.github.suqi8.coui.kmp.theme.COUITheme
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class FeatureApp(val titleRes: Int, val iconPackages: List<String>) {
    System(R.string.feature_app_system_title, listOf("android")),
    SystemUi(R.string.feature_app_systemui_title, listOf("com.android.systemui")),
    Launcher(R.string.feature_app_launcher_title, listOf("com.hihonor.android.launcher")),
}

@Composable
fun FeaturesPage(
    bottomPadding: Dp,
    onOpen: (FeatureApp, FeatureLaunchOrigin?) -> Unit,
) {
    val searchState = rememberTextFieldState()
    val searchQuery = searchState.text.toString()
    SettingsPageSurface(
        title = stringResource(R.string.tab_features),
        bottomContentPadding = bottomPadding,
        scrollEntranceEnabled = true,
        actions = { RestartScopeActions() },
        modifier = Modifier.fillMaxSize(),
    ) {
        FeatureSearchBar(state = searchState)
        if (searchQuery.isNotBlank()) {
            FeatureSearchResults(query = searchQuery, onOpen = onOpen)
        } else {
            FeatureLauncherGrid(entries = FeatureApp.entries.toList(), onOpen = onOpen)
        }
    }
}

@Composable
private fun RestartScopeActions() {
    var showDialog by remember { mutableStateOf(false) }
    ColorOsRefreshIconButton(contentDescription = stringResource(R.string.restart_dialog_title)) {
        showDialog = true
    }
    RestartScopeDialog(show = showDialog, onDismiss = { showDialog = false })
}

@Composable
private fun RestartScopeDialog(show: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val launcherToast = stringResource(R.string.restart_launcher_toast)
    val systemUiToast = stringResource(R.string.restart_systemui_toast)
    var restartSystemUi by remember { mutableStateOf(true) }
    var restartLauncher by remember { mutableStateOf(true) }
    LaunchedEffect(show) {
        if (show) {
            restartSystemUi = true
            restartLauncher = true
        }
    }
    ColorOs17ConfirmDialog(
        show = show,
        title = stringResource(R.string.restart_dialog_title),
        summary = stringResource(R.string.restart_dialog_summary),
        negativeText = stringResource(R.string.restart_dialog_cancel),
        positiveText = stringResource(R.string.restart_dialog_confirm),
        onDismissRequest = onDismiss,
        onNegative = onDismiss,
        onPositive = {
            if (restartSystemUi) {
                SystemRestart.restart(context, SystemRestart.KEY_SYSTEMUI, systemUiToast)
            }
            if (restartLauncher) {
                SystemRestart.restart(context, SystemRestart.KEY_LAUNCHER, launcherToast)
            }
            onDismiss()
        },
        onDismissFinished = null,
        content = {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RestartScopeOption(
                    title = stringResource(R.string.restart_option_systemui),
                    checked = restartSystemUi,
                    onCheckedChange = { restartSystemUi = it },
                )
                RestartScopeOption(
                    title = stringResource(R.string.restart_option_launcher),
                    checked = restartLauncher,
                    onCheckedChange = { restartLauncher = it },
                )
            }
        },
    )
}

@Composable
private fun RestartScopeOption(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            fontSize = 14.sp,
            color = COUITheme.colorScheme.onSurface,
        )
        ColorOsSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun FeatureLauncherGrid(entries: List<FeatureApp>, onOpen: (FeatureApp, FeatureLaunchOrigin?) -> Unit) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        val columnCount = (maxWidth / 82.dp).toInt().coerceIn(2, 4)
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            entries.chunked(columnCount).forEach { rowEntries ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    rowEntries.forEach { entry ->
                        FeatureLauncherItem(
                            entry = entry,
                            onOpen = onOpen,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(columnCount - rowEntries.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureLauncherItem(
    entry: FeatureApp,
    onOpen: (FeatureApp, FeatureLaunchOrigin?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.85f else 1f,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "featureLauncherPress",
    )
    var hitBounds by remember { mutableStateOf(Rect.Zero) }
    var iconBounds by remember { mutableStateOf(Rect.Zero) }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .height(104.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .onGloballyPositioned { hitBounds = it.boundsInWindow() }
            .colorOsScrollEntrance(key = entry)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
            ) {
                val origin = FeatureLaunchOrigin(
                    left = iconBounds.left,
                    top = iconBounds.top,
                    width = iconBounds.width,
                    height = iconBounds.height,
                    restingLeft = iconBounds.left,
                    restingTop = iconBounds.top,
                    restingWidth = iconBounds.width,
                    restingHeight = iconBounds.height,
                    hitLeft = hitBounds.left,
                    hitTop = hitBounds.top,
                    hitWidth = hitBounds.width,
                    hitHeight = hitBounds.height,
                    pressScale = pressScale,
                )
                onOpen(entry, origin)
            }
            .padding(horizontal = 4.dp, vertical = 4.dp),
    ) {
        FeatureIcon(
            packageName = entry.iconPackages.firstOrNull().orEmpty(),
            modifier = Modifier.onGloballyPositioned { iconBounds = it.boundsInWindow() },
        )
        Text(
            text = stringResource(entry.titleRes),
            color = COUITheme.colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(top = 5.dp),
        )
    }
}

@Composable
internal fun FeatureIcon(
    packageName: String,
    containerSize: Dp = 62.dp,
    appIconSize: Dp = 54.dp,
    cornerRadius: Dp = 16.dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current.applicationContext
    val icon by produceState<ImageBitmap?>(initialValue = null, packageName) {
        value = withContext(Dispatchers.IO) { loadFeatureIcon(context, packageName) }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(containerSize),
    ) {
        if (icon != null) {
            Image(
                bitmap = icon!!,
                contentDescription = null,
                modifier = Modifier
                    .size(appIconSize)
                    .clip(RoundedCornerShape(cornerRadius)),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(appIconSize)
                    .clip(RoundedCornerShape(cornerRadius))
                    .then(Modifier),
            ) {
                Text(text = "", fontSize = 1.sp)
            }
        }
    }
}

private fun loadFeatureIcon(context: Context, packageName: String): ImageBitmap? = runCatching {
    val info = context.packageManager.getApplicationInfo(packageName, 0)
    val drawable = context.packageManager.getApplicationIcon(info)
    val targetPixels = (64f * context.resources.displayMetrics.density).toInt().coerceIn(128, 256)
    val bitmap = Bitmap.createBitmap(targetPixels, targetPixels, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    bitmap.asImageBitmap()
}.getOrNull()

@Composable
private fun FeatureSearchBar(state: TextFieldState) {
    val foreground = COUITheme.colorScheme.onSurface
    val dark = COUITheme.colorScheme.background.luminance() < 0.5f
    val neutral = if (dark) Color.White else Color.Black
    val hintColor = neutral.copy(alpha = 138f / 255f)
    val background = COUITheme.colorScheme.surfaceContainerHigh
    val accent = COUITheme.colorScheme.primary
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val interaction = remember { MutableInteractionSource() }
    var focused by remember { mutableStateOf(false) }
    val empty = state.text.isEmpty()
    val inputStyle = TextStyle(color = foreground, fontSize = 15.sp, lineHeight = 20.sp)

    ColorOsSearchSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .height(40.dp),
        background = background,
        focused = focused,
        editorEmpty = empty,
        trailingActionWidth = if (empty) 0.dp else 44.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxSize().clickable(
                interactionSource = interaction,
                indication = null,
            ) { if (!focused) focusRequester.requestFocus() else keyboard?.show() },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.width(4.dp))
            Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = COUIIcons.Search,
                    contentDescription = null,
                    tint = hintColor,
                    modifier = Modifier.size(20.dp),
                )
            }
            BasicTextField(
                state = state,
                modifier = Modifier.weight(1f).focusRequester(focusRequester).onFocusChanged {
                    focused = it.isFocused
                },
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle = inputStyle,
                cursorBrush = androidx.compose.ui.graphics.SolidColor(accent),
                keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                onKeyboardAction = { keyboard?.hide() },
                decorator = { field ->
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                        if (empty) Text(stringResource(R.string.feature_search_hint), style = inputStyle.copy(color = hintColor), maxLines = 1)
                        field()
                    }
                },
            )
            if (!empty) {
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier.size(36.dp).clickable { state.clearText() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("×", fontSize = 20.sp, color = hintColor)
                }
                Spacer(Modifier.width(4.dp))
            } else {
                Spacer(Modifier.width(16.dp))
            }
        }
    }
}

private data class FeatureSearchEntry(val titleRes: Int, val app: FeatureApp)

private val featureSearchEntries = listOf(
    FeatureSearchEntry(R.string.features_keep_title, FeatureApp.System),
    FeatureSearchEntry(R.string.features_keep_usb_state_title, FeatureApp.System),
    FeatureSearchEntry(R.string.features_usb_default_title, FeatureApp.System),
    FeatureSearchEntry(R.string.features_keep_wireless_title, FeatureApp.System),
    FeatureSearchEntry(R.string.features_keep_recent_title, FeatureApp.Launcher),
    FeatureSearchEntry(R.string.features_return_to_app_title, FeatureApp.Launcher),
    FeatureSearchEntry(R.string.features_double_tap_lock_title, FeatureApp.SystemUi),
)

@Composable
private fun FeatureSearchResults(query: String, onOpen: (FeatureApp, FeatureLaunchOrigin?) -> Unit) {
    val results = featureSearchEntries.filter {
        stringResource(it.titleRes).contains(query.trim(), ignoreCase = true)
    }
    SettingsSection(stringResource(R.string.feature_search_results, results.size))
    if (results.isEmpty()) {
        SettingsGroup {
            SettingsCardRow(
                title = stringResource(R.string.feature_search_empty),
                summary = stringResource(R.string.feature_search_empty_summary),
            )
        }
    } else {
        SettingsGroup {
            results.forEachIndexed { index, entry ->
                SettingsCardRow(
                    title = stringResource(entry.titleRes),
                    summary = stringResource(entry.app.titleRes),
                    showArrow = true,
                    onClick = { onOpen(entry.app, null) },
                    hasDividerAbove = index > 0,
                    hasDividerBelow = index < results.lastIndex,
                )
            }
        }
    }
}

@Composable
fun FeatureAppPage(
    app: FeatureApp,
    bottomPadding: Dp,
    onBack: () -> Unit,
    keepAdb: Boolean,
    keepAdbOn: Boolean,
    keepWireless: Boolean,
    keepRecent: Boolean,
    returnToCurrentApp: Boolean,
    doubleTapLock: Boolean,
    usbDefaultMode: Int,
    onKeepAdbChange: (Boolean) -> Unit,
    onKeepAdbOnChange: (Boolean) -> Unit,
    onKeepWirelessChange: (Boolean) -> Unit,
    onKeepRecentChange: (Boolean) -> Unit,
    onReturnToCurrentAppChange: (Boolean) -> Unit,
    onDoubleTapLockChange: (Boolean) -> Unit,
    onUsbDefaultModeChange: (Int) -> Unit,
) {
    SettingsPageSurface(
        title = stringResource(app.titleRes),
        showBack = true,
        onBack = onBack,
        bottomContentPadding = bottomPadding,
        modifier = Modifier.fillMaxSize(),
    ) {
        when (app) {
            FeatureApp.System -> SystemFeaturePage(
                keepAdb = keepAdb,
                keepAdbOn = keepAdbOn,
                keepWireless = keepWireless,
                usbDefaultMode = usbDefaultMode,
                onKeepAdbChange = onKeepAdbChange,
                onKeepAdbOnChange = onKeepAdbOnChange,
                onKeepWirelessChange = onKeepWirelessChange,
                onUsbDefaultModeChange = onUsbDefaultModeChange,
            )
            FeatureApp.SystemUi -> SystemUiFeaturePage(
                doubleTapLock = doubleTapLock,
                onDoubleTapLockChange = onDoubleTapLockChange,
            )
            FeatureApp.Launcher -> LauncherFeaturePage(
                keepRecent = keepRecent,
                returnToCurrentApp = returnToCurrentApp,
                onKeepRecentChange = onKeepRecentChange,
                onReturnToCurrentAppChange = onReturnToCurrentAppChange,
            )
        }
    }
}

@Composable
private fun SystemFeaturePage(
    keepAdb: Boolean,
    keepAdbOn: Boolean,
    keepWireless: Boolean,
    usbDefaultMode: Int,
    onKeepAdbChange: (Boolean) -> Unit,
    onKeepAdbOnChange: (Boolean) -> Unit,
    onKeepWirelessChange: (Boolean) -> Unit,
    onUsbDefaultModeChange: (Int) -> Unit,
) {
    var usbModeExpanded by remember { mutableStateOf(false) }
    val usbModeLabels = listOf(
        stringResource(R.string.usb_mode_charge),
        stringResource(R.string.usb_mode_ptp),
        stringResource(R.string.usb_mode_mtp),
    )
    val usbModeLabel = usbModeLabels.getOrElse(usbDefaultMode) { usbModeLabels[0] }

    SettingsSection(stringResource(R.string.features_usb_section))
    SettingsGroup {
        SettingsToggleRow(
            title = stringResource(R.string.features_keep_title),
            summary = stringResource(R.string.features_keep_summary),
            checked = keepAdb,
            onCheckedChange = onKeepAdbChange,
        )
        if (keepAdb) {
            SettingsDivider()
            SettingsToggleRow(
                title = stringResource(R.string.features_keep_usb_state_title),
                summary = stringResource(R.string.features_keep_usb_state_summary),
                checked = keepAdbOn,
                onCheckedChange = onKeepAdbOnChange,
            )
        }
        SettingsDivider()
        SettingsCardRow(
            title = stringResource(R.string.features_usb_default_title),
            summary = stringResource(R.string.features_usb_default_summary),
            trailing = usbModeLabel,
            showExpandArrow = true,
            expandArrowExpanded = usbModeExpanded,
            onClick = { usbModeExpanded = !usbModeExpanded },
        )
        if (usbModeExpanded) {
            usbModeLabels.forEachIndexed { index, label ->
                SettingsDivider()
                SettingsCardRow(
                    title = label,
                    summary = "",
                    trailing = if (usbDefaultMode == index) stringResource(R.string.usb_mode_current) else null,
                    onClick = { onUsbDefaultModeChange(index) },
                )
            }
        }
    }

    SettingsSection(stringResource(R.string.features_wireless_section))
    SettingsGroup {
        SettingsToggleRow(
            title = stringResource(R.string.features_keep_wireless_title),
            summary = stringResource(R.string.features_keep_wireless_summary),
            checked = keepWireless,
            onCheckedChange = onKeepWirelessChange,
        )
    }
}

@Composable
private fun SystemUiFeaturePage(
    doubleTapLock: Boolean,
    onDoubleTapLockChange: (Boolean) -> Unit,
) {
    SettingsSection(stringResource(R.string.features_statusbar_section))
    SettingsGroup {
        SettingsToggleRow(
            title = stringResource(R.string.features_double_tap_lock_title),
            summary = stringResource(R.string.features_double_tap_lock_summary),
            checked = doubleTapLock,
            onCheckedChange = onDoubleTapLockChange,
        )
    }
}

@Composable
private fun LauncherFeaturePage(
    keepRecent: Boolean,
    returnToCurrentApp: Boolean,
    onKeepRecentChange: (Boolean) -> Unit,
    onReturnToCurrentAppChange: (Boolean) -> Unit,
) {
    SettingsSection(stringResource(R.string.features_recents_section))
    SettingsGroup {
        SettingsToggleRow(
            title = stringResource(R.string.features_keep_recent_title),
            summary = stringResource(R.string.features_keep_recent_summary),
            checked = keepRecent,
            onCheckedChange = onKeepRecentChange,
        )
        if (keepRecent) {
            SettingsDivider()
            SettingsToggleRow(
                title = stringResource(R.string.features_return_to_app_title),
                summary = stringResource(R.string.features_return_to_app_summary),
                checked = returnToCurrentApp,
                onCheckedChange = onReturnToCurrentAppChange,
            )
        }
    }
}
