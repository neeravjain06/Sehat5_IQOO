package com.team1032.sehat5.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Brand palette (CLAUDE.md). Lemon is an accent only. Fonts (Domine, Nunito Sans) come on Day 1.
object Brand {
    val Navy = Color(0xFF0F2340)
    val Glacier = Color(0xFFEAF3F9)
    val GlacierDeep = Color(0xFFD4E6F2)
    val Steel = Color(0xFF2E6290)
    val Slate = Color(0xFF34465F)
    val Snow = Color(0xFFF7FBFE)
    val Lemon = Color(0xFFF2E85C)
}

private val Colors = lightColorScheme(
    primary = Brand.Navy,
    onPrimary = Brand.Snow,
    secondary = Brand.Steel,
    onSecondary = Brand.Snow,
    tertiary = Brand.Lemon,
    onTertiary = Brand.Navy,
    background = Brand.Snow,
    onBackground = Brand.Navy,
    surface = Brand.Glacier,
    onSurface = Brand.Navy,
    surfaceVariant = Brand.GlacierDeep,
    onSurfaceVariant = Brand.Slate,
)

@Composable
fun Sehat5Theme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
