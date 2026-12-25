package com.krealoop.loopsmith.ui

import android.app.Activity
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.krealoop.loopsmith.BuildConfig
import com.krealoop.loopsmith.data.model.BasicInfo
import com.krealoop.loopsmith.data.network.NetworkErrorNotifier
import com.krealoop.loopsmith.data.network.hasWorkingNetwork
import com.krealoop.loopsmith.ui.auth.EmailSignInScreen
import com.krealoop.loopsmith.ui.auth.LoungeScreen
import com.krealoop.loopsmith.ui.login.GoogleSignIn
import com.krealoop.loopsmith.ui.design.LockedDialogProperties
import com.krealoop.loopsmith.ui.design.debounceClicks
import com.krealoop.loopsmith.ui.design.showKreaToast
import com.krealoop.loopsmith.ui.theme.KreaPalette
import com.krealoop.loopsmith.ui.splash.SplashScreen
import com.krealoop.loopsmith.ui.web.WebViewScreen
import com.krealoop.loopsmith.video.VideoViewModel
import kotlinx.coroutines.delay

/** Start → Login → Email login → Main interface. Navigation-compose is not introduced, the state machine is enough. */
private enum class RootScreen { Splash, Lounge, Email, Main }

private data class WebTarget(val title: String, val url: String)



