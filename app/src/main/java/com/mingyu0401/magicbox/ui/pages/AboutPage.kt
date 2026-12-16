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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mingyu0401.magicbox.R
import com.mingyu0401.magicbox.ui.common.rememberAppVersionName
import com.mingyu0401.magicbox.ui.settings.SettingsCardRow
import com.mingyu0401.magicbox.ui.settings.SettingsDivider
import com.mingyu0401.magicbox.ui.settings.SettingsGroup
import com.mingyu0401.magicbox.ui.settings.SettingsSection

@Composable
fun AboutPage(bottomPadding: Dp) {
    val version = rememberAppVersionName()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = bottomPadding + 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsSection(stringResource(R.string.tab_about))
        SettingsGroup {
            SettingsCardRow(
                title = stringResource(R.string.about_device),
                summary = stringResource(R.string.about_device_value),
            )
            SettingsDivider()
            SettingsCardRow(
                title = stringResource(R.string.about_author),
                summary = stringResource(R.string.about_author_value),
            )
            SettingsDivider()
            SettingsCardRow(
                title = stringResource(R.string.about_github),
                summary = "github.com/mingyu0401",
            )
            SettingsDivider()
            SettingsCardRow(
                title = stringResource(R.string.about_version),
                summary = version,
            )
            SettingsDivider()
            SettingsCardRow(
                title = stringResource(R.string.about_license),
                summary = stringResource(R.string.about_license_value),
            )
        }

        SettingsSection(stringResource(R.string.about_credits_section))
        SettingsGroup {
            SettingsCardRow(
                title = stringResource(R.string.about_ui_credit_title),
                summary = stringResource(R.string.about_ui_credit_summary),
            )
        }
    }
}
