package com.krealoop.loopsmith.ui.preview

import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import androidx.media3.ui.compose.state.rememberPresentationState
import androidx.media3.ui.compose.material3.buttons.PlayPauseButton
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.request.ImageRequest
import com.krealoop.loopsmith.KreaLoopApplication
import com.krealoop.loopsmith.data.model.TemplateCard
import com.krealoop.loopsmith.ui.theme.KreaPalette
import kotlin.math.roundToInt
import androidx.compose.ui.geometry.Size

/**
 * Template media that fills a bounded parent. ContentScale.Fit / Media3 fit keeps the full frame
 * visible (no crop); the surrounding background absorbs any letterboxing.
 */
@Composable
internal fun TemplateMediaFill(
    card: TemplateCard,
    modifier: Modifier = Modifier,
    showPlayPause: Boolean = true,
    contentScale: ContentScale = ContentScale.Fit,
    alignment: Alignment = Alignment.Center,
    backgroundColor: Color = Color.Black,
    autoPlay: Boolean = true,
    /** True once the cover/video failed to load, so the page can offer a Retry. */
    onFailed: (Boolean) -> Unit = {},
    onLoaded: (Boolean) -> Unit = {},
    onVideoLoop: () -> Unit = {},
) {
    val videoUrl = card.playableUrl
    var videoFailed by remember(card.id) { mutableStateOf(false) }
    var imageFailed by remember(card.id) { mutableStateOf(false) }
    val failed = imageFailed || (videoUrl != null && videoFailed)
    LaunchedEffect(failed, card.id) { onFailed(failed) }
    Box(modifier.background(backgroundColor)) {
        if (videoUrl != null && !videoFailed) {
            FillTemplateVideo(
                url = videoUrl,
                card = card,
                showPlayPause = showPlayPause,
                contentScale = contentScale,
                alignment = alignment,
                autoPlay = autoPlay,
                onError = { videoFailed = true },
                onLoaded = onLoaded,
                onVideoLoop = onVideoLoop,
            )
        } else {
            FillTemplateImage(
                card = card,
                contentScale = contentScale,
                alignment = alignment,
                onFailed = { imageFailed = it },
                onLoaded = onLoaded,
            )
        }
    }
}

