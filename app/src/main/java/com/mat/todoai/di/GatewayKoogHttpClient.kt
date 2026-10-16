package com.mat.todoai.di

import ai.koog.http.client.KoogHttpClient
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json
import kotlin.reflect.KClass

/**
 * The AI gateway differs from the provider APIs in two ways, and neither AnthropicLLMClient nor
 * OpenAILLMClient handles them: it only accepts `Authorization: Bearer`, and it ends every SSE stream
 * with `data: [DONE]`. Both clients use this factory. This is the only place that knows about the gateway's quirks.
 */
internal class GatewayKoogHttpClientFactory(
    private val delegate: KoogHttpClient.Factory,
    private val token: String,
) : KoogHttpClient.Factory {

    override fun create(
        clientName: String,
        baseUrl: String,
        headers: Map<String, String>,
        queryParameters: Map<String, String>,
        requestTimeoutMillis: Long,
        connectTimeoutMillis: Long,
        socketTimeoutMillis: Long,
        json: Json,
    ): KoogHttpClient = DoneFilteringKoogHttpClient(
        delegate.create(
            clientName,
            baseUrl,
            headers.filterKeys { !it.equals(API_KEY_HEADER, ignoreCase = true) } +
                (HttpHeaders.Authorization to "Bearer $token"),
            queryParameters,
            requestTimeoutMillis,
            connectTimeoutMillis,
            socketTimeoutMillis,
            json,
        ),
    )

    private companion object {
        const val API_KEY_HEADER = "x-api-key"
    }
}

private class DoneFilteringKoogHttpClient(
    private val delegate: KoogHttpClient,
) : KoogHttpClient by delegate {

    override fun <T : Any, R : Any, O : Any> sse(
        path: String,
        requestBody: T,
        requestBodyType: KClass<T>,
        dataFilter: (String?) -> Boolean,
        decodeStreamingResponse: (String) -> R,
        processStreamingChunk: (R) -> O?,
        parameters: Map<String, String>,
        headers: Map<String, String>,
    ): Flow<O> = delegate.sse(
        path,
        requestBody,
        requestBodyType,
        { data -> data?.trim() != DONE_SENTINEL && dataFilter(data) },
        decodeStreamingResponse,
        processStreamingChunk,
        parameters,
        headers,
    )

    private companion object {
        const val DONE_SENTINEL = "[DONE]"
    }
}
