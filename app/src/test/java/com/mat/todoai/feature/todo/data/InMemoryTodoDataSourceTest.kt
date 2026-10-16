package com.mat.todoai.feature.todo.data

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import com.mat.todoai.core.domain.Result
import com.mat.todoai.core.domain.Todo
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.LocalDate

class InMemoryTodoDataSourceTest {

    private val store = InMemoryTodoDataSource()

    private fun List<Todo>.titles() = map { it.title }

    @Test
    fun `ids increase and the title is trimmed`() = runTest {
        val first = store.addTodo("  Buy milk  ", LocalDate.of(2026, 10, 17))
        val second = store.addTodo("Call mom", LocalDate.of(2026, 10, 18))

        assertThat((first as Result.Success).data.id).isEqualTo(1L)
        assertThat((first).data.title).isEqualTo("Buy milk")
        assertThat((second as Result.Success).data.id).isEqualTo(2L)
    }

    @Test
    fun `observeTodos emits again after every change`() = runTest {
        store.observeTodos().test {
            assertThat((awaitItem() as Result.Success).data).isEmpty()

            store.addTodo("Pay rent", LocalDate.of(2026, 10, 1))

            assertThat((awaitItem() as Result.Success).data.titles()).containsExactly("Pay rent")
        }
    }

    @Test
    fun `lists are sorted by due date, then id`() = runTest {
        store.addTodo("Late", LocalDate.of(2026, 11, 1))
        store.addTodo("Early", LocalDate.of(2026, 10, 1))
        store.addTodo("Early too", LocalDate.of(2026, 10, 1))

        val all = (store.getTodos() as Result.Success).data

        assertThat(all.titles()).containsExactly("Early", "Early too", "Late")
    }

    @Test
    fun `search matches the title ignoring case`() = runTest {
        store.addTodo("Call the Dentist", LocalDate.of(2026, 10, 20))
        store.addTodo("Pay rent", LocalDate.of(2026, 10, 1))

        val found = (store.searchTodos("dentist", null, null) as Result.Success).data

        assertThat(found.titles()).containsExactly("Call the Dentist")
    }

    @Test
    fun `search includes both date bounds`() = runTest {
        store.addTodo("Before", LocalDate.of(2026, 10, 15))
        store.addTodo("From", LocalDate.of(2026, 10, 16))
        store.addTodo("To", LocalDate.of(2026, 10, 22))
        store.addTodo("After", LocalDate.of(2026, 10, 23))

        val found = (store.searchTodos(null, LocalDate.of(2026, 10, 16), LocalDate.of(2026, 10, 22)) as Result.Success).data

        assertThat(found.titles()).containsExactly("From", "To")
    }

    @Test
    fun `a blank query is ignored`() = runTest {
        store.addTodo("Pay rent", LocalDate.of(2026, 10, 1))
        store.addTodo("Gym", LocalDate.of(2026, 10, 2))

        val found = (store.searchTodos("   ", null, null) as Result.Success).data

        assertThat(found.titles()).containsExactly("Pay rent", "Gym")
    }

    @Test
    fun `setDone marks a todo done and shows it in the list`() = runTest {
        store.addTodo("Pay rent", LocalDate.of(2026, 10, 1))

        store.setDone(1L, true)

        val todo = (store.getTodos() as Result.Success).data.single()
        assertThat(todo.isDone).isEqualTo(true)
    }

    @Test
    fun `the store never fails`() = runTest {
        assertThat(store.getTodos()).isInstanceOf(Result.Success::class)
    }
}
