package com.krealoop.loopsmith.data.network

import android.os.Build
import com.krealoop.loopsmith.data.network.model.GetGuestAccountRequest
import com.krealoop.loopsmith.data.network.model.GetGuestAccountRequestP0
import com.krealoop.loopsmith.data.network.model.LoginRequest
import com.krealoop.loopsmith.data.network.model.LoginRequestP0
import com.krealoop.loopsmith.data.network.model.LoginRequestP1
import com.krealoop.loopsmith.data.network.model.LoginRequestP1P1
import com.krealoop.loopsmith.data.network.model.LoginRequestP1P2
import com.krealoop.loopsmith.data.network.model.MockAttributionRequest
import com.krealoop.loopsmith.data.network.model.RecordEventRequest
import com.krealoop.loopsmith.data.network.model.ReportBehaviorRequest
import com.krealoop.loopsmith.data.network.model.SubmitLogRequest

/**
 * Request body constructor.
 *
 * The server-side fields are obfuscated names. Here we focus on pouring "values known to the client" into them; the meaning is not explained in the document.
 * Or the fields that the client cannot get temporarily remain empty by default (the interface document allows them to be left empty first).
 */
class RequestBodies(private val session: ApiSession) {

    /** A must-have when opening the app: Bring attribution parameters and device information to change the visitor’s identity. */
    fun guestAccount(): GetGuestAccountRequest {
        val state = session.state.value
        return GetGuestAccountRequest(
            smnrbegqpge = GetGuestAccountRequestP0(
                /** Attribution platform id */
                ckjtnhyltda = ApiConfig.AD_PLATFORM_ID.toLong(),
                /** Attribution parameters */
                rmtrpxjewug = state.attributionJson,
                /** ad group name */
                fcjahiylemp = state.adsetName,
                /** adjust parameter */
                yvafgmstvis = "",
                /** Promote/campaign name */
                uzeqnubhxgm = state.campaign,
                /** Advertisement name */
                lnblphgrwck = state.adName,
                /** Device model */
                alrsfefhlie = Build.MODEL.orEmpty(),
                /** gpsAdid(AppsFlyer ID) */
                cexppfukqeq = state.appsFlyerId,
                /** idfa */
                yjeeywvtuyt = "",
                /** idfv */
                mkamekpyvqk = "",
                /** adjust parameter */
                djkzevowrur = "",
                /** Operating system version */
                zylrankrzqb = Build.VERSION.RELEASE.orEmpty(),
            ),
        )
    }

    /**
     * Login.
     *
     * The interface document does not give the enumeration meaning of loginType. It only states that 3/4/5/6 is obsolete, so the caller passes the value here.
     */
    fun login(
        loginType: Long,
        email: String = "",
        password: String = "",
        username: String = "",
        thirdPartyToken: String = "",
        inviteCode: String = "",
    ): LoginRequest {
        val state = session.state.value
        return LoginRequest(
            vbiqjwosyla = LoginRequestP0(
                dscrpjfnbkz = "",
                uzeqnubhxgm = state.campaign,
                lnblphgrwck = state.adName,
                yjeeywvtuyt = "",
                mkamekpyvqk = "",
                qlccclehaid = inviteCode,
                ymachouruxm = loginType,
                djkzevowrur = "",
                plilzvbckur = username.ifBlank { email },
            ),
            zbrpjurdwco = LoginRequestP1(
                cexppfukqeq = state.appsFlyerId,
                yanxftluvpc = LoginRequestP1P1(
                    ckjtnhyltda = ApiConfig.AD_PLATFORM_ID.toLong(),
                    rmtrpxjewug = state.attributionJson,
                    fcjahiylemp = state.adsetName,
                    huqsnskeezu = email,
                    qctyxnmktel = password,
                    iuzczvpzkxw = thirdPartyToken,
                ),
                qegchhbcdbp = LoginRequestP1P2(yvafgmstvis = ""),
            ),
        )
    }

    /** Log event: event name + additional parameters (JSON string). */
    fun recordEvent(event: String, payload: String = ""): RecordEventRequest =
        RecordEventRequest(gelamnczjmg = event, tttpdfitsfu = payload)

    /** Behavior reporting. */
    fun reportBehavior(type: Long, params: String = ""): ReportBehaviorRequest =
        ReportBehaviorRequest(bzcvpuxzaqd = type, tflexuxbjxk = params)

    /** Submit log. */
    fun submitLog(message: String): SubmitLogRequest = SubmitLogRequest(xbuttijcqoz = message)

    /** Simulation attribution: times is the round in the test server configuration table. */
    fun mockAttribution(times: Long = 1L): MockAttributionRequest =
        MockAttributionRequest(ifgsnhxuger = times)
}