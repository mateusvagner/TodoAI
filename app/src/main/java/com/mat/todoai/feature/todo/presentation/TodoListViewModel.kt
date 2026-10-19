package com.mat.todoai.feature.todo.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mat.todoai.core.domain.DataError
import com.mat.todoai.core.domain.EmptyResult
import com.mat.todoai.core.domain.Result
import com.mat.todoai.core.domain.TodoLocalDataSource
import com.mat.todoai.core.domain.onFailure
import com.mat.todoai.core.presentation.toUiText
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel
import java.time.Clock
import java.time.LocalDate

@KoinViewModel
class TodoListViewModel(
    private val todos: TodoLocalDataSource,
    clock: Clock,
) : ViewModel() {

    val state: StateFlow<TodoListState> = todos.observeTodos()
        .map { result ->
            when (result) {
                is Result.Success -> {
                    val today = LocalDate.now(clock)
                    TodoListState(todos = result.data.map { it.toUi(today) }, isLoading = false)
                }
                is Result.Error -> TodoListState(isLoading = false, error = result.error.toUiText())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodoListState())

    private val _events = Channel<TodoListEvent>()
    val events = _events.receiveAsFlow()

    // The list updates itself: Room emits again after each change, so the actions only write.
    fun onAction(action: TodoListAction) {
        when (action) {
            is TodoListAction.OnToggleDone -> viewModelScope.launch {
                report(todos.setDone(action.id, action.isDone))
            }
            is TodoListAction.OnDeleteClick -> viewModelScope.launch {
                report(todos.deleteTodo(action.id))
            }
        }
    }

    private suspend fun report(result: EmptyResult<DataError.Local>) {
        result.onFailure { error -> _events.send(TodoListEvent.ShowSnackbar(error.toUiText())) }
    }
}
