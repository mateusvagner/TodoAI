package com.mat.todoai.feature.todo.data

import com.mat.todoai.core.domain.DataError
import com.mat.todoai.core.domain.EmptyResult
import com.mat.todoai.core.domain.Result
import com.mat.todoai.core.domain.Todo
import com.mat.todoai.core.domain.TodoLocalDataSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import org.koin.core.annotation.Singleton
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicLong

/**
 * TEMPORARY. An in-memory todo store, so the assistant's tools can run before Room exists. Everything
 * is lost when the process stops. It is replaced by RoomTodoDataSource (see android-data-layer): nothing
 * outside this class should depend on it, only on TodoLocalDataSource. Behaves like the Room version will:
 * ids increase, observeTodos re-emits on every change, and searches sort by due date, then id.
 */
@Singleton
class InMemoryTodoDataSource : TodoLocalDataSource {

    private val todos = MutableStateFlow<List<Todo>>(emptyList())
    private val nextId = AtomicLong(1)

    override fun observeTodos(): Flow<Result<List<Todo>, DataError.Local>> =
        todos.map { Result.Success(it.sorted()) }

    override suspend fun getTodos(): Result<List<Todo>, DataError.Local> =
        Result.Success(todos.value.sorted())

    override suspend fun addTodo(title: String, dueDate: LocalDate): Result<Todo, DataError.Local> {
        val todo = Todo(id = nextId.getAndIncrement(), title = title.trim(), dueDate = dueDate)
        todos.update { it + todo }
        return Result.Success(todo)
    }

    override suspend fun searchTodos(
        query: String?,
        from: LocalDate?,
        to: LocalDate?,
    ): Result<List<Todo>, DataError.Local> {
        val text = query?.trim()?.takeIf { it.isNotEmpty() }
        val found = todos.value.filter { todo ->
            (text == null || todo.title.contains(text, ignoreCase = true)) &&
                (from == null || !todo.dueDate.isBefore(from)) &&
                (to == null || !todo.dueDate.isAfter(to))
        }
        return Result.Success(found.sorted())
    }

    override suspend fun setDone(id: Long, isDone: Boolean): EmptyResult<DataError.Local> {
        todos.update { list -> list.map { if (it.id == id) it.copy(isDone = isDone) else it } }
        return Result.Success(Unit)
    }

    private fun List<Todo>.sorted(): List<Todo> = sortedWith(compareBy({ it.dueDate }, { it.id }))
}
