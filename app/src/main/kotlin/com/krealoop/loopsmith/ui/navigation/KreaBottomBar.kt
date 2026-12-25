package com.krealoop.loopsmith.ui.navigation

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.krealoop.loopsmith.R
import com.krealoop.loopsmith.data.model.HomeTab
import com.krealoop.loopsmith.ui.theme.KreaPalette
import com.krealoop.loopsmith.ui.theme.KreaLoopTheme

/**
 * Bottom tab.
 *
 * The first three come from the categories of `/tdnstehvqsy` (Hot/Video/Photo), the icons match by category type/title;
 * **The last Profile is fixed**, regardless of whether the interface returns, it is always appended at the end.
 */
data class MainTab(
    val label: String,
    /** null means Profile (fixed tab, does not correspond to any category) */
    val categoryType: Long?,
    @DrawableRes val iconRes: Int,
    /** Server icon; blank falls back to [iconRes]. */
    val iconUrl: String = "",
) {
    val isProfile: Boolean get() = categoryType == null
}

fun buildMainTabs(homeTabs: List<HomeTab>): List<MainTab> {
    // When the backend returns no tab names at all, the fixed Profile tab also drops its
    // label and shows only the icon.
    val hideProfileLabel = homeTabs.all { it.title.isBlank() }
    val categories = homeTabs.map { tab ->
        MainTab(
            label = tab.title.orEmpty(),
            categoryType = tab.categoryType,
            iconRes = iconFor(tab),
            iconUrl = tab.iconUrl.orEmpty(),
        )
    }
    val tabs = categories + MainTab(
        label = if (hideProfileLabel) "" else "Profile",
        categoryType = null,
        iconRes = R.drawable.ic_tab_profile,
    )
    return tabs
}

private fun iconFor(tab: HomeTab): Int {
    val key = tab.title.orEmpty().lowercase()
    return when {
        tab.categoryType == 3L -> R.drawable.ic_tab_hot
        tab.categoryType == 1L -> R.drawable.ic_tab_video
        tab.categoryType == 4L -> R.drawable.ic_tab_photo
        key == "hot" -> R.drawable.ic_tab_hot
        key.contains("video") -> R.drawable.ic_tab_video
        key.contains("photo") || key.contains("image") -> R.drawable.ic_tab_photo
        else -> R.drawable.ic_tab_photo
    }
}

/** The bottom tab bar of the design draft: linear icon + copywriting, with clay color selected and gray brown unselected. */
@Composable
fun KreaBottomBar(
    tabs: List<MainTab>,
    selected: MainTab?,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(KreaPalette.Ink),
    ) {
        // A very light dividing line at the top to separate it from the content
        Spacer(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(KreaPalette.Hairline.copy(alpha = 0.55f)),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(58.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            if (loading) {
                repeat(4) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(KreaPalette.SurfaceRaised),
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            Modifier
                                .width(30.dp)
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(KreaPalette.SurfaceRaised),
                        )
                    }
                }
            } else {
                tabs.forEach { tab ->
                    val active = selected?.label == tab.label && selected.categoryType == tab.categoryType
                    val color = if (active) KreaPalette.TabSelected else KreaPalette.TabUnselected
                    val interaction = remember { MutableInteractionSource() }
                    val pressed by interaction.collectIsPressedAsState()
                    val pressScale by animateFloatAsState(
                        targetValue = if (pressed) 0.92f else 1f,
                        animationSpec = spring(stiffness = 1200f),
                        label = "tab-press",
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .scale(pressScale)
                            .clickable(
                                interactionSource = interaction,
                                indication = LocalIndication.current,
                            ) { onSelect(tab) }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        if (tab.iconUrl.isNotBlank()) {
                            AsyncImage(
                                model = tab.iconUrl,
                                contentDescription = tab.label,
                                modifier = Modifier.size(22.dp),
                                contentScale = ContentScale.Fit,
                                colorFilter = ColorFilter.tint(color),
                            )
                        } else {
                            Icon(
                                painter = painterResource(tab.iconRes),
                                contentDescription = tab.label,
                                tint = color,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        if (tab.label.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = tab.label,
                                color = color,
                                fontSize = 12.sp,
                                letterSpacing = 0.2.sp,
                                fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
        }
    }
}


@Preview(name = "BottomBar", widthDp = 390, heightDp = 80, showBackground = true, backgroundColor = 0xFF161310)
@Composable
private fun KreaBottomBarPreview() {
    val tabs = listOf(
        MainTab("Hot", 3L, R.drawable.ic_tab_hot),
        MainTab("Video", 1L, R.drawable.ic_tab_video),
        MainTab("Photo", 4L, R.drawable.ic_tab_photo),
        MainTab("Profile", null, R.drawable.ic_tab_profile),
    )
    KreaLoopTheme {
        Box(Modifier.fillMaxWidth().background(KreaPalette.Ink)) {
            KreaBottomBar(
                tabs = tabs,
                selected = tabs[1],
                onSelect = {},
            )
        }
    }
}