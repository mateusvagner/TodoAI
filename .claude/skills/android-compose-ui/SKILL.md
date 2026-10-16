---
name: android-compose-ui
description: |
  Jetpack Compose UI patterns for the TodoAI Android app — stability, recomposition, side effects, the Material 3 date picker, the todo list and chat list, the bottom navigation bar, edge-to-edge and keyboard insets, animations, previews, accessibility, modifier extensions, and the theme/design tokens. Use this skill whenever writing or reviewing composables, building the Add, List or Assistant screens, using the date picker, laying out the chat, optimizing recomposition, adding animations, creating previews, writing custom modifiers, structuring the theme/tokens, or making any Compose UI decision beyond the MVI/ViewModel layer. Trigger on phrases like "composable", "recomposition", "DatePicker", "LaunchedEffect", "Modifier", "LazyColumn", "chat list", "NavigationBar", "preview", "animation", "theme", "design tokens", "stability", "contentDescription", "graphicsLayer", "imePadding", "slot API", or "Compose performance".
---

# TodoAI — Jetpack Compose UI Patterns

## Project Context

- **Jetpack Compose** (BOM in `gradle/libs.versions.toml`) with **Material 3**. Android only.
- Single module `:app` with `core.*` + `feature.<name>.*` packages. See the **android-module-structure** skill.
- Theme primitives and design tokens live in `core.ui.theme` (`TodoAITheme`, `Color.kt`, `Type.kt`, `TodoAISpacing`, `TodoAIRadius`). Composables shared by ≥2 features go in `core.ui.designsystem`. Create that package when the first shared composable appears. The template's `ui/theme` package moves to `core/ui/theme`.
- Per-screen UI lives in `feature.<name>.presentation/`. Cross-screen helpers (`UiText`, `ObserveAsEvents`) live in `core.presentation/`. The bottom bar and `NavDisplay` live in `navigation/` (see **android-navigation**).
- Resources are Android resources: `stringResource(R.string.x)`, `painterResource(R.drawable.x)`.
- `collectAsStateWithLifecycle()` comes from `androidx.lifecycle:lifecycle-runtime-compose` (`libs.androidx.lifecycle.runtime.compose`).
- For profiling and diagnosing recomposition problems, use the **jetpack-compose-performance** skill.

## Core Principle

The UI is dumb. Composables render state and forward user actions, nothing more. All state and logic live in the ViewModel, domain, or data layer. Compose code should contain zero business logic, zero data transformation, and minimal side effects.

---

## Stability & Recomposition

Strong skipping mode is on by default in modern Compose. No opt-in is needed.

Only annotate a state data class with `@Stable` when it contains fields the Compose compiler considers unstable (`List`, `Map`, `Set`, interfaces, abstract types, or classes from packages without Compose, such as domain models). If every field is a primitive, `String`, or another stable type, don't annotate.

```kotlin
// Needs @Stable — holds a List
@Stable
data class TodoListState(
    val todos: List<TodoUi> = emptyList(),
    val isLoading: Boolean = true,
)

// No annotation needed — all fields are stable (LocalDate is a final immutable class)
data class AddTodoState(
    val title: String = "",
    val dueDate: LocalDate,
    val isSaving: Boolean = false,
)
```

Domain models stay free of Compose imports, so put `@Stable` on the presentation state that holds them, never on the domain class.

---

## State Ownership

All app state lives in the ViewModel. Don't use `remember` or `rememberSaveable` for application state. It belongs in the ViewModel's `StateFlow`, collected with `collectAsStateWithLifecycle()`.

The only exceptions are state that Compose itself requires you to hold in composition (`LazyListState`, `ScrollState`, `SnackbarHostState`, `DatePickerState`, `FocusRequester`, `rememberCoroutineScope()`) and **transient visibility flags with no business meaning**, such as "is the date picker dialog open". Use `remember*` for these; use `rememberSaveable` for the flag so a rotation doesn't close the dialog:

```kotlin
// Acceptable — Compose-owned UI state
val listState = rememberLazyListState()
var showDatePicker by rememberSaveable { mutableStateOf(false) }

// Reacting to Compose-owned state with derivedStateOf
val showScrollToBottom by remember {
    derivedStateOf { listState.canScrollForward }
}
```

Use `derivedStateOf` only when Compose-internal state drives a derived value. If the derivation can happen in the ViewModel, it should. What the picker **returns** is application state: it goes to the ViewModel as an Action (see below).

Always collect ViewModel state with lifecycle awareness:
```kotlin
val state by viewModel.state.collectAsStateWithLifecycle()
```

---

## Side Effects

Avoid side effects where possible. If an Action can handle something in the ViewModel, do that instead of a side effect in a composable.

UI-only reactions with no business meaning can stay in the click handler, e.g. hiding the keyboard when Send is pressed:

```kotlin
val keyboardController = LocalSoftwareKeyboardController.current

Button(onClick = {
    keyboardController?.hide()
    onAction(AddTodoAction.OnSaveClick)
}) { Text(stringResource(R.string.add_todo_save)) }
```

