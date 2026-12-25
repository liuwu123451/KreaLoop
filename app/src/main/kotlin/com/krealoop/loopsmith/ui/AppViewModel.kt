package com.krealoop.loopsmith.ui

import android.app.Application
import android.content.Context
import android.os.SystemClock
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.JsonElement
import com.google.gson.JsonParser
import com.krealoop.loopsmith.KreaLoopApplication
import com.krealoop.loopsmith.billing.CheckoutLinks
import com.krealoop.loopsmith.billing.CheckoutOrderStore
import com.krealoop.loopsmith.billing.CheckoutReturnBus
import com.krealoop.loopsmith.billing.PlayBillingStore
import coil3.request.ImageRequest
import com.krealoop.loopsmith.data.cache.HomeCache
import com.krealoop.loopsmith.data.model.AccountInfo
import com.krealoop.loopsmith.data.model.ComplaintMessage
import com.krealoop.loopsmith.data.model.ComplaintReason
import com.krealoop.loopsmith.data.model.OrderComplaintStatus
import com.krealoop.loopsmith.data.model.GuestPollingRules
import com.krealoop.loopsmith.data.model.AppNotice
import com.krealoop.loopsmith.data.model.AttributionInfo
import com.krealoop.loopsmith.data.model.BillingFallback
import com.krealoop.loopsmith.data.model.CreditPackage
import com.krealoop.loopsmith.data.model.LedgerEntry
import com.krealoop.loopsmith.data.model.LedgerFilter
import com.krealoop.loopsmith.data.model.LedgerNoticePaging
import com.krealoop.loopsmith.data.model.PaymentChannel
import com.krealoop.loopsmith.data.model.BasicInfo
import com.krealoop.loopsmith.data.model.GenerationState
import com.krealoop.loopsmith.data.model.TemplateCard
import com.krealoop.loopsmith.data.model.TutorialContent
import com.krealoop.loopsmith.data.model.WorkItem
import com.krealoop.loopsmith.ui.works.WorkProgressTracker
import com.krealoop.loopsmith.data.model.GuestAccount
import com.krealoop.loopsmith.data.model.HomeFeed
import com.krealoop.loopsmith.data.model.HomeLayout
import com.krealoop.loopsmith.data.model.HomeTab
import com.krealoop.loopsmith.data.network.ApiResult
import com.krealoop.loopsmith.data.network.GuestCredentials
import com.krealoop.loopsmith.data.network.LoginType
import com.krealoop.loopsmith.data.network.NetworkErrorNotifier
import com.krealoop.loopsmith.data.network.SessionExpiryBus
import com.krealoop.loopsmith.data.network.hasWorkingNetwork
import kotlinx.coroutines.Dispatchers
import com.krealoop.loopsmith.ui.design.showKreaToast
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The interface state shared by homepage/login page. */
data class KreaUiState(
    val bootstrapping: Boolean = true,
    /** Splash gate: true as soon as attribution is ready (or immediately when signed in). */
    val bootReady: Boolean = false,
    val stage: String = "Preparing",
    val error: String? = null,
    val guest: GuestAccount? = null,
    val account: AccountInfo = AccountInfo.EMPTY,
    /** Login token that [account] was loaded for. A mismatch means the name belongs to someone else. */
    val accountToken: String = "",
    val basicInfo: BasicInfo = BasicInfo.EMPTY,
    /** True after a basic-config response has been stored. Login does not request it again. */
    val basicInfoLoaded: Boolean = false,
    /** Login entry points from the latest basic-info response; Google is always added by the UI as a fallback. */
    val loginMethods: List<Long> = emptyList(),
    val loginMethodsLoading: Boolean = false,
    val loginMethodsError: String? = null,
    val attribution: AttributionInfo = AttributionInfo(pending = true),
    // Home page
    val homeTabs: List<HomeTab> = emptyList(),
    val selectedCategoryType: Long = 0L,
    val homeFeed: HomeFeed = HomeFeed.EMPTY,
    val feedLoading: Boolean = false,
    val feedError: String? = null,
    // Template generation
    val generation: GenerationState? = null,
    val generationSubmitting: Boolean = false,
    /** 0..100 while reference photos are uploading; null before/after upload. */
    val generationUploadPercent: Int? = null,
    // My Works
    val works: List<WorkItem> = emptyList(),
    val runningWorks: List<WorkItem> = emptyList(),
    val worksLoading: Boolean = false,
    val worksLoadingMore: Boolean = false,
    val worksRefreshing: Boolean = false,
    val worksPage: Int = 0,
    val worksHasMore: Boolean = true,
    val runningWorksPage: Int = 0,
    val runningWorksHasMore: Boolean = true,
    /** Completed rows fetched beyond the visible 20, waiting for load-more. */
    val pendingCompletedWorks: List<WorkItem> = emptyList(),
    val worksError: String? = null,
    // Tutorials
    val tutorials: Map<Long, TutorialContent> = emptyMap(),
    /** Tutorial types the user dismissed with "don't remind again". Shared by every template of that type. */
    val seenTutorialTypes: Set<Long> = emptySet(),
    // session
    val signedIn: Boolean = false,
    val activeToken: String = "",
    val lastEvent: String? = null,
    // Login page / Email login page
    val authSubmitting: Boolean = false,
    /** Credential Manager / Google token exchange; separate from guest/email busy. */
    val googleAuthInProgress: Boolean = false,
    val authError: String? = null,
    val authHint: String? = null,
    /** One-shot event: an authenticated request returned HTTP 401. */
    val sessionExpired: Boolean = false,
    val signingOut: Boolean = false,
    val signOutError: String? = null,
    val deletingAccount: Boolean = false,
    val deleteAccountError: String? = null,
    // Customer service / complaint chat
    /** Currently visible push/global notice; queued notices live in the ViewModel. */
    val activeNotice: AppNotice? = null,
    val chatUnreadCount: Int = 0,
    val complaintMessages: List<ComplaintMessage> = emptyList(),
    val complaintLoading: Boolean = false,
    val complaintError: String? = null,
    val complaintPage: Int = 0,
    val complaintHasMore: Boolean = true,
    val complaintLoadingMore: Boolean = false,
    val complaintRefreshing: Boolean = false,
    val complaintSending: Boolean = false,
    val complaintSendError: String? = null,
    val complaintSubmitted: Boolean = false,
    // Attribution source (true=mock interface, false=AppsFlyer SDK)
    val useMockAttribution: Boolean = false,
    // Billing
    val creditPackages: List<CreditPackage> = emptyList(),
    val paymentChannels: List<PaymentChannel> = emptyList(),
    val selectedPackageId: Long? = null,
    val selectedChannelType: Long? = null,
    val billingLoading: Boolean = false,
    /** Small inline spinner while packages for the selected payment channel reload. */
    val packagesLoading: Boolean = false,
    val packagesError: Boolean = false,
    val channelsError: Boolean = false,
    val billingBusy: Boolean = false,
    val billingMessage: String? = null,
    /** External checkout URL from the create-order payload; opens in an in-app WebView. */
    val checkoutUrl: String? = null,
    val checkoutOrderNumber: String? = null,
    /** Google Play product payload from a Google-channel order. */
    val playProductPayload: String? = null,
    val playOrderNumber: String? = null,
    /** One-shot event: the paid order has been confirmed and credits refreshed. */
    val rechargeSuccess: Boolean = false,
    /** True while an order status is being polled after the payment sheet closes. */
    val rechargeVerifying: Boolean = false,
    /** Non-null shows the failed-confirmation dialog; the loading overlay is already gone. */
    val rechargeFailureMessage: String? = null,
    val ledgerEntries: List<LedgerEntry> = emptyList(),
    val ledgerFilter: LedgerFilter = LedgerFilter.ALL,
    val ledgerHighlightId: Long = 0L,
    /**
     * Non-null while a push notice chose the record to highlight: [ledgerHighlightId] is then resolved
     * from the pages this notice loads instead of being treated as an already-known record id.
     */
    val ledgerNoticeFundId: Long? = null,
    val ledgerLoading: Boolean = false,
    val ledgerError: String? = null,
    val ledgerLoaded: Boolean = false,
    val ledgerPage: Int = 0,
    val ledgerHasMore: Boolean = true,
    val ledgerLoadingMore: Boolean = false,
    val ledgerRefreshing: Boolean = false,
)

/**
 * Start orchestration (sequence consistent with VividCut):
 *
 * Attribution ready → Guest account → Account information → Basic information → Home page layout → Home page content.
 *
 * Every time a step fails, only the error is recorded and the process continues. The framework can still run even when the test server fields are not complete.
 */
private const val GOOGLE_CHANNEL = 0L
private const val CARD_CHANNEL = 2L
private const val LEDGER_PAGE_SIZE = 20

/** Extra pages fetched while looking for the record a push notice points at. */
private const val NOTICE_LEDGER_MAX_PAGES = 5
private const val COMPLAINT_PAGE_SIZE = 20
private const val WORKS_PAGE_SIZE = 20
private const val HISTORY_FETCH_SIZE = 40L

