package com.mat.todoai.feature.assistant.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mat.todoai.core.domain.Result
import com.mat.todoai.core.domain.onFailure
import com.mat.todoai.core.presentation.toUiText
import com.mat.todoai.feature.assistant.domain.TodoAssistant
import com.mat.todoai.feature.assistant.domain.validateMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class AssistantViewModel(
    private val assistant: TodoAssistant,
) : ViewModel() {

    private val _state = MutableStateFlow(AssistantState())
    val state = _state.asStateFlow()

    private val _events = Channel<AssistantEvent>()
    val events = _events.receiveAsFlow()

    private var replyJob: Job? = null
    private var nextId = 0L

    fun onAction(action: AssistantAction) {
        when (action) {
            is AssistantAction.OnInputChange -> _state.update { it.copy(input = action.input, inputError = null) }
            AssistantAction.OnSendClick -> send()
            AssistantAction.OnClearClick -> clear()
        }
    }

    private fun send() {
        if (_state.value.isThinking) return

        val text = _state.value.input.trim()
        validateMessage(text).onFailure { error ->
            _state.update { it.copy(inputError = error.toUiText()) }
            return
        }

        _state.update {
            it.copy(
                messages = it.messages + ChatMessageUi(nextId++, isFromUser = true, text = text),
                input = "",
                isThinking = true,
            )
        }

        // The transcript is UI state, and it is also what the agent is given: nothing lives in the data layer.
        // The new user message is already its last entry, so it is not added again here.
        val conversation = _state.value.messages.map { it.toChatTurn() }

        replyJob = viewModelScope.launch {
            val result = assistant.reply(conversation)
            // Finish state updates before sending an event, or a backgrounded app keeps showing the spinner.
            _state.update { state ->
                state.copy(
                    isThinking = false,
                    messages = if (result is Result.Success) {
                        state.messages + ChatMessageUi(nextId++, isFromUser = false, text = result.data)
                    } else {
                        state.messages
                    },
                )
            }

            result.onFailure { error -> _events.send(AssistantEvent.ShowSnackbar(error.toUiText())) }
        }
    }

    private fun clear() {
        replyJob?.cancel()
        replyJob = null
        _state.update { it.copy(messages = emptyList(), isThinking = false) }
    }
}
