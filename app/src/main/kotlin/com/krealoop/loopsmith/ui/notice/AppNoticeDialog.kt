package com.krealoop.loopsmith.ui.notice

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil3.compose.AsyncImage
import coil3.compose.SubcomposeAsyncImage
import coil3.compose.SubcomposeAsyncImageContent
import com.krealoop.loopsmith.data.model.AppNotice
import com.krealoop.loopsmith.ui.design.LockedDialogProperties
import com.krealoop.loopsmith.ui.design.PillButton
import com.krealoop.loopsmith.ui.design.showKreaToast
import com.krealoop.loopsmith.ui.theme.KreaPalette

/** Global / push notice dialog. Both Close and the configured action close the notice. */
@Composable
fun AppNoticeDialog(
    notice: AppNotice,
    actionLabel: String?,
    onClose: () -> Unit,
    onAction: () -> Unit,
    onMarkRead: () -> Unit = {},
) {
    val context = LocalContext.current
    val textScroll = rememberScrollState()
    val screenHeight = LocalConfiguration.current.screenHeightDp
    val dialogMaxHeight = (screenHeight * 0.86f).dp
    val imageMaxHeight = (screenHeight * 0.28f).dp
    Dialog(
        onDismissRequest = {},
        properties = LockedDialogProperties,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (notice.isMigration) Modifier.heightIn(max = dialogMaxHeight) else Modifier,
                )
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xFF1C1714))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (notice.imageUrl.isNotBlank()) {
                if (notice.isMigration) {
                    MigrationNoticeImage(url = notice.imageUrl, maxHeight = imageMaxHeight)
                } else {
                    AsyncImage(
                        model = notice.imageUrl,
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                            .clip(RoundedCornerShape(16.dp)),
                        contentScale = ContentScale.Crop,
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (notice.isMigration) {
                            Modifier.weight(1f, fill = false).verticalScroll(textScroll)
                        } else {
                            Modifier.heightIn(max = 280.dp).verticalScroll(textScroll)
                        },
                    ),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = notice.title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = KreaPalette.Cream,
                )
                Spacer(Modifier.height(4.dp))
                if (notice.segments.isNotEmpty()) {
                    notice.segments.forEach { segment ->
                        if (segment.copyable) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = segment.text,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 14.sp,
                                        lineHeight = 21.sp,
                                    ),
                                    color = KreaPalette.TanLight,
                                )
                                Box(
                                    Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            onMarkRead()
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                                                as ClipboardManager
                                            clipboard.setPrimaryClip(
                                                ClipData.newPlainText("Notice", segment.text),
                                            )
                                            showKreaToast(context, "Copied successfully")
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCopy,
                                        contentDescription = "Copy",
                                        tint = KreaPalette.TanLight,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = segment.text,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 14.sp,
                                    lineHeight = 21.sp,
                                ),
                                color = KreaPalette.CreamMuted,
                            )
                        }
                    }
                } else {
                    Text(
                        text = notice.body,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                            lineHeight = 21.sp,
                        ),
                        color = KreaPalette.CreamMuted,
                    )
                }
            }
            Spacer(Modifier.height(22.dp))
            if (actionLabel != null) {
                PillButton(
                    text = actionLabel,
                    onClick = onAction,
                    modifier = Modifier.fillMaxWidth(),
                    container = KreaPalette.Tan,
                    contentColor = Color(0xFF1A0B2E),
                    height = 52.dp,
                )
                Spacer(Modifier.height(10.dp))
            }
            PillButton(
                text = "Close",
                onClick = onClose,
                modifier = Modifier.fillMaxWidth(),
                container = Color(0xFF332E2A),
                contentColor = KreaPalette.Cream,
                height = 52.dp,
            )
        }
    }
}

/** Type-15 migration art: original ratio, scaled down only so the buttons stay on screen. */
@Composable
private fun MigrationNoticeImage(url: String, maxHeight: Dp) {
    SubcomposeAsyncImage(
        model = url,
        contentDescription = null,
        modifier = Modifier.fillMaxWidth(),
        contentScale = ContentScale.Fit,
    ) {
        val size = painter.intrinsicSize
        val ratio = if (
            size.width.isFinite() &&
            size.height.isFinite() &&
            size.width > 0f &&
            size.height > 0f
        ) {
            size.width / size.height
        } else {
            null
        }
        val imageScope = this
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val imageHeight = if (ratio != null) (maxWidth / ratio).coerceAtMost(maxHeight) else maxHeight
            val imageWidth = if (ratio != null) imageHeight * ratio else maxWidth
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                imageScope.SubcomposeAsyncImageContent(
                    modifier = Modifier
                        .width(imageWidth)
                        .height(imageHeight)
                        .clip(RoundedCornerShape(16.dp)),
                    contentScale = ContentScale.Fit,
                )
            }
        }
    }
}
