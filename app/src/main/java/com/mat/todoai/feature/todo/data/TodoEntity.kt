package com.mat.todoai.feature.todo.data

import androidx.room3.Entity
import androidx.room3.PrimaryKey

/** The Room row for a todo. Stays in `data`: the rest of the app only sees `Todo`. */
@Entity(tableName = "todos")
internal data class TodoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    /** The due date as LocalDate.toEpochDay(), so SQL can sort and compare it without a TypeConverter. */
    val dueEpochDay: Long,
    val isDone: Boolean = false,
)
