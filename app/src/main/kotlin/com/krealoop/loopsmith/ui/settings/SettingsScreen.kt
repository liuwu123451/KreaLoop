package com.krealoop.loopsmith.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.SystemClock
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.HeadsetMic
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Paid
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krealoop.loopsmith.BuildConfig
import com.krealoop.loopsmith.R
import com.krealoop.loopsmith.data.model.AccountInfo
import com.krealoop.loopsmith.data.network.DeviceId
import com.krealoop.loopsmith.image.KreaAsyncImage
import com.krealoop.loopsmith.ui.KreaUiState
import com.krealoop.loopsmith.ui.billing.BillingHeader
import com.krealoop.loopsmith.ui.design.BackCircle
import com.krealoop.loopsmith.ui.design.LoginRequiredDialog
import com.krealoop.loopsmith.ui.design.PillButton
import com.krealoop.loopsmith.ui.home.creditLabel
import com.krealoop.loopsmith.ui.home.formatCredits
import com.krealoop.loopsmith.ui.design.LockedDialogProperties
import com.krealoop.loopsmith.ui.design.showKreaToast
import com.krealoop.loopsmith.ui.theme.KreaPalette
import com.krealoop.loopsmith.ui.theme.KreaType
import com.krealoop.loopsmith.ui.theme.KreaLoopTheme

/**
 * Settings entry (gear): account / guest card, credits, feedback, policy links, sign out.
 * The guest variant replaces the account card with the "Sign in to KreaLoop" card.
 */
