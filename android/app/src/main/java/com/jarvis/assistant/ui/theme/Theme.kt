package com.jarvis.assistant.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object JarvisColors {
    val Background = Color(0xFF05070D)
    val Surface = Color(0xFF0C1322)
    val SurfaceHigh = Color(0xFF132035)
    val Cyan = Color(0xFF00E5FF)
    val CyanSoft = Color(0xFF7FF3FF)
    val Blue = Color(0xFF2979FF)
    val Amber = Color(0xFFFFB300)
    val Violet = Color(0xFF8C7BFF)
    val TextPrimary = Color(0xFFE6F7FF)
    val TextMuted = Color(0xFF8FA7BF)
    val Danger = Color(0xFFFF5C6C)
}

private val scheme = darkColorScheme(
    primary = JarvisColors.Cyan,
    onPrimary = Color(0xFF00222A),
    primaryContainer = Color(0xFF00424F),
    onPrimaryContainer = JarvisColors.CyanSoft,
    secondary = JarvisColors.Blue,
    onSecondary = Color.White,
    tertiary = JarvisColors.Amber,
    background = JarvisColors.Background,
    onBackground = JarvisColors.TextPrimary,
    surface = JarvisColors.Surface,
    onSurface = JarvisColors.TextPrimary,
    surfaceVariant = JarvisColors.SurfaceHigh,
    onSurfaceVariant = JarvisColors.TextMuted,
    surfaceContainer = JarvisColors.Surface,
    surfaceContainerHigh = JarvisColors.SurfaceHigh,
    outline = Color(0xFF2A3C55),
    error = JarvisColors.Danger,
)

@Composable
fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, content = content)
}
