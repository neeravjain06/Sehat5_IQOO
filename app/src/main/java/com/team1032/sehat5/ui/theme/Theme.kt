package com.team1032.sehat5.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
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

// Brand palette (CLAUDE.md). Lemon is an accent only.
object Brand {
    val Navy = Color(0xFF0F2340)
    val Glacier = Color(0xFFEAF3F9)
    val GlacierDeep = Color(0xFFD4E6F2)
    val Steel = Color(0xFF2E6290)
    val Slate = Color(0xFF34465F)
    val Snow = Color(0xFFF7FBFE)
    val Lemon = Color(0xFFF2E85C)
    val Watch = Color(0xFFB26B00)
    val Attention = Color(0xFFB3261E)
    val Ok = Color(0xFF1E6B3A)
}

// Variable fonts (bundled, OFL). Neither has Devanagari, so Hindi falls back to the system's Noto font.
private fun domine(w: Int) = Font(R.font.domine, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
private fun nunito(w: Int) = Font(R.font.nunito_sans, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

val Domine = FontFamily(domine(400), domine(700))
val NunitoSans = FontFamily(nunito(400), nunito(600), nunito(700))

// Elder sizes: nothing a user must read is under 24sp (rule 7).
private val ElderType = Typography(
    displayLarge = TextStyle(fontFamily = Domine, fontWeight = FontWeight.Bold, fontSize = 48.sp, lineHeight = 56.sp),
    headlineLarge = TextStyle(fontFamily = Domine, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 44.sp),
    headlineMedium = TextStyle(fontFamily = Domine, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 38.sp),
    titleLarge = TextStyle(fontFamily = NunitoSans, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 34.sp),
    titleMedium = TextStyle(fontFamily = NunitoSans, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 32.sp),
    bodyLarge = TextStyle(fontFamily = NunitoSans, fontWeight = FontWeight.Normal, fontSize = 24.sp, lineHeight = 34.sp),
    bodyMedium = TextStyle(fontFamily = NunitoSans, fontWeight = FontWeight.Normal, fontSize = 24.sp, lineHeight = 32.sp),
    labelLarge = TextStyle(fontFamily = NunitoSans, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 30.sp),
)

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
    error = Brand.Attention,
)

/** The app's voice, available to every screen. Null in previews. */
val LocalSpeaker = staticCompositionLocalOf<Speaker?> { null }

@Composable
fun Sehat5Theme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = ElderType, content = content)
}
