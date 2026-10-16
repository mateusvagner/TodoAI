package com.mat.todoai.feature.todo.data

import com.mat.todoai.core.domain.Todo
import java.time.LocalDate

internal fun TodoEntity.toTodo(): Todo = Todo(
    id = id,
    title = title,
    dueDate = LocalDate.ofEpochDay(dueEpochDay),
    isDone = isDone,
)

internal fun newTodoEntity(title: String, dueDate: LocalDate): TodoEntity =
    TodoEntity(title = title, dueEpochDay = dueDate.toEpochDay())