@Composable
fun KreaRoot(
    modifier: Modifier = Modifier,
    appViewModel: AppViewModel = viewModel(),
    videoViewModel: VideoViewModel = viewModel(),
) {
    val state by appViewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? android.app.Activity
    val canCloseLounge = state.basicInfo.canClose

    var screen by rememberSaveable { mutableStateOf(RootScreen.Splash) }
    var webTarget by remember { mutableStateOf<WebTarget?>(null) }
    var showNetworkDialog by remember { mutableStateOf(false) }
    // Login opened from inside the app stays above the current page. Cold start uses Lounge itself.
    var loginCover by rememberSaveable { mutableStateOf(false) }
    var coverEmail by rememberSaveable { mutableStateOf(false) }
    var homeReset by remember { mutableIntStateOf(0) }

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            NetworkErrorNotifier.events.collect {
                // Ignore failures produced while the app was locked/backgrounded and only
                // show the dialog if the device still has no working connection.
                if (!hasWorkingNetwork(context)) showNetworkDialog = true
            }
        }
    }

    // A 401 from a signed-in API clears the token; close any web overlay and return to Lounge.
    LaunchedEffect(state.sessionExpired) {
        if (!state.sessionExpired) return@LaunchedEffect
        webTarget = null
        appViewModel.noteExpiredLogin()
        if (screen == RootScreen.Main) {
            coverEmail = false
            loginCover = true
        } else {
            loginCover = false
            coverEmail = false
            screen = RootScreen.Lounge
        }
        showKreaToast(context, "Login expired. Please log in again.", long = true)
        appViewModel.dismissSessionExpired()
    }

    // A signed-in session leaves Splash immediately; the home surface shows its loading spinner
    // while layout/feed arrive. Guests wait for attribution before entering Lounge.
    LaunchedEffect(state.bootReady, state.signedIn) {
        if (screen != RootScreen.Splash || !state.bootReady) return@LaunchedEffect
        screen = if (state.signedIn) RootScreen.Main else RootScreen.Lounge
    }

    LaunchedEffect(screen, state.feedError, state.homeFeed.sections.isEmpty()) {
        if (screen == RootScreen.Main &&
            state.feedError != null &&
            state.homeFeed.sections.isEmpty() &&
            !hasWorkingNetwork(context)
        ) {
            showNetworkDialog = true
        }
    }

    LaunchedEffect(screen, loginCover) {
        appViewModel.setLoginSurfaceVisible(
            screen == RootScreen.Lounge || screen == RootScreen.Email || loginCover,
        )
    }

    // An offline cold start leaves the lounge on its failure state. Refresh once when a working
    // network appears again, including a request that is still failing from the offline attempt.
    val loginScreen = rememberUpdatedState(screen)
    val loginCoverState = rememberUpdatedState(loginCover)
    val loginError = rememberUpdatedState(state.loginMethodsError)
    val loginLoading = rememberUpdatedState(state.loginMethodsLoading)
    val basicInfo = rememberUpdatedState(state.basicInfo)
    val signedIn = rememberUpdatedState(state.signedIn)
    DisposableEffect(context) {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (manager == null) return@DisposableEffect onDispose {}
        val main = Handler(Looper.getMainLooper())
        val online = booleanArrayOf(hasWorkingNetwork(context))
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = refreshAfterReconnect()

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                refreshAfterReconnect()
            }

            override fun onLost(network: Network) {
                main.post { online[0] = hasWorkingNetwork(context) }
            }

            private fun refreshAfterReconnect() {
                main.post {
                    val now = hasWorkingNetwork(context)
                    val restored = now && !online[0]
                    online[0] = now
                    if (!restored) return@post
                    if (signedIn.value) appViewModel.refreshAccountInfo()
                    val onLogin = loginScreen.value == RootScreen.Lounge ||
                        loginScreen.value == RootScreen.Email ||
                        loginCoverState.value
                    val stale = loginError.value != null ||
                        loginLoading.value ||
                        basicInfo.value == BasicInfo.EMPTY
                    if (onLogin && stale) {
                        showNetworkDialog = false
                        appViewModel.retryLoginPage()
                    } else {
                        appViewModel.reloadBasicInfo()
                    }
                    appViewModel.refreshRechargeAfterReconnect()
                    appViewModel.reloadHomeAfterReconnect()
                }
            }
        }
        manager.registerDefaultNetworkCallback(callback)
        onDispose {
            main.removeCallbacksAndMessages(null)
            manager.unregisterNetworkCallback(callback)
        }
    }

    // Login entry waits for the startup basic-config request. A new request runs only if that one finished empty. Retry is separate.
    var loginPageReported by remember { mutableStateOf(false) }
    val loungeVisible = screen == RootScreen.Lounge || (loginCover && !coverEmail)
    val emailVisible = screen == RootScreen.Email || (loginCover && coverEmail)
    LaunchedEffect(loungeVisible, emailVisible) {
        if (loungeVisible) {
            if (!loginPageReported) {
                appViewModel.onLoginPageShown()
                loginPageReported = true
            }
            appViewModel.refreshBasicInfoIfMissing()
        } else if (!emailVisible) {
            loginPageReported = false
        }
    }

    // Absolute safety net: never stay on the splash longer than 8 seconds.
    LaunchedEffect(Unit) {
        delay(com.krealoop.loopsmith.data.network.ApiConfig.HARD_BOOT_TIMEOUT_MILLIS)
        if (screen == RootScreen.Splash) {
            screen = if (state.signedIn) RootScreen.Main else RootScreen.Lounge
        }
    }

    // Any successful sign-in (guest, email, Google) always lands on the first home tab.
    val enterFirstTabHome: () -> Unit = {
        val resetHome = loginCover || screen == RootScreen.Lounge || screen == RootScreen.Email
        loginCover = false
        coverEmail = false
        if (resetHome) homeReset += 1
        state.homeTabs.firstOrNull()?.categoryType?.let(appViewModel::selectCategory)
        screen = RootScreen.Main
    }

    val closeLoginCover: () -> Unit = {
        appViewModel.onLoginClosed()
        loginCover = false
        coverEmail = false
    }

    LaunchedEffect(state.signedIn, state.sessionExpired) {
        if (state.sessionExpired) return@LaunchedEffect
        if (state.signedIn && screen != RootScreen.Splash) {
            enterFirstTabHome()
        }
    }

    BackHandler(enabled = screen == RootScreen.Email) {
        appViewModel.clearAuthMessages()
        screen = RootScreen.Lounge
    }

    val leaveLoungeForHome: () -> Unit = {
        appViewModel.onLoginClosed()
        enterFirstTabHome()
    }

    // The back button is visible until basic info says the lounge cannot be closed.
    // System back follows that same flag: leave for home, or exit when closing is disallowed.
    BackHandler(enabled = screen == RootScreen.Lounge) {
        if (canCloseLounge) {
            leaveLoungeForHome()
        } else {
            activity?.finishAffinity()
        }
    }

    Box(
        modifier
            .fillMaxSize()
            .background(com.krealoop.loopsmith.ui.theme.KreaPalette.Ink)
            .debounceClicks(),
    ) {
    Crossfade(
        targetState = screen,
        animationSpec = tween(durationMillis = 120),
        label = "root-screen",
    ) { target ->
        when (target) {
            RootScreen.Splash -> SplashScreen(modifier = modifier)
            RootScreen.Lounge -> AppLoginScreens(
                email = false,
                showBack = canCloseLounge,
                state = state,
                modifier = modifier,
                appViewModel = appViewModel,
                onLoungeBack = leaveLoungeForHome,
                onEmailBack = {},
                onOpenEmail = { screen = RootScreen.Email },
                onSignedIn = enterFirstTabHome,
                onOpenWeb = { title, url -> webTarget = WebTarget(title, url) },
            )

            RootScreen.Email -> AppLoginScreens(
                email = true,
                showBack = true,
                state = state,
                modifier = modifier,
                appViewModel = appViewModel,
                onLoungeBack = leaveLoungeForHome,
                onEmailBack = {
                    appViewModel.clearAuthMessages()
                    screen = RootScreen.Lounge
                },
                onOpenEmail = { screen = RootScreen.Email },
                onSignedIn = enterFirstTabHome,
                onOpenWeb = { title, url -> webTarget = WebTarget(title, url) },
            )

            RootScreen.Main -> KreaApp(
                modifier = modifier.fillMaxSize(),
                appViewModel = appViewModel,
                videoViewModel = videoViewModel,
                onRequestLogin = {
                    coverEmail = false
                    loginCover = true
                },
                homeReset = homeReset,
                onOpenWeb = { title, url -> webTarget = WebTarget(title, url) },
            )
        }
    }

    if (screen == RootScreen.Main && loginCover) {
        BackHandler(enabled = coverEmail) {
            appViewModel.clearAuthMessages()
            coverEmail = false
        }
        BackHandler(enabled = !coverEmail) {
            closeLoginCover()
        }
        AppLoginScreens(
            email = coverEmail,
            showBack = canCloseLounge,
            state = state,
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            appViewModel = appViewModel,
            onLoungeBack = closeLoginCover,
            onEmailBack = {
                appViewModel.clearAuthMessages()
                coverEmail = false
            },
            onOpenEmail = { coverEmail = true },
            onSignedIn = enterFirstTabHome,
            onOpenWeb = { title, url -> webTarget = WebTarget(title, url) },
        )
    }

    webTarget?.let { target ->
        WebViewScreen(
            url = target.url,
            title = target.title,
            onBack = { webTarget = null },
            modifier = Modifier.fillMaxSize(),
        )
    }

    if (showNetworkDialog) {
        AlertDialog(
            onDismissRequest = {},
            properties = LockedDialogProperties,
            containerColor = KreaPalette.ProfileCard,
            titleContentColor = KreaPalette.Cream,
            textContentColor = KreaPalette.CreamMuted,
            title = { Text("Network unavailable") },
            text = {
                Text("No internet connection. Please check your network and try again.")
            },
            confirmButton = {
                TextButton(onClick = { showNetworkDialog = false }) {
                    Text("OK", color = KreaPalette.TanLight)
                }
            },
        )
    }
    }
}

