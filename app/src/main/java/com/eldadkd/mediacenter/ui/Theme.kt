package com.eldadkd.mediacenter.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

/** Colours of the mockup: YouTube dark with a Yatse-like blue accent. */
object Palette {
    val Bg = Color(0xFF0F0F0F)
    val Player = Color(0xFF181818)
    val Surface = Color(0xFF212121)
    val Surface2 = Color(0xFF272727)
    val Field = Color(0xFF222222)
    val Line = Color(0xFF3A3A3A)
    val Text = Color(0xFFF1F1F1)
    val Muted = Color(0xFFAAAAAA)
    val Accent = Color(0xFF3EA6FF)
    val Danger = Color(0xFFFF8A80)
    val Ok = Color(0xFF2BB673)
}

@Composable
fun MediaCenterTheme(content: @Composable () -> Unit) {
    val colors = darkColorScheme(
        primary = Palette.Accent,
        onPrimary = Palette.Bg,
        background = Palette.Bg,
        onBackground = Palette.Text,
        surface = Palette.Surface,
        onSurface = Palette.Text,
        surfaceVariant = Palette.Surface2,
        onSurfaceVariant = Palette.Muted,
        surfaceContainer = Palette.Surface,
        surfaceContainerHigh = Palette.Surface2,
        surfaceContainerLow = Palette.Bg,
        outline = Palette.Line,
        error = Palette.Danger,
    )
    // Hebrew UI: right to left whatever the phone's language is.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = colors) {
            // No Surface at the root, so set the default icon/text colour here (it would be black otherwise).
            CompositionLocalProvider(LocalContentColor provides Palette.Text, content = content)
        }
    }
}
