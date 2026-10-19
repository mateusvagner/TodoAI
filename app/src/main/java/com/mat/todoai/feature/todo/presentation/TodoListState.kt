package com.mat.todoai.feature.todo.presentation

import androidx.compose.runtime.Stable
import com.mat.todoai.core.presentation.UiText

// TodoUi is a data class, but List is unstable to the Compose compiler
@Stable
data class TodoListState(
    val todos: List<TodoUi> = emptyList(),
    val isLoading: Boolean = true,
    val error: UiText? = null,
) {
    val doneCount: Int get() = todos.count { it.isDone }
    val openCount: Int get() = todos.size - doneCount
}
