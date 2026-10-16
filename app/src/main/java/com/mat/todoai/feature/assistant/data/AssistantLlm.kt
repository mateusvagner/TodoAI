package com.mat.todoai.feature.assistant.data

import ai.koog.prompt.executor.model.PromptExecutor
import ai.koog.prompt.llm.LLModel

/**
 * The model the assistant talks to, and the executor that serves it. The agent receives this and never
 * names a provider, so switching provider means choosing another AssistantLlm in DI, not changing the agent.
 */
class AssistantLlm(
    val promptExecutor: PromptExecutor,
    val model: LLModel,
)
