package com.mat.todoai.feature.todo.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mat.todoai.R
import com.mat.todoai.core.presentation.ObserveAsEvents
import com.mat.todoai.core.ui.theme.TodoAISpacing
import com.mat.todoai.core.ui.theme.TodoAITheme
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ListRoot(
    modifier: Modifier = Modifier,
    viewModel: TodoListViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            is TodoListEvent.ShowSnackbar -> scope.launch {
                snackbarHostState.showSnackbar(event.message.asString(context))
            }
        }
    }

    TodoListScreen(
        state = state,
        onAction = viewModel::onAction,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
    )
}

@Composable
fun TodoListScreen(
    state: TodoListState,
    onAction: (TodoListAction) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = TodoAISpacing.lg),
        ) {
            // The header stays while the list scrolls under it. Error and empty states replace the list.
            ListHeader(open = state.openCount, done = state.doneCount)
            val error = state.error
            when {
                error != null -> CenteredMessage(text = error.asString(), modifier = Modifier.weight(1f))
                state.todos.isNotEmpty() -> TodoList(
                    todos = state.todos,
                    onAction = onAction,
                    modifier = Modifier.weight(1f),
                )
                !state.isLoading -> EmptyTodos(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ListHeader(open: Int, done: Int) {
    Column(modifier = Modifier.padding(top = TodoAISpacing.sm, bottom = TodoAISpacing.lg)) {
        Text(
            text = stringResource(R.string.list_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.list_summary, open, done),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TodoList(
    todos: List<TodoUi>,
    onAction: (TodoListAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = TodoAISpacing.xxl),
        verticalArrangement = Arrangement.spacedBy(TodoAISpacing.sm),
    ) {
        items(items = todos, key = { it.id }) { todo ->
            TodoCard(
                todo = todo,
                onToggleDone = { onAction(TodoListAction.OnToggleDone(todo.id, !todo.isDone)) },
                onDelete = { onAction(TodoListAction.OnDeleteClick(todo.id)) },
                modifier = Modifier.animateItem(),
            )
        }
    }
}

@Composable
private fun EmptyTodos(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(TodoAISpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_list),
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.outline,
        )
        Spacer(Modifier.height(TodoAISpacing.lg))
        Text(
            text = stringResource(R.string.list_empty_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(TodoAISpacing.xs))
        Text(
            text = stringResource(R.string.list_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun CenteredMessage(text: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(TodoAISpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@PreviewLightDark
@Composable
private fun TodoListScreenPreview() {
    TodoAITheme {
        TodoListScreen(
            state = TodoListState(
                todos = listOf(
                    TodoUi(1, "Buy milk", "Oct 17, 2026", isOverdue = true, isDone = false),
                    TodoUi(2, "Call the dentist", "Oct 20, 2026", isOverdue = false, isDone = false),
                    TodoUi(3, "Pay rent", "Oct 1, 2026", isOverdue = false, isDone = true),
                ),
                isLoading = false,
            ),
            onAction = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun TodoListEmptyPreview() {
    TodoAITheme {
        TodoListScreen(state = TodoListState(isLoading = false), onAction = {})
    }
}
