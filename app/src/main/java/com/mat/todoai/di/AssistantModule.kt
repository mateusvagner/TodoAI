package com.mat.todoai.di

import ai.koog.prompt.executor.clients.anthropic.AnthropicClientSettings
import ai.koog.prompt.executor.clients.anthropic.AnthropicLLMClient
import ai.koog.prompt.executor.llms.MultiLLMPromptExecutor
import ai.koog.prompt.executor.model.PromptExecutor
import ai.koog.http.client.ktor.KtorKoogHttpClient
import ai.koog.prompt.llm.LLMProvider
import com.mat.todoai.BuildConfig
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.Configuration
import org.koin.core.annotation.Module
import org.koin.core.annotation.Singleton

@Module
@Configuration
@ComponentScan("com.mat.todoai.feature.assistant")
class AssistantModule {

    // One shared LLM client for every agent. The gateway needs a Bearer token and a filtered SSE stream,
    // which GatewayKoogHttpClientFactory takes care of.
    @Singleton
    fun promptExecutor(): PromptExecutor {
        val client = AnthropicLLMClient(
            apiKey = BuildConfig.ANTHROPIC_AUTH_TOKEN,
            settings = AnthropicClientSettings(baseUrl = BuildConfig.ANTHROPIC_BASE_URL),
            httpClientFactory = GatewayKoogHttpClientFactory(
                delegate = KtorKoogHttpClient.Factory(HttpClient(OkHttp)),
                token = BuildConfig.ANTHROPIC_AUTH_TOKEN,
            ),
        )
        return MultiLLMPromptExecutor(mapOf(LLMProvider.Anthropic to client))
    }
}
