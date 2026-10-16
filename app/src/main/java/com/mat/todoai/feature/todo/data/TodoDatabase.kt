package com.mat.todoai.feature.todo.data

import androidx.room3.Database
import androidx.room3.RoomDatabase

// Version 1 is the first schema. When it changes: bump the version and add a migration. Never destroy the user's todos.
@Database(entities = [TodoEntity::class], version = 1, exportSchema = false)
internal abstract class TodoDatabase : RoomDatabase() {
    abstract fun todoDao(): TodoDao
}
