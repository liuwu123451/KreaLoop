package com.krealoop.loopsmith.data.network



import com.google.gson.GsonBuilder
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/** The result of a request for the interface debugging page. */
data class ConsoleResult(
    val url: String,
    val code: Int,
    val durationMillis: Long,
    val body: String,
)

/**
 * Interface debugging: directly send a `{}` request to any path to see the real response.
 *
 * The api client with obfuscated headers is used, so "interface path + header packaging" can be verified here at the same time.
 */
class ApiConsole(
    private val client: OkHttpClient,
    private val headerFactory: RequestHeaderFactory,
) {
    private val gson = GsonBuilder().setPrettyPrinting().create()
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    suspend fun execute(path: String): ConsoleResult = withContext(Dispatchers.IO) {
        val url = ApiConfig.endpointUrl(path)
        val request = Request.Builder()
            .url(url)
            .post(EMPTY_JSON.toRequestBody(jsonType))
            .build()
        val startedAt = System.nanoTime()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            val elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt)
            ConsoleResult(
                url = url,
                code = response.code,
                durationMillis = elapsed,
                body = pretty(body),
            )
        }
    }

    /** The three headers that will be sent out are currently compared to the example of KreaVideo.txt when debugging. */
    fun headerPreview(): String = headerFactory.create().entries.joinToString("\n") { (name, value) ->
        "$name: $value"
    }

    private fun pretty(body: String): String {
        if (body.isBlank()) return "(empty)"
        return runCatching { gson.toJson(JsonParser.parseString(body)) }.getOrDefault(body)
    }

    private companion object {
        const val EMPTY_JSON = "{}"
    }
}