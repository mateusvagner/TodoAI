package com.mat.todoai.feature.assistant.data

import assertk.assertThat
import assertk.assertions.isEqualTo
import com.mat.todoai.core.domain.Todo
import com.mat.todoai.feature.todo.FakeTodoLocalDataSource
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class TodoStatsToolTest {
    // 2026-10-16 is a Friday.
    private val clock = Clock.fixed(Instant.parse("2026-10-16T09:00:00Z"), ZoneOffset.UTC)
    private val todos = FakeTodoLocalDataSource()
    private val tool = TodoStatsTool(todos, clock)

    @Test
    fun `counts total, open, done, overdue, due today and the next 7 days`() = runTest {
        todos.todos += listOf(
            Todo(1, "Pay rent", LocalDate.of(2026, 10, 10)),                  // open, overdue
            Todo(2, "Gym", LocalDate.of(2026, 10, 16)),                       // open, today
            Todo(3, "Call mom", LocalDate.of(2026, 10, 20)),                  // open, next 7 days
            Todo(4, "Dentist", LocalDate.of(2026, 11, 5)),                    // open, later
            Todo(5, "Old thing", LocalDate.of(2026, 10, 1), isDone = true),   // done, not overdue
        )

        val result = tool.execute(TodoStatsTool.Args())

        assertThat(result).isEqualTo(
            "Total 5, open 4, done 1, overdue 1, due today 1, due in the next 7 days 1.",
        )
    }

    @Test
    fun `an empty list has zero counts`() = runTest {
        val result = tool.execute(TodoStatsTool.Args())

        assertThat(result).isEqualTo("Total 0, open 0, done 0, overdue 0, due today 0, due in the next 7 days 0.")
    }

    @Test
    fun `a failed read says the todos could not be read`() = runTest {
        todos.shouldFail = true

        assertThat(tool.execute(TodoStatsTool.Args())).isEqualTo("The todos could not be read. Tell the user.")
    }
}
