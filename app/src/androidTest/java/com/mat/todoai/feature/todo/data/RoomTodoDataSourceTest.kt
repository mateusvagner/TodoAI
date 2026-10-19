package com.mat.todoai.feature.todo.data

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import com.mat.todoai.core.domain.Result
import com.mat.todoai.core.domain.Todo
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Runs the real Room database and DAO SQL, on a device, in an in-memory database. */
@RunWith(AndroidJUnit4::class)
class RoomTodoDataSourceTest {

    private lateinit var database: TodoDatabase
    private lateinit var store: RoomTodoDataSource

    @Before
    fun createDatabase() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = inMemoryDatabase(context)
        store = RoomTodoDataSource(database.todoDao())
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    private fun List<Todo>.titles() = map { it.title }

    @Test
    fun ids_increase_and_the_title_is_trimmed() = runTest {
        val first = store.addTodo("  Buy milk  ", LocalDate.of(2026, 10, 17))
        val second = store.addTodo("Call mom", LocalDate.of(2026, 10, 18))

        assertThat((first as Result.Success).data.id).isEqualTo(1L)
        assertThat(first.data.title).isEqualTo("Buy milk")
        assertThat((second as Result.Success).data.id).isEqualTo(2L)
    }

    @Test
    fun observeTodos_emits_again_after_every_change() = runTest {
        store.observeTodos().test {
            assertThat((awaitItem() as Result.Success).data).isEmpty()

            store.addTodo("Pay rent", LocalDate.of(2026, 10, 1))

            assertThat((awaitItem() as Result.Success).data.titles()).containsExactly("Pay rent")
        }
    }

    @Test
    fun lists_are_sorted_by_due_date_then_id() = runTest {
        store.addTodo("Late", LocalDate.of(2026, 11, 1))
        store.addTodo("Early", LocalDate.of(2026, 10, 1))
        store.addTodo("Early too", LocalDate.of(2026, 10, 1))

        val all = (store.getTodos() as Result.Success).data

        assertThat(all.titles()).containsExactly("Early", "Early too", "Late")
    }

    @Test
    fun a_due_date_before_1970_is_stored_and_read_back() = runTest {
        store.addTodo("Old", LocalDate.of(1960, 2, 29))

        val todo = (store.getTodos() as Result.Success).data.single()

        assertThat(todo.dueDate).isEqualTo(LocalDate.of(1960, 2, 29))
    }

    @Test
    fun search_matches_the_title_ignoring_ascii_case() = runTest {
        store.addTodo("Call the Dentist", LocalDate.of(2026, 10, 20))
        store.addTodo("Pay rent", LocalDate.of(2026, 10, 1))

        val found = (store.searchTodos("dentist", null, null) as Result.Success).data

        assertThat(found.titles()).containsExactly("Call the Dentist")
    }

    @Test
    fun search_includes_both_date_bounds() = runTest {
        store.addTodo("Before", LocalDate.of(2026, 10, 15))
        store.addTodo("From", LocalDate.of(2026, 10, 16))
        store.addTodo("To", LocalDate.of(2026, 10, 22))
        store.addTodo("After", LocalDate.of(2026, 10, 23))

        val found = (store.searchTodos(null, LocalDate.of(2026, 10, 16), LocalDate.of(2026, 10, 22)) as Result.Success).data

        assertThat(found.titles()).containsExactly("From", "To")
    }

    @Test
    fun a_blank_query_is_ignored() = runTest {
        store.addTodo("Pay rent", LocalDate.of(2026, 10, 1))
        store.addTodo("Gym", LocalDate.of(2026, 10, 2))

        val found = (store.searchTodos("   ", null, null) as Result.Success).data

        assertThat(found.titles()).containsExactly("Pay rent", "Gym")
    }

    @Test
    fun setDone_marks_the_todo_done_and_it_shows_in_the_list() = runTest {
        store.addTodo("Pay rent", LocalDate.of(2026, 10, 1))

        val result = store.setDone(1L, true)

        assertThat(result).isInstanceOf(Result.Success::class)
        val todo = (store.getTodos() as Result.Success).data.single()
        assertThat(todo.isDone).isEqualTo(true)
    }

    @Test
    fun deleteTodo_removes_only_that_todo() = runTest {
        store.addTodo("Pay rent", LocalDate.of(2026, 10, 1))
        store.addTodo("Buy milk", LocalDate.of(2026, 10, 2))

        store.deleteTodo(1L)

        val todos = (store.getTodos() as Result.Success).data
        assertThat(todos.titles()).containsExactly("Buy milk")
    }

    private fun inMemoryDatabase(context: Context): TodoDatabase =
        Room.inMemoryDatabaseBuilder<TodoDatabase>(context)
            .setDriver(AndroidSQLiteDriver())
            .build()
}
