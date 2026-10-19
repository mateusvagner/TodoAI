package com.mat.todoai.feature.todo.presentation

sealed interface TodoListAction {
    data class OnToggleDone(val id: Long, val isDone: Boolean) : TodoListAction
    data class OnDeleteClick(val id: Long) : TodoListAction
}
