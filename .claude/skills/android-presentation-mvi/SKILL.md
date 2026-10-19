---
name: android-presentation-mvi
description: |
  MVI presentation layer for the TodoAI Android app — State, Action, Event, ViewModel (@KoinViewModel), Root/Screen composable split, UI models, UiText error mapping, and process death with SavedStateHandle. Use this skill whenever creating or reviewing a ViewModel, defining screen state, actions, or events, structuring composables, mapping errors to UI strings, or handling process death. Trigger on phrases like "add a ViewModel", "create a screen", "MVI", "state", "action", "event", "screen composable", "UiText", "SavedStateHandle", "ObserveAsEvents", or "UI model".
---

# TodoAI — Presentation Layer (MVI)

## Project Context

- Single Android module `:app` with `core.*` + `feature.<name>.*` packages. See the **android-module-structure** skill. Screens live in `app/src/main/java/com/mat/todoai/feature/<name>/presentation/`.
- Three screens behind a bottom navigation bar:
  - **List** (`feature.todo.presentation`): `TodoListViewModel` shows the todos.
  - **Add** (`feature.todo.presentation`): `AddTodoViewModel` has a title field and a date picker.
  - **Assistant** (`feature.assistant.presentation`): `AssistantViewModel` is the AI chat.
- Jetpack Compose (BOM in `gradle/libs.versions.toml`) with Material 3.
- ViewModel and lifecycle-aware collection come from `androidx.lifecycle:lifecycle-viewmodel-compose` and `androidx.lifecycle:lifecycle-runtime-compose`, on the same catalog version as `lifecycle-runtime-ktx`.
- ViewModels are annotated `@KoinViewModel` and resolved with `koinViewModel()` (`org.koin.compose.viewmodel.koinViewModel`). See **android-di-koin**.
- ViewModels talk to **domain interfaces only** (`TodoLocalDataSource`, `TodoAssistant`). They never touch Room or Koog. See **android-data-layer** and **koog-agents**.
- The bottom bar owns navigation between the three screens, so their Roots take **no navigation callbacks** today. If a screen later navigates somewhere, the Root gets a callback parameter and the `entry<Route>` in `navigation` supplies it (see **android-navigation**).

---

## Overview

Every screen has:
1. **State**: a single data class holding all UI state fields.
2. **Action** (Intent): a sealed interface of all user-triggered actions.
3. **Event**: a sealed interface of one-time side effects (snackbar, navigation). Optional. Only define it if the screen has them.
4. **ViewModel**: holds `StateFlow<State>`, processes `Action`, emits `Event` via `Channel`.

---

## State

```kotlin
// feature.todo.presentation.AddTodoState.kt
data class AddTodoState(
    val title: String = "",
    val titleError: UiText? = null,
    val dueDate: LocalDate,
    val isSaving: Boolean = false,
) {
    val canSave: Boolean get() = title.isNotBlank() && !isSaving
    val dueDateText: String get() = dueDate.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
}

// feature.todo.presentation.TodoListState.kt
@Stable  // TodoUi is a data class, but List is unstable to the Compose compiler
data class TodoListState(
    val todos: List<TodoUi> = emptyList(),
    val isLoading: Boolean = true,
    val error: UiText? = null,
)

// feature.assistant.presentation.AssistantState.kt
@Stable
data class AssistantState(
    val messages: List<ChatMessageUi> = emptyList(),
    val input: String = "",
    val inputError: UiText? = null,
    val isThinking: Boolean = false,
) {
    val canSend: Boolean get() = input.isNotBlank() && !isThinking
}
```

Flags derived from other fields (`canSave`, `canSend`) and display formatting of a single value (`dueDateText`) are computed properties on the state, not expressions inside composables. A date is **not** a `UiText` or a `String` in state: keep the `LocalDate` and format it in the state or a UI model.

Always update state with `.update { }`. Never replace the entire flow:

```kotlin
_state.update { it.copy(isSaving = true) }
```

The exception is state that is purely derived from a `Flow` (the todo list): build it with `stateIn` (see `TodoListViewModel` below).

