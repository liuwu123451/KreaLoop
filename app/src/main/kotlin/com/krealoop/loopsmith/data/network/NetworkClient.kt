package com.krealoop.loopsmith.data.network

import android.util.Log
import com.krealoop.loopsmith.KreaLog
import com.krealoop.loopsmith.data.network.model.ApiEndpoints
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okio.Buffer
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Global OkHttp / Retrofit setup.
 *
 * Logging is intentionally limited to API traffic: every request and response of every endpoint
 * declared in [ApiService] is printed with the endpoint title, HTTP method/URL and response code.
 * Image and video traffic is not logged at all.
 */
object NetworkClient {

    fun createBaseClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(ApiConfig.CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(ApiConfig.READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(ApiConfig.WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .addInterceptor(userAgentInterceptor())
        .build()

    /** API client: UA -> obfuscated headers -> named request/response logger. */
    fun createApiClient(
        base: OkHttpClient,
        headerFactory: RequestHeaderFactory,
    ): OkHttpClient = base.newBuilder()
        .apply {
            interceptors().clear()
            addInterceptor(userAgentInterceptor())
            addInterceptor(ApiHeaderInterceptor(headerFactory))
            addInterceptor(ApiLoggingInterceptor())
            addInterceptor(sessionExpiryInterceptor())
        }
        .build()

    /** A 401 means the stored bearer token is no longer valid; the UI handles the redirect. */
    private fun sessionExpiryInterceptor(): Interceptor = Interceptor { chain ->
        val response = chain.proceed(chain.request())
        if (response.code == 401) SessionExpiryBus.notifyExpired()
        response
    }

    fun createPlaybackClient(base: OkHttpClient): OkHttpClient = base.newBuilder()
        .apply {
            interceptors().clear()
            addInterceptor(userAgentInterceptor())
        }
        .build()

    fun createApiService(client: OkHttpClient): ApiService = Retrofit.Builder()
        .baseUrl(ApiConfig.BASE_URL)
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(ApiService::class.java)

    private fun userAgentInterceptor(): Interceptor = Interceptor { chain ->
        chain.proceed(
            chain.request().newBuilder()
                .header("User-Agent", ApiConfig.USER_AGENT)
                .build(),
        )
    }
}

/** Maps `/api/xxx` back to the English endpoint title used by the API console. */
private object ApiNames {
    private val titles: Map<String, String> by lazy {
        ApiEndpoints.ALL.associate { it.path to it.title }
    }

    fun of(url: HttpUrl): String {
        val segment = url.pathSegments.lastOrNull().orEmpty()
        return titles[segment] ?: segment.ifBlank { "API" }
    }
}

/**
 * Prints every documented API transaction:
 *
 * `<endpoint> sent data: <method> <url> <json>`
 * `<endpoint> response data: <http code> <json>`
 *
 * A network failure additionally prints `<endpoint> response error: ...` because there is no HTTP
 * response in that case. Bodies are printed in readable field names by [ApiLogPretty].
 */
private class ApiLoggingInterceptor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val name = ApiNames.of(request.url)
        val isGuestAccount =
            request.url.encodedPath.endsWith("/${ApiEndpoints.GET_GUEST_ACCOUNT}")
        val isGlobalMessages =
            request.url.encodedPath.endsWith("/${ApiEndpoints.GET_GLOBAL_MESSAGE_LIST}")
        val requestBody = request.body?.let { body ->
            Buffer().also { buffer -> body.writeTo(buffer) }.readUtf8()
        }.orEmpty()
        if (isGuestAccount) {
            logRaw("Guest account raw sent data: ${request.method} ${request.url}", requestBody)
        }
        log("$name sent data: ${request.method} ${request.url}", requestBody)

        val response = try {
            chain.proceed(request)
        } catch (error: IOException) {
            log("$name response error:", error.message.orEmpty())
            throw error
        }
        val responseBody = response.peekBody(MAX_PEEK_BYTES).string()
        if (isGuestAccount) {
            logRaw("Guest account raw response data: ${response.code}", responseBody)
        }
        if (isGlobalMessages) {
            logRaw("Global messages raw response data: ${response.code}", responseBody)
        }
        log("$name response data: ${response.code}", responseBody)
        return response
    }

    private fun logRaw(head: String, body: String) {
        val message = if (body.isBlank()) head else "$head $body"
        if (message.length <= CHUNK_SIZE) {
            Log.d(KreaLog.TAG, message)
            return
        }
        message.chunked(CHUNK_SIZE).forEachIndexed { index, part ->
            Log.d(KreaLog.TAG, if (index == 0) part else "$head [${index + 1}] $part")
        }
    }

    private fun log(head: String, body: String) {
        val plain = ApiLogPretty.format(body)
        val message = if (plain.isBlank()) head else "$head $plain"
        if (message.length <= CHUNK_SIZE) {
            Log.d(KreaLog.TAG, message)
            return
        }
        message.chunked(CHUNK_SIZE).forEachIndexed { index, part ->
            Log.d(KreaLog.TAG, if (index == 0) part else "$head [${index + 1}] $part")
        }
    }

    private companion object {
        const val CHUNK_SIZE = 3000
        const val MAX_PEEK_BYTES = 2_000_000L
    }
}

/** Recomputes headers on every request so token / attribution changes apply immediately. */
class ApiHeaderInterceptor(
    private val headerFactory: RequestHeaderFactory,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val builder = chain.request().newBuilder()
        val headers = headerFactory.create()
        if (chain.request().url.encodedPath.endsWith("/${ApiEndpoints.GET_GUEST_ACCOUNT}")) {
            Log.d(KreaLog.TAG, "Guest account request headers: $headers")
        }
        headers.forEach { (name, value) -> builder.header(name, value) }
        val outbound = builder.build()
        if (outbound.url.encodedPath.endsWith("/${ApiEndpoints.GET_GLOBAL_MESSAGE_LIST}")) {
            outbound.headers.forEach { (name, value) ->
                logHeaderRaw("Global messages raw request header $name", value)
            }
        }
        return chain.proceed(outbound)
    }

    private fun logHeaderRaw(head: String, value: String) {
        val message = "$head: $value"
        if (message.length <= 3000) {
            Log.d(KreaLog.TAG, message)
            return
        }
        message.chunked(3000).forEachIndexed { index, part ->
            Log.d(KreaLog.TAG, if (index == 0) part else "$head [${index + 1}]: $part")
        }
    }
}
