package com.krealoop.loopsmith.ui.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.krealoop.loopsmith.R
import com.krealoop.loopsmith.data.model.AccountInfo
import com.krealoop.loopsmith.data.model.WorkItem
import com.krealoop.loopsmith.ui.works.TaskProgressRules
import com.krealoop.loopsmith.ui.works.WorkProgressTracker
import com.krealoop.loopsmith.image.KreaAsyncImage
import com.krealoop.loopsmith.ui.KreaUiState
import com.krealoop.loopsmith.ui.components.ScrollToTopButton
import com.krealoop.loopsmith.ui.design.LockedDialogProperties
import com.krealoop.loopsmith.ui.design.showKreaToast
import com.krealoop.loopsmith.ui.theme.KreaPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import com.krealoop.loopsmith.ui.theme.KreaType
import com.krealoop.loopsmith.ui.theme.KreaLoopTheme

/**
 * Profile page following VividCut's structure:
 * header (back / Profile / credits / gear), avatar + name, guest hint, auto-delete notice,
 * Completed / In Progress tabs, empty state, and a fixed Sign In card for guests.
 *
 * Colors come from the new design palette, not VividCut's blue theme.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    state: KreaUiState,
    onExplore: () -> Unit,
    onSignIn: () -> Unit,
    onOpenWork: (WorkItem) -> Unit = {},
    onRefreshRunningWorks: () -> Unit = {},
    onRefreshWorks: (Boolean) -> Unit = {},
    onLoadMoreWorks: (Boolean) -> Unit = {},
    onDismissWorksError: () -> Unit = {},
    onWorkDisplayed: (WorkItem, Boolean) -> Unit = { _, _ -> },
    onEmptyWorksDisplayed: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val signedIn = state.signedIn
    val accountNameCurrent = state.accountToken.isNotBlank() && state.accountToken == state.activeToken
    val displayName = if (accountNameCurrent) {
        state.account.username.ifBlank { "User" }
    } else if (signedIn) {
        "User"
    } else {
        "Guest"
    }
    val context = LocalContext.current
    var worksTab by rememberSaveable { mutableIntStateOf(0) }
    var showFullName by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val activeGeneration = state.generation?.takeIf { !it.finished && !it.failed }
    val runningWorks = remember(state.runningWorks, activeGeneration) {
        val active = activeGeneration?.let { generation ->
            WorkItem(
                orderId = generation.taskId,
                title = generation.title.ifBlank { "Work" },
                cover = generation.cover.ifBlank { generation.media.firstOrNull().orEmpty() },
                media = generation.media,
                video = generation.video,
                status = 1L,
                createdAt = generation.startedAt,
                templateId = generation.templateId,
                progress = maxOf(
                    generation.progress,
                    state.runningWorks.firstOrNull { it.orderId == generation.taskId }?.progress ?: 0f,
                ),
            )
        }
        listOfNotNull(active) +
            state.runningWorks.filterNot { work -> work.orderId == active?.orderId }
    }

    LaunchedEffect(worksTab, runningWorks.size) {
        if (worksTab == 1 && runningWorks.isNotEmpty()) {
            while (true) {
                delay(4_000L)
                onRefreshRunningWorks()
            }
        }
    }

    var hasSwitchedWorksTab by remember { mutableStateOf(false) }
    LaunchedEffect(worksTab) {
        if (!hasSwitchedWorksTab) {
            // The initial Completed list comes from loadWorks; refresh only on a real switch.
            hasSwitchedWorksTab = true
            return@LaunchedEffect
        }
        onRefreshWorks(worksTab == 1)
    }

    val visibleWorks = if (worksTab == 0) state.works else runningWorks
    // One retry per tab: any failed work card's Retry refreshes the whole works list. The
    // generation is handed to every card so they all clear their failure and reload together.
    var worksRetryGeneration by remember(worksTab) { mutableIntStateOf(0) }
    var lastWorksRetryAt by remember(worksTab) { mutableLongStateOf(0L) }
    val refreshWorksList: () -> Unit = remember(worksTab) {
        {
            val now = SystemClock.elapsedRealtime()
            // Cards firing together refresh the list once.
            if (now - lastWorksRetryAt > 1_000L) {
                lastWorksRetryAt = now
                worksRetryGeneration += 1
                onRefreshWorks(worksTab == 1)
            }
        }
    }
    val nearWorksEnd by remember {
        derivedStateOf {
            scrollState.maxValue > 0 &&
                scrollState.value >= scrollState.maxValue - 320
        }
    }
    val hasMoreForTab = if (worksTab == 1) {
        state.runningWorksHasMore
    } else {
        state.worksHasMore
    }
    LaunchedEffect(
        nearWorksEnd,
        worksTab,
        visibleWorks.size,
        hasMoreForTab,
        state.worksLoading,
        state.worksLoadingMore,
        state.worksRefreshing,
    ) {
        if (nearWorksEnd &&
            visibleWorks.isNotEmpty() &&
            hasMoreForTab &&
            !state.worksLoading &&
            !state.worksLoadingMore &&
            !state.worksRefreshing
        ) {
            onLoadMoreWorks(worksTab == 1)
        }
    }

    Box(modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = state.worksRefreshing,
            onRefresh = { onRefreshWorks(worksTab == 1) },
            modifier = Modifier.fillMaxSize(),
        ) {
        val viewport = remember { mutableStateOf(Rect.Zero) }
        val currentViewport = remember { { viewport.value } }
        Column(
            Modifier
                .fillMaxSize()
                .onGloballyPositioned { viewport.value = it.boundsInWindow() },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp)
                    .padding(top = 4.dp, bottom = if (signedIn) 24.dp else 104.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ProfileAvatar(
                    avatarUrl = if (accountNameCurrent) state.account.avatarUrl else "",
                    signedIn = signedIn,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = displayName,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showFullName = true }
                        .padding(horizontal = 8.dp),
                    style = KreaType.serifTagline(22.sp, KreaPalette.Cream, italic = false),
                    textAlign = TextAlign.Center,
                    softWrap = true,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(16.dp))
                AutoDeleteNotice()
                Spacer(Modifier.height(16.dp))
                WorksTabs(
                    selected = worksTab,
                    completedCount = state.works.size,
                    runningCount = runningWorks.size,
                    onSelect = { worksTab = it },
                )
                Spacer(Modifier.height(6.dp))
                val rows = visibleWorks
                when {
                    state.worksLoading && rows.isEmpty() -> {
                        Box(
                            Modifier.fillMaxWidth().padding(vertical = 44.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            androidx.compose.material3.CircularProgressIndicator(
                                color = KreaPalette.Peach,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }

                    rows.isEmpty() -> ProfileEmptyState(
                        onExplore = onExplore,
                        onDisplayed = onEmptyWorksDisplayed,
                        viewport = currentViewport,
                        shownKey = state.works.size to state.runningWorks.size,
                    )
                    else -> WorkGrid(
                        works = rows,
                        inProgress = worksTab == 1,
                        onOpenWork = onOpenWork,
                        onWorkDisplayed = { onWorkDisplayed(it, worksTab == 1) },
                        onRetryAll = refreshWorksList,
                        retryGeneration = worksRetryGeneration,
                        viewport = currentViewport,
                    )
                }
                if (state.worksLoadingMore && rows.isNotEmpty()) {
                    Box(
                        Modifier.fillMaxWidth().padding(vertical = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        androidx.compose.material3.CircularProgressIndicator(
                            color = KreaPalette.Peach,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
        }

        ScrollToTopButton(
            visible = signedIn && scrollState.value > scrollState.viewportSize,
            onClick = { scope.launch { scrollState.animateScrollTo(0) } },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp),
        )

        if (!signedIn) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, KreaPalette.Ink.copy(alpha = 0.96f), KreaPalette.Ink),
                        ),
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                SignInCard(onSignIn = onSignIn)
            }
        }

        state.worksError?.let { error ->
            AlertDialog(
                onDismissRequest = {},
                properties = LockedDialogProperties,
                containerColor = KreaPalette.ProfileCard,
                titleContentColor = KreaPalette.Cream,
                textContentColor = KreaPalette.ProfileMuted,
                title = { Text("Unable to load works") },
                text = { Text(error) },
                confirmButton = {
                    TextButton(onClick = onDismissWorksError) {
                        Text("OK", color = KreaPalette.Peach)
                    }
                },
            )
        }

        if (showFullName) {
            AlertDialog(
                onDismissRequest = {},
                properties = LockedDialogProperties,
                containerColor = KreaPalette.ProfileCard,
                titleContentColor = KreaPalette.Cream,
                textContentColor = KreaPalette.ProfileMuted,
                title = { Text("Username") },
                text = { Text(displayName) },
                confirmButton = {
                    Row {
                        TextButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                                    as ClipboardManager
                                clipboard.setPrimaryClip(
                                    ClipData.newPlainText("Username", displayName),
                                )
                                showKreaToast(context, "Copied")
                            },
                        ) {
                            Text("Copy", color = KreaPalette.Peach)
                        }
                        TextButton(onClick = { showFullName = false }) {
                            Text("Close", color = KreaPalette.Peach)
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun ProfileAvatar(
    avatarUrl: String,
    signedIn: Boolean,
) {
    Box(Modifier.padding(top = 4.dp)) {
        Box(
            Modifier
                .size(112.dp)
                .background(
                    Brush.radialGradient(
                        listOf(KreaPalette.Peach.copy(alpha = 0.2f), Color.Transparent),
                    ),
                    CircleShape,
                ),
        )
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(96.dp)
                .clip(CircleShape)
                .background(KreaPalette.ProfileCardSoft),
            contentAlignment = Alignment.Center,
        ) {
            when {
                !signedIn -> Icon(
                    imageVector = Icons.Outlined.PersonOutline,
                    contentDescription = null,
                    tint = KreaPalette.Peach,
                    modifier = Modifier.size(42.dp),
                )

                avatarUrl.isBlank() -> Image(
                    painter = painterResource(R.drawable.app_logo),
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                )

                else -> KreaAsyncImage(
                    url = avatarUrl,
                    contentDescription = "Avatar",
                    modifier = Modifier.fillMaxSize(),
                    targetWidth = 300,
                )
            }
        }
        if (!signedIn) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = 6.dp)
                    .clip(CircleShape)
                    .background(KreaPalette.ProfileCard)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(KreaPalette.Peach),
                )
                Text(
                    text = "Guest Mode",
                    modifier = Modifier.padding(start = 6.dp),
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                    color = KreaPalette.Cream,
                )
            }
        }
    }
}

@Composable
private fun AutoDeleteNotice() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(KreaPalette.ProfileCard)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.Schedule,
            contentDescription = null,
            tint = KreaPalette.Peach,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = "Completed works will be automatically deleted after 72 hours",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
            color = KreaPalette.ProfileMuted,
        )
    }
}

@Composable
private fun WorksTabs(
    selected: Int,
    completedCount: Int,
    runningCount: Int,
    onSelect: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(Color(0xFF0F0C0A))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf("Completed ($completedCount)", "In Progress ($runningCount)").forEachIndexed { index, label ->
            val on = selected == index
            Box(
                Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(if (on) KreaPalette.ProfileCard else Color.Transparent)
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = if (on) KreaPalette.Cream else KreaPalette.ProfileMuted,
                )
            }
        }
    }
}

@Composable
private fun WorkGrid(
    works: List<WorkItem>,
    inProgress: Boolean,
    onOpenWork: (WorkItem) -> Unit,
    onWorkDisplayed: (WorkItem) -> Unit = {},
    onRetryAll: () -> Unit = {},
    retryGeneration: Int = 0,
    viewport: () -> Rect = { Rect.Zero },
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cellWidth = (maxWidth - 12.dp) / 2
        val cellHeight = cellWidth * 16f / 9f
        Column(Modifier.fillMaxWidth()) {
            works.chunked(2).forEach { row ->
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    row.forEach { work ->
                        WorkCard(
                            work = work,
                            inProgress = inProgress,
                            onClick = { onOpenWork(work) },
                            onDisplayed = { onWorkDisplayed(work) },
                            viewport = viewport,
                            shownKey = work.orderId to work.status,
                            onRetryAll = onRetryAll,
                            retryGeneration = retryGeneration,
                            modifier = Modifier
                                .weight(1f)
                                .height(cellHeight),
                        )
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun WorkCard(
    work: WorkItem,
    inProgress: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onDisplayed: () -> Unit = {},
    viewport: () -> Rect = { Rect.Zero },
    shownKey: Any = work.orderId,
    onRetryAll: () -> Unit = {},
    retryGeneration: Int = 0,
) {
    Box(
        modifier = modifier
            .onShownIn(viewport, shownKey, onDisplayed)
            .clip(RoundedCornerShape(20.dp))
            .background(KreaPalette.ProfileCardSoft)
            .clickable(onClick = onClick),
    ) {
        // Running work has no generated result yet: show the template cover. A completed
        // video uses the generated video first frame; a completed image uses the generated
        // image, never the template cover.
        val generatedImage = work.media.firstOrNull { url ->
            !url.contains(".mp4", true) &&
                !url.contains(".webm", true) &&
                !url.contains(".m3u8", true)
        }
        val cover = when {
            inProgress -> work.cover
            work.video -> generatedImage.orEmpty().ifBlank { work.cover }
            else -> generatedImage.orEmpty().ifBlank { work.media.firstOrNull().orEmpty() }
                .ifBlank { work.cover }
        }
        var coverFailed by remember(cover) { mutableStateOf(false) }
        if (cover.isNotBlank()) {
            KreaAsyncImage(
                url = cover,
                contentDescription = work.title,
                modifier = Modifier.fillMaxSize(),
                targetWidth = 500,
                showLoading = true,
                // A work whose cover failed keeps its retry instead of a blank tile.
                showRetryOnError = true,
                // The card draws the play badge in the centre, so its Retry sits above it.
                retryAlignment = Alignment.TopCenter,
                retryPadding = 12.dp,
                onError = { coverFailed = it },
                // Any work card's Retry refreshes the whole list.
                onRetryAll = onRetryAll,
                retryGeneration = retryGeneration,
            )
        }
        // No play badge while the cover failed: the Retry above it is the only action then.
        if (work.video && !inProgress && !coverFailed) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.48f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "▶",
                    color = Color.White,
                    fontSize = 18.sp,
                )
            }
        }
        if (inProgress) {
            Text(
                text = "IN PROGRESS",
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = KreaPalette.Peach,
            )
            WorkProgressGauge(
                orderId = work.orderId,
                createdAt = work.createdAt,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(74.dp),
            )
        }
        Text(
            text = work.title,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f)),
                    ),
                )
                .padding(horizontal = 9.dp, vertical = 9.dp),
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
            color = Color.White,
        )
    }
}

@Composable
private fun WorkProgressGauge(
    orderId: String,
    createdAt: Long,
    modifier: Modifier = Modifier,
) {
    val startedAt = remember(orderId, createdAt) {
        TaskProgressRules.normalizeTimestampMs(createdAt)
    }
    // Recomputed from the task start time, so a new visit shows the elapsed percentage
    // instead of climbing again from a low number.
    val percent by produceState(
        initialValue = displayedPercent(orderId, startedAt),
        orderId,
        startedAt,
    ) {
        while (true) {
            value = displayedPercent(orderId, startedAt)
            WorkProgressTracker.record(orderId, value / 100f)
            delay(1_000L)
        }
    }
    val value = percent / 100f
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(
            Modifier
                .fillMaxSize()
                .padding(5.dp),
        ) {
            val trackWidth = 1.5.dp.toPx()
            drawCircle(
                color = Color.White.copy(alpha = 0.22f),
                style = Stroke(width = trackWidth),
            )
            drawArc(
                color = KreaPalette.TanLight,
                startAngle = -90f,
                sweepAngle = 360f * value,
                useCenter = false,
                style = Stroke(
                    width = 2.5.dp.toPx(),
                    cap = StrokeCap.Round,
                ),
            )
        }
        Text(
            text = "$percent%",
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = KreaPalette.Cream,
        )
    }
}

private fun displayedPercent(orderId: String, startedAtMs: Long): Int {
    val remembered = (WorkProgressTracker.progress(orderId) * 100f).toInt()
    return TaskProgressRules.display(startedAtMs, remembered)
}

@Composable
private fun Modifier.onShownIn(
    viewport: () -> Rect,
    key: Any,
    onShown: () -> Unit,
): Modifier {
    val seen = remember(key) { booleanArrayOf(false) }
    return this.onGloballyPositioned { coordinates ->
        if (seen[0]) return@onGloballyPositioned
        val window = viewport()
        if (window.isEmpty) return@onGloballyPositioned
        if (!coordinates.boundsInWindow().overlaps(window)) return@onGloballyPositioned
        seen[0] = true
        onShown()
    }
}

@Composable
private fun ProfileEmptyState(
    onExplore: () -> Unit,
    onDisplayed: () -> Unit = {},
    viewport: () -> Rect = { Rect.Zero },
    shownKey: Any = "empty",
) {
    Column(
        Modifier
            .fillMaxWidth()
            .onShownIn(viewport, shownKey, onDisplayed)
            .padding(top = 10.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF1B1512))
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.clickable(onClick = onExplore),
        ) {
            Box(
                Modifier
                    .size(80.dp)
                    .background(
                        Brush.radialGradient(
                            listOf(KreaPalette.Peach.copy(alpha = 0.18f), Color.Transparent),
                        ),
                        CircleShape,
                    ),
            )
            Box(
                Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(KreaPalette.ProfileCard),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+",
                    color = KreaPalette.Peach,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Light,
                )
            }
        }
        Text(
            text = "Create Now",
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = KreaPalette.Cream,
        )
        Row(
            modifier = Modifier
                .padding(top = 10.dp)
                .clip(CircleShape)
                .background(KreaPalette.ProfileCard)
                .clickable(onClick = onExplore)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_tab_photo),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "Explore Templates",
                modifier = Modifier.padding(start = 9.dp),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = KreaPalette.Cream,
            )
        }
    }
}

@Composable
private fun SignInCard(onSignIn: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(KreaPalette.ProfileCard)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(KreaPalette.Peach),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Cloud,
                contentDescription = null,
                tint = KreaPalette.Ink,
                modifier = Modifier.size(22.dp),
            )
        }
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(
                text = "Save your library",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = KreaPalette.Cream,
            )
            Text(
                text = "Link account & claim bonus",
                modifier = Modifier.padding(top = 2.dp),
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                color = KreaPalette.ProfileMuted,
            )
        }
        Text(
            text = "Sign In",
            modifier = Modifier
                .clip(CircleShape)
                .background(KreaPalette.Peach)
                .clickable(onClick = onSignIn)
                .padding(horizontal = 18.dp, vertical = 10.dp),
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = KreaPalette.Ink,
        )
    }
}

@Preview(name = "Profile", widthDp = 390, heightDp = 844, showBackground = true, backgroundColor = 0xFF161310)
@Composable
private fun ProfilePreview() {
    KreaLoopTheme {
        ProfileScreen(
            state = KreaUiState(
                bootstrapping = false,
                signedIn = true,
                activeToken = "preview",
                accountToken = "preview",
                account = AccountInfo(
                    username = "User name",
                    email = "user@krea.video",
                    avatarUrl = "",
                    balance = 500.0,
                    totalRecharge = 500.0,
                    rechargeLocked = false,
                    playLocked = false,
                ),
            ),
            onExplore = {},
            onSignIn = {},
        )
    }
}
