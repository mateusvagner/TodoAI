package com.mat.todoai.feature.assistant.data

import com.mat.todoai.core.domain.MAX_TITLE_LENGTH
import com.mat.todoai.core.domain.TodoError
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** Parses a yyyy-MM-dd date from the model. Returns null for blank text and for impossible dates like 31 February. */
internal fun parseIsoDate(text: String?): LocalDate? =
    try {
        text?.trim()?.let { LocalDate.parse(it) }
    } catch (_: DateTimeParseException) {
        null
    }

internal fun TodoError.reason(): String = when (this) {
    TodoError.EMPTY_TITLE -> "the title is empty"
    TodoError.TITLE_TOO_LONG -> "the title is longer than $MAX_TITLE_LENGTH characters"
}
