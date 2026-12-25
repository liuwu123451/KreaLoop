package com.krealoop.loopsmith.ui.home

import android.os.SystemClock
import com.krealoop.loopsmith.telemetry.kreaEvents
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.snapping.SnapLayoutInfoProvider
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import com.krealoop.loopsmith.data.model.HomeFeed
import com.krealoop.loopsmith.data.model.HomeSection
import com.krealoop.loopsmith.data.model.HomeTab
import com.krealoop.loopsmith.data.model.TemplateCard
import com.krealoop.loopsmith.ui.design.RetryButton
import com.krealoop.loopsmith.image.KreaAsyncImage
import com.krealoop.loopsmith.ui.KreaUiState
import com.krealoop.loopsmith.ui.components.EmptyHint
import com.krealoop.loopsmith.ui.components.ScrollToTopButton
import com.krealoop.loopsmith.ui.design.NetworkErrorCard
import com.krealoop.loopsmith.ui.design.RetryButton
import com.krealoop.loopsmith.ui.components.ErrorBanner
import com.krealoop.loopsmith.ui.theme.KreaPalette
import com.krealoop.loopsmith.ui.theme.KreaLoopTheme
import kotlinx.coroutines.delay

/**
 * Home feed (VividCut structure): category → section → template list.
 *
 * Page layout comes from the category's display style:
 * 0 = vertical sections, 1 = top tabs + a single section.
 * Section layout comes from the section's display style:
 * 0 hero, 1 single-row paged, 2 double-row paged, 3 carousel, 4 waterfall.
 */
