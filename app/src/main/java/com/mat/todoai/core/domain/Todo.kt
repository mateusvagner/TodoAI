package com.mat.todoai.core.domain

import java.time.LocalDate

data class Todo(
    val id: Long,
    val title: String,
    /** The day the task should be done. A date, not a moment: no time of day, no time zone. */
    val dueDate: LocalDate,
    val isDone: Boolean = false,
)
