package com.mat.todoai.feature.assistant.data

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import com.mat.todoai.feature.todo.FakeTodoLocalDataSource
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.LocalDate

class AddTodoToolTest {
    private val todos = FakeTodoLocalDataSource()
    private val tool = AddTodoTool(todos)

    @Test
    fun `adds a todo for a valid date`() = runTest {
        val result = tool.execute(AddTodoTool.Args(title = "Call mom", dueDate = "2026-03-20"))

        assertThat(todos.todos.single().dueDate).isEqualTo(LocalDate.of(2026, 3, 20))
        assertThat(result).isEqualTo("Added \"Call mom\", due 2026-03-20.")
    }

    @Test
    fun `a malformed date comes back as a message for the model and saves nothing`() = runTest {
        val result = tool.execute(AddTodoTool.Args(title = "Call mom", dueDate = "next friday"))

        assertThat(todos.todos).isEmpty()
        assertThat(result).contains("yyyy-MM-dd")
    }

    @Test
    fun `a date that does not exist is rejected`() = runTest {
        val result = tool.execute(AddTodoTool.Args(title = "Renew passport", dueDate = "2026-02-31"))

        assertThat(todos.todos).isEmpty()
        assertThat(result).contains("Not added")
    }

    @Test
    fun `an empty title is rejected`() = runTest {
        val result = tool.execute(AddTodoTool.Args(title = "   ", dueDate = "2026-03-20"))

        assertThat(todos.todos).isEmpty()
        assertThat(result).isEqualTo("Not added: the title is empty. Fix the title and call add_todo again.")
    }

    @Test
    fun `a title over the limit is rejected`() = runTest {
        val result = tool.execute(AddTodoTool.Args(title = "x".repeat(201), dueDate = "2026-03-20"))

        assertThat(todos.todos).isEmpty()
        assertThat(result).contains("longer than 200 characters")
    }

    @Test
    fun `a storage failure says the todo was not added`() = runTest {
        todos.shouldFail = true

        val result = tool.execute(AddTodoTool.Args(title = "Call mom", dueDate = "2026-03-20"))

        assertThat(todos.todos).isEmpty()
        assertThat(result).contains("Not added: the app could not save it")
    }
}
