package com.mat.todoai.feature.todo.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mat.todoai.R
import com.mat.todoai.core.presentation.ObserveAsEvents
import com.mat.todoai.core.presentation.UiText
import com.mat.todoai.core.ui.theme.TodoAISpacing
import com.mat.todoai.core.ui.theme.TodoAITheme
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun AddRoot(
    modifier: Modifier = Modifier,
    viewModel: AddTodoViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            is AddTodoEvent.ShowSnackbar -> scope.launch {
                snackbarHostState.showSnackbar(event.message.asString(context))
            }
        }
    }

    AddTodoScreen(
        state = state,
        onAction = viewModel::onAction,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
    )
}

@Composable
fun AddTodoScreen(
    state: AddTodoState,
    onAction: (AddTodoAction) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .padding(horizontal = TodoAISpacing.lg, vertical = TodoAISpacing.lg),
            verticalArrangement = Arrangement.spacedBy(TodoAISpacing.md),
        ) {
            OutlinedTextField(
                value = state.title,
                onValueChange = { onAction(AddTodoAction.OnTitleChange(it)) },
                label = { Text(stringResource(R.string.add_todo_title_label)) },
                placeholder = { Text(stringResource(R.string.add_todo_title_hint)) },
                isError = state.titleError != null,
                supportingText = { state.titleError?.let { Text(it.asString()) } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    keyboard?.hide()
                    onAction(AddTodoAction.OnSaveClick)
                }),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // A read-only field, covered by a clickable box, so a tap anywhere on it opens the picker.
            Box {
                OutlinedTextField(
                    value = state.dueDateText,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.add_todo_due_label)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Box(
                    Modifier
                        .matchParentSize()
                        .clickable(onClickLabel = stringResource(R.string.add_todo_pick_date)) {
                            showDatePicker = true
                        },
                )
            }

            Button(
                onClick = {
                    keyboard?.hide()
                    onAction(AddTodoAction.OnSaveClick)
                },
                enabled = !state.isSaving,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.add_todo_save)) }
        }
    }

    if (showDatePicker) {
        DueDatePickerDialog(
            dueDate = state.dueDate,
            onDateSelected = { onAction(AddTodoAction.OnDateSelected(it)) },
            onDismiss = { showDatePicker = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DueDatePickerDialog(
    dueDate: LocalDate,
    onDateSelected: (epochMillisUtc: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    // The picker reads and returns UTC midnight, so the day it shows is the day the user picked.
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = dueDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    pickerState.selectedDateMillis?.let(onDateSelected)
                    onDismiss()
                },
                enabled = pickerState.selectedDateMillis != null,
            ) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    ) {
        DatePicker(state = pickerState)
    }
}

@PreviewLightDark
@Composable
private fun AddTodoScreenPreview() {
    TodoAITheme {
        AddTodoScreen(
            state = AddTodoState(title = "Buy milk", dueDate = LocalDate.of(2026, 10, 20)),
            onAction = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun AddTodoErrorPreview() {
    TodoAITheme {
        AddTodoScreen(
            state = AddTodoState(
                titleError = UiText.StringResource(R.string.error_title_empty),
                dueDate = LocalDate.of(2026, 10, 20),
            ),
            onAction = {},
        )
    }
}
