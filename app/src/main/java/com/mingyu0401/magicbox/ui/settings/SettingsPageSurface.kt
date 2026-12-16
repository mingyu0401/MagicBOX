package com.mingyu0401.magicbox.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mingyu0401.magicbox.ui.common.ColorOs17DetailTopBar
import com.mingyu0401.magicbox.ui.common.ColorOsScrollEntranceHost
import com.mingyu0401.magicbox.ui.common.ColorOsTopBarButton
import com.mingyu0401.magicbox.ui.common.rememberColorOsScrollEntrance
import io.github.suqi8.coui.kmp.basic.COUIScrollBehavior
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.basic.TopAppBar
import io.github.suqi8.coui.kmp.basic.rememberTopAppBarState
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Back
import io.github.suqi8.coui.kmp.theme.COUITheme

@Composable
fun SettingsPageSurface(
    title: String,
    modifier: Modifier = Modifier,
    showBack: Boolean = false,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomContentPadding: Dp = 0.dp,
    contentScrollable: Boolean = true,
    scrollEntranceEnabled: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scrollState = rememberScrollState()
    val topAppBarState = rememberTopAppBarState()
    val scrollBehavior = COUIScrollBehavior(state = topAppBarState)
    val cardEntrance = rememberColorOsScrollEntrance(scrollState)
    val isDark = COUITheme.colorScheme.surface.luminance() < 0.5f
    val titleColor = if (isDark) Color(0xE6FFFFFF) else Color(0xE6000000)
    val spacedActions: @Composable RowScope.() -> Unit = {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            actions()
        }
    }
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = COUITheme.colorScheme.surface,
        popupHost = {},
        topBar = {
            if (showBack) {
                ColorOs17DetailTopBar(
                    title = title,
                    containerColor = COUITheme.colorScheme.surface,
                    titleColor = titleColor,
                    dividerColor = COUITheme.colorScheme.dividerLine,
                    showDivider = false,
                    scrollDistancePx = { (-topAppBarState.contentOffset).coerceAtLeast(0f) },
                    navigationIcon = {
                        ColorOsTopBarButton(onClick = { onBack?.invoke() }) {
                            Icon(
                                imageVector = COUIIcons.Back,
                                contentDescription = null,
                                tint = titleColor,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    },
                    actions = actions,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                TopAppBar(
                    title = title,
                    largeTitle = title,
                    scrollBehavior = scrollBehavior,
                    color = COUITheme.colorScheme.surface,
                    showDivider = true,
                    actions = spacedActions,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    ) { innerPadding ->
        ColorOsScrollEntranceHost(
            state = cardEntrance,
            enabled = scrollEntranceEnabled,
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .then(if (contentScrollable) Modifier.verticalScroll(scrollState) else Modifier)
                    .padding(
                        start = 0.dp,
                        top = innerPadding.calculateTopPadding() + 12.dp,
                        end = 0.dp,
                        bottom = maxOf(innerPadding.calculateBottomPadding(), bottomContentPadding) + 12.dp,
                    ),
                content = content,
            )
        }
    }
}
