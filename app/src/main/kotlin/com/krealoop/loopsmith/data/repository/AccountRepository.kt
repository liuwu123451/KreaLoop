package com.krealoop.loopsmith.data.repository



import com.krealoop.loopsmith.data.model.AccountInfo
import com.krealoop.loopsmith.data.model.GuestAccount
import com.krealoop.loopsmith.data.network.ApiResult
import com.krealoop.loopsmith.data.network.ApiService
import com.krealoop.loopsmith.data.network.ApiStatusException
import com.krealoop.loopsmith.data.network.ApiSession
import com.krealoop.loopsmith.data.network.RequestBodies
import com.krealoop.loopsmith.data.network.apiCall
import com.krealoop.loopsmith.data.network.model.EmptyBody
import com.krealoop.loopsmith.data.network.requireOk
import com.krealoop.loopsmith.telemetry.EventJournal

/**
 * Account related: guest login, account information, login/logout.
 *
 * The standard sequence for opening the app is "Attribution Ready → Guest Account → Account Information → Basic Information".
 * The visitor token will go directly to the header's Authorization.
 */
class AccountRepository(
    private val api: ApiService,
    private val session: ApiSession,
    private val bodies: RequestBodies,
    private val events: EventJournal,
) {

    /**
     * @param ignoreStoredHideMode Startup only. The splash sends this request whenever
     * attribution is already stored, including when HideMode is already 1. Every other
     * caller keeps the stored-HideMode refusal.
     */
    suspend fun ensureGuestAccount(ignoreStoredHideMode: Boolean = false): ApiResult<GuestAccount> {
        // A guest-account request needs attribution and a HideMode that is not already 1.
        // Once polling has returned HideMode 1, later calls must not hit the network.
        if (!ignoreStoredHideMode && session.guestLocalMode() == 1) {
            events.noteGuestSkipped()
            return ApiResult.Failure("HideMode is 1")
        }
        val attribution = attributionPayloadOrNull()
        if (attribution.isNullOrBlank()) {
            // Do not hit /guest_account with an empty ad-platform-param.
            events.noteGuestRefused("Attribution is not ready")
            return ApiResult.Failure("Attribution is not ready")
        }
        events.onGuestNetworkStarting()
        val result = apiCall {
            val response = api.getGuestAccount(bodies.guestAccount())
            if (response.aiygtaghdjo != 0L && response.aiygtaghdjo != 1L) {
                throw ApiStatusException(response.aiygtaghdjo, response.fodvenhyzmv)
            }
            val data = response.tnvykmtxwho
            val account = GuestAccount(
                guestId = data?.ugnvepqujzo?.toString().orEmpty(),
                anonymousToken = data?.ppkgesgnrct.orEmpty(),
                anonymous = data?.fucsnwupfuu == true,
                polling = data?.jrrzpjiacld == true,
                hideMode = data?.mhpepfmigsu ?: 0L,
                status = response.aiygtaghdjo,
            )
            if (account.anonymousToken.isNotBlank()) {
                session.updateGuest(account.guestId, account.anonymousToken)
            }
            account
        }
        when (result) {
            is ApiResult.Success -> {
                events.onGuestNetworkFinished(true, result.value.hideMode, "")
                if (result.value.hideMode == 1L) {
                    session.setGuestLocalMode(1)
                    session.setGuestPollRefresh(false)
                }
            }
            is ApiResult.Failure -> events.onGuestNetworkFinished(false, 0L, result.message)
        }
        return result
    }

    /** Never wait here: only startup waits for attribution. Empty means skip the request. */
    private fun attributionPayloadOrNull(): String? =
        session.state.value.attributionJson.takeIf { it.isNotBlank() }

    suspend fun loadAccountInfo(): ApiResult<AccountInfo> = apiCall {
        val token = session.state.value.authorization
        val response = api.getAccountInfo(EmptyBody()).requireOk()
        val data = response.tnvykmtxwho
        val detail = data?.snluivkrkdt
        val info = AccountInfo(
            username = detail?.plilzvbckur.orEmpty(),
            email = data?.huqsnskeezu.orEmpty(),
            avatarUrl = detail?.dscrpjfnbkz.orEmpty(),
            balance = detail?.rsntqphnqzd ?: 0.0,
            totalRecharge = detail?.qedpyuzafoj ?: 0.0,
            rechargeLocked = (detail?.dtymelxuwxa ?: 0L) != 0L,
            playLocked = (detail?.jlemsyoggjc ?: 0L) != 0L,
        )
        val stillSameLogin = token.isNotBlank() && session.state.value.authorization == token
        if (stillSameLogin && (info.username.isNotBlank() || info.email.isNotBlank())) {
            session.updateProfile(info.username, info.email)
        }
        if (stillSameLogin) session.saveCreditBalance(info.balance)
        info
    }

    /**
     * Log in. The meaning of loginType is not given in the interface document (it only states that 3/4/5/6 is obsolete) and is decided by the caller.
     */
    suspend fun signIn(
        loginType: Long,
        email: String = "",
        password: String = "",
        username: String = "",
        thirdPartyToken: String = "",
        inviteCode: String = "",
    ): ApiResult<String> = apiCall {
        val response = api.login(
            bodies.login(
                loginType = loginType,
                email = email,
                password = password,
                username = username,
                thirdPartyToken = thirdPartyToken,
                inviteCode = inviteCode,
            ),
        ).requireOk()
        val token = response.tnvykmtxwho?.nflysshindj.orEmpty()
        if (token.isNotBlank()) session.markSignedIn(token)
        token
    }

    suspend fun signOut(): ApiResult<Unit> = apiCall {
        api.logout(EmptyBody()).requireOk()
        session.clearSignedIn()
    }

    /** Permanently delete the signed-in account through the cancel-account endpoint. */
    suspend fun deleteAccount(): ApiResult<Unit> = apiCall {
        api.cancelAccount(EmptyBody()).requireOk()
        session.clearSignedIn()
    }
}