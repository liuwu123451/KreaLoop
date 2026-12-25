package com.krealoop.loopsmith.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import com.google.gson.JsonParser

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Scaffold
import android.graphics.drawable.ColorDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.billingclient.api.Purchase
import com.krealoop.loopsmith.billing.GooglePlayBillingManager
import com.krealoop.loopsmith.data.model.AppNotice
import com.krealoop.loopsmith.data.model.WorkItem
import com.krealoop.loopsmith.ui.billing.CreditsHistoryScreen
import com.krealoop.loopsmith.ui.billing.RechargeScreen
import com.krealoop.loopsmith.ui.components.AppTopBar
import com.krealoop.loopsmith.ui.console.ApiConsoleScreen
import com.krealoop.loopsmith.ui.design.BottomTabBounds
import com.krealoop.loopsmith.ui.design.NetworkLoadingIndicator
import com.krealoop.loopsmith.ui.design.WarmBackdrop
import com.krealoop.loopsmith.ui.design.showKreaToast
import com.krealoop.loopsmith.ui.home.HomeFeedScreen
import com.krealoop.loopsmith.ui.complaint.ComplaintHistoryScreen
import com.krealoop.loopsmith.ui.complaint.ComplaintSubmitScreen
import com.krealoop.loopsmith.ui.settings.DeleteAccountScreen
import com.krealoop.loopsmith.ui.settings.SettingsScreen
import com.krealoop.loopsmith.ui.theme.KreaPalette
import com.krealoop.loopsmith.ui.web.WebViewScreen
import com.krealoop.loopsmith.ui.notice.AppNoticeDialog
import com.krealoop.loopsmith.ui.navigation.KreaBottomBar
import com.krealoop.loopsmith.ui.navigation.buildMainTabs
import com.krealoop.loopsmith.ui.player.PlayerScreen
import com.krealoop.loopsmith.ui.preview.TemplatePreviewScreen
import com.krealoop.loopsmith.ui.works.WorkDetailScreen
import com.krealoop.loopsmith.ui.profile.ProfileScreen
import com.krealoop.loopsmith.video.VideoViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Secondary page (not occupying the bottom tab): player, interface debugging, diagnostic information. */
private enum class Overlay { None, Player, Console, Settings, Preview, Work }

/** External checkout opens in the system browser; the original in-app WebView stays as fallback. */
private const val USE_EXTERNAL_CHECKOUT = true

/** Full-screen destinations hosted outside the tab shell. */
private enum class AppPage { Main, Recharge, Ledger, Checkout, DeleteAccount, ComplaintHistory, ComplaintSubmit }

private data class PendingDownload(
    val url: String,
    val title: String,
    val video: Boolean,
)

/**
 * Main interface.
 *
 * Bottom tab: Category returned by the interface (Hot/Video/Photo) + fixed last Profile.
 * Profile has nothing to do with the interface and will always exist.
 */
