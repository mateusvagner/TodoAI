package com.mat.todoai.di

import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.Configuration
import org.koin.core.annotation.Module

// Phase 2: InMemoryTodoDataSource is the only todo store. Room (RoomTodoDataSource) replaces it later.
@Module
@Configuration
@ComponentScan("com.mat.todoai.feature.todo")
class TodoModule