@Composable
fun SettingsScreen(
    state: KreaUiState,
    onBack: () -> Unit,
    onSignIn: (source: Int) -> Unit,
    onSignOut: () -> Unit,
    onOpenCredits: () -> Unit,
    onDeleteAccount: () -> Unit = {},
    onOpenComplaint: () -> Unit = {},
    complaintUnread: Int = 0,
    onOpenWeb: (String, String) -> Unit = { _, _ -> },
    useMockAttribution: Boolean = false,
    onSelectAttribution: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val signedIn = state.signedIn
    val uriHandler = LocalUriHandler.current
    val supportEmail = state.basicInfo.supportEmail
    var showSignOut by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showLinkError by remember { mutableStateOf(false) }
    var aboutTaps by remember { mutableIntStateOf(0) }
    var lastAboutTapAt by remember { mutableLongStateOf(0L) }
    val context = LocalContext.current
    var showLoginRequired by remember { mutableStateOf(false) }
    var loginSource by remember { mutableIntStateOf(4) }

    fun openUrl(url: String) {
        if (url.isNotBlank()) runCatching { uriHandler.openUri(url) }
    }

    fun openPolicy(title: String, url: String) {
        if (url.isBlank()) {
            showLinkError = true
        } else {
            onOpenWeb(title, url)
        }
    }

    fun contactSupport(subject: String) {
        if (supportEmail.isNotBlank()) {
            openUrl("mailto:$supportEmail?subject=${subject.replace(" ", "%20")}")
        }
    }

    Column(modifier.fillMaxSize()) {
        BillingHeader(title = "Settings", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            if (signedIn) {
                AccountCard(state = state)
            } else {
                GuestCard()
            }
            Spacer(Modifier.height(24.dp))

            SectionLabel(if (signedIn) "ACCOUNT" else "ACCOUNT & PRIVILEGES")
            SettingsGroup {
                SettingsRow(
                    icon = Icons.Outlined.Paid,
                    title = "Credits Details",
                    trailing = if (signedIn) null else "${formatCredits(state.account.balance)} ${creditLabel(state.account.balance)}",
                    onClick = {
                        if (signedIn) {
                            onOpenCredits()
                        } else {
                            loginSource = 3
                            showLoginRequired = true
                        }
                    },
                    showDivider = true,
                )
                SettingsRow(
                    icon = Icons.Outlined.ChatBubbleOutline,
                    title = "Complaint",
                    onClick = {
                        if (signedIn) {
                            onOpenComplaint()
                        } else {
                            loginSource = 5
                            showLoginRequired = true
                        }
                    },
                    showDivider = false,
                    dot = signedIn && complaintUnread > 0,
                )
            }
            Spacer(Modifier.height(24.dp))

            SectionLabel(if (signedIn) "INFORMATION" else "INFORMATION & POLICIES")
            SettingsGroup {
                SettingsRow(
                    icon = Icons.Outlined.Shield,
                    title = "Privacy Policy",
                    onClick = { openPolicy("Privacy Policy", state.basicInfo.privacyUrl) },
                    showDivider = true,
                )
                SettingsRow(
                    icon = Icons.Outlined.Description,
                    title = "Terms of Service",
                    onClick = { openPolicy("Terms of Service", state.basicInfo.userAgreement) },
                    showDivider = true,
                )
                if (state.basicInfo.faqUrl.isNotBlank()) {
                    SettingsRow(
                        icon = Icons.Outlined.HelpOutline,
                        title = "FAQ",
                        onClick = { openPolicy("FAQ", state.basicInfo.faqUrl) },
                        showDivider = true,
                    )
                }
                SettingsRow(
                    icon = Icons.Outlined.HeadsetMic,
                    title = "Contact Support",
                    onClick = { contactSupport("KreaLoop support") },
                    showDivider = true,
                )
                SettingsRow(
                    icon = Icons.Outlined.Info,
                    title = "About KreaLoop",
                    trailing = "Version ${BuildConfig.VERSION_NAME}",
                    onClick = {
                        val now = SystemClock.elapsedRealtime()
                        aboutTaps = if (now - lastAboutTapAt > 1_500L) 1 else aboutTaps + 1
                        lastAboutTapAt = now
                        if (aboutTaps >= 5) {
                            aboutTaps = 0
                            showAbout = true
                        }
                    },
                    showDivider = false,
                )
            }
            if (BuildConfig.DEBUG) {
                Spacer(Modifier.height(24.dp))
                SectionLabel("DEBUG")
                SettingsGroup {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Text(
                            text = "Attribution Source",
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                            color = KreaPalette.Cream,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AttributionModeChip(
                                label = "AppsFlyer",
                                selected = !useMockAttribution,
                                onClick = { onSelectAttribution(false) },
                            )
                            AttributionModeChip(
                                label = "Mock",
                                selected = useMockAttribution,
                                onClick = { onSelectAttribution(true) },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(26.dp))

            if (signedIn) {
                PillButton(
                    text = "Sign Out",
                    onClick = { showSignOut = true },
                    container = KreaPalette.ProfileCard,
                    contentColor = KreaPalette.Cream,
                    height = 52.dp,
                    enabled = !state.signingOut,
                    loading = state.signingOut,
                    leading = {
                        Icon(
                            imageVector = Icons.Outlined.Logout,
                            contentDescription = null,
                            tint = KreaPalette.Cream,
                            modifier = Modifier.size(19.dp),
                        )
                    },
                )
                if (!state.signOutError.isNullOrBlank()) {
                    Text(
                        text = state.signOutError,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = KreaPalette.ErrorSoft,
                        textAlign = TextAlign.Center,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onDeleteAccount() }
                        .padding(vertical = 18.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = KreaPalette.Negative,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = "Delete Account",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = KreaPalette.Negative,
                    )
                }
            } else {
                PillButton(
                    text = "Sign In",
                    onClick = { onSignIn(4) },
                    container = KreaPalette.ProfileCard,
                    contentColor = KreaPalette.Peach,
                    height = 52.dp,
                    leading = {
                        Icon(
                            imageVector = Icons.Outlined.Logout,
                            contentDescription = null,
                            tint = KreaPalette.Peach,
                            modifier = Modifier.size(19.dp),
                        )
                    },
                )
                Spacer(Modifier.height(22.dp))
            }

            Footer()
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showSignOut) {
        ConfirmDialog(
            title = "Sign out?",
            message = "Your local guest data stays on this device.",
            confirmText = "Sign Out",
            onConfirm = {
                showSignOut = false
                onSignOut()
            },
            onDismiss = { showSignOut = false },
        )
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = {},
            properties = LockedDialogProperties,
            containerColor = KreaPalette.ProfileCard,
            titleContentColor = KreaPalette.Cream,
            textContentColor = KreaPalette.ProfileMuted,
            title = { Text("About KreaLoop") },
            text = {
                Text(
                    text = "Version ${BuildConfig.VERSION_NAME}\n" +
                        "Device ID: ${DeviceId.read(context.applicationContext)}",
                )
            },
            confirmButton = {
                Row {
                    TextButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                                as ClipboardManager
                            clipboard.setPrimaryClip(
                                ClipData.newPlainText(
                                    "Device ID",
                                    DeviceId.read(context.applicationContext),
                                ),
                            )
                            showKreaToast(context, "Copied")
                        },
                    ) {
                        Text("Copy", color = KreaPalette.Peach)
                    }
                    TextButton(onClick = { showAbout = false }) {
                        Text("Close", color = KreaPalette.Peach)
                    }
                }
            },
        )
    }

    if (showLinkError) {
        AlertDialog(
            onDismissRequest = {},
            properties = LockedDialogProperties,
            containerColor = KreaPalette.ProfileCard,
            titleContentColor = KreaPalette.Cream,
            textContentColor = KreaPalette.ProfileMuted,
            title = { Text("Link unavailable") },
            text = { Text("This link has not been configured by the server yet.") },
            confirmButton = {
                TextButton(onClick = { showLinkError = false }) {
                    Text("Close", color = KreaPalette.Peach)
                }
            },
        )
    }

    if (showLoginRequired) {
        LoginRequiredDialog(
            message = "Sign in to view credits details and send feedback.",
            onDismiss = { showLoginRequired = false },
            onSignIn = {
                showLoginRequired = false
                onSignIn(loginSource)
            },
        )
    }
}

@Composable
private fun AccountCard(state: KreaUiState) {
    var showFullName by remember { mutableStateOf(false) }
    val accountNameCurrent = state.accountToken.isNotBlank() && state.accountToken == state.activeToken
    val username = if (accountNameCurrent) state.account.username.ifBlank { "User" } else "User"
    val wrappedUsername = remember(username) {
        username.map { character -> "$character\u200B" }.joinToString("")
    }
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(KreaPalette.ProfileCard)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(62.dp)) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(CircleShape)
                    .background(KreaPalette.ProfileCardSoft),
                contentAlignment = Alignment.Center,
            ) {
                if (accountNameCurrent && state.account.avatarUrl.isNotBlank()) {
                    KreaAsyncImage(
                        url = state.account.avatarUrl,
                        contentDescription = "Avatar",
                        modifier = Modifier.fillMaxSize(),
                        targetWidth = 240,
                    )
                } else {
                    Image(
                        painter = androidx.compose.ui.res.painterResource(R.drawable.app_logo),
                        contentDescription = null,
                        modifier = Modifier.size(38.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(KreaPalette.Peach),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = null,
                    tint = KreaPalette.Ink,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = wrappedUsername,
            modifier = Modifier
                .weight(1f)
                .clickable { showFullName = true },
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 17.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = KreaPalette.Cream,
            softWrap = true,
            maxLines = 2,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }

    if (showFullName) {
        AlertDialog(
            onDismissRequest = {},
            properties = LockedDialogProperties,
            containerColor = KreaPalette.ProfileCard,
            titleContentColor = KreaPalette.Cream,
            textContentColor = KreaPalette.ProfileMuted,
            title = { Text("Username") },
            text = { Text(username) },
            confirmButton = {
                Row {
                    TextButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                                as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Username", username))
                            showKreaToast(context, "Copied")
                        },
                    ) {
                        Text("Copy", color = KreaPalette.Peach)
                    }
                    TextButton(onClick = { showFullName = false }) {
                        Text("Close", color = KreaPalette.Peach)
                    }
                }
            },
        )
    }
}

