package com.mat.todoai.feature.assistant.data

import ai.koog.agents.core.tools.SimpleTool
import ai.koog.agents.core.tools.annotations.LLMDescription
import ai.koog.serialization.typeToken
import com.mat.todoai.core.domain.Result
import com.mat.todoai.core.domain.TodoLocalDataSource
import kotlinx.serialization.Serializable
import org.koin.core.annotation.Singleton

@Singleton
internal class CompleteTodoTool(
    private val todos: TodoLocalDataSource,
) : SimpleTool<CompleteTodoTool.Args>(
    argsType = typeToken<Args>(),
    name = "complete_todo",
    description = "Marks a todo as done. Needs the todo's id as shown by search_todos. Search first if you do not have it.",
) {
    @Serializable
    data class Args(
        @property:LLMDescription("The todo's id, as shown by search_todos, e.g. 3")
        val id: Long,
    )

    override suspend fun execute(args: Args): String {
        val todo = when (val found = findTodo(todos, args.id)) {
            is Result.Error -> return "Not completed: the todos could not be read. Tell the user it is still open."
            is Result.Success -> found.data ?: return "No todo #${args.id}. Search for the todo to get its id, then call complete_todo again."
        }
        if (todo.isDone) return "\"${todo.title}\" was already done."

        return when (todos.setDone(args.id, true)) {
            is Result.Success -> "Marked \"${todo.title}\" as done."
            is Result.Error -> "Not completed: the app could not save it. Tell the user it is still open."
        }
    }
}
