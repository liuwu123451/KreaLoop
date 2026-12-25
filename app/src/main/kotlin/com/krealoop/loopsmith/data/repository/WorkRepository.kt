package com.krealoop.loopsmith.data.repository

import com.krealoop.loopsmith.data.model.WorkItem
import com.krealoop.loopsmith.data.network.ApiResult
import com.krealoop.loopsmith.data.network.ApiService
import com.krealoop.loopsmith.data.network.apiCall
import com.krealoop.loopsmith.data.network.model.DeleteHistoryRequest
import com.krealoop.loopsmith.data.network.model.QueryGenerateHistoryRequest
import com.krealoop.loopsmith.data.network.model.QueryGenerateHistoryRequestP2
import com.krealoop.loopsmith.data.network.requireOk

/** Generated works history + deletion. */
class WorkRepository(private val api: ApiService) {

    suspend fun history(
        page: Int = 1,
        status: Long? = null,
        size: Long = PAGE_SIZE,
    ): ApiResult<List<WorkItem>> = apiCall(notifyNetworkError = false) {
        val response = api.queryGenerateHistory(
            QueryGenerateHistoryRequest(
                bhdigscpvfb = size,
                xgkmxhgvewk = page.toLong().coerceAtLeast(1L),
                qonvgtqkdtp = status?.let {
                    QueryGenerateHistoryRequestP2(tkmtewlcpdy = it)
                },
            ),
        ).requireOk()
        response.tnvykmtxwho.orEmpty().filterNotNull().mapNotNull { item ->
            val orderId = item.kvlufdxqnnj
            if (orderId.isBlank()) return@mapNotNull null
            val videos = item.minaurllcxn.orEmpty().filterNotNull()
                .flatMap { it.wqsjxvdkiun?.jissupterxx.orEmpty() }
                .filter { it.isNotBlank() }
            val images = item.minaurllcxn.orEmpty().filterNotNull()
                .flatMap { it.wqsjxvdkiun?.otzjhcexxvu.orEmpty() }
                .filter { it.isNotBlank() }
            val params = item.hfklyfacbad
            WorkItem(
                orderId = orderId,
                title = params?.nhgtnmzvpmk.orEmpty().ifBlank { "Work" },
                cover = images.firstOrNull()
                    ?: params?.btyzxmgmutz.orEmpty(),
                // One work can contain both a video and still images. Keep both, video first.
                media = videos + images,
                video = videos.isNotEmpty(),
                status = item.vavwsppegby,
                createdAt = item.klhdqkikmyb,
                templateId = item.xopeqcaccrl,
                progress = when (item.vavwsppegby) {
                    2L -> 1f
                    1L -> 0.55f
                    3L -> 0f
                    4L -> 0.7f
                    5L -> 0.4f
                    else -> 0.2f
                },
            )
        }
    }

    suspend fun delete(orderId: String): ApiResult<Unit> = apiCall {
        api.deleteHistory(DeleteHistoryRequest(hchtulpyvcb = orderId)).requireOk()
        Unit
    }

    private companion object {
        const val PAGE_SIZE = 20L
    }
}
