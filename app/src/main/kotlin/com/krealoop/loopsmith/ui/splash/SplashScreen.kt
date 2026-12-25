package com.krealoop.loopsmith.ui.splash

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import androidx.media3.ui.compose.state.rememberPresentationState
import com.krealoop.loopsmith.R
import androidx.compose.ui.tooling.preview.Preview
import com.krealoop.loopsmith.ui.theme.KreaPalette
import com.krealoop.loopsmith.ui.theme.KreaLoopTheme
import kotlin.math.roundToInt

/**
 * Startup page: full-screen opening video.
 *
 * The logo covers only the gap before the video's first frame. The moment that frame
 * is on screen, the logo is removed. KreaRoot controls when to leave this page.
 */
@Composable
fun SplashScreen(
    modifier: Modifier = Modifier,
) {
    var videoPlaying by remember { mutableStateOf(false) }
    Box(
        modifier
            .fillMaxSize()
            .background(KreaPalette.Ink),
    ) {
        if (!LocalInspectionMode.current) {
            SplashLoopVideo(
                modifier = Modifier.matchParentSize().clipToBounds(),
                onFirstFrame = { videoPlaying = true },
            )
        }
        if (!videoPlaying) {
            Image(
                painter = painterResource(R.drawable.splash_logo),
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(240.dp),
            )
        }
    }
}

/** Full-screen opening video. Loops while the splash stays up, and stops when the page leaves. */
@OptIn(UnstableApi::class)
@Composable
private fun SplashLoopVideo(
    modifier: Modifier = Modifier,
    onFirstFrame: () -> Unit,
) {
    val context = LocalContext.current
    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = true
            val uri = Uri.parse("android.resource://${context.packageName}/${R.raw.splash_open}")
            setMediaItem(MediaItem.fromUri(uri))
            prepare()
        }
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                onFirstFrame()
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.playWhenReady = false
            player.stop()
            runCatching { player.release() }
        }
    }
    val presentationState = rememberPresentationState(player)
    PlayerSurface(
        player = player,
        modifier = modifier.cropVideo(presentationState.videoSizeDp),
        surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
    )
}

@OptIn(UnstableApi::class)
@Composable
private fun Modifier.cropVideo(sourceSizeDp: Size?): Modifier {
    if (sourceSizeDp == null || sourceSizeDp.width <= 0f || sourceSizeDp.height <= 0f) return this
    val density = LocalDensity.current
    val srcSizePx = with(density) {
        Size(Dp(sourceSizeDp.width).toPx(), Dp(sourceSizeDp.height).toPx())
    }
    val zoom = remember(srcSizePx) { floatArrayOf(1f) }
    return this
        .clipToBounds()
        .graphicsLayer {
            scaleX = zoom[0]
            scaleY = zoom[0]
        }
        .layout { measurable, constraints ->
            val dstSizePx = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
            val fit = ContentScale.Fit.computeScaleFactor(srcSizePx, dstSizePx)
            val crop = ContentScale.Crop.computeScaleFactor(srcSizePx, dstSizePx)
            zoom[0] = if (fit.scaleX == 0f) 1f else crop.scaleX / fit.scaleX
            val fittedWidth = (srcSizePx.width * fit.scaleX).roundToInt().coerceIn(1, constraints.maxWidth)
            val fittedHeight = (srcSizePx.height * fit.scaleY).roundToInt().coerceIn(1, constraints.maxHeight)
            val placeable = measurable.measure(Constraints(maxWidth = fittedWidth, maxHeight = fittedHeight))
            layout(constraints.maxWidth, constraints.maxHeight) {
                placeable.place(
                    (constraints.maxWidth - placeable.width) / 2,
                    (constraints.maxHeight - placeable.height) / 2,
                )
            }
        }
}

@Preview(name = "Splash", widthDp = 390, heightDp = 844, showBackground = true, backgroundColor = 0xFF161310)
@Composable
private fun SplashScreenPreview() {
    KreaLoopTheme { SplashScreen() }
}