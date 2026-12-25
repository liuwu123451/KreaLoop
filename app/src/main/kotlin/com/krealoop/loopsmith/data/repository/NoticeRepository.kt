package com.krealoop.loopsmith.data.repository

import com.google.gson.JsonParser
import com.krealoop.loopsmith.data.model.AppNotice
import com.krealoop.loopsmith.data.model.NoticeSegment
import com.krealoop.loopsmith.data.network.ApiResult
import com.krealoop.loopsmith.data.network.ApiService
import com.krealoop.loopsmith.data.network.apiCall
import com.krealoop.loopsmith.data.network.model.EmptyBody
import com.krealoop.loopsmith.data.network.model.GetPushMessageListRequest
import com.krealoop.loopsmith.data.network.model.MarkPushMessageReadRequest
import com.krealoop.loopsmith.data.network.requireOk

/** Push / global notices. The global-message request sends an empty body. */
class NoticeRepository(private val api: ApiService) {

    suspend fun loadDefaultNotices(includePush: Boolean): ApiResult<List<AppNotice>> = apiCall {
        val global = try {
            api.getGlobalMessageList(EmptyBody()).requireOk().tnvykmtxwho.orEmpty().filterNotNull().mapNotNull { item ->
                val title = item.ulsfmtgpqyk.orEmpty()
                val body = item.yfkefbwcqbr.orEmpty()
                val image = item.grplscdxkgo.orEmpty()
                if (title.isBlank() && body.isBlank() && image.isBlank()) return@mapNotNull null
                val text = body.ifBlank { title }
                val jump = parseJump(item.xxfkzjpxinp.orEmpty())
                AppNotice(
                    id = item.kgksyffvprx,
                    title = title.ifBlank { "Notice" },
                    body = text,
                    jumpType = item.nicuazznhbl,
                    jumpParam = item.xxfkzjpxinp.orEmpty(),
                    push = false,
                    imageUrl = image,
                    url = jump.url,
                    button = jump.button,
                    categoryType = jump.category,
                    fundId = jump.fundId,
                    segments = copySegments(text),
                    messageType = item.yalaflqqkus,
                )
            }
        } catch (_: Exception) {
            emptyList()
        }

        if (!includePush) return@apiCall global

        val push = try {
            api.getPushMessageList(
                GetPushMessageListRequest(
                    iqakmpdjqgu = 20,
                    ziozflmvvpq = 1,
                    whhuvybecaw = PUSH_STATUS_UNREAD,
                ),
            ).requireOk().tnvykmtxwho.orEmpty().filterNotNull()
                    .mapNotNull { item ->
                    val title = item.ktckuzxhlxo.orEmpty()
                    val body = item.emhufamshwg.orEmpty()
                    val image = item.hvvihfjzipf.orEmpty()
                    if (title.isBlank() && body.isBlank() && image.isBlank()) return@mapNotNull null
                    val text = body.ifBlank { title }
                    val jump = parseJump(item.ucnovqgzatz.orEmpty())
                    AppNotice(
                        id = item.ailheottnfp,
                        title = title.ifBlank { "Notice" },
                        body = text,
                        jumpType = item.ybxojrfybib,
                        jumpParam = item.ucnovqgzatz.orEmpty(),
                        push = true,
                        imageUrl = image,
                        url = jump.url,
                        button = jump.button,
                        createdAt = item.dfkuuvrhxxv,
                        categoryType = jump.category,
                        fundId = jump.fundId,
                        segments = copySegments(text),
                    )
                }
        } catch (_: Exception) {
            emptyList()
        }
        global + push
    }

    suspend fun markPushRead(id: Long): ApiResult<Unit> = apiCall {
        api.markPushMessageRead(MarkPushMessageReadRequest(ykjdxjldlmd = id)).requireOk()
    }

    private data class JumpBits(
        val button: String = "",
        val url: String = "",
        val category: Long = 0L,
        val fundId: Long = 0L,
    )

    private fun parseJump(raw: String): JumpBits {
        val fallback = raw.takeIf { it.isNotBlank() && !it.trim().startsWith("{") }?.let {
            if (it.startsWith("http")) JumpBits(button = "Open", url = it) else JumpBits(button = it)
        } ?: JumpBits()
        if (raw.isBlank() || !raw.trim().startsWith("{")) return fallback
        return runCatching {
            val root = JsonParser.parseString(raw).asJsonObject
            var button = ""
            var url = ""
            var category = 0L
            var fundId = 0L
            root.entrySet().forEach { (key, value) ->
                when {
                    key == "etrblngbrcawf" && value.isJsonPrimitive && value.asJsonPrimitive.isNumber ->
                        category = value.asLong
                    key == "zbobndndkwc" && value.isJsonPrimitive && value.asJsonPrimitive.isNumber ->
                        category = value.asLong
                    key == "xcfxypzvfiy" && value.isJsonPrimitive && value.asJsonPrimitive.isNumber ->
                        fundId = value.asLong
                    key == "manathtqnrq" && value.isJsonPrimitive && value.asJsonPrimitive.isString ->
                        url = value.asString
                    key == "phhdknlzjnv" && value.isJsonPrimitive && value.asJsonPrimitive.isString ->
                        button = value.asString
                    key == "hqvvaogxfukvq" && value.isJsonPrimitive && value.asJsonPrimitive.isString ->
                        button = value.asString
                    value.isJsonPrimitive && value.asJsonPrimitive.isString -> {
                        val text = value.asString
                        val number = text.toLongOrNull()
                        when {
                            text.startsWith("http://") || text.startsWith("https://") -> url = text
                            number != null -> if (fundId == 0L) fundId = number
                            button.isBlank() -> button = text
                        }
                    }
                    value.isJsonPrimitive && value.asJsonPrimitive.isNumber ->
                        if (fundId == 0L) fundId = value.asLong
                }
            }
            JumpBits(button, url, category, fundId)
        }.getOrDefault(fallback)
    }

    /** Text inside [], 【】 or ［］ becomes copyable; the brackets themselves are removed. */
    private fun copySegments(body: String): List<NoticeSegment> {
        val result = mutableListOf<NoticeSegment>()
        var index = 0
        Regex("""[\[【［]([^\]】］]+)[\]】］]""").findAll(body).forEach { match ->
            if (match.range.first > index) {
                result += NoticeSegment(body.substring(index, match.range.first))
            }
            result += NoticeSegment(match.groupValues[1], copyable = true)
            index = match.range.last + 1
        }
        if (index < body.length) result += NoticeSegment(body.substring(index))
        return result.ifEmpty { listOf(NoticeSegment(body)) }
    }

    private companion object {
        const val PUSH_STATUS_UNREAD = 1L
    }
}
