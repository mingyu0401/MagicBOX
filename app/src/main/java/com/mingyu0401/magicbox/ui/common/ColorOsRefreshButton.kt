package com.mingyu0401.magicbox.ui.common

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Refresh
import io.github.suqi8.coui.kmp.theme.COUITheme

@Composable
internal fun ColorOsRefreshIconButton(contentDescription: String, onClick: () -> Unit) {
    ColorOsTopBarButton(onClick = onClick) {
        Icon(
            imageVector = COUIIcons.Refresh,
            contentDescription = contentDescription,
            tint = COUITheme.colorScheme.onSurface,
            modifier = Modifier.size(24.dp),
        )
    }
}
