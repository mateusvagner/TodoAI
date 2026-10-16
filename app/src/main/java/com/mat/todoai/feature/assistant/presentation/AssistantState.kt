package com.mat.todoai.feature.assistant.presentation

import androidx.compose.runtime.Stable
import com.mat.todoai.core.presentation.UiText

@Stable  // messages is a List, which the Compose compiler treats as unstable
data class AssistantState(
    val messages: List<ChatMessageUi> = emptyList(),
    val input: String = "",
    val inputError: UiText? = null,
    val isThinking: Boolean = false,
) {
    val canSend: Boolean get() = input.isNotBlank() && !isThinking
}
