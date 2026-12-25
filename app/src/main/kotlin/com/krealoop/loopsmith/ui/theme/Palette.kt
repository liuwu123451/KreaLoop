package com.krealoop.loopsmith.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Color selection for the design draft (dark background + cream lettering + purple accent).
 *
 * Primary accent is #8C5AC9; related highlight and deep tones are derived from that hue.
 */
object KreaPalette {
    /** Page background color */
    val Ink = Color(0xFF161310)

    /** A deeper layer for bottom/mask */
    val InkDeep = Color(0xFF100D0B)

    /** Form cards, secondary panels */
    val Surface = Color(0xFF1E1814)

    /** Input box, dark button */
    val SurfaceRaised = Color(0xFF231D18)
val PillSurface = Color(0xFF231F1C)
val PillBorder = Color(0xFF3A2B1F)

    /** Offer card, return button */
    val SurfaceSoft = Color(0xFF2D2926)

    /** Accent Color: Purple */
    val Tan = Color(0xFF8C5AC9)

    /** Highlights of accent colors: icons, small labels */
    val TanLight = Color(0xFFB48AE0)

    /** Accent Color Dark Parts */
    val TanDeep = Color(0xFF6F3FA8)

    /** Main text: cream white */
    val Cream = Color(0xFFF2E6D8)

    /** secondary text */
    val CreamMuted = Color(0xFFC9B7A6)

    /** Weaken text (footer, placeholders) */
    val CreamDim = Color(0xFF8E7C6E)

    /** Gradient end of word mark / purple accent */
    val Coral = Color(0xFF9B6AD4)

    /** Warm color used by the status bar and every page title bar. */
    val TopBar = Color(0xFF2A2118)

    /** Positive ledger change (+) */
    val Success = Color(0xFF7BD88F)

    /** Negative ledger change (-) */
    val Loss = Color(0xFFE57373)

    /** Error message */
    val ErrorSoft = Color(0xFFE8A08A)

    /** divider */
    val Hairline = Color(0xFF3A322B)

    /** Warm wash behind a list row outlined by a notice jump (kept darker than TanLight). */
    val HighlightSurface = Color(0xFF2C1E3A)

    /** Outer glow (radially gradient purple light) */
    val Glow = Color(0xFF8C5AC9)

    /** Wordmark gradient (from light lavender to purple) */
    val WordmarkGradient = listOf(Color(0xFFD4B8F0), Coral)

    /** Bottom tab selection color */
    val TabSelected = Color(0xFFC9A6F0)

    /** Bottom tab unselected color (taken from design draft) */
    val TabUnselected = Color(0xFF9F8D82)

    /** The background color of the round badge in the points capsule on the top bar */
    val BadgeInk = Color(0xFF1A1028)

    /** Top bar gear icon color */
    val GearInk = Color(0xFF5A3A82)

    /** Discount badge: rose pink */
    val Rose = Color(0xFFB06E70)
val RoseBadge = Color(0xFFD8A6A9)
val OliveBadge = Color(0xFFD6D2AA)

    /** Discount badge: warm gold */
    val GoldBadge = Color(0xFFD3B98C)

    /** Negative ledger amount */
    val Negative = Color(0xFFE5A09A)

    /** Profile page: accent from the design */
    val Peach = Color(0xFFB48AE0)

    /** Profile page: stat / list card surface */
    val ProfileCard = Color(0xFF2A2420)

    /** Profile page: lighter card surface */
    val ProfileCardSoft = Color(0xFF322B26)

    /** Profile page: secondary text */
    val ProfileMuted = Color(0xFFA89687)
}