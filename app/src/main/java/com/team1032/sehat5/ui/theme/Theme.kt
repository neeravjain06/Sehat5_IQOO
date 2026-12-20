package com.team1032.sehat5.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.team1032.sehat5.R
import com.team1032.sehat5.core.voice.Speaker

/**
 * Bridge for screens not yet reskinned: the old Brand names now read the live light/dark
 * [SehatColors], so every screen follows the theme. Each area drops these as it is reskinned.
 */
object Brand {
    val Navy @Composable get() = LocalSehatColors.current.heading
    val Glacier @Composable get() = LocalSehatColors.current.surface
    val GlacierDeep @Composable get() = LocalSehatColors.current.outline
    val Steel @Composable get() = LocalSehatColors.current.progress
    val Slate @Composable get() = LocalSehatColors.current.muted
    val Snow @Composable get() = LocalSehatColors.current.background
    val Lemon @Composable get() = LocalSehatColors.current.note
    val Watch @Composable get() = LocalSehatColors.current.accentPressed
    val Attention @Composable get() = LocalSehatColors.current.stop
    val Ok @Composable get() = LocalSehatColors.current.ok
}

/** Shorthand for the live colour set: `Sehat.colors.accent`. */
object Sehat {
    val colors: SehatColors @Composable get() = LocalSehatColors.current
}

// Variable fonts (bundled, OFL). Neither has Devanagari, so Hindi falls back to the system's Noto font.
private fun domine(w: Int) = Font(R.font.domine, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
private fun nunito(w: Int) = Font(R.font.nunito_sans, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

val Domine = FontFamily(domine(400), domine(700))
val NunitoSans = FontFamily(nunito(400), nunito(600), nunito(700), nunito(800))

// Three sizes only (UI_HANDOFF): key number 48, heading 32, everything else 24 (rule 7: never under 24sp).
private val Heading = TextStyle(fontFamily = Domine, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 40.sp, letterSpacing = (-0.3).sp)
private val Body = TextStyle(fontFamily = NunitoSans, fontWeight = FontWeight.Normal, fontSize = 24.sp, lineHeight = 32.sp)
private val Strong = Body.copy(fontWeight = FontWeight.ExtraBold)
private val ElderType = Typography(
    displayLarge = TextStyle(fontFamily = Domine, fontWeight = FontWeight.Bold, fontSize = 48.sp, lineHeight = 56.sp),
    headlineLarge = Heading,
    headlineMedium = Heading,
    titleLarge = Strong,
    titleMedium = Strong,
    bodyLarge = Body,
    bodyMedium = Body,
    labelLarge = Strong,
    // Never let a Material default (e.g. dialog titles use headlineSmall) fall back to a size under 24sp.
    displayMedium = TextStyle(fontFamily = Domine, fontWeight = FontWeight.Bold, fontSize = 48.sp, lineHeight = 56.sp),
    displaySmall = Heading,
    headlineSmall = Heading,
    titleSmall = Strong,
    bodySmall = Body,
    labelMedium = Strong,
    labelSmall = Strong,
)

private fun scheme(c: SehatColors, dark: Boolean) = (if (dark) darkColorScheme() else lightColorScheme()).copy(
    primary = c.heading, onPrimary = c.background,
    secondary = c.panel, onSecondary = c.onPanel,
    tertiary = c.accent, onTertiary = c.onAccent,
    background = c.background, onBackground = c.onBackground,
    surface = c.surface, onSurface = c.onBackground,
    surfaceVariant = c.chip, onSurfaceVariant = c.muted,
    surfaceContainerHigh = c.surface, surfaceContainerHighest = c.surface, surfaceContainer = c.surface,
    outline = c.outline, outlineVariant = c.outline,
    error = c.stop, onError = Color.White,
    scrim = c.scrim,
)

private val CardShape = RoundedCornerShape(24.dp)
private val ElderShapes = Shapes(small = CardShape, medium = CardShape, large = CardShape, extraLarge = CardShape)

/** The app's voice, available to every screen. Null in previews. */
val LocalSpeaker = staticCompositionLocalOf<Speaker?> { null }

/** [dark]: null follows the system; the pull cord on Home saves true/false (AppSettings.darkTheme). */
@Composable
fun SehatTheme(dark: Boolean? = null, content: @Composable () -> Unit) {
    val isDark = dark ?: isSystemInDarkTheme()
    val c = if (isDark) DarkSehatColors else LightSehatColors
    CompositionLocalProvider(LocalSehatColors provides c) {
        MaterialTheme(colorScheme = scheme(c, isDark), typography = ElderType, shapes = ElderShapes) {
            CompositionLocalProvider(LocalContentColor provides c.onBackground, content = content)
        }
    }
}
