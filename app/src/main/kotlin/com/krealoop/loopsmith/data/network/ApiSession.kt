package com.krealoop.loopsmith.data.network

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** The header information will be entered in the session. Attribution parameters are reused by header, visitor account, and login interface at the same time. */
data class ApiSessionState(
    /** Token after login */
    val authorization: String = "",
    /** Visitor anonymous login token */
    val guestToken: String = "",
    /** visitor id */
    val guestId: String = "",
    val signedIn: Boolean = false,
    /** Attribution parameter (JSON string), which is the ad-platform-param in the header */
    val attributionJson: String = "",
    /** Attribution source: appsflyer/mock/"" */
    val attributionSource: String = "",
    val appsFlyerId: String = "",
    val mediaSource: String = "",
    val campaign: String = "",
    val adsetName: String = "",
    val adName: String = "",
    val displayName: String = "",
    val email: String = "",
) {
    /** If you are logged in, you use the login token, and when you are not logged in, it degenerates into the guest token. */
    val activeToken: String get() = authorization.ifBlank { guestToken }
}

/**
 * Persistent session: token, visitor information, attribution parameters, simple information. It is enough to use SharedPreferences without introducing DataStore.
 */
class ApiSession(context: Context) {

    private val preferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()
    private val mapType = object : TypeToken<Map<String, Any?>>() {}.type

    private val _state = MutableStateFlow(readState())
    val state: StateFlow<ApiSessionState> = _state.asStateFlow()

    fun updateGuest(guestId: String, token: String) {
        preferences.edit()
            .putString(KEY_GUEST_ID, guestId)
            .putString(KEY_GUEST_TOKEN, token)
            .apply()
        _state.update { it.copy(guestId = guestId, guestToken = token) }
    }

    fun markSignedIn(token: String) {
        preferences.edit()
            .putString(KEY_AUTHORIZATION, token)
            .putBoolean(KEY_SIGNED_IN, true)
            .apply()
        _state.update { it.copy(authorization = token, signedIn = true) }
    }

    /** Log out: Only account-related data will be cleared, and attribution, device, and visitor tokens will be retained. */
    fun clearSignedIn() {
        preferences.edit()
            .putString(KEY_AUTHORIZATION, "")
            .putBoolean(KEY_SIGNED_IN, false)
            .remove(KEY_CREDIT_BALANCE)
            .remove(KEY_CREDIT_BALANCE_TOKEN)
            .remove(KEY_NAME)
            .remove(KEY_EMAIL)
            .apply()
        _state.update { it.copy(authorization = "", signedIn = false, displayName = "", email = "") }
    }

    /** Last fund balance fetched for the current login token. */
    fun saveCreditBalance(balance: Double) {
        val token = state.value.authorization
        if (!state.value.signedIn || token.isBlank() || !balance.isFinite()) return
        preferences.edit()
            .putString(KEY_CREDIT_BALANCE, balance.toString())
            .putString(KEY_CREDIT_BALANCE_TOKEN, token)
            .apply()
    }

