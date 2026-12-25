package com.krealoop.loopsmith.ui.auth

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krealoop.loopsmith.R
import com.krealoop.loopsmith.data.network.LoginType
import com.krealoop.loopsmith.ui.design.BackCircle
import com.krealoop.loopsmith.ui.design.Brand
import com.krealoop.loopsmith.ui.design.DividerLabel
import com.krealoop.loopsmith.ui.design.Eyebrow
import com.krealoop.loopsmith.ui.design.NetworkErrorCard
import com.krealoop.loopsmith.ui.design.NetworkLoadingIndicator
import com.krealoop.loopsmith.ui.design.OfferBanner
import com.krealoop.loopsmith.ui.design.PillButton
import com.krealoop.loopsmith.ui.design.SparkleMark
import com.krealoop.loopsmith.ui.design.WarmBackdrop
import com.krealoop.loopsmith.ui.design.WaveBadge
import com.krealoop.loopsmith.ui.design.Wordmark
import androidx.compose.ui.tooling.preview.Preview
import com.krealoop.loopsmith.ui.theme.KreaPalette
import com.krealoop.loopsmith.ui.theme.KreaType
import com.krealoop.loopsmith.ui.theme.KreaLoopTheme

/**
 * Login page (design draft "LOUNGE ACCESS").
 *
 * The design draft has four entrances: Google / Apple / Email / Guest. The product requirements are not Apple.
 * So here are three: Google (to be connected to OAuth Client), Email, and Guest.
 */
@Composable
fun LoungeScreen(
    busy: Boolean,
    message: String?,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onGoogle: () -> Unit,
    onEmail: () -> Unit,
    onGuest: () -> Unit,
    onTerms: () -> Unit = {},
    onPrivacy: () -> Unit = {},
    showBack: Boolean = true,
    loginMethods: List<Long> = listOf(LoginType.GOOGLE),
    loginError: String? = null,
    methodsLoading: Boolean = false,
    retryLoading: Boolean = false,
    onRetry: () -> Unit = {},
) {
    WarmBackdrop(
        modifier = modifier,
        glowCenterY = 0.19f,
        glowStrength = 0.45f,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(16.dp))

            Box(Modifier.fillMaxWidth()) {
                if (showBack) {
                    BackCircle(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart))
                }
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SparkleMark(size = 12.dp, color = KreaPalette.TanLight)
                    Spacer(Modifier.width(9.dp))
                    Eyebrow(Brand.LOUNGE, letterSpacing = 2.6.sp, color = KreaPalette.Cream.copy(alpha = 0.9f))
                }
            }

            Spacer(Modifier.height(28.dp))

            WaveBadge(size = 64.dp, modifier = Modifier.align(Alignment.CenterHorizontally))

            Spacer(Modifier.height(20.dp))

            Wordmark(
                size = 30.sp,
                gradientSecondWord = false,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = Brand.LOUNGE_SUBTITLE,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 26.dp),
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                color = KreaPalette.CreamMuted,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(24.dp))

            OfferBanner(title = Brand.OFFER_TITLE, body = Brand.OFFER_BODY) {
                Icon(
                    imageVector = Icons.Outlined.CardGiftcard,
                    contentDescription = null,
                    tint = Color(0xFF1A0B2E),
                    modifier = Modifier.size(24.dp),
                )
            }

            Spacer(Modifier.height(22.dp))

            // Google is mandatory and always first, even when the API is offline/empty.
            PillButton(
                text = Brand.CONTINUE_GOOGLE,
                onClick = onGoogle,
                container = Color.White,
                contentColor = Color(0xFF1A1A1A),
                leading = {
                    Image(
                        painter = painterResource(R.drawable.ic_google_g),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                },
            )
            if (methodsLoading) {
                Spacer(Modifier.height(16.dp))
                NetworkLoadingIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
            }
            if (loginMethods.contains(LoginType.EMAIL)) {
                Spacer(Modifier.height(10.dp))
                PillButton(
                    text = Brand.CONTINUE_EMAIL,
                    onClick = onEmail,
                    container = KreaPalette.SurfaceRaised,
                    contentColor = KreaPalette.Cream,
                    leading = {
                        Icon(
                            imageVector = Icons.Outlined.MailOutline,
                            contentDescription = null,
                            tint = KreaPalette.Cream,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                )
            }
            if (loginMethods.contains(LoginType.GUEST)) {
                Spacer(Modifier.height(10.dp))
                PillButton(
                    text = Brand.CONTINUE_GUEST,
                    onClick = onGuest,
                    container = KreaPalette.Tan,
                    contentColor = Color(0xFF1A0B2E),
                    loading = busy,
                    leading = {
                        Icon(
                            imageVector = Icons.Outlined.PersonOutline,
                            contentDescription = null,
                            tint = Color(0xFF1A0B2E),
                            modifier = Modifier.size(20.dp),
                        )
                    },
                )
            }

            Spacer(Modifier.height(14.dp))

            if (!loginError.isNullOrBlank()) {
                NetworkErrorCard(
                    onRetry = onRetry,
                    message = loginError,
                    retryLoading = retryLoading,
                )
                Spacer(Modifier.height(14.dp))
            }

            if (!message.isNullOrBlank()) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = message,
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodySmall,
                    color = KreaPalette.ErrorSoft,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(30.dp))
            DividerLabel(Brand.CRAFTED)
            Spacer(Modifier.height(26.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TermsLink(Brand.TERMS, onTerms)
                Text(
                    text = "  •  ",
                    style = MaterialTheme.typography.bodySmall,
                    color = KreaPalette.CreamDim,
                )
                TermsLink(Brand.PRIVACY, onPrivacy)
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun TermsLink(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        modifier = Modifier.clickable(onClick = onClick),
        style = KreaType.eyebrow(13.sp, 0.4.sp, KreaPalette.Cream.copy(alpha = 0.78f)),
    )
}

@Preview(name = "Lounge", widthDp = 390, heightDp = 844, showBackground = true, backgroundColor = 0xFF161310)
@Composable
private fun LoungeScreenPreview() {
    KreaLoopTheme {
        LoungeScreen(busy = false, message = null, onBack = {}, onGoogle = {}, onEmail = {}, onGuest = {})
    }
}