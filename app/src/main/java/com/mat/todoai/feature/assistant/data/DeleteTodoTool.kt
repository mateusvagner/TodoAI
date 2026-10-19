package com.mat.todoai.feature.assistant.data

import ai.koog.agents.core.tools.SimpleTool
import ai.koog.agents.core.tools.annotations.LLMDescription
import ai.koog.serialization.typeToken
import com.mat.todoai.core.domain.Result
import com.mat.todoai.core.domain.TodoLocalDataSource
import kotlinx.serialization.Serializable
import org.koin.core.annotation.Singleton

@Singleton
internal class DeleteTodoTool(
    private val todos: TodoLocalDataSource,
) : SimpleTool<DeleteTodoTool.Args>(
    argsType = typeToken<Args>(),
    name = "delete_todo",
    description = "Deletes a todo for good. Needs the todo's id as shown by search_todos. Only call it when the user asks to delete that todo.",
) {
    @Serializable
    data class Args(
        @property:LLMDescription("The todo's id, as shown by search_todos, e.g. 3")
        val id: Long,
    )

    override suspend fun execute(args: Args): String {
        val todo = when (val found = findTodo(todos, args.id)) {
            is Result.Error -> return "Not deleted: the todos could not be read. Tell the user it is still on the list."
            is Result.Success -> found.data ?: return "No todo #${args.id}. Search for the todo to get its id, then call delete_todo again."
        }

        return when (todos.deleteTodo(args.id)) {
            is Result.Success -> "Deleted \"${todo.title}\"."
            is Result.Error -> "Not deleted: the app could not delete it. Tell the user it is still on the list."
        }
    }
}
