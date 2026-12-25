package com.krealoop.loopsmith.data.repository

import android.content.Context
import android.net.Uri
import com.krealoop.loopsmith.data.model.TemplateCard
import com.krealoop.loopsmith.data.network.ApiResult
import com.krealoop.loopsmith.data.network.ApiService
import com.krealoop.loopsmith.data.network.apiCall
import com.krealoop.loopsmith.data.network.model.CreateGenerateTaskRequest
import com.krealoop.loopsmith.data.network.model.CreateGenerateTaskRequestP1
import com.krealoop.loopsmith.data.network.model.CreateGenerateTaskRequestP1P7
import com.krealoop.loopsmith.data.network.model.GetTaskStatusRequest
import com.krealoop.loopsmith.data.network.model.GetUploadUrlRequest
import com.krealoop.loopsmith.data.network.requireOk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

data class TaskSnapshot(
    val status: Long,
    val videos: List<String>,
    val images: List<String>,
    val resultDone: Boolean,
    val message: String,
) {
    val finished: Boolean get() = status == 2L || resultDone
    val failed: Boolean get() = status == 3L
}

/** Image upload + template generation task endpoints. */
class GenerationRepository(
    private val context: Context,
    private val api: ApiService,
    private val uploadClient: OkHttpClient,
) {

    suspend fun uploadImage(uri: Uri): ApiResult<String> = apiCall {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri) ?: "image/jpeg"
        val extension = when {
            mime.contains("png") -> "png"
            mime.contains("webp") -> "webp"
            else -> "jpg"
        }
        val bytes = withContext(Dispatchers.IO) {
            resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Cannot read the selected photo")
        }
        if (bytes.size > 15 * 1024 * 1024) {
            throw IllegalStateException("Photos must be under 15 MB")
        }
        val link = api.getUploadUrl(GetUploadUrlRequest(rtaysvwbhsv = extension)).requireOk()
        val putUrl = link.tnvykmtxwho?.aeujhtuugqt.orEmpty()
        val getUrl = link.tnvykmtxwho?.gqhyxhrjkjy.orEmpty()
        if (putUrl.isBlank() || getUrl.isBlank()) {
            throw IllegalStateException("Upload link unavailable")
        }
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(putUrl)
                .put(bytes.toRequestBody(mime.toMediaTypeOrNull()))
                .build()
            uploadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Photo upload failed (${response.code})")
                }
            }
        }
        getUrl
    }

    suspend fun createTask(
        card: TemplateCard,
        imageUrls: List<String>,
        modelIndex: Int,
        durationIndex: Int = 0,
        countIndex: Int = 0,
        ratioIndex: Int = 0,
    ): ApiResult<String> = apiCall {
        val model = card.modelOptions.getOrNull(modelIndex)
        val request = CreateGenerateTaskRequest(
            mtxbnymyqtm = card.id,
            cvggzsdnxcb = CreateGenerateTaskRequestP1(
                nibgamnowem = card.promptTexts,
                wjkeyjyxthv = imageUrls,
                ovjltbjgbmu = card.promptParams,
                mmnkzbjeaqq = card.durations.getOrElse(durationIndex) { 0L },
                nljumthqadw = card.counts.getOrElse(countIndex) { 1L },
                cgkiablvgxf = card.ratios.getOrElse(ratioIndex) { "" },
                ffsczqfqyqd = model
                    ?.takeUnless { card.randomModel }
                    ?.let { CreateGenerateTaskRequestP1P7(fvbblepjuyq = it.id) },
            ),
        )
        val response = api.createGenerateTask(request).requireOk()
        val taskId = response.tnvykmtxwho?.hemopgldkgx.orEmpty()
        if (taskId.isBlank()) throw IllegalStateException("Create task failed")
        taskId
    }

    suspend fun taskStatus(taskId: String): ApiResult<TaskSnapshot> = apiCall {
        val response = api.getTaskStatus(
            GetTaskStatusRequest(ztdgyjyzedp = listOf(taskId)),
        ).requireOk()
        val item = response.tnvykmtxwho.orEmpty().filterNotNull()
            .firstOrNull { it.jxcperhycux == taskId }
            ?: response.tnvykmtxwho.orEmpty().filterNotNull().firstOrNull()
        val rows = item?.zbebhctomrz.orEmpty().filterNotNull()
        val videos = rows.flatMap { it.zdmebhaeedw?.ptiyvdrmgjp.orEmpty() }.filter { it.isNotBlank() }
        val images = rows.flatMap { it.zdmebhaeedw?.pgobrqxflkf.orEmpty() }.filter { it.isNotBlank() }
        TaskSnapshot(
            status = item?.bchyzeaencq ?: 0L,
            videos = videos,
            images = images,
            resultDone = rows.any { it.sbzxwerqltf },
            message = response.fodvenhyzmv,
        )
    }
}