@Composable
fun HomeFeedScreen(
    feed: HomeFeed,
    selectedCategoryType: Long,
    homeTabs: List<HomeTab>,
    feedLoading: Boolean,
    feedError: String?,
    onRefresh: () -> Unit,
    onOpenTemplate: (TemplateCard) -> Unit,
    modifier: Modifier = Modifier,
    initialScrollIndex: Int = 0,
    initialScrollOffset: Int = 0,
    onScrollPositionChanged: (Int, Int) -> Unit = { _, _ -> },
    selectedSection: Int = 0,
    onSelectSection: (Int) -> Unit = {},
) {
    // Layout request has not returned yet: full page skeleton (the bottom bar renders its own).
    // A finished failure still uses the list error card, so Retry stays on screen with no tabs.
    if (homeTabs.isEmpty() && feedError == null) {
        HomeSkeleton(modifier = modifier)
        return
    }
    Column(modifier.fillMaxSize().padding(top = 4.dp)) {
        // Recreate the RecyclerView for each category. Reusing the adapter leaves old row content
        // on screen until notifyDataSetChanged is laid out, which reads as a flash.
        key(selectedCategoryType) {
            FeedList(
                feed = feed,
                selectedCategoryType = selectedCategoryType,
                homeTabs = homeTabs,
                feedLoading = feedLoading,
                feedError = feedError,
                onRefresh = onRefresh,
                onOpenTemplate = onOpenTemplate,
                initialScrollIndex = initialScrollIndex,
                initialScrollOffset = initialScrollOffset,
                onScrollPositionChanged = onScrollPositionChanged,
                selectedSection = selectedSection,
                onSelectSection = onSelectSection,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FeedList(
    feed: HomeFeed,
    selectedCategoryType: Long,
    homeTabs: List<HomeTab>,
    feedLoading: Boolean,
    feedError: String?,
    onRefresh: () -> Unit,
    onOpenTemplate: (TemplateCard) -> Unit,
    initialScrollIndex: Int,
    initialScrollOffset: Int,
    onScrollPositionChanged: (Int, Int) -> Unit,
    selectedSection: Int,
    onSelectSection: (Int) -> Unit,
) {
    var showBackToTop by remember {
        mutableStateOf(initialScrollIndex > 0 || initialScrollOffset < 0)
    }
    var firstSectionChange by remember { mutableStateOf(true) }
    val sectionIndex = selectedSection.coerceIn(0, (feed.sections.size - 1).coerceAtLeast(0))
    val section = feed.sections.getOrNull(sectionIndex)
    val sections = if (feed.pageStyle == 1) listOfNotNull(section) else feed.sections
    val showHeading = feed.pageStyle != 1

    // One list-wide retry: any failed card's Retry refreshes the whole feed. The generation is
    // handed to every card so they all clear their failure and reload together.
    var listRetryGeneration by remember(selectedCategoryType) { mutableIntStateOf(0) }
    var listRetrying by remember(selectedCategoryType) { mutableStateOf(false) }
    var lastWholeRetryAt by remember(selectedCategoryType) { mutableLongStateOf(0L) }
    LaunchedEffect(feedLoading) {
        if (!feedLoading) listRetrying = false
    }

    val recycler = remember { mutableStateOf<RecyclerView?>(null) }

    fun snapshotScroll(view: RecyclerView?) {
        val current = view ?: return
        val manager = current.layoutManager as? LinearLayoutManager ?: return
        val position = manager.findFirstVisibleItemPosition().coerceAtLeast(0)
        val offset = manager.findViewByPosition(position)?.top ?: 0
        onScrollPositionChanged(position, offset)
    }

    val openTemplate = rememberUpdatedState(onOpenTemplate)
    val feedAdapter = remember {
        HomeFeedAdapter().apply {
            onOpen = { card ->
                snapshotScroll(recycler.value)
                openTemplate.value(card)
            }
        }
    }

    // Stable identity across recompositions so cards do not rebind just because the feed redrew.
    val retryWholeList: () -> Unit = remember {
        {
            val now = SystemClock.elapsedRealtime()
            // Any card's Retry refreshes the whole list; cards firing together refresh it once.
            if (now - lastWholeRetryAt > 1_000L) {
                lastWholeRetryAt = now
                listRetrying = true
                listRetryGeneration += 1
                onRefresh()
            }
        }
    }
    LaunchedEffect(listRetryGeneration) {
        feedAdapter.retryGeneration = listRetryGeneration
        feedAdapter.onRetryAll = retryWholeList
        // Adapter fields are plain properties: rebind every row so each card picks up the retry.
        recycler.value?.adapter?.notifyDataSetChanged()
    }

    LaunchedEffect(sectionIndex) {
        if (firstSectionChange) {
            firstSectionChange = false
            return@LaunchedEffect
        }
        recycler.value?.scrollToPosition(0)
    }

    Column(Modifier.fillMaxSize()) {
        Spacer(Modifier.height(10.dp))

        if (feed.pageStyle == 1 && feed.sections.isNotEmpty()) {
            SectionTabs(
                sections = feed.sections,
                selectedIndex = sectionIndex,
                onSelect = onSelectSection,
            )
            Spacer(Modifier.height(8.dp))
        }

        when {
            feedLoading && feed.sections.isEmpty() -> {
                Box(Modifier.weight(1f)) { FeedSkeleton() }
            }

            feedError != null && feed.sections.isEmpty() -> {
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    // List failed to load: same message as before, with a spinning-arrow Retry.
                    Column(
                        modifier = Modifier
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
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = KreaPalette.ErrorSoft,
                            )
                        }
                        Text(
                            text = feedError,
                            modifier = Modifier.padding(top = 6.dp),
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                            color = KreaPalette.CreamMuted,
                        )
                        RetryButton(
                            onRetry = onRefresh,
                            retrying = feedLoading,
                            modifier = Modifier
                                .align(Alignment.End)
                                .padding(top = 12.dp),
                        )
                    }
                }
            }

            sections.isEmpty() -> {
                Box(Modifier.weight(1f).padding(horizontal = 20.dp)) {
                    EmptyHint("No content in this category yet. Tap the tab again or try another one.")
                }
            }

            else -> {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    AndroidView(
                        factory = { context ->
                            // Populate before the first layout and set the pending scroll position
                            // there: no visible jump from the top to the restored position.
                            feedAdapter.onOpen = { card ->
                                snapshotScroll(recycler.value)
                                openTemplate.value(card)
                            }
                            feedAdapter.showHeading = showHeading
                            feedAdapter.onRetryAll = retryWholeList
                            feedAdapter.retryGeneration = listRetryGeneration
                            feedAdapter.submit(sections)
                            val manager = LinearLayoutManager(context)
                            if (initialScrollIndex > 0 || initialScrollOffset != 0) {
                                manager.scrollToPositionWithOffset(
                                    initialScrollIndex,
                                    initialScrollOffset,
                                )
                            }
                            RecyclerView(context).apply {
                                layoutManager = manager
                                itemAnimator = null
                                overScrollMode = RecyclerView.OVER_SCROLL_NEVER
                                clipToPadding = false
                                setHasFixedSize(false)
                                setItemViewCacheSize(6)
                                recycledViewPool.setMaxRecycledViews(0, 6)
                                val density = resources.displayMetrics.density
                                setPadding(0, (8 * density).toInt(), 0, (28 * density).toInt())
                                this.adapter = feedAdapter
                                // Let carousel gestures hand their vertical drag back to this list.
                                feedAdapter.outerScroll = object : ScrollableState {
                                    override fun dispatchRawDelta(delta: Float): Float {
                                        scrollBy(0, delta.toInt())
                                        // The list always takes what it can; leftovers are dropped by the
                                        // carousel's own bounds instead of bouncing the feed.
                                        return delta
                                    }

                                    override val isScrollInProgress: Boolean
                                        get() = scrollState == RecyclerView.SCROLL_STATE_DRAGGING ||
                                            scrollState == RecyclerView.SCROLL_STATE_SETTLING

                                    override suspend fun scroll(
                                        scrollPriority: MutatePriority,
                                        block: suspend ScrollScope.() -> Unit,
                                    ) {
                                        // The feed is scrolled by gestures only.
                                    }
                                }
                                addOnScrollListener(object : RecyclerView.OnScrollListener() {
                                    override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                                        showBackToTop = rv.computeVerticalScrollOffset() > rv.height
                                    }
                                })
                            }
                        },
                        update = { view ->
                            val adapter = view.adapter as HomeFeedAdapter
                            adapter.onOpen = { card ->
                                snapshotScroll(view)
                                openTemplate.value(card)
                            }
                            adapter.showHeading = showHeading
                            adapter.onRetryAll = retryWholeList
                            adapter.retryGeneration = listRetryGeneration
                            adapter.submit(sections)
                            recycler.value = view
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .clipToBounds(),
                    )
                    ScrollToTopButton(
                        visible = showBackToTop,
                        onClick = {
                            recycler.value?.let { view ->
                                (view.layoutManager as? LinearLayoutManager)
                                    ?.scrollToPositionWithOffset(0, 0)
                                onScrollPositionChanged(0, 0)
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 16.dp),
                    )
                }
            }
        }
    }
}

/**
 * Stand-in for the feed list before the RecyclerView exists: nothing scrolls, so carousel gestures
 * simply keep their own drag.
 */
private object IdleScrollableState : ScrollableState {
    override fun dispatchRawDelta(delta: Float): Float = 0f

    override val isScrollInProgress: Boolean = false

    override suspend fun scroll(
        scrollPriority: MutatePriority,
        block: suspend ScrollScope.() -> Unit,
    ) = Unit
}


/**
 * One RecyclerView item per section. The vertical scroll is driven by RecyclerView; each section
 * keeps its existing Compose content (horizontal LazyRow / carousel / grid).
 */
private class HomeFeedAdapter : RecyclerView.Adapter<HomeFeedAdapter.SectionHolder>() {
    var onOpen: (TemplateCard) -> Unit = {}
    var showHeading: Boolean = true
    /** Vertical scrolling by the owning RecyclerView, so nested gestures can hand back their drag. */
    var outerScroll: ScrollableState = IdleScrollableState
    /** List-wide retry: a failed card's Retry reloads the whole feed. */
    var onRetryAll: () -> Unit = {}
    var retryGeneration: Int = 0
    private var items: List<HomeSection> = emptyList()

    fun submit(newItems: List<HomeSection>) {
        if (newItems == items) return
        items = newItems
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): SectionHolder {
        val composeView = ComposeView(parent.context).apply {
            layoutParams = RecyclerView.LayoutParams(
                RecyclerView.LayoutParams.MATCH_PARENT,
                RecyclerView.LayoutParams.WRAP_CONTENT,
            )
            setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnDetachedFromWindowOrReleasedFromPool,
            )
        }
        return SectionHolder(composeView)
    }

    override fun onBindViewHolder(holder: SectionHolder, position: Int) {
        holder.bind(items[position], showHeading, onOpen, outerScroll, onRetryAll, retryGeneration)
    }

    class SectionHolder(
        private val composeView: ComposeView,
    ) : RecyclerView.ViewHolder(composeView) {
        fun bind(
            section: HomeSection,
            showHeading: Boolean,
            onOpen: (TemplateCard) -> Unit,
            outerScroll: ScrollableState,
            onRetryAll: () -> Unit,
            retryGeneration: Int,
        ) {
            composeView.setContent {
                KreaLoopTheme {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 20.dp),
                    ) {
                        SectionBlock(
                            section = section,
                            showHeading = showHeading,
                            onOpenTemplate = onOpen,
                            outerScroll = outerScroll,
                            onRetryAll = onRetryAll,
                            retryGeneration = retryGeneration,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTabs(
    sections: List<HomeSection>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(
            items = sections,
            contentType = { _, _ -> "section-tab" },
        ) { index, section ->
            val selected = index == selectedIndex
            val title = section.title.ifBlank { "Collection ${index + 1}" }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) KreaPalette.Tan else KreaPalette.SurfaceRaised)
                    .border(
                        width = 1.dp,
                        color = if (selected) KreaPalette.Tan else KreaPalette.Hairline,
                        shape = RoundedCornerShape(50),
                    )
                    .clickable { onSelect(index) }
                    .padding(horizontal = 15.dp, vertical = 8.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = if (selected) KreaPalette.Ink else KreaPalette.Cream,
                )
            }
        }
    }
}

@Composable
private fun SectionBlock(
    section: HomeSection,
    showHeading: Boolean,
    onOpenTemplate: (TemplateCard) -> Unit,
    outerScroll: ScrollableState,
    onRetryAll: () -> Unit,
    retryGeneration: Int,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (showHeading) {
            SectionHeading(section)
        } else if (section.subtitle.isNotBlank()) {
            Text(
                text = section.subtitle,
                modifier = Modifier.padding(horizontal = 20.dp),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = KreaPalette.CreamDim,
            )
        }
        when (section.style) {
            1 -> SnapRow(
                cards = section.items,
                rows = 1,
                onOpen = onOpenTemplate,
                onRetryAll = onRetryAll,
                retryGeneration = retryGeneration,
            )

            2 -> SnapRow(
                cards = section.items,
                rows = 2,
                onOpen = onOpenTemplate,
                onRetryAll = onRetryAll,
                retryGeneration = retryGeneration,
            )

            3 -> CarouselSection(
                items = section.items,
                onOpen = onOpenTemplate,
                outerScroll = outerScroll,
                onRetryAll = onRetryAll,
                retryGeneration = retryGeneration,
                modifier = Modifier.padding(horizontal = 20.dp),
            )

            4 -> WaterfallSection(
                items = section.items,
                onOpen = onOpenTemplate,
                onRetryAll = onRetryAll,
                retryGeneration = retryGeneration,
                modifier = Modifier.padding(horizontal = 20.dp),
            )

            else -> section.items.firstOrNull()?.let { card ->
                HeroCard(
                    card = card,
                    onOpen = onOpenTemplate,
                    onRetryAll = onRetryAll,
                    retryGeneration = retryGeneration,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }
    }
}

@Composable
private fun SectionHeading(section: HomeSection) {
    Column(
        modifier = Modifier.padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = section.title.ifBlank { "Templates" },
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = KreaPalette.Cream,
        )
        if (section.subtitle.isNotBlank()) {
            Text(
                text = section.subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = KreaPalette.CreamDim,
            )
        }
    }
}

@Composable
private fun HeroCard(
    card: TemplateCard,
    onOpen: (TemplateCard) -> Unit,
    modifier: Modifier = Modifier,
    onRetryAll: () -> Unit = {},
    retryGeneration: Int = 0,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 10f)
            .clip(RoundedCornerShape(20.dp))
            .background(KreaPalette.SurfaceSoft)
            .clickable { onOpen(card) },
    ) {
        CardCover(
            card = card,
            imageWidth = 720,
            modifier = Modifier.fillMaxSize(),
            onRetryAll = onRetryAll,
            retryGeneration = retryGeneration,
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.4f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.78f),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = card.name,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                color = KreaPalette.Cream,
            )
            if (card.description.isNotBlank()) {
                Text(
                    text = card.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = KreaPalette.CreamMuted,
                )
            }
        }
    }
}

