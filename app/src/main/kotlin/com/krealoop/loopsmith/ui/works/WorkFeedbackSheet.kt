package com.krealoop.loopsmith.ui.works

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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krealoop.loopsmith.ui.design.PillButton
import com.krealoop.loopsmith.ui.design.showKreaToast
import com.krealoop.loopsmith.ui.design.LockedDialogProperties
import com.krealoop.loopsmith.ui.theme.KreaPalette
import com.krealoop.loopsmith.ui.theme.KreaType
import kotlinx.coroutines.delay

data class FeedbackReason(val type: Long, val label: String)

private val FeedbackReasons = listOf(
    FeedbackReason(0L, "Bug"),
    FeedbackReason(1L, "Payment"),
    FeedbackReason(2L, "Suggestion"),
    FeedbackReason(3L, "Other"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkFeedbackSheet(
    onDismiss: () -> Unit,
    reasons: List<FeedbackReason> = emptyList(),
    onSubmitted: () -> Unit = {},
    onSubmit: (Long, String, (Boolean, String?) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val options = reasons.ifEmpty { FeedbackReasons }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    var selectedType by rememberSaveable(options) {
        mutableStateOf(
            options.firstOrNull { it.label.contains("other", ignoreCase = true) }?.type
                ?: options.last().type,
        )
    }
    var details by rememberSaveable { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showDiscard by remember { mutableStateOf(false) }

    fun requestClose() {
        if (details.isNotBlank()) showDiscard = true else onDismiss()
    }

    LaunchedEffect(Unit) {
        delay(350L)
        focusRequester.requestFocus()
        keyboard?.show()
    }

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
                .heightIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(KreaPalette.SurfaceSoft.copy(alpha = 0.9f))
                        .clickable { requestClose() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = KreaPalette.Cream,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.size(12.dp))
                Text(
                    text = "Feedback",
                    modifier = Modifier.weight(1f),
                    style = KreaType.serifTagline(26.sp, KreaPalette.Cream, italic = false),
                )
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(KreaPalette.SurfaceSoft.copy(alpha = 0.9f))
                        .clickable { requestClose() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = KreaPalette.Cream,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                text = "Help us maintain an exquisite and respectful space. " +
                    "Select the issue that best describes your concern:",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                ),
                color = KreaPalette.CreamMuted,
            )
            Spacer(Modifier.height(18.dp))

            options.forEach { reason ->
                val selected = selectedType == reason.type
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (selected) KreaPalette.SurfaceRaised
                            else Color(0xFF14100D),
                        )
                        .border(
                            1.dp,
                            if (selected) KreaPalette.Tan.copy(alpha = 0.5f)
                            else Color.Transparent,
                            RoundedCornerShape(14.dp),
                        )
                        .clickable { selectedType = reason.type }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = reason.label,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = if (selected) KreaPalette.TanLight else KreaPalette.Cream,
                    )
                    RadioButton(
                        selected = selected,
                        onClick = { selectedType = reason.type },
                        colors = RadioButtonDefaults.colors(
                            selectedColor = KreaPalette.Tan,
                            unselectedColor = KreaPalette.SurfaceRaised,
                        ),
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = details,
                onValueChange = {
                    if (it.length <= 200) {
                        details = it
                        error = null
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 128.dp)
                    .focusRequester(focusRequester),
                placeholder = {
                    Text(
                        "Additional details (optional)...",
                        color = KreaPalette.CreamDim,
                    )
                },
                minLines = 4,
                        shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color(0xFF0E0B09),
                    unfocusedContainerColor = Color(0xFF0E0B09),
                    focusedBorderColor = KreaPalette.Tan.copy(alpha = 0.65f),
                    unfocusedBorderColor = KreaPalette.SurfaceRaised,
                    focusedTextColor = KreaPalette.Cream,
                    unfocusedTextColor = KreaPalette.Cream,
                    cursorColor = KreaPalette.TanLight,
                ),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Strictly confidential",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = KreaPalette.CreamDim,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${details.length} / 200",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = KreaPalette.CreamDim,
                )
            }
            error?.let { message ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = KreaPalette.Peach,
                )
            }

            Spacer(Modifier.height(18.dp))
            PillButton(
                text = "Feedback",
                onClick = {
                    if (submitting) return@PillButton
                    if (details.isBlank()) {
                        error = "Please enter your feedback details."
                        focusRequester.requestFocus()
                        return@PillButton
                    }
                    submitting = true
                    error = null
                    onSubmit(selectedType, details.trim()) { success, message ->
                        submitting = false
                        if (success) {
                            showKreaToast(context, "Feedback submitted")
                            onSubmitted()
                            onDismiss()
                        } else {
                            error = message ?: "Feedback failed. Please try again."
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

    if (showDiscard) {
        AlertDialog(
            onDismissRequest = {},
            properties = LockedDialogProperties,
            containerColor = KreaPalette.ProfileCard,
            titleContentColor = KreaPalette.Cream,
            textContentColor = KreaPalette.CreamMuted,
            title = { Text("Discard feedback?") },
            text = { Text("Your feedback has not been submitted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscard = false
                        onDismiss()
                    },
                ) {
                    Text("Discard", color = KreaPalette.Peach)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscard = false }) {
                    Text("Keep editing", color = KreaPalette.CreamMuted)
                }
            },
        )
    }
}
