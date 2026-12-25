package com.krealoop.loopsmith.billing

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Buffers a checkout return deep link until the Activity/ViewModel is ready.
 *
 * The deep link is only a signal to resume the pending order; the backend order status remains
 * the source of truth for success.
 */
object CheckoutReturnBus {
    private val channel = Channel<String>(Channel.BUFFERED)
    val events = channel.receiveAsFlow()

    fun publish(url: String) {
        if (url.isNotBlank()) channel.trySend(url)
    }
}
