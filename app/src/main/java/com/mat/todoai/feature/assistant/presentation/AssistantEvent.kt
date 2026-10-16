package com.mat.todoai.feature.assistant.presentation

import com.mat.todoai.core.presentation.UiText

sealed interface AssistantEvent {
    data class ShowSnackbar(val message: UiText) : AssistantEvent
}
