package com.mat.todoai.feature.assistant.data

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEqualTo
import com.mat.todoai.core.domain.Result
import com.mat.todoai.feature.todo.FakeTodoLocalDataSource
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.LocalDate

class CompleteTodoToolTest {
    private val todos = FakeTodoLocalDataSource()
    private val tool = CompleteTodoTool(todos)

    @Test
    fun `marks the todo done and says so`() = runTest {
        val id = todos.addTodo("Call mom", LocalDate.of(2026, 3, 20)).let { (it as Result.Success).data.id }

        val result = tool.execute(CompleteTodoTool.Args(id))

        assertThat(todos.todos.single().isDone).isEqualTo(true)
        assertThat(result).isEqualTo("Marked \"Call mom\" as done.")
    }

    @Test
    fun `a todo that is already done is left as it is`() = runTest {
        val id = todos.addTodo("Call mom", LocalDate.of(2026, 3, 20)).let { (it as Result.Success).data.id }
        tool.execute(CompleteTodoTool.Args(id))

        val result = tool.execute(CompleteTodoTool.Args(id))

        assertThat(result).isEqualTo("\"Call mom\" was already done.")
    }

    @Test
    fun `an unknown id changes nothing and asks for a search`() = runTest {
        val result = tool.execute(CompleteTodoTool.Args(99))

        assertThat(todos.todos).isEqualTo(emptyList())
        assertThat(result).contains("No todo #99")
    }

    @Test
    fun `a read failure says the todo is still open`() = runTest {
        todos.shouldFail = true

        val result = tool.execute(CompleteTodoTool.Args(1))

        assertThat(result).contains("still open")
    }
}
