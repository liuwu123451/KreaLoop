package com.krealoop.loopsmith.ui.complaint

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.video.videoFrameMillis
import com.krealoop.loopsmith.ui.billing.BillingHeader
import com.krealoop.loopsmith.ui.design.Eyebrow
import com.krealoop.loopsmith.ui.design.PillButton
import com.krealoop.loopsmith.ui.design.LockedDialogProperties
import com.krealoop.loopsmith.ui.theme.KreaPalette
import com.krealoop.loopsmith.ui.theme.KreaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class ComplaintCategory(
    val label: String,
    val type: Long,
    val icon: ImageVector,
)

private val categories = listOf(
    ComplaintCategory("Bug", 3L, Icons.Outlined.BugReport),
    ComplaintCategory("Payment", 1L, Icons.Outlined.CreditCard),
    ComplaintCategory("Suggestion", 2L, Icons.Outlined.Lightbulb),
    ComplaintCategory("Other", 0L, Icons.Outlined.MoreHoriz),
)

/** Feedback form backed by the customer-service send-chat endpoint. */
@Composable
fun ComplaintSubmitScreen(
    sending: Boolean,
    error: String?,
    onBack: () -> Unit,
    onSubmit: (category: Long, description: String, attachments: List<Uri>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var category by remember { mutableStateOf(categories.first { it.type == 0L }) }
    var description by remember { mutableStateOf("") }
    var attachments by remember { mutableStateOf(emptyList<Uri>()) }
    var localError by remember { mutableStateOf<String?>(null) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    val hasDraft = description.isNotBlank() || attachments.isNotEmpty()
    val requestBack: () -> Unit = {
        if (hasDraft) showDiscardDialog = true else onBack()
    }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboard?.show()
    }

    BackHandler(enabled = hasDraft) { showDiscardDialog = true }

    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNullOrEmpty()) return@rememberLauncherForActivityResult
        val room = (3 - attachments.size).coerceAtLeast(0)
        if (room == 0) {
            localError = ATTACHMENT_RULE
            return@rememberLauncherForActivityResult
        }
        if (uris.size > room) localError = ATTACHMENT_RULE
        scope.launch {
            val accepted = mutableListOf<Uri>()
            var rejected: String? = null
            withContext(Dispatchers.IO) {
                for (uri in uris.take(room)) {
                    val reason = validateAttachment(context, uri)
                    if (reason != null) {
                        rejected = reason
                    } else {
                        accepted += uri
                    }
                }
            }
            attachments = attachments + accepted
            if (rejected != null) localError = ATTACHMENT_RULE
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        BillingHeader(title = "Submit Complaint", onBack = requestBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(6.dp))
            Eyebrow("SUPPORT TICKET", color = KreaPalette.TanLight)
            Spacer(Modifier.height(5.dp))
            Text(
                text = "Submit Complaint",
                style = KreaType.serifTagline(34.sp, KreaPalette.Cream, italic = false),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Encountered an issue or glitch during generation? Help our engineers refine your studio experience.",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 23.sp),
                color = KreaPalette.CreamMuted,
            )
            Spacer(Modifier.height(28.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "What can we improve?",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                    color = KreaPalette.Cream,
                )
                Text(
                    text = " *",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                    color = KreaPalette.TanLight,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "SELECT ONE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        letterSpacing = 1.2.sp,
                    ),
                    color = KreaPalette.CreamDim,
                )
            }
            Spacer(Modifier.height(12.dp))
            categories.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { item ->
                        CategoryButton(
                            item = item,
                            selected = category == item,
                            onClick = { category = item },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Description",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                    color = KreaPalette.Cream,
                )
                Text(
                    text = " *",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                    color = KreaPalette.TanLight,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${description.length} / 500",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = KreaPalette.CreamDim,
                )
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = description,
                onValueChange = { if (it.length <= 500) description = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .focusRequester(focusRequester),
                placeholder = {
                    Text(
                        text = "Please provide details about your issue, steps to reproduce, or generation ID...",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                        color = KreaPalette.CreamDim,
                    )
                },
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = KreaPalette.Surface,
                    unfocusedContainerColor = KreaPalette.Surface,
                    focusedBorderColor = KreaPalette.Tan,
                    unfocusedBorderColor = Color.Transparent,
                    cursorColor = KreaPalette.TanLight,
                    focusedTextColor = KreaPalette.Cream,
                    unfocusedTextColor = KreaPalette.Cream,
                ),
                maxLines = 7,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Include Model & Prompt details if applicable",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = KreaPalette.CreamDim,
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { description = "" }) {
                    Text("Clear", color = KreaPalette.CreamMuted)
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Attachments",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                    color = KreaPalette.Cream,
                )
                Text(
                    text = "  (Optional)",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = KreaPalette.CreamMuted,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${attachments.size} / 3",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = KreaPalette.CreamDim,
                )
            }
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(KreaPalette.Surface)
                    .clickable(enabled = attachments.size < 3 && !sending) {
                        picker.launch(arrayOf("image/*", "video/*"))
                    },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(KreaPalette.SurfaceRaised),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudUpload,
                            contentDescription = null,
                            tint = KreaPalette.TanLight,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Spacer(Modifier.height(9.dp))
                    Text(
                        text = "Upload Images or Videos",
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 16.sp),
                        color = KreaPalette.Cream,
                    )
                    Text(
                        text = "Images 10 MB or less · Videos under 20 MB",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = KreaPalette.CreamDim,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(3) { index ->
                    val uri = attachments.getOrNull(index)
                    AttachmentSlot(
                        uri = uri,
                        index = index,
                        context = context,
                        onPick = {
                            if (!sending) {
                                picker.launch(arrayOf("image/*", "video/*"))
                            }
                        },
                        onRemove = {
                            if (!sending) {
                                attachments = attachments.filterIndexed { i, _ -> i != index }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            val shownError = localError ?: error
            if (!shownError.isNullOrBlank()) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = shownError,
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                    color = KreaPalette.Negative,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(24.dp))
            PillButton(
                text = "Submit Complaint",
                onClick = {
                    localError = null
                    onSubmit(category.type, description.trim(), attachments)
                },
                modifier = Modifier.fillMaxWidth(),
                container = KreaPalette.Tan,
                contentColor = Color(0xFF1A0B2E),
                height = 56.dp,
                enabled = description.isNotBlank() && !sending,
                loading = sending,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Tickets are typically reviewed by human curatorship within 4 hours.",
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 16.sp),
                color = KreaPalette.CreamDim,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = {},
            properties = LockedDialogProperties,
            containerColor = KreaPalette.ProfileCard,
            titleContentColor = KreaPalette.Cream,
            textContentColor = KreaPalette.ProfileMuted,
            title = { Text("Discard this complaint?") },
            text = { Text("Your description or attachments will be lost if you leave.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onBack()
                    },
                ) {
                    Text("Leave", color = KreaPalette.Negative)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Keep Editing", color = KreaPalette.TanLight)
                }
            },
        )
    }
}

