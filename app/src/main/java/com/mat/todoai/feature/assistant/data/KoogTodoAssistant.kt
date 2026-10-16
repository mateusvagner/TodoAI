package com.mat.todoai.feature.assistant.data

import ai.koog.agents.core.agent.AIAgent
import ai.koog.agents.core.tools.ToolRegistry
import com.mat.todoai.BuildConfig
import com.mat.todoai.core.domain.DataError
import com.mat.todoai.core.domain.Result
import com.mat.todoai.feature.assistant.domain.ChatTurn
import com.mat.todoai.feature.assistant.domain.TodoAssistant
import org.koin.core.annotation.Singleton
import java.time.Clock
import kotlin.coroutines.cancellation.CancellationException

/** The assistant knows the tools it is given, not the data they read: each tool gets its own dependencies from DI. */
@Singleton
class KoogTodoAssistant(
    private val llm: AssistantLlm,
    private val toolSet: AssistantToolSet,
    private val clock: Clock,
) : TodoAssistant {

    override suspend fun reply(conversation: List<ChatTurn>): Result<String, DataError> {
        if (BuildConfig.ANTHROPIC_AUTH_TOKEN.isBlank()) return Result.Error(DataError.Agent.NOT_CONFIGURED)

        val agent = AIAgent(
            promptExecutor = llm.promptExecutor,
            llmModel = llm.model,
            toolRegistry = ToolRegistry { toolSet.tools.forEach { tool(it) } },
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