@Composable
private fun FillTemplateImage(
    card: TemplateCard,
    contentScale: ContentScale = ContentScale.Fit,
    alignment: Alignment = Alignment.Center,
    onFailed: (Boolean) -> Unit = {},
    onLoaded: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val url = card.imageUrl.ifBlank { card.coverVideoUrl }
    val animated = url.looksAnimated()
    // Returning to the foreground rebuilds an animated drawable so a WebP/GIF does not stay
    // on the frame it froze on while the app was stopped.
    var foregroundEpoch by remember(url) { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, animated) {
        if (!animated) return@DisposableEffect onDispose {}
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) foregroundEpoch += 1
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val request = remember(url, card.id, foregroundEpoch) {
        ImageRequest.Builder(context)
            .data(url)
            .size(1400)
            .memoryCacheKey("$url|detail-animated|$foregroundEpoch")
            .apply {
                if (Build.VERSION.SDK_INT >= 28) {
                    decoderFactory(AnimatedImageDecoder.Factory())
                } else {
                    decoderFactory(GifDecoder.Factory())
                }
            }
            .build()
    }
    val painter = rememberAsyncImagePainter(request)
    val state by painter.state.collectAsState()
    LaunchedEffect(state) {
        onFailed(state is AsyncImagePainter.State.Error)
        when (state) {
            is AsyncImagePainter.State.Success -> onLoaded(true)
            is AsyncImagePainter.State.Error -> onLoaded(false)
            else -> Unit
        }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (url.isNotBlank()) {
            Image(
                painter = painter,
                contentDescription = card.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale,
                alignment = alignment,
            )
        }
        if (state !is AsyncImagePainter.State.Success &&
            state !is AsyncImagePainter.State.Error
        ) {
            CircularProgressIndicator(
                color = KreaPalette.Tan,
                strokeWidth = 2.dp,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun FillTemplateVideo(
    url: String,
    card: TemplateCard,
    showPlayPause: Boolean,
    contentScale: ContentScale,
    alignment: Alignment,
    autoPlay: Boolean,
    onError: () -> Unit,
    onLoaded: (Boolean) -> Unit,
    onVideoLoop: () -> Unit,
) {
    val context = LocalContext.current
    var videoReady by remember(url) { mutableStateOf(false) }
    val player = remember(url) {
        val application = context.applicationContext as KreaLoopApplication
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(application.container.mediaCacheDataSourceFactory),
            )
            .build()
            .apply {
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = true
            volume = 1f
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true,
            )
            setHandleAudioBecomingNoisy(true)
        }
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                videoReady = true
                onLoaded(true)
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION) onVideoLoop()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) videoReady = true
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) videoReady = true
            }

            override fun onPlayerError(error: PlaybackException) {
                videoReady = true
                onLoaded(false)
                onError()
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.pause()
            // Releasing a network ExoPlayer can block the main thread while the old page is
            // being replaced. Defer it so the back transition never freezes on a black frame.
            Handler(Looper.getMainLooper()).postDelayed(
                { runCatching { player.release() } },
                350L,
            )
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, player) {
        var resumeWhenStarted = player.playWhenReady
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    resumeWhenStarted = player.playWhenReady
                    player.pause()
                }
                Lifecycle.Event.ON_START -> if (resumeWhenStarted) player.play()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(url) {
        player.setMediaItem(MediaItem.fromUri(url))
        player.prepare()
    }
    LaunchedEffect(autoPlay) {
        if (autoPlay) player.play() else player.pause()
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        // Fit, then place that frame on the requested edge. The preview page uses the top,
        // so the picture sits against the title bar instead of floating in the middle.
        val presentationState = rememberPresentationState(player)
        PlayerSurface(
            player = player,
            modifier = Modifier.resizeVideo(contentScale, presentationState.videoSizeDp, alignment),
            surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
        )
        if (videoReady) {
            if (showPlayPause) {
                PlayPauseButton(
                    player = player,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp),
                )
            }
        } else {
            // Do not show the wide composite cover here: its aspect ratio differs from the
            // video, which made the picture visibly resize when playback started.
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    color = KreaPalette.Tan,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(30.dp),
                )
            }
        }
    }
}

private fun String.looksAnimated(): Boolean {
    val path = substringBefore('?').lowercase()
    return path.endsWith(".webp") || path.endsWith(".gif")
}

/** Same fit math as Media3's content frame, placed on [alignment] instead of the center. */
@OptIn(UnstableApi::class)
@Composable
private fun Modifier.resizeVideo(
    contentScale: ContentScale,
    sourceSizeDp: Size?,
    alignment: Alignment,
): Modifier {
    val density = LocalDensity.current
    return this.then(
        Modifier.fillMaxSize()
            .wrapContentSize(alignment)
            .then(
                sourceSizeDp?.let { srcSizeDp ->
                    Modifier.layout { measurable, constraints ->
                        val srcSizePx = with(density) {
                            Size(Dp(srcSizeDp.width).toPx(), Dp(srcSizeDp.height).toPx())
                        }
                        val dstSizePx = Size(
                            constraints.maxWidth.toFloat(),
                            constraints.maxHeight.toFloat(),
                        )
                        val scaleFactor = contentScale.computeScaleFactor(srcSizePx, dstSizePx)
                        val placeable = measurable.measure(
                            constraints.copy(
                                maxWidth = (srcSizePx.width * scaleFactor.scaleX).roundToInt(),
                                maxHeight = (srcSizePx.height * scaleFactor.scaleY).roundToInt(),
                            ),
                        )
                        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                    }
                } ?: Modifier,
            ),
    )
}
