package com.moodalarm.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    background       = NavyBg,
    surface          = NavySurface,
    surfaceVariant   = NavySurface2,
    primary          = Accent,
    onPrimary        = TextPrimary,
    secondary        = AccentPurple,
    onSecondary      = TextPrimary,
    onBackground     = TextPrimary,
    onSurface        = TextPrimary,
    outline          = OutlineFaint
)

@Composable
fun MoodAlarmTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography  = MoodAlarmTypography,
        content     = content
    )
}