@Composable
private fun PortraitCard(
    card: TemplateCard,
    onOpen: (TemplateCard) -> Unit,
    modifier: Modifier = Modifier,
    aspectRatio: Float = 9f / 16f,
    onRetryAll: () -> Unit = {},
    retryGeneration: Int = 0,
) {
    Box(
        modifier = modifier
            .aspectRatio(aspectRatio)
            .clip(RoundedCornerShape(18.dp))
            .background(KreaPalette.SurfaceSoft)
            .clickable { onOpen(card) },
    ) {
        CardCover(
            card = card,
            modifier = Modifier.fillMaxSize(),
            onRetryAll = onRetryAll,
            retryGeneration = retryGeneration,
        )
        Text(
            text = card.name,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
                    ),
                )
                .padding(horizontal = 10.dp, vertical = 9.dp),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = KreaPalette.Cream,
        )
    }
}

@Composable
private fun CardCover(
    card: TemplateCard,
    modifier: Modifier = Modifier,
    imageWidth: Int = 360,
    onRetryAll: () -> Unit = {},
    retryGeneration: Int = 0,
) {
    KreaAsyncImage(
        url = card.imageUrl.ifBlank { card.coverVideoUrl },
        contentDescription = card.name,
        modifier = modifier,
        contentScale = ContentScale.Crop,
        targetWidth = imageWidth,
        showLoading = true,
        // A card whose cover failed keeps its retry instead of a blank grey tile. Any card's Retry
        // refreshes the whole list, so every failed card reloads together.
        showRetryOnError = true,
        onRetryAll = onRetryAll,
        retryGeneration = retryGeneration,
    )
}

