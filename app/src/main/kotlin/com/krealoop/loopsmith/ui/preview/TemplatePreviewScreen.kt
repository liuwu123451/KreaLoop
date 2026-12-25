package com.krealoop.loopsmith.ui.preview

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import androidx.media3.ui.compose.material3.buttons.PlayPauseButton
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import com.krealoop.loopsmith.data.model.GenerationState
import com.krealoop.loopsmith.data.model.TemplateCard
import com.krealoop.loopsmith.data.model.TutorialContent
import com.krealoop.loopsmith.ui.billing.BillingHeader
import com.krealoop.loopsmith.ui.design.LoginRequiredDialog
import com.krealoop.loopsmith.ui.design.PillButton
import com.krealoop.loopsmith.ui.design.RetryOverlay
import com.krealoop.loopsmith.ui.home.creditLabel
import com.krealoop.loopsmith.ui.home.formatCredits
import com.krealoop.loopsmith.ui.design.showKreaToast
import com.krealoop.loopsmith.ui.design.LockedDialogProperties
import com.krealoop.loopsmith.ui.theme.KreaPalette
import com.krealoop.loopsmith.ui.theme.KreaType
import com.krealoop.loopsmith.ui.theme.KreaLoopTheme
import com.krealoop.loopsmith.telemetry.kreaEvents

/**
 * Template preview opened from any home card.
 *
 * The generation flow is not part of this framework yet; the CTA reports that clearly instead of
 * pretending to start a task.
 */