@Composable
private fun GuestCard() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(KreaPalette.ProfileCard)
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(KreaPalette.ProfileCardSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.PersonOutline,
                    contentDescription = null,
                    tint = KreaPalette.Peach,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = "GUEST SESSION",
                    style = KreaType.eyebrow(9.sp, 1.6.sp, KreaPalette.Peach),
                )
                Text(
                    text = "Sign in to KreaLoop",
                    modifier = Modifier.padding(top = 2.dp),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = KreaPalette.Cream,
                )
            }
        }
        Text(
            text = "Log in to sync your generations, unlock higher quality renders, and access daily complimentary credits.",
            modifier = Modifier.padding(top = 12.dp),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
            color = KreaPalette.ProfileMuted,
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(start = 4.dp, bottom = 10.dp),
        style = KreaType.eyebrow(10.sp, 1.8.sp, KreaPalette.ProfileMuted),
    )
}

@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(KreaPalette.ProfileCard),
    ) {
        content()
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: String? = null,
    showDivider: Boolean = true,
    dot: Boolean = false,
) {
    Column(modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(KreaPalette.ProfileCardSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = KreaPalette.Peach,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = KreaPalette.Cream,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        modifier = Modifier.padding(top = 2.dp),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = KreaPalette.ProfileMuted,
                    )
                }
            }
            if (!trailing.isNullOrBlank()) {
                Text(
                    text = trailing,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = KreaPalette.ProfileMuted,
                )
            }
            if (dot) {
                Box(
                    Modifier
                        .padding(start = 8.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(KreaPalette.Rose),
                )
            }
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = KreaPalette.ProfileMuted,
                modifier = Modifier
                    .padding(start = 6.dp)
                    .size(18.dp),
            )
        }
        if (showDivider) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 66.dp)
                    .height(1.dp)
                    .background(KreaPalette.Hairline.copy(alpha = 0.55f)),
            )
        }
    }
}

