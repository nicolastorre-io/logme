package com.nicolastorreio.logme.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * The look of logme: ink on paper, like a printed logbook.
 *
 * - Two colors only, pure black and pure white. No grey, no accent: what is selected or important is
 *   inverted (ink block, paper text), what is secondary is smaller or lighter in weight, what is absent
 *   is an outline. The only softened tone is the one Material gives to disabled controls.
 * - Dark mode is the same page with ink and paper swapped.
 * - Everything is flat and square: 1dp ink rules and frames instead of shadows, tints and rounded cards.
 * - A serif for titles and figures, the system sans for everything else.
 *
 * Screens read colors from MaterialTheme.colorScheme only (onSurface = ink, surface = paper), so they
 * follow the mode without knowing about it.
 */

private val Black = Color(0xFF000000)
private val White = Color(0xFFFFFFFF)

private fun inkOnPaper(ink: Color, paper: Color, base: ColorScheme): ColorScheme = base.copy(
    primary = ink,
    onPrimary = paper,
    primaryContainer = ink,
    onPrimaryContainer = paper,
    inversePrimary = paper,
    secondary = ink,
    onSecondary = paper,
    secondaryContainer = ink,
    onSecondaryContainer = paper,
    tertiary = ink,
    onTertiary = paper,
    tertiaryContainer = ink,
    onTertiaryContainer = paper,
    background = paper,
    onBackground = ink,
    surface = paper,
    onSurface = ink,
    surfaceVariant = paper,
    onSurfaceVariant = ink,
    // Paper on paper: an elevated surface gets no tint.
    surfaceTint = paper,
    inverseSurface = ink,
    inverseOnSurface = paper,
    // An error is not a color here: it is shown as an inverted block (ErrorText).
    error = ink,
    onError = paper,
    errorContainer = ink,
    onErrorContainer = paper,
    outline = ink,
    outlineVariant = ink,
    scrim = Black,
    surfaceBright = paper,
    surfaceDim = paper,
    surfaceContainer = paper,
    surfaceContainerHigh = paper,
    surfaceContainerHighest = paper,
    surfaceContainerLow = paper,
    surfaceContainerLowest = paper,
)

private val LightColors = inkOnPaper(ink = Black, paper = White, base = lightColorScheme())
private val DarkColors = inkOnPaper(ink = White, paper = Black, base = darkColorScheme())

private val Square = RoundedCornerShape(0.dp)
private val LogmeShapes = Shapes(extraSmall = Square, small = Square, medium = Square, large = Square, extraLarge = Square)

private val LogmeTypography = Typography().run {
    val serif = FontFamily.Serif
    copy(
        displayMedium = displayMedium.copy(fontFamily = serif, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp),
        displaySmall = displaySmall.copy(fontFamily = serif, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineLarge = headlineLarge.copy(fontFamily = serif, fontWeight = FontWeight.Bold),
        headlineMedium = headlineMedium.copy(fontFamily = serif, fontWeight = FontWeight.Bold),
        headlineSmall = headlineSmall.copy(fontFamily = serif, fontWeight = FontWeight.Bold),
        titleLarge = titleLarge.copy(fontFamily = serif, fontWeight = FontWeight.Bold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
        // Section labels, written in capitals.
        titleSmall = titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.5.sp),
        // Buttons and chips.
        labelLarge = labelLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.3.sp),
    )
}

/** Width of every rule and frame. */
val Hairline = 1.dp

@Composable
fun LogmeTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        shapes = LogmeShapes,
        typography = LogmeTypography,
        content = content,
    )
}
