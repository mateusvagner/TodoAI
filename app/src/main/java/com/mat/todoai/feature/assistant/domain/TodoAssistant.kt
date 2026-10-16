package com.mat.todoai.feature.assistant.domain

import com.mat.todoai.core.domain.DataError
import com.mat.todoai.core.domain.Result

interface TodoAssistant {
    /**
     * Answers the last user turn in [conversation], using what the earlier turns said.
     * Returns the assistant's reply text.
     */
    suspend fun reply(conversation: List<ChatTurn>): Result<String, DataError>
}
