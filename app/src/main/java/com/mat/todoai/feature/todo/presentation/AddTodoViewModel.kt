package com.mat.todoai.feature.todo.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mat.todoai.R
import com.mat.todoai.core.domain.Result
import com.mat.todoai.core.domain.TodoLocalDataSource
import com.mat.todoai.core.domain.onFailure
import com.mat.todoai.core.domain.onSuccess
import com.mat.todoai.core.domain.validateTitle
import com.mat.todoai.core.presentation.UiText
import com.mat.todoai.core.presentation.toUiText
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@KoinViewModel
class AddTodoViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val todos: TodoLocalDataSource,
    private val clock: Clock,
) : ViewModel() {

    private val _state = MutableStateFlow(
        AddTodoState(
            title = savedStateHandle[KEY_TITLE] ?: "",
            dueDate = savedStateHandle.get<Long>(KEY_DUE_EPOCH_DAY)?.let(LocalDate::ofEpochDay) ?: LocalDate.now(clock),
        ),
    )
    val state = _state.asStateFlow()

    private val _events = Channel<AddTodoEvent>()
    val events = _events.receiveAsFlow()

    fun onAction(action: AddTodoAction) {
        when (action) {
            is AddTodoAction.OnTitleChange -> {
                savedStateHandle[KEY_TITLE] = action.title
                _state.update { it.copy(title = action.title, titleError = null) }
            }
            is AddTodoAction.OnDateSelected -> {
                // The picker works in UTC. Converting with the device zone would be off by one day west of UTC.
                val date = Instant.ofEpochMilli(action.epochMillisUtc).atZone(ZoneOffset.UTC).toLocalDate()
                savedStateHandle[KEY_DUE_EPOCH_DAY] = date.toEpochDay()
                _state.update { it.copy(dueDate = date) }
            }
            AddTodoAction.OnSaveClick -> save()
        }
    }

    private fun save() {
        if (_state.value.isSaving) return  // a second tap or the IME action while a save runs
        val title = _state.value.title.trim()
        validateTitle(title).onFailure { error ->
            _state.update { it.copy(titleError = error.toUiText()) }
            return
        }
        _state.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val result = todos.addTodo(title, _state.value.dueDate)
            val saved = result is Result.Success
            val today = LocalDate.now(clock)
            if (saved) {
                savedStateHandle[KEY_TITLE] = ""
                savedStateHandle[KEY_DUE_EPOCH_DAY] = today.toEpochDay()
            }
            // Reset state before sending: send() suspends until the UI collects the event.
            _state.update {
                it.copy(
                    isSaving = false,
                    title = if (saved) "" else it.title,
                    dueDate = if (saved) today else it.dueDate,
                )
            }
            result
                .onSuccess { _events.send(AddTodoEvent.ShowSnackbar(UiText.StringResource(R.string.todo_added))) }
                .onFailure { error -> _events.send(AddTodoEvent.ShowSnackbar(error.toUiText())) }
        }
    }

    private companion object {
        const val KEY_TITLE = "title"
        const val KEY_DUE_EPOCH_DAY = "dueEpochDay"
    }
}
