package com.mat.todoai.feature.assistant.data

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.doesNotContain
import assertk.assertions.isEqualTo
import com.mat.todoai.core.domain.Todo
import com.mat.todoai.feature.todo.FakeTodoLocalDataSource
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.LocalDate

class SearchTodosToolTest {
    private val todos = FakeTodoLocalDataSource()
    private val tool = SearchTodosTool(todos)

    private fun seed() {
        todos.todos += listOf(
            Todo(1, "Call the dentist", LocalDate.of(2026, 10, 20)),
            Todo(2, "Pay rent", LocalDate.of(2026, 10, 1), isDone = true),
            Todo(3, "Dentist follow-up", LocalDate.of(2026, 10, 22)),
        )
    }

    @Test
    fun `finds todos by words in the title, open and done`() = runTest {
        seed()

        val result = tool.execute(SearchTodosTool.Args(query = "dentist"))

        assertThat(result).contains("#1 [open] Call the dentist — due 2026-10-20")
        assertThat(result).contains("#3 [open] Dentist follow-up — due 2026-10-22")
        assertThat(result).doesNotContain("Pay rent")
    }

    @Test
    fun `finds todos in a due-date range`() = runTest {
        seed()

        val result = tool.execute(SearchTodosTool.Args(from = "2026-10-19", to = "2026-10-21"))

        assertThat(result).isEqualTo("#1 [open] Call the dentist — due 2026-10-20")
    }

    @Test
    fun `a blank bound means no bound`() = runTest {
        seed()

        val result = tool.execute(SearchTodosTool.Args(query = "", from = "", to = " "))

        assertThat(result).contains("Pay rent")
        assertThat(result).contains("Dentist follow-up")
    }

    @Test
    fun `from after to is reported and nothing is searched`() = runTest {
        seed()

        val result = tool.execute(SearchTodosTool.Args(from = "2026-10-25", to = "2026-10-20"))

        assertThat(result).contains("is after to")
    }

    @Test
    fun `a bound that is not a date is reported`() = runTest {
        seed()

        val result = tool.execute(SearchTodosTool.Args(from = "tomorrow"))

        assertThat(result).contains("\"tomorrow\" is not a date")
    }

    @Test
    fun `an empty result says so`() = runTest {
        seed()

        val result = tool.execute(SearchTodosTool.Args(query = "gym"))

        assertThat(result).isEqualTo("No todos found.")
    }

    @Test
    fun `results are capped at 50 lines and the rest is counted`() = runTest {
        repeat(60) { index ->
            todos.todos += Todo(index + 1L, "Task $index", LocalDate.of(2026, 10, 1).plusDays(index.toLong()))
        }

        val result = tool.execute(SearchTodosTool.Args())

        assertThat(result.lines().size).isEqualTo(51)
        assertThat(result).contains("10 more not shown, narrow the search.")
    }

    @Test
    fun `a storage failure says the search failed`() = runTest {
        todos.shouldFail = true

        val result = tool.execute(SearchTodosTool.Args(query = "dentist"))

        assertThat(result).contains("could not be read")
    }
}
