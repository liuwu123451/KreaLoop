package com.krealoop.loopsmith.ui.complaint

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.HeadsetMic
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import androidx.media3.ui.compose.material3.buttons.PlayPauseButton
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import com.krealoop.loopsmith.data.model.ComplaintMessage
import com.krealoop.loopsmith.ui.billing.BillingHeader
import com.krealoop.loopsmith.ui.design.NetworkErrorCard
import com.krealoop.loopsmith.ui.design.NetworkLoadingIndicator
import com.krealoop.loopsmith.ui.design.PillButton
import kotlinx.coroutines.launch
import com.krealoop.loopsmith.ui.components.ScrollToTopButton
import com.krealoop.loopsmith.ui.components.rememberLazyListScrolledBeyondViewport
import com.krealoop.loopsmith.ui.theme.KreaPalette
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class ComplaintFilter(val label: String) {
    ALL("All History"),
    IN_PROGRESS("In Progress"),
    RESOLVED("Resolved"),
}

/** Chat-backed complaint history. User messages are pending tickets; support replies are resolved. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComplaintHistoryScreen(
    messages: List<ComplaintMessage>,
    loading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onNewFeedback: () -> Unit,
    onRefresh: () -> Unit,
    hasMore: Boolean = false,
    loadingMore: Boolean = false,
    refreshing: Boolean = false,
    onLoadMore: () -> Unit = {},
    /** Changes after a complaint is submitted so the newest row is not left above the list. */
    scrollToTopToken: Int = 0,
    modifier: Modifier = Modifier,
) {
    var filter by remember { mutableStateOf(ComplaintFilter.ALL) }
    var previewUrl by remember { mutableStateOf<String?>(null) }
    val inProgress = messages.filter { !it.isSupport }
    val resolved = messages.filter { it.isSupport }
    val filtered = when (filter) {
        ComplaintFilter.ALL -> messages
        ComplaintFilter.IN_PROGRESS -> inProgress
        ComplaintFilter.RESOLVED -> resolved
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        BillingHeader(title = "Complaints history", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(8.dp))
            PillButton(
                text = "New Complaint",
                onClick = onNewFeedback,
                modifier = Modifier.fillMaxWidth(),
                container = KreaPalette.Tan,
                contentColor = Color(0xFF1A0B2E),
                height = 54.dp,
            )
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                complaintFilterPill(
                    label = filterLabel(ComplaintFilter.ALL, messages.size),
                    selected = filter == ComplaintFilter.ALL,
                    onClick = { filter = ComplaintFilter.ALL },
                    modifier = Modifier.weight(1f),
                )
                complaintFilterPill(
                    label = filterLabel(ComplaintFilter.IN_PROGRESS, inProgress.size),
                    selected = filter == ComplaintFilter.IN_PROGRESS,
                    onClick = { filter = ComplaintFilter.IN_PROGRESS },
                    modifier = Modifier.weight(1f),
                )
                complaintFilterPill(
                    label = filterLabel(ComplaintFilter.RESOLVED, resolved.size),
                    selected = filter == ComplaintFilter.RESOLVED,
                    onClick = { filter = ComplaintFilter.RESOLVED },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(16.dp))
        }

        val listState = rememberLazyListState()
        var consumedScrollToken by remember { mutableIntStateOf(0) }
        var pinnedMessageId by remember { mutableStateOf<Long?>(null) }
        var sawHistoryReload by remember { mutableStateOf(false) }
        if (scrollToTopToken != consumedScrollToken && scrollToTopToken != 0) {
            if (loading) sawHistoryReload = true
            val newestId = messages.firstOrNull()?.id
            // The list anchors on the previous first row, which hides the new complaint
            // above the header. Request the top before that layout pass.
            if (newestId != null && newestId != pinnedMessageId) {
                listState.requestScrollToItem(0)
                pinnedMessageId = newestId
            }
            if (sawHistoryReload && !loading) {
                listState.requestScrollToItem(0)
                consumedScrollToken = scrollToTopToken
                sawHistoryReload = false
            }
        }
        val showBackToTop = rememberLazyListScrolledBeyondViewport(listState)
        val scope = rememberCoroutineScope()
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
        Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 0.dp, bottom = 28.dp),
        ) {
            when {
                loading && messages.isEmpty() -> item(key = "loading") {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        NetworkLoadingIndicator()
                    }
                }

                error != null && messages.isEmpty() -> item(key = "error") {
                    NetworkErrorCard(onRetry = onRefresh, retryLoading = loading || refreshing)
                }

                filtered.isEmpty() -> item(key = "empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 44.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = null,
                            tint = KreaPalette.CreamDim,
                            modifier = Modifier.size(28.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "No complaints yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = KreaPalette.CreamDim,
                        )
                    }
                }

                else -> items(filtered, key = { it.id }) { message ->
                    ComplaintCard(
                        message = message,
                        onPreview = { previewUrl = it },
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }

            if (loadingMore) {
                item(key = "loading_more") {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        NetworkLoadingIndicator()
                    }
                }
            }

            if (hasMore && !loading && !loadingMore && messages.isNotEmpty()) {
                item(key = "load_more_${messages.size}") {
                    LaunchedEffect(messages.size, hasMore) { onLoadMore() }
                    Box(Modifier.height(1.dp))
                }
            }
        }
            ScrollToTopButton(
                visible = showBackToTop,
                onClick = { scope.launch { listState.animateScrollToItem(0) } },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 16.dp),
            )
        }
        }
    }

    previewUrl?.let { url ->
        ComplaintAttachmentPreview(url = url, onDismiss = { previewUrl = null })
    }
}

