package com.mat.todoai.feature.todo.presentation

import com.mat.todoai.core.domain.Todo
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** One todo as the list shows it: the date is already formatted, and "overdue" is decided here, not in the composable. */
data class TodoUi(
    val id: Long,
    val title: String,
    val formattedDueDate: String,
    val isOverdue: Boolean,
    val isDone: Boolean,
)

internal val dueDateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

fun Todo.toUi(today: LocalDate): TodoUi = TodoUi(
    id = id,
    title = title,
    formattedDueDate = dueDate.format(dueDateFormat),
    isOverdue = !isDone && dueDate.isBefore(today),
    isDone = isDone,
)
