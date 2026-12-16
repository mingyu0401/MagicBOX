package com.mingyu0401.magicbox.ui.pages

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mingyu0401.magicbox.R
import com.mingyu0401.magicbox.data.ModulePrefs
import com.mingyu0401.magicbox.ui.common.AppUiTokens
import com.mingyu0401.magicbox.ui.common.SystemRestartButtons
import com.mingyu0401.magicbox.ui.common.rememberAppVersionName
import com.mingyu0401.magicbox.ui.settings.SettingsDivider
import com.mingyu0401.magicbox.ui.settings.SettingsGroup
import com.mingyu0401.magicbox.ui.settings.SettingsSection
import com.mingyu0401.magicbox.ui.settings.SettingsToggleRow
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.couiCardSurface
import io.github.suqi8.coui.kmp.theme.COUITheme

@Composable
fun HomePage(
    keepAdb: Boolean,
    keepAdbOn: Boolean,
    keepWireless: Boolean,
    keepRecent: Boolean,
    doubleTapLock: Boolean,
    adbEnabled: Boolean,
    wirelessEnabled: Boolean,
    wirelessPort: Int,
    onKeepAdbChange: (Boolean) -> Unit,
    onKeepAdbOnChange: (Boolean) -> Unit,
    bottomPadding: Dp,
) {
    val framework by ModulePrefs.state.collectAsState()
    val version = rememberAppVersionName()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        SystemRestartButtons(modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = bottomPadding + 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HeroCard(version)
            SettingsSection(stringResource(R.string.home_status_title))
        SettingsGroup {
            StatusRow(
                title = stringResource(R.string.home_status_lsposed),
                value = framework.frameworkName ?: stringResource(R.string.home_disconnected),
            )
            SettingsDivider()
            StatusRow(
                title = stringResource(R.string.home_status_scope),
                value = if (framework.hasSystemScope) stringResource(R.string.home_granted)
                else stringResource(R.string.home_not_granted),
            )
            SettingsDivider()
            StatusRow(
                title = stringResource(R.string.home_status_scope_systemui),
                value = if (framework.hasSystemUiScope) stringResource(R.string.home_granted)
                else stringResource(R.string.home_not_granted),
            )
            SettingsDivider()
            StatusRow(
                title = stringResource(R.string.home_status_adb),
                value = if (adbEnabled) stringResource(R.string.home_adb_on)
                else stringResource(R.string.home_adb_off),
            )
            SettingsDivider()
            StatusRow(
                title = stringResource(R.string.home_status_wireless),
                value = if (wirelessEnabled) stringResource(R.string.home_adb_on)
                else stringResource(R.string.home_adb_off),
            )
            SettingsDivider()
            StatusRow(
                title = stringResource(R.string.home_status_wireless_port),
                value = if (wirelessPort > 0) wirelessPort.toString()
                else stringResource(R.string.home_port_none),
            )
            SettingsDivider()
            StatusRow(
                title = stringResource(R.string.home_status_keep),
                value = when {
                    !keepAdb -> stringResource(R.string.home_off)
                    keepAdbOn -> stringResource(R.string.home_keep_adb_on)
                    else -> stringResource(R.string.home_keep_adb_off)
                },
            )
            SettingsDivider()
            StatusRow(
                title = stringResource(R.string.home_status_keep_wireless),
                value = if (keepWireless) stringResource(R.string.home_on) else stringResource(R.string.home_off),
            )
            SettingsDivider()
            StatusRow(
                title = stringResource(R.string.home_status_keep_recent),
                value = if (keepRecent) stringResource(R.string.home_on) else stringResource(R.string.home_off),
            )
            SettingsDivider()
            StatusRow(
                title = stringResource(R.string.home_status_double_tap_lock),
                value = if (doubleTapLock) stringResource(R.string.home_on) else stringResource(R.string.home_off),
            )
        }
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
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = AppUiTokens.PreferenceCardCornerRadius,
            preferenceGroup = true,
        ) {
            Text(
                text = stringResource(R.string.home_tip),
                modifier = Modifier.padding(16.dp),
                fontSize = COUITheme.textStyles.body2.fontSize,
                color = COUITheme.colorScheme.onSurfaceVariantSummary,
                lineHeight = 20.sp,
            )
        }
        }
    }
}

@Composable
private fun HeroCard(version: String) {
    val dark = isSystemInDarkTheme()
    val color = if (dark) Color(0xFF2E5FA8) else Color(0xFF147DF5)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1128f / 430f)
            .couiCardSurface(
                color = color,
                cornerRadius = AppUiTokens.PreferenceCardCornerRadius,
                preferenceGroup = true,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = stringResource(R.string.app_name),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 32.sp,
                maxLines = 1,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.home_hero_version, version),
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 15.sp,
                maxLines = 1,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "MagicOS 11 · LSPosed",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 15.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun StatusRow(title: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            fontSize = 16.sp,
            color = COUITheme.colorScheme.onSurface,
        )
        Text(
            text = value,
            fontSize = 15.sp,
            color = COUITheme.colorScheme.onSurfaceVariantActions,
        )
    }
}