@Composable
private fun complaintFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) KreaPalette.Tan else KreaPalette.SurfaceRaised)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
            color = if (selected) Color(0xFF1A0B2E) else KreaPalette.CreamMuted,
        )
    }
}

@Composable
private fun ComplaintCard(
    message: ComplaintMessage,
    onPreview: (String) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(KreaPalette.ProfileCard)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (message.isSupport) KreaPalette.Tan else KreaPalette.SurfaceRaised),
                contentAlignment = Alignment.Center,
            ) {
                if (message.isSupport) {
                    Icon(
                        imageVector = Icons.Outlined.HeadsetMic,
                        contentDescription = null,
                        tint = Color(0xFF1A0B2E),
                        modifier = Modifier.size(19.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.PersonOutline,
                        contentDescription = null,
                        tint = KreaPalette.CreamMuted,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = if (message.isSupport) "System" else "User",
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 16.sp),
                color = KreaPalette.Cream,
            )
        }
        Spacer(Modifier.height(11.dp))
        if (!message.isSupport && message.content.isNotBlank()) {
            Text(
                text = message.content,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 21.sp),
                color = KreaPalette.CreamMuted,
            )
        } else if (message.isSupport) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(KreaPalette.SurfaceRaised)
                    .padding(14.dp),
            ) {
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 21.sp),
                    color = KreaPalette.Cream,
                )
            }
        }
        if (message.attachments.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(message.attachments.size) { index ->
                    ComplaintAttachmentThumbnail(
                        url = message.attachments[index],
                        onClick = { onPreview(message.attachments[index]) },
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = formatComplaintTime(message.timestampMillis),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = KreaPalette.CreamDim,
        )
    }
}

private fun filterLabel(filter: ComplaintFilter, count: Int): String = when (filter) {
    ComplaintFilter.ALL -> filter.label
    else -> "${filter.label} ($count)"
}

private fun formatComplaintTime(millis: Long): String {
    if (millis <= 0L) return ""
    return runCatching {
        DateTimeFormatter.ofPattern("HH:mm:ss MM-dd-yyyy", Locale.US)
            .withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(millis))
    }.getOrDefault("")
}

private fun complaintImageRequest(
    context: android.content.Context,
    url: String,
): coil3.request.ImageRequest {
    val builder = coil3.request.ImageRequest.Builder(context).data(url)
    if (!isVideoAttachment(url)) {
        if (Build.VERSION.SDK_INT >= 28) {
            builder.decoderFactory(AnimatedImageDecoder.Factory())
        } else {
            builder.decoderFactory(GifDecoder.Factory())
        }
    }
    return builder.build()
}

@Composable
private fun ComplaintAttachmentThumbnail(url: String, onClick: () -> Unit) {
    val context = LocalContext.current
    val model = remember(url) { complaintImageRequest(context, url) }
    Box(
        Modifier
            .size(78.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(KreaPalette.SurfaceRaised)
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = model,
            contentDescription = "Preview attachment",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        if (isVideoAttachment(url)) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.25f)),
            )
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.92f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play video",
                    tint = Color.Black,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

private fun isVideoAttachment(url: String): Boolean {
    val clean = url.substringBefore('?').lowercase()
    return listOf(".mp4", ".mov", ".webm", ".m4v", ".3gp", ".mkv").any { clean.endsWith(it) } ||
        clean.contains("/video/")
}

@Composable
private fun ComplaintAttachmentPreview(url: String, onDismiss: () -> Unit) {
    Dialog(
        // System back closes the viewer exactly like the X button.
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            // Tapping beside the picture must not close it: the image is zoomable and fills the
            // screen, so a stray tap would lose the viewer.
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            if (isVideoAttachment(url)) {
                VideoAttachment(url = url)
            } else {
                ZoomableAttachmentImage(url = url)
            }
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .statusBarsPadding()
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color(0xAA000000))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Close preview",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun ZoomableAttachmentImage(url: String) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(1f, 4f)
        offset += panChange
    }
    val context = LocalContext.current
    val model = remember(url) { complaintImageRequest(context, url) }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AsyncImage(
            model = model,
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                }
                .transformable(transformState),
            contentScale = ContentScale.Fit,
        )
    }
}

@Composable
private fun VideoAttachment(url: String) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) player.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.release()
        }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        ContentFrame(
            player = player,
            modifier = Modifier.fillMaxSize(),
            surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
            shutter = {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    NetworkLoadingIndicator(color = Color.White)
                }
            },
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(20.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0xAA000000))
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayPauseButton(player = player, tint = Color.White)
            PlayerControlSpacer(player = player)
        }
    }
}

@Composable
private fun PlayerControlSpacer(player: Player) {
    // Kept separate to avoid recomposing the whole video surface on state changes.
    Text(
        text = if (player.isPlaying) "Playing" else "Paused",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
        color = Color.White,
        modifier = Modifier.padding(start = 8.dp),
    )
}

