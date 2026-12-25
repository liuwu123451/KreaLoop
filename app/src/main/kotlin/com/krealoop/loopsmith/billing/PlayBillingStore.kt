package com.krealoop.loopsmith.billing

import android.content.Context

/** Persists the last Play order id so an unverified purchase can be recovered after a restart. */
object PlayBillingStore {
    private const val PREFS = "krea_play_billing"
    private const val KEY_ORDER = "pending_order"

    fun saveOrder(context: Context, orderId: String) {
        if (orderId.isBlank()) return
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ORDER, orderId)
            .apply()
    }

    fun readOrder(context: Context): String =
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ORDER, "")
            .orEmpty()

    fun clearOrder(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_ORDER)
            .apply()
    }
}
