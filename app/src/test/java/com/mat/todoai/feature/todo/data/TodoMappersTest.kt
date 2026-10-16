package com.mat.todoai.feature.todo.data

import assertk.assertThat
import assertk.assertions.isEqualTo
import org.junit.Test
import java.time.LocalDate

class TodoMappersTest {

    @Test
    fun `a new entity stores the due date as an epoch day`() {
        val entity = newTodoEntity("Call the dentist", LocalDate.of(1970, 1, 2))

        assertThat(entity.dueEpochDay).isEqualTo(1L)
        assertThat(entity.id).isEqualTo(0L)
        assertThat(entity.isDone).isEqualTo(false)
    }

    @Test
    fun `an entity maps back to the same todo`() {
        val entity = TodoEntity(id = 7, title = "Pay rent", dueEpochDay = LocalDate.of(2026, 10, 31).toEpochDay(), isDone = true)

        val todo = entity.toTodo()

        assertThat(todo.id).isEqualTo(7L)
        assertThat(todo.title).isEqualTo("Pay rent")
        assertThat(todo.dueDate).isEqualTo(LocalDate.of(2026, 10, 31))
        assertThat(todo.isDone).isEqualTo(true)
    }

    @Test
    fun `the epoch day survives leap days and dates before 1970`() {
        for (date in listOf(LocalDate.of(2028, 2, 29), LocalDate.of(1960, 2, 29), LocalDate.of(1, 1, 1))) {
            assertThat(newTodoEntity("x", date).toTodo().dueDate).isEqualTo(date)
        }
    }
}