    /** Balance from the last successful account fetch, only while that same login is still active. */
    fun savedCreditBalance(): Double? {
        if (!state.value.signedIn) return null
        val token = state.value.authorization
        if (token.isBlank() || preferences.getString(KEY_CREDIT_BALANCE_TOKEN, "") != token) return null
        return preferences.getString(KEY_CREDIT_BALANCE, null)?.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    fun updateProfile(name: String, email: String) {
        preferences.edit().putString(KEY_NAME, name).putString(KEY_EMAIL, email).apply()
        _state.update { it.copy(displayName = name, email = email) }
    }

    fun updateAppsFlyerId(id: String) {
        val value = id.trim()
        if (value == state.value.appsFlyerId) return
        preferences.edit().putString(KEY_APPSFLYER, value).apply()
        _state.update { it.copy(appsFlyerId = value) }
    }

    /**
     * Drop the whole local session: login, guest, balance, profile, and attribution.
     * Guest polling and HideMode fall back to their defaults because those keys are gone.
     */
    fun clearAll() {
        preferences.edit().clear().apply()
        _state.value = ApiSessionState()
    }

    /**
     * Attribution information is written according to "merge": the later source (SDK callback/simulation interface/install referrer) only covers its own fields.
     * Avoid clearing the payload you have already obtained.
     */
    fun updateAttribution(
        payload: Map<String, Any?>,
        source: String,
        merge: Boolean = true,
    ) {
        if (payload.isEmpty() && source.isBlank()) return
        val merged: Map<String, Any?> = if (merge) readAttributionMap() + payload else payload
        val json = if (merged.isEmpty()) "" else gson.toJson(merged)
        Log.d(
            com.krealoop.loopsmith.KreaLog.TAG_ATTRIBUTION,
            "source=$source payload=$payload merged=$merged json=$json",
        )
        persistAttribution(json, source, merged)
    }

    /**
     * Stores the attribution payload exactly as the server returned it. Parsing only populates
     * the separate campaign/adset/ad-name fields; the JSON itself is not rewritten.
     */
    fun updateAttributionRaw(rawJson: String, source: String) {
        if (rawJson.isBlank()) return
        val parsed = runCatching {
            gson.fromJson<Map<String, Any?>>(rawJson, mapType)
        }.getOrNull().orEmpty()
        Log.d(
            com.krealoop.loopsmith.KreaLog.TAG_ATTRIBUTION,
            "source=$source raw=$rawJson",
        )
        persistAttribution(rawJson, source, parsed)
    }

    private fun persistAttribution(
        json: String,
        source: String,
        values: Map<String, Any?>,
    ) {
        val mediaSource = values.stringValue("media_source", "mediaSource", "af_channel")
        val campaign = values.stringValue("campaign", "campaign_name")
        val adsetName = values.stringValue("af_adset", "adset", "adset_name")
        val adName = values.stringValue("af_ad", "ad", "ad_name")
        preferences.edit()
            .putString(KEY_ATTRIBUTION, json)
            .putString(KEY_ATTRIBUTION_SOURCE, source.ifBlank { state.value.attributionSource })
            .putString(KEY_MEDIA_SOURCE, mediaSource)
            .putString(KEY_CAMPAIGN, campaign)
            .putString(KEY_ADSET, adsetName)
            .putString(KEY_AD, adName)
            .apply()
        _state.update {
            it.copy(
                attributionJson = json,
                attributionSource = source.ifBlank { it.attributionSource },
                mediaSource = mediaSource,
                campaign = campaign,
                adsetName = adsetName,
                adName = adName,
            )
        }
    }

    private fun readAttributionMap(): Map<String, Any?> {
        val json = state.value.attributionJson
        if (json.isBlank()) return emptyMap()
        return runCatching { gson.fromJson<Map<String, Any?>>(json, mapType) }.getOrNull().orEmpty()
    }

    private fun Map<String, Any?>.stringValue(vararg keys: String): String {
        return keys.firstNotNullOfOrNull { key ->
            this[key]?.toString()?.takeIf { it.isNotBlank() }
        }.orEmpty()
    }

    private fun readState(): ApiSessionState {
        val signedIn = preferences.getBoolean(KEY_SIGNED_IN, false)
        return ApiSessionState(
            authorization = if (signedIn) preferences.getString(KEY_AUTHORIZATION, "").orEmpty() else "",
            guestToken = preferences.getString(KEY_GUEST_TOKEN, "").orEmpty(),
            guestId = preferences.getString(KEY_GUEST_ID, "").orEmpty(),
            signedIn = signedIn,
            attributionJson = preferences.getString(KEY_ATTRIBUTION, "").orEmpty(),
            attributionSource = preferences.getString(KEY_ATTRIBUTION_SOURCE, "").orEmpty(),
            mediaSource = preferences.getString(KEY_MEDIA_SOURCE, "").orEmpty(),
            campaign = preferences.getString(KEY_CAMPAIGN, "").orEmpty(),
            adsetName = preferences.getString(KEY_ADSET, "").orEmpty(),
            adName = preferences.getString(KEY_AD, "").orEmpty(),
            appsFlyerId = preferences.getString(KEY_APPSFLYER, "").orEmpty(),
            displayName = preferences.getString(KEY_NAME, "").orEmpty(),
            email = preferences.getString(KEY_EMAIL, "").orEmpty(),
        )
    }

    private companion object {
        const val PREFS_NAME = "krealoop_session"
        const val KEY_AUTHORIZATION = "authorization"
        const val KEY_GUEST_TOKEN = "guest_token"
        const val KEY_GUEST_ID = "guest_id"
        const val KEY_SIGNED_IN = "signed_in"
        const val KEY_ATTRIBUTION = "attribution"
        const val KEY_ATTRIBUTION_SOURCE = "attribution_source"
        const val KEY_APPSFLYER = "appsflyer_id"
        const val KEY_MEDIA_SOURCE = "media_source"
        const val KEY_CAMPAIGN = "campaign"
        const val KEY_ADSET = "adset"
        const val KEY_AD = "ad"
        const val KEY_NAME = "display_name"
        const val KEY_EMAIL = "email"
        const val KEY_CREDIT_BALANCE = "credit_balance"
        const val KEY_CREDIT_BALANCE_TOKEN = "credit_balance_token"
        const val KEY_GUEST_POLL = "guest_poll_refresh"
        const val KEY_GUEST_MODE = "guest_local_mode"
    }

    /** Persisted shouldPollRefresh; false means the rollout finished and polling must stop. */
    fun guestPollRefresh(): Boolean = preferences.getBoolean(KEY_GUEST_POLL, true)

    fun setGuestPollRefresh(active: Boolean) {
        preferences.edit().putBoolean(KEY_GUEST_POLL, active).apply()
    }

    /** Persisted local layout mode promoted by hide mode 1. */
    fun guestLocalMode(): Int = preferences.getInt(KEY_GUEST_MODE, 0)

    fun setGuestLocalMode(mode: Int) {
        preferences.edit().putInt(KEY_GUEST_MODE, mode).apply()
    }
}