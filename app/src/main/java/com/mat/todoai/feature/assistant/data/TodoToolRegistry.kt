package com.mat.todoai.feature.assistant.data

import ai.koog.agents.core.tools.ToolRegistry
import com.mat.todoai.core.domain.TodoLocalDataSource
import java.time.Clock

/** The tools the assistant may call. The system prompt names the same three. */
internal fun todoToolRegistry(todos: TodoLocalDataSource, clock: Clock): ToolRegistry = ToolRegistry {
    tool(AddTodoTool(todos))
    tool(SearchTodosTool(todos))
    tool(TodoStatsTool(todos, clock))
}