@Composable
private fun AppLoginScreens(
    email: Boolean,
    showBack: Boolean,
    state: KreaUiState,
    modifier: Modifier,
    appViewModel: AppViewModel,
    onLoungeBack: () -> Unit,
    onEmailBack: () -> Unit,
    onOpenEmail: () -> Unit,
    onSignedIn: () -> Unit,
    onOpenWeb: (String, String) -> Unit,
) {
    val context = LocalContext.current
    if (!email) {
        LoungeScreen(
            busy = state.authSubmitting,
            message = state.authError ?: state.authHint,
            modifier = modifier,
            onBack = onLoungeBack,
            showBack = showBack,
            loginMethods = state.loginMethods,
            loginError = state.loginMethodsError,
            methodsLoading = state.loginMethodsLoading,
            retryLoading = state.loginMethodsLoading,
            onRetry = appViewModel::retryLoginPage,
            onGoogle = {
                appViewModel.onLoginMethodTapped(1)
                appViewModel.beginGoogleSignIn()
                GoogleSignIn.signIn(
                    context = context,
                    webClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID,
                    listener = object : GoogleSignIn.Listener {
                        override fun onIdToken(idToken: String) {
                            appViewModel.googleSignIn(idToken, onSignedIn)
                        }

                        override fun onCancelled() = appViewModel.onGoogleCancelled()

                        override fun onError(message: String?) = appViewModel.onGoogleError(message)
                    },
                )
            },
            onEmail = {
                appViewModel.clearAuthMessages()
                onOpenEmail()
            },
            onGuest = {
                appViewModel.onLoginMethodTapped(7)
                appViewModel.continueAsGuest(onSignedIn)
            },
            onTerms = { onOpenWeb("Terms of Service", state.basicInfo.userAgreement) },
            onPrivacy = { onOpenWeb("Privacy Policy", state.basicInfo.privacyUrl) },
        )
    } else {
        EmailSignInScreen(
            busy = state.authSubmitting,
            error = state.authError,
            modifier = modifier,
            onBack = onEmailBack,
            onSignIn = { address, password ->
                appViewModel.onLoginMethodTapped(0)
                appViewModel.signInWithEmail(address, password, onSignedIn)
            },
            onSignInRejected = { reason ->
                appViewModel.onLoginMethodTapped(0)
                appViewModel.track("lgtr", 0, "f", reason)
            },
            onClearError = appViewModel::clearAuthMessages,
            onTerms = { onOpenWeb("Terms of Service", state.basicInfo.userAgreement) },
            onPrivacy = { onOpenWeb("Privacy Policy", state.basicInfo.privacyUrl) },
        )
    }
}

