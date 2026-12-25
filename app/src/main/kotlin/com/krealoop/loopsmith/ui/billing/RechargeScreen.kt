package com.krealoop.loopsmith.ui.billing

import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krealoop.loopsmith.telemetry.kreaEvents
import com.krealoop.loopsmith.R
import com.krealoop.loopsmith.data.model.BillingFallback
import com.krealoop.loopsmith.data.model.CreditPackage
import com.krealoop.loopsmith.data.model.PaymentChannel
import com.krealoop.loopsmith.ui.design.Eyebrow
import com.krealoop.loopsmith.ui.design.LoginRequiredDialog
import com.krealoop.loopsmith.ui.design.NetworkErrorCard
import com.krealoop.loopsmith.ui.design.NetworkLoadingIndicator
import com.krealoop.loopsmith.ui.design.PillButton
import com.krealoop.loopsmith.ui.home.creditLabel
import com.krealoop.loopsmith.ui.home.formatCredits
import com.krealoop.loopsmith.ui.theme.KreaPalette
import com.krealoop.loopsmith.ui.theme.KreaType
import com.krealoop.loopsmith.ui.theme.KreaLoopTheme

/**
 * Recharge page: credits hero, payment channel chooser and the package grid.
 *
 * Data comes from `/pnclxnvaira` (packages) and `/cakwgmzbtvz` (channels); buying calls `/xprubyaxrpa`.
 */
@Composable
fun RechargeScreen(
    balance: Double,
    packages: List<CreditPackage>,
    channels: List<PaymentChannel>,
    selectedPackageId: Long?,
    selectedChannelType: Long?,
    loading: Boolean,
    packagesLoading: Boolean = false,
    packagesError: Boolean = false,
    channelsError: Boolean = false,
    busy: Boolean,
    message: String?,
    onSelectPackage: (Long) -> Unit,
    onSelectChannel: (Long) -> Unit,
    onPurchase: () -> Unit,
    onOpenHistory: () -> Unit,
    onBack: () -> Unit,
    onRetryPackages: () -> Unit = {},
    onRetryChannels: () -> Unit = {},
    signedIn: Boolean = true,
    onRequestLogin: () -> Unit = {},
    onPromptLogin: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showLoginRequired by remember { mutableStateOf(false) }
    var pendingLoginSource by remember { mutableIntStateOf(2) }
    val context = LocalContext.current
    // Render exactly the channels in the order returned by the API. A single channel needs no switcher.
    val paymentMethods = channels
    val showPaymentMethods = !channelsError && paymentMethods.size > 1
    val selectedPackage = packages.firstOrNull { it.id == selectedPackageId }
    val selectedChannel = channels.firstOrNull { it.type == selectedChannelType }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        BillingHeader(title = "Recharge", onBack = onBack)

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(6.dp))
            CreditsHero(
                balance = balance,
                onOpenHistory = {
                    if (signedIn) onOpenHistory() else {
                        pendingLoginSource = 3
                        showLoginRequired = true
                    }
                },
            )
            Spacer(Modifier.height(18.dp))

            if (channelsError) {
                NetworkErrorCard(
                    onRetry = onRetryChannels,
                    message = "Unable to load payment methods. Google Pay is being used.",
                    retryLoading = loading,
                )
                Spacer(Modifier.height(22.dp))
            } else if (showPaymentMethods) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    paymentMethods.forEach { channel ->
                        PaymentOption(
                            label = paymentLabel(channel),
                            enabled = true,
                            selected = selectedChannelType == channel.type,
                            icon = {
                                if (channel.isGoogle || channel.type == 0L) {
                                    Image(
                                        painter = painterResource(R.drawable.ic_google_g),
                                        contentDescription = null,
                                        modifier = Modifier.size(19.dp),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.CreditCard,
                                        contentDescription = null,
                                        tint = if (selectedChannelType == channel.type) {
                                            KreaPalette.TanLight
                                        } else {
                                            KreaPalette.CreamMuted
                                        },
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            },
                            onClick = { onSelectChannel(channel.type) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(26.dp))
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "Select Package",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = KreaPalette.Cream,
                )
                if (packagesLoading) {
                    Spacer(Modifier.width(9.dp))
                    NetworkLoadingIndicator()
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "Limited-Time Exclusive",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                    color = KreaPalette.CreamMuted,
                )
            }
            Spacer(Modifier.height(12.dp))

            if (packagesError && !channelsError) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Unable to load packages",
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 16.sp),
                        color = KreaPalette.Cream,
                    )
                    Text(
                        text = "Check your connection and try again.",
                        modifier = Modifier.padding(top = 5.dp),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = KreaPalette.CreamMuted,
                        textAlign = TextAlign.Center,
                    )
                    PillButton(
                        text = "Retry",
                        onClick = onRetryPackages,
                        modifier = Modifier.padding(top = 12.dp),
                        container = KreaPalette.Tan,
                        contentColor = Color(0xFF1A0B2E),
                        height = 42.dp,
                    )
                }
            } else if (loading && packages.isEmpty()) {
                Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                    NetworkLoadingIndicator()
                }
            } else {
                packages.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { item ->
                            PackageCard(
                                item = item,
                                selected = item.id == selectedPackageId,
                                onClick = { onSelectPackage(item.id) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = KreaPalette.CreamDim,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "256-bit encrypted checkout. Recharge valid across all series.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 18.sp),
                    color = KreaPalette.CreamDim,
                )
            }
            Spacer(Modifier.height(16.dp))

            val price = selectedPackage?.price ?: 0.0
            PillButton(
                text = "Purchase Now • ${formatPrice(price)}",
                onClick = {
                    val channel = selectedChannel?.type ?: 0L
                    if (signedIn) {
                        onPurchase()
                    } else {
                        context.kreaEvents().add("pc", channel)
                        context.kreaEvents().add("pcprs", channel, "Sign in required")
                        pendingLoginSource = 2
                        showLoginRequired = true
                    }
                },
                enabled = !signedIn || (selectedPackage != null && selectedChannel != null),
                loading = busy,
                container = KreaPalette.Tan,
                contentColor = Color(0xFF1A0B2E),
                leading = {
                    Icon(
                        imageVector = Icons.Outlined.Bolt,
                        contentDescription = null,
                        tint = Color(0xFF1A0B2E),
                        modifier = Modifier.size(20.dp),
                    )
                },
            )
            if (!message.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = if (message.contains("fail", true) || message.contains("error", true)) {
                        KreaPalette.ErrorSoft
                    } else {
                        KreaPalette.TanLight
                    },
                )
            }
            Spacer(Modifier.height(28.dp))
        }
    }

    if (showLoginRequired) {
        LoginRequiredDialog(
            message = "Sign in to purchase credits and view your credit history.",
            onDismiss = { showLoginRequired = false },
            onSignIn = {
                showLoginRequired = false
                onPromptLogin(pendingLoginSource)
                onRequestLogin()
            },
        )
    }
}