---

## Action (Intent)

```kotlin
// feature.todo.presentation.AddTodoAction.kt
sealed interface AddTodoAction {
    data class OnTitleChange(val title: String) : AddTodoAction
    /** The Material 3 date picker's result: UTC midnight of the picked day, in milliseconds. */
    data class OnDateSelected(val epochMillisUtc: Long) : AddTodoAction
    data object OnSaveClick : AddTodoAction
}

// feature.assistant.presentation.AssistantAction.kt
sealed interface AssistantAction {
    data class OnInputChange(val input: String) : AssistantAction
    data object OnSendClick : AssistantAction
}
```

---

## Event (one-time side effects)

```kotlin
// feature.todo.presentation.AddTodoEvent.kt
sealed interface AddTodoEvent {
    data class ShowSnackbar(val message: UiText) : AddTodoEvent
}
```

```kotlin
// feature.assistant.presentation.AssistantEvent.kt
sealed interface AssistantEvent {
    data class ShowSnackbar(val message: UiText) : AssistantEvent
}
```

Use state for things that persist on screen (the title's validation error under the field). Use an event for things shown once ("Todo added", an agent failure snackbar).

---

## ViewModel

### Add screen: validation, process death, one-shot events

```kotlin
// feature.todo.presentation.AddTodoViewModel.kt
@KoinViewModel
class AddTodoViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val todos: TodoLocalDataSource,         // core.domain interface
    clock: Clock,
) : ViewModel() {

    private val _state = MutableStateFlow(
        AddTodoState(
            title = savedStateHandle[KEY_TITLE] ?: "",
            dueDate = savedStateHandle.get<Long>(KEY_DUE_EPOCH_DAY)?.let(LocalDate::ofEpochDay) ?: LocalDate.now(clock),
        )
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
        if (_state.value.isSaving) return          // the IME action can fire while the button is disabled
        val title = _state.value.title.trim()
        validateTitle(title).onFailure { error ->  // core.domain
            _state.update { it.copy(titleError = error.toUiText()) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true) }
            val result = todos.addTodo(title, _state.value.dueDate)
            if (result is Result.Success) savedStateHandle[KEY_TITLE] = ""
            // Reset before sending: send() suspends until the UI collects the event.
            _state.update { it.copy(isSaving = false, title = if (result is Result.Success) "" else it.title) }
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
```

Today comes from the injected `Clock` (provided by `CoreModule`), so tests control it. The default date is today; whether a past date is allowed is an open decision (CLAUDE.md).

### List screen: state derived from a Flow

```kotlin
// feature.todo.presentation.TodoListViewModel.kt
@KoinViewModel
class TodoListViewModel(
    todos: TodoLocalDataSource,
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
}
```

The list has actions and no events of its own: `TodoListAction.OnToggleDone(id, isDone)` and `OnDeleteClick(id)` call `setDone` and `deleteTodo` from `viewModelScope`, and Room's `Flow` re-emits so the list updates itself. A failed write sends `TodoListEvent.ShowSnackbar`. Overdue is computed in `TodoUi` when the list is emitted, so it can go stale if the app stays open past midnight with no data change. That's fine for a POC.

### Assistant screen: a long-running call that can be cancelled

```kotlin
// feature.assistant.presentation.AssistantViewModel.kt
@KoinViewModel
class AssistantViewModel(
    private val assistant: TodoAssistant,           // feature.assistant.domain — implemented with Koog in data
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
        }
    }

    private fun send() {
        if (_state.value.isThinking) return
        val text = _state.value.input.trim()
        validateMessage(text).onFailure { error ->
            _state.update { it.copy(inputError = error.toUiText()) }
            return
        }
        // The transcript is UI state, and it is also what the agent is given: nothing lives in the data layer.
        val conversation = _state.value.messages.map { it.toChatTurn() } + ChatTurn(ChatTurn.Role.User, text)
        _state.update {
            it.copy(
                messages = it.messages + ChatMessageUi(nextId++, isFromUser = true, text = text),
                input = "",
                isThinking = true,
            )
        }
        replyJob = viewModelScope.launch {
            val result = assistant.reply(conversation)
            // Finish state updates before sending an event, or a backgrounded app keeps showing the spinner.
            _state.update { state ->
                state.copy(
                    isThinking = false,
                    messages = if (result is Result.Success) {
                        state.messages + ChatMessageUi(nextId++, isFromUser = false, text = result.data)
                    } else state.messages,
                )
            }
            result.onFailure { error -> _events.send(AssistantEvent.ShowSnackbar(error.toUiText())) }
        }
    }
}
```

Keep one `Job` per long-running operation so a newer action can cancel it (cancelling the job cancels the agent call with it). The chat isn't saved across process death (see "Process Death").

`_events` is a rendezvous `Channel`, so `send` suspends until `ObserveAsEvents` collects, and the UI only collects while `STARTED`. Finish state updates before sending an event.

---

## Coroutine Dispatchers

Room's suspend DAO functions and the Koog call are non-blocking suspend functions. Call them straight from `viewModelScope`, with no `withContext`.

**Don't inject dispatchers** unless the class dispatches to a non-main dispatcher **and** is directly unit-tested. For blocking code that doesn't support suspension, wrap it:

```kotlin
suspend fun parseExport(json: String): List<Todo> = withContext(Dispatchers.Default) {
    // synchronous parsing
}
```

---

## Testing a ViewModel

Unit tests live in `app/src/test/`. Construct the ViewModel directly with a fake for the domain interface, never Koin. See **android-testing** for the dispatcher rule, fakes and Turbine examples.

---

## Mapping Errors to UI Strings

`UiText` (in `core.presentation.UiText.kt`) wraps strings that come from, or could come from, an Android string resource:

```kotlin
// core.presentation.UiText.kt
sealed interface UiText {
    data class DynamicString(val value: String) : UiText
    data class StringResource(@param:StringRes val id: Int, val args: List<Any> = emptyList()) : UiText

    @Composable
    fun asString(): String = when (this) {
        is DynamicString -> value
        is StringResource -> stringResource(id, *args.toTypedArray())
    }

    fun asString(context: Context): String = when (this) {
        is DynamicString -> value
        is StringResource -> context.getString(id, *args.toTypedArray())
    }
}
```

Use `asString()` inside composition and `asString(context)` outside it (e.g. when showing a snackbar from an event).

`@param:StringRes` (not plain `@StringRes`) puts the annotation on the constructor parameter, where Lint checks call sites, and avoids Kotlin 2.2's KT-73255 warning about annotation targets on properties.

**When to use `UiText`:** any string that comes from a string resource, could be localized, or might be either a resource or a dynamic value (e.g. error messages).

**When to use plain `String`:** values that are always dynamic and never come from resources, such as a todo's title, the user's chat message or the assistant's reply text.

Define `<ErrorType>.toUiText()` extension functions in `core.presentation` (shared, e.g. `DataError`, `TodoError`) or next to the screen's ViewModel in `feature.<name>.presentation` (screen-specific, e.g. `MessageError`). See the **android-error-handling** skill.

---

## UI Model (Presentation Model)

When a domain model needs UI-specific formatting (dates, display labels, flags that depend on "today"), create a dedicated UI model in the screen's package, suffixed with `Ui`, with a `toUi()` mapper beside it:

```kotlin
// feature.todo.presentation.TodoUi.kt
data class TodoUi(
    val id: Long,
    val title: String,
    val formattedDueDate: String,   // always dynamic, so a plain String
    val isOverdue: Boolean,
    val isDone: Boolean,
)

fun Todo.toUi(today: LocalDate): TodoUi = TodoUi(
    id = id,
    title = title,
    formattedDueDate = dueDate.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
    isOverdue = !isDone && dueDate.isBefore(today),
    isDone = isDone,
)

// feature.assistant.presentation.ChatMessageUi.kt
data class ChatMessageUi(val id: Long, val isFromUser: Boolean, val text: String)

fun ChatMessageUi.toChatTurn() = ChatTurn(if (isFromUser) ChatTurn.Role.User else ChatTurn.Role.Assistant, text)
```

---

## Composable Structure

The Root and Screen composables live in the **same file** (`AddTodoScreen.kt`).

### Root Composable (suffixed `Root`)

Gets the ViewModel through `koinViewModel()`. Observes events. Passes state and `onAction` down. Takes a navigation callback only when the screen navigates somewhere.

### Screen Composable (suffixed `Screen`)

Receives `state` and `onAction`, plus Compose-owned hosts such as `SnackbarHostState`. No ViewModel reference. Previewable on its own.

```kotlin
// feature.todo.presentation.AddTodoScreen.kt — Root + Screen in a single file

@Composable
fun AddTodoRoot(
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
        snackbarHostState = snackbarHostState,
    )
}

@Composable
fun AddTodoScreen(
    state: AddTodoState,
    onAction: (AddTodoAction) -> Unit,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    /* title field, date field that opens the picker, Save button, SnackbarHost (see android-compose-ui) */
}

@PreviewLightDark
@Composable
private fun AddTodoScreenPreview() {
    TodoAITheme {
        AddTodoScreen(
            state = AddTodoState(title = "Buy milk", dueDate = LocalDate.of(2026, 3, 15)),
            onAction = {},
        )
    }
}
```

`ObserveAsEvents` lives in `core.presentation/` and collects a `Flow` only while the lifecycle is at least `STARTED`:

```kotlin
// core.presentation.ObserveAsEvents.kt
// imports: androidx.lifecycle.compose.LocalLifecycleOwner, androidx.lifecycle.repeatOnLifecycle
@Composable
fun <T> ObserveAsEvents(
    events: Flow<T>,
    key1: Any? = null,
    onEvent: (T) -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(events, lifecycleOwner.lifecycle, key1) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            withContext(Dispatchers.Main.immediate) {
                events.collect(onEvent)
            }
        }
    }
}
```

---

## Process Death

Restore the user's input with `SavedStateHandle`. Koin injects `SavedStateHandle` into `@KoinViewModel` classes automatically, so there is nothing to declare. On the Add screen the title and the picked date are saved (see `AddTodoViewModel` above).

Only save what truly matters after process death, not the entire state. The chat transcript isn't saved: restoring it would make `ChatMessageUi` serializable, so decide that only when it's needed. The list needs nothing, because Room is the source of truth.

Nav3 note: a ViewModel lives as long as its back stack entry. The bottom bar keeps all three entries on the back stack so the chat ViewModel survives tab switches (see **android-navigation**).

---

## Naming Conventions

| Thing | Convention | Example |
|---|---|---|
| ViewModel | `<Screen>ViewModel` | `AddTodoViewModel`, `TodoListViewModel`, `AssistantViewModel` |
| State | `<Screen>State` | `AddTodoState` |
| Action | `<Screen>Action` | `AddTodoAction` |
| Event | `<Screen>Event` | `AddTodoEvent` |
| Root composable | `<Screen>Root` | `AddTodoRoot` |
| Screen composable | `<Screen>Screen` | `AddTodoScreen` |
| UI model | `<Model>Ui` | `TodoUi`, `ChatMessageUi` |

---

## Checklist: Adding a New Screen

- [ ] Create or reuse the `feature.<name>.presentation/` package.
- [ ] Define `<Screen>State`, `<Screen>Action`, and (if needed) `<Screen>Event` files.
- [ ] Implement `<Screen>ViewModel` extending `androidx.lifecycle.ViewModel`, annotated `@KoinViewModel`, depending only on domain interfaces.
- [ ] Create `<Screen>Screen.kt` containing both `<Screen>Root` (resolves the ViewModel via `koinViewModel()`) and `<Screen>Screen` (state + onAction, previewable), with light and dark previews.
- [ ] Add the route and entry in `navigation` (see **android-navigation**).
- [ ] Map errors to `UiText` with extension functions in `core.presentation` or next to the ViewModel.
- [ ] Use `SavedStateHandle` for form fields that must survive process death.
- [ ] Unit-test the ViewModel with fakes (see **android-testing**).
