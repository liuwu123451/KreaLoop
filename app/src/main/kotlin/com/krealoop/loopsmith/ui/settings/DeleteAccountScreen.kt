package com.krealoop.loopsmith.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Paid
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.krealoop.loopsmith.ui.billing.BillingHeader
import com.krealoop.loopsmith.ui.design.BackCircle
import com.krealoop.loopsmith.ui.design.PillButton
import com.krealoop.loopsmith.ui.home.formatCredits
import com.krealoop.loopsmith.ui.theme.KreaPalette
import com.krealoop.loopsmith.ui.theme.KreaType

/** Full-screen destructive account deletion flow, with an explicit irreversible-action dialog. */
@Composable
fun DeleteAccountScreen(
    balance: Double,
    email: String,
    deleting: Boolean,
    error: String?,
    onBack: () -> Unit,
    onConfirmDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var accepted by rememberSaveable { mutableStateOf(false) }
    var showConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        BillingHeader(
            title = "Delete Account",
            onBack = { if (!deleting) onBack() },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(18.dp))
            Box(
                Modifier
                    .size(82.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF3A2320)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = KreaPalette.Negative,
                    modifier = Modifier.size(32.dp),
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = "Delete Account",
                style = KreaType.serifTagline(38.sp, KreaPalette.Cream, italic = false),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "This action is permanent and cannot be reversed.",
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 23.sp),
                color = KreaPalette.CreamMuted,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(30.dp))

            Text(
                text = "CONSEQUENCES & LOST DATA",
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.sp,
                    letterSpacing = 1.7.sp,
                ),
                color = KreaPalette.CreamMuted,
            )
            Spacer(Modifier.height(12.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(KreaPalette.ProfileCard),
            ) {
                RiskRow(
                    icon = {
                        Icon(
                            Icons.Outlined.DeleteForever,
                            contentDescription = null,
                            tint = KreaPalette.TanLight,
                            modifier = Modifier.size(21.dp),
                        )
                    },
                    title = "Data Loss",
                    body = "All your generated art, saved templates, and generation history will be permanently deleted from our servers.",
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .height(1.dp)
                        .background(KreaPalette.Hairline),
                )
                RiskRow(
                    icon = {
                        Icon(
                            Icons.Outlined.Paid,
                            contentDescription = null,
                            tint = KreaPalette.TanLight,
                            modifier = Modifier.size(21.dp),
                        )
                    },
                    title = "Remaining Credits",
                    body = "Any unused KreaLoop credits will be forfeited immediately.",
                )
            }
            Spacer(Modifier.height(22.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(KreaPalette.Surface)
                    .padding(horizontal = 18.dp, vertical = 17.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.AccountBalanceWallet,
                    contentDescription = null,
                    tint = KreaPalette.CreamMuted,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Associated KreaLoop Balance",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                    color = KreaPalette.Cream,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatCredits(balance),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = KreaPalette.TanLight,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (balance > 1.0) "Credits" else "credit",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = KreaPalette.CreamMuted,
                )
            }
            Spacer(Modifier.height(22.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(KreaPalette.ProfileCard)
                    .clickable(enabled = !deleting) { accepted = !accepted }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Checkbox(
                    checked = accepted,
                    onCheckedChange = { accepted = it },
                    enabled = !deleting,
                    colors = CheckboxDefaults.colors(
                        checkedColor = KreaPalette.Tan,
                        checkmarkColor = KreaPalette.Ink,
                        uncheckedColor = KreaPalette.CreamMuted,
                    ),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "I understand that this action is irreversible and I wish to proceed with deleting my KreaLoop account.",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 21.sp),
                    color = KreaPalette.Cream,
                )
            }

            if (!error.isNullOrBlank()) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                    color = KreaPalette.Negative,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(26.dp))
            PillButton(
                text = "Permanently Delete Account",
                onClick = { showConfirm = true },
                modifier = Modifier.fillMaxWidth(),
                container = Color(0xFF5A302E),
                contentColor = Color(0xFFF1B5AB),
                height = 58.dp,
                enabled = accepted && !deleting,
                leading = {
                    Icon(
                        imageVector = Icons.Outlined.PersonRemove,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                },
            )
            Spacer(Modifier.height(12.dp))
            PillButton(
                text = "Cancel & Keep Account",
                onClick = onBack,
                modifier = Modifier.fillMaxWidth(),
                container = KreaPalette.SurfaceRaised,
                contentColor = KreaPalette.Cream,
                height = 56.dp,
                enabled = !deleting,
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showConfirm) {
        DeleteAccountConfirmDialog(
            deleting = deleting,
            error = error,
            onDismiss = { if (!deleting) showConfirm = false },
            onConfirm = onConfirmDelete,
        )
    }
}

@Composable
private fun RiskRow(
    icon: @Composable () -> Unit,
    title: String,
    body: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 18.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(KreaPalette.SurfaceRaised),
            contentAlignment = Alignment.Center,
        ) {
            icon()
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = KreaPalette.Cream,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 21.sp),
                color = KreaPalette.ProfileMuted,
            )
        }
    }
}

@Composable
private fun DeleteAccountConfirmDialog(
    deleting: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xFF1C1714))
                .padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .size(78.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF3A2320)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = KreaPalette.Negative,
                    modifier = Modifier.size(32.dp),
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = "Delete Account?",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = KreaPalette.Cream,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "This action cannot be undone. Your account and all associated data will be permanently removed.",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 22.sp),
                color = KreaPalette.CreamMuted,
                textAlign = TextAlign.Center,
            )
            if (!error.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                    color = KreaPalette.Negative,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(24.dp))
            PillButton(
                text = "Delete Permanently",
                onClick = onConfirm,
                modifier = Modifier.fillMaxWidth(),
                container = Color(0xFF5A302E),
                contentColor = Color(0xFFF1B5AB),
                height = 54.dp,
                enabled = !deleting,
                loading = deleting,
            )
            Spacer(Modifier.height(12.dp))
            PillButton(
                text = "Keep Account",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                container = Color(0xFF332E2A),
                contentColor = KreaPalette.Cream,
                height = 54.dp,
                enabled = !deleting,
            )
        }
    }
}