@Composable
private fun CreditsHero(
    balance: Double,
    onOpenHistory: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF2C221A), Color(0xFF1A1512)),
                ),
            )
            .padding(20.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Eyebrow(
                    text = "YOUR CREDITS",
                    size = 11.sp,
                    letterSpacing = 1.8.sp,
                    color = KreaPalette.TanLight,
                )
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(KreaPalette.SurfaceSoft)
                        .clickable(onClick = onOpenHistory),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ReceiptLong,
                        contentDescription = "Credits history",
                        tint = KreaPalette.TanLight,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CreditCoin(size = 62.dp)
                Spacer(Modifier.width(14.dp))
                Text(
                    text = formatCredits(balance),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 38.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = (-0.5).sp,
                    ),
                    color = KreaPalette.Cream,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = creditLabel(balance),
                    style = KreaType.eyebrow(12.sp, 1.2.sp, KreaPalette.CreamMuted),
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = null,
                    tint = KreaPalette.TanLight,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = "Instant delivery to KreaLoop library",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = KreaPalette.CreamMuted,
                )
            }
        }
    }
}

@Composable
private fun PaymentOption(
    label: String,
    enabled: Boolean,
    selected: Boolean,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(KreaPalette.SurfaceRaised)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) KreaPalette.TanLight else KreaPalette.Hairline,
                shape = RoundedCornerShape(26.dp),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            icon()
        }
        Spacer(Modifier.width(9.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = when {
                selected -> KreaPalette.TanLight
                enabled -> KreaPalette.Cream
                else -> KreaPalette.CreamDim
            },
        )
    }
}

@Composable
private fun PackageCard(
    item: CreditPackage,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(KreaPalette.SurfaceRaised)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) KreaPalette.TanLight else KreaPalette.Hairline,
                shape = RoundedCornerShape(22.dp),
            )
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Box(Modifier.height(22.dp), contentAlignment = Alignment.CenterStart) {
            if (item.hasDiscount) {
                val badgeColor = if (item.discountPercent >= 80.0) {
                    KreaPalette.OliveBadge
                } else {
                    KreaPalette.RoseBadge
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(badgeColor)
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = item.discountLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = KreaPalette.Ink,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            CreditCoin(size = 30.dp)
            Spacer(Modifier.width(7.dp))
            Text(
                text = formatCredits(item.credits),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = KreaPalette.Cream,
            )
            Spacer(Modifier.width(3.dp))
            Text(
                text = creditLabel(item.credits),
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                color = KreaPalette.CreamMuted,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = formatPrice(item.price),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = KreaPalette.Cream,
            )
            if (item.hasDiscount) {
                Spacer(Modifier.width(7.dp))
                Text(
                    text = formatPrice(item.originalPrice),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                    color = KreaPalette.CreamDim,
                    textDecoration = TextDecoration.LineThrough,
                )
            }
        }
    }
}

@Preview(name = "Recharge", widthDp = 390, heightDp = 844, showBackground = true, backgroundColor = 0xFF161310)
@Composable
private fun RechargeScreenPreview() {
    KreaLoopTheme {
        RechargeScreen(
            balance = 1250.0,
            packages = BillingFallback.packages,
            channels = BillingFallback.channels,
            selectedPackageId = BillingFallback.packages[3].id,
            selectedChannelType = 0L,
            loading = false,
            busy = false,
            message = null,
            onSelectPackage = {},
            onSelectChannel = {},
            onPurchase = {},
            onOpenHistory = {},
            onBack = {},
        )
    }
}

private fun paymentLabel(channel: PaymentChannel): String =
    channel.name.ifBlank { "Payment" }
