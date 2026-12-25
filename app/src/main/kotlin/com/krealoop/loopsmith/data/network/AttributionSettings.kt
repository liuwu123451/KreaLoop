package com.krealoop.loopsmith.data.network

import android.content.Context
import com.krealoop.loopsmith.BuildConfig

/**
 * Attribution source switch. Both modes are implemented and can be switched at any time:
 *
 * - `false` (SDK mode): Start AppsFlyer, wait for the first conversion callback, and write the map into `ad-platform-param`
 * - `true` (simulation mode): Do not start the SDK, change `/cceefmzfcmw` (`times=1` and then `times=2`),
 * The request header `X-Af-Mock` (`ipjxxchyeet`) is `"1"`
 *
 * The default value comes from `afMockEnabled` in `gradle.properties` (injected `BuildConfig.AF_MOCK`),
 * You can switch on the "Interface" debugging page during runtime, and immediately re-pull the attribution and update the header after switching.
 */
object AttributionSettings {
    private const val PREFS = "krealoop_attribution"
    private const val KEY_USE_MOCK = "use_mock"

    @Volatile
    private var cached: Boolean? = null

    fun useMock(context: Context): Boolean {
        cached?.let { return it }
        val value = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_USE_MOCK, BuildConfig.AF_MOCK)
        cached = value
        return value
    }

    fun setUseMock(context: Context, value: Boolean) {
        cached = value
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_USE_MOCK, value)
            .apply()
    }
}