@Composable
fun TemplatePreviewScreen(
    card: TemplateCard,
    onBack: () -> Unit,
    onPlay: (String) -> Unit,
    onReport: (Long, Long, String, (Boolean, String?) -> Unit) -> Unit,
    generation: GenerationState? = null,
    generationSubmitting: Boolean = false,
    generationUploadPercent: Int? = null,
    showSpeedUp: Boolean = true,
    onStartGeneration: (List<Uri>, Int, (String) -> Unit, (Double) -> Unit) -> Unit =
        { _, _, _, _ -> },
    onRunGenerationInBackground: () -> Unit = {},
    onRecharge: () -> Unit = {},
    onGenerationCompleted: (GenerationState) -> Unit = {},
    onGenerationFailed: () -> Unit = {},
    onClearGeneration: () -> Unit = {},
    signedIn: Boolean = true,
    onRequestLogin: () -> Unit = {},
    tutorial: TutorialContent? = null,
    tutorialSeen: Boolean = false,
    onMarkTutorialSeen: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var message by remember(card.id) { mutableStateOf<String?>(null) }
    var showReport by rememberSaveable(card.id) { mutableStateOf(false) }
    var configuring by rememberSaveable(card.id) { mutableStateOf(false) }
    var generationStartedHere by remember(card.id) { mutableStateOf(false) }
    var leftForHome by remember(card.id) { mutableStateOf(false) }
    var showTutorial by rememberSaveable(card.id) { mutableStateOf(false) }
    var insufficientCost by remember(card.id) { mutableStateOf<Double?>(null) }
    var showLoginRequired by rememberSaveable(card.id) { mutableStateOf(false) }
    // Bumping this remounts the media (new Coil request / new player) so Retry really re-fetches.
    var mediaRetryToken by remember(card.id) { mutableIntStateOf(0) }
    var mediaFailed by remember(card.id) { mutableStateOf(false) }
    var mediaRetrying by remember(card.id) { mutableStateOf(false) }
    val context = LocalContext.current
    val events = context.kreaEvents()
    LaunchedEffect(card.id) { events.add("tp", card.id) }
    val selectedPhotos = remember { mutableStateListOf<Uri>() }
    var pickerRetryToken by remember(card.id) { mutableIntStateOf(0) }
    fun acceptDetailPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val required = card.requiredPhotos
        val room = (required - selectedPhotos.size).coerceAtLeast(0)
        if (room == 0) {
            configuring = true
            return
        }
        if (uris.size > room) {
            showKreaToast(context, "Need $room more photo(s)")
        }
        selectedPhotos.addAll(uris.take(room))
        val remaining = (required - selectedPhotos.size).coerceAtLeast(0)
        if (remaining > 0) {
            showKreaToast(context, "Need $remaining more photo(s)")
            pickerRetryToken += 1
            return
        }
        events.add("tpc", card.id, required, selectedPhotos.size)
        events.add("tma", card.id)
        configuring = true
    }
    // The template's Required count controls the maximum selection: one photo uses the
    // single-item picker, multiple photos use the multi-item picker with maxItems = required.
    val detailPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(
            maxItems = card.requiredPhotos.coerceAtLeast(2),
        ),
    ) { uris ->
        acceptDetailPhotos(uris.orEmpty())
    }
    val singleDetailPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        uri?.let { acceptDetailPhotos(listOf(it)) }
    }
    val openPhotoPicker: () -> Unit = {
        when {
            card.requiredPhotos > 1 -> detailPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
            card.requiredPhotos == 1 -> singleDetailPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
            else -> {
                events.add("tpc", card.id, 0, 0)
                events.add("tma", card.id)
                configuring = true
            }
        }
    }
    LaunchedEffect(pickerRetryToken) {
        if (pickerRetryToken > 0) openPhotoPicker()
    }
    val tutorialContent = tutorial?.takeIf { content ->
        card.tutorialType > 0L &&
            content.type == card.tutorialType &&
            (content.images.isNotEmpty() || content.videos.isNotEmpty() || content.texts.isNotEmpty())
    }
    val canShowTutorial = tutorialContent != null && !tutorialSeen
    val activeGeneration = generation?.takeIf {
        it.templateId == card.id && (it.foreground || generationSubmitting)
    }
    LaunchedEffect(
        activeGeneration?.taskId,
        activeGeneration?.finished,
        activeGeneration?.failed,
        generationStartedHere,
    ) {
        if (!generationStartedHere) return@LaunchedEffect
        val current = activeGeneration ?: return@LaunchedEffect
        when {
            current.finished -> onGenerationCompleted(current)
            current.failed -> onGenerationFailed()
        }
    }
    if (showLoginRequired) {
        LoginRequiredDialog(
            onDismiss = { showLoginRequired = false },
            onSignIn = {
                showLoginRequired = false
                onRequestLogin()
            },
            message = "Sign in to upload photos and create your work.",
        )
    }

    insufficientCost?.let { required ->
        AlertDialog(
            onDismissRequest = {},
            properties = LockedDialogProperties,
            containerColor = KreaPalette.ProfileCard,
            titleContentColor = KreaPalette.Cream,
            textContentColor = KreaPalette.CreamMuted,
            title = { Text("Not enough credits") },
            text = {
                val creditLabel = if (required == 1.0) "credit" else "credits"
                Text(
                    "This creation needs ${formatCredits(required)} $creditLabel. " +
                        "Recharge your balance to continue.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        insufficientCost = null
                        events.prepareRecharge(2)
                        onRecharge()
                    },
                ) {
                    Text("Recharge", color = KreaPalette.TanLight)
                }
            },
            dismissButton = {
                TextButton(onClick = { insufficientCost = null }) {
                    Text("Cancel", color = KreaPalette.CreamMuted)
                }
            },
        )
    }

    val runInBackground = {
        // Drop the make page before the parent closes this preview, so the
        // Upload Photo page underneath cannot flash or stay on screen.
        leftForHome = true
        configuring = false
        onRunGenerationInBackground()
    }
    val progressActive = generationStartedHere &&
        (generationSubmitting || activeGeneration != null)
    if (leftForHome) return
    if (progressActive && !configuring) {
        GenerationProgressScreen(
            uploading = generationSubmitting,
            uploadPercent = generationUploadPercent,
            generation = activeGeneration,
            showSpeedUp = showSpeedUp,
            onRunInBackground = runInBackground,
            onRecharge = {
                events.prepareRecharge(3)
                onRecharge()
            },
        )
        return
    }
    if (configuring) {
        Box(Modifier.fillMaxSize()) {
            TemplateConfigureScreen(
                card = card,
                initialPhotos = selectedPhotos.toList(),
                submitting = progressActive,
                onBack = {
                    configuring = false
                    selectedPhotos.clear()
                },
                onPhotosChanged = { photos ->
                    selectedPhotos.clear()
                    selectedPhotos.addAll(photos)
                },
                onGenerate = { photos, modelIndex, onError ->
                    events.add("tsm", card.id)
                    generationStartedHere = true
                    onStartGeneration(photos, modelIndex, onError) { required ->
                        insufficientCost = required
                    }
                },
            )
            if (progressActive) {
                GenerationProgressScreen(
                    uploading = generationSubmitting,
                    uploadPercent = generationUploadPercent,
                    generation = activeGeneration,
                    showSpeedUp = showSpeedUp,
                    onRunInBackground = runInBackground,
                    onRecharge = {
                        events.prepareRecharge(3)
                        onRecharge()
                    },
                )
            }
        }
        return
    }
    if (showTutorial) {
        TemplateTutorialScreen(
            card = card,
            tutorial = tutorialContent,
            onBack = { showTutorial = false },
            onStart = { dontShowAgain ->
                if (dontShowAgain) onMarkTutorialSeen()
                showTutorial = false
                openPhotoPicker()
            },
        )
        return
    }
    val styleCopy = card.description.trim()
    Column(
        modifier
            .fillMaxSize()
            .background(KreaPalette.Ink),
    ) {
        Box(Modifier.fillMaxWidth().background(KreaPalette.TopBar)) {
            BillingHeader(
                title = card.name,
                onBack = onBack,
                trailing = {
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(KreaPalette.SurfaceSoft.copy(alpha = 0.9f))
                            .clickable { showReport = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Flag,
                            contentDescription = "Report template",
                            tint = KreaPalette.Cream,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            // The picture starts at the title bar's bottom edge. Fit keeps the whole frame,
            // and top alignment keeps the head from sliding back under the title.
            key(mediaRetryToken) {
                TemplateMediaFill(
                    card = card,
                    modifier = Modifier.fillMaxSize(),
                    alignment = Alignment.TopCenter,
                    onFailed = { failed ->
                        mediaFailed = failed
                        if (!failed) mediaRetrying = false
                    },
                    onLoaded = { loaded ->
                        val mediaType = if (card.playableUrl != null) 1 else 0
                        if (loaded) events.add("tpl", mediaType, card.id, 0)
                        else events.add("tpl", mediaType, card.id, -1, "load failed")
                    },
                )
            }
            if (mediaFailed) {
                RetryOverlay(
                    onRetry = {
                        mediaRetrying = true
                        mediaFailed = false
                        mediaRetryToken += 1
                    },
                    retrying = mediaRetrying,
                    message = "Couldn't load this template. Check your connection and retry.",
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .background(KreaPalette.Ink.copy(alpha = 0.96f))
                    .padding(horizontal = 16.dp)
                    .padding(top = 12.dp, bottom = 14.dp),
            ) {
            if (styleCopy.isNotEmpty()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(KreaPalette.Surface.copy(alpha = 0.94f))
                        .border(1.dp, KreaPalette.SurfaceRaised, RoundedCornerShape(18.dp))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Text(
                        text = "STYLE PRESET",
                        style = KreaType.eyebrow(10.sp, 1.8.sp, KreaPalette.TanLight),
                    )
                    Spacer(Modifier.height(7.dp))
                    Text(
                        text = styleCopy,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                            lineHeight = 21.sp,
                        ),
                        color = KreaPalette.Cream,
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
            PillButton(
                text = card.buttonText.ifBlank { "Upload Photo" },
                onClick = {
                    events.add("tsp", card.id)
                    if (!signedIn) {
                        showLoginRequired = true
                    } else if (canShowTutorial) {
                        events.add("tsprs", 3, card.id)
                        showTutorial = true
                    } else {
                        openPhotoPicker()
                    }
                },
                container = KreaPalette.Tan,
                contentColor = KreaPalette.Ink,
                leading = {
                    Icon(
                        imageVector = Icons.Rounded.Upload,
                        contentDescription = null,
                        tint = KreaPalette.Ink,
                        modifier = Modifier.size(19.dp),
                    )
                },
                trailing = card.requiredPhotos.takeIf { it > 0 }?.let { count ->
                    {
                        Text(
                            text = if (count == 1) "1 Photo" else "$count Photos",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = KreaPalette.Ink.copy(alpha = 0.68f),
                        )
                    }
                },
            )
        }
        }
    }


    if (showReport) {
        ReportTemplateSheet(
            onDismiss = { showReport = false },
            onSubmit = { type, label, callback ->
                onReport(card.id, type, label, callback)
            },
        )
    }
}

@Composable
internal fun DetailMedia(card: TemplateCard) {
    val videoUrl = card.playableUrl
    if (videoUrl != null) {
        InlineTemplateVideo(url = videoUrl, card = card)
    } else {
        AdaptiveTemplateImage(card = card)
    }
}

/** Natural-ratio image / animated GIF; Fit guarantees nothing is cropped. */
@Composable
private fun AdaptiveTemplateImage(card: TemplateCard) {
    val context = LocalContext.current
    val url = card.imageUrl.ifBlank { card.coverVideoUrl }
    var aspect by remember(card.id) { mutableStateOf(cardAspectRatio(card)) }
    val request = remember(url, card.id) {
        ImageRequest.Builder(context)
            .data(url)
            .size(1200)
            .build()
    }
    val painter = rememberAsyncImagePainter(request)
    val state by painter.state.collectAsState()
    LaunchedEffect(state) {
        (state as? AsyncImagePainter.State.Success)?.let { success ->
            val width = success.result.image.width
            val height = success.result.image.height
            if (width > 0 && height > 0) aspect = width.toFloat() / height
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspect)
            .background(KreaPalette.SurfaceSoft),
    ) {
        if (url.isNotBlank()) {
            Image(
                painter = painter,
                contentDescription = card.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
        }
    }
}

/** Inline ExoPlayer with fit scaling; height follows the video's own aspect ratio. */
@Composable
private fun InlineTemplateVideo(url: String, card: TemplateCard) {
    val context = LocalContext.current
    var aspect by remember(card.id) { mutableStateOf(cardAspectRatio(card)) }
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = true
        }
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    aspect = videoSize.width.toFloat() / videoSize.height
                }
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
        player.play()
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspect)
            .background(Color.Black),
    ) {
        ContentFrame(
            player = player,
            modifier = Modifier.fillMaxSize(),
            surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
        )
        PlayPauseButton(
            player = player,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp),
        )
    }
}

