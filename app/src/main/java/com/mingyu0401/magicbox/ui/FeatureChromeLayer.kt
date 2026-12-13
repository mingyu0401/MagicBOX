package com.mingyu0401.magicbox.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/** Bottom-bar content opacity shared with the navigation bar chrome. */
internal val LocalBottomBarContentOpacity = staticCompositionLocalOf<() -> Float> { { 1f } }

@Composable
internal fun C17StableChromeSceneLayer(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier.fillMaxSize()) {
        content()
    }
}