@Composable
private fun CategoryButton(
    item: ComplaintCategory,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) KreaPalette.Tan else KreaPalette.SurfaceRaised)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = null,
            tint = if (selected) Color(0xFF1A0B2E) else KreaPalette.CreamMuted,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = item.label,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
            color = if (selected) Color(0xFF1A0B2E) else KreaPalette.CreamMuted,
            maxLines = 1,
        )
    }
}

@Composable
private fun AttachmentSlot(
    uri: Uri?,
    index: Int,
    context: Context,
    onPick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val mime = uri?.let { context.contentResolver.getType(it).orEmpty() }.orEmpty()
    val isImage = mime.startsWith("image/")
    val isVideo = mime.startsWith("video/")
    Box(
        modifier = modifier
            .aspectRatio(1.2f)
            .clip(RoundedCornerShape(16.dp))
            .background(KreaPalette.SurfaceRaised)
            .clickable { if (uri == null) onPick() },
        contentAlignment = Alignment.Center,
    ) {
        when {
            uri == null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = if (index == 2) Icons.Outlined.VideoFile else Icons.Outlined.CloudUpload,
                    contentDescription = null,
                    tint = KreaPalette.CreamMuted,
                    modifier = Modifier.size(21.dp),
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "Slot ${index + 1}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = KreaPalette.CreamDim,
                )
            }

            isImage -> AsyncImage(
                model = uri,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )

            // A video shows its own first frame as the cover (Coil's VideoFrameDecoder), with a
            // play badge and the file name on top, so it reads as a video rather than an image.
            isVideo -> {
                val cover = remember(uri) {
                    ImageRequest.Builder(context)
                        .data(uri)
                        // Grab a frame slightly into the clip: frame 0 is often a black fade-in.
                        .videoFrameMillis(VIDEO_COVER_FRAME_MILLIS)
                        .build()
                }
                AsyncImage(
                    model = cover,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                // Dark scrim keeps the badge and name readable over bright frames.
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.28f)),
                )
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0xCC161310)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Video",
                        tint = KreaPalette.Cream,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VideoFile,
                        contentDescription = null,
                        tint = KreaPalette.TanLight,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = queryFileName(context, uri),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = KreaPalette.Cream,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            else -> Column(
                modifier = Modifier.padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Description,
                    contentDescription = null,
                    tint = KreaPalette.TanLight,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = queryFileName(context, uri),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = KreaPalette.CreamMuted,
                )
            }
        }
        if (uri != null) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color(0xCC161310))
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Remove attachment",
                    tint = KreaPalette.Cream,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

private const val IMAGE_MAX_BYTES = 10 * 1024 * 1024L
private const val VIDEO_MAX_BYTES = 20 * 1024 * 1024L
/** Frame used as a video's cover thumbnail; frame 0 is often a black fade-in. */
private const val VIDEO_COVER_FRAME_MILLIS = 300L
private const val ATTACHMENT_RULE =
    "Attachments: up to 3 files. Images must be 10 MB or less; videos must be under 20 MB."

/** Returns null for an acceptable file, otherwise the rejection reason. */
private fun validateAttachment(context: Context, uri: Uri): String? {
    val mime = context.contentResolver.getType(uri).orEmpty()
    val isImage = mime.startsWith("image/")
    val isVideo = mime.startsWith("video/")
    if (!isImage && !isVideo) return "Unsupported file type."
    val size = queryFileSize(context, uri)
    if (isImage && size > IMAGE_MAX_BYTES) return "Image is larger than 10 MB."
    if (isVideo && size >= VIDEO_MAX_BYTES) return "Video is 20 MB or larger."
    return null
}

private fun queryFileSize(context: Context, uri: Uri): Long {
    var size = -1L
    context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val index = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (index >= 0 && !cursor.isNull(index)) size = cursor.getLong(index)
        }
    }
    return size
}

private fun queryFileName(context: Context, uri: Uri): String {
    var name = "Attachment"
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0) name = cursor.getString(index).orEmpty().ifBlank { "Attachment" }
        }
    }
    return name
}