When a side effect is truly necessary (e.g. lifecycle APIs with no ViewModel equivalent), extract it into a dedicated composable to keep the Screen composable clean:

```kotlin
@Composable
fun ObserveLifecycle(onStart: () -> Unit, onStop: () -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current  // androidx.lifecycle.compose
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> onStart()
                Lifecycle.Event.ON_STOP -> onStop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}
```

`LaunchedEffect` is acceptable when genuinely needed (scrolling the chat to the newest message, below), but first ask whether the work belongs in the ViewModel. Don't create custom `CompositionLocal`s. Colors come from `MaterialTheme.colorScheme`, and the other tokens are plain objects.

---

## Add Screen: Text Field and Date Picker

Text input state lives in the ViewModel. Every keystroke dispatches an Action. Use the `value` / `onValueChange` overload, not the `TextFieldState` one:

```kotlin
OutlinedTextField(
    value = state.title,
    onValueChange = { onAction(AddTodoAction.OnTitleChange(it)) },
    label = { Text(stringResource(R.string.add_todo_title_label)) },
    isError = state.titleError != null,
    supportingText = state.titleError?.let { error -> { Text(error.asString()) } },
    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
    keyboardActions = KeyboardActions(onDone = { onAction(AddTodoAction.OnSaveClick) }),
    singleLine = true,
    modifier = Modifier.fillMaxWidth(),
)
```

The date field shows `state.dueDateText` and opens a Material 3 `DatePickerDialog`. The picker's initial selection and its result are both **UTC midnight in milliseconds**:

```kotlin
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DueDatePickerDialog(
    dueDate: LocalDate,
    onDateSelected: (epochMillisUtc: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = dueDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { pickerState.selectedDateMillis?.let(onDateSelected); onDismiss() },
                enabled = pickerState.selectedDateMillis != null,
            ) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    ) {
        DatePicker(state = pickerState)
    }
}
```

and in the Screen: `onDateSelected = { onAction(AddTodoAction.OnDateSelected(it)) }`. The conversion to a `LocalDate` happens in the ViewModel (see **android-presentation-mvi**). The `dueDate → millis` conversion above is the one allowed bit of date maths in UI code because it feeds a Compose-owned `DatePickerState`. If past dates become disallowed (open decision in CLAUDE.md), pass `selectableDates` to `rememberDatePickerState`.

---

## Lazy Layouts

Add `key` to lazy list items when there's an obvious unique identifier. Both lists here have one:

```kotlin
LazyColumn(state = listState, contentPadding = PaddingValues(TodoAISpacing.lg)) {
    items(items = state.todos, key = { it.id }) { todo ->
        TodoRow(todo = todo)
    }
}
```

### The chat list

