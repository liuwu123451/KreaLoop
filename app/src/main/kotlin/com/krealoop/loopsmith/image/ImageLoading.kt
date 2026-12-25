package com.krealoop.loopsmith.image

import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.video.VideoFrameDecoder
import com.krealoop.loopsmith.ui.design.RetryButton
import okhttp3.OkHttpClient

/**
 * Global ImageLoader for Coil 3.
 *
 * - Reuse OkHttpClient at the network layer, so the picture/video cover uses the same set of connection pools, timeouts and UA
 * - VideoFrameDecoder: You can directly use the cover frame of mp4/webm as a picture
 * - No animated decoder and no crossfade: card covers are static first frames. Animated WebP/GIF covers
 *   redraw at ~60fps, which causes scroll jank, battery drain and endless SurfaceFlinger/gralloc logs.
 */
fun createImageLoader(context: Context, okHttpClient: OkHttpClient): ImageLoader {
    return ImageLoader.Builder(context)
        .components {
            add(OkHttpNetworkFetcherFactory(callFactory = { okHttpClient }))
            add(VideoFrameDecoder.Factory())
        }
        .crossfade(false)
        .build()
}

/**
 * List-friendly image: plain Coil [AsyncImage] plus a static surface placeholder.
 *
 * Deliberately no SubcomposeAsyncImage, spinner or error text: subcomposition and continuously
 * animated loading indicators are the main causes of jank inside Lazy lists.
 */
@Composable
fun KreaAsyncImage(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    /** Decode target width in px; keeps list cards small instead of decoding the full cover. */
    targetWidth: Int = 480,
    /** Show a small spinner only while a cover/image is downloading. */
    showLoading: Boolean = false,
    /**
     * Draw a Retry button over the placeholder when the image fails. Off by default: avatars and
     * other elements too small for the button keep their plain placeholder.
     */
    showRetryOnError: Boolean = false,
    /**
     * Retry tap that refreshes the whole list. When set, every item's Retry calls this instead of
     * refetching just its own image; bumping [retryGeneration] clears the per-item failure so the
     * cards reload together.
     */
    onRetryAll: (() -> Unit)? = null,
    /** Shared retry counter; a change retries every card (see [onRetryAll]). */
    retryGeneration: Int = 0,
    /** Reports load failures so a card can draw its own Retry affordance. */
    onError: (Boolean) -> Unit = {},
    /**
     * Where the Retry placeholder sits inside the image box. Cards that draw their own centre badge
     * (a play button) move it above that badge so the two never overlap.
     */
    retryAlignment: Alignment = Alignment.Center,
    retryPadding: Dp = 0.dp,
) {
    val context = LocalContext.current
    // Bumping the token builds a new request, which is how a failed cover is retried.
    var retryToken by remember(url) { mutableIntStateOf(0) }
    var failed by remember(url) { mutableStateOf(false) }
    // A list-wide retry clears this card's failure and re-requests it.
    var seenGeneration by remember(url) { mutableIntStateOf(retryGeneration) }
    if (seenGeneration != retryGeneration) {
        seenGeneration = retryGeneration
        failed = false
        retryToken += 1
    }
    val model = remember(url, targetWidth, retryToken) {
        if (url.isBlank()) {
            null
        } else {
            ImageRequest.Builder(context)
                .data(url)
                .size(targetWidth, targetWidth * 16 / 9)
                // A fresh cache key per retry so a previously failed entry is not reused.
                .memoryCacheKey("$url|w$targetWidth|retry$retryToken")
                .build()
        }
    }
    val painter = rememberAsyncImagePainter(model)
    val state by painter.state.collectAsState()
    LaunchedEffect(state) {
        val error = state is AsyncImagePainter.State.Error
        failed = error
        onError(error)
    }
    Box(
        modifier = modifier.background(
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ),
        contentAlignment = Alignment.Center,
    ) {
        if (model != null) {
            androidx.compose.foundation.Image(
                painter = painter,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale,
            )
        }
        when {
            // A failed cover shows the same spinning-arrow retry as the page-level errors.
            failed && showRetryOnError -> Box(
                modifier = Modifier
                    .align(retryAlignment)
                    .padding(retryPadding),
            ) {
                RetryButton(
                    onRetry = {
                        failed = false
                        retryToken += 1
                        // In a list, any card's Retry refreshes the whole list.
                        onRetryAll?.invoke()
                    },
                    modifier = Modifier,
                )
            }

            showLoading &&
                model != null &&
                state !is AsyncImagePainter.State.Success -> CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 1.5.dp,
            )
        }
    }
}
