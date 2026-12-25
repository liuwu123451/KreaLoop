package com.krealoop.loopsmith.attribution

import android.app.Application
import android.os.Handler
import android.os.Looper
import com.appsflyer.AppsFlyerConversionListener
import com.appsflyer.AppsFlyerLib
import com.appsflyer.attribution.AppsFlyerRequestListener
import com.krealoop.loopsmith.BuildConfig
import com.krealoop.loopsmith.data.network.ApiConfig
import java.util.concurrent.atomic.AtomicBoolean

/**
 * AppsFlyer SDK wrapper.
 *
 * Initializes the SDK, forwards the first conversion callback, and exposes the AppsFlyer ID
 * (written into the gpsAdid request field). A conversion or launch failure is requested once
 * more before the failure is reported. Persistence stays in [AttributionBootstrap] / `ApiSession`.
 */
class AppsFlyerAttribution(
    private val application: Application,
    private val onConversion: (Map<String, Any?>) -> Unit,
    private val onFailure: (String) -> Unit,
    private val onInitSuccess: () -> Unit = {},
    private val onInitFailure: (String) -> Unit = {},
    private val onCallbackFailure: (String) -> Unit = {},
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val started = AtomicBoolean(false)
    private val succeeded = AtomicBoolean(false)
    private val failureDelivered = AtomicBoolean(false)
    private val retryUsed = AtomicBoolean(false)
    private val retryInFlight = AtomicBoolean(false)

    @Volatile
    private var retryCallback: Runnable? = null

    fun start() {
        if (!started.compareAndSet(false, true)) return
        val lib = AppsFlyerLib.getInstance()
        lib.setDebugLog(BuildConfig.DEBUG)
        lib.init(ApiConfig.AF_DEV_KEY, conversionListener, application)
        requestAttribution()
    }

    /** Ask the SDK for a conversion again after the stored payload was cleared. */
    fun requestLatest() {
        AppsFlyerLib.getInstance().setMinTimeBetweenSessions(0)
        AppsFlyerLib.getInstance().start(application, ApiConfig.AF_DEV_KEY, requestListener)
        mainHandler.postDelayed({ restoreSessionGap() }, RETRY_DELAY_MILLIS)
    }

    /** AppsFlyer ID, equivalent to gpsAdid (AppsFlyer ID) in the interface document. */
    fun appsFlyerId(): String = runCatching {
        AppsFlyerLib.getInstance().getAppsFlyerUID(application).orEmpty()
    }.getOrDefault("")

    /** Thin encapsulation of manual point burying/event reporting, used when receiving business events later. */
    fun logEvent(name: String, params: Map<String, Any> = emptyMap()) {
        runCatching { AppsFlyerLib.getInstance().logEvent(application, name, params) }
    }

    private val conversionListener = object : AppsFlyerConversionListener {
        override fun onConversionDataSuccess(data: MutableMap<String, Any>?) {
            onSdkSuccess(data?.toAttributionMap().orEmpty())
        }

        override fun onConversionDataFail(error: String?) {
            val message = error ?: "AppsFlyer conversion callback failed"
            onCallbackFailure(message)
            onSdkFailure(message)
        }

        override fun onAppOpenAttribution(data: MutableMap<String, String>?) {
            onSdkSuccess(data?.toAttributionMap().orEmpty())
        }

        override fun onAttributionFailure(error: String?) {
            val message = error ?: "AppsFlyer attribution failed"
            onCallbackFailure(message)
            onSdkFailure(message)
        }
    }

    private val requestListener = object : AppsFlyerRequestListener {
        override fun onSuccess() {
            onInitSuccess()
        }

        override fun onError(errorCode: Int, errorDesc: String) {
            val message = errorDesc.ifBlank { "AppsFlyer request failed ($errorCode)" }
            onInitFailure(message)
            onSdkFailure(message)
        }
    }

    private fun requestAttribution() {
        AppsFlyerLib.getInstance().start(application, ApiConfig.AF_DEV_KEY, requestListener)
    }

    private fun onSdkSuccess(payload: Map<String, Any?>) {
        succeeded.set(true)
        cancelScheduledRetry()
        if (retryUsed.get()) restoreSessionGap()
        onConversion(payload)
    }

    private fun onSdkFailure(message: String) {
        if (succeeded.get() || failureDelivered.get()) return
        if (retryUsed.get()) {
            deliverFailure(message)
            return
        }
        if (!retryInFlight.compareAndSet(false, true)) return
        val retry = Runnable {
            synchronized(this) { retryCallback = null }
            retryInFlight.set(false)
            retryUsed.set(true)
            if (succeeded.get() || failureDelivered.get()) return@Runnable
            // The SDK drops a second start inside the default session gap. Drop the gap for this
            // one retry, then restore it when the retry succeeds or fails.
            AppsFlyerLib.getInstance().setMinTimeBetweenSessions(0)
            requestAttribution()
        }
        synchronized(this) { retryCallback = retry }
        mainHandler.postDelayed(retry, RETRY_DELAY_MILLIS)
    }

    private fun deliverFailure(message: String) {
        if (succeeded.get()) return
        if (!failureDelivered.compareAndSet(false, true)) return
        if (retryUsed.get()) restoreSessionGap()
        onFailure(message)
    }

    private fun cancelScheduledRetry() {
        val pending = synchronized(this) {
            retryCallback?.also { retryCallback = null }
        } ?: return
        mainHandler.removeCallbacks(pending)
        retryInFlight.set(false)
    }

    private fun restoreSessionGap() {
        AppsFlyerLib.getInstance().setMinTimeBetweenSessions(DEFAULT_MIN_TIME_BETWEEN_SESSIONS_SECONDS)
    }

    private fun Map<*, *>.toAttributionMap(): Map<String, Any?> =
        entries.associate { (key, value) -> key.toString() to value }

    private companion object {
        const val RETRY_DELAY_MILLIS = 1_000L
        const val DEFAULT_MIN_TIME_BETWEEN_SESSIONS_SECONDS = 5
    }
}
