package com.krealoop.loopsmith.attribution


import android.app.Application
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.krealoop.loopsmith.data.model.AttributionInfo
import com.krealoop.loopsmith.data.network.ApiConfig
import com.krealoop.loopsmith.data.network.ApiService
import com.krealoop.loopsmith.data.network.ApiSession
import com.krealoop.loopsmith.data.network.AttributionSettings
import com.krealoop.loopsmith.data.network.RequestBodies
import com.krealoop.loopsmith.data.network.hasWorkingNetwork
import com.krealoop.loopsmith.telemetry.EventJournal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Attribution enabler, implemented in both sources, see [AttributionSettings] for the default value:
 *
 * - SDK mode (default): initialize AppsFlyer → `start()` → wait for the first conversion callback and write the map into the session
 * - Simulation mode: Do not start the SDK, adjust `/cceefmzfcmw` (`times=1`, add `times=2` after 1 second),
 * The request header `X-Af-Mock` is `"1"`
 *
 * A successful payload is stored in the session and reused on the next cold start. When that cache
 * exists, startup continues immediately and the current source keeps fetching in parallel. A new
 * payload replaces the cached one as soon as it arrives.
 * The startup process only requires `awaitStartupReady()`, and it is released after the timeout; switching the source (debug page) will re-pull immediately.
 */
