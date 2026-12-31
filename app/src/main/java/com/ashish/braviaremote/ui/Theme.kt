package com.ashish.braviaremote.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object BraviaColors {
    val Bg = Color(0xFF090B10)
    val ShellTop = Color(0xFF1A202D)
    val ShellBottom = Color(0xFF10141D)
    val Card = Color(0xFF151A25)
    val Surface = Color(0xFF1B2230)
    val Button = Color(0xFF232B3D)
    val ButtonPressed = Color(0xFF34405A)
    val Border = Color(0x19FFFFFF)
    val Text = Color(0xFFF2F5FA)
    val Muted = Color(0xFF8E9BB2)
    val Accent = Color(0xFF3B82F6)
    val AccentSoft = Color(0x283B82F6)
    val Ok = Color(0xFF22C55E)
    val Warn = Color(0xFFF59E0B)
    val Danger = Color(0xFFEF4444)
}

private val BraviaColorScheme = darkColorScheme(
    primary = BraviaColors.Accent,
    secondary = BraviaColors.Ok,
    background = BraviaColors.Bg,
    surface = BraviaColors.Card,
    onPrimary = Color.White,
    onBackground = BraviaColors.Text,
    onSurface = BraviaColors.Text,
)

@Composable
fun BraviaRemoteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BraviaColorScheme,
        content = content
    )
}
