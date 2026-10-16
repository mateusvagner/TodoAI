package com.mat.todoai.di

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.mat.todoai.feature.todo.data.TodoDao
import com.mat.todoai.feature.todo.data.TodoDatabase
import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.Configuration
import org.koin.core.annotation.Module
import org.koin.core.annotation.Singleton

/** Room: the database and its DAO. RoomTodoDataSource is found by the scan and bound to TodoLocalDataSource. */
@Module
@Configuration
@ComponentScan("com.mat.todoai.feature.todo")
class TodoModule {

    // Internal: the Room types are internal to feature.todo.data.
    @Singleton
    internal fun todoDatabase(context: Context): TodoDatabase =
        Room.databaseBuilder<TodoDatabase>(context, "todoai.db")
            .setDriver(AndroidSQLiteDriver())
            .build()

    @Singleton
    internal fun todoDao(database: TodoDatabase): TodoDao = database.todoDao()
}
