package com.krealoop.loopsmith.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * A single app-wide channel for connectivity failures. Repository calls report here so the
 * root composable can show one dialog instead of leaving the user with inline error text.
 */
object NetworkErrorNotifier {
    private const val COOLDOWN_MILLIS = 4_000L
    private val _events = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val events = _events.asSharedFlow()
    private var lastReportedAt = 0L

    fun report(force: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastReportedAt < COOLDOWN_MILLIS) return
        lastReportedAt = now
        _events.tryEmit(Unit)
    }
}

/** Validated internet. A captive or unvalidated link does not count. */
fun hasWorkingNetwork(context: Context): Boolean {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return true
    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

internal fun Throwable.isNetworkFailure(): Boolean {
    return this is java.net.UnknownHostException ||
        this is java.net.SocketTimeoutException ||
        this is javax.net.ssl.SSLException ||
        (this is java.io.IOException && this !is ApiStatusException)
}
