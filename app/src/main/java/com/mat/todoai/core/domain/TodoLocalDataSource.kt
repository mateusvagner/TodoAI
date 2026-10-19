package com.mat.todoai.core.domain

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface TodoLocalDataSource {
    /** Every todo, soonest due date first. Emits again whenever the table changes. */
    fun observeTodos(): Flow<Result<List<Todo>, DataError.Local>>

    suspend fun getTodos(): Result<List<Todo>, DataError.Local>

    suspend fun addTodo(title: String, dueDate: LocalDate): Result<Todo, DataError.Local>

    /**
     * Todos whose title contains [query] (ignored when null or blank) and whose due date is within
     * [from]..[to] inclusive (each bound ignored when null). Soonest first.
     */
    suspend fun searchTodos(query: String?, from: LocalDate?, to: LocalDate?): Result<List<Todo>, DataError.Local>

    suspend fun setDone(id: Long, isDone: Boolean): EmptyResult<DataError.Local>

    /** Removes the todo with [id]. Nothing happens if it does not exist. */
    suspend fun deleteTodo(id: Long): EmptyResult<DataError.Local>
}
