package com.mat.todoai.feature.assistant

import com.mat.todoai.core.domain.DataError
import com.mat.todoai.core.domain.Result
import com.mat.todoai.feature.assistant.domain.ChatTurn
import com.mat.todoai.feature.assistant.domain.TodoAssistant
import kotlinx.coroutines.CompletableDeferred
import kotlin.coroutines.cancellation.CancellationException

class FakeTodoAssistant(
    private val result: Result<String, DataError> = Result.Success("Done"),
) : TodoAssistant {
    val conversations = mutableListOf<List<ChatTurn>>()

    /** When set, reply() suspends until this completes. Lets a test observe isThinking, or cancel. */
    var gate: CompletableDeferred<Unit>? = null

    /** How many replies were cancelled while waiting on the gate. */
    var cancelledCount = 0
        private set

    override suspend fun reply(conversation: List<ChatTurn>): Result<String, DataError> {
        conversations += conversation
        try {
            gate?.await()
        } catch (e: CancellationException) {
            cancelledCount++
            throw e
        }
        return result
    }
}
