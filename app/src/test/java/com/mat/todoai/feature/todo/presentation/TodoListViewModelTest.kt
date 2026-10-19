package com.mat.todoai.feature.todo.presentation

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import com.mat.todoai.MainDispatcherRule
import com.mat.todoai.core.domain.DataError
import com.mat.todoai.core.domain.Result
import com.mat.todoai.core.presentation.toUiText
import com.mat.todoai.feature.todo.FakeTodoLocalDataSource
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class TodoListViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 10, 19)
    private val clock = Clock.fixed(Instant.parse("2026-10-19T12:00:00Z"), ZoneOffset.UTC)
    private val todos = FakeTodoLocalDataSource()
    private val viewModel = TodoListViewModel(todos, clock)

    private suspend fun addTodo(title: String, dueDate: LocalDate = today): Long =
        (todos.addTodo(title, dueDate) as Result.Success).data.id

    // The state is shared while subscribed, so every test collects it through Turbine.
    private suspend fun ReceiveTurbine<TodoListState>.awaitLoaded(): TodoListState {
        var state = awaitItem()
        while (state.isLoading) state = awaitItem()
        return state
    }

    @Test
    fun `todos are listed soonest first, and an open todo before today is overdue`() = runTest {
        addTodo("Pay rent", LocalDate.of(2026, 10, 25))
        addTodo("Buy milk", LocalDate.of(2026, 10, 18))
        addTodo("Call mom", today)

        viewModel.state.test {
            val state = awaitLoaded()

            assertThat(state.todos.map { it.title }).containsExactly("Buy milk", "Call mom", "Pay rent")
            assertThat(state.todos.map { it.isOverdue }).containsExactly(true, false, false)
            assertThat(state.openCount).isEqualTo(3)
        }
    }

    @Test
    fun `a done todo is never overdue`() = runTest {
        val id = addTodo("Pay rent", LocalDate.of(2026, 10, 1))
        todos.setDone(id, true)

        viewModel.state.test {
            assertThat(awaitLoaded().todos.single().isOverdue).isFalse()
        }
    }

    @Test
    fun `toggling a todo marks it done in the list`() = runTest {
        val id = addTodo("Buy milk")

        viewModel.state.test {
            awaitLoaded()
            viewModel.onAction(TodoListAction.OnToggleDone(id, isDone = true))

            assertThat(awaitItem().todos.single().isDone).isTrue()
        }
    }

    @Test
    fun `deleting a todo removes it from the list`() = runTest {
        val id = addTodo("Buy milk")

        viewModel.state.test {
            awaitLoaded()
            viewModel.onAction(TodoListAction.OnDeleteClick(id))

            assertThat(awaitItem().todos).isEmpty()
        }
    }

    @Test
    fun `a failed delete sends a snackbar and keeps the todo`() = runTest {
        val id = addTodo("Buy milk")
        todos.shouldFail = true

        viewModel.events.test {
            viewModel.onAction(TodoListAction.OnDeleteClick(id))

            assertThat(awaitItem()).isEqualTo(TodoListEvent.ShowSnackbar(DataError.Local.UNKNOWN.toUiText()))
        }
        assertThat(todos.todos.map { it.id }).containsExactly(id)
    }
}
