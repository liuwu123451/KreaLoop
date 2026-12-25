package com.krealoop.loopsmith.ui.auth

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krealoop.loopsmith.ui.design.BackCircle
import com.krealoop.loopsmith.ui.design.Brand
import com.krealoop.loopsmith.ui.design.OfferBanner
import com.krealoop.loopsmith.ui.design.PillButton
import com.krealoop.loopsmith.ui.design.WarmBackdrop
import androidx.compose.ui.tooling.preview.Preview
import com.krealoop.loopsmith.ui.theme.KreaPalette
import com.krealoop.loopsmith.ui.theme.KreaType
import com.krealoop.loopsmith.ui.theme.KreaLoopTheme

/**
 * Email login page (design draft "Sign In / Welcome back to your atelier").
 *
 * What is actually called is `/kbyjotdyhuz`, loginType = 0 (Email); the failure information is revealed by the original text of the server.
 */
@Composable
fun EmailSignInScreen(
    busy: Boolean,
    error: String?,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onSignIn: (email: String, password: String) -> Unit,
    onSignInRejected: (String) -> Unit = {},
    onClearError: () -> Unit = {},
    onTerms: () -> Unit = {},
    onPrivacy: () -> Unit = {},
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    fun submit() {
        val trimmedEmail = email.trim()
        localError = when {
            trimmedEmail.isBlank() -> "Enter your email"
            !trimmedEmail.contains("@") -> "Enter a valid email address"
            password.isBlank() -> "Enter your password"
            else -> null
        }
        val rejected = localError
        if (rejected != null) {
            onSignInRejected(rejected)
        } else {
            onSignIn(trimmedEmail, password)
        }
    }

    WarmBackdrop(
        modifier = modifier,
        glowCenterY = 0.2f,
        glowStrength = 0.5f,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(14.dp))
            BackCircle(onClick = onBack)
            Spacer(Modifier.height(30.dp))

            Box(
                Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(KreaPalette.SurfaceSoft)
                    .align(Alignment.CenterHorizontally),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.VpnKey,
                    contentDescription = null,
                    tint = KreaPalette.TanLight,
                    modifier = Modifier.size(26.dp),
                )
            }

            Spacer(Modifier.height(18.dp))

            Text(
                text = Brand.SIGN_IN,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 28.sp,
                ),
                color = KreaPalette.Cream,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = Brand.SIGN_IN_TAGLINE,
                modifier = Modifier.fillMaxWidth(),
                style = KreaType.serifTagline(25.sp, KreaPalette.TanLight),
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

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(KreaPalette.Surface)
                    .padding(18.dp),
            ) {
                FieldLabel(Brand.EMAIL)
                Spacer(Modifier.height(8.dp))
                KreaTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        localError = null
                        onClearError()
                    },
                    placeholder = Brand.EMAIL,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                    ),
                    leading = {
                        Icon(
                            imageVector = Icons.Outlined.MailOutline,
                            contentDescription = null,
                            tint = KreaPalette.CreamDim,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                )

                Spacer(Modifier.height(16.dp))

                FieldLabel(Brand.PASSWORD)
                Spacer(Modifier.height(8.dp))
                KreaTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        localError = null
                        onClearError()
                    },
                    placeholder = Brand.PASSWORD,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    visualTransformation = if (passwordVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    leading = {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = KreaPalette.CreamDim,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    trailing = {
                        IconButton(
                            onClick = { passwordVisible = !passwordVisible },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = if (passwordVisible) {
                                    Icons.Outlined.Visibility
                                } else {
                                    Icons.Outlined.VisibilityOff
                                },
                                contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                tint = KreaPalette.CreamMuted,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                )
            }

            Spacer(Modifier.height(22.dp))

            PillButton(
                text = "Sign In   →",
                onClick = { submit() },
                container = KreaPalette.Tan,
                contentColor = Color(0xFF1A0B2E),
                height = 56.dp,
                loading = busy,
                textStyle = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                ),
            )

            val message = localError ?: error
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                UnderlinedLink(Brand.TERMS_USE, onTerms)
                Text(
                    text = "  &  ",
                    style = MaterialTheme.typography.bodySmall,
                    color = KreaPalette.CreamDim,
                )
                UnderlinedLink(Brand.PRIVACY, onPrivacy)
            }

            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
        color = KreaPalette.Cream.copy(alpha = 0.9f),
    )
}

@Composable
private fun UnderlinedLink(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        modifier = Modifier.clickable(onClick = onClick),
        style = MaterialTheme.typography.bodyMedium.copy(
            textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
        ),
        color = KreaPalette.Cream.copy(alpha = 0.72f),
    )
}

/** The input box of the design draft: rounded corners 16, dark background, front icon, password can be switched to be visible. */
@Composable
private fun KreaTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leading: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(KreaPalette.SurfaceRaised)
            .padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = KreaPalette.CreamDim,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                textStyle = TextStyle(
                    color = KreaPalette.Cream,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                ),
                cursorBrush = SolidColor(KreaPalette.Tan),
                visualTransformation = visualTransformation,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(6.dp))
            trailing()
        }
    }
}

@Preview(name = "EmailSignIn", widthDp = 390, heightDp = 844, showBackground = true, backgroundColor = 0xFF161310)
@Composable
private fun EmailSignInPreview() {
    KreaLoopTheme {
        EmailSignInScreen(busy = false, error = null, onBack = {}, onSignIn = { _, _ -> })
    }
}