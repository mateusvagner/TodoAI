package com.mat.todoai.feature.assistant.data

import ai.koog.agents.core.tools.ToolBase

/**
 * The tools the assistant may call. A wrapper, not a bare List: Koin injects a List parameter as "every
 * definition of the element type" (here none, so an empty list), not as the list a function builder returns.
 */
class AssistantToolSet(
    val tools: List<ToolBase<*, *>>,
)
