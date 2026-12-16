package com.mingyu0401.magicbox.ui.pages

import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mingyu0401.magicbox.R
import com.mingyu0401.magicbox.data.ModulePrefs
import com.mingyu0401.magicbox.lsp.LspStatus
import com.mingyu0401.magicbox.ui.common.AppUiTokens
import com.mingyu0401.magicbox.ui.common.LspMissingScopesNotice
import com.mingyu0401.magicbox.ui.common.MagicBoxLogo
import com.mingyu0401.magicbox.ui.common.TwemojiFlagIcon
import com.mingyu0401.magicbox.ui.common.countryFlagRanges
import com.mingyu0401.magicbox.ui.common.lspStatusText
import com.mingyu0401.magicbox.ui.common.rememberAppVersionName
import com.mingyu0401.magicbox.ui.common.rememberCountryFlagGlyph
import com.mingyu0401.magicbox.ui.common.rememberHapticLongPress
import com.mingyu0401.magicbox.ui.settings.SettingsCardRow
import com.mingyu0401.magicbox.ui.settings.SettingsDivider
import com.mingyu0401.magicbox.ui.settings.SettingsGroup
import com.mingyu0401.magicbox.ui.settings.SettingsPageSurface
import com.mingyu0401.magicbox.ui.settings.SettingsRowTextContent
import com.mingyu0401.magicbox.ui.settings.SettingsSection
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.IconButton
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.couiCardSurface
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Close
import io.github.suqi8.coui.kmp.theme.COUITheme
import java.util.Locale
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun HomePage(bottomPadding: Dp) {
    val context = LocalContext.current
    val framework by ModulePrefs.state.collectAsState()
    val version = rememberAppVersionName()
    val deviceName = rememberDeviceMarketName()

    SettingsPageSurface(
        title = stringResource(R.string.tab_home),
        bottomContentPadding = bottomPadding,
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HomeSupportNotice()
            HomeHeroCard(version = version, deviceName = deviceName, status = framework.lspStatus)
            LspMissingScopesNotice(
                status = framework.lspStatus,
                missingScopes = framework.missingScopes,
            )
            HomeRuntimeStatusCards(framework)
            HomeInfoCard()
            HomeStatusSummary(framework)
        }
    }
}

@Composable
private fun HomeSupportNotice() {
    val context = LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences("home_notices", Context.MODE_PRIVATE)
    }
    var dismissed by remember(preferences) {
        mutableStateOf(preferences.getBoolean("magicbox_support_notice_dismissed", false))
    }
    if (dismissed) return

    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppUiTokens.PreferenceCardCornerRadius,
        preferenceGroup = true,
        insideMargin = PaddingValues(0.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, top = 20.dp, end = 8.dp, bottom = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.home_support_notice_title),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = COUITheme.colorScheme.onSurface,
                )
                Text(
                    stringResource(R.string.home_support_notice_summary),
                    fontSize = 14.sp,
                    color = COUITheme.colorScheme.onSurface.copy(alpha = 0.7f),
                )
            }
            IconButton(
                onClick = {
                    preferences.edit().putBoolean("magicbox_support_notice_dismissed", true).apply()
                    dismissed = true
                },
                backgroundColor = Color.Transparent,
            ) {
                Icon(
                    COUIIcons.Close,
                    contentDescription = stringResource(R.string.home_support_notice_dismiss),
                    modifier = Modifier.size(20.dp),
                    tint = COUITheme.colorScheme.onSurface.copy(alpha = 0.7f),
                )
            }
        }
    }
}

@Composable
private fun HomeHeroCard(version: String, deviceName: String, status: LspStatus) {
    val hapticLongPress = rememberHapticLongPress()
    val heroColor = when (status) {
        LspStatus.READY -> Color(0xFF147DF5)
        LspStatus.CHECKING -> Color(0xFF64758A)
        LspStatus.DISABLED, LspStatus.API_UNSUPPORTED -> Color(0xFFD9443F)
        else -> Color(0xFF64758A)
    }
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 520f),
        label = "home_hero_press_scale",
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1128f / 430f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .couiCardSurface(
                color = heroColor,
                cornerRadius = AppUiTokens.PreferenceCardCornerRadius,
                preferenceGroup = true,
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    val releasedBeforeLongPress = withTimeoutOrNull(800L) {
                        waitForUpOrCancellation()
                    }
                    if (releasedBeforeLongPress == null) {
                        hapticLongPress()
                        waitForUpOrCancellation()
                    }
                    pressed = false
                }
            },
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            MagicBoxLogo(
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 32.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.about_version_format, version),
                style = COUITheme.textStyles.title3,
                color = Color.White.copy(alpha = 0.92f),
                fontWeight = FontWeight.Normal,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = deviceName,
                style = COUITheme.textStyles.title3,
                color = Color.White.copy(alpha = 0.92f),
                fontWeight = FontWeight.Normal,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HomeRuntimeStatusCards(framework: ModulePrefs.FrameworkState) {
    val context = LocalContext.current
    val adbEnabled = readAdbEnabled(context)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RuntimeStatusCard(
            title = stringResource(R.string.home_status_adb),
            detail = if (adbEnabled) stringResource(R.string.home_adb_on) else stringResource(R.string.home_adb_off),
            modifier = Modifier.weight(1f).requiredHeight(90.dp),
        )
        RuntimeStatusCard(
            title = stringResource(R.string.home_status_lsp),
            detail = lspStatusText(framework.lspStatus, framework.frameworkVersionText, showChecking = false),
            modifier = Modifier.weight(1f).requiredHeight(90.dp),
        )
    }
}

