package com.mat.todoai.di

import ai.koog.prompt.executor.clients.anthropic.AnthropicClientSettings
import ai.koog.prompt.executor.clients.anthropic.AnthropicLLMClient
import ai.koog.prompt.executor.clients.anthropic.AnthropicModels
import ai.koog.prompt.executor.clients.openai.OpenAIClientSettings
import ai.koog.prompt.executor.clients.openai.OpenAILLMClient
import ai.koog.prompt.executor.clients.openai.OpenAIModels
import ai.koog.prompt.executor.llms.MultiLLMPromptExecutor
import ai.koog.prompt.executor.model.PromptExecutor
import ai.koog.http.client.ktor.KtorKoogHttpClient
import ai.koog.prompt.llm.LLMProvider
import com.mat.todoai.BuildConfig
import com.mat.todoai.feature.assistant.data.AddTodoTool
import com.mat.todoai.feature.assistant.data.CompleteTodoTool
import com.mat.todoai.feature.assistant.data.DeleteTodoTool
import com.mat.todoai.feature.assistant.data.AssistantLlm
import com.mat.todoai.feature.assistant.data.AssistantToolSet
import com.mat.todoai.feature.assistant.data.SearchTodosTool
import com.mat.todoai.feature.assistant.data.TodoStatsTool
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.Configuration
import org.koin.core.annotation.Module
import org.koin.core.annotation.Singleton

enum class AssistantProvider { Anthropic, OpenAi }

@Module
@Configuration
@ComponentScan("com.mat.todoai.feature.assistant")
class AssistantModule {

    // The provider the assistant wraps. Change this line to switch; the agent code does not change.
    private val provider = AssistantProvider.OpenAi

    @Singleton
    fun assistantLlm(): AssistantLlm = when (provider) {
        AssistantProvider.Anthropic -> AssistantLlm(anthropicPromptExecutor(), AnthropicModels.Haiku_4_5)
        AssistantProvider.OpenAi -> AssistantLlm(openAiPromptExecutor(), OpenAIModels.Chat.GPT5Mini)
    }

    // The tools the assistant may call, each built by Koin with only what it needs. The system prompt names
    // the same five (AssistantSystemPromptTest checks it). Internal: the tool classes are internal.
    @Singleton
    internal fun assistantToolSet(
        addTodo: AddTodoTool,
        searchTodos: SearchTodosTool,
        todoStats: TodoStatsTool,
        completeTodo: CompleteTodoTool,
        deleteTodo: DeleteTodoTool,
    ): AssistantToolSet = AssistantToolSet(listOf(addTodo, searchTodos, todoStats, completeTodo, deleteTodo))

    // Both executors send the same gateway token. GatewayKoogHttpClientFactory takes care of the gateway's quirks.
    private fun anthropicPromptExecutor(): PromptExecutor {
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

    private fun openAiPromptExecutor(): PromptExecutor {
        val client = OpenAILLMClient(
            apiKey = BuildConfig.ANTHROPIC_AUTH_TOKEN,
            settings = OpenAIClientSettings(baseUrl = BuildConfig.ANTHROPIC_BASE_URL),
            httpClientFactory = GatewayKoogHttpClientFactory(
                delegate = KtorKoogHttpClient.Factory(HttpClient(OkHttp)),
                token = BuildConfig.ANTHROPIC_AUTH_TOKEN,
            ),
        )
        return MultiLLMPromptExecutor(mapOf(LLMProvider.OpenAI to client))
    }
}
