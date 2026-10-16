package com.mat.todoai.feature.assistant.domain

import com.mat.todoai.core.domain.EmptyResult
import com.mat.todoai.core.domain.Error
import com.mat.todoai.core.domain.Result

enum class MessageError : Error { EMPTY, TOO_LONG }

const val MAX_MESSAGE_LENGTH = 1000

fun validateMessage(message: String): EmptyResult<MessageError> = when {
    message.isBlank() -> Result.Error(MessageError.EMPTY)
    message.length > MAX_MESSAGE_LENGTH -> Result.Error(MessageError.TOO_LONG)
    else -> Result.Success(Unit)
}
