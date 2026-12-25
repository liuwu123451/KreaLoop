package com.krealoop.loopsmith.ui.works

import android.content.Context
import android.content.SharedPreferences
import java.util.concurrent.ConcurrentHashMap

/**
 * Keeps the highest visual progress reached for each task.
 *
 * Server progress is coarse and can move backwards (for example 90% -> 70% after a
 * refresh).  Keeping the maximum in memory makes the gauge monotonic while the user
 * switches tabs or refreshes; writing it to preferences also keeps the value across
 * sign-out, sign-in and process restarts.
 */
object WorkProgressTracker {
    private const val PREFS = "krea_work_progress"
    private val values = ConcurrentHashMap<String, Float>()
    private var prefs: SharedPreferences? = null

    @Synchronized
    fun initialize(context: Context) {
        if (prefs != null) return
        val store = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        store.all.forEach { (key, value) ->
            if (value is Float) {
                values[key] = value.coerceIn(0f, 0.99f)
            }
        }
        prefs = store
    }

    @Synchronized
    fun clear() {
        values.clear()
        prefs?.edit()?.clear()?.apply()
    }

    fun progress(orderId: String): Float {
        if (orderId.isBlank()) return 0f
        return values[orderId] ?: 0f
    }

    @Synchronized
    fun record(orderId: String, progress: Float) {
        if (orderId.isBlank()) return
        val value = progress.coerceIn(0f, 0.99f)
        val previous = values[orderId]
        if (previous != null && previous >= value) return
        values[orderId] = value
        prefs?.edit()?.putFloat(orderId, value)?.apply()
    }
}
