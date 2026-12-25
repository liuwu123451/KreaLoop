package com.krealoop.loopsmith.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.krealoop.loopsmith.data.model.ComplaintMessage
import com.krealoop.loopsmith.data.model.ComplaintReason
import com.krealoop.loopsmith.data.model.OrderComplaintStatus
import com.krealoop.loopsmith.data.network.ApiResult
import com.krealoop.loopsmith.data.network.ApiService
import com.krealoop.loopsmith.data.network.apiCall
import com.krealoop.loopsmith.data.network.model.ComplaintOrderRequest
import com.krealoop.loopsmith.data.network.model.EmptyBody
import com.krealoop.loopsmith.data.network.model.GetOrderComplaintStatusRequest
import com.krealoop.loopsmith.data.network.model.GetChatUploadUrlRequest
import com.krealoop.loopsmith.data.network.model.QueryChatHistoryRequest
import com.krealoop.loopsmith.data.network.model.SendChatMessageRequest
import com.krealoop.loopsmith.data.network.requireOk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** Customer-service chat: history, unread count, read receipts, sending and attachment uploads. */
class ComplaintRepository(
    private val api: ApiService,
    private val uploadClient: OkHttpClient,
) {

    suspend fun loadHistory(page: Int = 1, size: Int = 20): ApiResult<List<ComplaintMessage>> = apiCall {
        val response = api.queryChatHistory(
            QueryChatHistoryRequest(
                mcuelnzeqoa = size.toLong(),
                aegbwgcfofg = page.toLong(),
            ),
        ).requireOk()
        response.tnvykmtxwho.orEmpty().filterNotNull().map { item ->
            ComplaintMessage(
                id = item.ydoeivevvdp,
                content = item.uhknldabhjr,
                isSupport = item.gyxtjzfencw != 0L,
                timestampMillis = if (item.bsqyfdnpyev > 10_000_000_000L) {
                    item.bsqyfdnpyev
                } else {
                    item.bsqyfdnpyev * 1000L
                },
                attachments = item.fcdwkkqcure.filter { it.isNotBlank() },
            )
        }
    }

    suspend fun loadComplaintReasons(): ApiResult<List<ComplaintReason>> = apiCall {
        val response = api.getComplaintConfig(EmptyBody()).requireOk()
        response.tnvykmtxwho.orEmpty()
            .filterNotNull()
            .map { ComplaintReason(it.gacogclksbs, it.bqnhrtendom) }
            .filter { it.label.isNotBlank() }
    }

    suspend fun loadOrderComplaintStatus(orderId: String): ApiResult<OrderComplaintStatus> = apiCall {
        val response = api.getOrderComplaintStatus(
            GetOrderComplaintStatusRequest(vspfsekgtpn = orderId),
        ).requireOk()
        val data = response.tnvykmtxwho
        OrderComplaintStatus(
            status = data?.adjajanxbdr ?: 0L,
            message = data?.eyifaxvcflz.orEmpty(),
            buttonText = data?.smfznqprfba.orEmpty(),
            refundId = data?.xnrdigyufbd ?: 0L,
        )
    }

    suspend fun submitOrderComplaint(
        orderId: String,
        type: Long,
        content: String,
    ): ApiResult<Boolean> = apiCall {
        val response = api.complaintOrder(
            ComplaintOrderRequest(
                lncqgmbinnr = orderId,
                hwezsxcjeig = type,
                ukorabwpevm = content,
            ),
        ).requireOk()
        response.tnvykmtxwho
    }

    suspend fun markRead(): ApiResult<Unit> = apiCall {
        api.markChatReplyRead(EmptyBody()).requireOk()
    }

    suspend fun loadUnreadCount(): ApiResult<Int> = apiCall {
        val response = api.queryNewChatCount(EmptyBody()).requireOk()
        (response.tnvykmtxwho?.nkvwjiritrv ?: 0L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
    }

    suspend fun sendMessage(
        category: Long,
        content: String,
        attachments: List<String>,
    ): ApiResult<Unit> = apiCall {
        api.sendChatMessage(
            SendChatMessageRequest(
                bavlldyepqm = category,
                nlbqqbuskeo = content,
                zxcowailgqw = attachments,
            ),
        ).requireOk()
    }

    /**
     * Uploads one picked file and returns the server-side path used in a chat message. Attachments
     * are capped client-side at 10 MB, matching the API contract.
     */
    suspend fun uploadAttachment(context: Context, uri: Uri): ApiResult<String> = apiCall {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri).orEmpty().ifBlank { "application/octet-stream" }
        var displayName = ""
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) displayName = cursor.getString(index).orEmpty()
            }
        }
        val extension = displayName.substringAfterLast('.', "").ifBlank {
            when {
                mime.contains("png") -> "png"
                mime.contains("jpeg") -> "jpg"
                mime.contains("webp") -> "webp"
                mime.contains("mp4") -> "mp4"
                mime.contains("pdf") -> "pdf"
                else -> "bin"
            }
        }
        val link = api.getChatUploadUrl(GetChatUploadUrlRequest(rlfqlkscweh = extension)).requireOk()
        val path = link.tnvykmtxwho?.bbvobahhrlj.orEmpty()
        val uploadUrl = link.tnvykmtxwho?.hlymxaoyynz.orEmpty()
        if (path.isBlank() || uploadUrl.isBlank()) {
            throw IllegalStateException("Upload link unavailable")
        }
        val bytes = withContext(Dispatchers.IO) {
            resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Cannot read the selected file")
        }
        val limit = if (mime.startsWith("video/")) 20L * 1024 * 1024 else 10L * 1024 * 1024
        if (bytes.size > limit) {
            throw IllegalStateException(
                if (mime.startsWith("video/")) {
                    "Videos must be under 20 MB"
                } else {
                    "Images must be 10 MB or less"
                },
            )
        }
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(uploadUrl)
                .put(bytes.toRequestBody(mime.toMediaTypeOrNull()))
                .build()
            uploadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Attachment upload failed (${response.code})")
                }
            }
        }
        path
    }
}
