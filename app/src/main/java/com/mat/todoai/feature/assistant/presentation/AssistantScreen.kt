package com.mat.todoai.feature.assistant.presentation

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.rememberCoroutineScope
import com.mat.todoai.R
import com.mat.todoai.core.presentation.ObserveAsEvents
import com.mat.todoai.core.ui.theme.TodoAIRadius
import com.mat.todoai.core.ui.theme.TodoAISpacing
import com.mat.todoai.core.ui.theme.TodoAITheme
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun AssistantRoot(
    modifier: Modifier = Modifier,
    viewModel: AssistantViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            is AssistantEvent.ShowSnackbar -> scope.launch {
                snackbarHostState.showSnackbar(event.message.asString(context))
            }
        }
    }

    AssistantScreen(
        state = state,
        onAction = viewModel::onAction,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
    )
}

/**
 * The host (MainActivity) applies the window padding once. This screen only adds the keyboard inset
 * (imePadding) and leaves its own top bar and snackbar host without extra window insets.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantScreen(
    state: AssistantState,
    onAction: (AssistantAction) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.assistant_title)) },
                windowInsets = WindowInsets(0),
                actions = {
                    TextButton(onClick = { onAction(AssistantAction.OnClearClick) }) {
                        Text(stringResource(R.string.assistant_clear))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .padding(TodoAISpacing.lg),
            verticalArrangement = Arrangement.spacedBy(TodoAISpacing.md),
        ) {
            Transcript(state = state, modifier = Modifier.weight(1f))
            InputRow(state = state, onAction = onAction)
        }
    }
}

@Composable
private fun Transcript(state: AssistantState, modifier: Modifier = Modifier) {
    if (state.messages.isEmpty() && !state.isThinking) {
        Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.assistant_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val listState = rememberLazyListState()
    val itemCount = state.messages.size + if (state.isThinking) 1 else 0

    // Keep the newest message in view, down to its last line. This is scrolling, not application state,
    // so it stays in the UI.
    // Keyed on the message count and the thinking flag: when a reply lands the thinking row goes and the
    // reply comes in, so the item count alone does not change.
    LaunchedEffect(state.messages.size, state.isThinking) {
        if (itemCount == 0) return@LaunchedEffect
        val lastIndex = itemCount - 1
        if (listState.layoutInfo.visibleItemsInfo.none { it.index == lastIndex }) {
            listState.animateScrollToItem(lastIndex)
        }
        // Align the bottom edge of the last item with the bottom of the viewport. Scrolling to its
        // start alone leaves a long reply cut off under the input row (R-018).
        listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == lastIndex }?.let { item ->
            val delta = (item.offset + item.size) - listState.layoutInfo.viewportEndOffset
            if (delta != 0) listState.animateScrollBy(delta.toFloat())
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(TodoAISpacing.sm),
    ) {
        items(state.messages, key = { it.id }) { message -> MessageBubble(message) }
        if (state.isThinking) {
            item(key = "thinking") { ThinkingIndicator() }
        }
    }
}

@Composable
private fun MessageBubble(message: ChatMessageUi) {
    val label = stringResource(
        if (message.isFromUser) R.string.assistant_you else R.string.assistant_assistant,
    )
    val color = if (message.isFromUser) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (message.isFromUser) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Surface(
            color = color,
            shape = RoundedCornerShape(TodoAIRadius.lg),
            modifier = Modifier
                .widthIn(max = 320.dp)
                .semantics { contentDescription = "$label: ${message.text}" },
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = TodoAISpacing.lg, vertical = TodoAISpacing.md),
            )
        }
    }
}

@Composable
private fun ThinkingIndicator() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        Text(
            text = stringResource(R.string.assistant_thinking),
            modifier = Modifier.padding(start = TodoAISpacing.sm),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun InputRow(state: AssistantState, onAction: (AssistantAction) -> Unit) {
    val inputError = state.inputError
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TodoAISpacing.sm),
    ) {
        OutlinedTextField(
            value = state.input,
            onValueChange = { onAction(AssistantAction.OnInputChange(it)) },
            label = { Text(stringResource(R.string.assistant_input_label)) },
            isError = inputError != null,
            supportingText = if (inputError != null) {
                { Text(inputError.asString()) }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onAction(AssistantAction.OnSendClick) }),
            maxLines = 4,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = { onAction(AssistantAction.OnSendClick) },
            enabled = state.canSend,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_send),
                contentDescription = stringResource(R.string.assistant_send),
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun AssistantScreenEmptyPreview() {
    TodoAITheme {
        AssistantScreen(state = AssistantState(), onAction = {})
    }
}

@PreviewLightDark
@Composable
private fun AssistantScreenConversationPreview() {
    TodoAITheme {
        AssistantScreen(
            state = AssistantState(
                messages = listOf(
                    ChatMessageUi(0, isFromUser = true, text = "My name is Sam"),
                    ChatMessageUi(1, isFromUser = false, text = "Nice to meet you, Sam."),
                ),
                input = "What is my name?",
            ),
            onAction = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun AssistantScreenThinkingPreview() {
    TodoAITheme {
        AssistantScreen(
            state = AssistantState(
                messages = listOf(ChatMessageUi(0, isFromUser = true, text = "What is my name?")),
                isThinking = true,
            ),
            onAction = {},
        )
    }
}