class AttributionBootstrap(
    private val application: Application,
    private val api: ApiService,
    private val session: ApiSession,
    private val bodies: RequestBodies,
    private val events: EventJournal,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val started = AtomicBoolean(false)
    private val statusFlow = MutableStateFlow(AttributionStatus())
    private val _ready = MutableStateFlow(false)
    private val _attributionReplaced = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    private val _mock = MutableStateFlow(AttributionSettings.useMock(application))
    private val awaitLock = Mutex()
    private val startupWaitFinished = AtomicBoolean(false)
    private var fetchJob: Job? = null
    @Volatile
    private var guestRefreshAfterSwitch = false

    @Volatile
    private var appsFlyer: AppsFlyerAttribution? = null

    /** Whether the attribution has produced results (failures are also counted to avoid getting stuck on the startup page). */
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    /**
     * Fired when a later AppsFlyer callback stores a payload that differs from the one already
     * cached. The guest-account request should run again immediately.
     */
    val attributionReplaced: SharedFlow<Unit> = _attributionReplaced.asSharedFlow()

    /** Whether to use simulated attribution currently. */
    val mock: StateFlow<Boolean> = _mock.asStateFlow()

    val state: StateFlow<AttributionInfo> = combine(
        session.state,
        statusFlow,
        _mock,
    ) { sessionState, status, mock ->
        AttributionInfo(
            source = sessionState.attributionSource.ifBlank { status.source },
            status = status.status,
            mediaSource = sessionState.mediaSource,
            campaign = sessionState.campaign,
            appsFlyerId = sessionState.appsFlyerId,
            payloadJson = sessionState.attributionJson,
            pending = status.pending && sessionState.attributionJson.isBlank(),
            error = status.error,
            mock = mock,
        )
    }.stateIn(
        scope,
        SharingStarted.Eagerly,
        AttributionInfo(pending = true, mock = _mock.value),
    )

    fun start() {
        if (!started.compareAndSet(false, true)) return
        // Cache and the live fetch run together. A stored payload lets startup continue at once;
        // the fetch below still runs and replaces that payload when a new one arrives.
        promoteCachedAttribution()
        events.add("a", if (hasCachedAttribution()) 1 else 0)
        runCurrentMode()
    }

    /** Same check the splash uses to skip the attribution wait. */
    fun hasCachedAttribution(): Boolean = session.state.value.attributionJson.isNotBlank()

    /**
     * Re-pull immediately after switching attribution sources.
     *
     * Note: AppsFlyer's `start()` can only be effectively called once per process. When switching back to SDK from simulation mode,
     * If this process has already started the SDK, you can only use the existing callback or restart the app to get new conversion data.
     */
    fun setUseMock(value: Boolean) {
        if (_mock.value == value) return
        AttributionSettings.setUseMock(application, value)
        session.clearAll()
        guestRefreshAfterSwitch = true
        _mock.value = value
        _ready.value = false
        statusFlow.value = AttributionStatus(pending = true)
        runCurrentMode()
    }

    /** Re-pull the attribution data from the current source. */
    fun refresh() {
        _ready.value = false
        statusFlow.value = AttributionStatus(pending = true)
        runCurrentMode()
    }

    /**
     * Startup only: wait at most [timeoutMillis]. No other page or login flow calls this.
     */
    suspend fun awaitStartupReady(timeoutMillis: Long = ApiConfig.ATTRIBUTION_TIMEOUT_MILLIS) {
        if (_ready.value || startupWaitFinished.get()) return
        awaitLock.withLock {
            if (_ready.value || startupWaitFinished.get()) return@withLock
            withTimeoutOrNull(timeoutMillis) { _ready.first { it } }
            startupWaitFinished.set(true)
            if (!_ready.value) {
                statusFlow.update {
                    it.copy(
                        pending = false,
                        error = it.error ?: "Attribution timed out; startup continues and will update when the callback arrives",
                    )
                }
            }
        }
    }

    /** Compatible with old calls: only meaningful for simulation mode. */
    fun refreshMockAttribution() {
        if (_mock.value) refresh()
    }

    private fun runCurrentMode() {
        fetchJob?.cancel()
        fetchJob = scope.launch {
            if (_mock.value) runMockAttribution() else runAppsFlyer()
        }
    }

    private suspend fun runMockAttribution() {
        events.add("attrs", "af")
        promoteCachedAttribution()
        statusFlow.update {
            it.copy(pending = session.state.value.attributionJson.isBlank(), error = null, source = SOURCE_MOCK, status = "")
        }
        val beforeFirst = session.state.value.attributionJson
        val first = fetchMockAttribution(times = 1L)
        if (first) {
            events.add("attri", "af", "s")
            val afterFirst = session.state.value.attributionJson
            events.onAttributionReady(attributionConsistent(beforeFirst, afterFirst))
            // Use the first payload immediately; the second round refreshes the headers later.
            statusFlow.update { it.copy(pending = false, error = null) }
            _ready.value = true
        }
        delay(1_000)
        val beforeSecond = session.state.value.attributionJson
        val second = fetchMockAttribution(times = 2L)
        if (second) {
            if (!first) events.add("attri", "af", "s")
            val afterSecond = session.state.value.attributionJson
            events.onAttributionReady(attributionConsistent(beforeSecond, afterSecond))
            statusFlow.update { it.copy(pending = false, error = null) }
            _ready.value = true
        } else if (!first && session.state.value.attributionJson.isBlank()) {
            events.add("attri", "af", "e", "Mock attribution returned no usable data")
            events.add("attre", "af", "e", "Mock attribution returned no usable data")
            events.noteGuestSkipped()
            statusFlow.update {
                it.copy(
                    pending = false,
                    error = "Mock attribution returned no usable data (/cceefmzfcmw)",
                )
            }
            _ready.value = true
        }
    }

    private fun runAppsFlyer() {
        events.add("attrs", "af")
        promoteCachedAttribution()
        statusFlow.update {
            it.copy(
                pending = session.state.value.attributionJson.isBlank(),
                error = null,
                source = SOURCE_APPSFLYER,
            )
        }
        val existing = appsFlyer
        if (!hasWorkingNetwork(application)) {
            // The SDK often waits and then succeeds after reconnect, so the failure callbacks
            // never arrive. Keep the failure events now; upload still waits for basic config.
            val message = "No network"
            reportInitFailure(message)
            reportCallbackFailure(message)
        }
        if (existing == null) {
            val attribution = AppsFlyerAttribution(
                application = application,
                onConversion = ::handleConversion,
                onFailure = ::handleFailure,
                onInitSuccess = ::reportInitSuccess,
                onInitFailure = ::noteInitFailure,
                onCallbackFailure = ::reportCallbackFailure,
            )
            appsFlyer = attribution
            val startedSdk = runCatching { attribution.start() }
            if (startedSdk.isFailure) {
                reportInitFailure(startedSdk.exceptionOrNull()?.message ?: "AppsFlyer init failed")
            }
            session.updateAppsFlyerId(attribution.appsFlyerId())
        } else {
            existing.requestLatest()
            val id = existing.appsFlyerId()
            if (id.isNotBlank()) session.updateAppsFlyerId(id)
        }
    }

    /** A stored payload is enough to leave the startup wait. The in-flight fetch keeps running. */
    private fun promoteCachedAttribution() {
        if (!hasCachedAttribution()) return
        statusFlow.update { it.copy(pending = false, error = null) }
        _ready.value = true
        events.noteAttributionCached()
    }

    /**
     * The data that simulates the attribution interface does not have a schema and is parsed according to general rules:
     * Take `tnvykmtxwho` (or the first object field) → the first short string as the platform → the first object/JSON string as the payload.
     */
    private suspend fun fetchMockAttribution(times: Long): Boolean {
        val root = runCatching { api.mockAttributionRaw(bodies.mockAttribution(times)) }.getOrNull()
            ?: return false
        val status = runCatching {
            root.get("aiygtaghdjo")?.takeIf { it.isJsonPrimitive }?.asLong
        }.getOrNull() ?: return false
        if (status != ApiConfig.STATUS_OK) {
            return false
        }

        val data: JsonObject = root.getAsJsonObject("tnvykmtxwho")
            ?: root.entrySet().firstOrNull { it.value.isJsonObject }?.value?.asJsonObject
            ?: return false
        val rawPayload = AttributionPayload.findRawPayload(data) ?: return false
        if (!_mock.value) return false
        // Store the mock payload exactly as returned; do not inject, merge or reserialize it.
        session.updateAttributionRaw(rawPayload, SOURCE_MOCK)
        val parsedPayload = AttributionPayload.parseJsonObject(rawPayload).orEmpty()
        // Match VividCut: only replace a non-empty AppsFlyer ID; never clear an existing one.
        val mockAppsFlyerId = AttributionPayload.appsflyerIdOf(parsedPayload)
        if (mockAppsFlyerId.isNotBlank()) session.updateAppsFlyerId(mockAppsFlyerId)
        publishFreshAttribution()
        return true
    }

    private fun handleConversion(payload: Map<String, Any?>) {
        if (_mock.value) return
        val before = session.state.value.attributionJson
        if (payload.isNotEmpty()) {
            // Replace the cached payload outright so a new callback does not keep stale fields.
            session.updateAttribution(payload, SOURCE_APPSFLYER, merge = false)
        }
        val after = session.state.value.attributionJson
        val id = AttributionPayload.appsflyerIdOf(payload)
            .ifBlank { appsFlyer?.appsFlyerId().orEmpty() }
        if (id.isNotBlank()) session.updateAppsFlyerId(id)
        statusFlow.update {
            it.copy(
                pending = false,
                source = SOURCE_APPSFLYER,
                status = payload["af_status"]?.toString().orEmpty(),
                error = null,
            )
        }
        _ready.value = true
        events.onAttributionReady(attributionConsistent(before, after))
        // A later callback with the same payload does not send another guest request.
        // A different payload uses the same path as the first one: store, then request at once.
        // A source switch has just wiped the session, so the first new payload must request too.
        if (guestRefreshAfterSwitch) {
            publishFreshAttribution()
        } else if (before.isNotBlank() && after.isNotBlank() && !sameAttributionJson(before, after)) {
            _attributionReplaced.tryEmit(Unit)
        }
    }

    /** After a source switch, the first stored payload starts a new guest request. */
    private fun publishFreshAttribution() {
        if (!guestRefreshAfterSwitch || session.state.value.attributionJson.isBlank()) return
        guestRefreshAfterSwitch = false
        _attributionReplaced.tryEmit(Unit)
    }

    /**
     * Cold start reports cmpt when the callback matches the attribution kept locally.
     * A cleared install has nothing stored yet, so the first non-empty callback is that match.
     * Launch-only fields such as is_first_launch are ignored, otherwise a cached install
     * stops matching on the next cold start.
     */
    private fun attributionConsistent(before: String, after: String): Boolean {
        if (after.isBlank()) return false
        if (before.isBlank()) return true
        return sameAttributionJson(before, after)
    }

    private fun sameAttributionJson(left: String, right: String): Boolean {
        if (left == right) return true
        return runCatching {
            normalizedAttribution(left) == normalizedAttribution(right)
        }.getOrDefault(false)
    }

    private fun normalizedAttribution(json: String): JsonElement {
        val element = JsonParser.parseString(json)
        if (!element.isJsonObject) return element
        val copy = element.asJsonObject.deepCopy()
        VOLATILE_ATTRIBUTION_KEYS.forEach { copy.remove(it) }
        return copy
    }

    private val initResultReported = AtomicBoolean(false)
    private val initFailureReported = AtomicBoolean(false)
    private val callbackFailureReported = AtomicBoolean(false)

    @Volatile
    private var initError: String? = null

    /** Init success is the AppsFlyer start callback, not the return of `start()`. */
    private fun reportInitSuccess() {
        if (initFailureReported.get()) return
        if (!initResultReported.compareAndSet(false, true)) return
        events.add("attri", "af", "s")
    }

    /** First init failure is stored immediately. A later success does not erase it. */
    private fun noteInitFailure(message: String) {
        val text = message.ifBlank { "AppsFlyer init failed" }
        if (initError == null) initError = text
        reportInitFailure(text)
        reportCallbackFailure(text)
    }

    private fun reportInitFailure(message: String) {
        if (!initFailureReported.compareAndSet(false, true)) return
        events.add("attri", "af", "e", message.ifBlank { "AppsFlyer init failed" })
    }

    /** First AppsFlyer error callback is stored immediately, before the startup retry settles. */
    private fun reportCallbackFailure(message: String) {
        if (!callbackFailureReported.compareAndSet(false, true)) return
        events.add("attre", "af", "e", message.ifBlank { "attribution failed" })
    }

    private fun handleFailure(error: String) {
        if (_mock.value) return
        initError?.let(::reportInitFailure)
        events.add("attre", "af", "e", error.ifBlank { "attribution failed" })
        if (session.state.value.attributionJson.isBlank()) events.noteGuestSkipped()
        if (session.state.value.attributionJson.isNotBlank()) {
            // Keep the cached payload. A failed refresh must not block startup or clear it.
            statusFlow.update { it.copy(pending = false) }
            _ready.value = true
            return
        }
        statusFlow.update { it.copy(pending = false, error = error) }
        _ready.value = true
    }

    private data class AttributionStatus(
        val pending: Boolean = true,
        val source: String = "",
        val status: String = "",
        val error: String? = null,
    )

    private companion object {
        const val SOURCE_APPSFLYER = "appsflyer"
        const val SOURCE_MOCK = "mock"
        val VOLATILE_ATTRIBUTION_KEYS = setOf("is_first_launch")
    }
}