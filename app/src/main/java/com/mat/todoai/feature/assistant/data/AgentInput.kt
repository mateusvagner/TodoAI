package com.mat.todoai.feature.assistant.data

import com.mat.todoai.feature.assistant.domain.ChatTurn

private const val MAX_HISTORY_TURNS = 20

/**
 * Flattens the conversation into the input for a fresh agent run: the earlier turns as text, then the
 * user's new message. Tool results from earlier turns are not replayed.
 */
internal fun List<ChatTurn>.toAgentInput(): String {
    require(lastOrNull()?.role == ChatTurn.Role.User) { "The conversation must end with the user's turn" }
    val current = last().text
    val earlier = dropLast(1).takeLast(MAX_HISTORY_TURNS)
    if (earlier.isEmpty()) return current
    return buildString {
        appendLine("Earlier in this conversation:")
        earlier.forEach { turn ->
            appendLine("${if (turn.role == ChatTurn.Role.User) "User" else "Assistant"}: ${turn.text}")
        }
        appendLine()
        append("The user's new message: ")
        append(current)
    }
}
