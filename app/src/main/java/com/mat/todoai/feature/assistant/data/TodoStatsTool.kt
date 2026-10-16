package com.mat.todoai.feature.assistant.data

import ai.koog.agents.core.tools.SimpleTool
import ai.koog.serialization.typeToken
import com.mat.todoai.core.domain.Result
import com.mat.todoai.core.domain.TodoLocalDataSource
import kotlinx.serialization.Serializable
import org.koin.core.annotation.Singleton
import java.time.Clock
import java.time.LocalDate

@Singleton
internal class TodoStatsTool(
    private val todos: TodoLocalDataSource,
    private val clock: Clock,
) : SimpleTool<TodoStatsTool.Args>(
    argsType = typeToken<Args>(),
    name = "todo_stats",
    description = "Counts the user's todos: total, open, done, overdue, due today and due in the next 7 days. Use it for questions about workload and for insights.",
) {
    @Serializable
    class Args

    override suspend fun execute(args: Args): String {
        val list = (todos.getTodos() as? Result.Success)?.data
            ?: return "The todos could not be read. Tell the user."
        val today = LocalDate.now(clock)
        val open = list.filter { !it.isDone }
        return "Total ${list.size}, open ${open.size}, done ${list.size - open.size}, " +
            "overdue ${open.count { it.dueDate.isBefore(today) }}, " +
            "due today ${open.count { it.dueDate == today }}, " +
            "due in the next 7 days ${open.count { it.dueDate in today.plusDays(1)..today.plusDays(7) }}."
    }
}