@Composable
fun KreaApp(
    modifier: Modifier = Modifier,
    appViewModel: AppViewModel = viewModel(),
    videoViewModel: VideoViewModel = viewModel(),
    onRequestLogin: () -> Unit = {},
    onOpenWeb: (String, String) -> Unit = { _, _ -> },
    homeReset: Int = 0,
) {
    val state by appViewModel.state.collectAsStateWithLifecycle()
    val tabs = remember(state.homeTabs) { buildMainTabs(state.homeTabs) }
    val hasCategories = tabs.any { it.categoryType != null }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var awaitingExternalCheckout by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && awaitingExternalCheckout) {
                awaitingExternalCheckout = false
                // Fallback only: a success/cancel deep link is handled first by the ViewModel.
                appViewModel.onExternalCheckoutResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        appViewModel.backgroundGenerationToasts.collect { message ->
            showKreaToast(
                context,
                message,
                long = message.contains("failed", ignoreCase = true),
            )
        }
    }

    LaunchedEffect(Unit) {
        appViewModel.billingToasts.collect { message -> showKreaToast(context, message) }
    }

    // A task sent to the background has no preview screen left to observe its completion.
    // The toast is emitted by the poller; this only disposes the finished generation state.
    LaunchedEffect(
        state.generation?.taskId,
        state.generation?.finished,
        state.generation?.failed,
    ) {
        val generation = state.generation ?: return@LaunchedEffect
        if (generation.foreground) return@LaunchedEffect
        if (generation.finished || generation.failed) {
            appViewModel.dismissGeneration()
            appViewModel.loadWorks(force = true)
        }
    }

    LaunchedEffect(state.activeToken) {
        appViewModel.onHomeEntered()
    }

    var billingManager by remember { mutableStateOf<GooglePlayBillingManager?>(null) }
    DisposableEffect(Unit) {
        val manager = GooglePlayBillingManager(
            context = context,
            onPurchase = { purchase ->
                appViewModel.trackPaymentSuccess()
                val orderId = purchase.accountIdentifiers?.obfuscatedAccountId.orEmpty()
                // A delayed Play payment is settled silently; a fresh one shows the recharge
                // loading overlay until the balance refresh and result dialog.
                val delayed = System.currentTimeMillis() - purchase.purchaseTime > 60_000L
                appViewModel.verifyPlayPurchase(
                    purchase.originalJson,
                    orderId,
                    silent = delayed,
                    purchaseToken = purchase.purchaseToken,
                ) { verified ->
                    if (verified) billingManager?.finalizePurchase(purchase)
                }
            },
            onMessage = appViewModel::onPlayMessage,
            // Announced once per token inside the ViewModel: the same purchase is reported by this
            // callback, by the Recharge re-query and by the foreground check.
            onPending = { purchase -> appViewModel.onPlayPurchasePending(purchase.purchaseToken) },
            onPaymentFailed = { type, message ->
                appViewModel.trackPaymentFailed(type, message)
            },
        )
        billingManager = manager
        onDispose {
            manager.close()
            billingManager = null
        }
    }

    // Launch the Google Play sheet once a Google-channel order returns its product payload.
    LaunchedEffect(state.playProductPayload, billingManager) {
        val payload = state.playProductPayload ?: return@LaunchedEffect
        val orderId = state.playOrderNumber.orEmpty()
        val manager = billingManager ?: return@LaunchedEffect
        val activity = context.findActivity()
        if (activity == null) {
            appViewModel.onPlayMessage("This payment option is unavailable.")
            appViewModel.consumePlayCheckout()
            return@LaunchedEffect
        }
        appViewModel.consumePlayCheckout()
        if (!manager.launch(activity, payload, orderId)) {
            val shown = "This Google Play product is unavailable."
            val reason = manager.consumeRejectedProductReason()
            appViewModel.trackPaymentFailed(
                "f3",
                if (reason.isNullOrBlank()) shown else "$shown: $reason",
            )
            appViewModel.onPlayMessage(shown)
        } else {
            appViewModel.trackPaymentLaunch()
        }
    }

    // Coming back to the app is when a delayed Play payment has usually been approved. The query
    // only refreshes the ViewModel's view of pending purchases; it does not re-announce them.
    DisposableEffect(lifecycleOwner, billingManager) {
        val manager = billingManager ?: return@DisposableEffect onDispose { }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) {
                manager.queryPendingPurchases { purchases ->
                    purchases.forEach { appViewModel.onPlayPurchasePending(it.purchaseToken) }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var profileSelected by remember { mutableStateOf(false) }
    var overlay by remember { mutableStateOf(Overlay.None) }
    var page by remember { mutableStateOf(AppPage.Main) }
    var showRechargeOverlay by remember { mutableStateOf(false) }
    var complaintScrollToken by remember { mutableIntStateOf(0) }
    val goHome: () -> Unit = {
        // Select the first category before revealing the home surface; otherwise the previous
        // tab is composed for one frame and flashes before Hot.
        val categoryType = tabs.firstOrNull { it.categoryType != null }?.categoryType
        val returningToSameTab = profileSelected &&
            categoryType != null &&
            categoryType == state.selectedCategoryType
        categoryType?.let(appViewModel::selectCategory)
        profileSelected = false
        overlay = Overlay.None
        page = AppPage.Main
        showRechargeOverlay = false
        if (returningToSameTab) {
            appViewModel.trackVisibleTabAgain(categoryType)
        }
    }
    // The login cover is removed in this same composition. Reset before page/overlay are read,
    // otherwise the page under the cover is drawn once and then replaced by the home list.
    val consumedHomeReset = remember { intArrayOf(homeReset) }
    if (homeReset != consumedHomeReset[0]) {
        consumedHomeReset[0] = homeReset
        if (homeReset > 0) goHome()
    }
    LaunchedEffect(page, overlay, state.activeNotice) {
        val visible = page == AppPage.Main && overlay == Overlay.None
        appViewModel.setNoticesHomeVisible(visible)
        if (visible && state.activeNotice != null) appViewModel.markActiveNoticeDisplayed()
    }
    var ledgerReturnPage by remember { mutableStateOf(AppPage.Main) }
    var selectedTemplate by remember { mutableStateOf<com.krealoop.loopsmith.data.model.TemplateCard?>(null) }
    // Each open of a template starts a new preview. Returning from the video player keeps this value,
    // so the photos already chosen on that visit stay in place.
    var previewSession by remember { mutableIntStateOf(0) }
    var selectedWork by remember { mutableStateOf<WorkItem?>(null) }
    var playSettlementNonce by remember { mutableIntStateOf(0) }
    var homeScrollIndex by rememberSaveable(state.selectedCategoryType) { mutableIntStateOf(0) }
    var homeScrollOffset by rememberSaveable(state.selectedCategoryType) { mutableIntStateOf(0) }
    // Kept above the preview overlay. The feed leaves composition while a template is open,
    // so a section index stored inside the feed would reset to the first category.
    val homeSectionByCategory = remember { mutableStateMapOf<Long, Int>() }

    // Recover a paid but unverified Play purchase after process death or an interrupted flow.
    LaunchedEffect(page, billingManager, showRechargeOverlay, playSettlementNonce) {
        if (page != AppPage.Recharge && !showRechargeOverlay) return@LaunchedEffect
        val manager = billingManager ?: return@LaunchedEffect
        appViewModel.resumePendingPlayOrder()
        // Keep every paid Play purchase unsettled until the verification API accepts it.
        while (true) {
            val purchases = manager.queryAllPurchasesAwait()
            if (purchases == null) {
                delay(5_000L)
                continue
            }
            // A delayed payment has no confirmed order yet: report it (announced once per token)
            // and leave it unpursued instead of retrying verification forever.
            val pending = purchases.filter { it.purchaseState == Purchase.PurchaseState.PENDING }
            pending.forEach { appViewModel.onPlayPurchasePending(it.purchaseToken) }
            val paid = purchases.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
            if (paid.isEmpty()) break
            var retry = false
            paid.forEach { purchase ->
                val orderId = purchase.accountIdentifiers?.obfuscatedAccountId.orEmpty()
                val verified = appViewModel.verifyPlayPurchaseAwait(
                    purchase.originalJson,
                    orderId,
                )
                if (verified) {
                    manager.finalizePurchase(purchase)
                } else {
                    retry = true
                }
            }
            if (!retry) break
            delay(5_000L)
        }
    }

    LaunchedEffect(state.checkoutUrl) {
        val url = state.checkoutUrl?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        // Keep the creation/preview composition alive underneath the checkout flow so selected
        // photos and the configure step survive the external payment.
        showRechargeOverlay = false
        if (USE_EXTERNAL_CHECKOUT) {
            awaitingExternalCheckout = true
            val opened = openCheckoutInBrowser(context, url)
            if (!opened) {
                awaitingExternalCheckout = false
                appViewModel.trackPaymentFailed("f3", "Checkout browser could not be opened.")
                appViewModel.finishCheckout(false, reportCancel = false)
            } else {
                appViewModel.trackPaymentLaunch()
                // Suppress both in-app WebView surfaces; checkoutOrderNumber is kept so the
                // return-to-app resume can poll the same order.
                appViewModel.consumeCheckoutUrl()
            }
        }
    }

    LaunchedEffect(overlay, state.signedIn) {
        if (overlay == Overlay.Settings) appViewModel.refreshChatUnread()
    }

    LaunchedEffect(page) {
        if (page == AppPage.ComplaintHistory) appViewModel.openComplaintHistory()
    }

    val categoryTab = tabs.firstOrNull {
        it.categoryType != null && it.categoryType == state.selectedCategoryType
    }
    val selectedTab = when {
        profileSelected -> tabs.last()
        categoryTab != null -> categoryTab
        else -> tabs.firstOrNull { it.categoryType != null } ?: tabs.last()
    }

    LaunchedEffect(selectedTab.isProfile, hasCategories) {
        if (selectedTab.isProfile && hasCategories) appViewModel.loadWorks(force = true)
    }

    val homeSurfaceVisible = page == AppPage.Main && overlay == Overlay.None && !profileSelected
    LaunchedEffect(homeSurfaceVisible) {
        if (homeSurfaceVisible) appViewModel.onHomeVisible() else appViewModel.onHomeHidden()
    }
    var homeUnverifiedReported by remember { mutableStateOf(false) }
    LaunchedEffect(homeSurfaceVisible) {
        if (!homeSurfaceVisible) homeUnverifiedReported = false
    }
    LaunchedEffect(homeSurfaceVisible, state.signedIn, billingManager) {
        val manager = billingManager ?: return@LaunchedEffect
        if (!homeSurfaceVisible || !state.signedIn || homeUnverifiedReported) return@LaunchedEffect
        homeUnverifiedReported = true
        appViewModel.track("q", "h")
        manager.queryPendingPurchases { purchases ->
            val ids = purchases.mapNotNull { purchase ->
                purchase.orderId?.takeIf { it.isNotBlank() }
            }
            if (ids.isEmpty()) appViewModel.track("qe", "h")
            else appViewModel.track("qe", *arrayOf("h", *ids.toTypedArray()))
            purchases.forEach { appViewModel.onPlayPurchasePending(it.purchaseToken) }
        }
    }
    val rechargeVisible = page == AppPage.Recharge || showRechargeOverlay
    DisposableEffect(rechargeVisible) {
        appViewModel.setRechargeSurfaceVisible(rechargeVisible)
        onDispose { appViewModel.setRechargeSurfaceVisible(false) }
    }
    var rechargeUnverifiedReported by remember { mutableStateOf(false) }
    LaunchedEffect(rechargeVisible) {
        if (!rechargeVisible) rechargeUnverifiedReported = false
    }
    LaunchedEffect(rechargeVisible, state.signedIn, billingManager) {
        val manager = billingManager ?: return@LaunchedEffect
        if (!rechargeVisible || rechargeUnverifiedReported) return@LaunchedEffect
        appViewModel.onRechargePageShown()
        if (!state.signedIn) {
            rechargeUnverifiedReported = true
            return@LaunchedEffect
        }
        rechargeUnverifiedReported = true
        appViewModel.track("q", "p")
        manager.queryPendingPurchases { purchases ->
            val ids = purchases.mapNotNull { purchase ->
                purchase.orderId?.takeIf { it.isNotBlank() }
            }
            if (ids.isEmpty()) appViewModel.track("qe", "p")
            else appViewModel.track("qe", *arrayOf("p", *ids.toTypedArray()))
            purchases.forEach { appViewModel.onPlayPurchasePending(it.purchaseToken) }
        }
    }

    BackHandler(enabled = page == AppPage.Recharge || page == AppPage.Ledger) {
        when (page) {
            AppPage.Ledger -> {
                page = ledgerReturnPage
            }

            else -> {
                appViewModel.clearRechargeCache()
                page = AppPage.Main
            }
        }
    }

    BackHandler(enabled = page == AppPage.DeleteAccount) {
        page = AppPage.Main
        overlay = Overlay.Settings
    }

    BackHandler(enabled = page == AppPage.ComplaintHistory) {
        page = AppPage.Main
        overlay = Overlay.Settings
    }

    BackHandler(enabled = page == AppPage.ComplaintSubmit) {
        page = AppPage.ComplaintHistory
    }

    BackHandler(enabled = page == AppPage.Main && overlay != Overlay.None) {
        overlay = when {
            overlay == Overlay.Player && selectedTemplate != null -> Overlay.Preview
            else -> Overlay.None
        }
    }

    // Physical back on Profile matches the header back button: return home instead of exiting.
    BackHandler(enabled = page == AppPage.Main && overlay == Overlay.None && profileSelected) { goHome() }

    // The recharge accelerator is an overlay: it must not close the generation progress.
    BackHandler(enabled = showRechargeOverlay) { showRechargeOverlay = false }

    WarmBackdrop(
        modifier = modifier.fillMaxSize(),
        glowCenterY = 0f,
        glowStrength = 0.32f,
    ) {
        if (page != AppPage.Main) {
            when (page) {
                AppPage.Recharge -> RechargeScreen(
                    balance = state.account.balance,
                    packages = state.creditPackages,
                    channels = state.paymentChannels,
                    selectedPackageId = state.selectedPackageId,
                    selectedChannelType = state.selectedChannelType,
                    loading = state.billingLoading,
                    packagesLoading = state.packagesLoading,
                    packagesError = state.packagesError,
                    channelsError = state.channelsError,
                    busy = state.billingBusy,
                    message = state.billingMessage,
                    onSelectPackage = appViewModel::selectCreditPackage,
                    onSelectChannel = { type ->
                        appViewModel.selectPaymentChannel(type)
                        if (type == 0L) playSettlementNonce += 1
                    },
                    onPurchase = appViewModel::purchaseCredits,
                    onOpenHistory = {
                        ledgerReturnPage = AppPage.Recharge
                        page = AppPage.Ledger
                        appViewModel.openLedger()
                    },
                    onBack = {
                        appViewModel.clearRechargeCache()
                        page = AppPage.Main
                    },
                    onRetryPackages = appViewModel::retryPackages,
                    onRetryChannels = { appViewModel.openRecharge(reportEntry = false, fromRetry = true) },
                    signedIn = state.signedIn,
                    onPromptLogin = appViewModel::promptLogin,
                    onRequestLogin = {
                        onRequestLogin()
                    },
                )

                AppPage.Ledger -> CreditsHistoryScreen(
                    balance = state.account.balance,
                    entries = state.ledgerEntries,
                    filter = state.ledgerFilter,
                    loading = state.ledgerLoading,
                    onFilter = appViewModel::setLedgerFilter,
                    onBack = {
                        page = ledgerReturnPage
                    },
                    hasMore = state.ledgerHasMore,
                    loadingMore = state.ledgerLoadingMore,
                    refreshing = state.ledgerRefreshing,
                    error = state.ledgerError,
                    onRefresh = appViewModel::refreshLedger,
                    onLoadMore = appViewModel::loadMoreLedger,
                    onRetry = appViewModel::refreshLedger,
                    highlightEntryId = state.ledgerHighlightId,
                )

                AppPage.Checkout -> {
                    val checkoutUrl = state.checkoutUrl
                    if (checkoutUrl.isNullOrBlank()) {
                        LaunchedEffect(Unit) { page = AppPage.Recharge }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(KreaPalette.Ink),
                            contentAlignment = Alignment.Center,
                        ) {
                            NetworkLoadingIndicator()
                        }
                    } else {
                        WebViewScreen(
                            url = checkoutUrl,
                            title = "Recharge",
                            onBack = {
                                appViewModel.finishCheckout(false)
                                page = AppPage.Recharge
                            },
                            onFailedClose = { message ->
                                appViewModel.finishCheckout(false, reportCancel = false, failureMessage = message)
                                page = AppPage.Recharge
                            },
                            onResult = { success ->
                                appViewModel.finishCheckout(success)
                                page = AppPage.Recharge
                            },
                            blockSystemBack = true,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                AppPage.DeleteAccount -> DeleteAccountScreen(
                    balance = state.account.balance,
                    email = state.account.email,
                    deleting = state.deletingAccount,
                    error = state.deleteAccountError,
                    onBack = {
                        page = AppPage.Main
                        overlay = Overlay.Settings
                    },
                    onConfirmDelete = {
                        appViewModel.deleteAccount {
                            overlay = Overlay.None
                            page = AppPage.Main
                            goHome()
                            onRequestLogin()
                        }
                    },
                )

                AppPage.ComplaintHistory -> ComplaintHistoryScreen(
                    messages = state.complaintMessages,
                    loading = state.complaintLoading,
                    error = state.complaintError,
                    onBack = {
                        page = AppPage.Main
                        overlay = Overlay.Settings
                    },
                    onNewFeedback = { page = AppPage.ComplaintSubmit },
                    onRefresh = appViewModel::refreshComplaintHistory,
                    hasMore = state.complaintHasMore,
                    loadingMore = state.complaintLoadingMore,
                    refreshing = state.complaintRefreshing,
                    onLoadMore = appViewModel::loadMoreComplaintHistory,
                    scrollToTopToken = complaintScrollToken,
                )

                AppPage.ComplaintSubmit -> ComplaintSubmitScreen(
                    sending = state.complaintSending,
                    error = state.complaintSendError,
                    onBack = { page = AppPage.ComplaintHistory },
                    onSubmit = { category, description, attachments ->
                        appViewModel.sendComplaint(
                            context = context,
                            category = category,
                            description = description,
                            attachments = attachments,
                        ) {
                            complaintScrollToken += 1
                            page = AppPage.ComplaintHistory
                            appViewModel.openComplaintHistory()
                        }
                    },
                )

                AppPage.Main -> Unit
            }
        } else {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            bottomBar = {
                if (overlay == Overlay.None && hasCategories) {
                    DisposableEffect(Unit) {
                        onDispose { BottomTabBounds.bounds = null }
                    }
                    KreaBottomBar(
                        modifier = Modifier.onGloballyPositioned { coordinates ->
                            BottomTabBounds.bounds = coordinates.boundsInRoot()
                        },
                        tabs = tabs,
                        selected = selectedTab,
                        loading = state.homeTabs.isEmpty(),
                        onSelect = { tab ->
                            overlay = Overlay.None
                            val categoryType = tab.categoryType
                            val actualSwitch = when {
                                categoryType == null -> !profileSelected
                                profileSelected -> true
                                else -> categoryType != state.selectedCategoryType
                            }
                            // Every real tab change requests notices again. Re-tapping the current tab does not.
                            if (actualSwitch) appViewModel.refreshNotices(force = true)
                            when {
                                categoryType == null -> {
                                    // Switching onto Profile is a tab change. Re-tapping it is not.
                                    if (!profileSelected) {
                                        profileSelected = true
                                        appViewModel.track(
                                            "gtb",
                                            tab.label.ifBlank { "Profile" },
                                        )
                                    }
                                }
                                // Click the current category again = refresh
                                !profileSelected && categoryType == state.selectedCategoryType ->
                                    appViewModel.refreshFeed()

                                else -> {
                                    // Update the selected feed before clearing Profile; otherwise
                                    // the old tab renders for one frame.
                                    val returningToSameTab = profileSelected &&
                                        categoryType == state.selectedCategoryType
                                    appViewModel.selectCategory(categoryType)
                                    profileSelected = false
                                    if (returningToSameTab) {
                                        appViewModel.trackVisibleTabAgain(categoryType)
                                    }
                                }
                            }
                        },
                    )
                }
            },
        ) { innerPadding ->
            Box(Modifier.fillMaxSize().padding(innerPadding)) {
                when (overlay) {
                    Overlay.Player -> PlayerScreen(
                        viewModel = videoViewModel,
                        onBack = {
                            overlay = if (selectedTemplate != null) Overlay.Preview else Overlay.None
                        },
                    )

                    Overlay.Console -> ApiConsoleScreen(
                        viewModel = viewModel(),
                        useMockAttribution = state.useMockAttribution,
                        attributionPending = state.attribution.pending,
                        onSelectAttribution = appViewModel::setAttributionMock,
                        onRefreshAttribution = appViewModel::refreshAttribution,
                        onBack = { overlay = Overlay.None },
                    )

                    Overlay.Settings -> SettingsScreen(
                        state = state,
                        onBack = { overlay = Overlay.None },
                        onSignIn = { source ->
                            appViewModel.promptLogin(source)
                            onRequestLogin()
                        },
                        onSignOut = {
                            // Navigate only after the server confirms the logout call.
                            appViewModel.signOut { goHome() }
                        },
                        onOpenCredits = {
                            ledgerReturnPage = AppPage.Main
                            page = AppPage.Ledger
                            appViewModel.openLedger()
                        },
                        onDeleteAccount = {
                            overlay = Overlay.None
                            page = AppPage.DeleteAccount
                        },
                        onOpenComplaint = {
                            overlay = Overlay.None
                            page = AppPage.ComplaintHistory
                        },
                        complaintUnread = state.chatUnreadCount,
                        onOpenWeb = onOpenWeb,
                        useMockAttribution = state.useMockAttribution,
                        onSelectAttribution = appViewModel::setAttributionMock,
                    )

                    Overlay.Preview -> selectedTemplate?.let { card ->
                        key(previewSession) {
                        TemplatePreviewScreen(
                            card = card,
                            onBack = { overlay = Overlay.None },
                            onPlay = { url ->
                                if (videoViewModel.load(url, playWhenReady = true)) {
                                    overlay = Overlay.Player
                                }
                            },
                            onReport = { templateId, type, content, callback ->
                                appViewModel.reportTemplate(templateId, type, content, callback)
                            },
                            generation = state.generation,
                            generationSubmitting = state.generationSubmitting,
                            generationUploadPercent = state.generationUploadPercent,
                            // total_recharge_amount > 0 means the user has already recharged, so
                            // the Speed Up entry is hidden; 0 (never recharged) shows it.
                            showSpeedUp = state.account.totalRecharge <= 0.0,
                            onStartGeneration = { photos, modelIndex, onError, onInsufficient ->
                                appViewModel.startGeneration(
                                    card,
                                    photos,
                                    modelIndex,
                                    onError,
                                    onInsufficient,
                                )
                            },
                            onRunGenerationInBackground = {
                                // Leave both the make page and the Upload Photo page.
                                // A background task must not stay on the preview stack.
                                appViewModel.track("tmrbk")
                                appViewModel.sendGenerationToBackground()
                                selectedTemplate = null
                                profileSelected = false
                                page = AppPage.Main
                                overlay = Overlay.None
                                showKreaToast(
                                    context,
                                    "Creating in background",
                                    long = true,
                                )
                            },
                            onRecharge = {
                                // Keep the progress page underneath; recharge is shown as an
                                // overlay and returns to the same progress state on close.
                                // Source is already stored by the click: 2 for insufficient
                                // credits, 3 for the in-progress payment button.
                                showRechargeOverlay = true
                                appViewModel.openRecharge()
                            },
                            onGenerationCompleted = { complete ->
                                showRechargeOverlay = false
                                appViewModel.track("crtm", "c", complete.taskId)
                                showKreaToast(context, "Work created")
                                val media = complete.media
                                val stillImage = media.firstOrNull { url ->
                                    !url.contains(".mp4", true) &&
                                        !url.contains(".webm", true) &&
                                        !url.contains(".m3u8", true)
                                }
                                selectedWork = WorkItem(
                                    orderId = complete.taskId,
                                    title = complete.title.ifBlank { "Work" },
                                    cover = stillImage ?: media.firstOrNull().orEmpty(),
                                    media = media,
                                    video = complete.video,
                                    status = 2L,
                                    templateId = complete.templateId,
                                    progress = 1f,
                                )
                                appViewModel.dismissGeneration()
                                appViewModel.loadWorks(force = true)
                                overlay = Overlay.Work
                            },
                            onGenerationFailed = {
                                showRechargeOverlay = false
                                appViewModel.dismissGeneration()
                                overlay = Overlay.None
                                showKreaToast(
                                    context,
                                    "Generation failed",
                                    long = true,
                                )
                            },
                            onClearGeneration = appViewModel::dismissGeneration,
                            signedIn = state.signedIn,
                            onRequestLogin = {
                                appViewModel.promptLogin(1)
                                onRequestLogin()
                            },
                            tutorial = state.tutorials[card.tutorialType],
                            tutorialSeen = card.tutorialType in state.seenTutorialTypes,
                            onMarkTutorialSeen = {
                                appViewModel.markTutorialSeen(card.tutorialType)
                            },
                        )
                        }
                    } ?: Box(Modifier.fillMaxSize())

                    Overlay.Work -> selectedWork?.let { work ->
                        WorkDetailScreen(
                            work = work,
                            onBack = { overlay = Overlay.None },
                            onDelete = {
                                appViewModel.deleteWork(work.orderId) { deleted ->
                                    if (deleted) {
                                        selectedWork = null
                                        overlay = Overlay.None
                                        showKreaToast(context, "Work deleted.")
                                    } else {
                                        showKreaToast(
                                            context,
                                            "Delete failed",
                                            long = true,
                                        )
                                    }
                                }
                            },
                            onCheckComplaint = { orderId, callback ->
                                appViewModel.checkOrderComplaint(orderId, callback)
                            },
                            onOpenRefundRecord = { refundId ->
                                overlay = Overlay.None
                                ledgerReturnPage = AppPage.Main
                                page = AppPage.Ledger
                                appViewModel.openLedger(refundId)
                            },
                            onLoadComplaintReasons = { callback ->
                                appViewModel.loadComplaintReasons(callback)
                            },
                            onSubmitComplaint = { orderId, type, content, callback ->
                                appViewModel.submitOrderComplaint(
                                    orderId,
                                    type,
                                    content,
                                    callback,
                                )
                            },
                        )
                    } ?: Box(Modifier.fillMaxSize())

                    Overlay.None -> Column(Modifier.fillMaxSize()) {
                        // Every tab (including Profile) uses the same wordmark top bar.
                        AppTopBar(
                            credits = state.account.balance,
                            onOpenProfile = { overlay = Overlay.Settings },
                            onOpenCredits = {
                                appViewModel.prepareRecharge(if (profileSelected) 1 else 0)
                                page = AppPage.Recharge
                                appViewModel.openRecharge()
                            },
                        )
                        Box(Modifier.weight(1f)) {
                            when {
                                // The category list arrives after boot; never fall back to the
                                // Profile tab while it is still loading. A finished failure
                                // keeps the error card, including when there is no network.
                                !hasCategories && state.feedError == null ->
                                    HomeLoadingScreen()

                                state.feedLoading &&
                                    state.homeFeed.sections.isEmpty() &&
                                    state.feedError == null ->
                                    HomeLoadingScreen()

                                selectedTab.isProfile && hasCategories -> {
                                    val reportedWorkCards = remember { mutableSetOf<String>() }
                                    var emptyCardsReported by remember { mutableStateOf(false) }
                                    var reportedWorkCounts by remember { mutableStateOf<Pair<Int, Int>?>(null) }
                                    LaunchedEffect(state.works, state.runningWorks) {
                                        val inProgress = state.runningWorks.map { it.orderId }
                                            .filter { it.isNotBlank() }
                                        val completed = state.works.filter { it.status == 2L }
                                            .map { it.orderId }
                                            .filter { it.isNotBlank() }
                                        val counts = inProgress.size to completed.size
                                        if (reportedWorkCounts != counts) {
                                            reportedWorkCounts = counts
                                            appViewModel.track(
                                                "cdyms",
                                                "ic",
                                                *inProgress.toTypedArray(),
                                                "sc",
                                                *completed.toTypedArray(),
                                            )
                                        }
                                        if (inProgress.isEmpty() && completed.isEmpty()) {
                                            reportedWorkCards.clear()
                                        } else {
                                            emptyCardsReported = false
                                        }
                                    }
                                    ProfileScreen(
                                    state = state,
                                    onExplore = goHome,
                                    onSignIn = {
                                        appViewModel.promptLogin(5)
                                        onRequestLogin()
                                    },
                                    onRefreshRunningWorks = appViewModel::refreshRunningWorksProgress,
                                    onRefreshWorks = { inProgress ->
                                        appViewModel.refreshWorks(inProgress)
                                    },
                                    onLoadMoreWorks = { inProgress ->
                                        appViewModel.loadMoreWorks(inProgress)
                                    },
                                    onDismissWorksError = appViewModel::dismissWorksError,
                                    onWorkDisplayed = { work, inProgress ->
                                        val id = work.orderId
                                        if (id.isNotBlank() && reportedWorkCards.add(id)) {
                                            when {
                                                inProgress -> appViewModel.track("cdrs", "ic", id, "sc")
                                                work.status == 2L ->
                                                    appViewModel.track("cdrs", "ic", "sc", id)
                                                else -> reportedWorkCards.remove(id)
                                            }
                                        }
                                    },
                                    onEmptyWorksDisplayed = {
                                        val running = state.runningWorks.any { it.orderId.isNotBlank() }
                                        val done = state.works.any {
                                            it.status == 2L && it.orderId.isNotBlank()
                                        }
                                        if (!running && !done && !emptyCardsReported) {
                                            emptyCardsReported = true
                                            appViewModel.track("cdrs", "ic", "sc")
                                        }
                                    },
                                    onOpenWork = { work ->
                                        if (work.running) {
                                            showKreaToast(
                                                context,
                                                "Work still creating",
                                                long = true,
                                            )
                                        } else {
                                            appViewModel.track("crtma", work.orderId)
                                            appViewModel.track("crtm", "m", work.orderId)
                                            selectedWork = work
                                            overlay = Overlay.Work
                                        }
                                    },
                                )
                                }

                                else -> HomeFeedScreen(
                                    feed = state.homeFeed,
                                    selectedCategoryType = state.selectedCategoryType,
                                    homeTabs = state.homeTabs,
                                    feedLoading = state.feedLoading,
                                    feedError = state.feedError,
                                    onRefresh = appViewModel::refreshFeed,
                                    onOpenTemplate = { card ->
                                        appViewModel.track("tpbf", card.id)
                                        previewSession += 1
                                        selectedTemplate = card
                                        overlay = Overlay.Preview
                                    },
                                    initialScrollIndex = homeScrollIndex,
                                    initialScrollOffset = homeScrollOffset,
                                    onScrollPositionChanged = { index, offset ->
                                        homeScrollIndex = index
                                        homeScrollOffset = offset
                                    },
                                    selectedSection = homeSectionByCategory[state.selectedCategoryType] ?: 0,
                                    onSelectSection = { index ->
                                        homeSectionByCategory[state.selectedCategoryType] = index
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }


    // Leaving the recharge overlay (confirm, cancel or back) returns to the production page it was
    // opened from; refresh the account so the Speed Up entry reflects the new total_recharge_amount.
    LaunchedEffect(showRechargeOverlay) {
        if (!showRechargeOverlay) appViewModel.refreshAccountInfo()
    }

    if (showRechargeOverlay) {
        // A real dialog window keeps recharge above video/TextureView content on the configure page.
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            Box(Modifier.fillMaxSize().background(KreaPalette.Ink)) {
                WarmBackdrop(
                modifier = Modifier.fillMaxSize(),
                glowCenterY = 0f,
                glowStrength = 0.32f,
            ) {
                RechargeScreen(
                    balance = state.account.balance,
                    packages = state.creditPackages,
                    channels = state.paymentChannels,
                    selectedPackageId = state.selectedPackageId,
                    selectedChannelType = state.selectedChannelType,
                    loading = state.billingLoading,
                    packagesLoading = state.packagesLoading,
                    packagesError = state.packagesError,
                    channelsError = state.channelsError,
                    busy = state.billingBusy,
                    message = state.billingMessage,
                    onSelectPackage = appViewModel::selectCreditPackage,
                    onSelectChannel = { type ->
                        appViewModel.selectPaymentChannel(type)
                        if (type == 0L) playSettlementNonce += 1
                    },
                    onPurchase = appViewModel::purchaseCredits,
                    onOpenHistory = {},
                    onBack = { showRechargeOverlay = false },
                    onRetryPackages = appViewModel::retryPackages,
                    onRetryChannels = { appViewModel.openRecharge(reportEntry = false, fromRetry = true) },
                    signedIn = state.signedIn,
                    onPromptLogin = appViewModel::promptLogin,
                    onRequestLogin = {
                        onRequestLogin()
                    },
                )
            }
        }
        }
    }

    if (!USE_EXTERNAL_CHECKOUT) {
        state.checkoutUrl?.takeIf { it.isNotBlank() }?.let { checkoutUrl ->
            Dialog(
                onDismissRequest = {},
                properties = DialogProperties(
                    dismissOnBackPress = false,
                    dismissOnClickOutside = false,
                    usePlatformDefaultWidth = false,
                    decorFitsSystemWindows = false,
                ),
            ) {
                Box(Modifier.fillMaxSize().background(KreaPalette.Ink)) {
                    WebViewScreen(
                        url = checkoutUrl,
                        title = "Recharge",
                        onBack = { appViewModel.finishCheckout(false) },
                        onFailedClose = { message ->
                            appViewModel.finishCheckout(
                                false,
                                reportCancel = false,
                                failureMessage = message,
                            )
                        },
                        onResult = { success -> appViewModel.finishCheckout(success) },
                        blockSystemBack = true,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }

    if (page == AppPage.Main && overlay == Overlay.None) state.activeNotice?.let { notice ->
        AppNoticeDialog(
            notice = notice,
            actionLabel = noticeActionLabel(notice),
            onClose = appViewModel::dismissNotice,
            onMarkRead = appViewModel::markActiveNoticeRead,
            onAction = {
                appViewModel.dismissNotice()
                when {
                    notice.url.isNotBlank() -> {
                        val opened = runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(notice.url)))
                        }.isSuccess
                        if (!opened) showKreaToast(context, "Unable to open")
                    }

                    notice.push && notice.jumpType == 1L -> {
                        val category = notice.categoryType
                        if (category <= 0L) {
                            showKreaToast(context, "Unable to open")
                        } else {
                            appViewModel.openNoticeTemplate(
                                categoryType = category,
                                onOpen = { card ->
                                    appViewModel.track("tpbf", card.id)
                                    previewSession += 1
                                    selectedTemplate = card
                                    profileSelected = false
                                    page = AppPage.Main
                                    overlay = Overlay.Preview
                                },
                                onMissing = {
                                    showKreaToast(context, "Template unavailable.")
                                },
                            )
                        }
                    }

                    notice.push && notice.jumpType == 2L -> {
                        appViewModel.prepareRecharge(4)
                        page = AppPage.Recharge
                        appViewModel.openRecharge()
                    }

                    notice.push && notice.jumpType == 3L -> {
                        ledgerReturnPage = AppPage.Main
                        page = AppPage.Ledger
                        appViewModel.openLedgerFromNotice(notice.fundId)
                    }

                    (!notice.push && notice.jumpType == 1L) -> {
                        appViewModel.prepareRecharge(4)
                        page = AppPage.Recharge
                        appViewModel.openRecharge()
                    }

                    // Migration notice: the JSON jump param carries the new package link, so the
                    // action opens it directly even when the link was not mapped to [AppNotice.url].
                    notice.isMigration -> {
                        val link = notice.url.ifBlank { migrationLinkFrom(notice.jumpParam) }
                        if (link == null || !openInBrowser(context, link)) {
                            showKreaToast(context, "Unable to open")
                        }
                    }

                    (!notice.push && notice.jumpType == 2L) ||
                        (notice.push && notice.jumpType == 4L) -> {
                        showKreaToast(context, "Unable to open")
                    }

                    else -> Unit
                }
            },
        )
    }

    if (state.rechargeVerifying) {
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
                usePlatformDefaultWidth = false,
            ),
        ) {
            val window = (LocalView.current.parent as? DialogWindowProvider)?.window
            SideEffect {
                window?.setDimAmount(0f)
                window?.setBackgroundDrawable(
                    ColorDrawable(android.graphics.Color.TRANSPARENT),
                )
            }
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                NetworkLoadingIndicator()
            }
        }
    }

    if (state.rechargeSuccess) {
        AlertDialog(
            onDismissRequest = {},
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
            ),
            containerColor = KreaPalette.ProfileCard,
            titleContentColor = KreaPalette.Cream,
            textContentColor = KreaPalette.ProfileMuted,
            title = { Text("Recharge Successful") },
            text = { Text("Your credits have been updated.") },
            confirmButton = {
                TextButton(onClick = appViewModel::dismissRechargeSuccess) {
                    Text("OK", color = KreaPalette.Peach)
                }
            },
        )
    }

    state.rechargeFailureMessage?.let { failure ->
        AlertDialog(
            onDismissRequest = appViewModel::dismissRechargeFailure,
            containerColor = KreaPalette.ProfileCard,
            titleContentColor = KreaPalette.Cream,
            textContentColor = KreaPalette.ProfileMuted,
            title = { Text("Recharge Failed") },
            text = { Text(failure) },
            confirmButton = {
                TextButton(onClick = appViewModel::dismissRechargeFailure) {
                    Text("OK", color = KreaPalette.Peach)
                }
            },
        )
    }

    if (state.complaintSubmitted) {
        AlertDialog(
            onDismissRequest = {},
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
            ),
            containerColor = KreaPalette.ProfileCard,
            titleContentColor = KreaPalette.Cream,
            textContentColor = KreaPalette.ProfileMuted,
            title = { Text("Complaint Submitted") },
            confirmButton = {
                TextButton(onClick = appViewModel::dismissComplaintSubmitted) {
                    Text("OK", color = KreaPalette.Peach)
                }
            },
        )
    }
}

@Composable
private fun HomeLoadingScreen() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        NetworkLoadingIndicator()
    }
}

private fun noticeActionLabel(notice: AppNotice): String? =
    notice.button.takeIf { it.isNotBlank() }

/**
 * New-package link of a migration notice. The JSON jump param may use any key, so the first
 * `http(s)` string wins; a bare URL is accepted as is.
 */
private fun migrationLinkFrom(jumpParam: String): String? {
    val raw = jumpParam.trim()
    if (raw.startsWith("http://") || raw.startsWith("https://")) return raw
    if (!raw.startsWith("{")) return null
    return runCatching {
        JsonParser.parseString(raw).asJsonObject.entrySet().firstNotNullOfOrNull { (_, value) ->
            val text = value.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString
            text?.trim()?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
        }
    }.getOrNull()
}

/** Stripe checkout prefers Chrome. Any other browser is used only when Chrome is not installed. */
private const val CHROME_PACKAGE = "com.android.chrome"

private fun openCheckoutInBrowser(context: Context, url: String): Boolean {
    val uri = Uri.parse(url)
    val chrome = Intent(Intent.ACTION_VIEW, uri).apply {
        setPackage(CHROME_PACKAGE)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val chromeInstalled = chrome.resolveActivity(context.packageManager) != null
    if (chromeInstalled && runCatching { context.startActivity(chrome) }.isSuccess) return true
    return runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }.isSuccess
}

/**
 * Opens [url] in the device's external browser. Targeting a browser directly avoids the generic
 * "open with" chooser; when no browser handles it, fall back to a plain view.
 */
private fun openInBrowser(context: Context, url: String): Boolean {
    val uri = Uri.parse(url)
    val open = { intent: Intent -> runCatching { context.startActivity(intent) }.isSuccess }
    return open(Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE)) ||
        open(Intent(Intent.ACTION_VIEW, uri))
}

/** Google Play's billing flow requires the host Activity, not an application context. */
private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}

private suspend fun GooglePlayBillingManager.queryAllPurchasesAwait(): List<Purchase>? =
    suspendCancellableCoroutine { continuation ->
        queryAllPurchases(
            onResult = { purchases -> if (continuation.isActive) continuation.resume(purchases) },
            onFailed = { if (continuation.isActive) continuation.resume(null) },
        )
    }

private suspend fun AppViewModel.verifyPlayPurchaseAwait(
    purchaseJson: String,
    orderId: String,
): Boolean = suspendCancellableCoroutine { continuation ->
    verifyPlayPurchase(
        purchaseJson = purchaseJson,
        orderId = orderId,
        silent = true,
    ) { verified ->
        if (continuation.isActive) continuation.resume(verified)
    }
}
