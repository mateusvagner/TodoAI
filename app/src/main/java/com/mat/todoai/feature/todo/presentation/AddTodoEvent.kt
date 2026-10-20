package com.mat.todoai.feature.todo.presentation

import com.mat.todoai.core.presentation.UiText

sealed interface AddTodoEvent {
    data class ShowSnackbar(val message: UiText) : AddTodoEvent
}
