package com.krealoop.loopsmith.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp

private val KreaColors = darkColorScheme(
    primary = KreaPalette.Tan,
    onPrimary = Color(0xFF1A0B2E),
    primaryContainer = KreaPalette.SurfaceSoft,
    onPrimaryContainer = KreaPalette.TanLight,
    secondary = KreaPalette.TanLight,
    onSecondary = Color(0xFF1A0B2E),
    secondaryContainer = Color(0xFF2C1E3A),
    onSecondaryContainer = Color(0xFFE8D4F8),
    background = KreaPalette.Ink,
    onBackground = KreaPalette.Cream,
    surface = KreaPalette.Surface,
    onSurface = KreaPalette.Cream,
    surfaceVariant = KreaPalette.SurfaceSoft,
    onSurfaceVariant = KreaPalette.CreamMuted,
    outline = KreaPalette.Hairline,
    outlineVariant = Color(0xFF2C251F),
    error = KreaPalette.ErrorSoft,
    onError = Color(0xFF3B0906),
    errorContainer = Color(0xFF3A2018),
    onErrorContainer = Color(0xFFF3C7B8),
)

/** The main text of the design draft should be uniformly sans-serif; the title and keywords should be specified separately with [KreaType.Serif]. */
private val KreaTypography = Typography(
    displayLarge = TextStyle(fontFamily = KreaType.Serif, fontSize = 56.sp, lineHeight = 60.sp),
    displayMedium = TextStyle(fontFamily = KreaType.Serif, fontSize = 46.sp, lineHeight = 50.sp),
    displaySmall = TextStyle(fontFamily = KreaType.Serif, fontSize = 38.sp, lineHeight = 44.sp),
    headlineLarge = TextStyle(fontSize = 30.sp, lineHeight = 36.sp),
    headlineMedium = TextStyle(fontSize = 26.sp, lineHeight = 32.sp),
    headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 23.sp, letterSpacing = 0.1.sp),
    titleSmall = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.15.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, letterSpacing = 0.15.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 19.sp, letterSpacing = 0.15.sp),
    labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = 0.4.sp),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 1.6.sp),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 1.2.sp),
)

/** Remove the upper and lower white space that comes with the font to make the line height in the design draft more controllable. */
val KreaCompactTextStyle = TextStyle(
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)

@Composable
fun KreaLoopTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KreaColors,
        typography = KreaTypography,
        content = content,
    )
}