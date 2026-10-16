package com.mat.todoai.core.domain

enum class TodoError : Error {
    EMPTY_TITLE,
    TITLE_TOO_LONG,
}

const val MAX_TITLE_LENGTH = 200

fun validateTitle(title: String): EmptyResult<TodoError> = when {
    title.isBlank() -> Result.Error(TodoError.EMPTY_TITLE)
    title.trim().length > MAX_TITLE_LENGTH -> Result.Error(TodoError.TITLE_TOO_LONG)
    else -> Result.Success(Unit)
}
