package com.krealoop.loopsmith.billing

import android.content.Context

/** Persists the pending card checkout so a later cancel or return can finish with the same payment. */
object CheckoutOrderStore {
    private const val PREFS = "krea_external_checkout"
    private const val KEY_ORDER = "pending_order"
    private const val KEY_CHANNEL = "pending_channel"
    private const val KEY_PRODUCT = "pending_product"
    private const val KEY_AMOUNT = "pending_amount"

    data class Pending(
        val orderId: String,
        val channel: Long,
        val productId: Long,
        val amount: String,
    )

    fun saveOrder(
        context: Context,
        orderId: String,
        channel: Long,
        productId: Long,
        amount: String,
    ) {
        if (orderId.isBlank()) return
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ORDER, orderId)
            .putLong(KEY_CHANNEL, channel)
            .putLong(KEY_PRODUCT, productId)
            .putString(KEY_AMOUNT, amount)
            .apply()
    }

    fun readOrder(context: Context): String = readPending(context)?.orderId.orEmpty()

    fun readPending(context: Context): Pending? {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val orderId = prefs.getString(KEY_ORDER, "").orEmpty()
        if (orderId.isBlank()) return null
        return Pending(
            orderId = orderId,
            channel = prefs.getLong(KEY_CHANNEL, 2L),
            productId = prefs.getLong(KEY_PRODUCT, 0L),
            amount = prefs.getString(KEY_AMOUNT, "").orEmpty().ifBlank { "0" },
        )
    }

    fun clearOrder(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_ORDER)
            .remove(KEY_CHANNEL)
            .remove(KEY_PRODUCT)
            .remove(KEY_AMOUNT)
            .apply()
    }
}

/** Deep links passed to the payment session; they only bring the app back for server polling. */
object CheckoutLinks {
    const val SUCCESS = "krealoop://pay/success?order_id={SERVER_ORDER_ID}"
    const val CANCEL = "krealoop://pay/cancel?order_id={SERVER_ORDER_ID}"
}
