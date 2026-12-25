package com.krealoop.loopsmith.ui.preview

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krealoop.loopsmith.ui.design.PillButton
import com.krealoop.loopsmith.ui.design.showKreaToast
import com.krealoop.loopsmith.ui.theme.KreaPalette

private val ReportReasons = listOf(
    1L to "Nudity Or Sexual",
    2L to "Hateful Or Abusive",
    3L to "Violence Scene",
    4L to "Political Issue",
    5L to "Alleged Copyright Infringement",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportTemplateSheet(
    onDismiss: () -> Unit,
    onSubmit: (Long, String, (Boolean, String?) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selected by rememberSaveable { mutableStateOf(ReportReasons.first().first) }
    var submitting by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = {},
        sheetState = sheetState,
        properties = ModalBottomSheetProperties(
            shouldDismissOnBackPress = false,
            shouldDismissOnClickOutside = false,
        ),
        sheetGesturesEnabled = false,
        containerColor = Color(0xFF1C1714),
        contentColor = KreaPalette.Cream,
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(KreaPalette.SurfaceRaised),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Report Template",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = KreaPalette.Cream,
                )
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(KreaPalette.SurfaceRaised)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = KreaPalette.CreamMuted,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Why are you reporting this template?",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                color = KreaPalette.CreamMuted,
            )
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ReportReasons.forEach { (id, label) ->
                    val selectedRow = selected == id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (selectedRow) Color(0xFF241A33) else KreaPalette.SurfaceSoft,
                            )
                            .border(
                                width = 1.dp,
                                color = if (selectedRow) KreaPalette.Tan else KreaPalette.SurfaceRaised,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clickable { selected = id }
                            .padding(horizontal = 16.dp, vertical = 17.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = label,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                            color = if (selectedRow) KreaPalette.Cream else KreaPalette.CreamMuted,
                        )
                        Box(
                            Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .border(
                                    width = 1.5.dp,
                                    color = if (selectedRow) KreaPalette.Tan else KreaPalette.CreamDim,
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selectedRow) {
                                Box(
                                    Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(KreaPalette.Tan),
                                )
                            }
                        }
                    }
                }
            }
            error?.let { message ->
                Spacer(Modifier.height(10.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = KreaPalette.TanLight,
                )
            }
            Spacer(Modifier.height(18.dp))
            PillButton(
                text = "Submit Report",
                onClick = {
                    if (submitting) return@PillButton
                    val label = ReportReasons.first { it.first == selected }.second
                    submitting = true
                    error = null
                    onSubmit(selected, label) { success, message ->
                        submitting = false
                        if (success) {
                            showKreaToast(context, "Report success")
                            onDismiss()
                        } else {
                            error = message?.takeIf { it.isNotBlank() }
                                ?: "Report failed. Please try again."
                        }
                    }
                },
                loading = submitting,
                enabled = !submitting,
                container = KreaPalette.Tan,
                contentColor = Color(0xFF1A0B2E),
                height = 52.dp,
            )
        }
    }
}