@Composable
private fun PlayBadge(
    visible: Boolean,
    modifier: Modifier = Modifier,
    size: Dp,
) {
    if (!visible) return
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.44f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = null,
            tint = KreaPalette.Cream,
            modifier = Modifier.size(size * 0.58f),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SnapRow(
    cards: List<TemplateCard>,
    rows: Int,
    onOpen: (TemplateCard) -> Unit,
    onRetryAll: () -> Unit = {},
    retryGeneration: Int = 0,
) {
    if (cards.isEmpty()) return
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 8.dp
        val edgePeek = 16.dp
        // Middle page: [peek][gap][card][gap][card][gap][peek]
        val cardWidth = ((maxWidth - gap * 3 - edgePeek * 2) / 2).coerceAtLeast(96.dp)
        val density = LocalDensity.current
        val cardPx = with(density) { cardWidth.roundToPx() }
        val gapPx = with(density) { gap.roundToPx() }
        val snapInsetPx = with(density) { (edgePeek + gap).roundToPx() }
        val slots = remember(cards, rows) {
            if (rows == 1) cards.map { listOf(it) } else cards.chunked(2)
        }
        val anchors = remember(slots.size) { twoCardSnapAnchors(slots.size) }
        val listState = rememberLazyListState()
        val snapProvider = remember(listState, anchors, cardPx, gapPx, snapInsetPx) {
            twoCardSnapLayoutInfo(listState, anchors, cardPx, gapPx, snapInsetPx)
        }
        val fling = rememberSnapFlingBehavior(snapProvider)
        // No overscroll stretch: nested LazyRow + stretch caused the vertical list to bounce and
        // made the drag feel delayed on low-end devices.
        CompositionLocalProvider(LocalOverscrollFactory provides null) {
            LazyRow(
                state = listState,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(),
                horizontalArrangement = Arrangement.spacedBy(gap),
                flingBehavior = fling,
            ) {
                items(
                    count = slots.size,
                    key = { index -> slots[index].joinToString("-") { it.id.toString() } + "-$index" },
                    contentType = { "snap-row-$rows" },
                ) { index ->
                    val slot = slots[index]
                    if (rows == 1) {
                        PortraitCard(
                            slot.first(),
                            onOpen,
                            Modifier.width(cardWidth),
                            onRetryAll = onRetryAll,
                            retryGeneration = retryGeneration,
                        )
                    } else {
                        Column(
                            modifier = Modifier.width(cardWidth),
                            verticalArrangement = Arrangement.spacedBy(gap),
                        ) {
                            slot.forEach { card ->
                                PortraitCard(
                                    card,
                                    onOpen,
                                    Modifier.fillMaxWidth(),
                                    onRetryAll = onRetryAll,
                                    retryGeneration = retryGeneration,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Snap every two slots; odd tails keep the last pair reachable. */
private fun twoCardSnapAnchors(itemCount: Int): List<Int> {
    if (itemCount <= 1) return listOf(0)
    val anchors = mutableListOf<Int>()
    var position = 0
    while (position < itemCount) {
        anchors += position
        position += 2
    }
    if (itemCount % 2 == 1 && itemCount > 2) {
        anchors.removeAt(anchors.lastIndex)
        anchors += itemCount - 2
    }
    return anchors.distinct()
}

private fun twoCardSnapLayoutInfo(
    state: LazyListState,
    anchors: List<Int>,
    itemSizePx: Int,
    gapPx: Int,
    snapInsetPx: Int,
): SnapLayoutInfoProvider {
    val stride = itemSizePx + gapPx
    fun targetScroll(anchor: Int): Int {
        val itemStart = anchor * stride
        val inset = if (anchor == 0) 0 else snapInsetPx
        return (itemStart - inset).coerceAtLeast(0)
    }

    fun currentScroll(): Int =
        state.firstVisibleItemIndex * stride + state.firstVisibleItemScrollOffset

    return object : SnapLayoutInfoProvider {
        // Cap free decay just short of the neighbouring page so one flick turns one page.
        override fun calculateApproachOffset(velocity: Float, decayOffset: Float): Float {
            val limit = stride * 1.5f
            return decayOffset.coerceIn(-limit, limit)
        }

        override fun calculateSnapOffset(velocity: Float): Float {
            if (anchors.isEmpty()) return 0f
            val current = currentScroll()
            val target = when {
                velocity > 80f ->
                    anchors.firstOrNull { targetScroll(it) > current + 10 } ?: anchors.last()
                velocity < -80f ->
                    anchors.lastOrNull { targetScroll(it) < current - 10 } ?: anchors.first()
                else -> anchors.minBy { abs(targetScroll(it) - current) }
            }
            var delta = (targetScroll(target) - current).toFloat()
            // Do not fight the scroll bounds; that reads as edge bounce.
            if (delta > 0f && !state.canScrollForward) delta = 0f
            if (delta < 0f && !state.canScrollBackward) delta = 0f
            return if (abs(delta) < 2f) 0f else delta
        }
    }
}

/** Virtual page budget of the home carousel: large enough that the loop never runs out. */
private const val CAROUSEL_LOOP_PAGES = 100_000

/**
 * Looping carousel. Slides are drawn from a very long virtual pager and mapped back onto [items]
 * with `page % count`, so auto-advance and manual swipes keep going in the same direction at either
 * end instead of stopping on the last (or first) card.
 */
@Composable
private fun CarouselSection(
    items: List<TemplateCard>,
    onOpen: (TemplateCard) -> Unit,
    outerScroll: ScrollableState,
    modifier: Modifier = Modifier,
    onRetryAll: () -> Unit = {},
    retryGeneration: Int = 0,
) {
    if (items.isEmpty()) return
    val count = items.size
    // Virtual, very long pager: the visible slide is always `page % count`, so swiping or
    // auto-advancing past the last (or first) card simply continues the loop. There are no edge
    // duplicates and no snap-back step, which is what used to leave the carousel stuck.
    val pageCount = if (count > 1) CAROUSEL_LOOP_PAGES else 1
    val firstPage = remember(count) {
        if (count > 1) {
            val middle = CAROUSEL_LOOP_PAGES / 2
            middle - middle % count
        } else {
            0
        }
    }
    val pager = rememberPagerState(initialPage = firstPage) { pageCount }
    val ready = remember(items) { mutableStateMapOf<Int, Boolean>() }
    val settled = pager.settledPage
    // Dot indicator follows the real card under the pager.
    val settledIndex = settled % count
    // Bumped on every swipe so the countdown measure depends on it too (two flings that end on the
    // same card must still restart the countdown).
    var interactionCount by remember { mutableIntStateOf(0) }
    val imageCount = remember(items) {
        items.count { it.imageUrl.isNotBlank() || it.coverVideoUrl.isNotBlank() }
    }

    // A different set of banners starts on its first slide again.
    LaunchedEffect(items) {
        if (count > 1 && pager.currentPage % count != 0) pager.scrollToPage(firstPage)
    }

    // Countdown starts only when the current page is ready; every page change restarts it.
    LaunchedEffect(count, settled, interactionCount, imageCount, ready[settledIndex]) {
        if (count < 2 || ready[settledIndex] != true) return@LaunchedEffect
        delay(3_000)
        if (pager.isScrollInProgress) return@LaunchedEffect
        // Always one slide forward, in the same direction, across the last-to-first seam.
        pager.animateScrollToPage(settled + 1)
    }

    // A manual horizontal fling swallows the outer list's share of the gesture, which made the feed
    // feel stuck until the carousel stopped moving. Give any vertical drag back to the outer list so a
    // slightly diagonal swipe still scrolls, and a swipe that ends right at the countdown still restarts it.
    val verticalDrag = remember(outerScroll) {
        object : NestedScrollConnection {
            private var dragged = false

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) dragged = true
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && abs(available.y) > 1f) {
                    outerScroll.dispatchRawDelta(available.y)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity = Velocity.Zero

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                // Only a real swipe restarts the countdown; an auto-advance fling must not.
                if (dragged) {
                    dragged = false
                    interactionCount++
                }
                return Velocity.Zero
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .nestedScroll(verticalDrag),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f),
        ) {
            HorizontalPager(
                state = pager,
                key = { page -> "carousel:$page" },
                beyondViewportPageCount = if (count > 1) 1 else 0,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                val index = page % count
                val card = items[index]
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(20.dp))
                        .background(KreaPalette.SurfaceSoft)
                        .clickable { onOpen(card) },
                ) {
                    PaintedCover(
                        card = card,
                        onReady = { ready[index] = true },
                        modifier = Modifier.fillMaxSize(),
                        onRetryAll = onRetryAll,
                        retryGeneration = retryGeneration,
                    )
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.45f to Color.Transparent,
                                    1f to Color.Black.copy(alpha = 0.72f),
                                ),
                            ),
                    )
                    Text(
                        text = card.name,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(14.dp),
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                        color = KreaPalette.Cream,
                    )
                }
            }
        }
        if (count > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.indices.forEach { index ->
                    Box(
                        Modifier
                            .padding(horizontal = 3.dp)
                            .size(if (index == settledIndex) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (index == settledIndex) KreaPalette.TanLight else KreaPalette.CreamDim,
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun WaterfallSection(
    items: List<TemplateCard>,
    onOpen: (TemplateCard) -> Unit,
    modifier: Modifier = Modifier,
    onRetryAll: () -> Unit = {},
    retryGeneration: Int = 0,
) {
    if (items.isEmpty()) return
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { card ->
                    PortraitCard(
                        card = card,
                        onOpen = onOpen,
                        modifier = Modifier.weight(1f),
                        aspectRatio = 9f / 16f,
                        onRetryAll = onRetryAll,
                        retryGeneration = retryGeneration,
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PaintedCover(
    card: TemplateCard,
    onReady: () -> Unit,
    modifier: Modifier = Modifier,
    onSize: (Int, Int) -> Unit = { _, _ -> },
    onRetryAll: () -> Unit = {},
    retryGeneration: Int = 0,
) {
    // Bumping this rebuilds the request so a failed cover is fetched again instead of reusing
    // the failed result.
    var retryToken by remember(card.id) { mutableIntStateOf(0) }
    // A list-wide retry reloads this cover too.
    var seenGeneration by remember(card.id) { mutableIntStateOf(retryGeneration) }
    if (seenGeneration != retryGeneration) {
        seenGeneration = retryGeneration
        retryToken += 1
    }
    val context = LocalContext.current
    val coverStarted = remember(card.id, retryToken) { System.currentTimeMillis() }
    val coverModel = remember(retryToken, card.id) {
        ImageRequest.Builder(context)
            .data(card.imageUrl.ifBlank { card.coverVideoUrl })
            // A fresh cache key per retry so the failed entry is not reused.
            .memoryCacheKey("${card.imageUrl}${card.coverVideoUrl}|retry$retryToken")
            .build()
    }
    val painter = rememberAsyncImagePainter(model = coverModel)
    val state by painter.state.collectAsState()
    LaunchedEffect(state) {
        when (val current = state) {
            is AsyncImagePainter.State.Success -> {
                onSize(current.result.image.width, current.result.image.height)
                context.kreaEvents().add(
                    "simg",
                    card.id,
                    (System.currentTimeMillis() - coverStarted).toInt(),
                )
                onReady()
            }

            is AsyncImagePainter.State.Error -> {
                context.kreaEvents().add("simg", card.id, -1)
                onReady()
            }
            else -> Unit
        }
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        Image(
            painter = painter,
            contentDescription = card.name,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        when {
            state is AsyncImagePainter.State.Error -> RetryButton(
                onRetry = {
                    retryToken += 1
                    // The touched card no longer counts as ready until it reloads.
                    onReady()
                    // In the feed, any card's Retry refreshes the whole list.
                    onRetryAll()
                },
            )

            state !is AsyncImagePainter.State.Success -> CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = KreaPalette.TanLight,
                strokeWidth = 1.5.dp,
            )
        }
    }
}

@Composable
private fun CreditsChip(
    credits: Double,
    modifier: Modifier = Modifier,
) {
    if (credits <= 0.0) return
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.48f))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(KreaPalette.TanLight),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = formatCredits(credits),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp),
            color = KreaPalette.Cream,
        )
    }
}

/** 1.0 -> "1", 1.5 -> "1.5", 1234.0 -> "1,234". */
fun formatCredits(value: Double): String {
    if (!value.isFinite()) return "0"
    val rounded = Math.round(value * 100) / 100.0
    return if (rounded == Math.floor(rounded)) {
        "%,d".format(java.util.Locale.US, rounded.toLong())
    } else {
        "%,.2f".format(java.util.Locale.US, rounded).trimEnd('0').trimEnd('.')
    }
}

/** Points above one are plural ("Credits"); zero, one and fractions up to one are singular. */
fun creditLabel(value: Double): String = if (value > 1.0) "Credits" else "Credit"

// --------------------------------------------------------------------- Skeletons

@Composable
private fun HomeSkeleton(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "home-skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.32f,
        targetValue = 0.62f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "skeleton-alpha",
    )
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(18.dp))
        SkeletonBar(width = 74.dp, height = 10.dp, alpha = alpha)
        Spacer(Modifier.height(18.dp))
        SkeletonBlock(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f),
            alpha = alpha,
            radius = 20.dp,
        )
        Spacer(Modifier.height(20.dp))
        SkeletonBar(width = 132.dp, height = 14.dp, alpha = alpha)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(2) {
                SkeletonBlock(
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(9f / 16f),
                    alpha = alpha,
                    radius = 18.dp,
                )
            }
        }
        Spacer(Modifier.height(22.dp))
        SkeletonBar(width = 108.dp, height = 14.dp, alpha = alpha)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(2) {
                SkeletonBlock(
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(9f / 16f),
                    alpha = alpha,
                    radius = 18.dp,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun FeedSkeleton() {
    val transition = rememberInfiniteTransition(label = "feed-skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.32f,
        targetValue = 0.62f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "skeleton-alpha",
    )
    Column(
        modifier = Modifier.padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SkeletonBar(width = 132.dp, height = 14.dp, alpha = alpha)
        SkeletonBlock(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f),
            alpha = alpha,
            radius = 20.dp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(2) {
                SkeletonBlock(
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(9f / 16f),
                    alpha = alpha,
                    radius = 18.dp,
                )
            }
        }
    }
}

@Composable
private fun SkeletonBar(width: Dp, height: Dp, alpha: Float) {
    Box(
        Modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(4.dp))
            .background(KreaPalette.SurfaceRaised.copy(alpha = alpha)),
    )
}

@Composable
private fun SkeletonBlock(modifier: Modifier, alpha: Float, radius: Dp) {
    Box(
        modifier
            .clip(RoundedCornerShape(radius))
            .background(KreaPalette.SurfaceRaised.copy(alpha = alpha)),
    )
}

/**
 * Compose prefetch composes the next heavy image section during scrolling, which shows up as
 * UI-thread spikes on low-end devices. Sections compose on demand instead.
 */

// --------------------------------------------------------------------- Preview

@Preview(name = "HomeFeed", widthDp = 390, heightDp = 844, showBackground = true, backgroundColor = 0xFF161310)
@Composable
private fun HomeFeedPreview() {
    val cards = listOf(
        "Swap Clothes" to "https://picsum.photos/id/1027/600/800",
        "Swap Face" to "https://picsum.photos/id/1005/600/800",
        "Image Effects" to "https://picsum.photos/id/1035/600/800",
        "Dance" to "https://picsum.photos/id/1074/600/800",
        "Portrait" to "https://picsum.photos/id/1025/600/800",
        "Studio" to "https://picsum.photos/id/1039/600/800",
    )
    val items = cards.mapIndexed { index, (name, image) ->
        TemplateCard(
            id = 300L + index,
            name = name,
            description = "Upload photos to start making",
            coverImageUrl = image,
            coverVideoUrl = "",
            credits = 1.0,
            durations = listOf(5L),
            ratios = listOf("1:1"),
            models = listOf("swap_151"),
        )
    }
    KreaLoopTheme {
        HomeFeedScreen(
            feed = HomeFeed(
                title = "Video",
                sections = listOf(
                    HomeSection("k1", "Upload photos to start making", 2, 60L, "", "", items),
                    HomeSection("k3", "Upload photos to start making", 1, 62L, "", "", items),
                ),
                pageStyle = 1,
            ),
            selectedCategoryType = 1L,
            homeTabs = listOf(HomeTab("", 1L)),
            feedLoading = false,
            feedError = null,
            onRefresh = {},
            onOpenTemplate = {},
        )
    }
}