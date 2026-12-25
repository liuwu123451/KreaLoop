package com.krealoop.loopsmith.data.repository

import com.krealoop.loopsmith.data.model.BasicInfo
import com.krealoop.loopsmith.data.network.ApiResult
import com.krealoop.loopsmith.data.network.ApiService
import com.krealoop.loopsmith.data.network.RequestBodies
import com.krealoop.loopsmith.data.network.apiCall
import com.krealoop.loopsmith.data.network.map
import com.krealoop.loopsmith.data.network.model.EmptyBody
import com.krealoop.loopsmith.data.network.requireOk
import com.krealoop.loopsmith.telemetry.EventJournal

/**
 * Configuration and tool interface: basic information, layout information, event reporting.
 */
class ConfigRepository(
    private val api: ApiService,
    private val bodies: RequestBodies,
    private val events: EventJournal,
) {
    /** Last `vaubzneqzjq` from a successful basic-info response. Missing or failed loads stay off. */
    @Volatile
    private var reportClientEvents: Boolean = false

    suspend fun loadBasicInfo(): ApiResult<BasicInfo> = apiCall {
        val response = api.getBasicInfo(EmptyBody()).requireOk()
        val data = response.tnvykmtxwho
        val links = data?.fsecsujemzg
        val flags = links?.jsoflkvvynl
        val reportEvents = flags?.vaubzneqzjq == true
        reportClientEvents = reportEvents
        events.configure(reportEvents, reportIntervalMs(flags?.cmxharapswd ?: 0L))
        BasicInfo(
            latestVersion = flags?.qcqbsgilanc.orEmpty(),
            downloadUrl = flags?.nvtkkechdry.orEmpty(),
            country = flags?.gzgjxueygfq.orEmpty(),
            faqUrl = links?.tddfpubjlqh.orEmpty(),
            supportEmail = links?.vogtnehpvly.orEmpty(),
            privacyUrl = links?.zaqtuuhzlgx.orEmpty(),
            userAgreement = flags?.swtirethkih.orEmpty(),
            strongUpdate = flags?.ulfgnlwjmrp == true,
            delisted = flags?.bpwzegjmbij == true,
            loginMethods = data?.lwllkrjkvxb?.elamgqnmtnk.orEmpty(),
            canClose = data?.lwllkrjkvxb?.rxeykkoiooz == true,
            reportEvents = reportEvents,
        )
    }

    /** The layout JSON document does not give a specific structure, so it is returned as is and handed over to the upper layer for parsing. */
    suspend fun loadLayoutJson(): ApiResult<String> = apiCall {
        val response = api.getLayoutInfo(EmptyBody()).requireOk()
        response.tnvykmtxwho?.toString().orEmpty()
    }

    /** Basic-info interval is seconds. The first 20 uploads stay at 5s; this value is the later gap. */
    private fun reportIntervalMs(raw: Long): Long = when {
        raw <= 0L -> 30_000L
        raw >= 1_000L -> raw
        else -> raw * 1_000L
    }

    suspend fun recordEvent(event: String, payload: String = ""): ApiResult<Unit> {
        if (!reportClientEvents) return ApiResult.Success(Unit)
        return apiCall { api.recordEvent(bodies.recordEvent(event, payload)).requireOk() }.map { }
    }

    suspend fun reportBehavior(type: Long, params: String = ""): ApiResult<Unit> =
        apiCall { api.reportBehavior(bodies.reportBehavior(type, params)).requireOk() }.map { }

    suspend fun submitLog(message: String): ApiResult<Unit> =
        apiCall { api.submitLog(bodies.submitLog(message)).requireOk() }.map { }
}