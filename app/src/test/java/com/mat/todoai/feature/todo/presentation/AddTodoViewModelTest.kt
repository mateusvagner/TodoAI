package com.mat.todoai.feature.todo.presentation

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import com.mat.todoai.MainDispatcherRule
import com.mat.todoai.R
import com.mat.todoai.core.domain.DataError
import com.mat.todoai.core.domain.Todo
import com.mat.todoai.core.domain.TodoError
import com.mat.todoai.core.presentation.UiText
import com.mat.todoai.core.presentation.toUiText
import com.mat.todoai.feature.todo.FakeTodoLocalDataSource
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class AddTodoViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 10, 20)
    private val clock = Clock.fixed(Instant.parse("2026-10-20T12:00:00Z"), ZoneOffset.UTC)
    private val todos = FakeTodoLocalDataSource()
    private val savedState = SavedStateHandle()
    private val viewModel = AddTodoViewModel(savedState, todos, clock)

    // The date picker hands back UTC midnight of the picked day.
    private fun pickerMillis(date: LocalDate): Long =
        date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    @Test
    fun `the due date starts as today`() {
        assertThat(viewModel.state.value.dueDate).isEqualTo(today)
    }

    @Test
    fun `a blank title shows an error and saves nothing`() = runTest {
        viewModel.onAction(AddTodoAction.OnTitleChange("   "))
        viewModel.onAction(AddTodoAction.OnSaveClick)

        assertThat(viewModel.state.value.titleError).isEqualTo(TodoError.EMPTY_TITLE.toUiText())
        assertThat(todos.todos).isEmpty()
    }

    @Test
    fun `saving trims the title, clears the title and resets the date to today`() = runTest {
        val due = LocalDate.of(2026, 10, 25)

        viewModel.events.test {
            viewModel.onAction(AddTodoAction.OnDateSelected(pickerMillis(due)))
            viewModel.onAction(AddTodoAction.OnTitleChange("  Buy milk  "))
            viewModel.onAction(AddTodoAction.OnSaveClick)

            assertThat(awaitItem()).isEqualTo(AddTodoEvent.ShowSnackbar(UiText.StringResource(R.string.todo_added)))
        }
        assertThat(todos.todos.single()).isEqualTo(Todo(1, "Buy milk", due))
        assertThat(viewModel.state.value.title).isEqualTo("")
        assertThat(viewModel.state.value.dueDate).isEqualTo(today)
        assertThat(viewModel.state.value.isSaving).isFalse()
    }

    @Test
    fun `a failed save keeps the title and sends the error`() = runTest {
        todos.shouldFail = true

        viewModel.events.test {
            viewModel.onAction(AddTodoAction.OnTitleChange("Buy milk"))
            viewModel.onAction(AddTodoAction.OnSaveClick)

            assertThat(awaitItem()).isEqualTo(AddTodoEvent.ShowSnackbar(DataError.Local.UNKNOWN.toUiText()))
        }
        assertThat(viewModel.state.value.title).isEqualTo("Buy milk")
        assertThat(viewModel.state.value.isSaving).isFalse()
    }

    @Test
    fun `the title and the picked date survive a process death`() {
        val due = LocalDate.of(2026, 10, 25)
        viewModel.onAction(AddTodoAction.OnDateSelected(pickerMillis(due)))
        viewModel.onAction(AddTodoAction.OnTitleChange("Buy milk"))

        // A new ViewModel on the same SavedStateHandle is what Koin builds after the process is restored.
        val restored = AddTodoViewModel(savedState, todos, clock)

        assertThat(restored.state.value.title).isEqualTo("Buy milk")
        assertThat(restored.state.value.dueDate).isEqualTo(due)
    }
}
