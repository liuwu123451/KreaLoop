package com.krealoop.loopsmith.data.network

import android.content.Context
import android.provider.Settings
import java.util.UUID

/**
 * Device identification. Prioritize using ANDROID_ID. If it cannot be obtained, generate one and persist it to ensure stability within the same installation cycle.
 *
 * The AppsFlyer ID for the Attribution SDK is not here, see [ApiSession.appsFlyerId].
 */
object DeviceId {
    private const val PREFS = "krealoop_device"
    private const val KEY = "device_id"

    @Volatile
    private var cached: String? = null

    fun read(context: Context): String {
        cached?.takeIf { it.isNotBlank() }?.let { return it }
        synchronized(this) {
            cached?.takeIf { it.isNotBlank() }?.let { return it }
            val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val stored = prefs.getString(KEY, "").orEmpty().trim()
            if (stored.isNotBlank()) {
                cached = stored
                return stored
            }
            val androidId = runCatching {
                Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            }.getOrNull().orEmpty().trim()
            val id = androidId.ifBlank { UUID.randomUUID().toString().replace("-", "") }
            prefs.edit().putString(KEY, id).apply()
            cached = id
            return id
        }
    }
}