private fun List<ComplaintMessage>.newestFirst(): List<ComplaintMessage> =
    sortedByDescending { it.timestampMillis }

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as KreaLoopApplication).container
    private val tutorialPrefs =
        application.getSharedPreferences("krealoop_tutorials", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(
        KreaUiState(
            seenTutorialTypes = readSeenTutorialTypes(),
            account = rememberedAccount(),
        ),
    )
    val state: StateFlow<KreaUiState> = _state.asStateFlow()

    /** Last saved balance for this login, so a cold start can show it before the network returns. */
    private fun rememberedAccount(): AccountInfo {
        val balance = container.session.savedCreditBalance() ?: return AccountInfo.EMPTY
        return AccountInfo.EMPTY.copy(balance = balance)
    }

    private val _backgroundGenerationToasts = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val backgroundGenerationToasts = _backgroundGenerationToasts.asSharedFlow()

    /** One-shot cancellations ("Checkout closed.") shown as a toast, not as an inline footer. */
    private val _billingToasts = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val billingToasts = _billingToasts.asSharedFlow()

    private var bootstrapJob: Job? = null
    /** Layout failed before any category id arrived. Reload it once the network is back. */
    private var homeReloadWhenReady = false
    private var startupBasicInfoJob: Job? = null
    private var basicInfoFollowUpJob: Job? = null
    private var guestPollingJob: Job? = null
    private var checkoutPollJob: Job? = null
    private var generationJob: Job? = null
    private var runningWorksPollJob: Job? = null
    private var packageLoadJob: Job? = null
    private var pendingPlayOrder: String = ""
    private var loginMethodsJob: Job? = null
    private var rechargeSurfaceVisible = false
    private var rechargeAwaitingNetwork = false
    private val feedCache = linkedMapOf<Long, HomeFeed>()
    /** Login just changed the session. Home lists must come from the network, not the previous account. */
    private var sessionFeedStale = false
    /** Bumped on login so a list request started by the previous account cannot paint over the new one. */
    private var feedLoadGeneration = 0
    /** Recharge page-session cache: cleared on entry and whenever the page is left. */
    private val rechargePackagesCache = linkedMapOf<Long, List<CreditPackage>>()
    private val noticeQueue = ArrayDeque<AppNotice>()
    private val queuedNoticeKeys = mutableSetOf<String>()
    private val shownNoticeKeys = mutableSetOf<String>()
    private val migrationShownAccounts = mutableSetOf<String>()
    /** Type-15 migration dialog: one display for the whole process, including tab switches and re-login. */
    private var migrationShownThisLaunch = false
    /** Accounts that already had the migration notice on first entry, so a sign-in keeps their record. */
    private val accountsShownMigrationInitially = mutableSetOf<String>()
    private var guestMigrationInherited = false
    private var noticesLoading = false
    private var noticesJob: Job? = null
    private var noticeRequestGeneration = 0
    private var noticesLoadedOnce = false
    private var noticeHomeEntryKey: String? = null
    private var noticesHomeVisible = false
    /**
     * Play purchase tokens already announced as "pending". Keyed by token so one delayed payment is
     * announced exactly once, however many callbacks / foreground checks observe it.
     */
    private val announcedPendingTokens = mutableSetOf<String>()
    /**
     * Order ids whose delayed payment has been delivered (status 2), so the credited toast is shown
     * once even when several polls and the Play callback all confirm the same order.
     */
    private val settledDelayedOrders = mutableSetOf<String>()
    private var tutorialsLoading = false

    private companion object {
        const val MAX_GUEST_POLLS = 200
        const val GUEST_MIGRATION_KEY = "guest"
    }

    init {
        WorkProgressTracker.initialize(application)
        viewModelScope.launch {
            CheckoutReturnBus.events.collect { handleCheckoutReturn(it) }
        }
        viewModelScope.launch {
            SessionExpiryBus.events.collect { onSessionExpired() }
        }
        viewModelScope.launch {
            container.attributionBootstrap.ready.collect { ready ->
                if (ready && guestSurfaceVisible) startGuestPollingIfNeeded()
            }
        }
        viewModelScope.launch {
            container.attributionBootstrap.attributionReplaced.collect {
                requestGuestAfterAttributionChange()
            }
        }
        viewModelScope.launch {
            combine(
                container.attributionBootstrap.state,
                container.session.state,
                container.attributionBootstrap.mock,
            ) { attribution, session, mock -> Triple(attribution, session, mock) }
                .collect { (attribution, session, mock) ->
                    _state.update {
                        it.copy(
                            attribution = attribution,
                            signedIn = session.signedIn,
                            activeToken = session.activeToken,
                            useMockAttribution = mock,
                        )
                    }
                }
        }
        refresh()
    }

    /** Clear the expired bearer token and let KreaRoot show the login page + toast. */
    private fun onSessionExpired() {
        val currentSignedIn = _state.value.signedIn
        val sessionSignedIn = container.session.state.value.signedIn
        if (!currentSignedIn && !sessionSignedIn) return
        container.session.clearSignedIn()
        _state.update {
            it.copy(
                signedIn = false,
                sessionExpired = true,
                account = AccountInfo.EMPTY,
                accountToken = "",
                chatUnreadCount = 0,
                complaintMessages = emptyList(),
                complaintPage = 0,
                complaintHasMore = true,
                ledgerEntries = emptyList(),
                ledgerLoaded = false,
                checkoutUrl = null,
                checkoutOrderNumber = null,
                billingBusy = false,
                billingMessage = null,
            )
        }
    }

    fun dismissSessionExpired() {
        _state.update { it.copy(sessionExpired = false) }
    }

    /** Run the startup link again (both "Restart Link" on the home page and retry on the startup page will be used). */
    fun refresh() {
        hideModeRefreshApplied = false
        bootstrapJob?.cancel()
        startupBasicInfoJob?.cancel()
        guestPollingJob?.cancel()
        guestPollingJob = null
        feedCache.clear()
        bootstrapJob = viewModelScope.launch { runBootstrap() }
    }

    // -------------------------------------------------------------------------- Home page

    /** Notice jump: always request the template list type carried by the message. */
    fun openCategoryFromNotice(categoryType: Long) {
        if (categoryType <= 0L) return
        feedCache.remove(categoryType)
        _state.update {
            it.copy(
                selectedCategoryType = categoryType,
                homeFeed = HomeFeed.EMPTY,
                feedLoading = true,
                feedError = null,
            )
        }
        viewModelScope.launch { loadFeedInternal(categoryType, force = true) }
    }

    /** Notice jump: request the list type, then open the first template detail. */
    fun openNoticeTemplate(
        categoryType: Long,
        onOpen: (TemplateCard) -> Unit,
        onMissing: () -> Unit,
    ) {
        if (categoryType <= 0L) {
            onMissing()
            return
        }
        viewModelScope.launch {
            when (val result = container.homeRepository.loadFirstTemplate(categoryType)) {
                is ApiResult.Success -> result.value?.let(onOpen) ?: onMissing()
                is ApiResult.Failure -> onMissing()
            }
        }
    }

    /** Bottom tab (Hot/Video/Photo) to switch categories. */
    fun selectCategory(categoryType: Long) {
        val current = _state.value
        if (current.selectedCategoryType == categoryType &&
            (current.feedLoading || current.homeFeed.sections.isNotEmpty())
        ) {
            return
        }
        val cached = feedCache[categoryType]
        _state.update {
            it.copy(
                selectedCategoryType = categoryType,
                homeFeed = cached ?: HomeFeed.EMPTY,
                feedLoading = cached == null,
                feedError = null,
            )
        }
        trackShownTab(categoryType)
        viewModelScope.launch { loadFeedInternal(categoryType) }
    }

    // --------------------------------------------------------------------- Tutorials

    private fun readSeenTutorialTypes(): Set<Long> =
        tutorialPrefs.getStringSet(SEEN_TUTORIAL_TYPES, emptySet()).orEmpty()
            .mapNotNull { it.toLongOrNull() }
            .toSet()

    fun loadTutorials(force: Boolean = false) {
        if (tutorialsLoading) return
        if (!force && _state.value.tutorials.isNotEmpty()) return
        tutorialsLoading = true
        viewModelScope.launch {
            when (val result = container.tutorialRepository.load()) {
                is ApiResult.Success -> _state.update { it.copy(tutorials = result.value) }
                is ApiResult.Failure -> Unit
            }
            tutorialsLoading = false
        }
    }

    fun markTutorialSeen(tutorialType: Long) {
        if (tutorialType <= 0L) return
        val seen = _state.value.seenTutorialTypes + tutorialType
        tutorialPrefs.edit()
            .putStringSet(SEEN_TUTORIAL_TYPES, seen.map { it.toString() }.toSet())
            .apply()
        _state.update { it.copy(seenTutorialTypes = seen) }
    }

    // --------------------------------------------------------------------- Generation

    // --------------------------------------------------------------------- My Works

    fun loadWorks(force: Boolean = false) {
        if (!_state.value.signedIn) return
        val current = _state.value
        if (current.worksLoading || current.worksLoadingMore || current.worksRefreshing) return
        if (!force && (current.works.isNotEmpty() || current.runningWorks.isNotEmpty())) return
        if (force && (current.works.isNotEmpty() || current.runningWorks.isNotEmpty())) {
            refreshWorks()
            return
        }
        viewModelScope.launch {
            val generation = feedLoadGeneration
            _state.update { it.copy(worksLoading = true, worksError = null) }
            when (
                val result = container.workRepository.history(
                    page = 1,
                    size = HISTORY_FETCH_SIZE,
                )
            ) {
                is ApiResult.Success -> {
                    if (generation != feedLoadGeneration || !_state.value.signedIn) return@launch
                    _state.update { latest ->
                        val merged = result.value.distinctBy { work -> work.orderId }
                        val completed = merged.filter { work -> work.status == 2L }
                        latest.copy(
                            works = completed.take(WORKS_PAGE_SIZE),
                            pendingCompletedWorks = completed.drop(WORKS_PAGE_SIZE),
                            runningWorks = merged.filter { work -> work.isRunningWork() },
                            worksLoading = false,
                            worksPage = 1,
                            worksHasMore = result.value.size >= HISTORY_FETCH_SIZE ||
                                completed.size > WORKS_PAGE_SIZE,
                            runningWorksPage = 1,
                            runningWorksHasMore = result.value.size >= HISTORY_FETCH_SIZE,
                            worksError = null,
                        )
                    }
                }

                is ApiResult.Failure -> {
                    if (generation != feedLoadGeneration) return@launch
                    _state.update {
                        it.copy(worksLoading = false, worksError = result.message)
                    }
                }
            }
        }
    }

    /**
     * Pull-to-refresh only requests page 1. More pages are fetched by loadMoreWorks when
     * the active list reaches the bottom.
     */
    fun refreshWorks(inProgress: Boolean? = null) {
        val current = _state.value
        if (!current.signedIn) return
        if (current.worksLoading || current.worksLoadingMore || current.worksRefreshing) return
        viewModelScope.launch {
            val generation = feedLoadGeneration
            _state.update { it.copy(worksRefreshing = true, worksError = null) }
            val pageSize = HISTORY_FETCH_SIZE
            val result = container.workRepository.history(page = 1, size = pageSize)
            if (generation != feedLoadGeneration || !_state.value.signedIn) return@launch
            when (result) {
                is ApiResult.Success -> _state.update { latest ->
                    val incoming = result.value.distinctBy { work -> work.orderId }
                    val hasMore = result.value.size >= pageSize
                    val completed = incoming.filter { work -> work.status == 2L }
                    when (inProgress) {
                        true -> latest.copy(
                            runningWorks = mergeRunningWorks(incoming, latest.runningWorks),
                            runningWorksPage = 1,
                            runningWorksHasMore = hasMore,
                            worksRefreshing = false,
                            worksError = null,
                        )

                        false -> latest.copy(
                            works = completed.take(WORKS_PAGE_SIZE),
                            pendingCompletedWorks = completed.drop(WORKS_PAGE_SIZE),
                            worksPage = 1,
                            worksHasMore = hasMore || completed.size > WORKS_PAGE_SIZE,
                            worksRefreshing = false,
                            worksError = null,
                        )

                        null -> latest.copy(
                            works = completed.take(WORKS_PAGE_SIZE),
                            pendingCompletedWorks = completed.drop(WORKS_PAGE_SIZE),
                            runningWorks = mergeRunningWorks(incoming, latest.runningWorks),
                            worksPage = 1,
                            worksHasMore = hasMore || completed.size > WORKS_PAGE_SIZE,
                            runningWorksPage = 1,
                            runningWorksHasMore = hasMore,
                            worksRefreshing = false,
                            worksError = null,
                        )
                    }
                }

                is ApiResult.Failure -> {
                    if (generation != feedLoadGeneration) return@launch
                    _state.update {
                        it.copy(worksRefreshing = false, worksError = result.message)
                    }
                }
            }
        }
    }

    /** Pull-up pagination for the active tab: fetch the next page only when requested. */
    fun loadMoreWorks(inProgress: Boolean = false) {
        val current = _state.value
        if (!current.signedIn) return
        val page = if (inProgress) current.runningWorksPage else current.worksPage
        val hasMore = if (inProgress) {
            current.runningWorksHasMore
        } else {
            current.worksHasMore
        }
        if (!hasMore ||
            current.worksLoading ||
            current.worksLoadingMore ||
            current.worksRefreshing ||
            page < 1
        ) {
            return
        }
        if (!inProgress && current.pendingCompletedWorks.isNotEmpty()) {
            val batch = current.pendingCompletedWorks.take(WORKS_PAGE_SIZE)
            val remaining = current.pendingCompletedWorks.drop(batch.size)
            val generation = feedLoadGeneration
            viewModelScope.launch {
                _state.update { it.copy(worksLoadingMore = true, worksError = null) }
                delay(200L)
                if (generation != feedLoadGeneration || !_state.value.signedIn) return@launch
                _state.update { latest ->
                    latest.copy(
                        works = (latest.works + batch).distinctBy { work -> work.orderId },
                        pendingCompletedWorks = remaining,
                        worksHasMore = remaining.isNotEmpty() || latest.worksHasMore,
                        worksLoadingMore = false,
                        worksError = null,
                    )
                }
            }
            return
        }
        val pageSize = HISTORY_FETCH_SIZE
        val nextPage = page + 1
        viewModelScope.launch {
            val generation = feedLoadGeneration
            _state.update { it.copy(worksLoadingMore = true, worksError = null) }
            val result = container.workRepository.history(page = nextPage, size = pageSize)
            if (generation != feedLoadGeneration || !_state.value.signedIn) return@launch
            when (result) {
                is ApiResult.Success -> _state.update { latest ->
                    val hasMorePage = result.value.size >= pageSize
                    if (inProgress) {
                        val merged = (latest.runningWorks + result.value)
                            .distinctBy { work -> work.orderId }
                            .filter { work -> work.isRunningWork() }
                        latest.copy(
                            runningWorks = merged,
                            runningWorksPage = nextPage,
                            runningWorksHasMore = hasMorePage,
                            worksLoadingMore = false,
                            worksError = null,
                        )
                    } else {
                        val merged = (latest.works + result.value)
                            .distinctBy { work -> work.orderId }
                            .filter { work -> work.status == 2L }
                        latest.copy(
                            works = merged,
                            worksPage = nextPage,
                            worksHasMore = hasMorePage,
                            worksLoadingMore = false,
                            worksError = null,
                        )
                    }
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(worksLoadingMore = false, worksError = result.message)
                }
            }
        }
    }

    private fun mergeRunningWorks(
        incoming: List<WorkItem>,
        existing: List<WorkItem>,
    ): List<WorkItem> = (incoming + existing)
        .groupBy { work -> work.orderId }
        .values
        .map { group ->
            val latest = group.first()
            latest.copy(progress = group.maxOf { work -> work.progress })
        }
        .filter { work -> work.isRunningWork() }

    private fun WorkItem.isRunningWork(): Boolean =
        status != 2L && status != 3L

    /** Poll server In Progress tasks so their gauges do not stay at a stale value. */
    fun refreshRunningWorksProgress() {
        if (runningWorksPollJob?.isActive == true) return
        val current = _state.value.runningWorks
        if (current.isEmpty()) return
        val generation = feedLoadGeneration
        runningWorksPollJob = viewModelScope.launch {
            var completed = false
            val updated = mutableListOf<WorkItem>()
            for (work in current) {
                val snapshot = when (
                    val result = container.generationRepository.taskStatus(work.orderId)
                ) {
                    is ApiResult.Success -> result.value
                    is ApiResult.Failure -> null
                }
                val status = snapshot?.status ?: work.status
                if (status == 2L) {
                    completed = true
                    continue
                }
                if (status == 3L) continue
                val progress = when (status) {
                    1L -> 0.55f
                    4L -> 0.7f
                    5L -> 0.4f
                    else -> 0.2f
                }
                updated += work.copy(
                    status = status,
                    progress = maxOf(work.progress, progress),
                )
            }
            if (generation != feedLoadGeneration || !_state.value.signedIn) return@launch
            _state.update { it.copy(runningWorks = updated) }
            if (completed) loadWorks(force = true)
        }
    }

    fun deleteWork(orderId: String, onDone: (Boolean) -> Unit) {
        if (orderId.isBlank()) {
            onDone(false)
            return
        }
        viewModelScope.launch {
            when (val result = container.workRepository.delete(orderId)) {
                is ApiResult.Success -> {
                    _state.update { state ->
                        state.copy(
                            works = state.works.filterNot { it.orderId == orderId },
                            runningWorks = state.runningWorks.filterNot { it.orderId == orderId },
                        )
                    }
                    onDone(true)
                }

                is ApiResult.Failure -> {
                    showKreaToast(getApplication(), result.message, long = true)
                    onDone(false)
                }
            }
        }
    }

    /** Reload the account (balance and total_recharge_amount) without touching the current page. */
    fun refreshAccountInfo() {
        viewModelScope.launch { reloadAccountInfo() }
    }

    /** Reload basic config after the network returns so event upload can start. */
    fun reloadBasicInfo() {
        viewModelScope.launch {
            when (val result = container.configRepository.loadBasicInfo()) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        basicInfo = result.value,
                        basicInfoLoaded = true,
                        loginMethods = result.value.loginMethods,
                    )
                }
                is ApiResult.Failure -> Unit
            }
        }
    }

    private suspend fun reloadAccountInfo() {
        if (!container.session.state.value.signedIn) return
        val generation = feedLoadGeneration
        val token = container.session.state.value.authorization
        when (val result = container.accountRepository.loadAccountInfo()) {
            is ApiResult.Success -> {
                // Delete/sign-out can finish while this request is in flight. Do not put that balance back.
                if (!accountStillCurrent(generation, token)) return
                _state.update { it.copy(account = result.value, accountToken = token) }
            }
            is ApiResult.Failure -> Unit
        }
    }

    /** The login that started this account request is still the one on screen. */
    private fun accountStillCurrent(generation: Int, token: String): Boolean {
        if (generation != feedLoadGeneration) return false
        val session = container.session.state.value
        return session.signedIn && token.isNotBlank() && session.authorization == token
    }

    /** Upload reference photos, create a task, then poll until it settles. */
    fun startGeneration(
        card: TemplateCard,
        photos: List<Uri>,
        modelIndex: Int,
        onError: (String) -> Unit,
        onInsufficientCredits: (required: Double) -> Unit = {},
    ) {
        if (_state.value.generationSubmitting) return
        val needed = card.requiredPhotos
        if (photos.size < needed) {
            onError("Select $needed photo(s) first.")
            return
        }
        val quote = card.quotedCost(modelIndex)
        val balance = _state.value.account.balance
        if (quote > balance) {
            onInsufficientCredits(quote)
            return
        }
        generationJob?.cancel()
        _state.update {
            it.copy(
                generationSubmitting = true,
                generationUploadPercent = if (photos.isEmpty()) 100 else 0,
                generation = null,
            )
        }
        generationJob = viewModelScope.launch {
            if (photos.isNotEmpty()) container.eventJournal.add("tmup", card.id)
            val uploads = mutableListOf<String>()
            for ((index, uri) in photos.withIndex()) {
                val format = photoFormat(uri)
                when (val result = container.generationRepository.uploadImage(uri)) {
                    is ApiResult.Success -> {
                        uploads += result.value
                        container.eventJournal.add("tmur", card.id, format, index + 1, 0)
                    }
                    is ApiResult.Failure -> {
                        container.eventJournal.add("tmur", card.id, format, index + 1, -1, result.message)
                        _state.update {
                            it.copy(generationSubmitting = false, generationUploadPercent = null)
                        }
                        onError(result.message)
                        return@launch
                    }
                }
                val percent = if (photos.isEmpty()) 100 else ((index + 1) * 100) / photos.size
                _state.update { it.copy(generationUploadPercent = percent) }
            }
            android.util.Log.d("KreaGeneration", "uploaded=${uploads.size}; creating task")
            container.eventJournal.add("tmcts", card.id)
            when (val created = container.generationRepository.createTask(
                card = card,
                imageUrls = uploads,
                modelIndex = modelIndex,
            )) {
                is ApiResult.Success -> {
                    container.eventJournal.add("tmctr", card.id, "s", created.value)
                    container.eventJournal.add("tmadt")
                    _state.update {
                        it.copy(
                            generationSubmitting = false,
                            generationUploadPercent = null,
                            generation = GenerationState(
                                taskId = created.value,
                                templateId = card.id,
                                title = card.name,
                                progress = 0.08f,
                                label = "Queued",
                                cover = card.imageUrl,
                                pollIntervalSec = card.pollIntervalSec,
                            ),
                        )
                    }
                    viewModelScope.launch { refreshAccountInfo() }
                    pollGeneration(created.value, card)
                }

                is ApiResult.Failure -> {
                    container.eventJournal.add("tmctr", card.id, "f", "", created.message)
                    android.util.Log.d(
                        "KreaGeneration",
                        "create failed status=${created.status} message=${created.message}",
                    )
                    _state.update {
                        it.copy(generationSubmitting = false, generationUploadPercent = null)
                    }
                    val lower = created.message.lowercase()
                    if (lower.contains("insufficient") ||
                        lower.contains("not enough") ||
                        lower.contains("balance") ||
                        lower.contains("credit")
                    ) {
                        onInsufficientCredits(quote)
                    } else {
                        onError(created.message)
                    }
                }
            }
        }
    }

    private suspend fun pollGeneration(taskId: String, card: TemplateCard) {
        delay(card.pollStartSec.coerceAtLeast(1L) * 1_000L)
        while (true) {
            val current = _state.value.generation
            if (current == null || current.taskId != taskId) return
            when (val result = container.generationRepository.taskStatus(taskId)) {
                is ApiResult.Success -> {
                    val snapshot = result.value
                    val media = snapshot.videos + snapshot.images
                    val progress = when (snapshot.status) {
                        2L -> 1f
                        3L -> current.progress
                        1L -> 0.55f
                        4L -> 0.7f
                        5L -> 0.4f
                        else -> 0.2f
                    }
                    val label = when (snapshot.status) {
                        2L -> "Done"
                        3L -> "Failed"
                        1L -> "Processing"
                        4L -> "In progress"
                        5L -> "Regenerating"
                        else -> "Queued"
                    }
                    _state.update {
                        val state = it.generation
                        if (state?.taskId != taskId) it else it.copy(
                            generation = state.copy(
                                progress = progress,
                                label = label,
                                finished = snapshot.finished,
                                failed = snapshot.failed,
                                media = media,
                                video = snapshot.videos.isNotEmpty(),
                                message = snapshot.message,
                            ),
                        )
                    }
                    if (snapshot.finished || snapshot.failed) {
                        if (_state.value.generation?.foreground == false) {
                            _backgroundGenerationToasts.tryEmit(
                                if (snapshot.finished) "Work created" else "Generation failed",
                            )
                        }
                        if (snapshot.finished) viewModelScope.launch { refreshAccountInfo() }
                        return
                    }
                }

                is ApiResult.Failure -> Unit
            }
            delay(card.pollIntervalSec.coerceAtLeast(3L) * 1_000L)
        }
    }

    fun sendGenerationToBackground() {
        val generation = _state.value.generation ?: return
        val backgroundWork = WorkItem(
            orderId = generation.taskId,
            title = generation.title.ifBlank { "Work" },
            cover = generation.cover.ifBlank {
                generation.media.firstOrNull().orEmpty()
            },
            media = generation.media,
            video = generation.video,
            status = 1L,
            createdAt = generation.startedAt,
            templateId = generation.templateId,
            progress = generation.progress,
        )
        _state.update { state ->
            state.copy(
                generation = state.generation?.copy(foreground = false),
                // Keep the task locally as well as refreshing the server; starting another
                // generation replaces the single generation slot but must not hide this one.
                runningWorks = (listOf(backgroundWork) + state.runningWorks)
                    .distinctBy { work -> work.orderId },
            )
        }
        refreshWorks(inProgress = true)
    }

    fun showGenerationProgress() {
        _state.update { state ->
            state.copy(generation = state.generation?.copy(foreground = true))
        }
    }

    fun dismissGeneration() {
        generationJob?.cancel()
        generationJob = null
        _state.update { it.copy(generation = null, generationSubmitting = false, generationUploadPercent = null) }
    }

    /** Report a template from its detail page. */
    fun reportTemplate(
        templateId: Long,
        type: Long,
        content: String,
        onResult: (Boolean, String?) -> Unit,
    ) {
        viewModelScope.launch {
            when (val result = container.homeRepository.reportTemplate(templateId, type, content)) {
                is ApiResult.Success -> onResult(true, null)
                is ApiResult.Failure -> onResult(false, result.message)
            }
        }
    }

    fun loadComplaintReasons(onResult: (List<ComplaintReason>, String?) -> Unit) {
        viewModelScope.launch {
            when (val result = container.complaintRepository.loadComplaintReasons()) {
                is ApiResult.Success -> onResult(result.value, null)
                is ApiResult.Failure -> onResult(emptyList(), result.message)
            }
        }
    }

    fun checkOrderComplaint(
        orderId: String,
        onResult: (OrderComplaintStatus?, String?) -> Unit,
    ) {
        viewModelScope.launch {
            when (val result = container.complaintRepository.loadOrderComplaintStatus(orderId)) {
                is ApiResult.Success -> onResult(result.value, null)
                is ApiResult.Failure -> onResult(null, result.message)
            }
        }
    }

    fun submitOrderComplaint(
        orderId: String,
        type: Long,
        content: String,
        onResult: (Boolean, String?) -> Unit,
    ) {
        viewModelScope.launch {
            when (val result = container.complaintRepository.submitOrderComplaint(
                orderId = orderId,
                type = type,
                content = content,
            )) {
                is ApiResult.Success -> {
                    if (result.value) onResult(true, null)
                    else onResult(false, "Feedback could not be submitted.")
                }
                is ApiResult.Failure -> onResult(false, result.message)
            }
        }
    }

    fun refreshFeed() {
        viewModelScope.launch {
            if (stopHomeLoadWhenOffline()) return@launch
            if (_state.value.homeTabs.isEmpty()) reloadHomeFromLayout()
            else loadFeedInternal(_state.value.selectedCategoryType, force = true)
        }
    }

    /** Network returned and this launch still has no list from the layout API. */
    fun reloadHomeAfterReconnect() {
        val state = _state.value
        val needsList = state.homeTabs.isEmpty() ||
            (state.feedError != null && state.homeFeed.sections.isEmpty())
        if (!needsList) return
        if (state.bootstrapping) {
            homeReloadWhenReady = true
            return
        }
        viewModelScope.launch {
            if (_state.value.homeTabs.isEmpty()) reloadHomeFromLayout()
            else loadFeedInternal(_state.value.selectedCategoryType, force = true)
        }
    }

    /**
     * No working network: do not send the home request. Show the existing network dialog
     * and leave the error card with Retry instead of a spinner.
     * Returns true when the caller should stop.
     */
    private fun stopHomeLoadWhenOffline(): Boolean {
        if (hasWorkingNetwork(getApplication())) return false
        NetworkErrorNotifier.report(force = true)
        _state.update { state ->
            state.copy(
                feedLoading = false,
                feedError = if (state.homeFeed.sections.isEmpty()) {
                    "No internet connection. Please check your network and try again."
                } else {
                    state.feedError
                },
            )
        }
        return true
    }

    private fun finishBootstrapOffline() {
        stopHomeLoadWhenOffline()
        if (!container.session.guestPollRefresh() || container.session.guestLocalMode() == 1) {
            container.eventJournal.noteGuestSkipped()
        }
        _state.update { it.copy(bootstrapping = false, bootReady = true, stage = "Ready") }
    }

    private suspend fun reloadHomeFromLayout() {
        if (stopHomeLoadWhenOffline()) return
        val layout = when (val result = loadLayoutTracked()) {
            is ApiResult.Success -> result.value.takeIf { it.hasApiTabs() }
            is ApiResult.Failure -> {
                _state.update {
                    it.copy(feedLoading = false, feedError = result.message, homeFeed = HomeFeed.EMPTY)
                }
                null
            }
        } ?: return
        container.homeCache.writeLayout(layout)
        val selected = layout.tabs.first().categoryType
        _state.update {
            it.copy(
                homeTabs = layout.tabs,
                selectedCategoryType = selected,
                homeFeed = HomeFeed.EMPTY,
                feedLoading = true,
                feedError = null,
            )
        }
        trackShownTab(selected, force = true)
        loadFeedInternal(selected, force = true)
        prefetchRemainingFeeds(layout.tabs, selected)
    }

    // -------------------------------------------------------------------------- Billing

    /**
     * Load channels, then packages for the selected channel. Google Pay and external checkout have separate
     * recharge configurations; packages are refetched for the active channel on every switch.
     */
    fun openRecharge(reportEntry: Boolean = true, fromRetry: Boolean = false) {
        if (fromRetry && !hasWorkingNetwork(getApplication())) {
            NetworkErrorNotifier.report(force = true)
            return
        }
        if (!fromRetry) {
            rechargeAwaitingNetwork = !hasWorkingNetwork(getApplication())
        }
        if (reportEntry) {
            container.eventJournal.add("pche", container.eventJournal.takeRechargeSource())
        }
        // Always restart the load: an interrupted/cancelled previous request must not leave
        // billingLoading stuck and swallow every later Recharge tap.
        rechargePackagesCache.clear()
        packageLoadJob?.cancel()
        packageLoadJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    billingLoading = true,
                    // The initial channel/package fetch uses the full-page loader; the small
                    // inline spinner is reserved for a channel switch.
                    packagesLoading = false,
                    packagesError = false,
                    billingMessage = null,
                    billingBusy = false,
                    paymentChannels = emptyList(),
                    creditPackages = emptyList(),
                    selectedPackageId = null,
                )
            }
            val channelsResult = container.billingRepository.loadChannels(notifyNetworkError = false)
            when (channelsResult) {
                is ApiResult.Success -> container.eventJournal.add("pcs", channelsResult.value.size)
                is ApiResult.Failure -> container.eventJournal.add("pcs", -1, channelsResult.message)
            }
            val channelsFailed = channelsResult is ApiResult.Failure
            val channels = when (channelsResult) {
                is ApiResult.Success -> channelsResult.value
                is ApiResult.Failure -> emptyList()
            }.ifEmpty {
                // A single Google channel is also the fallback when the endpoint fails.
                listOf(BillingFallback.channels.first { it.type == 0L })
            }
            // Every page entry defaults to the first displayed payment method.
            val channelType = channels.firstOrNull()?.type ?: 0L
            _state.update {
                it.copy(
                    paymentChannels = channels,
                    selectedChannelType = channelType,
                    channelsError = channelsFailed,
                )
            }
            when (val result = container.billingRepository.loadPackages(channelType, notifyNetworkError = false)) {
                is ApiResult.Success -> {
                    container.eventJournal.add("pps", result.value.size)
                    result.value.firstOrNull()?.id?.let { container.eventJournal.add("pcc", it) }
                    rechargePackagesCache[channelType] = result.value
                    if (!channelsFailed) rechargeAwaitingNetwork = false
                    _state.update {
                        it.copy(
                            creditPackages = result.value,
                            selectedPackageId = result.value.firstOrNull()?.id,
                            billingLoading = false,
                        packagesLoading = false,
                        packagesError = false,
                            billingMessage = if (result.value.isEmpty()) {
                                "No packages are available for this payment method."
                            } else {
                                null
                            },
                        )
                    }
                }

                is ApiResult.Failure -> {
                    container.eventJournal.add("pps", -1, result.message)
                    _state.update {
                    it.copy(
                        creditPackages = emptyList(),
                        selectedPackageId = null,
                        billingLoading = false,
                        packagesLoading = false,
                        packagesError = true,
                        billingMessage = null,
                    )
                }
                }
            }
        }
    }

    fun selectCreditPackage(packageId: Long) {
        _state.update { it.copy(selectedPackageId = packageId, billingMessage = null) }
        container.eventJournal.add("pcc", packageId)
    }

    fun dismissRechargeSuccess() {
        _state.update { it.copy(rechargeSuccess = false) }
    }

    fun dismissRechargeFailure() {
        _state.update { it.copy(rechargeFailureMessage = null) }
    }

    fun dismissWorksError() {
        _state.update { it.copy(worksError = null) }
    }

    /** Switching wallet uses the page-session cache; only an uncached channel hits the network. */
    fun selectPaymentChannel(channelType: Long) {
        val current = _state.value
        if (current.paymentChannels.none { it.type == channelType }) return
        if (current.billingLoading) return
        if (current.selectedChannelType == channelType) return
        val cached = rechargePackagesCache[channelType]
        if (cached != null) {
            packageLoadJob?.cancel()
            _state.update {
                it.copy(
                    selectedChannelType = channelType,
                    selectedPackageId = cached.firstOrNull()?.id,
                    creditPackages = cached,
                    packagesLoading = false,
                    packagesError = false,
                    billingMessage = null,
                )
            }
            return
        }
        loadChannelPackages(channelType, force = true)
    }

    /** Drop the page-session cache when leaving Recharge. */
    /** Leaving or re-entering Recharge: drop the cached packages and any leftover footer message. */
    fun clearRechargeCache() {
        rechargePackagesCache.clear()
        if (_state.value.billingMessage != null) {
            _state.update { it.copy(billingMessage = null) }
        }
    }

    private fun loadChannelPackages(channelType: Long, force: Boolean) {
        val current = _state.value
        if (current.billingLoading) return
        if (current.paymentChannels.none { it.type == channelType }) return
        if (!force && current.selectedChannelType == channelType) return
        packageLoadJob?.cancel()
        _state.update {
            it.copy(
                selectedChannelType = channelType,
                selectedPackageId = null,
                creditPackages = emptyList(),
                packagesLoading = true,
                packagesError = false,
                billingMessage = null,
            )
        }
        packageLoadJob = viewModelScope.launch {
            when (val result = container.billingRepository.loadPackages(channelType, notifyNetworkError = false)) {
                is ApiResult.Success -> {
                    container.eventJournal.add("pps", result.value.size)
                    result.value.firstOrNull()?.id?.let { container.eventJournal.add("pcc", it) }
                    rechargePackagesCache[channelType] = result.value
                    _state.update { latest ->
                        if (latest.selectedChannelType != channelType) {
                            latest
                        } else {
                            latest.copy(
                                creditPackages = result.value,
                            selectedPackageId = result.value.firstOrNull()?.id,
                            packagesLoading = false,
                            packagesError = false,
                                billingMessage = if (result.value.isEmpty()) {
                                    "No packages are available for this payment method."
                                } else {
                                    null
                                },
                            )
                        }
                    }
                }

                is ApiResult.Failure -> {
                    container.eventJournal.add("pps", -1, result.message)
                    _state.update { latest ->
                    if (latest.selectedChannelType != channelType) {
                        latest
                    } else {
                        latest.copy(
                            creditPackages = emptyList(),
                            selectedPackageId = null,
                            packagesLoading = false,
                            packagesError = true,
                            billingMessage = result.message,
                        )
                    }
                }
                }
            }
        }
    }

    /**
     * Offline entry only. After the network returns, run the channel Retry once:
     * it reloads payment channels and packages. Success and failure use the same
     * page state as a tap on Retry. The Retry actions themselves are unchanged.
     */
    fun refreshRechargeAfterReconnect() {
        if (!rechargeSurfaceVisible || !rechargeAwaitingNetwork) return
        if (!hasWorkingNetwork(getApplication())) return
        rechargeAwaitingNetwork = false
        openRecharge(reportEntry = false, fromRetry = true)
    }

    fun setRechargeSurfaceVisible(visible: Boolean) {
        rechargeSurfaceVisible = visible
    }

    fun retryPackages() {
        val channelType = _state.value.selectedChannelType ?: return
        if (_state.value.billingLoading || _state.value.packagesLoading) return
        if (!hasWorkingNetwork(getApplication())) {
            NetworkErrorNotifier.report(force = true)
            return
        }
        loadChannelPackages(channelType, force = true)
    }

    fun purchaseCredits() {
        val current = _state.value
        val packageId = current.selectedPackageId ?: return
        val channelType = current.selectedChannelType ?: return
        if (current.billingBusy) return
        if (current.paymentChannels.none { it.type == channelType }) {
            _state.update { it.copy(billingMessage = "Please select a valid payment method.") }
            return
        }
        val priceText = formatMoney(current.creditPackages.firstOrNull { it.id == packageId }?.price ?: 0.0)
        payChannel = channelType
        payProductId = packageId
        payAmount = priceText
        container.eventJournal.add("pc", channelType)
        viewModelScope.launch {
            _state.update { it.copy(billingBusy = true, billingMessage = null) }
            container.eventJournal.add("cd", channelType, packageId, priceText)
            val cardCheckout = channelType == CARD_CHANNEL
            when (val result = container.billingRepository.createOrder(
                packageId = packageId,
                successUrl = CheckoutLinks.SUCCESS.takeIf { cardCheckout },
                cancelUrl = CheckoutLinks.CANCEL.takeIf { cardCheckout },
            )) {
                is ApiResult.Success -> {
                    container.eventJournal.add("cds", channelType, packageId, priceText)
                    val order = result.value
                    val checkoutUrl = extractCheckoutUrl(order.paymentPayload)
                    if (channelType == GOOGLE_CHANNEL) {
                        val productPayload = order.paymentPayload.trim()
                        if (productPayload.isNotBlank()) {
                            pendingPlayOrder = order.orderNumber
                            PlayBillingStore.saveOrder(getApplication(), order.orderNumber)
                            _state.update {
                                it.copy(
                                    billingBusy = false,
                                    billingMessage = null,
                                    playProductPayload = productPayload,
                                    playOrderNumber = order.orderNumber,
                                )
                            }
                        } else {
                            container.eventJournal.add(
                                "pf",
                                channelType,
                                "f4",
                                packageId,
                                priceText,
                                "This package has no Google Play product configured.",
                            )
                            _state.update {
                                it.copy(
                                    billingBusy = false,
                                    billingMessage = "This package has no Google Play product configured.",
                                )
                            }
                        }
                    } else if (channelType == CARD_CHANNEL && !checkoutUrl.isNullOrBlank()) {
                        CheckoutOrderStore.saveOrder(
                            getApplication(),
                            order.orderNumber,
                            channelType,
                            packageId,
                            priceText,
                        )
                        _state.update {
                            it.copy(
                                billingBusy = false,
                                billingMessage = null,
                                checkoutUrl = checkoutUrl,
                                checkoutOrderNumber = order.orderNumber,
                            )
                        }
                    } else if (channelType == CARD_CHANNEL && order.paymentPayload.contains("clientSecret")) {
                        container.eventJournal.add(
                            "pf",
                            channelType,
                            "f4",
                            packageId,
                            priceText,
                            "Card checkout is not available for this order.",
                        )
                        _state.update {
                            it.copy(
                                billingBusy = false,
                                billingMessage = "Card checkout is not available for this order. Please try another package.",
                            )
                        }
                    } else {
                        _state.update {
                            it.copy(
                                billingBusy = false,
                                billingMessage = if (order.orderNumber.isBlank()) {
                                    "Order created. Complete the payment in the selected wallet."
                                } else {
                                    "Order ${order.orderNumber} created."
                                },
                            )
                        }
                    }
                }

                is ApiResult.Failure -> {
                    container.eventJournal.add("cdf", channelType, packageId, priceText, result.message)
                    _state.update {
                    it.copy(billingBusy = false, billingMessage = result.message)
                }
                }
            }
        }
    }

    /** Consumed by the UI after launching the Google Play purchase sheet. */
    fun consumePlayCheckout() {
        _state.update { it.copy(playProductPayload = null, playOrderNumber = null) }
    }

    fun onPlayMessage(message: String) {
        _state.update { it.copy(billingBusy = false, billingMessage = message) }
    }

    /**
     * Delayed (pending) Google Play payment: Play says the money arrives later, so there is nothing
     * to verify yet. A platform toast is used because it survives the Play sheet closing, unlike a
     * custom-view toast tied to a window that is being torn down.
     *
     * Announced once per purchase token: the billing callback, the Recharge re-query and the
     * foreground check all report the same purchase, and used to stack duplicate toasts.
     */
    fun onPlayPurchasePending(purchaseToken: String) {
        if (purchaseToken.isBlank()) return
        if (!announcedPendingTokens.add(purchaseToken)) return
        _state.update { it.copy(billingBusy = false) }
        toastPlatform(PLAY_PENDING_MESSAGE)
    }

    /**
     * A delayed Play payment has been credited. Only announced for a purchase that was previously
     * seen pending, so a plain immediate payment keeps its usual success dialog.
     */
    private fun announceDelayedPaymentSettled(purchaseToken: String, orderId: String) {
        val wasPending = purchaseToken.isNotBlank() && announcedPendingTokens.contains(purchaseToken)
        if (!wasPending) return
        if (orderId.isNotBlank() && !settledDelayedOrders.add(orderId)) return
        toastPlatform(DELAYED_SETTLED_MESSAGE)
    }

    private fun toastPlatform(message: String) {
        // A platform toast renders above the Activity even while Play's sheet closes.
        val show = {
            android.widget.Toast.makeText(
                getApplication(),
                message,
                android.widget.Toast.LENGTH_LONG,
            ).show()
        }
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            show()
        } else {
            android.os.Handler(android.os.Looper.getMainLooper()).post(show)
        }
    }

    /**
     * Verify a Play purchase with `/verifyRechargeOrder`, then start polling the order status.
     * [onDone] is called with true only after the backend accepts the purchase, so the caller
     * can safely consume/acknowledge it in Google Play.
     */
    fun verifyPlayPurchase(
        purchaseJson: String,
        orderId: String = "",
        silent: Boolean = false,
        purchaseToken: String = "",
        onDone: (Boolean) -> Unit = {},
    ) {
        val resolvedOrderId = orderId.ifBlank {
            pendingPlayOrder.ifBlank { PlayBillingStore.readOrder(getApplication()) }
        }
        if (resolvedOrderId.isBlank() || purchaseJson.isBlank()) {
            if (!silent) {
                _state.update {
                    it.copy(
                        billingBusy = false,
                        billingMessage = null,
                        rechargeVerifying = false,
                        rechargeFailureMessage = "Purchase could not be verified.",
                    )
                }
            }
            onDone(false)
            return
        }
        pendingPlayOrder = resolvedOrderId
        viewModelScope.launch {
            if (!silent) {
                _state.update { it.copy(billingBusy = true, billingMessage = null) }
            }
            container.eventJournal.trackRechargeCheckStart(GOOGLE_CHANNEL, resolvedOrderId)
            when (val result = container.billingRepository.verifyOrder(
                resolvedOrderId,
                purchaseJson,
                notifyNetworkError = !silent,
            )) {
                is ApiResult.Success -> {
                    if (!silent) _state.update { it.copy(billingBusy = false) }
                    if (result.value) {
                        if (silent) {
                            pollOrderInBackground(resolvedOrderId, purchaseToken)
                        } else {
                            pollCheckoutOrder(resolvedOrderId, purchaseToken)
                        }
                        onDone(true)
                    } else {
                        container.eventJournal.trackRechargeCheckResult(
                            GOOGLE_CHANNEL,
                            resolvedOrderId,
                            false,
                            "Purchase verification failed.",
                        )
                        if (!silent) {
                            _state.update {
                                it.copy(
                                    billingMessage = null,
                                    rechargeVerifying = false,
                                    rechargeFailureMessage = "Purchase verification failed.",
                                )
                            }
                        }
                        onDone(false)
                    }
                }

                is ApiResult.Failure -> {
                    container.eventJournal.trackRechargeCheckResult(
                        GOOGLE_CHANNEL,
                        resolvedOrderId,
                        false,
                        result.message,
                    )
                    if (!silent) {
                        _state.update {
                            it.copy(
                                billingBusy = false,
                                billingMessage = null,
                                rechargeVerifying = false,
                                rechargeFailureMessage = result.message,
                            )
                        }
                    }
                    onDone(false)
                }
            }
        }
    }

    /** Resume polling a verified Play order whose credit grant was interrupted by a restart. */
    fun resumePendingPlayOrder() {
        val orderId = PlayBillingStore.readOrder(getApplication())
        if (orderId.isNotBlank()) pollOrderInBackground(orderId)
    }

    private val backgroundOrderPolls = mutableMapOf<String, Job>()

    /** Google Play verification must not block the recharge page. */
    private fun pollOrderInBackground(orderId: String, purchaseToken: String = "") {
        if (orderId.isBlank() || backgroundOrderPolls[orderId]?.isActive == true) return
        backgroundOrderPolls[orderId] = viewModelScope.launch {
            container.eventJournal.trackRechargeCheckStart(payChannel, orderId)
            repeat(60) { attempt ->
                delay(if (attempt < 4) 2_000L else 4_000L)
                when (val result = container.billingRepository.queryOrderState(orderId)) {
                    is ApiResult.Success -> when (result.value.status) {
                        2L -> {
                            container.eventJournal.trackRechargeCheckResult(payChannel, orderId, true)
                            if (pendingPlayOrder == orderId) {
                                pendingPlayOrder = ""
                                PlayBillingStore.clearOrder(getApplication())
                            }
                            announceDelayedPaymentSettled(purchaseToken, orderId)
                            if (container.session.state.value.signedIn) {
                                val accountToken = container.session.state.value.authorization
                                val accountGeneration = feedLoadGeneration
                                when (val account = container.accountRepository.loadAccountInfo()) {
                                    is ApiResult.Success -> _state.update {
                                        val current = accountStillCurrent(accountGeneration, accountToken)
                                        if (!current) it.copy(
                                            billingMessage = null,
                                            rechargeVerifying = false,
                                            rechargeSuccess = true,
                                            rechargeFailureMessage = null,
                                        ) else it.copy(
                                            account = account.value,
                                            accountToken = accountToken,
                                            billingMessage = null,
                                            rechargeVerifying = false,
                                            rechargeSuccess = true,
                                            rechargeFailureMessage = null,
                                            ledgerLoaded = false,
                                            ledgerEntries = emptyList(),
                                            ledgerPage = 0,
                                            ledgerHasMore = true,
                                            ledgerLoadingMore = false,
                                            ledgerRefreshing = false,
                                        )
                                    }

                                    is ApiResult.Failure -> Unit
                                }
                            }
                            backgroundOrderPolls.remove(orderId)
                            return@launch
                        }

                        3L -> {
                            container.eventJournal.trackRechargeCheckResult(
                                payChannel,
                                orderId,
                                false,
                                "Recharge failed. The payment was not completed.",
                            )
                            if (pendingPlayOrder == orderId) {
                                pendingPlayOrder = ""
                                PlayBillingStore.clearOrder(getApplication())
                            }
                            _state.update {
                                it.copy(
                                    billingMessage = null,
                                    rechargeVerifying = false,
                                    rechargeSuccess = false,
                                    rechargeFailureMessage =
                                        "Recharge failed. The payment was not completed.",
                                )
                            }
                            backgroundOrderPolls.remove(orderId)
                            return@launch
                        }

                        else -> Unit
                    }

                    is ApiResult.Failure -> Unit
                }
            }
            backgroundOrderPolls.remove(orderId)
        }
    }

    /** External browser checkout: hide the in-app URL but keep the order for polling. */
    fun consumeCheckoutUrl() {
        _state.update { it.copy(checkoutUrl = null) }
    }

    private var lastCheckoutReturnAt = 0L

    /** The deep link is only a resume signal; the backend order status is authoritative. */
    private fun handleCheckoutReturn(raw: String) {
        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return
        val path = uri.path.orEmpty().lowercase()
        val success = path.contains("success") ||
            uri.getQueryParameter("result").equals("success", ignoreCase = true)
        val cancel = path.contains("cancel") ||
            uri.getQueryParameter("result").equals("cancel", ignoreCase = true)
        if (success) {
            lastCheckoutReturnAt = System.currentTimeMillis()
            val payment = checkoutPayment()
            payChannel = payment.channel
            payProductId = payment.productId
            payAmount = payment.amount
            container.eventJournal.add("ps", payment.channel, payment.productId, payment.amount)
            val orderId = _state.value.checkoutOrderNumber.orEmpty().ifBlank {
                CheckoutOrderStore.readOrder(getApplication())
            }
            if (orderId.isBlank()) {
                _state.update {
                    it.copy(billingMessage = "Payment completed. Please refresh the balance.")
                }
                return
            }
            startCheckoutVerification(orderId)
        } else if (cancel) {
            lastCheckoutReturnAt = System.currentTimeMillis()
            finishCheckout(false)
        }
    }

    /** Fallback when the browser returns without delivering the success deep link. */
    fun onExternalCheckoutResumed() {
        viewModelScope.launch {
            delay(800L)
            if (System.currentTimeMillis() - lastCheckoutReturnAt < 1_500L) return@launch
            val orderId = _state.value.checkoutOrderNumber.orEmpty().ifBlank {
                CheckoutOrderStore.readOrder(getApplication())
            }
            // No success deep link: the browser may be on an error/cancel page. Do not show a
            // blocking spinner; settle in the background and show the result dialog.
            if (orderId.isNotBlank()) pollOrderInBackground(orderId)
        }
    }

    private fun startCheckoutVerification(orderId: String) {
        _state.update {
            it.copy(
                checkoutUrl = null,
                checkoutOrderNumber = orderId,
                rechargeVerifying = true,
                rechargeFailureMessage = null,
                billingMessage = null,
            )
        }
        pollCheckoutOrder(orderId)
    }

    /** Called by the in-app checkout WebView when it closes normally or reports success. */
    fun finishCheckout(
        success: Boolean,
        reportCancel: Boolean = true,
        failureMessage: String? = null,
    ) {
        val orderId = _state.value.checkoutOrderNumber.orEmpty().ifBlank {
            CheckoutOrderStore.readOrder(getApplication())
        }
        val payment = checkoutPayment()
        payChannel = payment.channel
        payProductId = payment.productId
        payAmount = payment.amount
        _state.update { it.copy(checkoutUrl = null, checkoutOrderNumber = null) }
        if (!success) {
            val failure = failureMessage?.trim().orEmpty()
            if (failure.isNotBlank()) {
                container.eventJournal.add(
                    "pf",
                    payment.channel,
                    "f3",
                    payment.productId,
                    payment.amount,
                    failure,
                )
            } else if (reportCancel) {
                container.eventJournal.add(
                    "pf",
                    payment.channel,
                    "c",
                    payment.productId,
                    payment.amount,
                    "cancelled",
                )
            }
            CheckoutOrderStore.clearOrder(getApplication())
            // A cancelled checkout is a passing notice: toast it instead of leaving a message
            // pinned under the purchase button.
            _state.update {
                it.copy(
                    billingMessage = null,
                    rechargeVerifying = false,
                )
            }
            _billingToasts.tryEmit("Checkout closed.")
            return
        }
        if (orderId.isBlank()) {
            CheckoutOrderStore.clearOrder(getApplication())
            _state.update {
                it.copy(
                    billingMessage = null,
                    rechargeVerifying = false,
                    rechargeFailureMessage = "Payment received, but the order could not be verified.",
                )
            }
            return
        }
        container.eventJournal.add("ps", payChannel, payProductId, payAmount)
        _state.update {
            it.copy(
                billingMessage = null,
                rechargeVerifying = true,
                rechargeFailureMessage = null,
            )
        }
        // Immediate checkout return: show a loading overlay until the balance is refreshed, then
        // surface the success/failure dialog.
        pollCheckoutOrder(orderId)
    }

    private fun pollCheckoutOrder(orderId: String, purchaseToken: String = "") {
        checkoutPollJob?.cancel()
        checkoutPollJob = viewModelScope.launch {
            _state.update { it.copy(rechargeVerifying = true) }
            container.eventJournal.trackRechargeCheckStart(payChannel, orderId)
            repeat(60) { attempt ->
                delay(if (attempt < 4) 2_000L else 4_000L)
                when (val result = container.billingRepository.queryOrderState(orderId)) {
                    is ApiResult.Success -> when (result.value.status) {
                        2L -> {
                            container.eventJournal.trackRechargeCheckResult(payChannel, orderId, true)
                            pendingPlayOrder = ""
                            PlayBillingStore.clearOrder(getApplication())
                            CheckoutOrderStore.clearOrder(getApplication())
                            announceDelayedPaymentSettled(purchaseToken, orderId)
                            if (container.session.state.value.signedIn) {
                                val accountToken = container.session.state.value.authorization
                                val accountGeneration = feedLoadGeneration
                                when (val account = container.accountRepository.loadAccountInfo()) {
                                    is ApiResult.Success -> {
                                        if (accountStillCurrent(accountGeneration, accountToken)) {
                                            _state.update {
                                                it.copy(
                                                    account = account.value,
                                                    accountToken = accountToken,
                                                    ledgerLoaded = false,
                                                    ledgerEntries = emptyList(),
                                                    ledgerPage = 0,
                                                    ledgerHasMore = true,
                                                    ledgerLoadingMore = false,
                                                    ledgerRefreshing = false,
                                                )
                                            }
                                        }
                                    }

                                    is ApiResult.Failure -> Unit
                                }
                            }
                            _state.update {
                                it.copy(
                                    rechargeSuccess = true,
                                    rechargeVerifying = false,
                                    rechargeFailureMessage = null,
                                    billingMessage = null,
                                )
                            }
                            return@launch
                        }

                        3L -> {
                            container.eventJournal.trackRechargeCheckResult(
                                payChannel,
                                orderId,
                                false,
                                "Payment was cancelled or failed.",
                            )
                            pendingPlayOrder = ""
                            PlayBillingStore.clearOrder(getApplication())
                            CheckoutOrderStore.clearOrder(getApplication())
                            _state.update {
                                it.copy(
                                    rechargeVerifying = false,
                                    rechargeFailureMessage = "Payment was cancelled or failed.",
                                    billingMessage = null,
                                )
                            }
                            return@launch
                        }

                        else -> Unit
                    }

                    is ApiResult.Failure -> Unit
                }
            }
            _state.update {
                it.copy(
                    rechargeVerifying = false,
                    rechargeFailureMessage =
                        "Payment is still being confirmed. Please check Credits Details shortly.",
                    billingMessage = null,
                )
            }
        }
    }

    /** Checkout URL inside a channel payload: bare URL, JSON checkoutUrl, or any URL field. */
    private fun extractCheckoutUrl(payload: String): String? {
        val text = payload.trim()
        if (text.isBlank()) return null
        if (text.startsWith("http://", true) || text.startsWith("https://", true)) return text
        val element = runCatching { JsonParser.parseString(text) }.getOrNull() ?: return null
        return findHttpUrl(element)
    }

    /** Checkout payloads nest the checkout URL differently between gateway versions. */
    private fun findHttpUrl(element: JsonElement?): String? {
        if (element == null || element.isJsonNull) return null
        if (element.isJsonPrimitive) {
            val value = runCatching { element.asString.trim() }.getOrNull().orEmpty()
            return value.takeIf {
                it.startsWith("http://", true) || it.startsWith("https://", true)
            }
        }
        if (element.isJsonArray) {
            return element.asJsonArray.firstNotNullOfOrNull { findHttpUrl(it) }
        }
        if (element.isJsonObject) {
            return element.asJsonObject.entrySet().firstNotNullOfOrNull { (_, value) ->
                findHttpUrl(value)
            }
        }
        return null
    }

    fun openLedger(highlightId: Long = 0L) {
        _state.update {
            it.copy(
                ledgerHighlightId = highlightId,
                ledgerNoticeFundId = null,
                ledgerFilter = if (highlightId > 0L) LedgerFilter.ALL else it.ledgerFilter,
            )
        }
        if (highlightId > 0L) {
            // The highlighted refund may have just changed the balance.
            viewModelScope.launch { refreshAccountInfo() }
            if (!_state.value.ledgerLoading && !_state.value.ledgerRefreshing) loadLedger()
            return
        }
        if (_state.value.ledgerLoaded || _state.value.ledgerLoading) return
        loadLedger()
    }

    /**
     * A push message (jump type 3) opened the ledger. [fundId] is the refund/fund-change record to
     * outline; 0 just opens the list. The record is looked up in the pages that get loaded, so the
     * outline appears even before the matching page has been paged in.
     */
    fun openLedgerFromNotice(fundId: Long) {
        _state.update {
            it.copy(
                ledgerHighlightId = 0L,
                ledgerNoticeFundId = if (fundId > 0L) fundId else null,
                ledgerFilter = LedgerFilter.ALL,
            )
        }
        if (fundId > 0L) viewModelScope.launch { refreshAccountInfo() }
        // Reload page 1 even when the list is cached: the notice was created after that snapshot.
        if (!_state.value.ledgerLoading && !_state.value.ledgerRefreshing) loadLedger()
    }

    fun clearLedgerHighlight() {
        if (_state.value.ledgerHighlightId == 0L && _state.value.ledgerNoticeFundId == null) return
        _state.update { it.copy(ledgerHighlightId = 0L, ledgerNoticeFundId = null) }
    }

    /** The ledger row a notice asked for; null once the notice target has been resolved. */
    private fun noticeLedgerId(state: KreaUiState, entries: List<LedgerEntry>): Long? {
        val fundId = state.ledgerNoticeFundId ?: return null
        return entries.firstOrNull { it.refundId == fundId }?.id
            ?: entries.firstOrNull { it.id == fundId }?.id
            ?: 0L
    }

    /**
     * Points [ledgerHighlightId] at the record a notice asked for. While the record is still missing
     * from page 1, later pages are fetched quietly so the outline lands on it.
     */
    private suspend fun resolveNoticeHighlight(entries: List<LedgerEntry>) {
        val state = _state.value
        if (state.ledgerNoticeFundId == null) return
        val match = noticeLedgerId(state, entries)
        if (match != null && match > 0L) {
            _state.update { it.copy(ledgerHighlightId = match) }
            return
        }
        if (match != null) {
            _state.update { it.copy(ledgerHighlightId = 0L) }
            fetchPagesForNotice(state.ledgerNoticeFundId)
        }
    }

    private suspend fun fetchPagesForNotice(fundId: Long) {
        val walk = LedgerNoticePaging.walk(LEDGER_PAGE_SIZE, NOTICE_LEDGER_MAX_PAGES)
        var page = walk.firstPage
        var fetched = 0
        while (true) {
            if (_state.value.ledgerNoticeFundId != fundId) return
            val result = container.billingRepository.loadHistorySilently(page, LEDGER_PAGE_SIZE)
            if (result !is ApiResult.Success) return
            fetched++
            val found = result.value.firstOrNull { it.refundId == fundId }
                ?: result.value.firstOrNull { it.id == fundId }
            if (found != null) {
                _state.update { latest ->
                    latest.copy(
                        ledgerEntries = (latest.ledgerEntries + result.value).distinctBy { it.id },
                        ledgerHasMore = result.value.size >= LEDGER_PAGE_SIZE,
                        ledgerPage = maxOf(latest.ledgerPage, page),
                        ledgerHighlightId = found.id,
                    )
                }
                return
            }
            page = walk.next(result.value.size, fetched, page) ?: return
        }
    }

    fun loadLedger() {
        if (_state.value.ledgerLoading || _state.value.ledgerRefreshing) return
        viewModelScope.launch {
            _state.update { it.copy(ledgerLoading = true, ledgerError = null) }
            when (val result = container.billingRepository.loadHistory(1, LEDGER_PAGE_SIZE)) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            ledgerEntries = result.value,
                            ledgerLoaded = true,
                            ledgerLoading = false,
                            ledgerPage = 1,
                            ledgerHasMore = result.value.size >= LEDGER_PAGE_SIZE,
                            ledgerError = null,
                        )
                    }
                    resolveNoticeHighlight(result.value)
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(
                        ledgerEntries = emptyList(),
                        ledgerLoaded = false,
                        ledgerLoading = false,
                        ledgerPage = 0,
                        ledgerHasMore = false,
                        ledgerError = result.message,
                    )
                }
            }
        }
    }

    /** Pull-to-refresh: reload page 1 and replace the current list. */
    fun refreshLedger() {
        if (_state.value.ledgerLoading || _state.value.ledgerRefreshing) return
        viewModelScope.launch {
            _state.update { it.copy(ledgerRefreshing = true, ledgerError = null) }
            when (val result = container.billingRepository.loadHistory(1, LEDGER_PAGE_SIZE)) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        ledgerEntries = result.value,
                        ledgerLoaded = true,
                        ledgerPage = 1,
                        ledgerHasMore = result.value.size >= LEDGER_PAGE_SIZE,
                        ledgerRefreshing = false,
                        ledgerError = null,
                    )
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(
                        ledgerRefreshing = false,
                        ledgerError = result.message,
                    )
                }
            }
        }
    }

    /** Pull-up pagination; 20 rows per page, matching the history API default. */
    fun loadMoreLedger() {
        val current = _state.value
        if (!current.ledgerHasMore ||
            current.ledgerLoading ||
            current.ledgerLoadingMore ||
            current.ledgerRefreshing ||
            current.ledgerPage < 1
        ) {
            return
        }
        val nextPage = current.ledgerPage + 1
        viewModelScope.launch {
            _state.update { it.copy(ledgerLoadingMore = true, ledgerError = null) }
            when (val result = container.billingRepository.loadHistory(nextPage, LEDGER_PAGE_SIZE)) {
                is ApiResult.Success -> _state.update { latest ->
                    latest.copy(
                        ledgerEntries = (latest.ledgerEntries + result.value).distinctBy { it.id },
                        ledgerPage = nextPage,
                        ledgerHasMore = result.value.size >= LEDGER_PAGE_SIZE,
                        ledgerLoadingMore = false,
                        ledgerError = null,
                    )
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(
                        ledgerLoadingMore = false,
                        ledgerError = result.message,
                    )
                }
            }
        }
    }

    fun setLedgerFilter(filter: LedgerFilter) {
        _state.update { it.copy(ledgerFilter = filter) }
    }

    // --------------------------------------------------------------------- Push / global notices

    /** Called when Home itself is composed; a rebuild in the same account does not re-request. */
    fun onHomeEntered() {
        val session = container.session.state.value
        val key = "${session.signedIn}:${session.activeToken.hashCode()}:${noticeAccountKey()}"
        if (key == noticeHomeEntryKey) return
        noticeHomeEntryKey = key
        refreshNotices(force = true)
    }

    /**
     * Loads global and push notices. A forced call, including every bottom-tab switch, always
     * starts a new request even if the previous one is still running.
     */
    fun refreshNotices(force: Boolean = false) {
        if (!force && noticesLoadedOnce) return
        noticesJob?.cancel()
        val generation = ++noticeRequestGeneration
        noticesLoading = true
        noticesLoadedOnce = true
        noticesJob = viewModelScope.launch {
            val session = container.session.state.value
            val accountKey = noticeAccountKey()
            accountsShownMigrationInitially += accountKey
            try {
                when (val result = container.noticeRepository.loadDefaultNotices(session.activeToken.isNotBlank())) {
                    is ApiResult.Success -> enqueueNotices(result.value)
                    is ApiResult.Failure -> Unit
                }
            } finally {
                if (generation == noticeRequestGeneration) noticesLoading = false
            }
        }
    }

    private fun enqueueNotices(notices: List<AppNotice>) {
        val additions = notices.filter { notice ->
            if (notice.title.isBlank() && notice.body.isBlank() && notice.imageUrl.isBlank()) {
                return@filter false
            }
            if (notice.isMigration && !canQueueMigration()) return@filter false
            true
        }.sortedByDescending { it.createdAt }
        if (additions.isEmpty()) return
        noticeQueue.addAll(additions)
        showNextNotice()
    }

    /** A type-15 notice is queued at most once, and never again after it has been shown. */
    private fun canQueueMigration(): Boolean {
        if (migrationShownThisLaunch) return false
        if (_state.value.activeNotice?.isMigration == true) return false
        return noticeQueue.none { it.isMigration }
    }

    /** Home is the only place where a notice dialog is allowed to appear. */
    fun setNoticesHomeVisible(visible: Boolean) {
        noticesHomeVisible = visible
        if (visible) showNextNotice()
    }

    /** Shows the next valid notice; rechecks migration/refund records before displaying. */
    fun showNextNotice() {
        if (!noticesHomeVisible) return
        if (_state.value.activeNotice != null) return
        while (noticeQueue.isNotEmpty()) {
            val notice = noticeQueue.removeFirst()
            if (notice.isMigration) {
                if (migrationShownThisLaunch) continue
                migrationShownThisLaunch = true
            }
            _state.update { it.copy(activeNotice = notice) }
            // A refund changes the balance; refresh it as soon as the refund notice is shown
            // so Home, Recharge and Credits History all receive the latest value.
            if (notice.jumpType == 3L && notice.fundId > 0L) {
                viewModelScope.launch { refreshAccountInfo() }
            }
            return
        }
    }

    /** Called by the UI after the dialog is actually composed and visible. */
    fun markActiveNoticeDisplayed() {
        val notice = _state.value.activeNotice ?: return
        if (isMigrationNotice(notice)) migrationShownAccounts += noticeAccountKey()
    }

    /**
     * Marks the currently displayed notice as read without closing the dialog.
     *
     * Every button is an acknowledgement: push messages go through the read API, while a global
     * notice (the type-15 migration notice included) has no read endpoint and is simply recorded as
     * seen for this launch.
     */
    fun markActiveNoticeRead() {
        val notice = _state.value.activeNotice ?: return
        markNoticeRead(notice)
    }

    private fun markNoticeRead(notice: AppNotice) {
        if (notice.push) {
            if (notice.id > 0L) {
                viewModelScope.launch { container.noticeRepository.markPushRead(notice.id) }
            }
        } else {
            queuedNoticeKeys.remove(noticeKey(notice))
        }
    }

    /** Close / confirm: the notice is marked read, then the next queued notice is shown. */
    fun dismissNotice(showNext: Boolean = true) {
        val notice = _state.value.activeNotice ?: return
        queuedNoticeKeys.remove(noticeKey(notice))
        _state.update { it.copy(activeNotice = null) }
        markNoticeRead(notice)
        if (showNext) showNextNotice()
    }

    private fun noticeKey(notice: AppNotice): String {
        val prefix = if (notice.push) "push" else "global"
        if (notice.id > 0L) return "$prefix:${notice.id}"
        return "$prefix:${notice.jumpType}:${notice.title.hashCode()}:" +
            "${notice.body.hashCode()}:${notice.imageUrl.hashCode()}"
    }

    private fun isMigrationNotice(notice: AppNotice): Boolean = notice.isMigration

    private fun noticeAccountKey(): String {
        val session = container.session.state.value
        if (!session.signedIn) return GUEST_MIGRATION_KEY
        val identity = session.email.ifBlank {
            session.displayName.ifBlank { session.authorization.takeLast(12) }
        }
        return "account:$identity"
    }

    /** Clear queued dialogs but keep per-account migration/refund records. */
    private fun clearNotices() {
        noticeQueue.clear()
        queuedNoticeKeys.clear()
        shownNoticeKeys.clear()
        // Type 15 stays suppressed for the rest of this process. Logout does not arm it again.
        migrationShownAccounts.clear()
        accountsShownMigrationInitially.clear()
        guestMigrationInherited = false
        noticesLoadedOnce = false
        noticeHomeEntryKey = null
        _state.update { it.copy(activeNotice = null) }
    }

    // --------------------------------------------------------------------- Attribution

    fun setAttributionMock(value: Boolean) {
        if (_state.value.useMockAttribution == value) return
        stopGuestPolling()
        guestAttributionJob?.cancel()
        container.attributionBootstrap.setUseMock(value)
        feedCache.clear()
        rechargePackagesCache.clear()
        clearNotices()
        CheckoutOrderStore.clearOrder(getApplication())
        PlayBillingStore.clearOrder(getApplication())
        WorkProgressTracker.clear()
        _state.update {
            it.copy(
                guest = null,
                account = AccountInfo.EMPTY,
                accountToken = "",
                signedIn = false,
                activeToken = "",
                homeTabs = emptyList(),
                selectedCategoryType = 0L,
                homeFeed = HomeFeed.EMPTY,
                feedLoading = false,
                feedError = null,
                works = emptyList(),
                runningWorks = emptyList(),
                pendingCompletedWorks = emptyList(),
                worksPage = 0,
                worksHasMore = true,
                runningWorksPage = 0,
                runningWorksHasMore = true,
                worksError = null,
                worksLoading = false,
                ledgerEntries = emptyList(),
                ledgerLoaded = false,
                ledgerPage = 0,
                ledgerHasMore = true,
                ledgerLoadingMore = false,
                ledgerRefreshing = false,
                ledgerHighlightId = 0L,
                ledgerNoticeFundId = null,
                chatUnreadCount = 0,
                complaintMessages = emptyList(),
                complaintPage = 0,
                complaintHasMore = true,
                creditPackages = emptyList(),
                paymentChannels = emptyList(),
                selectedPackageId = null,
                checkoutUrl = null,
                checkoutOrderNumber = null,
                playProductPayload = null,
                playOrderNumber = null,
                billingMessage = null,
                billingBusy = false,
                generation = null,
                generationSubmitting = false,
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            container.homeCache.clear()
            clearCoverAndDetailCaches()
        }
    }

    fun refreshAttribution() {
        container.attributionBootstrap.refresh()
    }

    /** Manually log an event to verify the /gsihobvhefy link. */
    fun sendDemoEvent() {
        viewModelScope.launch {
            if (!_state.value.basicInfo.reportEvents) {
                _state.update { it.copy(lastEvent = "Event skipped: reporting disabled") }
                return@launch
            }
            _state.update { it.copy(lastEvent = "Event skipped: demo_click is not a v3 event") }
        }
    }

    // --------------------------------------------------------------------- Login

    /**
     * Guest entrance: explicitly request the login endpoint with loginType=7.
     *
     * The UI stays on the lounge (with the button in its loading state) until the login call
     * succeeds. A failed request is shown as an error instead of silently entering the home page.
     */
    fun continueAsGuest(onDone: () -> Unit) {
        if (_state.value.authSubmitting) return
        viewModelScope.launch {
            _state.update { it.copy(authSubmitting = true, authError = null, authHint = null) }

            var guest = _state.value.guest
            if (guest == null) {
                when (val guestResult = container.accountRepository.ensureGuestAccount()) {
                    is ApiResult.Success -> {
                        guest = guestResult.value
                        _state.update { it.copy(guest = guestResult.value) }
                    }

                    is ApiResult.Failure -> Unit
                }
            }

            // The backend usually expects the stable device credential. If it explicitly issued
            // an anonymous token, that token takes precedence.
            val token = guest?.anonymousToken
                ?.takeIf { guest.anonymous && it.isNotBlank() }
                ?: GuestCredentials.thirdPartyToken(getApplication())

            when (
                val result = container.accountRepository.signIn(
                    loginType = LoginType.GUEST,
                    thirdPartyToken = token,
                )
            ) {
                is ApiResult.Success -> {
                    container.eventJournal.add("lgtr", LoginType.GUEST.toInt(), "s")
                    discardPreviousSessionContent()
                    _state.update { it.copy(authSubmitting = false) }
                    onDone()
                    viewModelScope.launch { refreshAfterSignIn() }
                }

                is ApiResult.Failure -> {
                    container.eventJournal.add("lgtr", LoginType.GUEST.toInt(), "f", result.message)
                    _state.update {
                    it.copy(
                        authSubmitting = false,
                        authError = "Guest login failed: ${result.message}",
                    )
                }
                }
            }
        }
    }

    /**
     * Logout keeps detail media. The home list cache is cleared by sign-out itself.
     * Works lists are cleared there too.
     * The signed-in home list is not the guest list: unless HideMode is already 1, it is dropped
     * and loaded again with the guest session. HideMode 1 itself is left as saved.
     */
    private suspend fun clearUserCaches(reloadHome: Boolean, keepLists: Boolean = false) {
        if (!keepLists) feedCache.clear()
        withContext(Dispatchers.IO) {
            if (!keepLists) {
                container.homeCache.clear()
                clearCoverAndDetailCaches()
            }
        }
        if (!keepLists) {
            _state.update {
                it.copy(
                    homeFeed = HomeFeed.EMPTY,
                    feedLoading = reloadHome,
                    feedError = null,
                    works = emptyList(),
                    runningWorks = emptyList(),
                    worksLoading = false,
                    worksLoadingMore = false,
                    worksRefreshing = false,
                    worksPage = 0,
                    worksHasMore = true,
                    runningWorksPage = 0,
                    runningWorksHasMore = true,
                    worksError = null,
                )
            }
        }
        if (reloadHome) {
            reloadHomeAsGuest()
        }
    }

    /** Cover bitmaps and detail video bytes. Cleared only with a home-list rebuild or account deletion. */
    private fun clearCoverAndDetailCaches() {
        runCatching { container.mediaCache.keys.forEach(container.mediaCache::removeResource) }
        runCatching { container.imageLoader.memoryCache?.clear() }
        runCatching { container.imageLoader.diskCache?.clear() }
    }

    /** Rebuild the guest home after logout; the signed-in token has already been cleared. */
    private fun reloadHomeAsGuest() {
        viewModelScope.launch {
            // HideMode 1 already blocks another guest-account request. The list cache was
            // dropped on sign-out, so this read goes to the network.
            if (container.session.guestLocalMode() == 1) {
                loadFeedInternal(_state.value.selectedCategoryType, force = true)
                return@launch
            }
            // The list on screen was loaded for the signed-in user. Drop it before the guest
            // layout returns, so a 丰富面 page does not stay up after logout.
            feedCache.clear()
            withContext(Dispatchers.IO) { container.homeCache.clear() }
            _state.update {
                it.copy(
                    homeTabs = emptyList(),
                    selectedCategoryType = 0L,
                    homeFeed = HomeFeed.EMPTY,
                    feedLoading = true,
                    feedError = null,
                )
            }
            val previousHideMode = container.session.guestLocalMode()
            when (val guest = container.accountRepository.ensureGuestAccount()) {
                is ApiResult.Success -> {
                    applyGuestPoll(guest.value, previousHideMode)
                    // A changed HideMode reloads the layout on its own. The same non-1 mode
                    // still needs a guest layout: the cached one belonged to the signed-in user.
                    if (guest.value.hideMode != 1L && guest.value.hideMode.toInt() == previousHideMode) {
                        loadGuestHomeLayout()
                    }
                }
                is ApiResult.Failure -> {
                    if (container.session.guestLocalMode() == 1) {
                        loadFeedInternal(_state.value.selectedCategoryType, force = false)
                    } else {
                        _state.update {
                            it.copy(
                                feedLoading = false,
                                feedError = guest.message,
                            )
                        }
                    }
                }
            }
        }
    }

    /** Layout and first list for the guest session. Category ids come from this response. */
    private suspend fun loadGuestHomeLayout() {
        val layoutResult = loadLayoutTracked()
        val layout = when (layoutResult) {
            is ApiResult.Success -> layoutResult.value.takeIf { it.hasApiTabs() }?.also {
                container.homeCache.writeLayout(it)
            }
            is ApiResult.Failure -> null
        }
        val selected = layout?.tabs?.firstOrNull()?.categoryType
        if (layout == null || selected == null) {
            if (layoutResult is ApiResult.Failure) container.eventJournal.noteLayoutFailed()
            _state.update {
                it.copy(
                    homeTabs = emptyList(),
                    selectedCategoryType = 0L,
                    homeFeed = HomeFeed.EMPTY,
                    feedLoading = false,
                    feedError = (layoutResult as? ApiResult.Failure)?.message
                        ?: "Couldn't load the home layout.",
                )
            }
            return
        }
        _state.update {
            it.copy(
                homeTabs = layout.tabs,
                selectedCategoryType = selected,
                homeFeed = HomeFeed.EMPTY,
                feedLoading = true,
                feedError = null,
            )
        }
        trackShownTab(selected, force = true)
        loadFeedInternal(selected, force = true)
        prefetchRemainingFeeds(layout.tabs, selected)
    }

    /**
     * Clear the signed-in session only after `/logout` answers successfully. [onDone] runs after
     * the server response, which lets the caller decide when to leave Settings for the home page.
     */
    fun signOut(onDone: () -> Unit = {}) {
        if (_state.value.signingOut) return
        viewModelScope.launch {
            _state.update { it.copy(signingOut = true, signOutError = null) }
            when (val result = container.accountRepository.signOut()) {
                is ApiResult.Success -> {
                    container.eventJournal.flushAll()
                    feedLoadGeneration += 1
                    runningWorksPollJob?.cancel()
                    generationJob?.cancel()
                    container.session.clearSignedIn()
                    // Signing out starts a new guest lifecycle; allow polling again.
                    // HideMode 1 stays saved. The home list cache is always dropped.
                    container.session.setGuestPollRefresh(true)
                    clearNotices()
                    feedCache.clear()
                    withContext(Dispatchers.IO) { container.homeCache.clearFeeds() }
                    // A list request that started while the disk files were being deleted
                    // captured the previous generation. Drop it before the guest reload.
                    feedLoadGeneration += 1
                    feedCache.clear()
                    _state.update {
                        it.copy(
                            signingOut = false,
                            signOutError = null,
                            signedIn = false,
                            account = AccountInfo.EMPTY,
                            accountToken = "",
                            homeFeed = HomeFeed.EMPTY,
                            feedLoading = true,
                            feedError = null,
                            ledgerEntries = emptyList(),
                            ledgerLoaded = false,
                            ledgerError = null,
                            works = emptyList(),
                            runningWorks = emptyList(),
                            pendingCompletedWorks = emptyList(),
                            worksPage = 0,
                            worksHasMore = true,
                            runningWorksPage = 0,
                            runningWorksHasMore = true,
                            worksLoading = false,
                            worksLoadingMore = false,
                            worksRefreshing = false,
                            worksError = null,
                            generation = null,
                            generationSubmitting = false,
                            generationUploadPercent = null,
                        )
                    }
                    clearUserCaches(reloadHome = true, keepLists = true)
                    onDone()
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(
                        signingOut = false,
                        signOutError = "Sign out failed: ${result.message}",
                    )
                }
            }
        }
    }

    /**
     * Permanently delete the signed-in account after the confirmation dialog. [onDone] runs only
     * after the server accepts the deletion.
     */
    fun deleteAccount(onDone: () -> Unit = {}) {
        if (_state.value.deletingAccount) return
        viewModelScope.launch {
            _state.update { it.copy(deletingAccount = true, deleteAccountError = null) }
            val result = container.accountRepository.deleteAccount()
            when (result) {
                is ApiResult.Success -> {
                    // Drop the balance before the layout and cache work. Those suspend, and a
                    // late account response must not paint the deleted balance again.
                    feedLoadGeneration += 1
                    container.session.clearSignedIn()
                    _state.update {
                        it.copy(signedIn = false, account = AccountInfo.EMPTY, accountToken = "")
                    }
                    reportSessionLayout()
                    container.eventJournal.flushAll()
                    container.session.setGuestPollRefresh(true)
                    container.session.setGuestLocalMode(0)
                    clearNotices()
                    clearUserCaches(reloadHome = false)
                    _state.update {
                        it.copy(
                            deletingAccount = false,
                            deleteAccountError = null,
                            signedIn = false,
                            account = AccountInfo.EMPTY,
                            accountToken = "",
                            ledgerEntries = emptyList(),
                            ledgerLoaded = false,
                            ledgerPage = 0,
                            ledgerHasMore = true,
                            ledgerLoadingMore = false,
                            ledgerRefreshing = false,
                        )
                    }
                    onDone()
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(
                        deletingAccount = false,
                        deleteAccountError = "Unable to delete account: ${result.message}",
                    )
                }
            }
        }
    }

    // --------------------------------------------------------------------- Complaint / chat

    /** Pull the red-dot count for Settings; no request for guests. */
    fun refreshChatUnread() {
        if (!_state.value.signedIn) {
            _state.update { it.copy(chatUnreadCount = 0) }
            return
        }
        viewModelScope.launch {
            when (val result = container.complaintRepository.loadUnreadCount()) {
                is ApiResult.Success -> _state.update { it.copy(chatUnreadCount = result.value) }
                is ApiResult.Failure -> Unit
            }
        }
    }

    /** Mark replies read and reload the newest page every time the history screen is entered. */
    fun openComplaintHistory() {
        if (_state.value.complaintLoading) return
        viewModelScope.launch {
            _state.update {
                it.copy(
                    complaintLoading = true,
                    complaintLoadingMore = false,
                    complaintRefreshing = false,
                    complaintError = null,
                )
            }
            when (container.complaintRepository.markRead()) {
                is ApiResult.Success -> _state.update { it.copy(chatUnreadCount = 0) }
                is ApiResult.Failure -> Unit
            }
            when (val result = container.complaintRepository.loadHistory(1, COMPLAINT_PAGE_SIZE)) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        complaintMessages = result.value
                            .distinctBy { message -> message.id }
                            .newestFirst(),
                        complaintLoading = false,
                        complaintError = null,
                        complaintPage = 1,
                        complaintHasMore = result.value.size >= COMPLAINT_PAGE_SIZE,
                    )
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(
                        complaintLoading = false,
                        complaintError = result.message,
                    )
                }
            }
        }
    }

    fun loadMoreComplaintHistory() {
        val current = _state.value
        if (!current.complaintHasMore ||
            current.complaintLoading ||
            current.complaintLoadingMore ||
            current.complaintRefreshing ||
            current.complaintPage < 1
        ) {
            return
        }
        val nextPage = current.complaintPage + 1
        viewModelScope.launch {
            _state.update { it.copy(complaintLoadingMore = true, complaintError = null) }
            when (val result = container.complaintRepository.loadHistory(nextPage, COMPLAINT_PAGE_SIZE)) {
                is ApiResult.Success -> _state.update { latest ->
                    latest.copy(
                        complaintMessages = (latest.complaintMessages + result.value)
                            .distinctBy { it.id }
                            .newestFirst(),
                        complaintPage = nextPage,
                        complaintHasMore = result.value.size >= COMPLAINT_PAGE_SIZE,
                        complaintLoadingMore = false,
                    )
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(
                        complaintLoadingMore = false,
                        complaintError = result.message,
                    )
                }
            }
        }
    }

    /** Pull-to-refresh: reload the newest page and keep the list visible while loading. */
    fun refreshComplaintHistory() {
        val current = _state.value
        if (current.complaintLoading ||
            current.complaintLoadingMore ||
            current.complaintRefreshing
        ) {
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(complaintRefreshing = true, complaintError = null) }
            when (val result = container.complaintRepository.loadHistory(1, COMPLAINT_PAGE_SIZE)) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        complaintMessages = result.value
                            .distinctBy { message -> message.id }
                            .newestFirst(),
                        complaintRefreshing = false,
                        complaintPage = 1,
                        complaintHasMore = result.value.size >= COMPLAINT_PAGE_SIZE,
                        complaintError = null,
                    )
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(complaintRefreshing = false, complaintError = result.message)
                }
            }
        }
    }

    fun dismissComplaintSubmitted() {
        _state.update { it.copy(complaintSubmitted = false) }
    }

    fun sendComplaint(
        context: Context,
        category: Long,
        description: String,
        attachments: List<Uri>,
        onSuccess: () -> Unit,
    ) {
        if (_state.value.complaintSending) return
        viewModelScope.launch {
            _state.update { it.copy(complaintSending = true, complaintSendError = null, complaintSubmitted = false) }
            val paths = mutableListOf<String>()
            attachments.take(3).forEach { uri ->
                when (val uploaded = container.complaintRepository.uploadAttachment(context, uri)) {
                    is ApiResult.Success -> paths += uploaded.value
                    is ApiResult.Failure -> {
                        _state.update {
                            it.copy(
                                complaintSending = false,
                                complaintSendError = uploaded.message,
                            )
                        }
                        return@launch
                    }
                }
            }
            when (
                val result = container.complaintRepository.sendMessage(
                    category = category,
                    content = description,
                    attachments = paths,
                )
            ) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            complaintSending = false,
                            complaintSendError = null,
                            complaintSubmitted = true,
                        )
                    }
                    onSuccess()
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(
                        complaintSending = false,
                        complaintSendError = result.message,
                    )
                }
            }
        }
    }

    /** Email login:/kbyjotdyhuz, loginType=0. */
    fun signInWithEmail(email: String, password: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(authSubmitting = true, authError = null, authHint = null) }
            when (
                val result = container.accountRepository.signIn(
                    loginType = LoginType.EMAIL,
                    email = email,
                    password = password,
                )
            ) {
                is ApiResult.Success -> {
                    container.eventJournal.add("lgtr", LoginType.EMAIL.toInt(), "s")
                    discardPreviousSessionContent()
                    _state.update { it.copy(authSubmitting = false) }
                    onSuccess()
                    viewModelScope.launch { refreshAfterSignIn() }
                }

                is ApiResult.Failure -> {
                    container.eventJournal.add("lgtr", LoginType.EMAIL.toInt(), "f", result.message)
                    _state.update {
                    it.copy(authSubmitting = false, authError = result.message)
                }
                }
            }
        }
    }

    /** Google login has not yet connected to the OAuth Client, so give me a clear reminder first. */
    /**
     * Called every time the lounge becomes visible. The previous method list is cleared first so
     * an offline entry can never show a stale Email/Guest button; Google is always rendered by
     * the UI regardless of this result.
     */
    fun refreshLoginMethods() = loadLoginMethods(retryGuest = false)

    /**
     * Login entry only. A config already stored is left as-is.
     * A startup request still in flight is kept; its result is written when it returns.
     * A new request is sent only after that attempt has finished with no config.
     * Retry uses [retryLoginPage].
     */
    fun refreshBasicInfoIfMissing() {
        if (_state.value.basicInfoLoaded) return
        if (basicInfoFollowUpJob?.isActive == true) return
        basicInfoFollowUpJob = viewModelScope.launch {
            startupBasicInfoJob?.join()
            if (_state.value.basicInfoLoaded) return@launch
            loadLoginMethods(retryGuest = false)
        }
    }

    /** Retry from the lounge: re-send guest + basic-info requests after a network failure. */
    fun retryLoginPage() = loadLoginMethods(retryGuest = true)

    private fun loadLoginMethods(retryGuest: Boolean) {
        loginMethodsJob?.cancel()
        _state.update {
            it.copy(
                loginMethods = emptyList(),
                loginMethodsLoading = true,
                loginMethodsError = null,
            )
        }
        loginMethodsJob = viewModelScope.launch {
            if (retryGuest && _state.value.guest == null) {
                when (val guestResult = container.accountRepository.ensureGuestAccount()) {
                    is ApiResult.Success -> _state.update { it.copy(guest = guestResult.value) }
                    is ApiResult.Failure -> Unit
                }
            }

            when (val result = container.configRepository.loadBasicInfo()) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        basicInfo = result.value,
                        basicInfoLoaded = true,
                        loginMethods = result.value.loginMethods,
                        loginMethodsLoading = false,
                        loginMethodsError = null,
                    )
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(
                        loginMethods = emptyList(),
                        loginMethodsLoading = false,
                        loginMethodsError = "Network unavailable. Check your connection and retry.",
                    )
                }
            }
        }
    }

    /** Launch the Credential Manager sheet; do not reuse the guest/email busy spinner. */
    fun beginGoogleSignIn() {
        _state.update {
            it.copy(
                googleAuthInProgress = true,
                authError = null,
                authHint = null,
            )
        }
    }

    fun onGoogleCancelled() {
        container.eventJournal.add("lgta", LoginType.GOOGLE.toInt(), "c")
        _state.update { it.copy(googleAuthInProgress = false) }
    }

    fun onGoogleError(message: String?) {
        container.eventJournal.add(
            "lgta",
            LoginType.GOOGLE.toInt(),
            "f",
            message?.takeIf { it.isNotBlank() } ?: "Google Sign-In failed.",
        )
        _state.update {
            it.copy(
                googleAuthInProgress = false,
                authError = message?.takeIf { text -> text.isNotBlank() } ?: "Google Sign-In failed.",
                authHint = null,
            )
        }
    }

    /** Exchange the Google ID token for the KreaLoop bearer token. */
    fun googleSignIn(idToken: String, onSuccess: () -> Unit) {
        if (idToken.isBlank()) {
            onGoogleError("Missing Google ID token.")
            return
        }
        container.eventJournal.add("lgta", LoginType.GOOGLE.toInt(), "s")
        viewModelScope.launch {
            _state.update {
                it.copy(
                    googleAuthInProgress = true,
                    authError = null,
                    authHint = null,
                )
            }
            when (
                val result = container.accountRepository.signIn(
                    loginType = LoginType.GOOGLE,
                    thirdPartyToken = idToken,
                )
            ) {
                is ApiResult.Success -> {
                    container.eventJournal.add("lgtr", LoginType.GOOGLE.toInt(), "s")
                    discardPreviousSessionContent()
                    _state.update { it.copy(googleAuthInProgress = false) }
                    onSuccess()
                    viewModelScope.launch { refreshAfterSignIn() }
                }

                is ApiResult.Failure -> {
                    container.eventJournal.add("lgtr", LoginType.GOOGLE.toInt(), "f", result.message)
                    _state.update {
                    it.copy(googleAuthInProgress = false, authError = result.message)
                }
                }
            }
        }
    }

    fun onGoogleUnavailable() {
        _state.update {
            it.copy(
                authHint = "Google Sign-In needs a Web Client ID (not configured). Continue with Email or Guest.",
                authError = null,
            )
        }
    }

    fun clearAuthMessages() {
        _state.update { it.copy(authError = null, authHint = null) }
    }

    // ------------------------------------------------------------------------ Start the link

    private suspend fun runBootstrap() {
        _state.update {
            it.copy(bootstrapping = true, stage = "Initializing attribution", error = null, feedError = null)
        }
        container.attributionBootstrap.start()
        val offlineAtBoot = !hasWorkingNetwork(getApplication())
        // Basic config and tutorials go out with attribution, not after it.
        // Nothing is sent while the device has no working network.
        if (!offlineAtBoot) {
            startupBasicInfoJob?.cancel()
            startupBasicInfoJob = viewModelScope.launch { fetchStartupBasicInfo() }
            loadTutorials()
        }
        applyHomeCache()
        if (offlineAtBoot) {
            finishBootstrapOffline()
            return
        }
        val signedInAtBoot = container.session.state.value.signedIn
        // Splash does not look at HideMode. Cached attribution is enough to send the guest request.
        // Later polling, logout, and attribution updates still refuse when HideMode is already 1.
        var startupGuestRequested = false
        if (signedInAtBoot) {
            // VividCut: finish boot immediately for a signed-in session. The guest call waits for
            // attribution in the background instead of blocking the home request.
            _state.update { it.copy(bootReady = true) }
            if (container.session.state.value.attributionJson.isNotBlank()) {
                startupGuestRequested = true
                val previousHideMode = container.session.guestLocalMode()
                viewModelScope.launch {
                    when (val result = container.accountRepository.ensureGuestAccount(ignoreStoredHideMode = true)) {
                        is ApiResult.Success -> applyGuestPoll(result.value, previousHideMode)
                        is ApiResult.Failure -> Unit
                    }
                }
            }
        } else {
            // Only the startup page waits for attribution (at most 15 seconds).
            container.attributionBootstrap.awaitStartupReady()
            _state.update { it.copy(bootReady = true) }

            if (container.session.state.value.attributionJson.isNotBlank()) {
                startupGuestRequested = true
                val previousHideMode = container.session.guestLocalMode()
                _state.update { it.copy(stage = "Fetching guest account") }
                when (val result = container.accountRepository.ensureGuestAccount(ignoreStoredHideMode = true)) {
                    is ApiResult.Success -> {
                        val finished = applyGuestPoll(result.value, previousHideMode)
                        if (!finished && container.session.guestPollRefresh()) {
                            pollGuestDuringSplash(result.value)
                        }
                    }

                    is ApiResult.Failure -> _state.update {
                        it.copy(error = "Guest account: ${result.message}")
                    }
                }
            }
        }

        // Account info requires a signed-in Authorization token; guests skip it so a visitor
        // launch does not send a request that is guaranteed to return 400.
        if (container.session.state.value.signedIn) {
            _state.update { it.copy(stage = "Fetching account info") }
            val token = container.session.state.value.authorization
            val generation = feedLoadGeneration
            when (val result = container.accountRepository.loadAccountInfo()) {
                is ApiResult.Success -> {
                    if (accountStillCurrent(generation, token)) {
                        _state.update { it.copy(account = result.value, accountToken = token) }
                    }
                }
                is ApiResult.Failure -> Unit
            }
        }

        if (!startupGuestRequested &&
            (!container.session.guestPollRefresh() || container.session.guestLocalMode() == 1)
        ) {
            // This launch will not send the guest request. Do not invent rv/rs.
            container.eventJournal.noteGuestSkipped()
        }

        _state.update { it.copy(stage = "Fetching home layout") }
        val layoutResult = loadLayoutTracked()
        val layout = when (layoutResult) {
            is ApiResult.Success -> layoutResult.value.takeIf { it.hasApiTabs() }?.also {
                container.homeCache.writeLayout(it)
            }
            is ApiResult.Failure -> container.homeCache.readLayout()?.takeIf { it.hasApiTabs() }
        }
        // The opened tab is the first category the layout API returned. No stand-in id.
        val selectedType = layout?.tabs?.firstOrNull()?.categoryType
        if (layout == null || selectedType == null) {
            if (layoutResult is ApiResult.Failure) container.eventJournal.noteLayoutFailed()
            _state.update {
                it.copy(
                    homeTabs = emptyList(),
                    selectedCategoryType = 0L,
                    homeFeed = HomeFeed.EMPTY,
                    feedLoading = false,
                    feedError = (layoutResult as? ApiResult.Failure)?.message
                        ?: "Couldn't load the home layout.",
                )
            }
        } else {
            _state.update { it.copy(homeTabs = layout.tabs, selectedCategoryType = selectedType) }
            if (layoutResult is ApiResult.Success) {
                trackShownTab(selectedType, force = true)
            } else {
                container.eventJournal.noteLayoutFailed()
            }
            _state.update { it.copy(stage = "Loading home feed") }
            loadFeedInternal(selectedType, force = true)
            prefetchRemainingFeeds(layout.tabs, selectedType)
        }

        _state.update { it.copy(bootstrapping = false, stage = "Ready") }
        if (homeReloadWhenReady) {
            homeReloadWhenReady = false
            if (_state.value.homeTabs.isEmpty()) reloadHomeFromLayout()
        }
        if (pendingHideModeRefresh) {
            pendingHideModeRefresh = false
            refreshHomeForHideMode()
        }
        startGuestPollingIfNeeded()
    }

    /** Splash entry. Does not wait for attribution. */
    private suspend fun fetchStartupBasicInfo() {
        when (val result = container.configRepository.loadBasicInfo()) {
            is ApiResult.Success -> _state.update {
                it.copy(
                    basicInfo = result.value,
                    basicInfoLoaded = true,
                    loginMethods = result.value.loginMethods,
                )
            }

            is ApiResult.Failure -> _state.update { it.copy(error = "Basic config: ${result.message}") }
        }
    }

    private var homeVisible = false
    private var loginVisible = false
    private var guestPollingFirstStartedAt = 0L
    private var guestAttributionGeneration = 0
    private var guestAttributionJob: Job? = null
    private var pendingHideModeRefresh = false
    private var hideModeRefreshApplied = false

    private val guestSurfaceVisible: Boolean get() = homeVisible || loginVisible

    fun onHomeVisible() {
        homeVisible = true
        viewModelScope.launch {
            if (homeVisible) startGuestPollingIfNeeded()
        }
    }

    fun onHomeHidden() {
        homeVisible = false
        if (!loginVisible) stopGuestPolling()
    }

    /** Login pages poll the guest rollout with the same cadence as Home. */
    fun setLoginSurfaceVisible(visible: Boolean) {
        loginVisible = visible
        if (visible) {
            viewModelScope.launch {
                if (loginVisible) startGuestPollingIfNeeded()
            }
        } else if (!homeVisible) {
            stopGuestPolling()
        }
    }

    /**
     * A later AppsFlyer payload replaced a different one. Request the guest account at once
     * with the new attribution; do not wait for the next poll.
     */
    private fun requestGuestAfterAttributionChange() {
        val json = container.session.state.value.attributionJson
        if (json.isBlank() || container.session.guestLocalMode() == 1) return
        val generation = ++guestAttributionGeneration
        guestAttributionJob?.cancel()
        val previousHideMode = container.session.guestLocalMode()
        val homeWasCleared = _state.value.homeTabs.isEmpty()
        guestAttributionJob = viewModelScope.launch {
            when (val result = container.accountRepository.ensureGuestAccount()) {
                is ApiResult.Success -> {
                    if (generation != guestAttributionGeneration) return@launch
                    applyGuestPoll(result.value, previousHideMode)
                    if (homeWasCleared && result.value.hideMode.toInt() == previousHideMode) {
                        loadGuestHomeLayout()
                    }
                }

                is ApiResult.Failure -> Unit
            }
        }
    }

    /** Splash phase: poll every 500-1000 ms, at most 8 seconds, until terminal or timeout. */
    private suspend fun pollGuestDuringSplash(initial: GuestAccount) {
        var guest = initial
        var elapsed = 0L
        while (
            elapsed < 8_000L &&
            !guestSurfaceVisible &&
            container.session.guestLocalMode() != 1 &&
            shouldKeepPolling(guest)
        ) {
            val step = Random.nextLong(500L, 1_001L)
            delay(step)
            elapsed += step
            val previousHideMode = container.session.guestLocalMode()
            when (val result = container.accountRepository.ensureGuestAccount()) {
                is ApiResult.Success -> {
                    guest = result.value
                    if (applyGuestPoll(result.value, previousHideMode)) return
                }

                is ApiResult.Failure -> Unit
            }
        }
    }

    /**
     * Home/login phase: every 1 second for the first 3 minutes, then every 5 seconds.
     */
    private fun startGuestPollingIfNeeded() {
        if (!container.attributionBootstrap.ready.value) return
        if (container.session.guestLocalMode() == 1) return
        if (!guestSurfaceVisible || !container.session.guestPollRefresh()) return
        if (guestPollingJob?.isActive == true) return
        if (guestPollingFirstStartedAt == 0L) {
            guestPollingFirstStartedAt = SystemClock.elapsedRealtime()
        }
        guestPollingJob = viewModelScope.launch {
            delay(1_000L)
            while (
                guestSurfaceVisible &&
                container.session.guestPollRefresh() &&
                container.session.guestLocalMode() != 1
            ) {
                val previousHideMode = container.session.guestLocalMode()
                when (val result = container.accountRepository.ensureGuestAccount()) {
                    is ApiResult.Success -> {
                        if (applyGuestPoll(result.value, previousHideMode)) return@launch
                    }

                    is ApiResult.Failure -> Unit
                }
                val elapsed = SystemClock.elapsedRealtime() - guestPollingFirstStartedAt
                delay(if (elapsed < 180_000L) 1_000L else 5_000L)
            }
        }
    }

    /** Returns true when polling has reached the terminal state or must stop. */
    private fun applyGuestPoll(guest: GuestAccount, previousHideMode: Int): Boolean {
        _state.update { it.copy(guest = guest) }
        val returnedHideMode = guest.hideMode.toInt()
        // A different HideMode from the one saved before this request drops the home
        // list cache and loads the layout and list again. The same value does not.
        val hideModeChanged = returnedHideMode != previousHideMode
        val hideModeActive = guest.hideMode == 1L
        if (hideModeChanged) {
            hideModeRefreshApplied = true
            if (_state.value.bootstrapping) {
                pendingHideModeRefresh = true
            } else {
                refreshHomeForHideMode()
            }
        }
        container.session.setGuestLocalMode(returnedHideMode)
        if (hideModeActive) {
            container.session.setGuestPollRefresh(false)
            stopGuestPolling()
            return true
        }
        if (!shouldKeepPolling(guest)) {
            container.session.setGuestPollRefresh(false)
            stopGuestPolling()
            return true
        }
        return false
    }

    private fun shouldKeepPolling(guest: GuestAccount): Boolean =
        GuestPollingRules.shouldKeepPolling(guest.status, guest.polling, guest.hideMode)

    private fun stopGuestPolling() {
        guestPollingJob?.cancel()
        guestPollingJob = null
    }

    private var homeRefreshGeneration = 0

    /**
     * hide mode 1 finished the rollout: drop layout/template caches and rebuild the home tabs.
     * Same category ids keep the current tab; changed ids rebuild the tab list from the new layout.
     */
    private fun refreshHomeForHideMode() {
        val generation = ++homeRefreshGeneration
        feedCache.clear()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                container.homeCache.clearFeeds()
                clearCoverAndDetailCaches()
            }
            val layout = when (val result = loadLayoutTracked()) {
                is ApiResult.Success -> result.value.takeIf { it.hasApiTabs() } ?: return@launch
                is ApiResult.Failure -> return@launch
            }
            if (generation != homeRefreshGeneration) return@launch
            container.homeCache.writeLayout(layout)
            val previousTypes = _state.value.homeTabs.map { it.categoryType }
            val nextTypes = layout.tabs.map { it.categoryType }
            val selected = if (previousTypes == nextTypes && nextTypes.isNotEmpty()) {
                _state.value.selectedCategoryType.takeIf { it in nextTypes } ?: nextTypes.first()
            } else {
                layout.tabs.firstOrNull()?.categoryType
            }
            if (selected == null) return@launch
            _state.update {
                it.copy(
                    homeTabs = layout.tabs,
                    selectedCategoryType = selected,
                    homeFeed = HomeFeed.EMPTY,
                    feedLoading = true,
                    feedError = null,
                )
            }
            trackShownTab(layout.tabs.firstOrNull()?.categoryType ?: selected, force = true)
            loadFeedInternal(selected, force = true)
        }
    }

    /**
     * Drop the previous account's visible data before the home screen opens.
     * The next layout and list requests fill it back in.
     */
    private fun discardPreviousSessionContent() {
        sessionFeedStale = true
        feedLoadGeneration += 1
        feedCache.clear()
        _state.update {
            it.copy(
                account = AccountInfo.EMPTY,
                accountToken = "",
                homeFeed = HomeFeed.EMPTY,
                feedLoading = true,
                feedError = null,
                works = emptyList(),
                runningWorks = emptyList(),
                pendingCompletedWorks = emptyList(),
                worksLoading = false,
                worksLoadingMore = false,
                worksRefreshing = false,
                worksPage = 0,
                worksHasMore = true,
                runningWorksPage = 0,
                runningWorksHasMore = true,
                worksError = null,
                ledgerEntries = emptyList(),
                ledgerLoaded = false,
                ledgerPage = 0,
                ledgerHasMore = true,
                ledgerError = null,
                ledgerLoading = false,
                ledgerLoadingMore = false,
                ledgerRefreshing = false,
                chatUnreadCount = 0,
                complaintMessages = emptyList(),
                complaintPage = 0,
                complaintHasMore = true,
                complaintError = null,
            )
        }
    }

    private suspend fun loadFeedInternal(categoryType: Long, force: Boolean = false) {
        val generation = feedLoadGeneration
        if (!force && !sessionFeedStale) {
            feedCache[categoryType]?.let { cached ->
                if (generation != feedLoadGeneration) return
                if (isCurrentTab(categoryType)) {
                    _state.update { it.copy(homeFeed = cached, feedLoading = false, feedError = null) }
                    trackListSuccess(categoryType, cached)
                }
                return
            }
            // After a process restart the in-memory cache is empty; use the disk feed first.
            val diskFeed = withContext(Dispatchers.IO) {
                container.homeCache.readFeed(categoryType)
            }
            if (generation != feedLoadGeneration) return
            if (diskFeed != null) {
                feedCache[categoryType] = diskFeed
                if (isCurrentTab(categoryType)) {
                    _state.update {
                        it.copy(homeFeed = diskFeed, feedLoading = false, feedError = null)
                    }
                    trackListSuccess(categoryType, diskFeed)
                }
                return
            }
        }
        if (generation != feedLoadGeneration) return
        if (isCurrentTab(categoryType)) {
            shownListType = null
            listRequestType = null
            trackListRequestStart(categoryType)
            _state.update { it.copy(feedLoading = true, feedError = null) }
        }
        when (val result = container.homeRepository.loadFeed(categoryType)) {
            is ApiResult.Success -> {
                if (generation != feedLoadGeneration) return
                feedCache[categoryType] = result.value
                container.homeCache.writeFeed(categoryType, result.value)
                if (isCurrentTab(categoryType)) {
                    _state.update { it.copy(homeFeed = result.value, feedLoading = false) }
                    trackListSuccess(categoryType, result.value)
                }
            }

            is ApiResult.Failure -> if (generation == feedLoadGeneration && isCurrentTab(categoryType)) {
                _state.update { it.copy(feedLoading = false, feedError = result.message) }
                trackListFailure(categoryType, result.message)
            }
        }
    }

    /** When switching tabs quickly, the results of the old request cannot overwrite the interface of the current tab. */
    private fun isCurrentTab(categoryType: Long): Boolean =
        _state.value.selectedCategoryType == categoryType

    /**
     * Warm the disk feed/image cache for the other home categories (Video, Photo, ...), so they
     * are usable immediately after a restart even if the user never opened them in this process.
     */
    private fun prefetchRemainingFeeds(tabs: List<HomeTab>, selectedType: Long) {
        val types = tabs.map { it.categoryType }.filter { it != selectedType }
        if (types.isEmpty()) return
        viewModelScope.launch {
            types.forEach { type ->
                loadFeedInternal(type, force = true)
                val feed = feedCache[type] ?: return@forEach
                feed.sections
                    .flatMap { it.items }
                    .asSequence()
                    .map { it.imageUrl }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .take(12)
                    .forEach { url ->
                        container.imageLoader.enqueue(
                            ImageRequest.Builder(getApplication())
                                .data(url)
                                .size(720)
                                .build(),
                        )
                    }
            }
        }
    }

    /** Show the last successful home layout/feed immediately, then refresh from the network. */
    private suspend fun applyHomeCache() {
        val layout = withContext(Dispatchers.IO) { container.homeCache.readLayout() }
            ?.takeIf { it.hasApiTabs() } ?: return
        val tabs = layout.tabs
        if (tabs.isEmpty()) return
        val type = tabs.first().categoryType
        val feed = withContext(Dispatchers.IO) { container.homeCache.readFeed(type) }
        if (feed != null) feedCache[type] = feed
        _state.update {
            it.copy(
                homeTabs = tabs,
                selectedCategoryType = type,
                homeFeed = feed ?: HomeFeed.EMPTY,
                feedLoading = feed == null,
                feedError = null,
            )
        }
    }

    /** After successful login, reload account info, the layout, and every category list. */
    private suspend fun refreshAfterSignIn() {
        // A different account was signed in during this run (logout then login/re-signup): notices
        // already shown for the previous account must not block the migration notice of this one.
        // A guest inheriting the migration notice is still handled by the in-flight check.
        val accountKey = noticeAccountKey()
        if (migrationShownAccounts.isNotEmpty() &&
            !migrationShownAccounts.contains(accountKey) &&
            !accountsShownMigrationInitially.contains(accountKey)
        ) {
            migrationShownAccounts.clear()
            guestMigrationInherited = false
        }
        // Drop every category list before the new session's layout returns. Logout already
        // deletes these files; a guest reload can write them again before this login.
        sessionFeedStale = true
        feedCache.clear()
        withContext(Dispatchers.IO) { container.homeCache.clearFeeds() }
        feedLoadGeneration += 1
        feedCache.clear()
        val accountGeneration = feedLoadGeneration
        val accountToken = container.session.state.value.authorization
        when (val result = container.accountRepository.loadAccountInfo()) {
            is ApiResult.Success -> {
                if (accountStillCurrent(accountGeneration, accountToken)) {
                    _state.update { it.copy(account = result.value, accountToken = accountToken) }
                }
            }
            is ApiResult.Failure -> Unit
        }
        // The ledger endpoint needs a signed-in session, so reload it after login.
        _state.update {
            it.copy(ledgerLoaded = false, ledgerEntries = emptyList(), ledgerError = null)
        }
        // Login changes the session, so the layout is fetched again. A failed fetch keeps the
        // tabs already on screen and does not emit gtb.
        val layoutResult = loadLayoutTracked()
        if (layoutResult is ApiResult.Success && layoutResult.value.hasApiTabs()) {
            container.homeCache.writeLayout(layoutResult.value)
            _state.update { it.copy(homeTabs = layoutResult.value.tabs) }
        } else if (layoutResult is ApiResult.Failure) {
            container.eventJournal.noteLayoutFailed()
        }
        // A successful sign-in always opens the first home tab, not the tab selected before login.
        val tabs = _state.value.homeTabs
        val type = tabs.firstOrNull()?.categoryType
            ?: _state.value.selectedCategoryType.takeIf { it > 0L }
            ?: run {
                sessionFeedStale = false
                return
            }
        if (_state.value.selectedCategoryType != type) {
            _state.update {
                it.copy(
                    selectedCategoryType = type,
                    homeFeed = HomeFeed.EMPTY,
                    feedLoading = true,
                    feedError = null,
                )
            }
        }
        if (layoutResult is ApiResult.Success) {
            trackShownTab(type, force = true)
        }
        try {
            loadFeedInternal(type, force = true)
            prefetchRemainingFeeds(tabs.ifEmpty { _state.value.homeTabs }, type)
        } finally {
            sessionFeedStale = false
        }
    }

    fun track(type: String, vararg args: Any?) {
        container.eventJournal.add(type, *args)
    }

    fun prepareRecharge(source: Int) {
        container.eventJournal.prepareRecharge(source)
    }

    fun onRechargePageShown() {
        container.eventJournal.add("pch", container.eventJournal.lastRechargeSource())
    }

    fun promptLogin(source: Int) {
        loginSource = source
        loginPrompted = true
        container.eventJournal.add("lgpe", source)
    }

    /** Token expiry is not the cold-start auto login. Source 5 is the other-entry bucket. */
    fun noteExpiredLogin() {
        loginSource = 5
        loginPrompted = true
        container.eventJournal.add("lgpe", 5)
    }

    fun onLoginPageShown() {
        if (!loginPrompted) {
            loginSource = 0
            container.eventJournal.add("lgpe", 0)
        }
        loginPrompted = false
        container.eventJournal.add("lgp", loginSource)
    }

    fun onLoginClosed() {
        container.eventJournal.add("lgc")
    }

    fun onLoginMethodTapped(type: Int) {
        container.eventJournal.add("lgt", type)
    }

    fun trackPaymentLaunch() {
        container.eventJournal.add("p", payChannel)
    }

    fun trackPaymentSuccess() {
        container.eventJournal.add("ps", payChannel, payProductId, payAmount)
    }

    fun trackPaymentFailed(type: String, message: String) {
        container.eventJournal.add("pf", payChannel, type, payProductId, payAmount, message)
        // Custom-view toasts are dropped while the Play sheet is closing. A platform toast remains.
        if (type == "c") toastPlatform("Payment cancelled.")
    }

    private var loginSource: Int = 0
    private var loginPrompted: Boolean = false
    private var payChannel: Long = GOOGLE_CHANNEL
    private var payProductId: Long = 0L
    private var payAmount: String = "0"

    /** Channel, product and amount for the checkout that is still open, including after a process restart. */
    private fun checkoutPayment(): CheckoutOrderStore.Pending {
        val pending = CheckoutOrderStore.readPending(getApplication())
        if (pending != null) return pending
        return CheckoutOrderStore.Pending(
            orderId = "",
            channel = payChannel,
            productId = payProductId,
            amount = payAmount,
        )
    }
    private var shownTabType: Long? = null
    private var shownListType: Long? = null
    private var listRequestType: Long? = null

    /**
     * Profile back onto the category that is already selected. The feed is not reloaded.
     * Report the tab switch, and the list sequence for the data already on screen.
     */
    fun trackVisibleTabAgain(categoryType: Long) {
        trackShownTab(categoryType, force = true)
        val current = _state.value
        if (current.feedLoading) return
        if (current.feedError != null && current.homeFeed.sections.isEmpty()) return
        listRequestType = null
        trackListSuccess(categoryType, current.homeFeed)
    }

    /** Reports a layout fetch without changing the tabs on screen. */
    private suspend fun reportSessionLayout() {
        when (val result = loadLayoutTracked()) {
            is ApiResult.Success -> {
                val first = result.value.tabs.firstOrNull()
                shownTabType = first?.categoryType
                shownListType = null
                container.eventJournal.add("gtb", first?.title.orEmpty())
            }
            is ApiResult.Failure -> container.eventJournal.noteLayoutFailed()
        }
    }

    private suspend fun loadLayoutTracked(): ApiResult<HomeLayout> {
        container.eventJournal.add("gls")
        val result = container.homeRepository.loadLayout()
        when (result) {
            is ApiResult.Success -> container.eventJournal.add("gle", result.value.tabs.size)
            is ApiResult.Failure -> container.eventJournal.add("gle", -1, result.message)
        }
        return result
    }

    private fun trackShownTab(categoryType: Long, force: Boolean = false) {
        if (!force && shownTabType == categoryType) return
        shownTabType = categoryType
        shownListType = null
        val title = _state.value.homeTabs.firstOrNull { it.categoryType == categoryType }?.title.orEmpty()
        container.eventJournal.add("gtb", title)
    }

    private fun trackListRequestStart(categoryType: Long) {
        if (!isCurrentTab(categoryType) || listRequestType == categoryType) return
        listRequestType = categoryType
        container.eventJournal.add("slt", categoryType)
    }

    private fun trackListSuccess(categoryType: Long, feed: HomeFeed) {
        if (!isCurrentTab(categoryType) || shownListType == categoryType) return
        if (listRequestType != categoryType) {
            container.eventJournal.add("slt", categoryType)
        }
        listRequestType = null
        shownListType = categoryType
        val raw = if (feed.sourceListCount > 0) feed.sourceListCount else feed.sections.size
        val shown = if (feed.displayableListCount >= 0) feed.displayableListCount else feed.sections.size
        container.eventJournal.add("slts", categoryType, raw)
        container.eventJournal.add("stmp", categoryType, shown)
    }

    private fun trackListFailure(categoryType: Long, message: String) {
        if (!isCurrentTab(categoryType)) return
        if (listRequestType != categoryType) {
            container.eventJournal.add("slt", categoryType)
        }
        listRequestType = null
        container.eventJournal.add("sltf", categoryType, message)
    }

    private fun photoFormat(uri: Uri): String {
        val mime = getApplication<Application>().contentResolver.getType(uri).orEmpty()
        return when {
            mime.contains("png") -> "png"
            mime.contains("webp") -> "webp"
            else -> "jpg"
        }
    }

    private fun formatMoney(value: Double): String =
        java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
}

private const val SEEN_TUTORIAL_TYPES = "seen_tutorial_types"

/** Shown after a delayed Google Play payment, once the user is back on Recharge. */
private const val PLAY_PENDING_MESSAGE = "Your Google Play purchase is pending confirmation."

/** Shown when a previously delayed Google Play payment finally clears and is credited. */
private const val DELAYED_SETTLED_MESSAGE = "Delayed payment received. Your credits have been updated."
