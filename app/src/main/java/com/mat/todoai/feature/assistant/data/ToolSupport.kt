package com.mat.todoai.feature.assistant.data

import com.mat.todoai.core.domain.MAX_TITLE_LENGTH
import com.mat.todoai.core.domain.DataError
import com.mat.todoai.core.domain.Result
import com.mat.todoai.core.domain.Todo
import com.mat.todoai.core.domain.TodoError
import com.mat.todoai.core.domain.TodoLocalDataSource
import com.mat.todoai.core.domain.map
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** Parses a yyyy-MM-dd date from the model. Returns null for blank text and for impossible dates like 31 February. */
internal fun parseIsoDate(text: String?): LocalDate? =
    try {
        text?.trim()?.let { LocalDate.parse(it) }
    } catch (_: DateTimeParseException) {
        null
    }

internal fun TodoError.reason(): String = when (this) {
    TodoError.EMPTY_TITLE -> "the title is empty"
    TodoError.TITLE_TOO_LONG -> "the title is longer than $MAX_TITLE_LENGTH characters"
}

/** The todo with [id], or null when there is none. Reads the whole list: the store has no lookup by id, and the list is small. */
internal suspend fun findTodo(todos: TodoLocalDataSource, id: Long): Result<Todo?, DataError.Local> =
    todos.getTodos().map { list -> list.firstOrNull { it.id == id } }
