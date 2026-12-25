package com.krealoop.loopsmith.data.network

import com.google.gson.JsonParseException
import com.krealoop.loopsmith.data.network.model.ApiEnvelope
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlin.coroutines.cancellation.CancellationException

/**
 * Unified interface result encapsulation, the UI only cares about two states: Success / Failure.
 */
sealed interface ApiResult<out T> {
    data class Success<T>(val value: T) : ApiResult<T>

    data class Failure(
        val message: String,
        /** Business status code; null when network layer fails */
        val status: Long? = null,
        val cause: Throwable? = null,
    ) : ApiResult<Nothing>
}

/** The server returned an unsuccessful status code (business level failure). */
class ApiStatusException(
    val status: Long,
    val serverMessage: String,
) : IOException("status=$status, message=$serverMessage")

/**
 * Includes a layer of try/catch: network exceptions, Gson parsing exceptions, and business status codes other than 1 are all converted to [ApiResult.Failure].
 * Coroutine cancellation must be thrown as is and cannot be swallowed.
 */
suspend fun <T> apiCall(
    notifyNetworkError: Boolean = true,
    block: suspend () -> T,
): ApiResult<T> = try {
    ApiResult.Success(block())
} catch (e: ApiStatusException) {
    ApiResult.Failure(
        message = e.serverMessage.ifBlank { "Request failed (status=${e.status})" },
        status = e.status,
        cause = e,
    )
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    if (notifyNetworkError && e.isNetworkFailure()) NetworkErrorNotifier.report()
    ApiResult.Failure(message = e.readableMessage(), cause = e)
}

/** If the business code is not 1, [ApiStatusException] will be thrown and the warehouse layer will handle it uniformly. */
fun <T : ApiEnvelope> T.requireOk(): T {
    if (aiygtaghdjo != ApiConfig.STATUS_OK) {
        throw ApiStatusException(aiygtaghdjo, fodvenhyzmv)
    }
    return this
}

inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(transform(value))
    is ApiResult.Failure -> this
}

fun Throwable.readableMessage(): String = when (this) {
    is UnknownHostException -> "Cannot reach the server. Check the network or base URL."
    is SocketTimeoutException -> "Request timed out. Please try again."
    is SSLException -> "HTTPS handshake failed: $message"
    is JsonParseException -> "Failed to parse response: $message"
    is ApiStatusException -> message.orEmpty()
    is IOException -> "Network error: ${message ?: javaClass.simpleName}"
    else -> message ?: javaClass.simpleName
}