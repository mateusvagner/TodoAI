package com.mat.todoai.feature.assistant.data

import ai.koog.agents.core.agent.AIAgent
import com.mat.todoai.BuildConfig
import com.mat.todoai.core.domain.DataError
import com.mat.todoai.core.domain.Result
import com.mat.todoai.core.domain.TodoLocalDataSource
import com.mat.todoai.feature.assistant.domain.ChatTurn
import com.mat.todoai.feature.assistant.domain.TodoAssistant
import org.koin.core.annotation.Singleton
import java.time.Clock
import kotlin.coroutines.cancellation.CancellationException

@Singleton
class KoogTodoAssistant(
    private val llm: AssistantLlm,
    private val todos: TodoLocalDataSource,
    private val clock: Clock,
) : TodoAssistant {

    override suspend fun reply(conversation: List<ChatTurn>): Result<String, DataError> {
        if (BuildConfig.ANTHROPIC_AUTH_TOKEN.isBlank()) return Result.Error(DataError.Agent.NOT_CONFIGURED)

        val agent = AIAgent(
            promptExecutor = llm.promptExecutor,
            llmModel = llm.model,
            toolRegistry = todoToolRegistry(todos, clock),
            systemPrompt = assistantSystemPrompt(clock),
            maxIterations = MAX_ITERATIONS,
        )
        return try {
            Result.Success(agent.run(conversation.toAgentInput()).trim())
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.Error(e.toDataError())
        }
    }

    private companion object {
        // One iteration is one model request. Add, then confirm, takes two.
        const val MAX_ITERATIONS = 10
    }
}
