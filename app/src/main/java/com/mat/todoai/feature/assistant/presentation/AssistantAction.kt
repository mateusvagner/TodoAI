package com.mat.todoai.feature.assistant.presentation

sealed interface AssistantAction {
    data class OnInputChange(val input: String) : AssistantAction
    data object OnSendClick : AssistantAction

    /** Cancels a reply that is in flight and empties the transcript. A testing aid for now. */
    data object OnClearClick : AssistantAction
}
