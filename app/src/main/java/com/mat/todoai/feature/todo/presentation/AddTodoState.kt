package com.mat.todoai.feature.todo.presentation

import com.mat.todoai.core.presentation.UiText
import java.time.LocalDate

data class AddTodoState(
    val title: String = "",
    val titleError: UiText? = null,
    val dueDate: LocalDate,
    val isSaving: Boolean = false,
) {
    val dueDateText: String get() = dueDate.format(dueDateFormat)
}
