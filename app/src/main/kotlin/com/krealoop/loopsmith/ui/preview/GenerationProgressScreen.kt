package com.krealoop.loopsmith.ui.preview

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krealoop.loopsmith.data.model.GenerationState
import com.krealoop.loopsmith.ui.design.LockedDialogProperties
import com.krealoop.loopsmith.ui.theme.KreaPalette
import com.krealoop.loopsmith.ui.works.TaskProgressRules
import com.krealoop.loopsmith.ui.works.WorkProgressTracker
import kotlinx.coroutines.delay

/**
 * Compact upload / generation dialog. A finished task is handled by the caller, which replaces
 * this dialog with the work detail screen and clears the progress state.
 */
@Composable
fun GenerationProgressScreen(
    uploading: Boolean,
    uploadPercent: Int?,
    generation: GenerationState?,
    showSpeedUp: Boolean = true,
    modifier: Modifier = Modifier,
    onRunInBackground: () -> Unit,
    onRecharge: () -> Unit,
) {
    val finished = generation?.finished == true
    val failed = generation?.failed == true
    // Modal progress: hardware back cannot dismiss it. Only the explicit
    // Run in Background action may leave the progress state.
    BackHandler { }

    val baseProgress = when {
        uploading -> (uploadPercent ?: 0) / 100f
        generation != null -> generation.progress.coerceIn(0f, 1f)
        else -> 0f
    }
    val progressKey = generation?.taskId.orEmpty()
    val startedAt = generation?.startedAt ?: 0L
    val percent by produceState(
        initialValue = inProgressPercent(progressKey, startedAt),
        progressKey,
        startedAt,
        uploading,
        finished,
        failed,
    ) {
        if (uploading || finished || failed || progressKey.isBlank()) return@produceState
        while (true) {
            value = inProgressPercent(progressKey, startedAt)
            WorkProgressTracker.record(progressKey, value / 100f)
            delay(1_000L)
        }
    }
    val progress = if (uploading) baseProgress else percent / 100f
    val percentLabel = if (uploading) {
        (baseProgress * 100).toInt().coerceIn(0, 100)
    } else {
        percent
    }
    val canRunInBackground = !uploading &&
        !finished &&
        !failed &&
        generation?.taskId?.isNotBlank() == true
    var confirmBackground by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .clip(RoundedCornerShape(24.dp))
                .background(KreaPalette.InkDeep)
                .padding(horizontal = 20.dp, vertical = 50.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (uploading) {
                    // Before the task exists there is no meaningful percentage yet. Use the
                    // indeterminate ring so the large circle visibly rotates while uploading.
                    CircularProgressIndicator(
                        modifier = Modifier.size(136.dp),
                        color = KreaPalette.Tan,
                        trackColor = KreaPalette.SurfaceRaised,
                        strokeWidth = 4.dp,
                    )
                } else {
                    RotatingProgressRing(
                        progress = progress,
                        modifier = Modifier.size(136.dp),
                    )
                }
                Column(
                    modifier = Modifier.width(108.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = when {
                            failed -> Icons.Rounded.Refresh
                            uploading -> Icons.Rounded.Upload
                            else -> Icons.Rounded.Bolt
                        },
                        contentDescription = null,
                        tint = KreaPalette.TanLight,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = when {
                            failed -> "Failed"
                            finished -> "Completed"
                            uploading && percentLabel < 100 -> "Uploading photos..."
                            else -> "Creating..."
                        },
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = if (uploading && percentLabel < 100) 15.sp else 18.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = KreaPalette.Cream,
                        textAlign = TextAlign.Center,
                                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = when {
                            uploading && percentLabel < 100 -> "$percentLabel% uploaded"
                            uploading -> "Starting the task..."
                            else -> {
                                val status = generation?.label
                                    ?.takeIf { it.isNotBlank() }
                                    ?: "In progress"
                                "$status · $percentLabel%"
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp,
                        ),
                        color = KreaPalette.TanLight,
                        textAlign = TextAlign.Center,
                                    )
                }
            }

            if (failed) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = generation?.message?.takeIf { it.isNotBlank() }
                        ?: "Generation failed",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                    ),
                    color = KreaPalette.CreamMuted,
                    textAlign = TextAlign.Center,
                )
            }

            if (!finished) {
                Spacer(Modifier.height(18.dp))
                if (showSpeedUp) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(CircleShape)
                            .background(KreaPalette.Tan)
                            .clickable(onClick = onRecharge),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = Color(0xFF1A0B2E),
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = "Speed Up • Recharge",
                                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                                color = Color(0xFF1A0B2E),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                if (canRunInBackground) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(CircleShape)
                            .border(1.dp, KreaPalette.SurfaceRaised, CircleShape)
                            .clickable { confirmBackground = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = KreaPalette.CreamMuted,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = "Run in Background",
                                style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                                color = KreaPalette.Cream,
                            )
                        }
                    }
                }
            }
        }
    }
    if (confirmBackground) {
        AlertDialog(
            onDismissRequest = {},
            properties = LockedDialogProperties,
            containerColor = KreaPalette.ProfileCard,
            titleContentColor = KreaPalette.Cream,
            textContentColor = KreaPalette.CreamMuted,
            title = { Text("Run in background?") },
            text = {
                Text(
                    "Continue this creation in the background? When it finishes, " +
                        "open Profile and view the work in the Completed list.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmBackground = false
                        onRunInBackground()
                    },
                ) {
                    Text("Confirm", color = KreaPalette.TanLight)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmBackground = false }) {
                    Text("Cancel", color = KreaPalette.CreamMuted)
                }
            },
        )
    }
}

private fun inProgressPercent(orderId: String, startedAtMs: Long): Int {
    val remembered = (WorkProgressTracker.progress(orderId) * 100f).toInt()
    return TaskProgressRules.display(startedAtMs, remembered)
}

@Composable
private fun RotatingProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "creation-ring")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "creation-ring-rotation",
    )
    Canvas(modifier) {
        val stroke = 4.dp.toPx()
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        val topLeft = Offset(inset, inset)
        drawArc(
            color = KreaPalette.SurfaceRaised,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(stroke),
        )
        val sweep = (360f * progress.coerceIn(0f, 1f)).coerceIn(8f, 360f)
        drawArc(
            color = KreaPalette.Tan,
            startAngle = -90f + rotation,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
    }
}