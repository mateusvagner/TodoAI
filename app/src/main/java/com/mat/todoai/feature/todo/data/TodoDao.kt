package com.mat.todoai.feature.todo.data

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
internal interface TodoDao {

    @Query("SELECT * FROM todos ORDER BY dueEpochDay, id")
    fun observeAll(): Flow<List<TodoEntity>>

    @Query("SELECT * FROM todos ORDER BY dueEpochDay, id")
    suspend fun getAll(): List<TodoEntity>

    @Insert
    suspend fun insert(todo: TodoEntity): Long

    // A null parameter switches its filter off. LIKE is case-insensitive for ASCII letters only.
    @Query(
        """
        SELECT * FROM todos
        WHERE (:query IS NULL OR title LIKE '%' || :query || '%')
          AND (:fromEpochDay IS NULL OR dueEpochDay >= :fromEpochDay)
          AND (:toEpochDay IS NULL OR dueEpochDay <= :toEpochDay)
        ORDER BY dueEpochDay, id
        """,
    )
    suspend fun search(query: String?, fromEpochDay: Long?, toEpochDay: Long?): List<TodoEntity>

    @Query("UPDATE todos SET isDone = :isDone WHERE id = :id")
    suspend fun setDone(id: Long, isDone: Boolean)

    @Query("DELETE FROM todos WHERE id = :id")
    suspend fun delete(id: Long)
}
