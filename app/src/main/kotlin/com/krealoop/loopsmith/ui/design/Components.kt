package com.krealoop.loopsmith.ui.design

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krealoop.loopsmith.R
import androidx.compose.ui.window.DialogProperties
import com.krealoop.loopsmith.ui.theme.KreaPalette
import com.krealoop.loopsmith.ui.theme.KreaType

/**
 * Common visual components of the design draft: warm radial light background, four-pointed star, logo, word mark, capsule button, offer bar.
 */

/** Dark brown background + central warm halo + corner darkening, common to all pages. */
@Composable
fun WarmBackdrop(
    modifier: Modifier = Modifier,
    glowCenterY: Float = 0.28f,
    glowStrength: Float = 0.5f,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .fillMaxSize()
            .background(KreaPalette.Ink)
            .background(
                Brush.verticalGradient(
                    listOf(
                        KreaPalette.Glow.copy(alpha = glowStrength * 0.35f),
                        KreaPalette.Ink,
                        KreaPalette.InkDeep,
                    ),
                ),
            ),
    ) {
        content()
    }
}

/** Four-pointed star (spark symbol for design draft), used as a small decoration in the header/footer. */
@Composable
fun SparkleMark(
    size: Dp,
    modifier: Modifier = Modifier,
    color: Color = KreaPalette.TanLight,
) {
    Canvas(modifier.size(size)) {
        val side = this.size.minDimension
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = side / 2f
        val path = Path().apply {
            moveTo(cx, cy - r)
            cubicTo(cx + r * 0.08f, cy - r * 0.34f, cx + r * 0.34f, cy - r * 0.08f, cx + r, cy)
            cubicTo(cx + r * 0.34f, cy + r * 0.08f, cx + r * 0.08f, cy + r * 0.34f, cx, cy + r)
            cubicTo(cx - r * 0.08f, cy + r * 0.34f, cx - r * 0.34f, cy + r * 0.08f, cx - r, cy)
            cubicTo(cx - r * 0.34f, cy - r * 0.08f, cx - r * 0.08f, cy - r * 0.34f, cx, cy - r)
            close()
        }
        drawPath(
            path = path,
            brush = Brush.linearGradient(listOf(Color(0xFFF3E8FF), color)),
        )
    }
}

/**
 * APP logo: The designed "dashed line ring + four-pointed star" picture, with a layer of breathing warm light on the outside.
 *
 * The icon body is `drawable-nodpi/app_logo.png` (512px), and the startup page is displayed at 112dp.
 */
@Composable
fun BrandLogo(
    size: Dp = 112.dp,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "logo-glow")
    val glowAlpha by transition.animateFloat(
        initialValue = 0.20f,
        targetValue = 0.42f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "logo-glow-alpha",
    )

    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = this.size.minDimension / 2f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(KreaPalette.Glow.copy(alpha = glowAlpha), Color.Transparent),
                    radius = radius,
                ),
                radius = radius,
            )
        }
        Image(
            painter = painterResource(R.drawable.app_logo),
            contentDescription = "KreaLoop",
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** Sonic/audio track badge for landing page. */
@Composable
fun WaveBadge(
    size: Dp = 64.dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(KreaPalette.SurfaceSoft),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size * 0.42f)) {
            val barWidth = this.size.width * 0.13f
            val gap = this.size.width * 0.08f
            val heights = listOf(0.38f, 0.66f, 1f, 0.7f, 0.42f)
            val total = barWidth * heights.size + gap * (heights.size - 1)
            var x = (this.size.width - total) / 2f
            heights.forEach { factor ->
                val h = this.size.height * factor
                drawRoundRect(
                    color = KreaPalette.TanLight,
                    topLeft = Offset(x, (this.size.height - h) / 2f),
                    size = androidx.compose.ui.geometry.Size(barWidth, h),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2f),
                )
                x += barWidth + gap
            }
        }
    }
}