@Composable
private fun Footer() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = androidx.compose.ui.res.painterResource(R.drawable.app_logo),
            contentDescription = null,
            modifier = Modifier.size(30.dp),
        )
        Text(
            text = "IGNITE YOUR VISION • KREA LOOP",
            modifier = Modifier.padding(top = 8.dp),
            style = KreaType.eyebrow(9.sp, 1.8.sp, KreaPalette.ProfileMuted),
            textAlign = TextAlign.Center,
        )
        Text(
            text = "Celluloid Grain & Amber Acoustics",
            modifier = Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = KreaPalette.ProfileMuted,
        )
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = {},
        properties = LockedDialogProperties,
        containerColor = KreaPalette.ProfileCard,
        titleContentColor = KreaPalette.Cream,
        textContentColor = KreaPalette.ProfileMuted,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmText, color = KreaPalette.Peach)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = KreaPalette.ProfileMuted)
            }
        },
    )
}

@Composable
private fun AttributionModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) KreaPalette.Tan else KreaPalette.SurfaceRaised)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
        color = if (selected) Color(0xFF1A0B2E) else KreaPalette.Cream,
    )
}

@Preview(name = "Settings guest", widthDp = 390, heightDp = 844, showBackground = true, backgroundColor = 0xFF161310)
@Composable
private fun SettingsGuestPreview() {
    KreaLoopTheme {
        SettingsScreen(
            state = KreaUiState(bootstrapping = false, signedIn = false),
            onBack = {},
            onSignIn = { _ -> },
            onSignOut = {},
            onOpenCredits = {},
        )
    }
}

@Preview(name = "Settings signed", widthDp = 390, heightDp = 844, showBackground = true, backgroundColor = 0xFF161310)
@Composable
private fun SettingsSignedPreview() {
    KreaLoopTheme {
        SettingsScreen(
            state = KreaUiState(
                bootstrapping = false,
                signedIn = true,
                activeToken = "preview",
                accountToken = "preview",
                account = AccountInfo(
                    username = "Elena",
                    email = "creator@krea.video",
                    avatarUrl = "",
                    balance = 1250.0,
                    totalRecharge = 1250.0,
                    rechargeLocked = false,
                    playLocked = false,
                ),
            ),
            onBack = {},
            onSignIn = { _ -> },
            onSignOut = {},
            onOpenCredits = {},
        )
    }
}