Messages are a `LazyColumn` keyed by `ChatMessageUi.id`, with the thinking indicator as the last item. Keep the newest message in view with a `LaunchedEffect` on the **Compose-owned** list state (that's UI scrolling, not application state):

```kotlin
val listState = rememberLazyListState()
val itemCount = state.messages.size + if (state.isThinking) 1 else 0

LaunchedEffect(itemCount) {
    if (itemCount > 0) listState.animateScrollToItem(itemCount - 1)
}

LazyColumn(state = listState, modifier = Modifier.weight(1f)) {
    items(state.messages, key = { it.id }) { message -> MessageBubble(message) }
    if (state.isThinking) item(key = "thinking") { ThinkingIndicator() }
}
```

Style user and assistant bubbles with `MaterialTheme.colorScheme` roles (`primaryContainer` / `surfaceContainerHigh`), and align them to opposite sides.

---

## Bottom Navigation Bar

The bar lives in the `navigation` package, not in a screen. Use a Material 3 `NavigationBar` in the app-level `Scaffold(bottomBar = …)`, with three `NavigationBarItem`s: List, Add and AI (see **android-navigation** for the back stack behind it). Every item has a `label` (so it's announced) and an icon:

```kotlin
NavigationBarItem(
    selected = destination.route == currentRoute,
    onClick = { backStack.switchTo(destination.route) },
    icon = { Icon(painterResource(destination.iconRes), contentDescription = null) },  // the label already names it
    label = { Text(stringResource(destination.labelRes)) },
)
```

Use vector drawables in `res/drawable` (the template ships a few) or the core icons (`Icons.Default.Add`, `Icons.AutoMirrored.Filled.List`). Don't pull in `material-icons-extended` for three icons: it's large. The template's `NavigationSuiteScaffold` switches to a rail on wide screens: it can stay if that's wanted, but the spec is a bottom bar, so default to `Scaffold` + `NavigationBar`.

---

## Edge-to-Edge & the Keyboard

`MainActivity` calls `enableEdgeToEdge()` and the manifest sets `windowSoftInputMode="adjustResize"`. The app-level `Scaffold` pads for the status bar and the bottom bar, and `NavDisplay` consumes that padding (see **android-navigation**), so screens do **not** take `innerPadding`. A screen with a text input (the chat, the Add form) only adds `imePadding()`, which applies the keyboard height minus the bottom bar's height that the Scaffold already consumed:

```kotlin
Column(
    modifier = Modifier
        .fillMaxSize()
        .imePadding()
        .padding(TodoAISpacing.lg),
    verticalArrangement = Arrangement.spacedBy(TodoAISpacing.md),
) {
    LazyColumn(modifier = Modifier.weight(1f)) { /* messages */ }
    /* input row */
}
```

**Check it on a device**: with the keyboard open the input should sit directly above it, and the bottom bar should be hidden behind it, with no gap. A gap equal to the bar's height means the Scaffold's padding was not consumed before `imePadding()`.

---

## Animations

Avoid animations that cause recompositions. Prefer approaches that animate below the recomposition layer:

- **`graphicsLayer`** for alpha, scale, rotation, translation
- **Offset lambda** for position changes (`offset { ... }`)
- **`Canvas`** for custom drawing that animates
- **`animateFloatAsState` + `graphicsLayer`**: animate a float, apply it in `graphicsLayer`

```kotlin
// Good — animates without recomposition
val alpha by animateFloatAsState(if (state.isThinking) 1f else 0f)
Box(modifier = Modifier.graphicsLayer { this.alpha = alpha })

// Bad — causes recomposition on every frame
Box(modifier = Modifier.alpha(alpha))
```

**Deferred state reads:** when a value drives an animation, pass it as a lambda rather than reading it directly. This defers the read to the layout/draw phase and avoids recomposition:

```kotlin
// Good — deferred read
fun Modifier.animatedOffset(offsetProvider: () -> IntOffset) =
    offset { offsetProvider() }

// Bad — immediate read causes recomposition
fun Modifier.animatedOffset(offset: IntOffset) =
    offset(x = offset.x.dp, y = offset.y.dp)
```

---

## Modifier Extensions

Prefer plain `Modifier` extension functions or `Modifier.Node`-based factories. Don't make modifier extensions `@Composable`, and don't use `composed {}`:

```kotlin
// Good — Modifier factory (no composition needed)
fun Modifier.bubbleBackground(color: Color) =
    clip(RoundedCornerShape(TodoAIRadius.lg)).background(color)
```

---

## Theme, Design Tokens & Slot APIs

The theme lives in `core.ui.theme`:

- `TodoAITheme` wraps `MaterialTheme`. Its `dynamicColor = true` default always applies (minSdk 33), so build every screen on `MaterialTheme.colorScheme` roles and it works with both dynamic and custom colors.
- `Color.kt` holds the custom color scheme values.
- `Type.kt` holds the Material `Typography`.
- `TodoAISpacing` (`Spacing.kt`) and `TodoAIRadius` (`Radius.kt`) are plain objects with this scale:

```kotlin
object TodoAISpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

object TodoAIRadius {
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
}
```

Pull every padding, `Arrangement.spacedBy`, and `Spacer` size through `TodoAISpacing`, and every corner shape through `TodoAIRadius`, never a `.dp` literal. Sizes are not spacing: touch targets, icon sizes, and border widths stay literals. When a value falls between two steps, snap to the nearest one.

Use slot APIs (`@Composable` lambda parameters) mainly for shared `core.ui.designsystem` components that need flexible content areas:

```kotlin
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    Card(modifier = modifier) {
        header()
        content()
    }
}
```

Feature-level composables should prefer typed parameters over slots for clarity.

---

## Previews

Every Screen composable has a meaningful preview in light and dark, showing a realistic state. Use `@PreviewLightDark` (`androidx.compose.ui.tooling.preview`) and wrap the content in `TodoAITheme`:

```kotlin
@PreviewLightDark
@Composable
private fun TodoListScreenPreview() {
    TodoAITheme {
        TodoListScreen(
            state = TodoListState(
                todos = listOf(
                    TodoUi(1, "Buy milk", "Mar 15, 2026", isOverdue = true, isDone = false),
                    TodoUi(2, "Call the dentist", "Mar 18, 2026", isOverdue = false, isDone = false),
                ),
                isLoading = false,
            ),
        )
    }
}
```

Keep preview sample data in the screen's package. Preview the empty list, a populated list, an overdue row, a short chat and a chat with the thinking indicator when they look different, plus an error state with its snackbar (pass a `SnackbarHostState` and call `showSnackbar` with `SnackbarDuration.Indefinite` from a `LaunchedEffect`, so the snackbar is still showing when the preview is captured).

---

## Accessibility

Give every interactive or informational visual element a meaningful `contentDescription`, always from string resources:

```kotlin
Icon(
    painter = painterResource(R.drawable.ic_send),
    contentDescription = stringResource(R.string.cd_send_message),
)
```

For decorative elements that convey no information, set `contentDescription = null`.

- An **overdue** row can't rely on color alone: add text or an icon with a description ("Overdue").
- **Done** todos use strike-through plus a state description, not just a lighter color.
- Announce progress while the agent works (the thinking indicator has a label), so screen-reader users know Send did something.
- Chat bubbles say who is speaking (e.g. a `contentDescription` or text prefix: "You", "Assistant").
- Keep touch targets at least 48dp (the date field and the Save button especially).
