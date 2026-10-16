package com.mat.todoai.feature.assistant.data

import ai.koog.agents.core.tools.SimpleTool
import ai.koog.agents.core.tools.annotations.LLMDescription
import ai.koog.serialization.typeToken
import com.mat.todoai.core.domain.Result
import com.mat.todoai.core.domain.TodoLocalDataSource
import com.mat.todoai.core.domain.validateTitle
import kotlinx.serialization.Serializable
import org.koin.core.annotation.Singleton

@Singleton
internal class AddTodoTool(
    private val todos: TodoLocalDataSource,
) : SimpleTool<AddTodoTool.Args>(
    argsType = typeToken<Args>(),
    name = "add_todo",
    description = "Adds a todo to the user's list. Always needs a due date.",
) {
    @Serializable
    data class Args(
        @property:LLMDescription("What has to be done, as a short phrase, e.g. \"Call the dentist\"")
        val title: String,
        @property:LLMDescription("Due date as yyyy-MM-dd, e.g. 2026-03-20. Work out relative dates such as 'tomorrow' from today's date in the system prompt")
        val dueDate: String,
    )

    override suspend fun execute(args: Args): String {
        val title = args.title.trim()
        val titleCheck = validateTitle(title)
        if (titleCheck is Result.Error) {
            return "Not added: ${titleCheck.error.reason()}. Fix the title and call add_todo again."
        }
        val dueDate = parseIsoDate(args.dueDate)
            ?: return "Not added: \"${args.dueDate}\" is not a date. Use yyyy-MM-dd and call add_todo again."

        return when (val result = todos.addTodo(title, dueDate)) {
            is Result.Success -> "Added \"${result.data.title}\", due ${result.data.dueDate}."
            is Result.Error -> "Not added: the app could not save it. Tell the user it was not added."
        }
    }
}
