package com.krealoop.loopsmith.telemetry

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.krealoop.loopsmith.KreaLoopApplication
import com.krealoop.loopsmith.data.network.ApiConfig
import com.krealoop.loopsmith.data.network.ApiService
import com.krealoop.loopsmith.data.network.RequestBodies
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import java.util.ArrayDeque

/**
 * Buffers v3 events, keeps attribution → guest → layout → tab order, and uploads
 * them through `/gsihobvhefy` when basic-info allows client reporting.
 *
 * Recording an event does not change the caller's control flow.
 */
class EventJournal(
    context: Context,
    private val api: ApiService,
    private val bodies: RequestBodies,
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val uploadMutex = Mutex()

    private val logList = ArrayDeque<String>()
    private val held = ArrayDeque<Pending>()
    private val tplReported = mutableSetOf<String>()
    private val simgReported = mutableSetOf<String>()
    private val rechargeStarted = mutableSetOf<String>()
    private val rechargeFinished = mutableSetOf<String>()

    private var configured = false
    private var allow = false
    private var attributionSettled = false
    private var guestSettled = false
    private var tabReported = false
    private var listReported = false
    private var rvEmitted = false
    private var guestResultRecorded = false
    private var guestCalls = 0
    private var attriReported = false
    private var gtbCommitted = false
    private var attreReported = false
    private var attreSuccessReported = false
    private var attreErrorReported = false
    private var cmptReported = false
    private var pollJob: Job? = null
    @Volatile
    private var deferFlush = false
    private var nextRechargeSource: Int? = null
    private var lastRechargeSource: Int = 0
    private var lateIntervalMs: Long = 30_000L

    init {
        val saved = prefs.getString(KEY_LOG, "").orEmpty().lineSequence().filter { it.isNotBlank() }
        val unfinished = prefs.getString(KEY_HELD, "").orEmpty().lineSequence().filter { it.isNotBlank() }
        logList.addAll(saved)
        logList.addAll(unfinished)
        if (unfinished.any()) {
            prefs.edit()
                .putString(KEY_LOG, logList.joinToString("\n"))
                .remove(KEY_HELD)
                .apply()
        }
        rechargeStarted.addAll(prefs.getStringSet(KEY_STARTED, emptySet()).orEmpty())
        rechargeFinished.addAll(prefs.getStringSet(KEY_FINISHED, emptySet()).orEmpty())
    }

    fun configure(allowReport: Boolean, lateIntervalMs: Long = 30_000L) {
        synchronized(lock) {
            configured = true
            if (lateIntervalMs > 0L) this.lateIntervalMs = lateIntervalMs
            if (!allowReport) {
                allow = false
                pollJob?.cancel()
                pollJob = null
                logList.clear()
                held.clear()
                persistLocked()
                return
            }
            if (allow) {
                scope.launch { uploadOnce() }
                return
            }
            allow = true
        }
        scope.launch { uploadOnce() }
        startPolling()
    }

    fun add(type: String, vararg args: Any?): Boolean {
        val textArgs = args.map { it?.toString().orEmpty() }
        val pending = Pending(type, textArgs, System.currentTimeMillis())
        synchronized(lock) {
            if (configured && !allow) return false
            if (!acceptLocked(pending)) return false
            val reason = holdReasonLocked(pending)
            if (reason != null) {
                held.add(pending)
                persistLocked()
                return true
            }
            commitLocked(pending)
            if (!deferFlush) flushHeldLocked()
            return true
        }
    }

    /**
     * A stored attribution payload is enough to release the cold-start chain.
     * The live platform callback still reports attre and cmpt on its own.
     */
    fun noteAttributionCached() {
        synchronized(lock) {
            if (attributionSettled) return
            attributionSettled = true
            flushHeldLocked()
        }
    }

    /** Commits attre, then cmpt when this callback is consistent with the stored payload. */
    fun onAttributionReady(matchedCache: Boolean) {
        deferFlush = true
        try {
            add("attre", "af")
            if (matchedCache) add("cmpt", "af")
        } finally {
            synchronized(lock) {
                deferFlush = false
                flushHeldLocked()
            }
        }
    }

    /** Stores the source of the click that is about to open the recharge page. */
    fun prepareRecharge(source: Int) {
        nextRechargeSource = source
    }

    fun takeRechargeSource(): Int {
        val value = nextRechargeSource ?: lastRechargeSource
        nextRechargeSource = null
        lastRechargeSource = value
        return value
    }

    fun lastRechargeSource(): Int = lastRechargeSource

    fun onGuestNetworkStarting() {
        synchronized(lock) { guestCalls += 1 }
        add("rv")
    }

    fun onGuestNetworkFinished(success: Boolean, hideMode: Long, message: String) {
        val record = synchronized(lock) {
            guestCalls = (guestCalls - 1).coerceAtLeast(0)
            if (guestResultRecorded) return
            guestResultRecorded = true
            true
        }
        if (!record) return
        if (success) add("rs", hideMode) else add("rf", message)
    }

    /**
     * Layout events are held until a guest result exists. Call this only when this launch
     * will not send the guest request, so those events are not kept forever.
     */
    /**
     * Layout failed, so there is no `gtb`. Open the tab gate without emitting one,
     * and keep home purchase checks held until the list result.
     */
    fun noteLayoutFailed() {
        synchronized(lock) {
            tabReported = true
            flushHeldLocked()
        }
    }

    /**
     * This launch does not call the guest API because the rollout is already settled.
     * Report the cold-start guest step with the settled hide mode, without a new request.
     */
    /** The guest request was not sent. Keep rv → rf in the chain and do not leave layout held. */
    fun noteGuestRefused(message: String) {
        val fresh = synchronized(lock) {
            if (guestResultRecorded || rvEmitted || guestCalls > 0) false else {
                guestResultRecorded = true
                true
            }
        }
        if (!fresh) return
        add("rv")
        add("rf", message.ifBlank { "Attribution is not ready" })
    }

    fun noteGuestSkipped() {
        synchronized(lock) {
            if (guestSettled || guestCalls > 0 || rvEmitted) return
            guestSettled = true
            flushHeldLocked()
        }
    }

    fun trackRechargeCheckStart(channel: Long, orderId: String) {
        if (orderId.isBlank()) return
        val fresh = synchronized(lock) { rechargeStarted.add(orderId) }
        if (!fresh) return
        synchronized(lock) { persistLocked() }
        add("c", channel, orderId)
    }

    fun trackRechargeCheckResult(
        channel: Long,
        orderId: String,
        success: Boolean,
        message: String = "",
    ) {
        if (orderId.isBlank()) return
        val fresh = synchronized(lock) { rechargeFinished.add(orderId) }
        if (!fresh) return
        synchronized(lock) { persistLocked() }
        if (success) add("cs", channel, orderId) else add("cf", channel, orderId, message)
    }

    suspend fun flushAll() {
        synchronized(lock) {
            if (!allow) return
            attributionSettled = true
            attriReported = true
            guestSettled = true
            tabReported = true
            gtbCommitted = true
            listReported = true
            flushHeldLocked()
        }
        while (synchronized(lock) { logList.isNotEmpty() }) {
            if (!hasNetwork()) return
            uploadOnce()
            if (synchronized(lock) { logList.isEmpty() }) return
            delay(1_000)
        }
    }

    private fun hasNetwork(): Boolean {
        val manager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun acceptLocked(pending: Pending): Boolean {
        when (pending.type) {
            "rv" -> {
                if (rvEmitted) return false
                rvEmitted = true
            }
            "attre" -> {
                val successForm = pending.args.size <= 1
                if (successForm) {
                    if (attreSuccessReported || attreErrorReported) return false
                    attreSuccessReported = true
                } else {
                    if (attreErrorReported) return false
                    attreErrorReported = true
                }
                attreReported = true
            }
            "cmpt" -> {
                if (cmptReported) return false
                cmptReported = true
            }
            "tpl" -> {
                val templateId = pending.args.getOrNull(1).orEmpty()
                if (templateId.isBlank() || !tplReported.add(templateId)) return false
            }
            "tpbf" -> tplReported.remove(pending.args.firstOrNull().orEmpty())
            "simg" -> {
                val templateId = pending.args.firstOrNull().orEmpty()
                if (templateId.isBlank() || templateId == "0" || !simgReported.add(templateId)) return false
            }
        }
        return true
    }

    private fun holdReasonLocked(pending: Pending): String? {
        val type = pending.type
        if ((type in AFTER_ATTRIBUTION || type in AFTER_GUEST) && !attributionSettled) {
            return "attribution"
        }
        if (type in AFTER_COLD_CHAIN && !attriReported) return "attri"
        if (type in AFTER_GUEST && !guestSettled) return "guest"
        if ((type in AFTER_SHOWN || type in AFTER_LIST) && !gtbCommitted) return "gtb"
        if (type in AFTER_SHOWN && !listReported) return "shown"
        if (type in AFTER_LIST && !listReported) return "list"
        return null
    }

    private fun commitLocked(pending: Pending) {
        when (pending.type) {
            "attri" -> attriReported = true
            "attre" -> attributionSettled = true
            "rs", "rf" -> guestSettled = true
            "gtb" -> {
                tabReported = true
                gtbCommitted = true
            }
            "stmp", "sltf" -> listReported = true
        }
        val at = if (pending.type == "q" || pending.type == "qe" || pending.type == "simg") {
            System.currentTimeMillis()
        } else {
            pending.at
        }
        val line = EventFormat.format(pending.type, at, pending.args)
        logList.add(line)
        persistLocked()
        if (isAttributionFailure(pending)) Log.e(TAG, line) else Log.d(TAG, line)
    }

    /** Init failure (`attri` + `e`) and callback failure (`attre` + `e`) show in red. */
    private fun isAttributionFailure(pending: Pending): Boolean {
        if (pending.type != "attri" && pending.type != "attre") return false
        return pending.args.getOrNull(1) == "e"
    }

    private fun flushHeldLocked() {
        if (!attributionSettled) return
        releaseLocked(AFTER_ATTRIBUTION)
        if (!guestSettled || !attriReported) return
        releaseLocked(AFTER_GUEST)
        if (!gtbCommitted || !listReported) return
        releaseLocked(AFTER_SHOWN)
        releaseLocked(AFTER_LIST)
    }

    private fun releaseLocked(types: Set<String>) {
        val ready = held.filter { it.type in types }
        if (ready.isEmpty()) return
        held.removeAll(ready.toSet())
        ready.forEach { commitLocked(it) }
    }

    private fun persistLocked() {
        val heldLines = held.joinToString("\n") { pending ->
            EventFormat.format(pending.type, pending.at, pending.args)
        }
        prefs.edit()
            .putString(KEY_LOG, logList.joinToString("\n"))
            .putString(KEY_HELD, heldLines)
            .putStringSet(KEY_STARTED, rechargeStarted.toSet())
            .putStringSet(KEY_FINISHED, rechargeFinished.toSet())
            .apply()
    }

    private fun startPolling() {
        pollJob?.cancel()
        val later = lateIntervalMs
        pollJob = scope.launch {
            repeat(20) {
                delay(5_000)
                uploadOnce()
            }
            while (isActive) {
                delay(later)
                uploadOnce()
            }
        }
    }

    private suspend fun uploadOnce() {
        uploadMutex.withLock {
            val batch = synchronized(lock) {
                if (!allow || logList.isEmpty()) return
                logList.toList()
            }
            val payload = JSONArray(batch).toString()
            val uploaded = runCatching {
                val response = api.recordEvent(bodies.recordEvent("v3", payload))
                response.aiygtaghdjo == ApiConfig.STATUS_OK
            }.getOrDefault(false)
            if (!uploaded) return
            synchronized(lock) {
                batch.forEach { item -> logList.remove(item) }
                persistLocked()
            }
        }
    }

    private data class Pending(
        val type: String,
        val args: List<String>,
        val at: Long,
    )

    private companion object {
        const val TAG = "KreaEvent"
        const val PREFS = "krea_event_journal"
        const val KEY_LOG = "log"
        const val KEY_HELD = "held"
        const val KEY_STARTED = "recharge_started"
        const val KEY_FINISHED = "recharge_finished"
        val AFTER_ATTRIBUTION = setOf("rv", "rs", "rf")
        val AFTER_GUEST = setOf("gls", "gle", "gtb", "slt", "slts", "sltf", "stmp")
        /** Layout, list, and purchase checks stay behind attri, then q/qe/simg stay behind gtb. */
        val AFTER_COLD_CHAIN = AFTER_GUEST + setOf("q", "qe", "simg")
        /** Unverified-purchase checks. Released after gtb and the visible list result. */
        val AFTER_SHOWN = setOf("q", "qe")
        val AFTER_LIST = setOf("simg")
    }
}

fun Context.kreaEvents(): EventJournal =
    (applicationContext as KreaLoopApplication).container.eventJournal
