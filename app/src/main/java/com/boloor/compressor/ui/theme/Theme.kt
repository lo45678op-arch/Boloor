package com.boloor.compressor.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val GlassWhite = Color(0x9EFFFFFF)
val GlassWhiteStrong = Color(0xD6FFFFFF)
val GlassInputBg = Color(0x88FFFFFF)
val GlassBorder = Color(0xE0FFFFFF)

val TextDark = Color(0xFF0F172A)
val TextMuted = Color(0xFF475569)

val IndigoAccent = Color(0xFF4F46E5)
val SkyAccent = Color(0xFF0EA5E9)
val RoseAccent = Color(0xFFF43F5E)
val FuchsiaAccent = Color(0xFFD946EF)
val EmeraldAccent = Color(0xFF10B981)
val TealAccent = Color(0xFF14B8A6)
val AmberAccent = Color(0xFFF59E0B)

private val BoloorColorScheme = lightColorScheme(
    primary = IndigoAccent,
    secondary = SkyAccent,
    tertiary = EmeraldAccent,
    background = Color(0xFFE0F2FE),
    surface = GlassWhite,
    surfaceVariant = GlassInputBg,
    error = RoseAccent,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = TextDark,
    onSurface = TextDark,
    onSurfaceVariant = TextMuted
)

@Composable
fun BoloorTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BoloorColorScheme,
        content = content
    )
}