@Composable
private fun RuntimeStatusCard(
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        cornerRadius = AppUiTokens.PreferenceCardCornerRadius,
        preferenceGroup = true,
        insideMargin = PaddingValues(14.dp),
    ) {
        Column {
            Text(
                text = title,
                style = COUITheme.textStyles.title3,
                color = COUITheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = detail,
                style = COUITheme.textStyles.body1,
                color = COUITheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HomeStatusSummary(framework: ModulePrefs.FrameworkState) {
    val context = LocalContext.current
    val wirelessEnabled = readWirelessEnabled(context)
    val wirelessPort = readWirelessPort(context)
    val keepAdb = ModulePrefs.keepAdbEnabled(context)
    val keepAdbOn = ModulePrefs.keepAdbOn(context)
    val keepWireless = ModulePrefs.keepWirelessEnabled(context)
    val keepRecent = ModulePrefs.keepRecentCurrentApp(context)
    val doubleTapLock = ModulePrefs.doubleTapLockEnabled(context)
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppUiTokens.PreferenceCardCornerRadius,
        preferenceGroup = true,
    ) {
        Column {
            StatusSummaryRow(
                title = stringResource(R.string.home_status_wireless),
                value = if (wirelessEnabled) stringResource(R.string.home_adb_on) else stringResource(R.string.home_adb_off),
            )
            SettingsDivider()
            StatusSummaryRow(
                title = stringResource(R.string.home_status_wireless_port),
                value = if (wirelessPort > 0) wirelessPort.toString() else stringResource(R.string.home_port_none),
            )
            SettingsDivider()
            StatusSummaryRow(
                title = stringResource(R.string.home_status_scope),
                value = if (framework.hasSystemScope) stringResource(R.string.home_granted) else stringResource(R.string.home_not_granted),
            )
            SettingsDivider()
            StatusSummaryRow(
                title = stringResource(R.string.home_status_scope_systemui),
                value = if (framework.hasSystemUiScope) stringResource(R.string.home_granted) else stringResource(R.string.home_not_granted),
            )
            SettingsDivider()
            StatusSummaryRow(
                title = stringResource(R.string.home_status_keep),
                value = when {
                    !keepAdb -> stringResource(R.string.home_off)
                    keepAdbOn -> stringResource(R.string.home_keep_adb_on)
                    else -> stringResource(R.string.home_keep_adb_off)
                },
            )
            SettingsDivider()
            StatusSummaryRow(
                title = stringResource(R.string.home_status_keep_wireless),
                value = if (keepWireless) stringResource(R.string.home_on) else stringResource(R.string.home_off),
            )
            SettingsDivider()
            StatusSummaryRow(
                title = stringResource(R.string.home_status_keep_recent),
                value = if (keepRecent) stringResource(R.string.home_on) else stringResource(R.string.home_off),
            )
            SettingsDivider()
            StatusSummaryRow(
                title = stringResource(R.string.home_status_double_tap_lock),
                value = if (doubleTapLock) stringResource(R.string.home_on) else stringResource(R.string.home_off),
            )
        }
    }
}

@Composable
private fun StatusSummaryRow(title: String, value: String) {
    SettingsCardRow(
        title = title,
        summary = "",
        trailing = value,
    )
}

@Composable
private fun HomeInfoCard() {
    val context = LocalContext.current
    val systemVersion = Build.DISPLAY.ifBlank { Build.VERSION.INCREMENTAL }
    val kernelVersion = remember {
        System.getProperty("os.version")?.lineSequence()?.firstOrNull()?.trim().orEmpty()
    }
    val regionText = remember(context) { detectHomeRegionText(context) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppUiTokens.PreferenceCardCornerRadius,
        preferenceGroup = true,
    ) {
        Column {
            HomeRegionRow(
                label = stringResource(R.string.home_info_region),
                value = regionText,
            )
            SettingsDivider()
            HomeAndroidApiRow(Build.VERSION.RELEASE, Build.VERSION.SDK_INT)
            SettingsDivider()
            HomeInfoBasicRow(
                label = stringResource(R.string.home_info_device_model),
                value = Build.MODEL,
            )
            SettingsDivider()
            HomeInfoBasicRow(
                label = stringResource(R.string.home_info_system_version),
                value = systemVersion,
            )
            SettingsDivider()
            HomeInfoBasicRow(
                label = stringResource(R.string.home_info_system_architecture),
                value = Build.SUPPORTED_ABIS.joinToString(" / ")
                    .ifBlank { stringResource(R.string.home_info_unknown) },
            )
            SettingsDivider()
            HomeInfoBasicRow(
                label = stringResource(R.string.home_info_system_fingerprint),
                value = Build.FINGERPRINT.ifBlank { stringResource(R.string.home_info_unknown) },
            )
            SettingsDivider()
            HomeInfoBasicRow(
                label = stringResource(R.string.home_info_kernel_version),
                value = kernelVersion.ifBlank { stringResource(R.string.home_info_unknown) },
            )
        }
    }
}

@Composable
private fun HomeRegionRow(label: String, value: String) {
    val range = remember(value) { countryFlagRanges(value).lastOrNull() }
    if (range == null) {
        HomeInfoBasicRow(label, value)
        return
    }
    val flag = value.substring(range.start, range.end)
    val summary = value.removeRange(range.start, range.end).trimEnd()
    val glyph = rememberCountryFlagGlyph(flag)
    HomeInfoTrailingArtworkRow(label, summary, glyph.aspectRatio) { TwemojiFlagIcon(glyph) }
}

@Composable
private fun HomeAndroidApiRow(release: String, sdkInt: Int) {
    val label = stringResource(R.string.home_info_android_api)
    val value = stringResource(R.string.home_dash_android_api_format, release, sdkInt)
    val artwork = androidEasterEggArtwork(sdkInt)
    if (artwork == null) {
        HomeInfoBasicRow(label, value)
    } else {
        HomeInfoTrailingArtworkRow(label, value, 1f) {
            Image(
                painterResource(artwork),
                stringResource(R.string.home_android_easter_egg, sdkInt - 20),
            )
        }
    }
}

@Composable
private fun HomeInfoTrailingArtworkRow(
    label: String,
    summary: String,
    aspectRatio: Float,
    artwork: @Composable () -> Unit,
) {
    BasicComponent {
        Layout(
            modifier = Modifier.fillMaxWidth(),
            content = {
                Column { SettingsRowTextContent(title = label, summary = summary) }
                artwork()
            },
        ) { measurables, constraints ->
            val gap = 16.dp.roundToPx().coerceAtMost(constraints.maxWidth)
            val maxArtworkEdge = (constraints.maxWidth - gap) / 3
            val text = measurables[0].measure(
                constraints.copy(minWidth = 0, minHeight = 0, maxWidth = constraints.maxWidth - maxArtworkEdge - gap),
            )
            val artworkEdge = minOf(text.height, maxArtworkEdge)
            val artworkWidth = minOf(artworkEdge, (artworkEdge * aspectRatio).toInt())
            val artworkHeight = minOf(artworkEdge, (artworkEdge / aspectRatio).toInt())
            val icon = measurables[1].measure(Constraints.fixed(artworkWidth, artworkHeight))
            layout(constraints.maxWidth, text.height) {
                text.placeRelative(0, 0)
                icon.placeRelative(constraints.maxWidth - icon.width, (text.height - icon.height) / 2)
            }
        }
    }
}

internal fun detectHomeRegionText(context: Context): String {
    val nvid = readHomeSystemProperty("ro.build.oplus_nv_id")?.trim()
    val nvidRegion = nvid?.let { mapOplusNvidRegion(context, it) }
    if (nvidRegion != null) return nvidRegion

    val propertyRegion = listOf(
        "ro.oplus.regionmark",
        "ro.oplus.region",
        "ro.vendor.oplus.regionmark",
        "persist.sys.oplus.region",
        "ro.product.locale.region",
    ).asSequence()
        .mapNotNull(::readHomeSystemProperty)
        .map(String::trim)
        .firstOrNull(String::isNotEmpty)
        ?.let(::normalizeHomeRegionCode)

    if (propertyRegion != null) {
        return formatHomeRegion(context, propertyRegion)
    }

    if (!nvid.isNullOrBlank() && !nvid.equals("null", ignoreCase = true)) {
        return "NV $nvid"
    }

    val localeRegion = context.resources.configuration.locales[0].country
        .ifBlank { "XX" }
        .uppercase(Locale.ROOT)
    return formatHomeRegion(context, localeRegion)
}

private fun mapOplusNvidRegion(context: Context, nvid: String): String? = when (nvid) {
    "10010111" -> formatHomeRegion(context, "CN")
    "00011010" -> formatHomeRegion(context, "TW")
    "00110111" -> formatHomeRegion(context, "RU")
    "01000100" -> formatHomeRegion(context, "GDPR_EU")
    "10001101" -> formatHomeRegion(context, "GDPR_EUROPE")
    "00011011" -> formatHomeRegion(context, "IN")
    "00110011" -> formatHomeRegion(context, "ID")
    "00111000" -> formatHomeRegion(context, "MY")
    "00111001" -> formatHomeRegion(context, "TH")
    "00111110" -> formatHomeRegion(context, "PH")
    "10000011" -> formatHomeRegion(context, "SA")
    "10011010" -> formatHomeRegion(context, "LATAM")
    "10011110" -> formatHomeRegion(context, "BR")
    "10100110" -> formatHomeRegion(context, "MEA")
    else -> null
}

private fun normalizeHomeRegionCode(raw: String): String? {
    val normalized = raw
        .replace('-', '_')
        .substringAfterLast('_')
        .uppercase(Locale.ROOT)
    val mapped = when (normalized) {
        "INDIA" -> "IN"
        "CHINA" -> "CN"
        "HONGKONG", "HONG_KONG" -> "HK"
        "TAIWAN" -> "TW"
        "GLOBAL", "ROW", "WW", "EUEX" -> "GLO"
        else -> normalized
    }
    return mapped.takeIf { code -> code.length in 2..3 && code.all { it in 'A'..'Z' } }
}

private fun formatHomeRegion(context: Context, code: String): String {
    val normalized = code.uppercase(Locale.ROOT)
    val locale = context.resources.configuration.locales[0].let {
        if (it.language == "ja" && it.country == "CN") Locale.TRADITIONAL_CHINESE else it
    }
    return when (normalized) {
        "GDPR_EU", "EU" -> "GDPR ${Locale.Builder().setRegion("EU").build().getDisplayCountry(locale)} 🇪🇺"
        "GDPR_EUROPE" -> "GDPR ${context.getString(R.string.home_region_europe)} 🇪🇺"
        "LATAM" -> "LATAM ${context.getString(R.string.home_region_latam)}"
        "MEA", "ME" -> "MEA ${context.getString(R.string.home_region_mea)}"
        "GLO", "GLOBAL" -> "GLO ${context.getString(R.string.home_region_global)} 🌐"
        else -> {
            val flag = regionalFlag(normalized)
            val country = if (normalized in Locale.getISOCountries())
                Locale.Builder().setRegion(normalized).build().getDisplayCountry(locale) else ""
            listOf(normalized, country, flag.orEmpty()).filter(String::isNotBlank).joinToString(" ")
        }
    }
}

private fun regionalFlag(code: String): String? {
    if (code.length != 2 || code.any { it !in 'A'..'Z' }) return null
    val builder = StringBuilder()
    code.forEach { letter ->
        builder.appendCodePoint(0x1F1E6 + (letter - 'A'))
    }
    return builder.toString()
}

fun readHomeSystemProperty(key: String): String? {
    return runCatching {
        Class.forName("android.os.SystemProperties")
            .getMethod("get", String::class.java, String::class.java)
            .invoke(null, key, "") as? String
    }.getOrNull()?.takeIf(String::isNotBlank)
}

@Composable
private fun HomeInfoBasicRow(label: String, value: String) {
    BasicComponent {
        SettingsRowTextContent(title = label, summary = value)
    }
}

@Composable
private fun rememberDeviceMarketName(): String = remember {
    readHomeSystemProperty("ro.vendor.oplus.market.name")?.trim()?.takeIf(String::isNotEmpty) ?: Build.MODEL
}

private fun readAdbEnabled(context: Context): Boolean = runCatching {
    Settings.Global.getInt(context.contentResolver, "adb_enabled", 0) == 1
}.getOrDefault(false)

private fun readWirelessEnabled(context: Context): Boolean = runCatching {
    Settings.Global.getInt(context.contentResolver, "adb_wifi_enabled", 0) == 1
}.getOrDefault(false)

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
