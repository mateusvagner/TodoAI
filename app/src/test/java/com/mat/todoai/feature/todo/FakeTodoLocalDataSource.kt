package com.mat.todoai.feature.todo

import com.mat.todoai.core.domain.DataError
import com.mat.todoai.core.domain.EmptyResult
import com.mat.todoai.core.domain.Result
import com.mat.todoai.core.domain.Todo
import com.mat.todoai.core.domain.TodoLocalDataSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/** In-memory fake for ViewModel and tool tests. Same filters and ordering as RoomTodoDataSource (see RoomTodoDataSourceTest). */
class FakeTodoLocalDataSource : TodoLocalDataSource {
    val todos = mutableListOf<Todo>()
    var shouldFail = false

    private val changes = MutableStateFlow(0)  // re-emits observeTodos() after every change
    private var nextId = 1L

    override fun observeTodos(): Flow<Result<List<Todo>, DataError.Local>> =
        changes.map { snapshot() }

    override suspend fun getTodos(): Result<List<Todo>, DataError.Local> = snapshot()

    override suspend fun addTodo(title: String, dueDate: LocalDate): Result<Todo, DataError.Local> {
        if (shouldFail) return Result.Error(DataError.Local.UNKNOWN)
        val todo = Todo(nextId++, title.trim(), dueDate)
        todos += todo
        changes.value++
        return Result.Success(todo)
    }

    override suspend fun searchTodos(
        query: String?,
        from: LocalDate?,
        to: LocalDate?,
    ): Result<List<Todo>, DataError.Local> {
        if (shouldFail) return Result.Error(DataError.Local.UNKNOWN)
        val text = query?.trim()?.takeIf { it.isNotEmpty() }
        return Result.Success(
            todos.filter { todo ->
                (text == null || todo.title.contains(text, ignoreCase = true)) &&
                    (from == null || !todo.dueDate.isBefore(from)) &&
                    (to == null || !todo.dueDate.isAfter(to))
            }.sortedWith(compareBy({ it.dueDate }, { it.id })),
        )
    }

    override suspend fun setDone(id: Long, isDone: Boolean): EmptyResult<DataError.Local> {
        if (shouldFail) return Result.Error(DataError.Local.UNKNOWN)
        val index = todos.indexOfFirst { it.id == id }
        if (index >= 0) {
            todos[index] = todos[index].copy(isDone = isDone)
            changes.value++
        }
        return Result.Success(Unit)
    }

    override suspend fun deleteTodo(id: Long): EmptyResult<DataError.Local> {
        if (shouldFail) return Result.Error(DataError.Local.UNKNOWN)
        if (todos.removeAll { it.id == id }) changes.value++
        return Result.Success(Unit)
    }

    private fun snapshot(): Result<List<Todo>, DataError.Local> =
        if (shouldFail) {
            Result.Error(DataError.Local.UNKNOWN)
        } else {
            Result.Success(todos.sortedWith(compareBy({ it.dueDate }, { it.id })))
        }
}
