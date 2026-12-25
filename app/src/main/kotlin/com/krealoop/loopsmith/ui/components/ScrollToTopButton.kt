package com.krealoop.loopsmith.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.krealoop.loopsmith.ui.theme.KreaPalette
import kotlinx.coroutines.flow.collectLatest

/** Floating "back to top" control used by the long scrolling pages. */
@Composable
fun ScrollToTopButton(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn() + scaleIn(initialScale = 0.86f),
        exit = fadeOut() + scaleOut(targetScale = 0.86f),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .shadow(8.dp, CircleShape)
                .clip(CircleShape)
                .background(KreaPalette.Tan)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowUp,
                contentDescription = "Back to top",
                tint = Color(0xFF1A0B2E),
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

/**
 * True once a LazyColumn has scrolled more than one viewport. Item heights are collected as the
 * rows become visible, which is enough for the normal forward-scrolling case.
 */
@Composable
fun rememberLazyListScrolledBeyondViewport(state: LazyListState): Boolean {
    var visible by remember(state) { mutableStateOf(false) }
    val itemHeights = remember(state) { mutableMapOf<Int, Int>() }
    LaunchedEffect(state) {
        snapshotFlow { state.layoutInfo }.collectLatest { info ->
            info.visibleItemsInfo.forEach { item ->
                itemHeights[item.index] = item.size
            }
            val first = info.visibleItemsInfo.firstOrNull() ?: return@collectLatest
            var scrolled = 0
            for (index in 0 until first.index) {
                scrolled += itemHeights[index] ?: 0
            }
            scrolled -= first.offset
            visible = scrolled > info.viewportSize.height
        }
    }
    return visible
}
