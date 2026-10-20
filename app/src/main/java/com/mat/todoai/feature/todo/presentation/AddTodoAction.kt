package com.mat.todoai.feature.todo.presentation

sealed interface AddTodoAction {
    data class OnTitleChange(val title: String) : AddTodoAction

    /** The date picker's result: UTC midnight of the picked day, in milliseconds. */
    data class OnDateSelected(val epochMillisUtc: Long) : AddTodoAction

    data object OnSaveClick : AddTodoAction
}
