package com.mingyu0401.magicbox.ui.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mingyu0401.magicbox.R
import com.mingyu0401.magicbox.data.ModulePrefs
import com.mingyu0401.magicbox.ui.settings.SettingsCardRow
import com.mingyu0401.magicbox.ui.settings.SettingsDivider
import com.mingyu0401.magicbox.ui.settings.SettingsGroup
import com.mingyu0401.magicbox.ui.settings.SettingsSection
import com.mingyu0401.magicbox.ui.settings.SettingsToggleRow

@Composable
fun FeaturesPage(
    keepAdb: Boolean,
    onKeepAdbChange: (Boolean) -> Unit,
    onRequestScope: () -> Unit,
    bottomPadding: Dp,
) {
    val framework by ModulePrefs.state.collectAsState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = bottomPadding + 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsSection(stringResource(R.string.features_usb_section))
        SettingsGroup {
            SettingsToggleRow(
                title = stringResource(R.string.features_keep_title),
                summary = stringResource(R.string.features_keep_summary),
                checked = keepAdb,
                onCheckedChange = onKeepAdbChange,
            )
        }

        SettingsSection(stringResource(R.string.features_lsposed_section))
        SettingsGroup {
            SettingsCardRow(
                title = stringResource(R.string.features_scope_title),
                summary = stringResource(R.string.features_scope_summary),
                trailing = if (framework.hasSystemScope) stringResource(R.string.features_scope_granted)
                else stringResource(R.string.features_scope_request),
                showArrow = !framework.hasSystemScope,
                onClick = if (framework.hasSystemScope) null else onRequestScope,
            )
            SettingsDivider()
            SettingsCardRow(
                title = stringResource(R.string.home_status_lsposed),
                summary = framework.frameworkName ?: stringResource(R.string.home_disconnected),
                trailing = if (framework.apiVersion > 0) "API ${framework.apiVersion}" else null,
            )
        }
    }
}
