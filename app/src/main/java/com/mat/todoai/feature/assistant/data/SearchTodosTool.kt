package com.mat.todoai.feature.assistant.data

import ai.koog.agents.core.tools.SimpleTool
import ai.koog.agents.core.tools.annotations.LLMDescription
import ai.koog.serialization.typeToken
import com.mat.todoai.core.domain.Result
import com.mat.todoai.core.domain.Todo
import com.mat.todoai.core.domain.TodoLocalDataSource
import kotlinx.serialization.Serializable
import org.koin.core.annotation.Singleton

@Singleton
internal class SearchTodosTool(
    private val todos: TodoLocalDataSource,
) : SimpleTool<SearchTodosTool.Args>(
    argsType = typeToken<Args>(),
    name = "search_todos",
    description = "Finds the user's todos by words in the title and/or a due-date range, open and done. Use it before answering any question about what is on the list.",
) {
    @Serializable
    data class Args(
        @property:LLMDescription("Words to find in the title, e.g. \"dentist\". Leave out to search by date only")
        val query: String? = null,
        @property:LLMDescription("First due date to include, as yyyy-MM-dd, e.g. 2026-03-16. Leave out for no lower bound")
        val from: String? = null,
        @property:LLMDescription("Last due date to include, as yyyy-MM-dd, e.g. 2026-03-22. Leave out for no upper bound")
        val to: String? = null,
    )

    override suspend fun execute(args: Args): String {
        // A blank bound means "no bound". Text that isn't a date comes back as a message for the model.
        val fromText = args.from?.takeIf { it.isNotBlank() }
        val from = fromText?.let {
            parseIsoDate(it) ?: return "Not searched: \"$it\" is not a date. Use yyyy-MM-dd and call search_todos again."
        }
        val toText = args.to?.takeIf { it.isNotBlank() }
        val to = toText?.let {
            parseIsoDate(it) ?: return "Not searched: \"$it\" is not a date. Use yyyy-MM-dd and call search_todos again."
        }
        if (from != null && to != null && from.isAfter(to)) {
            return "Not searched: from ($from) is after to ($to). Swap them and call search_todos again."
        }

        val query = args.query?.trim()?.takeIf { it.isNotEmpty() }
        return when (val result = todos.searchTodos(query, from, to)) {
            is Result.Error -> "The todos could not be read. Tell the user the search failed."
            is Result.Success -> formatResults(result.data)
        }
    }

    private fun formatResults(found: List<Todo>): String {
        if (found.isEmpty()) return "No todos found."
        val lines = found.take(MAX_LINES).joinToString("\n") { todo ->
            "#${todo.id} [${if (todo.isDone) "done" else "open"}] ${todo.title} — due ${todo.dueDate}"
        }
        val hidden = found.size - MAX_LINES
        return if (hidden > 0) "$lines\n$hidden more not shown, narrow the search." else lines
    }

    private companion object {
        const val MAX_LINES = 50
    }
}
