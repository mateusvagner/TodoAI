package com.mat.todoai.feature.assistant.data

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import com.mat.todoai.core.domain.Result
import com.mat.todoai.feature.todo.FakeTodoLocalDataSource
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.LocalDate

class DeleteTodoToolTest {
    private val todos = FakeTodoLocalDataSource()
    private val tool = DeleteTodoTool(todos)

    @Test
    fun `deletes only that todo and says so`() = runTest {
        val id = (todos.addTodo("Call mom", LocalDate.of(2026, 3, 20)) as Result.Success).data.id
        todos.addTodo("Buy milk", LocalDate.of(2026, 3, 21))

        val result = tool.execute(DeleteTodoTool.Args(id))

        assertThat(todos.todos.map { it.title }).containsExactly("Buy milk")
        assertThat(result).isEqualTo("Deleted \"Call mom\".")
    }

    @Test
    fun `an unknown id changes nothing and asks for a search`() = runTest {
        val result = tool.execute(DeleteTodoTool.Args(99))

        assertThat(todos.todos).isEmpty()
        assertThat(result).contains("No todo #99")
    }

    @Test
    fun `a read failure says the todo is still on the list`() = runTest {
        todos.shouldFail = true

        val result = tool.execute(DeleteTodoTool.Args(1))

        assertThat(result).contains("still on the list")
    }
}
