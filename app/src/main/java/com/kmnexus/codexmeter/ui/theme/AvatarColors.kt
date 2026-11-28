package com.kmnexus.codexmeter.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

@Composable
@ReadOnlyComposable
internal fun avatarColor(key: String): Color {
    val colors = listOf(CodexMeterTheme.colors.accent, CodexMeterTheme.colors.secondary, CodexMeterTheme.colors.warning)
    return colors[Math.floorMod(key.hashCode(), colors.size)]
}

@Composable
@ReadOnlyComposable
internal fun avatarInitialColor(): Color =
    if (CodexMeterTheme.colors.isDark) CodexMeterTheme.colors.neutral else Color.White
