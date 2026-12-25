package com.krealoop.loopsmith.ui.works

import android.Manifest
import com.krealoop.loopsmith.telemetry.kreaEvents
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import com.krealoop.loopsmith.data.download.WorkDownloader
import com.krealoop.loopsmith.data.model.ComplaintReason
import com.krealoop.loopsmith.data.model.OrderComplaintStatus
import com.krealoop.loopsmith.data.model.TemplateCard
import com.krealoop.loopsmith.data.model.WorkItem
import com.krealoop.loopsmith.ui.billing.BillingHeader
import com.krealoop.loopsmith.ui.design.showKreaToast
import com.krealoop.loopsmith.ui.design.RetryOverlay
import com.krealoop.loopsmith.ui.preview.TemplateMediaFill
import com.krealoop.loopsmith.ui.design.LockedDialogProperties
import com.krealoop.loopsmith.ui.theme.KreaPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** My Work detail: immersive full-media view with download/delete actions, mirroring VividCut. */
@Composable
fun WorkDetailScreen(
    work: WorkItem,
    onBack: () -> Unit,
    onDelete: () -> Unit,
    onCheckComplaint: (String, (OrderComplaintStatus?, String?) -> Unit) -> Unit =
        { _, callback -> callback(null, "Complaint status unavailable.") },
    onOpenRefundRecord: (Long) -> Unit = {},
    onLoadComplaintReasons: ((List<ComplaintReason>, String?) -> Unit) -> Unit =
        { callback -> callback(emptyList(), null) },
    onSubmitComplaint: (
        String,
        Long,
        String,
        (Boolean, String?) -> Unit,
    ) -> Unit = { _, _, _, callback -> callback(false, "Feedback unavailable.") },
    modifier: Modifier = Modifier,
) {
    var confirmDelete by rememberSaveable(work.orderId) { mutableStateOf(false) }
    var deleteConfirmReady by remember { mutableStateOf(false) }
    LaunchedEffect(confirmDelete) {
        if (confirmDelete) {
            deleteConfirmReady = false
            delay(450)
            deleteConfirmReady = true
        }
    }
    var showFeedback by rememberSaveable(work.orderId) { mutableStateOf(false) }
    var feedbackReasons by remember { mutableStateOf<List<ComplaintReason>>(emptyList()) }
    var alreadyComplained by rememberSaveable(work.orderId) { mutableStateOf(false) }
    var alreadyComplaintMessage by rememberSaveable(work.orderId) {
        mutableStateOf("This order has already been reported.")
    }
    var showAlreadyComplained by remember { mutableStateOf(false) }
    var alreadyComplaintRefundId by rememberSaveable(work.orderId) { mutableStateOf(0L) }
    var alreadyComplaintButton by rememberSaveable(work.orderId) { mutableStateOf("") }
    var checkingComplaint by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var downloadSaved by remember(work.orderId) { mutableStateOf<Boolean?>(null) }
    var downloadSavedUrl by remember(work.orderId) { mutableStateOf<String?>(null) }
    var downloading by remember(work.orderId) { mutableStateOf(false) }
    var pendingDownloadUrl by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(work.orderId) {
        onCheckComplaint(work.orderId) { status, _ ->
            if (status != null) {
                alreadyComplained = status.alreadyComplained
                if (status.message.isNotBlank()) alreadyComplaintMessage = status.message
                alreadyComplaintRefundId = status.refundId
                alreadyComplaintButton = status.buttonText
            }
        }
    }

    fun performDownload(url: String) {
        if (downloading || (downloadSaved == true && downloadSavedUrl == url) || url.isBlank()) return
        downloading = true
        scope.launch {
            val result = WorkDownloader.save(
                context = context,
                orderId = work.orderId,
                url = url,
                title = work.title,
                video = url.looksLikeVideo(),
            )
            downloading = false
            if (result.isSuccess) {
                downloadSaved = true
                downloadSavedUrl = url
                context.kreaEvents().add("crdrst", "s", work.orderId)
                showKreaToast(context, "Saved to Gallery")
            } else {
                context.kreaEvents().add(
                    "crdrst",
                    "f",
                    work.orderId,
                    result.exceptionOrNull()?.message ?: "Download failed",
                )
                showKreaToast(context, "Download failed", long = true)
            }
        }
    }

    val downloadPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val url = pendingDownloadUrl
        pendingDownloadUrl = null
        if (granted && url != null) {
            performDownload(url)
        } else if (!granted) {
            context.kreaEvents().add("crdck", "np", work.orderId)
            showKreaToast(
                context,
                "Storage permission required",
                long = true,
            )
        }
    }

    fun startDownload(url: String) {
        context.kreaEvents().add("crdc", work.orderId)
        if (url.isBlank()) {
            context.kreaEvents().add("crdck", "nu", work.orderId)
            return
        }
        if (downloadSaved == true && downloadSavedUrl == url) {
            context.kreaEvents().add("crdck", "hd", work.orderId)
            return
        }
        if (downloading) return
        if (WorkDownloader.needsLegacyStoragePermission(context)) {
            pendingDownloadUrl = url
            downloadPermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            performDownload(url)
        }
    }

    fun prepareFeedback() {
        if (checkingComplaint) return
        checkingComplaint = true
        onCheckComplaint(work.orderId) { status, error ->
            checkingComplaint = false
            when {
                error != null -> showKreaToast(context, error, long = true)
                status?.alreadyComplained == true -> {
                    alreadyComplained = true
                    if (status.message.isNotBlank()) alreadyComplaintMessage = status.message
                    alreadyComplaintRefundId = status.refundId
                    alreadyComplaintButton = status.buttonText
                    showAlreadyComplained = true
                }
                else -> onLoadComplaintReasons { reasons, reasonError ->
                    if (reasonError != null) {
                        showKreaToast(context, reasonError, long = true)
                    } else {
                        feedbackReasons = reasons
                        showFeedback = true
                    }
                }
            }
        }
    }
    val videoItems = work.media
        .filter { it.isNotBlank() && it.looksLikeVideo() }
        .distinct()
    val imageItems = work.media
        .filter { it.isNotBlank() && !it.looksLikeVideo() }
        .distinct()
    val fallbackImage = imageItems.firstOrNull().orEmpty().ifBlank { work.cover }
    val mediaUrl = videoItems.firstOrNull()
        ?: imageItems.firstOrNull().orEmpty().ifBlank { work.cover }
    // If the work contains video, the detail page shows videos only (one or many).
    // Images are shown only when there is no video at all.
    val mediaItems = remember(work) {
        if (videoItems.isNotEmpty()) {
            videoItems
        } else {
            imageItems.ifEmpty { listOf(fallbackImage) }
        }
    }
    val pagerState = rememberPagerState(pageCount = { mediaItems.size })
    // Media pages that failed to load, and a remount token per page for Retry. Same behaviour as
    // the upload-photo and configure pages.
    var mediaFailedPages by remember(work.orderId) { mutableStateOf(emptySet<Int>()) }
    var workLoadReported by remember(work.orderId) { mutableStateOf(false) }
    var mediaRetryTokens by remember(work.orderId) { mutableStateOf(emptyMap<Int, Int>()) }
    var mediaRetrying by remember(work.orderId) { mutableStateOf(false) }
    val currentMediaUrl = mediaItems.getOrElse(pagerState.currentPage) { mediaUrl }
    val currentMediaSaved = downloadSaved == true && downloadSavedUrl == currentMediaUrl
    LaunchedEffect(work.orderId, currentMediaUrl) {
        downloadSavedUrl = currentMediaUrl
        downloadSaved = WorkDownloader.hasSavedCopy(context, work.orderId, currentMediaUrl)
    }

    val view = LocalView.current
    val windowActivity = context as? Activity
    DisposableEffect(windowActivity) {
        val activity = windowActivity
        if (activity == null) {
            onDispose { }
        } else {
            val window = activity.window
            val controller = WindowCompat.getInsetsController(window, view)
            val previousStatusColor = window.statusBarColor
            val previousLightStatusBars = controller.isAppearanceLightStatusBars
            @Suppress("DEPRECATION")
            window.statusBarColor = android.graphics.Color.BLACK
            controller.isAppearanceLightStatusBars = false
            onDispose {
                @Suppress("DEPRECATION")
                window.statusBarColor = previousStatusColor
                controller.isAppearanceLightStatusBars = previousLightStatusBars
            }
        }
    }

    Column(modifier.fillMaxSize().background(Color.Black)) {
        Box(Modifier.fillMaxWidth().background(Color.Black)) {
            BillingHeader(
                title = work.title,
                onBack = onBack,
                trailing = {
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(KreaPalette.SurfaceSoft.copy(alpha = 0.9f))
                            .clickable { prepareFeedback() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Flag,
                            contentDescription = "Report work",
                            tint = if (alreadyComplained) {
                                Color(0xFF7C7C7C)
                            } else {
                                KreaPalette.Cream
                            },
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
            )
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                key = { page -> mediaItems[page] },
            ) { page ->
                val itemUrl = mediaItems[page]
                val itemIsVideo = itemUrl.looksLikeVideo()
                val card = remember(work, itemUrl, itemIsVideo) {
                    TemplateCard(
                        id = work.orderId.hashCode().toLong() * 1_000L + page,
                        name = work.title,
                        description = "",
                        coverImageUrl = if (itemIsVideo) fallbackImage else itemUrl,
                        coverVideoUrl = if (itemIsVideo) itemUrl else "",
                        credits = 0.0,
                        durations = emptyList(),
                        ratios = emptyList(),
                        models = emptyList(),
                    )
                }
                // Retry remounts only the failed page so its player/image is created again.
                key(page, mediaRetryTokens[page] ?: 0) {
                    TemplateMediaFill(
                        card = card,
                        modifier = Modifier.fillMaxSize(),
                        showPlayPause = false,
                        contentScale = ContentScale.Fit,
                        backgroundColor = Color.Black,
                        autoPlay = pagerState.currentPage == page,
                        onFailed = { failed ->
                            mediaFailedPages = if (failed) {
                                mediaFailedPages + page
                            } else {
                                mediaFailedPages - page
                            }
                            if (!failed) mediaRetrying = false
                        },
                        onLoaded = loaded@{ loaded ->
                            if (page != 0 || workLoadReported) return@loaded
                            workLoadReported = true
                            val mediaType = if (itemIsVideo) 1 else 0
                            if (loaded) {
                                context.kreaEvents().add("jzzp", mediaType, work.orderId, mediaItems.size, 0)
                            } else {
                                context.kreaEvents().add(
                                    "jzzp",
                                    mediaType,
                                    work.orderId,
                                    mediaItems.size,
                                    -1,
                                    "load failed",
                                )
                            }
                        },
                        onVideoLoop = {
                            if (itemIsVideo) context.kreaEvents().add("jzzpl", work.orderId)
                        },
                    )
                }
            }
            if (pagerState.currentPage in mediaFailedPages) {
                RetryOverlay(
                    onRetry = {
                        val page = pagerState.currentPage
                        mediaRetrying = true
                        mediaFailedPages = mediaFailedPages - page
                        mediaRetryTokens = mediaRetryTokens + (page to ((mediaRetryTokens[page] ?: 0) + 1))
                    },
                    retrying = mediaRetrying,
                    message = "Couldn't load this media. Check your connection and retry.",
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (mediaItems.size > 1) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 84.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    repeat(mediaItems.size) { index ->
                        Box(
                            Modifier
                                .size(if (pagerState.currentPage == index) 7.dp else 6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (pagerState.currentPage == index) {
                                        KreaPalette.TanLight
                                    } else {
                                        Color.White.copy(alpha = 0.4f)
                                    },
                                ),
                        )
                    }
                }
            }

            // Floating actions: they overlay the media instead of taking layout height away
            // from the image/video, so the detail view matches the cover's framing.
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ActionButton(
                    text = when {
                        currentMediaSaved -> "Saved"
                        downloading -> "Saving..."
                        else -> "Download"
                    },
                    icon = Icons.Rounded.Download,
                    modifier = Modifier.weight(1f),
                    enabled = !downloading,
                    clicksEnabled = true,
                    loading = downloading,
                    onClick = {
                        when {
                            downloading -> context.kreaEvents().add("crdc", work.orderId)
                            currentMediaSaved -> {
                                context.kreaEvents().add("crdc", work.orderId)
                                context.kreaEvents().add("crdck", "hd", work.orderId)
                                showKreaToast(context, "Already downloaded")
                            }
                            else -> startDownload(currentMediaUrl)
                        }
                    },
                )
                ActionButton(
                    text = "Delete",
                    icon = Icons.Rounded.DeleteOutline,
                    modifier = Modifier.weight(1f),
                    onClick = { confirmDelete = true },
                )
            }
        }
    }

    if (showFeedback) {
        WorkFeedbackSheet(
            reasons = feedbackReasons.map { FeedbackReason(it.type, it.label) },
            onDismiss = { showFeedback = false },
            onSubmitted = { alreadyComplained = true },
            onSubmit = { type, content, callback ->
                onSubmitComplaint(work.orderId, type, content, callback)
            },
        )
    }

    if (showAlreadyComplained) {
        AlertDialog(
            onDismissRequest = {},
            properties = LockedDialogProperties,
            containerColor = KreaPalette.Surface,
            titleContentColor = KreaPalette.Cream,
            textContentColor = KreaPalette.CreamMuted,
            title = { Text("FeedBack State") },
            text = { Text(alreadyComplaintMessage) },
            confirmButton = {
                Row {
                    if (alreadyComplaintRefundId > 0L && alreadyComplaintButton.isNotBlank()) {
                        TextButton(
                            onClick = {
                                showAlreadyComplained = false
                                onOpenRefundRecord(alreadyComplaintRefundId)
                            },
                        ) {
                            Text(alreadyComplaintButton, color = KreaPalette.TanLight)
                        }
                    }
                    TextButton(onClick = { showAlreadyComplained = false }) {
                        Text("OK", color = KreaPalette.TanLight)
                    }
                }
            },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            properties = DialogProperties(dismissOnClickOutside = false),
            containerColor = KreaPalette.Surface,
            titleContentColor = KreaPalette.Cream,
            textContentColor = KreaPalette.CreamMuted,
            title = { Text("Delete this work?") },
            text = {
                Text(
                    "This work will be permanently deleted and cannot be recovered. " +
                        "Keep it if you may want to view or download it later.",
                )
            },
            confirmButton = {
                TextButton(
                    enabled = deleteConfirmReady,
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                ) {
                    Text(
                        "Delete",
                        color = if (deleteConfirmReady) KreaPalette.Peach else KreaPalette.CreamDim,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Keep Work", color = KreaPalette.TanLight)
                }
            },
        )
    }
}

@Composable
private fun ActionButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    clicksEnabled: Boolean = enabled,
    loading: Boolean = false,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val indication = LocalIndication.current
    Row(
        modifier = modifier
            .height(52.dp)
            .clip(CircleShape)
            .background(
                if (enabled) KreaPalette.Tan else KreaPalette.SurfaceRaised,
            )
            .clickable(
                interactionSource = interaction,
                indication = if (enabled) indication else null,
                enabled = clicksEnabled,
                onClick = onClick,
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            CircularProgressIndicator(
                color = KreaPalette.TanLight,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp),
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) Color(0xFF1A0B2E) else KreaPalette.CreamMuted,
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(Modifier.width(7.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
            color = if (enabled) Color(0xFF1A0B2E) else KreaPalette.CreamMuted,
        )
    }
}

private fun String.looksLikeVideo(): Boolean {
    val value = lowercase()
    return value.contains(".mp4") ||
        value.contains(".webm") ||
        value.contains(".m3u8") ||
        value.contains(".mov")
}
