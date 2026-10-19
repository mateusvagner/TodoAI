package com.mat.todoai.feature.todo.data

import com.mat.todoai.core.domain.DataError
import com.mat.todoai.core.domain.EmptyResult
import com.mat.todoai.core.domain.Result
import com.mat.todoai.core.domain.Todo
import com.mat.todoai.core.domain.TodoLocalDataSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.koin.core.annotation.Singleton
import java.time.LocalDate
import kotlin.coroutines.cancellation.CancellationException

/** The todo store: Room, on the device's SQLite. The only implementation of TodoLocalDataSource. */
@Singleton
internal class RoomTodoDataSource(
    private val dao: TodoDao,
) : TodoLocalDataSource {

    override fun observeTodos(): Flow<Result<List<Todo>, DataError.Local>> =
        dao.observeAll()
            .map<List<TodoEntity>, Result<List<Todo>, DataError.Local>> { Result.Success(it.map(TodoEntity::toTodo)) }
            // catch does not intercept cancellation, so a cancelled collector is not reported as a failure.
            .catch { emit(Result.Error(DataError.Local.UNKNOWN)) }

    override suspend fun getTodos(): Result<List<Todo>, DataError.Local> =
        localCall { dao.getAll().map(TodoEntity::toTodo) }

    override suspend fun addTodo(title: String, dueDate: LocalDate): Result<Todo, DataError.Local> =
        localCall {
            val entity = newTodoEntity(title.trim(), dueDate)
            entity.toTodo().copy(id = dao.insert(entity))
        }

    override suspend fun searchTodos(
        query: String?,
        from: LocalDate?,
        to: LocalDate?,
    ): Result<List<Todo>, DataError.Local> =
        localCall {
            val text = query?.trim()?.takeIf { it.isNotEmpty() }
            dao.search(text, from?.toEpochDay(), to?.toEpochDay()).map(TodoEntity::toTodo)
        }

    override suspend fun setDone(id: Long, isDone: Boolean): EmptyResult<DataError.Local> =
        localCall { dao.setDone(id, isDone) }

    override suspend fun deleteTodo(id: Long): EmptyResult<DataError.Local> =
        localCall { dao.delete(id) }
}

/**
 * Runs a Room call and turns a failure into a typed error. Inline, so the block can call suspend DAO functions.
 * Room's suspend functions are main-safe: no dispatcher switch here.
 */
private inline fun <T> localCall(block: () -> T): Result<T, DataError.Local> =
    try {
        Result.Success(block())
    } catch (e: Exception) {
        if (e is CancellationException) throw e      // never swallow cancellation
        Result.Error(DataError.Local.UNKNOWN)        // DISK_FULL can be mapped once a disk-full failure is seen on a device
    }
