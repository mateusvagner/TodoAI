package com.mat.todoai.feature.assistant.data

import ai.koog.agents.core.agent.exception.AIAgentException
import ai.koog.agents.core.agent.exception.AIAgentMaxNumberOfIterationsReachedException
import ai.koog.http.client.KoogHttpClientException
import com.mat.todoai.core.domain.DataError
import io.ktor.client.plugins.HttpRequestTimeoutException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** Walks the cause chain, because Koog may wrap the underlying exception. */
internal fun Throwable.toDataError(): DataError {
    val causes = generateSequence(this) { it.cause }

    if (causes.any { it is AIAgentMaxNumberOfIterationsReachedException }) return DataError.Agent.STEP_LIMIT_REACHED

    causes.filterIsInstance<KoogHttpClientException>().firstOrNull()?.statusCode?.let { status ->
        return when (status) {
            401, 403 -> DataError.Network.UNAUTHORIZED
            429 -> DataError.Network.RATE_LIMITED
            in 500..599 -> DataError.Network.SERVER_ERROR
            else -> DataError.Network.UNKNOWN
        }
    }

    return causes.firstNotNullOfOrNull { cause ->
        when (cause) {
            is UnknownHostException, is ConnectException -> DataError.Network.NO_INTERNET
            is SocketTimeoutException, is HttpRequestTimeoutException -> DataError.Network.REQUEST_TIMEOUT
            is AIAgentException -> DataError.Agent.UNKNOWN
            else -> null
        }
    } ?: DataError.Network.UNKNOWN
}
