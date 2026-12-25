package com.krealoop.loopsmith.ui.preview

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.krealoop.loopsmith.data.model.TemplateCard
import com.krealoop.loopsmith.data.model.TemplateModel
import com.krealoop.loopsmith.ui.billing.BillingHeader
import com.krealoop.loopsmith.ui.design.PillButton
import com.krealoop.loopsmith.ui.design.RetryOverlay
import com.krealoop.loopsmith.ui.design.debounceClicks
import com.krealoop.loopsmith.ui.home.creditLabel
import com.krealoop.loopsmith.ui.home.formatCredits
import com.krealoop.loopsmith.ui.design.showKreaToast
import com.krealoop.loopsmith.ui.design.LockedDialogProperties
import com.krealoop.loopsmith.ui.theme.KreaPalette
import kotlinx.coroutines.delay

/** Configure page: selected reference photos, backend model options and Generate CTA. */
@Composable
fun TemplateConfigureScreen(
    card: TemplateCard,
    initialPhotos: List<Uri>,
    submitting: Boolean,
    onBack: () -> Unit,
    onPhotosChanged: (List<Uri>) -> Unit = {},
    onGenerate: (List<Uri>, Int, (String) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val required = card.requiredPhotos
    val photos = remember {
        mutableStateListOf<Uri>().apply { addAll(initialPhotos.take(required)) }
    }
    var modelIndex by rememberSaveable(card.id) { mutableIntStateOf(0) }
    var error by rememberSaveable(card.id) { mutableStateOf<String?>(null) }
    var launchPending by remember { mutableStateOf(false) }
    // Same media failure handling as the upload-photo (preview) page: a failed cover/video shows
    // a Retry overlay and Retry remounts the media so it is requested again.
    var mediaRetryToken by remember(card.id) { mutableIntStateOf(0) }
    var mediaFailed by remember(card.id) { mutableStateOf(false) }
    var mediaRetrying by remember(card.id) { mutableStateOf(false) }
    LaunchedEffect(submitting) {
        if (!submitting) launchPending = false
    }
    LaunchedEffect(launchPending) {
        if (launchPending) {
            delay(1_200)
            launchPending = false
        }
    }
    var confirmLeave by remember { mutableStateOf(false) }
    val requestBack: () -> Unit = {
        if (photos.isNotEmpty()) confirmLeave = true else onBack()
    }
    BackHandler(onBack = requestBack)
    fun addPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val room = (required - photos.size).coerceAtLeast(0)
        if (room == 0) {
            return
        }
        if (uris.size > room) {
            showKreaToast(context, "Need $room more photo(s)")
        }
        photos.addAll(uris.take(room))
        onPhotosChanged(photos.toList())
        val remaining = (required - photos.size).coerceAtLeast(0)
        if (remaining > 0) {
            showKreaToast(context, "Need $remaining more photo(s)")
        }
    }
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(
            maxItems = required.coerceAtLeast(2),
        ),
    ) { uris ->
        addPhotos(uris.orEmpty())
    }
    val singlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        uri?.let { addPhotos(listOf(it)) }
    }
    val options = card.modelOptions
    val quote = card.quotedCost(modelIndex)
    val ready = photos.size >= required

    Box(modifier.fillMaxSize().background(KreaPalette.Ink)) {
        // The template fills the whole screen behind the floating panels.
        key(mediaRetryToken) {
            TemplateMediaFill(
                card = card,
                modifier = Modifier.fillMaxSize(),
                onFailed = { failed ->
                    mediaFailed = failed
                    if (!failed) mediaRetrying = false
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

        // Shared page header style (same metrics as the Recharge title bar).
        Box(Modifier.fillMaxWidth().background(KreaPalette.TopBar)) {
            BillingHeader(
                title = card.name,
                onBack = requestBack,
            )
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(KreaPalette.Ink.copy(alpha = 0.96f))
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 14.dp),
        ) {
                if (required > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Selected Photo",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = KreaPalette.Cream,
                        )
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFF2A1A3A))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = KreaPalette.Tan,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "$required Required",
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                                color = KreaPalette.TanLight,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        photos.forEach { uri ->
                            Box(Modifier.size(68.dp)) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                        .border(1.5.dp, KreaPalette.Tan, CircleShape),
                                ) {
                                    AsyncImage(
                                        model = uri,
                                        contentDescription = "Selected photo",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                    )
                                }
                                Box(
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(KreaPalette.Tan)
                                        .clickable {
                                            photos.remove(uri)
                                            onPhotosChanged(photos.toList())
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove photo",
                                        tint = Color(0xFF1A0B2E),
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            }
                        }
                        val remaining = (required - photos.size).coerceAtLeast(0)
                        repeat(remaining) {
                            Column(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .border(1.dp, KreaPalette.CreamDim.copy(alpha = 0.5f), CircleShape)
                                    .clickable {
                                        val remaining = (required - photos.size).coerceAtLeast(0)
                                        if (remaining == 1) {
                                            singlePicker.launch(
                                                PickVisualMediaRequest(
                                                    ActivityResultContracts.PickVisualMedia.ImageOnly,
                                                ),
                                            )
                                        } else {
                                            picker.launch(
                                                PickVisualMediaRequest(
                                                    ActivityResultContracts.PickVisualMedia.ImageOnly,
                                                ),
                                            )
                                        }
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Upload,
                                    contentDescription = null,
                                    tint = KreaPalette.CreamMuted,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                        }
                    }
                }

                if (options.size > 1) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "GENERATION MODE",
                    modifier = Modifier.padding(bottom = 8.dp),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        letterSpacing = 1.3.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = KreaPalette.CreamMuted,
                )
                Row(
                    modifier = if (options.size > 2) {
                        Modifier.horizontalScroll(rememberScrollState())
                    } else {
                        Modifier.fillMaxWidth()
                    },
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    options.forEachIndexed { index, model ->
                        val on = modelIndex == index
                        Column(
                            Modifier
                                .then(
                                    if (options.size > 2) Modifier.width(148.dp) else Modifier.weight(1f),
                                )
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (on) KreaPalette.Tan else KreaPalette.SurfaceSoft)
                                .clickable { modelIndex = index }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = model.name,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = if (on) Color(0xFF1A0B2E) else KreaPalette.Cream,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (model.description.isNotBlank()) {
                                Text(
                                    text = model.description,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                    color = if (on) Color(0xFF2A1848) else KreaPalette.CreamMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                }

                error?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = KreaPalette.TanLight,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(CircleShape)
                        .background(
                            if (ready && !submitting) KreaPalette.Tan else KreaPalette.SurfaceRaised,
                        )
                        .debounceClicks(windowMillis = 1_000L)
                        .clickable(enabled = ready && !submitting && !launchPending) {
                            if (launchPending) return@clickable
                            launchPending = true
                            error = null
                            onGenerate(photos.toList(), modelIndex) { message ->
                                launchPending = false
                                error = message
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Generate",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = if (ready && !submitting) Color(0xFF1A0B2E) else KreaPalette.CreamDim,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "${formatCredits(quote)} ${creditLabel(quote)}",
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.14f))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                            color = if (ready && !submitting) Color(0xFF1A0B2E) else KreaPalette.CreamDim,
                        )
                    }
                }
        }
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = {},
            properties = LockedDialogProperties,
            containerColor = KreaPalette.Surface,
            titleContentColor = KreaPalette.Cream,
            textContentColor = KreaPalette.CreamMuted,
            title = { Text("Leave this page?") },
            text = { Text("Your selected photos will be lost.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmLeave = false
                    onBack()
                }) {
                    Text("Leave", color = KreaPalette.Peach)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLeave = false }) {
                    Text("Stay", color = KreaPalette.CreamMuted)
                }
            },
        )
    }
}
