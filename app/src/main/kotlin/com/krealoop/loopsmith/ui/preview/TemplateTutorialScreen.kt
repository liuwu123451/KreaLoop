package com.krealoop.loopsmith.ui.preview

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krealoop.loopsmith.data.model.TemplateCard
import com.krealoop.loopsmith.data.model.TutorialContent
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import com.krealoop.loopsmith.ui.billing.BillingHeader
import com.krealoop.loopsmith.ui.design.NetworkLoadingIndicator
import com.krealoop.loopsmith.ui.design.PillButton
import com.krealoop.loopsmith.ui.theme.KreaPalette

/** Full-width tutorial image with its real aspect ratio, so it is not rendered tiny. */
@Composable
private fun TutorialImage(url: String) {
    val context = LocalContext.current
    var aspect by remember(url) { mutableStateOf(610f / 734f) }
    val request = remember(url) {
        ImageRequest.Builder(context)
            .data(url)
            .size(1400)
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
    // The default placeholder box keeps the final height, so nothing jumps when the image arrives.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspect)
            .clip(RoundedCornerShape(12.dp))
            .background(KreaPalette.SurfaceSoft),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painter,
            contentDescription = "Tutorial",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
        )
        when (state) {
            is AsyncImagePainter.State.Success -> Unit
            is AsyncImagePainter.State.Error -> Text(
                text = "Image unavailable",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = KreaPalette.CreamDim,
            )

            // Empty/Loading: the spinner sits on the placeholder until the picture is decoded.
            else -> NetworkLoadingIndicator()
        }
    }
}

/** Tutorial page shown before the photo picker, matching VividCut's tutorial flow. */
@Composable
fun TemplateTutorialScreen(
    card: TemplateCard,
    tutorial: TutorialContent?,
    onBack: () -> Unit,
    onStart: (dontShowAgain: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var dontShowAgain by rememberSaveable(card.id) { mutableStateOf(false) }
    val image = (tutorial?.images ?: card.tutorialImages).firstOrNull().orEmpty()
    val video = (tutorial?.videos ?: card.tutorialVideos).firstOrNull().orEmpty()
    val texts = tutorial?.texts ?: card.tutorialTexts

    Column(
        modifier
            .fillMaxSize()
            .background(KreaPalette.Ink)
            .navigationBarsPadding(),
    ) {
        Box(Modifier.fillMaxWidth().background(KreaPalette.TopBar)) {
            BillingHeader(
                title = "Tutorial",
                onBack = onBack,
            )
        }

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 20.dp),
        ) {
            when {
                image.isNotBlank() -> TutorialImage(url = image)

                video.isNotBlank() -> {
                    val fake = remember(card, video) {
                        card.copy(
                            coverImageUrl = "",
                            coverVideoUrl = video,
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(360.dp),
                    ) {
                        TemplateMediaFill(card = fake, modifier = Modifier.fillMaxSize())
                    }
                }
            }
            if (texts.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    texts.forEachIndexed { index, line ->
                        Row(verticalAlignment = Alignment.Top) {
                            Text(
                                text = "${index + 1}.",
                                modifier = Modifier.width(24.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = KreaPalette.TanLight,
                            )
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                                color = KreaPalette.CreamMuted,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { dontShowAgain = !dontShowAgain }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (dontShowAgain) KreaPalette.Tan else KreaPalette.SurfaceRaised)
                        .border(
                            width = 1.dp,
                            color = if (dontShowAgain) KreaPalette.Tan else KreaPalette.CreamDim,
                            shape = RoundedCornerShape(6.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (dontShowAgain) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color(0xFF1A0B2E),
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                Text(
                    text = "Don't show again",
                    modifier = Modifier.padding(start = 10.dp),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    color = KreaPalette.CreamMuted,
                )
            }
            Spacer(Modifier.height(10.dp))
            PillButton(
                text = "Start",
                onClick = { onStart(dontShowAgain) },
                container = KreaPalette.Tan,
                contentColor = KreaPalette.Ink,
            )
        }
    }
}