/** Two-segment word mark: Default is cream color for the first segment + warm color gradient for the second segment; if [color] is passed, the entire segment will be monochrome (usage on the top bar of the home page). */
@Composable
fun Wordmark(
    size: TextUnit,
    modifier: Modifier = Modifier,
    gradientSecondWord: Boolean = true,
    color: Color? = null,
) {
    Row(modifier) {
        Text(
            text = Brand.WORD_LEFT,
            style = KreaType.wordmark(size).let { if (color != null) it.copy(color = color) else it },
            modifier = Modifier.alignByBaseline(),
        )
        Text(
            text = Brand.WORD_RIGHT,
            style = KreaType.wordmark(
                size,
                brush = if (color == null && gradientSecondWord) {
                    Brush.linearGradient(KreaPalette.WordmarkGradient)
                } else {
                    null
                },
            ).let { if (color != null) it.copy(color = color) else it },
            modifier = Modifier.alignByBaseline(),
        )
    }
}

/** All caps small kerning labels. */
@Composable
fun Eyebrow(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 11.sp,
    letterSpacing: TextUnit = 3.sp,
    color: Color = KreaPalette.Cream.copy(alpha = 0.72f),
) {
    Text(
        text = text,
        modifier = modifier,
        style = KreaType.eyebrow(size, letterSpacing, color),
    )
}

/** There is a line of serif italic slogans sandwiched between thin lines on both sides. */
@Composable
fun DividerLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = KreaPalette.CreamDim,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, KreaPalette.Cream.copy(alpha = 0.22f)),
                    ),
                ),
        )
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 14.dp),
            style = KreaType.serifTagline(15.sp, color),
        )
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(KreaPalette.Cream.copy(alpha = 0.22f), Color.Transparent),
                    ),
                ),
        )
    }
}

/** Capsule button of design draft: fixed height, full width, can have front icon. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    container: Color = KreaPalette.SurfaceRaised,
    contentColor: Color = KreaPalette.Cream,
    height: Dp = 54.dp,
    enabled: Boolean = true,
    loading: Boolean = false,
    textStyle: TextStyle? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val shape = RoundedCornerShape(height / 2)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(stiffness = 1200f),
        label = "pill-press",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .scale(pressScale)
            .clip(shape)
            .background(if (enabled) container else container.copy(alpha = 0.5f))
            .debounceClicks()
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled && !loading,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = contentColor,
                strokeWidth = 2.dp,
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                leading?.invoke()
                if (leading != null) Spacer(Modifier.width(12.dp))
                Text(
                    text = text,
                    style = textStyle ?: MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 17.sp,
                    ),
                    color = contentColor,
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (!loading && trailing != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 18.dp),
            ) {
                trailing()
            }
        }
    }
}

/** Offer bar at the top of the login/email page. */
@Composable
fun OfferBanner(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(5.dp))
            .background(KreaPalette.SurfaceSoft.copy(alpha = 0.92f))
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(KreaPalette.Tan),
            contentAlignment = Alignment.Center,
        ) {
            icon()
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Eyebrow(title, size = 11.sp, letterSpacing = 2.sp, color = KreaPalette.TanLight)
            Spacer(Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                color = KreaPalette.Cream,
            )
        }
    }
}

/** Return button in the upper left corner. */
@Composable
fun BackCircle(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = spring(stiffness = 1200f),
        label = "back-press",
    )
    Box(
        modifier = modifier
            .size(40.dp)
            .scale(pressScale)
            .clip(CircleShape)
            .background(KreaPalette.SurfaceSoft.copy(alpha = 0.9f))
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
            contentDescription = "Back",
            tint = KreaPalette.Cream,
            modifier = Modifier.size(22.dp),
        )
    }
}

/** Breathing dots, used on the "CALIBRATING RESONANCE" and main buttons. */
@Composable
fun PulsingDot(
    modifier: Modifier = Modifier,
    size: Dp = 7.dp,
    color: Color = KreaPalette.TanLight,
) {
    val transition = rememberInfiniteTransition(label = "dot")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "dot-alpha",
    )
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(color.copy(alpha = alpha)),
    )
}

