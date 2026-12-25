package com.krealoop.loopsmith.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.krealoop.loopsmith.R

/**
 * Serif font for wordmarks and slogans (Cormorant Garamond, authorized by OFL, packaged with the app).
 *
 * "VoiVerse" and "crafted for quiet resonance" in the design draft are all narrow, high-contrast serif italics.
 * Cormorant's skeleton is closest to it.
 */
object KreaType {

    val Serif: FontFamily = FontFamily(
        Font(R.font.cormorant_garamond, weight = FontWeight.Light),
        Font(R.font.cormorant_garamond, weight = FontWeight.Normal),
        Font(R.font.cormorant_garamond_italic, weight = FontWeight.Light, style = FontStyle.Italic),
        Font(R.font.cormorant_garamond_italic, weight = FontWeight.Normal, style = FontStyle.Italic),
    )

    /** Large word mark: The two paragraphs in the design draft have different colors, and the second paragraph reads [brush]. */
    fun wordmark(size: TextUnit, brush: Brush? = null): TextStyle {
        val base = TextStyle(
            fontFamily = Serif,
            fontSize = size,
            lineHeight = size * 1.02f,
            fontStyle = FontStyle.Italic,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.6).sp,
        )
        return if (brush == null) {
            base.copy(color = KreaPalette.Cream)
        } else {
            base.copy(brush = brush)
        }
    }

    /** Serif slogans: italics, warm colors, used in "spark", "crafted for quiet resonance". */
    fun serifTagline(
        size: TextUnit = 15.sp,
        color: androidx.compose.ui.graphics.Color = KreaPalette.TanLight,
        italic: Boolean = true,
    ): TextStyle = TextStyle(
        fontFamily = Serif,
        fontSize = size,
        lineHeight = size * 1.15f,
        fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
        color = color,
        letterSpacing = 0.2.sp,
    )

    /** All-caps kerning tags, such as "CAPTOAI STUDIO" / "IGNITE YOUR VISION". */
    fun eyebrow(
        size: TextUnit = 11.sp,
        letterSpacing: TextUnit = 3.sp,
        color: androidx.compose.ui.graphics.Color = KreaPalette.Cream.copy(alpha = 0.72f),
    ): TextStyle = TextStyle(
        fontSize = size,
        lineHeight = size * 1.4f,
        letterSpacing = letterSpacing,
        color = color,
        fontWeight = FontWeight.Normal,
    )
}