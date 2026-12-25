package com.krealoop.loopsmith.data.repository

import com.krealoop.loopsmith.data.model.TutorialContent
import com.krealoop.loopsmith.data.network.ApiResult
import com.krealoop.loopsmith.data.network.ApiService
import com.krealoop.loopsmith.data.network.apiCall
import com.krealoop.loopsmith.data.network.model.EmptyBody
import com.krealoop.loopsmith.data.network.requireOk

/** Tutorial configurations keyed by tutorial type. */
class TutorialRepository(private val api: ApiService) {

    suspend fun load(): ApiResult<Map<Long, TutorialContent>> = apiCall {
        val response = api.getTutorialConfig(EmptyBody()).requireOk()
        response.tnvykmtxwho.orEmpty().filterNotNull().mapNotNull { item ->
            val type = item.awglofponva
            if (type <= 0L) return@mapNotNull null
            val content = TutorialContent(
                type = type,
                images = item.njhatnmaxbc.filter { it.isNotBlank() },
                videos = item.udwhoigliuu.filter { it.isNotBlank() },
                texts = item.xgbnvrivqqq.filter { it.isNotBlank() },
            )
            if (content.images.isEmpty() && content.videos.isEmpty() && content.texts.isEmpty()) {
                return@mapNotNull null
            }
            type to content
        }.toMap()
    }
}