/** Loading capsule at the bottom of the startup page. */
@Composable
fun CalibratingPill(
    text: String = Brand.CALIBRATING,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(KreaPalette.SurfaceRaised.copy(alpha = 0.9f))
            .border(1.dp, KreaPalette.Hairline.copy(alpha = 0.7f), RoundedCornerShape(50))
            .padding(horizontal = 22.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PulsingDot()
        Spacer(Modifier.width(12.dp))
        Text(
            text = text,
            style = KreaType.eyebrow(11.sp, 1.8.sp, KreaPalette.Cream.copy(alpha = 0.85f)),
        )
    }
}
/** Shared "sign in required" dialog for guest actions (credits, feedback, purchase). */
@Composable
fun LoginRequiredDialog(
    onDismiss: () -> Unit,
    onSignIn: () -> Unit,
    message: String = "Sign in to continue.",
) {
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
        containerColor = KreaPalette.ProfileCard,
        titleContentColor = KreaPalette.Cream,
        textContentColor = KreaPalette.ProfileMuted,
        title = { Text("Sign in required") },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onSignIn) {
                Text("Sign In", color = KreaPalette.Peach)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Not now", color = KreaPalette.ProfileMuted)
            }
        },
    )
}
/** Shared network error card: icon + title + message + full-width Retry. */
@Composable
fun NetworkErrorCard(
    onRetry: () -> Unit,
    message: String = "Network unavailable. Check your connection and retry.",
    modifier: Modifier = Modifier,
    retryLoading: Boolean = false,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(KreaPalette.SurfaceSoft.copy(alpha = 0.92f))
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.Refresh,
                contentDescription = null,
                tint = KreaPalette.ErrorSoft,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Network error",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = KreaPalette.ErrorSoft,
            )
        }
        Text(
            text = message,
            modifier = Modifier.padding(top = 6.dp),
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
            color = KreaPalette.CreamMuted,
        )
        PillButton(
            text = "Retry",
            onClick = onRetry,
            modifier = Modifier.padding(top = 10.dp),
            container = KreaPalette.Tan,
            contentColor = Color(0xFF1A0B2E),
            height = 44.dp,
            enabled = !retryLoading,
            loading = retryLoading,
        )
    }
}
/** Single loading spinner size used by every network request in the app. */
@Composable
fun NetworkLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = KreaPalette.TanLight,
) {
    CircularProgressIndicator(
        modifier = modifier.size(22.dp),
        color = color,
        strokeWidth = 2.dp,
    )
}

/**
 * Refresh arrow that spins while [spinning]. Used by every Retry affordance so a failed load looks
 * identical on the feed and on detail pages.
 */
@Composable
fun RotatingRetryIcon(
    spinning: Boolean,
    modifier: Modifier = Modifier,
    tint: Color = KreaPalette.TanLight,
    size: Dp = 18.dp,
) {
    val transition = rememberInfiniteTransition(label = "retry-spin")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Restart,
        ),
        label = "retry-angle",
    )
    Icon(
        imageVector = Icons.Outlined.Refresh,
        contentDescription = "Retry",
        tint = tint,
        modifier = modifier
            .size(size)
            .graphicsLayer { if (spinning) rotationZ = angle },
    )
}

/**
 * Retry affordance for a page / card whose network content failed: a spinning-arrow button plus a
 * short message. [onRetry] is ignored while [retrying] so one tap cannot start two requests.
 */
@Composable
fun RetryButton(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    retrying: Boolean = false,
    label: String = "Retry",
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(KreaPalette.Tan)
            .clickable(enabled = !retrying, onClick = onRetry)
            .padding(horizontal = 20.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        RotatingRetryIcon(spinning = retrying, tint = Color(0xFF1A0B2E), size = 18.dp)
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (retrying) "Retrying…" else label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = Color(0xFF1A0B2E),
        )
    }
}

/**
 * Full-bleed "could not load" state for detail pages whose media or content failed: dim backdrop,
 * message and the spinning-arrow Retry button.
 */
@Composable
fun RetryOverlay(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    retrying: Boolean = false,
    message: String = "Couldn't load this page. Check your connection and retry.",
) {
    Box(
        modifier = modifier.background(Color.Black.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 32.dp),
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                color = KreaPalette.CreamMuted,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp))
            RetryButton(onRetry = onRetry, retrying = retrying)
        }
    }
}