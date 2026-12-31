package com.ashish.braviaremote.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

enum class AccentTheme(val id: String, val label: String, val color: Color) {
    BLUE("blue", "Blue", Color(0xFF3B82F6)),
    CRIMSON("crimson", "Red", Color(0xFFEF4444)),
    EMERALD("emerald", "Green", Color(0xFF10B981)),
    VIOLET("violet", "Violet", Color(0xFF8B5CF6)),
    AMBER("amber", "Amber", Color(0xFFF59E0B)),
    CYAN("cyan", "Cyan", Color(0xFF06B6D4));

    companion object {
        fun fromId(id: String): AccentTheme =
            entries.firstOrNull { it.id == id } ?: BLUE
    }
}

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
    var Accent by mutableStateOf(AccentTheme.BLUE.color)
        private set
    var AccentSoft by mutableStateOf(AccentTheme.BLUE.color.copy(alpha = 0.16f))
        private set
    val Ok = Color(0xFF22C55E)
    val Warn = Color(0xFFF59E0B)
    val Danger = Color(0xFFEF4444)

    fun applyTheme(theme: AccentTheme) {
        Accent = theme.color
        AccentSoft = theme.color.copy(alpha = 0.16f)
    }
}

@Composable
fun BraviaRemoteTheme(content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = BraviaColors.Accent,
        secondary = BraviaColors.Ok,
        background = BraviaColors.Bg,
        surface = BraviaColors.Card,
        onPrimary = Color.White,
        onBackground = BraviaColors.Text,
        onSurface = BraviaColors.Text,
    )
    MaterialTheme(
        colorScheme = scheme,
        content = content
    )
}