private fun cardAspectRatio(card: TemplateCard): Float {
    val raw = card.ratios.firstOrNull()?.trim().orEmpty()
    val parts = raw.split(':', '/')
    val ratio = if (parts.size == 2) {
        val width = parts[0].trim().toFloatOrNull() ?: 0f
        val height = parts[1].trim().toFloatOrNull() ?: 0f
        if (width > 0f && height > 0f) width / height else 0f
    } else {
        0f
    }
    return ratio.takeIf { it > 0.1f } ?: (16f / 10f)
}

@Composable
private fun SpecChip(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(KreaPalette.SurfaceRaised)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
        color = KreaPalette.CreamMuted,
    )
}

@Preview(name = "Template Preview", widthDp = 390, heightDp = 844, showBackground = true, backgroundColor = 0xFF161310)
@Composable
private fun TemplatePreviewPreview() {
    KreaLoopTheme {
        TemplatePreviewScreen(
            card = TemplateCard(
                id = 332L,
                name = "Swap Clothes",
                description = "Upload a photo and swap outfits in one tap.",
                coverImageUrl = "https://picsum.photos/id/1027/600/800",
                coverVideoUrl = "https://example.com/preview.mp4",
                credits = 1.0,
                durations = listOf(5L),
                ratios = listOf("9:16"),
                models = listOf("swap_151"),
            ),
            onBack = {},
            onPlay = {},
            onReport = { _, _, _, callback -> callback(true, null) },
        )
    }
}
