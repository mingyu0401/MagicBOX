package com.mingyu0401.magicbox.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.delay

/** Highlight used when a feature page is opened from search; kept for parity with the UI design. */
internal class FeatureSpotlightState {
    var targetTitle by mutableStateOf<String?>(null)
        private set

    fun show(title: String) { targetTitle = title }
    fun clear(expected: String) { if (targetTitle === expected) targetTitle = null }
}

internal val LocalFeatureSpotlight = androidx.compose.runtime.staticCompositionLocalOf<FeatureSpotlightState?> { null }

@Composable
internal fun featureSpotlightModifier(title: String): Modifier {
    val state = LocalFeatureSpotlight.current ?: return Modifier
    val target = state.targetTitle ?: return Modifier
    if (target != title) return Modifier
    val strength = remember(target) { Animatable(0f) }
    var measured by remember(target) { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current
    val color = COUITheme.colorScheme.primary
    val radius = with(density) { 12.dp.toPx() }
    androidx.compose.runtime.LaunchedEffect(target, measured) {
        if (measured == IntSize.Zero) return@LaunchedEffect
        strength.animateTo(1f, tween(180))
        delay(900)
        strength.animateTo(0f, tween(650))
        state.clear(target)
    }
    return Modifier.onSizeChanged { measured = it }
        .drawBehind { drawRoundRect(color.copy(alpha = .16f * strength.value), cornerRadius = CornerRadius(radius)) }
}

@Suppress("unused")
private fun spotlightRect(size: IntSize, bottom: Float) = Rect(0f, 0f, size.width.toFloat(), size.height + bottom)
