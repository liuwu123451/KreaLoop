package com.krealoop.loopsmith.ui.billing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krealoop.loopsmith.data.model.BillingFallback
import com.krealoop.loopsmith.data.model.LedgerEntry
import com.krealoop.loopsmith.data.model.LedgerFilter
import com.krealoop.loopsmith.data.model.LedgerKind
import com.krealoop.loopsmith.ui.design.Eyebrow
import com.krealoop.loopsmith.ui.design.NetworkLoadingIndicator
import com.krealoop.loopsmith.ui.design.PillButton
import com.krealoop.loopsmith.ui.home.creditLabel
import com.krealoop.loopsmith.ui.home.formatCredits
import com.krealoop.loopsmith.ui.theme.KreaPalette
import com.krealoop.loopsmith.ui.theme.KreaType
import com.krealoop.loopsmith.ui.theme.KreaLoopTheme
import kotlin.math.abs

/**
 * Credits ledger: balance card, monthly statement banner, filter chips and the activity list.
 *
 * Rows come from `/gnvdthpgygd`; the page falls back to sample rows when the API needs a signed-in session.
 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun CreditsHistoryScreen(
    balance: Double,
    entries: List<LedgerEntry>,
    filter: LedgerFilter,
    loading: Boolean,
    onFilter: (LedgerFilter) -> Unit,
    onBack: () -> Unit,
    hasMore: Boolean = false,
    loadingMore: Boolean = false,
    refreshing: Boolean = false,
    error: String? = null,
    onRefresh: () -> Unit = {},
    onLoadMore: () -> Unit = {},
    onRetry: () -> Unit = {},
    highlightEntryId: Long = 0L,
    modifier: Modifier = Modifier,
) {
    val filtered = when (filter) {
        LedgerFilter.ALL -> entries
        LedgerFilter.CREDITS -> entries.filter { it.isCredit }
        LedgerFilter.USAGE -> entries.filter { !it.isCredit }
    }
    val listState = rememberLazyListState()
    // Scroll once per target: later page loads must not pull the list back after the user scrolls away.
    var scrolledTo by remember { mutableStateOf(0L) }
    LaunchedEffect(highlightEntryId, entries) {
        if (highlightEntryId <= 0L) {
            scrolledTo = 0L
            return@LaunchedEffect
        }
        if (scrolledTo == highlightEntryId) return@LaunchedEffect
        val index = entries.indexOfFirst { it.id == highlightEntryId }
        if (index >= 0 && filter != LedgerFilter.ALL) onFilter(LedgerFilter.ALL)
        val shown = filtered.indexOfFirst { it.id == highlightEntryId }
        if (shown >= 0) {
            // index 0 is the summary card, so the row sits at index + 1.
            listState.animateScrollToItem(shown + 1)
            scrolledTo = highlightEntryId
        }
    }
    LaunchedEffect(highlightEntryId, entries, hasMore, loadingMore, loading) {
        if (highlightEntryId > 0L &&
            entries.none { it.id == highlightEntryId } &&
            hasMore &&
            !loadingMore &&
            !loading
        ) {
            onLoadMore()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        BillingHeader(title = "Credits History", onBack = onBack)

        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            indicator = {
                if (refreshing) {
                    Box(
                        Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 10.dp)
                            .clip(CircleShape)
                            .background(KreaPalette.SurfaceRaised)
                            .padding(6.dp),
                    ) {
                        NetworkLoadingIndicator()
                    }
                }
            },
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 28.dp),
            ) {
                item(key = "summary") {
                    CreditsSummary(balance = balance)
                    Spacer(Modifier.height(24.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "Ledger Activity",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 23.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = KreaPalette.Cream,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "${filtered.size} Events",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                            color = KreaPalette.CreamMuted,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LedgerFilter.entries.forEach { option ->
                            FilterPill(
                                label = option.label,
                                selected = option == filter,
                                onClick = { onFilter(option) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }

                when {
                    loading && entries.isEmpty() -> item(key = "initial_loading") {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            NetworkLoadingIndicator()
                        }
                    }

                    error != null && entries.isEmpty() -> item(key = "initial_error") {
                        LedgerErrorBlock(
                            message = error,
                            onRetry = onRetry,
                        )
                    }

                    filtered.isEmpty() -> item(key = "empty") {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(140.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "No ledger activity yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = KreaPalette.CreamDim,
                            )
                        }
                    }

                    else -> itemsIndexed(
                        items = filtered,
                        key = { _, entry -> entry.id },
                    ) { index, entry ->
                        val shape = when {
                            filtered.size == 1 -> RoundedCornerShape(22.dp)
                            index == 0 -> RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
                            index == filtered.lastIndex ->
                                RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp)
                            else -> RoundedCornerShape(0.dp)
                        }
                        val highlighted = entry.id == highlightEntryId
                        // The row keeps its own subtle background inside the outline, so the border
                        // reads as a separate line instead of being clipped by the grouped corners.
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (highlighted) 1.5.dp else 0.dp,
                                    color = if (highlighted) KreaPalette.TanLight else Color.Transparent,
                                    shape = RoundedCornerShape(if (highlighted) 14.dp else 0.dp),
                                )
                                .background(if (highlighted) KreaPalette.HighlightSurface else Color.Transparent),
                        ) {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(shape)
                                    .background(KreaPalette.SurfaceRaised)
                                    .padding(if (highlighted) 2.dp else 0.dp),
                            ) {
                                LedgerRow(entry = entry)
                                if (index != filtered.lastIndex) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp)
                                            .height(1.dp)
                                            .background(KreaPalette.Hairline),
                                    )
                                }
                            }
                        }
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

                if (error != null && entries.isNotEmpty()) {
                    item(key = "load_more_error") {
                        LedgerErrorBlock(
                            message = error,
                            onRetry = onRetry,
                        )
                    }
                }

                if (hasMore && !loading && !loadingMore && entries.isNotEmpty()) {
                    item(key = "load_more_${entries.size}") {
                        LaunchedEffect(entries.size, hasMore) { onLoadMore() }
                        Box(Modifier.height(1.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerErrorBlock(
    message: String,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
            color = KreaPalette.ErrorSoft,
            textAlign = TextAlign.Center,
        )
        PillButton(
            text = "Retry",
            onClick = onRetry,
            modifier = Modifier.padding(top = 10.dp),
            container = KreaPalette.Tan,
            contentColor = Color(0xFF1A0B2E),
            height = 42.dp,
        )
    }
}

@Composable
private fun CreditsSummary(
    balance: Double,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF2C221A), Color(0xFF1A1512)),
                ),
            )
            .padding(20.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(KreaPalette.TanLight),
                )
                Spacer(Modifier.width(7.dp))
                Eyebrow(
                    text = "YOUR CREDITS",
                    size = 11.sp,
                    letterSpacing = 1.8.sp,
                    color = KreaPalette.TanLight,
                )
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(KreaPalette.SurfaceSoft)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = "Active Reserve",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = KreaPalette.CreamMuted,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CreditCoin(size = 54.dp)
                Spacer(Modifier.width(12.dp))
                Text(
                    text = formatCredits(balance),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = (-0.5).sp,
                    ),
                    color = KreaPalette.Cream,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = creditLabel(balance),
                    style = KreaType.eyebrow(11.sp, 1.2.sp, KreaPalette.CreamMuted),
                    modifier = Modifier.padding(bottom = 5.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = KreaPalette.TanLight,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = "Editorial Studio Tier",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = KreaPalette.CreamMuted,
                )
            }
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) KreaPalette.Tan else KreaPalette.SurfaceRaised)
            .border(
                width = 1.dp,
                color = if (selected) KreaPalette.Tan else KreaPalette.Hairline,
                shape = RoundedCornerShape(50),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = if (selected) KreaPalette.Ink else KreaPalette.Cream,
        )
    }
}

@Composable
private fun LedgerRow(entry: LedgerEntry) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(KreaPalette.SurfaceSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = entry.kind.icon(),
                contentDescription = null,
                tint = KreaPalette.TanLight,
                modifier = Modifier.size(21.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = KreaPalette.Cream,
                )
                entry.badge?.let { badge ->
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(KreaPalette.SurfaceSoft)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = KreaPalette.TanLight,
                        )
                    }
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = formatLedgerDate(entry.timestampMillis),
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                color = KreaPalette.CreamDim,
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = (if (entry.isCredit) "+" else "-") + formatCredits(abs(entry.delta)),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                // Credits (+) use the warm theme accent; spending (-) stays white/cream.
                color = if (entry.isCredit) KreaPalette.TanLight else KreaPalette.Cream,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (entry.unit.equals("CREDITS", ignoreCase = true)) {
                    creditLabel(abs(entry.delta))
                } else {
                    entry.unit
                },
                style = KreaType.eyebrow(10.sp, 1.2.sp, KreaPalette.CreamDim),
            )
        }
    }
}

private fun LedgerKind.icon(): ImageVector = when (this) {
    LedgerKind.PURCHASE -> Icons.Outlined.CreditCard
    LedgerKind.BONUS -> Icons.Outlined.AutoAwesome
    LedgerKind.REFUND -> Icons.Outlined.Refresh
    LedgerKind.RENDER, LedgerKind.USAGE -> Icons.Outlined.Palette
}

@Preview(name = "Credits History", widthDp = 390, heightDp = 844, showBackground = true, backgroundColor = 0xFF161310)
@Composable
private fun CreditsHistoryPreview() {
    KreaLoopTheme {
        CreditsHistoryScreen(
            balance = 500.0,
            entries = BillingFallback.ledger(),
            filter = LedgerFilter.ALL,
            loading = false,
            onFilter = {},
            onBack = {},
        )
    }
}
