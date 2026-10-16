package com.mat.todoai.feature.assistant.presentation

import com.mat.todoai.R
import com.mat.todoai.core.presentation.UiText
import com.mat.todoai.feature.assistant.domain.MAX_MESSAGE_LENGTH
import com.mat.todoai.feature.assistant.domain.MessageError

fun MessageError.toUiText(): UiText = when (this) {
    MessageError.EMPTY -> UiText.StringResource(R.string.error_message_empty)
    MessageError.TOO_LONG -> UiText.StringResource(R.string.error_message_too_long, listOf(MAX_MESSAGE_LENGTH))
}
